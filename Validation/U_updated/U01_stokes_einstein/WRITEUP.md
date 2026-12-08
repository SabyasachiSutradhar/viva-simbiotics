# U01: Stokes-Einstein diffusion of free spheres

**Verdict (updated mode): PASS, 11 of 11 checks.** Every D lies within 1.6 standard errors of kT/(6πηr). The log-log slope against radius is −1.0031 ± 0.0020. D rises linearly with temperature, with the right slope and no offset.

## Goal

Check that the updated (overdamped Langevin) dynamics give a free sphere the Stokes-Einstein diffusion coefficient D = kT/(6πηr). D should fall as 1/r and rise linearly with absolute temperature. This case runs in updated mode only, because the base model has no temperature or viscosity. A01 covers base diffusion.

## System

`code/composite.yaml`:
- 2000 non-interacting spheres in a 400 µm box with inactive (open) walls. They start uniformly in the central 100 µm cube.
- No forces. The dynamics block supplies the drag and the noise: water, η = 10⁻³ pN s/µm².
- TIME_STEP 0.1 s, 20 s per run, positions every 1 s. The RMS displacement is at most 10 µm, so no cell reaches a wall. The script checks that the population stays at 2000.
- (a) r = 0.25, 0.5, 1, 2, 3 µm at T = 298.15 K.
- (b) r = 1 µm at T = 278, 298, 318 K.

## Prediction

With no force, each step a node moves by an independent Gaussian with variance 2kT·dt/γ per axis, where γ = 6πηr. A displacement over any interval τ is therefore Gaussian with variance 2Dτ, where D = kT/(6πηr). This holds exactly, for any dt. So:
- log D against log r has slope −1.
- D/T = k_B/(6πηr) is constant: D is a line through the origin in T.

## Method

- Each recorded 1 s interval, of each cell, on each axis, is one independent sample. That gives N = 120000 samples per run.
- D = mean(dx²)/(2τ). Its standard error is D·√(2/N).
- (a) A weighted least-squares fit of log D on log r gives the exponent and its standard error.
- (b) A weighted fit of D on T, with a free intercept, gives the slope and the intercept.
- Pass: every D within 3 s.e.; the exponent within 3 s.e. of −1; the slope within 3 s.e. of k_B/(6πηr); the intercept within 3 s.e. of 0.

## Results (updated)

| Sweep | r (µm) | T (K) | D predicted (µm²/s) | D measured ± s.e. | z |
|---|---|---|---|---|---|
| radius | 0.25 | 298.15 | 0.87353 | 0.87686 ± 0.00358 | +0.93 |
| radius | 0.5 | 298.15 | 0.43676 | 0.43564 ± 0.00178 | −0.63 |
| radius | 1 | 298.15 | 0.21838 | 0.21907 ± 0.00089 | +0.77 |
| radius | 2 | 298.15 | 0.10919 | 0.10891 ± 0.00044 | −0.63 |
| radius | 3 | 298.15 | 0.07279 | 0.07233 ± 0.00030 | −1.57 |
| temperature | 1 | 278 | 0.20362 | 0.20387 ± 0.00083 | +0.29 |
| temperature | 1 | 298 | 0.21827 | 0.21919 ± 0.00089 | +1.02 |
| temperature | 1 | 318 | 0.23292 | 0.23300 ± 0.00095 | +0.09 |

- Exponent of D(r): −1.0031 ± 0.0020 (z = −1.52).
- dD/dT = 7.301·10⁻⁴ ± 0.32·10⁻⁴ µm²/(s K), against k_B/(6πηr) = 7.325·10⁻⁴ (z = −0.07).
- Intercept at T = 0: +0.0011 ± 0.0093 µm²/s (z = +0.12).
- Run time about 5 s.

Figure `figures/updated/stokes_einstein.svg`: (a) D against r on log axes, with the Stokes-Einstein line; (b) D against T, with the line k_BT/(6πηr). Data: `data/updated/stokes_einstein_D.csv` and `stokes_einstein_fits.csv`.

## Conclusion

The updated dynamics give free spheres the Stokes-Einstein diffusion coefficient at the 0.4 % level. The size and temperature dependence are both correct. Drag and thermal noise are consistent (fluctuation-dissipation) for spheres.
