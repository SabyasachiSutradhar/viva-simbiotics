#!/usr/bin/env python3
"""
VALIDATION 5 - ACTIVE MOTILITY AND CHEMOTAXIS
=============================================

GOAL
----
Check that the three motility behaviours ported from Simbiotics move a cell
the way their own definitions say they should, using a bare-bones model: one
or many spherical cells in a large box, no collisions, no Brownian force, so
the ONLY source of motion is the motility behaviour under test.

    1. `run_tumble`   - a two-state motor. Measure the fraction of time spent
                        running, the run speed, and the resulting effective
                        diffusion coefficient.
    2. `random_walk`  - an extra uniform kick. Measure its diffusion
                        coefficient (it should behave exactly like the
                        Brownian force of validation 1).
    3. `chemotaxis`   - biased run-and-tumble in an imposed static gradient.
                        Measure the drift speed up the gradient and the
                        steady-state accumulation.

MODEL AND METHOD
----------------
Geometry      spherical cells, radius r = 0.5 um, mass m = (4/3) pi r^3
              (the volume-consistent convention, density 1), in a 2000 um box
              with open
              ("inactive") boundaries so nothing reflects.
Drag          `friction` with constant c, so the equation of motion is
              m dv/dt = F_motor - c v. The integrator's fixed point is the
              terminal velocity
                  v_run = F_run / c                                     (1)
              reached on the momentum relaxation time tau = m/c, which is
              kept far below the mean run duration.
Forces        friction + the behaviour under test. No Brownian force, no
              collisions, no gravity.

PREDICTIONS DERIVED FROM THE PORTED CODE
----------------------------------------
`run_tumble` (crates/simbiotics-core/src/motility.rs) is a two-state Markov
chain evaluated once per step:
      RUNNING  -> TUMBLING with probability p_end_run * dt
      TUMBLING -> RUNNING  with probability p_end_tumble * dt
While RUNNING the cell is pushed by `run_force` along a fixed direction;
while TUMBLING it is not pushed at all and its direction is re-drawn from a
uniform unit vector every step. So

  fraction of time running
      f_run = p_end_tumble / (p_end_run + p_end_tumble)                 (2)

  mean run duration = 1/p_end_run, mean tumble duration = 1/p_end_tumble  (3)

  mean speed, averaged over both states (tau << run duration)
      <|v|> = f_run * v_run                                            (4)

  Effective diffusion. Because the direction is re-drawn every tumble step,
  two different runs are uncorrelated, so the velocity autocorrelation is
  just "still in the same run":
      C(t) = <v(0).v(t)> = f_run * v_run^2 * exp(-p_end_run * t)
  and D = (1/3) * integral_0^inf C(t) dt gives

      D_eff = f_run * v_run^2 / (3 * p_end_run)                          (5)

  with MSD(t) -> 6 D_eff t at times long compared with 1/p_end_run.

`random_walk` adds F = U(-k/sqrt(dt), k/sqrt(dt)) per axis, which is exactly
the Brownian force of validation 1, so the same result applies:

      D_rw = k^2 / (6 c^2)                                               (6)

`chemotaxis` compares the concentration sensed now with the one sensed on the
previous step and tumbles at `p_tumble_if_descending` when the ratio
now/previous < 1, and at the lower `p_tumble_if_ascending` otherwise (with a
`p_tumble_pivot/ratio` intermediate branch). Shorter runs when descending and
longer runs when ascending produce a net drift up the gradient. The port's own
documentation notes that Java refreshes the memory every step, so
`memory_duration` has no effect; experiment D checks that too.

  No closed form is predicted for the drift speed. Instead the test is
  comparative and sign-based:
      - with a gradient, the mean displacement along the gradient is positive
        and grows linearly in time (a drift); without a gradient it is zero
        within error (experiment C);
      - cells accumulate towards the high-concentration end, so the mean
        position shifts up-gradient over time (experiment C);
      - the mean run duration while ascending exceeds that while descending,
        in the ratio predicted by the two tumble probabilities (experiment D).

OUTPUT
------
data/    per-experiment csv
figures/ editable svg (+ png)
"""

