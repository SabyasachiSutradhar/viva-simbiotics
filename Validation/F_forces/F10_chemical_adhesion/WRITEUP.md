# F10: `chemical_adhesion`

**Verdict: PASS (mode updated).** The Hill dependence, the gap profile, the cut-offs and the midpoint read all match to 10⁻¹¹ or better.

**Modes.** `chemical_adhesion` is a port extension, so base refuses it. The case runs in updated mode only.

## Goal

Check the port extension `chemical_adhesion`, which makes two cells stick only where matrix lies between them:
- the Hill dependence on the local concentration;
- the linear fall-off with the surface gap;
- the cut-offs;
- that the concentration is read *midway* between the two cells, not at either cell.

## System

`code/composite.yaml` is a 100 µm periodic box with a static chemical field `eps` (no diffusion, no decay) on a 16³ grid of 6.25 µm voxels. Spheres of r = 0.5 start at rest, with `chemical_adhesion` as the only force: strength 2, half 1, range 1 µm. TIME_STEP 0.01 s. Updated mode, viscosity 1 pN s/µm², temperature 0. The cases are:

- **(a)** A uniform field with C ∈ {0, 0.25, 1, 4} and hill ∈ {1, 4}. Seven pairs at surface gaps from −0.1 to 1.1 µm.
- **(b)** A field rising along x, C = 0.1 + 0.05 × (voxel index), with hill 1. Pairs aligned along x at gap 0.4, at 12 positions, so the concentrations at the two cells and at their midpoint all differ.

## Prediction (`forces.rs`, `ChemicalAdhesion`)

For cells whose surface gap is 0 < g < range:
- C is the Shepard-interpolated concentration at the midpoint of the two centres;
- s = strength·Cʰ/(halfʰ + Cʰ);
- |F| = s·(1 − g/range), attractive, along the line of centres.

In (b), C is read with `World.extracellular_concentration_interpolated`, the same read the force uses. So the test is *where* the force reads it, not the interpolation scheme itself.

## Measurement

One step of the overdamped update. A sphere moves by Δx = dt·F/γ with γ = 6πηr, and at temperature 0 nothing else moves it. So F = γ·Δx/dt.

## Results

| Hill | C | s | Max error (/ strength) |
|---|---|---|---|
| 1 | 0 / 0.25 / 1 / 4 | 0 / 0.400 / 1.000 / 1.600 | 0 / 7.1e-13 / 2.9e-13 / 5.0e-13 |
| 4 | 0 / 0.25 / 1 / 4 | 0 / 0.00778 / 1.000 / 1.992 | 0 / 4.9e-13 / 2.9e-13 / 7.0e-13 |

**Gradient (b):** the force follows C at the midpoint to 1.4e-12. Reading C at the left cell instead would be off by up to 8.9%, and at the right cell by up to 2.4%. The pair forces sum to zero.

`figures/updated/chemical_adhesion.svg`: left, the Hill curves; middle, the gap profiles; right, the gradient case, with the engine against the midpoint, left-cell and right-cell reads. Data: `data/updated/chemical_adhesion.csv`.

## Conclusion

`chemical_adhesion` is implemented exactly as documented. Two points for model building:

1. **The force follows the matrix between the cells.** With hill = 4 the response is close to a switch: 0.4% of `strength` at C = half/4, and 99.6% at 4·half.
2. **The field is only as smooth as its grid.** The concentration is interpolated with Java's Shepard weights (1/3^distance over neighbouring voxels). On a coarse grid, a linear field reads as a wavy curve (right panel), so adhesion varies a little with position inside a voxel. Use a grid fine compared with the scale over which the matrix varies.

The biofilm model doesn't use this force; its EPS dependence goes through per-cell `eps_level` (F11, F13).
