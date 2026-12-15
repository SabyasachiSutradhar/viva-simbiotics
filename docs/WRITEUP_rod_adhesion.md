# Write-up: rod-rod adhesion (site bonds, harmonic field), rod drag and per-cap substrate bonds

Change log for the biofilm-wrinkling work and the engine changes it needed.
Newest entries first. Every engine change is opt-in: existing models
(including `biofilm_bacillus_3DNutrient.py`) run exactly as before.

**Paths in this file are historical and are not kept up to date.** Each entry
names the folder the scripts were in on its own date: `playground/biofilm_wrinkles/`
before 2026-12-03, then `playground/` directly. As of 2026-12-14 the earlier
`biofilm_bacillus_*.py` variants and their output folders live in
`playground/Old_Stuff/`, and the current model is
`playground/biofilm_bacillus_Capsule_EPS.py`.

---

## 2026-12-14: rod contacts are found over body centres, not end caps (branch `validation-v2`)

**Not opt-in; affects every model with rods longer than ~2.3 um of spine,
including `biofilm_bacillus_SiteBonds_vivarium.py`.** Contacts that were
silently absent now apply, so trajectories change.

Two capsules touch when the closest points of their AXES are within
`r_a + r_b`, and those points can lie anywhere along either rod - so a pair
may overlap with all four end caps far apart. `capsule_collisions` looked
for candidate partners in the NODE neighbour list, whose reach is set for
contacts between single spheres. `ensure_grid` widens that reach to
`lmax + max_d` (the correct bound: each rod's nearest cap is at most `L/2`
from the contact, so `L_a/2 + 2r + L_b/2`), but only when the force list
holds `Force::CapsuleCollisions`. `collisions_complete` runs the same pass
(`world.rs`) while `Force::range` reports only `2 * max_radius`
(`forces.rs`), so a `collisions_complete` model searched 1.8 um
(`2 * 0.4 + PORT_NEIGHBOUR_SKIN`) instead of 5.6 um, and dropped every
contact whose caps were further apart than that:

| geometry (surface gap 0.7 um, r = 0.4) | nearest cap-cap | dropped once the spine passes |
|---|---|---|
| crossed at the midpoints | `sqrt(L^2/2 + 0.49)` | 2.35 um |
| half-staggered parallel | `sqrt(L^2/4 + 0.49)` | 3.32 um |
| sphere on a rod's middle | `sqrt(L^2/4 + 0.49)` | 3.32 um |
| parallel and aligned, or tip-offset | 0.70 | never |

The biofilm model's rods run from 2.0 um of spine at birth to about 4.4 um
at division, so crossed and half-staggered contacts - the geometries a
buckling colony is made of - were missing for much of each cell cycle,
and the rods interpenetrated. F06 passes because it tests a 2.0 um spine,
where the nearest caps are 1.58 um apart: inside the old reach by 0.22 um.
The symptom that gives it away is that `PORT_NEIGHBOUR_SKIN`, documented as
a speed knob no result depends on, changed the forces.

`capsule_collisions` now finds its candidates in a grid over body CENTRES,
as `rod_harmonic_adhesion` and the site-bond attachment pass already did:
rods first, then (under `collisions_complete`) every node that is not part
of a rod. The cell is `lmax + 2 r_max`, which is what the pair geometry
asks for, and the node neighbour list is left alone, so no other force pays
for the wider search.

**Second fix in the same pass: periodic faces.** `segment_collision` and
`point_segment_collision` take raw positions, so a pair straddling a
periodic face was measured a whole box apart and never touched, even when
the node list did offer the pair. Each partner is now placed in the rod's
own periodic frame (`bounds.shortest_vector`) before the contact law runs,
as `rodfield` does. `CentreGrid` wraps too: a periodic axis is cut into a
whole number of cells, each at least the size asked for, so cell `n - 1`
and cell `0` are neighbours across the face. That also closes the same hole
in `rod_harmonic_adhesion` and in site-bond attachment, which used
`CentreGrid` without wrapping.

