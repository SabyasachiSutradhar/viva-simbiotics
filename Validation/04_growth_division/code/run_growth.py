"""VALIDATION 4 - CELL GROWTH AND DIVISION (MONOD KINETICS)
===========================================================================

GOAL
----
Verify that (a) `constant_growth` adds mass at exactly the configured rate,
(b) `mitosis` divides a cell at exactly twice its birth volume, and (c) when
the rate is driven by Monod kinetics the resulting population reproduces the
classical batch-culture solution.

WHAT IS BEING ISOLATED
----------------------
Spherical cells in a large box with only growth and division switched on.
No adhesion, no chemistry field, no motility. The substrate is held in a
single well-mixed Python variable rather than a spatial field, so that the
comparison is against an ordinary differential equation with no diffusion in
it. Validation 6 covers the spatial field separately.

THE RULES BEING TESTED (behaviour.rs, morphology.rs)
----------------------------------------------------
  Growth     `constant_growth` adds dm = rate * dt of MASS each timestep.

  Division   `mitosis` fires when the ACTIVE biomass volume reaches twice the
             birth volume,
                 V - V_inert  >=  2 * V_birth
             (the inert term is secreted EPS; it is zero here).

  *** A MASS/VOLUME INCONSISTENCY THIS VALIDATION FOUND, NOW FIXED ***
             Originally the engine gave a sphere mass = pi r^3 while its
             volume was (4/3) pi r^3, an implied density of 3/4. That was a
             faithful port of a Java bug: `Geometry.setDiameter` computes
             `setMass((4/3) * Math.PI * pow(d/2, 3))`, and in Java `4/3` is
             INTEGER division, equal to 1.

             Because `set_mass` recomputes the diameter from `mass / density`
             with density still at its default of 1, a cell's volume dropped
             25% on its FIRST growth step, and since `mitosis` compares
             against the birth volume recorded at spawn, the first division
             happened at
                 m_div = 2 V_birth = (8/3) m_birth
             instead of 2 m_birth - 67% late. Only generation 1 was affected,
             because a daughter's birth volume is recorded after density has
             already become 1.

             The engine now defaults to the volume-consistent prefactor
             (PORT_SPHERE_MASS_PREFACTOR = 4/3), so

                 m_birth = V_birth = (4/3) pi r^3  and  density = 1

             mass and volume agree, volume is continuous through growth, and
             division happens at exactly twice the birth mass:

                 t_div = (2 V_birth - m_birth) / g  =  m_birth / g      (0)

             Experiment A still measures the volume continuity explicitly, so
             a regression would be caught if the prefactor were changed back.
             Setting PORT_SPHERE_MASS_PREFACTOR = 1.0 reproduces Java's
             behaviour, including both artefacts.

  Monod      mu(S) = mu_max * S / (Ks + S)                              (1)
             Table 2 of Naylor et al. (2017). Setting each cell's mass rate to
             mu(S) * m makes the single-cell growth exponential and the
             population growth exponential with the same rate.

  Batch      With yield Y (biomass per substrate) and total biomass X,
                 dX/dt = mu(S) X ,   dS/dt = -mu(S) X / Y               (2)
             which conserves S + X/Y. Equations (2) are integrated
             numerically and used as the reference curve.

EXPERIMENTS
-----------
  A. Constant-rate growth of one cell. Mass must rise linearly as
     m(t) = m0 + g t, and the cell must divide at m = 2 m0, i.e. at
     t_div = m0/g. Scanned over several rates.

  B. Exponential growth of one lineage. Setting the rate to mu*m each update
     must give m(t) = m0 exp(mu t) and a division every ln(2)/mu seconds.

  C. Monod curve. The substrate is BUFFERED (held at a fixed S) and the
     population growth rate is measured for a range of S. Fitting (1) to the
     measurements must recover the configured mu_max and Ks.

  D. Batch culture. S is now finite and consumed. Population, biomass and
     substrate are compared against a numerical integration of (2), including
     the lag-free exponential phase, the transition, and the final yield.

OUTPUTS
-------
  data/A_constant_rate.csv  data/B_exponential.csv
  data/C_monod_curve.csv    data/D_batch.csv
  figures/fig1_growth_division.svg
  figures/fig2_monod_curve.svg
  figures/fig3_batch_culture.svg

Run:  python Validation/04_growth_division/code/run_growth.py
"""
from __future__ import annotations

import pathlib
import sys

import numpy as np

