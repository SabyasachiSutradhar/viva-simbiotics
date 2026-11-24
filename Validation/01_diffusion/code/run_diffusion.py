"""VALIDATION 1 - TRANSLATIONAL DIFFUSION (BROWNIAN MOTION)
===========================================================================

GOAL
----
Verify that a free cell in the Rust port performs Brownian motion with the
diffusion coefficient that the port's own force laws and integrator predict,
and establish how that coefficient depends on cell size.

WHAT IS BEING ISOLATED
----------------------
One spherical cell in a box large enough that it never approaches a wall.
Only two forces act: the translational diffusion force (`brownian`) and
viscous drag (`friction` or `stokes_law`). No collisions, no growth, no
chemistry, no boundaries in play.

THE PREDICTION (derived, not assumed)
-------------------------------------
The port integrates with semi-implicit Euler (world.rs):

    v[n+1] = v[n] + (dt/m) * F[n],  F[n] = F_brownian - c*v[n]
    x[n+1] = x[n] + dt * v[n+1]

so the velocity is an AR(1) process with coefficient a = 1 - c*dt/m. Writing
s2 for the per-axis variance of the random force and summing the velocity
autocovariance over all lags gives the exact discrete-time result

    D = dt * s2 / (2 c^2)                                              (1)

The port draws each force component independently and uniformly on
[-B/sqrt(dt), +B/sqrt(dt)] (forces.rs: `random_noise3(constant/dt.sqrt())`),
so s2 = B^2 / (3 dt) and

    D = B^2 / (6 c^2)                                                  (2)

independent of dt, of the cell's mass, and therefore of its RADIUS.

Two further consequences are tested here:

  * Below the momentum relaxation time tau = m/c the walk is ballistic
    (MSD ~ t^2) and only above it is it diffusive (MSD ~ t). Simbiotics gives
    a sphere mass m = (4/3) pi r^3, so tau grows as r^3: 2.1 s at r = 1 um but 57 s
    at r = 3 um. The full Ornstein-Uhlenbeck result is

        MSD(t) = 6 D [ t - tau (1 - exp(-t/tau)) ]                     (3)

    so at long times MSD -> 6D(t - tau): a straight line with a NEGATIVE
    intercept -6*D*tau, not a line through the origin. Fitting through the
    origin therefore under-estimates D by roughly tau/<t> over the fit window.
    A first pass at this validation did exactly that and produced a deficit
    that grew with radius (-2.4%, -4.8%, -10.4% at r = 1, 2, 3 um) purely as an
    artefact of the fitting. The fit below includes the intercept, and the
    intercept itself is checked against -6*D*tau as an independent test of (3).

  * With `stokes_law` the drag is c = 6*pi*eta*r, so (2) becomes
    D = B^2 / (6 (6 pi eta r)^2), i.e. D ~ 1/r^2. The physical Stokes-Einstein
    result is D ~ 1/r. The difference is that Simbiotics' random force has a
    fixed amplitude B instead of the amplitude sqrt(2 kT c) that the
    fluctuation-dissipation theorem requires. This is a property of the model,
    not a bug in the port, and the test documents it.

METHOD
------
  1. 10 independent trajectories (seeds 1..10) per condition, one cell each,
     positions recorded every SAMPLE_EVERY seconds to CSV.
  2. Time-averaged MSD (every available time origin) per trajectory, then
     averaged over the 10 trajectories. Time averaging is valid here because
     the process is stationary and ergodic, and it is far more precise than
     using t = 0 alone.
  3. D from a straight-line fit through the origin over lags well beyond tau.
  4. Compare with equation (2); repeat for r = 1, 2, 3 um; repeat with Stokes
     drag; and test isotropy (D_x = D_y = D_z).

OUTPUTS
-------
  data/trajectories_<drag>_r<radius>_seed<n>.csv   raw positions
  data/msd_<drag>.csv                              averaged MSD curves
  data/summary.csv                                 measured vs predicted D
  figures/fig1_trajectories.svg                    sample paths
  figures/fig2_msd_fits.svg                        MSD + fits, both regimes
  figures/fig3_D_comparison.svg                    measured vs predicted
  figures/fig4_stokes_scaling.svg                  D(r) for Stokes drag

Run:  python Validation/01_diffusion/code/run_diffusion.py
"""
from __future__ import annotations

