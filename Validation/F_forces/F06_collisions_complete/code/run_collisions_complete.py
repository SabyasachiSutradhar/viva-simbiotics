"""F06 - `collisions_complete`: rod-rod, sphere-rod and sphere-sphere contacts.

MODES
    base and updated. The contact law and its closest-point prediction are
    the same in both; only the probe that reads the force from one step of
    motion differs.

GOAL
    The biofilm model's contact force. Check, for every contact geometry a
    colony produces, that each end cap receives the force the documented law
    predicts: size k * overlap at the closest points of the two axes, direction
    along the line joining them, split between a rod's two caps by the lever
    rule, equal and opposite overall. Show what the closest-point model does
    with exactly parallel rods.

SYSTEM (composite.yaml, then all geometries in one 400 um periodic box)
    Rods: radius 0.4, spine 2.0 (caps at +-1 along the axis), caps of equal
    radius (INITIAL_VOLUME_VARIATION 0). Spheres: r = 0.5. k = 100 (as in the
    biofilm model). Everything at rest; each geometry 30 um from the next.
    A is always a rod along x centred at the origin of its slot.
      crossed d       B along z, centred d above A's centre, d in {0.5 ... 0.79}
      crossed offset  B along z at (-0.6, 0.7, 0.3): contact at s = 0.2 on A
      skewed 30 deg   B in the x-z plane at 30 deg, centre (0.3, 0.65, 0)
      T               B along y, lower cap 0.65 above A at x = 0.5
      end to end      B along x, caps 0.6 apart, collinear with A
      parallel        B along x, 0.7 above A, side by side      (degenerate)
      parallel half   B along x, 0.7 above A, shifted by 1.0    (degenerate)
      sphere on side  sphere at (0.5, 0.8, 0)
      sphere at tip   sphere at (1.8, 0, 0)
      sphere-sphere   two spheres 0.8 apart (the sphere part of the force)
    updated: same geometries; "dynamics" viscosity eta = 1 pN s/um^2,
    temperature 0 (no noise). Stability: the stiffest spring is the rod
    spine (INTERNAL_SPRING_CONSTANT 200); the smallest drag is a rod end
    node's g_par = 6.69 (eta = 1), so dt < 0.033.

PREDICTION (independent of the engine's algorithm)
    Closest points c_A = A0 + s uA and c_B = B0 + t uB minimise |c_A - c_B|^2,
    a convex quadratic on [0,1]^2: found here as the best of the interior
    stationary point and the four clamped edges. With gap g = |c_B - c_A| and
    n = (c_B - c_A)/g, overlap = r_A + r_B - g, F = k * overlap:
        rod A caps   -(1 - s) F n,  -s F n
        rod B caps   +(1 - t) F n,  +t F n
        sphere       pushed by F away from the rod; rod caps (1-frac), frac
        two spheres  as F05: max(k_s overlap, r_min dt) with k_s the global
                     COLLISION_SPRING_CONSTANT, NOT `k` (Java does the same:
                     collideSphereSphere -> Geometry.getForceOn)
    For exactly parallel rods the closest points are not unique; the engine's
    choice is reported, not graded (see WRITEUP).

MEASUREMENT
    One step from rest.
    base: per-node force F = m_node (x1 - x0) / dt^2 (x' = x + dt v +
      dt^2 F/m, v0 = 0), with m_node = pi r^3 for a sphere (Java's integer
      4/3 = 1) and pi r^2 (r + L) / 2 for a rod end node; checked against the
      engine's masses.
    updated: x' = x + dt M F at temperature 0, so the force is the mobility
      inverted: sphere F = 6 pi eta r dx / dt; rod end node with unit axis u
      (from the step-0 caps) F = [g_par (dx.u) u + g_perp (dx - (dx.u) u)] / dt,
      g_par, g_perp of one end node from valkit.rod_cap_drag (slender body).

PASS
    Every non-degenerate geometry: each cap force matches to 1e-9 (relative
    to F); every geometry: forces sum to zero to 1e-9.

Run:  PYTHONPATH=$PWD python Validation/F_forces/F06_collisions_complete/code/run_collisions_complete.py
"""
from __future__ import annotations

