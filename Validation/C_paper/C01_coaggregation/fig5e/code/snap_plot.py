"""Start and end snapshots of the Fig 5(e) coaggregation runs, all three cases.

Side view of the full 24 x 182 x 24 um column projected onto x-y, the same
projection the virtual spectrophotometer integrates along z: what the eye sees
here is what the OD proxy measures. The bottom row zooms on the sediment.
"""
import numpy as np, pathlib, matplotlib
matplotlib.use("Agg")
import matplotlib.pyplot as plt
from matplotlib.collections import EllipseCollection

S = pathlib.Path("/private/tmp/claude-501/-Users-sabyasachisutradhar-Projects-AgmonLab-viva-simbiotics/2741ba17-86c7-4cce-941b-0a2226b8eb97/scratchpad")
plt.rcParams.update({"svg.fonttype": "none",
    "font.family": ["Arial", "Helvetica", "DejaVu Sans"], "font.size": 11,
    "axes.linewidth": 0.9, "xtick.direction": "in", "ytick.direction": "in"})

SPC = {0: ("#2E9B33", "S. gordonii"), 1: ("#D83A3A", "A. oris")}   # global indices
CASES = [("gordonii", "S. gordonii"), ("oris", "A. oris"),
         ("mixed", "S. gordonii + A. oris")]
ZOOM = 26.0

def draw(ax, pos, spc):
    for si, (c, _) in SPC.items():
        m = spc == si
        if m.any():
            ax.add_collection(EllipseCollection(
                widths=np.ones(m.sum()), heights=np.ones(m.sum()),
                angles=np.zeros(m.sum()), units="xy",
                offsets=np.column_stack([pos[m, 0], pos[m, 1]]),
                transOffset=ax.transData, facecolors=c, edgecolors="none", alpha=0.75))

fig = plt.figure(figsize=(10.5, 13.5))
gs = fig.add_gridspec(2, 3, height_ratios=[3.05, 1.0], hspace=0.16, wspace=0.28)
for col, (tag, title) in enumerate(CASES):
    d = np.load(S / f"snap_{tag}.npz")
    xz, y = float(d["box"][0]), float(d["box"][1])
    od0, od1 = float(d["od0"]), float(d["od1"])

    inner = gs[0, col].subgridspec(1, 2, wspace=0.08)
    for k, (when, lab, od) in enumerate((("0", "t = 0", od0),
                                         ("1", "t = 300 min", od1))):
        ax = fig.add_subplot(inner[0, k])
        draw(ax, d[f"pos{when}"], d[f"spc{when}"])
        ax.set_xlim(-xz / 2, xz / 2); ax.set_ylim(-y / 2, y / 2)
        ax.set_aspect("equal"); ax.set_xticks([])
        note = f"OD {od:.4f}" if when == "0" else \
               f"OD {od:.4f}\n{(1 - od1 / od0) * 100:.0f}% down"
        ax.set_title(lab, fontsize=10.5, pad=5)
        ax.text(0.5, 0.008, note, transform=ax.transAxes, ha="center",
                va="bottom", fontsize=8.5,
                bbox=dict(fc="white", ec="0.7", alpha=0.92, pad=2.0))
        if k == 0 and col == 0:
            ax.set_ylabel("y (um), gravity downward")
        elif k == 1:
            ax.set_yticklabels([])
        if k == 0:
            ax.text(0.5, 1.085, title, transform=ax.transAxes, ha="left",
                    fontsize=12, fontweight="bold")

    axz = fig.add_subplot(gs[1, col])
    draw(axz, d["pos1"], d["spc1"])
    axz.set_xlim(-xz / 2, xz / 2); axz.set_ylim(-y / 2, -y / 2 + ZOOM)
    axz.set_aspect("equal")
    axz.set_xlabel("x (um)")
    nb = int(d["bonds1"])
    axz.set_title(f"sediment, bottom {ZOOM:.0f} um" +
                  (f"   ({nb} bonds)" if nb else ""), fontsize=10)
    if col == 0:
        axz.set_ylabel("y (um)")

fig.suptitle("Naylor Fig 5(e) conditions, 4.0x density, 696 cells per case:\n"
             "at the scripts' gravity 0.1 the population sediments completely by 300 min",
             fontsize=12.5, y=0.985)
fig.tight_layout(rect=[0, 0, 1, 0.965])
for ext in ("svg", "png"):
    fig.savefig(S / f"fig5e_snapshots.{ext}", dpi=165, bbox_inches="tight")
print("wrote", S / "fig5e_snapshots.svg")
