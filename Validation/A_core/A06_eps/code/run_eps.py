"""A06 - Extracellular polymeric substance (EPS): particles and field.

GOAL
    Check both ways the port represents secreted matrix against the rules in
    the code (crates/simbiotics-core/src/transfer.rs::run_eps, a port of Java
    EPSProduction; behaviour.rs `secretor`, a port of Java Secretor;
    chemistry.rs StandardDiffusion), and then against continuum physics.
    Composite port of validation 06 (numbers in data/*_v1.csv).

MODES
    base:    Java Newtonian update, friction c = 2 the only force.
    updated: overdamped dynamics, eta = 1e-3 pN s/um^2, temperature 0 (no
             thermal noise), no forces. In both modes nothing pushes the cell
             or the particles, so nothing moves and every prediction below is
             the same in both modes: secretion, shedding, the cap, crowding
             and the field are rules that do not involve the dynamics.
             (No part here uses set_cell_eps_rates / cell_eps_rates, which
             base refuses.)

SYSTEM
    code/composite_particles.yaml: one sphere r = 0.5 um, `eps_secretion`,
    EPS particles of diameter 0.5 um, friction only in base, none in updated
    (nothing moves), 80 um box, TIME_STEP 0.125 s.
    code/composite_field.yaml: one sphere at a voxel centre, `secretor` of
    chemical EPS (s = 1 /s), D = 1 um^2/s, k = 0.01 /s, 64^3 grid
    (h = 1.25 um), TIME_STEP 0.25 s.
      A. particle timing, deviation 0: (g, V_c) = (0.01, 0.25), (0.02, 0.25),
         (0.05, 0.5), (0.01, 0.1); one cell, 10 particles, every step.
         Deviation 0.5 g: 400 isolated cells (4 um apart), first particle.
      B. max_secretions 0, 1, 5, 10: particles after 400 s (g = V_c = 0.25).
      C. crowding: one cell, g 0.05, V_c 0.25, 3000 s, every step.
      D. field mass balance: 1 and 4 cells, 400 s, total every step.
      E. field values: the engine's 64^3 field after D (1 cell) against a numpy
         StandardDiffusion driven by the engine's per-step secretion.
      F. halo: k = 0.04, 0.0178, 0.01; 1500 s; profile averaged over the last
         200 s; decay length against sqrt(D/k).

PREDICTION
    run_eps, per step (Java EPSProduction):
        if V > V_c:   pick a spot at distance r + r_eps in a uniform random
                      direction; if any node contains it, skip the step
                      (V is NOT reset); if secretions > max_secretions skip;
                      else secretions += 1, spawn, V = 0
        else:         V += U[g - d, g + d] dt
    So with d = 0 a particle appears n_acc + 1 steps after the last one, where
    n_acc is the first n with the float sum of n increments g dt > V_c, plus
    a wait W >= 0 of blocked steps. A blocked step has probability phi = the
    fraction of the spawn sphere (radius r + r_eps) inside existing particles
    (computed from the actual particle positions), so W is geometric:
    E[W] = phi/(1 - phi), Var[W] = phi/(1 - phi)^2. The first particle can
    never be blocked. The cap admits max_secretions + 1 particles (the test is
    `secretions > max` before the increment; Java `secretions++ > max`).
    secretor, per step: each cell adds U[0.75 s, 1.25 s] dt to its voxel
    (Java's +-25 % noise). StandardDiffusion: q' = q - k q dt + sum over faces
    D dt h (C_nb - C) (clamped to what is available) + secretion; no-flux walls.
    Hence exactly M' = (1 - k dt) M + S with S in [0.75, 1.25] n s dt and
    E[S] = n s dt; M -> n s / k. The mean steady profile solves the lattice
    equation (L - k) C = -s/h^3 delta, whose continuum limit is
    C = s/(4 pi D r) e^{-r/lambda} (lambda = sqrt(D/k)) plus wall images.

MEASUREMENT AND PASS
    A: first spawn step = n_acc + 1 exactly; every later interval >= n_acc + 1;
       with deviation, first-spawn steps vs a numpy Monte Carlo of the rule
       (two-sample KS p > 0.001, mean within 3 s.e.).
    B: exactly max_secretions + 1 particles, none after.
    C: blocked steps within 3 s.e. of sum phi/(1 - phi), over all intervals and
       over those with phi < 0.9; no particle after the last one is
       consistent with the final open fraction (P(none) = phi^steps > 0.001).
    D: every step M' - (1 - k dt) M within [0.75, 1.25] n s dt (1e-9);
       mean secretion within 3 s.e. of n s dt.
    E: max |C_engine - C_numpy| / max C < 1e-10.
    F: lambda from a fit of the continuum model (with wall images) within
       2 % of sqrt(D/k); engine profile within 5 % of the lattice steady state
       for 2h < r < 25 um.

Run:  PYTHONPATH=$PWD python Validation/A_core/A06_eps/code/run_eps.py
"""
from __future__ import annotations

