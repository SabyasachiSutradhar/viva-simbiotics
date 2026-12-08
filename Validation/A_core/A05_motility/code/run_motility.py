"""A05 - Active motility and chemotaxis (`run_tumble`, `random_walk`, `chemotaxis`).

GOAL
    Check that each motility behaviour moves a cell exactly as its rule in
    crates/simbiotics-core/src/motility.rs (a port of Java Simbiotics) says,
    first step by step and then in the population statistics the rule
    implies (run fraction, effective diffusion, chemotactic drift).
    Composite port of validation 05 (numbers in data/*_v1.csv).

MODES
    base:    Java Newtonian update, x' = x + dt v + dt^2 F/m, v' = (x'-x)/dt,
             with friction c = 20 and sphere mass pi r^3 (m = 0.3927 for
             r = 0.5, tau = m/c = 0.0196 s).
    updated: overdamped, dx = dt F/gamma + thermal noise, gamma = 6 pi eta r.
             eta = 20/(6 pi 0.5) = 2.122 pN s/um^2, so gamma = 20 = c and
             the swim speed is F/gamma, reached in one step (no inertia).
             Temperature 0 (no noise) except in part B, where T = 298.15 K
             adds kT/gamma = 2.06e-4 um^2/s to D_eff.

SYSTEM (composite.yaml, then edited per part)
    Non-interacting spheres r = 0.5 um, drag 20 (base: friction c = 20,
    mass pi r^3 = 0.3927; updated: gamma = 6 pi eta r = 20), no Brownian
    force, no collisions, TIME_STEP dt = 0.005 s, so the motility force is
    the only drive: base m dv/dt = F - c v, v_run = F/c, tau = m/c =
    0.0196 s; updated v = F/gamma at once. Every cell starts at the origin,
    at rest, direction +x.
    A static chemical A (diffusion 0) on a 64^3 grid over the 200 um box
    (h = 3.125 um); C(z) = 1 + slope z is written into it before the run.
      A. run_tumble rule, step by step: 200 cells, p_end_run 0.25,
         p_end_tumble 0.35, F 20, 100 s, every step.
      B. run_tumble long time: p_end_run 0.1, 0.25, 0.5, 1; 400 cells,
         2000 s, sampled every 1 s.
      C. run speed: F = 5, 10, 20, 40, p_end_run 0.1, 50 cells, 60 s.
         (B, C and D use a 4000 um box: they need no field, and the cells
         spread ~180 um.)
      D. random_walk: k = 0.5, 1, 2; 400 cells, 1000 s; plus 100 cells for
         400 steps, every step (the force itself).
      E. chemotaxis (p_asc 10, p_desc 85, F 20, interpolated): the rule step
         by step (300 cells, slope 0.005/um, 30 s, every step); drift over
         150 s for 400 cells in 9 conditions; memory_duration.

PREDICTION
    base integrator: v' = v + dt (F - c v)/m, x' = x + dt v'. So the motor
    force of every step is recovered exactly from two successive velocities:
        F = m (v' - v)/dt + c v.
    updated integrator (T = 0): v' = dx/dt = F/gamma, so F = gamma v'.
    run_tumble: a two-state chain updated once per step, RUN -> TUMBLE with
    probability q_r = p_end_run dt, TUMBLE -> RUN with q_t = p_end_tumble dt;
    the state is updated first, then a running cell is pushed by F along a
    fixed direction, and a tumbling cell is not pushed but redraws its
    direction (uniform on the sphere) every step. Hence
        f_run = q_t / (q_r + q_t);   run lengths geometric(q_r);
        successive runs uncorrelated; |F| in {0, run_force}.
    The force autocorrelation is F^2 f_run (1 - q_r)^k, and a linear drag
    passes the zero-frequency part of the force at gain 1/c, so
        D_eff = v_run^2 f_run dt (2 - q_r) / (6 q_r)
              ~ f_run v_run^2 / (3 p_end_run)      (inertia does not enter).
    In updated mode each displacement is dt F/gamma exactly, the same sum
    gives the same D_eff, and the independent thermal noise adds kT/gamma.
    random_walk: F uniform on [-k/sqrt(dt), k/sqrt(dt)] per axis, fresh every
    step, so D = k^2/(6 c^2) (as the Brownian force of A01); in updated
    mode the displacement variance per axis is dt^2 k^2/(3 dt gamma^2), so
    D = k^2/(6 gamma^2), the same number.
    chemotaxis, per step: sense C at the current position (Shepard-
    interpolated, weights 3^-d over the voxel and its face neighbours, when
    `interpolated`; else the voxel value), memory = (C_now, C_prev),
    ratio = C_now/C_prev, then
        ratio < 1:   rate = p_desc
        ratio >= 1:  with probability a = p_pivot dt / ratio, rate = a;
                     otherwise rate = p_asc
    and tumble with probability rate dt (redraw the direction, no push);
    otherwise push F along the current direction. So
        P(tumble | descending) = p_desc dt
        P(tumble | ascending)  = a^2 dt + (1 - a) p_asc dt.
    (The pivot rate is already multiplied by dt and is multiplied by dt
    again: a Java quirk, kept.) Only the sign of ratio - 1 matters (a ~
    p_pivot dt), so the drift does not depend on the slope. The drift has no
    closed form with inertia; it is predicted by a numpy reimplementation of
    the rule above (same grid, same Shepard weights, the mode's integrator, 4000
    independent cells). memory_duration is never read.

MEASUREMENT AND PASS
    A: |F| in {0, F} to 1e-9; q_r, q_t, f_run within 3 s.e.; direction
       constant within runs; successive-run cos mean within 3 s.e. of 0;
       run directions uniform (KS p > 0.001 on u_z).
    B: D_eff from per-cell TAMSD fit to 6D[t - T(1 - e^{-t/T})], T = 1/p_end_run,
       within 3 s.e.; <|v|> against the numpy reference within 3 s.e.
    C: max speed = F/c (base) or F/gamma (updated) to 1e-9 (relative).
    D: D within 3 s.e.; force components uniform (KS), lag-1 corr ~ 0.
    E: numpy Shepard = engine Shepard to 1e-12; tumble counts on ascending
       and descending steps within 3 s.e. of the rule; |F| in {0, F};
       drift within 3 s.e. (combined) of the numpy reference in every
       condition; drift the same (1 %) over a 10x range of slopes;
       memory_duration has no effect
       (identical trajectories).

Run:  PYTHONPATH=$PWD python Validation/A_core/A05_motility/code/run_motility.py
"""
from __future__ import annotations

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
DT = 0.005
C = 20.0                       # base: friction c; updated: drag gamma = 6 pi eta r
R = 0.5
M = vk.sphere_mass_mode(R, MODE)
ETA = C / (6 * np.pi * R)      # updated: viscosity giving gamma = C
T_B = 298.15                   # updated, part B only: temperature (K)
KT_GAMMA = vk.kT(T_B) / C if MODE == "updated" else 0.0
TAU = M / C if MODE == "base" else 0.0
BOX = 200.0
NG = 64
H = BOX / NG
ZC = -BOX / 2 + (np.arange(NG) + 0.5) * H
CHECKS = []
RNG = np.random.default_rng(2024)


