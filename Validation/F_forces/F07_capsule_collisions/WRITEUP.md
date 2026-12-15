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

## What this case does not test, and the bug that lived there

Every geometry here is a pair the engine has already been handed: the rods are 2 µm long and placed in contact, so they are found whatever rule supplies the candidates. This case therefore grades the force **law** and says nothing about the **candidate search**, and for a long time a real bug lived in exactly that gap.

Two capsules touch when the closest points of their *axes* are within `r_a + r_b`, and those points can lie anywhere along either rod, so a touching pair may have all four end caps far apart. The search used to take its candidates from the node neighbour list, whose reach is built for sphere contacts, and so dropped every contact whose caps were further apart than that: crossed rods above about 2.3 µm of spine, half-staggered parallel rods above about 3.3 µm. Those pairs interpenetrated silently. Candidates now come from a grid over body centres (`crates/simbiotics-core/src/geometry.rs`), and the five cases in `crates/simbiotics-core/tests/capsule_reach.rs` are the regression, including one pair touching across a periodic face.

Rerunning the whole F and U suites after the fix changed nothing, bit for bit, which is the expected result and not a sign that the fix did nothing: no case in the suite places rods far enough apart for the old search to miss a contact. That is the point. **A unit case built around pairs the engine is given cannot find a bug in which pairs the engine looks at**, and the check that would have caught this needs long rods at a large stagger, which is what `capsule_reach.rs` now holds.
