"""F05 - sphere-sphere contact force (`collisions`).

MODES
    base and updated. The force law is the same in both; only the update
    rule that turns it into motion (and so the measurement) differs.

GOAL
    Check the contact repulsion between two spheres: its size against overlap
    (the force law), its direction, Newton's third law, the use of both radii,
    the minimum-push floor inherited from Java, and that a released
    overlapping pair separates along exactly the path the integrator predicts.

SYSTEM (composite.yaml, then built per condition here)
    300 um periodic box; force `collisions` only, spring constant
    k = COLLISION_SPRING_CONSTANT; spheres at rest.
    (a) Force law: 24 independent pairs of r = 0.5 spheres, 10 um apart from
        each other, centre distances d from 0.5 to 1.05 um (plus three within
        1e-3 of contact, where the floor takes over); k in {10, 75, 200}.
    (b) Unequal radii: 10 pairs r = 0.5 / r = 1.0, d from 0.8 to 1.55; k = 75.
    (c) Relaxation: one pair at d = 0.6, 3 s; base adds friction gamma = 2.
    TIME_STEP 0.01 s.
    updated: same pairs; "dynamics" viscosity eta = 1 pN s/um^2, temperature
    0 (no noise), so every sphere has drag gamma = 6 pi eta r (9.42 for
    r = 0.5). Stability: dt < gamma_min / k_max = 9.42 / 200 = 0.047.

PREDICTION (forces.rs, collision_force)
    overlap  delta = r1 + r2 - d;  for delta > 0 each sphere is pushed away
    from the other with
        |F| = max(k delta, min(r1, r2) dt)
    and nothing for delta <= 0. The floor min(r) dt is a length times a time
    used as a force (as in Java); with dt = 0.01 and r = 0.5 it is 0.005.

MEASUREMENT
    base: (a), (b) one step from rest; F = m (x1 - x0) / dt^2
    (valkit.probe_force), m = pi r^3 (Java). (c) the full trajectory against
    the integrator x' = x + dt v + dt^2 F/m re-implemented in numpy with the
    same force law.
    updated: (a), (b) one step, F = gamma (x1 - x0) / dt
    (valkit.probe_force_overdamped), gamma = 6 pi eta r of each sphere.
    (c) the trajectory against x' = x + dt F / gamma in numpy. While k delta
    exceeds the floor the overlap shrinks by the factor 1 - 2 k dt / gamma
    (= 0.84 here) per step, so the pair stops at contact with no coasting.

PASS
    Probed forces match the law to 1e-9 (relative to the largest force) and
    sum to zero per pair; the relaxation path matches the reference to 1e-9.
    updated also: the pair never separates beyond contact by more than one
    floor push, 2 r_min dt^2 / gamma (no overshoot).

Run:  PYTHONPATH=$PWD python Validation/F_forces/F05_collisions/code/run_collisions.py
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
MODE = "base"
ETA = 1.0                       # updated: viscosity, pN s / um^2
DYNAMICS = {"viscosity": ETA, "temperature": 0.0}
DT = 0.01
SPACING = 10.0
D_EQUAL = np.concatenate([np.linspace(0.5, 1.05, 21), [0.9990, 0.9996, 0.99995]])
D_UNEQUAL = np.linspace(0.8, 1.55, 10)
TOL = 1e-9


def law(d, r1, r2, k):
    delta = r1 + r2 - d
    return np.where(delta > 0, np.maximum(k * delta, min(r1, r2) * DT), 0.0)


def probe(pairs, k):
    """pairs: list of (species_a, species_b, d). One step from rest; returns
    (radii, force on the first sphere along +x, force on the second)."""
    doc = vk.load_composite_doc(HERE / "composite.yaml")
    spec = vk.sim_config(doc)["spec"]
    spec["constants"]["COLLISION_SPRING_CONSTANT"] = k
    cells = []
    for i, (sa, sb, d) in enumerate(pairs):
        y = -140.0 + SPACING * (i % 28)
        z = -140.0 + SPACING * (i // 28)
        cells += [{"species": sa, "position": [0.0, y, z]},
                  {"species": sb, "position": [float(d), y, z]}]
    spec["cells"] = cells
    vk.set_mode(doc, MODE, DYNAMICS if MODE == "updated" else None)
    c = vk.build(doc)
    rec = vk.record(c, DT, DT, ["agent_positions", "agent_masses", "agent_radii"])
    x0, x1 = np.array(rec["agent_positions"][0]), np.array(rec["agent_positions"][1])
    r = np.array(rec["agent_radii"][0])
    if MODE == "base":
        m = vk.sphere_mass_mode(r, "base")[:, None]
        assert np.allclose(np.array(rec["agent_masses"][0]), m[:, 0], rtol=1e-12, atol=0)
        f = vk.probe_force(x0, x1, m, DT)
    else:
        f = vk.probe_force_overdamped(x0, x1, vk.sphere_drag(ETA, r)[:, None], DT)
    return r[0::2], r[1::2], f[0::2], f[1::2]


def relaxation(k=75.0, gamma=2.0, d0=0.6, t_end=3.0):
    doc = vk.load_composite_doc(HERE / "composite.yaml")
    spec = vk.sim_config(doc)["spec"]
    spec["constants"]["COLLISION_SPRING_CONSTANT"] = k
    spec["forces"].append({"type": "friction", "constant": gamma})
    spec["cells"][1]["position"] = [d0, 0.0, 0.0]
    vk.set_mode(doc, MODE, DYNAMICS if MODE == "updated" else None)   # updated drops friction
    c = vk.build(doc)
    rec = vk.record(c, t_end, DT, ["agent_positions", "agent_masses"])
    xs = np.array([[p[0][0], p[1][0]] for p in rec["agent_positions"]])
    m = vk.sphere_mass_mode(0.5, "base")
    g_s = vk.sphere_drag(ETA, 0.5)
    # numpy reference: both spheres, same integrator, same force law
    ref = np.zeros((len(rec["step"]), 2))
    x, v = np.array([0.0, d0]), np.zeros(2)
    ref[0] = x
    n_steps = rec["step"][-1]
    traj = [x.copy()]
    for _ in range(n_steps):
        d = x[1] - x[0]
        f = law(d, 0.5, 0.5, k)
        if MODE == "base":
            force = np.array([-f, f]) - gamma * v
            x_new = x + DT * v + DT * DT * force / m
        else:
            x_new = x + DT * np.array([-f, f]) / g_s
        v = (x_new - x) / DT
        x = x_new
        traj.append(x.copy())
    ref = np.array(traj)[rec["step"]]
    return rec["time"], xs, ref


def main():
    global DATA, FIGS, MODE
    MODE = vk.current_mode(MODES)
    DATA, FIGS = vk.out_dirs(HERE.parent, MODE)
    print(vk.banner(f"F05 sphere-sphere collisions (mode {MODE})"))
    all_ok, rows, curves = True, [], []

    for k in [10.0, 75.0, 200.0]:
        r1, r2, f1, f2 = probe([("small", "small", d) for d in D_EQUAL], k)
        pred = law(D_EQUAL, 0.5, 0.5, k)
        scale = pred.max()
        err = np.max(np.abs(f2[:, 0] - pred)) / scale
        err_dir = np.max(np.abs(f1[:, 0] + pred)) / scale
        off_axis = np.max(np.abs(np.concatenate([f1[:, 1:], f2[:, 1:]]))) / scale
        newton = np.max(np.abs(f1 + f2)) / scale
        ok = max(err, err_dir, off_axis, newton) < TOL
        all_ok &= ok
        print(f"equal radii k={k:<5} max law err {err:.1e}, first sphere {err_dir:.1e}, "
              f"off-axis {off_axis:.1e}, F1+F2 {newton:.1e}  {vk.verdict(ok)}")
        for d, fp, fm in zip(D_EQUAL, pred, f2[:, 0]):
            rows.append(("equal", k, 0.5, 0.5, d, fp, fm))
        curves.append((f"r 0.5 + 0.5, k = {k:g}", D_EQUAL, f2[:, 0], pred))

    k = 75.0
    r1, r2, f1, f2 = probe([("small", "big", d) for d in D_UNEQUAL], k)
    pred = law(D_UNEQUAL, 0.5, 1.0, k)
    scale = pred.max()
    err = np.max(np.abs(f2[:, 0] - pred)) / scale
    newton = np.max(np.abs(f1 + f2)) / scale
    ok = err < TOL and newton < TOL and np.allclose(r1, 0.5) and np.allclose(r2, 1.0)
    all_ok &= ok
    print(f"unequal radii (0.5, 1.0) k=75: max law err {err:.1e}, F1+F2 {newton:.1e}  {vk.verdict(ok)}")
    for d, fp, fm in zip(D_UNEQUAL, pred, f2[:, 0]):
        rows.append(("unequal", k, 0.5, 1.0, d, fp, fm))
    curves.append(("r 0.5 + 1.0, k = 75", D_UNEQUAL, f2[:, 0], pred))

    t, xs, ref = relaxation()
    err = np.max(np.abs(xs - ref))
    sep_end = xs[-1, 1] - xs[-1, 0]
    ok = err < TOL
    all_ok &= ok
    drag_note = "gamma 2" if MODE == "base" else f"overdamped, gamma {vk.sphere_drag(ETA, 0.5):.3f}"
    print(f"relaxation from d = 0.6 (k 75, {drag_note}): max |x - reference| {err:.1e}; "
          f"final separation {sep_end:.6f}  {vk.verdict(ok)}")
    if MODE == "updated":
        sep = xs[:, 1] - xs[:, 0]
        over = sep.max() - 1.0
        bound = 2 * 0.5 * DT * DT / vk.sphere_drag(ETA, 0.5)
        ok = over <= bound + 1e-15 and np.all(np.diff(sep) >= -1e-15)
        all_ok &= ok
        print(f"no overshoot: separation rises monotonically to {sep.max():.9f}, past contact by "
              f"{over:.1e} <= one floor push {bound:.1e}  {vk.verdict(ok)}")

    vk.write_csv(DATA / "collision_force_law.csv",
                 ["case", "k", "r1", "r2", "centre_distance", "F_predicted", "F_engine"], rows)
    vk.write_csv(DATA / "collision_relaxation.csv",
                 ["t", "x1_engine", "x2_engine", "x1_reference", "x2_reference"],
                 [(tt, *a, *b) for tt, a, b in zip(t, xs, ref)])

    plt = vk.plt
    fig, (a, b) = plt.subplots(1, 2, figsize=(9.4, 3.8))
    reach = {"r 0.5 + 1.0, k = 75": 1.5}
    for kk, (lab, d, fm, fp) in enumerate(curves):
        col = vk.COLORS[kk]
        delta = reach.get(lab, 1.0) - d
        keep = delta > 0
        order = np.argsort(delta[keep])
        a.loglog(delta[keep][order], fp[keep][order], "-", color=col, lw=1.1, label=lab)
        a.loglog(delta[keep], fm[keep], "o", ms=4, mfc="none", color=col)
    a.axhline(0.5 * DT, color="0.5", ls=":", lw=1)
    a.text(2e-4, 0.5 * DT * 1.3, "floor r$_{min}$dt = 0.005", fontsize=10, color="0.4")
    a.set_xlabel("overlap $\\delta$ = r$_1$ + r$_2$ - d (um)")
    a.set_ylabel("repulsive force")
    a.set_title(f"{MODE}: force law, engine (o) vs max(k$\\delta$, r$_{{min}}$dt)", fontsize=11)
    a.legend(frameon=False, fontsize=9, loc="lower right")
    b.plot(t, xs[:, 1] - xs[:, 0], "o", ms=3, mfc="none", color=vk.COLORS[0], label="engine")
    b.plot(t, ref[:, 1] - ref[:, 0], "-", color="k", lw=1, label="numpy reference")
    b.axhline(1.0, color="0.6", ls=":", lw=1)
    b.set_xlabel("time (s)")
    b.set_ylabel("centre distance (um)")
    b.set_title("release from d = 0.6 (k 75, " + ("friction $\\gamma$ 2)" if MODE == "base"
                else "overdamped, $\\eta$ 1)"), fontsize=11)
    b.legend(frameon=False, fontsize=10)
    fig.tight_layout()
    vk.save(fig, FIGS / "collisions.svg")
    print(f"\nOVERALL: {vk.verdict(all_ok)}")
    return 0 if all_ok else 1


if __name__ == "__main__":
    raise SystemExit(main())
