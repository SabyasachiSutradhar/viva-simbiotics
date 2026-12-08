"""A02 - Boundary conditions: what each of the seven kinds does to a cell.

GOAL
    Show that each boundary kind (solid, friction, periodic, cyclical_counting,
    inactive, bactostat, no_return) applies its documented rule exactly, and
    quantify its effect on a population of random walkers against analytic
    predictions. Composite port of validation 02 (which had no pass criteria;
    its numbers are kept in data/summary_v1.csv).

MODES
    base:    Java Newtonian update (x' = x + dt v + dt^2 F/m), brownian +
             friction drive the walkers, sphere mass pi r^3.
    updated: overdamped, dx = dt F/gamma + Gaussian noise of variance
             2 kT dt/gamma per axis; no velocity memory, so the velocity
             reversal the solid and friction faces apply has no effect: only
             the position rules act. Part A drives the cell with a buoyant
             weight along -y (the face under test is on y), Part B diffuses
             the cells thermally.

SYSTEM (composite.yaml, then edited here)
    A. One sphere (r = 0.5 um) in a 10 um box, no forces, TIME_STEP 0.1 s,
       40 steps, recorded every step.
       base: launched along +x at 1 um/s from x = 3.5 and at 40 um/s from
       x = 0, with the boundary under test on x.
       updated: T = 0, eta = 1e-3, pulled along -y at 1 um/s from y = -3.5
       and at 40 um/s from y = 0 by a buoyant weight (delta_rho chosen so
       W/gamma = 1 or 40 um/s: 1834 and 73348 kg/m^3), with the boundary
       under test on y. (The mirror image of the base cases.)
    B. 500 spheres (r = 1 um) with NO contact force, so they are independent
       random walkers, in a 40 um cube with the same kind on all six faces.
       base: brownian B = 3, friction c = 2 (D = 0.375 um^2/s, tau = m/c =
       pi/2 = 1.57 s). updated: eta = kT/(6 pi r D) = 5.823e-4 pN s/um^2 at
       298.15 K, so D = 0.375 um^2/s too, tau = 0.
       TIME_STEP 0.05 s, 1500 s, sampled every 5 s (1 s for no_return).
       Start positions uniform over the region a centre may occupy,
       |x| < L/2 with L = 40 - 2r = 38 um (no_return: all at the centre, so
       every exit takes >> tau and the diffusion series applies). Seed 1.

PREDICTION (boundary.rs, Bounds::collide; applied after each position update)
    A node "touches" a face when its centre is within r of it. Then (the
    velocity reversal matters only in base; in updated the next step does
    not remember the velocity):
      solid        centre clamped to the face -/+ r, velocity reversed (x elasticity 1)
      friction     velocity reversed; centre clamped only if it sank > 3 um
      periodic     once the CENTRE is past the face: moved to the opposite
                   side, 0.01 um further in (Java's offset)
      cyclical_counting  periodic, and +1 on that face's counter
      inactive     nothing
      bactostat    nothing, but +1 on the counter on EVERY step the centre is
                   beyond the face (Java's BactostatTestBoundary does the same)
      no_return    the cell is removed
    Population consequences, with D = B^2/(6c^2) (A01):
      solid        |x| <= L/2; uniform density; MSD from the start
                   (updated: clamping a Gaussian step of s.d. sigma =
                   sqrt(2 D dt) = 0.19 um to the face is a reflecting wall
                   up to an atom of weight ~ 0.8 sigma/L = 0.4 % per face,
                   below the resolution of these checks)
                   MSD(t) = 3 * 2 [L^2/12 - sum_{n odd} 8L^2/(n pi)^4 e^{-(n pi)^2 D t/L^2}]
                   -> L^2/2 = 722 um^2
      friction     base: velocity reversed, so cells bounce near the face.
                   updated: nothing pushes a cell back until it has sunk
                   3 um, then it is clamped to the face; either way
                   L/2 < max|x| <= L/2 + 3.
      periodic     |x| <= 20 (box); uniform over the box; unwrapped MSD free
                   (base from rest: 6D[t - 2 tau(1 - e^{-t/tau}) + tau/2
                   (1 - e^{-2t/tau})]; updated: 6 D t)
      open kinds   free MSD as above
      no_return    exit times distributed as those of the engine's exact
                   discrete scheme of the mode, simulated in numpy (20000
                   walkers from rest at the centre; updated: i.i.d. Gaussian
                   steps of variance 2 D dt per axis). The continuum
                   absorbing-cube series
                   S(t) = [sum_{n odd} 4/(n pi) (-1)^((n-1)/2) e^{-(n pi)^2 D t/L^2}]^3
                   is shown too: in base it ignores inertia (exits come
                   later than it says); in updated the only difference is
                   that the walk is checked once per step, so excursions
                   past the face between steps are missed (exits ~1 % later).
      counters     cyclical_counting: per axis, (max - min) counter = net
                   wraps measured by unwrapping the trajectories (exact);
                   the total >= wraps seen at 5 s sampling. bactostat: the
                   counter = sum over steps of coordinates beyond a face
                   (estimated from the 5 s samples x 100 steps, within 2 %).

PASS
    A: every recorded position equals the reference rule to 1e-9; counters
       and removal step exact.
    B: solid/periodic/counting positions never leave their range; friction
       never sinks more than 3 um; final positions uniform (KS p > 0.001);
       solid MSD (mean over 500-1500 s) and D from unwrapped / open MSD within
       3 s.e. of the prediction; no_return exit times pass a two-sample KS
       (p > 0.001) against the exact discrete scheme; periodic == cyclical_counting and
       inactive == bactostat trajectories identically; counting identity exact.

Run:  PYTHONPATH=$PWD python Validation/A_core/A02_boundaries/code/run_boundaries.py
"""
from __future__ import annotations

