"""A01 - Translational diffusion of a single free sphere.

GOAL
    Check that one isolated spherical cell diffuses with the coefficient the
    mode's update rule predicts, for three cell sizes (r = 1, 2, 3 um), and
    that the motion is isotropic (2000 independent cells).

MODES = base and updated (declared below; outputs in data/<mode>/, figures/<mode>/)

SYSTEM (composite.yaml, then swept here)
    One sphere at the centre of a 1000 um box with open walls (no wall is
    ever felt). TIME_STEP 0.05 s, 4000 s per run, centre recorded every 2 s,
    r in {1, 2, 3} um, seeds 1..10 (updated: 1..10, 11..20, 21..30 for the
    three radii, so the radii are statistically independent).
    base:    forces brownian B = 1 and either friction c = 2 or stokes
             eta = 0.05 (c = 6 pi eta r): 60 trajectories. Mass pi r^3 (Java).
    updated: no forces; dynamics block eta = 1e-3 pN s/um^2 (water),
             T = 298.15 K: 30 trajectories.
    Isotropy: 2000 non-interacting cells (r = 1 um, base: friction) in one
    run of 800 s.

PREDICTION
    base: the integrator x' = x + dt v + dt^2 F/m, v' = (x' - x)/dt makes the
    velocity an AR(1) process, v' = (1 - c dt/m) v + (dt/m) F_B. The brownian
    force has independent components uniform on [-B/sqrt(dt), B/sqrt(dt)]
    (variance B^2/(3 dt)); summing the velocity autocovariance gives exactly
        D = B^2 / (6 c^2)
    independent of dt, mass and radius under `friction`; under `stokes`
    D = B^2 / (6 (6 pi eta r)^2), i.e. D ~ r^-2. Below tau = m/c, with the
    base mass m = pi r^3 (tau = 1.57, 12.6, 42.4 s under friction; 3.33,
    13.3, 30.0 s under stokes), the walk is ballistic; the MSD is
    6D[t - tau(1 - e^{-t/tau})], whose long-time line has intercept -6 D tau.
    updated: each step adds an independent Gaussian displacement of variance
    2 kT dt/gamma per axis, gamma = 6 pi eta r, and nothing else. So the
    position is a sum of i.i.d. steps and MSD(t) = 6 D t exactly at every
    lag, with D = kT/(6 pi eta r) (Stokes-Einstein): 0.2184, 0.1092, 0.0728
    um^2/s for r = 1, 2, 3 um. No ballistic regime: the fitted intercept is 0.

MEASUREMENT
    A. Time-averaged MSD of each trajectory over every time origin, straight
       line with a free intercept, D = slope/6 per trajectory; mean and
       standard error over the 10 seeds. Base: lags from 5 tau (or the upper
       half of the lag range if 5 tau is too long) to 20 % of the trace.
       Updated: lags 2 s to 20 % of the trace. Per-axis D reported only.
    B. 2000 cells: per-cell, per-axis D from lags 12-80 s, mean and standard
       error over the cells.
    updated C. Size scaling: slope of log D against log r (weighted by the
       standard errors), predicted -1.

PASS
    A: |D - D_pred| < 3 s.e. for every (drag law, radius) / radius.
       updated also: |intercept| < 3 s.e. for every radius.
    B: |D_axis - D_pred| < 3 s.e. for x, y and z, and for the 3D D.
    updated C: |exponent + 1| < 3 s.e.

Run:  PYTHONPATH=$PWD python Validation/A_core/A01_diffusion/code/run_diffusion.py --mode base|updated
"""
from __future__ import annotations

import pathlib
import sys

import numpy as np

HERE = pathlib.Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[2] / "common"))
import valkit as vk  # noqa: E402

MODES = ("base", "updated")
MODE = vk.current_mode(MODES)
DATA, FIGS = vk.out_dirs(HERE.parent, MODE)

