"""Figure 8f, bottom row: top-down views of the first cell layer for DH5a, csrA
and pgaA biofilms. Runs one simulation per strain, saves each bottom layer to
figures/fig8f_<strain>.csv and draws figures/fig8f_bottom_row.png.

Usage: python fig8f.py [hours]        (default 4 h of biofilm growth)
"""
import csv
import pathlib
import sys
import time

import matplotlib
matplotlib.use("Agg")
import matplotlib.pyplot as plt
from matplotlib.collections import EllipseCollection

from viva_simbiotics.schema import load_world
from biofilm_model import STRAINS, biofilm_spec, bottom_layer

HOURS = float(sys.argv[1]) if len(sys.argv) > 1 else 4.0
OUT = pathlib.Path(__file__).resolve().parent / "figures"
OUT.mkdir(exist_ok=True)

layers = {}
for strain in STRAINS:
    world = load_world(biofilm_spec(strain))
    t0 = time.time()
    while world.time() < HOURS * 3600:
        world.run_until(world.time() + 1800.0)            # report every 30 simulated minutes
        print(f"{strain}: {world.time() / 3600:4.1f} h  cells = {world.population():6d}  "
              f"bottom layer = {len(bottom_layer(world)):5d}  wall = {time.time() - t0:5.0f} s", flush=True)
    layers[strain] = bottom_layer(world)
    with open(OUT / f"fig8f_{strain}.csv", "w", newline="") as f:
        csv.writer(f).writerows([("x_um", "z_um"), *layers[strain]])

lo, hi = world.bounds()
fig, axes = plt.subplots(1, 3, figsize=(10.5, 3.9), facecolor="black")
for ax, (strain, cells) in zip(axes, layers.items()):
    ax.set_facecolor("black")
    if cells:                                             # one 1 um disc per cell, drawn to scale
        ax.add_collection(EllipseCollection(
            widths=1.0, heights=1.0, angles=0, units="xy", offsets=cells,
            transOffset=ax.transData, facecolors="#39d353", alpha=0.9))
    ax.set(xlim=(lo[0], hi[0]), ylim=(lo[2], hi[2]), aspect="equal", xticks=[], yticks=[])
    coverage = 100 * len(cells) * 0.785 / ((hi[0] - lo[0]) * (hi[2] - lo[2]))
    ax.set_title(f"{strain}  ({coverage:.0f}% of the floor)", color="white", fontsize=11)
fig.suptitle(f"Simulated biofilm bottom layer after {HOURS:g} h (cf. Naylor et al. 2017, Fig. 8f)",
             color="white", fontsize=12)
fig.tight_layout()
fig.savefig(OUT / "fig8f_bottom_row.png", dpi=150, facecolor="black")
print("saved", OUT / "fig8f_bottom_row.png")
