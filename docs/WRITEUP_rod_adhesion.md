# Write-up: rod-rod adhesion (site bonds, harmonic field), rod drag and per-cap substrate bonds

Change log for the biofilm-wrinkling work in `playground/biofilm_wrinkles/`
and the engine changes it needed. Newest entries first. Every engine change
is opt-in: existing models (including `biofilm_bacillus_3DNutrient.py`) run
exactly as before.

---

## 2026-11-24: site-to-site bonds (`site_adhesion`) and direction-dependent rod drag

### Why

The harmonic field searches every pair within 5 um every step; even with the
pair list it cost 8 ms per step at 8,000 rods. For large runs we went back to
bonds, now between fixed binding sites. The field stays in the engine as an
option (`rod_harmonic_adhesion`).

### The model (`crates/simbiotics-core/src/sitebonds.rs`)

- **Sites.** A rod has `sites` binding sites evenly spaced along its spine,
  both ends included (fractions `j / (sites - 1)`; default 3: ends and
  middle). A sphere has one, at its centre. EPS and solute particles and
  chains have none.
- **Slots.** Each site holds at most `slots` bonds (default 4). A bond uses
  one slot at each of its two sites.
- **Forming.** Every `form_interval` s, two sites of different cells whose
  surface gap `g = d - r_a - r_b` is under `range` bond with probability
  `1 - exp(-rate * e * interval)`; `e` = mean `eps_level` of the two cells.
  Rod with rod: every pair of their sites; rod with sphere: the rod site
  closest to the sphere's centre; sphere with sphere: the centres. One bond
  per pair of sites. The successful draws are committed closest first, each
  only while both sites have a free slot.
- **Force.** `F = strength * e * max(d - (r_a + r_b), 0)` along the line
  between the sites: rest length = the cells touching, tension only, no
  distance dependence. A rod site's force is split between the end nodes by
  its fraction along the spine.
- **Breaking.** When the surface gap exceeds `range`. Bonds form only below
  `range`, so a new bond never breaks at once.
- **Division.** The parent keeps the node-1 half, the daughter the node-0
  half; both new inner ends are site 0. Old site `j` goes to parent site
  `2j - (sites - 1)` or daughter site `(sites - 1) - 2j`; with odd `sites`
  the middle site's bonds go to whichever new inner end is nearer the
  partner. In-between sites start empty. A sphere's bonds stay with the
  parent; the daughter starts with none.
- **Determinism.** One random stream per pair of sites and step, commit in a
  fixed order: results do not depend on the thread count (tested).

JSON: `{"type": "site_adhesion", "range": 0.45, "strength": 1, "rate": 1,
"sites": 3, "slots": 4, "form_interval": 1}`. `range` is required (> 0),
`sites` >= 2, `slots` >= 1.

### Choosing the range

Touching parallel rods have diagonal site pairs (site `j` of one, `j +- 1`
of the other) at gap `sqrt(l^2 + (r_a + r_b)^2) - (r_a + r_b)`, `l` = site
spacing. If `range` is larger, those pairs bond, can never reach their rest
length, and squeeze the rods into each other (a test at `range = 0.5` gave
0.17 um of overlap and spines shortened 2.00 -> 1.97 um). With `r = 0.4`, a
2 um spine and 3 sites the limit is **0.48 um**; growth only spreads the
sites apart. Keep `range` below it, or use more sites.

### Direction-dependent rod drag (`rod_drag_anisotropy`)

`{"type": "rod_drag_anisotropy", "perpendicular_factor": 2}` adds
`-(factor - 1) * gamma * v_perp` to each end node of a rod (`gamma` = the
friction constant, `v_perp` = velocity across the rod axis): drag `gamma`
along the rod, `factor * gamma` across it; spheres keep `gamma`. The rod
stability check at load uses the larger, sideways drag: at `DT = 0.05`, a
2 um spine and `r = 0.4` it needs `factor * gamma <~ 14`, so the old
`DRAG = 10` with factor 2 is refused.

### Scripts (`playground/biofilm_wrinkles/`)

- **`two_cell_capture.py`:** `--model site` (default) or `--model field`,
  and `--range` to override the range (outputs get a `_range<r>` suffix).
  Site-bond outputs go to `site_bonds/`; it draws the sites and the bonds.
- **`biofilm_bacillus_ForceField.py`** and **`two_cell_capture.py`:**
  `DRAG = 10 -> 5` with `ROD_DRAG_FACTOR = 2` (`rod_drag_anisotropy`):
  drag along a rod halves, sideways stays 10, `DT = 0.05` stays stable. The
  colony model still uses the harmonic field; it has no site-bond switch yet.

### Two-rod test

3 sites x 4 slots, `K = 1`, `e = 1`, `rate = 0.5 /s`, rods starting 0.4 um
apart (surface gap at the closest points), `DRAG = 5`, factor 2, 40 s.

