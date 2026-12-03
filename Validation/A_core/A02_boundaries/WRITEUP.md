# A02: Boundary conditions

**Verdict: PASS**, after one engine fix to the crossing counters.
- **Part A:** all 14 deterministic one-cell trajectories (7 kinds × 2 speeds) follow the documented rule to 10⁻¹⁴ µm, with exact counters and removal step.
- **Part B:** all 14 population checks pass.

The fix: a node crossing counting faces on two axes in one step was counted on only one. The counters now count every face (details below).

## Goal

Show that each of the seven boundary kinds applies its documented rule exactly, and measure its effect on a population of random walkers against analytic predictions. This is the composite port of validation 02. The original had no pass criteria; its numbers are in `data/summary_v1.csv`.

## System

`code/composite.yaml`; the script sets the kind and the start positions.

- **A. Rules.** One sphere (r = 0.5 µm) in a 10 µm box, with no forces and the tested kind on x. Two launches along +x:
  - 1 µm/s from x = 3.5;
  - 40 µm/s from x = 0, fast enough to sink more than 3 µm into a friction wall within one step.

  TIME_STEP 0.1 s, 40 steps, recorded every step.
- **B. Populations.**
  - 500 spheres (r = 1 µm) with no contact force, i.e. independent random walkers, in a 40 µm cube with the tested kind on all six faces.
  - Forces: brownian B = 3 and friction c = 2, so D = B²/(6c²) = 0.375 µm²/s and τ = m/c = 2.1 s.
  - TIME_STEP 0.05 s, 1500 s, sampled every 5 s (every 1 s for no_return).
  - Starts are uniform over the region a centre may occupy, |x| < L/2 with L = 40 − 2r = 38 µm. For no_return all cells start at the centre (see below).

## Prediction (`boundary.rs`, `Bounds::collide`, applied after each position update)

A node "touches" a face when its centre is within r of it.

