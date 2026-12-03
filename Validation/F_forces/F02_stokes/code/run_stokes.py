"""F02 - Stokes drag, -6 pi eta r v.

GOAL
    Check that `stokes` drag is friction with gamma = 6 pi eta r, i.e. that it
    scales with the radius as the law says, so a body's velocity decays at
    the rate 6 pi eta r / m, which for a sphere (m = 4/3 pi r^3, density 1)
    falls as 1/r^2.

SYSTEM (composite.yaml, then swept here)
    One sphere in a 20 um periodic box, Stokes drag only, v0 = (1, 0, 0) um/s,
    TIME_STEP 0.01 s, 3 s. r in {0.25, 0.5, 1.0} um, eta in {0.01, 0.1}.

PREDICTION
    As F01 with gamma = 6 pi eta r:  v_n = v0 q^n,  q = 1 - 6 pi eta r dt / m.
    The decay rate fitted from ln v against t is -ln(q)/dt, which tends to
    6 pi eta r / m = 9 eta / (2 r^2) for a density-1 sphere.

PASS
    Engine and exact discrete prediction agree to 1e-9 (relative to v0) at
    every step, and the fitted rates follow r^-2 (log-log slope -2 +- 1e-6).

Run:  PYTHONPATH=$PWD python Validation/F_forces/F02_stokes/code/run_stokes.py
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
    c = vk.build(doc)
    rec = vk.record(c, T_END, DT, ["agent_velocities", "agent_masses"])
    v = np.array([u[0][0] for u in rec["agent_velocities"]])
    return rec["time"], rec["step"], v, rec["agent_masses"][0][0]


def main():
    DATA.mkdir(exist_ok=True)
    FIGS.mkdir(exist_ok=True)
    print(vk.banner("F02 Stokes drag"))
    rows, all_ok, rates = [], True, {}
    for eta in ETAS:
        for r in RADII:
            t, n, v, m = run(r, eta)
            gamma = 6 * np.pi * eta * r
            q = 1 - gamma * DT / m
            err = np.max(np.abs(v - V0 * q**n)) / V0
            keep = v > 1e-12
            rate = -np.polyfit(t[keep], np.log(v[keep]), 1)[0]
            rate_discrete = -np.log(q) / DT
            rate_cont = gamma / m
            ok = err < TOL and abs(rate / rate_discrete - 1) < 1e-6
            all_ok &= ok
            rates[(eta, r)] = rate
            rows.append((eta, r, m, gamma, err, rate, rate_discrete, rate_cont, vk.verdict(ok)))
            print(f"eta={eta:<5} r={r:<5} m={m:.4f} gamma={gamma:.4f}  err {err:.1e}  "
                  f"rate {rate:.6f} (discrete {rate_discrete:.6f}, continuous {rate_cont:.6f})  "
                  f"{vk.verdict(ok)}")
    slopes = []
    for eta in ETAS:
        # continuous-limit rate: rescale each fitted rate by its own discrete
        # correction so the r^-2 law is tested on gamma/m itself
        cont = [rates[(eta, r)] * (6 * np.pi * eta * r / vk.sphere_mass(r))
                / (-np.log(1 - 6 * np.pi * eta * r * DT / vk.sphere_mass(r)) / DT) for r in RADII]
        s = np.polyfit(np.log(RADII), np.log(cont), 1)[0]
        slopes.append(s)
        ok = abs(s + 2) < 1e-6
        all_ok &= ok
        print(f"eta={eta}: log-log slope of gamma/m vs r = {s:.8f} (predicted -2)  {vk.verdict(ok)}")
    vk.write_csv(DATA / "stokes_summary.csv",
                 ["eta", "radius", "mass", "gamma_6pi_eta_r", "max_err_vs_discrete",
                  "fitted_rate", "discrete_rate", "continuous_rate", "verdict"], rows)

    plt = vk.plt
    fig, ax = plt.subplots(figsize=(4.6, 3.8))
    rr = np.linspace(0.2, 1.1, 50)
    for k, eta in enumerate(ETAS):
        ax.loglog(rr, 9 * eta / (2 * rr**2), "-", color=vk.COLORS[k], lw=1.2,
                  label=f"9$\\eta$/(2r$^2$), $\\eta$ = {eta:g}")
        ax.loglog(RADII, [rates[(eta, r)] for r in RADII], "o", mfc="none",
                  color=vk.COLORS[k])
    ax.set_xlabel("radius r (um)")
    ax.set_ylabel("velocity decay rate (1/s)")
    ax.set_title("Stokes drag: engine (o) vs 6$\\pi\\eta$r/m")
    ax.legend(frameon=False, fontsize=10)
    fig.tight_layout()
    vk.save(fig, FIGS / "stokes_rates.svg")
    print(f"\nOVERALL: {vk.verdict(all_ok)}")
    return 0 if all_ok else 1


if __name__ == "__main__":
    raise SystemExit(main())
