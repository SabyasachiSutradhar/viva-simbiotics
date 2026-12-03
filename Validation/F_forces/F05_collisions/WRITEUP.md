# F05: sphere–sphere contact force (`collisions`)

**Verdict: PASS.** The force law, its direction, Newton's third law, unequal radii and the release trajectory all match to 10⁻¹³ or better.

## Goal

Check the contact repulsion between two spheres:
- its size against overlap, and its direction;
- Newton's third law;
- that both radii are used;
- the minimum-push floor inherited from Java;
- that a released overlapping pair separates along exactly the path the integrator predicts.

## System

`code/composite.yaml`: a 300 µm periodic box, with `collisions` as the only force and spring constant k = COLLISION_SPRING_CONSTANT. Spheres start at rest, TIME_STEP 0.01 s. The run script builds three cases:

- **(a) Force law:** 24 independent pairs of r = 0.5 spheres, set 10 µm apart from each other. Centre distances d run from 0.5 to 1.05 µm, plus three within 10⁻³ of contact. Spring constant k ∈ {10, 75, 200}.
- **(b) Unequal radii:** 10 pairs with r = 0.5 and r = 1.0, d from 0.8 to 1.55, k = 75.
- **(c) Release:** one pair at d = 0.6 with friction γ = 2 added, run for 3 s.

## Prediction (`forces.rs`, `collision_force`)

The overlap is δ = r₁ + r₂ − d. When δ > 0, each sphere is pushed directly away from the other with

  **|F| = max(k·δ, min(r₁, r₂)·dt)**,

and there is no force when δ ≤ 0. The floor min(r)·dt is a length times a time used as a force, as in Java. Here it is 0.5 × 0.01 = 0.005.

## Measurement

For (a) and (b), take one step from rest and use F = m·Δx/dt² (`valkit.probe_force`). On that first step every velocity-dependent force is zero, so this isolates the contact force exactly. For (c), compare the whole trajectory with the engine's integrator re-implemented in numpy using the same force law.

## Results

| Case | Max error vs law (/ largest force) | Error on first sphere | Off-axis force | F₁ + F₂ |
|---|---|---|---|---|
| Equal radii, k = 10 | 5.7e-14 | 8.9e-17 | 0 | 5.7e-14 |
| Equal radii, k = 75 | 7.6e-15 | 9.5e-17 | 0 | 7.6e-15 |
| Equal radii, k = 200 | 3.0e-15 | 1.4e-16 | 0 | 2.9e-15 |
| Radii 0.5 + 1.0, k = 75 | 6.6e-14 | — | — | 6.6e-14 |

**Release (c):** the largest difference between engine and numpy reference is 4.4e-16 µm. The final separation is 2.452 µm.

`figures/collisions.svg`: left, force against overlap (log–log), engine (symbols) against max(kδ, r_min·dt), with the floor marked; right, the release from d = 0.6. Data: `data/collision_force_law.csv` and `data/collision_relaxation.csv`.

## Conclusion

The contact force is exactly a linear spring on the overlap, along the line of centres, equal and opposite on the two spheres, and uses both radii.

1. **The floor sets the force at tiny overlaps.** It acts when kδ < r_min·dt. At k = 10 that is every overlap below 5×10⁻⁴ µm (left panel). Because the floor scales with dt, a just-touching pair gets a push that depends on the timestep. It's small in practice, because the floor is only 0.005 at dt = 0.01.
2. **Released spheres coast well past contact.** From an overlap of 0.4 µm the pair ends 2.45 µm apart, not at 1.0. The stored spring energy becomes velocity, and once the spheres separate they coast a distance v·m/γ under friction alone. In a crowded colony, pushes therefore carry cells further than "just resolve the overlap" would suggest, unless drag is strong compared with m·√(k/m).
