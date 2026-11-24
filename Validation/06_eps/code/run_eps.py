#!/usr/bin/env python3
"""
VALIDATION 6 - EXTRACELLULAR POLYMERIC SUBSTANCE (EPS)
======================================================

GOAL
----
Simbiotics can represent secreted matrix in two completely different ways, and
this validation checks both against closed-form predictions, using the
smallest model that isolates each one.

    1. EPS as PARTICLES (`eps_secretion`, the Java `EPSProduction` behaviour):
       inert volume accumulates inside the cell and is periodically shed as a
       discrete `EPSParticle` placed next to the cell.
    2. EPS as a CONCENTRATION FIELD (the port's alternative): the cell is a
       `secretor` into a chemical that diffuses with constant D and decays at
       first order with constant k, so the matrix is a continuous local
       concentration rather than a set of beads.

MODEL AND METHOD
----------------
Both use one or a few spherical cells, radius 0.5 um, in a box with solid
walls, no growth, no division, no motility and no Brownian force, so the only
thing happening is secretion.

PREDICTIONS DERIVED FROM THE PORTED CODE
----------------------------------------
PARTICLES. `run_eps` (crates/simbiotics-core/src/transfer.rs) is, per step:

      if volume > volume_threshold:  spawn one particle, volume <- 0
      else:                          volume <- volume + growth_rate * dt

so the accumulator sawtooths. The test is strict, and the spawn happens on
the step AFTER the threshold is passed, so one cycle takes

      n_acc = floor(volume_threshold / (growth_rate * dt)) + 1  steps
      T_cycle = (n_acc + 1) * dt                                         (1)
      N(t) = t / T_cycle

which tends to t * growth_rate / volume_threshold as dt -> 0 but is a few
percent below it at a finite timestep. Experiment A compares both, so the
discrete correction is visible rather than hidden in the error bar. When
volume_threshold is an exact multiple of growth_rate * dt the comparison sits
on the floating-point boundary and n_acc may come out one step either way.

Two details of the port that experiment B measures rather than assumes:

  * the cap is written `if secretions > max_secretions { return }` and
    `secretions` starts at 0, so the number of particles saturates at
    **max_secretions + 1**, not max_secretions;                          (2)
  * a particle is only placed if the randomly chosen spot next to the cell
    is not already inside another body; when it is, the step is skipped and
    the accumulator is NOT reset, so a crowded cell secretes more slowly
    than equation (1) predicts. Experiment B shows where that bites.

FIELD. A cell secreting at s (quantity/s) into a chemical with first-order
degradation k gives a closed-system balance

      dM/dt = n s - k M     ->    M(t) = (n s / k) (1 - e^{-k t})        (3)

with steady state M_inf = n s / k, independent of D and of the geometry.
For the spatial profile, a point source in three dimensions with diffusion D
and decay k has the steady state

      C(r) = s / (4 pi D r) * exp(-r / lambda),   lambda = sqrt(D / k)   (4)

so a plot of log(r C(r)) against r is a straight line of slope -1/lambda.
Equation (4) assumes an unbounded medium, so the box is made several lambda
wide and the fit is restricted to r < box/4.

Explicit diffusion is stable only for D dt / h^2 <= 1/6 (h = voxel side); the
loader refuses a model past that bound, and the parameters below sit at 0.08.

OUTPUT
------
data/    per-experiment csv
figures/ editable svg (+ png)
"""

from __future__ import annotations

import pathlib
import sys

import numpy as np

HERE = pathlib.Path(__file__).resolve().parent
ROOT = HERE.parent.parent
sys.path.insert(0, str(ROOT / "common"))
sys.path.insert(0, str(ROOT.parent))

import matplotlib.pyplot as plt                                # noqa: E402
import valkit as vk                                            # noqa: E402
from viva_simbiotics.schema import load_world                  # noqa: E402

DATA = ROOT / "06_eps" / "data"
FIGS = ROOT / "06_eps" / "figures"
for d in (DATA, FIGS):
    d.mkdir(parents=True, exist_ok=True)

