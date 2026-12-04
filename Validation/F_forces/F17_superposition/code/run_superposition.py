"""F17 - superposition: the forces of a model add.

GOAL
    F01-F16 test each force alone. A model lists many; the engine must apply
    each exactly as it would alone and add them, with no force reading
    another's intermediate result (except where that is documented:
    rod_drag_anisotropy scales with the friction constants, and multiplies
    the brownian force on rod nodes across the axis by sqrt(factor)). Also check that
    the two random forces draw the same numbers whatever else is listed, so
    adding a force does not change a seeded run's noise.

SYSTEM (composite.yaml)
    40 um box, x z periodic, y solid floor. A crowded cluster: 3 rods (radius
    0.4, spine 2.0, equal caps: one crossing another with 0.1 um overlap,
    one at 30 deg) and 2 spheres (r 0.5; one touching a rod's cap), next to
    the floor, each with its own initial velocity and eps level. Forces:
    gravity, friction + rod_drag_anisotropy (one unit), stokes_law,
    wall_repulsion, collisions_complete, species_pairs, eps_adhesion,
    rod_harmonic_adhesion, interactions. TIME_STEP 0.01 s.
      (a) each force (unit) alone, and all together, one step;
      (b) brownian and random_walk (rate 50/s): alone, and added to all the
          deterministic forces.

PREDICTION
    F_all = sum_i F_i on every node (one step from the same initial state;
    F = m_n (x_1 - x_0 - dt v_0) / dt^2). For the random forces:
    F_(all + random) - F_all = F_(random alone), node by node; for brownian
    on a rod node, with its component across the rod axis (at the start of
    the step) multiplied by sqrt(perpendicular_factor) (scale_brownian).

MEASUREMENT / PASS
    max |F_all - sum F_i| within 1e-12 x max |F_all|; a random force's kicks
    identical in a repeat run, and equal (within 1e-9 of their own size; the
    subtraction F_(all + random) - F_all carries the rounding of F_all) when
    added to all the other forces.

Run:  PYTHONPATH=$PWD python Validation/F_forces/F17_superposition/code/run_superposition.py
"""
from __future__ import annotations

import copy
import pathlib
import sys

import numpy as np

HERE = pathlib.Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[2] / "common"))
import valkit as vk  # noqa: E402

DATA = HERE.parent / "data"
FIGS = HERE.parent / "figures"
DT = 0.01
TOL = 1e-12


def base_forces():
    doc = vk.load_composite_doc(HERE / "composite.yaml")
    return doc, vk.sim_config(doc)["spec"]["forces"]


def units(forces):
    """Group the force list into units; friction and rod_drag_anisotropy go
    together (the anisotropy is defined relative to friction)."""
    out, fr = [], []
    for f in forces:
        if f["type"] in ("friction", "rod_drag_anisotropy"):
            fr.append(f)
        elif f["type"] == "interactions":
            continue                       # always present: rods need their spine
        else:
            out.append((f["type"], [f]))
    out.insert(1, ("friction + rod_drag_anisotropy", fr))
    return out


def probe(force_list, axes=False):
    doc, _f = base_forces()
    cfg = vk.sim_config(doc)
    cfg["spec"]["forces"] = copy.deepcopy(force_list) + [{"type": "interactions"}]
    comp = vk.build(doc)
    rec = vk.record(comp, DT, DT, ["agent_positions", "agent_masses", "agent_ends"])
    v0 = np.array(cfg["initial_velocities"])
    out, ax = [], []
    for k, (e0, e1, p0, p1, m) in enumerate(zip(rec["agent_ends"][0], rec["agent_ends"][1],
                                                 rec["agent_positions"][0], rec["agent_positions"][1],
                                                 rec["agent_masses"][0])):
        x0 = np.array(e0) if e0 is not None else np.array([p0])
        x1 = np.array(e1) if e1 is not None else np.array([p1])
        out.append(m / len(x0) * (x1 - x0 - DT * v0[k]) / DT**2)
        if axes:
            u = None if e0 is None else (x0[1] - x0[0]) / np.linalg.norm(x0[1] - x0[0])
            ax.extend([u] * len(x0))
    return (np.vstack(out), ax) if axes else np.vstack(out)


