# Simbiotics port — validation suite

Each numbered folder validates one process in isolation, following the
four-step method set out in `claude.md`:

1. build the simplest model that exercises exactly one process;
2. generate data with Python;
3. plot and compare against a prediction;
4. write a short paper-style report of goal, method and conclusion.

Every folder therefore contains:

    NN_<process>/
      code/        the Python script, with goals and method in its header
      data/        the csv it writes
      figures/     editable svg (plus png for convenience)
      animations/  mp4 + gif, where a process is clearer in motion (05)
      WRITEUP.md   goal, method, results, conclusion

**Figure style.** Every panel is boxed, with ticks pointing inward on all four
sides, and all labels, tick labels and titles set in Arial 12 (legends 10, so
they do not collide with the data). The style lives in one place,
`common/valkit.py`, so changing it changes every figure. `svg.fonttype` is
`none`, so text stays text: the SVGs open in Illustrator or Inkscape with
every label editable, and each one names the font stack `'Arial',
'Liberation Sans', ...` so it renders in real Arial wherever Arial exists.

Shared helpers (svg style with editable text, csv I/O, MSD estimators and the
derived predictions) live in `common/valkit.py`.

Run any one with the repository root on `PYTHONPATH`:

    PYTHONPATH=$PWD python Validation/01_diffusion/code/run_diffusion.py

Validation 05 has a second script, `run_chemotaxis_gradient.py`, which tracks
single cells in a uniform field and in a gradient and writes the animations.

## The validations

| # | Process | Key prediction tested | Outcome |
|---|---|---|---|
| 01 | Translational diffusion | *D* = *B*²/(6*c*²), derived from the discrete scheme | Within 1 s.e.m. at three radii, both drag laws |
| 02 | Boundary conditions | reflecting plateau *L*²/2; periodic ≡ free; absorbing survival | All seven kinds behave as named |
| 03 | Cell–cell adhesion | rest = (rₐ+r_b)(1+offset); break at rest·(1+pct) | Exact; formation rate within 10 % |
| 04 | Growth and division (Monod) | μ(S) = μ_max S/(K_s+S); division at 2 m_birth | Monod within 1 %; division within 0.3 % |
| 05 | Motility and chemotaxis | *D*_eff = f_run v²/(3 p_end_run); drift vs a control | f_run and speed within 0.3 %; *D*_eff within 4 %; 60/60 cells climb a gradient, 0/60 without one |
| 06 | EPS (particles and field) | *M*(t) = (ns/k)(1−e^{−kt}); halo λ = √(D/k) | Mass balance within 1.4 %; λ scaling within 2 % |

## Principles the suite follows

**Predict from the implementation, not from textbook physics.** The single
most important lesson is validation 01. Simbiotics' Brownian force is not a
fluctuation–dissipation-consistent thermostat, so Stokes–Einstein is the wrong
yardstick; the right prediction had to be derived from the integrator and the
noise generator, and once it was, agreement was immediate. Testing against the
physics one wishes the code implemented produces false failures.

**Verify the ingredients separately before the composite.** Where a prediction
involves several steps (the AR(1) velocity coefficient, the force variance,
the timestep independence), each was checked on its own. This is what
distinguished a real discrepancy from an analysis artefact in validations 01
and 04.

**When a few-percent residual appears, reimplement the scheme before blaming
the engine.** Validation 05 showed a +4.0 % offset in the `random_walk`
diffusion coefficient, identical at every noise amplitude, and the obvious
reading — a finite-timestep correction to the prefactor — was wrong: it did
not shrink when the timestep was halved. Reimplementing the engine's exact
integrator in forty lines of numpy and measuring *D* the same way showed the
same scatter with no trend in Δt, locating the residual in the MSD fit rather
than in Simbiotics. That check is cheap and should precede any report of a
small discrepancy. (The identical offset across amplitudes also turned out to
be informative in its own right: it proves the *k*² scaling is exact, because
a departure from *k*² would show as differing relative errors.)

**Report analysis artefacts as artefacts.** Three apparent failures turned out
to be the measurement's fault, not the engine's: fitting an MSD through the
origin when the asymptote has intercept −6*D*τ (01); measuring a Monod curve
from population count when no cell divides inside the window (04); and fitting
a decay length over a window shorter than two decay lengths (06). Each is
documented in the relevant write-up so the mistake is not repeated.

## A note on the sphere mass convention

The engine originally reproduced a Java bug in which a sphere's birth mass is
`pi * r^3` rather than the volume-consistent `(4/3) * pi * r^3`, because
`(4/3)` is integer division in Java. Validation 04 found what that does to
growth and division, and the default has since been changed to the
volume-consistent `4/3`: **mass == volume == (4/3) pi r^3 and density == 1**.
The Java behaviour remains available as `PORT_SPHERE_MASS_PREFACTOR = 1.0`.

All six validations were re-run against the corrected engine. What moved and
what did not is itself a check on the predictions:

