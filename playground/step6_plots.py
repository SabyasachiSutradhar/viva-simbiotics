"""Run the quorum model once and draw four views of it into playground/figures/."""
import pathlib
import matplotlib
matplotlib.use("Agg")
import matplotlib.pyplot as plt
import numpy as np
import plotly.graph_objects as go
from viva_simbiotics.schema import load_world
from quorum_model import quorum_spec, qs_on

OUT = pathlib.Path(__file__).resolve().parent / "figures"
OUT.mkdir(exist_ok=True)

world = load_world(quorum_spec())
rows = []                                          # (minutes, cells, cells on, mean AHL conc)
for _ in range(60):                                # 60 x 1 min = 1 h
    world.run_until(world.time() + 60.0)
    (nx, ny, nz), field = world.concentration_field("AHL")
    rows.append((world.time() / 60, world.population(), qs_on(world), float(np.mean(field))))
    if len(rows) == 38:                            # keep a snapshot mid-switch, at 38 min
        snap_xyz = np.array(world.positions())
        snap_on = np.array([bool(s and s[1]) for s in world.states("QS_ON")])
t, cells, on, ahl = map(np.array, zip(*rows))

# 1. Time series: population and the fraction switched on
fig, ax = plt.subplots(1, 2, figsize=(10, 3.8))
ax[0].plot(t, cells, label="all cells")
ax[0].plot(t, on, label="QS on")
ax[0].set(xlabel="time (min)", ylabel="cells", yscale="log", title="Growth and switching")
ax[0].legend()
ax[1].plot(cells, on / cells, marker=".")
ax[1].set(xlabel="cells in the colony", ylabel="fraction QS on", xscale="log", title="The quorum")
fig.tight_layout()
fig.savefig(OUT / "quorum_timeseries.png", dpi=150)

# 2. Top-down snapshot of the colony at 38 min, coloured by state
fig, ax = plt.subplots(figsize=(5, 5))
ax.scatter(snap_xyz[~snap_on, 0], snap_xyz[~snap_on, 2], s=12, c="0.6", label="off")
ax.scatter(snap_xyz[snap_on, 0], snap_xyz[snap_on, 2], s=12, c="tab:green", label="QS on")
ax.set(xlabel="x (um)", ylabel="z (um)", aspect="equal", xlim=(-20, 20), ylim=(-20, 20),
       title="t = 38 min, top view")
ax.legend()
fig.savefig(OUT / "quorum_snapshot.png", dpi=150)

xyz = np.array(world.positions())                  # final state, 60 min
state = np.array([bool(s and s[1]) for s in world.states("QS_ON")])

# 3. AHL at 60 min in the voxel layer touching the floor
#    (the field is x-fastest, so reshape it to z, y, x)
c = np.array(field).reshape(nz, ny, nx)
fig, ax = plt.subplots(figsize=(5, 4.2))
im = ax.imshow(c[:, 0, :], origin="lower", extent=[-20, 20, -20, 20], cmap="viridis")
ax.scatter(xyz[:, 0], xyz[:, 2], s=2, c="white")
fig.colorbar(im, label="AHL (per um^3)")
ax.set(xlabel="x (um)", ylabel="z (um)", title="AHL at the floor")
fig.savefig(OUT / "quorum_ahl_field.png", dpi=150)

# 4. Interactive 3D view (open the HTML in a browser; drag to rotate)
radii = np.array(world.radii())
go.Figure(go.Scatter3d(
    x=xyz[:, 0], y=xyz[:, 2], z=xyz[:, 1], mode="markers",
    marker=dict(size=4, color=np.where(state, "green", "lightgray")),
    text=[f"r = {r:.2f} um" for r in radii],
)).update_layout(scene=dict(xaxis_title="x", yaxis_title="z", zaxis_title="height y",
                            aspectmode="data")).write_html(OUT / "quorum_3d.html")

print(f"{world.population()} cells, {qs_on(world)} on; figures in {OUT}")
