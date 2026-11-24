"""Sticky walls + growth and division, in 3D (figures/step7_sticky_growth.html).

* STICKY_WALLS: any of the six faces can be made sticky. Cells touching a
  sticky face bind to it with probability BIND_RATE * dt per step and stay
  bound (a bond breaks only if it is stretched too far).
* GROWTH_RATE: every cell grows at this rate and divides when it has doubled.
  In a composite, another Vivarium process can set it through the
  SimbioticsProcess `growth_rates` input (see the end of this file).
* DEATH_RATE: every cell dies at this constant rate (per second), so on
  average a cell lives 1/DEATH_RATE seconds. Growth and death balance when
  DEATH_RATE ~ ln(2) / doubling time. Another process can set it through the
  SimbioticsProcess `death_rates` input.
* LIKE / UNLIKE: cells of the same species attract, different species repel,
  across a surface gap of up to PAIR_RANGE um (the `species_pairs` force).
"""
import pathlib

import numpy as np
import plotly.graph_objects as go

from viva_simbiotics.schema import load_world

# ---- parameters you set -------------------------------------------------------
BOX = 40.0             # um
ROD_LENGTH = 3.0       # um, tip to tip
ROD_RADIUS = 1.0       # um
SPHERE_DIAMETER = 2.0  # um
N_SPHERES, N_RODS = 100, 100
BROWNIAN = 2.4
STICKY_WALLS = {"y": ["min"]}   # axis -> faces ("min"/"max"); {} = no sticky walls
BIND_RATE = 1.0        # 1/s: a cell touching a sticky wall binds with probability BIND_RATE * dt per step
BOND_STRENGTH = 50.0   # spring constant of a cell-wall bond; too weak and Brownian kicks snap it
LIKE = 5.0             # attraction between cells of the same species (> 0)
UNLIKE = -5.0          # force between different species (< 0 repels)
PAIR_RANGE = 1.0       # um of surface-to-surface gap over which LIKE/UNLIKE act
GROWTH_RATE = 0.01     # mass per second; a cell doubles in about (its mass) / GROWTH_RATE seconds
DEATH_RATE = 0.001     # per second (mean lifetime 1/DEATH_RATE = 1000 s); 0 = no death
FRAME_EVERY = 10.0     # simulated seconds between frames
N_FRAMES = 60          # 60 x 10 s = 10 minutes
# -------------------------------------------------------------------------------

grow_and_divide = [
    {"type": "constant_growth", "growth_rate": GROWTH_RATE, "deviation": 0.1},
    {"type": "mitosis"},
    {"type": "random_death", "rate": DEATH_RATE},
]
stick = {"type": "cell_adhesion", "sites": [{"site_id": "adhesin"}], "max_surface_bonds": 1}

spec = {
    "domain": {"size": [BOX, BOX, BOX]},
    "boundaries": {"x": "solid", "y": "solid", "z": "solid"},
    "surfaces": {axis: {face: "sticky_site" for face in faces} for axis, faces in STICKY_WALLS.items()},
    "constants": {"TIME_STEP": 0.05, "SPACE_BETWEEN_CELLS": 0.5, "PORT_RANDOM_ORIENTATION": 1},
    "forces": [
        {"type": "collisions_complete"},           # contact between spheres and rods
        {"type": "interactions"},                  # bond springs: rod spines and cell-wall bonds
        {"type": "species_pairs", "range": PAIR_RANGE, "pairs": [
            {"a": "species_a", "b": "species_a", "strength": LIKE},
            {"a": "species_b", "b": "species_b", "strength": LIKE},
            {"a": "species_a", "b": "species_b", "strength": UNLIKE},
        ]},
        {"type": "brownian", "constant": BROWNIAN},
        {"type": "friction", "constant": 2.0},
    ],
    "interaction_mechanisms": [{"mechanism_id": "wall_bond", "spring_constant": BOND_STRENGTH, "rate": BIND_RATE}],
    "interactions": [{"interaction_id": "stick_to_wall", "partner_a": "adhesin",
                      "partner_b": "sticky_site", "mechanism_id": "wall_bond"}],
    "species": [
        {"name": "species_a", "morphology": {"type": "sphere", "diameter": SPHERE_DIAMETER},
         "behaviours": grow_and_divide + [stick]},
        {"name": "species_b", "morphology": {"type": "bacillus", "radius": ROD_RADIUS,
                                             "ends": [[0, 0, 0], [ROD_LENGTH - 2 * ROD_RADIUS, 0, 0]]},
         "behaviours": grow_and_divide + [stick]},
    ],
    "populations": [{"species": "species_a", "count": N_SPHERES},
                    {"species": "species_b", "count": N_RODS}],
    "seed": 1,
    "threads": 2,
}

world = load_world(spec)


def snapshot(world):
    bound = {cell for cell, partner, kind in world.bonds() if kind == "cell_surface"}
    rows = {"free_s": [], "bound_s": [], "free_r": ([], [], []), "bound_r": ([], [], [])}
    for cid, p, ends in zip(world.cell_ids(), world.positions(), world.rod_ends()):
        tag = "bound" if cid in bound else "free"
        if ends is None:
            rows[f"{tag}_s"].append(p)
        else:
            (a, b) = ends
            for k in range(3):
                rows[f"{tag}_r"][k].extend([a[k], b[k], None])
    return rows, len(bound)