| Kind | Rule | Population prediction |
|---|---|---|
| solid | centre clamped to face ∓ r, velocity reversed (× elasticity 1) | \|x\| ≤ L/2; uniform; MSD from the start = 6[L²/12 − Σ_odd 8L²/(nπ)⁴·e^{−(nπ)²Dt/L²}] → L²/2 |
| friction | velocity reversed; clamped only once the centre has sunk more than 3 µm past the touching point | L/2 < max\|x\| ≤ L/2 + 3 |
| periodic | once the *centre* is past the face: moved to the opposite side, 0.01 µm further in (Java's offset) | \|x\| ≤ box/2; uniform over the box; unwrapped MSD free |
| cyclical_counting | periodic, plus +1 on that face's counter | per axis, max − min counter = net wraps from unwrapping; total ≥ wraps seen at 5 s |
| inactive | nothing | free MSD |
| bactostat | nothing, but +1 on the counter on **every step** the centre is beyond the face | counter = Σ over steps of coordinates beyond a face |
| no_return | the cell is removed | exit-time distribution of the same discrete walk |

The free MSD of a walker that starts at rest, as all cells here do, is 6D[t − 2τ(1 − e^{−t/τ}) + (τ/2)(1 − e^{−2t/τ})] → 6D(t − 3τ/2). The familiar t − τ(1 − e^{−t/τ}) assumes the velocity is already stationary at t = 0.

## Results

**Part A.** Every recorded position equals the reference rule to ≤ 1.1·10⁻¹⁴ µm, and the counters agree exactly:
- cyclical_counting: 1 and 16 wraps;
- bactostat: 25 and 39 steps outside;
- no_return: the cell is removed on the first step its centre is more than r inside the face.

`figures/A_rules.svg` shows the friction wall letting the fast cell sink to exactly −7.5 µm (face − 3 + r) without being clamped.

**Part B.**

| Check | Result | Verdict |
|---|---|---|
| solid: \|x\| ≤ L/2 | max 19.000000 | PASS |
| solid: final x, y, z uniform (KS) | p = 0.66 | PASS |
| solid: MSD, mean over 500–1500 s | 654.1 against 650.7 µm² (+0.24 s.e.) | PASS |
| friction: L/2 < max\|x\| ≤ L/2 + 3 | 19.73 | PASS |
| periodic / counting: \|x\| ≤ 20 | 19.999989 | PASS |
| periodic: final positions uniform (KS) | p = 0.54 | PASS |
| periodic: D from unwrapped MSD | 0.3576 ± 0.0148 against 0.375 (−1.2 s.e.) | PASS |
| inactive: D | 0.3574 ± 0.0148 (−1.2 s.e.) | PASS |
| cyclical_counting: max − min = net wraps | (−6, 23, −6) both; totals 6188 / 5811 / 6228 ≥ 4590 / 4301 / 4494 seen | PASS |
| bactostat: counter = coordinate-steps outside | 18 041 171 against 18 086 600 estimated from 5 s samples (−0.25 %) | PASS |
| no_return: exit times against the exact discrete walk (two-sample KS) | p = 0.12; mean 252.6 ± 6.8 s against 245.8 s | PASS |
| periodic ≡ cyclical_counting, inactive ≡ bactostat trajectories | identical | PASS |

`figures/B_population.svg`: (a) final positions; (b) MSD against the reflecting-cube series and the free curve; (c) no_return survival; (d) the range each kind lets a centre reach.

Data:
- `data/A_rules.csv`, `B_checks.csv`, `B_msd_population.csv`;
- `B_positions_<kind>.csv`: 100 cells, about 30 times each.

## Findings

1. **Fixed: the crossing counters lost simultaneous crossings.** `CollideResult.crossed` held one (axis, face), so a node crossing faces on two axes in one step was counted only on the later axis. Java counts each axis in its own boundary object.
   - In this run 12 of about 18 000 crossings were lost (8 on x, 4 on y), and the net x count read −2 where unwrapping gave −6.
   - The bactostat counter read 37 % low, because a cell far outside an open box is usually beyond two or three faces at once.
   - `crossed` is now a per-face bit mask (`agent.rs`, `boundary.rs`). After the fix the net counts match exactly and bactostat agrees within 0.25 %.
   - Unit test: `boundary.rs::crossing_two_axes_in_one_step_counts_both`. The Python binding `World.boundary_crossings()` was added to read the counters.
2. **`bactostat` counts steps, not crossings.** It adds 1 on every step a centre is beyond a face, so it measures how long cells have spent outside, not how many have left. Java's `BactostatTestBoundary` does the same, and also pushes the cell 0.01 µm further out each time, which the port does not. Kept as in Java; to count cells that leave, use `no_return`, or compare population against time.
3. **Inertia delays absorption.** The continuum absorbing-cube series predicts a mean exit time of 216.5 s; the engine gives 252.6 s, 17 % later.
   - A numpy simulation of the engine's own discrete walk (uniform kicks, the same integrator, 20 000 walkers) gives 245.8 s and agrees with the engine (KS p = 0.12).
   - With the mass reduced so τ = dt, the same simulation gives 218 ± 1 s, the series value.
   - The delay grows with the persistence time τ = m/c: a walker that carries its velocity for 2 s behaves like a diffuser facing walls about 1 µm further away.
   - The first attempt also started cells uniformly, including within a ballistic step of the wall. That fails even against the series, so no_return now starts every cell at the centre.
4. **friction is not a wall with a 3 µm cushion.** It reverses the velocity on every step the cell is in contact, and clamps only past 3 µm. A slow cell is turned back within one step (max |x| = 19.73 here, 0.73 µm past the touching point). Only a step longer than about 3 µm reaches the clamp.
5. **Periodic wraps happen when the centre leaves, not the surface.** Each wrap re-enters 0.01 µm inside the opposite face (Java's offset). Positions therefore span the whole box, ±20 µm, not ±L/2.

## Conclusion

All seven boundary kinds do what the code documents, step by step and in population statistics:
- reflecting kinds keep cells uniform and confine the MSD exactly as the reflecting-cube series predicts;
- periodic kinds are transparent;
- open kinds are free;
- no_return removes cells with the exit-time distribution of the underlying walk.

The crossing counters were wrong for simultaneous crossings and are fixed. bactostat's per-step counting is Java's behaviour and is documented here.