# ----------------------------------------------------------------- parameters
SEED = 20260101
RADIUS = 0.5
DT_P = 0.1                 # particle runs
DT_F = 0.2                 # field runs (diffusion stability, see below)
BOX_P = 200.0
BOX_F = 80.0
DEPTH = 6                  # 2^6 = 64 voxels per axis -> h = 1.25 um
H = BOX_F / 2 ** DEPTH
D_CHEM = 1.0               # um^2/s
K_DEG = 0.01               # 1/s  -> lambda = 10 um
LAMBDA = np.sqrt(D_CHEM / K_DEG)
S_RATE = 1.0               # quantity/s


def particle_spec(rate, threshold, max_secretions=1_000_000, box=BOX_P,
                  forms_bonds=0):
    return {
        "domain": {"size": [box, box, box]},
        "boundaries": {"x": "solid", "y": "solid", "z": "solid"},
        "constants": {"TIME_STEP": DT_P, "EPS_DEFAULT_DIAMETER": 0.5},
        "forces": [{"type": "friction", "constant": 2.0}],
        "species": [{"name": "cell",
                     "morphology": {"type": "sphere", "diameter": 2 * RADIUS},
                     "behaviours": [{"type": "eps_secretion",
                                     "growth_rate": rate,
                                     "deviation": 0.0,
                                     "volume_threshold": threshold,
                                     "max_secretions": max_secretions,
                                     "forms_bonds": forms_bonds}]}],
        "populations": [], "seed": SEED,
    }


def field_spec(box=BOX_F, depth=DEPTH, d_chem=D_CHEM, k_deg=K_DEG,
               dt=DT_F, rate=S_RATE):
    return {
        "domain": {"size": [box, box, box]},
        "boundaries": {"x": "solid", "y": "solid", "z": "solid"},
        "constants": {"TIME_STEP": dt},
        "chemicals": [{"name": "EPS", "diffusion": d_chem,
                       "degradation": k_deg}],
        "diffusion": {"type": "standard", "depth": depth},
        "forces": [{"type": "friction", "constant": 2.0}],
        "species": [{"name": "cell",
                     "morphology": {"type": "sphere", "diameter": 2 * RADIUS},
                     "behaviours": [{"type": "secretor",
                                     "chemical_id": "EPS",
                                     "rate": rate}]}],
        "populations": [], "seed": SEED,
    }


# ---------------------------------------------------------------- experiment A
def experiment_A(t_end=600.0, sample=5.0,
                 cases=((0.01, 0.25), (0.02, 0.25), (0.01, 0.1), (0.05, 0.5))):
    """Particle production rate, equation (1). One isolated cell."""
    print("\n  A. EPS particle production rate (one isolated cell)")
    rows, traces = [], {}
    for rate, thr in cases:
        w = load_world(particle_spec(rate, thr))
        w.spawn_at("cell", (0.0, 0.0, 0.0))
        ts, ns = [0.0], [0]
        for _ in range(int(t_end / sample)):
            w.run_until(w.time() + sample)
            ts.append(w.time()); ns.append(w.eps_count())
        ts, ns = np.array(ts), np.array(ns)
        slope = np.polyfit(ts, ns, 1)[0]
        cont = rate / thr                                  # continuum limit
        n_acc = int(thr / (rate * DT_P)) + 1
        pred = 1.0 / ((n_acc + 1) * DT_P)                  # equation (1)
        traces[(rate, thr)] = (ts, ns, pred, cont)
        rows.append([f"{rate:g}", f"{thr:g}", f"{slope:.6f}", f"{pred:.6f}",
                     f"{cont:.6f}", f"{vk.rel_err(slope, pred):.4f}",
                     f"{ns[-1]}"])
        print(f"    rate={rate:6g} vol/s  threshold={thr:4g}   "
              f"dN/dt {slope:.5f} /s   eq(1) {pred:.5f} "
              f"{vk.fmt_pct(vk.rel_err(slope, pred))}   "
              f"continuum g/V_c {cont:.5f} "
              f"{vk.fmt_pct(vk.rel_err(slope, cont))}   N={ns[-1]}")
    vk.write_csv(DATA / "A_particle_rate.csv",
                 ["growth_rate", "volume_threshold", "dNdt_measured",
                  "dNdt_discrete_eq1", "dNdt_continuum", "rel_error_vs_eq1",
                  "N_final"], rows)
    return traces, rows