import copy
import pathlib
import sys

import numpy as np
from scipy import stats

HERE = pathlib.Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[2] / "common"))
import valkit as vk  # noqa: E402

MODES = ("base", "updated")
MODE = vk.current_mode(MODES)
DATA, FIGS = vk.out_dirs(HERE.parent, MODE)
KINDS = ["solid", "friction", "periodic", "cyclical_counting", "inactive", "bactostat",
         "no_return"]

# ---------------------------------------------------------------- part A
A_BOX, A_R, A_DT, A_N = 10.0, 0.5, 0.1, 40
A_CASES = [(3.5, 1.0), (0.0, 40.0)]     # (start x, speed): slow, and fast enough to sink > 3 um
A_ETA = 1.0e-3                          # updated part A: viscosity
A_AXIS = 0 if MODE == "base" else 1     # axis under test
A_SIGN = 1 if MODE == "base" else -1    # updated: mirror image, along -y


def a_delta_rho(speed):
    """updated: delta_rho (kg/m^3) whose buoyant weight W = delta_rho V g 1e-6
    pN moves the sphere at W/gamma = speed (um/s)."""
    return speed * vk.sphere_drag(A_ETA, A_R) / (vk.sphere_volume(A_R) * 9.81e-6)


def reference(kind, x0, v0):
    """The documented rule for one node moving along x with no forces."""
    lo, hi = -A_BOX / 2, A_BOX / 2
    x, v, cnt, alive = x0, v0, [0, 0], True
    xs = [x]
    for _ in range(A_N):
        if not alive:
            xs.append(np.nan)
            continue
        x = x + A_DT * v
        for face, past_touch, past_face, sink, inward in (
                (0, x < lo + A_R, x < lo, x < lo - 3 + A_R, +1),
                (1, x > hi - A_R, x > hi, x > hi + 3 - A_R, -1)):
            if not past_touch:
                continue
            wall = lo if face == 0 else hi
            if kind == "solid":
                x, v = wall + inward * A_R, (-v if MODE == "base" else v)
            elif kind == "friction":
                if sink:
                    x = wall + inward * A_R
                v = -v if MODE == "base" else v
            elif kind in ("periodic", "cyclical_counting") and past_face:
                x = (hi - (lo - x) - 0.01) if face == 0 else (lo + (x - hi) + 0.01)
                cnt[face] += kind == "cyclical_counting"
            elif kind == "bactostat" and past_face:
                cnt[face] += 1
            elif kind == "no_return":
                alive = False
        xs.append(x if alive else np.nan)
    return np.array(xs), cnt


