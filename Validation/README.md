# Simbiotics port: validation suite

Each folder validates one process of the Rust port in isolation, following the four-step method in `claude.md`:
1. build the simplest model that exercises exactly one process;
2. generate data with Python;
3. plot it and compare with a prediction derived from the code;
4. write a short paper-style report of goal, method, results and conclusion.

Every validation is a **process-bigraph composite** (`code/*.yaml`, run through `SimbioticsProcess` and, where relevant, other library processes), driven by one script:

    <group>/<NN_process>/
      code/        composite YAML + run_*.py (goals and method in the header)
      data/<mode>/     every CSV the script writes, per model mode (base, updated)
      figures/<mode>/  editable SVG (+ PNG), per model mode
      WRITEUP.md   goal, system, prediction, results, findings, conclusion

| Group | Covers |
|---|---|
| `A_core/` | the core processes: diffusion, boundaries, adhesion, growth + Monod, motility + chemotaxis, EPS |
| `B_rods_death/` | rod growth and division (with site-bond hand-over), death |
| `F_forces/` | every force unit, one at a time, against the exact discrete-time prediction (F01–F18) |
| `U_updated/` | physics only the updated mode has: Stokes-Einstein diffusion, rod diffusion, sedimentation, overdamped springs that never bounce |
| `C_paper/` | a case study from the Simbiotics paper (coaggregation, Naylor et al. 2017 Fig 5), base mode |

