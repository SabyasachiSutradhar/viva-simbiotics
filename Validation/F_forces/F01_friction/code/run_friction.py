"""F01 - friction force, -gamma v.

MODES
    base only. `friction` is a Java force; updated mode refuses it (the
    "dynamics" block replaces drag; validation U01 covers updated drag).

GOAL
    Check that the `friction` force slows a free body exactly as the engine's
    integrator says it should, and that this tends to the continuous law
    v(t) = v0 exp(-gamma t / m) as the timestep shrinks.

SYSTEM (composite.yaml, then swept here)
    One sphere, r = 0.5 um (base mass m = pi r^3 = 0.3927, Java's integer
    4/3 = 1), in a 20 um periodic box;
    no other force. It starts at v0 = (1, 0, 0) um/s (`initial_velocities`).
    gamma in {0.5, 2, 5}, TIME_STEP dt in {0.01, 0.05} s; 5 s each, recorded
    every step.

PREDICTION (derived from the integrator, not from textbook physics)
    The engine moves a node by x' = x + dt v + dt^2 F/m and sets
    v' = (x' - x)/dt. With F = -gamma v this gives v' = v (1 - gamma dt/m), so
        v_n = v0 (1 - gamma dt / m)^n                     (exact)
        x_n = x0 + dt v0 q [1 - q^n] / (1 - q),  q = 1 - gamma dt/m
    (each step moves x by dt v_{n+1}, the NEW velocity)
    and v_n -> v0 exp(-gamma t/m) as dt -> 0, with relative error
    ~ n (gamma dt/m)^2 / 2. The scheme is stable only while gamma dt/m < 2.

PASS
    The engine's mass equals pi r^3 to 1e-12 (relative). Engine and exact discrete prediction agree to 1e-9 at every step, for
    every condition (velocity error relative to v0, position error relative
    to the total distance travelled).

Run:  PYTHONPATH=$PWD python Validation/F_forces/F01_friction/code/run_friction.py
"""
from __future__ import annotations

import pathlib
import sys

import numpy as np

HERE = pathlib.Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[2] / "common"))
import valkit as vk  # noqa: E402

MODES = ("base",)
RADIUS = 0.5
DATA = FIGS = None              # data/<mode>, figures/<mode>; set in main
GAMMAS = [0.5, 2.0, 5.0]
DTS = [0.01, 0.05]
T_END = 5.0
V0 = 1.0
TOL = 1e-9


def run(gamma, dt):
    doc = vk.load_composite_doc(HERE / "composite.yaml")
    cfg = vk.sim_config(doc)
    cfg["spec"]["forces"] = [{"type": "friction", "constant": gamma}]
    vk.set_mode(doc, "base")
    cfg["spec"]["constants"]["TIME_STEP"] = dt
    doc["state"]["simbiotics"]["interval"] = dt
    c = vk.build(doc)
    rec = vk.record(c, T_END, dt, ["agent_positions", "agent_velocities", "agent_masses"])
    t = rec["time"]
    x = np.array([p[0][0] for p in rec["agent_positions"]])
    v = np.array([u[0][0] for u in rec["agent_velocities"]])
    m = rec["agent_masses"][0][0]
    return t, rec["step"], x, v, m


def main():
    global DATA, FIGS
    mode = vk.current_mode(MODES)
    DATA, FIGS = vk.out_dirs(HERE.parent, mode)
    print(vk.banner(f"F01 friction (mode {mode})"))
    rows, summary, curves = [], [], []
    all_ok = True
    m_pred = vk.sphere_mass_mode(RADIUS, mode)
    for dt in DTS:
        for g in GAMMAS:
            t, n, x, v, m_engine = run(g, dt)
            ok_m = abs(m_engine / m_pred - 1) < 1e-12
            if dt == DTS[0] and g == GAMMAS[0]:
                print(f"engine mass {m_engine:.10f} vs pi r^3 = {m_pred:.10f}  {vk.verdict(ok_m)}")
            all_ok &= ok_m
            m = m_pred                        # the prediction uses the derived mass
            q = 1.0 - g * dt / m
            v_pred = V0 * q**n
            x_pred = dt * V0 * q * (1 - q**n) / (1 - q)
            v_cont = V0 * np.exp(-g * t / m)
            err_v = np.max(np.abs(v - v_pred)) / V0
            err_x = np.max(np.abs(x - x_pred)) / max(np.max(np.abs(x_pred)), 1e-300)
            err_c = np.max(np.abs(v - v_cont)) / V0
            ok = err_v < TOL and err_x < TOL
            all_ok &= ok
            summary.append((g, dt, m, g * dt / m, err_v, err_x, err_c, vk.verdict(ok)))
            print(f"gamma={g:<4} dt={dt:<5} gamma*dt/m={g*dt/m:.4f}  "
                  f"max err vs discrete (rel. to v0 / x_end): v {err_v:.1e}, x {err_x:.1e}; "
                  f"vs continuous: {err_c:.2e}  {vk.verdict(ok)}")
            for i in range(len(t)):
                rows.append((g, dt, t[i], x[i], v[i], v_pred[i], v_cont[i]))
            curves.append((g, dt, t, v, v_pred, v_cont))

    vk.write_csv(DATA / "friction_trajectories.csv",
                 ["gamma", "dt", "t", "x", "v", "v_discrete", "v_continuous"], rows)
    vk.write_csv(DATA / "friction_summary.csv",
                 ["gamma", "dt", "mass", "gamma_dt_over_m", "max_rel_err_v",
                  "max_rel_err_x", "max_abs_err_vs_continuous", "verdict"], summary)

    plt = vk.plt
    fig, (a, b) = plt.subplots(1, 2, figsize=(9, 3.6))
    for k, (g, dt, t, v, vp, vc) in enumerate(curves):
        col = vk.COLORS[GAMMAS.index(g)]
        if dt == DTS[0]:
            a.plot(t, vc, "-", color=col, lw=1.2, label=f"$\\gamma$ = {g:g}")
        step = max(1, len(t) // 25)
        a.plot(t[::step], v[::step], "o" if dt == DTS[0] else "s", ms=3.5,
               mfc="none", color=col)
        b.semilogy(t[1:], np.abs(v[1:] - vc[1:]) / V0 + 1e-18,
                   "-" if dt == DTS[0] else "--", color=col)
    a.set_yscale("log")
    a.set_xlabel("time (s)")
    a.set_ylabel("v (um/s)")
    a.set_title("engine (o: dt 0.01, s: dt 0.05) vs exp(-$\\gamma$t/m)")
    a.legend(frameon=False)
    b.set_xlabel("time (s)")
    b.set_ylabel("|v - v0 exp(-$\\gamma$t/m)| / v0")
    b.set_title("finite-dt departure (solid 0.01, dashed 0.05)")
    fig.tight_layout()
    vk.save(fig, FIGS / "friction_decay.svg")
    print(f"\nOVERALL: {vk.verdict(all_ok)}")
    return 0 if all_ok else 1


if __name__ == "__main__":
    raise SystemExit(main())