# ---------------------------------------------------------------- experiment B
def experiment_B(rate=0.05, thr=0.25, t_end=1200.0,
                 caps=(0, 1, 5, 10, 50)):
    """The max_secretions cap, equation (2), and crowding."""
    print("\n  B. max_secretions cap and the crowding effect")
    rows = []
    for cap in caps:
        w = load_world(particle_spec(rate, thr, max_secretions=cap))
        w.spawn_at("cell", (0.0, 0.0, 0.0))
        w.run_until(t_end)
        n = w.eps_count()
        rows.append([f"{cap}", f"{n}", f"{cap + 1}",
                     "yes" if n == cap + 1 else "no"])
        print(f"    max_secretions={cap:3d}   particles placed {n:3d}   "
              f"cap+1 = {cap + 1:3d}   {'match' if n == cap+1 else 'MISMATCH'}")
    # crowding: an uncapped cell, long run, compare with equation (1)
    w = load_world(particle_spec(rate, thr))
    w.spawn_at("cell", (0.0, 0.0, 0.0))
    ts, ns = [0.0], [0]
    for _ in range(int(3000.0 / 10.0)):
        w.run_until(w.time() + 10.0)
        ts.append(w.time()); ns.append(w.eps_count())
    ts, ns = np.array(ts), np.array(ns)
    ideal = ts * rate / thr
    short = 100.0 * (ns[-1] - ideal[-1]) / ideal[-1]
    print(f"    crowding: after {ts[-1]:.0f} s, {ns[-1]} particles vs "
          f"{ideal[-1]:.0f} from eq (1)  ({short:+.1f}%)")
    vk.write_csv(DATA / "B_cap.csv",
                 ["max_secretions", "particles_placed", "cap_plus_one",
                  "matches_cap_plus_one"], rows)
    vk.write_csv(DATA / "B_crowding.csv",
                 ["time_s", "N_measured", "N_equation_1"],
                 [[f"{t:.1f}", f"{n}", f"{i:.2f}"]
                  for t, n, i in zip(ts, ns, ideal)])
    return rows, (ts, ns, ideal)


# ---------------------------------------------------------------- experiment C
def experiment_C(t_end=800.0, sample=5.0, n_cells=(1, 4, 16)):
    """Field mass balance, equation (3)."""
    print("\n  C. field total: dM/dt = n s - k M")
    rows, traces = [], {}
    rng = np.random.default_rng(3)
    for n in n_cells:
        w = load_world(field_spec())
        for _ in range(n):
            w.spawn_at("cell", tuple(float(v) for v in rng.uniform(-15, 15, 3)))
        ts, ms = [0.0], [w.total_extracellular("EPS")]
        for _ in range(int(t_end / sample)):
            w.run_until(w.time() + sample)
            ts.append(w.time()); ms.append(w.total_extracellular("EPS"))
        ts, ms = np.array(ts), np.array(ms)
        pred = (n * S_RATE / K_DEG) * (1.0 - np.exp(-K_DEG * ts))
        inf = n * S_RATE / K_DEG
        traces[n] = (ts, ms, pred, inf)
        rows.append([f"{n}", f"{ms[-1]:.4f}", f"{pred[-1]:.4f}", f"{inf:.4f}",
                     f"{vk.rel_err(ms[-1], pred[-1]):.4f}"])
        print(f"    n={n:3d} cells   M({t_end:.0f}s) {ms[-1]:9.4f}   "
              f"predicted {pred[-1]:9.4f}   "
              f"{vk.fmt_pct(vk.rel_err(ms[-1], pred[-1]))}   "
              f"steady state n*s/k = {inf:.1f}")
    vk.write_csv(DATA / "C_field_balance.csv",
                 ["n_cells", "M_final_measured", "M_final_predicted",
                  "M_steady_state", "rel_error"], rows)
    return traces, rows


