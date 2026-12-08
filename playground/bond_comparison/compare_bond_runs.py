"""Compare the four 8 h agar-colony runs of 2026-12-08.

GOAL
    Show how the number of cell-cell bonds a rod may hold changes the colony,
    within each model mode:
      base (biofilm_bacillus_EndBonds_vivarium.py, Java Simbiotics):
          MAX_CELL_BONDS 4 and 8 (substrate bonds counted inside), MAX_SURFACE_BONDS 2
      updated (biofilm_bacillus_SiteBonds_vivarium.py, overdamped dynamics,
          true capsule volume): 3 sites x 1 slot and 3 sites x 3 slots
    Everything else is the same within a mode (same script, same seed).

METHOD
    Read each run's data/history.csv and plot, against time: rods, footprint
    area, mean top height, cell-cell bonds per rod, substrate bonds per rod,
    and rods per um^2 of footprint. Writes compare_bond_runs.svg/.png and
    summary.csv next to this script.

Run: ../.venv/bin/python bond_comparison/compare_bond_runs.py   (from playground/)
"""
from pathlib import Path

import matplotlib
matplotlib.use("Agg")
import matplotlib.pyplot as plt
import pandas as pd

HERE = Path(__file__).resolve().parent
PG = HERE.parent
RUNS = [
    ("base, 4 bonds/cell", "Simbiotics_maxbonds4", "#1f77b4", "--"),
    ("base, 8 bonds/cell", "Simbiotics_maxbonds8", "#1f77b4", "-"),
    ("updated, 3 sites x 1 slot", "sitebonds_ridges_vivarium_3x1", "#d62728", "--"),
    ("updated, 3 sites x 3 slots", "sitebonds_ridges_vivarium_3x3", "#d62728", "-"),
]
plt.rcParams["svg.fonttype"] = "none"

hist = {lab: pd.read_csv(PG / d / "data" / "history.csv", comment="#") for lab, d, *_ in RUNS}
panels = [
    ("rods", lambda h: h.rods, "rods", True),
    ("footprint area (um$^2$)", lambda h: h.footprint_area, "area", True),
    ("mean top height (um)", lambda h: h.height_mean_top, "h_top", False),
    ("cell-cell bonds per rod", lambda h: h.cell_bonds / h.rods, "cb", False),
    ("substrate bonds per rod", lambda h: h.substrate_bonds / h.rods, "sb", False),
    ("rods per um$^2$ of footprint", lambda h: h.rods / h.footprint_area, "dens", False),
]
fig, axs = plt.subplots(2, 3, figsize=(13, 7.5))
for ax, (ylab, fn, _k, logy) in zip(axs.flat, panels):
    for lab, _d, col, ls in RUNS:
        h = hist[lab]
        ax.plot(h.t_h, fn(h), ls, color=col, label=lab)
    ax.set_xlabel("time (h)")
    ax.set_ylabel(ylab)
    if logy:
        ax.set_yscale("log")
axs[0, 0].legend(fontsize=8)
fig.suptitle("Agar colony, 8 h: bond limit within each mode (same seed and parameters within a mode)")
fig.tight_layout()
fig.savefig(HERE / "compare_bond_runs.svg")
fig.savefig(HERE / "compare_bond_runs.png", dpi=130)

rows = []
for lab, *_ in RUNS:
    h = hist[lab]
    for t in (2, 4, 6, 8):
        r = h.iloc[(h.t_h - t).abs().argmin()]
        rows.append(dict(run=lab, t_h=round(r.t_h, 2), rods=int(r.rods),
                         footprint_um2=round(r.footprint_area), height_max_um=round(r.height_max, 1),
                         height_mean_top_um=round(r.height_mean_top, 2),
                         radius_p95_um=round(r.radius_p95, 1),
                         cell_bonds_per_rod=round(r.cell_bonds / r.rods, 2),
                         substrate_bonds_per_rod=round(r.substrate_bonds / r.rods, 2),
                         rods_per_um2=round(r.rods / r.footprint_area, 2), S=round(r.S, 3)))
pd.DataFrame(rows).to_csv(HERE / "summary.csv", index=False)
print(pd.DataFrame(rows).to_string(index=False))
