# F11: `eps_adhesion` (an EPS attraction set by each cell's eps level)

**Verdict: PASS.** All 13 cases match the documented formula to within 2×10⁻¹¹ of `strength`. Three properties of the force law are worth knowing (see Conclusion). The most important is that `max_bonds` breaks Newton's third law.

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

attractive, along the line of centres. When `max_bonds` = n > 0, each node keeps only its n nearest partners. The test's predictor (`predict` in the script) applies that rule independently, node by node.

## Measurement

One step from rest. The force on each node is F = m_node·Δx/dt².

## Results

| Case | Max error (/ strength) | Sum of forces | Note |
|---|---|---|---|
| (a) all 6 level pairs, hill 1 | ≤ 2.0e-11 | ≤ 3.1e-12 | amplitude = e_i + e_j; default eps 0.3 is used where no level is set |
| (a) (1, 1), hill 4 | 2.0e-11 | 0 | sigmoidal, half-strength at r = K |
| (b) `max_bonds` 0 and 4 | 1.9e-11 | 0 | identical: every partner within range pulls |
| (b) `max_bonds` 1 | 2.2e-11 | **1.07** | hub pulled only by the r = 1.0 partner (1.5) |
| (b) `max_bonds` 2 | 2.2e-11 | **2.30** | hub pulled by the r = 1.0 and 1.4 partners |
| (c) rod end-on | 8.3e-12 | 0 | only cap 1 pulled (0.9); cap 0 out of range |
| (c) rod side-on | 2.0e-11 | 0 | each cap 0.878, sphere 1.349 |

The errors of about 10⁻¹¹ are rounding in Δx/dt² for cells about 90 µm from the origin. They are not a model difference.

`figures/eps_adhesion.svg`:
- Left: the profile for every level pair and both hill exponents, with the engine as symbols and the formula as lines.
- Right: |F| on each node of the hub group for each `max_bonds`, with bars for the engine and ticks for the prediction.

Data: `data/eps_adhesion.csv`.

## Conclusion

`eps_adhesion` does exactly what its documentation says. The amplitude adds the two cells' levels, unset cells use `eps`, and the Hill profile in centre distance and the cut-off are exact. Rods feel it cap by cap. Three properties follow from the formula and matter when using it:

1. **`max_bonds` breaks Newton's third law.** The limit is applied per node. A far partner that is among *its own* n nearest still pulls the hub, even though the hub does not pull back. With four partners the group's forces summed to 1.07 (`max_bonds` 1) and 2.30 (`max_bonds` 2) instead of zero, so a cluster under this limit gets a net self-propulsion. In a dense colony the imbalances partly cancel, but a colony edge has a systematic one-sided imbalance. A symmetric alternative would be to keep a pair only if each node is among the other's n nearest, or to apply the pair to both nodes whenever either keeps it.
2. **The force does not vanish at the cut-off.** At r = range it drops from strength·amp·K/(K + range) (0.75 for amplitude 2 here) straight to 0. A pair crossing r = range gets a kick of that size within one step. A cut-off where the profile is already small (range ≫ K) keeps the jump small. With the settings here the jump is 25 % of the force at contact.
3. **It depends on centre distance, not the gap, and has no repulsive core.** The force grows towards r = 0 to strength·amp at r = 0, so it relies on a contact force (`collisions` / `collisions_complete`) to keep cells apart. Because it uses centre distance, larger cells feel less pull at contact than smaller ones.
