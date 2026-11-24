"""Vivarium tutorial, step 5: EPS as a local concentration, not particles.

Step 4 tracked matrix as a single number and used it to set one global
cohesion strength. That is crude: every cell got the same stickiness no matter
where it was. Here matrix becomes what it should be - a *field*.

Three pieces
------------
1. EPS is a chemical with slow diffusion D and turnover k. A cell secreting at
   a steady rate into such a field sits in a halo whose steady-state profile
   falls off like exp(-r/lambda)/r, with

       lambda = sqrt(D / k)

   That is the knob for "steep". lambda = 1.4 um (D = 1 um^2/s, k = 0.5 /s)
   puts the matrix within about two cell diameters and nowhere else.

2. Cells secrete through the `secretor` behaviour, driven per cell from
   Vivarium through the `cell_secretion_rates` port. A whole-cell model can
   drive that port directly (see the end of this file).

3. A new force, `chemical_adhesion`, makes neighbours stick *only where there
   is matrix between them*. For a pair whose surfaces are `gap` apart it reads
   the EPS concentration C midway between their centres and applies

       s = strength * C^hill / (half^hill + C^hill)
       f = s * (1 - gap / range)

   so adhesion is local and emergent: no cell is told whether it is in a
   biofilm. Compare with step 4, where one number applied to everybody.

Run: PYTHONPATH=. python playground/tutorial/step5_eps_field.py
"""
import pathlib

import matplotlib
matplotlib.use("Agg")
import matplotlib.pyplot as plt
import numpy as np
import process_bigraph as pb

from viva_simbiotics.core import build_core
from viva_simbiotics.schema import load_world

# ---- parameters you set -------------------------------------------------------
BOX = 20.0
D_EPS = 1.0          # um^2/s, matrix diffusivity (a polymer: slow)
K_EPS = 0.5          # 1/s, turnover; lambda = sqrt(D/k) = 1.41 um
SECRETION = 1.0      # quantity/s per cell
DEPTH = 5            # field is 2^DEPTH per axis: 32^3 voxels -> h = 0.625 um
ADH_RANGE = 1.0      # um of surface gap over which adhesion can act
ADH_STRENGTH = 6.0   # max adhesion (keep <~9 at TIME_STEP 0.05, see step 4)
ADH_HILL = 2.0       # >1 sharpens the switch
TIME_STEP = 0.02
# -------------------------------------------------------------------------------

OUT = pathlib.Path(__file__).resolve().parent.parent / "figures"
LAMBDA = np.sqrt(D_EPS / K_EPS)


def base_spec(behaviours, forces, seed=1):
    return {
        "domain": {"size": [BOX, BOX, BOX]},
        "boundaries": {"x": "solid", "y": "solid", "z": "solid"},
        "constants": {"TIME_STEP": TIME_STEP, "SPACE_BETWEEN_CELLS": 0.5},
        "chemicals": [{"name": "eps", "diffusion": D_EPS, "degradation": K_EPS}],
        "diffusion": {"mode": "standard", "depth": DEPTH},
        "forces": forces,
        "species": [{"name": "ecoli",
                     "morphology": {"type": "sphere", "diameter": 1.0},
                     "behaviours": behaviours}],
        "populations": [], "seed": seed,
    }


SECRETOR = [{"type": "secretor", "chemical": "eps", "rate": SECRETION}]
PLAIN_FORCES = [{"type": "collisions_complete"}, {"type": "friction", "constant": 2.0}]


def adhesion_forces(half, brownian):
    return [
        {"type": "collisions_complete"},
        {"type": "chemical_adhesion", "chemical": "eps", "range": ADH_RANGE,
         "strength": ADH_STRENGTH, "half": half, "hill": ADH_HILL},
        {"type": "brownian", "constant": brownian},
        {"type": "friction", "constant": 2.0},
    ]


# ---- 1. the halo: how steep is the gradient? ----------------------------------
print("1. EPS halo around a single cell")
w = load_world(base_spec(SECRETOR, PLAIN_FORCES))
w.spawn_at("ecoli", (0.0, 0.0, 0.0))
w.run_until(300.0)

# A steady state must satisfy: total = secretion / degradation. Check it.
expected = SECRETION / K_EPS
print(f"   total EPS = {w.total_extracellular('eps'):.3f} "
      f"(secretion/degradation = {expected:.3f})  <- conservation check")

