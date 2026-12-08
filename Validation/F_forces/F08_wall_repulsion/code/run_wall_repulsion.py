"""F08 - `wall_repulsion`: a soft push away from the walls.

GOAL
    Check the port extension `wall_repulsion`: its profile against the gap
    between a node's surface and a wall, that it acts on all six faces with
    the right sign, that pushes from two faces add (corners), and that
    periodic faces exert nothing.

SYSTEM (composite.yaml, then probe spheres placed here)
    A 20 um box, -10 .. 10 on each axis; spheres r = 0.5 at rest; only
    wall_repulsion acts (no contacts), so the probe spheres are independent.
      (a) solid walls, strength 1, range 1: on each of the 6 faces, 14 spheres
          at surface gaps 0 .. 1.3 um, spread over the face 2 um apart;
      (b) as (a) with strength 5, range 2 (gaps 0 .. 2.6 um);
      (c) corners: spheres near the x-min and y-min faces at once;
      (d) x periodic (y, z solid), strength 1, range 1: spheres near the x
          faces feel nothing, spheres near y faces are pushed as in (a).
    TIME_STEP 0.01 s.
    MODE: updated only (wall_repulsion is a port extension; base refuses
    it). Dynamics: viscosity ETA = 1 pN s/um^2, temperature 0 (no noise).

PREDICTION (forces.rs, Force::wall)
    For each non-periodic face, gap = distance from the node's SURFACE to the
    face. If gap < range the node is pushed away from that face by
        strength * (1 - max(gap, 0) / range)
    and the pushes of all faces add.

MEASUREMENT / PASS (updated)
    The overdamped update moves a sphere by dx = dt F / gamma in one step,
    gamma = 6 pi ETA r (no noise at T = 0, no velocity memory), so the force
    is read back as F = gamma dx / dt; every component within 1e-9
    (relative to strength) of the prediction.

Run:  PYTHONPATH=$PWD python Validation/F_forces/F08_wall_repulsion/code/run_wall_repulsion.py
"""
from __future__ import annotations

import pathlib
import sys

import numpy as np

HERE = pathlib.Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[2] / "common"))
import valkit as vk  # noqa: E402

MODES = ("updated",)
ETA = 1.0                                   # pN s / um^2
DYNAMICS = {"viscosity": ETA, "temperature": 0.0}
DT = 0.01
R = 0.5
LO, HI = -10.0, 10.0
TOL = 1e-9


def predict(p, strength, rng, periodic_axes):
    f = np.zeros(3)
    for ax in range(3):
        if ax in periodic_axes:
            continue
        for face, sign in ((0, +1.0), (1, -1.0)):
            gap = (p[ax] - R - LO) if face == 0 else (HI - (p[ax] + R))
            if gap < rng:
                f[ax] += sign * strength * (1 - max(gap, 0.0) / rng)
    return f


def placements(rng):
    """(axis, face, gap, position) on every face, gaps 0 .. 1.3 range."""
    gaps = np.linspace(0.0, 1.3 * rng, 14)
    out = []
    for ax in range(3):
        others = [a for a in range(3) if a != ax]
        for face in (0, 1):
            for i, g in enumerate(gaps):
                p = np.zeros(3)
                p[ax] = LO + R + g if face == 0 else HI - R - g
                p[others[0]] = -6.5 + 1.0 * i       # spread over the face, away
                p[others[1]] = -3.0 + 6.0 * face    # from the other faces
                out.append((ax, face, g, p))
    return out


def run(cells_pos, strength, rng, boundaries):
    doc = vk.load_composite_doc(HERE / "composite.yaml")
    spec = vk.sim_config(doc)["spec"]
    spec["forces"] = [{"type": "wall_repulsion", "strength": strength, "range": rng}]
    spec["boundaries"] = boundaries
    spec["cells"] = [{"species": "ball", "position": p.tolist()} for p in cells_pos]
    vk.set_mode(doc, "updated", dynamics=DYNAMICS)
    c = vk.build(doc)
    rec = vk.record(c, DT, DT, ["agent_positions"])
    x0, x1 = np.array(rec["agent_positions"][0]), np.array(rec["agent_positions"][1])
    gamma = vk.sphere_drag(ETA, np.array(vk.world_of(c).radii()))[:, None]
    return vk.probe_force_overdamped(x0, x1, gamma, DT)


