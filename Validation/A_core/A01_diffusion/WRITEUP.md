# A01: Translational diffusion of a single free sphere

**Verdict: PASS in both modes.**
- **base** (Java Newtonian dynamics, `brownian` + drag): 7/7. All six conditions (two drag laws × three radii) give D within 0.5 s.e. of D = B²/(6c²). 2000 independent cells give 0.04198 ± 0.00024 against 0.04167 (+1.3 s.e.).
- **updated** (overdamped dynamics, thermal noise): 8/8. D = kT/(6πηr) at r = 1, 2, 3 µm, and the MSD is a straight line through the origin (no ballistic regime). The fitted size exponent is −1.000 ± 0.126 (a coincidence of the draw: −0.99998) against −1. 2000 cells give D = 0.2206 ± 0.0013 against 0.2184 (+1.7 s.e.), with every axis within 1.6 s.e..

## Goal

Check that one isolated spherical cell diffuses with the coefficient that the mode's update rule predicts, for three sizes (r = 1, 2, 3 µm), using 10 seeds per size, and that the motion is isotropic (2000 cells). Outputs are in `data/<mode>/` and `figures/<mode>/`.

## System

`code/composite.yaml`: one sphere at the centre of a 1000 µm box with open (`inactive`) walls. No wall is ever felt. TIME_STEP 0.05 s, 4000 s per run, centre recorded every 2 s.

- **base:** forces `brownian` (B = 1), plus `friction` (c = 2) or `stokes` (η = 0.05, c = 6πηr). Sphere mass πr³ (Java). Seeds 1–10 at every radius; 60 trajectories.
- **updated:** no forces. The `dynamics` block sets η = 10⁻³ pN·s/µm² (water) and T = 298.15 K. Seeds 1–10, 11–20 and 21–30 for r = 1, 2, 3, so the three radii are independent. 30 trajectories.
- **Isotropy:** 2000 non-interacting cells of r = 1 µm in one run of 800 s (base under friction).

Water viscosity gives D ≈ 0.2 µm²/s at r = 1 µm, so a 4000 s run spreads about 70 µm. That is long enough to measure D to a few per cent, and far from the walls.

## Prediction

**base.** The integrator is x′ = x + Δt·v + Δt²F/m, v′ = (x′ − x)/Δt. With F = F_B − c·v the velocity is an AR(1) process, v′ = (1 − cΔt/m)·v + (Δt/m)·F_B. The brownian force has independent components uniform on [−B/√Δt, B/√Δt], with variance B²/(3Δt). Summing the velocity autocovariance gives, exactly for the discrete scheme:
- **D = B²/(6c²)**, independent of Δt, mass and radius under `friction` (0.04167 µm²/s);
- **under `stokes`, D = B²/(6(6πηr)²) ∝ r⁻²**, because the random force has a fixed amplitude, not √(2kT·c).
- Below τ = m/c the walk is ballistic. With the base mass πr³, τ = 1.57, 12.6, 42.4 s under friction and 3.33, 13.3, 30.0 s under stokes. The MSD is 6D[t − τ(1 − e^{−t/τ})], whose long-time line has intercept −6Dτ. The fits therefore keep a free intercept.

**updated.** Each step adds an independent Gaussian displacement of variance 2kT·Δt/γ per axis, with γ = 6πηr, and nothing else.
- The position is a sum of i.i.d. steps, so **MSD(t) = 6Dt exactly at every lag**, with **D = kT/(6πηr)** (Stokes–Einstein): 0.2184, 0.1092 and 0.0728 µm²/s at r = 1, 2, 3 µm.
- There is no ballistic regime, so the fitted intercept is 0.
- D ∝ r⁻¹.

## Method

- **A.** For each trajectory, the time-averaged MSD over every time origin is fitted with a straight line with a free intercept; D = slope/6. Mean and standard error are taken over the 10 seeds. Base fits lags from 5τ (or the upper half of the lag range, when 5τ is too long) to 20 % of the trace. Updated fits lags from 2 s to 20 % of the trace. Per-axis D is reported only.
- **B.** For each of the 2000 cells, a per-axis D is fitted at lags 12–80 s. Mean and standard error are taken over the cells.
- **C (updated).** The slope of log D against log r, weighted by the standard errors, against −1.
- **Pass:** |D − D_pred| < 3 s.e. for every condition; in updated also |intercept| < 3 s.e. at every radius and |exponent + 1| < 3 s.e.; in B, x, y, z and 3D each within 3 s.e.

## Results

**base**