import pathlib
import sys

import numpy as np

HERE = pathlib.Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[2] / "common"))
import valkit as vk  # noqa: E402

MODES = ("base", "updated")
DATA = FIGS = None              # data/<mode>, figures/<mode>; set in main
ETA = 1.0                       # updated: viscosity, pN s / um^2
DYNAMICS = {"viscosity": ETA, "temperature": 0.0}
DT = 0.01
K = 100.0
K_SPHERES = 75.0     # COLLISION_SPRING_CONSTANT: used for sphere-sphere (as in Java)
R_ROD = 0.4
HALF = 1.0
R_BALL = 0.5
SLOT = 30.0
TOL = 1e-9
X = np.array([1.0, 0.0, 0.0])
Y = np.array([0.0, 1.0, 0.0])
Z = np.array([0.0, 0.0, 1.0])


def geometries():
    """(name, degenerate, [(kind, centre, axis or None)]) - the first body is A."""
    a = ("rod", np.zeros(3), X)
    g = []
    for d in [0.5, 0.6, 0.7, 0.75, 0.79]:
        g.append((f"crossed d={d:g}", False, [a, ("rod", np.array([0, d, 0.0]), Z)]))
    g.append(("crossed offset", False, [a, ("rod", np.array([-0.6, 0.7, 0.3]), Z)]))
    c30 = np.array([np.cos(np.pi / 6), 0.0, np.sin(np.pi / 6)])
    g.append(("skewed 30 deg", False, [a, ("rod", np.array([0.3, 0.65, 0.0]), c30)]))
    g.append(("T", False, [a, ("rod", np.array([0.5, 0.65 + HALF, 0.0]), Y)]))
    g.append(("end to end", False, [a, ("rod", np.array([2 * HALF + 0.6, 0, 0.0]), X)]))
    g.append(("parallel", True, [a, ("rod", np.array([0.0, 0.7, 0.0]), X)]))
    g.append(("parallel half", True, [a, ("rod", np.array([1.0, 0.7, 0.0]), X)]))
    g.append(("sphere on side", False, [a, ("ball", np.array([0.5, 0.8, 0.0]), None)]))
    g.append(("sphere at tip", False, [a, ("ball", np.array([1.8, 0.0, 0.0]), None)]))
    g.append(("sphere-sphere", False, [("ball", np.zeros(3), None),
                                       ("ball", np.array([0.8, 0, 0.0]), None)]))
    return g


def closest_st(a0, ua, b0, ub):
    """argmin over [0,1]^2 of |a0 + s ua - b0 - t ub|^2, by enumeration."""
    def dist2(s, t):
        r = a0 + s * ua - b0 - t * ub
        return r @ r
    cands = []
    A = np.array([[ua @ ua, -ua @ ub], [-ua @ ub, ub @ ub]])
    rhs = np.array([-(a0 - b0) @ ua, (a0 - b0) @ ub])
    if abs(np.linalg.det(A)) > 1e-12:
        s, t = np.linalg.solve(A, rhs)
        if 0 <= s <= 1 and 0 <= t <= 1:
            cands.append((s, t))
    for s in (0.0, 1.0):
        t = np.clip(((a0 + s * ua - b0) @ ub) / (ub @ ub), 0, 1)
        cands.append((s, t))
    for t in (0.0, 1.0):
        s = np.clip(((b0 + t * ub - a0) @ ua) / (ua @ ua), 0, 1)
        cands.append((s, t))
    return min(cands, key=lambda st: dist2(*st))


