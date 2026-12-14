# Contact search: rod pairs are found over body centres, not end caps

Status 2026-12-14: **fix written, tested, NOT committed.** Patch parked at
`/private/tmp/claude-501/s/313916935361/scratchpad/myfix/contact-search-fix.patch`
(and the five whole files beside it). Apply with `git apply` from the repo root.
Scratchpad survives reboots badly — land or copy it somewhere durable soon.

## The bug

Two capsules touch when the closest points of their **axes** are within
`r_a + r_b`. Those points can lie anywhere along either rod, so a pair may
overlap with all four end caps far apart.

`capsule_collisions` looked for candidate partners in the **node neighbour
list**, whose reach is set for contacts between single spheres.
`world.rs::ensure_grid` widens that reach to `lmax + max_d` — the correct
bound, since each rod's nearest cap is at most `L/2` from the contact, giving
`L_a/2 + 2r + L_b/2` — but **only when the force list holds
`Force::CapsuleCollisions`**. `collisions_complete` runs the same pass
(`world.rs`, the `CapsuleCollisions | CompleteCollisions` dispatch) while its
`Force::range` (`forces.rs`) reports only `2 * max_radius`, and the widening
branch does not match it.

So a `collisions_complete` model searched `2*0.4 + PORT_NEIGHBOUR_SKIN = 1.8 um`
instead of `4.8 + 0.8 = 5.6 um`, and dropped every contact whose caps were
further apart than that:

| geometry (surface gap 0.7 um, r = 0.4) | nearest cap-cap | dropped once the spine passes |
|---|---|---|
| crossed at the midpoints | `sqrt(L^2/2 + 0.49)` | 2.35 um |
| half-staggered parallel | `sqrt(L^2/4 + 0.49)` | 3.32 um |
| sphere on a rod's middle | `sqrt(L^2/4 + 0.49)` | 3.32 um |
| parallel and aligned, or tip-offset | 0.70 | never |

`biofilm_bacillus_SiteBonds_vivarium.py` (the live Ridges model) uses
`collisions_complete`, runs rods from 2.0 um of spine at birth to about 4.4 um
at division, and sets no `PORT_NEIGHBOUR_SKIN`. Crossed and half-staggered
contacts — the geometries a buckling colony is made of — were missing for much
of each cell cycle, and the rods interpenetrated.

**Why nobody caught it.** F06 tests a 2.0 um spine, where the nearest caps are
1.58 um apart: inside the old reach by 0.22 um. The tell is that
`PORT_NEIGHBOUR_SKIN`, documented as a speed knob no result depends on
(`docs/Method/scripts/make_schematics.py`), changed the forces.

## Second bug found in the same pass: periodic faces

`segment_collision` and `point_segment_collision` take raw positions, so a pair
straddling a periodic face was measured a whole box apart and never touched,
even when the node list did offer the pair. Separate from the above and older.

## The fix (in the patch)

- `capsule_collisions` finds candidates in a `CentreGrid` over body centres —
  rods first, then (under `collisions_complete`) every node that is not part of
  a rod. Cell size `lmax + 2*r_max`, which is what the pair geometry asks for.
  The node neighbour list is untouched, so no other force pays for a wider
  search. This mirrors what `rod_harmonic_adhesion` and the site-bond
  attachment pass already did.
- Each partner is mapped into the rod's own periodic frame
  (`bounds.shortest_vector`) before the contact law runs.
- `CentreGrid` takes `&Bounds` and wraps on periodic axes: a periodic axis is
  cut into a whole number of cells, each at least the size asked for, so cell
  `n-1` and cell `0` are neighbours across the face. That also closes the same
  hole in `rod_harmonic_adhesion` and in site-bond attachment, which used
  `CentreGrid` without wrapping. **Signature change** — the two existing
  callers pass `bounds`.

## Verification (2026-12-14, on the pre-split tree)

- `crates/simbiotics-core/tests/capsule_reach.rs`, 5 new tests: long staggered
  and crossed rods repel; a sphere at a long rod's midpoint is pushed off; rods
  touching across a periodic face repel; results do not depend on
  `PORT_NEIGHBOUR_SKIN`. All 5 fail before the fix, pass after.
- `rodfield::tests::centre_grid_wraps_across_periodic_faces`.
- Full Rust suite green (20 test binaries); `pytest -q` 46 passed.
- The reverted state reproduced the original failure values to 17 significant
  digits (`-0.09999999999999998`, `-0.10000000000000075`, `0.04532426408675813`),
  so the fix is the only behavioural change.

## UNVERIFIED

- **The patch has not been built or tested against current HEAD** (`df9648e`).
  It was verified on the identical pre-commit tree; the three source files are
  byte-identical to HEAD outside the patched regions, so it should apply
  cleanly, but rebuild and re-run before trusting it.
- **No before/after Ridges comparison exists.** A 6 h run on the fixed engine
  reached `t=5.97 h, 549 rods, 8.8 um tall, 19.6 um radius, 2377 cell bonds` in
  558 s. There is no matched "before" run, so nothing can be concluded from it.
  The committed 6 Dec output is NOT a valid baseline (engine commits and script
  edits sit between).

## Next action

```sh
git apply /private/tmp/claude-501/s/313916935361/scratchpad/myfix/contact-search-fix.patch
cargo test -p simbiotics-core --release
maturin develop --release && pytest -q      # from the repo ROOT
```

Then, for the before/after: add a temporary constant that restricts candidates
to the old cap-to-cap rule inside the new code path, so one binary gives both
arms with everything else held fixed. Ridges uses solid boundaries, so candidate
selection is the only behavioural difference there. Do NOT try to get the
"before" arm by reverting files — the fix now sits inside committed code.