* *D* in validation 01 did not move at all, because *D* = *B*²/(6*c*²) is
  mass-independent; every momentum relaxation time τ = m/c grew by exactly 4/3.
* Validation 04's artefacts disappeared, as described in finding 7.
* Validations 02 and 03 shifted only in their transients (a heavier cell
  penetrates a friction wall less far: 0.64–0.78 µm now, against 0.91–1.24 µm
  before). Equilibrium results — the reflecting plateau, bond rest length, the
  break threshold — are unchanged.
* Validation 06 is identical, since neither particle secretion nor the
  chemical field depends on mass.

## Findings about the port

These came out of the validation and are recorded in the individual
write-ups. None of them is a reason not to use the engine; all of them change
how a model should be configured or interpreted.

1. **The integrator is semi-implicit (symplectic) Euler**, not the
   Störmer–Verlet the Simbiotics paper describes (`world.rs`). (01)

2. **The Brownian force is cube-uniform, not sphere-uniform.** Eq 11 of the
   paper describes a uniform magnitude times a random unit vector; the code
   draws three independent uniforms per axis. For the same constant the
   per-axis variance differs by a factor of 3, so the two conventions are not
   interchangeable. (01)

3. **Diffusion does not satisfy fluctuation–dissipation.** With Stokes drag
   *D* ∝ *r*⁻², not the physical *r*⁻¹, because the noise amplitude is a free
   constant rather than √(2k_BTc). A temperature-calibrated *B* must be
   recomputed per radius. (01)

4. **`friction` boundaries are soft.** A cell may penetrate up to ~3 µm, so a
   friction floor is not a hard constraint and surface-layer thicknesses carry
   that as a systematic error. (02)

5. **Contact requires strict overlap.** `Ctx::contacts` filters `d < rₐ + r_b`,
   so cells laid out on a lattice at exactly 2*R* spacing never bond and an
   adhesion model silently does nothing. (03)

6. **Bond rupture is drag-limited.** A pulled bond stalls at extension
   *c·v/k*, which can be far below the configured break threshold, so slow
   loading never breaks a bond regardless of `extension_percentage`. (03)

7. **Mass and volume disagreed on density — now fixed.** A sphere used to
   spawn at density 3/4 (m = π*r*³ while V = (4/3)π*r*³) because Java's
   `(4/3)` is integer division; `set_mass` then recomputed the diameter at
   density 1, so a cell's volume dropped 25 % on its first growth step and its
   first division happened at 8/3 ≈ 2.67× birth mass instead of 2×.

   The engine now defaults to the volume-consistent
   `PORT_SPHERE_MASS_PREFACTOR = 4/3`, so mass = volume = (4/3)π*r*³ and
   density is 1. Re-measured against the corrected engine: volume continuity
   +0.002 %, division at 2.000× birth mass, division time within 0.3 % of
   m_birth/g, and no first-generation lag. `PORT_SPHERE_MASS_PREFACTOR = 1.0`
   reproduces Java's behaviour, and Rust unit tests pin both conventions. (04)

8. **`memory_duration` has no effect on chemotaxis**, confirmed by measurement:
   sweeping it over four orders of magnitude gives bit-identical drift. Java
   resets the memory counter inside `rememberConcentrations`, so sensing is a
   one-step comparison, not an average over a sensory memory. (05)

9. **Chemotaxis senses nothing at the default `interpolated: false`.** The raw
   voxel value is constant across a voxel, so a cell that does not leave its
   voxel sees a concentration ratio of exactly 1 and never biases its tumbling.
   Drift was indistinguishable from the no-gradient control and identical for
   two gradient steepnesses. `interpolated: true` recovers ~36 % of run speed
   as drift. (05)

10. **Chemotactic drift does not scale with gradient steepness.** `p_tumbling`
    branches only on whether the sensed concentration ratio is above or below
    1, so the response is bang-bang on the *sign* of the change. A tenfold
    range of gradients gave identical drift. This is not a Keller–Segel
    model; the untested `function: SIGMOIDAL` variant is magnitude-sensitive. (05)

11. **The chemotactic bias is controlled by `p_tumble_pivot`, a third
    parameter set implicitly from the other two.** Equalising
    `p_tumble_if_ascending` and `p_tumble_if_descending` does *not* abolish
    chemotaxis (drift still +0.071 µm/s); only `p_tumble_pivot = 0` does
    (+0.0002 µm/s). A non-chemotactic control built by equalising the two
    named rates will still chemotax. (05)

12. **`max_secretions` is off by one.** It yields `max_secretions + 1`
    particles, so setting it to 0 to disable particle EPS still emits one. (06)

13. **Particle EPS self-throttles by ~8× through crowding.** A blocked spawn
    is skipped without resetting the accumulator, so the nominal secretion
    rate is only meaningful for an isolated cell. Prefer the field
    representation when the amount of matrix matters. (06)