Tests: `crates/simbiotics-core/tests/capsule_reach.rs` (long staggered and
crossed rods repel; a sphere at a long rod's midpoint is pushed off; rods
touching across a periodic face repel; results do not depend on
`PORT_NEIGHBOUR_SKIN`) and `rodfield::tests::centre_grid_wraps_across_periodic_faces`.

| File | Change |
|---|---|
| `simbiotics-core/src/geometry.rs` | `capsule_collisions` searches a `CentreGrid` over rod and lone-node centres instead of the node neighbour list; partners are mapped into the rod's periodic frame before the contact law. |
| `simbiotics-core/src/rodfield.rs` | `CentreGrid` takes `&Bounds` and wraps on periodic axes (per-axis cell size and cell count). |
| `simbiotics-core/src/sitebonds.rs` | `CentreGrid::new` call updated for the new signature (attachment now wraps too). |

---

## 2026-12-04: Brownian noise scaled with the sideways rod drag (branch `validation-v2`)

**Not opt-in; affects models with `rod_drag_anisotropy` and `brownian`**
(the Ridges model). `"scale_brownian": false` on `rod_drag_anisotropy` gives
the old behaviour.

`rod_drag_anisotropy` raised the drag across a rod's axis to `factor * gamma`
but left the `brownian` noise isotropic, so fluctuation-dissipation failed:
a rod diffused sideways at `D/factor^2` instead of `D/factor` (half the
physical value at factor 2). The force pass now keeps each node's Brownian
draw apart (`scratch_brownian`), and `rod_drag_anisotropy` adds
`(sqrt(factor) - 1)` times its component across the axis, so the noise
variance across the axis is `factor` times that along it. No extra random
numbers are drawn, so models without the anisotropy are bit-identical.
Test: `rod_brownian_noise_is_scaled_across_the_axis` (`tests/site_bonds.rs`:
the centre-of-mass velocity variance across/along is 1.009 against the
discrete prediction 1.016, and 0.254 = 1/factor without scaling);
validations F15 part B (noise recovered from the motion: variance ratio 2.03
and 4.06 for factors 2 and 4) and F17 (b) (exact, node by node).

A real rod of these proportions (r = 0.4 um, spine 2-4.8 um, length/diameter
3.5-7) has a drag ratio of 1.2-1.35, not 2 (Tirado et al. 1984); 2 is the
slender-body limit.

---

## 2026-12-03: rod division conserves mass (branch `validation-v2`)

**Not opt-in; affects every model with dividing rods** (including
`playground/biofilm_wrinkles/`). Set `PORT_ROD_DIVISION_JAVA = 1` to get the
old behaviour back.

Validation B01 found that Java's `CapsularBody.divide`, copied in
`divide_rod`, reset both daughters to the birth length and mass. The mother
had at least `rho pi r^2 (3r + 2 L_b)`, so `rho pi r^3` (7.7 % of the rod at
L_b = 2, r = 0.4) vanished at every division, and a colony was 12.5 % light
after five generations. `divide_rod` (`morphology.rs`) now gives each
daughter half the mother's mass, with the length `Rod::set_mass` gives
(L/2 - r/2, i.e. L_b + r/2 at the threshold). The division threshold
2 L_b + 2 r is unchanged. After the first generation the cycle is
(m_thr/2)/g, about 7 % shorter than Java's (m_thr - m_b)/g. The pair of
daughters is r longer than the mother (four caps against two, while the
volume law counts r of length for the caps), and the outer ends move out by
r/2 each. Tests: `rod_grows_and_divides_along_its_axis_conserving_mass` and
`rod_division_java_mode_resets_to_birth_length` (`tests/morphology.rs`);
validation: `Validation/B_rods_death/B01_rod_growth_division/`.

---

## 2026-12-03: specific growth rates for Monod-driven growth (branch `validation-v2`)

