# A02: Boundary conditions

**Verdict: PASS in both modes.**
- **base** (Java Newtonian dynamics): 14/14 rule checks and 14/14 population checks.
- **updated** (overdamped dynamics): 14/14 rule checks and 14/14 population checks.

An earlier engine fix to the crossing counters (simultaneous crossings on two axes) is described under Findings.

## Goal

Show that each of the seven boundary kinds applies its documented rule exactly. Then measure its effect on a population of random walkers against analytic predictions, in both model modes. This is the composite port of validation 02. The original had no pass criteria; its numbers are in `data/summary_v1.csv`.

## System

`code/composite.yaml`; the script sets the mode, the kind and the start positions. Outputs are in `data/<mode>/` and `figures/<mode>/`.

**A. Rules.** One sphere (r = 0.5 µm) in a 10 µm box, TIME_STEP 0.1 s, 40 steps, recorded every step.
- base: no forces. The cell is launched along +x at 1 µm/s from x = 3.5, and at 40 µm/s from x = 0. The tested kind is on x.
- updated: there is no velocity memory, so a launch does nothing. Instead the cell is pulled along −y by a buoyant weight, at temperature 0. With η = 10⁻³ pN·s/µm², the weight moves it at W/γ = 1 µm/s from y = −3.5 (Δρ = 1834 kg/m³) and at 40 µm/s from y = 0 (Δρ = 73 348 kg/m³). The tested kind is on y. These are the mirror images of the base cases.

**B. Populations.** 500 spheres (r = 1 µm) with no contact force, so they are independent random walkers, in a 40 µm cube with the tested kind on all six faces. TIME_STEP 0.05 s, 1500 s, sampled every 5 s (every 1 s for no_return). Starts are uniform over |x| < L/2 with L = 40 − 2r = 38 µm; for no_return all cells start at the centre.
- base: brownian B = 3 and friction c = 2, so D = B²/(6c²) = 0.375 µm²/s. The base mass is πr³, so τ = m/c = 1.57 s.
- updated: thermal noise at 298.15 K with η = kT/(6πrD) = 5.82·10⁻⁴ pN·s/µm², so D = kT/(6πηr) = 0.375 µm²/s as well, and τ = 0.

## Prediction (`boundary.rs`, `Bounds::collide`, applied after each position update)

A node "touches" a face when its centre is within r of it. The position rules are the same in both modes. The velocity reversal matters only in base: in updated the next step does not use the velocity.

