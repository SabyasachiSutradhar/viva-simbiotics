# F17: Superposition (the forces of a model add)

**Verdict: PASS (base and updated).** In a crowded cluster the force on every node with all forces on equals the sum of the forces each one gives alone: to 5.2×10⁻¹³ of the largest force in base (4 Java force units) and 8.3×10⁻¹⁴ in updated (8 units, extensions included). The random part of the motion does not depend on the force list in either mode.

## Goal

F01 to F16 test each force alone. A model lists many at once, and the engine must apply each exactly as it would alone and add them, with no force reading another's partial result. The test also checks that adding or removing a force does not change a seeded run's noise, so model variants run with the same seed stay paired.

## System

`code/composite.yaml`: a 40 µm box, periodic in x and z, with a solid floor at y = −20. A crowded cluster next to the floor:
- rod A lies along x;
- rod B crosses A along z;
- rod C lies at 30° and overlaps B deeply;
- sphere D touches A's cap 0;
- sphere E sits above the rods.

Rods have radius 0.4 and spine 2.0 with equal caps; spheres have r = 0.5. TIME_STEP is 0.01 s. `interactions` (the rod spines) is always on; it exerts nothing at t = 0.

**base** uses only Java forces. The port extensions and per-cell eps levels are refused in base, so they are left out. Each cell has its own initial velocity.

| Unit | Settings |
|---|---|
| gravity | 0.5 |
| friction | 3 |
| stokes_law | viscosity 0.05 |
| collisions_complete | k 100 |
| brownian / random_walk | 0.3 / 0.3 at 50/s, part (b) only |

**updated** uses every updated-mode force, extensions included. Dynamics: viscosity 1 pN s/µm². Each cell has its own eps level. There are no initial velocities, since the overdamped update has no velocity memory.

| Unit | Settings |
|---|---|
| buoyant weight | Δρ = 5000 kg/m³ in the dynamics block |
| wall_repulsion | strength 2, range 1 |
| collisions_complete | k 100 |
| species_pairs | rod–ball −1, rod–rod +0.5, range 1 |
| eps_adhesion | strength 0.5, λ 2, range 3 |
| rod_harmonic_adhesion | strength 5, rest 0.8, range 1 |
| chemical_adhesion | strength 2, half 1, range 1; uniform static field of 1.0 |
| site_adhesion | strength 2, range 0.5, rate 2/s (so bond formation draws random numbers) |
| thermal noise | T = 298.15 K, part (b) only |

## Prediction

**base.** From the same initial state, one step, F = m_n·(x₁ − x₀ − dt·v₀)/dt².
- (a) F_all = Σ F_unit on every node.
- (b) A random force's kicks are the same in a repeat run, and F_(all + random) − F_all = F_(random alone).

**updated.** One step moves a node by Δx = dt·M·F + ξ.
- M = 1/γ for a sphere (γ = 6πηr), and uu/g_par + (I − uu)/g_perp for a rod end node (u the axis at the start of the step, drag from `vk.rod_cap_drag`). M depends only on the start positions, which every probe shares. So at T = 0 the force read back as F = M⁻¹·Δx/dt adds exactly: F_all = Σ F_unit.
- A site bond formed during step 1 pulls only from step 2 (F13), so `site_adhesion` adds nothing in this one-step probe. It is listed to check that it does not disturb the other forces, including through its random draws.
- (b) The thermal displacement ξ is drawn per (step, node id) from its own random stream, with variance 2kT·dt/γ in each principal direction. So ξ = Δx(T) − Δx(T = 0) is the same, node by node, with the spine alone, with all forces, and with all forces listed in reverse order. A repeat run gives the same ξ.

## Measurement / pass

- (a) max |F_all − Σ F_unit| within 10⁻¹² of max |F_all|.
- (b) repeat runs identical; the random part with all forces equal to the part alone within 10⁻⁹ of its own size (the subtraction carries the rounding of the deterministic step).

## Results

**base**

| Check | Result |
|---|---|
| (a) 4 units, 8 nodes, \|F_all\| up to 41.1 | max \|F_all − Σ F_unit\| / max \|F_all\| = **5.2e-13** |
| (b) brownian, 8/8 nodes kicked, up to 2.86 | repeat identical (0); in the full model it differs by 7.5e-12 |
| (b) random_walk, 5/8 nodes kicked, up to 2.84 | repeat identical (0); in the full model it differs by 4.9e-12 |
| Spine at t = 0 | 7.4e-12 (zero up to rounding) |

Largest single-unit node forces: collisions 41.9, friction 1.08, gravity 0.30, stokes_law 0.17.

**updated**

| Check | Result |
|---|---|
| (a) 8 units, 8 nodes, \|F_all\| up to 40.4 | max \|F_all − Σ F_unit\| / max \|F_all\| = **8.3e-14** |
| (b) thermal noise on 8/8 nodes, \|ξ\| up to 7.9e-3 µm, rms 2.96e-3 µm (√(2kT·dt/γ) = 2.96e-3 to 3.34e-3) | repeat identical (0); with all forces it differs by 4.5e-13; with the list reversed by 4.5e-13 |
| Spine at t = 0 | 0 |

Largest single-unit node forces (pN): collisions 41.9, rod_harmonic_adhesion 2.42, wall_repulsion 1.80, eps_adhesion 1.41, species_pairs 1.10, chemical_adhesion 1.10, buoyant weight 0.031, site_adhesion 0 (see above).

`figures/<mode>/superposition.svg`: left, every force component of every node with all forces together against the sum of the separate probes (symlog axes, y = x line); right, the size of each unit's force in this cluster. Data: `data/<mode>/superposition_node_forces.csv` and `superposition_random.csv`.

## Conclusion

In both modes the engine's forces add exactly. Each one is evaluated from the step's start state and added into the node's total, independent of the others. In updated mode the motion is linear in the total force through a mobility that depends only on the start positions, so superposition carries over from forces to displacements.

1. **Noise does not depend on the force list.** In base, Brownian and random-walk kicks are the same alone and alongside all deterministic forces. In updated, the thermal noise comes from its own stream per (step, node id), so it is the same with any force list, in any order, even with `site_adhesion` drawing random numbers for bond formation. The old coupling, where `rod_drag_anisotropy` scaled the Brownian kick across rod axes, is gone with that force (F15). Two variants of a model with the same seed see the same noise, which makes paired comparisons possible. This test covers forces only; behaviours that draw random numbers, such as growth or division, are not covered.
2. **Contacts dominate.** In a crowded cluster the contact force is 10 to 100 times every other force. Adhesion forces of order 1 matter through their effect over many steps, not through any single step.