r = np.arange(0.0, 6.001, 0.125)
profile = np.array([w.extracellular_concentration("eps", (float(x), 0.0, 0.0)) for x in r])
# what the force actually reads: smoothed over the voxel and its neighbours
smooth = np.array([w.extracellular_concentration_interpolated("eps", (float(x), 0.0, 0.0))
                   for x in r])
c0 = profile[0]
print(f"   lambda = sqrt(D/k) = {LAMBDA:.2f} um")
for x in (0.0, 0.625, 1.25, 2.5, 5.0):
    c = w.extracellular_concentration("eps", (float(x), 0.0, 0.0))
    print(f"   r = {x:4.2f} um   C = {c:8.5f}   C/C0 = {c / c0:6.3f}")

# the concentration a neighbour one cell-diameter away would sit in: a natural
# place to put the adhesion half-point, so the switch flips at contact range
HALF = float(w.extracellular_concentration("eps", (1.0, 0.0, 0.0)))
print(f"   -> using half = C(1 um) = {HALF:.5f} for the adhesion switch")


# ---- 2. does the force switch on only where there is matrix? -------------------
def clump_test(secrete, brownian=2.0, t_end=300.0, seed=1):
    """Nine cells in a patch; do they hold together after being shaken?"""
    spec = base_spec(SECRETOR if secrete else [], adhesion_forces(HALF, brownian), seed)
    w = load_world(spec)
    for x in (-1.1, 0.0, 1.1):
        for y in (-1.1, 0.0, 1.1):
            w.spawn_at("ecoli", (float(x), float(y), 0.0))
    w.run_until(t_end)
    p = np.array(w.positions())
    # radius of gyration about the cluster's own centre, so a clump that
    # merely drifts away still counts as held together
    return float(np.sqrt(((p - p.mean(0)) ** 2).sum(1).mean())), w


print("\n2. the same nine cells, shaken, with and without matrix")
for secrete in (False, True):
    rg, _ = clump_test(secrete)
    print(f"   secreting EPS: {str(secrete):5}  Rg = {rg:6.2f} um  "
          f"{'held together' if rg < 3 else 'dispersed'}")


# ---- 3. the point of a field: adhesion is LOCAL --------------------------------
# Two patches of cells in one world. Only the left patch secretes. If adhesion
# were global (step 4) both would stick; because it is read from the field,
# only the left one does.
print("\n3. two patches in one world, only the left one secretes")
spec = base_spec([], adhesion_forces(HALF, 2.0))
spec["species"] = [
    {"name": "secretor", "morphology": {"type": "sphere", "diameter": 1.0},
     "behaviours": SECRETOR},
    {"name": "silent", "morphology": {"type": "sphere", "diameter": 1.0},
     "behaviours": []},
]
w = load_world(spec)
for x in (-1.1, 0.0, 1.1):
    for y in (-1.1, 0.0, 1.1):
        w.spawn_at("secretor", (float(x) - 6.0, float(y), 0.0))
        w.spawn_at("silent", (float(x) + 6.0, float(y), 0.0))
w.run_until(300.0)
pos = np.array(w.positions())
sp = np.array(w.cell_species())
names = w.species_names()
for i, name in enumerate(names):
    q = pos[sp == i]
    if len(q) == 0:
        continue
    rg = float(np.sqrt(((q - q.mean(0)) ** 2).sum(1).mean()))
    print(f"   {name:9} Rg = {rg:6.2f} um  {'held together' if rg < 3 else 'dispersed'}")

# ---- plot ----------------------------------------------------------------------
OUT.mkdir(exist_ok=True)
fig, ax = plt.subplots(1, 2, figsize=(11, 4.2))

a = ax[0]
a.step(r, profile / c0, where="mid", lw=1, alpha=0.6,
       label=f"raw voxel value (h = {BOX / 2**DEPTH:.3f} " + r"$\mu$m)")
a.plot(r, smooth / c0, "o-", ms=3, label="interpolated (what the force reads)")
ok = r > 0.3
a.plot(r[ok], np.exp(-(r[ok] - r[ok][0]) / LAMBDA) * (r[ok][0] / r[ok]) * (profile[ok][0] / c0),
       "--", label=rf"$e^{{-r/\lambda}}/r$, $\lambda$={LAMBDA:.2f} $\mu$m")
