# F02: Stokes drag

**Verdict: PASS (base, 10 of 10 checks).** The engine matches the exact discrete prediction to 10⁻¹³ or better. The fitted decay rates match −ln(q)/dt to 10⁻¹¹. Inverting the discrete map recovers γ/m ∝ r⁻² with slope −2.00000000.

**Modes.** This case runs in **base** only. `stokes` is a Java force. Updated mode refuses it, because its `dynamics` block already gives every sphere the drag 6πηr; validation U01 covers that. Outputs are in `data/base/` and `figures/base/`.

## Goal

Check that `stokes` drag is friction with γ = 6πηr, so that it scales with radius as Stokes' law says.

## System

`code/composite.yaml`: one sphere in a 20 µm periodic box with only Stokes drag. It starts at v₀ = (1, 0, 0) µm/s, with TIME_STEP 0.01 s, run for 3 s. `run_stokes.py` sweeps r ∈ {0.25, 0.5, 1} µm and η ∈ {0.01, 0.1}.

In base mode a sphere's mass is π·r³, not (4/3)·π·r³. Java computes `4/3` in integer arithmetic, which gives 1.

## Prediction

This is F01 with γ = 6πηr: v_n = v₀·qⁿ, with q = 1 − 6πηr·dt/m and m = π·r³.

- The rate fitted from ln v against t is exactly −ln(q)/dt.
- As dt → 0 it tends to γ/m = 6η/r².
- On a log–log plot against r, the fitted finite-dt rates do **not** have slope exactly −2. The finite-dt factor −ln(1 − x)/x, with x = γdt/m ∝ 1/r², differs between radii. The discrete formula gives slopes −2.0033 (η = 0.01) and −2.0339 (η = 0.1). The check compares the fitted slope with these values.
- Inverting the discrete map exactly, γ/m = (1 − e^{−rate·dt})/dt, recovers the continuous rate. Its slope is exactly −2. This is the second slope check.

## Measurement

A least-squares line through ln v(t), using only samples with v > 10⁻⁶·v₀. The velocity is recomputed as Δx/dt, so it carries a rounding error of about 2·10⁻¹⁶·|x|/dt ≈ 10⁻¹⁴ µm/s. Points near that floor would bias the fit.

## Results (base)

| η | r (µm) | m = π·r³ | Max error vs discrete (/ v₀) | Fitted rate (1/s) | Discrete −ln q/dt | Rate rel. error | Continuous 6η/r² |
|---|---|---|---|---|---|---|---|
| 0.01 | 0.25 | 0.0491 | 3.6e-14 | 0.964638 | 0.964638 | 7e-14 | 0.96 |
| 0.01 | 0.5 | 0.3927 | 1.7e-13 | 0.240288 | 0.240288 | 4e-13 | 0.24 |
| 0.01 | 1.0 | 3.1416 | 2.3e-13 | 0.060018 | 0.060018 | 2e-12 | 0.06 |
| 0.1 | 0.25 | 0.0491 | 1.8e-15 | 10.092592 | 10.092592 | 1e-11 | 9.6 |
| 0.1 | 0.5 | 0.3927 | 2.2e-14 | 2.429269 | 2.429269 | 2e-12 | 2.4 |
| 0.1 | 1.0 | 3.1416 | 8.5e-14 | 0.601807 | 0.601807 | 4e-14 | 0.6 |

Log–log slopes against r:

| η | Fitted rates | Discrete prediction | Recovered γ/m |
|---|---|---|---|
| 0.01 | −2.00325994 | −2.00325994 | −2.00000000 |
| 0.1 | −2.03392573 | −2.03392573 | −2.00000000 |

The engine mass equals π·r³ in every run. See `figures/base/stokes_rates.svg` (engine rates, the continuous 6η/r², and the discrete −ln(q)/dt) and `data/base/stokes_summary.csv`.

## What was wrong before, and why

After the switch to the Java mass π·r³ this case failed 4 checks. Two causes, neither in the engine:

1. **The slope check used the wrong mass.** It rescaled each fitted rate with a first-order correction computed from (4/3)·π·r³. With the base mass that correction is wrong, which left slopes of −2.0008 and −2.0088. The check now compares like with like: fitted slope against the discrete prediction's slope, and the exactly inverted γ/m against −2.
2. **One rate was 3·10⁻⁶ off its own prediction (η = 0.1, r = 0.25).** With the lighter base mass, γdt/m = 0.096 and v falls to 7·10⁻¹⁴ in 3 s. The old fit kept every sample above 10⁻¹², so its last points were at the rounding floor of Δx/dt, with relative errors near 10⁻³. That bent the fitted line. With the cut at 10⁻⁶ the same run agrees to 10⁻¹¹. With the old (4/3)·π·r³ mass, v never got that small, so the problem did not show.

No tolerance was loosened.

## Conclusion

`stokes` is exactly friction with γ = 6πηr, using each node's own radius. In base mode the rate is 6η/r² (mass π·r³). The fitted rate exceeds this only by the finite-dt factor −ln(1 − x)/x with x = γdt/m. That is 5 % for the smallest sphere at η = 0.1 (x = 0.096), the same timestep effect as in F01.
