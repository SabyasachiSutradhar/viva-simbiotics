# A06: Extracellular polymeric substance (EPS): particles and field

**Verdict: PASS in both modes: base 27/27, updated 27/27.** Every check gives the same number in the two modes (see Modes).
- Particle shedding happens on the exact step the code predicts.
- The `max_secretions` cap admits max + 1 particles, as in Java.
- Crowding delays shedding exactly as the blocked fraction of the spawn sphere predicts.
- The field matches a numpy re-implementation of the solver to 6.5·10⁻¹² and obeys the mass balance on every step.
- Its halo decays with λ = √(D/k) to within 0.1 %.

## Goal

The port represents secreted matrix in two ways:
1. **Particles** (`eps_secretion`, Java `EPSProduction`): inert volume accumulates inside the cell and is shed as an EPS particle placed next to it.
2. **Field** (`secretor` into a diffusing, decaying chemical, Java `Secretor` + `StandardDiffusion`).

This validation checks both against the rules in the code, then against continuum physics. It is the composite port of validation 06; its numbers are in `data/*_v1.csv`.

## Modes

- **base:** Java Newtonian update. Friction c = 2 is the only force.
- **updated:** overdamped dynamics, η = 10⁻³ pN·s/µm², temperature 0 (no thermal noise), no forces.

In both modes nothing pushes the cell or the particles, so nothing moves. Secretion, shedding, the cap, crowding and the field are rules that do not involve the dynamics. The predictions are therefore the same in both modes, and so are the results: the per-check output of the two runs is identical, line for line.

No part of this case uses `set_cell_eps_rates` or the `cell_eps_rates` input, which base refuses. The field part (secretor rates) loads and runs in both modes. Outputs are in `data/<mode>/` and `figures/<mode>/`.

## System

| Composite | Set-up |
|---|---|
| `code/composite_particles.yaml` | one sphere, r = 0.5 µm, `eps_secretion`; EPS particles of diameter 0.5 µm; friction only in base, no forces in updated, so nothing moves; 80 µm box; TIME_STEP 0.125 s |
| `code/composite_field.yaml` | one sphere at a voxel centre, `secretor` of chemical EPS at s = 1 /s; D = 1 µm²/s, k = 0.01 /s; 64³ grid (h = 1.25 µm); TIME_STEP 0.25 s (D·dt/h² = 0.16) |

Both time steps are binary-exact, so the process-bigraph clock never skips or doubles a step, and every step can be recorded.

| Part | Set-up |
|---|---|
| A | deviation 0: (g, V_c) = (0.01, 0.25), (0.02, 0.25), (0.05, 0.5), (0.01, 0.1); one cell, 10 particles. Deviation 0.5 g: 361 isolated cells, first particle |
| B | max_secretions = 0, 1, 5, 10; g = V_c = 0.25; 400 s |
| C | crowding: one cell, g = 0.05, V_c = 0.25, 3000 s |
| D | field mass balance: 1 and 4 cells, 400 s |
| E | the 1-cell field of D, all 64³ voxels, against numpy |
| F | halo: k = 0.04, 0.0178, 0.01; 1500 s, averaged over the last 200 s |

## Prediction

**`run_eps`**, each step:
- if V > V_c: pick a spot at distance r + r_eps from the centre in a uniform random direction.
  - If any node contains it, skip the step. **V is not reset.**
  - If secretions > max_secretions, skip.
  - Otherwise secretions += 1, place the particle, V = 0.
- else: V += U[g − d, g + d]·dt.

With d = 0, the first particle appears at step n_acc + 1, where n_acc is the first n for which the floating-point sum of n increments g·dt exceeds V_c. Each later particle appears n_acc + 1 steps after the previous one, plus a wait W of blocked steps.
- A step is blocked with probability φ: the fraction of the spawn sphere (radius r + r_eps = 0.75 µm) lying inside existing particles. It is computed by Monte Carlo from the actual particle positions.
- So W is geometric, with E[W] = φ/(1 − φ) and Var W = φ/(1 − φ)².
- The cap admits max_secretions + 1 particles, because the test `secretions > max` comes before the increment. Java writes `secretions++ > max`, with the same result.