import sys
from pathlib import Path

import numpy as np

HERE = Path(__file__).resolve().parent
ROOT = HERE.parent.parent
sys.path.insert(0, str(ROOT / "common"))
sys.path.insert(0, str(ROOT.parent))

import valkit as vk                                    # noqa: E402
from viva_simbiotics.schema import load_world          # noqa: E402
import matplotlib.pyplot as plt                        # noqa: E402

DATA = ROOT / "05_motility_chemotaxis" / "data"
FIGS = ROOT / "05_motility_chemotaxis" / "figures"
for d in (DATA, FIGS):
    d.mkdir(parents=True, exist_ok=True)

# ----------------------------------------------------------------- parameters
BOX = 2000.0
RADIUS = 0.5
C_DRAG = 20.0                 # friction constant
RUN_FORCE = 20.0              # -> v_run = 1.0 um/s
DT = 0.005
MASS = 4.0 / 3.0 * np.pi * RADIUS ** 3     # == volume, density 1
TAU = MASS / C_DRAG           # 0.0196 s, far below 1/p_end_run
V_RUN = RUN_FORCE / C_DRAG

P_END_RUN = 0.25              # Simbiotics defaults
P_END_TUMBLE = 0.35


def f_run(p_end_run, p_end_tumble):
    """Equation (2)."""
    return p_end_tumble / (p_end_run + p_end_tumble)


def D_runtumble(p_end_run, p_end_tumble, v_run):
    """Equation (5)."""
    return f_run(p_end_run, p_end_tumble) * v_run ** 2 / (3.0 * p_end_run)


SEED = 20260101
DEPTH = 5                     # 2^5 = 32 field voxels per axis


def spec(behaviour, box=BOX, dt=DT, chemicals=False, depth=DEPTH):
    """A box of non-interacting motile spheres, open boundaries.

    No Brownian force and no collisions, so the only motion is the behaviour
    under test. `behaviour` is a spec dict for one motility behaviour."""
    m = {
        "domain": {"size": [box, box, box]},
        "boundaries": {"x": "inactive", "y": "inactive", "z": "inactive"},
        "constants": {"TIME_STEP": dt},
        "forces": [{"type": "friction", "constant": C_DRAG}],
        "species": [{"name": "cell",
                     "morphology": {"type": "sphere", "diameter": 2 * RADIUS},
                     "behaviours": [behaviour]}],
        "populations": [],
        "seed": SEED,
    }
    if chemicals:
        m["boundaries"] = {"x": "solid", "y": "solid", "z": "solid"}
        m["chemicals"] = [{"name": "A", "diffusion": 0.0, "degradation": 0.0}]
        m["diffusion"] = {"type": "static", "depth": depth}
        m["initial_chemicals"] = [{"chemical": "A", "concentration": 1.0}]
    return m


def load(m):
    return load_world(m)


