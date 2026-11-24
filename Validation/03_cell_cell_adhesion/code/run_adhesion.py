"""VALIDATION 3 - CELL-CELL ADHESION
===========================================================================

GOAL
----
Verify the three separable parts of specific cell-cell adhesion in the port:
when a bond forms, where a bond holds two cells, and when a bond breaks.
Then show the population-level behaviour those rules produce (aggregation),
which is the quantity the paper reports.

WHAT IS BEING ISOLATED
----------------------
Spherical cells carrying one adhesin site each, with one specific interaction
between them. Growth, division, chemistry and motility are all off. Each
experiment below adds exactly one ingredient to the previous one.

THE RULES BEING TESTED (adhesion.rs, interactions.rs)
-----------------------------------------------------
  Contact     `Ctx::contacts` counts a neighbour only when the centres are
              STRICTLY closer than r_a + r_b, so two cells placed exactly
              touching never bond. Every experiment below therefore starts the
              pair slightly overlapping (OVERLAP um) and switches cell-cell
              collisions OFF, so nothing pushes them back out of contact. This
              is itself a validated property of the implementation.

  Formation   Two touching cells whose sites match bond with probability
                  p = local_factor * rate * dt
              per cell, per timestep. Independent trials at every step make
              the waiting time until bonding exponential:
                  P(unbonded at t) = exp(-lambda t),  lambda = local_factor*rate
              NOTE both partners test independently each step, so the
              observed rate for a PAIR is 2*lambda unless only one of them
              carries the behaviour.

  Rest length A bond is a spring whose natural length is
                  rest = (r_a + r_b) * (1 + spring_offset)
              so a bonded, otherwise force-free pair settles at exactly that
              centre-to-centre separation.

  Breaking    extension = |p_a - p_b| - rest, and the bond dies when
                  extension > rest * extension_percentage
              i.e. at a separation of rest * (1 + extension_percentage).

EXPERIMENTS
-----------
  A. Formation kinetics. Many isolated pairs are placed just in contact and
     held there (no Brownian motion); the time of first bond is recorded for
     each. Compare the survival curve of unbonded pairs with exp(-lambda t)
     and the fitted rate with the configured one. Repeated for several rates.

  B. Rest length. One bonded pair is started compressed and then stretched;
     the equilibrium separation is compared with (r_a+r_b)(1+spring_offset),
     scanned over spring_offset.

  C. Break threshold. A bonded pair is pulled apart at constant speed by
     moving one partner; the separation at which the bond dies is compared
     with rest*(1+extension_percentage), scanned over extension_percentage.

  D. Aggregation. Many cells with Brownian motion and adhesion; the
     aggregate-size distribution is measured as a function of the bond rate.
     This is the emergent counterpart of Figure 6 in Naylor et al. (2017),
     where aggregation fails below a threshold interaction strength because
     Brownian motion separates cells before they bond.

OUTPUTS
-------
  data/A_formation_times.csv, data/A_rate_fit.csv
  data/B_rest_length.csv
  data/C_break_threshold.csv
  data/D_aggregation.csv
  figures/fig1_formation_kinetics.svg
  figures/fig2_rest_and_break.svg
  figures/fig3_aggregation.svg

Run:  python Validation/03_cell_cell_adhesion/code/run_adhesion.py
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

RADIUS = 1.0
DT = 0.02
SEED = 1
# centres this far apart: strictly inside r_a+r_b = 2R, so they count as touching
OVERLAP = 1.90


def spec(rate, *, spring_constant=40.0, spring_offset=0.1, extension_pct=0.5,
         brownian=0.0, friction=2.0, box=200.0, collisions=True, local_factor=1.0,
         max_cell_bonds=10):
    forces = [{"type": "interactions"}, {"type": "friction", "constant": friction}]
    if collisions:
        forces.insert(0, {"type": "collisions_complete"})
    if brownian:
        forces.append({"type": "brownian", "constant": brownian})
    return {
        "domain": {"size": [box, box, box]},
        "boundaries": {"x": "solid", "y": "solid", "z": "solid"},
        "constants": {"TIME_STEP": DT, "SPACE_BETWEEN_CELLS": 0.5},
        "forces": forces,
        "interaction_mechanisms": [{"mechanism_id": "m",
                                    "spring_constant": spring_constant,
                                    "spring_offset": spring_offset,
                                    "extension_percentage": extension_pct,
                                    "rate": rate}],
        "interactions": [{"interaction_id": "i", "partner_a": "ad",
                          "partner_b": "ad", "mechanism_id": "m"}],
        "species": [{"name": "cell",
                     "morphology": {"type": "sphere", "diameter": 2 * RADIUS},
                     "behaviours": [{"type": "cell_adhesion",
                                     "sites": [{"site_id": "ad"}],
                                     "local_factor": local_factor,
                                     "max_cell_bonds": max_cell_bonds}]}],
        "populations": [], "seed": SEED,
    }


# ---------------------------------------------------------------- experiment A
def experiment_A(rates=(0.5, 1.0, 2.0), n_pairs=300, t_end=12.0):
    """Pairs held in contact; when does the first bond appear?

    The pairs are spread far apart in one box so they never interact with one
    another; with no Brownian motion and no net force they stay in contact,
    so every pair is an independent Bernoulli trial at every timestep."""
    out = {}
    rows = []
    for rate in rates:
        w = load_world(spec(rate, brownian=0.0, collisions=False, box=400.0))
        gap = 6.0
        n_side = int(np.ceil(n_pairs ** (1 / 2)))
        placed = 0
        pair_nodes = []
        for i in range(n_side):
            for j in range(n_side):
                if placed >= n_pairs:
                    break
                x = -180 + i * gap
                y = -180 + j * gap
                # slightly overlapping so `contacts` sees them; with
                # collisions off nothing pushes them apart again
                a = w.spawn_at("cell", (float(x), float(y), -OVERLAP / 2))
                b = w.spawn_at("cell", (float(x), float(y), +OVERLAP / 2))
                pair_nodes.append((a, b))
                placed += 1
        bonded_at = np.full(n_pairs, np.nan)
        n_steps = int(t_end / DT)
        sample = max(1, n_steps // 400)
        for s in range(n_steps):
            w.run_steps(1)
            if s % sample:
                continue
            seen = {(min(a, b), max(a, b)) for a, b, k in w.bonds()
                    if b is not None and k != "spine"}
            for idx, (a, b) in enumerate(pair_nodes):
                if np.isnan(bonded_at[idx]) and (min(a, b), max(a, b)) in seen:
                    bonded_at[idx] = w.time()
        out[rate] = bonded_at
        for idx, t in enumerate(bonded_at):
            rows.append([f"{rate:g}", idx, "" if np.isnan(t) else f"{t:.3f}"])
        frac = np.mean(~np.isnan(bonded_at))
        # MLE of the exponential rate from (possibly censored) waiting times
        obs = bonded_at[~np.isnan(bonded_at)]
        total_time = obs.sum() + np.isnan(bonded_at).sum() * t_end
        lam = len(obs) / total_time if total_time > 0 else np.nan
        print(f"    rate={rate:4g} /s   bonded {frac:5.1%}   "
              f"fitted lambda = {lam:.3f} /s   configured = {rate:g}   "
              f"ratio = {lam/rate:.2f}")
    vk.write_csv(DATA / "A_formation_times.csv",
                 ["configured_rate_per_s", "pair", "first_bond_time_s"], rows)
    return out


# ---------------------------------------------------------------- experiment B
def experiment_B(offsets=(0.0, 0.05, 0.1, 0.2, 0.3), t_end=60.0):
    """A bonded pair relaxes to rest = (r_a+r_b)(1+spring_offset)."""
    rows = []
    for off in offsets:
        w = load_world(spec(50.0, spring_offset=off, brownian=0.0, box=100.0,
                            collisions=False))
        a = w.spawn_at("cell", (0.0, 0.0, -OVERLAP / 2))
        b = w.spawn_at("cell", (0.0, 0.0, +OVERLAP / 2))
        w.run_until(t_end)
        p = np.array(w.positions())
        sep = float(np.linalg.norm(p[0] - p[1]))
        pred = 2 * RADIUS * (1 + off)
        rows.append([f"{off:g}", f"{sep:.5f}", f"{pred:.5f}",
                     f"{vk.rel_err(sep, pred):.5f}", w.bond_count()])
        print(f"    spring_offset={off:4g}   separation {sep:7.4f} um   "
              f"predicted {pred:7.4f}   {vk.fmt_pct(vk.rel_err(sep, pred))}   "
              f"bonds={w.bond_count()}")
    vk.write_csv(DATA / "B_rest_length.csv",
                 ["spring_offset", "separation_um", "predicted_um", "rel_error",
                  "bonds"], rows)
    return rows


# ---------------------------------------------------------------- experiment C
def experiment_C(ext_pcts=(0.2, 0.3, 0.5, 0.8), pull_speed=0.5, offset=0.1,
                 spring_constant=20.0):
    """Pull a bonded pair apart; the bond must die at rest*(1+extension_pct).

    BOTH partners are velocity-clamped every step: one held at rest, the other
    driven outwards at `pull_speed`. Clamping only the puller does not work -
    the spring simply drags the free partner along and the extension stalls at
    the value where drag balances the spring,
        e_stall = c * v / k
    which for the first attempt here (v=1, c=2, k=20) was 0.1 um, far below the
    break threshold, so the bond never died. With both clamped the separation
    grows by exactly dt*pull_speed per step and the break point is resolved to
    that increment."""
    rows = []
    for ep in ext_pcts:
        w = load_world(spec(50.0, spring_offset=offset, extension_pct=ep,
                            spring_constant=spring_constant,
                            brownian=0.0, box=200.0, collisions=False))
        a = w.spawn_at("cell", (0.0, 0.0, -OVERLAP / 2))
        b = w.spawn_at("cell", (0.0, 0.0, +OVERLAP / 2))
        w.run_until(5.0)                      # let the bond form and settle
        assert w.bond_count() >= 1, "no bond formed"
        rest = 2 * RADIUS * (1 + offset)
        pred = rest * (1 + ep)
        broke_at = np.nan
        prev_sep = None
        for _ in range(20000):
            w.set_velocity(a, (0.0, 0.0, 0.0))        # hold one end
            w.set_velocity(b, (0.0, 0.0, pull_speed))  # pull the other
            w.run_steps(1)
            p = np.array(w.positions())
            sep = float(np.linalg.norm(p[0] - p[1]))
            if w.bond_count() == 0:
                broke_at = prev_sep if prev_sep is not None else sep
                break
            prev_sep = sep
        rows.append([f"{ep:g}", f"{broke_at:.5f}", f"{pred:.5f}",
                     f"{vk.rel_err(broke_at, pred):.5f}", f"{DT*pull_speed:.4f}"])
        print(f"    extension_pct={ep:4g}   broke at {broke_at:7.4f} um   "
              f"predicted {pred:7.4f}   {vk.fmt_pct(vk.rel_err(broke_at, pred))}"
              f"   (resolution {DT*pull_speed:.3f} um)")
    vk.write_csv(DATA / "C_break_threshold.csv",
                 ["extension_percentage", "break_separation_um", "predicted_um",
                  "rel_error", "resolution_um"], rows)
    return rows


# ---------------------------------------------------------------- experiment D
def experiment_D(rates=(0.0, 0.02, 0.05, 0.1, 0.3, 1.0), n_cells=250,
                 brownian=2.0, t_end=600.0, box=40.0):
    """Aggregation: how large do clusters get as the bond rate rises?"""
    rows = []
    curves = {}
    for rate in rates:
        w = load_world(spec(rate, brownian=brownian, box=box, friction=2.0,
                            spring_constant=40.0))
        g = np.random.default_rng(3)
        half = box / 2 - 2
        for _ in range(n_cells):
            w.spawn_at("cell", tuple(float(v) for v in g.uniform(-half, half, 3)))
        ts, mean_size, largest = [], [], []
        n = 40
        for k in range(n + 1):
            if k:
                w.run_until(w.time() + t_end / n)
            sizes = w.aggregate_sizes()
            # aggregate_sizes lists multi-cell clusters; singletons are the rest
            n_in = int(sum(sizes))
            all_sizes = list(sizes) + [1] * (w.population() - n_in)
            ts.append(w.time())
            mean_size.append(float(np.mean(all_sizes)))
            largest.append(int(max(all_sizes)))
        curves[rate] = (np.array(ts), np.array(mean_size), np.array(largest))
        rows += [[f"{rate:g}", f"{t:.1f}", f"{m:.4f}", l]
                 for t, m, l in zip(ts, mean_size, largest)]
        print(f"    rate={rate:4g} /s   bonds={w.bond_count():4d}   "
              f"mean aggregate {mean_size[-1]:5.2f} cells   largest {largest[-1]:3d}")
    vk.write_csv(DATA / "D_aggregation.csv",
                 ["bond_rate_per_s", "time_s", "mean_aggregate_cells",
                  "largest_aggregate_cells"], rows)
    return curves


# ---------------------------------------------------------------- figures
def fig_formation(A, rates):
    fig, ax = plt.subplots(1, 2, figsize=(11.2, 4.5))
    fitted = []
    for i, rate in enumerate(rates):
        t = A[rate]
        tmax = np.nanmax(t) if np.isfinite(t).any() else 1.0
        grid = np.linspace(0, tmax, 200)
        surv = [(np.isnan(t) | (t > g)).mean() for g in grid]
        ax[0].plot(grid, surv, color=vk.COLORS[i], label=f"rate = {rate:g} /s")
        ax[0].plot(grid, np.exp(-rate * grid), "--", color=vk.COLORS[i], lw=0.9)
        obs = t[~np.isnan(t)]
        tot = obs.sum() + np.isnan(t).sum() * np.nanmax(t)
        fitted.append(len(obs) / tot if tot else np.nan)
    ax[0].set_yscale("log"); ax[0].set_ylim(1e-3, 1.4)
    ax[0].set_xlabel("time (s)"); ax[0].set_ylabel("fraction still unbonded")
    ax[0].set_title("(a) formation is a Poisson process\n(dashed: $e^{-\\lambda t}$)")
    ax[0].legend()

    ax[1].plot(rates, fitted, "o", color=vk.MEASURED, label="fitted $\\lambda$")
    lim = [0, max(rates) * 1.15]
    ax[1].plot(lim, lim, "--", color=vk.PREDICTED, label="configured rate")
    ax[1].set_xlabel("configured rate (1/s)"); ax[1].set_ylabel("fitted $\\lambda$ (1/s)")
    ax[1].set_title("(b) fitted vs configured")
    ax[1].legend()
    fig.suptitle("Figure 1  Bond formation kinetics", y=1.04)
    fig.tight_layout()
    return vk.save(fig, FIGS / "fig1_formation_kinetics")


def fig_rest_break(B, C):
    fig, ax = plt.subplots(1, 2, figsize=(11.2, 4.4))
    off = [float(r[0]) for r in B]; sep = [float(r[1]) for r in B]; pr = [float(r[2]) for r in B]
    ax[0].plot(off, sep, "o", color=vk.MEASURED, label="measured")
    ax[0].plot(off, pr, "--", color=vk.PREDICTED, label=r"$(r_a+r_b)(1+\mathrm{offset})$")
    ax[0].set_xlabel("spring_offset"); ax[0].set_ylabel(r"equilibrium separation ($\mu$m)")
    ax[0].set_title("(a) bond rest length"); ax[0].legend()

    ep = [float(r[0]) for r in C]; br = [float(r[1]) for r in C]; pc = [float(r[2]) for r in C]
    ax[1].plot(ep, br, "o", color=vk.MEASURED, label="measured")
    ax[1].plot(ep, pc, "--", color=vk.PREDICTED,
               label=r"$\mathrm{rest}\,(1+\mathrm{ext\_pct})$")
    ax[1].set_xlabel("extension_percentage")
    ax[1].set_ylabel(r"separation at break ($\mu$m)")
    ax[1].set_title("(b) break threshold"); ax[1].legend()
    fig.suptitle("Figure 2  Bond mechanics", y=1.04)
    fig.tight_layout()
    return vk.save(fig, FIGS / "fig2_rest_and_break")


def fig_aggregation(curves):
    rates = sorted(curves)
    fig, ax = plt.subplots(1, 2, figsize=(11.2, 4.4))
    for i, r in enumerate(rates):
        t, m, l = curves[r]
        ax[0].plot(t, m, color=vk.COLORS[i % len(vk.COLORS)], label=f"{r:g}")
    ax[0].set_xlabel("time (s)"); ax[0].set_ylabel("mean aggregate size (cells)")
    ax[0].set_title("(a) aggregation over time"); ax[0].legend(title="bond rate (1/s)")
    final_m = [curves[r][1][-1] for r in rates]
    final_l = [curves[r][2][-1] for r in rates]
    ax[1].semilogx(np.maximum(rates, 1e-3), final_m, "o-", color=vk.MEASURED,
                   label="mean")
    ax[1].semilogx(np.maximum(rates, 1e-3), final_l, "s--", color=vk.PREDICTED,
                   label="largest")
    ax[1].set_xlabel("bond rate (1/s)"); ax[1].set_ylabel("aggregate size at end (cells)")
    ax[1].set_title("(b) a threshold in bond rate"); ax[1].legend()
    fig.suptitle("Figure 3  Emergent aggregation (cf. Naylor et al. 2017, Fig. 6)", y=1.04)
    fig.tight_layout()
    return vk.save(fig, FIGS / "fig3_aggregation")


def main():
    print(vk.banner("VALIDATION 3 - CELL-CELL ADHESION"))
    print(f"  r = {RADIUS} um, dt = {DT} s\n")

    print("  A. formation kinetics (pairs held in contact)")
    rates = (0.5, 1.0, 2.0)
    A = experiment_A(rates)
    print("\n  B. bond rest length")
    Bres = experiment_B()
    print("\n  C. break threshold")
    Cres = experiment_C()
    print("\n  D. aggregation")
    D = experiment_D()

    print("\n  writing figures ...")
    fig_formation(A, rates); fig_rest_break(Bres, Cres); fig_aggregation(D)
    print(f"  figures -> {FIGS}\n  data    -> {DATA}")


if __name__ == "__main__":
    main()