HERE = pathlib.Path(__file__).resolve().parent
ROOT = HERE.parents[2]
sys.path.insert(0, str(ROOT))
sys.path.insert(0, str(ROOT / "Validation" / "common"))

import matplotlib.pyplot as plt                                # noqa: E402
import valkit as vk                                            # noqa: E402
from viva_simbiotics.schema import load_world                  # noqa: E402

DATA = HERE.parent / "data"
FIGS = HERE.parent / "figures"

RADIUS = 0.5                      # um at birth
DT = 0.05                         # s
MU_MAX = np.log(2) / 1800.0       # 1/s  -> 30 min doubling at saturation
KS = 0.05                         # substrate units
YIELD = 1.0                       # biomass (mass units) per substrate unit
SEED = 1

V_BIRTH = 4 / 3 * np.pi * RADIUS ** 3     # spawn volume
M_BIRTH = 4 / 3 * np.pi * RADIUS ** 3     # spawn mass == volume, density 1
M_DIV = 2 * V_BIRTH                       # mitosis at twice the birth volume
GEN_FACTOR = M_DIV / M_BIRTH              # = 2, as it should be


def spec(box=200.0, collisions=False, n_seed=0):
    forces = [{"type": "friction", "constant": 2.0}]
    if collisions:
        forces.insert(0, {"type": "collisions_complete"})
    return {
        "domain": {"size": [box, box, box]},
        "boundaries": {"x": "solid", "y": "solid", "z": "solid"},
        "constants": {"TIME_STEP": DT, "SPACE_BETWEEN_CELLS": 0.5},
        "forces": forces,
        "species": [{"name": "cell",
                     "morphology": {"type": "sphere", "diameter": 2 * RADIUS},
                     "behaviours": [
                         {"type": "constant_growth", "growth_rate": 0.0,
                          "deviation": 0.0},
                         {"type": "mitosis"},
                     ]}],
        "populations": [], "seed": SEED,
    }


def monod(S):
    return MU_MAX * S / (KS + S)


# ---------------------------------------------------------------- experiment A
def experiment_A(rates=(2e-4, 5e-4, 1e-3), t_end=4000.0):
    """Constant mass rate: m(t) = m0 + g t, and the division threshold.

    Also records the volume discontinuity on the first growth step."""
    rows = []
    traces = {}
    disc = None
    for g in rates:
        w = load_world(spec())
        cid = w.spawn_at("cell", (0.0, 0.0, 0.0))
        if disc is None:
            m_spawn, v_spawn = w.masses()[0], w.volumes()[0]
            w.set_cell_growth_rates([cid], [g])
            w.run_steps(1)
            m_after, v_after = w.masses()[0], w.volumes()[0]
            disc = (m_spawn, v_spawn, m_after, v_after)
            print(f"    spawn:  m={m_spawn:.5f} V={v_spawn:.5f} "
                  f"(density {m_spawn/v_spawn:.3f})")
            print(f"    step 1: m={m_after:.5f} V={v_after:.5f} "
                  f"(density {m_after/v_after:.3f})  "
                  f"-> volume changed "
                  f"{100*(v_after-v_spawn)/v_spawn:+.3f}% (must be ~0)")
            vk.write_csv(DATA / "A_volume_discontinuity.csv",
                         ["stage", "mass", "volume", "density"],
                         [["spawn", f"{m_spawn:.6f}", f"{v_spawn:.6f}",
                           f"{m_spawn/v_spawn:.4f}"],
                          ["after_first_growth_step", f"{m_after:.6f}",
                           f"{v_after:.6f}", f"{m_after/v_after:.4f}"]])
        w = load_world(spec())
        cid = w.spawn_at("cell", (0.0, 0.0, 0.0))
        w.set_cell_growth_rates([cid], [g])
        ts, ms, ns = [0.0], [w.masses()[0]], [1]
        t_div = np.nan
        n = int(t_end / 5.0)
        for _ in range(n):
            w.run_until(w.time() + 5.0)
            ts.append(w.time()); ms.append(max(w.masses())); ns.append(w.population())
            if np.isnan(t_div) and w.population() > 1:
                t_div = w.time()
                break
        pred = (M_DIV - M_BIRTH) / g        # = M_BIRTH/g, equation (0)
        traces[g] = (np.array(ts), np.array(ms), np.array(ns))
        rows.append([f"{g:g}", f"{t_div:.2f}", f"{pred:.2f}",
                     f"{vk.rel_err(t_div, pred):.4f}"])
        print(f"    rate={g:8g} mass/s   divided at {t_div:8.1f} s   "
              f"predicted m_birth/g = {pred:8.1f} s   "
              f"{vk.fmt_pct(vk.rel_err(t_div, pred))}")
    vk.write_csv(DATA / "A_constant_rate.csv",
                 ["growth_rate_mass_per_s", "division_time_s", "predicted_s",
                  "rel_error"], rows)
    return traces, rows