**Opt-in.** `constant_growth` takes `specific: true`: `rate` is then a
specific rate mu (1/s), and each step adds dt mu m. `World.set_cell_specific_growth_rates(ids, mus)`
switches cells to it; the absolute setters switch them back. On
`SimbioticsProcess` it is the input `cell_specific_growth_rates`;
`MonodKinetics` sends it with `growth_output: specific`. Daughters inherit mu,
which stays correct for them, where an inherited absolute rate made biomass
the nutrient did not pay for (5.6 % of a batch culture; 3.1 % with specific
rates). Test: `specific_growth_compounds_and_is_inherited`
(`tests/world.rs`); validation: `Validation/A_core/A04_growth_monod/` part D.

---

## 2026-12-03: `max_cell_bonds` counts bonds as they form, as Java (branch `validation-v2`)

**Not opt-in; affects models where several cells can bond one cell in the
same step** (high bond rate, dense contacts).

Validation A03 found that `cell_adhesion`'s `max_cell_bonds` did not stop a
cell with a large id from being bonded by many lower-id partners in one step:
the behaviours read every partner's bond counter as it stood at the start of
the step. Java runs cells in turn and increments BOTH counters as each bond
forms (`cellBondFormed()` on each), so later partners see the cap. A hub with
6 touching partners, cap 2 and rate dt = 1 got 6 bonds; it now gets 2.
`Scratch::cell_bonds_to` (`world.rs`) carries the bonds formed towards each
agent earlier in the step from agent to agent, like the effect list, and
`Adhesion::at_cap` (`adhesion.rs`) uses it for both the own-cap and the
partner-cap checks, in both the Java and the per-cap modes. Java's quirk that
a cell's own cap is checked only once per node, before its contact loop, is
kept (a hub with the smallest id still bonds all its contacts in one pass).
Test: `crates/simbiotics-core/tests/cell_adhesion_cap.rs`; validation:
`Validation/A_core/A03_cell_adhesion/`.

---

## 2026-12-03: boundary crossing counters count every face (branch `validation-v2`)

**Not opt-in; affects only the `cyclical_counting` and `bactostat` counters**
(no positions or forces change).

Validation A02 found that a node crossing counting faces on two axes in the
same step was counted on only one of them: `CollideResult.crossed` held a
single `(axis, face)`, so the later axis overwrote the earlier. Java counts
each axis in its own boundary object. In a 40 um periodic box with 500 walkers
12 of ~18 000 crossings were lost over 1500 s (8 on x, 4 on y); for `bactostat`, which counts every
step a centre is beyond a face, cells far outside the box are usually beyond
two or three faces at once, and the counter read 37 % low. `crossed` is now a
per-face bit mask (`agent.rs`, `boundary.rs`), counted face by face in
`apply_surface_effects`. New Python binding `World.boundary_crossings()`
returns the counters as `[[x_min, x_max], [y_min, y_max], [z_min, z_max]]`.
Test: `boundary.rs::crossing_two_axes_in_one_step_counts_both`; validation:
`Validation/A_core/A02_boundaries/`.

---

## 2026-12-03: substrate bonds form by distance in the per-cap mode (branch `validation-v2`)

**Not opt-in for models that set `max_surface_bonds_per_cap` > 0, including
`biofilm_bacillus_SiteBonds_Ridges.py`.** Java's per-cell mode
(`max_surface_bonds_per_cap` 0) is unchanged.

Validation F14 found that substrate bonds followed Java's contact rule: a node
could bond only on a step in which its move ended inside the face (before the
solid face clamped it back). A cell lying on the floor with nothing pressing
it got one chance and never bonded again; in Ridges, gravity 0.1 supplied the
press.

Now (`adhesion.rs::run_adhesion_per_node`) a node may bond to every face that
carries a matching surface structure while its CENTRE is within the new
`cell_adhesion` parameter `surface_range` (um) of that face - default: the
node's radius, i.e. touching (10^-9 um tolerance for a node clamped onto the
face) - with probability `rate * dt` per step, the mechanism's existing rate.
The bond is anchored on the face directly below the node instead of 0.01 um
inside the box: with Java's offset the bond of a resting cap was compressed
and pushed the cap 0.01 um up, out of the default range. A cap resting on the
floor now feels no force from its bond (spring_offset 0).