a.axvline(0.5, color="gray", ls=":", lw=1)
a.text(0.55, 0.8, "cell surface", fontsize=8, color="gray")
a.set_yscale("log"); a.set_ylim(1e-3, 1.5)
a.set_xlabel(r"distance from cell centre ($\mu$m)"); a.set_ylabel(r"EPS, $C/C_0$")
a.set_title("(a) the halo is steep"); a.legend(fontsize=7)

a = ax[1]
c = np.logspace(np.log10(HALF) - 2, np.log10(HALF) + 2, 200)
a.plot(c / HALF, ADH_STRENGTH * c**ADH_HILL / (HALF**ADH_HILL + c**ADH_HILL), lw=2)
a.axvline(1.0, color="gray", ls=":")
a.set_xscale("log")
a.set_xlabel(r"local EPS / half-point"); a.set_ylabel("adhesion strength")
a.set_title(f"(b) the switch (hill = {ADH_HILL:g})")
fig.tight_layout()
fig.savefig(OUT / "eps_field.png", dpi=140)
print(f"\nsaved {OUT / 'eps_field.png'}")


# ---- 4. the same thing as a Vivarium composite ---------------------------------
# Secretion driven per cell through the `cell_secretion_rates` port, so a
# whole-cell model can own it. This is the shape step 6 plugs into.
print("\n4. driving secretion per cell from Vivarium")
from playground.tutorial.solutions.step1_first_process import EpsProducer   # noqa: E402

core = build_core()
core.register_link("EpsProducer", EpsProducer)
# Note the default rate in the spec is SECRETION, not 0. A process reads its
# input stores BEFORE anything has written to them, so on the first update
# EpsProducer sees an empty map and sets nothing; with a 0 default the cells
# would spend that interval bare and drift apart before any matrix existed.
# Give the spec a sane default and let the port take over from update one.
spec = base_spec([{"type": "secretor", "chemical": "eps", "rate": SECRETION}],
                 adhesion_forces(HALF, 2.0))
state = {
    "simbiotics": {
        "_type": "process", "address": "local:SimbioticsProcess",
        "config": {"spec": spec, "emit_agents": True, "secreted_chemical": "eps"},
        "inputs": {"cell_secretion_rates": ["stores", "secretion_rates"]},
        "outputs": {"agent_ids": ["stores", "agent_ids"],
                    "agent_growth_rates": ["stores", "growth_rates"],
                    "chemicals": ["stores", "chemicals"]},
        "interval": 10.0,
    },
    "eps": {
        "_type": "process", "address": "local:EpsProducer",
        # eps_max is in quantity/s here, not um^3/s: a field, not particles
        "config": {"eps_max": SECRETION, "k_slow_per_hour": 0.3},
        "inputs": {"growth_rates": ["stores", "growth_rates"]},
        "outputs": {"eps_rates": ["stores", "secretion_rates"]},
        "interval": 10.0,
    },
    "stores": {"growth_rates": {}, "secretion_rates": {}, "agent_ids": [], "chemicals": {}},
}
sim = pb.Composite({"state": state}, core=core)
world = sim.state["simbiotics"]["instance"].world
for x in (-1.1, 0.0, 1.1):
    for y in (-1.1, 0.0, 1.1):
        world.spawn_at("ecoli", (float(x), float(y), 0.0))
sim.run(300.0)
p = np.array(world.positions())
rg = float(np.sqrt(((p - p.mean(0)) ** 2).sum(1).mean()))
print(f"   total EPS in field = {sim.state['stores']['chemicals']['eps']:.2f}, Rg = {rg:.2f} um")

print("""
What to notice
  * The halo is set by lambda = sqrt(D/k), not by a cutoff you impose. Want a
    steeper gradient? Raise the turnover k or lower D. Check the printed
    conservation line (total = secretion/degradation) whenever you change them.
  * Adhesion is read from the field at the midpoint between two cells, so in
    experiment 3 the secreting patch sticks and the silent patch, in the same
    world under the same force, does not. One global number could never do
    that.
  * `half` was not guessed: it is the concentration one cell-diameter from a
    secretor, so the switch flips exactly at contact range. Deriving thresholds
    from the model beats tuning them.

Next: have the whole-cell model set `cell_secretion_rates` from PgaC abundance
and the UDP-GlcNAc pool (docs/TUTORIAL_VIVARIUM_EPS.md, step 5). Everything
below that port stays as it is.
""")
