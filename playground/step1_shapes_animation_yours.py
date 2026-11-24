"""Spheres and rods in one box, saved as an animation (figures/step1_shapes_animation.gif).

species_a: 1 um spheres.  species_b: rods, two 1 um-wide caps 3 um apart.
"""
import pathlib

import matplotlib
matplotlib.use("Agg")
import matplotlib.pyplot as plt
from matplotlib.animation import FuncAnimation, PillowWriter
from matplotlib.collections import LineCollection

from viva_simbiotics.schema import load_world

BOX = 40.0                                         # um; small enough to see the shapes

spec = {
    "domain": {"size": [BOX, BOX, BOX]},
    "constants": {"TIME_STEP": 0.01, "SPACE_BETWEEN_CELLS": 0.5,
                  "PORT_RANDOM_ORIENTATION": 1},     # rods start pointing in random directions
    "forces": [
        {"type": "collisions_complete"},           # contact between spheres AND rods
        {"type": "interactions"},                  # holds each rod's two ends together
        {"type": "brownian", "constant": 2.4},
        {"type": "friction", "constant": 2.0},
    ],
    "species": [
        {"name": "species_a", "morphology": {"type": "sphere", "diameter": 1.0}},
        {"name": "species_b", "morphology": {"type": "bacillus", "radius": 0.5,
                                             "ends": [[0, 0, 0], [10, 0, 0]]}},
    ],
    "populations": [{"species": "species_a", "count": 200},
                    {"species": "species_b", "count": 200}],
    "seed": 1,
    "threads": 2,
}

world = load_world(spec)
names = world.species_names()
print("cells:", world.population(), " species:", names, " dt:", world.dt(), "s")


def snapshot(world):
    """Sphere centres and rod segments, projected onto the x-y plane."""
    spheres, rods = [], []
    for p, ends in zip(world.positions(), world.rod_ends()):
        if ends is None:
            spheres.append((p[0], p[1]))
        else:
            (a, b) = ends
            rods.append([(a[0], a[1]), (b[0], b[1])])
    return spheres, rods


# --- record: one frame every 2 simulated seconds, 60 frames = 2 minutes
frames = []
for _ in range(60):
    world.run_until(world.time() + 2.0)
    frames.append((world.time(), *snapshot(world)))
print(f"simulated {world.time():.0f} s in {world.execution_seconds():.1f} s wall")

# --- draw: spheres as dots, rods as thick capsule-like lines, sized in um
fig, ax = plt.subplots(figsize=(6, 6))
half = BOX / 2
ax.set(xlim=(-half, half), ylim=(-half, half), aspect="equal", xlabel="x (um)", ylabel="y (um)")
fig.canvas.draw()                                  # fixes the axes size, so 1 um can be
pts_per_um = ax.get_window_extent().width / fig.dpi * 72 / BOX   # converted to points
dots = ax.scatter([], [], s=(1.0 * pts_per_um) ** 2, c="tab:blue", label=names[0])
lines = LineCollection([], linewidths=1.0 * pts_per_um, colors="tab:orange", capstyle="round", label=names[1])
ax.add_collection(lines)
title = ax.set_title("")
ax.legend(loc="upper right")


def draw(i):
    t, spheres, rods = frames[i]
    dots.set_offsets(spheres)
    lines.set_segments(rods)
    title.set_text(f"t = {t:5.1f} s  (top view)")
    return dots, lines, title


out = pathlib.Path(__file__).resolve().parent / "figures"
out.mkdir(exist_ok=True)
FuncAnimation(fig, draw, frames=len(frames), interval=100).save(out / "step1_shapes_animation.gif", writer=PillowWriter(fps=10))
print("saved", out / "step1_shapes_animation.gif")