| case | range | bonds | first bond | gap at 40 s | angle |
|---|---|---|---|---|---|
| parallel | 0.45 | 3 (facing pairs) | 0.4 s | 0.017 um | 0 -> 0 |
| staggered | 0.45 | 3 (zig-zag, diagonal) | 0.2 s | 0.014 um | 0 -> 0, pair tilted |
| end_to_end | 0.45 | 1 (tip to tip) | 0.4 s | 0.017 um | 0 -> 0 |
| T_middle | 0.45 | 1 (b's tip to a's middle) | 0.2 s | 0.017 um | 90 -> 90 |
| T_end | 0.45 | 1 (a's tip to b's middle) | 1.6 s | 0.017 um | 90 -> 90 |
| oblique | 0.45 | none | never | 0.40 um | 60 -> 60 |
| oblique | 0.6 | 2 (b's tip to a's end and middle) | 0.2 s | 0.015 um | 60 -> 66 |

No bond broke; spines stayed at 2.000 um. Notes:

- **Only sites bond.** In `oblique` the closest points lie between sites; the
  nearest site pairs are 0.50 um apart, so nothing bonds at 0.45.
- **Single bonds hold a T as it is**; turning needs several bonds between
  the same pair of rods.
- **Bonds that cannot all relax** (`staggered`, `oblique` at 0.6) leave the
  pair strained and slightly turned.
- **Drag:** rods pulled along their axis reach contact about twice as fast
  as with `DRAG = 10` (end_to_end ~32 s -> ~16 s); sideways motion is
  unchanged.

### Benchmark

Packed monolayer, ~5 um^2 of floor per rod, EPS 0.5, 30 s warm-up, 400 steps
timed, best of three interleaved runs. Site bonds at `range = 0.45`, the
removed bonds and the field at `range = 5`.

| rods | no adhesion | site bonds | removed bonds | field |
|---|---|---|---|---|
| 500 | 0.27 ms/step | 0.44 (1,421 bonds) | 0.63 (9,586) | 0.78 |
| 2,000 | 0.50 | 0.88 (5,776) | 1.30 (38,304) | 2.07 |
| 8,000 | 1.27 | 2.43 (23,566) | 5.13 (152,560) | 8.04 |

Most of the gain is the shorter range (about 3 bonds per rod instead of 19).

### Engine changes

| File | Change |
|---|---|
| `src/sitebonds.rs` | **New.** `Params`, `SiteBond`, `SiteKey`, `SiteBody` (rod or sphere: site positions, force split), `spring`, `divided_site`. 5 unit tests. |
| `src/forces.rs` | `Force::SiteAdhesion { range, strength, rate, sites, slots, form_interval }` (`"site_adhesion"`) and `Force::RodDragAnisotropy { perpendicular_factor }` (`"rod_drag_anisotropy"`), with parameter checks. |
| `src/world.rs` | `site_bonds`, `site_bond_keys`, counters; the `site_adhesion` pass (forces and breaking every step, bonding every `form_interval`, parallel above 4,096 bonds / 1,024 cells); bond hand-over in `divide_with_ratio`; remap in `compact`; the `rod_drag_anisotropy` pass; `site_bond_points()`. |
| `src/spec.rs` | The rod stability check multiplies the friction by the largest `perpendicular_factor`. |
| `simbiotics-py/src/lib.rs` | `site_bond_count()`, `site_bond_events()` -> (formed, broken), `site_bond_points()`. |
| `tests/site_bonds.rs` | **New**, 10 tests: facing site pairs bond and pull into contact; range and breaking; slots; EPS; rod-sphere; division (rod sites and sphere daughter); compaction; thread independence (2,000 rods); drag along vs across; refused parameters and the stability check. |

`cargo test -p simbiotics-core`: 141 passed.

The methods note (`docs/Method/`) has a new section, "Site-to-site bonds and
rod drag", with the two-rod figure.

---

## 2026-11-24: cached pair list for `rod_harmonic_adhesion` (speed)

### Why

The field searched the rod-centre grid for neighbours every step (cells of
`L + 2r + range` = 8.6 um at `range = 5`), so it was about 4x slower per
step than the removed bonds, which kept a bond list and searched only every
`form_interval` (1 s).

### What changed

- **Pair list.** The engine keeps the list of rod pairs whose axes are
  within `range + skin` (surface gap) and walks it each step. It is rebuilt
  only when cells are added, divide or are removed, or some rod end has moved
  (plus any growth of its radius) by `skin / 2` or more since the last build.
  The distance between two rod axes changes by at most the largest move of
  their four ends, so no pair can come within `range` unseen.
- **`skin`** (um, JSON key, default 1) only affects speed; `skin = 0`
  rebuilds every step.
- **Per-pair summing.** The three point-pair forces of a rod pair are summed
  onto its four end nodes before they are added to the node forces (4 writes
  per pair instead of up to 12); the contact pressure still sums the
  magnitudes of the individual point-pair forces. Force evaluation no
  longer allocates.
- **Diagnostics:** `World.rod_field_builds` and `rod_field_pair_count()`
  (Python: `w.rod_field_builds()`, `w.rod_field_pair_count()`).