def check(part, name, ok, detail):
    CHECKS.append((part, name, detail, vk.verdict(ok)))
    print(f"{part} {name:46s} {detail}  {vk.verdict(ok)}")
    return ok


def make(behaviour, n, interval=1.0, seed=1, slope=None, box=None, temperature=0.0):
    """box: a larger domain for runs that do not use the field (B, C, D):
    run_tumble at p_end_run 0.1 spreads ~180 um in 2000 s.
    temperature: updated mode only (0 = no thermal noise)."""
    doc = vk.load_composite_doc(HERE / "composite.yaml")
    vk.set_mode(doc, MODE, {"viscosity": ETA, "temperature": temperature}
                if MODE == "updated" else None)
    sp = vk.sim_config(doc)["spec"]
    if box is not None:
        sp["domain"]["size"] = [box] * 3
    sp["species"][0]["behaviours"] = [behaviour]
    sp["cells"] = [{"species": "cell", "position": [0.0, 0.0, 0.0]} for _ in range(n)]
    sp["seed"] = seed
    doc["state"]["simbiotics"]["interval"] = interval
    c = vk.build(doc)
    w = vk.world_of(c)
    if slope is not None:
        impose(w, slope)
    return c, w


def field_values(slope):
    return 1.0 + slope * ZC


def impose(w, slope):
    """C(z) = 1 + slope z at the voxel centres (x fastest, z slowest)."""
    vals = np.broadcast_to(field_values(slope)[:, None, None], (NG, NG, NG)).ravel()
    w.set_concentration_field("A", vals.tolist())


def step_to(c, w, n, dt):
    while w.step_count() < n:
        c.run(dt)


def per_step(c, w, nsteps, interval):
    """positions and velocities after every step 0..nsteps, indexed by the
    World's step count. process-bigraph's float clock now and then advances
    two steps in one call; the step it skips over is left as NaN and every
    per-step statistic below uses only valid consecutive steps."""
    P = np.full((nsteps + 1, w.population(), 3), np.nan)
    V = np.full_like(P, np.nan)
    P[0], V[0] = w.positions(), w.velocities()
    while w.step_count() < nsteps:
        c.run(interval)
        k = w.step_count()
        if k <= nsteps:
            P[k], V[k] = w.positions(), w.velocities()
    miss = int(np.isnan(P[:, 0, 0]).sum())
    print(f"   per-step record: {nsteps} steps, {miss} skipped by the composite clock")
    return P, V


def sampled(c, w, t_end, every):
    """positions every `every` s (by World step count)."""
    nper = int(round(every / DT))
    nsamp = int(round(t_end / every))
    P = np.empty((nsamp + 1, w.population(), 3))
    S = np.empty((nsamp + 1, w.population()))
    P[0] = w.positions()
    S[0] = np.linalg.norm(np.array(w.velocities()), axis=1)
    for i in range(1, nsamp + 1):
        step_to(c, w, i * nper, every)
        # the composite clock may overshoot by one step (5 ms in 1 s)
        assert w.step_count() - i * nper <= 1
        P[i] = w.positions()
        S[i] = np.linalg.norm(np.array(w.velocities()), axis=1)
    return P, S