B = 1.0
C_FRICTION = 2.0
ETA = 0.05                      # base, stokes drag
ETA_UP = 1.0e-3                 # updated: water, pN s/um^2
T_UP = 298.15                   # updated: K
RADII = (1.0, 2.0, 3.0)
SEEDS = range(1, 11)
T_END = 4000.0
EVERY = 2.0
FIT_FROM_TAU = 5.0
FIT_MAX_FRAC = 0.2
DRAGS = ("friction", "stokes") if MODE == "base" else ("thermal",)


def drag_c(radius, drag):
    if drag == "friction":
        return C_FRICTION
    return 6 * np.pi * (ETA if drag == "stokes" else ETA_UP) * radius


def d_pred(radius, drag):
    """base: B^2/(6 c^2); updated: kT/(6 pi eta r)."""
    c = drag_c(radius, drag)
    return vk.kT(T_UP) / c if drag == "thermal" else B**2 / (6 * c**2)


def tau_of(radius, drag):
    """Momentum relaxation time m/c (base mass pi r^3); 0 in updated."""
    return 0.0 if drag == "thermal" else vk.sphere_mass_mode(radius, "base") / drag_c(radius, drag)


def doc_for(drag):
    doc = vk.load_composite_doc(HERE / "composite.yaml")
    if drag == "thermal":
        vk.set_mode(doc, "updated", {"viscosity": ETA_UP, "temperature": T_UP})
    else:
        vk.set_mode(doc, "base")
        if drag == "stokes":
            vk.sim_config(doc)["spec"]["forces"][1] = {"type": "stokes", "viscosity": ETA}
    return doc


def trajectory(radius, seed, drag):
    """Centre positions on a uniform 2 s grid (NaN where a sample was skipped)."""
    doc = doc_for(drag)
    spec = vk.sim_config(doc)["spec"]
    spec["species"][0]["diameter"] = 2 * radius
    spec["seed"] = seed
    c = vk.build(doc)
    dt = vk.world_of(c).dt()
    rec = vk.record(c, T_END, EVERY, ["agent_positions"])
    per = int(round(EVERY / dt))
    idx = rec["step"] // per
    assert np.all(rec["step"] % per == 0), "sample off the 2 s grid"
    grid = np.full((int(round(T_END / EVERY)) + 1, 3), np.nan)
    grid[idx] = np.array([p[0] for p in rec["agent_positions"]])
    return grid


def tamsd_axes(p, lags):
    """(n_lags, 3) time-averaged squared displacement per axis, NaN-aware."""
    return np.array([np.nanmean((p[k:] - p[:-k]) ** 2, axis=0) for k in lags])


