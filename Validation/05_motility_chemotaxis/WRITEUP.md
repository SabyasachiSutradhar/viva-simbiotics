# Validation 5 — Active motility and chemotaxis

## Goal

Verify the three motility behaviours ported from Simbiotics — `run_tumble`,
`random_walk` and `chemotaxis` — against predictions derived from their own
implementations. Each is isolated in a model where it is the *only* source of
motion: no Brownian force, no collisions, no growth.

## Method

**Model.** Spheres of radius 0.5 µm (mass *m* = (4/3)π*r*³ = 0.5236) in a 2000 µm
box with open (`inactive`) boundaries. Drag is `friction` with *c* = 20, so
the equation of motion is *m* d*v*/d*t* = F_motor − *c v* and the integrator's
fixed point is the terminal velocity

    v_run = F_run / c                                                  (1)

reached on the momentum relaxation time τ = *m*/*c* = 0.0262 s, far below the
mean run duration. Δt = 0.005 s. Because there are no pair forces, the
hundreds of cells in one box are independent replicas and the ensemble average
is an average over realisations.

**Predictions for `run_tumble`.** The behaviour is a two-state Markov chain
evaluated once per step: RUNNING → TUMBLING with probability `p_end_run`·Δt,
TUMBLING → RUNNING with `p_end_tumble`·Δt. While running the cell is pushed
along a fixed direction; while tumbling it is not pushed at all and its
direction is re-drawn every step. Hence

    f_run = p_end_tumble / (p_end_run + p_end_tumble)                  (2)
    mean run duration = 1/p_end_run                                    (3)
    ⟨|v|⟩ = f_run · v_run                                              (4)

Because the direction is re-drawn on every tumble step, successive runs are
uncorrelated, so the velocity autocorrelation is simply the probability of
still being in the same run:

    C(t) = f_run · v_run² · exp(−p_end_run·t)

and *D* = (1/3)∫₀^∞ C(t) d*t* gives

    **D_eff = f_run · v_run² / (3 · p_end_run)**                        (5)

with MSD → 6·D_eff·*t* at times long compared with 1/`p_end_run`.

**`random_walk`** adds F = U(−*k*/√Δt, *k*/√Δt) per axis — exactly the
Brownian force of validation 1 — so

    D_rw = k² / (6 c²)                                                 (6)

**`chemotaxis`** compares the concentration sensed now with that sensed on the
previous step, tumbling at `p_tumble_if_descending` when the ratio
now/previous < 1 and at the lower `p_tumble_if_ascending` otherwise. Longer
runs when ascending produce net drift up a gradient. No closed form is
predicted; the tests are comparative:

* drift is positive and linear in time with a gradient, and zero without one;
* the sensing mode (`interpolated`) determines whether a gradient is visible
  at all;
* and — the question experiment D was rewritten to answer — *which* parameter
  actually creates the ascending/descending asymmetry.

The full ascending branch of `p_tumbling` is

    p = p_tumble_pivot * dt
    if p / ratio > U(0,1):  return p / ratio      # a very small rate
    else:                   return p_tumble_if_ascending

so there is a **third** parameter, `p_tumble_pivot`, defaulting to
p_asc + |p_desc − p_asc|/2. The naive prediction — that drift vanishes when
`p_tumble_if_ascending` equals `p_tumble_if_descending` — is therefore wrong,
and experiment D tests the corrected one: drift vanishes only when the pivot
branch is also switched off.

A static linear gradient *C*(*x*) = 1 + slope·*x* is written once into a
non-diffusing chemical (diffusion 0, `static` solver) on a 2⁶ grid over a
200 µm box (*h* = 3.125 µm), and cells are released at *x* = 0.

## Results

**A. Run-and-tumble statistics and effective diffusion** (200 cells, 4000 s;
`p_end_tumble` = 0.35 throughout)

| `p_end_run` | f_run predicted | f_run measured | ⟨\|v\|⟩ measured | eq (4) | error | D_eff measured | eq (5) | error |
|---|---|---|---|---|---|---|---|---|
| 0.1 | 0.778 | 0.778 | 0.7775 | 0.7778 | −0.0 % | 2.5091 | 2.5926 | −3.2 % |
| 0.25 | 0.583 | 0.583 | 0.5828 | 0.5833 | −0.1 % | 0.7455 | 0.7778 | −4.2 % |
| 0.5 | 0.412 | 0.412 | 0.4120 | 0.4118 | +0.1 % | 0.2832 | 0.2745 | +3.2 % |
| 1.0 | 0.259 | 0.260 | 0.2601 | 0.2593 | +0.3 % | 0.0828 | 0.0864 | −4.2 % |

