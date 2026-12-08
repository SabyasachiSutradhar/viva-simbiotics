# F11: `eps_adhesion` (an EPS attraction set by each cell's eps level)

**Verdict: PASS (mode updated).** All 13 cases match the documented formula to within 5×10⁻¹² of `strength`, and every group's forces sum to zero (within 1.3×10⁻¹¹).

**Modes.** `eps_adhesion` and per-cell eps levels are port extensions, so base refuses them. The case runs in updated mode only, with viscosity 1 pN s/µm² and temperature 0. The first run of this test found that `max_bonds` broke Newton's third law. The engine was changed on 2026-12-03 to a symmetric "mutual nearest" rule, and the results below are from the rerun (see Conclusion, point 1).

## Goal

`eps_adhesion` is a port extension (not in Java). It pulls together cells that carry EPS. The test checks:
- the Hill profile against the **centre** distance;
- that the amplitude is the **sum** of the two cells' `eps_level`, with the default `eps` for a cell that has none;
- the effect of the hill exponent;
- the cut-off at `range`;
- that the force acts node by node (on rod caps);
- what the `max_bonds` nearest-partner limit does.

## System

`code/composite.yaml` sets up a 200 µm periodic box containing spheres of r = 0.5 and rods of radius 0.4 with spine 2.0, all at rest. Only `eps_adhesion` acts, plus the rod spine, which exerts no force at t = 0. Parameters:
- strength 1.5;
- λ = 2, so K = λ/2 = 1;
- range 3 µm;
- default eps 0.3.

Per-cell levels are set through the composite's `initial_eps_levels`. Each probe group sits in its own slot, 12 µm from the next. TIME_STEP is 0.01 s.

| Case | Set-up |
|---|---|
| (a) profile | Pairs with levels (1, 1), (1, 0.5), (0.5, 0.16), (0.16, 0.16), (1, default), (default, default) at r = 0.1 … 3.3, hill 1; (1, 1) again with hill 4 |
| (b) `max_bonds` | A hub with four partners at r = 1.0, 1.4, 1.8, 2.2 (+x, +y, −x, −y), all at level 1; `max_bonds` ∈ {0, 1, 2, 4} |
| (c) rod | Rod (level 0.5) with a sphere (level 1). End-on: the sphere is 1.5 µm from cap 1 and 3.5 µm from cap 0. Side-on: the sphere is 1.2 µm above the rod's centre, 1.562 µm from each cap |

## Prediction (`forces.rs`, `eps_pair`; `world.rs`, force loop)

For nodes of different cells at centre distance 0 < r < range:

  |F| = strength · (eᵢ + eⱼ) · Kʰ / (Kʰ + rʰ),  K = λ/2,

attractive, along the line of centres. When `max_bonds` = n > 0, a pair acts only if each node is among the *other's* n nearest partners in range ("mutual nearest"), ranked by distance and then by node index. A pair therefore pulls both nodes or neither. The test's predictor (`predict` in the script) applies this rule independently of the engine.

## Measurement

One step of the overdamped update, Δx = dt·M·F, with no noise at temperature 0.
- A sphere: M = 1/γ, γ = 6πηr, so F = γ·Δx/dt.
- A rod end node: M = uu/g_par + (I − uu)/g_perp, with u the rod axis at the start of the step and g_par, g_perp the slender-body drag of one end node (`vk.rod_cap_drag`; 6.69 and 8.13 pN s/µm here). So F = [g_par·uu + g_perp·(I − uu)]·Δx/dt.

## Results

| Case | Max error (/ strength) | Sum of forces | Note |
|---|---|---|---|
| (a) all 6 level pairs, hill 1 | ≤ 4.4e-12 | ≤ 4.5e-12 | amplitude = e_i + e_j; default eps 0.3 is used where no level is set |
| (a) (1, 1), hill 4 | 4.1e-12 | 0 | sigmoidal, half-strength at r = K |
| (b) `max_bonds` 0 and 4 | 4.0e-12 | 1.3e-11 | identical: every partner within range pulls |
| (b) `max_bonds` 1 | 4.0e-12 | 0 (was 1.07) | hub and the r = 1.0 partner pull each other (1.5); the other three partners feel nothing |
| (b) `max_bonds` 2 | 4.2e-12 | 1.3e-11 (was 2.30) | hub pulled by the r = 1.0 and 1.4 partners; the r = 1.8 and 2.2 partners feel nothing |
| (c) rod end-on | 2.4e-12 | 0 | only cap 1 pulled (0.9); cap 0 out of range |
| (c) rod side-on | 2.0e-12 | 0 | each cap 0.878, sphere 1.349 |

The errors of a few 10⁻¹² are rounding in γ·Δx/dt for cells about 90 µm from the origin. They are not a model difference.

`figures/updated/eps_adhesion.svg`:
- Left: the profile for every level pair and both hill exponents, with the engine as symbols and the formula as lines.
- Right: |F| on each node of the hub group for each `max_bonds`, with bars for the engine and ticks for the prediction.

Data: `data/updated/eps_adhesion.csv`.

## Conclusion

`eps_adhesion` does exactly what its documentation says. The amplitude adds the two cells' levels, unset cells use `eps`, and the Hill profile in centre distance and the cut-off are exact. Rods feel it cap by cap. Three properties follow from the formula and matter when using it:

1. **`max_bonds` now conserves momentum, at the cost of leaving some cells unbonded.**
   - *What was wrong.* The first run found that the limit was applied per node: a far partner that had the hub among *its own* n nearest pulled the hub, but the hub didn't pull back. The hub group's forces summed to 1.07 (`max_bonds` 1) and 2.30 (`max_bonds` 2) instead of zero, a net self-propulsion.
   - *The fix* (2026-12-03, `world.rs::eps_bond_cutoffs`). A first pass records each node's n-th nearest partner, ranked by (distance, node index). The force loop then keeps a pair only if each node is within the other's cut-off. The rule is symmetric, so momentum is conserved (now 0 for every `max_bonds`), and no node is pulled by more than n partners, even when distances tie. Rust tests: `crates/simbiotics-core/tests/eps_adhesion.rs`.
   - *The trade-off.* A cell whose nearest partners have all "chosen" someone else gets no pull at all. With `max_bonds` 1, the partners at 1.4, 1.8 and 2.2 all have the hub as their nearest, but the hub picks only the 1.0 partner, so those three feel nothing. In a dense colony most cells have several mutual neighbours, but edge cells can end up unbonded where the old rule pulled them one-sidedly.
   - Ties between partners at exactly equal distance go to the lower *node index*, and the engine reorders nodes for locality, so which tied partner wins is deterministic but not tied to cell ids.
2. **The force does not vanish at the cut-off.** At r = range it drops from strength·amp·K/(K + range) (0.75 for amplitude 2 here) straight to 0. A pair crossing r = range gets a kick of that size within one step. A cut-off where the profile is already small (range ≫ K) keeps the jump small. With the settings here the jump is 25 % of the force at contact.
3. **It depends on centre distance, not the gap, and has no repulsive core.** The force grows towards r = 0 to strength·amp at r = 0, so it relies on a contact force (`collisions` / `collisions_complete`) to keep cells apart. Because it uses centre distance, larger cells feel less pull at contact than smaller ones.