| Drag | r (µm) | τ (s) | D predicted | D measured (± s.e.) | z | Intercept (pred. −6Dτ) |
|---|---|---|---|---|---|---|
| friction | 1 | 1.57 | 0.04167 | 0.04049 ± 0.00342 | −0.34 | +0.4 ± 1.3 (−0.4) |
| friction | 2 | 12.57 | 0.04167 | 0.04005 ± 0.00393 | −0.41 | −1.0 ± 2.9 (−3.1) |
| friction | 3 | 42.41 | 0.04167 | 0.03962 ± 0.00464 | −0.44 | −7.3 ± 6.2 (−10.6) |
| stokes | 1 | 3.33 | 0.18763 | 0.18203 ± 0.01581 | −0.35 | +0.9 ± 7.0 (−3.8) |
| stokes | 2 | 13.33 | 0.04691 | 0.04509 ± 0.00442 | −0.41 | −1.4 ± 3.2 (−3.8) |
| stokes | 3 | 30.00 | 0.02085 | 0.01982 ± 0.00218 | −0.47 | −2.0 ± 2.3 (−3.8) |
| **B: 2000 cells** | 1 | 1.57 | 0.04167 | **0.04198 ± 0.00024** | **+1.31** | |
| B, per axis x / y / z | | | 0.04167 | 0.04233 / 0.04198 / 0.04163 | +1.6 / +0.8 / −0.1 | |

**updated**

| r (µm) | γ = 6πηr (pN·s/µm) | D predicted kT/(6πηr) | D measured (± s.e.) | z | Intercept (pred. 0) |
|---|---|---|---|---|---|
| 1 | 0.01885 | 0.21838 | 0.2353 ± 0.0218 | +0.78 | −6.9 ± 7.8 (−0.9 s.e.) |
| 2 | 0.03770 | 0.10919 | 0.1280 ± 0.0086 | +2.18 | −7.4 ± 3.4 (−2.2 s.e.) |
| 3 | 0.05655 | 0.07279 | 0.0745 ± 0.0083 | +0.21 | −2.2 ± 2.9 (−0.8 s.e.) |
| **C: exponent of D(r)** | | −1 | **−1.000 ± 0.126** | 0.00 | |
| **B: 2000 cells, r = 1** | 0.01885 | 0.21838 | **0.2206 ± 0.0013** | **+1.71** | |
| B, per axis x / y / z | | 0.21838 | 0.2183 / 0.2219 / 0.2217 | −0.0 / +1.5 / +1.5 | |

At r = 2 both D (+2.2 s.e.) and the intercept (−2.2 s.e.) lie about 2 s.e. from the prediction, in opposite directions. They come from the same fit: a few long excursions in those 10 seeds steepen the line and lower its intercept. Both are within the 3 s.e. band. The 2000-cell run measures D to 0.6 % and agrees with Stokes–Einstein.

Figures:
- `figures/base/diffusion_msd.svg`: (a) one seed's path at each radius; (b, c) mean MSD against 6D[t − τ(1 − e^{−t/τ})] for friction and stokes.
- `figures/base/diffusion_D.svg`: (a) D against radius under friction; (b) per-axis D for the 10 seeds and for 2000 cells; (c) stokes D against r, with the r⁻² law.
- `figures/updated/diffusion_D.svg`: (a) one seed's path at each radius; (b) mean MSD against 6Dt; (c) **D against r with the kT/(6πηr) prediction**, and the per-axis D of the 2000 cells.

Data (per mode): `data/<mode>/summary.csv`, `msd.csv`, `isotropy_2000_cells.csv`, `traj_*.csv`; updated also `size_exponent.csv`. The original validation's numbers are in `data/summary_v1.csv`.

## Findings

1. **base: the base mass changes τ but not D.** With mass πr³ instead of (4/3)πr³, τ is 25 % shorter, and so is the ballistic intercept −6Dτ. D itself does not depend on the mass, and is unchanged to every printed digit.
2. **base: the brownian amplitude is not a temperature.** Under Stokes drag D falls as r⁻², not as the Stokes–Einstein r⁻¹. Physical diffusion would need B to scale as √(2kT·6πηr).
3. **base: correlated seeds.** The same 10 seeds are used at every radius, and under `friction` the radius changes only how much the same kicks are smoothed. So the three radii repeat one draw, and their z values are almost equal. Part B, with 2000 independent cells, is the precise test.
4. **updated: Stokes–Einstein holds by construction, and the engine delivers it.** The MSD is linear from the first 2 s lag, the intercepts are zero within error, and D scales as r⁻¹.
5. **updated: the seeds must differ between radii.** The thermal step is √(2kT·Δt/γ) times a normal draw that is fixed by the seed and the step. With the same seeds at every radius, every trajectory is the same path scaled by 1/√r. D·r would then be the same number at every radius, and the size check could not fail. The updated runs therefore use separate seeds for each radius.

## Conclusion

Free diffusion does exactly what each mode's update rule implies.
- **base:** D = B²/(6c²), independent of size and timestep, ballistic below τ = m/c, isotropic, and ∝ r⁻² under Stokes drag.
- **updated:** D = kT/(6πηr), with MSD = 6Dt exactly at every lag. This is physical Brownian motion, with the size dependence that base lacks.
