"""F11 - `eps_adhesion`: a Hill-shaped EPS attraction set by each cell's eps level.

GOAL
    Check the port extension `eps_adhesion`: the Hill profile against the
    CENTRE distance, that the amplitude is the SUM of the two cells'
    eps_level (with the default `eps` for a cell that has none), the hill
    exponent, the cut-off at `range`, that it acts between nodes (rod caps),
    and what the `max_bonds` nearest-partner limit does.

SYSTEM (composite.yaml, then probe cells placed here, 12 um apart)
    200 um periodic box; spheres r = 0.5 and rods (radius 0.4, spine 2.0)
    at rest; only eps_adhesion acts (plus the rod spine, zero at t = 0):
    strength 1.5, lambda 2 (K = lambda/2 = 1), range 3 um, default eps 0.3.
    Per-cell levels are set with the composite's `initial_eps_levels`.
      (a) pairs with levels (1, 1), (1, 0.5), (0.5, 0.16), (0.16, 0.16),
          (1, default), (default, default); centre distance r = 0.1 .. 3.3;
          hill 1; and (1, 1) again with hill 4;
      (b) max_bonds: a hub with 4 partners at r = 1.0, 1.4, 1.8, 2.2
          (+x, +y, -x, -y), all level 1, max_bonds in {0, 1, 2, 4};
      (c) a rod (level 0.5) and a sphere (level 1): end-on, sphere 1.5 um
          from cap 1 (cap 0 3.5 um away, out of range); side-on, sphere
          1.2 um above the rod's centre (1.562 um from each cap).
    TIME_STEP 0.01 s.
    MODE: updated only (eps_adhesion and per-cell eps levels are port
    extensions; base refuses them). Dynamics: viscosity ETA = 1 pN s/um^2,
    temperature 0 (no noise).

PREDICTION (forces.rs, eps_pair; world.rs force loop)
    For nodes of different cells at centre distance 0 < r < range:
        |F| = strength (e_i + e_j) K^h / (K^h + r^h),  K = lambda / 2,
    attractive along the line of centres; e = eps_level or `eps` if unset.
    max_bonds = n > 0, the "mutual nearest" rule: a pair acts only if each
    node is among the other's n nearest partners in range (ranked by
    distance, then node index), so it pulls both nodes or neither.
    (Until 2026-12-03 the cap was applied per node, which let a far partner
    pull a hub that did not pull back; F11 first measured net forces of 1.07
    and 2.30 on the hub group. The engine now uses the mutual rule.)

MEASUREMENT / PASS (updated)
    One step of the overdamped update moves a node by dx = dt M F (T = 0:
    no noise). A sphere: M = 1/gamma, gamma = 6 pi ETA r, so F = gamma dx/dt.
    A rod end node with unit axis u (from its two nodes at the start of the
    step): M = uu/g_par + (I - uu)/g_perp (vk.rod_cap_drag), so
    F = [g_par uu + g_perp (I - uu)] dx / dt. Every component within 1e-9
    (relative to strength) of the prediction; the forces of each group sum
    to zero (within 1e-9 x strength) for every max_bonds.

Run:  PYTHONPATH=$PWD python Validation/F_forces/F11_eps_adhesion/code/run_eps_adhesion.py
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
STRENGTH, LAMBDA, RANGE, EPS_DEFAULT = 1.5, 2.0, 3.0, 0.3
K = 0.5 * LAMBDA
SLOT = 12.0
TOL = 1e-9


def profile(r, amp, hill):
    r = np.asarray(r, float)
    return np.where((r > 0) & (r < RANGE), STRENGTH * amp * K**hill / (K**hill + r**hill), 0.0)


def predict(nodes, hill, max_bonds):
    """nodes: list of (position, cell index, level). Force on every node.
    max_bonds = n > 0: the mutual-nearest rule - a pair acts only if each
    node is among the other's n nearest partners in range (ties by index)."""
    pairs = {}
    for a, (p, ca, e) in enumerate(nodes):
        for b, (q, cb, f) in enumerate(nodes):
            if cb == ca:
                continue
            r = np.linalg.norm(q - p)
            if 0 < r < RANGE:
                pairs[(a, b)] = r
    cut = {}
    for a in range(len(nodes)):
        keys = sorted((r, b) for (x, b), r in pairs.items() if x == a)
        cut[a] = keys[max_bonds - 1] if (max_bonds > 0 and len(keys) > max_bonds) else (np.inf, np.inf)
    out = [np.zeros(3) for _ in nodes]
    for (a, b), r in pairs.items():
        if max_bonds > 0 and not ((r, b) <= cut[a] and (r, a) <= cut[b]):
            continue
        p, q = nodes[a][0], nodes[b][0]
        out[a] = out[a] + profile(r, nodes[a][2] + nodes[b][2], hill) * (q - p) / r
    return np.array(out)