### Benchmark

A packed monolayer of rods (~5 um^2 of floor per rod, EPS 0.5, `range = 5`,
`K = 0.1`, the ForceField forces), 30 s warm-up, then 400 steps timed; best
of three interleaved runs (the machine was busy with PyCharm indexing). The
bond version is the final bond rules, rebuilt from the old history in a
separate environment.

| rods | no adhesion | bonds | field, before | field, now | now / bonds |
|---|---|---|---|---|---|
| 500 | 0.30 ms/step | 0.62 | 2.71 | 0.80 | 1.3x |
| 2,000 | 0.54 | 1.33 | 5.23 | 2.06 | 1.6x |
| 8,000 | 1.26 | 5.09 | 22.3 | 8.10 | 1.6x |

At 8,000 rods the list holds 195,122 pairs (24 per rod; the bonds were
19 per rod) and was rebuilt 13 times in 400 steps. The remaining gap is the
three point pairs per rod pair and the slightly longer list.

### Tests

`tests/rod_field.rs` gains two: the cached list gives a bit-for-bit
identical trajectory to rebuilding every step (`skin = 0`) on a 300-rod
colony while rebuilding far less often, and a 1,500-rod colony gives the
same result on 1 and 4 threads. `cargo test -p simbiotics-core`: 126 passed.

---

## 2026-11-24: harmonic attraction field replaces the rod-rod spring bonds

The persistent spring bonds (`rod_spring_adhesion`) are **removed from the
engine, the Python API, the tests and the scripts**. Rod-rod adhesion is now
a force field, `rod_harmonic_adhesion`. The entries below this one that
describe the bonds are kept as history only.

### How we got here (same day)

1. **The rest gap pushed touching rods apart.** The bond's rest length was a
   0.4 um surface gap (`rest_gap = R`), so a bond between touching rods
   pushed them apart with up to 3x the strongest pull it could give. The
   rest length became `rest_length` = 0.8 um axis to axis (rods touching),
   tension only; collisions handle overlap.
2. **Cells did not clump.** A bond could only form where it would not break
   at once (0.2 um surface gap), so `ADH_RANGE` never set the bonding reach:
   seeded rods 2-4 um apart never interacted; only sister cells bonded. The
   rules were simplified: `k = K e` (no distance dependence), bond whenever
   the gap is under `ADH_RANGE`, break only beyond it (`extension` removed).
3. **Rods stretched in the two-rod test** (2.0 -> 4.0 um). Not a bond bug:
   a rod's spine spring is applied only by the `interactions` force, which
   the test model lacked, so the two caps moved independently. With it the
   rods are rigid (< 0.4% stretch). `biofilm_bacillus_3DSpring.py` always
   had `interactions`, so the colony runs were not affected.
4. **Bonds sat at a single point** (for parallel rods, at a tip), giving V
   shapes, and could not make angled rods line up. Replaced by the field.

### The model

No state is kept between steps; nothing forms or breaks. Every step, for
every pair of rods (a = the lower index), with `e` the mean of the two
cells' `eps_level`:

```
overlap   rod b projected onto rod a's axis, clipped to rod a: [lo, hi]
samples   s = lo, (lo + hi)/2, hi on rod a, each paired with the FACING
          point of rod b (the one that projects onto it)
          - b straight across a's axis (zero-width overlap): b's two ends
            and middle, all facing the one point of a
          - no overlap (tip to tip, a T past a tip): the segments' single
            closest-point pair, three times
d_i       distance of pair i (axis to axis), g_i = d_i - r_a - r_b
F_i       (strength * e / 3) * max(d_i - rest_length, 0)  along a -> b,
          only while g_i < range
```

This is the gradient of `U = sum_i (k/6)(d_i - rest_length)^2`,
`k = strength * e`. Each `F_i` is split between its rod's end caps by the
lever rule, `(1-s) F`, `s F` (and `-(1-t) F`, `-t F` on b), so off-centre
pulls give torque and the rods rotate. Forces are equal and opposite along
the line between the points: momentum and angular momentum are conserved.

- **Why facing points, not nearest points.** Pairing each sample with the
  nearest point of b put all three at b's near tip for angled rods, and the
  resulting torque turned them AWAY from parallel (caught by a unit test).
  With facing points, b's far end, being farther away, is pulled harder,
  so angled rods turn towards parallel.
- **Contact.** Tension only: at the rest length (0.8 um, rods touching) the
  field is slack; the collision force alone pushes overlapping rods apart.
- **Candidates** come from the rod-centre grid (cell size
  `L_max + 2 r_max + range`), so the node neighbour lists are not widened.
  (Since the entry above: from a cached pair list, rebuilt with that grid.)
- **Rods must have `{"type": "interactions"}`** in the force list, or their
  spine spring is not applied and they stretch freely. A load-time check
  was tried and dropped: existing test models place rods without forces.

### Two-rod test (`two_cell_capture.py`)