import pathlib
import sys

import numpy as np
from scipy import optimize, stats

HERE = pathlib.Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[2] / "common"))
import valkit as vk  # noqa: E402

MODES = ("base", "updated")
MODE = vk.current_mode(MODES)
DATA, FIGS = vk.out_dirs(HERE.parent, MODE)
DYN = {"viscosity": 1.0e-3, "temperature": 0.0}       # updated: no noise, nothing moves
DTP = 0.125
DTF = 0.25
R = 0.5
R_EPS = 0.25
BOX = 80.0
NG = 64
H = BOX / NG
DC = 1.0
SRC = (0.625, 0.625, 0.625)
CHECKS = []
RNG = np.random.default_rng(606)


def check(part, name, ok, detail):
    CHECKS.append((part, name, detail, vk.verdict(ok)))
    print(f"{part} {name:46s} {detail}  {vk.verdict(ok)}")
    return ok


def particles(g, vc, dev=0.0, cap=1_000_000, cells=None, seed=1):
    doc = vk.load_composite_doc(HERE / "composite_particles.yaml")
    vk.set_mode(doc, MODE, DYN if MODE == "updated" else None)
    sp = vk.sim_config(doc)["spec"]
    sp["species"][0]["behaviours"][0].update(
        {"growth_rate": g, "volume_threshold": vc, "deviation": dev, "max_secretions": cap})
    if cells is not None:
        sp["cells"] = [{"species": "cell", "position": list(map(float, p))} for p in cells]
    sp["seed"] = seed
    c = vk.build(doc)
    return c, vk.world_of(c)


def field(k=0.01, cells=(SRC,), seed=1, interval=DTF):
    doc = vk.load_composite_doc(HERE / "composite_field.yaml")
    vk.set_mode(doc, MODE, DYN if MODE == "updated" else None)
    sp = vk.sim_config(doc)["spec"]
    sp["chemicals"][0]["degradation"] = k
    sp["cells"] = [{"species": "cell", "position": list(map(float, p))} for p in cells]
    sp["seed"] = seed
    doc["state"]["simbiotics"]["interval"] = interval
    c = vk.build(doc)
    return c, vk.world_of(c)


def run_steps(c, w, n, dt, every_step):
    """advance n steps; call every_step(w) after each (step count checked)."""
    start = w.step_count()
    while w.step_count() < start + n:
        before = w.step_count()
        c.run(dt)
        assert w.step_count() == before + 1, "composite clock skipped a step"
        every_step(w)


def n_acc(g, vc, dt):
    """steps until the float accumulator exceeds V_c (as run_eps adds)."""
    v, n = 0.0, 0
    while not v > vc:
        v += g * dt
        n += 1
    return n


def spawn_steps(c, w, nsteps, dt=DTP, positions=False):
    steps, pos = [], []
    last = [w.eps_count()]

    def rec(w):
        n = w.eps_count()
        if n > last[0]:
            steps.extend([w.step_count()] * (n - last[0]))
            if positions:
                pos.append(np.array(w.eps_positions()))
            last[0] = n
    run_steps(c, w, nsteps, dt, rec)
    return np.array(steps), pos