def node_force(x0, x1, r):
    """Updated mode, T = 0: the force on each node of one cell from its
    first step, inverting dx = dt M F (sphere or rod end node)."""
    x0, x1 = np.asarray(x0, float), np.asarray(x1, float)
    dx = x1 - x0
    if len(x0) == 1:
        return vk.sphere_drag(ETA, r) * dx / DT
    axis = x0[1] - x0[0]
    spine = np.linalg.norm(axis)
    u = axis / spine
    g_par, g_perp = vk.rod_cap_drag(ETA, r, spine)
    d_par = (dx @ u)[:, None] * u
    return (g_par * d_par + g_perp * (dx - d_par)) / DT


def run(groups, hill=1.0, max_bonds=0):
    """groups: list of groups, each a list of bodies (species, centre, axis,
    level or None). Groups go in separate slots. Returns per-group lists of
    (engine node forces, predicted node forces)."""
    bodies = []
    for gi, g in enumerate(groups):
        origin = np.array([-90.0 + SLOT * (gi % 15), -90.0 + SLOT * (gi // 15), 0.0])
        for sp, c, ax, lev in g:
            bodies.append((gi, sp, origin + c, ax, lev))
    # cells with an explicit level first: initial_eps_levels covers a prefix
    order = sorted(range(len(bodies)), key=lambda k: bodies[k][4] is None)
    bodies = [bodies[k] for k in order]
    doc = vk.load_composite_doc(HERE / "composite.yaml")
    cfg = vk.sim_config(doc)
    spec = cfg["spec"]
    spec["forces"][0].update(hill=hill, max_bonds=max_bonds)
    cells = []
    for _g, sp, c, ax, _l in bodies:
        cell = {"species": sp, "position": c.tolist()}
        if ax is not None:
            cell["orientation"] = list(ax)
        cells.append(cell)
    spec["cells"] = cells
    cfg["initial_eps_levels"] = [b[4] for b in bodies if b[4] is not None]
    vk.set_mode(doc, "updated", dynamics=DYNAMICS)
    comp = vk.build(doc)
    rec = vk.record(comp, DT, DT, ["agent_positions", "agent_ends"])
    radii = list(vk.world_of(comp).radii())

    def nodes(k):
        return [np.array(e) if e is not None else np.array([p])
                for e, p in zip(rec["agent_ends"][k], rec["agent_positions"][k])]
    n0, n1 = nodes(0), nodes(1)
    results = []
    for gi in range(len(groups)):
        idx = [k for k, b in enumerate(bodies) if b[0] == gi]
        f_eng = np.vstack([node_force(n0[k], n1[k], radii[k]) for k in idx])
        pn = [(q, k, bodies[k][4] if bodies[k][4] is not None else EPS_DEFAULT)
              for k in idx for q in n0[k]]
        results.append((f_eng, predict(pn, hill, max_bonds)))
    return results


def ball(c, lev):
    return ("ball", np.asarray(c, float), None, lev)


def main():
    mode = vk.current_mode(MODES)
    DATA, FIGS = vk.out_dirs(HERE.parent, mode)
    print(vk.banner(f"F11 eps_adhesion (mode {mode})"))
    rows, all_ok = [], True
    rs = np.round(np.linspace(0.1, 3.3, 17), 4)

    # (a) level pairs and hill
    level_pairs = [(1.0, 1.0), (1.0, 0.5), (0.5, 0.16), (0.16, 0.16), (1.0, None), (None, None)]
    curves = []
    for hill, pairs in [(1.0, level_pairs), (4.0, [(1.0, 1.0)])]:
        groups, labels = [], []
        for ea, eb in pairs:
            for r in rs:
                groups.append([ball([0, 0, 0], ea), ball([r, 0, 0], eb)])
                labels.append((ea, eb, r))
        res = run(groups, hill)
        for (ea, eb), k0 in zip(pairs, range(0, len(groups), len(rs))):
            chunk = res[k0:k0 + len(rs)]
            err = max(np.abs(fe - fp).max() for fe, fp in chunk) / STRENGTH
            newton = max(np.abs(fe.sum(axis=0)).max() for fe, _ in chunk) / STRENGTH
            ok = err < TOL and newton < TOL
            all_ok &= ok
            amp = (EPS_DEFAULT if ea is None else ea) + (EPS_DEFAULT if eb is None else eb)
            name = f"({'default' if ea is None else ea}, {'default' if eb is None else eb})"
            print(f"(a) hill {hill:g} levels {name:<20} amp {amp:.2f}: max error {err:.1e}, "
                  f"sum of forces {newton:.1e}  {vk.verdict(ok)}")
            pull = np.array([fe[0, 0] for fe, _ in chunk])  # left cell pulled to +x
            curves.append((hill, name, amp, pull))
            for r, (fe, fp) in zip(rs, chunk):
                rows.append(("a", hill, name, amp, r, 0, fe[0, 0], fp[0, 0], vk.verdict(ok)))

    # (b) max_bonds on a hub
    hub = [ball([0, 0, 0], 1.0), ball([1.0, 0, 0], 1.0), ball([0, 1.4, 0], 1.0),
           ball([-1.8, 0, 0], 1.0), ball([0, -2.2, 0], 1.0)]
    hub_res = {}
    for mb in (0, 1, 2, 4):
        (fe, fp), = run([hub], 1.0, mb)
        err = np.abs(fe - fp).max() / STRENGTH
        net = np.abs(fe.sum(axis=0)).max()
        ok = err < TOL and net < TOL * STRENGTH
        all_ok &= ok
        hub_res[mb] = (fe, fp)
        print(f"(b) max_bonds {mb}: hub force {np.round(fe[0, :2], 6).tolist()}, "
              f"net force on the group {net:.1e}; max error {err:.1e}  {vk.verdict(ok)}")
        for k, (a, b) in enumerate(zip(fe, fp)):
            rows.append(("b", 1.0, f"node {k}", 2.0, "", mb, *a[:1], *b[:1], vk.verdict(ok)))

    # (c) rod and sphere
    rod = ("rod", np.zeros(3), (1.0, 0.0, 0.0), 0.5)
    groups = [[rod, ball([2.5, 0, 0], 1.0)], [rod, ball([0, 1.2, 0], 1.0)]]
    for lab, (fe, fp) in zip(["end-on", "side-on"], run(groups)):
        err = np.abs(fe - fp).max() / STRENGTH
        net = np.abs(fe.sum(axis=0)).max() / STRENGTH
        ok = err < TOL and net < TOL
        all_ok &= ok
        print(f"(c) rod {lab}: |F| on caps {np.round(np.linalg.norm(fe[:2], axis=1), 6).tolist()}, "
              f"on sphere {np.linalg.norm(fe[2]):.6f}; max error {err:.1e}  {vk.verdict(ok)}")
        rows.append(("c", 1.0, lab, 1.5, "", 0, np.linalg.norm(fe[2]), np.linalg.norm(fp[2]),
                     vk.verdict(ok)))

    vk.write_csv(DATA / "eps_adhesion.csv",
                 ["case", "hill", "levels_or_node", "amplitude", "r", "max_bonds",
                  "F_engine", "F_predicted", "verdict"], rows)

    plt = vk.plt
    fig, (a, b) = plt.subplots(1, 2, figsize=(11, 3.9))
    rr = np.linspace(0.02, 3.4, 300)
    for k, (hill, name, amp, pull) in enumerate(curves):
        col = vk.COLORS[k % len(vk.COLORS)]
        ls = "-" if hill == 1 else "--"
        a.plot(rr, profile(rr, amp, hill), ls, color=col, lw=1.1,
               label=f"{name}, h = {hill:g}")
        a.plot(rs, pull, "o", ms=4, mfc="none", color=col)
    a.axvline(RANGE, color="0.6", lw=0.8, ls=":")
    a.set_xlabel("centre distance r (um)")
    a.set_ylabel("attraction")
    a.set_title("profile: engine (o) vs s(e$_i$+e$_j$)K$^h$/(K$^h$+r$^h$)")
    a.legend(frameon=False, fontsize=8)
    dist = [1.0, 1.4, 1.8, 2.2]
    w = 0.18
    for k, mb in enumerate((0, 1, 2, 4)):
        fe, fp = hub_res[mb]
        b.bar(np.arange(5) + (k - 1.5) * w, np.linalg.norm(fe, axis=1), w,
              color=vk.COLORS[k], label=f"max_bonds {mb}")
        b.plot(np.arange(5) + (k - 1.5) * w, np.linalg.norm(fp, axis=1), "k_", ms=8)
    b.set_xticks(range(5), ["hub"] + [f"r = {d}" for d in dist])
    b.set_ylabel("|F| on node")
    b.set_title("hub with 4 partners (bars engine, - predicted)")
    b.legend(frameon=False, fontsize=8)
    fig.tight_layout()
    vk.save(fig, FIGS / "eps_adhesion.svg")
    print(f"\nOVERALL: {vk.verdict(all_ok)}")
    return 0 if all_ok else 1


if __name__ == "__main__":
    raise SystemExit(main())
