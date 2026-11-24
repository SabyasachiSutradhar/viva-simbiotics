"""A colony of whole-cell E. coli models in a 20 x 20 x 200 um box (Vivarium composite).

Same box, sticky base, EPS cohesion and nutrient field as nutrient_colony.py,
but each cell now carries its own internal whole-cell model instead of a Monod
law. The whole-cell model decides how fast the cell grows, how much glucose it
eats and when it divides; Simbiotics moves and divides the bodies.

    SimbioticsProcess --agent_ids/positions/masses, divisions--> WholeCellBridge
    WholeCellBridge   --cell_growth_rates, divide_cells-------> SimbioticsProcess
    WholeCellBridge   --nutrient_uptake------------------------> NutrientDiffusion
    NutrientDiffusion --nutrient (field)-----------------------> WholeCellBridge
                                      (a CellPool inside: one whole-cell state per cell)

WHOLE_CELL_MODEL picks the model inside the cells:
  "coarse_ecoli"  CoarseEcoliPool: proteome allocation + Cooper-Helmstetter
                  cell cycle; fast enough for every cell (default)
  "v2ecoli"       the full v2ecoli model (vivarium-collective/v2ecoli); needs
                  v2ecoli installed and a ParCa cache, see wholecell/v2ecoli_pool.py
  "pkg.mod:Cls"   any CellPool you write

Outputs (playground/figures/): wholecell_colony.png and wholecell_colony_3d.html
Run: python playground/wholecell_colony.py          (about 20 minutes)
     T_END=1800 python playground/wholecell_colony.py   (quick test)
"""
import os
import pathlib
import pickle
import time

import matplotlib.pyplot as plt
import numpy as np
import plotly.graph_objects as go
import process_bigraph as pb

from viva_simbiotics.core import build_core
from viva_simbiotics.processes.nutrient_diffusion import colony_top, depth_below_top

# ---- parameters you set -------------------------------------------------------
BOX = (20.0, 200.0, 20.0)   # um: x (base), y (height), z (base)
N_START = 100
DIAMETER = 2.0              # um at birth in rich medium
EPS_ATTRACTION = 2.0
EPS_RANGE = 0.5
BIND_RATE = 20.0
BROWNIAN = 0.1

WHOLE_CELL_MODEL = "coarse_ecoli"
WHOLE_CELL_CONFIG = {"library_S": 5.0}   # e.g. for v2ecoli: {"cache_dir": "/path/to/cache"}
BIRTH_DRY_MASS = 400.0      # fg, typical birth dry mass in rich medium (sets body size)
S0 = 5.0                    # g/L glucose, uniform at t = 0 (~28 mM). The box holds
                            # 4e5 fg glucose = ~2e5 fg of new cells (~600 cells)
BULK = "well_mixed"
D_COLONY = 0.2              # um^2/s inside the colony (scaled, as in nutrient_colony.py)
VOXEL = 1.0

T_END = float(os.environ.get("T_END", 4.5 * 3600.0))
INTERVAL = 10.0
RECORD_EVERY = 300.0
SURFACE_DEPTH = 2.5
INTERIOR_DEPTH = 5.0
SEED = 1
# -------------------------------------------------------------------------------

LO = [-b / 2 for b in BOX]
SHAPE = [int(round(b / VOXEL)) for b in BOX]
H = [VOXEL] * 3
R = DIAMETER / 2
MASS_PER_FG = (4 / 3 * np.pi * R**3) / BIRTH_DRY_MASS   # body mass (= volume, um^3) per fg dry mass