def blocked_fraction(centre, eps_pos, n=400_000):
    """fraction of the spawn sphere (radius r + r_eps) inside a particle."""
    if len(eps_pos) == 0:
        return 0.0
    u = RNG.normal(size=(n, 3))
    u /= np.linalg.norm(u, axis=1)[:, None]
    pts = np.asarray(centre) + (R + R_EPS) * u
    e = np.asarray(eps_pos)
    near = e[np.linalg.norm(e - centre, axis=1) < R + 3 * R_EPS]
    blocked = np.zeros(n, bool)
    for p in near:
        blocked |= np.sum((pts - p) ** 2, axis=1) < R_EPS**2
    return blocked.mean()


# ------------------------------------------------------------------ A
A_CASES = [(0.01, 0.25), (0.02, 0.25), (0.05, 0.5), (0.01, 0.1)]


def part_a():
    rows = []
    for g, vc in A_CASES:
        na = n_acc(g, vc, DTP)
        c, w = particles(g, vc)
        steps, _ = spawn_steps(c, w, 10 * (na + 1) + 40)
        gaps = np.diff(np.concatenate([[0], steps]))
        first_ok = steps[0] == na + 1
        later_ok = np.all(gaps[1:] >= na + 1)
        waits = gaps[1:] - (na + 1)
        rows.append([g, vc, na, na + 1, steps[0], len(steps), waits.sum(), (na + 1) * DTP,
                     vc / g, 1 / ((na + 1) * DTP), g / vc])
        check("A", f"first particle, g {g:g}, V_c {vc:g}", first_ok,
              f"step {steps[0]} vs n_acc + 1 = {na + 1}")
        check("A", f"cycles >= n_acc + 1, g {g:g}, V_c {vc:g}", later_ok,
              f"{len(steps)} particles, blocked steps {waits.sum()}")
    vk.write_csv(DATA / "A_particle_timing.csv",
                 ["growth_rate", "volume_threshold", "n_acc", "cycle_steps", "first_spawn_step",
                  "particles", "blocked_steps", "cycle_s", "continuum_cycle_s",
                  "rate_discrete_per_s", "rate_continuum_per_s"], rows)
    # deviation: first particle of 400 isolated cells against a Monte Carlo
    g, vc, dev = 0.01, 0.25, 0.005
    grid = np.array([(x, y, 0.0) for x in np.arange(-38, 38, 4.0) for y in np.arange(-38, 38, 4.0)])[:361]
    c, w = particles(g, vc, dev, cells=grid, seed=4)
    first, seen = {}, [0]

    def rec(w):
        pos = w.eps_positions()
        for p in pos[seen[0]:]:
            j = int(np.argmin(np.linalg.norm(grid - np.array(p), axis=1)))
            first.setdefault(j, w.step_count())
        seen[0] = len(pos)
    nmax = int(1.3 * vc / ((g - dev) * DTP))
    run_steps(c, w, nmax, DTP, rec)
    eng = np.array(sorted(first.values()))
    mc = []
    for _ in range(20000):
        v, n = 0.0, 0
        while not v > vc:
            v += (g - dev + RNG.random() * 2 * dev) * DTP
            n += 1
        mc.append(n + 1)
    mc = np.array(mc)
    ks = stats.ks_2samp(eng, mc).pvalue
    z = (eng.mean() - mc.mean()) / np.hypot(eng.std(ddof=1) / np.sqrt(len(eng)),
                                            mc.std(ddof=1) / np.sqrt(len(mc)))
    check("A", "first particle with deviation (vs Monte Carlo)",
          ks > 1e-3 and abs(z) < 3 and len(eng) == len(grid),
          f"{len(eng)} cells, mean {eng.mean():.2f} vs {mc.mean():.2f} steps (z {z:+.2f}), KS p {ks:.3f}")
    vk.write_csv(DATA / "A_first_spawn_deviation.csv", ["cell", "first_spawn_step"],
                 [[j, s] for j, s in sorted(first.items())])
    return rows, eng, mc