def part_a():
    rows, ok_all, traces = [], True, {}
    for kind in KINDS:
        for x0, v0 in A_CASES:
            doc = vk.load_composite_doc(HERE / "composite.yaml")
            cfg = vk.sim_config(doc)
            sp = cfg["spec"]
            bnd = {"x": "solid", "y": "solid", "z": "solid"}
            bnd["xyz"[A_AXIS]] = kind
            start = [0.0, 0.0, 0.0]
            start[A_AXIS] = A_SIGN * x0
            sp.update(domain={"size": [A_BOX] * 3}, forces=[], seed=1,
                      boundaries=bnd, constants={"TIME_STEP": A_DT})
            if MODE == "base":
                cfg["initial_velocities"] = [[v0, 0.0, 0.0]]
                vk.set_mode(doc, "base")
            else:
                vk.set_mode(doc, "updated", {"viscosity": A_ETA, "temperature": 0.0,
                                             "delta_rho": a_delta_rho(v0)})
            sp["species"][0]["diameter"] = 2 * A_R
            sp.pop("populations")
            sp["cells"] = [{"species": "cell", "position": start}]
            doc["state"]["simbiotics"]["interval"] = A_DT
            c = vk.build(doc)
            rec = vk.record(c, A_N * A_DT, A_DT, ["agent_positions"])
            ref, cnt_ref = reference(kind, A_SIGN * x0, A_SIGN * v0)
            eng = np.array([p[0][A_AXIS] if p else np.nan for p in rec["agent_positions"]])
            want = ref[rec["step"]]
            same_alive = np.array_equal(np.isnan(eng), np.isnan(want))
            err = np.nanmax(np.abs(eng - want)) if np.isfinite(eng).any() else 0.0
            cnt = list(vk.world_of(c).boundary_crossings()[A_AXIS])
            ok = same_alive and err < 1e-9 and cnt == cnt_ref
            ok_all &= ok
            traces[kind, v0] = (rec["step"] * A_DT, eng, np.arange(A_N + 1) * A_DT, ref)
            rows.append((kind, v0, len(rec["step"]), err, f"{cnt[0]}/{cnt[1]}",
                         f"{cnt_ref[0]}/{cnt_ref[1]}", vk.verdict(ok)))
            print(f"A {kind:18s} v0={v0:4g}  max|x - ref| {err:.1e}  counters {cnt} "
                  f"(ref {cnt_ref})  {vk.verdict(ok)}")
    vk.write_csv(DATA / "A_rules.csv", ["boundary", "v0", "samples", "max_abs_error",
                                        "counters_min_max", "reference", "verdict"], rows)
    return ok_all, traces


# ---------------------------------------------------------------- part B
BOX, R, B, C = 40.0, 1.0, 3.0, 2.0
L = BOX - 2 * R
D = B**2 / (6 * C**2)
TAU = vk.sphere_mass_mode(R, "base") / C if MODE == "base" else 0.0
B_T = 298.15
B_ETA = vk.kT(B_T) / (6 * np.pi * R * D)     # updated: Stokes-Einstein D = 0.375
N_CELLS = 500
T_END = 1500.0
EVERY = 5.0
REF_EXIT = None


def start_positions():
    g = np.random.default_rng(7)
    return g.uniform(-L / 2 * 0.999, L / 2 * 0.999, (N_CELLS, 3))