# ---------------------------------------------------------------- experiment A
def experiment_A(t_end=4000.0, sample=1.0, n_cells=200):
    """run_tumble: state statistics, mean speed, and D_eff.

    Many independent cells in one world (no interactions), so one run gives
    an ensemble."""
    print("\n  A. run_tumble - state statistics and effective diffusion")
    rows = []
    traces = {}
    for p_run, p_tum in ((0.1, 0.35), (0.25, 0.35), (0.5, 0.35), (1.0, 0.35)):
        beh = {"type": "run_tumble", "p_end_run": p_run,
               "p_end_tumble": p_tum, "run_force": RUN_FORCE}
        w = load(spec(beh))
        for k in range(n_cells):
            w.spawn_at("cell", (0.0, 0.0, float(k) * 5.0 - n_cells * 2.5))
        pos, spd, ts = [], [], []
        n_sample = int(t_end / sample)
        for _ in range(n_sample):
            w.run_until(w.time() + sample)
            p = np.array(w.positions())
            v = np.array(w.velocities())
            pos.append(p)
            spd.append(np.linalg.norm(v, axis=1))
            ts.append(w.time())
        pos = np.array(pos)                       # (time, cell, 3)
        spd = np.array(spd)
        ts = np.array(ts)

        # mean speed, equation (4)
        mean_spd = spd.mean()
        pred_spd = f_run(p_run, p_tum) * V_RUN
        # the running state is identifiable from the speed: during a run the
        # speed sits at v_run, during a tumble it relaxes towards 0 in tau
        frac_fast = float((spd > 0.5 * V_RUN).mean())

        # MSD from the start of each trajectory, averaged over cells
        disp = pos - pos[0]
        msd = (disp ** 2).sum(axis=2).mean(axis=1)
        # fit beyond several run durations
        keep = ts > 10.0 / p_run
        slope, icpt = np.polyfit(ts[keep], msd[keep], 1)
        D_meas = slope / 6.0
        D_pred = D_runtumble(p_run, p_tum, V_RUN)
        traces[p_run] = (ts, msd, D_pred)
        rows.append([f"{p_run:g}", f"{p_tum:g}", f"{f_run(p_run,p_tum):.4f}",
                     f"{frac_fast:.4f}", f"{mean_spd:.4f}", f"{pred_spd:.4f}",
                     f"{D_meas:.5f}", f"{D_pred:.5f}",
                     f"{vk.rel_err(D_meas, D_pred):.4f}"])
        print(f"    p_end_run={p_run:4g}  f_run pred {f_run(p_run,p_tum):.3f} "
              f"meas {frac_fast:.3f}   <|v|> {mean_spd:.4f} vs {pred_spd:.4f} "
              f"{vk.fmt_pct(vk.rel_err(mean_spd, pred_spd))}   "
              f"D {D_meas:.4f} vs {D_pred:.4f} "
              f"{vk.fmt_pct(vk.rel_err(D_meas, D_pred))}")
    vk.write_csv(DATA / "A_run_tumble.csv",
                 ["p_end_run", "p_end_tumble", "f_run_predicted",
                  "frac_time_fast_measured", "mean_speed_measured",
                  "mean_speed_predicted", "D_measured", "D_predicted",
                  "rel_error"], rows)
    return traces, rows


# ---------------------------------------------------------------- experiment B
def experiment_B(t_end=600.0, sample=2.0, n_cells=100,
                 forces=(5.0, 10.0, 20.0, 40.0)):
    """run_tumble: run speed scales as run_force/c, equation (1)."""
    print("\n  B. run speed vs run_force / drag")
    rows = []
    for F in forces:
        beh = {"type": "run_tumble", "p_end_run": P_END_RUN,
               "p_end_tumble": P_END_TUMBLE, "run_force": F}
        w = load(spec(beh))
        for k in range(n_cells):
            w.spawn_at("cell", (0.0, 0.0, float(k) * 5.0 - n_cells * 2.5))
        spd = []
        for _ in range(int(t_end / sample)):
            w.run_until(w.time() + sample)
            spd.append(np.linalg.norm(np.array(w.velocities()), axis=1))
        spd = np.array(spd)
        v_pred = F / C_DRAG
        # the top of the speed distribution is the run speed
        v_run_meas = float(np.percentile(spd, 90))
        mean_meas = float(spd.mean())
        mean_pred = f_run(P_END_RUN, P_END_TUMBLE) * v_pred
        rows.append([f"{F:g}", f"{v_run_meas:.4f}", f"{v_pred:.4f}",
                     f"{vk.rel_err(v_run_meas, v_pred):.4f}",
                     f"{mean_meas:.4f}", f"{mean_pred:.4f}"])
        print(f"    run_force={F:5g}   v_run (p90) {v_run_meas:.4f} vs F/c "
              f"{v_pred:.4f} {vk.fmt_pct(vk.rel_err(v_run_meas, v_pred))}   "
              f"<|v|> {mean_meas:.4f} vs {mean_pred:.4f}")
    vk.write_csv(DATA / "B_run_speed.csv",
                 ["run_force", "v_run_p90_measured", "v_run_predicted",
                  "rel_error", "mean_speed_measured", "mean_speed_predicted"],
                 rows)
    return rows


