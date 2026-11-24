"""Nutrient-limited colony in a 20 x 20 x 200 um box (a Vivarium composite).

What it does
------------
* Box: 20 um x 20 um base (x, z) and 200 um tall (y is "up" in Simbiotics).
  Every wall is solid; the base (y-min) is also sticky, so cells touching it
  bind to it. 100 spherical cells start on the base.
* EPS: cells attract their neighbours over a short gap (species_pairs), our
  stand-in for EPS bridging that holds the colony together.
* Nutrient: uniform in the whole box at t = 0. Each cell eats it with Monod
  kinetics, grows (dV/dt = mu V) and Simbiotics divides it when it doubles.
* The liquid above the colony is well mixed, so the colony surface sees the
  bulk concentration. Inside the colony nutrient only arrives by slow
  diffusion and is eaten on the way in, so interior cells starve and slow down
  while surface cells keep growing. As the box runs out, everyone slows.

Three Vivarium processes, coupled only through stores:

    SimbioticsProcess  --agent_ids/positions/volumes-->  MonodKinetics
    MonodKinetics      --cell_growth_rates----------->  SimbioticsProcess
    MonodKinetics      --nutrient_uptake------------->  NutrientDiffusion
    SimbioticsProcess  --agent_positions/radii------->  NutrientDiffusion
    NutrientDiffusion  --nutrient (field)------------>  MonodKinetics

Outputs (playground/figures/): nutrient_colony.png and nutrient_colony_3d.html
Run: python playground/nutrient_colony.py      (about 5 minutes)
     T_END=1800 python playground/nutrient_colony.py   for a quick test
"""
import os
import pathlib
import time

import matplotlib.pyplot as plt
import numpy as np
import plotly.graph_objects as go
import process_bigraph as pb

from viva_simbiotics.core import build_core
from viva_simbiotics.processes.nutrient_diffusion import colony_top, depth_below_top

# ---- parameters you set -------------------------------------------------------
BOX = (20.0, 200.0, 20.0)   # um: x (base), y (height), z (base)
N_START = 100               # cells placed on the base
DIAMETER = 2.0              # um, spherical cells
EPS_ATTRACTION = 2.0        # strength of the EPS-mediated cell-cell attraction
EPS_RANGE = 0.5             # um of surface gap over which it acts
BIND_RATE = 20.0            # 1/s, binding to the sticky base (high: start cells stick at once)
BROWNIAN = 0.1

# Monod kinetics (MonodKinetics process)
MU_MAX = np.log(2) / 1800   # 1/s: 30 min doubling when nutrient is plentiful
KS = 0.002                  # half-saturation concentration (same units as S0)
YIELD = 1.0                 # um^3 of new cell per unit of nutrient eaten
MU_CV = 0.2                 # cell-to-cell variation of mu_max (desynchronises divisions)
S0 = 0.05                   # initial nutrient, uniform. The box holds S0 * 80 000 um^3
                            # = 4000 units: room for ~950 new 2 um cells
# Nutrient field (NutrientDiffusion process)
BULK = "well_mixed"         # liquid above the colony well mixed; or "diffusive" (uniform D everywhere)
D_COLONY = 0.1              # um^2/s inside the colony (scaled; see the note at the end)
D_BULK = 2.0                # um^2/s, only used when BULK = "diffusive"
VOXEL = 1.0                 # um, nutrient grid spacing

T_END = float(os.environ.get("T_END", 6 * 3600.0))  # s, simulated time
INTERVAL = 10.0             # s, Vivarium coupling interval
RECORD_EVERY = 300.0        # s, how often to store a snapshot for the plots
SURFACE_DEPTH = 2.5         # um: cell centre within this of the local colony top = surface (outer layer)
INTERIOR_DEPTH = 5.0        # um: deeper than this (> 2 cell layers) = interior
SEED = 1
# -------------------------------------------------------------------------------

LO = [-b / 2 for b in BOX]
SHAPE = [int(round(b / VOXEL)) for b in BOX]
H = [VOXEL] * 3
R = DIAMETER / 2