**`secretor` + `StandardDiffusion`**, each step:
- every cell adds U[0.75 s, 1.25 s]·dt to its voxel (Java's ±25 % noise);
- every voxel loses k·q·dt;
- every face exchanges D·dt·h·(C_nb − C), limited to what the voxel holds;
- walls are no-flux.

So the total obeys **M′ = (1 − k·dt)·M + S** exactly, with S in [0.75, 1.25]·n·s·dt and E[S] = n·s·dt; M tends to n·s/k.

The mean steady profile solves the lattice equation (L − k)·C = −(s/h³)·δ. Its continuum limit is C = s/(4πD·r)·e^(−r/λ) with λ = √(D/k), plus mirror images in the no-flux walls.

## Results

**A. Shedding times** (`data/<mode>/A_particle_timing.csv`)

| g | V_c | n_acc | first particle | cycle (s) | V_c/g (s) |
|---|---|---|---|---|---|
| 0.01 | 0.25 | 200 | step 201 = n_acc + 1 | 25.125 | 25.0 |
| 0.02 | 0.25 | 100 | step 101 | 12.625 | 12.5 |
| 0.05 | 0.5 | 81 | step 82 | 10.25 | 10.0 |
| 0.01 | 0.1 | 80 | step 81 | 10.125 | 10.0 |

- Every later cycle was at least n_acc + 1 steps. The few longer ones (0 – 4 blocked steps in 10 particles) are crowding: with k particles on the shell, φ ≈ k/36.
- Note that 0.25/(0.01 × 0.125) is exactly 200, yet n_acc is 200, not 201: the floating-point sum passes the threshold one increment early.
- With deviation 0.5 g, the first-particle steps of 361 cells match a Monte Carlo of the rule: mean 201.15 against 201.52 steps (z = −1.7), KS p = 0.50.

**B. Cap.** max_secretions = 0, 1, 5, 10 gave 1, 2, 6, 11 particles, and none afterwards. So `max_secretions: 0` still sheds one particle.

**C. Crowding** (`figures/<mode>/eps_particles.svg`, `data/<mode>/C_crowding.csv`)
- One cell placed **72 particles in 3000 s, against 585 uncrowded**.
- The blocked steps agree with Σφ/(1 − φ):
  - over the 48 intervals with φ < 0.9: 89 against 103 ± 24;
  - over all intervals: 11 800 against 10 380 ± 3 900.
- By the 60th particle φ = 0.976. After the 72nd only 1.5·10⁻⁴ of the spawn sphere is still free, so the expected wait for the next particle is 835 s. None came in the remaining 1156 s (probability 0.25).

**D. Mass balance.**
- On every step, (M′ − (1 − k·dt)·M)/(n·s·dt) lay inside [0.75, 1.25].
- Its mean was 0.9973 (1 cell, z = −0.7) and 0.9992 (4 cells, z = −0.4).
- Its standard deviation was 0.141 and 0.075, against the uniform-noise predictions 0.144 and 0.072.

**E. The field.** The engine's 64³ field after 400 s equals a numpy StandardDiffusion driven by the engine's per-step secretion: max difference 6.5·10⁻¹² of the peak.

**F. Halo** (`data/<mode>/F_halo.csv`)

| k (1/s) | √(D/k) (µm) | λ, fit to lattice | λ, fit to engine | engine against lattice, 2h < r < 25 µm |
|---|---|---|---|---|
| 0.04 | 5.000 | 5.006 (+0.11 %) | 5.001 (+0.01 %) | ≤ 0.4 % |
| 0.0178 | 7.495 | 7.500 (+0.06 %) | 7.496 (+0.01 %) | ≤ 0.3 % |
| 0.01 | 10.000 | 10.004 (+0.04 %) | 10.006 (+0.06 %) | ≤ 0.3 % |

The fitted prefactor is 0.0794 against 1/(4πD) = 0.0796.

## Findings

1. **The field representation is exact.** It is the documented finite-volume scheme to round-off, conserves mass on every step, and reaches the analytic decay length.
   - v1 reported λ 5 – 9 % low. That came from its fit, not the engine: it ignored the walls and left the 1/r prefactor free. A fit with the wall images recovers λ to 0.1 %.
   - v1's +1.4 % excess in the 1-cell total at 800 s was secretion noise: the stationary standard deviation of the total is ≈ 0.46 %.
2. **Secretion is noisy by design.** Each step's amount is uniform on ±25 % of the rate (Java `Secretor`). The mean is exact.
3. **Particle shedding takes n_acc + 1 steps per particle, not V_c/(g·dt).**
   - The accumulator must *exceed* V_c, and the shedding step adds no volume.
   - At V_c/(g·dt) = 80 – 200 steps this is 1 – 2.5 % slower than g/V_c.
   - When V_c is an exact multiple of g·dt, floating-point rounding decides the step.
4. **The cap is off by one, as in Java.** `max_secretions = n` sheds n + 1 particles. `max_secretions: 0` does not turn particle EPS off.
5. **An isolated cell all but stops shedding once its spawn sphere fills up.**
   - A blocked attempt skips the step without resetting the accumulator.
   - With nothing pushing the particles away (no collision force), the shell of radius 0.75 µm fills by random sequential adsorption. After about 70 particles almost no spot is free: shedding falls from one particle per 6.4 s to one per ~800 s.
   - In a model with collisions, particles are pushed away and the shell clears. The achieved rate then depends on the mechanics, and should be measured, not assumed from `growth_rate`.

## Conclusion

Both EPS representations do exactly what the code specifies, in both modes.
- **The field** is exact, conservative and physically correct: use it when the amount and spread of matrix matter.
- **The particles** follow the Java rules exactly, including two that a modeller must know:
  - the cap admits one extra particle;
  - shedding stalls when the spawn shell is full.

  With particles, the configured `growth_rate` is an upper bound on the shedding rate, reached only by a cell whose surroundings stay clear.

## There is a third representation: the capsule

This case covers the two representations Java has. The port adds a third, `eps_capsule` (updated mode only), validated separately in `Validation/F_forces/F18_eps_capsule`. Which one to reach for:

| | What the matrix is | Use it when |
|---|---|---|
| **particles** (here) | real sphere agents that occupy space and are pushed around, but form no bonds | you want matrix that gets in the way, and you want Java's behaviour |
| **field** (here) | a slowly diffusing chemical with turnover, read by `chemical_adhesion` | the amount and the spread of matrix matter, and you want a physical length `λ = √(D/k)` rather than a cutoff |
| **capsule** (F18) | a soft shell around each cell whose thickness is the EPS held per unit of the cell's own surface | the **separation** between cells is what you care about: the shell sets both the standoff and the bond rest length, so the gap between two cells is the matrix between them |

The three are independent and can be combined, but note that the capsule is driven by a *different* port from the particles: `cell_eps_synthesis_rates` feeds the capsule, while `cell_eps_rates` spawns the particles tested here. Wiring a matrix-synthesis rate into the latter by mistake silently produces free particles instead of a shell.
