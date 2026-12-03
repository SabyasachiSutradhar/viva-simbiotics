# F09: `species_pairs`

**Verdict: PASS.** Profile, sign, table symmetry, unset pairs, cut-offs and rods all match to 10⁻¹⁰ or better.

## Goal

Check the port extension `species_pairs`:
- the profile against the surface gap;
- the sign (attract or repel) and size taken from the species table;
- that the table is symmetric and unlisted pairs feel nothing;
- that contact (gap ≤ 0) and gaps beyond `range` give nothing;
- that for rods the force acts between *nodes* (end caps).

## System

Probe pairs set 12 µm apart in a 400 µm periodic box, at rest, with `species_pairs` as the only force; TIME_STEP 0.01 s. Spheres of species A, B and C have r = 0.5; rods R have radius 0.4 and spine 2.0 with equal caps. The table is A–A +1, A–B −2, B–C +0.5, R–A +1, all others 0, with range = 1.5 µm. The cases are:

- **(a)** Gap sweep from −0.2 to 1.7 µm (20 gaps) for A–A, A–B, B–A (order swapped) and B–C.
- **(b)** Unlisted pairs A–C, B–B and C–C at gap 0.5.
- **(c)** A sphere A 0.5 µm beyond cap 1 of a rod R (end-on), and one 0.3 µm from the middle of the rod's side.

## Prediction (`forces.rs`, `SpeciesPairs`)

For nodes of different cells, with surface gap g = d − r_i − r_j:
- if 0 < g < range, F = s·(1 − g/range) along the line of centres, towards the partner when s > 0 and away when s < 0;
- otherwise zero.

s = table[i][j], which is symmetric and 0 if unset. A rod's force is the sum over its two caps, each with its own gap.

## Measurement

One step from rest; F = m_node·Δx/dt².

## Results

| Case | Max error (/ max \|s\|) | Notes |
|---|---|---|
| A–A, 20 gaps | 1.8e-12 | attracts; 0 at g ≤ 0 and g ≥ 1.5 |
| A–B, 20 gaps | 3.7e-12 | repels with twice the size |
| B–A, 20 gaps | 3.7e-12 | identical to A–B (symmetric table) |
| B–C, 20 gaps | 3.6e-11 | attracts at half the size |
| A–C, B–B, C–C (unset) | 0 | exactly zero |
| R–A end-on | 4.9e-12 | cap 1 pulled 0.667; cap 0 (2.5 µm away) 0 |
| R–A side-on | 1.6e-11 | both caps pulled 0.559; the sphere feels 0.858 |

`figures/species_pairs.svg` shows the profiles, engine against s(1 − g/range). Data: `data/species_pairs.csv`.

## Conclusion

`species_pairs` does exactly what's documented for spheres. For rods it's a force between *caps*, not between the rod body and its partner. A partner beside the middle of a rod is attracted through the two caps' gaps, which are larger than its gap to the rod surface. Two consequences:

1. **A sphere beside a long rod's middle feels a different force** from one beside a cap at the same surface distance. Here it's 0.858 against 0.8 that a surface-based force would give, and once the caps are out of range there's no force at all.
2. **A partner can sit in contact with the middle of a long rod** yet be out of range of both caps, and then it isn't attracted at all.

For rod–rod adhesion, use the rod-aware forces instead: `site_adhesion` (F13) and `rod_harmonic_adhesion` (F12).
