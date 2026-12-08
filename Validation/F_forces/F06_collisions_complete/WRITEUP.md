# F06: `collisions_complete` (rod–rod, sphere–rod and sphere–sphere contacts)

**Verdict: PASS in both modes (13 of 13 graded geometries each).** All non-degenerate geometries match the closest-point prediction cap by cap to 10⁻¹² or better, and the forces sum to zero. The contact law is the same in base and updated; only the probe that reads it from one step of motion differs. Two behaviours copied from Java are documented below.

## Goal

This is the biofilm model's contact force. The test checks, for each contact geometry a colony produces, that every end cap receives the documented force:
- size k·overlap at the closest points of the two axes;
- direction along the line joining those points;
- split between a rod's two caps by the lever rule;
- equal and opposite overall.

It also shows what the force does with exactly parallel rods.

## System

`code/composite.yaml` sets up rods of radius 0.4 µm with spine 2.0 (caps at ±1 along the axis), with equal caps (`INITIAL_VOLUME_VARIATION` 0, see F03), and spheres of r = 0.5. Contacts involving a rod use k = 100, as in the biofilm model; COLLISION_SPRING_CONSTANT is 75. Forces are `collisions_complete` and `interactions` (the spine, which exerts no force at t = 0). Everything starts at rest, with each geometry 30 µm from the next in one 400 µm periodic box. Rod A always lies along x at the centre of its slot.

**updated** adds a `dynamics` block: viscosity η = 1 pN·s/µm², temperature 0 (no noise). The stiffest spring is the rod spine (INTERNAL_SPRING_CONSTANT 200) and the smallest drag is a rod end node's g_∥ = 6.69, so the step is stable for dt < 0.033.

| Geometry | Second body (B) |
|---|---|
| Crossed, d | Rod along z, centred d above A's centre; d ∈ {0.5, 0.6, 0.7, 0.75, 0.79} |
| Crossed offset | Rod along z at (−0.6, 0.7, 0.3); contact at s = 0.2 on A |
| Skewed 30° | Rod in the x–z plane at 30°, centre (0.3, 0.65, 0) |
| T | Rod along y, lower cap 0.65 above A at x = 0.5 |
| End to end | Rod along x, collinear with A, caps 0.6 apart |
| Parallel | Rod along x, 0.7 above A, side by side (degenerate) |
| Parallel half | As above, shifted 1.0 along x (degenerate) |
| Sphere on side | Sphere at (0.5, 0.8, 0) |
| Sphere at tip | Sphere at (1.8, 0, 0) |
| Sphere–sphere | Two spheres 0.8 apart |

## Prediction (independent of the engine's algorithm)

The closest points c_A = A₀ + s·u_A and c_B = B₀ + t·u_B minimise |c_A − c_B|², a convex quadratic on [0, 1]². The test finds it as the best of the interior stationary point and the four clamped edges, not with the engine's Ericson routine. With gap g, unit vector n from c_A to c_B, and F = k·(r_A + r_B − g):

- rod A's caps get −(1 − s)·F·n and −s·F·n;
- rod B's caps get +(1 − t)·F·n and +t·F·n;
- a sphere is pushed by F away from the rod, and the rod's caps share F as (1 − frac) and frac;
- two spheres behave as in F05, with the global COLLISION_SPRING_CONSTANT (see below).

## Measurement