def run_b(kind):
    doc = vk.load_composite_doc(HERE / "composite.yaml")
    sp = vk.sim_config(doc)["spec"]
    sp["boundaries"] = {"x": kind, "y": kind, "z": kind}
    vk.set_mode(doc, MODE, {"viscosity": B_ETA, "temperature": B_T}
                if MODE == "updated" else None)
    sp.pop("populations")
    starts = np.zeros((N_CELLS, 3)) if kind == "no_return" else start_positions()
    sp["cells"] = [{"species": "cell", "position": [float(v) for v in p]} for p in starts]
    every = 1.0 if kind == "no_return" else EVERY
    doc["state"]["simbiotics"]["interval"] = every
    c = vk.build(doc)
    rec = vk.record(c, T_END, every, ["agent_ids", "agent_positions"])
    ids0 = rec["agent_ids"][0]
    col = {i: k for k, i in enumerate(ids0)}
    pos = np.full((len(rec["time"]), N_CELLS, 3), np.nan)
    for t, (ids, ps) in enumerate(zip(rec["agent_ids"], rec["agent_positions"])):
        for i, p in zip(ids, ps):
            pos[t, col[i]] = p
    return rec["time"], pos, list(vk.world_of(c).boundary_crossings())


def unwrap(pos):
    d = np.diff(pos, axis=0)
    jumps = -np.round(d / BOX)
    out = pos.copy()
    out[1:] += BOX * np.cumsum(jumps, axis=0)
    return out, jumps


def solid_msd(t):
    n = np.arange(1, 200, 2)[:, None]
    cov = (8 * L**2 / (n * np.pi) ** 4 * np.exp(-(n * np.pi) ** 2 * D * t / L**2)).sum(0)
    return 6 * (L**2 / 12 - cov)


def free_msd(t):
    """MSD about the start of a walker that starts AT REST (all cells here):
    6D[t - 2 tau (1 - e^{-t/tau}) + tau/2 (1 - e^{-2t/tau})] -> 6D(t - 3 tau/2).
    (The familiar t - tau(1 - e^{-t/tau}) assumes a stationary start.)
    updated (tau = 0): 6 D t."""
    if TAU == 0:
        return 6 * D * t
    return 6 * D * (t - 2 * TAU * (1 - np.exp(-t / TAU)) + TAU / 2 * (1 - np.exp(-2 * t / TAU)))


def reference_exit_times(n=20000, seed=3):
    """Exit times of the engine's exact discrete scheme, in numpy: uniform
    kicks on [-B/sqrt(dt), B/sqrt(dt)], friction, x' = x + dt v + dt^2 F/m,
    v' = (x' - x)/dt, from rest at the centre, removed once |x| > L/2."""
    g = np.random.default_rng(seed)
    dt, m, h = 0.05, vk.sphere_mass_mode(R, "base"), L / 2
    x, v = np.zeros((n, 3)), np.zeros((n, 3))
    out, idx, step = np.full(n, np.inf), np.arange(n), 0
    while len(idx) and step < 60000:
        step += 1
        if MODE == "updated":            # i.i.d. Gaussian steps, variance 2 D dt
            xn = x[idx] + g.normal(0.0, np.sqrt(2 * D * dt), (len(idx), 3))
            x[idx] = xn
        else:
            f = g.uniform(-B / np.sqrt(dt), B / np.sqrt(dt), (len(idx), 3)) - C * v[idx]
            xn = x[idx] + dt * v[idx] + dt * dt * f / m
            v[idx], x[idx] = (xn - x[idx]) / dt, xn
        gone = (np.abs(xn) > h).any(axis=1)
        out[idx[gone]] = step * dt
        idx = idx[~gone]
    return out