frames = []
for i in range(N_FRAMES + 1):
    if i:
        world.run_until(world.time() + FRAME_EVERY)
    rows, n_bound = snapshot(world)
    frames.append((world.time(), rows, world.population(), n_bound))
    if i % 10 == 0:
        print(f"t = {world.time():5.0f} s  cells = {world.population():5d}  bound to walls = {n_bound}", flush=True)

# ---- draw ----
h = BOX / 2
corners = [(x, y, z) for x in (-h, h) for y in (-h, h) for z in (-h, h)]
edge = ([], [], [])
for a in corners:
    for b in corners:
        if a < b and sum(u != v for u, v in zip(a, b)) == 1:
            for k in range(3):
                edge[k].extend([a[k], b[k], None])

# sticky faces as translucent squares
face_traces = []
for axis, faces in STICKY_WALLS.items():
    k = "xyz".index(axis)
    for face in faces:
        v = -h if face == "min" else h
        g = np.array([[-h, h, h, -h], [-h, -h, h, h]])
        xyz = [None, None, None]
        xyz[k] = np.full(4, v)
        others = [i for i in range(3) if i != k]
        xyz[others[0]], xyz[others[1]] = g[0], g[1]
        face_traces.append(go.Mesh3d(x=xyz[0], y=xyz[1], z=xyz[2], i=[0, 0], j=[1, 2], k=[2, 3],
                                     color="green", opacity=0.12, hoverinfo="skip",
                                     name=f"sticky {axis} {face}", showlegend=True))


def pts(p):
    p = np.array(p).reshape(-1, 3)
    return p[:, 0], p[:, 1], p[:, 2]


def traces(t, rows, n, n_bound):
    fs, bs = pts(rows["free_s"]), pts(rows["bound_s"])
    return [
        go.Scatter3d(x=fs[0], y=fs[1], z=fs[2], mode="markers", marker=dict(size=4, color="lightskyblue"),
                     name="spheres, free"),
        go.Scatter3d(x=bs[0], y=bs[1], z=bs[2], mode="markers", marker=dict(size=4, color="navy"),
                     name="spheres, bound to a wall"),
        go.Scatter3d(x=rows["free_r"][0], y=rows["free_r"][1], z=rows["free_r"][2], mode="lines",
                     line=dict(width=7, color="orange"), name="rods, free"),
        go.Scatter3d(x=rows["bound_r"][0], y=rows["bound_r"][1], z=rows["bound_r"][2], mode="lines",
                     line=dict(width=7, color="saddlebrown"), name="rods, bound to a wall"),
        go.Scatter3d(x=edge[0], y=edge[1], z=edge[2], mode="lines", line=dict(width=2, color="gray"),
                     name="box", hoverinfo="skip"),
    ] + face_traces


def label(t, n, n_bound):
    return f"t = {t:4.0f} s   cells: {n}   bound to sticky walls: {n_bound}"


fig = go.Figure(data=traces(*frames[0]),
                frames=[go.Frame(data=traces(*f), name=f"{f[0]:.0f}",
                                 layout=go.Layout(title=label(f[0], f[2], f[3]))) for f in frames])
fig.update_layout(
    title=label(frames[0][0], frames[0][2], frames[0][3]),
    scene=dict(xaxis=dict(range=[-h, h], title="x (um)"), yaxis=dict(range=[-h, h], title="y (um)"),
               zaxis=dict(range=[-h, h], title="z (um)"), aspectmode="cube",
               # Simbiotics' vertical axis is y (gravity pulls towards -y), so point the
               # camera's "up" along y: the y-min face then shows as the floor
               camera=dict(up=dict(x=0, y=1, z=0), eye=dict(x=1.5, y=0.8, z=1.5))),
    updatemenus=[dict(type="buttons", x=0.05, y=0.05, buttons=[
        dict(label="Play", method="animate", args=[None, dict(frame=dict(duration=150, redraw=True), fromcurrent=True)]),
        dict(label="Pause", method="animate", args=[[None], dict(frame=dict(duration=0, redraw=False), mode="immediate")]),
    ])],
    sliders=[dict(active=0, currentvalue=dict(prefix="t (s) = "), steps=[
        dict(label=f"{f[0]:.0f}", method="animate",
             args=[[f"{f[0]:.0f}"], dict(frame=dict(duration=0, redraw=True), mode="immediate")]) for f in frames])],
)
out = pathlib.Path(__file__).resolve().parent / "figures"
out.mkdir(exist_ok=True)
fig.write_html(out / "step7_sticky_growth.html", include_plotlyjs="cdn")
print("saved", out / "step7_sticky_growth.html")

# ---- later: growth rate from another Vivarium process -------------------------
# In a composite, wire a process's output to the SimbioticsProcess input
# "growth_rates", e.g. {"species_a": 0.002, "species_b": 0.004} or {"all": 0.003}.
# Each update applies it to every living cell and to future daughters. From
# plain Python the same call is: world.set_growth_rate(0.002, "species_a")
# Death works the same way: the "death_rates" input, or world.set_death_rate(1e-3, "species_a").
