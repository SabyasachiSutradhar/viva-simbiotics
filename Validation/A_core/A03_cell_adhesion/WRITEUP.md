# A03: Cell–cell adhesion (Java `CellAdhesion` bonds, applied by `interactions`)

**Verdict: PASS (23/23)**, after one engine fix to `max_cell_bonds`, which now counts as Java does (see Findings).
- Formation kinetics within 1.5 s.e.
- The contact rule exact to 10⁻⁹ µm.
- Spring trajectories identical to the integrator: error 0.0.
- Breaking exactly one step after the threshold.
- The bond cap as in Java.
- Aggregation rising monotonically with bond rate.

## Goal

Check, one ingredient at a time:
- when two touching cells bond;
- the force the bond exerts;
- when it breaks;
- how the per-cell bond cap works;
- what these rules do to a population (aggregation, cf. Naylor et al. 2017, Fig. 6).

This is the composite port of validation 03. Its numbers are in `data/*_v1.csv`.

## System

`code/composite.yaml`:
- spheres r = 1 µm, each with one adhesin site;
- one interaction ad–ad with a spring mechanism (k, spring_offset o, extension_percentage p, rate);
- forces `interactions` and friction c = 2; no collisions unless stated;
- TIME_STEP 0.02 s.

| Part | Set-up |
|---|---|
| A. kinetics | 300 pairs, centres 1.9 µm apart, 6 µm between pairs, every step. Rate 0.5, 1 and 2 /s; rate 1 with local_factor 0.25 on the lower-id cell of each pair, and separately on the higher-id cell |
| B. contact | a pair exactly 2r apart, and 2r − 10⁻⁹ apart; rate·dt = 1 |
| C. spring | a pair from 1.9 µm; rate·dt = 1; (k, o) = (5, 0), (5, 0.1), (40, 0.1), (40, 0.3); 60 s |
| D. breaking | no friction; pair launched apart at ±2 µm/s; k 5, o 0.1, p = 0.2, 0.5, 0.8; plus p 0.5 at ±0.5 µm/s |
| E. cap | a hub touching 6 partners on ±x, ±y, ±z at 1.9 µm (partners 2.69 µm apart, not touching); max_cell_bonds 2; rate·dt = 1; hub created first (smallest id) or last (largest id) |
| F. aggregation | 250 cells, brownian 2, collisions_complete, k 40, 40 µm solid box, 600 s; rate 0 – 1 /s |

## Prediction (`adhesion.rs::run_adhesion`, `interactions.rs`; Java `CellAdhesion.cellAdhesion`)

- **Contact.** Centres must be *strictly* closer than r_a + r_b.
- **Formation.** Only the node with the smaller id of a pair attempts, once per step, with probability q = local_factor(lower id)·rate·dt. So P(no bond after n steps) = (1 − q)ⁿ, and a pair bonds at about `rate`, not 2·rate. The higher-id cell's local_factor plays no part.
- **Force.** The rest length is R = (r_a + r_b)(1 + o), and the force k(d − R) acts along the line of centres on both cells.
- **Breaking.** The bond is checked at the start of each step against the positions left by the previous step. It is removed in the first step after d − R > p·R, so it pulls once more at the stretched length.
- **Cap.** A cell's own cap is checked once per node, *before* its contact loop. The partner's cap is checked before each bond, and both counters rise as soon as a bond forms.
  - A hub with the smallest id makes all its attempts itself and bonds all 6 contacts in one pass. This is a Java quirk, kept.
  - A hub with the largest id is bonded by its partners in turn, and the partners stop when its counter reaches 2.

## Results