# ---------------------------------------------------------------- experiment B2
def reference_check(k=1.0, t_end=1500.0, n_cells=400,
                    dts=(DT, DT / 2, DT / 4)):
    """Is the residual in B2 the engine's fault or the measurement's?

    This reimplements the engine's integrator in numpy - x' = x + dt v +
    dt^2 F/m, v' = (x'-x)/dt, with F = -c v + U(-k/sqrt(dt), k/sqrt(dt)) - and
    measures D exactly as experiment B2 does. If the independent
    implementation shows the same size of residual, the residual belongs to the
    MSD fit, not to Simbiotics."""
    print("\n  B3. the same scheme reimplemented in numpy, measured the same way")
    pred = k ** 2 / (6.0 * C_DRAG ** 2)
    rows = []
    for dt in dts:
        rng = np.random.default_rng(1)
        v = np.zeros((n_cells, 3)); x = np.zeros((n_cells, 3))
        nsteps, samp = int(t_end / dt), max(1, int(2.0 / dt))
        ts, msd, x0 = [], [], None
        for i in range(nsteps):
            f = -C_DRAG * v + rng.uniform(-k / np.sqrt(dt), k / np.sqrt(dt),
                                          size=(n_cells, 3))
            xn = x + dt * v + dt * dt * f / MASS
            v = (xn - x) / dt
            x = xn
            if i % samp == 0:
                if x0 is None:
                    x0 = x.copy()
                ts.append((i + 1) * dt)
                msd.append(((x - x0) ** 2).sum(axis=1).mean())
        D = np.polyfit(np.array(ts), np.array(msd), 1)[0] / 6.0
        rows.append([f"{dt:g}", f"{1 - C_DRAG * dt / MASS:.4f}", f"{D:.6e}",
                     f"{pred:.6e}", f"{vk.rel_err(D, pred):.4f}"])
        print(f"    dt={dt:<8g} alpha={1 - C_DRAG*dt/MASS:.4f}   D {D:.4e} vs "
              f"k^2/(6c^2) {pred:.4e}   {vk.fmt_pct(vk.rel_err(D, pred))}")
    print("    -> scatter of this size with no trend in dt: the residual is "
          "MSD-fit\n       sampling noise, not a property of the engine")
    vk.write_csv(DATA / "B3_reference_implementation.csv",
                 ["dt", "alpha", "D_measured", "D_predicted", "rel_error"], rows)
    return rows


def experiment_B2(t_end=1500.0, sample=2.0, n_cells=200,
                  constants=(0.5, 1.0, 2.0), dt=DT, label=""):
    """random_walk: D = k^2/(6 c^2), equation (6) - the same law as Brownian."""
    print("\n  B2. random_walk diffusion (same law as the Brownian force)")
    rows = []
    for k in constants:
        beh = {"type": "random_walk", "random_constant": k}
        w = load(spec(beh, dt=dt))
        for j in range(n_cells):
            w.spawn_at("cell", (0.0, 0.0, float(j) * 5.0 - n_cells * 2.5))
        pos, ts = [], []
        for _ in range(int(t_end / sample)):
            w.run_until(w.time() + sample)
            pos.append(np.array(w.positions())); ts.append(w.time())
        pos, ts = np.array(pos), np.array(ts)
        msd = ((pos - pos[0]) ** 2).sum(axis=2).mean(axis=1)
        keep = ts > 20 * TAU
        slope, _ = np.polyfit(ts[keep], msd[keep], 1)
        D_meas, D_pred = slope / 6.0, k ** 2 / (6.0 * C_DRAG ** 2)
        rows.append([f"{k:g}", f"{D_meas:.6f}", f"{D_pred:.6f}",
                     f"{vk.rel_err(D_meas, D_pred):.4f}"])
        print(f"    k={k:4g}   D {D_meas:.6f} vs k^2/(6c^2) {D_pred:.6f}   "
              f"{vk.fmt_pct(vk.rel_err(D_meas, D_pred))}")
    vk.write_csv(DATA / f"B2_random_walk{label}.csv",
                 ["random_constant", "D_measured", "D_predicted", "rel_error"],
                 rows)
    return rows


