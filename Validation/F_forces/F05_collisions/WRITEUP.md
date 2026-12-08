# F05: sphere–sphere contact force (`collisions`)

**Verdict: PASS in both modes** (base 6 of 6 checks, updated 7 of 7). The force law, its direction, Newton's third law, unequal radii and the release trajectory all match to 10⁻¹³ or better in both modes. In updated mode the released pair stops at contact with no overshoot.

## Goal

Check the contact repulsion between two spheres:
- its size against overlap, and its direction;
- Newton's third law;
- that both radii are used;
- the minimum-push floor inherited from Java;
- that a released overlapping pair separates along exactly the path the mode's update rule predicts.

The force law is the same in both modes. Only the update rule that turns force into motion differs, and with it the way the force is read back from the motion.

## System

`code/composite.yaml`: a 300 µm periodic box, with `collisions` as the only contact force and spring constant k = COLLISION_SPRING_CONSTANT. Spheres start at rest, TIME_STEP 0.01 s. The run script builds three cases:

- **(a) Force law:** 24 independent pairs of r = 0.5 spheres, set 10 µm apart from each other. Centre distances d run from 0.5 to 1.05 µm, plus three within 10⁻³ of contact. Spring constant k ∈ {10, 75, 200}.
- **(b) Unequal radii:** 10 pairs with r = 0.5 and r = 1.0, d from 0.8 to 1.55, k = 75.
- **(c) Release:** one pair at d = 0.6, run for 3 s.

**base:** friction γ = 2 is added for (c). Sphere mass π·r³ (Java's integer 4/3 is 1).

**updated:** no friction force. The `dynamics` block has viscosity η = 1 pN·s/µm² and temperature 0 (no noise), so every sphere has drag γ = 6πηr (9.42 for r = 0.5). Stability needs dt < γ_min/k_max = 9.42/200 = 0.047.

## Prediction (`forces.rs`, `collision_force`)

The overlap is δ = r₁ + r₂ − d. When δ > 0, each sphere is pushed directly away from the other with

  **|F| = max(k·δ, min(r₁, r₂)·dt)**,

and there is no force when δ ≤ 0. The floor min(r)·dt is a length times a time used as a force, as in Java. Here it is 0.5 × 0.01 = 0.005.

**Release (c).**
- base: x′ = x + dt·v + dt²F/m, v′ = (x′ − x)/dt, with F = contact − γv, re-implemented in numpy.
- updated: x′ = x + dt·F/γ. While k·δ is above the floor, the overlap shrinks by the factor 1 − 2k·dt/γ = 0.84 per step. The pair cannot pass contact by more than one floor push, 2·r_min·dt²/γ = 1.1·10⁻⁵ µm.

## Measurement

For (a) and (b), take one step from rest.
- base: F = m·Δx/dt² (`valkit.probe_force`), m = π·r³, checked against the engine's masses. On that first step every velocity-dependent force is zero.
- updated: F = γ·Δx/dt (`valkit.probe_force_overdamped`), γ = 6πηr of each sphere.

For (c), compare the whole trajectory with the mode's update rule in numpy, using the same force law.

## Results (base)

| Case | Max error vs law (/ largest force) | Error on first sphere | Off-axis force | F₁ + F₂ |
|---|---|---|---|---|
| Equal radii, k = 10 | 3.9e-14 | 1.8e-16 | 0 | 3.9e-14 |
| Equal radii, k = 75 | 5.5e-15 | 1.9e-16 | 0 | 5.5e-15 |
| Equal radii, k = 200 | 2.0e-15 | 1.4e-16 | 0 | 2.0e-15 |
| Radii 0.5 + 1.0, k = 75 | 6.6e-14 | n/a | n/a | 6.6e-14 |

**Release (c):** engine and numpy reference agree exactly (difference 0). The final separation is 2.211 µm.

## Results (updated)

| Case | Max error vs law (/ largest force) | Error on first sphere | Off-axis force | F₁ + F₂ |
|---|---|---|---|---|
| Equal radii, k = 10 | 1.0e-14 | 8.9e-17 | 0 | 1.0e-14 |
| Equal radii, k = 75 | 1.3e-15 | 1.9e-16 | 0 | 1.3e-15 |
| Equal radii, k = 200 | 5.7e-16 | 1.4e-16 | 0 | 5.7e-16 |
| Radii 0.5 + 1.0, k = 75 | 3.3e-15 | n/a | n/a | 3.3e-15 |

**Release (c):** the largest difference between engine and numpy reference is 1.4·10⁻¹⁷ µm. The separation rises monotonically and stops at 1.0000058 µm, 5.8·10⁻⁶ past contact, within the one floor push of 1.1·10⁻⁵.

Figures `figures/<mode>/collisions.svg`: left, force against overlap (log–log), engine (symbols) against max(kδ, r_min·dt), with the floor marked; right, the release from d = 0.6. Data: `data/<mode>/collision_force_law.csv` and `data/<mode>/collision_relaxation.csv`.

## Conclusion

In both modes the contact force is exactly a linear spring on the overlap, along the line of centres, equal and opposite on the two spheres, and it uses both radii.

1. **The floor sets the force at tiny overlaps.** It acts when kδ < r_min·dt. At k = 10 that is every overlap below 5×10⁻⁴ µm (left panel). Because the floor scales with dt, a just-touching pair gets a push that depends on the timestep. It is small in practice: 0.005 at dt = 0.01. It is kept in updated mode too.
2. **In base, released spheres coast past contact.** From an overlap of 0.4 µm the pair ends 2.21 µm apart, not at 1.0. The stored spring energy becomes velocity, and once the spheres separate they coast a distance v·m/γ under friction alone.
3. **In updated, they do not.** Without mass there is no velocity to carry, so the pair simply resolves the overlap and stops at contact.