| Kind | Rule | Population prediction |
|---|---|---|
| solid | centre clamped to face ∓ r; velocity reversed | \|x\| ≤ L/2; uniform; MSD from the start = 6[L²/12 − Σ_odd 8L²/(nπ)⁴·e^{−(nπ)²Dt/L²}] → L²/2 |
| friction | velocity reversed; clamped only once the centre has sunk more than 3 µm past the touching point | L/2 < max\|x\| ≤ L/2 + 3 |
| periodic | once the *centre* is past the face: moved to the opposite side, 0.01 µm further in (Java's offset) | \|x\| ≤ box/2; uniform over the box; unwrapped MSD free |
| cyclical_counting | periodic, plus +1 on that face's counter | per axis, max − min counter = net wraps from unwrapping; total ≥ wraps seen at 5 s |
| inactive | nothing | free MSD |
| bactostat | nothing, but +1 on the counter on **every step** the centre is beyond the face | counter = Σ over steps of coordinates beyond a face |
| no_return | the cell is removed | exit times of the same discrete walk |

**Re-derived for updated mode.**
- **Part A.** With T = 0 the cell moves by exactly −(W/γ)·dt per step. The reference applies the same position rules and never reverses the motion. So a solid wall holds the cell at face + r. A friction wall lets it sink step by step until it is more than 3 µm past the touching point, then puts it back at face + r, and it sinks again.
- **solid.** Clamping a Gaussian step (s.d. σ = √(2D·dt) = 0.19 µm) onto the face is not an exact reflection. It leaves a small excess of cells exactly at the face, of weight about 0.8σ/L ≈ 0.4 % per face. That is below what the uniformity and MSD checks can resolve, so the reflecting-cube predictions stand.
- **friction.** Nothing turns a cell back until it has sunk 3 µm. The range is therefore still L/2 < max|x| ≤ L/2 + 3, but cells now use most of that cushion.
- **Free MSD.** base, from rest: 6D[t − 2τ(1 − e^{−t/τ}) + (τ/2)(1 − e^{−2t/τ})]. updated: exactly 6Dt.
- **no_return.** The reference is a numpy simulation of the mode's own discrete walk, 20 000 walkers from the centre. In updated that walk is i.i.d. Gaussian steps of variance 2D·dt per axis.

## Results

**Part A.** Every recorded position equals the reference rule, and the counters agree exactly, in both modes.

| Mode | max \|x − ref\| | cyclical_counting wraps | bactostat steps outside |
|---|---|---|---|
| base | 1.1·10⁻¹⁴ µm | 1 and 16 | 25 and 39 |
| updated | 2.8·10⁻¹⁴ µm | 1 and 16 | 25 and 39 |

no_return removes the cell on the first step its centre is less than r from the face, in both modes.

**Part B.**

| Check | base | updated |
|---|---|---|
| solid: \|x\| ≤ L/2 | max 19.000000 | max 19.000000 |
| solid: final positions uniform (KS) | p = 0.73 | p = 0.80 |
| solid: MSD, mean over 500–1500 s (pred. 650.7 µm²) | 655.9 (+0.36 s.e.) | 650.2 (−0.03 s.e.) |
| friction: L/2 < max\|x\| ≤ L/2 + 3 | 20.30 | 22.00 |
| periodic / counting: \|x\| ≤ 20 | 19.9998 | 19.99996 |
| periodic: final positions uniform (KS) | p = 0.54 | p = 0.14 |
| periodic: D from unwrapped MSD (pred. 0.375) | 0.3576 ± 0.0148 (−1.2 s.e.) | 0.3892 ± 0.0155 (+0.9 s.e.) |
| inactive: D | 0.3575 ± 0.0147 (−1.2 s.e.) | 0.3890 ± 0.0155 (+0.9 s.e.) |
| cyclical_counting: max − min = net wraps | (−7, 23, −7) both | (−16, 19, −29) both |
| bactostat: counter against the 5 s estimate | −0.25 % | −0.24 % |
| no_return: exit times against the discrete walk (KS) | p = 0.06; mean 250.3 ± 6.8 s against 242.3 s | p = 0.79; mean 213.2 ± 5.7 s against 218.5 s |
| periodic ≡ cyclical_counting, inactive ≡ bactostat | identical | identical |

The continuum absorbing-cube series gives a mean exit time of 216.5 s.

Figures (per mode): `figures/<mode>/A_rules.svg` (the one-cell rules) and `figures/<mode>/B_population.svg` (final positions, MSD, no_return survival, range reached).

Data (per mode): `data/<mode>/A_rules.csv`, `B_checks.csv`, `B_msd_population.csv`, `B_positions_<kind>.csv`.

## Findings

1. **Earlier fix: crossing counters lost simultaneous crossings.** `CollideResult.crossed` used to hold one (axis, face), so a node crossing faces on two axes in one step was counted only once. It is now a per-face bit mask (`agent.rs`, `boundary.rs`; test `crossing_two_axes_in_one_step_counts_both`). The counters match exactly in both modes.
2. **`bactostat` counts steps, not crossings**, as Java's `BactostatTestBoundary` does. It measures time spent outside, not cells that left.
3. **Inertia delays absorption in base only.** In base the mean exit time is 242–250 s against the series' 216.5 s, because a walker carries its velocity for τ = 1.57 s. In updated there is no inertia and the discrete walk gives 218.5 s, within 1 % of the series. The small excess is because the walk is checked only once per step, so excursions past the face between steps are missed.
4. **friction behaves differently in the two modes.** In base it reverses the velocity on every contact step, so a slow cell is turned back within one step (max |x| = 20.30, 1.3 µm past the touching point). In updated the reversal has no effect. A diffusing cell wanders freely into the 3 µm cushion and is only put back once it is past it (max |x| = 22.00). So in updated mode a friction wall is effectively a solid wall 3 µm further out, with a reset to the inner face.
5. **More counted wraps in updated.** cyclical_counting's total counts are about 55 000 per axis in updated against about 7 000 in base, for similar net wraps. An overdamped walker's path is rough at every scale, so it crosses a face back and forth many times per visit. A base walker moves smoothly over times shorter than τ.
6. **Periodic wraps happen when the centre leaves, not the surface**, and re-enter 0.01 µm inside the opposite face. Positions span the whole box, ±20 µm.

## Conclusion

All seven boundary kinds apply their documented position rules exactly in both modes, and their population effects match the analytic predictions. The only difference between the modes is the velocity reversal. It shapes base trajectories at walls, but it has no effect in updated mode, where the friction wall becomes a 3 µm cushion with a reset.