**B. Run speed is the drag-limited terminal speed** — exact at every force:

| `run_force` | v_run measured (p90) | F/c | error | ⟨\|v\|⟩ measured | eq (4) |
|---|---|---|---|---|---|
| 5 | 0.2500 | 0.2500 | −0.0 % | 0.1448 | 0.1458 |
| 10 | 0.5000 | 0.5000 | −0.0 % | 0.2896 | 0.2917 |
| 20 | 1.0000 | 1.0000 | −0.0 % | 0.5792 | 0.5833 |
| 40 | 2.0000 | 2.0000 | −0.0 % | 1.1583 | 1.1667 |

**C. Chemotactic drift** (400 cells, 150 s, 200 µm box)

| d*C*/d*x* (µm⁻¹) | `interpolated` | ⟨x⟩ at 150 s (µm) | drift (µm/s) | as % of v_run |
|---|---|---|---|---|
| 0 | true | −0.085 | −0.00122 | −0.12 % |
| 0.0005 | true | 54.108 | +0.36056 | +36.06 % |
| 0.002 | true | 54.108 | +0.36056 | +36.06 % |
| 0.005 | true | 54.108 | +0.36056 | +36.06 % |
| 0.005 | **false** | 0.461 | +0.00204 | +0.20 % |

**B2 / B3. `random_walk` diffusion and the reference implementation**

| *k* | D measured | *k*²/(6*c*²) | error |
|---|---|---|---|
| 0.5 | 0.000108 | 0.000104 | +4.0 % |
| 1 | 0.000433 | 0.000417 | +4.0 % |
| 2 | 0.001733 | 0.001667 | +4.0 % |

| numpy reference, Δt | α | D measured | *k*²/(6*c*²) | error |
|---|---|---|---|---|
| 0.005 | 0.8090 | 4.2155 × 10⁻⁴ | 4.1667 × 10⁻⁴ | +1.2 % |
| 0.0025 | 0.9045 | 3.9766 × 10⁻⁴ | 4.1667 × 10⁻⁴ | −4.6 % |
| 0.00125 | 0.9523 | 4.1641 × 10⁻⁴ | 4.1667 × 10⁻⁴ | −0.1 % |

Figures: `figures/fig1_run_tumble.svg` (MSD per tumble frequency against
6·D_eff·*t*, D_eff vs `p_end_run`, speed vs `run_force`) and
`figures/fig2_chemotaxis.svg` (drift curves, drift vs tumble asymmetry, and
the `random_walk` diffusion law).


## Experiment F — single-cell tracking: uniform attractant vs a gradient

The experiments above establish the mechanism. This one asks the question a
biologist would: *release one bacterium at the bottom of a box and watch where
it goes.* It is reported separately because it uses a different design — one
cell per world, many independent worlds — and because it is the experiment the
animations illustrate.

**Design.** Two conditions, identical in every respect but the attractant
profile:

    uniform     C(z) = 1.05 everywhere                     (the control)
    gradient    C(z) rises linearly 0.1 (bottom) -> 2.0 (top), 0.019 /um

The uniform case is not decoration — it is what makes the result readable. A
run-and-tumble cell wanders on its own, so without the control there is no way
to distinguish directed migration from a random walk that happened to go up.

Each replicate is an **independent world containing exactly one cell**, with
its own RNG seed, released at z = −40 µm in a 100 µm box. 60 replicates per
condition; 300 s each; `interpolated: true` sensing (without it there is no
chemotaxis at all, per conclusion 4). The field has diffusion 0 and a `static`
solver, so the profile is exactly the imposed one and the cell cannot deplete
it. Because each cell is alone, the replicates are independent by
construction and the ensemble average is a true average over realisations.

Script: `code/run_chemotaxis_gradient.py`.

**Results.**

| | uniform | gradient |
|---|---|---|
| net ⟨Δz⟩ over 300 s | **−0.29 ± 0.29 µm** | **+89.49 ± 0.00 µm** |
| climb speed | −0.0012 µm/s (−0.1 % of v_run) | +0.3586 µm/s (+35.9 % of v_run) |
| finished in the upper half | **0 %** | **100 %** |
| spread of final z | 2.28 µm | 0.02 µm (all at the wall) |

