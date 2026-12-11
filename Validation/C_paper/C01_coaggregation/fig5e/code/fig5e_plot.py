"""Overlay the port's proxy OD on the digitized Naylor Fig 5(e) magenta curves.

Both sides are normalised by their shared t = 0 value, so the comparison is of
the decay aggregation produces, not of two optical-density scales that are not
the same quantity.
"""
import numpy as np, pathlib, matplotlib
matplotlib.use("Agg")
import matplotlib.pyplot as plt

S = pathlib.Path("/private/tmp/claude-501/-Users-sabyasachisutradhar-Projects-AgmonLab-viva-simbiotics/2741ba17-86c7-4cce-941b-0a2226b8eb97/scratchpad")
plt.rcParams.update({"svg.fonttype": "none",
    "font.family": ["Arial", "Liberation Sans", "Helvetica", "DejaVu Sans"],
    "font.size": 12, "axes.labelsize": 12, "axes.titlesize": 12,
    "xtick.direction": "in", "ytick.direction": "in",
    "xtick.top": True, "ytick.right": True, "axes.linewidth": 0.9})

# (digitized name, simulation file, marker, colour, label for the fitted constant)
CASES = [("S. gordonii",           "fit_gordonii_k4_ks60",  "o", "#1f77b4", "KE = 4.0"),
         ("A. oris",               "final_oris_k4.7",    "s", "#d62728", "KE = 4.7"),
         ("S. gordonii + A. oris", "final_mixed_ks2.5",  "^", "#2ca02c", "KE 4.0/4.7, KS = 2.5")]

dig = np.genfromtxt(S / "fig5e_digitized.csv", delimiter=",", names=True,
                    dtype=None, encoding="utf-8")

fig, (ax, axr) = plt.subplots(1, 2, figsize=(13, 5.3),
                              gridspec_kw={"width_ratios": [1.3, 1]})
labels, paper_drop, port_drop = [], [], []
for name, fname, mk, col, ktxt in CASES:
    m = dig["curve"] == name
    ax.plot(dig["t_min"][m], dig["od_norm"][m], "--", color=col, lw=1.7,
            marker=mk, markevery=14, ms=7, mfc="none",
            label=f"{name} - paper (digitized)")
    labels.append(name.replace(" + ", "\n+ "))
    paper_drop.append(1.0 - dig["od_norm"][m][-1])
    p = S / f"{fname}.csv"
    if p.exists():
        a = np.genfromtxt(p, delimiter=",", names=True)
        if a.size > 1:
            ax.plot(a["t_min"], a["od_norm"], "-", color=col, lw=2.2,
                    label=f"{name} - port ({ktxt})")
            port_drop.append(1.0 - a["od_norm"][-1])
        else: port_drop.append(np.nan)
    else: port_drop.append(np.nan)

ax.set_xlabel("time (minutes)")
ax.set_ylabel("optical density, normalised to max = 1")
ax.set_xlim(0, 300); ax.set_ylim(0, 1.02)
ax.set_title("Naylor Fig 5(e), 4.0x density: paper vs Rust port")
ax.grid(alpha=0.3); ax.legend(fontsize=8.5, frameon=False, loc="lower left")

x = np.arange(3); wdt = 0.36
axr.bar(x - wdt/2, paper_drop, wdt, label="paper", color="#999999")
axr.bar(x + wdt/2, port_drop, wdt, label="port", color="#4c72b0")
axr.set_xticks(x); axr.set_xticklabels(labels, fontsize=10)
axr.set_ylabel("fractional OD drop by 300 min")
axr.set_title("total aggregation"); axr.legend(frameon=False)
axr.grid(axis="y", alpha=0.3)
fig.tight_layout()
for ext in ("svg", "png"):
    fig.savefig(S / f"fig5e_comparison.{ext}", dpi=200, bbox_inches="tight")
for lbl, a, b in zip(labels, paper_drop, port_drop):
    print(f"{lbl.replace(chr(10),' '):24s} paper drop {a:.3f}   port drop {b:.3f}")
print("wrote", S / "fig5e_comparison.svg")
