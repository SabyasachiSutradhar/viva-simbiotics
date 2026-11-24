"""Parameter scan over cell-cell attraction and substrate-bond extension.

Runs biofilm_bacillus_ForceField.py once per (CELL_SPRING_K, SUB_EXTENSION)
pair, unchanged except for those two parameters, and saves one top-view .mp4
per run:

  forcefield/scan/animations/bacillus_top_K<k>_ext<e>.mp4
      rods coloured by height above the agar (alpha ROD_ALPHA) over the
      nutrient heatmap S(x, z)

CELL_SPRING_K is the strength of the harmonic rod-rod attraction field
(`rod_harmonic_adhesion`, k = K * e); SUB_EXTENSION is the breaking stretch of
the substrate bonds. Every frame is labelled with both values. Each run's
colony.npz and figures go to forcefield/scan/data/<tag>/ and
forcefield/scan/figures/<tag>/, so the main script's own outputs are not
overwritten.

Usage (from this folder or the repo root)
    python scan_adhesion.py              # the whole grid, MAX_PARALLEL at a time
    python scan_adhesion.py 0.1 0.5      # one pair only: CELL_SPRING_K SUB_EXTENSION
Each run's log goes to forcefield/scan/logs/<tag>.log.
"""
from __future__ import annotations

import itertools
import os
import pathlib
import subprocess
import sys
import time

import numpy as np

HERE = pathlib.Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))            # so the model module imports from here
SCAN = HERE / "forcefield" / "scan"

K_VALUES = [0.01, 0.1, 1.0]   # CELL_SPRING_K (the model's default is 0.1)
EXT_VALUES = [0.1, 0.5, 0.9]  # SUB_EXTENSION
ROD_ALPHA = 0.8          # rod opacity
MAX_PARALLEL = 4         # runs at once (each world uses 2 threads; 8 cores)


def tag(k: float, ext: float) -> str:
    return f"K{k:g}_ext{ext:g}"


def run_one(k: float, ext: float):
    import biofilm_bacillus_ForceField as sim
    import matplotlib.pyplot as plt
    from matplotlib import animation
    from matplotlib.collections import LineCollection

    name = tag(k, ext)
    label = f"CELL_SPRING_K = {k:g}    SUB_EXTENSION = {ext:g}"
    # both are read by model() when the world is built
    sim.CELL_SPRING_K = k
    sim.SUB_EXTENSION = ext
    sim.DATA = SCAN / "data" / name
    sim.FIGS = SCAN / "figures" / name
    sim.ANIM = SCAN / "animations"
    for d in (sim.DATA, sim.FIGS, sim.ANIM):
        d.mkdir(parents=True, exist_ok=True)

    def animate(frames, y_floor, nut_frames, nut_half):
        """Height-coloured top view over the nutrient heatmap, mp4 only,
        alpha ROD_ALPHA, labelled with the scan parameters."""
        lim = max(np.abs(np.r_[frames[-1][1][:, [0, 2]],
                               frames[-1][2][:, [0, 2]]]).max() * 1.06, 10.0)
        hmax = max(float((0.5 * (a[:, 1] + b[:, 1])).max())
                   for _, a, b in frames)
        hmax = max(hmax - y_floor, 1e-6)

        fig, ax = plt.subplots(figsize=(7.6, 6.0))
        nut = ax.imshow(nut_frames[0], origin="lower", cmap="YlGn",
                        vmin=0.0, vmax=sim.N0, interpolation="nearest",
                        zorder=0,
                        extent=(-nut_half, nut_half, -nut_half, nut_half))
        ax.set_xlim(-lim, lim); ax.set_ylim(-lim, lim); ax.set_aspect("equal")
        ax.set_xlabel(r"$x$ ($\mu$m)"); ax.set_ylabel(r"$z$ ($\mu$m)")
        lc = LineCollection([], cmap="magma", norm=plt.Normalize(0.0, hmax),
                            alpha=ROD_ALPHA, capstyle="round", zorder=2)
        ax.add_collection(lc)
        fig.colorbar(lc, ax=ax, label=r"height above agar ($\mu$m)", pad=0.02)
        fig.colorbar(nut, ax=ax, label="nutrient left in the agar, $S$",
                     pad=0.02)
        # placeholder text so tight_layout leaves room for the two-line title
        title = ax.set_title(f"{label}\nt = 0.00 h    0 rods")
        fig.tight_layout()

        # rods at their true width (2 R_ROD), converted to points
        fig.canvas.draw()
        ax_w_in = ax.get_window_extent().width / fig.dpi
        points_per_um = (ax_w_in * 72.0) / (2 * lim)
        lc.set_linewidth(max(2 * sim.R_ROD * points_per_um, 0.35))

        def update(i):
            t, a, b = frames[i]
            segs = np.stack([np.c_[a[:, 0], a[:, 2]],
                             np.c_[b[:, 0], b[:, 2]]], axis=1)
            height = 0.5 * (a[:, 1] + b[:, 1]) - y_floor
            order = np.argsort(height)      # tall rods drawn last, on top
            lc.set_segments(segs[order])
            lc.set_array(height[order])
            nut.set_data(nut_frames[i])
            title.set_text(f"{label}\nt = {t/3600:5.2f} h    {len(a)} rods")
            return nut, lc, title

        anim = animation.FuncAnimation(fig, update, frames=range(len(frames)),
                                       blit=False, interval=1000 / sim.ANIM_FPS)
        out = sim.ANIM / f"bacillus_top_{name}.mp4"
        anim.save(out, writer=animation.FFMpegWriter(
            fps=sim.ANIM_FPS, bitrate=3600,
            extra_args=["-preset", "veryfast", "-pix_fmt", "yuv420p"]))
        print(f"  animation -> {out}", flush=True)
        plt.close(fig)

    sim.animate = animate                  # run_colony looks it up at call time
    print(label, flush=True)
    sim.run_colony()


def main():
    if len(sys.argv) > 2:
        run_one(float(sys.argv[1]), float(sys.argv[2]))
        return

    logs = SCAN / "logs"
    logs.mkdir(parents=True, exist_ok=True)
    env = dict(os.environ)
    env["PYTHONPATH"] = (str(HERE.parent.parent) + os.pathsep
                         + env.get("PYTHONPATH", ""))
    t0 = time.time()
    queue = list(itertools.product(K_VALUES, EXT_VALUES))
    running = []

    def reap(block):
        for item in list(running):
            (k, ext), p, log = item
            if block or p.poll() is not None:
                p.wait()
                log.close()
                running.remove(item)
                print(f"finished {tag(k, ext)}  exit {p.returncode}  "
                      f"({(time.time()-t0)/60:.0f} min)", flush=True)
                if not block:
                    return True
        return False

    while queue or running:
        while queue and len(running) < MAX_PARALLEL:
            k, ext = queue.pop(0)
            logf = logs / f"{tag(k, ext)}.log"
            log = open(logf, "w")
            p = subprocess.Popen(
                [sys.executable, "-u", __file__, repr(k), repr(ext)],
                stdout=log, stderr=subprocess.STDOUT, env=env, cwd=HERE)
            print(f"started {tag(k, ext)}  (pid {p.pid}, log {logf})",
                  flush=True)
            running.append(((k, ext), p, log))
        if not reap(block=False):
            time.sleep(10)


if __name__ == "__main__":
    main()