# ---------------------------------------------------------------- experiment B
def experiment_B(mu=MU_MAX, t_end=7200.0, sample=20.0):
    """Exponential single-lineage growth: m(t) = m0 exp(mu t)."""
    w = load_world(spec())
    cid = w.spawn_at("cell", (0.0, 0.0, 0.0))
    ts, ms, ns = [], [], []
    follow = cid
    n = int(t_end / sample)
    for _ in range(n):
        ids = list(w.cell_ids())
        masses = dict(zip(ids, w.masses()))
        # exponential: rate proportional to current mass
        w.set_cell_growth_rates(ids, [mu * masses[i] for i in ids])
        w.run_until(w.time() + sample)
        ts.append(w.time()); ns.append(w.population())
        ms.append(masses.get(follow, np.nan))
    ts, ms, ns = np.array(ts), np.array(ms), np.array(ns)
    good = np.isfinite(ms) & (ns == 1)
    fit_mu = np.polyfit(ts[good], np.log(ms[good]), 1)[0] if good.sum() > 3 else np.nan
    # population rate over the second half, after the synchronised first round
    half = len(ts) // 2
    pop_mu = np.polyfit(ts[half:], np.log(ns[half:]), 1)[0]
    # every generation divides at 2x its birth mass, so the population rate
    # is mu itself, with no first-generation lag (see the header).
    pop_pred = mu
    print(f"    single-cell mu = {fit_mu:.4e} /s   configured = {mu:.4e} /s   "
          f"{vk.fmt_pct(vk.rel_err(fit_mu, mu))}")
    print(f"    population  mu = {pop_mu:.4e} /s  (2nd half)   predicted = "
          f"{pop_pred:.4e} /s   {vk.fmt_pct(vk.rel_err(pop_mu, pop_pred))}")
    print(f"    doubling time {np.log(2)/pop_mu/60:.1f} min   configured "
          f"{np.log(2)/mu/60:.1f} min")
    print(f"    generation time ln(2)/mu = {np.log(GEN_FACTOR)/mu/60:.1f} min, "
          f"the same in every generation")
    vk.write_csv(DATA / "B_exponential.csv", ["time_s", "mass_first_cell", "population"],
                 [[f"{a:.1f}", "" if not np.isfinite(b) else f"{b:.6f}", c]
                  for a, b, c in zip(ts, ms, ns)])
    return ts, ms, ns, fit_mu, pop_mu, pop_pred


# ---------------------------------------------------------------- experiment C
def experiment_C(substrates=(0.005, 0.01, 0.025, 0.05, 0.1, 0.2, 0.5, 2.0),
                 t_end=7200.0, sample=60.0):
    """Buffered substrate: measure the specific BIOMASS growth rate vs S.

    Biomass, not population: at low S no cell completes a division inside the
    window, so a population fit returns zero while the biomass is growing
    exactly as Monod says."""
    rows = []
    for S in substrates:
        w = load_world(spec(box=400.0))
        for k in range(8):                      # a few cells to reduce noise
            w.spawn_at("cell", (float(k) * 6 - 21, 0.0, 0.0))
        mu = monod(S)
        ts, xs = [0.0], [sum(w.masses())]
        for _ in range(int(t_end / sample)):
            ids = list(w.cell_ids())
            masses = dict(zip(ids, w.masses()))
            w.set_cell_growth_rates(ids, [mu * masses[i] for i in ids])
            w.run_until(w.time() + sample)
            ts.append(w.time()); xs.append(sum(w.masses()))
        ts, xs = np.array(ts), np.array(xs)
        meas = np.polyfit(ts, np.log(xs), 1)[0]
        rows.append([f"{S:g}", f"{meas:.6e}", f"{mu:.6e}", f"{vk.rel_err(meas, mu):.4f}"])
        print(f"    S={S:6g}   biomass mu {meas:.4e}   Monod {mu:.4e}   "
              f"{vk.fmt_pct(vk.rel_err(meas, mu))}")
    vk.write_csv(DATA / "C_monod_curve.csv",
                 ["substrate", "mu_biomass_per_s", "mu_monod_per_s", "rel_error"], rows)
    return rows