# ---- 1. the Simbiotics world: mechanics, adhesion, growth, division ------------
spec = {
    "domain": {"size": list(BOX)},
    "boundaries": {"x": "solid", "y": "solid", "z": "solid"},
    "surfaces": {"y": {"min": "sticky_site"}},          # the base is sticky
    "constants": {"TIME_STEP": 0.05, "SPACE_BETWEEN_CELLS": 0.5},
    "forces": [
        {"type": "collisions_complete"},                 # cells push each other apart
        {"type": "interactions"},                        # cell-base bonds
        {"type": "species_pairs", "range": EPS_RANGE,    # EPS cohesion
         "pairs": [{"a": "bacterium", "b": "bacterium", "strength": EPS_ATTRACTION}]},
        {"type": "brownian", "constant": BROWNIAN},
        {"type": "friction", "constant": 2.0},
    ],
    "interaction_mechanisms": [{"mechanism_id": "base_bond", "spring_constant": 50.0, "rate": BIND_RATE}],
    "interactions": [{"interaction_id": "stick_to_base", "partner_a": "adhesin",
                      "partner_b": "sticky_site", "mechanism_id": "base_bond"}],
    "species": [{
        "name": "bacterium",
        "morphology": {"type": "sphere", "diameter": DIAMETER},
        "behaviours": [
            # the rate is replaced for every cell, every interval, by MonodKinetics
            {"type": "constant_growth", "growth_rate": 0.0, "deviation": 0.0},
            {"type": "mitosis"},                         # divide at twice the birth volume
            {"type": "cell_adhesion", "sites": [{"site_id": "adhesin"}], "max_surface_bonds": 1},
        ],
    }],
    "populations": [],
    "seed": SEED,
    "threads": 2,
}

# ---- 2. the composite: three processes wired through stores ----------------------
SIM_OUT = ["time", "population", "agent_ids", "agent_positions", "agent_radii", "agent_volumes"]
state = {
    "simbiotics": {
        "_type": "process", "address": "local:SimbioticsProcess",
        "config": {"spec": spec, "emit_agents": True},
        "inputs": {"cell_growth_rates": ["stores", "cell_growth_rates"]},
        "outputs": {k: ["stores", k] for k in SIM_OUT},
        "interval": INTERVAL,
    },
    "monod": {
        "_type": "process", "address": "local:MonodKinetics",
        "config": {"mu_max": MU_MAX, "ks": KS, "yield": YIELD, "mu_cv": MU_CV, "seed": SEED,
                   "bounds_min": LO, "voxel": H, "shape": SHAPE},
        "inputs": {"agent_ids": ["stores", "agent_ids"], "agent_positions": ["stores", "agent_positions"],
                   "agent_volumes": ["stores", "agent_volumes"], "nutrient": ["stores", "nutrient"]},
        "outputs": {"cell_growth_rates": ["stores", "cell_growth_rates"],
                    "nutrient_uptake": ["stores", "nutrient_uptake"], "cell_mu": ["stores", "cell_mu"]},
        "interval": INTERVAL,
    },
    "diffusion": {
        "_type": "process", "address": "local:NutrientDiffusion",
        "config": {"bulk": BULK, "diffusion": D_BULK, "diffusion_colony": D_COLONY,
                   "bounds_min": LO, "voxel": H, "shape": SHAPE},
        "inputs": {"nutrient": ["stores", "nutrient"], "nutrient_uptake": ["stores", "nutrient_uptake"],
                   "agent_positions": ["stores", "agent_positions"], "agent_radii": ["stores", "agent_radii"]},
        "outputs": {"nutrient": ["stores", "nutrient"], "nutrient_total": ["stores", "nutrient_total"],
                    "colony_mask": ["stores", "colony_mask"]},
        "interval": INTERVAL,
    },
    "stores": {
        "nutrient": np.full(SHAPE, S0),                 # uniform at t = 0
        "nutrient_uptake": np.zeros(SHAPE),
        "nutrient_total": S0 * float(np.prod(BOX)),
        "colony_mask": np.zeros(SHAPE, dtype=bool),
        "cell_growth_rates": {}, "cell_mu": {},
        "agent_ids": [], "agent_positions": [], "agent_radii": [], "agent_volumes": [],
        "time": 0.0, "population": 0.0,
    },
}
sim = pb.Composite({"state": state}, core=build_core())

# ---- 3. seed the base -------------------------------------------------------------
# N_START cells on a jittered grid covering the floor (a monolayer); they bind to
# the sticky base within a fraction of a second.
world = sim.state["simbiotics"]["instance"].world
rng = np.random.default_rng(SEED)
n_side = int(np.ceil(np.sqrt(N_START)))
gx = np.linspace(LO[0] + R, -LO[0] - R, n_side)
gz = np.linspace(LO[2] + R, -LO[2] - R, n_side)
spots = [(x, z) for x in gx for z in gz]
for k in rng.permutation(len(spots))[:N_START]:
    x, z = spots[k] + rng.normal(0, 0.05, 2)
    world.spawn_at("bacterium", (float(x), LO[1] + R, float(z)))
sim.run(INTERVAL)                                            # first readout into the stores


