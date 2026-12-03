# A01: Translational diffusion of a single free sphere

**Verdict: PASS.**
- All six conditions (two drag laws × three radii) give D within 0.5 standard errors of the prediction.
- 2000 independent cells give D = 0.04198 ± 0.00024 against 0.04167 (+1.3 s.e.), with all three axes within 1.6 s.e.
- The numbers equal the original validation 01 (`data/summary_v1.csv`) to every printed digit. The engine changes since then did not touch free diffusion.

## Goal

Check that one isolated spherical cell performs Brownian motion with the diffusion coefficient that the port's force laws and integrator predict. The test covers three sizes (r = 1, 2, 3 µm) and both drag laws, `friction` and `stokes`. This is the composite port of validation 01.

## System

`code/composite.yaml`: one sphere at the centre of a 1000 µm box with open (`inactive`) walls. The RMS displacement over a run is about 30 µm, so no wall is ever felt.
- Forces: `brownian` with B = 1, plus `friction` with c = 2 or `stokes` with η = 0.05 (c = 6πηr).
- TIME_STEP 0.05 s, 4000 s per run, centre recorded every 2 s.
- Part A: 3 radii × 10 seeds × 2 drag laws = 60 trajectories.
- Part B: 2000 non-interacting cells of r = 1 µm under friction in one run of 800 s.

## Prediction

The integrator is x′ = x + Δt·v + Δt²F/m, v′ = (x′ − x)/Δt. With F = F_B − c·v the velocity is an AR(1) process:

v′ = (1 − cΔt/m)·v + (Δt/m)·F_B

The brownian force has independent components uniform on [−B/√Δt, B/√Δt], so its per-axis variance is σ² = B²/(3Δt). Summing the velocity autocovariance gives, exactly for the discrete scheme:

- **D = Δt·σ²/(2c²) = B²/(6c²)**, which is independent of Δt, mass and radius under `friction` (0.04167 µm²/s).
- **Under `stokes`: D = B²/(6(6πηr)²) ∝ r⁻².** Physical Stokes–Einstein gives r⁻¹. The difference arises because the random force has a fixed amplitude B, not the √(2kT·c) that fluctuation–dissipation requires. This is a property of the model, not of the port.
- **Short and long times.** Below τ = m/c (m = 4/3·πr³, so τ = 2.1, 16.8 and 56.5 s under friction) the walk is ballistic. The full curve is MSD(t) = 6D[t − τ(1 − e^{−t/τ})], and its long-time asymptote 6D(t − τ) has intercept −6Dτ. A fit through the origin therefore underestimates D. Validation 01's first pass made this mistake. All fits here have a free intercept.

## Method

- **A.** For each trajectory, the time-averaged MSD over every time origin is fitted with a straight line, intercept free, at lags from 5τ (or the upper half of the lag range when 5τ is too long) to 20 % of the trace. D = slope/6. Mean and standard error are taken over the 10 seeds. Per-axis D (slope/2) is reported but is not a pass criterion, for the reason given under Results.
- **B.** For each of the 2000 cells, a per-axis D is fitted at lags 12–80 s (≫ τ). Mean and standard error are taken over the cells.
- **Pass:** |D − D_pred| < 3 s.e. in every A condition, and for x, y, z and 3D in B.

## Results

| Drag | r (µm) | τ (s) | D predicted | D measured (± s.e.) | z | Intercept (pred −6Dτ) |
|---|---|---|---|---|---|---|
| friction | 1 | 2.09 | 0.04167 | 0.04047 ± 0.00345 | −0.35 | +0.4 ± 1.4 (−0.5) |
| friction | 2 | 16.76 | 0.04167 | 0.03995 ± 0.00403 | −0.43 | −1.8 ± 3.2 (−4.2) |
| friction | 3 | 56.55 | 0.04167 | 0.03979 ± 0.00481 | −0.39 | −11.5 ± 7.2 (−14.1) |
| stokes | 1 | 4.44 | 0.18763 | 0.18177 ± 0.01612 | −0.36 | +0.3 ± 7.9 (−5.0) |
| stokes | 2 | 17.78 | 0.04691 | 0.04491 ± 0.00459 | −0.43 | −2.1 ± 3.8 (−5.0) |
| stokes | 3 | 40.00 | 0.02085 | 0.01980 ± 0.00228 | −0.46 | −3.3 ± 2.9 (−5.0) |
| **B: 2000 cells** | 1 | 2.09 | 0.04167 | **0.04198 ± 0.00024** | **+1.30** | |
| B, per axis x / y / z | | | 0.04167 | 0.04233 / 0.04197 / 0.04163 | +1.6 / +0.8 / −0.1 | |

- **Agreement with the prediction.** The mean MSD agrees with the full curve 6D[t − τ(1 − e^{−t/τ})] at every lag, from the ballistic start to 800 s (`figures/diffusion_msd.svg`, b and c). The fitted intercepts agree with −6Dτ within their errors.
- **The low z axis in part A is a sampling effect.** All six A values sit 0.4 s.e. below the prediction, and the z axis is low at every radius. The cause is that the same 10 seeds are used at every radius, and with `friction` the radius changes only the mass, i.e. how much the same random kicks are smoothed. So each seed produces almost the same path at every size (figure a), and the three radii repeat one draw rather than giving three independent ones. That draw has a low z component.
  - At r = 3, D_z is 3.4 s.e. low on a standard error from only 9 degrees of freedom. If counted, that would be the one per-axis failure in part A.
  - Part B uses 2000 independent cells and has ten times the precision. It shows no anisotropy, and no bias at the 0.6 % level.
  - This is also why the v1 write-up's consistent −3 to −5 % shortfall was not a systematic error.

Figures:
- `figures/diffusion_msd.svg`: (a) one seed's path at each radius; (b, c) mean MSD against the full Ornstein–Uhlenbeck prediction for friction and Stokes drag.
- `figures/diffusion_D.svg`: (a) D against radius under friction; (b) per-axis D, for the 10 seeds and for 2000 cells; (c) Stokes D against r, with the r⁻² port law and the r⁻¹ Stokes–Einstein shape.

Data:
- `data/summary.csv`, `data/msd.csv`, `data/isotropy_2000_cells.csv`;
- `data/traj_*.csv`: all friction trajectories and seed 1 of each Stokes case;
- `data/summary_v1.csv`: the original validation's numbers.

## Conclusion

Free diffusion in the port is exactly what its brownian force and integrator imply:
- D = B²/(6c²), independent of cell size and of the timestep;
- ballistic below τ = m/c;
- isotropic;
- ∝ r⁻² under Stokes drag.

Two points matter when using it as a physical model:

1. The brownian amplitude B is a fixed parameter, not a temperature. Under Stokes drag, D therefore falls as r⁻², not as the Stokes–Einstein r⁻¹. Physical diffusion would need B to scale as √(2kT·6πηr) with the cell radius.
2. A sphere's mass grows as r³, so τ reaches about 1 minute at r = 3 µm with c = 2. Any analysis of motion on shorter time scales sees ballistic, not diffusive, displacement.