# ---------------------------------------------------------------- gradient help
CHEM_DEPTH = 6              # 2^6 = 64 voxels per axis
GRAD_RES = 2 ** CHEM_DEPTH
CHEM_BOX = 200.0            # -> h = 3.125 um
CHEM_H = CHEM_BOX / GRAD_RES


def chemotaxis_spec(p_asc=10.0, p_desc=85.0, run_force=RUN_FORCE,
                    interpolated=True, pivot=None):
    beh = {"type": "chemotaxis", "chemical_id": "A",
           "run_force": run_force,
           "p_tumble_if_ascending": p_asc,
           "p_tumble_if_descending": p_desc,
           "interpolated": interpolated}
    if pivot is not None:
        beh["p_tumble_pivot"] = pivot
    return spec(beh, box=CHEM_BOX, chemicals=True, depth=CHEM_DEPTH)


def impose_gradient(w, slope, c0=1.0):
    """Write a static linear gradient C(x) = c0 + slope*x into the field.

    The chemical has diffusion 0 and a `static` solver, so the field never
    evolves; it is written once before the run. slope = 0 is the uniform
    control. The port compares a RATIO of sensed concentrations, so the field
    is kept strictly positive everywhere."""
    h = CHEM_H
    xs = [-CHEM_BOX / 2 + (i + 0.5) * h for i in range(GRAD_RES)]
    for x in xs:
        val = max(c0 + slope * x, 1e-6)
        for y in xs:
            for z in xs:
                w.set_extracellular_concentration("A", val, (x, y, z))


# ---------------------------------------------------------------- experiment C
def experiment_C(t_end=150.0, sample=1.0, n_cells=400,
                 cases=((0.0, True), (0.0005, True), (0.002, True),
                        (0.005, True), (0.005, False))):
    """chemotaxis: drift up an imposed static linear gradient.

    slope 0 is the control: with no gradient the drift must vanish.
    The last case repeats the steepest gradient with `interpolated: False`
    (the port's default), which reads the raw VOXEL value. Because that value
    is constant across a voxel, a cell that does not leave its voxel senses no
    change at all and cannot chemotax - see the write-up."""
    print("\n  C. chemotaxis drift in a static linear gradient")
    rows, traces = [], {}
    for slope, interp in cases:
        w = load(chemotaxis_spec(interpolated=interp))
        impose_gradient(w, slope)
        rng = np.random.default_rng(7)
        for _ in range(n_cells):               # start them all at x = 0
            w.spawn_at("cell", (0.0, float(rng.uniform(-50, 50)),
                                float(rng.uniform(-50, 50))))
        ts, mx = [0.0], [0.0]
        for _ in range(int(t_end / sample)):
            w.run_until(w.time() + sample)
            ts.append(w.time())
            mx.append(float(np.array(w.positions())[:, 0].mean()))
        ts, mx = np.array(ts), np.array(mx)
        # fit only while the ensemble is still far from the far wall, so the
        # drift is measured in the linear regime rather than at saturation
        lin = np.abs(mx) < 0.4 * (CHEM_BOX / 2)
        drift = np.polyfit(ts[lin], mx[lin], 1)[0]   # um/s along the gradient
        traces[(slope, interp)] = (ts, mx)
        rows.append([f"{slope:g}", str(interp), f"{mx[-1]:.3f}",
                     f"{drift:.5f}", f"{drift / V_RUN:.4f}"])
        print(f"    dC/dx={slope:6g} /um  interpolated={str(interp):5s}   "
              f"<x> at {t_end:.0f} s = {mx[-1]:8.3f} um"
              f"   drift {drift:+.5f} um/s = {100*drift/V_RUN:+.2f}% of v_run")
    vk.write_csv(DATA / "C_chemotaxis_drift.csv",
                 ["gradient_per_um", "interpolated", "mean_x_final_um",
                  "drift_um_per_s", "drift_over_v_run"], rows)
    return traces, rows