Ensemble mean height ⟨z⟩ ± s.e.m.:

| t (s) | uniform | gradient |
|---|---|---|
| 0 | −40.00 ± 0.00 | −40.00 ± 0.00 |
| 50 | −39.99 ± 0.13 | −22.14 ± 0.14 |
| 100 | −39.93 ± 0.18 | −4.21 ± 0.22 |
| 150 | −40.13 ± 0.22 | +13.69 ± 0.25 |
| 200 | −40.21 ± 0.24 | +31.65 ± 0.23 |
| 250 | −40.23 ± 0.27 | +48.57 ± 0.17 |
| 300 | −40.29 ± 0.29 | +49.49 ± 0.00 |

Figure: `figures/fig3_gradient_vs_uniform.svg` — the imposed profiles, all 120
single-cell tracks, and the two ensemble means with their standard errors.

Animations (`animations/`, mp4 and gif):
`anim_side_by_side`, `anim_uniform`, `anim_gradient`. Each dot is an
independent replicate shown together so the ensemble is visible at a glance —
they are *not* interacting cells in one world — and the heavy bar marks the
ensemble mean height. The background shades the imposed concentration.

**Conclusions.**

1. **The control behaves exactly as a control should.** With uniform
   attractant the ensemble mean moves −0.29 ± 0.29 µm in 300 s: zero within
   one standard error, over a window in which the gradient ensemble crosses
   nearly the whole box. Not one of the 60 uniform replicates finished in the
   upper half.

2. **With a gradient every single cell climbs.** 60 of 60 replicates reach the
   upper half, and the mean rises linearly at 0.359 µm/s — 36 % of the run
   speed — until the ensemble reaches the top wall at ≈ 250 s. The climb rate
   agrees with the drift measured in experiment C by a completely different
   method (many cells in one world, 0.361 µm/s), which is a useful consistency
   check between the two designs.

3. **The spread is informative too.** The uniform ensemble's final spread is
   2.28 µm, far smaller than a free run-and-tumble walk would give over 300 s,
   because the tumble rates used here (10 and 85 s⁻¹) make the runs very
   short and the effective diffusion correspondingly tiny. The gradient
   ensemble's final spread of 0.02 µm is not biology: every cell is pressed
   against the top wall, so the distribution has collapsed. Any statistic
   taken from the gradient case after ≈ 250 s describes the wall, not the
   chemotaxis, and the climb speed above is therefore fitted only over the
   window in which the ensemble is still clear of it.

## Conclusion

1. **The two-state motor is exactly as specified.** The fraction of time spent
   running matches equation (2) to three decimals at every setting, and the
   ensemble mean speed matches f_run·v_run to within 0.3 % across a factor of
   ten in tumble frequency. These two confirm the state machine and the
   force application independently.

