# F08: `wall_repulsion`

**Verdict: PASS.** All six faces, two parameter sets, corners and a periodic axis match the documented profile to 10⁻¹¹ or better.

## Goal

Check the port extension `wall_repulsion`:
- its profile against the gap between a node's surface and a wall;
- that it acts on all six faces with the right sign;
- that pushes from two faces add up at corners;
- that periodic faces exert nothing.

## System

`code/composite.yaml` is a 20 µm box (−10 to 10 on each axis) with spheres of r = 0.5 at rest and `wall_repulsion` as the only force. With no contact force, the probe spheres are independent. TIME_STEP 0.01 s. The cases are:

- **(a)** Solid walls, strength 1, range 1. On each of the six faces, 14 spheres at surface gaps 0 to 1.3 µm, spread over the face.
- **(b)** As (a), with strength 5 and range 2 (gaps 0 to 2.6 µm).
- **(c)** Corners: five spheres near the x-min and y-min faces at once.
- **(d)** x periodic, y and z solid: spheres near the x faces, and near the y faces.

## Prediction (`forces.rs`, `Force::wall`)

For each non-periodic face, take the gap from the node's *surface* to the face. If the gap is less than `range`, the node is pushed away from that face by strength·(1 − max(gap, 0)/range). The pushes from all faces add.

## Measurement

One step from rest; F = m·Δx/dt².

## Results

| Case | Spheres | Max error (/ strength) |
|---|---|---|
| (a) strength 1, range 1 | 84 | 4.0e-12 |
| (b) strength 5, range 2 | 84 | 9.1e-13 |
| (c) corners | 5 | 4.0e-12 |
| (d) x periodic | 56 | 4.0e-12; force along x near the x faces exactly 0 |

At the corners, the force is the sum of the two faces' pushes. For example, gaps (0.2, 0.5) give (0.8, 0.5), and gaps (0.3, 1.2) give (0.7, 0).

`figures/wall_repulsion.svg` shows the profile on all six faces, engine against the formula. Data: `data/wall_repulsion.csv`.

## Conclusion

`wall_repulsion` is a linear ramp from `strength` at contact to zero at `range`. It's measured from the node's surface, applied face by face, and switched off on periodic axes. Because each node is pushed separately, a rod lying near a wall is pushed at each cap by that cap's own gap, which tilts a rod that approaches at an angle. The force is capped at `strength` once a node touches the wall; the solid boundary condition (F03) then stops it going through.
