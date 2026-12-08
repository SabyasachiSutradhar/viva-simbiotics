# U03: Sedimentation equilibrium above a floor

**Verdict (updated mode): PASS, 4 of 4 checks.** The fitted sedimentation length matches kT/(Δρ V g) within 0.6 standard errors for both densities. The profile is stationary over the sampling window.

## Goal

Check that buoyant weight and thermal noise in the updated dynamics together give the Boltzmann (barometric) height profile exp(−z/l) of non-interacting spheres above a solid floor. Here l = kT/(Δρ V g), and z is the height of the centre above floor contact. Updated mode only.

## System

`code/composite.yaml`, edited per density:
- 2000 non-interacting spheres, r = 1 µm (V = 4.19 µm³).
- x and z periodic (100 µm). A solid floor at y_min, and a solid ceiling 15 l above it.
- No forces. Dynamics: water η = 10⁻³ pN s/µm², T = 298.15 K, g = 9.81 m/s².
- Δρ = 25 and 50 kg/m³, which give l = 4.01 and 2.00 µm.
- Every cell starts at z₀ = 2l, twice the equilibrium mean, so the approach to equilibrium is visible.
- TIME_STEP is set so that the per-step noise √(2D·dt) is 0.05 l.
- Equilibrate for 12 l²/D, then sample every 0.25 l²/D for another 12 l²/D. Here l²/D = 73.5 s and 18.4 s.

## Prediction

- In the bulk a cell drifts down at v = F/γ, with F = Δρ V g·10⁻⁶ pN, and diffuses with D = kT/γ. The stationary density is p(z) = exp(−z/l)/l, with l = D/v = kT/F.
- The same holds exactly for the engine's discrete Euler chain in the bulk. The density exp(−z/l′) is stationary under z → z − v·dt + N(0, 2D·dt) only if E[exp(ξ/l′)] = 1, that is −v·dt/l′ + D·dt/l′² = 0, which gives l′ = l.
- The solid floor clamps a node to contact. That perturbs the density only within a few noise steps (0.05 l) of the floor. The fit therefore uses only heights above z_c = 0.5 l. There the exponential is memoryless, so E[z − z_c | z > z_c] = l.
- **Equilibration time.** The slowest relaxation of the barometric problem is the edge of the continuous spectrum of the Smoluchowski operator, at rate v²/(4D) = D/(4l²). Deviations therefore decay on a time scale of 4 l²/D. Equilibrating for 12 l²/D gives three such times. In practice the mean height has settled by about 5 l²/D (figure, a).

## Method

- l̂ = the mean of (z − z_c) over all samples with z > z_c in the sampling window.
- The cells are independent, so the s.e. is the spread of l̂ over 40 groups of 50 cells, divided by √40.
- Stationarity check: the mean heights of the first and second halves of the window must agree within 3 s.e.
- A log-histogram fit is also reported, but it is not a pass criterion.

## Results (updated)

| Δρ (kg/m³) | l predicted (µm) | dt (s) | l̂ ± s.e. (µm) | z | Histogram fit (µm) | Half-window mean difference (µm) |
|---|---|---|---|---|---|---|
| 25 | 4.0070 | 0.0919 | 4.0357 ± 0.0531 | +0.54 | 4.047 | −0.006 ± 0.067 |
| 50 | 2.0035 | 0.0230 | 1.9959 ± 0.0345 | −0.22 | 1.994 | −0.041 ± 0.037 |

- **Floor contact.** About 3.5 % of the samples sit exactly at floor contact (z = 0). This is the hard clamp of the solid boundary, which collects the probability that would have crossed the floor. It is visible as the raised first bin in figure (b). It does not affect heights above about 0.1 l, and it is why the fit starts at 0.5 l.
- Run time about 20 s.

Figure `figures/updated/sedimentation.svg`: (a) the mean height ⟨z⟩/l against tD/l², relaxing from 2 to 1 (grey band: sampling window); (b) the equilibrium height density against exp(−z/l), for both densities on scaled axes. Data: `data/updated/sedimentation_summary.csv`, `sedimentation_profile.csv` and `sedimentation_mean_height.csv`.

## Conclusion

Buoyant weight and thermal noise in the updated dynamics produce the correct barometric profile, with the predicted sedimentation length, at the 1-2 % level. The solid floor works as a clamp, which puts a small excess of cells exactly at contact. Above a few noise steps from the floor the profile is exactly exponential.
