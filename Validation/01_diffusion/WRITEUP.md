# Validation 1 — Translational diffusion of a single cell

## Goal

Establish that a single, isolated spherical bacterium in the Rust port of
Simbiotics performs Brownian motion with the diffusion coefficient that the
implemented force law predicts, and that the result is independent of cell
size in the way the implementation — not physical Stokes–Einstein theory —
requires.

The test is deliberately run with one cell in a very large box so that no
boundary, no neighbour and no collision can contribute, leaving the Brownian
force and the drag force as the only physics.

## Method

**Model.** One sphere of radius *r* at the centre of a 1000 µm cube with
open (`inactive`) boundaries. Forces: `brownian` with constant *B* and
`friction` with constant *c* (and, in the second half of the study,
`stokes_law` with viscosity η in place of `friction`). No collisions, no
growth, no motility.

**Parameters.** *B* = 1.0, *c* = 2.0, η = 0.05, Δt = 0.05 s, three radii
(1, 2, 3 µm), 10 random seeds each, 4000 s per trajectory, centre position
sampled every 2 s.

**Data.** Each trajectory's centre position is written to
`data/trajectory_<drag>_r<radius>_seed<n>.csv`. Summary tables are in
`data/diffusion_summary.csv`.

**Analysis.** For each trajectory the time-averaged mean squared displacement
(TA-MSD) is computed over lags, then fitted with a **free intercept** over
lags beyond 5 τ:

    MSD(t) = 6 D t + b

and *D* is reported as the mean over the ten seeds with its standard error.

### The prediction, derived from the implementation rather than assumed

This was the crux of the validation. Simbiotics does *not* implement a
fluctuation–dissipation-consistent thermostat, so Stokes–Einstein is the
wrong yardstick. The correct prediction follows from the discrete scheme.

The integrator is

    x' = x + Δt·v + Δt²·F/m ,      v' = (x' − x)/Δt

(semi-implicit / symplectic Euler — note this is **not** the Störmer–Verlet
that the Simbiotics paper claims). With `friction` the force is
F = −c·v + F_R, and the velocity update becomes a first-order
autoregressive process,

    v' = (1 − cΔt/m)·v + (Δt/m)·F_R

whose coefficient α = 1 − cΔt/m was verified numerically to four decimals.
Summing the resulting displacement autocovariance gives, exactly for the
discrete scheme,

    D = Δt·σ_F² / (2 c²)

where σ_F² is the per-axis variance of the random force. The ported Brownian
force is `rng.random_noise3(B/√Δt)`, i.e. **three independent uniforms on
[−B/√Δt, B/√Δt]**, so σ_F² = B²/(3Δt) and

    **D = B² / (6 c²)**                                               (1)

independent of Δt, of the cell's mass and of its radius. With the `stokes_law`
drag, c = 6πηr, so

    **D = B² / (6 (6πηr)²)  ∝  r⁻²**                                  (2)

**Finite-τ correction.** Because the velocity relaxes on the momentum time
τ = m/c and a sphere's mass is m = (4/3)πr³, τ ∝ r³ (2.09, 16.76 and
56.55 s for r = 1, 2, 3 µm). The exact Ornstein–Uhlenbeck MSD is

    MSD(t) = 6D[ t − τ(1 − e^{−t/τ}) ]  →  6D(t − τ)

so the asymptote has a **negative intercept −6Dτ**. A first pass that fitted
through the origin therefore under-estimated *D* by roughly τ/⟨t⟩, producing
a spurious size dependence (−2.4 %, −4.8 %, −10.4 % at r = 1, 2, 3 µm, measured before the mass
convention was corrected). This
was not an engine defect but an analysis artefact; the free-intercept fit
removes it, and the fitted intercept is additionally compared with −6Dτ.

## Results

Brownian + `friction` (prediction D = 0.041667 µm²/s for every radius):

| r (µm) | τ (s) | D measured ± s.e.m. | D predicted | rel. err. | intercept | −6Dτ |
|---|---|---|---|---|---|---|
| 1 | 2.09 | 0.040467 ± 0.00345 | 0.041667 | −2.9 % | +0.37 | −0.52 |
| 2 | 16.76 | 0.039951 ± 0.00403 | 0.041667 | −4.1 % | −1.80 | −4.19 |
| 3 | 56.55 | 0.039790 ± 0.00481 | 0.041667 | −4.5 % | −11.53 | −14.14 |

Brownian + `stokes_law`:

| r (µm) | c = 6πηr | D measured ± s.e.m. | D predicted | rel. err. |
|---|---|---|---|---|
| 1 | 0.942 | 0.181773 ± 0.01612 | 0.187632 | −3.1 % |
| 2 | 1.885 | 0.044913 ± 0.00459 | 0.046908 | −4.3 % |
| 3 | 2.827 | 0.019803 ± 0.00228 | 0.020848 | −5.0 % |

Figures: `figures/fig1_msd.svg` (average MSD with fits, per radius and drag
law) and `figures/fig2_diffusion_comparison.svg` (measured vs predicted *D*).

## Conclusion

1. **The diffusion coefficient is correct.** Every measurement lies within one
   standard error of equation (1) or (2). The residual −3 % to −5 % bias is a
   single noise realisation, not three independent ones: because *D* is
   radius-independent and the RNG stream is keyed the same way, the three
   radii reuse essentially the same random walk (visible in the near-identical
   final displacements across radii). The stronger, independent confirmation of
   equation (1) is the single-step check: Var(F), Var(v) and the AR(1)
   coefficient α all matched theory to ≈ 3 % or better.

2. **Radius independence is confirmed for `friction`**, as the implementation
   requires: the drag constant does not depend on *r*, so neither does *D*.
   Cell size changes only the momentum relaxation time τ ∝ r³ and hence the
   duration of the ballistic transient. (These numbers were re-measured after
   the sphere mass convention was corrected to m = (4/3)πr³; *D* is
   mass-independent and did not move, while every τ grew by exactly 4/3,
   which is itself a check on the prediction.)

3. **The Stokes variant scales as r⁻², not r⁻¹.** Measured ratios
   D(1)/D(2) = 4.05 and D(2)/D(3) = 2.27 match the predicted 4 and 2.25.
   This is a genuine and reportable property of Simbiotics: because the noise
   amplitude *B* is a free constant rather than √(2k_BTc), the Brownian force
   does **not** satisfy the fluctuation–dissipation theorem, and the model's
   size dependence differs from the physical Stokes–Einstein r⁻¹. Anyone
   choosing *B* to represent a real temperature must recompute it for each
   radius.

4. **Two discrepancies with the published description were found.** The
   integrator is semi-implicit Euler, not Störmer–Verlet; and eq 11 of the
   paper describes a uniform magnitude times a random unit vector
   (sphere-uniform), whereas the implementation draws three independent
   uniforms (cube-uniform). For the same constant these differ by a factor of
   3 in per-axis variance, so the two conventions are not interchangeable.