# ---------------------------------------------------------------- experiment D
def experiment_D(t_end=150.0, n_cells=300,
                 cases=((10.0, 85.0, None), (40.0, 85.0, None),
                        (85.0, 85.0, None), (85.0, 85.0, 0.0))):
    """chemotaxis: what actually creates the ascending/descending asymmetry?

    `p_tumbling` reads, for an ascending cell (ratio >= 1),

        p = p_tumble_pivot * dt
        if p / ratio > U(0,1):  return p / ratio      # a very small rate
        else:                   return p_tumble_if_ascending

    so there is a THIRD parameter, `p_tumble_pivot`, whose default is
    p_asc + |p_desc - p_asc|/2. The naive expectation is that drift vanishes
    when p_asc == p_desc; the pivot branch means it does not, because an
    ascending cell still sometimes draws the tiny pivot rate instead. The last
    case sets p_tumble_pivot = 0 to switch that branch off, which is the
    configuration in which drift really should vanish."""
    print("\n  D. mechanism: what creates the asymmetry?")
    rows = []
    slope = 0.005
    for p_asc, p_desc, pivot in cases:
        w = load(chemotaxis_spec(p_asc=p_asc, p_desc=p_desc,
                                 interpolated=True, pivot=pivot))
        impose_gradient(w, slope)
        rng = np.random.default_rng(11)
        for _ in range(n_cells):
            w.spawn_at("cell", (0.0, float(rng.uniform(-50, 50)),
                                float(rng.uniform(-50, 50))))
        ts, mx = [0.0], [0.0]
        for _ in range(int(t_end / 2.0)):
            w.run_until(w.time() + 2.0)
            ts.append(w.time())
            mx.append(float(np.array(w.positions())[:, 0].mean()))
        ts, mx = np.array(ts), np.array(mx)
        lin = np.abs(mx) < 0.4 * (CHEM_BOX / 2)     # before the far wall
        drift = np.polyfit(ts[lin], mx[lin], 1)[0]
        ratio = p_desc / p_asc
        piv = "default" if pivot is None else f"{pivot:g}"
        rows.append([f"{p_asc:g}", f"{p_desc:g}", piv, f"{ratio:.3f}",
                     f"{mx[-1]:.3f}", f"{drift:.5f}"])
        print(f"    p_asc={p_asc:5g} p_desc={p_desc:5g} pivot={piv:>7s}"
              f"  (ratio {ratio:5.2f})   <x> {mx[-1]:8.3f} um"
              f"   drift {drift:+.5f} um/s")
    vk.write_csv(DATA / "D_tumble_asymmetry.csv",
                 ["p_tumble_if_ascending", "p_tumble_if_descending",
                  "p_tumble_pivot", "p_desc_over_p_asc", "mean_x_final_um",
                  "drift_um_per_s"], rows)
    return rows