# ---- 4. run and record -------------------------------------------------------------
def classify(stores):
    pos = np.asarray(stores["agent_positions"], dtype=float).reshape(-1, 3)
    top = colony_top(pos, stores["agent_radii"], LO, H, SHAPE, smooth=1)   # top over a 3 x 3 um window
    depth = depth_below_top(pos, top, LO, H)
    mu = np.array([stores["cell_mu"].get(str(i), np.nan) for i in stores["agent_ids"]])
    return pos, mu, depth


records, snapshots = [], []
t0, next_record = time.time(), 0.0
while True:
    s = sim.state["stores"]
    t = float(world.time())
    if t >= next_record - 1e-9:
        pos, mu, depth = classify(s)
        surf, inner = depth <= SURFACE_DEPTH, depth > INTERIOR_DEPTH
        records.append((t, len(pos), s["nutrient_total"],
                        np.nanmean(mu[surf]) if surf.any() else np.nan,
                        np.nanmean(mu[inner]) if inner.any() else np.nan,
                        surf.sum(), inner.sum(), float(np.nanmean(mu)) if len(mu) else np.nan))
        snapshots.append((t, pos, mu, depth, s["nutrient"].copy()))
        print(f"t = {t/3600:4.2f} h  cells = {len(pos):5d}  nutrient left = {s['nutrient_total']/(S0*np.prod(BOX)):5.1%}"
              f"  mu surface / interior = {records[-1][3]*3600:.2f} / {records[-1][4]*3600:.2f} 1/h"
              f"  (n = {surf.sum()} / {inner.sum()}, wall {time.time()-t0:.0f} s)", flush=True)
        next_record += RECORD_EVERY
    if t >= T_END - 1e-9:
        break
    sim.run(INTERVAL)

# ---- 5. plots -------------------------------------------------------------------------
out = pathlib.Path(__file__).resolve().parent / "figures"
out.mkdir(exist_ok=True)
rec = np.array(records, dtype=float)
th = rec[:, 0] / 3600
mu_h = MU_MAX * 3600
height = VOXEL * (np.arange(SHAPE[1]) + 0.5)   # voxel-centre heights above the base

fig, ax = plt.subplots(2, 3, figsize=(17, 9.5))
a = ax[0, 0]
a.plot(th, rec[:, 1], "k-", lw=2)
a.set_xlabel("time (h)"); a.set_ylabel("number of bacteria"); a.set_title("(a) population")
a2 = a.twinx()
a2.plot(th, rec[:, 2] / (S0 * np.prod(BOX)) * 100, color="tab:green", ls="--")
a2.set_ylabel("nutrient left in the box (%)", color="tab:green"); a2.set_ylim(0, 105)

a = ax[0, 1]
a.plot(th, rec[:, 3] * 3600, color="tab:orange", lw=2, label=f"surface (depth < {SURFACE_DEPTH:g} um)")
a.plot(th, rec[:, 4] * 3600, color="tab:blue", lw=2, label=f"interior (depth > {INTERIOR_DEPTH:g} um)")
a.plot(th, rec[:, 7] * 3600, color="gray", lw=1, label="all cells")
a.axhline(mu_h, color="gray", ls=":", label=r"$\mu_{max}$")
a.set_xlabel("time (h)"); a.set_ylabel(r"mean specific growth rate $\mu$ (1/h)")
a.set_title("(b) external (surface) vs internal growth rate"); a.legend(fontsize=8); a.set_ylim(0, mu_h * 1.1)

a = ax[0, 2]
a.plot(th, rec[:, 5], color="tab:orange", label="surface cells")
a.plot(th, rec[:, 6], color="tab:blue", label="interior cells")
a.set_xlabel("time (h)"); a.set_ylabel("cells"); a.set_title("(c) surface and interior populations")
a.legend(fontsize=8)