**Two model modes** (see `docs/SPEC.md`, "Model mode"). Every script declares the modes it supports in `MODES = (...)` and runs in the mode given by `--mode` or `VALIDATION_MODE`:
- **base**: Java Simbiotics as it is, quirks included (Newtonian update with mass, `friction` / `brownian` / `gravity` forces, Java's rod division and its πr³ and πr²(L + r) volumes). Port extensions are refused.
- **updated**: overdamped Langevin dynamics with size-dependent drag, thermal noise and buoyant weight; the true sphere and capsule volumes; half-mass rod division; the port extensions.

Shared helpers live in `common/valkit.py`:
- the figure style;
- CSV I/O;
- MSD estimators;
- composite build, record and step helpers.

## Running

    PYTHONPATH=$PWD python Validation/run_all.py --mode both   # everything, one line per validation and mode
    PYTHONPATH=$PWD python Validation/run_all.py A05 B01       # a selection (default mode: base)
    PYTHONPATH=$PWD python Validation/A_core/A06_eps/code/run_eps.py

Each script prints every check with PASS or FAIL and writes `data/<mode>/checks.csv`. A script asked for a mode it does not support prints SKIP.
- The F validations take seconds.
- The A and B ones take minutes; A05 takes about 40 minutes.

## The validations

Last full run: 2026-12-14, after the EPS capsule (engine changes 8–10): 29/29 cases ok. Numbers are checks passed / checks run; "–" means the case does not run in that mode (the process is Java-only or an extension).

| | Process | Key predictions tested | base | updated |
|---|---|---|---|---|
| A01 | Translational diffusion | base: D = B²/(6c²) from the integrator, MSD with inertia, isotropy; updated: D = kT/(6πηr) | PASS 7/7 | PASS 8/8 |
| A02 | Boundary conditions | 7 boundary kinds, step by step and in a population | PASS 28/28 | PASS 28/28 |
| A03 | Cell–cell adhesion | bond formation per step, strict contact, spring, break, cap, aggregation | PASS 23/23 | PASS 24/24 |
| A04 | Growth, division, Monod | constant_growth, division step and split, Monod composite hand-offs, batch culture; updated: specific rates | PASS 65/65 | PASS 57/57 |
| A05 | Motility and chemotaxis | run_tumble chain step by step; D_eff; run speed; random_walk; chemotaxis rule and drift | PASS 39/39 | PASS 39/39 |
| A06 | EPS particles and field | shedding step, cap, crowding; field exact against numpy, mass balance, λ = √(D/k) | PASS 27/27 | PASS 27/27 |
| B01 | Rod growth and division | L(m), division step, daughters and their geometry; base: Java's reset; updated: half-mass daughters, capsule volume, site-bond hand-over | PASS 11/11 | PASS 14/14 |
| B02 | Death | random_death survival, pressure, pressure_death rule (random_death is an extension) | PASS 2/2 | PASS 10/10 |
| F01 | Friction | Java friction force | PASS 7/7 | – |
| F02 | Stokes drag force | Java stokes_law | PASS 10/10 | – |
| F03 | Gravity | base: mass × g; updated: buoyant weight Δρ·V·g | PASS 5/5 | PASS 6/6 |
| F04 | Random walk | Java random_walk | PASS 5/5 | – |
| F05–F07 | Collisions (sphere, complete, capsule) | contact force for every geometry, equal and opposite | PASS 5/5, 12/12, 12/12 | PASS 6/6, 12/12, 12/12 |
| F08–F14 | Extension forces: walls, species pairs, chemical / EPS / rod-harmonic / site adhesion, substrate bonds | exact force laws, bond attach and detach statistics | – | PASS 4/4, 9/9, 9/9, 13/13, 12/12, 32/32, 30/30 |
| F15 | Rod drag anisotropy | base: `rod_drag_anisotropy`; updated: slender-body drag | PASS 2/2 | PASS 3/3 |
| F16 | Spine bonds | static stretch, breaking, relaxation (base rings, updated does not) | PASS 15/15 | PASS 15/15 |
| F17 | Superposition | forces add | PASS 3/3 | PASS 2/2 |
| F18 | EPS capsule | separation as a readout of EPS: the law `2r + 2·r_eps(E/A)` and its inversion, production in time, repulsion and bond rest length agreeing, an asymmetric pair, isolation of drag and weight (with positive controls), growth dilution, division, equipartition, rods | – | PASS 26/26 |
| U01 | Stokes–Einstein | D = kT/(6πηr), 1/r scaling | – | PASS 11/11 |
| U02 | Rod diffusion | D∥ and D⊥ from slender-body drag | – | PASS 12/12 |
| U03 | Sedimentation | terminal speed Δρ·V·g/γ, sedimentation length kT/F | – | PASS 4/4 |
| U04 | No bounce | overdamped springs relax without overshoot; base rings as predicted | – | PASS 9/9 |
| C01 | Coaggregation (paper Fig 5) | Java sweep scripts: OD falls faster with K, density and range; clusters sink faster | 3/4: trends PASS; "clusters sink faster" FAILS, in Java's model as in the port (no fluid coupling: a cluster sinks at the single-cell speed). A finding about the paper, not a port bug | – |

## Principles

**Predict from the implementation, not from textbook physics.**
- The prediction for every check is derived from the code: the integrator, the per-step rule, its order within the step.
- Where physics is also compared (λ = √(D/k), Monod kinetics), the difference between the two is itself reported.

**Check rules step by step, then statistics.**
- Wherever the World exposes enough, the per-step rule is checked exactly. Examples:
  - the motility force recovered from two successive velocities;
  - which cells die given last step's pressures;
  - the whole 64³ field against a numpy re-implementation.
- Population statistics are then checked against predictions with standard errors.

**Exact clocks.**
- process-bigraph keeps its own float clock and occasionally skips or doubles a step when the interval is not binary-exact (e.g. 0.005 s).
- Samples are therefore indexed by the World's step count. Validations that record every step use binary-exact time steps (1/64 s, 0.125 s, 0.25 s).

**Report analysis artefacts as artefacts.** Some apparent failures of the first suite were the analysis's fault, not the engine's. Each is corrected in the new write-up:
- v1's λ fit ignored the wall images;
- the D_eff errors (about 4 %) came from a fit without standard errors;
- a −3.4σ per-axis D came from reused seeds.

## Engine changes made during this validation

1. **Boundary crossing counters lost simultaneous crossings** (A02). A node crossing two faces in one step was counted once. Fixed with a per-face bitmask; Rust test `crossing_two_axes_in_one_step_counts_both`.
2. **`max_cell_bonds` used start-of-step counts** (A03). Partners could all bond one high-id hub in the same step. Now counted as bonds form, as in Java; Rust test `cell_adhesion_cap.rs`.
3. **Rod division conserves mass** (B01).
   - Java's rule reset both daughters to the birth mass, losing ρπr³ (7.7 %) per division.
   - Each daughter now gets half the mother's mass. `PORT_ROD_DIVISION_JAVA = 1` restores Java's rule.
   - This changes every updated-mode model with dividing rods: daughters are born at L_b + r/3 (with the capsule volume, change 7), and later cycles are about 5 % shorter. Base sets `PORT_ROD_DIVISION_JAVA = 1`.
   - Rust tests in `tests/morphology.rs`.
4. **Specific growth rates** (A04, option a; opt-in).
   - `constant_growth` `specific: true`, `World.set_cell_specific_growth_rates`, the `SimbioticsProcess` input `cell_specific_growth_rates`, and `MonodKinetics` `growth_output: specific`.
   - Daughters inherit μ, so the Monod batch culture's unpaid biomass falls from 5.6 % to 3.1 %.
   - Rust test `specific_growth_compounds_and_is_inherited`.
5. **Brownian noise scaled with the sideways rod drag** (F15).
   - `rod_drag_anisotropy` raised the drag across a rod's axis to f·γ but left the Brownian noise isotropic. A rod therefore diffused sideways at D/f² instead of D/f, half the physical value at f = 2.
   - The noise across the axis is now multiplied by √f (no extra random numbers are drawn). `scale_brownian: false` restores the old behaviour.
   - Validated in F15 part B and F17 (b); Rust test `rod_brownian_noise_is_scaled_across_the_axis`.
6. **Two model modes** (2026-12-07). `"mode": "base"` (the default) runs Java Simbiotics as it is and refuses port extensions; `"mode": "updated"` runs overdamped Langevin dynamics with drag from each node's size (Stokes for spheres, slender-body for rods), thermal noise at a temperature and buoyant weight, and refuses the Java drag and noise forces. The engine refuses an updated model whose time step is unstable (dt ≥ γ_min/k_max). Rust tests in `tests/mode.rs`; new validations U01–U04.
7. **True capsule volume in updated mode** (2026-12-08).
   - Java writes the cap volume as `(4/3)*r`, integer division, so its rods have volume πr²(L + r), 5 % low for a birth rod, and a length 0.13 µm too long for their mass.
   - Updated mode now uses πr²(L + 4r/3) everywhere: mass, length from mass, division, drag and buoyant weight. Base keeps Java's formula. One constant, `PORT_SPHERE_MASS_PREFACTOR`, sets the cap factor for spheres and rods alike (1 in base, 4/3 otherwise); updated refuses any other value.
   - Validated in B01 (division at m = 2.6808, daughters at L_b + r/3) and F16 (c); Rust tests `updated_rod_has_true_capsule_volume`, `base_rod_keeps_java_volume`, `updated_refuses_java_volume_factor`, `rod_volume_java_factor`.
8. **Rod contacts are found over body centres, not over the node list** (2026-12-14; found by inspection, not by a validation).
   - Two capsules touch when the closest points of their **axes** are within `r_a + r_b`, and those points can lie anywhere along either rod, so a pair can touch with all four end caps far apart. `capsule_collisions` took its candidates from the node neighbour list, whose reach is built for sphere contacts (about `2 r_max`), and so silently dropped every contact whose caps were further apart than that: crossed rods above about 2.3 µm of spine, half-staggered parallel rods above about 3.3 µm. Missed contacts let rods interpenetrate.
   - Candidates now come from a grid over body centres with cell size `l_max + 2 r_max`, as `rodfield` and the site-bond attachment pass already did, and the grid wraps on periodic axes.
   - Rust tests in `tests/capsule_reach.rs` (5), plus `centre_grid_wraps_across_periodic_faces`. The F and U suites are bit-for-bit unchanged by it, which is the expected result: none of them places rods far enough apart for the old search to miss a contact.
9. **The EPS capsule** (2026-12-14; a new port extension, not a correction).
   - `eps_capsule`: a soft shell of secreted matrix around each cell, thickness `r_eps = r_max · σ^h/(half^h + σ^h)` from the EPS amount per unit of the cell's own surface. `R_eff = r + r_eps` drives both the standoff between neighbours and the rest length of their `site_adhesion` bonds, so a bonded pair rests a matrix thickness apart.
   - Deriving the shell from a **density** rather than an amount is what makes division consistent: both daughters keep the mother's shell apart from the two fresh end caps (2.2 % at L = 4.8 µm, against 33 % for an amount split).
   - It does **not** touch `body.radius()`, so drag, node mass, volume, buoyant weight and the division threshold are unchanged. F18 check 5 holds it to that, with positive controls.
   - New validation F18 (26/26); Rust tests in `tests/eps_capsule.rs` (10) and `src/capsule.rs` (4).
10. **A capsuled cell and a bare one still have matrix between them** (F18 check 4).
   - The capsule repulsion pass dropped every body whose own shell was zero before building its grid, as an optimisation. That removed bare cells from the candidate list, so a capsuled cell paired with a bare one felt no force at all and sat at body contact.
   - The skip belongs on the **pair**, not the body: both shells zero is correct to skip, since the stiff body contact owns that range, but one shell is enough.
   - Rust test `a_capsuled_cell_stands_off_from_a_bare_one`. None of the ten capsule unit tests had covered an asymmetric pair; the validation found it.

## Open issues (reported, not changed)

1. **The Monod composite still leaves 3.1 % of the batch biomass unpaid with specific rates** (A04, Finding 2). The two causes:
   - the one-interval coupling lag (2.2 %): μ is charged on the volume Monod saw and grown on the volume one interval later;
   - the stale-S clamp (0.9 %).

   Option (c), Monod subtracting its pending uptake, would remove the clamp term. It was not implemented, because the error stays under the 5 % threshold set for it.

2. **Separation stops being a usable readout of EPS once the capsule saturates** (F18). Inverting a measured separation back to the EPS surface density means `σ = half · r_eps/(r_max − r_eps)`, whose derivative `half · r_max/(r_max − r_eps)²` diverges. At engine precision this is invisible: σ comes back to 1.1·10⁻⁵ relative error over three decades, because `d` is resolved to about 10⁻⁷ µm. Against a realistic 10 nm resolution on the separation, σ is recoverable to 10 % only up to σ = 6.6 (77 % of `r_max`), and a 10 nm error at σ = 200 becomes a 170 % error in σ. This is a property of the saturating law, not a defect: a bounded shell is what keeps the neighbour-search reach a known constant. It is reported here so that nobody reads a thick-matrix separation as a measurement of how much matrix there is.

## Behaviours copied from Java that a modeller must know

| Behaviour | Where |
|---|---|
| `bactostat` counts every step a centre is beyond a face, not each crossing | A02 |
| A pair bonds at `rate`, not 2·rate; only the lower-id cell's `local_factor` counts; contact must be strict (d < rₐ + r_b) | A03 |
| A cell with a contact whose sites have no interaction stops checking its remaining contacts that step | A03 |
| 6/π is written 1.90985932, so a sphere's volume is 1.5·10⁻⁹ above its mass | A04 |
| `max_secretions = n` sheds n + 1 EPS particles; a blocked spawn skips the step, and an isolated cell all but stops shedding once its spawn shell fills | A06 |
| `secretor` adds a uniform ±25 % noise to the rate every step | A06 |
| Rods ignore the division ratio (two equal halves) | B01 |
| Chemotaxis senses only the sign of the change; drift does not scale with the gradient; `memory_duration` is never read; `p_tumble_pivot` controls the bias | A05 |
| `pressure` is a summed force magnitude, read one step late | B02 |
