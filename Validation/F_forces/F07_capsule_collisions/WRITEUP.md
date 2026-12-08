# F07: `capsule_collisions` (`collisions_extended`, Java CollisionsCapsular)

**Verdict: PASS in both modes (13 of 13 graded geometries each).** Rod–rod contacts are identical to F06 at a fixed strength of 100, and spheres feel nothing.

## Goal

Check the rod-only contact force. It shares the engine's rod pass with `collisions_complete` (F06), with two differences: its strength is fixed at 100 (Java's `E = 100`), and it ignores spheres.

## System

The fourteen geometries of F06, built by importing F06's run script so that both tests use the same configurations and the same independent closest-point prediction. Forces are `capsule_collisions` (`max_range: 10`) and `interactions`, in a 400 µm periodic box. Rods have radius 0.4 and spine 2.0 with equal caps; spheres have r = 0.5. One step from rest, read with F06's probe for the mode:
- **base:** F = m_node·Δx/dt²;
- **updated** (viscosity 1, temperature 0): the inverted mobility, F = [g_∥(Δx·u)u + g_⊥(Δx − (Δx·u)u)]/dt for a rod end node and 6πηr·Δx/dt for a sphere.

## Prediction

- Rod–rod: F06's prediction with k = 100.
- Any geometry with a sphere: zero force.

## Results

| Geometry | Error (/ F), base | Error (/ F), updated | Cap forces |
|---|---|---|---|
| Crossed d = 0.5 … 0.79, offset, skewed, T, end to end | ≤ 3.3e-13 | ≤ 1.0e-13 | identical to F06 |
| Parallel, parallel half (degenerate) | not graded | not graded | 10, 0 / 10, 0 and 5, 5 / 10, 0, as in F06 |
| Sphere on side, sphere at tip, sphere–sphere | 0 | 0 | all exactly 0 |

`figures/<mode>/capsule_collisions.svg` shows the total force per geometry, predicted against engine. Data: `data/<mode>/capsule_collisions_caps.csv`.

## Conclusion

In both modes `capsule_collisions` is the rod–rod part of `collisions_complete` with its strength fixed at 100. All of F06's rod findings apply here too: the lever-rule split, and the single-cap push for exactly parallel rods. Two practical points:

1. **Its `max_range` parameter does nothing.** The engine stores it but never reads it, so contact range is set only by the radii.
2. **Spheres pass through rods and each other.** A model that mixes spheres and rods needs `collisions_complete` (or `capsule_collisions` together with `collisions`).