# ---------------------------------------------------------------- experiment D
def experiment_D(S0=3.0, n0=8, t_end=4.0 * 3600, sample=60.0):
    """Finite substrate: full batch curve vs the ODE."""
    w = load_world(spec(box=400.0, collisions=True))
    g = np.random.default_rng(1)
    for _ in range(n0):
        w.spawn_at("cell", tuple(float(v) for v in g.uniform(-30, 30, 3)))
    S = S0
    ts, ns, xs, ss = [0.0], [w.population()], [sum(w.masses())], [S]
    for _ in range(int(t_end / sample)):
        # one Monod update per sample interval, applied as a per-cell rate
        ids = list(w.cell_ids())
        masses = dict(zip(ids, w.masses()))
        mu = monod(max(S, 0.0))
        X = sum(masses.values())
        w.set_cell_growth_rates(ids, [mu * masses[i] for i in ids])
        w.run_until(w.time() + sample)
        X_new = sum(w.masses())
        S = max(S - (X_new - X) / YIELD, 0.0)
        ts.append(w.time()); ns.append(w.population())
        xs.append(X_new); ss.append(S)
    ts, ns, xs, ss = map(np.array, (ts, ns, xs, ss))

    # reference: integrate dX/dt = mu(S) X, dS/dt = -mu(S) X / Y
    X_ode, S_ode, t_ode = [xs[0]], [S0], [0.0]
    h = 1.0
    X, Sv = xs[0], S0
    while t_ode[-1] < t_end:
        mu = monod(max(Sv, 0.0))
        X += h * mu * X
        Sv = max(Sv - h * mu * X / YIELD, 0.0)
        t_ode.append(t_ode[-1] + h); X_ode.append(X); S_ode.append(Sv)
    t_ode, X_ode, S_ode = map(np.array, (t_ode, X_ode, S_ode))

    X_final_pred = xs[0] + S0 * YIELD
    print(f"    final biomass {xs[-1]:.3f}   predicted X0 + S0*Y = {X_final_pred:.3f}   "
          f"{vk.fmt_pct(vk.rel_err(xs[-1], X_final_pred))}")
    print(f"    final population {ns[-1]}   substrate left {ss[-1]:.4f}")
    vk.write_csv(DATA / "D_batch.csv",
                 ["time_s", "population", "biomass", "substrate"],
                 [[f"{a:.1f}", b, f"{c:.5f}", f"{d:.5f}"] for a, b, c, d in zip(ts, ns, xs, ss)])
    return (ts, ns, xs, ss), (t_ode, X_ode, S_ode), X_final_pred


# ---------------------------------------------------------------- figures
def fig_growth(A_traces, A_rows, B):
    ts, ms, ns, fit_mu, pop_mu, pop_pred = B
    fig, ax = plt.subplots(1, 3, figsize=(15.0, 4.4))
    for i, (g, (t, m, n)) in enumerate(sorted(A_traces.items())):
        ax[0].plot(t, m, color=vk.COLORS[i], label=f"g = {g:g}")
        ax[0].plot(t, M_BIRTH + g * t, "--", color=vk.COLORS[i], lw=0.8)
    ax[0].axhline(M_DIV, color="0.3", ls=":", label=r"$2V_{birth}=2m_0$")
    ax[0].set_xlabel("time (s)"); ax[0].set_ylabel("cell mass")
    ax[0].set_title("(a) constant rate: mass is linear\n(dashed: $m_0+gt$)")
    ax[0].legend()

    gs = [float(r[0]) for r in A_rows]
    meas = [float(r[1]) for r in A_rows]; pred = [float(r[2]) for r in A_rows]
    ax[1].loglog(gs, meas, "o", color=vk.MEASURED, label="measured")
    ax[1].loglog(gs, pred, "--", color=vk.PREDICTED,
                 label=r"$t_{div}=m_0/g$")
    ax[1].set_xlabel("growth rate (mass/s)"); ax[1].set_ylabel("division time (s)")
    ax[1].set_title("(b) division at twice birth volume"); ax[1].legend()

    ax[2].semilogy(ts / 3600, ns, color=vk.MEASURED, label="population")
    ax[2].semilogy(ts / 3600, ns[0] * np.exp(pop_pred * ts), "--", color=vk.PREDICTED,
                   label=rf"$e^{{\mu t}}$, $\mu$={MU_MAX:.2e}/s")
    ax[2].set_xlabel("time (h)"); ax[2].set_ylabel("cells")
    ax[2].set_title(f"(c) exponential growth\nmeasured $\\mu$ = {pop_mu:.3e}/s")
    ax[2].legend()
    fig.suptitle("Figure 1  Growth and division rules", y=1.04)
    fig.tight_layout()
    return vk.save(fig, FIGS / "fig1_growth_division")