import pathlib
import sys
import time

import numpy as np

HERE = pathlib.Path(__file__).resolve().parent
ROOT = HERE.parents[2]                      # .../viva-simbiotics
sys.path.insert(0, str(ROOT))
sys.path.insert(0, str(ROOT / "Validation" / "common"))

import valkit as vk                                            # noqa: E402
from viva_simbiotics.schema import load_world                  # noqa: E402

DATA = HERE.parent / "data"
FIGS = HERE.parent / "figures"

# ---- model parameters --------------------------------------------------------
BOX = 1000.0          # um cube. RMS displacement over the whole run is ~30 um,
                      # so the cell never comes near a wall: no boundary effect.
B = 1.0               # brownian force constant      (force units)
C_FRICTION = 2.0      # friction constant            (force / velocity)
ETA = 0.05            # viscosity for the stokes_law variant
DT = 0.05             # s, physics timestep
RADII = (1.0, 2.0, 3.0)   # um
N_SEEDS = 10
T_END = 4000.0        # s
SAMPLE_EVERY = 2.0    # s
FIT_FROM_TAU = 5.0    # start the diffusive fit at 5*tau
FIT_MAX_FRAC = 0.2    # use lags up to 20% of the trace (longer lags are noisy)


def build(radius, seed, drag="friction"):
    """The smallest world that isolates diffusion: one cell, two forces."""
    if drag == "friction":
        drag_force = {"type": "friction", "constant": C_FRICTION}
    elif drag == "stokes":
        drag_force = {"type": "stokes_law", "viscosity": ETA}
    else:
        raise ValueError(drag)
    return {
        "domain": {"size": [BOX, BOX, BOX]},
        # solid walls exist but are never reached; see BOX above
        "boundaries": {"x": "solid", "y": "solid", "z": "solid"},
        "constants": {"TIME_STEP": DT},
        "forces": [{"type": "brownian", "constant": B}, drag_force],
        "species": [{"name": "cell",
                     "morphology": {"type": "sphere", "diameter": 2 * radius},
                     "behaviours": []}],
        "populations": [],
        "seed": seed,
    }


def drag_coefficient(radius, drag):
    return C_FRICTION if drag == "friction" else 6 * np.pi * ETA * radius


# ---- step 2: generate data ---------------------------------------------------
def trajectory(radius, seed, drag):
    """One cell, recorded every SAMPLE_EVERY seconds. -> (times, positions)."""
    w = load_world(build(radius, seed, drag))
    w.spawn_at("cell", (0.0, 0.0, 0.0))
    n = int(round(T_END / SAMPLE_EVERY))
    ts = np.empty(n + 1)
    ps = np.empty((n + 1, 3))
    ts[0], ps[0] = w.time(), w.positions()[0]
    for k in range(1, n + 1):
        w.run_until(w.time() + SAMPLE_EVERY)
        ts[k], ps[k] = w.time(), w.positions()[0]
    return ts, ps


def collect(drag):
    """All radii x all seeds; writes one CSV per trajectory."""
    out = {}
    for r in RADII:
        traces = []
        for seed in range(1, N_SEEDS + 1):
            t0 = time.time()
            ts, ps = trajectory(r, seed, drag)
            traces.append(ps)
            vk.write_csv(DATA / f"trajectories_{drag}_r{r:g}_seed{seed}.csv",
                         ["time_s", "x_um", "y_um", "z_um"],
                         [[f"{t:.3f}", f"{p[0]:.6f}", f"{p[1]:.6f}", f"{p[2]:.6f}"]
                          for t, p in zip(ts, ps)])
            print(f"    {drag}  r={r} um  seed={seed:2d}  "
                  f"|r|_final={np.linalg.norm(ps[-1]):6.2f} um  ({time.time()-t0:.1f}s)",
                  flush=True)
        out[r] = (ts, np.array(traces))
    return out