spec = {
    "domain": {"size": list(BOX)},
    "boundaries": {"x": "solid", "y": "solid", "z": "solid"},
    "surfaces": {"y": {"min": "sticky_site"}},
    "constants": {"TIME_STEP": 0.05, "SPACE_BETWEEN_CELLS": 0.5},
    "forces": [
        {"type": "collisions_complete"},
        {"type": "interactions"},
        {"type": "species_pairs", "range": EPS_RANGE,
         "pairs": [{"a": "ecoli", "b": "ecoli", "strength": EPS_ATTRACTION}]},
        {"type": "brownian", "constant": BROWNIAN},
        {"type": "friction", "constant": 2.0},
    ],
    "interaction_mechanisms": [{"mechanism_id": "base_bond", "spring_constant": 50.0, "rate": BIND_RATE}],
    "interactions": [{"interaction_id": "stick_to_base", "partner_a": "adhesin",
                      "partner_b": "sticky_site", "mechanism_id": "base_bond"}],
    "species": [{
        "name": "ecoli",
        "morphology": {"type": "sphere", "diameter": DIAMETER},
        "behaviours": [
            # growth rate set by the whole-cell model every interval; no "mitosis":
            # the whole-cell model decides when to divide
            {"type": "constant_growth", "growth_rate": 0.0, "deviation": 0.0},
            {"type": "cell_adhesion", "sites": [{"site_id": "adhesin"}], "max_surface_bonds": 1},
        ],
    }],
    "populations": [],
    "seed": SEED,
    "threads": 2,
}

SIM_OUT = ["time", "population", "agent_ids", "agent_positions", "agent_radii", "agent_volumes",
           "agent_masses", "divisions"]
state = {
    "simbiotics": {
        "_type": "process", "address": "local:SimbioticsProcess",
        "config": {"spec": spec, "emit_agents": True},
        "inputs": {"cell_growth_rates": ["stores", "cell_growth_rates"],
                   "divide_cells": ["stores", "divide_cells"]},
        "outputs": {k: ["stores", k] for k in SIM_OUT},
        "interval": INTERVAL,
    },
    "whole_cells": {
        "_type": "process", "address": "local:WholeCellBridge",
        "config": {"model": WHOLE_CELL_MODEL, "model_config": WHOLE_CELL_CONFIG, "nutrient": "glucose",
                   "mass_per_fg": MASS_PER_FG, "bounds_min": LO, "voxel": H, "shape": SHAPE, "seed": SEED},
        "inputs": {"agent_ids": ["stores", "agent_ids"], "agent_positions": ["stores", "agent_positions"],
                   "agent_masses": ["stores", "agent_masses"], "divisions": ["stores", "divisions"],
                   "nutrient": ["stores", "nutrient"]},
        "outputs": {"cell_growth_rates": ["stores", "cell_growth_rates"],
                    "divide_cells": ["stores", "divide_cells"],
                    "nutrient_uptake": ["stores", "nutrient_uptake"],
                    "cell_readouts": ["stores", "cell_readouts"]},
        "interval": INTERVAL,
    },
    "diffusion": {
        "_type": "process", "address": "local:NutrientDiffusion",
        "config": {"bulk": BULK, "diffusion_colony": D_COLONY, "bounds_min": LO, "voxel": H, "shape": SHAPE},
        "inputs": {"nutrient": ["stores", "nutrient"], "nutrient_uptake": ["stores", "nutrient_uptake"],
                   "agent_positions": ["stores", "agent_positions"], "agent_radii": ["stores", "agent_radii"]},
        "outputs": {"nutrient": ["stores", "nutrient"], "nutrient_total": ["stores", "nutrient_total"],
                    "colony_mask": ["stores", "colony_mask"]},
        "interval": INTERVAL,
    },
    "stores": {
        "nutrient": np.full(SHAPE, S0), "nutrient_uptake": np.zeros(SHAPE),
        "nutrient_total": S0 * float(np.prod(BOX)), "colony_mask": np.zeros(SHAPE, dtype=bool),
        "cell_growth_rates": {}, "divide_cells": {}, "divisions": {}, "cell_readouts": {"ids": []},
        "agent_ids": [], "agent_positions": [], "agent_radii": [], "agent_volumes": [], "agent_masses": [],
        "time": 0.0, "population": 0.0,
    },
}
sim = pb.Composite({"state": state}, core=build_core())