Two rigid rods, no growth, 3 um surface gap, `K = 1`, `e = 1`,
`range = 5 um`, 40 s. All reach contact (final gap 0.01-0.05 um), none
stretches (spine 2.000 +/- 0.004 um).

| case | angle, start -> 40 s | what happens |
|---|---|---|
| parallel | 0 -> 0 | pulled in evenly, side by side |
| staggered | 0 -> 0 | only the short overlap near the tips attracts: they swing into a tilted line, tip to tip |
| end_to_end | 0 -> 0 | straight together |
| T_middle | 90 -> 83 | b keeps being pulled after contact and starts to lie down on a |
| T_end | 90 -> 90 | balanced: no torque (a perturbation would tip it) |
| oblique | 60 -> 36 | turns towards parallel |

For comparison, the removed bonds gave parallel 0 -> 85 (a V) and oblique
60 -> 67 (away from parallel).

### Engine changes (`crates/`)

| File | Change |
|---|---|
| `simbiotics-core/src/rodfield.rs` | **New.** `Params { range, strength, rest_length }`, `samples`, `pair_forces`; the shared helpers moved here from `rodbonds.rs`: `at`, `closest_fractions`, `split` (lever rule), `pair_eps` (was `bond_eps`) and `CentreGrid`. |
| `simbiotics-core/src/rodbonds.rs` | **Deleted** (`RodBond`, bond `Params`, `spring`, `project`). |
| `simbiotics-core/src/forces.rs` | `Force::RodHarmonicAdhesion`, JSON type `"rod_harmonic_adhesion"` (keys `range`, `strength`/`k`, `rest_length`; `rest_length` > 0 required). `Force::RodSpringAdhesion` and `"rod_spring_adhesion"` removed: a model that still uses it fails with "unknown force type". |
| `simbiotics-core/src/world.rs` | New `rod_harmonic_adhesion()` pass after rod collisions, threaded for large counts. Removed: `rod_bonds`, `rod_bond_keys`, `rod_bonds_formed/broken`, `TAG_RODBOND`, the `rod_spring_adhesion()` pass, the hand-over at division and the remap at compaction. |
| `simbiotics-core/src/lib.rs` | `pub mod rodfield;` replaces `pub mod rodbonds;`. |
| `simbiotics-core/tests/rod_field.rs` | **New**, replaces `rod_springs.rs`: parallel rods pulled into contact and staying rigid; nothing beyond the range; EPS needed on at least one cell; angled rods turn towards parallel; overlap separated by collisions only; `rest_length` required; substrate bonds capped per cap (kept from the old file). |
| `simbiotics-py/src/lib.rs` | Removed `rod_bond_count()`, `rod_bond_events()`, `rod_bond_points()`. |

`cargo test -p simbiotics-core`: 124 passed, 0 failed.

### Python changes (`playground/biofilm_wrinkles/`)

- **`biofilm_bacillus_3DSpring.py`:** uses `rod_harmonic_adhesion`.
  Removed `CELL_BOND_RATE` and `CELL_BOND_CHECK_DT`; `CELL_SPRING_K` is now
  the field's constant (shared by the three point pairs); the spring counts
  are gone from the log and the animation title, and `colony.npz` no longer
  has `spring_points`. The file and output names (`3DSpring`, `spring/`)
  are unchanged.
- **`two_cell_capture.py` (new):** the two-rod test above; six orientation
  cases (`parallel`, `staggered`, `end_to_end`, `T_middle`, `T_end`,
  `oblique`), one animation each plus a summary figure under `spring/`.

### Notes and limitations

- **Every pair in range interacts, every step.** With `range = 5 um` a rod
  feels all neighbours within 5 um; cost grows with density x range^3
  (see the pair-list entry above for timings).
- **The field keeps pulling after contact** wherever other sample points are
  still beyond the rest length (e.g. the far end of a T), pressing the rods
  against the collision force.
- **Only the overlap attracts.** Staggered rods meet tip to tip rather than
  sliding side by side.

---

## 2026-11-23: spring parameters changed (by hand, in the editor)

> **Removed 2026-11-24:** this entry describes the spring-bond model
> (`rod_spring_adhesion`), which has been removed; see the entry above.

- In `biofilm_bacillus_3DSpring.py`, `ADH_RANGE` went from 1.0 to 2.0 um
  and `CELL_SPRING_K` from 10.0 to 1.0.
- The comment beside `CELL_SPRING_K` ("peak bond force 0.09 * K * e") was
  worked out for `ADH_RANGE = 1`. With `ADH_RANGE = 2` and rest gap 0.4 the
  peak is `K * e * (2 - 0.4)^2 / (4 * 2) = 0.32 * K * e`.
- The `matplotlib` imports were reordered (pyplot is now imported before
  `matplotlib.use("Agg")`). It still runs headless with the Agg backend.
- The 3 × 3 scan figures (`figures/adh_scan/adh*_ext*/`) were added. They
  come from the old 3DNutrient model (see below).

---

