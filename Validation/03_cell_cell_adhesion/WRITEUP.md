# Validation 3 — Cell–cell adhesion

## Goal

Verify the four independently configurable parts of the adhesion model:
how fast bonds form, how long a bond is at rest, when it breaks, and what a
population of adhesive cells does collectively. Each is isolated in a separate
minimal experiment so that a discrepancy can be attributed to one parameter.

## Method

**Model.** Spheres of radius 1 µm, Δt = 0.02 s. The `adhesion` behaviour
creates a spring bond between two cells in contact with probability
`local_factor · rate · Δt` per step. Collisions are switched **off** in the
mechanical experiments (B and C) so that the only force between the pair is
the bond itself.

**The one thing that had to be got right first.** `Ctx::contacts` filters on
`d < r_a + r_b` — a *strict* inequality. Two cells placed exactly touching
(centres 2*R* apart) are therefore **never** in contact and never bond. The
experiments place the pair at a separation of 1.90 µm (a 0.10 µm overlap) so
that contact is unambiguous. This is a real trap for anyone building an
adhesion model and is recorded here rather than silently worked around.

**Predictions.**

* **A. Formation.** Bonding is a Poisson process, so the unbonded fraction of
  an ensemble of pairs held in contact decays as exp(−λt) with λ = `rate`.
* **B. Rest length.** From `adhesion.rs`,
  rest = (r_a + r_b)(1 + `spring_offset`), so an isolated bonded pair must
  settle at exactly that separation.
* **C. Break threshold.** A bond breaks when its extension exceeds
  rest · `extension_percentage`, i.e. at separation
  rest · (1 + `extension_percentage`).
* **D. Aggregation.** No quantitative prediction; the test is that mean
  aggregate size rises monotonically with `rate` and is exactly 1 when
  `rate` = 0.

## Results

**A. Formation kinetics** (pairs held in contact, fitted λ vs configured rate):

| rate (1/s) | fraction bonded | fitted λ (1/s) | λ/rate |
|---|---|---|---|
| 0.5 | 99.7 % | 0.545 | 1.09 |
| 1.0 | 100.0 % | 1.075 | 1.08 |
| 2.0 | 100.0 % | 1.893 | 0.95 |

**B. Rest length** — exact at every offset:

| `spring_offset` | separation (µm) | predicted | error |
|---|---|---|---|
| 0 | 2.0000 | 2.0000 | −0.0 % |
| 0.05 | 2.1000 | 2.1000 | −0.0 % |
| 0.1 | 2.2000 | 2.2000 | −0.0 % |
| 0.2 | 2.4000 | 2.4000 | −0.0 % |
| 0.3 | 2.6000 | 2.6000 | −0.0 % |

**C. Break threshold** (sampling resolution 0.010 µm):

| `extension_percentage` | broke at (µm) | predicted | error |
|---|---|---|---|
| 0.2 | 2.6420 | 2.6400 | +0.1 % |
| 0.3 | 2.8606 | 2.8600 | +0.0 % |
| 0.5 | 3.3034 | 3.3000 | +0.1 % |
| 0.8 | 3.9604 | 3.9600 | +0.0 % |

**D. Aggregation** (500 cells, collisions on):

| rate (1/s) | bonds | mean aggregate (cells) | largest |
|---|---|---|---|
| 0 | 0 | 1.00 | 1 |
| 0.02 | 27 | 1.12 | 4 |
| 0.05 | 59 | 1.29 | 5 |
| 0.1 | 142 | 1.75 | 14 |
| 0.3 | 363 | 3.47 | 17 |
| 1.0 | 596 | 7.81 | 36 |

Figures: `figures/fig1_adhesion_mechanics.svg` (formation decay curves, rest
length and break threshold vs prediction) and
`figures/fig2_aggregation.svg` (aggregate-size distributions vs rate).

## Conclusion

1. **Bond geometry is exact.** Rest length matches
   (r_a + r_b)(1 + `spring_offset`) to the printed precision at all five
   offsets, and the break threshold matches rest · (1 + `extension_percentage`)
   to within the 0.01 µm measurement resolution at all four settings. These two
   parameters do exactly what they claim.

2. **Formation kinetics are correct to within ~10 %.** The fitted rate
   constant tracks the configured `rate` across a factor of four. The scatter
   (1.09, 1.08, 0.95) is the expected consequence of fitting an exponential
   that is nearly complete within the window — at `rate` ≥ 1 /s essentially
   every pair has bonded before the decay is well sampled.

3. **Aggregation is monotonic and has the right limits.** Mean aggregate size
   rises smoothly from exactly 1.00 cell at `rate` = 0 to 7.81 cells at
   `rate` = 1 /s, with the largest cluster growing from 1 to 36 cells.

4. **Two implementation subtleties were found, both of which will bite a
   model builder.**

   *Strict contact.* Cells placed exactly touching never bond. Any
   initialisation that lays cells out on a lattice at exactly 2*R* spacing will
   produce an adhesion model that silently does nothing.

   *A pulled bond can stall below its break threshold.* Experiment C initially
   found that the bond never broke. The cause is not the integrator: pulling
   one cell drags the free partner along, and the extension stalls at the
   balance between spring and drag,

       e_stall = c·v / k

   which for *c* = 2, *v* = 1 µm/s, *k* = 20 is only 0.1 µm — far below the
   break threshold. The bond is then effectively unbreakable by slow pulling.
   The measurement only works when **both** cells are velocity-clamped, which
   is what the script does. The physical consequence is that in a real
   simulation, bond rupture is governed by drag-limited loading rate, not by
   the configured `extension_percentage` alone.