def main():
    DATA.mkdir(exist_ok=True)
    FIGS.mkdir(exist_ok=True)
    print(vk.banner("F17 superposition"))
    _doc, forces = base_forces()
    us = units(forces)
    alone = {}
    for name, fl in us:
        alone[name] = probe(fl)
    alone["interactions only (spine)"] = probe([])
    spine_only = alone["interactions only (spine)"]
    f_all = probe([f for f in forces if f["type"] != "interactions"])
    # the spine runs in every probe: count it once
    total = sum(alone[n] for n, _ in us) - (len(us) - 1) * alone["interactions only (spine)"]
    scale = np.abs(f_all).max()
    err = np.abs(f_all - total).max() / scale
    ok_a = err < TOL
    print(f"(a) {len(us)} force units on {len(f_all)} nodes: |F_all| up to {scale:.3f}; "
          f"max |F_all - sum of alone| / max |F_all| = {err:.1e}  {vk.verdict(ok_a)}")
    rows = []
    for name, _fl in us:
        mag = np.linalg.norm(alone[name], axis=1)
        print(f"      {name:<32} largest node force {mag.max():9.4f}")
        rows.append((name, *np.round(mag, 12)))
    rows.append(("ALL", *np.round(np.linalg.norm(f_all, axis=1), 12)))
    rows.append(("SUM of alone", *np.round(np.linalg.norm(total, axis=1), 12)))

    # (b) random forces
    det = [f for f in forces if f["type"] != "interactions"]
    _, node_axes = probe([], axes=True)
    aniso = next((f for f in det if f["type"] == "rod_drag_anisotropy"), None)
    sqrt_f = np.sqrt(aniso.get("perpendicular_factor", 2.0)) \
        if aniso and aniso.get("scale_brownian", True) else 1.0
    ok_b = True
    rand_rows = []
    for rf in ({"type": "brownian", "constant": 0.3}, {"type": "random_walk", "constant": 0.3, "rate": 50.0}):
        r_alone = probe([rf]) - alone["interactions only (spine)"]
        r_again = probe([rf]) - alone["interactions only (spine)"]
        r_in = probe(det + [rf]) - f_all
        expect = r_alone.copy()
        if rf["type"] == "brownian":           # scaled across rod axes
            for i, u in enumerate(node_axes):
                if u is not None:
                    par = np.dot(expect[i], u) * u
                    expect[i] = par + sqrt_f * (expect[i] - par)
        s = np.abs(r_alone).max()
        e1 = np.abs(r_alone - r_again).max() / max(s, 1e-300)
        e2 = np.abs(r_in - expect).max() / max(s, 1e-300)
        nz = int((np.linalg.norm(r_alone, axis=1) > 0).sum())
        ok = e1 == 0.0 and e2 < 1e-9 and s > 0
        ok_b &= ok
        print(f"(b) {rf['type']:<12} kicked {nz}/{len(f_all)} nodes, |kick| up to {s:.3f}: repeat run identical "
              f"({e1:.1e}); with all forces added, its part differs by {e2:.1e}  {vk.verdict(ok)}")
        rand_rows.append((rf["type"], nz, s, e1, e2, vk.verdict(ok)))

    vk.write_csv(DATA / "superposition_node_forces.csv",
                 ["force_unit"] + [f"node{i}_|F|" for i in range(len(f_all))], rows)
    vk.write_csv(DATA / "superposition_random.csv",
                 ["force", "nodes_kicked", "max_kick", "repeat_diff_rel", "in_all_diff_rel", "verdict"],
                 rand_rows)

    plt = vk.plt
    fig, (a, b) = plt.subplots(1, 2, figsize=(11, 4.0), gridspec_kw={"width_ratios": [1, 1.3]})
    x, y = total.ravel(), f_all.ravel()
    lim = 1.1 * np.abs(np.r_[x, y]).max()
    a.plot([-lim, lim], [-lim, lim], "-", color="0.7", lw=1)
    a.plot(x, y, "o", ms=5, mfc="none", color=vk.COLORS[0])
    a.set_xscale("symlog", linthresh=0.1)
    a.set_yscale("symlog", linthresh=0.1)
    a.set_xlabel("sum of each force alone (x, y, z of 8 nodes)")
    a.set_ylabel("all forces together")
    a.set_title(f"superposition: max deviation {err:.0e} of max |F|")
    names = [n for n, _ in us]
    mags = [np.abs(alone[n] - spine_only).max() for n in names]
    b.barh(range(len(names)), mags, color=vk.COLORS[1])
    b.set_xscale("log")
    b.set_yticks(range(len(names)), names, fontsize=9)
    b.invert_yaxis()
    b.set_xlabel("largest node force when acting alone")
    b.set_title("the forces in the cluster")
    fig.tight_layout()
    vk.save(fig, FIGS / "superposition.svg")
    all_ok = ok_a and ok_b
    print(f"(spine alone at t = 0: largest node force {np.abs(spine_only).max():.1e}; caps start "
          f"with equal velocities)")
    print(f"\nOVERALL: {vk.verdict(all_ok)}")
    return 0 if all_ok else 1


if __name__ == "__main__":
    raise SystemExit(main())
