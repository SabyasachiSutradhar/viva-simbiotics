# Simbiotics port: validation suite

Each folder validates one process of the Rust port in isolation, following the four-step method in `claude.md`:
1. build the simplest model that exercises exactly one process;
2. generate data with Python;
3. plot it and compare with a prediction derived from the code;
4. write a short paper-style report of goal, method, results and conclusion.

Every validation is a **process-bigraph composite** (`code/*.yaml`, run through `SimbioticsProcess` and, where relevant, other library processes), driven by one script:

    <group>/<NN_process>/
      code/        composite YAML + run_*.py (goals and method in the header)
      data/        every CSV the script writes; *_v1.csv = numbers from the first suite
      figures/     editable SVG (+ PNG)
      WRITEUP.md   goal, system, prediction, results, findings, conclusion

| Group | Covers |
|---|---|
| `A_core/` | the core processes: diffusion, boundaries, adhesion, growth + Monod, motility + chemotaxis, EPS |
| `B_rods_death/` | rod growth and division (with site-bond hand-over), death |
| `F_forces/` | every force unit, one at a time, against the exact discrete-time prediction |

Shared helpers live in `common/valkit.py`:
- the figure style;
- CSV I/O;
- MSD estimators;
- composite build, record and step helpers.

## Running

    PYTHONPATH=$PWD python Validation/run_all.py            # everything, one line per validation
    PYTHONPATH=$PWD python Validation/run_all.py A05 B01    # a selection
    PYTHONPATH=$PWD python Validation/A_core/A06_eps/code/run_eps.py

Each script prints every check with PASS or FAIL and writes `data/checks.csv`.
- The F validations take seconds.
- The A and B ones take minutes; A05 takes about 40 minutes.

## The validations

| | Process | Key predictions tested | Result |
|---|---|---|---|
| A01 | Translational diffusion | D = B²/(6c²) from the integrator; MSD with inertia; isotropy over 2000 cells | PASS; all within 0.5 s.e. |
| A02 | Boundary conditions | 7 boundary kinds, step by step and in a population | PASS (after the crossing-counter fix) |
| A03 | Cell–cell adhesion | bond formation per step, strict contact, spring, break, cap, aggregation | PASS 23/23 (after the `max_cell_bonds` fix) |
| A04 | Growth, division, Monod | constant_growth, division step and split; three-process Monod composite hand-offs; batch culture; specific-rate mode | PASS 70/70; unpaid biomass 5.6 % (absolute rates), **3.1 % with specific rates** |
| A05 | Motility and chemotaxis | run_tumble chain step by step; D_eff; run speed; random_walk; chemotaxis tumble rule and drift against a numpy re-implementation | PASS 39/39 |
| A06 | EPS particles and field | shedding step, cap, crowding; field exact against numpy, mass balance, λ = √(D/k) | PASS 27/27 |
| B01 | Rod growth and division | L(m), division step, half-mass daughters and their geometry, mass-conserving colony (and Java's rule), site-bond hand-over | PASS 16/16 (after the division fix) |
| B02 | Death | random_death survival (also via the `death_rates` input), pressure, pressure_death rule | PASS 10/10 |
| F01–F17 | Forces | friction, Stokes, gravity, random walk, collisions (3 kinds), walls, species pairs, chemical / EPS / rod-harmonic / site / substrate adhesion, rod drag, spine bonds, superposition | all PASS (see each WRITEUP) |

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
   - This changes every model with dividing rods: daughters are born at L_b + r/2, and later cycles are about 7 % shorter.
   - Rust tests in `tests/morphology.rs`.
4. **Specific growth rates** (A04, option a; opt-in).
   - `constant_growth` `specific: true`, `World.set_cell_specific_growth_rates`, the `SimbioticsProcess` input `cell_specific_growth_rates`, and `MonodKinetics` `growth_output: specific`.
   - Daughters inherit μ, so the Monod batch culture's unpaid biomass falls from 5.6 % to 3.1 %.
   - Rust test `specific_growth_compounds_and_is_inherited`.
5. **Brownian noise scaled with the sideways rod drag** (F15).
   - `rod_drag_anisotropy` raised the drag across a rod's axis to f·γ but left the Brownian noise isotropic. A rod therefore diffused sideways at D/f² instead of D/f, half the physical value at f = 2.
   - The noise across the axis is now multiplied by √f (no extra random numbers are drawn). `scale_brownian: false` restores the old behaviour.
   - Validated in F15 part B and F17 (b); Rust test `rod_brownian_noise_is_scaled_across_the_axis`.

## Open issues (reported, not changed)

1. **The Monod composite still leaves 3.1 % of the batch biomass unpaid with specific rates** (A04, Finding 2). The two causes:
   - the one-interval coupling lag (2.2 %): μ is charged on the volume Monod saw and grown on the volume one interval later;
   - the stale-S clamp (0.9 %).

   Option (c), Monod subtracting its pending uptake, would remove the clamp term. It was not implemented, because the error stays under the 5 % threshold set for it.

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
