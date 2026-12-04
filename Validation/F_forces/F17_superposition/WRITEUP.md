# F17: Superposition (the forces of a model add)

**Verdict: PASS.** With eight force units acting at once on a crowded cluster, the force on every node equals the sum of the forces each unit gives alone, to 5×10⁻¹³ of the largest force. The two random forces draw exactly the same kicks whether they act alone or alongside all the others.

## Goal

F01–F16 test each force alone. A model such as Ridges lists many at once, and the engine must apply each exactly as it would alone and add them, with no force reading another's partial result. The one documented coupling is that `rod_drag_anisotropy` scales with the `friction` constants, so the two are treated as one unit here. The test also checks that adding or removing a force doesn't change a seeded run's noise, so comparisons between model variants with the same seed stay paired.

## System

`code/composite.yaml` sets up a 40 µm box, periodic in x and z, with a solid floor at y = −20. A crowded cluster next to the floor:
- rod A lies along x;
- rod B crosses A along z;
- rod C lies at 30° and overlaps B deeply;
- sphere D touches A's cap 0;
- sphere E sits above the rods.

Rods have radius 0.4 and spine 2.0 with equal caps; spheres have r = 0.5. Each cell has its own initial velocity (`initial_velocities`) and eps level (`initial_eps_levels`). TIME_STEP is 0.01 s.

| Unit | Settings |
|---|---|
| gravity | 0.5 |
| friction + rod_drag_anisotropy | 3, factor 2 |
| stokes_law | viscosity 0.05 |
| wall_repulsion | strength 2, range 1 |
| collisions_complete | k 100 |
| species_pairs | rod–ball −1, rod–rod +0.5, range 1 |
| eps_adhesion | strength 0.5, λ 2, range 3 |
| rod_harmonic_adhesion | strength 5, rest 0.8, range 1 |
| (interactions) | always on, for the rod spines; zero at t = 0 because each rod's caps start with equal velocities |
| brownian / random_walk | 0.3 / 0.3 at 50/s: part (b) only |

## Prediction

From the same initial state, one step, with F = m_n·(x₁ − x₀ − dt·v₀)/dt²:
- (a) F_all = Σ F_unit on every node;
- (b) a random force's kicks are identical in a repeat run, and F_(all + random) − F_all = F_(random alone).

## Results

| Check | Result |
|---|---|
| (a) 8 units, 8 nodes, \|F_all\| up to 40.8 | max \|F_all − Σ F_unit\| / max \|F_all\| = **5.3e-13** |
| (b) brownian, 8/8 nodes kicked, up to 2.86 | repeat identical (0); in the full model equals the kick alone, scaled by √2 across rod axes (`rod_drag_anisotropy`), to 5.1e-12 |
| (b) random_walk, 5/8 nodes kicked, up to 2.84 | repeat identical (0); in the full model differs by 6.5e-12 |
| Spine at t = 0 | 7.4e-12 (zero up to rounding) |

The largest single-unit node forces were collisions 41.8, rod_harmonic_adhesion 2.4, wall_repulsion 1.8, eps_adhesion 1.4, friction + anisotropy 1.3, species_pairs 1.1, gravity 0.30 and stokes_law 0.17.

`figures/superposition.svg`: left, every force component of every node with all forces together against the sum of the separate probes (symlog axes, y = x line); right, the size of each unit's force in this cluster. Data: `data/superposition_node_forces.csv` and `superposition_random.csv`.

## Conclusion

The engine's forces add exactly: each one is evaluated from the step's initial positions and velocities and accumulated into the node's total, independent of the others. This completes the F-series. Each force law was validated alone in F01–F16, and this shows that a model combining them gets exactly their sum. Two corollaries:

1. **Random forces don't depend on the force list.** One documented exception: with `rod_drag_anisotropy`, the Brownian kick on a rod node is multiplied across the rod's axis by √factor (F15 part B). Part (b) predicts that scaling, and the kicks in the full model match it to 5×10⁻¹².

   Beyond that: Brownian and random-walk kicks came out identical alone and alongside all eight deterministic force units, so adding or removing a deterministic force doesn't shift them. (This test covers the forces listed here; it doesn't cover behaviours that draw random numbers, such as growth or division.) Two variants of a model with the same seed see the same noise, which makes paired comparisons possible, for example Ridges with and without a force.
2. **Contacts dominate.** In a crowded cluster the contact force is 10–100 times every other force. Adhesion forces of order 1 matter through their accumulated effect over many steps, not through any single step.
