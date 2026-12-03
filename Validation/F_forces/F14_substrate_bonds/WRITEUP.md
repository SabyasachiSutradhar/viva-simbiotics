# F14: Substrate bonds (`cell_adhesion` to a surface, applied by `interactions`)

**Verdict: PASS.** All 31 checks pass:
- formation kinetics, within 2.4 binomial standard errors;
- per-cap and per-cell limits, exact;
- the spring law and breaking threshold, with heights to 10⁻⁶ µm and lift-off exactly at the predicted force.

A cell bonds to the floor only on steps when something presses it in. For the Ridges rod, a lift of 0.33 (in GRAVITY units) per unit mass tears its substrate bonds.

## Goal

The Ridges colony is held to the agar by substrate bonds: Java's `CellAdhesion` behaviour forms them, and the `interactions` force applies them, with the port's per-cap limit `max_surface_bonds_per_cap`. The test checks:
- when a node counts as touching the floor;
- the formation probability per step;
- the per-cap limit, against Java's per-cell limit;
- the bond's spring force and the extension at which it breaks, measured by lifting cells off the floor with negative gravity.

## System

`code/composite.yaml` copies the Ridges substrate set-up:
- the floor (y = −10) carries the structure "agar", and cells carry an "adhesin" site;
- the adhesin–agar interaction uses a spring mechanism with k = 1, extension_percentage p = 0.5, spring_offset o = 0 and rate 1/s;
- one bond per cap.

The box is 100 × 20 × 100 µm, periodic in x and z and solid in y. Rods have radius 0.4 and spine 2.0 with equal caps; spheres have r = 0.5. Forces are friction, gravity and `interactions`. TIME_STEP is 0.01 s.

| Part | Set-up |
|---|---|
| A. kinetics and contact | 300 rods lying on the floor, embedded 0.001 µm, rate 1/s: (i) gravity 0.1 presses them down every step; (ii) gravity 0 |
| B. limits | rate 100/s (a contact bonds with certainty); 20 rods with per-cap limit 1, 2, 3; Java per-cell mode (per-cap 0, `max_surface_bonds` 3) for 20 rods and 20 spheres; 0.5 s |
| C. lift-off, spheres | one sphere, rate 100/s, friction 2, gravity −G (upwards); (k, p, o) = (1, 0.5, 0), (1, 0.5, 0.1), (2, 0.5, 0); G = 0.25 … 1.5 G*; 40 s |
| D. lift-off, Ridges rod | k 1, p 0.5, o 0, one bond per cap; G = 0.8 and 1.2 G* |

## Prediction (`adhesion.rs`, `boundary.rs::collide`, `interactions.rs::update_bonds`)

- **Contact.** A node counts as touching a face in a step if its move in that step ends within one radius of the face, before the solid face clamps it back. A node resting *exactly* at the floor with nothing pressing it is not in contact.
- **Formation.** On the next step, `cell_adhesion` bonds a node in contact with probability rate·dt for each surface structure. With contact on every step, P(cap bonded after N steps) = 1 − (1 − rate·dt)^(N−1).
- **The bond.**
  - It is anchored at the node's (x, z), at y = floor + 0.01.
  - Its rest length is R = r·(1 + o).
  - The force is k·(d − R) along the bond, two-sided, so a compressed bond pushes.
  - It breaks once d − R > p·R.
- **Lift-off.** The bond holds when G < G* = k·p·R/m_node, and the node then sits at y = floor + 0.01 + R + m_node·G/k.

## Results

| Part | Result | Prediction / statistic |
|---|---|---|
| A (i) gravity 0.1 | first bond on step 2; 96.3 % of caps bonded after 3 s | 95.0 %; max \|z\| 2.33 over 300 steps |
| A (ii) gravity 0 | first bond on step 2, then **no more**: 1.2 % of caps after 3 s | one attempt, 1.0 %; max \|z\| 0.41 |
| B per cap 1 / 2 / 3 | 2 / 4 / 6 substrate bonds per rod | 2 × limit |
| B Java per cell, max 3 | 3 per rod, 3 per sphere | 3 |
| C sphere, k 1, p 0.5, o 0 (G* = 0.4775) | held for G ≤ 0.9 G* at heights 0.5725, 0.635, 0.6975, 0.735; broke at 1.1 and 1.5 G* | heights equal to 6 decimals |
| C sphere, o 0.1 (G* = 0.5252) | held ≤ 0.9 G* (0.6288 … 0.8075); broke above | exact |
| C sphere, k 2 (G* = 0.9549) | held ≤ 0.9 G*, same heights as k 1 at the same G/G*; broke above | exact |
| D Ridges rod (mass 1.2064, G* = 0.3316) | 0.8 G*: both caps held, height 0.570; 1.2 G*: both bonds broke | exact |

`figures/substrate_bonds.svg`: (A) fraction of caps bonded against time with and without gravity, against the prediction; (C) the sphere's height during lift-off for each G, with the predicted equilibrium heights dotted. Data: `data/A_kinetics.csv`, `B_limits.csv` and `CD_liftoff.csv`.

## Conclusion

Substrate bonds form, pull and break exactly as the code documents, and the per-cap limit works as intended: 2, 4 and 6 bonds per rod against Java's 3 per cell. Points to know when running colonies:

1. **Bonding needs something pressing the cell into the floor.** Contact is recorded only when a step's move ends inside the floor. A cell lying exactly on the floor with no downward force is never "in contact" and never bonds (A ii: one attempt, then nothing). In Ridges, gravity 0.1 provides the press. If gravity were removed, the bottom layer would keep only bonds formed when collisions happened to push a cap into the floor.
2. **The bond pushes as well as pulls.** It is anchored 0.01 µm above the floor, so a node resting on the floor compresses it slightly and is pushed up by k·(R − r + 0.01). With o = 0 this is k·0.01; the Ridges cap's weight (0.06) beats it. With spring_offset o = 0.1 on a sphere, the push is k·0.06 and exceeds the sphere's weight under gravity 0.1 (0.052), so the bond would lift its own cell off the floor.
3. **Strength in Ridges terms.** One Ridges rod (one bond per cap, k 1, p 0.5) tears off at an upward load of G* = 0.33 per unit mass. That is 3.3 times its weight under GRAVITY 0.1, or 0.20 per cap (k·p·r = 1 × 0.5 × 0.4). Upper layers pulling up on the bottom layer through cell–cell bonds have to beat this to delaminate it. As with the other springs (F12), the bond's pull is largest just before it breaks.
4. **The legacy per-cell mode can be uneven between caps.** The code walks a rod's nodes in order, and a node gains at most one bond per step for each surface structure. In Java per-cell mode the third bond therefore goes back to cap 0: cap 0 gets two and cap 1 one. That comes from reading `adhesion.rs`; this test counted bonds per cell, not per cap. The per-cap mode used by Ridges cannot do this.
