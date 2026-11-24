"""Plot the Figure 10 reproduction from data/{spheres,rods}.csv.

Outputs (charts/):
  fig10_reproduction.png - simulated time (log h) vs execution time, spheres
                           and rods, with the Java curves digitised from the
                           paper projected onto the same axes.
  comparison.csv         - throughput (cell-steps/s) of Rust vs Java.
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
SURFACE, INK, INK2, GRID = "#fcfcfb", "#0b0b0b", "#52514e", "#e4e3df"
COLOURS = {"spheres": "#2a78d6", "rods": "#eb6834"}


def read(kind):
    rows = list(csv.DictReader((DATA / f"{kind}.csv").open()))
    return [float(r["execution_time_s"]) for r in rows], [float(r["world_time_s"]) for r in rows]


def main():
    CHARTS.mkdir(exist_ok=True)
    paper = json.loads((DATA / "paper_digitized.json").read_text())
    cells = paper["cells"]
    dt = paper["time_step_s"]
    fig, axes = plt.subplots(1, 2, figsize=(11, 4.4), facecolor=SURFACE)
    rows = []
    for kind in ("spheres", "rods"):
        t, s = read(kind)
        # Rust: steady-state throughput from the last half of the run
        k = len(t) // 2
        rate = (s[-1] - s[k]) / (t[-1] - t[k])  # simulated s per wall s
        java_rate = (paper[kind]["sim_h"][-1] - paper[kind]["sim_h"][0]) / (paper[kind]["exec_h"][-1] - paper[kind]["exec_h"][0])
        rows.append({
            "kind": kind,
            "rust_sim_s_per_wall_s": round(rate, 3),
            "java_sim_s_per_wall_s": round(java_rate, 3),
            "rust_cell_steps_per_s": f"{rate / dt * cells:.3e}",
            "java_cell_steps_per_s": f"{java_rate / dt * cells:.3e}",
            "speedup": round(rate / java_rate, 2),
        })
        ax = axes[0]
        ax.plot([x / 3600 for x in t], [y / 3600 for y in s], color=COLOURS[kind], lw=2, label=f"{kind} - Rust (measured)")
        ax2 = axes[1]
        hours = [h for h in range(1, 21)]
        ax2.plot(hours, [rate * h for h in hours], color=COLOURS[kind], lw=2, label=f"{kind} - Rust (projected)")
        ax2.plot(paper[kind]["exec_h"], paper[kind]["sim_h"], "o--", color=COLOURS[kind], alpha=0.6, ms=4, label=f"{kind} - Java (paper)")
    for ax, title in zip(axes, ["Measured (Rust, 2 threads)", "Projected to the paper's 20 h budget"]):
        ax.set_facecolor(SURFACE)
        ax.set_yscale("log")
        ax.set_xlabel("Simulation execution time (hours)", color=INK2)
        ax.set_ylabel("Simulated time (hours)", color=INK2)
        ax.set_title(title, color=INK, fontsize=11)
        ax.grid(True, color=GRID, lw=0.8)
        for sp in ax.spines.values():
            sp.set_color(GRID)
        ax.tick_params(colors=INK2)
        ax.legend(frameon=False, fontsize=8)
    fig.suptitle("Figure 10: 100 000 spheres vs 100 000 rods", color=INK)
    fig.tight_layout()
    fig.savefig(CHARTS / "fig10_reproduction.png", dpi=150)
    with (CHARTS / "comparison.csv").open("w", newline="") as f:
        w = csv.DictWriter(f, fieldnames=list(rows[0].keys()))
        w.writeheader()
        w.writerows(rows)
    for r in rows:
        print(r)


if __name__ == "__main__":
    main()