# ---- step 3: analyse ---------------------------------------------------------
def analyse(times, traces, radius, drag):
    """Time-averaged MSD over every origin, averaged over the trajectories."""
    dt_sample = times[1] - times[0]
    n = len(times)
    max_lag = int(FIT_MAX_FRAC * n)
    lags = np.unique(np.logspace(0, np.log10(max_lag), 60).astype(int))
    lag_t = lags * dt_sample

    per_traj = np.array([vk.tamsd(p, lags) for p in traces])      # (seeds, lags)
    msd_mean, msd_sd = per_traj.mean(0), per_traj.std(0, ddof=1)

    c = drag_coefficient(radius, drag)
    tau = vk.momentum_relaxation_time(vk.sphere_mass(radius), c)
    keep = lag_t > FIT_FROM_TAU * tau
    if keep.sum() < 5:                      # tau too long for this trace
        keep = lag_t > lag_t[len(lag_t) // 2]

    # free intercept: MSD = 6D(t - tau) at long times, see eq (3) in the header
    fits = [np.polyfit(lag_t[keep], m[keep], 1) for m in per_traj]
    D_each = np.array([f[0] / 6.0 for f in fits])
    icpt = np.array([f[1] for f in fits])

    axis_msd = np.mean([vk.tamsd_per_axis(p, lags) for p in traces], axis=0)
    D_axis = [np.polyfit(lag_t[keep], axis_msd[keep, i], 1)[0] / 2.0 for i in range(3)]

    return dict(lags=lag_t, msd=msd_mean, msd_sd=msd_sd, keep=keep, tau=tau,
                D_mean=D_each.mean(), D_sd=D_each.std(ddof=1), D_each=D_each,
                icpt_mean=icpt.mean(), icpt_pred=-6 * vk.predicted_D(B, c) * tau,
                D_axis=D_axis, D_pred=vk.predicted_D(B, c), drag_c=c)


# ---- step 4: figures ---------------------------------------------------------
def figure_trajectories(res_friction, traces_by_r):
    fig = plt.figure(figsize=(11.5, 4.2))
    for i, r in enumerate(RADII):
        ax = fig.add_subplot(1, 3, i + 1, projection="3d")
        for k, p in enumerate(traces_by_r[r][1][:4]):
            ax.plot(p[:, 0], p[:, 1], p[:, 2], lw=0.7, color=vk.COLORS[k], alpha=0.85)
        ax.scatter([0], [0], [0], color="k", s=14, depthshade=False)
        ax.set_title(f"r = {r:g} " + r"$\mu$m")
        ax.set_xlabel("x"); ax.set_ylabel("y"); ax.set_zlabel("z")
        ax.tick_params(labelsize=6)
    fig.suptitle("Figure 1  Free diffusion: 4 of the 10 trajectories per cell size "
                 f"({T_END:g} s, start at origin)", y=1.02)
    return vk.save(fig, FIGS / "fig1_trajectories")


def figure_msd(results, drag, fname, title):
    fig, ax = plt.subplots(1, 2, figsize=(11.7, 4.6))
    for i, r in enumerate(RADII):
        R = results[r]
        c = vk.COLORS[i]
        ax[0].errorbar(R["lags"], R["msd"], yerr=R["msd_sd"] / np.sqrt(N_SEEDS),
                       color=c, lw=1.2, elinewidth=0.6, capsize=0,
                       label=f"r = {r:g} " + r"$\mu$m")
        tt = R["lags"][R["keep"]]
        ax[0].plot(tt, 6 * R["D_mean"] * (tt - R["tau"]), "--", color=c, lw=1.0)
        ax[0].axvline(R["tau"], color=c, ls=":", lw=0.8, alpha=0.6)

        ax[1].loglog(R["lags"], R["msd"], color=c, lw=1.2, label=f"r = {r:g}")
    ax[0].set_xlabel("lag time (s)"); ax[0].set_ylabel(r"MSD ($\mu$m$^2$)")
    ax[0].set_title("(a) MSD and diffusive fits\n(dotted: $\\tau=m/c$, dashed: $6D(t-\\tau)$)")
    ax[0].legend()

    # reference slopes on the log-log panel
    t0 = results[RADII[0]]["lags"]
    ax[1].loglog(t0, 0.4 * results[RADII[-1]]["msd"][0] * (t0 / t0[0]) ** 2,
                 color="0.5", ls="--", lw=0.9)
    ax[1].text(t0[2], 0.4 * results[RADII[-1]]["msd"][0] * (t0[2] / t0[0]) ** 2,
               "  slope 2\n  (ballistic)", color="0.4", va="bottom")
    ax[1].loglog(t0, 3.0 * results[RADII[0]]["msd"][0] * (t0 / t0[0]),
                 color="0.5", ls="-.", lw=0.9)
    ax[1].text(t0[-6], 3.0 * results[RADII[0]]["msd"][0] * (t0[-6] / t0[0]),
               "slope 1\n(diffusive)  ", color="0.4", ha="right")
    ax[1].set_xlabel("lag time (s)"); ax[1].set_ylabel(r"MSD ($\mu$m$^2$)")
    ax[1].set_title("(b) the two regimes")
    ax[1].legend()
    fig.suptitle(title, y=1.04)
    fig.tight_layout()
    return vk.save(fig, FIGS / fname)


def figure_comparison(results):
    fig, ax = plt.subplots(1, 2, figsize=(11.0, 4.4))
    x = np.arange(len(RADII))
    meas = [results[r]["D_mean"] for r in RADII]
    err = [results[r]["D_sd"] / np.sqrt(N_SEEDS) for r in RADII]
    pred = [results[r]["D_pred"] for r in RADII]
    ax[0].bar(x - 0.19, meas, 0.36, yerr=err, capsize=3, color=vk.MEASURED,
              label="measured")
    ax[0].bar(x + 0.19, pred, 0.36, color=vk.PREDICTED, label="predicted $B^2/6c^2$")
    ax[0].set_xticks(x); ax[0].set_xticklabels([f"{r:g}" for r in RADII])
    ax[0].set_xlabel(r"cell radius ($\mu$m)")
    ax[0].set_ylabel(r"$D$ ($\mu$m$^2$/s)")
    ax[0].set_title("(a) constant drag: $D$ is size-independent")
    ax[0].set_ylim(0, max(max(meas), max(pred)) * 1.45)
    ax[0].legend(loc="upper center", ncol=2)

    for i, r in enumerate(RADII):
        R = results[r]
        ax[1].scatter([r] * 3, np.array(R["D_axis"]), s=26, color=vk.COLORS[i],
                      marker="o", label=rf"$r$ = {r:g} $\mu$m")
    ax[1].axhline(results[RADII[0]]["D_pred"], color=vk.PREDICTED, ls="--",
                  label="predicted")
    ax[1].set_xlabel(r"cell radius ($\mu$m)")
    ax[1].set_ylabel(r"$D$ per axis ($\mu$m$^2$/s)")
    ax[1].set_title("(b) isotropy: $D_x$, $D_y$, $D_z$ agree")
    ax[1].legend(loc="lower left", ncol=2)
    fig.suptitle("Figure 3  Measured vs predicted diffusion coefficient", y=1.04)
    fig.tight_layout()
    return vk.save(fig, FIGS / "fig3_D_comparison")


def figure_stokes(results):
    fig, ax = plt.subplots(figsize=(6.0, 4.4))
    r = np.array(RADII)
    meas = np.array([results[x]["D_mean"] for x in RADII])
    err = np.array([results[x]["D_sd"] / np.sqrt(N_SEEDS) for x in RADII])
    pred = np.array([results[x]["D_pred"] for x in RADII])
    ax.errorbar(r, meas, yerr=err, fmt="o", color=vk.MEASURED, capsize=3,
                label="measured")
    rr = np.linspace(r[0] * 0.9, r[-1] * 1.1, 100)
    ax.plot(rr, vk.predicted_D(B, 6 * np.pi * ETA * rr), "--", color=vk.PREDICTED,
            label=r"port: $B^2/6(6\pi\eta r)^2 \propto r^{-2}$")
    ax.plot(rr, pred[0] * (r[0] / rr), ":", color="0.45",
            label=r"Stokes-Einstein shape $\propto r^{-1}$")
    ax.set_xscale("log"); ax.set_yscale("log")
    ax.set_xlabel(r"cell radius ($\mu$m)"); ax.set_ylabel(r"$D$ ($\mu$m$^2$/s)")
    ax.set_title("Figure 4  Stokes drag: the port gives $r^{-2}$,\n"
                 "not the physical $r^{-1}$ (no fluctuation-dissipation)")
    ax.legend()
    fig.tight_layout()
    return vk.save(fig, FIGS / "fig4_stokes_scaling")


# ---- main --------------------------------------------------------------------
def main():
    import matplotlib.pyplot as _plt
    global plt
    plt = _plt

    print(vk.banner("VALIDATION 1 - TRANSLATIONAL DIFFUSION"))
    print(f"B = {B}, c = {C_FRICTION}, dt = {DT} s, box = {BOX} um, "
          f"{N_SEEDS} seeds x {T_END:g} s")
    print(f"predicted D = B^2/(6 c^2) = {vk.predicted_D(B, C_FRICTION):.6f} um^2/s\n")

    summary_rows = []
    all_results = {}

    for drag in ("friction", "stokes"):
        print(f"  --- drag law: {drag} ---")
        traces_by_r = collect(drag)
        results = {r: analyse(*traces_by_r[r], r, drag) for r in RADII}
        all_results[drag] = (results, traces_by_r)

        # averaged MSD curves -> CSV
        lag = results[RADII[0]]["lags"]
        cols = [lag] + [results[r]["msd"] for r in RADII] + [results[r]["msd_sd"] for r in RADII]
        vk.write_csv(DATA / f"msd_{drag}.csv",
                     ["lag_s"] + [f"msd_r{r:g}_um2" for r in RADII]
                     + [f"sd_r{r:g}_um2" for r in RADII],
                     [[f"{v:.6g}" for v in row] for row in np.array(cols).T])

        print(f"\n    {'r (um)':>7} {'tau (s)':>8} {'c':>7} {'D meas':>12} "
              f"{'+/- sem':>9} {'D pred':>10} {'rel err':>9} {'icpt':>10} {'-6D tau':>10}")
        for r in RADII:
            R = results[r]
            sem = R["D_sd"] / np.sqrt(N_SEEDS)
            print(f"    {r:>7g} {R['tau']:>8.2f} {R['drag_c']:>7.3f} "
                  f"{R['D_mean']:>12.6f} {sem:>9.6f} {R['D_pred']:>10.6f} "
                  f"{vk.fmt_pct(vk.rel_err(R['D_mean'], R['D_pred'])):>9} "
                  f"{R['icpt_mean']:>10.2f} {R['icpt_pred']:>10.2f}")
            summary_rows.append([drag, f"{r:g}", f"{R['drag_c']:.4f}", f"{R['tau']:.3f}",
                                 f"{R['D_mean']:.6f}", f"{sem:.6f}", f"{R['D_pred']:.6f}",
                                 f"{vk.rel_err(R['D_mean'], R['D_pred']):.4f}",
                                 f"{R['icpt_mean']:.3f}", f"{R['icpt_pred']:.3f}",
                                 *[f"{d:.6f}" for d in R["D_axis"]]])
        print()

    vk.write_csv(DATA / "summary.csv",
                 ["drag_law", "radius_um", "drag_coefficient", "tau_s",
                  "D_measured_um2_s", "sem_um2_s", "D_predicted_um2_s", "rel_error",
                  "fit_intercept_um2", "predicted_intercept_um2",
                  "Dx", "Dy", "Dz"],
                 summary_rows)

    fric, fric_traces = all_results["friction"]
    stok, _ = all_results["stokes"]
    print("  writing figures ...")
    figure_trajectories(fric, fric_traces)
    figure_msd(fric, "friction", "fig2_msd_fits",
               "Figure 2  Constant drag: MSD is diffusive beyond $\\tau=m/c$")
    figure_comparison(fric)
    figure_stokes(stok)
    print(f"  figures -> {FIGS}")
    print(f"  data    -> {DATA}")


if __name__ == "__main__":
    main()
