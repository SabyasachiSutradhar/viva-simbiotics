"""A01 - Translational diffusion of a single free sphere (`brownian` + drag).

GOAL
    Check that one isolated spherical cell performs Brownian motion with the
    diffusion coefficient the port's force laws and integrator predict, for
    three cell sizes (r = 1, 2, 3 um) and two drag laws (`friction`, `stokes`).
    This is the composite port of the original validation 01; its numbers are
    kept in data/summary_v1.csv for comparison.

SYSTEM (composite.yaml, then swept here)
    One sphere at the centre of a 1000 um box with open walls (RMS displacement
    over a run is ~30 um, so no wall is ever felt). Forces: brownian B = 1 and
    either friction c = 2 or stokes eta = 0.05 (c = 6 pi eta r). TIME_STEP
    0.05 s, 4000 s per run, centre recorded every 2 s. r in {1, 2, 3} um,
    seeds 1..10, both drag laws: 60 trajectories.

PREDICTION (derived from the implementation; see WRITEUP.md)
    The integrator x' = x + dt v + dt^2 F/m, v' = (x' - x)/dt makes the velocity
    an AR(1) process, v' = (1 - c dt/m) v + (dt/m) F_B. The brownian force has
    independent components uniform on [-B/sqrt(dt), B/sqrt(dt)] (variance
    B^2/(3 dt)), and summing the velocity autocovariance gives exactly
        D = B^2 / (6 c^2)
    independent of dt, mass and radius under `friction`; under `stokes`
    D = B^2 / (6 (6 pi eta r)^2), i.e. D ~ r^-2 (not Stokes-Einstein's r^-1:
    the random force has a fixed amplitude, not sqrt(2 kT c)).
    Below tau = m/c (m = 4/3 pi r^3) the walk is ballistic; the long-time MSD
    is 6D(t - tau), a line with intercept -6 D tau.

MEASUREMENT
    A. Time-averaged MSD of each trajectory over every time origin, at lags
       from 5 tau (or the second half of the lag range if 5 tau is too long)
       to 20 % of the trace; straight-line fit with a free intercept,
       D = slope/6 per trajectory; mean and standard error over the 10 seeds.
       Per-axis D the same way (slope/2), reported only: a standard error
       from 10 seeds rests on 9 degrees of freedom, and the same seeds are
       reused at every radius, so the per-axis numbers are not independent.
    B. Isotropy and precision: 2000 non-interacting cells (r = 1 um,
       friction) in one run, 800 s; per-cell, per-axis D from lags 12-80 s
       (>> tau = 2.1 s), mean and standard error over the 2000 cells.

PASS
    A: |D - D_pred| < 3 s.e. for every (drag law, radius).
    B: |D_axis - D_pred| < 3 s.e. for x, y and z, and for the 3D D.

Run:  PYTHONPATH=$PWD python Validation/A_core/A01_diffusion/code/run_diffusion.py
"""
from __future__ import annotations

import pathlib
import sys

import numpy as np

HERE = pathlib.Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[2] / "common"))
import valkit as vk  # noqa: E402

DATA = HERE.parent / "data"
FIGS = HERE.parent / "figures"

B = 1.0
C_FRICTION = 2.0
ETA = 0.05
RADII = (1.0, 2.0, 3.0)
SEEDS = range(1, 11)
T_END = 4000.0
EVERY = 2.0
FIT_FROM_TAU = 5.0
FIT_MAX_FRAC = 0.2


def drag_c(radius, drag):
    return C_FRICTION if drag == "friction" else 6 * np.pi * ETA * radius