def survival(t):
    """Absorbing cube of side L, all walkers starting at the centre."""
    n = np.arange(1, 400, 2)[:, None]
    a = 4 / (n * np.pi) * (-1) ** ((n - 1) // 2)
    s1 = (a * np.exp(-(n * np.pi) ** 2 * D * np.atleast_1d(t) / L**2)).sum(0)
    return np.clip(s1, 0, 1) ** 3


def d_from_free(t, pos):
    """Per-cell D from MSD about the start, free intercept, t > 10 tau."""
    sq = ((pos - pos[0]) ** 2).sum(axis=2)
    keep = t > max(10 * TAU, 1e-9)
    slope = np.polyfit(t[keep], sq[keep], 1)[0]
    d = slope / 6
    return d.mean(), d.std(ddof=1) / np.sqrt(len(d)), sq.mean(1)


def part_b():
    res, checks = {}, []

    def check(name, ok, detail):
        checks.append((name, detail, vk.verdict(ok)))
        print(f"B {name:44s} {detail}  {vk.verdict(ok)}")

    global REF_EXIT
    REF_EXIT = reference_exit_times()
    for kind in KINDS:
        res[kind] = run_b(kind)
    for kind in KINDS:
        t, pos, cnt = res[kind]
        if kind != "no_return":
            assert np.isfinite(pos).all(), f"{kind}: a cell vanished"
        ext = np.nanmax(np.abs(pos))
        if kind == "solid":
            check("solid: |x| <= L/2", ext <= L / 2 + 1e-9, f"max |x| {ext:.6f} (L/2 = {L/2})")
        if kind == "friction":
            check("friction: L/2 < max|x| <= L/2 + 3", L / 2 < ext <= L / 2 + 3,
                  f"max |x| {ext:.4f}")
        if kind in ("periodic", "cyclical_counting"):
            check(f"{kind}: |x| <= box/2", ext <= BOX / 2 + 1e-9, f"max |x| {ext:.6f}")
        if kind in ("solid", "periodic"):
            half = L / 2 if kind == "solid" else BOX / 2
            p = stats.kstest(pos[-1].ravel(), stats.uniform(-half, 2 * half).cdf).pvalue
            check(f"{kind}: final x,y,z uniform (KS)", p > 1e-3, f"p = {p:.3f}")
        if kind == "solid":
            sq = ((pos - pos[0]) ** 2).sum(axis=2)
            late = t >= 500
            per_cell = sq[late].mean(0)
            pred = solid_msd(t[late]).mean()
            z = (per_cell.mean() - pred) / (per_cell.std(ddof=1) / np.sqrt(N_CELLS))
            check("solid: MSD over 500-1500 s", abs(z) < 3,
                  f"{per_cell.mean():.1f} vs {pred:.1f} um^2 ({z:+.2f} s.e.)")
        if kind in ("periodic", "inactive"):
            p_use = unwrap(pos)[0] if kind == "periodic" else pos
            dm, ds, _ = d_from_free(t, p_use)
            z = (dm - D) / ds
            check(f"{kind}: D from {'unwrapped ' if kind == 'periodic' else ''}MSD",
                  abs(z) < 3, f"{dm:.4f} +- {ds:.4f} vs {D:.4f} ({z:+.2f} s.e.)")
        if kind == "cyclical_counting":
            _, jumps = unwrap(pos)
            net = jumps.sum(axis=(0, 1))                  # + = left through MAX
            seen = np.abs(jumps).sum(axis=(0, 1))
            eng_net = np.array([c[1] - c[0] for c in cnt])
            eng_tot = np.array([c[0] + c[1] for c in cnt])
            ok = np.array_equal(net, eng_net) and np.all(eng_tot >= seen)
            check("cyclical_counting: max-min = net wraps", ok,
                  f"net {eng_net.tolist()} vs {net.astype(int).tolist()}; total "
                  f"{eng_tot.tolist()} >= {seen.astype(int).tolist()}")
        if kind == "bactostat":
            outside = (np.abs(pos) > BOX / 2).sum()
            est = outside * round(EVERY / 0.05)
            tot = sum(c[0] + c[1] for c in cnt)
            check("bactostat: counter = coordinate-steps outside", abs(tot / est - 1) < 0.02,
                  f"counter {tot}, estimate from 5 s samples {est} "
                  f"({100 * (tot / est - 1):+.2f} %, tolerance 2 %)")
        if kind == "no_return":
            alive = np.isfinite(pos[:, :, 0])
            exit_t = np.array([t[np.argmin(a)] if not a.all() else np.inf for a in alive.T])
            assert np.isfinite(exit_t).all(), "some cells survived"
            # a cell gone at sample t left in (t - 1, t]: bin the reference the same way
            ref = np.ceil(REF_EXIT - 1e-9)
            p = stats.ks_2samp(exit_t, ref).pvalue
            tt = np.linspace(0, 4000, 40001)
            series_mean = np.trapezoid(survival(tt), tt)
            se = exit_t.std(ddof=1) / np.sqrt(len(exit_t))
            check("no_return: exit times vs exact discrete scheme (KS)", p > 1e-3,
                  f"p = {p:.3f}; mean exit {exit_t.mean():.1f} +- {se:.1f} s; reference "
                  f"{REF_EXIT.mean():.1f} s; continuum series {series_mean:.1f} s")
    same = np.array_equal(res["periodic"][1], res["cyclical_counting"][1])
    check("periodic == cyclical_counting trajectories", same, "identical" if same else "differ")
    same = np.array_equal(res["inactive"][1], res["bactostat"][1])
    check("inactive == bactostat trajectories", same, "identical" if same else "differ")
    vk.write_csv(DATA / "B_checks.csv", ["check", "result", "verdict"], checks)
    return all(c[2] == "PASS" for c in checks), res


# ---------------------------------------------------------------- output
def save_data(res):
    rows = []
    for kind in KINDS:
        t, pos, cnt = res[kind]
        p = unwrap(pos)[0] if kind in ("periodic", "cyclical_counting") else pos
        sq = ((p - p[0]) ** 2).sum(axis=2)
        n_alive = np.isfinite(sq).sum(1)
        with np.errstate(invalid="ignore"):
            m = np.where(n_alive >= 25, np.nanmean(sq, axis=1), np.nan)
        rows += [(kind, f"{a:g}", int(n), f"{b:.4f}") for a, n, b in zip(t, n_alive, m)]
        vk.write_csv(DATA / f"B_positions_{kind}.csv", ["time_s", "cell", "x", "y", "z"],
                     [(f"{t[k]:g}", j, *(f"{v:.4f}" for v in pos[k, j]))
                      for k in range(0, len(t), max(1, len(t) // 30))
                      for j in range(100) if np.isfinite(pos[k, j]).all()])
    vk.write_csv(DATA / "B_msd_population.csv",
                 ["boundary", "time_s", "cells", "msd_um2 (unwrapped for periodic)"], rows)


def figures(traces, res):
    plt = vk.plt
    fig, axs = plt.subplots(2, len(KINDS), figsize=(15, 5.2), sharex="row")
    for j, (x0, v0) in enumerate(A_CASES):
        for k, kind in enumerate(KINDS):
            a = axs[j, k]
            te, xe, tr, xr = traces[kind, v0]
            a.plot(tr, xr, "-", color=vk.COLORS[k], lw=1)
            a.plot(te, xe, "o", ms=2.5, mfc="none", color="k")
            for y in (-A_BOX / 2, A_BOX / 2):
                a.axhline(y, color="0.5", lw=0.8, ls=":")
            for y in (-A_BOX / 2 + A_R, A_BOX / 2 - A_R):
                a.axhline(y, color="0.5", lw=0.8, ls="--")
            if kind not in ("inactive", "bactostat"):
                a.set_ylim(-8.5, 8.5)
            if j == 0:
                a.set_title(kind, fontsize=10)
            if k == 0:
                a.set_ylabel(f"{'xy'[A_AXIS]} (um), {v0:g} um/s")
            if j == 1:
                a.set_xlabel("time (s)")
    drive = "no forces, launched along +x" if MODE == "base" else "buoyant weight along -y, T = 0"
    fig.suptitle(f"one cell, {drive}: engine (o) vs the documented rule (line); "
                 "dotted = face, dashed = face -/+ r", fontsize=11)
    fig.tight_layout()
    vk.save(fig, FIGS / "A_rules.svg")

    fig, axs = plt.subplots(2, 2, figsize=(11, 7.5))
    a = axs[0, 0]
    for k, kind in enumerate(["solid", "friction", "periodic"]):
        x = res[kind][1][-1].ravel()
        half = BOX / 2 + 1
        a.hist(x, bins=40, range=(-half, half), histtype="step", color=vk.COLORS[k],
               density=True, label=kind)
    a.plot([-L / 2, -L / 2, L / 2, L / 2], [0, 1 / L, 1 / L, 0], "k--", lw=1,
           label="uniform on |x| < L/2")
    a.plot([-BOX / 2, BOX / 2], [1 / BOX] * 2, "k:", lw=1, label="uniform on the box")
    a.set_xlabel("x, y, z at 1500 s (um)")
    a.set_ylabel("density")
    a.set_title("(a) final positions")
    a.set_ylim(0, 0.045)
    a.legend(frameon=False, fontsize=8, loc="lower center")
    a = axs[0, 1]
    for k, kind in enumerate(KINDS[:-1]):
        t, pos, _ = res[kind]
        p = unwrap(pos)[0] if kind in ("periodic", "cyclical_counting") else pos
        a.plot(t, ((p - p[0]) ** 2).sum(2).mean(1), color=vk.COLORS[k],
               lw=2.5 if kind in ("cyclical_counting", "bactostat") else 1.2,
               ls="--" if kind in ("cyclical_counting", "bactostat") else "-", label=kind)
    tt = np.linspace(0, T_END, 300)
    a.plot(tt, free_msd(tt), "k:", lw=1, label="free, from rest")
    a.plot(tt, solid_msd(tt), "k--", lw=1, label="reflecting cube series")
    a.set_xlabel("time (s)")
    a.set_ylabel("MSD about start (um$^2$)")
    a.set_title("(b) MSD (periodic kinds unwrapped)")
    a.legend(frameon=False, fontsize=8, ncol=2)
    a = axs[1, 0]
    t, pos, _ = res["no_return"]
    s = np.isfinite(pos[:, :, 0]).mean(1)
    a.semilogy(t, s, color=vk.COLORS[6], label="no_return: surviving fraction")
    a.semilogy(t, survival(t), "k:", lw=1, label="continuum series")
    a.semilogy(t, [(REF_EXIT > x).mean() for x in t], "k--", lw=1,
               label="exact discrete scheme, 20000 walkers")
    a.set_ylim(1e-3, 1.2)
    a.set_xlabel("time (s)")
    a.set_ylabel("fraction of cells left")
    a.set_title("(c) no_return, 500 cells from the centre")
    a.legend(frameon=False, fontsize=9)
    a = axs[1, 1]
    for k, kind in enumerate(KINDS):
        t, pos, _ = res[kind]
        lo, hi = np.nanmin(pos), np.nanmax(pos)
        a.plot([lo, hi], [k, k], lw=5, color=vk.COLORS[k], solid_capstyle="butt")
    for s in (-1, 1):
        a.axvline(s * L / 2, color="k", ls="--", lw=0.8)
        a.axvline(s * BOX / 2, color="k", ls=":", lw=0.8)
        a.axvline(s * (L / 2 + 3), color="0.6", ls="-.", lw=0.8)
    a.set_yticks(range(len(KINDS)), KINDS)
    a.set_xlabel("range of centre coordinates reached (um)")
    a.set_title("(d) range: --- L/2, ... box, -.- L/2 + 3")
    fig.tight_layout()
    vk.save(fig, FIGS / "B_population.svg")


def main():
    print(vk.banner(f"A02 boundary conditions, mode {MODE}"))
    ok_a, traces = part_a()
    ok_b, res = part_b()
    save_data(res)
    figures(traces, res)
    ok = ok_a and ok_b
    print(f"\nOVERALL: {vk.verdict(ok)}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