# ------------------------------------------------------------------ B
def part_b():
    rows = []
    for cap in (0, 1, 5, 10):
        c, w = particles(0.25, 0.25, cap=cap)
        steps, _ = spawn_steps(c, w, int(400 / DTP))
        n = len(steps)
        rows.append([cap, n, cap + 1, steps[-1] * DTP])
        check("B", f"max_secretions {cap}", n == cap + 1,
              f"{n} particles (last at {steps[-1]*DTP:.1f} s), cap + 1 = {cap + 1}")
    vk.write_csv(DATA / "B_cap.csv", ["max_secretions", "particles", "cap_plus_one", "last_spawn_s"], rows)
    return rows


# ------------------------------------------------------------------ C
def part_c():
    g, vc = 0.05, 0.25
    na = n_acc(g, vc, DTP)
    c, w = particles(g, vc)
    centre = np.array(w.positions()[0])
    steps, pos = spawn_steps(c, w, int(3000 / DTP), positions=True)
    gaps = np.diff(np.concatenate([[0], steps]))
    waits = gaps - (na + 1)
    phi = np.array([0.0] + [blocked_fraction(centre, p) for p in pos[:-1]])
    ew = phi / (1 - phi)
    vw = phi / (1 - phi) ** 2
    z = (waits.sum() - ew.sum()) / np.sqrt(vw.sum())
    check("C", "blocked steps = sum phi/(1-phi), all", abs(z) < 3 and waits.min() >= 0,
          f"{waits.sum()} vs {ew.sum():.0f} +- {np.sqrt(vw.sum()):.0f} (z {z:+.2f}), {len(steps)} particles")
    lo = phi < 0.9
    z9 = (waits[lo].sum() - ew[lo].sum()) / np.sqrt(vw[lo].sum())
    check("C", "blocked steps, intervals with phi < 0.9", abs(z9) < 3,
          f"{waits[lo].sum()} vs {ew[lo].sum():.1f} +- {np.sqrt(vw[lo].sum()):.1f} (z {z9:+.2f}), "
          f"{lo.sum()} intervals")
    # the expected time of the next particle had it been allowed
    t_left = 3000 - steps[-1] * DTP
    phi_end = blocked_fraction(centre, pos[-1], n=4_000_000)
    ideal = int(3000 / ((na + 1) * DTP))
    n_left = int(round(t_left / DTP))
    p_none = phi_end ** n_left
    check("C", "near-jammed: no particle in the rest of the run",
          p_none > 1e-3,
          f"{len(steps)} particles (uncrowded {ideal}); last at {steps[-1]*DTP:.0f} s; open fraction "
          f"{1 - phi_end:.2e} -> mean wait {phi_end/(1 - phi_end)*DTP:.0f} s; "
          f"P(none in {t_left:.0f} s) = {p_none:.2f}")
    rows = [[i + 1, s * DTP, phi[i], waits[i], ew[i]] for i, s in enumerate(steps)]
    vk.write_csv(DATA / "C_crowding.csv",
                 ["particle", "spawn_time_s", "phi_before", "blocked_steps", "expected_blocked_steps"], rows)
    return steps, phi, waits, ew, na, ideal, phi_end, pos[-1], centre, t_left


# ------------------------------------------------------------------ D, E
def numpy_field(S, src_idx, k, nsteps):
    """StandardDiffusion in numpy: quantities q (NG^3, z, y, x order)."""
    vol = H**3
    q = np.zeros((NG, NG, NG))
    for n in range(nsteps):
        C = q / vol
        fut = q - k * q * DTF
        for ax in range(3):
            for s in (1, -1):
                Cn = np.roll(C, -s, axis=ax)
                qn = np.roll(q, -s, axis=ax)
                amt = DC * (Cn - C) / H * H * H * DTF
                amt = np.where((amt > 0) & (qn < amt), qn, amt)
                amt = np.where((amt < 0) & (q < -amt), -q, amt)
                # no-flux walls: the neighbour beyond the edge does not exist
                sl = [slice(None)] * 3
                sl[ax] = -1 if s == 1 else 0
                amt[tuple(sl)] = 0.0
                fut += amt
        fut[src_idx] += S[n]
        q = np.maximum(fut, 0.0)
    return q / vol


