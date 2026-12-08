# F13: `site_adhesion` (site-to-site spring bonds, the Ridges model's cell–cell adhesion)

**Verdict: PASS (mode updated).** All six rules in `sitebonds.rs` behave as documented: the bond force, attachment kinetics, slot and partner limits, site placement, Bell detachment, and the hand-over at division. Forces match to within 3×10⁻¹² of `strength`. The stochastic parts match their exact discrete-time predictions within 3.4 standard errors at every time point. Two behaviours are worth knowing: attachment does not prefer the nearest site, and a rod divided before it is ready yields two short daughters whose span is r longer than its own.

**Modes.** `site_adhesion` and per-cell eps levels are port extensions, so base refuses them. The case runs in updated mode only: viscosity 1 pN s/µm², temperature 0. No part relied on random motion. Parts B, C, D and F use strength 0, so nothing moves. Part E used to hold the spheres still by making them heavy; the overdamped update has no mass, so it now holds them with a huge viscosity instead.

## Goal

`site_adhesion` is the cell–cell bond used by `biofilm_bacillus_SiteBonds_Ridges.py`. Each cell carries binding sites:
- a rod has `sites` of them along its spine;
- a sphere has one, at its centre.

Sites within `range` attach stochastically, pull as tension-only springs, detach at a force-dependent (Bell) rate, and are handed over when a rod divides. Each rule is tested on its own.

## System

`code/composite.yaml` sets up a 400 µm periodic box containing spheres of r = 0.5 and rods of radius 0.4 with spine 2.0 and equal caps. Forces are `site_adhesion` and `interactions` (the rod spine). Levels are set with `initial_eps_levels`, groups sit 20 µm apart, and TIME_STEP is 0.01 s. The script edits the force parameters for each part:

| Part | Parameters | Cells |
|---|---|---|
| A. force | strength 4, range 1, rate 10⁶ (attaches at the first try), sites 3, slots 4, k0 0 | sphere pairs at gaps −0.1 … 1.1 (levels 1, 1); gap 0.5 with levels (1, 0.5), (0.4, 0.4), (2, 2); a sphere 0.3 above a rod's middle; parallel rods 1.2 apart |
| B. attachment | strength 0 (nothing moves), k0 0 | 300 sphere pairs at gap 0.3 for each of: rate 2 with e = 1, T = dt; e = 0.5, T = dt; e = 1, T = 0.25 s |
| C. limits | range 0.5, strength 0 | a hub sphere with 6 partners at gap 0.3, slots 1, 2, 4, 6; two spheres; 40 parallel rod pairs (range 1) |
| D. site placement | range 0.03, strength 0, sites 1, 2, 3, 5 | spheres 0.01 off each expected site; decoys 0.01 off the midpoints between sites, around a second rod; probes cycle around the axis so none can bond to another |
| E. Bell detachment | strength 2, k0 0.2, f0 0.5; viscosity 10⁹ pN s/µm², so a loaded sphere moves only dt·F/γ ≈ 10⁻¹² µm per step and stretch and load stay fixed | 300 pairs each: slack (gap −0.1, F = 0); gap 0.5 with e = 0.5 (F = 0.5) and e = 1 (F = 1) |
| F. division | range 0.3, strength 0 | a rod with spheres off site 0 (x = −1), near the middle (x = ±0.2) and off site 2 (x = +1); after one step `divide_cell(ratio 0.5)` |

## Prediction (`sitebonds.rs`, `world.rs` site passes)

- **A.** The force is F = strength · e · max(d − r_a − r_b, 0) along the line between the two sites, where e is the mean of the two levels, each clipped to 0..1. A rod site at fraction s puts (1 − s)·F on cap 0 and s·F on cap 1. The prediction is built from the bonds the engine reports (`World.site_bond_points()`). A bond formed in a step acts from the next step. The force is read from the second step of the overdamped update (Δx = dt·M·F, no noise): F = γ·Δx/dt for a sphere (γ = 6πηr), and F = [g_par·uu + g_perp·(I − uu)]·Δx/dt for a rod end node, with u the axis at the start of the step and the slender-body drag from `vk.rod_cap_drag`.
- **B.** An attempt is made every T (on steps where step % every = 0) and succeeds with probability 1 − exp(−rate·e·T). After N steps the bonded fraction is 1 − exp(−rate·e·T·⌊(N − 1)/every + 1⌋).
- **C.** A site holds at most `slots` bonds and at most one bond to a given partner cell.
- **D.** Sites sit at fractions j/(sites − 1), ends included; a single site sits at the middle.
- **E.** Each step adds k0·e^{F/f0}·dt to the bond's hazard, and the bond detaches once the hazard reaches its unit-exponential budget. Survival after N steps is therefore exactly exp(−k0·e^{F/f0}·dt·(N − 1)).
- **F.** Each bond moves to the new site nearest its old site position. Ties within 10⁻⁶ µm go to the site nearer the partner.

