"""Spheres and rods in one box, saved as an animation (figures/step1_shapes_animation.gif).

Set the rod size with ROD_LENGTH and ROD_RADIUS below. The model is built from
them, and every frame shows the rod lengths measured from the simulation
(left: the cells, right: rod length over time), so the plot always reflects
what the engine actually did.
"""
import math
import pathlib

import matplotlib
matplotlib.use("Agg")
import matplotlib.pyplot as plt
from matplotlib.animation import FuncAnimation, PillowWriter
from matplotlib.collections import LineCollection

from viva_simbiotics.schema import load_world

# ---- parameters you set -------------------------------------------------------
BOX = 40.0             # um, side of the cubic box
ROD_LENGTH = 2.0      # um, tip to tip
ROD_RADIUS = 0.5       # um (1 um wide)
SPHERE_DIAMETER = 1.0  # um
N_SPHERES, N_RODS = 200, 200
FRAME_EVERY = 2.0      # simulated seconds between frames
N_FRAMES = 60          # 60 x 2 s = 2 simulated minutes
DT=0.1
# -------------------------------------------------------------------------------

cap_gap = ROD_LENGTH - 2 * ROD_RADIUS   # the engine places the two end caps' centres this far apart

spec = {
    "domain": {"size": [BOX, BOX, BOX]},
    "constants": {"TIME_STEP": DT, "SPACE_BETWEEN_CELLS": 0.5,
                  "PORT_RANDOM_ORIENTATION": 1},     # rods start pointing in random directions
    "forces": [
        {"type": "collisions_complete"},           # contact between spheres AND rods
        {"type": "interactions"},                  # holds each rod's two ends together
        {"type": "brownian", "constant": 2.4},
        {"type": "friction", "constant": 2.0},
    ],
    "species": [
        {"name": "species_a", "morphology": {"type": "sphere", "diameter": SPHERE_DIAMETER}},
        {"name": "species_b", "morphology": {"type": "bacillus", "radius": ROD_RADIUS,
                                             "ends": [[0, 0, 0], [cap_gap, 0, 0]]}},
    ],
    "populations": [{"species": "species_a", "count": N_SPHERES},
                    {"species": "species_b", "count": N_RODS}],
    "seed": 1,
    "threads": 2,
}

world = load_world(spec)
names = world.species_names()
print("cells:", world.population(), " species:", names, " dt:", world.dt(), "s")


def snapshot(world):
    """Sphere centres, rod segments (projected on x-y) and true 3D rod lengths."""
    spheres, rods, lengths = [], [], []
    for p, ends in zip(world.positions(), world.rod_ends()):
        if ends is None:
            spheres.append((p[0], p[1]))
        else:
            (a, b) = ends
            rods.append([(a[0], a[1]), (b[0], b[1])])
            lengths.append(math.dist(a, b) + 2 * ROD_RADIUS)    # tip to tip
    return spheres, rods, lengths


# ---- record ----
frames = [(world.time(), *snapshot(world))]
for _ in range(N_FRAMES):
    world.run_until(world.time() + FRAME_EVERY)
    frames.append((world.time(), *snapshot(world)))
first = frames[0][3]
print(f"simulated {world.time():.0f} s in {world.execution_seconds():.1f} s wall; "
      f"rod length set {ROD_LENGTH} um, measured {min(first):.2f}-{max(first):.2f} um at t = 0")

# ---- draw ----
fig, (ax, ax_len) = plt.subplots(1, 2, figsize=(11, 5.5), gridspec_kw={"width_ratios": [1, 0.8]})
half = BOX / 2
ax.set(xlim=(-half, half), ylim=(-half, half), aspect="equal", xlabel="x (um)", ylabel="y (um)")
fig.tight_layout(pad=2.5)
fig.canvas.draw()                                   # fix the axes size, so 1 um can be
pts_per_um = ax.get_window_extent().width / fig.dpi * 72 / BOX   # converted to points
dots = ax.scatter([], [], s=(SPHERE_DIAMETER * pts_per_um) ** 2, c="tab:blue", label=names[0])
lines = LineCollection([], linewidths=2 * ROD_RADIUS * pts_per_um, colors="tab:orange",
                       capstyle="round", label=f"{names[1]} ({ROD_LENGTH:g} um rods)")
ax.add_collection(lines)
title = ax.set_title("")
ax.legend(loc="upper right", fontsize=8)

times = [f[0] for f in frames]
mean_len = [sum(f[3]) / len(f[3]) if f[3] else float("nan") for f in frames]
ax_len.axhline(ROD_LENGTH, color="0.6", ls="--", label=f"set: {ROD_LENGTH:g} um")
band = ax_len.fill_between([], [], [], color="tab:orange", alpha=0.25)
(mean_line,) = ax_len.plot([], [], color="tab:orange", label="measured mean (band: min-max)")
ax_len.set(xlim=(0, times[-1]), ylim=(0, ROD_LENGTH * 1.5), xlabel="time (s)",
           ylabel="rod length, tip to tip (um)", title="Rod length from the simulation")
ax_len.legend(loc="lower right", fontsize=8)


def draw(i):
    global band
    t, spheres, rods, lengths = frames[i]
    dots.set_offsets(spheres)
    lines.set_segments(rods)
    title.set_text(f"t = {t:5.1f} s, top view; {len(rods)} rods, "
                   f"mean {mean_len[i]:.2f} um")
    mean_line.set_data(times[: i + 1], mean_len[: i + 1])
    band.remove()
    lo = [min(f[3]) for f in frames[: i + 1]]
    hi = [max(f[3]) for f in frames[: i + 1]]
    band = ax_len.fill_between(times[: i + 1], lo, hi, color="tab:orange", alpha=0.25)
    return dots, lines, title, mean_line, band


out = pathlib.Path(__file__).resolve().parent / "figures"
out.mkdir(exist_ok=True)
FuncAnimation(fig, draw, frames=len(frames), interval=100).save(
    out / "step1_shapes_animation.gif", writer=PillowWriter(fps=10))
print("saved", out / "step1_shapes_animation.gif")
