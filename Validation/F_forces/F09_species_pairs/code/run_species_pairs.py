"""F09 - `species_pairs`: short-range attraction/repulsion by species pair.

GOAL
    Check the port extension `species_pairs`: the profile against the surface
    gap, the sign (attract / repel) and size from the species table, that
    the table is symmetric and unlisted pairs feel nothing, that contact
    (gap <= 0) and gap >= range give nothing, and that for rods the force acts
    between NODES (end caps), not between the rod's axis and its partner.

SYSTEM (composite.yaml, then probe pairs placed here, 12 um apart)
    Spheres r = 0.5 of species A, B, C; rods R (radius 0.4, spine 2.0).
    Table: A-A +1, A-B -2, B-C +0.5, R-A +1; all others 0. range 1.5 um.
      (a) gap sweep -0.2 .. 1.7 um for A-A, A-B, B-A (order swapped), B-C;
      (b) unlisted pairs A-C, B-B, C-C at gap 0.5;
      (c) a sphere A 0.5 um from cap 1 of a rod R (end-on), and one 0.3 um
          from the middle of the rod's side (1.3 um from either cap centre).
    Everything at rest; only species_pairs acts (plus the rod spine, zero
    at t = 0). TIME_STEP 0.01 s.
    MODE: updated only (species_pairs is a port extension; base refuses
    it). Dynamics: viscosity ETA = 1 pN s/um^2, temperature 0 (no noise).

PREDICTION (forces.rs, SpeciesPairs)
    For nodes of different cells, surface gap g = d - r_i - r_j:
        0 < g < range:  F = s (1 - g / range) along the line of centres,
                        towards the partner for s > 0, away for s < 0;
        otherwise 0.   s = table[species_i][species_j], symmetric, 0 if unset.
    (c) the force is summed over the rod's two NODES, each with its own gap:
        end-on, cap 1 is 0.5 um away (pulled with 1 - 0.5/1.5 = 0.667) and
        cap 0 is 2.5 um away (out of range); side-on, the sphere is 0.3 um
        from the rod's surface but 1.562 - 0.9 = 0.662 um from each cap, so
        each cap is pulled with 0.559 and the sphere feels 0.858 - not the
        1 - 0.3/1.5 = 0.8 a force measured from the rod's surface would give.

MEASUREMENT / PASS (updated)
    One step of the overdamped update moves a node by dx = dt M F (T = 0:
    no noise). A sphere: M = 1/gamma, gamma = 6 pi ETA r, so F = gamma dx/dt.
    A rod end node with unit axis u (from its two nodes at the start of the
    step): M = uu/g_par + (I - uu)/g_perp (vk.rod_cap_drag), so
    F = [g_par uu + g_perp (I - uu)] dx / dt. Every component within 1e-9
    (relative to the largest |s|) of the prediction; pair forces sum to zero.

Run:  PYTHONPATH=$PWD python Validation/F_forces/F09_species_pairs/code/run_species_pairs.py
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
RANGE = 1.5
TABLE = {("A", "A"): 1.0, ("A", "B"): -2.0, ("B", "C"): 0.5, ("R", "A"): 1.0}
RADIUS = {"A": 0.5, "B": 0.5, "C": 0.5, "R": 0.4}
SLOT = 12.0
TOL = 1e-9


def s_of(a, b):
    return TABLE.get((a, b), TABLE.get((b, a), 0.0))


def pair_force(pi, ri, si, pj, rj, sj):
    """Force on node i from node j."""
    line = pi - pj
    d = np.linalg.norm(line)
    g = d - ri - rj
    s = s_of(si, sj)
    if s == 0.0 or g <= 0.0 or g >= RANGE:
        return np.zeros(3)
    return -s * (1 - g / RANGE) * line / d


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


def main():
    mode = vk.current_mode(MODES)
    DATA, FIGS = vk.out_dirs(HERE.parent, mode)
    print(vk.banner(f"F09 species_pairs (mode {mode})"))
    # each body: (species, centre, axis or None); each case: (label, gap, [b1, b2])
    cases = []
    gaps = np.round(np.linspace(-0.2, 1.7, 20), 4)
    for sa, sb in [("A", "A"), ("A", "B"), ("B", "A"), ("B", "C")]:
        for g in gaps:
            d = RADIUS[sa] + RADIUS[sb] + g
            cases.append((f"{sa}-{sb}", g, [(sa, np.zeros(3), None), (sb, np.array([d, 0, 0.0]), None)]))
    for sa, sb in [("A", "C"), ("B", "B"), ("C", "C")]:
        cases.append((f"{sa}-{sb} (unset)", 0.5, [(sa, np.zeros(3), None),
                                                  (sb, np.array([1.5, 0, 0.0]), None)]))
    # rod along x, caps at x = -1, +1
    x_end = 1.0 + 0.4 + 0.5 + 0.5           # sphere 0.5 um beyond cap 1's surface
    cases.append(("R-A end-on", 0.5, [("R", np.zeros(3), np.array([1.0, 0, 0])),
                                      ("A", np.array([x_end, 0, 0.0]), None)]))
    cases.append(("R-A side-on", 0.3, [("R", np.zeros(3), np.array([1.0, 0, 0])),
                                       ("A", np.array([0.0, 0.4 + 0.5 + 0.3, 0.0]), None)]))

    doc = vk.load_composite_doc(HERE / "composite.yaml")
    spec = vk.sim_config(doc)["spec"]
    cells = []
    for ci, (_l, _g, bodies) in enumerate(cases):
        origin = np.array([-190.0 + SLOT * (ci % 30), 0.0, -190.0 + SLOT * (ci // 30)])
        for sp, c, ax in bodies:
            cell = {"species": sp, "position": (origin + c).tolist()}
            if ax is not None:
                cell["orientation"] = ax.tolist()
            cells.append(cell)
    spec["cells"] = cells
    vk.set_mode(doc, "updated", dynamics=DYNAMICS)
    comp = vk.build(doc)
    rec = vk.record(comp, DT, DT, ["agent_positions", "agent_ends"])
    radii = list(vk.world_of(comp).radii())

    def nodes(k):
        return [np.array(e) if e is not None else np.array([p])
                for e, p in zip(rec["agent_ends"][k], rec["agent_positions"][k])]
    n0, n1 = nodes(0), nodes(1)

    rows, all_ok, curves = [], True, {}
    for ci, (label, g, bodies) in enumerate(cases):
        i, j = 2 * ci, 2 * ci + 1
        fi = node_force(n0[i], n1[i], radii[i])
        fj = node_force(n0[j], n1[j], radii[j])
        (si, _ci, _ai), (sj, _cj, _aj) = bodies
        ri, rj = RADIUS[si], RADIUS[sj]
        pi_nodes, pj_nodes = n0[i], n0[j]
        pred_i = np.array([sum(pair_force(p, ri, si, q, rj, sj) for q in pj_nodes) for p in pi_nodes])
        pred_j = np.array([sum(pair_force(q, rj, sj, p, ri, si) for p in pi_nodes) for q in pj_nodes])
        err = max(np.abs(fi - pred_i).max(), np.abs(fj - pred_j).max()) / 2.0
        newton = np.abs(fi.sum(axis=0) + fj.sum(axis=0)).max() / 2.0
        ok = err < TOL and newton < TOL
        all_ok &= ok
        # signed force on body j along +x (towards / away from i)
        f_along = fj.sum(axis=0) @ (n0[j].mean(axis=0) - n0[i].mean(axis=0)) / \
            np.linalg.norm(n0[j].mean(axis=0) - n0[i].mean(axis=0))
        rows.append((label, g, *fi.sum(axis=0), *fj.sum(axis=0), f_along, err, vk.verdict(ok)))
        curves.setdefault(label, []).append((g, -f_along))
        if "-" in label and len(label) <= 3:
            continue
        caps = np.round(np.linalg.norm(fi, axis=1), 6).tolist()
        print(f"{label:<14} gap {g:<5} |F| on body 1 nodes {caps}, on body 2 "
              f"{np.round(np.linalg.norm(fj, axis=1), 6).tolist()}  err {err:.1e}  {vk.verdict(ok)}")
    for label in ["A-A", "A-B", "B-A", "B-C"]:
        e = max(r[-2] for r in rows if r[0] == label)
        okl = all(r[-1] == "PASS" for r in rows if r[0] == label)
        print(f"{label:<14} 20 gaps -0.2 .. 1.7: max error {e:.1e}  {vk.verdict(okl)}")
    vk.write_csv(DATA / "species_pairs.csv",
                 ["pair", "gap", "F1x", "F1y", "F1z", "F2x", "F2y", "F2z",
                  "F2_along_separation", "max_err", "verdict"], rows)

    plt = vk.plt
    fig, ax = plt.subplots(figsize=(5.6, 3.9))
    gg = np.linspace(-0.2, 1.7, 200)
    for k, (label, s) in enumerate([("A-A", 1.0), ("A-B", -2.0), ("B-C", 0.5)]):
        pred = np.where((gg > 0) & (gg < RANGE), s * (1 - gg / RANGE), 0.0)
        ax.plot(gg, pred, "-", color=vk.COLORS[k], lw=1.1, label=f"{label}, s = {s:g}")
        pts = np.array(curves[label])
        ax.plot(pts[:, 0], pts[:, 1], "o", ms=4, mfc="none", color=vk.COLORS[k])
    pts = np.array(curves["B-A"])
    ax.plot(pts[:, 0], pts[:, 1], "x", ms=5, color=vk.COLORS[1], label="B-A (order swapped)")
    ax.axhline(0, color="0.6", lw=0.8)
    ax.set_xlabel("surface gap g (um)")
    ax.set_ylabel("attraction (+) / repulsion (-)")
    ax.set_title("species_pairs: engine (symbols) vs s(1 - g/range)")
    ax.legend(frameon=False, fontsize=9)
    fig.tight_layout()
    vk.save(fig, FIGS / "species_pairs.svg")
    print(f"\nOVERALL: {vk.verdict(all_ok)}")
    return 0 if all_ok else 1


if __name__ == "__main__":
    raise SystemExit(main())