## Results

| Part | Result | Error / statistic |
|---|---|---|
| A. sphere gaps | 1 bond for gap < 1, none at 1.1; \|F\| = 0 (overlap), 0.4, 1.2, 2.4, 3.6 | ≤ 2.4e-12 (/ strength), net 0 |
| A. levels | (1, 0.5) → 1.5; (0.4, 0.4) → 0.8; (2, 2) → 2.0 (clipped to 1) | ≤ 1.5e-12 |
| A. rod + sphere | 1 bond, to an **end** site (\|F\| = 2.648 = 4 × 0.662), not the middle site directly below (which would give 1.2) | 2.7e-12 |
| A. parallel rods | 3 bonds, 4.8 total | 1.4e-12 |
| B. attachment | at 1.5 s: 0.960 (0.950), 0.790 (0.777), 0.937 (0.950); the T = 0.25 s case rises in steps | max \|z\| 1.29, 1.68, 1.76 |
| C. slots | hub bonds 1, 2, 4, 6 for slots 1, 2, 4, 6 | exact |
| C. partner limit | two spheres: 1 bond; rod pairs: 3 bonds in 32/40, 2 in 8/40, always a matching | exact |
| D. sites | bonded fractions [0.5]; [0, 1]; [0, 0.5, 1]; [0, 0.25, 0.5, 0.75, 1]; no decoy bonded | ≤ 1e-12 |
| E. Bell | rates 0.200, 0.544, 1.478 /s; fitted 0.211, 0.602, 1.428 (see note) | max \|z\| 3.36, 2.25, 1.60 |
| F. division | all 6 bonds (2 cases × 3) land on the predicted site; the middle bond's tie goes to the inner end on the partner's side | exact |

E note: the fitted rates are least-squares fits to ln S over the points where S > 0.05. They are noisy at the tail, so the pass criterion is the point-by-point z-score against the exact survival, not the fitted rate. The spheres, held by viscosity 10⁹, moved at most 5×10⁻¹⁰ µm, so each load stayed fixed.

`figures/updated/site_adhesion.svg`: (B) bonded fraction against time, with exact predictions dashed; (E) bond survival on log axes against exp(−k0·e^{F/f0}·t); (F) the hand-over, showing where each bond moved. Data (in `data/updated/`): `A_force.csv`, `B_attachment.csv`, `C_limits.csv`, `D_sites.csv`, `E_bell.csv`, `E_bell_survival.csv` and `F_division.csv`.

## Conclusion

The engine implements every documented rule of `site_adhesion` exactly. Attachment and detachment are exact in discrete time, not just approximately, because the Bell rate is integrated as an accumulated hazard against a pre-drawn budget. Four properties matter when interpreting Ridges runs:

1. **Attachment doesn't prefer the nearest site.** Every free site pair in range attaches with the same probability, and the order in which successes are committed is pseudo-random, not by distance. In A, the sphere above a rod's middle bonded to an end site 0.662 µm away instead of the middle site 0.3 µm away, so it started 2.2 times more stretched. Likewise, 8 of 40 parallel rod pairs formed a diagonal bond (a₀–b₁) that blocked a third bond. The sitebonds header intends this: stretched bonds detach faster under Bell kinetics, so the network relaxes towards unstretched bonds over time. Formation rates should therefore be read as "per pair in range", not "per nearest pair".
2. **A bond formed in a step acts from the next step, and slack bonds form too.** Cells already overlapping (gap −0.1) bond and feel nothing until they separate past contact.
3. **The levels are clipped before averaging.** Levels (2, 2) give e = 1, and an unset level counts as 0, as in `rod_harmonic_adhesion` (F12) and unlike `eps_adhesion` (F11). A cell with no level never attaches.
4. **A rod divided at birth length yields two short daughters, r longer in total.**
   - In updated mode (and since B01), `divide_rod` gives each daughter half the mother's mass and the length that mass gives: L_d = L/2 − r/2.
   - A rod forced to divide at birth length (as in F: L = 2, r = 0.4) yields two 0.8 µm rods spanning 3.2 µm, where the parent spanned 2.8.
   - Java's rule (`PORT_ROD_DIVISION_JAVA = 1`, the base-mode default) lays out two *birth-length* rods instead: a 5.6 µm span. That is what this validation used before B01.
   - The hand-over rule is verified either way, since it is defined on whatever geometry division produces. Under the new geometry, the bonds off the outer sites land on the new inner ends' neighbours (x = ±0.80 rather than ±1.40), still as predicted.
   - B01 checks the hand-over under real growth.
