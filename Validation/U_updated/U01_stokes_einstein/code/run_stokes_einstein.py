"""U01 - Stokes-Einstein: free spheres diffuse at D = kT / (6 pi eta r).

GOAL
    Check that the updated (overdamped Langevin) dynamics give a free sphere
    the Stokes-Einstein diffusion coefficient: D falls as 1/r with radius and
    rises linearly with absolute temperature, with the right prefactor.

MODES = updated only (the base model has no temperature or viscosity; its
    diffusion is checked by A01). Outputs in data/updated/, figures/updated/.

SYSTEM (composite.yaml, then swept here)
    2000 non-interacting spheres in a 400 um box with inactive (open) walls,
    placed uniformly in the central 100 um cube; no forces at all. Dynamics
    block: water, eta = 1e-3 pN s/um^2. TIME_STEP 0.1 s, 20 s per run,
    positions recorded every 1 s (10 steps).
      (a) radius r in {0.25, 0.5, 1, 2, 3} um at T = 298.15 K;
      (b) r = 1 um at T in {278, 298, 318} K.
    The RMS displacement in 20 s is at most 10 um, so no cell reaches a wall
    (checked: the population stays 2000).

PREDICTION (from the updated update rule, crates/.../overdamped.rs)
    With no force a node moves by a Gaussian of variance 2 kT dt / gamma per
    axis each step, gamma = 6 pi eta r, independent between steps, axes and
    cells. A displacement over n steps is therefore Gaussian with variance
    2 D (n dt) per axis, D = kT / (6 pi eta r), exactly and for any dt.
    kT = 1.380649e-5 pN um/K x T. So log D against log r has slope -1 and
    D / T = k_B / (6 pi eta r) is constant (D linear in T through 0).

MEASUREMENT
    Every recorded interval of every cell on every axis is one independent
    sample dx ~ N(0, 2 D tau). D = mean(dx^2) / (2 tau) over N = 2000 x 3 x 20
    = 120000 samples; its standard error is D sqrt(2 / N) (chi-square).
    (a) weighted least squares of log D on log r (weights 1/s.e.^2 of log D)
        gives the exponent and its standard error.
    (b) weighted least squares of D on T with a free intercept gives the
        slope dD/dT and the intercept with their standard errors.

PASS
    every D within 3 s.e. of kT/(6 pi eta r);
    (a) |exponent + 1| < 3 s.e.;
    (b) |slope - k_B/(6 pi eta r)| < 3 s.e. and |intercept| < 3 s.e.

Run:  PYTHONPATH=$PWD python Validation/U_updated/U01_stokes_einstein/code/run_stokes_einstein.py --mode updated
"""
from __future__ import annotations

import pathlib
import sys

import numpy as np

HERE = pathlib.Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[2] / "common"))
import valkit as vk  # noqa: E402

MODES = ("updated",)
MODE = vk.current_mode(MODES)
DATA, FIGS = vk.out_dirs(HERE.parent, MODE)

ETA = 1.0e-3
T_REF = 298.15
RADII = (0.25, 0.5, 1.0, 2.0, 3.0)
TEMPS = (278.0, 298.0, 318.0)
R_TEMP = 1.0
T_END = 20.0
EVERY = 1.0
N_CELLS = 2000


def d_pred(r, T):
    return vk.kT(T) / vk.sphere_drag(ETA, r)


def run(r, T, seed):
    doc = vk.load_composite_doc(HERE / "composite.yaml")
    vk.set_mode(doc, MODE, {"viscosity": ETA, "temperature": T})
    spec = vk.sim_config(doc)["spec"]
    spec["species"][0]["diameter"] = 2 * r
    spec["populations"][0]["count"] = N_CELLS
    spec["seed"] = seed
    c = vk.build(doc)
    dt = vk.world_of(c).dt()
    rec = vk.record(c, T_END, EVERY, ["agent_ids", "agent_positions", "agent_radii"])
    assert all(ids == rec["agent_ids"][0] for ids in rec["agent_ids"]), "a cell left the box"
    assert len(rec["agent_ids"][-1]) == N_CELLS
    assert np.allclose(rec["agent_radii"][0], r), "radius differs from the set value"
    P = np.array(rec["agent_positions"])                  # (n_t, cells, 3)
    tau = np.diff(rec["step"]) * dt                       # actual interval lengths
    dx2 = np.diff(P, axis=0) ** 2 / (2 * tau[:, None, None])   # each is an estimate of D
    n = dx2.size
    D = float(dx2.mean())
    return dict(D=D, se=D * np.sqrt(2.0 / n), n=n, pred=d_pred(r, T),
                axis=dx2.mean(axis=(0, 1)))


def wls(x, y, s):
    """Weighted least squares y = a + b x -> (b, se_b, a, se_a)."""
    w = 1 / np.asarray(s) ** 2
    A = np.vstack([np.ones_like(x), x]).T
    cov = np.linalg.inv(A.T @ (A * w[:, None]))
    a, b = cov @ (A.T @ (w * y))
    return b, np.sqrt(cov[1, 1]), a, np.sqrt(cov[0, 0])


