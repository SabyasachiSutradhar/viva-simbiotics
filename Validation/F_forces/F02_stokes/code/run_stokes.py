"""F02 - Stokes drag, -6 pi eta r v.

MODES
    base only. `stokes_law` is a Java force; updated mode refuses it (the
    "dynamics" block gives every sphere drag 6 pi eta r; validation U01).

GOAL
    Check that `stokes` drag is friction with gamma = 6 pi eta r, i.e. that it
    scales with the radius as the law says, so a body's velocity decays at
    the rate 6 pi eta r / m, which for a sphere (m = 4/3 pi r^3, density 1)
    falls as 1/r^2. Base mode: m = pi r^3 (Java's integer 4/3 = 1), so the
    rate is 6 pi eta r / (pi r^3) = 6 eta / r^2.

SYSTEM (composite.yaml, then swept here)
    One sphere in a 20 um periodic box, Stokes drag only, v0 = (1, 0, 0) um/s,
    TIME_STEP 0.01 s, 3 s. r in {0.25, 0.5, 1.0} um, eta in {0.01, 0.1}.

PREDICTION
    As F01 with gamma = 6 pi eta r:  v_n = v0 q^n,  q = 1 - 6 pi eta r dt / m,
    m = pi r^3. The decay rate fitted from ln v against t is exactly
    -ln(q)/dt (finite dt), which tends to gamma/m = 6 eta / r^2 as dt -> 0.
    Slopes on a log-log plot against r:
      * the fitted (finite-dt) rates follow the slope of -ln(q(r))/dt over
        the three radii, NOT exactly -2 (the finite-dt factor -ln(1-x)/x,
        x = gamma dt/m ~ 1/r^2, differs between radii): -2.0033 at
        eta = 0.01 and -2.0339 at eta = 0.1. (The old check rescaled the
        rates with the (4/3) pi r^3 mass, a first-order correction for the
        wrong mass, which left -2.0008 / -2.0088);
      * inverting the discrete map exactly, gamma/m = (1 - exp(-rate dt))/dt,
        recovers the continuous rate, whose slope is exactly -2.

MEASUREMENT
    Least-squares line through ln v(t), using only samples with v > 1e-6 v0.
    Below that the velocity, recomputed as dx/dt, is limited by rounding of
    x: an absolute error ~ 2e-16 |x| / dt ~ 1e-14 um/s here. At eta = 0.1,
    r = 0.25 (x = gamma dt/m = 0.096) v falls to 7e-14 by 3 s, so an earlier
    cut-off of 1e-12 let 1e-3-relative rounding into the last points and
    shifted the fitted rate by 3e-6 (it is a measurement artefact, not
    physics; with the old (4/3) pi r^3 mass v never got that small).

PASS
    Engine mass = pi r^3 (relative 1e-12); engine and exact discrete
    prediction agree to 1e-9 (relative to v0) at every step; fitted rate =
    -ln(q)/dt to 1e-6; slope of fitted rates = slope of the discrete
    prediction to 1e-6; slope of the recovered gamma/m = -2 to 1e-6.

Run:  PYTHONPATH=$PWD python Validation/F_forces/F02_stokes/code/run_stokes.py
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
V_MIN = 1e-6                    # fit only v > V_MIN v0 (rounding floor, see MEASUREMENT)
RADII = [0.25, 0.5, 1.0]
ETAS = [0.01, 0.1]
DT = 0.01
T_END = 3.0
V0 = 1.0
TOL = 1e-9


def run(r, eta):
    doc = vk.load_composite_doc(HERE / "composite.yaml")
    spec = vk.sim_config(doc)["spec"]
    spec["forces"] = [{"type": "stokes", "viscosity": eta}]
    spec["species"][0]["diameter"] = 2 * r
    vk.set_mode(doc, "base")
    c = vk.build(doc)
    rec = vk.record(c, T_END, DT, ["agent_velocities", "agent_masses"])
    v = np.array([u[0][0] for u in rec["agent_velocities"]])
    return rec["time"], rec["step"], v, rec["agent_masses"][0][0]


def main():
    global DATA, FIGS
    mode = vk.current_mode(MODES)
    DATA, FIGS = vk.out_dirs(HERE.parent, mode)
    print(vk.banner(f"F02 Stokes drag (mode {mode})"))
    rows, all_ok, rates, disc = [], True, {}, {}
    for eta in ETAS:
        for r in RADII:
            t, n, v, m_engine = run(r, eta)
            m = vk.sphere_mass_mode(r, mode)
            ok_m = abs(m_engine / m - 1) < 1e-12
            gamma = 6 * np.pi * eta * r
            q = 1 - gamma * DT / m
            err = np.max(np.abs(v - V0 * q**n)) / V0
            keep = v > V_MIN * V0
            rate = -np.polyfit(t[keep], np.log(v[keep]), 1)[0]
            rate_discrete = -np.log(q) / DT
            rate_cont = gamma / m
            ok = ok_m and err < TOL and abs(rate / rate_discrete - 1) < 1e-6
            all_ok &= ok
            rates[(eta, r)] = rate
            disc[(eta, r)] = rate_discrete
            rows.append((eta, r, m, gamma, err, rate, rate_discrete, rate_cont, vk.verdict(ok)))
            print(f"eta={eta:<5} r={r:<5} m={m_engine:.4f} (pi r^3 {m:.4f}) gamma={gamma:.4f}  err {err:.1e}  "
                  f"rate {rate:.6f} (discrete {rate_discrete:.6f}, rel {abs(rate / rate_discrete - 1):.0e}; "
                  f"continuous {rate_cont:.6f})  "
                  f"{vk.verdict(ok)}")
    lr = np.log(RADII)
    for eta in ETAS:
        # finite-dt rates against the slope of the discrete prediction
        s_fit = np.polyfit(lr, np.log([rates[(eta, r)] for r in RADII]), 1)[0]
        s_disc = np.polyfit(lr, np.log([disc[(eta, r)] for r in RADII]), 1)[0]
        ok = abs(s_fit - s_disc) < 1e-6
        all_ok &= ok
        print(f"eta={eta}: log-log slope of fitted rates {s_fit:.8f} vs discrete prediction "
              f"{s_disc:.8f}  {vk.verdict(ok)}")
        # exact inversion of the discrete map: gamma/m = (1 - exp(-rate dt)) / dt
        cont = [(1 - np.exp(-rates[(eta, r)] * DT)) / DT for r in RADII]
        s = np.polyfit(lr, np.log(cont), 1)[0]
        ok = abs(s + 2) < 1e-6
        all_ok &= ok
        print(f"eta={eta}: log-log slope of recovered gamma/m vs r = {s:.8f} (predicted -2)  "
              f"{vk.verdict(ok)}")
    vk.write_csv(DATA / "stokes_summary.csv",
                 ["eta", "radius", "mass", "gamma_6pi_eta_r", "max_err_vs_discrete",
                  "fitted_rate", "discrete_rate", "continuous_rate", "verdict"], rows)

    plt = vk.plt
    fig, ax = plt.subplots(figsize=(4.6, 3.8))
    rr = np.linspace(0.2, 1.1, 50)
    for k, eta in enumerate(ETAS):
        ax.loglog(rr, 6 * eta / rr**2, "-", color=vk.COLORS[k], lw=1.2,
                  label=f"6$\\eta$/r$^2$, $\\eta$ = {eta:g}")
        ax.loglog(rr, -np.log(1 - 6 * eta * DT / rr**2) / DT, ":", color=vk.COLORS[k], lw=1.0)
        ax.loglog(RADII, [rates[(eta, r)] for r in RADII], "o", mfc="none",
                  color=vk.COLORS[k])
    ax.set_xlabel("radius r (um)")
    ax.set_ylabel("velocity decay rate (1/s)")
    ax.set_title("Stokes drag (base, m = $\\pi$r$^3$): engine (o),\n6$\\pi\\eta$r/m (line), -ln(q)/dt (dotted)", fontsize=10)
    ax.legend(frameon=False, fontsize=10)
    fig.tight_layout()
    vk.save(fig, FIGS / "stokes_rates.svg")
    print(f"\nOVERALL: {vk.verdict(all_ok)}")
    return 0 if all_ok else 1


if __name__ == "__main__":
    raise SystemExit(main())
