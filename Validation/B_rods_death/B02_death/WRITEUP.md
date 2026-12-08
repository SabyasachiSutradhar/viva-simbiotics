# B02: Cell death (`random_death`, `pressure_death`)

**Verdict: PASS in both modes.**
- **base (2 of 2 checks):** a cell's pressure is exactly the summed magnitude of its contact forces, and `pressure_death` kills exactly the cells whose pressure in the previous step exceeded the threshold, on every one of 25 600 steps.
- **updated (10 of 10 checks):** the same two results, and in addition `random_death` kills each cell with probability rate·dt per step at three rates. A rate set at run time through the `SimbioticsProcess` `death_rates` input behaves identically to one set in the spec.

**Modes.** `random_death` is a port extension. Base mode refuses it, so part A runs only in updated mode. Outputs are in `data/<mode>/` and `figures/<mode>/`.

## Goal

Check the two death behaviours against their rules in `behaviour.rs`:
- `random_death` (a port extension; updated mode only);
- `pressure_death` (Java `PressureDeath`);
- the pressure they read (`world.rs` force pass);
- the composite input through which another process sets the death rate.

## System

`code/composite.yaml`:
- spheres r = 0.5 µm;
- TIME_STEP 1/64 s (binary-exact, so the composite clock rarely skips a step);
- the `death_rates` input wired to a store.

**base:** friction c = 2; sphere mass π·r³ = 0.3927 (Java's integer 4/3 is 1).

**updated:** no friction force. The `dynamics` block has viscosity η = 1 pN·s/µm², so each cell has drag γ = 6πηr = 9.42. Temperature 0 in A and B; 298.15 K in C, so the death rule is also tested with thermal motion. Stability: dt = 0.0156 is below γ/k = 0.094.

| Part | Set-up |
|---|---|
| A (updated) | 2000 cells on a 2 µm grid, no contacts, 600 s, every step. `random_death` at 0.002, 0.01, 0.05 /s set in the spec; and 0.01 set through the `death_rates` store, with 0 in the spec |
| B | two cells overlapping (centres 0.8 µm apart), `collisions_complete` k = 100, every step |
| C | one cell growing (`constant_growth` 0.01 µm³/s, `mitosis`) in a 5 µm solid box with `collisions_complete`. `pressure_death` threshold = the 90th percentile of pressure in the last 10 s of a pilot run without death. 400 s, every step |

## Prediction

- **`random_death`:** each step a cell dies with probability q = rate·dt. Survival after n steps is (1 − q)ⁿ; the number alive is binomial.
- **Pressure:** a node's pressure is the sum of the magnitudes of the pair forces on it in the last physics step. For an isolated pair it is the magnitude of the contact force, which the motion gives exactly:
  - base: x′ = x + dt·v + dt²F/m with F = contact − c·v, so |contact| = |m(v′ − v)/dt + c·v|;
  - updated: x′ = x + dt·F/γ at temperature 0, with the reported velocity v′ = Δx/dt, so |contact| = γ·|v′|.
- **`pressure_death`:** behaviours run before physics. So in step n + 1 a cell dies if and only if its pressure after step n exceeds the threshold. This does not depend on the mode.

## Results (base)

**B. Pressure of a pair.** On all 10 contact cell-steps the engine's pressure equals the contact force recovered from the motion, to 1.6·10⁻¹⁴ relative. With no contact the pressure is exactly 0.

**C. `pressure_death`.** The pilot colony reached 124 cells; median pressure 38.3, threshold (90th percentile) 60.4. With death, 15 cells died. The cells predicted from the previous step's pressures were exactly those 15, on exactly those steps: **0 mismatches in 25 600 steps**.

## Results (updated)

**A. `random_death`** (`data/updated/A_random_death.csv`)

| Case | q = rate·dt | q measured (deaths / cell-steps) | z | survival z at 100, 200 … 600 s |
|---|---|---|---|---|
| 0.002 /s | 3.125·10⁻⁵ | (3.001 ± 0.081)·10⁻⁵ | −1.5 | +0.6 … +1.7 |
| 0.01 /s | 1.563·10⁻⁴ | (1.548 ± 0.035)·10⁻⁴ | −0.4 | −0.3 … +1.2 |
| 0.05 /s | 7.813·10⁻⁴ | (7.824 ± 0.17)·10⁻⁴ | +0.1 | all within ±0.3 |
| 0.01 /s via `death_rates` | 1.563·10⁻⁴ | identical, cell for cell, to the spec case | | |

The input-driven run is identical to the spec run because the same seed gives the same random stream. Setting the rate at run time therefore changes nothing but the rate.

**B. Pressure of a pair.** On all 62 contact cell-steps the engine's pressure equals γ·|v′| to 2.5·10⁻¹² relative. The pair stays in contact longer than in base (62 against 10 cell-steps), because without inertia it separates smoothly instead of being thrown apart.

**C. `pressure_death`.** The pilot colony reached 143 cells; median pressure 73.6, threshold 103.9. With death, 10 cells died, exactly the 10 predicted: **0 mismatches in 25 600 steps**.

Figures `figures/<mode>/death.svg`:
- (a) survival curves against N₀(1 − rate·dt)ⁿ (updated only; base shows a note);
- (b) pressure against contact force for the pair;
- (c) the colony with pressure death.

## Findings

1. **Pressure is a force, not a stress.** The port computes it as the sum of the magnitudes of all pair forces on the cell's nodes, not divided by area. A `pressure_death` threshold therefore depends on the collision stiffness, the cell size and the number of contacts (a rod has two nodes, so it sums both).
2. **The pressure scale depends on the mode.** With the same colony and k = 100, the median pressure was 38 in base and 74 in updated. In updated mode cells cannot coast apart, so a crowded colony stays more compressed. A threshold tuned in one mode does not carry over to the other.
3. **Pressure lags by one step.** Death in step n + 1 uses the forces of step n (behaviours run before physics). A cell just pushed by a division dies one step later.
4. **`random_death` is exact.** It is a per-step Bernoulli trial, so the death rate in continuous time is −ln(1 − rate·dt)/dt, slightly above `rate` (by 0.04 % at 0.05 /s with dt = 1/64 s).

## Conclusion

In both modes the pressure that `pressure_death` reads is exactly the summed contact force, and `pressure_death` kills exactly the cells above threshold one step later. In updated mode `random_death` follows its rule, and the `death_rates` input lets another process set the death rate without changing anything else. When choosing a `pressure_death` threshold, remember that pressure is a summed contact force in the units of the collision law, read one step late, and that its size depends on the mode.
