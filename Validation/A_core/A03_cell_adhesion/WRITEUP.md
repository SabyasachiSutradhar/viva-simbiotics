# A03: Cell–cell adhesion (Java `CellAdhesion` bonds, applied by `interactions`)

**Verdict: PASS in both modes.**
- **base** (Java Newtonian dynamics, friction): 23/23.
- **updated** (overdamped dynamics): 24/24. It has one extra check, the steady stretch of a bond under a constant pull.

In both modes:
- formation kinetics are within 1.5 s.e.;
- the contact rule is exact to 10⁻⁹ µm;
- spring trajectories equal the mode's integrator to ≤ 2·10⁻¹⁶ µm;
- bonds break exactly one step after the threshold;
- the bond cap behaves as in Java;
- aggregation rises monotonically with the bond rate.

## Goal

Check, one ingredient at a time:
- when two touching cells bond;
- the force the bond exerts;
- when it breaks;
- how the per-cell bond cap works;
- what these rules do to a population (aggregation, cf. Naylor et al. 2017, Fig. 6).

Do this in both model modes. This is the composite port of validation 03; its numbers are in `data/*_v1.csv`. Outputs are in `data/<mode>/` and `figures/<mode>/`.

## System

`code/composite.yaml`: spheres r = 1 µm, each with one adhesin site, and one interaction ad–ad with a spring mechanism (k, spring_offset o, extension_percentage p, rate). TIME_STEP 0.02 s. Forces are `interactions`, with no collisions unless stated.
- **base:** plus friction c = 2; sphere mass πr³.
- **updated:** viscosity η = 2/(6π) = 0.1061 pN·s/µm², so the drag of an r = 1 sphere is γ = 2 = c. Temperature 0 in parts A–E.

| Part | Set-up |
|---|---|
| A. kinetics | 300 pairs, centres 1.9 µm apart, every step. Rate 0.5, 1, 2 /s; rate 1 with local_factor 0.25 on the lower-id cell, and separately on the higher-id cell |
| B. contact | a pair exactly 2r apart, and 2r − 10⁻⁹ apart; rate·dt = 1 |
| C. spring | a pair from 1.9 µm; rate·dt = 1; (k, o) = (5, 0), (5, 0.1), (40, 0.1), (40, 0.3); 60 s |
| D. breaking | k 5, o 0.1, p = 0.2, 0.5, 0.8 (fast pull) and p 0.5 (slow pull). **base:** no friction, the pair launched apart at ±2 µm/s (fast) or ±0.5 µm/s (slow). **updated:** no velocity memory, so the pull is a buoyant weight. A cell of r_a = 1 sits 2.4 µm above a cell of r_b = 1.5. The larger cell sinks faster: Δv = Δρ·g·10⁻⁶·(2/9)(r_b² − r_a²)/η, set to 20 µm/s (fast) or 2 µm/s (slow) |
| E. cap | a hub touching 6 partners at 1.9 µm on ±x, ±y, ±z; max_cell_bonds 2; hub created first or last |
| F. aggregation | 250 cells, collisions_complete, 40 µm solid box, 600 s; rate 0 – 1 /s. **base:** brownian B = 2, friction, collision spring 75 (`COLLISION_SPRING_CONSTANT`), bond k 40. **updated:** T = 298.15 K, η = 3.18·10⁻³ (γ = 0.06, D = kT/γ = 0.069 µm²/s), collision spring 2 and bond k 2 |

## Prediction (`adhesion.rs::run_adhesion`, `interactions.rs`; Java `CellAdhesion.cellAdhesion`)

The bond rules do not depend on the mode:
- **Contact.** Centres must be *strictly* closer than r_a + r_b.
- **Formation.** Only the lower-id node of a pair attempts, once per step, with probability q = local_factor(lower id)·rate·dt. So P(no bond after n steps) = (1 − q)ⁿ.
- **Force.** The rest length is R = (r_a + r_b)(1 + o). The force k(d − R) acts along the line of centres on both cells.
- **Breaking.** The bond is removed in the first step after d − R > p·R, so it pulls once more at the stretched length.
- **Cap.** A cell's own cap is checked once, before its contact loop (Java quirk). The partner's cap is checked before each bond, with live counters. Hub first gives 6 bonds; hub last gives 2.

The motion depends on the mode:
- **C, base:** the two-body Newtonian integrator with friction, in numpy.
- **C, updated:** each step x_a′ = x_a + dt·k(d − R)·u/γ, and the opposite for b. So d − R shrinks by the factor 1 − 2k·dt/γ per step. The reference is the same two-body update in numpy.
- **D, updated:** with the bond, dd/dt = Δv − k(d − R)(1/γ_a + 1/γ_b). So d tends to R + x\*, with x\* = Δv/(k(1/γ_a + 1/γ_b)). That is 4.8 µm for the fast pull, larger than p·R for every p, so the bond breaks. It is 0.48 µm for the slow pull, below 0.5·R = 1.375, so the bond holds.
- **F:** reported. It passes if rate 0 forms no bond and the final mean aggregate size never falls as the rate rises.

## Results

