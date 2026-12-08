# F04: random-walk force

**Verdict: PASS (base).** All five conditions are within 1.3 standard errors of the prediction, including the dependence on the timestep.

**Modes.** This case runs in **base** only. The `random_walk` force is refused in updated mode, where thermal motion comes from the `dynamics` block (validation U01). Outputs are in `data/base/` and `figures/base/`. In base a sphere's mass is π·r³ = 0.393 (Java's integer 4/3 is 1). D does not depend on the mass, so the prediction is unchanged.

## Goal

Measure the long-time diffusion coefficient produced by the `random_walk` *force*, and check how it depends on the kick rate and the timestep. This is a different thing from the `random_walk` motility behaviour, which validation A05 covers.

## System

`code/composite.yaml`: 400 spheres (r = 0.5 µm) with no contact force, placed at random in a 400 µm box with open walls, so positions never wrap. Forces are `random_walk` (B = 1, rate) and `friction` (γ = 2). Each run is 300 s, recorded every 1 s. `run_random_walk.py` runs (rate, dt) ∈ {(1, 0.01), (10, 0.01), (100, 0.01), (10, 0.005), (10, 0.02)}.

## Prediction (from the implementation)

On each step, with probability p = rate·dt (capped at 1), a node receives a force whose components are each uniform on ±B/√dt (`forces.rs`, `rng.rs`). Otherwise it receives nothing. So the per-axis force variance is p·B²/(3dt). Under friction, that variance gives D = dt·var/(2γ²) (derived in validation A01). Therefore

  **D = p·B²/(6γ²) = rate·dt·B²/(6γ²)**,

which is the Brownian value scaled by the kick probability. At rate·dt = 1 it equals `brownian` with the same constant.

## Measurement

For each cell, take the time-averaged MSD at lags of 5–50 s (well beyond the momentum relaxation time m/γ = 0.20 s) and fit it with a free intercept. That gives D per cell, then the mean and standard error over the 400 cells.

## Results (base)

| Rate (1/s) | dt (s) | p = rate·dt | D predicted (µm²/s) | D measured | Standard errors off |
|---|---|---|---|---|---|
| 1 | 0.01 | 0.01 | 4.167e-4 | 4.083e-4 ± 0.07e-4 | −1.24 |
| 10 | 0.01 | 0.1 | 4.167e-3 | 4.245e-3 ± 0.07e-3 | +1.16 |
| 100 | 0.01 | 1.0 | 4.167e-2 | 4.112e-2 ± 0.07e-2 | −0.82 |
| 10 | 0.005 | 0.05 | 2.083e-3 | 2.086e-3 ± 0.03e-3 | +0.07 |
| 10 | 0.02 | 0.2 | 8.333e-3 | 8.410e-3 ± 0.14e-3 | +0.54 |

`figures/base/random_walk_D.svg`: left, the mean MSD against 6·D_pred·t; right, D against the kick probability. Data: `data/base/random_walk_summary.csv` and `data/base/random_walk_msd.csv`.

## Conclusion

The `random_walk` force is a Brownian force switched on with probability rate·dt per step, and it diffuses exactly as predicted. **Its diffusion coefficient is proportional to the timestep.** At a fixed `rate`, halving dt halves D (rows 4, 2 and 5). The kicks get stronger as 1/√dt but rarer as dt, so their effect doesn't converge as dt → 0. A model using this force is therefore tied to the timestep it was tuned at. If you change TIME_STEP, rescale `rate` by the inverse to keep the same motion, or use `brownian`, whose D = B²/(6γ²) doesn't depend on dt.
