# Design: the EPS capsule — a soft shell that sets both standoff and bond rest length

Status 2026-12-14: **phases 1-4 BUILT and tested** (see `crates/simbiotics-core/src/capsule.rs`,
`tests/eps_capsule.rs`). Phase 5 (recalibrating the Ridges model, and an F18
Validation entry) remains. Decision 6 was resolved in favour of a DIVERSION
of uptake rather than a separate yield coefficient - see below.
Prerequisite: `2026-12-14-contact-search-fix.md` must land first — the capsule
inflates the effective radius, and the reach calculation it feeds is the one
that bug lives in.

## Intent

Cells secrete EPS when starved or stressed. The secreted matrix sits *around*
each cell and *between* cells: it holds neighbours apart while still binding
them. The current model cannot express that. `site_adhesion` bonds have their
rest length hard-coded to `r_a + r_b` (the cells touching) and are tension-only
(`sitebonds.rs::Params::tension`), so every bond pulls cells into contact and
nothing ever makes room for matrix. `rod_harmonic_adhesion` has an axis-to-axis
`rest_length`, but it is a fixed constant and also tension-only.

## The model

Each cell carries an EPS **amount** `E` and derives a shell thickness `r_eps`.
The effective radius `R_eff = r + r_eps` drives **both** interactions:

- **Repulsion** on overlap of the capsules (`R_eff_a + R_eff_b`), with a *soft*
  spring `k_eps`, over the existing stiff `k = 100` contact once the cell
  bodies themselves touch.
- **Bond rest length** = `R_eff_a + R_eff_b` instead of `r_a + r_b`.

At `d = R_eff_a + R_eff_b` both are zero, so the pair sits at a well-defined
standoff with a continuous, piecewise-linear, two-sided spring: slope `k_eps`
below, bond stiffness above. Bounded curvature throughout, so `check_stability`
keeps working and DT stays at 0.025.

### Shell thickness

```
A_i     = 2*pi*r*L_spine + 4*pi*r^2          the cell's own surface
sigma_i = E_i / A_i                           EPS per unit surface
r_eps_i = r_eps_max * sigma_i^h / (K_eps^h + sigma_i^h)
dE_i/dt = s_i                                 s_i = synthesis rate, from the WCM
```

## Decisions, and why

1. **Soft shell over a hard core** (two stiffnesses), not one inflated hard
   body. EPS is a hydrated gel, orders of magnitude softer than the envelope;
   one radius and one `k` would make a 0.3 um shell rigid armour. *(User chose
   this.)*
2. **Saturating `r_eps`.** Also bounds the neighbour-list reach, so the grid
   cell stays a known constant instead of growing with whatever the WCM emits.
   *(User asked for Monod.)*
3. **Monod on surface DENSITY `E/A`, not on amount.** Amount is extensive: a rod
   that doubles in length doubles its EPS, but its capsule should not double in
   thickness. Density also makes division consistent — mother splits `E` and `A`
   together, so both daughters inherit the same `sigma` and the same shell. On
   amount alone each daughter's capsule would halve at every division. Residual
   real effect: two daughters carry four caps where the mother had two, so total
   area rises by `2*pi*r^2` — at L=4.8, r=0.4 that is 14.08 -> 15.08, a 6.7%
   dilution of the shell at division, which is new surface needing cover.
4. **Growth dilution is the loss term; no `k_shed` yet.** Tracking `E` and
   deriving `sigma = E/A` means a growing cell dilutes its own capsule at rate
   `mu` for free. The feedback then runs the right way: a starved cell has low
   `mu`, dilutes slowly, builds a thick capsule. Add `k_shed` only if capsules
   must shrink in stationary phase, where `mu` ~ 0 and dilution stalls.
5. **`h` is a parameter, default 1** (pure Monod), matching the existing
   `eps_hill` in `PlateNutrientEPS`.
6. **EPS costs the nutrient budget.** `PlateNutrientEPS` currently draws
   `left -= sum(growth_rate)*dt`; synthesis should draw too, via a yield
   coefficient. Otherwise matrix is free and a starving colony makes it without
   limit. *(Claude's call, stated, not yet confirmed.)*
7. **Parameterise by `r_eps_max` and the half-max `sigma`**, not a raw `K_eps`:
   `sigma`'s units are whatever the WCM emits. *(Claude's call.)*

