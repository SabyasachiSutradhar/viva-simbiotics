"""F12 - `rod_harmonic_adhesion`: a harmonic attraction field between rods.

GOAL
    Check the port extension `rod_harmonic_adhesion` (used by the 3D-spring
    biofilm variant): the spring law k (d - rest_length) shared over three
    point pairs along the rods' overlap, the EPS scaling (mean of the two
    levels, clipped to 0..1, 0 for a cell with no level), the gap cut-off,
    tension only, the lever split onto the caps, and that the pulls conserve
    momentum AND angular momentum. Then show what it is for: an angled pair
    released with contacts and friction turns towards lying side by side.

SYSTEM (composite.yaml, then probe pairs placed here, 20 um apart)
    400 um periodic box; rods radius 0.4, spine 2.0 (caps at +-1), equal
    caps; at rest. Forces: rod_harmonic_adhesion (strength 30, rest_length
    0.8, range 1.0 um of surface gap) and interactions (spine, zero at t=0).
      (a) parallel, side by side, axis distance d = 0.6 .. 2.0, levels (1, 1);
      (b) parallel at d = 1.2 with levels (1, 0.5), (0.2, 0.2), (2, 2),
          (1, unset), (unset, unset);
      (c) geometries at levels (1, 1): parallel shifted by 1.0 along the axis
          (partial overlap); crossed (b along z, 1.2 above a); angled 30 deg
          (b 1.2 above a, turned 30 deg out of a's axis); T (b
          along y, near cap 0.5 um above a); tip to tip collinear, gap 0.5;
      (d) release: the 30-deg pair at axis distance 0.8 (touching), plus
          collisions_complete (k 100), run for T_RELEASE = 80 s.
    TIME_STEP 0.01 s.
    MODE: updated only (rod_harmonic_adhesion and per-cell eps levels are
    port extensions; base refuses them). Dynamics: viscosity ETA = 1
    pN s/um^2, temperature 0 (no noise). The drag of the overdamped update
    replaces the friction force (2.0) the base-era release used.

PREDICTION (rodfield.rs header; written out independently below)
    Rod a = the lower-index rod. Project b's caps onto a's axis -> [sb0, sb1];
    overlap [lo, hi] = clip to [0, 1]. Samples s = lo, mid, hi on a, each
    paired with the point of b facing it, t = (s - sb0)/(sb1 - sb0) clipped.
    Zero-width projection (b across a): s = sb0, t = 0, 0.5, 1. No overlap:
    all three = the closest-point pair of the two segments.
    For each pair with d_i = |P_b - P_a|:
        F_i = (strength e / 3) (d_i - rest) along a -> b
              if d_i > rest and d_i - r_a - r_b < range, else 0,
        e = clip(mean(e_a, e_b), 0, 1), unset level = 0.
    Rod a's caps get (1-s) F_i, s F_i; rod b's caps get -(1-t) F_i, -t F_i.

MEASUREMENT / PASS (updated)
    (a)-(c): one step of the overdamped update moves a rod end node by
    dx = dt M F with M = uu/g_par + (I - uu)/g_perp (u = the rod's axis at
    the start of the step, g_par, g_perp from vk.rod_cap_drag); T = 0, so
    F = [g_par uu + g_perp (I - uu)] dx / dt. Every cap force within
    1e-9 (relative to strength) of the prediction; net force and net torque
    (sum of x_node x F_node) of each pair within 1e-9.
    (d): the angle between the rods falls monotonically from 30 deg to under
    5 deg by T_RELEASE (near parallel the torque goes as angle^2, so the
    tail is ~1/t). Time scale: the turning rate goes as strength / drag.
    The base-era run used friction 2 per node and got under 5 deg in 20 s;
    here each node's drag is g_par = 6.69, g_perp = 8.13 pN s/um (ETA = 1),
    3.3 to 4 times more, so the same angle needs about 4 x 20 = 80 s.

Run:  PYTHONPATH=$PWD python Validation/F_forces/F12_rod_harmonic_adhesion/code/run_rod_harmonic_adhesion.py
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
STRENGTH, REST, RANGE, RAD = 30.0, 0.8, 1.0, 0.4
SLOT = 20.0
TOL = 1e-9
T_RELEASE = 80.0


def closest_st(a0, a1, b0, b1):
    """Closest points of two segments: best of interior stationary point and
    the four clamped edges (independent of the engine's Ericson routine)."""
    da, db, r = a1 - a0, b1 - b0, a0 - b0
    cands = []
    A, B, C = da @ da, da @ db, db @ db
    D, E = da @ r, db @ r
    den = A * C - B * B
    if den > 1e-12:
        cands.append(((B * E - C * D) / den, (A * E - B * D) / den))
    for s in (0.0, 1.0):
        cands.append((s, (B * s + E) / C))
    for t in (0.0, 1.0):
        cands.append(((B * t - D) / A, t))
    best = None
    for s, t in cands:
        s, t = min(max(s, 0.0), 1.0), min(max(t, 0.0), 1.0)
        d = np.linalg.norm(a0 + s * da - b0 - t * db)
        if best is None or d < best[0] - 1e-15:
            best = (d, s, t)
    return best[1], best[2]


def samples(a0, a1, b0, b1):
    da = a1 - a0
    sb0 = (b0 - a0) @ da / (da @ da)
    sb1 = (b1 - a0) @ da / (da @ da)
    lo, hi = max(min(sb0, sb1), 0.0), min(max(sb0, sb1), 1.0)
    if lo <= hi and abs(sb1 - sb0) > 1e-9:
        return [(s, min(max((s - sb0) / (sb1 - sb0), 0.0), 1.0)) for s in (lo, 0.5 * (lo + hi), hi)]
    if lo <= hi:
        s = min(max(sb0, 0.0), 1.0)
        return [(s, 0.0), (s, 0.5), (s, 1.0)]
    return [closest_st(a0, a1, b0, b1)] * 3


def predict(a, b, ea, eb):
    """a, b: (cap0, cap1) arrays. Returns forces on a0, a1, b0, b1."""
    e = min(max(0.5 * ((ea or 0.0) + (eb or 0.0)), 0.0), 1.0)
    k = STRENGTH * e / 3
    out = np.zeros((4, 3))
    for s, t in samples(*a, *b):
        pa = a[0] + s * (a[1] - a[0])
        pb = b[0] + t * (b[1] - b[0])
        line = pb - pa
        d = np.linalg.norm(line)
        if k == 0 or d <= REST or d - 2 * RAD >= RANGE:
            continue
        f = k * (d - REST) * line / d
        out[0] += (1 - s) * f
        out[1] += s * f
        out[2] -= (1 - t) * f
        out[3] -= t * f
    return out


def rot_z(deg):
    c, s = np.cos(np.radians(deg)), np.sin(np.radians(deg))
    return np.array([c, s, 0.0])


def build_doc(pairs, extra_forces=()):
    """pairs: list of ((centre, axis, level), (centre, axis, level))."""
    doc = vk.load_composite_doc(HERE / "composite.yaml")
    cfg = vk.sim_config(doc)
    spec = cfg["spec"]
    spec["forces"] += list(extra_forces)
    cells, levels = [], []
    # all levels must be a prefix: put the unset cells last but keep pair order
    for pi, pair in enumerate(pairs):
        origin = np.array([-180.0 + SLOT * (pi % 18), -180.0 + SLOT * (pi // 18), 0.0])
        for c, ax, lev in pair:
            cells.append(({"species": "rod", "position": (origin + c).tolist(),
                           "orientation": list(map(float, ax))}, lev))
    if any(lev is None for _c, lev in cells):
        # unset cells need no entry; order matters only for the prefix of set ones
        set_idx = [i for i, (_c, lev) in enumerate(cells) if lev is not None]
        assert set_idx == list(range(len(set_idx))), "unset levels must come last"
    spec["cells"] = [c for c, _l in cells]
    cfg["initial_eps_levels"] = [lev for _c, lev in cells if lev is not None]
    vk.set_mode(doc, "updated", dynamics=DYNAMICS)
    return doc


def node_force(x0, x1):
    """Updated mode, T = 0: the force on the two end nodes of a rod from
    their first step, inverting dx = dt M F."""
    x0, x1 = np.asarray(x0, float), np.asarray(x1, float)
    dx = x1 - x0
    axis = x0[1] - x0[0]
    spine = np.linalg.norm(axis)
    u = axis / spine
    g_par, g_perp = vk.rod_cap_drag(ETA, RAD, spine)
    d_par = (dx @ u)[:, None] * u
    return (g_par * d_par + g_perp * (dx - d_par)) / DT


def probe(pairs):
    comp = vk.build(build_doc(pairs))
    rec = vk.record(comp, DT, DT, ["agent_ends"])
    e0, e1 = rec["agent_ends"][0], rec["agent_ends"][1]
    out = []
    for pi, ((_c, _a, la), (_c2, _b, lb)) in enumerate(pairs):
        i, j = 2 * pi, 2 * pi + 1
        a, b = np.array(e0[i]), np.array(e0[j])
        fa = node_force(a, np.array(e1[i]))
        fb = node_force(b, np.array(e1[j]))
        fe = np.vstack([fa, fb])
        fp = predict(a, b, la, lb)
        x = np.vstack([a, b])
        err = np.abs(fe - fp).max() / STRENGTH
        net_f = np.abs(fe.sum(axis=0)).max() / STRENGTH
        net_t = np.abs(np.cross(x - x.mean(axis=0), fe).sum(axis=0)).max() / STRENGTH
        out.append((fe, fp, err, net_f, net_t))
    return out


def main():
    mode = vk.current_mode(MODES)
    DATA, FIGS = vk.out_dirs(HERE.parent, mode)
    print(vk.banner(f"F12 rod_harmonic_adhesion (mode {mode})"))
    X = np.array([1.0, 0, 0])
    rows, all_ok = [], True

    # (a) distance sweep
    ds = np.round(np.arange(0.6, 2.01, 0.1), 3)
    res = probe([((np.zeros(3), X, 1.0), (np.array([0, d, 0]), X, 1.0)) for d in ds])
    pull = np.array([r[0][2:, 1].sum() * -1 for r in res])   # pull on rod b towards a
    err = max(r[2] for r in res)
    cons = max(max(r[3], r[4]) for r in res)
    ok = err < TOL and cons < TOL
    all_ok &= ok
    print(f"(a) parallel, d = 0.6 .. 2.0: max cap error {err:.1e}, net force/torque {cons:.1e}  "
          f"{vk.verdict(ok)}")
    for d, p, r in zip(ds, pull, res):
        rows.append(("a parallel", f"d={d}", "1/1", p, -r[1][2:, 1].sum(), r[2], r[3], r[4]))

    # (b) eps levels (unset ones last)
    lev = [(1.0, 0.5), (0.2, 0.2), (2.0, 2.0), (1.0, None), (None, None)]
    res = probe([((np.zeros(3), X, la), (np.array([0, 1.2, 0]), X, lb)) for la, lb in lev])
    for (la, lb), r in zip(lev, res):
        e = min(max(0.5 * ((la or 0) + (lb or 0)), 0), 1)
        ok = r[2] < TOL and r[3] < TOL and r[4] < TOL
        all_ok &= ok
        p = -r[0][2:, 1].sum()
        print(f"(b) levels ({la}, {lb}) -> e = {e:.2f}: pull {p:.6f} "
              f"(predicted {STRENGTH * e * (1.2 - REST):.6f})  err {r[2]:.1e}  {vk.verdict(ok)}")
        rows.append(("b levels", f"{la}/{lb}", f"e={e}", p, -r[1][2:, 1].sum(), r[2], r[3], r[4]))

    # (c) geometries
    geo = [
        ("parallel shifted 1.0", (np.array([1.0, 1.2, 0]), X)),
        ("crossed (b along z)", (np.array([0, 1.2, 0]), np.array([0, 0, 1.0]))),
        ("angled 30 deg", (np.array([0.3, 1.2, 0]), np.array([np.cos(np.radians(30)), 0, np.sin(np.radians(30))]))),
        ("T (b along y)", (np.array([0.5, 0.9 + 1.0, 0]), np.array([0, 1.0, 0]))),
        ("tip to tip, gap 0.5", (np.array([2.0 + 0.8 + 0.5, 0, 0]), X)),
    ]
    res = probe([((np.zeros(3), X, 1.0), (c, ax, 1.0)) for _l, (c, ax) in geo])
    for (label, _g), r in zip(geo, res):
        ok = r[2] < TOL and r[3] < TOL and r[4] < TOL
        all_ok &= ok
        caps = np.round(np.linalg.norm(r[0], axis=1), 5).tolist()
        print(f"(c) {label:<22} |F| caps a0 a1 b0 b1 {caps}  err {r[2]:.1e}, "
              f"net F {r[3]:.1e}, net torque {r[4]:.1e}  {vk.verdict(ok)}")
        rows.append(("c geometry", label, "1/1", np.linalg.norm(r[0][2:].sum(axis=0)),
                     np.linalg.norm(r[1][2:].sum(axis=0)), r[2], r[3], r[4]))

    vk.write_csv(DATA / "rod_harmonic_adhesion_probe.csv",
                 ["case", "condition", "levels", "F_on_b_engine", "F_on_b_predicted",
                  "cap_err_rel", "net_force_rel", "net_torque_rel"], rows)

    # (d) release: 30-deg pair turns towards parallel
    ang = 30.0
    pair = [((np.zeros(3), X, 1.0),
             (np.array([0, 0, 0.8]), rot_z(ang), 1.0))]
    doc = build_doc(pair, [{"type": "collisions_complete", "k": 100.0}])
    comp = vk.build(doc)
    rec = vk.record(comp, T_RELEASE, 0.1, ["agent_ends"])
    angles, seps = [], []
    for ends in rec["agent_ends"]:
        a, b = np.array(ends[0]), np.array(ends[1])
        ua, ub = a[1] - a[0], b[1] - b[0]
        c = abs(ua @ ub) / np.linalg.norm(ua) / np.linalg.norm(ub)
        angles.append(np.degrees(np.arccos(min(c, 1.0))))
        seps.append(np.linalg.norm(a.mean(axis=0) - b.mean(axis=0)))
    angles = np.array(angles)
    mono = bool(np.all(np.diff(angles) <= 1e-9))
    late = rec["time"] >= T_RELEASE / 2
    slope, icpt = np.polyfit(rec["time"][late], 1 / angles[late], 1)
    resid = 1 / angles[late] - (slope * rec["time"][late] + icpt)
    r2 = 1 - resid.var() / (1 / angles[late]).var()
    ok = angles[0] > 29 and mono and angles[-1] < 5.0
    all_ok &= ok
    print(f"(d) release at 30 deg: angle {angles[0]:.1f} -> {angles[-1]:.2f} deg after {T_RELEASE:g} s "
          f"(monotonic: {mono}); centre distance {seps[0]:.3f} -> {seps[-1]:.3f}; "
          f"late tail 1/angle linear in t, R^2 = {r2:.4f}  {vk.verdict(ok)}")
    vk.write_csv(DATA / "rod_harmonic_adhesion_release.csv", ["time", "angle_deg", "centre_distance"],
                 list(zip(rec["time"], angles, seps)))

    plt = vk.plt
    fig, (a, b) = plt.subplots(1, 2, figsize=(11, 3.9))
    dd = np.linspace(0.6, 2.0, 300)
    a.plot(dd, np.where((dd > REST) & (dd - 2 * RAD < RANGE), STRENGTH * (dd - REST), 0.0), "-",
           color="k", lw=1, label="strength e (d - rest), gap < range")
    a.plot(ds, pull, "o", mfc="none", color=vk.COLORS[0], label="engine (sum over caps)")
    a.axvline(REST, color="0.6", lw=0.8, ls=":")
    a.axvline(2 * RAD + RANGE, color="0.6", lw=0.8, ls=":")
    a.set_xlabel("axis distance d of parallel rods (um)")
    a.set_ylabel("pull on each rod")
    a.set_title("spring law, tension only, gap cut-off")
    a.legend(frameon=False, fontsize=9)
    b.plot(rec["time"], angles, "-", color=vk.COLORS[1], label="engine")
    tt = rec["time"][late]
    b.plot(tt, 1 / (slope * tt + icpt), "--", color="k", lw=1, label=f"1/(a t + b) fit, t >= {T_RELEASE / 2:g} s")
    b.legend(frameon=False, fontsize=9)
    b.set_xlabel("time (s)")
    b.set_ylabel("angle between rods (deg)")
    b.set_title("released 30 deg pair (+ contacts, overdamped)")
    fig.tight_layout()
    vk.save(fig, FIGS / "rod_harmonic_adhesion.svg")
    print(f"\nOVERALL: {vk.verdict(all_ok)}")
    return 0 if all_ok else 1


if __name__ == "__main__":
    raise SystemExit(main())
