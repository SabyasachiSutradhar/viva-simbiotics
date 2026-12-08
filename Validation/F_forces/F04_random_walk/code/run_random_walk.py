"""F04 - random-walk force (`random_walk`): a Brownian kick, sometimes.

MODES
    base only. The `random_walk` force is refused in updated mode (thermal
    motion comes from the "dynamics" block there; validation U01).

GOAL
    Check the long-time diffusion coefficient produced by the `random_walk`
    FORCE (not the `random_walk` motility behaviour, which validation A05
    covers), and show how it depends on the kick rate and on the timestep.

SYSTEM (composite.yaml, then swept here)
    400 spheres, r = 0.5 um, no contact force, at random positions in a
    400 um box with open walls; forces random_walk (B = 1, rate) and friction
    gamma = 2. TIME_STEP dt, 300 s, recorded every 1 s.
    (rate, dt) in {(1, 0.01), (10, 0.01), (100, 0.01), (10, 0.005), (10, 0.02)}.

PREDICTION (derived from the implementation)
    forces.rs: on each step, with probability p = rate*dt (capped at 1), a node
    gets a force with each component uniform on [-B/sqrt(dt), +B/sqrt(dt)];
    otherwise none. The per-axis force variance is therefore p B^2 / (3 dt).
    Brownian motion under friction (validation A01 / valkit.predicted_D) has
    D = dt * var / (2 gamma^2), so
        D = p B^2 / (6 gamma^2) = rate * dt * B^2 / (6 gamma^2)   (rate*dt <= 1)
    i.e. the Brownian value B^2/(6 gamma^2) scaled by the kick probability.
    It is PROPORTIONAL TO THE TIMESTEP: the kick strength scales as 1/sqrt(dt)
    but the kicks get rarer as dt shrinks. At rate*dt = 1 it equals `brownian`.

MEASUREMENT
    Time-averaged MSD of each cell at lags 5-50 s (>> m/gamma = 0.20 s with
    the base mass m = pi r^3 = 0.393; D itself does not depend on m),
    fitted with a free intercept (the ballistic start gives the asymptote an
    offset); D per cell, then mean and standard error over the 400 cells.

PASS
    |D_measured - D_predicted| < 3 standard errors in every condition.

Run:  PYTHONPATH=$PWD python Validation/F_forces/F04_random_walk/code/run_random_walk.py
"""
from __future__ import annotations

import pathlib
import sys

import numpy as np

HERE = pathlib.Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[2] / "common"))
import valkit as vk  # noqa: E402

MODES = ("base",)
DATA = FIGS = None              # data/<mode>, figures/<mode>; set in main
B = 1.0
GAMMA = 2.0
T_END = 300.0
EVERY = 1.0
LAGS = np.arange(5, 51, 5)          # in units of EVERY
CASES = [(1.0, 0.01), (10.0, 0.01), (100.0, 0.01), (10.0, 0.005), (10.0, 0.02)]


def predicted(rate, dt):
    return min(rate * dt, 1.0) * B**2 / (6 * GAMMA**2)


def run(rate, dt):
    doc = vk.load_composite_doc(HERE / "composite.yaml")
    spec = vk.sim_config(doc)["spec"]
    spec["forces"][0]["rate"] = rate
    spec["constants"]["TIME_STEP"] = dt
    vk.set_mode(doc, "base")
    c = vk.build(doc)
    rec = vk.record(c, T_END, EVERY, ["agent_ids", "agent_positions"])
    ids0 = rec["agent_ids"][0]
    assert all(ids == ids0 for ids in rec["agent_ids"]), "a cell was lost"
    pos = np.array(rec["agent_positions"])            # (n_t, n_cells, 3)
    return rec["time"], pos


def main():
    global DATA, FIGS
    mode = vk.current_mode(MODES)
    DATA, FIGS = vk.out_dirs(HERE.parent, mode)
    print(vk.banner(f"F04 random-walk force (mode {mode})"))
    rows, msd_curves, all_ok = [], [], True
    for rate, dt in CASES:
        t, pos = run(rate, dt)
        lag_t = LAGS * EVERY
        d_cells, msds = [], []
        for i in range(pos.shape[1]):
            msd = vk.tamsd(pos[:, i, :], LAGS)
            msds.append(msd)
            d_cells.append(vk.diffusion_from_msd(lag_t, msd, through_origin=False))
        d_cells = np.array(d_cells)
        d_mean, d_sem = d_cells.mean(), d_cells.std(ddof=1) / np.sqrt(len(d_cells))
        d_pred = predicted(rate, dt)
        z = (d_mean - d_pred) / d_sem
        ok = abs(z) < 3
        all_ok &= ok
        rows.append((rate, dt, rate * dt, d_pred, d_mean, d_sem, z, vk.verdict(ok)))
        msd_curves.append((rate, dt, lag_t, np.mean(msds, axis=0), d_pred))
        print(f"rate={rate:<6} dt={dt:<6} p={rate*dt:<6.3f} D_pred {d_pred:.5e}  "
              f"D_meas {d_mean:.5e} +- {d_sem:.1e}  ({z:+.2f} s.e.)  {vk.verdict(ok)}")
    vk.write_csv(DATA / "random_walk_summary.csv",
                 ["rate", "dt", "kick_probability", "D_predicted", "D_measured",
                  "D_sem", "z_score", "verdict"], rows)
    vk.write_csv(DATA / "random_walk_msd.csv", ["rate", "dt", "lag_s", "mean_msd", "msd_predicted"],
                 [(r, d, lt, m, 6 * dp * lt) for r, d, lts, ms, dp in msd_curves
                  for lt, m in zip(lts, ms)])

    plt = vk.plt
    fig, (a, b) = plt.subplots(1, 2, figsize=(9.4, 3.8))
    for k, (rate, dt, lt, m, dp) in enumerate(msd_curves):
        col = vk.COLORS[k]
        a.plot(lt, m, "o", mfc="none", color=col, ms=4)
        a.plot(lt, 6 * dp * lt, "-", color=col, lw=1, label=f"rate {rate:g}, dt {dt:g}")
    a.set_xlabel("lag (s)")
    a.set_ylabel("MSD (um$^2$)")
    a.set_yscale("log")
    a.set_title("mean MSD (o) vs 6 D$_{pred}$ t (lines)")
    a.legend(frameon=False, fontsize=9)
    p = np.array([r[2] for r in rows])
    dm = np.array([r[4] for r in rows])
    ds = np.array([r[5] for r in rows])
    pp = np.logspace(-2.2, 0.1, 50)
    b.loglog(pp, np.minimum(pp, 1) * B**2 / (6 * GAMMA**2), "-", color="k", lw=1,
             label="min(rate dt, 1) B$^2$/(6$\\gamma^2$)")
    for k in range(len(rows)):
        b.errorbar(p[k], dm[k], yerr=3 * ds[k], fmt="o", mfc="none", color=vk.COLORS[k])
    b.set_xlabel("kick probability per step, rate$\\cdot$dt")
    b.set_ylabel("D (um$^2$/s)")
    b.set_title("D vs kick probability (bars: 3 s.e.)")
    b.legend(frameon=False, fontsize=9)
    fig.tight_layout()
    vk.save(fig, FIGS / "random_walk_D.svg")
    print(f"\nOVERALL: {vk.verdict(all_ok)}")
    return 0 if all_ok else 1


if __name__ == "__main__":
    raise SystemExit(main())