def predict(bodies):
    """Predicted force on each node: list of (n_nodes_of_body, 3) arrays."""
    (ka, ca, axa), (kb, cb, axb) = bodies
    if ka == "ball" and kb == "ball":
        d = cb - ca
        g = np.linalg.norm(d)
        f = max(K_SPHERES * (2 * R_BALL - g), R_BALL * DT) if g < 2 * R_BALL else 0.0
        n = d / g
        return [np.array([-f * n]), np.array([f * n])]
    a0, ua = ca - HALF * axa, 2 * HALF * axa
    if kb == "rod":
        b0, ub = cb - HALF * axb, 2 * HALF * axb
        s, t = closest_st(a0, ua, b0, ub)
        line = (b0 + t * ub) - (a0 + s * ua)
        g = np.linalg.norm(line)
        n = line / g
        f = K * max(2 * R_ROD - g, 0.0)
        return [np.array([-(1 - s) * f * n, -s * f * n]),
                np.array([(1 - t) * f * n, t * f * n])]
    # sphere b against rod a
    frac = np.clip(((cb - a0) @ ua) / (ua @ ua), 0, 1)
    line = (a0 + frac * ua) - cb                 # sphere -> rod
    g = np.linalg.norm(line)
    n = line / g
    f = K * max(R_ROD + R_BALL - g, 0.0)
    return [np.array([(1 - frac) * f * n, frac * f * n]), np.array([-f * n])]


def node_mass(n_nodes, mode):
    """mass of one node in base: sphere pi r^3, rod end node half the rod"""
    if n_nodes == 1:
        return vk.sphere_mass_mode(R_BALL, mode)
    return np.pi * R_ROD**2 * (R_ROD + 2 * HALF) / 2


def measure(x0, x1, mode, engine_mass=None):
    """force on each node of one body (array (n_nodes, 3)) from one step
    from rest: Newtonian in base, mobility inverted in updated"""
    x0, x1 = np.asarray(x0, float), np.asarray(x1, float)
    n = len(x0)
    if mode == "base":
        m = node_mass(n, mode)
        if engine_mass is not None:
            assert abs(engine_mass / n / m - 1) < 1e-12, (engine_mass, m)
        return vk.probe_force(x0, x1, m, DT)
    if n == 1:
        return vk.probe_force_overdamped(x0, x1, vk.sphere_drag(ETA, R_BALL), DT)
    spine = x0[1] - x0[0]
    u = spine / np.linalg.norm(spine)
    g_par, g_perp = vk.rod_cap_drag(ETA, R_ROD, np.linalg.norm(spine))
    dx = x1 - x0
    along = (dx @ u)[:, None] * u[None, :]
    return (g_par * along + g_perp * (dx - along)) / DT