2. **Run speed is drag-limited, not force-limited, and is exact.** The
   measured run speed equals *F*_run/*c* to the printed precision at all four
   forces. This is worth stating plainly because it means `run_force` is not a
   speed: changing the drag constant changes the swimming speed, and a model
   calibrated to a measured swimming speed must fix both.

3. **The effective diffusion coefficient follows equation (5).** Measurements
   sit within ±4.2 % of prediction across a thirty-fold range of D_eff, with
   the sign of the residual alternating (−3.2, −4.2, +3.2, −4.2 %), i.e.
   scatter rather than bias. This confirms the derivation that successive runs
   are uncorrelated — had the tumble preserved any memory of the previous
   direction, D_eff would have been systematically high.

4. **Chemotaxis works, but only with interpolated sensing — and this is the
   most important practical finding of this validation.** With the port's
   default `interpolated: false`, the cell reads the raw *voxel* value, which
   is constant across the voxel. A cell that does not leave its voxel
   therefore senses no change at all, the sensed ratio is exactly 1 on every
   step, and there is **no chemotactic drift whatsoever** — the measured drift
   was indistinguishable from the no-gradient control, and identical for two
   different gradient steepnesses, which is the signature of a gradient that
   is simply not visible. Switching to `interpolated: true` (Shepard
   interpolation) recovers a strong drift, ~36 % of the run speed up the
   gradient, with the ensemble migrating until it reaches the far wall.

   The consequence for model building: a chemotaxis model left at the default
   sensing mode will silently do nothing unless the gradient varies
   appreciably over one voxel. Either set `interpolated: true` or make the
   voxel much smaller than the gradient's length scale.

5. **Drift does not depend on how steep the gradient is.** With interpolated
   sensing, gradients of 0.0005, 0.002 and 0.005 µm⁻¹ — a tenfold range —
   produced *identical* drift, because `p_tumbling` branches only on whether
   the sensed ratio is above or below 1. The response is bang-bang on the
   *sign* of the concentration change, not proportional to its size. A
   Keller–Segel-style model, in which drift velocity scales with ∇C, is
   therefore not what this behaviour implements; the `function: SIGMOIDAL`
   variant does use the magnitude of the difference and would be the place to
   look for that, though it was not exercised here.

6. **The asymmetry comes from `p_tumble_pivot`, not from the two named
   probabilities.** This overturned my own prediction. Setting
   `p_tumble_if_ascending` equal to `p_tumble_if_descending` does **not**
   abolish chemotaxis — drift was still +0.071 µm/s, about a fifth of its
   full value — because an ascending cell still sometimes draws the tiny
   pivot-derived rate instead of the named one. Only with
   `p_tumble_pivot = 0` does drift vanish, and then it does so completely
   (+0.0002 µm/s, i.e. zero within the no-gradient control's own scatter of
   ±0.0012 µm/s):

   | p_asc | p_desc | pivot | ⟨x⟩ at 150 s (µm) | drift (µm/s) |
   |---|---|---|---|---|
   | 10 | 85 | default | 54.151 | +0.36049 |
   | 40 | 85 | default | 24.063 | +0.16049 |
   | 85 | 85 | default | 10.673 | +0.07128 |
   | 85 | 85 | 0 | 0.026 | +0.00017 |

   So there are three parameters controlling the bias, not two, and the third
   is set implicitly from the other two unless given. Anyone trying to build a
   non-chemotactic control by equalising the two named rates will get a cell
   that still chemotaxes.

7. **`random_walk` obeys the same law as the Brownian force**,
   *D* = *k*²/(6*c*²), confirming that the two noise sources are the same
   generator used twice. The measured coefficient sat +4.0 % above prediction
   at **every** *k* — identically, to three figures. That identity is itself
   the proof that the *k*² scaling is exact: any departure from *k*² would
   show up as *differing* relative errors. The common offset is one noise
   realisation shared by all three runs, because they draw from the same RNG
   stream (the same effect seen across radii in validation 1).

   I initially read the uniform offset as a finite-Δt correction to the
   prefactor and predicted it would halve with Δt. It did not (+4.0 %, +2.2 %,
   +6.4 % at Δt, Δt/2, Δt/4), so experiment B3 settles the question properly
   by reimplementing the engine's integrator in numpy and measuring *D* the
   same way. The independent implementation scatters by the same few percent
   with **no trend in Δt**, which locates the residual in the MSD fit rather
   than in Simbiotics. The analytic result also has no Δt term: summing the
   AR(1) displacement autocovariance gives *D* = Δt·σ_F²/(2*c*²) exactly, and
   with σ_F² = *k*²/(3Δt) that is *k*²/(6*c*²) independent of Δt. Validating
   the engine against an independent implementation of the same scheme is the
   cheapest way to separate "the code is wrong" from "my measurement is
   noisy", and it is worth doing before reporting any few-percent residual.

8. **`memory_duration` is inert — measured, not inferred.** The port's module
   documentation records that Java resets the memory counter inside
   `rememberConcentrations`, so the sensory memory is refreshed every step
   regardless of the configured duration. That is a claim about the code, so
   experiment E tested it: sweeping `memory_duration` over four orders of
   magnitude (0.05 s, 5 s, 500 s) under an identical gradient gives
   **bit-identical** results —

   | `memory_duration` (s) | ⟨x⟩ at 100 s (µm) | drift (µm/s) |
   |---|---|---|
   | 0.05 | 36.2302 | +0.361311 |
   | 5 | 36.2302 | +0.361311 |
   | 500 | 36.2302 | +0.361311 |

   Chemotaxis here is therefore a **one-step** comparison of successive
   concentrations, not a temporal average over a sensory memory. Anyone
   porting a published Simbiotics chemotaxis model should not expect this
   parameter to do anything, and any model whose behaviour was tuned through
   it was in fact tuned through something else.