picks = np.unique(np.linspace(len(snapshots) // 4, len(snapshots) - 1, 4).astype(int))
colours = plt.cm.viridis(np.linspace(0, 0.9, len(picks)))
a = ax[1, 0]
for i, c in zip(picks, colours):
    ts, pos, mu, depth, _ = snapshots[i]
    order = np.argsort(depth)
    k = max(1, len(order) // 25)        # running mean over depth
    dd = np.convolve(depth[order], np.ones(k) / k, "valid")
    mm = np.convolve(mu[order], np.ones(k) / k, "valid")
    a.scatter(depth, mu * 3600, s=3, color=c, alpha=0.25)
    a.plot(dd, mm * 3600, color=c, lw=2, label=f"{ts/3600:.1f} h")
a.axvline(SURFACE_DEPTH, color="tab:orange", ls=":"); a.axvline(INTERIOR_DEPTH, color="tab:blue", ls=":")
a.set_xlabel("depth below the colony surface (um)"); a.set_ylabel(r"$\mu$ (1/h)")
a.set_title("(d) growth rate vs depth"); a.legend(fontsize=8); a.set_ylim(0, mu_h * 1.1)

a = ax[1, 1]
for i, c in zip(picks, colours):
    ts, pos, _, _, field = snapshots[i]
    a.plot(field.mean(axis=(0, 2)) / S0, height, color=c, label=f"{ts/3600:.1f} h")
    a.axhline(np.percentile(pos[:, 1] - LO[1] + R, 95), color=c, ls=":", lw=1)
ymax = max(10.0, 1.6 * (snapshots[-1][1][:, 1] - LO[1]).max())
a.set_ylim(0, ymax); a.set_xlim(0, 1.05)
a.set_xlabel(r"nutrient $S/S_0$ (mean over x, z)"); a.set_ylabel("height above the base (um)")
a.set_title("(e) nutrient profile (dotted: colony top)"); a.legend(fontsize=8)

a = ax[1, 2]
ts, pos, mu, _, field = snapshots[picks[len(picks) // 2]]
iz = SHAPE[2] // 2
im = a.imshow(field[:, :, iz].T / S0, origin="lower", extent=[LO[0], -LO[0], 0, BOX[1]],
              cmap="Greens", vmin=0, vmax=1, aspect="auto")
near = np.abs(pos[:, 2]) < 1.5
sc = a.scatter(pos[near, 0], pos[near, 1] - LO[1], c=mu[near] * 3600, cmap="inferno", vmin=0, vmax=mu_h,
               s=60, edgecolors="k", linewidths=0.3)
a.set_ylim(0, ymax); a.set_xlabel("x (um)"); a.set_ylabel("height above the base (um)")
a.set_title(f"(f) side slice at t = {ts/3600:.1f} h: nutrient (green), cells by $\\mu$")
fig.colorbar(sc, ax=a, label=r"$\mu$ (1/h)", fraction=0.046, pad=0.02)
fig.colorbar(im, ax=a, label=r"nutrient $S/S_0$", orientation="horizontal", fraction=0.05, pad=0.13)
fig.tight_layout()
fig.savefig(out / "nutrient_colony.png", dpi=140)
print("saved", out / "nutrient_colony.png")

# 3D animation, cells coloured by growth rate
frames = []
for ts, p, m, _, _ in snapshots:
    frames.append(go.Frame(name=f"{ts/60:.0f}", data=[go.Scatter3d(
        x=p[:, 0], y=p[:, 1] - LO[1], z=p[:, 2], mode="markers",
        marker=dict(size=5, color=m * 3600, cmin=0, cmax=mu_h, colorscale="Inferno",
                    colorbar=dict(title="mu (1/h)")))],
        layout=go.Layout(title=f"t = {ts/3600:.2f} h   cells: {len(p)}")))
fig3 = go.Figure(data=frames[0].data, frames=frames)
fig3.update_layout(
    title=frames[0].layout.title.text,
    scene=dict(xaxis=dict(range=[LO[0], -LO[0]], title="x (um)"),
               yaxis=dict(range=[0, ymax], title="height y (um)"),
               zaxis=dict(range=[LO[2], -LO[2]], title="z (um)"), aspectmode="data",
               camera=dict(up=dict(x=0, y=1, z=0), eye=dict(x=1.6, y=0.7, z=1.6))),
    updatemenus=[dict(type="buttons", x=0.05, y=0.05, buttons=[
        dict(label="Play", method="animate", args=[None, dict(frame=dict(duration=200, redraw=True), fromcurrent=True)]),
        dict(label="Pause", method="animate", args=[[None], dict(frame=dict(duration=0, redraw=False), mode="immediate")])])],
    sliders=[dict(active=0, currentvalue=dict(prefix="t (min) = "), steps=[
        dict(label=f.name, method="animate", args=[[f.name], dict(frame=dict(duration=0, redraw=True), mode="immediate")])
        for f in frames])])
fig3.write_html(out / "nutrient_colony_3d.html", include_plotlyjs="cdn")
print("saved", out / "nutrient_colony_3d.html")

# ---- note on D_COLONY ---------------------------------------------------------------
# Whether the interior starves is set by the penetration depth of the nutrient,
# delta = sqrt(2 D S / q), q = mu_max * (cell volume fraction) / Y the uptake per
# volume of colony. Here delta ~ sqrt(2 * 0.1 * 0.05 / 2.3e-4) ~ 7 um at S0, a few
# cell layers. Real glucose in a biofilm (D ~ 150 um^2/s) penetrates hundreds of
# um, which is why real colonies only show this once they are ~0.1-1 mm thick, or
# for poorly soluble nutrients such as oxygen. D_COLONY is scaled down so the same
# physics fits in this 20 um box. Raise it and every cell grows alike; lower it
# and only the outer layer grows.