def part_d():
    rows, traces = [], {}
    k = 0.01
    nsteps = int(400 / DTF)
    keep = None
    for ncell in (1, 4):
        cells = [SRC] if ncell == 1 else [SRC, (10.625, 0.625, 0.625), (0.625, -9.375, 0.625),
                                          (-14.375, 5.625, 10.625)]
        c, w = field(k, cells, seed=8 + ncell)
        M = [w.total_extracellular("EPS")]
        run_steps(c, w, nsteps, DTF, lambda w: M.append(w.total_extracellular("EPS")))
        M = np.array(M)
        S = M[1:] - (1 - k * DTF) * M[:-1]
        lo, hi = 0.75 * ncell * DTF, 1.25 * ncell * DTF
        inside = np.all((S > lo - 1e-9) & (S < hi + 1e-9))
        x = S / (ncell * DTF)
        sd_pred = 0.5 / np.sqrt(12) / np.sqrt(ncell)
        z = (x.mean() - 1) / (sd_pred / np.sqrt(len(x)))
        check("D", f"step mass balance, {ncell} cell(s)", inside,
              f"S/(n s dt) in [{x.min():.4f}, {x.max():.4f}] within [0.75, 1.25]")
        check("D", f"mean secretion = n s dt, {ncell} cell(s)", abs(z) < 3,
              f"{x.mean():.5f} (sd {x.std():.4f} vs {sd_pred:.4f}; z {z:+.2f})")
        t = np.arange(nsteps + 1) * DTF
        pred = ncell / k * (1 - (1 - k * DTF) ** np.arange(nsteps + 1))
        traces[ncell] = (t, M, pred)
        rows.append([ncell, M[-1], pred[-1], ncell / k, x.mean(), x.std()])
        if ncell == 1:
            keep = (S, np.array(w.concentration_field("EPS")[1]).reshape(NG, NG, NG))
    vk.write_csv(DATA / "D_field_balance.csv",
                 ["cells", "M_400s", "M_400s_mean_prediction", "M_steady", "mean_S_over_nsdt", "sd_S_over_nsdt"],
                 rows)
    S, Ceng = keep
    i = int(np.floor((SRC[0] + BOX / 2) / H))
    Cnp = numpy_field(S, (i, i, i), k, len(S))
    err = np.max(np.abs(Ceng - Cnp)) / Ceng.max()
    check("E", "engine field = numpy StandardDiffusion", err < 1e-10, f"max rel diff {err:.1e} over 64^3 voxels")
    return traces, rows, err


# ------------------------------------------------------------------ F
CEN = -BOX / 2 + (np.arange(NG) + 0.5) * H


def images_model(pts, A, lam):
    """continuum point source with no-flux walls at +-BOX/2: the source and its
    mirror images (per axis x0 + 2 BOX s and BOX - x0 + 2 BOX s, s = -1, 0, 1)."""
    axes = [[x0 + 2 * BOX * s for s in (-1, 0, 1)] + [BOX - x0 + 2 * BOX * s for s in (-1, 0, 1)]
            for x0 in SRC]
    out = 0.0
    for ix in axes[0]:
        for iy in axes[1]:
            for iz in axes[2]:
                d = np.linalg.norm(pts - np.array([ix, iy, iz]), axis=1)
                out = out + np.exp(-d / lam) / d
    return A * out


def lattice_steady(k, src_idx, tol=1e-12):
    """(L - k) C = -s/h^3 delta, solved with conjugate gradients (SPD)."""
    from scipy.sparse import diags, identity, kron
    from scipy.sparse.linalg import cg
    n = NG
    e = np.ones(n)
    L1 = diags([e[:-1], -2 * e, e[:-1]], [-1, 0, 1]).tolil()
    L1[0, 0] = L1[-1, -1] = -1          # no-flux walls
    L1 = L1.tocsr() / H**2
    I = identity(n)
    L = kron(kron(L1, I), I) + kron(kron(I, L1), I) + kron(kron(I, I), L1)
    A = -(DC * L) + k * identity(n**3)
    b = np.zeros(n**3)
    b[np.ravel_multi_index(src_idx, (n, n, n))] = 1.0 / H**3
    x, info = cg(A.tocsr(), b, rtol=tol, maxiter=5000)
    assert info == 0
    return x.reshape(n, n, n)