# seed the base with a monolayer (each cell's internal state is drawn from a
# steadily growing lineage, so cells start at random points of their cycle)
world = sim.state["simbiotics"]["instance"].world
rng = np.random.default_rng(SEED)
n_side = int(np.ceil(np.sqrt(N_START)))
g = np.linspace(LO[0] + R, -LO[0] - R, n_side)
spots = [(x, z) for x in g for z in g]
for k in rng.permutation(len(spots))[:N_START]:
    x, z = spots[k] + rng.normal(0, 0.05, 2)
    world.spawn_at("ecoli", (float(x), LO[1] + R, float(z)))
sim.run(INTERVAL)


# ---- run and record ---------------------------------------------------------------
def snapshot(s):
    pos = np.asarray(s["agent_positions"], dtype=float).reshape(-1, 3)
    ids = [str(i) for i in s["agent_ids"]]
    ro = s["cell_readouts"]
    look = {cid: k for k, cid in enumerate(ro.get("ids", []))}
    pick = lambda name: np.array([ro[name][look[c]] if c in look else np.nan for c in ids])
    top = colony_top(pos, s["agent_radii"], LO, H, SHAPE, smooth=1)
    return dict(pos=pos, depth=depth_below_top(pos, top, LO, H), lam=pick("growth_rate"),
                phi=pick("phi_R"), mass=pick("dry_mass"), field=s["nutrient"].copy())


records, snaps = [], []
t0, next_record = time.time(), 0.0
while True:
    s = sim.state["stores"]
    t = float(world.time())
    if t >= next_record - 1e-9:
        sn = snapshot(s)
        surf, inner = sn["depth"] <= SURFACE_DEPTH, sn["depth"] > INTERIOR_DEPTH
        m = lambda v, sel: float(np.nanmean(v[sel])) if sel.any() else np.nan
        records.append((t, len(sn["pos"]), s["nutrient_total"], m(sn["lam"], surf), m(sn["lam"], inner),
                        m(sn["phi"], surf), m(sn["phi"], inner), m(sn["mass"], surf), m(sn["mass"], inner)))
        snaps.append((t, sn))
        r = records[-1]
        print(f"t = {t/3600:4.2f} h  cells = {r[1]:4d}  glucose left = {r[2]/(S0*np.prod(BOX)):5.1%}  "
              f"growth surface/interior = {r[3]*3600:.2f}/{r[4]*3600:.2f} 1/h  "
              f"phi_R = {r[5]:.2f}/{r[6]:.2f}  (wall {time.time()-t0:.0f} s)", flush=True)
        next_record += RECORD_EVERY
    if t >= T_END - 1e-9:
        break
    sim.run(INTERVAL)

# ---- plots ---------------------------------------------------------------------------
out = pathlib.Path(__file__).resolve().parent / "figures"
out.mkdir(exist_ok=True)
with open(out / "wholecell_colony.pkl", "wb") as fh:      # raw records, to replot without rerunning
    pickle.dump({"records": records, "snapshots": snaps}, fh)
rec = np.array(records, dtype=float)
th = rec[:, 0] / 3600
OR, BL = "tab:orange", "tab:blue"
fig, ax = plt.subplots(2, 3, figsize=(17, 9.5))

a = ax[0, 0]
a.plot(th, rec[:, 1], "k-", lw=2)
a.set_xlabel("time (h)"); a.set_ylabel("number of bacteria"); a.set_title("(a) population")
a2 = a.twinx()
a2.plot(th, rec[:, 2] / (S0 * np.prod(BOX)) * 100, color="tab:green", ls="--")
a2.set_ylabel("glucose left in the box (%)", color="tab:green"); a2.set_ylim(0, 105)

a = ax[0, 1]
a.plot(th, rec[:, 3] * 3600, color=OR, lw=2, label=f"surface (depth < {SURFACE_DEPTH:g} um)")
a.plot(th, rec[:, 4] * 3600, color=BL, lw=2, label=f"interior (depth > {INTERIOR_DEPTH:g} um)")
a.set_xlabel("time (h)"); a.set_ylabel(r"growth rate $\lambda$ (1/h)")
a.set_title("(b) external vs internal growth rate (whole-cell model)"); a.legend(fontsize=8); a.set_ylim(0, None)