## 2026-11-23: folder moved, `.venv` rebuilt, engine installed, 3DSpring decluttered

- **Runs:** all simulation runs were stopped, including the field-free
  spring visualization at 5.7 h; its partial output was discarded. The 3 × 3
  adhesion scan had already finished. It ran `scan_adhesion.py` on the
  ORIGINAL model (`biofilm_bacillus_3DNutrient.py`: `chemical_adhesion` with
  the diffusing EPS field, one substrate bond per cell) and the original
  engine library, so its results describe the old model, not the spring
  model.
- **Folder:** `~/Projects/AgmonLab/Viva_Simbiotics` was moved to
  `~/Projects/AgmonLab/viva-simbiotics`.
- **`.venv`:** rebuilt with `uv sync --extra dev`; the old one is kept as
  `.venv.old-path` until it is deleted. The rebuild compiled the current
  engine and installed it into the source tree
  (`viva_simbiotics/simbiotics_core*.so`), so the separately staged library
  is no longer needed and `.venv/bin/python` runs the spring model directly.
- **`biofilm_bacillus_3DSpring.py` decluttered** (624 → 477 lines) with no
  change to the simulation:
  - The docstring is reduced to the model, outputs and run command. The
    hypothesis essay, the history of the old adhesion and an outdated
    `collisions_extended` reference are gone.
  - `D_AGAR` and `SurfaceNutrient.diffuse()` are removed (lateral agar
    resupply, a no-op at `D_AGAR = 0`).
  - The `surf=None` / `dt` options of `biology_step` are removed: the agar
    reservoir is always used and the step is always `CONTROL_DT`.
  - `seed_flat(spacing=...)` and the `model()` arguments are gone; both read
    the module constants.
  - The unused `"range": 20` of `collisions_complete` is dropped (it was the
    default anyway); its `k` is now the named constant `COLLISION_K`.
  - The EPS formula lives in one function, `eps_level()`, used by both the
    run and the figure.
  - The path set-up no longer prepends the playground folder, which nothing
    imports from.
  - **Check:** the previous and decluttered versions were run for 1 h with
    the same seed. Final rod ends, agar reservoir and spring attachment
    points are bit-for-bit identical.

---

## 2026-11-23: EPS field removed; per-cell EPS levels; faster bonding search