| Part | Check | base | updated |
|---|---|---|---|
| A | q per step, rate 0.5 / 1 / 2 | 0.0109 / 0.0215 / 0.0379 against 0.01 / 0.02 / 0.04 (+1.4, +1.2, −1.0 s.e.) | identical |
| A | local_factor 0.25 on the lower-id / higher-id cell | 0.00522 (+0.7 s.e.) / same as rate 1 | identical |
| B | exactly 2r apart / 2r − 10⁻⁹ | no bond in 100 steps / bond after 1 step | same |
| C | trajectory against the mode's integrator | max \|Δx\| = 0 | max \|Δx\| ≤ 2.2·10⁻¹⁶ µm |
| C | separation after 60 s | R to 10⁻⁹ in all four cases | R to 10⁻⁹ in all four cases |
| D | fast pull, p = 0.2 / 0.5 / 0.8 | breaks at step 10 / 18 / 29, one step after d > R(1 + p) | breaks at step 3 / 5 / 8, one step after d > R(1 + p) |
| D | slow pull, p 0.5 | max d 2.841 < 3.300, holds | max d 3.230 < 4.125, holds; final d = R + x\* = 3.230000000 |
| E | hub first / hub last | 6 / 2 bonds | 6 / 2 bonds |
| F | rate 0, 0.02, 0.05, 0.1, 0.3, 1 /s: bonds | 0, 37, 63, 122, 393, 618 | 0, 16, 30, 48, 69, 80 |
| F | mean aggregate size | 1.00, 1.17, 1.28, 1.62, 3.47, 8.93 | 1.00, 1.07, 1.14, 1.24, 1.38, 1.47 |

Part A is identical in both modes, because the pairs are at rest in both and the bond trials draw from the same random stream.

Figures (per mode): `figures/<mode>/adhesion_rules.svg` (formation, spring relaxation, breaking) and `figures/<mode>/aggregation.svg`.

Data (per mode): `data/<mode>/A_first_bond_times.csv`, `C_separation.csv`, `D_breaking.csv`, `E_cap.csv`, `F_aggregation.csv`, `checks.csv`.

## Findings

1. **Engine finding (updated mode): the stability check misses `collisions_complete` between spheres.** For sphere–sphere contacts, `collisions_complete` uses the constant `COLLISION_SPRING_CONSTANT` (default 75), not its own `k` (`world.rs::physics` passes `COLLISION_SPRING_CONSTANT` as `env.k` to `forces.rs::collision_force`). But `overdamped::check_stability` counts `collisions_complete` only through its `k`. A model with `collisions_complete` k = 2, γ = 0.06 and dt = 0.02 therefore loads, although the real spring of 75 needs dt < 8·10⁻⁴ s. Each step then multiplies an overlap by 1 − 2·75·0.02/0.06 = −49.
   - Measured: two touching cells 1.9 µm apart were 7.02 µm apart after one step. The spring of 75 predicts 6.9 µm plus noise.
   - In part F this blew every contact apart, and no bond formed at any rate.
   - Part F now sets `COLLISION_SPRING_CONSTANT` = 2 as well as `k`, so both the force and the check use 2.
   - Suggested fix: check `COLLISION_SPRING_CONSTANT` whenever `collisions_complete` acts on spheres, or make sphere contacts use `k`.
2. **A pair bonds at `rate`, not 2·rate**: only the lower-id node attempts. **local_factor is asymmetric**: only the attempting cell's factor counts.
3. **Strict contact.** Cells exactly 2r apart never bond.
4. **A bond outlives its threshold by one step.** It pulls once at d > R(1 + p). In updated mode the overshoot per step is larger at the same pull speed. At Δv = 20 µm/s the pair moves about 0.3 µm per step, against 0.08 µm per step for base at ±2 µm/s.
5. **Aggregation in updated mode is set by the physical diffusion.** At γ = 0.06 (three times water's viscosity) a cell diffuses at 0.069 µm²/s, 2.4 times slower than base's B = 2 walk. Contacts are also brief, because the overdamped collision spring separates an overlap within about one step. Aggregation is therefore weaker at the same bond rate (mean 1.47 against 8.93 cells at rate 1), but it still rises with the rate.
6. **Java's `return` on a non-matching contact** (kept) can stop a cell checking its remaining contacts in mixed-species models. It is not tested here.
7. **Earlier fix: `max_cell_bonds`** now counts bonds formed earlier in the same step, as Java does (`Scratch::cell_bonds_to`; test `tests/cell_adhesion_cap.rs`).

## Conclusion

Cell–cell bonds form, pull and break exactly as Java's `CellAdhesion` and the port's `interactions` force specify, in both modes. Formation is a per-step trial made by the lower-id cell. The bond is a linear spring to (r_a + r_b)(1 + offset). It breaks one step after exceeding (1 + extension_percentage) of its rest length.

In updated mode the spring relaxes by the exact overdamped factor, and a constant pull stretches a bond to exactly Δv/(k(1/γ_a + 1/γ_b)). Updated models that use `collisions_complete` between spheres must keep `COLLISION_SPRING_CONSTANT` within the stability limit by hand, because the load-time check does not see it.