a = ax[0, 2]
a.plot(th, rec[:, 5], color=OR, lw=2, label="surface")
a.plot(th, rec[:, 6], color=BL, lw=2, label="interior")
a.set_xlabel("time (h)"); a.set_ylabel(r"ribosomal proteome fraction $\phi_R$")
a.set_title("(c) internal state: ribosome content"); a.legend(fontsize=8)

pick = np.unique(np.linspace(len(snaps) // 4, len(snaps) - 1, 4).astype(int))
cols = plt.cm.viridis(np.linspace(0, 0.9, len(pick)))
a = ax[1, 0]
for i, c in zip(pick, cols):
    ts, sn = snaps[i]
    a.scatter(sn["depth"], sn["lam"] * 3600, s=4, color=c, alpha=0.35, label=f"{ts/3600:.1f} h")
a.set_xlabel("depth below the colony surface (um)"); a.set_ylabel(r"$\lambda$ (1/h)")
a.set_title("(d) growth rate vs depth"); a.legend(fontsize=8, markerscale=3)

a = ax[1, 1]   # the growth law, emerging cell by cell in space
ts, sn = snaps[pick[1]] if len(pick) > 1 else snaps[-1]
sc = a.scatter(sn["lam"] * 3600, sn["phi"], c=sn["depth"], s=10, cmap="viridis_r")
fig.colorbar(sc, ax=a, label="depth (um)")
a.set_xlabel(r"growth rate $\lambda$ (1/h)"); a.set_ylabel(r"$\phi_R$")
a.set_title(f"(e) growth law across the colony, t = {ts/3600:.1f} h")

a = ax[1, 2]
a.plot(th, rec[:, 7], color=OR, lw=2, label="surface")
a.plot(th, rec[:, 8], color=BL, lw=2, label="interior")
a.set_xlabel("time (h)"); a.set_ylabel("mean dry mass per cell (fg)")
a.set_title("(f) cell size: starved cells divide smaller"); a.legend(fontsize=8)
fig.tight_layout()
fig.savefig(out / "wholecell_colony.png", dpi=140)
print("saved", out / "wholecell_colony.png")

ymax = max(10.0, 1.4 * (snaps[-1][1]["pos"][:, 1] - LO[1]).max())
lam_max = np.nanmax(rec[:, 3]) * 3600
frames = [go.Frame(name=f"{ts/60:.0f}", data=[go.Scatter3d(
    x=sn["pos"][:, 0], y=sn["pos"][:, 1] - LO[1], z=sn["pos"][:, 2], mode="markers",
    marker=dict(size=5, color=sn["lam"] * 3600, cmin=0, cmax=lam_max, colorscale="Inferno",
                colorbar=dict(title="growth (1/h)")))],
    layout=go.Layout(title=f"t = {ts/3600:.2f} h   cells: {len(sn['pos'])}")) for ts, sn in snaps]
fig3 = go.Figure(data=frames[0].data, frames=frames)
fig3.update_layout(
    title=frames[0].layout.title.text,
    scene=dict(xaxis=dict(range=[LO[0], -LO[0]], title="x (um)"), yaxis=dict(range=[0, ymax], title="height y (um)"),
               zaxis=dict(range=[LO[2], -LO[2]], title="z (um)"), aspectmode="data",
               camera=dict(up=dict(x=0, y=1, z=0), eye=dict(x=1.6, y=0.7, z=1.6))),
    updatemenus=[dict(type="buttons", x=0.05, y=0.05, buttons=[
        dict(label="Play", method="animate", args=[None, dict(frame=dict(duration=200, redraw=True), fromcurrent=True)]),
        dict(label="Pause", method="animate", args=[[None], dict(frame=dict(duration=0, redraw=False), mode="immediate")])])],
    sliders=[dict(active=0, currentvalue=dict(prefix="t (min) = "), steps=[
        dict(label=f.name, method="animate", args=[[f.name], dict(frame=dict(duration=0, redraw=True), mode="immediate")])
        for f in frames])])
fig3.write_html(out / "wholecell_colony_3d.html", include_plotlyjs="cdn")
print("saved", out / "wholecell_colony_3d.html")
