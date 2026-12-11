"""Figure 6(a,b) analogue, single species: well-mixed start vs aggregates at 4 h.

Top row mirrors the paper's 6(a)/(b) (3D views of the whole domain), bottom row
its 6(e)/(f) (2D projections of a cross section). Cross-section cells are
coloured by the aggregate they belong to, so aggregate sizes are legible.
"""
import numpy as np, pathlib, matplotlib
matplotlib.use("Agg")
import matplotlib.pyplot as plt

S = pathlib.Path("/private/tmp/claude-501/-Users-sabyasachisutradhar-Projects-AgmonLab-viva-simbiotics/2741ba17-86c7-4cce-941b-0a2226b8eb97/scratchpad")
plt.rcParams.update({"svg.fonttype": "none",
    "font.family": ["Arial", "Helvetica", "DejaVu Sans"], "font.size": 11})
GREEN = "#2E9B33"
SLAB = 6.0

d = np.load(S / "fig6_snap.npz")
box, ke = float(d["box"]), float(d["ke"])
ser = np.genfromtxt(S / "fig6_series.csv", delimiter=",", names=True)

fig = plt.figure(figsize=(11.5, 11.0))
gs = fig.add_gridspec(2, 2, height_ratios=[1.32, 1.0], hspace=0.07, wspace=0.10)

def pt_area(ax_in_inches):
    return (72.0 * ax_in_inches / box) ** 2        # one 1 um cell, true size

for col, (when, lab, sub) in enumerate(
        ((0, "t = 0: well-mixed population", "(a)"),
         (1, "t = 4 h: uniformly distributed aggregates", "(b)"))):
    p = d[f"pos{when}"]
    ax = fig.add_subplot(gs[0, col], projection="3d")
    ax.scatter(p[:, 0], p[:, 2], p[:, 1], s=pt_area(3.5), c=GREEN,
               depthshade=True, edgecolors="none", alpha=0.92)
    for setter in (ax.set_xlim, ax.set_ylim, ax.set_zlim):
        setter(p.min() if False else -box / 2, box / 2)
    ax.set_box_aspect((1, 1, 1))
    ax.set_xticks([]); ax.set_yticks([]); ax.set_zticks([])
    ax.set_title(f"{sub}  {lab}", fontsize=11.5, pad=-2)
    ax.view_init(elev=16, azim=-58)
    for pane in (ax.xaxis, ax.yaxis, ax.zaxis):
        pane.pane.set_edgecolor("0.8"); pane.pane.set_alpha(0.08)

    cs = d[f"csize{when}"]
    m = np.abs(p[:, 2]) < SLAB / 2
    axc = fig.add_subplot(gs[1, col])
    if when == 0:
        axc.scatter(p[m, 0], p[m, 1], s=pt_area(4.6), c=GREEN,
                    edgecolors="none", alpha=0.9)
    else:
        sc = axc.scatter(p[m, 0], p[m, 1], s=pt_area(4.6), c=cs[m],
                         cmap="viridis", vmin=1, vmax=cs.max(),
                         edgecolors="none", alpha=0.95)
        cb = fig.colorbar(sc, ax=axc, fraction=0.046, pad=0.02)
        cb.set_label("cells in this aggregate", fontsize=9.5)
    axc.set_xlim(-box / 2, box / 2); axc.set_ylim(-box / 2, box / 2)
    axc.set_aspect("equal")
    axc.set_xlabel("x (um)")
    if col == 0:
        axc.set_ylabel("y (um)")
    axc.set_title(f"({'e' if when == 0 else 'f'})  cross section, {SLAB:.0f} um slab",
                  fontsize=10.5)

big = int(ser["max_cluster"][-1])
fig.suptitle(
    "Single-species nonspecific aggregation, Naylor Fig 6(a,b) analogue\n"
    f"Table 3 parameters, KE = {ke:.0f}, 4.0x density, {len(d['pos0'])} cells in a "
    f"{box:.0f} um cube   |   OD {float(d['od0']):.3f} -> {float(d['od1']):.3f}, "
    f"100% of cells in aggregates, largest {big}",
    fontsize=12, y=0.965)
fig.tight_layout(rect=[0, 0, 1, 0.945])
for ext in ("svg", "png"):
    fig.savefig(S / f"fig6_single_species.{ext}", dpi=170, bbox_inches="tight")
print("wrote", S / "fig6_single_species.svg")