def trajectory(radius, seed, drag):
    """Centre positions on a uniform 2 s grid (NaN where a sample was skipped)."""
    doc = vk.load_composite_doc(HERE / "composite.yaml")
    spec = vk.sim_config(doc)["spec"]
    spec["species"][0]["diameter"] = 2 * radius
    spec["seed"] = seed
    if drag == "stokes":
        spec["forces"][1] = {"type": "stokes", "viscosity": ETA}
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
    tau = vk.sphere_mass(radius) / c
    keep = lag_t > FIT_FROM_TAU * tau
    if keep.sum() < 5:
        keep = lag_t > lag_t[len(lag_t) // 2]
    fits = np.array([np.polyfit(lag_t[keep], m[keep], 1) for m in msd])
    d_seed = fits[:, 0] / 6
    d_axis_seed = np.array([[np.polyfit(lag_t[keep], a[keep, k], 1)[0] / 2
                             for k in range(3)] for a in axes])   # (seeds, 3)
    sem = lambda x: x.std(axis=0, ddof=1) / np.sqrt(len(x))        # noqa: E731
    return dict(lag_t=lag_t, msd=msd.mean(0), msd_sem=sem(msd), keep=keep, tau=tau,
                c=c, D=d_seed.mean(), D_sem=sem(d_seed), D_pred=B**2 / (6 * c**2),
                icpt=fits[:, 1].mean(), icpt_sem=sem(fits[:, 1]),
                D_axis=d_axis_seed.mean(0), D_axis_sem=sem(d_axis_seed))


N_ISO = 2000
T_ISO = 800.0
ISO_LAGS = np.arange(6, 41, 2)      # x EVERY = 12-80 s


def isotropy():
    """Part B: many independent cells in one run -> precise per-axis D."""
    doc = vk.load_composite_doc(HERE / "composite.yaml")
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


def main():
    DATA.mkdir(exist_ok=True)
    FIGS.mkdir(exist_ok=True)
    print(vk.banner("A01 translational diffusion"))
    results, traces_all, rows, all_ok = {}, {}, [], True
    for drag in ("friction", "stokes"):
        for r in RADII:
            traces = np.array([trajectory(r, s, drag) for s in SEEDS])
            traces_all[drag, r] = traces
            for s, p in zip(SEEDS, traces):
                if drag == "friction" or s == 1:
                    vk.write_csv(DATA / f"traj_{drag}_r{r:g}_seed{s}.csv",
                                 ["time_s", "x_um", "y_um", "z_um"],
                                 [(f"{k*EVERY:g}", *(f"{v:.6f}" for v in q))
                                  for k, q in enumerate(p)])
            R = analyse(traces, r, drag)
            results[drag, r] = R
            z = (R["D"] - R["D_pred"]) / R["D_sem"]
            za = (R["D_axis"] - R["D_pred"]) / R["D_axis_sem"]
            ok = abs(z) < 3
            all_ok &= ok
            rows.append((drag, r, R["c"], R["tau"], R["D_pred"], R["D"], R["D_sem"], z,
                         *R["D_axis"], *za, R["icpt"], R["icpt_sem"],
                         -6 * R["D_pred"] * R["tau"], vk.verdict(ok)))
            print(f"{drag:8s} r={r:g}  tau {R['tau']:6.2f} s  D_pred {R['D_pred']:.5f}  "
                  f"D {R['D']:.5f} +- {R['D_sem']:.5f} ({z:+.2f} s.e.)  axes z "
                  f"{np.array2string(za, precision=2)}  intercept {R['icpt']:+.2f} "
                  f"+- {R['icpt_sem']:.2f} (pred {-6*R['D_pred']*R['tau']:+.2f})  {vk.verdict(ok)}")
    vk.write_csv(DATA / "summary.csv",
                 ["drag_law", "radius_um", "drag_c", "tau_s", "D_predicted", "D_measured",
                  "D_sem", "z", "Dx", "Dy", "Dz", "z_x", "z_y", "z_z",
                  "fit_intercept", "intercept_sem", "intercept_predicted", "verdict"], rows)
    vk.write_csv(DATA / "msd.csv", ["drag_law", "radius_um", "lag_s", "mean_msd", "sem",
                                    "msd_OU_predicted"],
                 [(d, r, t, m, s, 6 * R["D_pred"] * (t - R["tau"] * (1 - np.exp(-t / R["tau"]))))
                  for (d, r), R in results.items()
                  for t, m, s in zip(R["lag_t"], R["msd"], R["msd_sem"])])
    iso = isotropy()
    zi = (iso["D_axis"] - B**2 / (6 * C_FRICTION**2)) / iso["D_axis_sem"]
    z3 = (iso["D"] - B**2 / (6 * C_FRICTION**2)) / iso["D_sem"]
    ok_b = bool(np.all(np.abs(zi) < 3) and abs(z3) < 3)
    all_ok &= ok_b
    print(f"\nB  {N_ISO} cells: D {iso['D']:.5f} +- {iso['D_sem']:.5f} ({z3:+.2f} s.e.)  "
          f"Dx,Dy,Dz {np.array2string(iso['D_axis'], precision=5)} z "
          f"{np.array2string(zi, precision=2)}  {vk.verdict(ok_b)}")
    vk.write_csv(DATA / "isotropy_2000_cells.csv",
                 ["quantity", "D_predicted", "D_measured", "sem", "z", "verdict"],
                 [(q, B**2 / (6 * C_FRICTION**2), d, e, zz, vk.verdict(abs(zz) < 3))
                  for q, d, e, zz in zip(["D_x", "D_y", "D_z", "D_3d"],
                                         [*iso["D_axis"], iso["D"]],
                                         [*iso["D_axis_sem"], iso["D_sem"]], [*zi, z3])])
    figures(results, traces_all, iso)
    print(f"\nOVERALL: {vk.verdict(all_ok)}")
    return 0 if all_ok else 1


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