# ---------------------------------------------------------------- experiment D
def experiment_D(t_end=1500.0, ks=(0.04, 0.0178, 0.01)):
    """Halo shape and the decay length lambda = sqrt(D/k), equation (4).

    The decay lengths are chosen so that h << lambda << box/4: the profile
    must be resolved by several voxels AND must decay well before the no-flux
    walls, which reflect and would otherwise lift the far field. lambda = 20 um
    in an 80 um box fails the second condition and reads ~20% low."""
    print("\n  D. steady-state halo: C(r) ~ exp(-r/lambda)/r")
    rows, traces = [], {}
    for k in ks:
        lam = np.sqrt(D_CHEM / k)
        w = load_world(field_spec(k_deg=k))
        w.spawn_at("cell", (0.0, 0.0, 0.0))
        w.run_until(t_end)
        # radial profile along +x, read at voxel centres
        r, c = [], []
        for i in range(1, 2 ** DEPTH // 2):
            x = (i + 0.5) * H
            val = w.extracellular_concentration("EPS", (x, 0.0, 0.0))
            if val > 0:
                r.append(x); c.append(val)
        r, c = np.array(r), np.array(c)
        keep = (r > 3 * H) & (r < BOX_F / 4)
        # log(r C) = const - r/lambda
        slope, icpt = np.polyfit(r[keep], np.log(r[keep] * c[keep]), 1)
        lam_meas = -1.0 / slope
        traces[k] = (r, c, lam, lam_meas, icpt)
        rows.append([f"{k:g}", f"{lam:.4f}", f"{lam_meas:.4f}",
                     f"{vk.rel_err(lam_meas, lam):.4f}"])
        print(f"    k={k:7g} /s   lambda measured {lam_meas:7.3f} um   "
              f"sqrt(D/k) = {lam:7.3f} um   "
              f"{vk.fmt_pct(vk.rel_err(lam_meas, lam))}")
    vk.write_csv(DATA / "D_halo.csv",
                 ["degradation_k", "lambda_predicted_um",
                  "lambda_measured_um", "rel_error"], rows)
    return traces, rows


# -------------------------------------------------------------------- figures
def fig_particles(A_traces, A_rows, B_rows, B_crowd):
    fig, ax = plt.subplots(1, 3, figsize=(16.5, 5.0))

    for i, ((rate, thr), (ts, ns, pred, cont)) in enumerate(sorted(A_traces.items())):
        col = vk.COLORS[i % len(vk.COLORS)]
        ax[0].plot(ts, ns, color=col, lw=1.2,
                   label=rf"$g$={rate:g}, $V_c$={thr:g}")
        ax[0].plot(ts, pred * ts, color=col, ls="--", lw=1.0)
    ax[0].set_xlabel("time (s)"); ax[0].set_ylabel("EPS particles")
    ax[0].set_title("A. particle production\n(dashed = $t/T_{cycle}$, eq 1)")
    ax[0].legend(frameon=False)

    caps = [int(r[0]) for r in B_rows]
    got = [int(r[1]) for r in B_rows]
    ax[1].plot(caps, [c + 1 for c in caps], "--", color=vk.PREDICTED,
               label="max_secretions + 1")
    ax[1].plot(caps, caps, ":", color="0.6", label="max_secretions")
    ax[1].plot(caps, got, "o", color=vk.MEASURED, label="measured")
    ax[1].set_xlabel("max_secretions"); ax[1].set_ylabel("particles placed")
    ax[1].set_title("B. the cap allows one\nmore than it names (eq 2)")
    ax[1].legend(frameon=False)

    ts, ns, ideal = B_crowd
    ax[2].plot(ts, ideal, "--", color=vk.PREDICTED, label="eq (1), no crowding")
    ax[2].plot(ts, ns, "-", color=vk.MEASURED, label="measured")
    ax[2].set_xlabel("time (s)"); ax[2].set_ylabel("EPS particles")
    ax[2].set_title("B. crowding: blocked spots\nare skipped, not retried later")
    ax[2].legend(frameon=False)

    fig.tight_layout()
    vk.save(fig, FIGS / "fig1_eps_particles")


def fig_field(C_traces, D_traces):
    fig, ax = plt.subplots(1, 3, figsize=(16.5, 5.0))

    for i, (n, (ts, ms, pred, inf)) in enumerate(sorted(C_traces.items())):
        col = vk.COLORS[i % len(vk.COLORS)]
        ax[0].plot(ts, ms, color=col, lw=1.3, label=f"{n} cell(s)")
        ax[0].plot(ts, pred, color=col, ls="--", lw=1.0)
        ax[0].axhline(inf, color=col, ls=":", lw=0.8)
    ax[0].set_xlabel("time (s)"); ax[0].set_ylabel("total EPS (quantity)")
    ax[0].set_title("C. field mass balance\n(dashed = eq 3, dotted = $ns/k$)")
    ax[0].legend(frameon=False)

    for i, (k, (r, c, lam, lam_meas, icpt)) in enumerate(sorted(D_traces.items())):
        col = vk.COLORS[i % len(vk.COLORS)]
        ax[1].semilogy(r, c, "o", ms=3, color=col,
                       label=rf"$k$={k:g}, $\lambda$={lam:.1f}")
        ax[1].semilogy(r, np.exp(icpt - r / lam_meas) / r, "-", color=col, lw=1.0)
    ax[1].set_xlabel(r"$r$ ($\mu$m)")
    ax[1].set_ylabel(r"$C(r)$")
    ax[1].set_title("D. halo profile\n(lines = fit to eq 4)")
    ax[1].legend(frameon=False)

    ks = sorted(D_traces)
    lam_p = [np.sqrt(D_CHEM / k) for k in ks]
    lam_m = [D_traces[k][3] for k in ks]
    ax[2].plot(lam_p, lam_p, "--", color=vk.PREDICTED, label=r"$\sqrt{D/k}$")
    ax[2].plot(lam_p, lam_m, "o", color=vk.MEASURED, label="measured")
    ax[2].set_xlabel(r"predicted $\lambda$ ($\mu$m)")
    ax[2].set_ylabel(r"measured $\lambda$ ($\mu$m)")
    ax[2].set_title("D. decay length")
    ax[2].legend(frameon=False)

    fig.tight_layout()
    vk.save(fig, FIGS / "fig2_eps_field")


def main():

    print("=" * 78)
    print("VALIDATION 6 - EPS (PARTICLES AND FIELD)")
    print("=" * 78)
    print(f"  particles: dt {DT_P} s, box {BOX_P} um, EPS diameter 0.5 um")
    print(f"  field:     dt {DT_F} s, box {BOX_F} um, 2^{DEPTH} voxels/axis "
          f"-> h = {H:g} um")
    print(f"             D {D_CHEM} um^2/s, k {K_DEG} /s -> lambda "
          f"{LAMBDA:.2f} um;  D dt/h^2 = {D_CHEM*DT_F/H**2:.3f} (limit 1/6)")

    A_traces, A_rows = experiment_A()
    B_rows, B_crowd = experiment_B()
    C_traces, C_rows = experiment_C()
    D_traces, D_rows = experiment_D()

    print("\n  writing figures ...")
    fig_particles(A_traces, A_rows, B_rows, B_crowd)
    fig_field(C_traces, D_traces)
    print(f"  figures -> {FIGS}")
    print(f"  data    -> {DATA}")


if __name__ == "__main__":
    main()
