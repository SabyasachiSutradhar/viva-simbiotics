"""Spheres and rods in 3D: repulsive walls, like-attracts / unlike-repels.

Writes figures/step1_3d.html, an interactive 3D animation (open it in a
browser: press Play, drag to rotate, scroll to zoom).
"""
import math
import pathlib

import numpy as np
import plotly.graph_objects as go

from viva_simbiotics.schema import load_world

# ---- parameters you set -------------------------------------------------------
BOX = 40.0             # um, side of the cubic box
ROD_LENGTH = 3.0      # um, tip to tip
ROD_RADIUS = 1.0       # um
SPHERE_DIAMETER = 2.0  # um
N_SPHERES, N_RODS = 500, 500
BROWNIAN = 2.4
WALLS = "solid"        # solid | cyclical | inactive | friction | no_return (see the guide)
WALL_PUSH = 2.0        # strength of the soft wall repulsion; 0 = hard walls only
WALL_RANGE = 1.0       # um from the wall where the push starts
LIKE = 5.0             # attraction between cells of the same species (> 0)
UNLIKE = -5.0          # force between different species (< 0 repels)
PAIR_RANGE = 3.0       # um of surface-to-surface gap over which LIKE/UNLIKE act
FRAME_EVERY = 2.0      # simulated seconds between frames
N_FRAMES = 60
# -------------------------------------------------------------------------------

forces = [
    {"type": "collisions_complete"},               # contact between spheres and rods
    {"type": "interactions"},                      # holds each rod's two ends together
    {"type": "species_pairs", "range": PAIR_RANGE, "pairs": [
        {"a": "species_a", "b": "species_a", "strength": LIKE},
        {"a": "species_b", "b": "species_b", "strength": LIKE},
        {"a": "species_a", "b": "species_b", "strength": UNLIKE},
    ]},
    {"type": "brownian", "constant": BROWNIAN},
    {"type": "friction", "constant": 2.0},
]
if WALL_PUSH > 0:
    forces.append({"type": "wall_repulsion", "strength": WALL_PUSH, "range": WALL_RANGE})

spec = {
    "domain": {"size": [BOX, BOX, BOX]},
    "boundaries": {"x": WALLS, "y": WALLS, "z": WALLS},
    "constants": {"TIME_STEP": 0.01, "SPACE_BETWEEN_CELLS": 0.5, "PORT_RANDOM_ORIENTATION": 1},
    "forces": forces,
    "species": [
        {"name": "species_a", "morphology": {"type": "sphere", "diameter": SPHERE_DIAMETER}},
        {"name": "species_b", "morphology": {"type": "bacillus", "radius": ROD_RADIUS,
                                             "ends": [[0, 0, 0], [ROD_LENGTH - 2 * ROD_RADIUS, 0, 0]]}},
    ],
    "populations": [{"species": "species_a", "count": N_SPHERES},
                    {"species": "species_b", "count": N_RODS}],
    "seed": 1,
    "threads": 2,
}

world = load_world(spec)


def snapshot(world):
    spheres, rod_x, rod_y, rod_z = [], [], [], []
    for p, ends in zip(world.positions(), world.rod_ends()):
        if ends is None:
            spheres.append(p)
        else:
            (a, b) = ends
            rod_x += [a[0], b[0], None]            # None breaks the line between rods
            rod_y += [a[1], b[1], None]
            rod_z += [a[2], b[2], None]
    return np.array(spheres), (rod_x, rod_y, rod_z)


def sphere_contacts(spheres):
    """Mean number of touching sphere neighbours: rises as like cells cluster."""
    d = np.linalg.norm(spheres[:, None] - spheres[None], axis=2)
    np.fill_diagonal(d, np.inf)
    return float(np.mean(np.sum(d < SPHERE_DIAMETER * 1.6, axis=1)))


frames = []
for i in range(N_FRAMES + 1):
    if i:
        world.run_until(world.time() + FRAME_EVERY)
    spheres, rods = snapshot(world)
    frames.append((world.time(), spheres, rods, sphere_contacts(spheres)))
print(f"simulated {world.time():.0f} s in {world.execution_seconds():.1f} s wall; sphere contacts "
      f"{frames[0][3]:.2f} -> {frames[-1][3]:.2f} per sphere")

# ---- draw ----
h = BOX / 2
corners = [(x, y, z) for x in (-h, h) for y in (-h, h) for z in (-h, h)]
edge_x, edge_y, edge_z = [], [], []
for a, b in [(a, b) for a in corners for b in corners if sum(u != v for u, v in zip(a, b)) == 1 and a < b]:
    edge_x += [a[0], b[0], None]; edge_y += [a[1], b[1], None]; edge_z += [a[2], b[2], None]


def traces(t, spheres, rods, contacts):
    return [
        go.Scatter3d(x=spheres[:, 0], y=spheres[:, 1], z=spheres[:, 2], mode="markers",
                     marker=dict(size=4, color="royalblue"), name="species_a (spheres)"),
        go.Scatter3d(x=rods[0], y=rods[1], z=rods[2], mode="lines",
                     line=dict(width=7, color="darkorange"), name=f"species_b ({ROD_LENGTH:g} um rods)"),
        go.Scatter3d(x=edge_x, y=edge_y, z=edge_z, mode="lines", line=dict(width=2, color="gray"),
                     name="box", hoverinfo="skip"),
    ]


def label(t, contacts):
    return f"t = {t:5.1f} s   touching sphere neighbours: {contacts:.2f}"


fig = go.Figure(
    data=traces(*frames[0]),
    frames=[go.Frame(data=traces(*f), name=f"{f[0]:.0f}", layout=go.Layout(title=label(f[0], f[3])))
            for f in frames],
)
fig.update_layout(
    title=label(frames[0][0], frames[0][3]),
    scene=dict(xaxis=dict(range=[-h, h], title="x (um)"), yaxis=dict(range=[-h, h], title="y (um)"),
               zaxis=dict(range=[-h, h], title="z (um)"), aspectmode="cube"),
    updatemenus=[dict(type="buttons", x=0.05, y=0.05, buttons=[
        dict(label="Play", method="animate",
             args=[None, dict(frame=dict(duration=100, redraw=True), fromcurrent=True)]),
        dict(label="Pause", method="animate",
             args=[[None], dict(frame=dict(duration=0, redraw=False), mode="immediate")]),
    ])],
    sliders=[dict(active=0, currentvalue=dict(prefix="t (s) = "), steps=[
        dict(label=f"{f[0]:.0f}", method="animate",
             args=[[f"{f[0]:.0f}"], dict(frame=dict(duration=0, redraw=True), mode="immediate")])
        for f in frames])],
)
out = pathlib.Path(__file__).resolve().parent / "figures"
out.mkdir(exist_ok=True)
fig.write_html(out / "step1_3d.html", include_plotlyjs="cdn")
print("saved", out / "step1_3d.html")