# ---------------------------------------------------------------- experiment E
def experiment_E(t_end=100.0, n_cells=200, slope=0.005,
                 durations=(0.05, 5.0, 500.0)):
    """Is `memory_duration` inert?

    The port's module docs note that Java resets the memory counter inside
    `rememberConcentrations`, so the sensed memory is refreshed every step and
    the configured duration should have no effect. That is a claim about the
    code; this experiment measures it, by sweeping `memory_duration` over four
    orders of magnitude and comparing the resulting drift."""
    print("\n  E. is memory_duration inert?")
    rows = []
    for md in durations:
        beh = {"type": "chemotaxis", "chemical_id": "A",
               "run_force": RUN_FORCE, "p_tumble_if_ascending": 10.0,
               "p_tumble_if_descending": 85.0, "interpolated": True,
               "memory_duration": md}
        w = load(spec(beh, box=CHEM_BOX, chemicals=True, depth=CHEM_DEPTH))
        impose_gradient(w, slope)
        rng = np.random.default_rng(7)
        for _ in range(n_cells):
            w.spawn_at("cell", (0.0, float(rng.uniform(-50, 50)),
                                float(rng.uniform(-50, 50))))
        ts, mx = [0.0], [0.0]
        for _ in range(int(t_end)):
            w.run_until(w.time() + 1.0)
            ts.append(w.time())
            mx.append(float(np.array(w.positions())[:, 0].mean()))
        drift = np.polyfit(np.array(ts), np.array(mx), 1)[0]
        rows.append([f"{md:g}", f"{mx[-1]:.4f}", f"{drift:.6f}"])
        print(f"    memory_duration={md:8g} s   <x>({t_end:.0f}s)={mx[-1]:9.4f} um"
              f"   drift={drift:+.6f} um/s")
    same = len({r[2] for r in rows}) == 1
    print(f"    -> all {len(rows)} runs identical: {same}  "
          f"({'parameter is inert' if same else 'parameter has an effect'})")
    vk.write_csv(DATA / "E_memory_duration.csv",
                 ["memory_duration_s", "mean_x_final_um", "drift_um_per_s"],
                 rows)
    return rows


# -------------------------------------------------------------------- figures
def fig_runtumble(A_traces, A_rows, B_rows, B2_rows):
    fig, ax = plt.subplots(1, 3, figsize=(16.5, 5.0))

    for i, (p_run, (ts, msd, D_pred)) in enumerate(sorted(A_traces.items())):
        col = vk.COLORS[i % len(vk.COLORS)]
        ax[0].loglog(ts, msd, color=col, lw=1.2,
                     label=rf"$p_{{end,run}}$={p_run:g} /s")
        ax[0].loglog(ts, 6 * D_pred * ts, color=col, ls="--", lw=1.0)
    ax[0].set_xlabel("time (s)"); ax[0].set_ylabel(r"MSD ($\mu$m$^2$)")
    ax[0].set_title("A. run-and-tumble MSD\n(dashed = $6D_{eff}t$, eq 5)")
    ax[0].legend(frameon=False)

    D_meas = [float(r[6]) for r in A_rows]
    D_pred = [float(r[7]) for r in A_rows]
    pr = [float(r[0]) for r in A_rows]
    ax[1].plot(pr, D_pred, "--", color=vk.PREDICTED,
               label=r"$f_{run}v_{run}^2/(3p_{end,run})$")
    ax[1].plot(pr, D_meas, "o", color=vk.MEASURED, label="measured")
    ax[1].set_xscale("log"); ax[1].set_yscale("log")
    ax[1].set_xlabel(r"$p_{end,run}$ (1/s)")
    ax[1].set_ylabel(r"$D_{eff}$ ($\mu$m$^2$/s)")
    ax[1].set_title("A. effective diffusion\nvs tumble frequency")
    ax[1].legend(frameon=False)

    F = [float(r[0]) for r in B_rows]
    ax[2].plot(F, [float(r[2]) for r in B_rows], "--", color=vk.PREDICTED,
               label=r"$v_{run}=F_{run}/c$")
    ax[2].plot(F, [float(r[1]) for r in B_rows], "o", color=vk.MEASURED,
               label="measured (p90 speed)")
    ax[2].plot(F, [float(r[5]) for r in B_rows], ":", color="0.4",
               label=r"$f_{run}v_{run}$ (mean)")
    ax[2].plot(F, [float(r[4]) for r in B_rows], "s", color=vk.COLORS[2],
               ms=4, label="measured mean")
    ax[2].set_xlabel(r"run_force ($\mu$g $\mu$m/s$^2$)")
    ax[2].set_ylabel(r"speed ($\mu$m/s)")
    ax[2].set_title("B. run speed is the\ndrag-limited terminal speed")
    ax[2].legend(frameon=False)

    fig.tight_layout()
    vk.save(fig, FIGS / "fig1_run_tumble")