Effect on Ridges: the bottom layer bonds whenever it touches the agar, not
only while gravity presses it; substrate-bond anchors sit 0.01 um lower.
Tests: `crates/simbiotics-core/tests/substrate_bonds.rs`; validation:
`Validation/F_forces/F14_substrate_bonds/`.

---

## 2026-12-03: `eps_adhesion` `max_bonds` uses the mutual-nearest rule (branch `validation-v2`)

**Not opt-in: models using `eps_adhesion` with `max_bonds` > 0 behave
differently from this change on.** (`max_bonds` 0, the default, is unchanged.
The Ridges model does not use `eps_adhesion`.)

Validation F11 found that the bond cap was applied per node: each node kept
its own `max_bonds` nearest partners and added only the force on itself, so a
far partner could pull a hub that did not pull back. A hub with four partners
gained a net force of 1.07 (`max_bonds` 1) and 2.30 (`max_bonds` 2) where
Newton's third law requires 0.

Now a pair acts only if each node is among the *other's* `max_bonds` nearest
partners in range, ranked by (distance, node index) so ties break strictly.
A first pass (`world.rs::eps_bond_cutoffs`) records each node's
`max_bonds`-th nearest partner; the force loop keeps a pair only if it lies
within both nodes' cut-offs. Pairs therefore act on both nodes or on neither
(momentum conserved), and no node is pulled by more than `max_bonds` partners.
Trade-off: a node whose nearest partners have all chosen others gets no pull.
Tests: `crates/simbiotics-core/tests/eps_adhesion.rs`; validation:
`Validation/F_forces/F11_eps_adhesion/`.

---

## 2026-12-03: playground cleanup (branch `validation-v2`)

Only `biofilm_bacillus_SiteBonds_Ridges.py` (and its outputs in
`sitebonds_ridges/`) stays in `playground/`. Everything else, including the
other SiteBonds variants (`SiteBonds.py`, `_BondColor`, `_EPSColor`), the
`scan_sites_slots` and `scan_adhesion` scans, `ForceField.py`,
`two_cell_capture.py`, the `step1-7` and `tutorial/` scripts, `fig8f.py`,
`quorum_model.py`, `nutrient_colony.py`, `biofilm_model.py` and
`wholecell_colony.py`, moved to the git-ignored
`_to_delete/playground_2026-12-03/`. The guides that walked through those
scripts (`docs/GUIDE.md`/`.pdf`, `docs/guide/`, `docs/TUTORIAL_VIVARIUM_EPS.md`)
moved to `_to_delete/docs_2026-12-03/`, and `adhesion_simple.*` and
`Plot_Adhesion.py` from the repository root to `_to_delete/root_2026-12-03/`.
All of them are still in git history (last at commit `9841c0c`). Script paths
mentioned in the entries below may therefore no longer exist.

---

## 2026-11-25: site bonds with force-dependent detachment (`site_adhesion`) and rod drag

This is the current cell-cell bond model. It replaces the earlier versions
of `site_adhesion` (see "How we got here" below); the harmonic field
(`rod_harmonic_adhesion`, entries further down) stays in the engine as an
alternative.

### Why bonds again

The harmonic field searches every pair within range every step; even with
the pair list it cost 8 ms per step at 8,000 rods (range 5 um). Persistent
bonds need only a walk over the bond list each step and a search for new
bonds every `form_interval`.

### The model (`crates/simbiotics-core/src/sitebonds.rs`)

- **Sites.** A rod has `sites` binding sites along its spine: 1 = the
  middle, 2 = the two ends, n >= 2 = evenly spaced with both ends included
  (fractions `j / (n - 1)`). A sphere has one, its centre. EPS and solute
  particles and chains have none.