| Part | Check | Result |
|---|---|---|
| A | q per step, rate 0.5 / 1 / 2 | 0.0109 ± 0.0006 / 0.0215 ± 0.0012 / 0.0379 ± 0.0021 against 0.01 / 0.02 / 0.04 (+1.4, +1.2, −1.0 s.e.) |
| A | rate 1, local_factor 0.25 on the lower-id cell | 0.00522 ± 0.00030 against 0.005 (+0.7 s.e.) |
| A | rate 1, local_factor 0.25 on the higher-id cell | identical, pair for pair, to rate 1 with local_factor 1: the higher-id cell's factor is never used |
| B | centres exactly 2r apart, then 2r − 10⁻⁹ | no bond in 100 steps; then a bond after 1 step |
| C | trajectory against the integrator in numpy (two bodies, spring and friction) | max \|Δx\| = 0.0 in all four cases |
| C | separation after 60 s | 2.00000005, 2.20000014, 2.19999997, 2.59999992 against R = 2.0, 2.2, 2.2, 2.6 |
| D | p = 0.2 / 0.5 / 0.8 | d crosses 2.64 / 3.30 / 3.96 at steps 10 / 18 / 28; the bond is present after that step and gone after the next |
| D | p 0.5, v 0.5 | max d 2.918 < 3.30; the bond holds |
| E | hub first / hub last, max_cell_bonds 2 | 6 / 2 bonds after 1 and after 5 steps |
| F | rate 0, 0.02, 0.05, 0.1, 0.3, 1 /s | bonds 0, 31, 50, 132, 369, 596; mean aggregate 1.00, 1.14, 1.24, 1.63, 3.57, 7.81 cells; largest 1, 4, 5, 12, 17, 36 |

Part F agrees with v1 at rate 1 exactly (596 bonds, 7.81, 36), and within run-to-run spread at the lower rates (v1: 27, 59, 142, 363 bonds).

Figures:
- `figures/adhesion_rules.svg`: (a) the unbonded fraction against (1 − q)ⁿ; (b) the spring relaxing to R; (c) separation until break.
- `figures/aggregation.svg`: aggregate size against time and against rate.

Data:
- `data/A_first_bond_times.csv`, `C_separation.csv`, `D_breaking.csv`, `E_cap.csv`, `F_aggregation.csv`;
- `checks.csv`: every check and its verdict.

## Findings

1. **Fixed: `max_cell_bonds` did not stop a high-id hub.** Java runs cells one after another, and each new bond immediately increments both cells' counters (`cellBondFormed()` on each). The port evaluated every cell against counters frozen at the start of the step, so in one step every lower-id partner could bond the same hub.
   - Before the fix, the hub in E was bonded 6 times against a cap of 2.
   - Now `Scratch::cell_bonds_to` carries the bonds formed towards each cell earlier in the step, the same way the effect list is carried, and both cap checks use it. Hub last now gets 2 bonds.
   - The Java quirk that the hub's *own* cap is checked only before its contact loop is kept: hub first still gets 6.
   - The same live counting applies in the per-cap substrate mode.
   - Rust test: `crates/simbiotics-core/tests/cell_adhesion_cap.rs`.
   - At ordinary rates (rate·dt ≪ 1) two partners rarely bond one cell in the same step, so models change little. Dense colonies with high rates are where the cap was overshot.
2. **A pair bonds at `rate`, not 2·rate.** v1's header predicted 2λ because both cells run the behaviour, but only the lower-id node attempts, so the pair rate is lf·rate. v1's own fits (λ/rate = 1.09, 1.08, 0.95) already showed this.
3. **local_factor is asymmetric.** Only the attempting (lower-id) cell's local_factor counts. Two species with different local_factors therefore bond at a rate that depends on which cell was created first.
4. **Strict contact.** Cells exactly touching never bond. A lattice laid out at exactly 2r spacing produces no adhesion at all.
5. **A bond outlives its threshold by one step.** It is removed in the step after it is over-stretched, so it pulls once at d > R(1 + p). The maximum force is therefore slightly above k·p·R. With large steps per dt (fast pulling) the overshoot can be a sizeable fraction of p·R: at 2 µm/s, d reached 2.703 against a threshold of 2.64.
6. **Java's `return` on a non-matching contact** (kept in `run_adhesion`): if a cell meets a contact whose sites have no interaction with its own, it stops checking all its remaining contacts for that step. This doesn't matter with one site type, as here. It can suppress bonding in mixed-species models, depending on the order of the neighbour list. Not tested here.

## Conclusion

Cell–cell bonds form, pull and break exactly as Java's `CellAdhesion` and the port's `interactions` force specify:
- formation is a per-step Bernoulli trial made by the lower-id cell;
- the bond is a linear spring to (r_a + r_b)(1 + offset);
- it breaks one step after exceeding (1 + extension_percentage) of its rest length.

The bond cap now counts the way Java does. Aggregation rises smoothly with the bond rate, with no bonds at rate 0.