def build_cells(spec, geos):
    cells, owner = [], []
    for gi, (_name, _deg, bodies) in enumerate(geos):
        origin = np.array([-180.0 + SLOT * (gi % 12), 0.0, -180.0 + SLOT * (gi // 12)])
        for bi, (kind, c, ax) in enumerate(bodies):
            cell = {"species": kind, "position": (origin + c).tolist()}
            if ax is not None:
                cell["orientation"] = ax.tolist()
            cells.append(cell)
            owner.append((gi, bi))
    spec["cells"] = cells
    return cells, owner


def main():
    global DATA, FIGS
    mode = vk.current_mode(MODES)
    DATA, FIGS = vk.out_dirs(HERE.parent, mode)
    print(vk.banner(f"F06 collisions_complete (mode {mode})"))
    geos = geometries()
    doc = vk.load_composite_doc(HERE / "composite.yaml")
    spec = vk.sim_config(doc)["spec"]
    spec["forces"][0]["k"] = K
    vk.set_mode(doc, mode, DYNAMICS if mode == "updated" else None)
    cells, owner = build_cells(spec, geos)
    c = vk.build(doc)
    rec = vk.record(c, DT, DT, ["agent_positions", "agent_masses", "agent_ends", "agent_species"])

    def nodes(snap):
        out = []
        for i in range(len(cells)):
            e = rec["agent_ends"][snap][i]
            out.append(np.array(e) if e is not None
                       else np.array([rec["agent_positions"][snap][i]]))
        return out
    n0, n1 = nodes(0), nodes(1)
    masses = rec["agent_masses"][0]

    rows, all_ok, bars = [], True, []
    for gi, (name, deg, bodies) in enumerate(geos):
        idx = [i for i, (g, _b) in enumerate(owner) if g == gi]
        measured = [measure(n0[i], n1[i], mode, masses[i]) for i in idx]
        pred = predict(bodies)
        f_scale = max(np.abs(np.concatenate(pred)).max(), 1e-300)
        total = np.abs(sum(m.sum(axis=0) for m in measured)).max() / f_scale
        cap_err = max(np.abs(m - p).max() for m, p in zip(measured, pred)) / f_scale
        ok = total < TOL and (deg or cap_err < TOL)
        all_ok &= ok
        status = "reported (degenerate)" if deg else vk.verdict(ok)
        split_m = [np.linalg.norm(m, axis=1) for m in measured]
        split_p = [np.linalg.norm(p, axis=1) for p in pred]
        print(f"{name:<16} F = {f_scale:8.4f}  cap error {cap_err:.1e}  sum {total:.1e}  "
              f"caps |F| engine {[np.round(s, 4).tolist() for s in split_m]}  "
              f"predicted {[np.round(s, 4).tolist() for s in split_p]}  {status}")
        for bi, (m, p) in enumerate(zip(measured, pred)):
            for ni in range(len(m)):
                rows.append((name, deg, bi, ni, *m[ni], *p[ni]))
        bars.append((name, deg, split_m, split_p))

    vk.write_csv(DATA / "collisions_complete_caps.csv",
                 ["geometry", "degenerate", "body", "node", "Fx", "Fy", "Fz",
                  "Fx_pred", "Fy_pred", "Fz_pred"], rows)

    plt = vk.plt
    fig, (a, b) = plt.subplots(1, 2, figsize=(10.5, 4.2),
                               gridspec_kw={"width_ratios": [1, 1.6]})
    ds = [0.5, 0.6, 0.7, 0.75, 0.79]
    fm = [bars[i][2][1].sum() for i in range(5)]
    dd = np.linspace(0.45, 0.85, 80)
    a.plot(dd, K * np.maximum(2 * R_ROD - dd, 0), "-", color="k", lw=1, label="k (2r - d)")
    a.plot(ds, fm, "o", mfc="none", color=vk.COLORS[0], label="engine, sum of B's caps")
    a.set_xlabel("axis-axis distance d (um)")
    a.set_ylabel("contact force")
    a.set_title(f"{mode}: crossed rods, force law")
    a.legend(frameon=False, fontsize=10)
    labels, x = [], 0
    for name, deg, sm, sp in bars[5:]:
        flat_m = np.concatenate(sm)
        flat_p = np.concatenate(sp)
        for j in range(len(flat_m)):
            b.bar(x - 0.2, flat_p[j], 0.4, color="0.75", edgecolor="0.4")
            b.bar(x + 0.2, flat_m[j], 0.4, color=vk.COLORS[3] if deg else vk.COLORS[0])
            labels.append(f"{name}\nnode {j}" if j == 0 else f"node {j}")
            x += 1
        x += 0.6
    b.set_xticks([])
    b.set_ylabel("|force| on each node")
    b.set_title("cap split: closest-point prediction (grey) vs engine;\n"
                "pink = exactly parallel rods (degenerate)", fontsize=11)
    ypos = b.get_ylim()[1]
    x = 0
    for name, deg, sm, sp in bars[5:]:
        nn = sum(len(s) for s in sm)
        b.text(x + (nn - 1) / 2, -0.03 * ypos, name.replace(" ", "\n", 1).replace("-", "-\n"), ha="center",
               va="top", fontsize=9)
        x += nn + 0.6
    fig.tight_layout()
    vk.save(fig, FIGS / "collisions_complete.svg")
    print(f"\nOVERALL: {vk.verdict(all_ok)}")
    return 0 if all_ok else 1


if __name__ == "__main__":
    raise SystemExit(main())