- **Slots.** Each site holds at most `slots` bonds, and **at most one bond
  to any given partner cell**. Two n-site rods therefore share at most n
  bonds.
- **Attachment.** Every `form_interval` s, every free pair of sites of two
  cells whose surface gap `g = d - r_a - r_b` is under `range` attaches
  with probability `1 - exp(-rate * e * interval)`, `e` = mean `eps_level`
  of the two cells: attachment scales with EPS. It does not matter which
  sites attach; attempts competing for slots are committed in a fixed
  pseudo-random order.
- **Force.** `F = strength * e * max(d - (r_a + r_b), 0)` along the line
  between the sites: rest length = the cells touching, tension only (the
  collision force handles overlap). A rod site's force is split between the
  rod's end nodes by its fraction along the spine (lever rule).
- **Detachment (Bell / slip bond).** A bond detaches with rate
  `k0 * exp(|F| / f0)`. It is simulated with a hazard budget: at attachment
  the bond draws `budget = -ln(u)` (unit exponential); every step it adds
  `rate * dt` to its accumulated hazard and detaches once the hazard
  reaches the budget. This is exact for a rate that changes in time and
  needs no random numbers per step. A relaxed bond
  (F = 0) lives `1/k0` on average; a strained one detaches `exp(F/f0)`
  times faster. Bonds that cannot relax (diagonal site pairs, rods of
  different lengths, awkward angles) therefore turn over, and the bond
  network settles towards relaxed bonds with no geometric rule.