def main():
    mode = vk.current_mode(MODES)
    DATA, FIGS = vk.out_dirs(HERE.parent, mode)
    print(vk.banner(f"F08 wall_repulsion (mode {mode})"))
    solid = {"x": "solid", "y": "solid", "z": "solid"}
    rows, all_ok, profiles = [], True, []
    for label, strength, rng in [("(a) strength 1, range 1", 1.0, 1.0),
                                 ("(b) strength 5, range 2", 5.0, 2.0)]:
        pl = placements(rng)
        f = run([p for *_r, p in pl], strength, rng, solid)
        pred = np.array([predict(p, strength, rng, ()) for *_r, p in pl])
        err = np.abs(f - pred).max() / strength
        ok = err < TOL
        all_ok &= ok
        print(f"{label}: 6 faces x 14 gaps, max error {err:.1e}  {vk.verdict(ok)}")
        for (ax, face, g, p), fm, fp in zip(pl, f, pred):
            rows.append((label, "xyz"[ax], face, g, *fm, *fp))
        profiles.append((label, strength, rng, pl, f))

    # (c) corners: near x-min and y-min together
    gaps = [(0.0, 0.0), (0.2, 0.5), (0.5, 0.2), (0.9, 0.9), (0.3, 1.2)]
    cells = [np.array([LO + R + gx, LO + R + gy, -4.0 + 2.0 * i]) for i, (gx, gy) in enumerate(gaps)]
    f = run(cells, 1.0, 1.0, solid)
    pred = np.array([predict(p, 1.0, 1.0, ()) for p in cells])
    err = np.abs(f - pred).max()
    ok = err < TOL
    all_ok &= ok
    print(f"(c) corners (x-min and y-min): forces {np.round(f[:, :2], 4).tolist()}  "
          f"max error {err:.1e}  {vk.verdict(ok)}")
    for (gx, gy), fm, fp in zip(gaps, f, pred):
        rows.append(("(c) corner", "xy", 0, f"{gx}/{gy}", *fm, *fp))

    # (d) periodic x
    pl = placements(1.0)
    pl = [q for q in pl if q[0] in (0, 1)]
    f = run([p for *_r, p in pl], 1.0, 1.0, {"x": "periodic", "y": "solid", "z": "solid"})
    pred = np.array([predict(p, 1.0, 1.0, (0,)) for *_r, p in pl])
    err = np.abs(f - pred).max()
    x_faces = np.abs(f[[i for i, q in enumerate(pl) if q[0] == 0], 0]).max()
    ok = err < TOL and x_faces == 0.0
    all_ok &= ok
    print(f"(d) x periodic: largest x-force near the x faces {x_faces:.1e}; "
          f"max error {err:.1e}  {vk.verdict(ok)}")
    for (ax, face, g, p), fm, fp in zip(pl, f, pred):
        rows.append(("(d) x periodic", "xyz"[ax], face, g, *fm, *fp))

    vk.write_csv(DATA / "wall_repulsion.csv",
                 ["case", "axis", "face", "gap", "Fx", "Fy", "Fz", "Fx_pred", "Fy_pred",
                  "Fz_pred"], rows)

    plt = vk.plt
    fig, ax = plt.subplots(figsize=(5.4, 3.9))
    for k, (label, strength, rng, pl, f) in enumerate(profiles):
        gg = np.linspace(0, 1.3 * rng, 100)
        ax.plot(gg, strength * np.clip(1 - gg / rng, 0, None), "-", color=vk.COLORS[k],
                lw=1.1, label=label)
        for (axn, face, g, p), fm in zip(pl, f):
            ax.plot(g, abs(fm[axn]), "o" if face == 0 else "s", ms=4, mfc="none",
                    color=vk.COLORS[k])
    ax.set_xlabel("gap between surface and wall (um)")
    ax.set_ylabel("push away from the wall")
    ax.set_title("all 6 faces: engine (o min face, s max face)")
    ax.legend(frameon=False, fontsize=10)
    fig.tight_layout()
    vk.save(fig, FIGS / "wall_repulsion.svg")
    print(f"\nOVERALL: {vk.verdict(all_ok)}")
    return 0 if all_ok else 1


if __name__ == "__main__":
    raise SystemExit(main())
