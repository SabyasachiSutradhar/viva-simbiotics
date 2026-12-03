# B02: Cell death (`random_death`, `pressure_death`)

**Verdict: PASS (10/10).**
- `random_death` kills each cell with probability rate·dt per step, at three rates.
- A rate set at run time through the `SimbioticsProcess` `death_rates` input behaves identically to one set in the spec.
- A cell's pressure is exactly the summed magnitude of its contact forces.
- `pressure_death` kills exactly the cells whose pressure in the previous step exceeded the threshold: on every one of 25 600 steps.

## Goal

Check the two death behaviours against their rules in `behaviour.rs`:
- `random_death` (a port extension);
- `pressure_death` (Java `PressureDeath`);
- the pressure they read (`world.rs` force pass);
- the composite input through which another process sets the death rate.

## System

`code/composite.yaml`:
- spheres r = 0.5 µm (m = 0.5236), friction c = 2;
- TIME_STEP 1/64 s (binary-exact, so the composite clock never skips a step);
- the `death_rates` input wired to a store.

| Part | Set-up |
|---|---|
| A | 2000 cells on a 2 µm grid, no contacts, 600 s, every step. `random_death` at 0.002, 0.01, 0.05 /s set in the spec; and 0.01 set through the `death_rates` store, with 0 in the spec |
| B | two cells overlapping (centres 0.8 µm apart), `collisions_complete` k = 100, every step |
| C | one cell growing (`constant_growth` 0.01 µm³/s, `mitosis`) in a 5 µm solid box with `collisions_complete`. `pressure_death` threshold = the 90th percentile of pressure in the last 10 s of a pilot run without death (100.7). 400 s, every step |

## Prediction

- **`random_death`:** each step a cell dies with probability q = rate·dt. Survival after n steps is (1 − q)ⁿ; the number alive is binomial.
- **Pressure:** a node's pressure is the sum of the magnitudes of the pair forces on it in the last physics step. For an isolated pair it is the magnitude of the contact force, which the motion gives exactly: |F| = |m(v′ − v)/dt + c·v|.
- **`pressure_death`:** behaviours run before physics. So in step n + 1 a cell dies if and only if its pressure after step n exceeds the threshold.

## Results

**A. `random_death`** (`data/A_random_death.csv`)

| Case | q = rate·dt | q measured (deaths / cell-steps) | z | survival z at 100, 200 … 600 s |
|---|---|---|---|---|
| 0.002 /s | 3.125·10⁻⁵ | (3.001 ± 0.081)·10⁻⁵ | −1.5 | +0.6 … +1.7 |
| 0.01 /s | 1.563·10⁻⁴ | (1.548 ± 0.035)·10⁻⁴ | −0.4 | −0.3 … +1.2 |
| 0.05 /s | 7.813·10⁻⁴ | (7.824 ± 0.175)·10⁻⁴ | +0.1 | all within ±0.3 |
| 0.01 /s via `death_rates` | 1.563·10⁻⁴ | identical, cell for cell, to the spec case | | |

The input-driven run is identical to the spec run because the same seed gives the same random stream. Setting the rate at run time therefore changes nothing but the rate.

**B. Pressure of a pair.** On all 12 contact steps (the pair separates within 0.2 s), the engine's pressure equals the contact force recovered from the motion, to 2·10⁻¹⁴ relative. With no contact the pressure is exactly 0.

**C. `pressure_death`.**
- The pilot colony reached 143 cells; median pressure 72.5.
- With death, the colony reached 130 cells.
- 13 cells died. The cells predicted from the previous step's pressures were exactly those 13, on exactly those steps: **0 mismatches in 25 600 steps**.

Figure `figures/death.svg`:
- (a) survival curves against N₀(1 − rate·dt)ⁿ;
- (b) pressure against contact force for the pair;
- (c) the colony with pressure death.

## Findings

1. **Pressure is a force, not a stress.** The port computes it as the sum of the magnitudes of all pair forces on the cell's nodes, not divided by area. A `pressure_death` threshold therefore depends on:
   - the collision stiffness;
   - cell size;
   - the number of contacts (a rod has two nodes, so it sums both).

   Here the median was 72 with k = 100, so thresholds do not carry over between force laws.
2. **Pressure lags by one step.** Death in step n + 1 uses the forces of step n (behaviours run before physics). A cell just pushed by a division dies one step later, after the colony has already moved once.
3. **`random_death` is exact.** It is a per-step Bernoulli trial, so the death rate in continuous time is −ln(1 − rate·dt)/dt, slightly above `rate` (by 0.04 % at 0.05 /s with dt = 1/64 s).

## Conclusion

Both death behaviours, and the pressure that `pressure_death` reads, do exactly what the code specifies. The `death_rates` input lets another process set the death rate without changing anything else. When choosing a `pressure_death` threshold, remember that pressure is a summed contact force in the units of the collision law, read one step late.