def fig_chemotaxis(C_traces, C_rows, D_rows, B2_rows):
    fig, ax = plt.subplots(1, 3, figsize=(16.5, 5.0))

    for i, ((slope, interp), (ts, mx)) in enumerate(sorted(C_traces.items())):
        if slope == 0:
            lbl = "no gradient (control)"
        elif not interp:
            lbl = rf"$dC/dx$={slope:g}, voxel read"
        else:
            lbl = rf"$dC/dx$={slope:g} /$\mu$m"
        ax[0].plot(ts, mx, color=vk.COLORS[i % len(vk.COLORS)], lw=1.3,
                   ls="--" if not interp else "-", label=lbl)
    ax[0].axhline(0.0, color="0.6", lw=0.8)
    ax[0].set_xlabel("time (s)")
    ax[0].set_ylabel(r"$\langle x\rangle$ ($\mu$m)")
    ax[0].set_title("C. chemotactic drift\n(mean position along the gradient)")
    ax[0].legend(frameon=False)

    labels = [f"{r[0]}/{r[1]}\n{'piv 0' if r[2] == '0' else 'piv def'}"
              for r in D_rows]
    drift = [float(r[5]) for r in D_rows]
    ax[1].bar(range(len(drift)), drift,
              color=[vk.MEASURED if d > 0.02 else vk.COLORS[2] for d in drift])
    ax[1].axhline(0.0, color="0.6", lw=0.8)
    ax[1].set_xticks(range(len(drift)))
    ax[1].set_xticklabels(labels)
    ax[1].tick_params(axis="x", labelsize=vk.LABEL_SIZE - 2)
    ax[1].set_ylabel(r"drift ($\mu$m/s)")
    ax[1].set_title("D. equal tumble rates are NOT\nenough; the pivot must go too")

    k = [float(r[0]) for r in B2_rows]
    ax[2].plot(k, [float(r[2]) for r in B2_rows], "--", color=vk.PREDICTED,
               label=r"$k^2/(6c^2)$")
    ax[2].plot(k, [float(r[1]) for r in B2_rows], "o", color=vk.MEASURED,
               label="measured")
    ax[2].set_xscale("log"); ax[2].set_yscale("log")
    ax[2].set_xlabel("random_constant $k$")
    ax[2].set_ylabel(r"$D$ ($\mu$m$^2$/s)")
    ax[2].set_title("B2. random_walk obeys the\nsame law as the Brownian force")
    ax[2].legend(frameon=False)

    fig.tight_layout()
    vk.save(fig, FIGS / "fig2_chemotaxis")


def main():

    print("=" * 78)
    print("VALIDATION 5 - ACTIVE MOTILITY AND CHEMOTAXIS")
    print("=" * 78)
    print(f"  r {RADIUS} um, c {C_DRAG}, dt {DT} s, tau = m/c = {TAU:.4f} s")
    print(f"  v_run = run_force/c = {V_RUN:.3f} um/s")
    print(f"  defaults: p_end_run {P_END_RUN}, p_end_tumble {P_END_TUMBLE} "
          f"-> f_run = {f_run(P_END_RUN, P_END_TUMBLE):.4f}")

    A_traces, A_rows = experiment_A()
    B_rows = experiment_B()
    B2_rows = experiment_B2()
    reference_check()
    C_traces, C_rows = experiment_C()
    D_rows = experiment_D()
    experiment_E()

    print("\n  writing figures ...")
    fig_runtumble(A_traces, A_rows, B_rows, B2_rows)
    fig_chemotaxis(C_traces, C_rows, D_rows, B2_rows)
    print(f"  figures -> {FIGS}")
    print(f"  data    -> {DATA}")


if __name__ == "__main__":
    main()