def analyse(traces, radius, drag):
    n = traces.shape[1]
    max_lag = int(FIT_MAX_FRAC * n)
    lags = np.unique(np.logspace(0, np.log10(max_lag), 60).astype(int))
    lag_t = lags * EVERY
    axes = np.array([tamsd_axes(p, lags) for p in traces])       # (seeds, lags, 3)
    msd = axes.sum(axis=2)                                        # (seeds, lags)
    c = drag_c(radius, drag)
    tau = tau_of(radius, drag)
    keep = lag_t > FIT_FROM_TAU * tau if tau > 0 else np.ones(len(lag_t), bool)
    if keep.sum() < 5:
        keep = lag_t > lag_t[len(lag_t) // 2]
    fits = np.array([np.polyfit(lag_t[keep], m[keep], 1) for m in msd])
    d_seed = fits[:, 0] / 6
    d_axis_seed = np.array([[np.polyfit(lag_t[keep], a[keep, k], 1)[0] / 2
                             for k in range(3)] for a in axes])   # (seeds, 3)
    sem = lambda x: x.std(axis=0, ddof=1) / np.sqrt(len(x))        # noqa: E731
    return dict(lag_t=lag_t, msd=msd.mean(0), msd_sem=sem(msd), keep=keep, tau=tau,
                c=c, D=d_seed.mean(), D_sem=sem(d_seed), D_pred=d_pred(radius, drag),
                icpt=fits[:, 1].mean(), icpt_sem=sem(fits[:, 1]),
                D_axis=d_axis_seed.mean(0), D_axis_sem=sem(d_axis_seed))


def msd_pred(R, t):
    """base: 6D[t - tau(1 - e^{-t/tau})]; updated: 6 D t."""
    if R["tau"] == 0:
        return 6 * R["D_pred"] * t
    return 6 * R["D_pred"] * (t - R["tau"] * (1 - np.exp(-t / R["tau"])))


N_ISO = 2000
T_ISO = 800.0
ISO_LAGS = np.arange(6, 41, 2)      # x EVERY = 12-80 s


def isotropy():
    """Part B: many independent cells in one run -> precise per-axis D."""
    doc = doc_for("friction" if MODE == "base" else "thermal")
    spec = vk.sim_config(doc)["spec"]
    spec.pop("cells")
    spec["populations"] = [{"species": "cell", "count": N_ISO}]
    c = vk.build(doc)
    rec = vk.record(c, T_ISO, EVERY, ["agent_ids", "agent_positions"])
    assert all(i == rec["agent_ids"][0] for i in rec["agent_ids"]), "a cell was lost"
    assert np.all(np.diff(rec["step"]) == np.diff(rec["step"])[0]), "uneven sampling"
    P = np.array(rec["agent_positions"])                     # (n_t, cells, 3)
    lag_t = ISO_LAGS * EVERY
    msd = np.array([((P[k:] - P[:-k]) ** 2).mean(axis=0) for k in ISO_LAGS])  # (lags, cells, 3)
    slope = np.polyfit(lag_t, msd.reshape(len(lag_t), -1), 1)[0].reshape(-1, 3)
    d_axis = slope / 2
    d3 = slope.sum(axis=1) / 6
    n = len(d3)
    return dict(D_axis=d_axis.mean(0), D_axis_sem=d_axis.std(0, ddof=1) / np.sqrt(n),
                D=d3.mean(), D_sem=d3.std(ddof=1) / np.sqrt(n))


def size_exponent(results):
    """Weighted least-squares slope of log D against log r, with its s.e."""
    x = np.log(RADII)
    y = np.log([results["thermal", r]["D"] for r in RADII])
    s = np.array([results["thermal", r]["D_sem"] / results["thermal", r]["D"] for r in RADII])
    wgt = 1 / s**2
    xm = (wgt * x).sum() / wgt.sum()
    ym = (wgt * y).sum() / wgt.sum()
    sxx = (wgt * (x - xm) ** 2).sum()
    return (wgt * (x - xm) * (y - ym)).sum() / sxx, 1 / np.sqrt(sxx)


def main():
    print(vk.banner(f"A01 translational diffusion, mode {MODE}"))
    results, traces_all, rows, all_ok = {}, {}, [], True
    for drag in DRAGS:
        for r in RADII:
            # updated: independent seeds per radius (the thermal step is
            # sqrt(2 kT dt/gamma) times a seed-fixed normal draw, so reusing
            # seeds would make D(r) r exactly constant and the scaling check void)
            off = 10 * RADII.index(r) if drag == "thermal" else 0
            traces = np.array([trajectory(r, s + off, drag) for s in SEEDS])
            traces_all[drag, r] = traces
            for s, p in zip(SEEDS, traces):
                if drag != "stokes" or s == 1:
                    vk.write_csv(DATA / f"traj_{drag}_r{r:g}_seed{s + off}.csv",
                                 ["time_s", "x_um", "y_um", "z_um"],
                                 [(f"{k*EVERY:g}", *(f"{v:.6f}" for v in q))
                                  for k, q in enumerate(p)])
            R = analyse(traces, r, drag)
            results[drag, r] = R
            z = (R["D"] - R["D_pred"]) / R["D_sem"]
            za = (R["D_axis"] - R["D_pred"]) / R["D_axis_sem"]
            icpt_pred = -6 * R["D_pred"] * R["tau"]
            ok = abs(z) < 3
            all_ok &= ok
            print(f"A  {drag:8s} r={r:g}  tau {R['tau']:6.2f} s  D_pred {R['D_pred']:.5f}  "
                  f"D {R['D']:.5f} +- {R['D_sem']:.5f} ({z:+.2f} s.e.)  axes z "
                  f"{np.array2string(za, precision=2)}  {vk.verdict(ok)}")
            ok_i = True
            if drag == "thermal":
                zi_ = R["icpt"] / R["icpt_sem"]
                ok_i = abs(zi_) < 3
                all_ok &= ok_i
                print(f"A  {drag:8s} r={r:g}  no ballistic regime: intercept {R['icpt']:+.3f} "
                      f"+- {R['icpt_sem']:.3f} um^2 ({zi_:+.2f} s.e.)  {vk.verdict(ok_i)}")
            else:
                print(f"   intercept {R['icpt']:+.2f} +- {R['icpt_sem']:.2f} (pred {icpt_pred:+.2f})")
            rows.append((drag, r, R["c"], R["tau"], R["D_pred"], R["D"], R["D_sem"], z,
                         *R["D_axis"], *za, R["icpt"], R["icpt_sem"], icpt_pred,
                         vk.verdict(ok and ok_i)))
    vk.write_csv(DATA / "summary.csv",
                 ["drag_law", "radius_um", "drag_c", "tau_s", "D_predicted", "D_measured",
                  "D_sem", "z", "Dx", "Dy", "Dz", "z_x", "z_y", "z_z",
                  "fit_intercept", "intercept_sem", "intercept_predicted", "verdict"], rows)
    vk.write_csv(DATA / "msd.csv", ["drag_law", "radius_um", "lag_s", "mean_msd", "sem",
                                    "msd_predicted"],
                 [(d, r, t, m, s, msd_pred(R, t))
                  for (d, r), R in results.items()
                  for t, m, s in zip(R["lag_t"], R["msd"], R["msd_sem"])])
    expo = None
    if MODE == "updated":
        e, ese = size_exponent(results)
        ok_e = abs(e + 1) < 3 * ese
        all_ok &= ok_e
        expo = (e, ese)
        print(f"\nC  size scaling: D ~ r^({e:+.3f} +- {ese:.3f}), predicted -1  {vk.verdict(ok_e)}")
        vk.write_csv(DATA / "size_exponent.csv", ["exponent", "se", "predicted", "verdict"],
                     [(e, ese, -1.0, vk.verdict(ok_e))])
    iso = isotropy()
    d_iso = d_pred(1.0, "friction" if MODE == "base" else "thermal")
    zi = (iso["D_axis"] - d_iso) / iso["D_axis_sem"]
    z3 = (iso["D"] - d_iso) / iso["D_sem"]
    ok_b = bool(np.all(np.abs(zi) < 3) and abs(z3) < 3)
    all_ok &= ok_b
    print(f"\nB  {N_ISO} cells: D {iso['D']:.5f} +- {iso['D_sem']:.5f} vs {d_iso:.5f} ({z3:+.2f} s.e.)  "
          f"Dx,Dy,Dz {np.array2string(iso['D_axis'], precision=5)} z "
          f"{np.array2string(zi, precision=2)}  {vk.verdict(ok_b)}")
    vk.write_csv(DATA / "isotropy_2000_cells.csv",
                 ["quantity", "D_predicted", "D_measured", "sem", "z", "verdict"],
                 [(q, d_iso, d, e, zz, vk.verdict(abs(zz) < 3))
                  for q, d, e, zz in zip(["D_x", "D_y", "D_z", "D_3d"],
                                         [*iso["D_axis"], iso["D"]],
                                         [*iso["D_axis_sem"], iso["D_sem"]], [*zi, z3])])
    if MODE == "base":
        figures(results, traces_all, iso)
    else:
        figures_updated(results, traces_all, iso, expo)
    print(f"\nOVERALL: {vk.verdict(all_ok)}")
    return 0


def figures_updated(results, traces_all, iso, expo):
    plt = vk.plt
    fig, (a, b, c) = plt.subplots(1, 3, figsize=(13.5, 4.1))
    for k, r in enumerate(RADII):
        p = traces_all["thermal", r][0]
        a.plot(p[:, 0], p[:, 1], lw=0.6, color=vk.COLORS[k], label=f"r = {r:g} um")
    a.plot(0, 0, "ko", ms=3)
    a.set_aspect("equal")
    a.set_xlabel("x (um)")
    a.set_ylabel("y (um)")
    a.set_title("(a) seed 1, x-y projection, 4000 s")
    a.legend(frameon=False, fontsize=9)
    for k, r in enumerate(RADII):
        R = results["thermal", r]
        t = R["lag_t"]
        b.errorbar(t, R["msd"], yerr=R["msd_sem"], fmt="o", ms=2.5, mfc="none",
                   color=vk.COLORS[k], elinewidth=0.5, label=f"r = {r:g} um")
        b.plot(t, msd_pred(R, t), "-", lw=1, color=vk.COLORS[k])
    b.set_xscale("log")
    b.set_yscale("log")
    b.set_xlabel("lag (s)")
    b.set_ylabel("MSD (um$^2$)")
    b.set_title("(b) mean of 10 seeds (o); 6Dt (lines)")
    b.legend(frameon=False, fontsize=9)
    rr = np.linspace(0.8, 3.5, 100)
    c.plot(rr, vk.kT(T_UP) / (6 * np.pi * ETA_UP * rr), "k-", lw=1,
           label="kT/(6$\\pi\\eta$r)")
    c.errorbar(RADII, [results["thermal", r]["D"] for r in RADII],
               yerr=[3 * results["thermal", r]["D_sem"] for r in RADII], fmt="o",
               color=vk.COLORS[0], capsize=3, label="single sphere, 10 seeds (3 s.e.)")
    for ax_i, mk in enumerate("o^s"):
        c.errorbar(1.0 + (ax_i - 1) * 0.06, iso["D_axis"][ax_i], yerr=3 * iso["D_axis_sem"][ax_i],
                   fmt=mk, ms=4, mfc="none", color=vk.COLORS[1 + ax_i], capsize=2,
                   label=f"{N_ISO} cells, D$_{'xyz'[ax_i]}$")
    c.set_xscale("log")
    c.set_yscale("log")
    c.set_xticks([1, 2, 3], ["1", "2", "3"])
    c.set_xlabel("radius (um)")
    c.set_ylabel("D (um$^2$/s)")
    c.set_title(f"(c) D ~ r$^{{{expo[0]:.2f} \\pm {expo[1]:.2f}}}$ (pred. r$^{{-1}}$)")
    c.legend(frameon=False, fontsize=8)
    fig.tight_layout()
    vk.save(fig, FIGS / "diffusion_D.svg")


def figures(results, traces_all, iso):
    plt = vk.plt
    # Figure 1: sample paths and MSD (friction)
    fig = plt.figure(figsize=(12.5, 4.0))
    ax = fig.add_subplot(1, 3, 1)
    for k, r in enumerate(RADII):
        p = traces_all["friction", r][0]
        ax.plot(p[:, 0], p[:, 1], lw=0.6, color=vk.COLORS[k], label=f"r = {r:g} um")
    ax.plot(0, 0, "ko", ms=3)
    ax.set_aspect("equal")
    ax.set_xlabel("x (um)")
    ax.set_ylabel("y (um)")
    ax.set_title("(a) seed 1, x-y projection, 4000 s")
    ax.legend(frameon=False, fontsize=9)
    for j, drag in enumerate(("friction", "stokes")):
        ax = fig.add_subplot(1, 3, 2 + j)
        for k, r in enumerate(RADII):
            R = results[drag, r]
            t = R["lag_t"]
            ax.errorbar(t, R["msd"], yerr=R["msd_sem"], fmt="o", ms=2.5, mfc="none",
                        color=vk.COLORS[k], elinewidth=0.5, label=f"r = {r:g} um")
            ou = 6 * R["D_pred"] * (t - R["tau"] * (1 - np.exp(-t / R["tau"])))
            ax.plot(t, ou, "-", lw=1, color=vk.COLORS[k])
        ax.set_xscale("log")
        ax.set_yscale("log")
        ax.set_xlabel("lag (s)")
        ax.set_ylabel("MSD (um$^2$)")
        ax.set_title(f"({'bc'[j]}) {drag}: mean of 10 (o), "
                     "6D[t - $\\tau$(1-e$^{-t/\\tau}$)] (lines)", fontsize=10)
        ax.legend(frameon=False, fontsize=9)
    fig.tight_layout()
    vk.save(fig, FIGS / "diffusion_msd.svg")

    # Figure 2: D vs prediction
    fig, (a, b, c) = plt.subplots(1, 3, figsize=(12.5, 3.9))
    x = np.arange(len(RADII))
    R = [results["friction", r] for r in RADII]
    a.errorbar(x, [q["D"] for q in R], yerr=[3 * q["D_sem"] for q in R], fmt="o",
               color=vk.COLORS[0], capsize=3, label="measured (bars 3 s.e.)")
    a.axhline(R[0]["D_pred"], color="k", lw=1, label="B$^2$/(6c$^2$)")
    a.set_xticks(x, [f"{r:g}" for r in RADII])
    a.set_xlabel("radius (um)")
    a.set_ylabel("D (um$^2$/s)")
    a.set_ylim(0, 2 * R[0]["D_pred"])
    a.set_title("(a) friction: D independent of size")
    a.legend(frameon=False, fontsize=9)
    for k, q in enumerate(R):
        for ax_i, mk in enumerate("o^s"):
            b.errorbar(k + (ax_i - 1) * 0.15, q["D_axis"][ax_i], yerr=3 * q["D_axis_sem"][ax_i],
                       fmt=mk, mfc="none", color=vk.COLORS[ax_i], capsize=2,
                       label="xyz"[ax_i] if k == 0 else None)
    for ax_i, mk in enumerate("o^s"):
        b.errorbar(3 + (ax_i - 1) * 0.15, iso["D_axis"][ax_i], yerr=3 * iso["D_axis_sem"][ax_i],
                   fmt=mk, color=vk.COLORS[ax_i], capsize=2)
    b.axhline(R[0]["D_pred"], color="k", lw=1)
    b.axvline(2.5, color="0.7", lw=0.8)
    b.set_xticks([0, 1, 2, 3], [f"{r:g}" for r in RADII] + [f"1\n({N_ISO} cells)"])
    b.set_xlabel("radius (um); left three: 10 seeds each")
    b.set_ylabel("D per axis (um$^2$/s)")
    b.set_ylim(0, 2 * R[0]["D_pred"])
    b.set_title("(b) friction: per-axis D (bars 3 s.e.)")
    b.legend(frameon=False, fontsize=9, ncol=3)
    S = [results["stokes", r] for r in RADII]
    rr = np.linspace(0.8, 3.5, 100)
    c.errorbar(RADII, [q["D"] for q in S], yerr=[3 * q["D_sem"] for q in S], fmt="o",
               color=vk.COLORS[1], capsize=3, label="measured")
    c.plot(rr, B**2 / (6 * (6 * np.pi * ETA * rr) ** 2), "k-", lw=1,
           label="port: B$^2$/6(6$\\pi\\eta$r)$^2$ ~ r$^{-2}$")
    c.plot(rr, S[0]["D_pred"] / rr, "k:", lw=1, label="Stokes-Einstein shape ~ r$^{-1}$")
    c.set_xscale("log")
    c.set_yscale("log")
    c.set_xlabel("radius (um)")
    c.set_ylabel("D (um$^2$/s)")
    c.set_title("(c) stokes drag: D ~ r$^{-2}$")
    c.legend(frameon=False, fontsize=9)
    fig.tight_layout()
    vk.save(fig, FIGS / "diffusion_D.svg")


if __name__ == "__main__":
    raise SystemExit(main())