- **Breaking.** A bond whose surface gap exceeds `range` breaks at once.
- **Division.** Each bond of a dividing rod moves to the nearest site of
  the two new cells; ties (the old middle site's two new inner ends) go to
  the one nearer the partner site. If that site is full or already bonded
  to the same partner, the bond is dropped. A sphere's bonds stay with the
  parent; its daughter starts with none. Compaction remaps or drops bonds.
- **Determinism.** One random stream per pair of sites and step for the
  attachment draw and the bond's budget; fixed commit order. Results do
  not depend on the thread count (tested).

JSON: `{"type": "site_adhesion", "range": 2, "strength": 0.5, "rate": 1,
"sites": 3, "slots": 4, "k0": 0.1, "f0": 0.1, "form_interval": 1}`
(the colony settings).
`range` is required (> 0); `sites` >= 1, `slots` >= 1, `k0` >= 0 (default 0:
no force-dependent detachment), `f0` > 0 (default 1).

### Choosing f0

`f0` only matters relative to the bond force per um of stretch, `K * e`.
Two-rod `oblique` test, `K = 1`, `e = 1`, range 2 um, 3 sites:

| f0 | result |
|---|---|
| 0.1 | strained bonds let go before they can turn the rods: one bond, a hinge at 66 deg (396 formed, 395 ended in 300 s) |
| 0.25 | strained bonds pull the rods parallel (60 -> 0 deg) in ~3 s, then are replaced by relaxed ones: 2 bonds, spines exactly 2.000 um, settled by ~22 s |
| 1 or 10 | zips parallel in ~2 s, but diagonal bonds keep some strain (spines 1.9991 um) |

Rule of thumb: `f0` ~ half the force of a diagonal bond between touching
rods, about `K * e * 0.25 um`. In the colony `K * e` ranges from ~0.08
(well fed, e ~ 0.16) to 0.5 (starved), so one `f0` sits at different points
of this range for different cells.

### Direction-dependent rod drag (`rod_drag_anisotropy`)

`{"type": "rod_drag_anisotropy", "perpendicular_factor": 2}` adds
`-(factor - 1) * gamma * v_perp` to each end node of a rod (`gamma` = the
friction constant, `v_perp` = velocity across the rod axis): drag `gamma`
along the rod, `factor * gamma` across it; spheres keep `gamma`. The rod
stability check at load uses the larger drag: at `DT = 0.05`, a 2 um spine
and `r = 0.4` it needs `factor * gamma <~ 14`. The scripts use `DRAG = 5`
with factor 2 (sideways drag 10, as before; along the rod halved).

### Scripts (`playground/biofilm_wrinkles/`)

- **`two_cell_capture.py`:** two rods, no growth, six orientations.
  `--model site` (default) or `field`; `--range`, `--t-end` and `--f0`
  override the range, run length and `f0` (outputs get `_range<r>`,
  `_t<T>`, `_F0<f>` suffixes). Outputs now go to **`two_cell/`**:
  `two_cell/site_bonds/` and `two_cell/field/` (moved from `spring/`).
  Defaults: `K = 1`, `rate = 0.5 /s`, `k0 = 0.01 /s`, `f0 = 0.1`, range
  0.45 um, rods starting 0.4 um apart, 40 s.
- **`biofilm_bacillus_SiteBonds.py`:** the colony model with site bonds
  (`SITES = 3`, `SLOTS = 4`, `SITE_RANGE = 2`, `CELL_SPRING_K = 0.5`,
  `BOND_RATE = 1`, `K0 = 0.1`, `F0 = 0.1`, `T_END = 4 h`); logs and animates
  the bond count; `colony.npz` stores the bond positions; outputs under
  `sitebonds/`. With these values `f0 / (K e)` is ~1.25 um for well-fed
  cells (e ~ 0.16) and 0.2 um for starved ones, i.e. on the lenient side of
  the table above (strained bonds survive long enough to pull cells
  together and align them), and unloaded bonds live ~10 s. An earlier 2 h
  test with `K0 = F0 = 0.01` and range 0.45 had high turnover (15,855
  formed, 15,662 ended, 193 alive with 80 rods); the full run with the
  current values has not been made yet.
- **`biofilm_bacillus_ForceField.py`** (harmonic field) and
  **`scan_adhesion.py`** (scans `CELL_SPRING_K` x `SUB_EXTENSION` on it) are
  unchanged.

### Two-rod test (defaults above)

| case | range 0.45 | range 1.0 |
|---|---|---|
| parallel | 3 facing bonds, 0 deg | 3 facing bonds (16 formed, 13 ended), 0 deg |
| staggered | 2 bonds, 0 deg | 2 bonds, 0 deg |
| end_to_end | 1 bond, tip to tip | same |
| T_middle | 1 bond, tip to middle, 90 deg | same |
| T_end | 1 bond, tip to middle, 90 deg | same |
| oblique | no site pair in range | 1 bond, tip to middle, 60 -> 66 deg |

All captured pairs end touching (gap 0.017 um) with spines at 2.000 um.
Capture from a distance is slowed by detachment: a bond formed 0.4 um apart
is itself loaded (`0.01 * e^4 ~ 0.55 /s` at f0 = 0.1), so `parallel` and
`T_end` hesitated 6-10 s before pulling in.

### Benchmark

Packed monolayer, ~5 um^2 of floor per rod, EPS 0.5, 30 s warm-up, 400 steps
timed, best of three. Site bonds at range 0.45, `k0 = 0.01`, `f0 = 0.05`.

| rods | no adhesion | site bonds | bonds alive |
|---|---|---|---|
| 500 | 0.37 ms/step | 0.51 | 911 |
| 2,000 | 0.59 | 1.02 | 3,716 |
| 8,000 | 1.40 | 2.65 | 15,078 |

For comparison (earlier runs, range 5): the harmonic field 8.0 ms, the
removed `rod_spring_adhesion` bonds 5.1 ms at 8,000 rods.

### Speed-ups (profiled with macOS `sample`)

At 8,000 packed rods the site-bond pass was dominated by rebuilding each
cell's geometry per bond (`site_body`, 2,131 samples in 10 s), two `exp`
per bond per step (1,090), a fresh random stream per bond per step, and
hash maps for slots and partners (~530). Changes:

- each cell's geometry and EPS level are computed once per step (flat
  arrays, no string lookups per bond);