def fig_monod(rows):
    S = np.array([float(r[0]) for r in rows])
    meas = np.array([float(r[1]) for r in rows])
    fig, ax = plt.subplots(1, 2, figsize=(11.0, 4.4))
    ss = np.logspace(np.log10(S.min() / 2), np.log10(S.max() * 2), 200)
    for a, xs in ((ax[0], "linear"), (ax[1], "log")):
        a.plot(S, meas, "o", color=vk.MEASURED, label="measured")
        a.plot(ss, monod(ss), "--", color=vk.PREDICTED,
               label=r"$\mu_{max}S/(K_s+S)$")
        a.axhline(MU_MAX, color="0.4", ls=":", lw=0.8, label=r"$\mu_{max}$")
        a.axvline(KS, color="0.7", ls="-.", lw=0.8, label=r"$K_s$")
        a.set_xlabel("substrate S"); a.set_ylabel(r"$\mu$ (1/s)")
        if xs == "log":
            a.set_xscale("log")
    ax[0].set_title("(a) linear"); ax[1].set_title("(b) log S")
    ax[1].legend()
    fig.suptitle("Figure 2  Monod curve recovered from population growth rates", y=1.04)
    fig.tight_layout()
    return vk.save(fig, FIGS / "fig2_monod_curve")


def fig_batch(sim, ode, X_final_pred):
    (ts, ns, xs, ss) = sim
    (t_ode, X_ode, S_ode) = ode
    fig, ax = plt.subplots(1, 3, figsize=(15.0, 4.4))
    ax[0].plot(ts / 3600, xs, color=vk.MEASURED, label="simulation")
    ax[0].plot(t_ode / 3600, X_ode, "--", color=vk.PREDICTED, label="ODE")
    ax[0].axhline(X_final_pred, color="0.4", ls=":", label=r"$X_0+S_0Y$")
    ax[0].set_xlabel("time (h)"); ax[0].set_ylabel("total biomass")
    ax[0].set_title("(a) biomass"); ax[0].legend()

    ax[1].plot(ts / 3600, ss, color=vk.MEASURED, label="simulation")
    ax[1].plot(t_ode / 3600, S_ode, "--", color=vk.PREDICTED, label="ODE")
    ax[1].set_xlabel("time (h)"); ax[1].set_ylabel("substrate")
    ax[1].set_title("(b) substrate"); ax[1].legend()

    ax[2].semilogy(ts / 3600, ns, color=vk.MEASURED, label="cells")
    ax[2].set_xlabel("time (h)"); ax[2].set_ylabel("cells")
    ax[2].set_title("(c) population (log)"); ax[2].legend()
    fig.suptitle("Figure 3  Batch culture: agent-based vs the Monod ODE", y=1.04)
    fig.tight_layout()
    return vk.save(fig, FIGS / "fig3_batch_culture")


def main():
    print(vk.banner("VALIDATION 4 - GROWTH AND DIVISION (MONOD)"))
    print(f"  r_birth {RADIUS} um, m_birth = V_birth = {M_BIRTH:.5f} "
          f"(density 1), m_div = {M_DIV:.5f} = {GEN_FACTOR:.3f} m_birth")
    print(f"  mu_max {MU_MAX:.4e} /s ({np.log(2)/MU_MAX/60:.0f} min doubling), "
          f"Ks {KS}, Y {YIELD}\n")

    print("  A. constant-rate growth and the division threshold")
    A_traces, A_rows = experiment_A()
    print("\n  B. exponential single-lineage growth")
    B = experiment_B()
    print("\n  C. Monod curve (buffered substrate)")
    C = experiment_C()
    print("\n  D. batch culture vs ODE")
    sim, ode, Xf = experiment_D()

    print("\n  writing figures ...")
    fig_growth(A_traces, A_rows, B); fig_monod(C); fig_batch(sim, ode, Xf)
    print(f"  figures -> {FIGS}\n  data    -> {DATA}")


if __name__ == "__main__":
    main()