One step from rest.
- **base:** x′ = x + dt·v + dt²F/m with v = 0, so F = m_node·Δx/dt². m_node = π·r³ for a sphere (Java's integer 4/3 is 1) and π·r²(r + L)/2 for a rod end node, both checked against the engine's masses.
- **updated:** x′ = x + dt·M·F at temperature 0, so the force is the mobility inverted. A sphere: F = 6πηr·Δx/dt. A rod end node with unit axis u (from the caps at step 0): F = [g_∥(Δx·u)u + g_⊥(Δx − (Δx·u)u)]/dt, with g_∥ and g_⊥ of one end node from `valkit.rod_cap_drag` (slender body).

## Results (base)

| Geometry | F | Cap error (/ F) | Sum of forces | Cap forces: engine (A; B) | Predicted |
|---|---|---|---|---|---|
| Crossed d = 0.5 / 0.6 / 0.7 / 0.75 / 0.79 | 30 / 20 / 10 / 5 / 1 (sum over caps) | ≤ 6.6e-14 | ≤ 1.3e-13 | half on each cap | same |
| Crossed offset | 10 | 3.1e-14 | 2.0e-15 | 8.0, 2.0; 6.5, 3.5 | same |
| Skewed 30° | 15 | 1.8e-14 | 3.6e-14 | 5.25, 9.75; 7.5, 7.5 | same |
| T | 15 | 2.1e-14 | 2.1e-14 | 3.75, 11.25; 15.0, 0 | same |
| End to end | 20 | 3.3e-13 | 0 | 0, 20; 20, 0 | same |
| Sphere on side | 10 | 1.6e-14 | 1.6e-14 | 2.5, 7.5; 10 | same |
| Sphere at tip | 10 | 4.0e-12 | 6.4e-12 | 0, 10; 10 | same |
| Sphere–sphere | 15 | 3.5e-12 | 0 | 15; 15 | same |
| **Parallel** (degenerate) | 10 | n/a | 1.4e-15 | **10, 0; 10, 0** | not unique |
| **Parallel half** (degenerate) | 10 | n/a | 1.4e-15 | 5, 5; 10, 0 | not unique |

## Results (updated)

Every cap force is the same as in base; only the rounding differs.

| Geometry | Cap error (/ F) | Sum of forces |
|---|---|---|
| Crossed d = 0.5 … 0.79 | ≤ 1.1e-14 | ≤ 2.3e-14 |
| Crossed offset | 9.1e-15 | 2.9e-15 |
| Skewed 30° | 1.8e-16 | 1.8e-16 |
| T | 1.4e-15 | 1.4e-15 |
| End to end | 1.0e-13 | 0 |
| Sphere on side | 3.9e-15 | 4.1e-15 |
| Sphere at tip | 1.3e-12 | 1.1e-12 |
| Sphere–sphere | 3.8e-13 | 0 |
| Parallel, parallel half (degenerate) | not graded | 2.1e-15; same cap split as base |

`figures/<mode>/collisions_complete.svg`: left, the crossed-rod force law against k(2r − d); right, the force on each node, prediction (grey) against engine. Data: `data/<mode>/collisions_complete_caps.csv`, with every force vector.

## Conclusion

In both modes, for every non-degenerate contact, `collisions_complete` applies a linear spring k·overlap at the closest points of the two axes and splits it between the caps by the lever rule, so contacts away from a rod's centre turn the rod. Newton's third law holds to rounding error. Two behaviours copied from Java are worth knowing:

1. **Sphere–sphere contacts use the global COLLISION_SPRING_CONSTANT, not `k`.** The first run predicted 20 with k = 100; the engine gave 15 = 75 × 0.2. Java's `CollisionsCompleteFixed.collideSphereSphere` calls the standard `Geometry.getForceOn`, which uses the global constant, so the port is faithful. `k` applies only to contacts involving a rod. The biofilm model has no spheres, so it is unaffected. The YAML now sets the constant explicitly.
2. **Exactly parallel rods are pushed at one cap.** When a·c − b² < 10⁻⁶ (rods parallel to within about 2.5×10⁻⁴ rad), the closest-point routine fixes s = 0. Two side-by-side rods then get the *whole* contact force on cap 0 and none on cap 1, so the push turns them, where a symmetric push would split it 5 + 5. Physically the contact is a line and the closest point is not unique, so any single-point model has to choose; this one always chooses the first cap. In a colony, exactly parallel neighbours are rare after the first division, but aligned daughters start out nearly parallel. Near-parallel (not degenerate) rods correctly get the force at whichever end of their overlap is closest.

One more detail: each rod's contact radius is taken from its higher-id node (`r_of` in `world.rs`; Java uses its first node). With equal caps this makes no difference; with the varied caps of F03 the contact radius depends on node numbering.