### Rejected: the Lennard-Jones proposal

An earlier version of this idea put a 12-6 LJ on the rod-rod minimum distance.
Dropped, for the record so it is not re-proposed:

- **Stiffness.** LJ curvature is `(4e/r^2)[156(s/r)^12 - 42(s/r)^6]`. With
  s = 1 um, e = 1 pN*um the spring constant is 57 at the well bottom but 2,340
  at 0.9s, 13,200 at 0.8s, 185,000 at 0.7s. The engine's budget at DT = 0.025
  and gamma ~ 5 is k < 200. A growing colony lives at 0.7-0.9s, so DT would need
  to fall 60-900x. `check_stability` could not even gate it: LJ has no finite
  k_max to report.
- **Single-point application un-aligns rods.** Already measured in this repo:
  a single-point attraction between rods turns them AWAY from parallel
  (`docs/WRITEUP_rod_adhesion.md`, the note on the unit test that caught it).
  The 3-sample scheme in `rodfield::samples` exists to fix exactly that.
- **Pairwise LJ double-counts a many-body matrix** — one blob shared by six
  cells counted fifteen times.
- The real deficiency was the **rest length**, not the functional form.

## Constraints the implementation must respect

- **Do not touch `body.radius()`.** It feeds drag (`sphere_drag`,
  `rod_cap_drag`), node mass and volume, gravity via `delta_rho * volume`, and
  the division threshold. EPS is roughly water density and must not add weight
  or drag like cytoplasm. Add a separate per-agent `eps_radius` property
  alongside `eps_level`, read only by the two forces that want it.
- **`SiteBody::radius()` is the single hook for the bond side.** `SiteBody`
  carries one `r`, read only through `radius()` (`sitebonds.rs`), and that one
  value already sets the rest length, the break range and the attachment-search
  radius. Build `SiteBody` with `r + r_eps` and the whole bond side follows
  consistently — a three-line change.
- **Neighbour reach must carry `2 * max(r_eps)`** or capsule-only contacts are
  lost the same way the bug above lost them.
- **Division:** the amount splits with mass; `r_eps` is recomputed from
  `E/A`. Do not split the radius.
- **Recalibration:** inflating the effective radius lowers packing density, so
  the Ridges model's `N_PLATE` and gravity term will need re-tuning.

## Plumbing still missing

`PlateNutrientEPS` and `WholeCellBridge` both emit a 0-1 `eps_level`, not an
amount or a synthesis rate. Both need an EPS synthesis output; the engine needs
an accumulator and a `set_cell_eps_amounts` binding (mirroring
`set_cell_eps_levels`, `world.rs`).

## Shape of the work (5 phases, not yet planned in detail)

1. The contact-search fix lands (separate doc).
2. Engine: per-cell EPS amount, accumulation, `r_eps` from saturating density,
   division rule, Python binding.
3. Engine: the soft shell repulsion and the `R_eff` bond rest length.
4. Process plumbing: synthesis rate out of `PlateNutrientEPS` / `WholeCellBridge`,
   nutrient cost.
5. Recalibrate the Ridges model; new Validation entry (F18) in base+updated form.

## Open question: RESOLVED 2026-12-14

Decision 6 was settled as a **diversion**, not a separate yield coefficient.
EPS and biomass come from one conserved carbon budget: a cell spends
`eps_level` of its uptake on matrix and the rest on growth, and the plate is
drawn down by the uptake either way, so matrix is never made from carbon the
plate did not lose.

The absolute synthesis rate then peaks at intermediate stress and falls to zero
at both ends: a well-fed cell diverts little, and a wholly starved cell has
nothing to divert. The capsule still thickens in starvation, through the growth
dilution stalling of decision 4. A separate yield would instead have commanded
the highest synthesis exactly where there was least carbon.

`eps_level` therefore carries two readings at once, both dimensionless and both
rising with starvation: the bond-strength amplitude `site_adhesion` already
scaled by, and the fraction of uptake diverted to matrix. `PlateNutrientEPS`
gained one parameter, `eps_yield` (EPS made per unit of diverted carbon,
default 1.0), which rescales matrix yield without touching the diversion.