- distances are compared squared: slack and out-of-range bonds and the
  attachment search need no `sqrt`; a stretched bond takes one, reused for
  force, load and contact pressure (was up to 6);
- hazard-budget detachment: one `exp` per stretched bond, none for slack
  ones, no random numbers per step;
- flat per-site arrays instead of hash maps for slots and partners.

After: `site_body` 157 samples, `exp` 289, hashing gone. Site-bond cost per
step (total minus no adhesion), best of three:

| rods | range 0.45 (bonds) | range 2 (bonds) |
|---|---|---|
| 2,000 | 0.39 -> 0.26 ms (3,722) | 0.61 -> 0.44 ms (10,468) |
| 8,000 | 1.13 -> 0.73 ms (15,072) | 2.42 -> 1.43 ms (42,026) |

i.e. 1.4-1.7x faster; bond counts unchanged. What remains outside the bonds
is mostly collisions and thread start-up: every parallel pass of the engine
spawns fresh threads each step (~4,700 samples), which a persistent thread
pool would remove for all forces.

### How we got here (earlier site-bond rules, all removed)

1. **Any pair of sites in range, closest first** (3 sites, 4 slots): fast,
   but with `range` above `sqrt(s^2 + (2R)^2) - 2R` (0.48 um for a 2 um
   spine) diagonal site pairs of touching rods bonded, could never relax,
   and squeezed rods into each other (0.17 um of overlap at range 0.5).
2. **Mutually nearest sites only:** fixed parallel rods, but not universal:
   it ignores orientation, and some angled pairs still bond awkwardly.
3. **One bond per pair of cells**, at the closest free pair of sites, ties
   (within 0.05 um) to the middle: strain-free at any range, but a single
   bond is a hinge: pairs pivot and nothing keeps them aligned.
4. **Current:** several bonds per pair (one per site per partner), any
   sites, force-dependent detachment. Strain is removed by turnover instead
   of by geometric rules.

### Engine changes

| File | Change |
|---|---|
| `src/sitebonds.rs` | `Params { range, strength, rate, sites, slots, k0, f0 }` with `detach_rate` / `detach_probability`; `SiteBond`, `SiteKey`, `SiteBody` (rod or sphere: site positions, 1 site = middle, force split), `spring`, `division_order`. 5 unit tests. |
| `src/forces.rs` | `Force::SiteAdhesion { range, strength, rate, sites, slots, k0, f0, form_interval }` (`"site_adhesion"`) and `Force::RodDragAnisotropy { perpendicular_factor }` (`"rod_drag_anisotropy"`), with parameter checks. |
| `src/world.rs` | `site_bonds`, `site_bond_keys`, counters; the `site_adhesion` pass (force, Bell detachment and breaking every step; attachment every `form_interval`; parallel above 4,096 bonds / 1,024 cells); nearest-site hand-over in `divide_with_ratio`; remap in `compact`; the `rod_drag_anisotropy` pass; `site_bond_points()`. |
| `src/spec.rs` | The rod stability check multiplies the friction by the largest `perpendicular_factor`. |
| `simbiotics-py/src/lib.rs` | `site_bond_count()`, `site_bond_events()` -> (formed, ended), `site_bond_points()`. |
| `tests/site_bonds.rs` | 13 tests: facing sites attach and pull into contact; Bell detachment relaxes strained diagonals (with `k0 = 0` they squeeze the rods); unloaded bonds live `1/k0`; range and breaking; slots; EPS; 1 and 2 sites per rod; rod-sphere; division to the nearest new site (rod grown to 4.8 um) and sphere daughter; compaction; thread independence (2,500 rods, detachment on); drag; refused parameters and the stability check. |

`cargo test -p simbiotics-core`: 144 passed. `docs/SPEC.md` documents the
three forces and per-cell EPS levels; the methods note (`docs/Method/`)
section "Site-to-site bonds and rod drag" describes the current model.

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
