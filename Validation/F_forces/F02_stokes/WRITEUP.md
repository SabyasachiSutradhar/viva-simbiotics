# F02: Stokes drag

**Verdict: PASS.** The engine matches the exact discrete prediction to 10⁻¹³ or better, and the decay rate scales as r⁻² to 10⁻⁷.

## Goal

Check that `stokes` drag is friction with γ = 6πηr, so that it scales with radius as Stokes' law says.

## System

`code/composite.yaml`: one sphere in a 20 µm periodic box with only Stokes drag. It starts at v₀ = (1, 0, 0) µm/s, with TIME_STEP 0.01 s, run for 3 s. `run_stokes.py` sweeps r ∈ {0.25, 0.5, 1} µm and η ∈ {0.01, 0.1}.

## Prediction

This is F01 with γ = 6πηr: v_n = v₀qⁿ with q = 1 − 6πηr·dt/m. The fitted decay rate is −ln(q)/dt, which tends to 6πηr/m = 9η/(2r²) for a density-1 sphere (m = 4/3·πr³).

## Results

| η | r (µm) | Max error vs discrete (/ v₀) | Fitted rate (1/s) | Discrete −ln q/dt | Continuous 9η/2r² |
|---|---|---|---|---|---|
| 0.01 | 0.25 | 5.6e-14 | 0.722605 | 0.722605 | 0.72 |
| 0.01 | 0.5 | 1.4e-13 | 0.180162 | 0.180162 | 0.18 |
| 0.01 | 1.0 | 1.8e-13 | 0.045010 | 0.045010 | 0.045 |
| 0.1 | 0.25 | 5.3e-15 | 7.472355 | 7.472355 | 7.2 |
| 0.1 | 0.5 | 3.3e-14 | 1.816397 | 1.816397 | 1.8 |
| 0.1 | 1.0 | 6.7e-14 | 0.451016 | 0.451016 | 0.45 |

The log–log slope of γ/m against r is −2.00000000 for η = 0.01 and −2.00000007 for η = 0.1 (predicted −2). See `figures/stokes_rates.svg` and `data/stokes_summary.csv`.

## Conclusion

`stokes` is exactly friction with γ = 6πηr, using each node's own radius. The fitted rate exceeds the continuous 9η/(2r²) only by the finite-dt factor −ln(1 − x)/x with x = γdt/m. That is 4% for the smallest, fastest-decaying sphere at η = 0.1 (γdt/m = 0.072), the same timestep effect as in F01.
