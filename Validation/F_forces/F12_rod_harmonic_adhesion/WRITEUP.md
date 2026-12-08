# F12: `rod_harmonic_adhesion` (a harmonic attraction field between rods)

**Verdict: PASS (mode updated).** Every cap force in 21 probe geometries matches an independent implementation of the documented rule to within 4×10⁻¹³ of `strength`. Net force and net torque vanish for every pair. A released pair crossed at 30° turns towards lying side by side. Two properties matter for using it: the force is *largest* right at the cut-off and then drops to zero, and alignment near parallel is slow (∝ 1/t).

**Modes.** `rod_harmonic_adhesion` and per-cell eps levels are port extensions, so base refuses them. The case runs in updated mode only, with viscosity 1 pN s/µm² and temperature 0.

## Goal

`rod_harmonic_adhesion` is a port extension used by the 3D-spring biofilm variant. It stores no bonds; every step, every pair of rods within range attracts through three point pairs spread along the rods' overlap. The test checks:
- the spring law k·(d − rest_length), shared over the three point pairs;
- the EPS scaling: the mean of the two levels, clipped to 0..1, with 0 for a cell that has no level;
- the cut-off on the surface gap;
- that it pulls only (tension only);
- the lever split onto the caps;
- conservation of momentum and angular momentum.

It then shows the purpose of the three-point sampling: angled rods turn towards parallel.

## System

`code/composite.yaml` sets up a 400 µm periodic box containing rods of radius 0.4 µm with spine 2.0 (caps at ±1), with equal caps, at rest. Forces are `rod_harmonic_adhesion` (strength 30, rest_length 0.8 = the rods touching, range 1.0 µm of surface gap) and `interactions` (the spine, which exerts no force at t = 0). Levels are set with `initial_eps_levels`. Each pair sits in its own slot, 20 µm from the next, and rod a lies along x. TIME_STEP is 0.01 s.

| Case | Set-up |
|---|---|
| (a) distance | Parallel side by side, axis distance d = 0.6 … 2.0, levels (1, 1) |
| (b) levels | Parallel at d = 1.2 with levels (1, 0.5), (0.2, 0.2), (2, 2), (1, unset), (unset, unset) |
| (c) geometry | Parallel shifted 1.0 along the axis (partial overlap); crossed (b along z, 1.2 above a); angled 30° (b turned out of a's axis); T (b along y, near cap 0.5 µm above a); tip to tip, gap 0.5 |
| (d) release | Two rods touching (axis distance 0.8), crossed at 30°, plus `collisions_complete` (k 100); 80 s. The drag of the overdamped update replaces the `friction` (2.0) of the base-era run |

## Prediction (`rodfield.rs` header, re-implemented independently in the script)

Rod a is the lower-index rod. Rod b's caps are projected onto a's axis, giving [sb0, sb1], which is clipped to [0, 1] to give the overlap [lo, hi]. The samples are s = lo, mid and hi on a, each paired with the point of b that faces it. If b lies straight across a, the samples are b's ends and middle facing one point of a. If there is no overlap, all three samples are the closest-point pair (found by enumeration, not with the engine's routine). For each pair:

  F_i = (strength · e / 3)·(d_i − rest), along a → b, when d_i > rest and d_i − r_a − r_b < range,

where e = clip(mean(e_a, e_b), 0, 1). F_i is applied at s on a and −F_i at t on b, split between each rod's caps by the lever rule.

## Measurement

For (a)–(c), one step of the overdamped update, Δx = dt·M·F with no noise. Each rod end node has M = uu/g_par + (I − uu)/g_perp, with u the axis at the start of the step and the slender-body drag g_par = 6.69, g_perp = 8.13 pN s/µm (`vk.rod_cap_drag`). So each cap force is F = [g_par·uu + g_perp·(I − uu)]·Δx/dt. For (d), the angle between the axes over time.

**Why (d) now runs 80 s.** The turning rate goes as strength over drag. The base-era run had friction 2 per node and reached 3.4° in 20 s. Here each node's drag is 3.3 to 4 times larger, so the same angle needs about 4 × 20 = 80 s. The pass condition (monotonic fall from 30° to under 5°) is unchanged; only the run time was scaled.

## Results

| Case | Result | Max cap error (/ strength) | Net force / torque |
|---|---|---|---|
| (a) d = 0.6 … 2.0 | 0 for d ≤ 0.8; 30·(d − 0.8) for 0.8 < d < 1.8; 0 from d = 1.8 (gap = range) on | 3.6e-13 | 0 / 0 |
| (b) levels | pulls 9.0, 2.4, 12.0 (2, 2 clipped to e = 1), 6.0 (unset = 0), 0 | ≤ 3.2e-13 | 0 |
| (c) parallel shifted | caps 3, 9; 9, 3 (pull concentrated on the overlapping halves) | 3.0e-13 | 0 / 7.7e-13 |
| (c) crossed | caps 7.85, 7.85; 9.25, 9.25 | 2.2e-13 | 0 / 0 |
| (c) angled 30° | caps 5.41, 7.92; 7.47, 5.94 | 3.0e-13 | 7.7e-13 / 4.4e-13 |
| (c) T | caps 0.25, 0.75; 1.0, 0 | 2.0e-13 | 1.4e-13 / 3.5e-14 |
| (c) tip to tip | caps 0, 15; 15, 0 | 6.5e-14 | 0 / 0 |
| (d) release | angle 30° → 19.8° at 2 s, 7.26° at 20 s, 3.61° at 80 s, falling monotonically; contact held (centre distance 0.800 at the start and end) | n/a | n/a |

`figures/updated/rod_harmonic_adhesion.svg`:
- Left: the pull between parallel rods against d, engine against the formula.
- Right: the released pair's angle, with a 1/(at + b) fit to the tail from 40 s (R² = 0.998).

Data: `data/updated/rod_harmonic_adhesion_probe.csv` and `data/updated/rod_harmonic_adhesion_release.csv`.

## Conclusion

The engine applies exactly the documented field. Three equal-share springs act on the overlap, are scaled by the clipped mean EPS level and split by the lever rule, and conserve linear and angular momentum to rounding error. The three-point sampling does what it is meant to do: a crossed pair turns towards lying side by side. Two properties follow from the law and are worth knowing:

1. **The force is largest at the cut-off, then vanishes.** A Hookean spring grows with stretch, so the strongest pull, strength·e·range (30 here), comes just *inside* the cut-off at gap → range; one step later it is zero. A pair separating past the cut-off loses its largest force in one step, and a pair drifting in gets it at once. This is a large discontinuity, not a small one. Energy isn't conserved across the cut-off. For smoothness, keep range small compared with typical separations, or taper the spring near the cut-off (for example, multiply by (1 − g/range)).
2. **Alignment near parallel is slow.** The springs only pull (d > rest), and for touching rods at a small angle θ the extra length at the ends is ≈ (Lθ)²/(8·rest), so the aligning torque goes as θ² rather than θ. The angle therefore decays like 1/t, not exponentially: the release went from 30° to 19.8° in 2 s and to 7.3° in 20 s, but needed 60 s more to reach 3.6°. In a colony, adhesion alone leaves neighbours a few degrees off parallel for a long time.

As in F11, a cell with no `eps_level` counts as 0 here, but as the `eps` default in `eps_adhesion`. The two forces treat unset levels differently.