def main():
    print(vk.banner(f"U01 Stokes-Einstein  [mode {MODE}]"))
    all_ok = True
    rows = []
    res_r = {}
    for k, r in enumerate(RADII):
        R = run(r, T_REF, seed=1 + k)
        res_r[r] = R
        z = (R["D"] - R["pred"]) / R["se"]
        ok = abs(z) < 3
        all_ok &= ok
        rows.append(("radius", r, T_REF, R["pred"], R["D"], R["se"], z, *R["axis"], R["n"], vk.verdict(ok)))
        print(f"r = {r:<5} T = {T_REF}: D = {R['D']:.5f} +- {R['se']:.5f}  pred {R['pred']:.5f}  "
              f"z = {z:+.2f}  {vk.verdict(ok)}")
    x = np.log(RADII)
    y = np.log([res_r[r]["D"] for r in RADII])
    s = np.array([res_r[r]["se"] / res_r[r]["D"] for r in RADII])
    b, sb, a, sa = wls(x, y, s)
    ok = abs(b + 1) < 3 * sb
    all_ok &= ok
    print(f"log-log slope of D(r): {b:+.4f} +- {sb:.4f} (predicted -1, z = {(b + 1) / sb:+.2f})  "
          f"{vk.verdict(ok)}")

    res_t = {}
    for k, T in enumerate(TEMPS):
        R = run(R_TEMP, T, seed=11 + k)
        res_t[T] = R
        z = (R["D"] - R["pred"]) / R["se"]
        ok = abs(z) < 3
        all_ok &= ok
        rows.append(("temperature", R_TEMP, T, R["pred"], R["D"], R["se"], z, *R["axis"], R["n"], vk.verdict(ok)))
        print(f"r = {R_TEMP} T = {T}: D = {R['D']:.5f} +- {R['se']:.5f}  pred {R['pred']:.5f}  "
              f"z = {z:+.2f}  {vk.verdict(ok)}")
    Ts = np.array(TEMPS)
    bT, sbT, aT, saT = wls(Ts, np.array([res_t[T]["D"] for T in TEMPS]),
                           np.array([res_t[T]["se"] for T in TEMPS]))
    slope_pred = vk.BOLTZMANN / vk.sphere_drag(ETA, R_TEMP)
    ok_s = abs(bT - slope_pred) < 3 * sbT
    ok_i = abs(aT) < 3 * saT
    all_ok &= ok_s and ok_i
    print(f"dD/dT = {bT:.4e} +- {sbT:.1e} (pred k_B/(6 pi eta r) = {slope_pred:.4e}, "
          f"z = {(bT - slope_pred) / sbT:+.2f})  {vk.verdict(ok_s)}")
    print(f"intercept at T = 0: {aT:+.4f} +- {saT:.4f} (pred 0, z = {aT / saT:+.2f})  {vk.verdict(ok_i)}")

    vk.write_csv(DATA / "stokes_einstein_D.csv",
                 ["sweep", "radius_um", "T_K", "D_predicted", "D_measured", "D_se", "z",
                  "D_x", "D_y", "D_z", "n_samples", "verdict"], rows)
    vk.write_csv(DATA / "stokes_einstein_fits.csv",
                 ["fit", "value", "se", "predicted"],
                 [("loglog_slope_D_vs_r", b, sb, -1.0),
                  ("dD_dT", bT, sbT, slope_pred),
                  ("D_intercept_T0", aT, saT, 0.0)])

    plt = vk.plt
    fig, (ax1, ax2) = plt.subplots(1, 2, figsize=(9.6, 3.9))
    rr = np.logspace(np.log10(0.2), np.log10(3.5), 50)
    ax1.plot(rr, d_pred(rr, T_REF), "-", color=vk.PREDICTED, label="kT / (6$\\pi\\eta$r)")
    ax1.errorbar(RADII, [res_r[r]["D"] for r in RADII], yerr=[3 * res_r[r]["se"] for r in RADII],
                 fmt="o", mfc="none", color=vk.MEASURED, label="engine (bars 3 s.e.)")
    ax1.set_xscale("log")
    ax1.set_yscale("log")
    ax1.set_xticks(RADII, [f"{r:g}" for r in RADII])
    ax1.xaxis.set_minor_formatter(vk.plt.NullFormatter())
    ax1.set_xlabel("radius r ($\\mu$m)")
    ax1.set_ylabel("D ($\\mu$m$^2$/s)")
    ax1.set_title(f"(a) T = {T_REF} K: slope {b:+.3f} $\\pm$ {sb:.3f}")
    ax1.legend(frameon=False)
    tt = np.linspace(0, 330, 50)
    ax2.plot(tt, slope_pred * tt, "-", color=vk.PREDICTED, label="k$_B$T / (6$\\pi\\eta$r)")
    ax2.errorbar(Ts, [res_t[T]["D"] for T in TEMPS], yerr=[3 * res_t[T]["se"] for T in TEMPS],
                 fmt="o", mfc="none", color=vk.MEASURED, label="engine (bars 3 s.e.)")
    ax2.set_xlim(260, 330)
    ax2.set_ylim(0.19, 0.245)
    ax2.set_xlabel("temperature T (K)")
    ax2.set_ylabel("D ($\\mu$m$^2$/s)")
    ax2.set_title(f"(b) r = {R_TEMP} $\\mu$m: D linear in T")
    ax2.legend(frameon=False, loc="upper left")
    fig.tight_layout()
    vk.save(fig, FIGS / "stokes_einstein.svg")
    print(f"\nOVERALL: {vk.verdict(all_ok)}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
