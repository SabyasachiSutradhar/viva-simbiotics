"""Plot the Figure 9 reproduction from data/*.csv (written by run_sweep.py).

Outputs (charts/):
  fig9_reproduction.png   - the paper's layout: 3 density panels, simulated time
                            (log h) vs execution time, one line per model.
  throughput_vs_paper.png - throughput (cell-steps/s) of this Rust port vs the
                            Java original, both on 2 cores, per model.
  comparison.csv          - the numbers behind the second chart.
"""
from __future__ import annotations

import csv
import json
import pathlib

import matplotlib

matplotlib.use("Agg")
import matplotlib.pyplot as plt  # noqa: E402

HERE = pathlib.Path(__file__).resolve().parent
DATA = HERE / "data"
CHARTS = HERE / "charts"
TIME_STEP = 0.1  # s, from the BETA_both models

PANELS = {
    "a": [(2500, 3907), (3750, 13186), (5000, 31250), (6250, 61035), (7500, 74074), (8750, 117627), (10000, 250000)],
    "b": [(2500, 7813), (3750, 26372), (5000, 62500), (6250, 122070), (7500, 148148), (8750, 235254), (10000, 500000)],
    "c": [(2500, 15625), (3750, 52744), (5000, 125000), (6250, 244140), (7500, 296296), (8750, 470508), (10000, 1000000)],
}
TITLES = {
    "a": "(a) 2.5×10⁵ cells/mL*",
    "b": "(b) 5×10⁵ cells/mL",
    "c": "(c) 1×10⁶ cells/mL",
}
# Ordinal blue ramp (light -> dark = fewer -> more cells), dataviz reference palette.
RAMP = ["#86b6ef", "#6da7ec", "#3987e5", "#2a78d6", "#1c5cab", "#184f95", "#0d366b"]
SURFACE, INK, INK2, GRID = "#fcfcfb", "#0b0b0b", "#52514e", "#e4e3df"
JAVA, RUST = "#eb6834", "#2a78d6"  # categorical slots 2 and 1


def read(x, c):
    p = DATA / f"x{x}_c{c}.csv"
    rows = list(csv.DictReader(p.open()))
    t = [float(r["execution_time_s"]) for r in rows]
    s = [float(r["world_time_s"]) for r in rows]
    return t, s


def style(ax):
    ax.set_facecolor(SURFACE)
    for side in ("top", "right"):
        ax.spines[side].set_visible(False)
    for side in ("left", "bottom"):
        ax.spines[side].set_color(INK2)
        ax.spines[side].set_linewidth(0.8)
    ax.tick_params(colors=INK2, labelsize=9)
    ax.grid(True, which="major", color=GRID, linewidth=0.8)
    ax.set_axisbelow(True)


def fig_reproduction():
    fig, axes = plt.subplots(1, 3, figsize=(15, 6.6), sharey=True, facecolor=SURFACE)
    for ax, (panel, models) in zip(axes, PANELS.items()):
        style(ax)
        for k, (x, c) in enumerate(models):
            if not (DATA / f"x{x}_c{c}.csv").exists():
                continue
            t, s = read(x, c)
            tm = [v / 60.0 for v in t[1:]]
            sh = [v / 3600.0 for v in s[1:]]
            ax.plot(tm, sh, color=RAMP[k], lw=2, label=f"X={x}, C={c:,}")
        ax.set_yscale("log")
        ax.set_title(TITLES[panel], color=INK, fontsize=11, loc="left")
        ax.set_xlabel("Execution time (minutes)", color=INK2)
        ax.set_xlim(0, None)
        # 7 series: legend only (no end labels - the X=6250/7500 curves overlap),
        # placed under the panel so it never covers data.
        ax.legend(fontsize=8, frameon=False, loc="upper left", bbox_to_anchor=(0, -0.16),
                  ncol=2, labelcolor=INK2, handlelength=1.6, columnspacing=1.2)
    axes[0].set_ylabel("Simulated time (hours)", color=INK2)
    fig.suptitle("Figure 9 reproduced with the Rust port of Simbiotics (2 threads)",
                 color=INK, fontsize=13, x=0.01, ha="left")
    fig.text(0.01, 0.005,
             "Spheres (1 µm) under Brownian mixing (2.4), friction (2) and spring collisions; TIME_STEP 0.1 s. "
             "Panel labels give the density the 21 BETA_both models actually encode "
             "(*paper caption says 1.25×10⁵ for (a); X=7500/8750 models sit ~30% lower in every panel).",
             fontsize=8, color=INK2)
    fig.tight_layout(rect=(0, 0.03, 1, 0.95))
    CHARTS.mkdir(exist_ok=True)
    fig.savefig(CHARTS / "fig9_reproduction.png", dpi=150, facecolor=SURFACE)
    plt.close(fig)


def fig_throughput():
    paper = json.loads((DATA / "paper_digitized.json").read_text())["simulated_hours_at_20h"]
    rows = []
    for panel, models in PANELS.items():
        for x, c in models:
            key = f"x{x}_c{c}"
            if not (DATA / f"{key}.csv").exists():
                continue
            t, s = read(x, c)
            rust = c * (s[-1] / TIME_STEP) / t[-1]
            java = c * (paper[key] * 3600 / TIME_STEP) / (20 * 3600)
            rows.append({"panel": panel, "X_um": x, "cells": c,
                         "java_cell_steps_per_s": round(java), "rust_cell_steps_per_s": round(rust),
                         "speedup": round(rust / java, 1),
                         "java_sim_h_in_20h": paper[key],
                         "rust_sim_h_in_20h_projected": round(rust * 20 * 3600 * TIME_STEP / c / 3600, 1)})
    with (CHARTS / "comparison.csv").open("w", newline="") as f:
        w = csv.DictWriter(f, fieldnames=list(rows[0]))
        w.writeheader()
        w.writerows(rows)

    fig, ax = plt.subplots(figsize=(8, 5), facecolor=SURFACE)
    style(ax)
    cs = [r["cells"] for r in rows]
    ax.scatter(cs, [r["java_cell_steps_per_s"] for r in rows], s=46, color=JAVA,
               edgecolor=SURFACE, linewidth=1.5, label="Java Simbiotics (digitised from Fig. 9)", zorder=3)
    ax.scatter(cs, [r["rust_cell_steps_per_s"] for r in rows], s=46, color=RUST,
               edgecolor=SURFACE, linewidth=1.5, label="Rust port (measured)", zorder=3)
    ax.set_xscale("log")
    ax.set_yscale("log")
    ax.set_xlabel("Cells in the model (C)", color=INK2)
    ax.set_ylabel("Throughput (cell-steps per second)", color=INK2)
    med = sorted(r["speedup"] for r in rows)[len(rows) // 2]
    ax.set_title(f"Same models, same core count: the port runs {med:g}× faster (median)",
                 color=INK, fontsize=12, loc="left")
    ax.legend(frameon=False, fontsize=9, labelcolor=INK2, loc="center right")
    fig.tight_layout()
    fig.savefig(CHARTS / "throughput_vs_paper.png", dpi=150, facecolor=SURFACE)
    plt.close(fig)
    return rows


if __name__ == "__main__":
    fig_reproduction()
    rows = fig_throughput()
    for r in rows:
        print(r)