def part_f():
    rows, profs = [], {}
    i = int(np.floor((SRC[0] + BOX / 2) / H))
    Z, Y, X = np.meshgrid(CEN, CEN, CEN, indexing="ij")
    P = np.stack([X.ravel(), Y.ravel(), Z.ravel()], 1)
    r = np.linalg.norm(P - np.array(SRC), axis=1)
    for k in (0.04, 0.0178, 0.01):
        lam = np.sqrt(DC / k)
        c, w = field(k, seed=31, interval=5.0)
        c.run(1300.0)
        acc, nacc = np.zeros(NG**3), 0
        while w.time() < 1500.0 - 1e-9:          # average the last 200 s, every 5 s
            c.run(5.0)
            acc += np.array(w.concentration_field("EPS")[1])
            nacc += 1
        Ceng = (acc / nacc)
        Clat = lattice_steady(k, (i, i, i)).ravel()
        sel = (r > 2 * H) & (r < 25.0)
        dev = np.max(np.abs(Ceng[sel] / Clat[sel] - 1))
        fsel = (r > 3 * H) & (r < min(3 * lam, 30.0))
        popt, _ = optimize.curve_fit(lambda _x, A, l: np.log(images_model(P[fsel], A, l)),
                                     None, np.log(Clat[fsel]), p0=(1 / (4 * np.pi), lam))
        lam_fit = popt[1]
        poptE, _ = optimize.curve_fit(lambda _x, A, l: np.log(images_model(P[fsel], A, l)),
                                      None, np.log(Ceng[fsel]), p0=(1 / (4 * np.pi), lam))
        rel = lam_fit / lam - 1
        relE = poptE[1] / lam - 1
        check("F", f"engine profile = lattice steady state, k {k:g}", dev < 0.05,
              f"max |rel diff| {dev:.3f} for 2h < r < 25 um")
        check("F", f"decay length, k {k:g}", abs(rel) < 0.02 and abs(relE) < 0.02,
              f"lattice {lam_fit:.3f}, engine {poptE[1]:.3f} vs sqrt(D/k) {lam:.3f} um "
              f"({rel*100:+.2f} %, {relE*100:+.2f} %); A = {popt[0]:.4f} vs 1/(4 pi D) {1/(4*np.pi):.4f}")
        rows.append([k, lam, lam_fit, poptE[1], rel, relE, popt[0], 1 / (4 * np.pi), dev])
        line = (np.abs(P[:, 1] - CEN[i]) < 1e-9) & (np.abs(P[:, 2] - CEN[i]) < 1e-9) & (P[:, 0] > SRC[0])
        profs[k] = (r[line], Ceng[line], Clat[line], images_model(P[line], popt[0], lam), lam)
    vk.write_csv(DATA / "F_halo.csv",
                 ["k", "lambda_sqrt_D_over_k", "lambda_fit_lattice", "lambda_fit_engine", "rel_lattice",
                  "rel_engine", "A_fit", "A_continuum", "max_rel_engine_vs_lattice"], rows)
    return rows, profs