def motor_force(V):
    """F_k (force applied in step k, k = 1..n) from v_{k-1}, v_k (base) or
    from v_k alone (updated, T = 0: v_k = F_k/gamma)."""
    if MODE == "updated":
        return C * V[1:]
    return M * (V[1:] - V[:-1]) / DT + C * V[:-1]


def z_of(meas, se, pred):
    return (meas - pred) / se if se > 0 else np.inf


# ------------------------------------------------------------------ helpers: rates
def binom(k, n):
    p = k / n
    return p, np.sqrt(p * (1 - p) / n)


# ------------------------------------------------------------------ A
def part_a():
    pr, pt, F = 0.25, 0.35, 20.0
    beh = {"type": "run_tumble", "p_end_run": pr, "p_end_tumble": pt, "run_force": F}
    n = int(round(100.0 / DT))
    c, w = make(beh, 200, interval=DT)
    _, V = per_step(c, w, n, DT)
    Fm = motor_force(V)                       # (n, cells, 3)
    mag = np.linalg.norm(Fm, axis=2)
    ok = ~np.isnan(mag[:, 0])                  # row k-1 <-> step k
    run = np.where(np.isnan(mag), False, mag > F / 2)
    dev = np.nanmax(np.minimum(mag, np.abs(mag - F)))
    check("A", "|F| in {0, run_force}", dev < 1e-9, f"max dev {dev:.1e}")
    # transitions (the state before step 1 is TUMBLE)
    prev = np.vstack([np.zeros((1, run.shape[1]), bool), run[:-1]])
    pok = (np.concatenate([[True], ok[:-1]]) & ok)[:, None] & np.ones(run.shape[1], bool)
    n_rr = (prev & ~run & pok).sum(), (prev & pok).sum()
    n_tt = (~prev & run & pok).sum(), (~prev & pok).sum()
    qr, qr_se = binom(*n_rr)
    qt, qt_se = binom(*n_tt)
    check("A", "q_r = p_end_run dt", abs(z_of(qr, qr_se, pr * DT)) < 3,
          f"{qr:.5f} +- {qr_se:.5f} vs {pr*DT:.5f} (z {z_of(qr, qr_se, pr*DT):+.2f})")
    check("A", "q_t = p_end_tumble dt", abs(z_of(qt, qt_se, pt * DT)) < 3,
          f"{qt:.5f} +- {qt_se:.5f} vs {pt*DT:.5f} (z {z_of(qt, qt_se, pt*DT):+.2f})")
    half = run[n // 2:][ok[n // 2:]]           # after burn-in, per-cell fractions
    fc = half.mean(axis=0)
    f, f_se = fc.mean(), fc.std(ddof=1) / np.sqrt(len(fc))
    fp = pt / (pr + pt)
    check("A", "f_run = q_t/(q_r+q_t)", abs(z_of(f, f_se, fp)) < 3,
          f"{f:.4f} +- {f_se:.4f} vs {fp:.4f} (z {z_of(f, f_se, fp):+.2f})")
    # directions: constant inside a run; independent between runs
    u = Fm / np.where(mag > 0, mag, 1)[..., None]
    same = run[1:] & run[:-1] & pok[1:]
    inrun = np.max(np.linalg.norm(u[1:] - u[:-1], axis=2)[same])
    check("A", "direction constant within a run", inrun < 1e-9, f"max |du| {inrun:.1e}")
    starts = run & ~prev & pok
    gaps = np.flatnonzero(~ok)
    cos, uz, lens = [], [], []
    for j in range(run.shape[1]):
        ks = np.flatnonzero(starts[:, j])
        dirs = u[ks, j]
        uz.extend(dirs[:, 2])
        cos.extend(np.sum(dirs[1:] * dirs[:-1], axis=1))
        ends = np.flatnonzero(prev[:, j] & ~run[:, j])
        for s in ks:
            e = ends[ends > s]
            if len(e) and not np.any((gaps >= s - 1) & (gaps <= e[0])):
                lens.append(e[0] - s)
    cos = np.array(cos)
    cm, cse = cos.mean(), cos.std(ddof=1) / np.sqrt(len(cos))
    check("A", "successive runs uncorrelated", abs(cm / cse) < 3,
          f"<cos> {cm:+.4f} +- {cse:.4f} over {len(cos)} pairs")
    ks_p = stats.kstest(np.array(uz), "uniform", args=(-1, 2)).pvalue
    check("A", "run directions uniform (u_z)", ks_p > 1e-3, f"KS p {ks_p:.3f}")
    lens = np.array(lens)
    mean_len = lens.mean() * DT
    vk.write_csv(DATA / "A_run_lengths.csv", ["run_length_steps"], [[x] for x in lens])
    vk.write_csv(DATA / "A_run_tumble_rule.csv",
                 ["quantity", "measured", "se", "predicted"],
                 [["q_r", qr, qr_se, pr * DT], ["q_t", qt, qt_se, pt * DT],
                  ["f_run", f, f_se, fp], ["mean_run_s", mean_len,
                   lens.std(ddof=1) * DT / np.sqrt(len(lens)), 1 / (pr * DT) * DT],
                  ["cos_successive_runs", cm, cse, 0.0], ["uz_KS_p", ks_p, 0, np.nan]])
    return {"lens": lens, "q": pr * DT}


# ------------------------------------------------------------------ B
def ref_run_tumble(pr, pt, F, ncell=2000, t_burn=50.0, t_meas=200.0, seed=7):
    """numpy run_tumble + the mode's integrator: <|v|> with s.e. (per-cell
    means). Updated: v = F/gamma + thermal displacement/dt (T = T_B)."""
    rng = np.random.default_rng(seed)
    v = np.zeros((ncell, 3))
    d = np.tile([1.0, 0, 0], (ncell, 1))
    running = np.zeros(ncell, bool)
    nb, nm = int(t_burn / DT), int(t_meas / DT)
    acc = np.zeros(ncell)
    for k in range(nb + nm):
        u = rng.random(ncell)
        running = np.where(running, u >= pr * DT, u < pt * DT)
        th = rng.random(ncell) * 2 * np.pi
        z = rng.random(ncell) * 2 - 1
        r = np.sqrt(1 - z * z)
        new = np.stack([r * np.cos(th), r * np.sin(th), z], 1)
        d = np.where(running[:, None], d, new)
        Fv = np.where(running[:, None], F * d, 0.0)
        if MODE == "updated":
            v = Fv / C + rng.normal(0.0, np.sqrt(2 * KT_GAMMA * DT), (ncell, 3)) / DT
        else:
            v = v + DT * (Fv - C * v) / M
        if k >= nb:
            acc += np.linalg.norm(v, axis=1)
    per = acc / nm
    return per.mean(), per.std(ddof=1) / np.sqrt(ncell)


def msd_fit(P, every, T, lag_max):
    lags = np.arange(1, int(lag_max / every) + 1)
    t = lags * every
    g = t - T * (1 - np.exp(-t / T)) if T > 0 else t
    Ds, msds = [], []
    for j in range(P.shape[1]):
        m = vk.tamsd(P[:, j], lags)
        msds.append(m)
        Ds.append((g @ m) / (g @ g) / 6)
    Ds = np.array(Ds)
    return Ds.mean(), Ds.std(ddof=1) / np.sqrt(len(Ds)), t, np.mean(msds, axis=0)


def part_b():
    pt, F = 0.35, 20.0
    vrun = F / C
    rows, curves = [], {}
    for pr in (0.1, 0.25, 0.5, 1.0):
        beh = {"type": "run_tumble", "p_end_run": pr, "p_end_tumble": pt, "run_force": F}
        c, w = make(beh, 400, interval=1.0, seed=11, box=4000.0,
                    temperature=T_B if MODE == "updated" else 0.0)
        P, S = sampled(c, w, 2000.0, 1.0)
        q = pr * DT
        f = pt / (pr + pt)
        Dp = vrun**2 * f * DT * (2 - q) / (6 * q) + KT_GAMMA
        T = 1 / pr
        D, Dse, t, msd = msd_fit(P[50:], 1.0, T, 20 * T)
        sp = S[50:].mean(axis=0)
        s, sse = sp.mean(), sp.std(ddof=1) / np.sqrt(len(sp))
        sref, sref_se = ref_run_tumble(pr, pt, F)
        zD = z_of(D, Dse, Dp)
        zs = (s - sref) / np.hypot(sse, sref_se)
        check("B", f"D_eff, p_end_run {pr}", abs(zD) < 3,
              f"{D:.4f} +- {Dse:.4f} vs {Dp:.4f} (z {zD:+.2f})")
        check("B", f"<|v|>, p_end_run {pr}", abs(zs) < 3,
              f"{s:.4f} +- {sse:.4f} vs ref {sref:.4f} +- {sref_se:.4f}; f v_run {f*vrun:.4f}")
        rows.append([pr, pt, f, D, Dse, Dp, zD, s, sse, sref, sref_se, f * vrun])
        curves[pr] = (t, msd, Dp, T)
    vk.write_csv(DATA / "B_run_tumble_diffusion.csv",
                 ["p_end_run", "p_end_tumble", "f_run", "D_measured", "D_se", "D_predicted",
                  "z", "mean_speed", "mean_speed_se", "mean_speed_ref", "mean_speed_ref_se",
                  "f_run_v_run"], rows)
    return rows, curves


# ------------------------------------------------------------------ C
def part_c():
    rows = []
    for F in (5.0, 10.0, 20.0, 40.0):
        beh = {"type": "run_tumble", "p_end_run": 0.1, "p_end_tumble": 0.35, "run_force": F}
        c, w = make(beh, 50, interval=1.0, seed=3, box=4000.0)
        _, S = sampled(c, w, 60.0, 1.0)
        vmax = S.max()
        rel = vmax / (F / C) - 1
        rows.append([F, vmax, F / C, rel])
        check("C", f"terminal speed, F = {F:g}", abs(rel) < 1e-9, f"{vmax:.10f} vs {F/C:g}")
    vk.write_csv(DATA / "C_run_speed.csv", ["run_force", "v_max", "F_over_c", "rel_error"], rows)
    return rows


# ------------------------------------------------------------------ D
def part_d():
    rows = []
    for k in (0.5, 1.0, 2.0):
        c, w = make({"type": "random_walk", "random_constant": k}, 400, interval=1.0, seed=5, box=4000.0)
        P, _ = sampled(c, w, 1000.0, 1.0)
        D, Dse, _, _ = msd_fit(P, 1.0, TAU, 100.0)
        Dp = k * k / (6 * C * C)
        zD = z_of(D, Dse, Dp)
        rows.append([k, D, Dse, Dp, zD])
        check("D", f"random_walk D, k = {k:g}", abs(zD) < 3,
              f"{D:.6f} +- {Dse:.6f} vs {Dp:.6f} (z {zD:+.2f})")
    vk.write_csv(DATA / "D_random_walk.csv", ["k", "D_measured", "D_se", "D_predicted", "z"], rows)
    k = 1.0
    c, w = make({"type": "random_walk", "random_constant": k}, 100, interval=DT, seed=6)
    _, V = per_step(c, w, 400, DT)
    Fm = motor_force(V)
    a = k / np.sqrt(DT)
    okd = ~np.isnan(Fm[:, 0, 0])
    comp = Fm[okd].reshape(-1) / a
    ks_p = stats.kstest(comp, "uniform", args=(-1, 2)).pvalue
    check("D", "force components uniform on +-k/sqrt(dt)", ks_p > 1e-3 and np.abs(comp).max() <= 1 + 1e-9,
          f"KS p {ks_p:.3f}, max |F|/a {np.abs(comp).max():.6f}")
    x = Fm[:, :, 0]
    pair = okd[1:] & okd[:-1]
    r1 = np.corrcoef(x[1:][pair].ravel(), x[:-1][pair].ravel())[0, 1]
    check("D", "force fresh every step (lag-1 corr)", abs(r1) * np.sqrt(x[1:][pair].size) < 3,
          f"r1 {r1:+.4f}")
    return rows, comp


# ------------------------------------------------------------------ E: numpy reference
def shepard(P, cz):
    """Engine's sheppard_concentration for a field that varies only in z.

    P (n, 3); cz (NG,) concentrations along z. Weights 3^-|centre - p| over
    the voxel and its existing face neighbours."""
    idx = np.clip(np.floor((P + BOX / 2) / H), 0, NG - 1).astype(int)
    cen = -BOX / 2 + (idx + 0.5) * H
    def wgt(off):
        cc = cen + off * H
        return 3.0 ** (-np.linalg.norm(cc - P, axis=1))
    w0 = wgt(np.zeros(3))
    tw = w0.copy()
    ts = w0 * cz[idx[:, 2]]
    for a in range(3):
        for s in (-1, 1):
            off = np.zeros(3)
            off[a] = s
            ok = (idx[:, a] + s >= 0) & (idx[:, a] + s < NG)
            ww = np.where(ok, wgt(off), 0.0)
            zi = np.clip(idx[:, 2] + (s if a == 2 else 0), 0, NG - 1)
            tw += ww
            ts += ww * cz[zi]
    return ts / tw


def voxel_conc(P, cz):
    iz = np.clip(np.floor((P[:, 2] + BOX / 2) / H), 0, NG - 1).astype(int)
    return cz[iz]


def ref_chemotaxis(slope, p_asc=10.0, p_desc=85.0, pivot=None, interp=True, F=20.0,
                   ncell=4000, t_end=150.0, every=1.0, seed=99):
    """numpy chemotaxis rule + integrator; returns mean z(t) and per-cell z."""
    rng = np.random.default_rng(seed)
    if pivot is None:
        pivot = p_asc + abs(p_desc - p_asc) / 2
    cz = field_values(slope)
    sense = shepard if interp else voxel_conc
    x = np.zeros((ncell, 3))
    v = np.zeros((ncell, 3))
    d = np.tile([1.0, 0, 0], (ncell, 1))
    m0 = np.zeros(ncell)
    nper = int(round(every / DT))
    Z = [x[:, 2].copy()]
    with np.errstate(divide="ignore", invalid="ignore"):
        for k in range(1, int(round(t_end / DT)) + 1):
            m1, m0 = m0, sense(x, cz)
            ratio = m0 / m1
            pp = pivot * DT
            u1 = rng.random(ncell)
            asc_rate = np.where(pp / ratio > u1, pp / ratio, p_asc)
            rate = np.where(1.0 > ratio, p_desc, asc_rate)
            tumble = rng.random(ncell) < rate * DT
            th = rng.random(ncell) * 2 * np.pi
            zz = rng.random(ncell) * 2 - 1
            rr = np.sqrt(1 - zz * zz)
            new = np.stack([rr * np.cos(th), rr * np.sin(th), zz], 1)
            Fv = np.where(tumble[:, None], 0.0, F * d)
            d = np.where(tumble[:, None], new, d)
            if MODE == "updated":
                v = Fv / C
            else:
                v = v + DT * (Fv - C * v) / M
            x = x + DT * v
            if k % nper == 0:
                Z.append(x[:, 2].copy())
    return np.array(Z)


def drift(Z, every=1.0, t0=20.0):
    """per-cell (z(T) - z(t0))/(T - t0): mean and s.e."""
    i0 = int(round(t0 / every))
    T = (len(Z) - 1) * every
    per = (Z[-1] - Z[i0]) / (T - t0)
    return per.mean(), per.std(ddof=1) / np.sqrt(len(per))


E_CASES = [  # name, slope, p_asc, p_desc, pivot, interpolated
    ("uniform (control)", 0.0, 10, 85, None, True),
    ("slope 0.0005", 0.0005, 10, 85, None, True),
    ("slope 0.002", 0.002, 10, 85, None, True),
    ("slope 0.005", 0.005, 10, 85, None, True),
    ("slope 0.005, voxel sensing", 0.005, 10, 85, None, False),
    ("p_asc 40", 0.005, 40, 85, None, True),
    ("p_asc = p_desc = 85", 0.005, 85, 85, None, True),
    ("p_asc = p_desc = 85, pivot 0", 0.005, 85, 85, 0.0, True),
    ("p_asc 10, pivot 0", 0.005, 10, 85, 0.0, True),
]


def chem_beh(p_asc=10.0, p_desc=85.0, pivot=None, interp=True, memory=None):
    b = {"type": "chemotaxis", "chemical_id": "A", "run_force": 20.0,
         "p_tumble_if_ascending": p_asc, "p_tumble_if_descending": p_desc,
         "interpolated": interp}
    if pivot is not None:
        b["p_tumble_pivot"] = pivot
    if memory is not None:
        b["memory_duration"] = memory
    return b


def part_e():
    # E1: Shepard in numpy == engine
    c, w = make(chem_beh(), 1, interval=DT, slope=0.005)
    pts = RNG.uniform(-99, 99, size=(300, 3))
    eng = np.array([w.extracellular_concentration_interpolated("A", tuple(p)) for p in pts])
    err = np.max(np.abs(eng - shepard(pts, field_values(0.005))))
    check("E", "numpy Shepard = engine Shepard", err < 1e-12, f"max |diff| {err:.1e}")
    # E2: the rule step by step
    slope, p_asc, p_desc = 0.005, 10.0, 85.0
    pivot = p_asc + (p_desc - p_asc) / 2
    n = int(round(30.0 / DT))
    c, w = make(chem_beh(), 300, interval=DT, slope=slope)
    P, V = per_step(c, w, n, DT)
    Fm = motor_force(V)
    mag = np.linalg.norm(Fm, axis=2)
    dev = np.nanmax(np.minimum(mag, np.abs(mag - 20.0)))
    check("E", "|F| in {0, run_force}", dev < 1e-9, f"max dev {dev:.1e}")
    tumble = mag < 10.0                               # row k-1 <-> step k
    cz = field_values(slope)
    Cs = np.array([shepard(P[k], cz) for k in range(n)])   # sensed in step k+1
    ratio = Cs[1:] / Cs[:-1]                          # steps 2..n
    valid = ~np.isnan(ratio) & ~np.isnan(mag[1:])
    ratio = np.where(valid, ratio, np.nan)
    tb = tumble[1:]
    a = pivot * DT / ratio
    p_pred = np.where(ratio < 1, p_desc * DT, a * a * DT + (1 - a) * p_asc * DT)
    rows = []
    for name, mask in (("descending", valid & (ratio < 1)), ("ascending (ratio >= 1)", valid & (ratio >= 1))):
        k_obs = tb[mask].sum()
        exp = p_pred[mask].sum()
        se = np.sqrt((p_pred[mask] * (1 - p_pred[mask])).sum())
        nn = mask.sum()
        zt = (k_obs - exp) / se
        rows.append([name, nn, k_obs, exp, se, k_obs / nn, exp / nn, zt])
        check("E", f"tumbles on {name} steps", abs(zt) < 3,
              f"{k_obs} of {nn} vs {exp:.1f} +- {se:.1f} (z {zt:+.2f}); p/step {k_obs/nn:.4f}")
    # the naive rule (p_asc dt on ascending steps, ignoring the pivot branch)
    asc = valid & (ratio >= 1)
    naive = asc.sum() * p_asc * DT
    rows.append(["ascending, naive p_asc dt", asc.sum(), tb[asc].sum(), naive,
                 np.sqrt(naive * (1 - p_asc * DT)), tb[asc].mean(), p_asc * DT,
                 (tb[asc].sum() - naive) / np.sqrt(naive * (1 - p_asc * DT))])
    vk.write_csv(DATA / "E_tumble_rule.csv",
                 ["steps", "n_steps", "tumbles", "expected", "se", "p_measured", "p_predicted", "z"], rows)
    # E3: drift against the numpy reference
    drows, traces = [], {}
    for name, sl, pa, pd, pv, ip in E_CASES:
        c, w = make(chem_beh(pa, pd, pv, ip), 400, interval=1.0, seed=21, slope=sl)
        P, _ = sampled(c, w, 150.0, 1.0)
        Z = P[:, :, 2]
        dm, dse = drift(Z)
        Zr = ref_chemotaxis(sl, pa, pd, pv, ip)
        rm, rse = drift(Zr)
        zz = (dm - rm) / np.hypot(dse, rse)
        drows.append([name, sl, pa, pd, "default" if pv is None else pv, ip, dm, dse, rm, rse, zz,
                      Z[-1].mean()])
        traces[name] = (Z.mean(axis=1), Zr.mean(axis=1), Z)
        check("E", f"drift: {name}", abs(zz) < 3,
              f"{dm:+.4f} +- {dse:.4f} vs ref {rm:+.4f} +- {rse:.4f} (z {zz:+.2f})")
    vk.write_csv(DATA / "E_drift.csv",
                 ["case", "slope", "p_asc", "p_desc", "pivot", "interpolated", "drift", "drift_se",
                  "drift_ref", "drift_ref_se", "z", "mean_z_150s"], drows)
    # only the sign of ratio - 1 matters, except in the pivot branch's
    # comparison p/ratio > u (ratio ~ 1 + slope dz/C): so trajectories are
    # identical except where that comparison falls the other way
    ds = [r[6] for r in drows[1:4]]
    Zs_ = [traces[E_CASES[i][0]][2] for i in (1, 2, 3)]
    ident = [np.mean(np.all(Zs_[0] == z, axis=0)) for z in Zs_[1:]]
    spread = (max(ds) - min(ds)) / np.mean(ds)
    check("E", "drift independent of slope (10x range)", spread < 0.01,
          f"drifts {', '.join(f'{d:.4f}' for d in ds)} (spread {spread*100:.2f} %); "
          f"cells with identical paths: {ident[0]*100:.1f} %, {ident[1]*100:.1f} %")
    # E4: memory_duration is never read
    Zs = []
    for mem in (0.05, 5.0, 500.0):
        c, w = make(chem_beh(memory=mem), 100, interval=1.0, seed=21, slope=0.005)
        P, _ = sampled(c, w, 50.0, 1.0)
        Zs.append(P)
    same_m = all(np.array_equal(Zs[0], z) for z in Zs[1:])
    check("E", "memory_duration has no effect", same_m, "0.05, 5, 500 s: identical trajectories")
    vk.write_csv(DATA / "E_memory_duration.csv", ["memory_duration_s", "mean_z_50s"],
                 [[m, z[-1, :, 2].mean()] for m, z in zip((0.05, 5.0, 500.0), Zs)])
    return rows, drows, traces


# ------------------------------------------------------------------ figures
def fig_motility(A, Brows, Bcurves, Crows, Drows, comp):
    fig, ax = vk.plt.subplots(2, 2, figsize=(10.5, 8.2))
    a = ax[0, 0]
    L = np.sort(A["lens"])
    q = A["q"]
    surv = 1.0 - np.arange(len(L)) / len(L)          # P(run >= L_i steps)
    a.semilogy(L * DT, surv, "-", color=vk.COLORS[0], lw=2, label=f"engine, {len(L)} complete runs")
    kk = np.arange(1, L.max() + 1)
    a.semilogy(kk * DT, (1 - q) ** (kk - 1), "--", color=vk.COLORS[1],
               label=r"$(1 - q_r)^{n-1}$, $q_r = p_{end\,run}\,\Delta t$")
    a.set_xlabel("run length (s)")
    a.set_ylabel("P(run lasts at least t)")
    a.set_title("(a) run lengths, run_tumble (100 s window)")
    a.legend()
    a = ax[0, 1]
    for i, (pr, (t, msd, Dp, T)) in enumerate(Bcurves.items()):
        a.loglog(t, msd, "o", ms=3, color=vk.COLORS[i], label=f"p_end_run {pr:g}")
        a.loglog(t, 6 * Dp * (t - T * (1 - np.exp(-t / T))), "-", color=vk.COLORS[i], lw=1)
    a.set_xlabel("lag (s)")
    a.set_ylabel(r"MSD ($\mu$m$^2$)")
    a.set_title("(b) run_tumble MSD; lines: prediction")
    a.legend(fontsize=9)
    a = ax[1, 0]
    B = np.array([r[:12] for r in Brows], float)
    a.errorbar(B[:, 0], B[:, 3], yerr=3 * B[:, 4], fmt="o", color=vk.COLORS[0], label="engine (3 s.e.)")
    pp = np.linspace(0.08, 1.1, 100)
    f = 0.35 / (pp + 0.35)
    a.plot(pp, f / (3 * pp), "-", color=vk.COLORS[1], label=r"$f_{run} v_{run}^2/(3 p_{end\,run})$")
    D = np.array(Drows, float)
    a.set_xscale("log")
    a.set_yscale("log")
    a.set_xlabel("p_end_run (1/s)")
    a.set_ylabel(r"$D_{eff}$ ($\mu$m$^2$/s)")
    a.set_title("(c) effective diffusion")
    a.legend()
    ins = a.inset_axes([0.08, 0.1, 0.36, 0.36])
    ins.errorbar(D[:, 0], D[:, 1], yerr=3 * D[:, 2], fmt="s", ms=3, color=vk.COLORS[2])
    kk = np.linspace(0.4, 2.2, 50)
    ins.plot(kk, kk**2 / (6 * C * C), "-", color=vk.COLORS[1])
    ins.set_xscale("log")
    ins.set_yscale("log")
    ins.set_xticks([0.5, 1, 2], ["0.5", "1", "2"])
    ins.minorticks_off()
    ins.set_xlabel("k", fontsize=8, labelpad=0)
    ins.set_title(r"random_walk D vs $k^2/(6c^2)$", fontsize=9)
    ins.tick_params(labelsize=8)
    a = ax[1, 1]
    Cr = np.array(Crows, float)
    a.plot(Cr[:, 0], Cr[:, 1], "o", color=vk.COLORS[0], label="engine, max speed")
    a.plot(Cr[:, 0], Cr[:, 0] / C, "-", color=vk.COLORS[1],
           label="F/c" if MODE == "base" else r"F/$\gamma$")
    a.set_xlabel("run_force")
    a.set_ylabel(r"run speed ($\mu$m/s)")
    a.set_title("(d) run speed")
    a.legend(loc="upper left")
    ins = a.inset_axes([0.6, 0.12, 0.36, 0.33])
    ins.hist(comp, bins=40, range=(-1, 1), density=True, color=vk.COLORS[2])
    ins.axhline(0.5, color=vk.COLORS[1])
    ins.set_title("random_walk F / (k dt$^{-1/2}$)", fontsize=9)
    ins.tick_params(labelsize=8)
    fig.tight_layout()
    vk.save(fig, FIGS / "motility.svg")


def fig_chemotaxis(Erule, Edrift, traces):
    fig, ax = vk.plt.subplots(1, 3, figsize=(15, 4.6))
    a = ax[0]
    t = np.arange(151.0)
    for i, name in enumerate(["uniform (control)", "slope 0.005", "slope 0.005, voxel sensing",
                              "p_asc = p_desc = 85", "p_asc = p_desc = 85, pivot 0"]):
        m, r, _ = traces[name]
        a.plot(t, m, "-", color=vk.COLORS[i], label=name)
        a.plot(t, r, "--", color=vk.COLORS[i], lw=1)
    a.set_xlabel("time (s)")
    a.set_ylabel(r"mean z ($\mu$m)")
    a.set_title("(a) mean position; dashed: numpy rule")
    a.legend(fontsize=8)
    a = ax[1]
    E = Edrift
    y = np.arange(len(E))
    a.errorbar([r[6] for r in E], y, xerr=[3 * r[7] for r in E], fmt="o", color=vk.COLORS[0],
               label="engine (3 s.e.)")
    a.errorbar([r[8] for r in E], y + 0.2, xerr=[3 * r[9] for r in E], fmt="s", ms=4,
               color=vk.COLORS[1], label="numpy rule")
    a.set_yticks(y)
    a.set_yticklabels([r[0] for r in E], fontsize=9)
    a.invert_yaxis()
    a.axvline(0, color="0.6", lw=0.8)
    a.set_xlabel(r"drift up the gradient ($\mu$m/s)")
    a.set_title("(b) drift, 20 - 150 s")
    a.legend(fontsize=9, loc="lower right")
    a = ax[2]
    names = [r[0] for r in Erule]
    meas = [r[5] for r in Erule]
    pred = [r[6] for r in Erule]
    x = np.arange(len(names))
    a.bar(x - 0.2, meas, 0.4, color=vk.COLORS[0], label="engine")
    a.bar(x + 0.2, pred, 0.4, color=vk.COLORS[1], label="rule")
    a.set_xticks(x)
    a.set_xticklabels(["descending", "ascending", "ascending,\nnaive p_asc dt"], fontsize=9)
    a.set_ylabel("P(tumble) per step")
    a.set_yscale("log")
    a.set_title("(c) tumble probability by sensed trend")
    a.legend(fontsize=9)
    fig.tight_layout()
    vk.save(fig, FIGS / "chemotaxis.svg")


def main():
    print(vk.banner(f"A05 motility and chemotaxis, mode {MODE}"))
    A = part_a()
    Brows, Bcurves = part_b()
    Crows = part_c()
    Drows, comp = part_d()
    Erule, Edrift, traces = part_e()
    fig_motility(A, Brows, Bcurves, Crows, Drows, comp)
    fig_chemotaxis(Erule, Edrift, traces)
    vk.write_csv(DATA / "checks.csv", ["part", "check", "detail", "verdict"], CHECKS)
    n_ok = sum(c[3] == vk.verdict(True) for c in CHECKS)
    print(f"\n{n_ok}/{len(CHECKS)} checks pass")
    print(f"OVERALL: {vk.verdict(n_ok == len(CHECKS))}")


if __name__ == "__main__":
    main()