> **Partly removed 2026-11-24:** the per-cell EPS levels still hold (the
> field uses the mean of the two cells' levels); the bond formation rate,
> `form_interval` and `CELL_BOND_CHECK_DT` are gone; `CentreGrid` now lives
> in `rodfield.rs`.

### Why

The diffusing EPS field (a secreted chemical with diffusion, decay, a
diffusion grid and a calibrated half-saturation) was judged wrong for this
model and removed. EPS is now a per-cell LEVEL computed from the cell's own
local nutrient, with no diffusion. Profiling also showed the first spring
version was about 2x slower per rod than the old model at ~2,000 rods (the
"20%" quoted earlier came from a 10-rod test, where EPS diffusion dominates
the cost, and was misleading).

### The EPS level

Every control step (20 s), each cell gets

```
eps = EPS_MIN_FRAC + (1 - EPS_MIN_FRAC) * (1 - monod)^EPS_HILL      (0..1)
```

using the same Monod factor as its growth: `monod = n/(KS + n)`, with
`n = S(x, z) * exp(-(y - y_floor)/DECAY)`. A bond uses the mean of its two
cells' levels:

```
e = (eps_a + eps_b) / 2
k = CELL_SPRING_K * e * (1 - g/ADH_RANGE)      formation rate = CELL_BOND_RATE * e
```

The lowest level is about 0.16, not 0.01: on fresh agar a flat rod's
centre sees `n = e^(-0.2) = 0.82`, so `monod = 0.845`. This was discussed
and kept as is. Daughters inherit their mother's level until the next
control step.

### Speed-ups (from profiling the live runs with macOS `sample`)

| Cost (old model, ~4,000 rods) | share |
|---|---|
| `chemical_adhesion` EPS look-ups (27 voxels with `pow()` per cap pair) | ~60% |
| rod-rod collisions | ~25% |

| Cost (first spring version, ~2,000 rods) | share |
|---|---|
| rod-rod collisions over the widened neighbour lists | ~33% |
| searching for new bonds every step | ~32% |
| rebuilding the widened neighbour lists | ~18% |

1. **Bonding search every `form_interval`** (`CELL_BOND_CHECK_DT = 1 s`)
   instead of every 0.05 s step, with the exact Poisson probability
   `1 - exp(-rate * e * interval)`. That is 20x fewer searches.
2. **A rod-centre grid for candidates** (`rodbonds::CentreGrid`, cell size
   `L_max + 2 r_max + range`) instead of widening every node's neighbour
   list. Collisions and neighbour lists are back to their old cost. This
   also reverts the collision side effect described in the entry below:
   collision behaviour is again identical to the 3DNutrient model.
3. **No EPS field:** no diffusion solve and no EPS concentration look-ups.

A 40-simulated-minute smoke test now takes 41 s, against 103 s for the
field-based spring version and 86 s for the old model.

### Engine changes

| File | Change |
|---|---|
| `forces.rs` | `RodSpringAdhesion { range, strength, rate, extension, rest_gap, form_interval }`: `chemical`, `half` and `hill` removed, `form_interval` added (JSON key, default 0 = every step). It no longer needs or widens the neighbour list. |
| `rodbonds.rs` | `Params` loses `half`/`hill`/`eps_factor`. `stiffness` takes the bond's EPS level (clamped 0..1). `form_probability` is now Poisson over the interval. New `bond_eps` (mean) and `CentreGrid`. Tests: 8. |
| `world.rs` | The pass reads each cell's `eps_level` property (0 if unset). Bonding search runs every `form_interval` using the centre grid. The neighbour-reach widening and the chemical binding for this force are removed. |
| `tests/rod_springs.rs` | Uses per-cell levels. New tests: no bond without EPS on either cell, one cell with EPS is enough (mean); search only every `form_interval`; daughter inherits the level. Tests: 7. |

`cargo test -p simbiotics-core`: 123 passed, 0 failed (108 pre-existing +
15 new).

### Python changes (`biofilm_bacillus_3DSpring.py`)

- **Removed:** the `eps` chemical, the `diffusion` section and its CFL
  check, the `secretor` behaviour, `calibrate_half()`, the `with_eps`
  switch, and the parameters `LAMBDA_EPS`, `D_EPS`, `K_EPS`, `EPS_MAX`,
  `DEPTH` and `ADH_HILL`.
- **Added:** `CELL_BOND_CHECK_DT = 1.0`.
- `biology_step` sets the levels with `w.set_cell_eps_levels(ids, eps)`.
- The depletion figure plots "EPS level" instead of "EPS rate / max".

---

## 2026-11-23: renamed `Viva_Simbiotics` → `viva-simbiotics`

- Every reference in the tracked files was updated: the README title, the
  `cd` paths in `docs/GUIDE.md` and `docs/TUTORIAL.md`, the `PYTHONPATH`
  lines in the `playground/biofilm_wrinkles/*.py` docstrings,
  `Validation/`, and `.idea/viva-simbiotics.iml`.
- GitHub repo renamed to `SabyasachiSutradhar/viva-simbiotics`; the `origin`
  remote was updated to match.
- The folder `~/Projects/AgmonLab/Viva_Simbiotics` is moved to
  `~/Projects/AgmonLab/viva-simbiotics`, and `.venv` is rebuilt, because a
  virtualenv hard-codes its own path in its script launchers and `.pth`
  files.

---

## 2026-11-23: persistent rod-rod springs (`rod_spring_adhesion`)

> **Removed 2026-11-24:** the bond model described here is gone (see the
> top entry). What still holds: the per-cap substrate bonds
> (`max_surface_bonds_per_cap`, `adhesion.rs`), `surface_bond_count()`, and
> the reasons the old `chemical_adhesion` did not fit rods.

### Why

The old cell-cell adhesion (`chemical_adhesion`, `forces.rs`) has three
properties that do not fit rod-shaped cells:

1. **It acts only between end caps.** It is a node-node force: it uses the
   distance between cap centres, not between the closest points of the two
   rods. Two rods touching along their sides attract only through caps that
   happen to be within range; the middle of a rod has no adhesion.
2. **It has no pull once cells touch.** The force is `s (1 - gap/range)`
   for `0 < gap < range` and zero at contact. It acts as a sticky shell,
   not a spring that holds cells at a set distance.
3. **It is recomputed every step and has no memory.** It always points along
   the current line of centres, so rods slide past each other freely.

`MAX_CELL_BONDS` in the 3DNutrient model was inert: the model defines only an
`adhesin <-> agar` interaction, so `cell_adhesion` never forms a cell-cell
bond. Also, `max_surface_bonds` counted per cell and shared slots with
cell-cell bonds (`has_max_cell_bonds`: `cell_bonds >= max_cell_bonds -
surface_bonds`).

### What was requested

- Substrate bonds separate from cell-cell bonds.
- At most 2 substrate bonds on each cap.
- Cells bond to as many neighbours as are within `ADH_RANGE` (measured as
  the minimum distance between the rods), with a Hookean spring at the
  points of minimum distance.
- Rest length = the cell radius, as a surface gap: `g_rest = R`.
- The force on each rod is split between its two caps in proportion to the
  attachment point's position along the rod.
- Bonds are persistent: the attachment points `(s, t)` are recorded and kept
  as the rods move.
- Breaking uses the `SUB_EXTENSION`-style criterion; formation is at a rate,
  and that rate depends on EPS.
- After division a bond goes to whichever daughter holds its attachment
  point.
- The spring constant depends on EPS (less nutrient → more EPS → stiffer)
  and on distance (weaker when far apart), and the bond should detach
  smoothly, like an adhesion force.

### The model

For a bond between rods a and b, the attachment points are
`P_a = a0 + s (a1 - a0)` and `P_b = b0 + t (b1 - b0)`. The surface gap is
`g = |P_b - P_a| - r_a - r_b`, and `C` is the EPS concentration at the
bond midpoint.

```
e(C) = C^hill / (half^hill + C^hill)           EPS (matrix) factor, 0..1
w(g) = clamp(1 - g / range, 0, 1)              distance factor
k    = strength * e(C) * w(g)                  spring constant
F    = k * (g - rest_gap)   along P_a -> P_b   (> 0: pulls the rods together)

rod a:  (1 - s) F on node 0,   s F on node 1
rod b: -(1 - t) F on node 0,  -t F on node 1   (equal and opposite)
```

- **Smooth detachment.** Because `k` falls to zero at `range`, the force
  `(1 - g/range)(g - rest_gap)` rises as the bond stretches, peaks halfway
  between `rest_gap` and `range`, then falls to zero. The peak force is
  `strength * e * (range - rest_gap)^2 / (4 range)`.
- **Formation.** Each step, every pair of rods that is not yet bonded and
  has a closest-point gap `g < range` that would not immediately break
  (`can_form`) bonds with probability `rate * e(C) * dt`. The bond is placed
  at the closest points `(s, t)`. There is at most one bond per rod pair.
- **Breaking.** A bond breaks when `g - rest_gap > rest_gap * extension`
  (the same rule as the engine's substrate bonds,
  `extension > rest * extension_percentage`) or when `g >= range`.
- **Division.** Before the parent is re-laid, the world position of each of
  its attachment points is recorded. Each point is then projected onto the
  parent's new axis and the daughter's axis; the bond goes to the nearer one
  and its fraction is recomputed. The rest gap is unchanged.
- **Death and compaction.** Bonds of removed rods are dropped and the
  indices of the rest are remapped.
- **Determinism.** The formation draw for each pair uses its own RNG stream,
  `Rng::stream(seed ^ TAG_RODBOND, step, key)`, and candidates are
  committed in a fixed order. Results do not depend on the thread count.

### Engine changes (`crates/`)

| File | Change |
|---|---|
| `simbiotics-core/src/rodbonds.rs` | **New.** `RodBond { a, b, id_a, id_b, s, t }`; `Params` (`eps_factor`, `stiffness`, `breaks`, `can_form`, `form_probability`); `closest_fractions` (segment-segment closest points, Ericson 5.1.9); `project`; `spring`; `split` (lever rule). Six unit tests. |
| `simbiotics-core/src/forces.rs` | New `Force::RodSpringAdhesion { chem_name, chem, range, strength, half, hill, rate, extension, rest_gap }`. JSON type `"rod_spring_adhesion"` (keys `chemical`, `strength`/`k`, `half`, `hill`, `range`, `rate`, `extension`, `rest_gap`). Binds its chemical in `resolve_with`. Its `range()` is `2 r_max + range`, and it needs the neighbour list. |
| `simbiotics-core/src/world.rs` | `World.rod_bonds`, `rod_bond_keys` (pair set by agent id), and `rod_bonds_formed` / `rod_bonds_broken` counters. New `rod_spring_adhesion()` pass, called in `physics()` after the rod collision pass: (1) update forces and break bonds, (2) form new bonds, (3) commit. Both phases are threaded for large counts and run inline for small ones. `ensure_grid` widens the neighbour reach to `L_max + 2 r_max + range` when the force is present. `divide_with_ratio` hands bonds to the daughters (`remap_rod_bonds_on_division`), and `compact` remaps or drops them. |
| `simbiotics-core/src/adhesion.rs` | `cell_adhesion` gains `max_surface_bonds_per_cap` (alias `max_surface_bonds_per_node`, default 0 = old behaviour). When it is set, `run_adhesion_per_node` counts substrate bonds per node, substrate bonds no longer use cell-bond slots, every node gets its substrate step first, and a missing cell-cell interaction skips that one contact instead of ending the cell's turn (the old Java-port `return`). |
| `simbiotics-core/src/lib.rs` | `pub mod rodbonds;` |
| `simbiotics-core/tests/rod_springs.rs` | **New.** World-level tests: parallel rods bond once and relax to the rest gap; no bond out of range; no bond without EPS; division hands a bond at s = 0.9 to the parent and one at s = 0.1 to the daughter; compaction drops the bonds of killed rods; substrate bonds are capped at 2 per cap. |
| `simbiotics-py/src/lib.rs` | New Python methods `rod_bond_count()`, `rod_bond_events()` → (formed, broken), `rod_bond_points()` → [(point on a, point on b)], and `surface_bond_count()`. `bond_count()` is documented as including rod spines. |

`cargo test -p simbiotics-core`: 120 passed, 0 failed. That is the 108
tests that existed before, all still passing, plus the 12 new ones.

### Python changes (`playground/biofilm_wrinkles/`)

**`biofilm_bacillus_3DSpring.py` (new)** is a copy of
`biofilm_bacillus_3DNutrient.py`, which is unchanged.

- Cell-cell adhesion: `chemical_adhesion` is replaced by
  `rod_spring_adhesion`, using the same `half` calibration
  (`calibrate_half` now removes the new force for its single-cell run).
- Substrate: `max_surface_bonds_per_cap = MAX_SUB_BONDS_PER_CAP = 2`.
- Parameters removed: `ADH_STRENGTH`, `MAX_CELL_BONDS`, `MAX_SUB_BONDS`,
  `UNIFORM_COLOR`, `UNIFORM_ALPHA`. The `set_cell_adhesion_factors` call is
  also gone: it scaled only the cell-cell bonding rate of `cell_adhesion`,
  which no longer applies.
- Parameters added: `CELL_SPRING_K = 10`, `CELL_BOND_RATE = 1 /s`,
  `CELL_EXTENSION = 0.5`, `CELL_REST_GAP = R_ROD`,
  `MAX_SUB_BONDS_PER_CAP = 2`, and `ROD_ALPHA = 0.8`.
- `CELL_SPRING_K = 10` gives a peak bond force of about `0.9 e`, the scale
  of the old `chemical_adhesion` at strength 1.
- Output: one animation, `spring/animations/bacillus_top_spring.mp4` (rods
  coloured by height over the nutrient heatmap, 80% opacity, live spring
  count in the title). Figures and `colony.npz` (now including
  `spring_points`) go under `spring/`, and the log reports cell springs and
  substrate bonds separately.
- `sys.path` now appends the repo root instead of prepending it, so a
  `PYTHONPATH` pointing at another build of `viva_simbiotics` takes
  precedence.

### Notes and limitations

- **Rest gap `R` means bonded neighbours sit 0.4 um apart**, surface to
  surface. Sister cells, which are born touching end to end, are pushed
  apart to that gap. Expect a looser packing than with the old model.
- **One bond per rod pair.** Two rods lying side by side are joined at a
  single point, so they can still pivot about it. Two bonds per pair (one
  near each end) would resist rotation; this is not implemented.
- **The new path skips EPS particles.** The per-cap substrate path does not
  form cell-EPS bonds. The biofilm model uses an EPS field, not EPS
  particles, so it is unaffected.
- **Side effect on collisions.** With `collisions_complete` (used by these
  models), `ensure_grid` widens the neighbour reach for rods only for
  `collisions_extended`. Without the new force the reach is about
  `2 r + skin` = 1.8 um, so long rods crossing near their middles can miss
  each other's collision. The new force widens the reach, so
  `biofilm_bacillus_3DSpring.py` also gets more complete rod-rod
  collisions. This is a pre-existing behaviour of the 3DNutrient model,
  left as is so its results stay unchanged; worth a separate look.
- **Speed.** A 40-simulated-minute smoke test took 103 s against 86 s for
  the 3DNutrient model, both measured while other runs were using the CPU.

### Building

```bash
maturin develop --release        # installs into the source tree (viva_simbiotics/*.so)
# or, without touching the installed library:
maturin build --release -i .venv/bin/python   # wheel in target/wheels/
cargo test -p simbiotics-core
```

---

## 2026-11-22/23: adhesion parameter scans (`scan_adhesion.py`)

- `scan_adhesion.py` (new) runs `biofilm_bacillus_3DNutrient.py` unchanged
  except for the scanned parameters. It patches the module globals before
  `run_colony()` and replaces `animate`.
- First scan: `ADH_STRENGTH = 0.02, 0.2, 2.0, 4.0`, with two mp4s per
  value. All four completed; 0.02 hit the box wall at 5.72 h. Weak adhesion
  gave a compact disc; `ADH_STRENGTH = 4` gave a web of curving chains with
  open gaps.
- Second scan (current version of the script):
  `ADH_STRENGTH = [0.02, 0.2, 2.0]` × `SUB_EXTENSION = [0.1, 0.5, 0.9]`,
  one height + nutrient mp4 per run at 80% opacity, labelled with both
  values. It runs 4 at a time. Outputs go to `animations/adh_scan/`,
  `data/adh_scan/`, `figures/adh_scan/` and `logs/adh_scan/`.

## 2026-11-22: animation changes to `biofilm_bacillus_3DNutrient.py`

- The top-view animation shows the agar reservoir `S(x, z)` as a heatmap
  (`YlGn`, 0 to `N0`) under the rods.
- The side (cross-section) animation was removed.
- A uniform-colour top view was added (`bacillus_top_uniform`). Later it
  was drawn without the heatmap, at opacity 0.55 (`UNIFORM_ALPHA`).

## Correction (2026-11-23)

I said earlier in the session that the logs showed "bonds 1-2", meaning
substrate bonds almost all broke. That was wrong: the log lines had been cut
at 120 characters. The real counts are, e.g., `bonds 27854` with 17598 rods.
That number includes one spine bond per rod, so about 10,000 substrate
bonds: roughly 58% of rods anchored.