# ------------------------------------------------------------------ figures
def fig_particles(Arows, eng, mc, Brows, C):
    steps, phi, waits, ew, na, ideal, phi_end, last_pos, centre, _ = C
    fig, ax = vk.plt.subplots(1, 3, figsize=(15, 4.4))
    a = ax[0]
    bins = np.arange(min(eng.min(), mc.min()) - 0.5, max(eng.max(), mc.max()) + 1.5)
    a.hist(mc, bins=bins, density=True, color=vk.COLORS[1], alpha=0.5, label="Monte Carlo of the rule")
    a.hist(eng, bins=bins, density=True, histtype="step", color=vk.COLORS[0], lw=1.6, label="engine, 361 cells")
    a.set_xlabel("step of the first particle")
    a.set_ylabel("probability")
    a.set_title("(a) first particle, deviation 0.5 g")
    a.legend(fontsize=9)
    a = ax[1]
    t = steps * DTP
    a.plot(t, np.arange(1, len(t) + 1), "-", color=vk.COLORS[0], label="engine")
    exp_t = np.cumsum((na + 1) + ew) * DTP
    a.plot(exp_t, np.arange(1, len(t) + 1), "--", color=vk.COLORS[1], label=r"cycle + $\phi/(1-\phi)$ waits")
    tt = np.linspace(0, 3000, 50)
    a.plot(tt, tt / ((na + 1) * DTP), ":", color="0.4", label="uncrowded (n_acc + 1 steps)")
    a.set_ylim(0, len(t) * 1.6)
    a.set_xlabel("time (s)")
    a.set_ylabel("EPS particles")
    a.set_title("(b) crowding, one cell")
    a.legend(fontsize=9)
    ins = a.inset_axes([0.62, 0.12, 0.34, 0.3])
    ins.plot(np.arange(1, len(phi) + 1), phi, ".", ms=3, color=vk.COLORS[2])
    ins.set_xlabel("particle", fontsize=8)
    ins.set_ylabel(r"$\phi$", fontsize=8)
    ins.tick_params(labelsize=7)
    a = ax[2]
    B = np.array(Brows, float)
    a.plot(B[:, 0], B[:, 1], "o", color=vk.COLORS[0], label="engine")
    a.plot(B[:, 0], B[:, 0] + 1, "-", color=vk.COLORS[1], label="max_secretions + 1")
    a.plot(B[:, 0], B[:, 0], ":", color="0.5", label="max_secretions")
    a.set_xlabel("max_secretions")
    a.set_ylabel("particles after 400 s")
    a.set_title("(c) the cap")
    a.legend(fontsize=9)
    fig.tight_layout()
    vk.save(fig, FIGS / "eps_particles.svg")


def fig_field(traces, profs):
    fig, ax = vk.plt.subplots(1, 2, figsize=(11, 4.4))
    a = ax[0]
    for i, (n, (t, M, pred)) in enumerate(traces.items()):
        a.plot(t, M, "-", color=vk.COLORS[i], lw=1, label=f"engine, {n} cell(s)")
        a.plot(t, pred, "--", color="k", lw=0.8)
    a.set_xlabel("time (s)")
    a.set_ylabel("total EPS (quantity)")
    a.set_title(r"(a) mass balance; dashed: $(ns/k)(1-(1-k\Delta t)^n)$")
    a.legend(fontsize=9)
    a = ax[1]
    for i, (k, (rr, ce, cl, cm, lam)) in enumerate(profs.items()):
        a.semilogy(rr, rr * ce, "o", ms=3, color=vk.COLORS[i], label=fr"engine, $\lambda$ = {lam:.1f} $\mu$m")
        a.semilogy(rr, rr * cl, "-", color=vk.COLORS[i], lw=1)
        a.semilogy(rr, rr * cm, ":", color="k", lw=0.8)
    a.set_xlabel(r"distance from the source ($\mu$m)")
    a.set_ylabel(r"r C(r)")
    a.set_title("(b) halo; line: lattice, dotted: continuum + images")
    a.legend(fontsize=9)
    fig.tight_layout()
    vk.save(fig, FIGS / "eps_field.svg")


def main():
    print(vk.banner(f"A06 EPS, mode {MODE}"))
    Arows, eng, mc = part_a()
    Brows = part_b()
    C = part_c()
    traces, Drows, _ = part_d()
    Frows, profs = part_f()
    fig_particles(Arows, eng, mc, Brows, C)
    fig_field(traces, profs)
    vk.write_csv(DATA / "checks.csv", ["part", "check", "detail", "verdict"], CHECKS)
    n_ok = sum(c[3] == vk.verdict(True) for c in CHECKS)
    print(f"\n{n_ok}/{len(CHECKS)} checks pass")
    print(f"OVERALL: {vk.verdict(n_ok == len(CHECKS))}")


if __name__ == "__main__":
    main()
