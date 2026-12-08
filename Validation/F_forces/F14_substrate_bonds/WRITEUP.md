# F14: Substrate bonds (`cell_adhesion` to a surface, applied by `interactions`)

**Verdict: PASS (mode updated).** All 30 checks pass:
- formation kinetics, within 2.4 binomial standard errors;
- the range rule and the per-cap and per-cell limits, exact;
- the spring law and breaking threshold, with heights to 10⁻⁶ µm and lift-off exactly at the predicted force.

The per-cap mode used by Ridges changed on 2026-12-03 to the rule described below. Java's per-cell mode is unchanged.

**Modes.** `max_surface_bonds_per_cap` is a port extension, so base refuses this model. The case runs in updated mode only, at temperature 0. The base-era `friction` and `gravity` forces are refused in updated mode and are replaced by the dynamics block: drag from the viscosity, and the buoyant weight W = Δρ·V·g·10⁻⁶ pN along −y (V = the node's volume; a rod end node carries half the rod). The script sets Δρ to give the wanted weight per node, so "gravity G" becomes "weight W".

## Goal

The Ridges colony is held to the agar by substrate bonds: Java's `CellAdhesion` behaviour forms them, and the `interactions` force applies them, with the port's per-cap limit `max_surface_bonds_per_cap`. The test checks:
- when a node may bond;
- the formation probability per step;
- the per-cap limit, against Java's per-cell limit;
- the bond's spring force and the extension at which it breaks, measured by lifting cells off the floor with a negative buoyant weight (cells lighter than the medium).

## System

`code/composite.yaml` copies the Ridges substrate set-up:
- the floor (y = −10) carries the structure "agar", and cells carry an "adhesin" site;
- the adhesin–agar interaction uses a spring mechanism with k = 1, extension_percentage p = 0.5, spring_offset o = 0 and rate 1/s;
- one bond per cap.

The box is 100 × 20 × 100 µm, periodic in x and z and solid in y. Rods have radius 0.4 and spine 2.0 with equal caps; spheres have r = 0.5. The only force is `interactions`; drag and weight come from the dynamics block. TIME_STEP is 0.01 s.

| Part | Set-up |
|---|---|
| A. kinetics and range rule | viscosity 1; 300 rods lying on the floor, rate 1/s: per cap with a weight of 0.05 pN per node; per cap with no weight; per cap 0.1 µm above the floor, default range and `surface_range` 0.6; Java per-cell mode (`max_surface_bonds` 3) resting on the floor, no weight |
| B. limits | viscosity 1, weight 0.05 pN per node; rate 100/s (a node in range bonds with certainty); 20 rods with per-cap limit 1, 2, 3; Java per-cell mode for 20 rods and 20 spheres; 0.5 s |
| C. lift-off, spheres | one sphere, rate 100/s, viscosity 0.5, an upward weight W; (k, p, o) = (1, 0.5, 0), (1, 0.5, 0.1), (2, 0.5, 0); W = 0.25 … 1.5 W*; 80 s |
| D. lift-off, Ridges rod | k 1, p 0.5, o 0, one bond per cap; W = 0.8 and 1.2 W* per cap |

## Prediction (`adhesion.rs::run_adhesion_per_node`, `interactions.rs::update_bonds`)

- **Per-cap mode: when a node may bond.** A node may bond while its *centre* is within `surface_range` of a face carrying a matching structure. The default range is the node's radius, i.e. touching, with a 10⁻⁹ µm tolerance for a node clamped exactly onto the face. Each step it bonds with probability rate·dt, from the first step, so after N steps P(cap bonded) = 1 − (1 − rate·dt)^N. A node beyond the range never bonds.
- **Java per-cell mode** (unchanged). A node may bond only on a step in which its move ended inside the face, before the solid face clamped it. A cell resting on the floor with no force pressing it never bonds.
- **The bond.** In per-cap mode it is anchored on the face below the node (Java: 0.01 µm inside the box). Its rest length is R = r·(1 + o), the force is k·(d − R) along the bond in both directions, and it breaks once d − R > p·R.
- **Why the weight in A and B is 0.05 pN.** In Java per-cell mode the bond is anchored 0.01 µm inside the box with rest length r, so it pushes a bonded node off the face with k·0.01 = 0.01 pN. The node keeps touching the face, and so keeps bonding on later steps, only if its weight is larger than that. Base used gravity 0.1, a weight of about 0.04 pN on the sphere. A realistic Δρ = 100 kg/m³ gives only 6×10⁻⁴ pN on a rod cap; with it, the first bond lifts each node off the floor and per-cell mode stops at 1 bond per node (2 per rod, 1 per sphere, against the limit 3). A first run with that weight showed exactly this, so the test uses 0.05 pN.
- **Lift-off (updated).** With no inertia the node relaxes straight to the force balance k·(d − R) = W, with no overshoot. The bond holds when W < W* = k·p·R, and the node then sits at y = floor + R + W/k. The approach is geometric, (1 − k·dt/γ)ⁿ, with k/γ ≥ 1/4.7 s here (sphere γ = 6π·0.5·r = 4.71; rod end node across its axis g_perp = 4.07 pN s/µm), so after 80 s the remaining offset is below 10⁻⁷ µm.

## Results

| Part | Result | Prediction / statistic |
|---|---|---|
| A per cap, weight 0.05 pN | 96.5 % of caps bonded after 3 s | 95.1 %; max \|z\| 2.41 over 300 steps |
| A per cap, no weight | identical to the weighted case | same |
| A per cap, 0.1 µm above, default range | 0 bonds | 0 |
| A per cap, 0.1 µm above, range 0.6 | identical to the touching rods | same |
| A Java per cell, resting, no weight | 0 bonds | 0 (Java contact rule) |
| B per cap 1 / 2 / 3 | 2 / 4 / 6 substrate bonds per rod | 2 × limit |
| B Java per cell, max 3 | 3 per rod, 3 per sphere | 3 |
| C sphere, k 1, p 0.5, o 0 (W* = 0.25 pN) | held for W ≤ 0.9 W* at heights 0.5625, 0.625, 0.6875, 0.725; broke at 1.1 and 1.5 W* | heights equal to 6 decimals |
| C sphere, o 0.1 (W* = 0.275 pN) | held ≤ 0.9 W* (0.6188 … 0.7975); broke above | exact |
| C sphere, k 2 (W* = 0.5 pN) | held ≤ 0.9 W*, same heights as k 1 at the same W/W*; broke above | exact |
| D Ridges rod (W* = 0.2 pN per cap) | 0.8 W* (Δρ = −2.56×10⁴ kg/m³): both caps held, height 0.560; 1.2 W*: both bonds broke | exact |

The three bonding conditions in A produce *identical* curves. They use the same seed, and the draws don't depend on height or weight, so whether a cap may bond is the only difference, and it is the same in all three. That is why their lines overlap in the figure.

`figures/updated/substrate_bonds.svg`: (A) fraction of caps bonded against time for all five conditions, against the prediction; (C) the sphere's height during lift-off for each W, with the predicted equilibrium heights dotted. Data (in `data/updated/`): `A_kinetics.csv`, `B_limits.csv` and `CD_liftoff.csv`.

## Conclusion

Substrate bonds form, pull and break exactly as the code documents, and the per-cap limit works as intended: 2, 4 and 6 bonds per rod against Java's 3 per cell. Points to know when running colonies:

1. **Change of 2026-12-03: bonding by distance (per-cap mode).**
   - *Before.* The first run of this test found that Java's contact rule let a cell bond only on steps when something pressed it into the floor. A rod lying on the floor with no downward force got one chance and then never bonded again. In updated mode a realistic buoyant weight (Δρ = 100 kg/m³, 6×10⁻⁴ pN per cap) is too small to keep a per-cell-mode node pressed down against the 0.01 pN of Java's offset anchor, so per-cell mode is a poor fit for updated-mode colonies; use the per-cap mode.
   - *Now.* In the per-cap mode a cap bonds whenever its centre is within `surface_range` of the floor, by default its radius, so a touching cap always qualifies. Set `surface_range` larger to let caps bond from slightly above the floor.
   - *Anchor.* The bond is now anchored on the floor directly below the cap. Java's 0.01 µm offset made the bond of a resting cap slightly compressed: it pushed the cap up 0.01 µm, out of the default range, which blocked a second bond with no gravity.
   - *Unchanged.* Java's per-cell mode keeps both the contact rule and the offset.
   - Rust tests: `crates/simbiotics-core/tests/substrate_bonds.rs`.
2. **The bond pushes as well as pulls.** With spring_offset o > 0 the rest length r·(1 + o) is longer than the distance of a resting cap from its anchor, so the bond pushes the cap up by k·o·r. With o = 0, as in Ridges, a resting cap feels nothing.
3. **Strength in Ridges terms.** One Ridges rod (one bond per cap, k 1, p 0.5) tears off at an upward load of 0.20 pN per cap (k·p·r = 1 × 0.5 × 0.4). A realistic weight is about 300 times smaller (6×10⁻⁴ pN per cap at Δρ = 100 kg/m³), so in updated mode gravity alone never pulls a bonded rod off the floor. Upper layers pulling up on the bottom layer through cell–cell bonds have to beat this to delaminate it. As with the other springs (F12), the bond's pull is largest just before it breaks.
4. **The legacy per-cell mode can be uneven between caps.** The code walks a rod's nodes in order, and a node gains at most one bond per step for each surface structure. In Java per-cell mode the third bond therefore goes back to cap 0: cap 0 gets two and cap 1 one. That comes from reading `adhesion.rs`; this test counted bonds per cell, not per cap. The per-cap mode used by Ridges cannot do this.
