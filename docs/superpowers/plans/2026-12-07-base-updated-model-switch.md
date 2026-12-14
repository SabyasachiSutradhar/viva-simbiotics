# Plan: two model modes, "base" and "updated"

Date: 2026-12-07. Branch: `validation-v2`.

**Status: implemented.** This plan is kept as a record of how the two modes were
designed. What was actually built is described in `docs/Overview/`, and the keys are
listed in `docs/SPEC.md` under "Model mode". Read those, not this plan, to use the
modes.

## 1. What we are building

Every model file gets one setting, `"mode"`, with two possible values.

- **base**: the original Java Simbiotics, unchanged, including all its quirks.
  Use it to reproduce the paper and to compare with Java.
- **updated**: your model. Cells move by overdamped (Langevin) dynamics,
  drag and random motion depend on cell size and temperature, gravity is
  real buoyant weight, and all the extensions (sites and slots, EPS, bond
  attachment and detachment, and so on) are available.

If a model file does not say which mode, it runs in **base**.

## 2. What each mode contains

| | base | updated |
|---|---|---|
| How cells move | Newton's law with mass (as Java) | Overdamped: velocity = force / drag, no mass |
| Drag | `friction` (same for every cell) or `stokes_law` | Set by cell size: spheres 6πηr; rods with separate drag along and across the axis (slender-rod formula) |
| Random (Brownian) motion | `brownian` kicks of fixed size, same for every cell | Thermal: size follows from temperature and the cell's drag, so small cells diffuse faster (D = kT/drag) |
| Gravity | mass × constant (as Java) | Real buoyant weight: density difference × volume × g |
| Rod division | Both daughters reset to birth size (as Java) | Each daughter gets half the mother's mass |
| Sphere birth mass | πr³ (Java's 4/3 = 1 integer division) | (4/3)πr³ |
| Rod volume | πr²(L + r) (Java's 4/3 = 1) | True capsule πr²(L + 4r/3), everywhere: mass, length from mass, division, drag, buoyant weight |
| Cell–cell bonds (`cell_adhesion`), collisions, EPS particles, chemistry, motility, boundaries | Yes, as Java | Yes, same rules, but moved by the overdamped dynamics |
| Port extensions, forces: site_adhesion (sites and slots, EPS-dependent attachment, Bell detachment, `form_interval`), **rod_harmonic_adhesion (your force field between rods)**, eps_adhesion, chemical_adhesion (EPS as a field), species_pairs, wall_repulsion, per-cap surface bonds, EPS particles bonding to cells (`EPS_BONDS_TO_CELLS`) | Not allowed (the model refuses to load and names the extension) | Allowed |
| Port extensions, cell controls: per-cell EPS level (`set_cell_eps_levels`), per-cell EPS secretion rate that lifts the secretion cap (`set_cell_eps_rates`), changing `species_pairs` strength during a run (`set_force_constant`), random_death, specific growth | Not allowed | Allowed |
| `brownian`, `friction`, `stokes_law`, `random_walk`, `rod_drag_anisotropy` | Allowed | Not allowed (replaced by the drag and thermal motion above; using them would count drag or noise twice) |
| Per-cell growth and death rates and external division set from Vivarium (`MonodKinetics`, `NutrientDiffusion`, `WholeCellBridge`) | Allowed (needed to couple to other processes) | Allowed |
| `PlateNutrientEPS` (your agar nutrient and EPS-level process) | Not usable (it sets EPS levels) | Allowed |

Bug fixes that make the port match Java (the boundary crossing counter and
counting bonds as they form) apply in both modes.

The new settings for updated mode sit in one block of the model file,
`"dynamics"`:
- viscosity (pN·s/µm²; water is 0.001; your current drag corresponds to about 0.75);
- temperature (K, default 298.15);
- rod drag model (slender rod, or isotropic);
- density difference for gravity (kg/m³).

## 3. Steps to build it

Each step is finished only when its checks pass. Rust unit tests are
written first, then the code.

**Step 1. The mode switch.**
- The model file reads `"mode"`. A missing value means base.
- Base sets Java's rod division and sphere mass.
- Each mode refuses the forces and behaviours it does not allow, with a clear message.
- Checks:
  - a base model that uses `site_adhesion` fails to load and the message says why;
  - an updated model that uses `brownian` fails and points to `"dynamics"`;
  - every existing Rust test still passes.

**Step 2. Size-dependent drag.**
- One small function gives each cell its drag from its current size:
  - spheres: 6πηr;
  - rods: separate values along and across the axis, half on each end cap.
- Drag is recomputed every step, because cells grow.
- Very short rods fall back to a sphere of the same volume.
- Checks:
  - known values (a 0.5 µm sphere in water: 9.42 × 10⁻³);
  - your rod (0.4 µm radius, 2.8 µm long, in water): 6.69 × 10⁻³ along and 8.13 × 10⁻³ across, per cap.

**Step 3. The dynamics block and buoyant gravity.**
- Updated mode requires the `"dynamics"` block; base mode refuses it.
- Gravity becomes density difference × cell volume × g.
- Check: the force on one sphere equals the hand-calculated value.

**Step 4. Overdamped motion.**
- In updated mode each step moves a cell by force × time step / drag.
  Rods move more easily along their axis than across it.
- Base mode keeps Java's update untouched.
- Checks:
  - a cell under a constant force moves at exactly force / drag;
  - a stretched spring relaxes smoothly, never overshooting (the "bounce" we found in the current model disappears);
  - base mode gives bit-for-bit the same positions as before the change.

**Step 5. Thermal motion.**
- In updated mode each cell gets a random step whose size is set by temperature and its own drag.
- The random numbers do not depend on how many threads run.
- In 2D models there is no random motion off the plane.
- Checks:
  - measured diffusion of spheres of radius 0.5, 1 and 2 µm matches kT/(6πηr), so doubling the radius halves diffusion;
  - rods diffuse faster along their axis than across, by the predicted amount.

**Step 6. Time-step safety check for updated mode.**
- When the model loads, it compares the time step with the stiffest spring (spine, contact or bond).
- If the step is too large, it refuses and states the largest safe time step.
- Examples:
  - rods in water with your spine stiffness: about 3 × 10⁻⁵ s, refused at 0.05 s;
  - with viscosity 0.75: accepted at 0.02 s.

**Step 7. Python, Vivarium and documentation.**
- The Python `World` and the `SimbioticsProcess` report which mode is running.
- `docs/SPEC.md` gets a section on the two modes and the dynamics block.
- The Methods note gets a short section, and its PDF is rebuilt.

**Step 8. Rerun the whole validation suite in the right mode** (section 4).

**Step 9. Paper case study for base mode** (section 5).

**Step 10. Your playground scripts.**
- The SiteBonds script switches to updated mode, using viscosity about 0.75 and a time step of 0.02 s.
- The EndBonds script switches to base mode.
- I run only a short smoke test (a few minutes of simulated time); you run the full simulations.

## 4. Rerunning the validation suite

Every existing case is rerun after the change. Java-core cases run in
**both** modes. In base the expected results stay as they are. In updated
the predictions are rewritten for overdamped motion: for example, a single
step from rest moves a node by force × time / drag instead of
force × time² / mass. Extension cases run in updated only.

| Case | What it tests | base | updated |
|---|---|---|---|
| A01 | Diffusion | yes, D independent of size (Java) | yes, rewritten: D = kT/(6πηr), falls with size |
| A02 | Boundaries | yes | yes |
| A03 | Cell–cell adhesion | yes | yes |
| A04 | Growth and Monod | yes, absolute rates | yes, specific rates |
| A05 | Motility and chemotaxis | yes | yes, swim speed = force / drag |
| A06 | EPS particles and EPS field | yes | yes |
| B01 | Rod growth and division | yes, Java division rule | yes, half-mass division and site-bond hand-over |
| B02 | Death | pressure death only | pressure death and random death |
| F01 | Friction | yes | replaced by the new drag tests (U01) |
| F02 | Stokes drag | yes | replaced by U01 |
| F03 | Gravity | yes | yes, rewritten for buoyant gravity |
| F04 | Random walk | yes | not available in updated |
| F05–F07 | Collisions (sphere, complete, capsule) | yes | yes, rewritten for overdamped motion |
| F08–F14 | wall_repulsion, species_pairs, chemical_adhesion, eps_adhesion, rod_harmonic_adhesion (force field), site_adhesion, substrate bonds | no (refused) | yes, rewritten for overdamped motion |
| F15 | rod_drag_anisotropy | yes | replaced by U02 |
| F16 | Spine bonds | yes | yes, rewritten: smooth relaxation instead of oscillation |
| F17 | All forces together | Java forces | all updated forces |

New cases for updated mode only:
- **U01 Stokes–Einstein:** diffusion against radius (0.25 to 3 µm) gives a slope of −1 on a log–log plot. Diffusion against temperature (278, 298, 318 K) is a straight line.
- **U02 Rod diffusion:** diffusion along and across rods of three lengths, against the slender-rod formulas. Rotation of the rod axis is measured, and the gap to a true rod is reported (a known limit of a two-node rod).
- **U03 Sedimentation:** cells over a floor settle into the height profile exp(−height / ℓ), with ℓ = kT / buoyant weight. This checks thermal motion and gravity together.
- **U04 No bounce:** a spine, a contact and a site bond relax smoothly. Base mode with your current parameters is shown alongside, where they ring (damping ratio about 0.16).

Each case keeps the current layout:
- `code/` (composite, run script and analysis script, with goal and method in the header);
- `data/`;
- `figures/` (editable SVG);
- `WRITEUP.md` (goal, method, result, conclusion).

`Validation/README.md` gets one summary table with a base column and an
updated column. `run_all.py` gets a `--mode` option.

## 5. Case study from the paper, to validate base mode

**Coaggregation of S. gordonii and A. oris** (paper Figs 5 and 6, Table 3).
I chose it over the biofilm Fig 8f, which we already reproduced, because:
- the paper states clear, checkable outcomes;
- Fig 8f still has an open discrepancy (the two weak strains form monolayers in our runs).

- **Set-up (Table 3):**
  - spheres of radius 0.5 µm, Brownian constant 2.2, friction 2.0, gravity 0.0002;
  - nonspecific interaction strength K_E 25–50 with range 3.0;
  - specific adhesin–receptor interaction K_S 6–7 between the two species;
  - a cube of 368 µm with 20,000–160,000 cells, 5 h of simulated time.
- **Measure:** an optical-density proxy over time (the fraction of cells still single and in suspension), aggregate sizes, and snapshots. The paper does not say how it turned simulations into OD, so I will state our proxy in the write-up.
- **What the paper reports, used as pass criteria:**
  1. Single-species (nonspecific only) aggregation does not happen at K_E ≤ 30.
  2. It is irregular at about K_E = 35.
  3. Its rate increases with K_E and saturates above 50.
  4. Adding nonspecific forces to the specific interaction speeds up coaggregation (Fig 5b against 5c).
  5. The aggregation rate increases with cell density (0.5×, 2×, 4×; Fig 5d and e).
- **Note:** this case uses `collisions_nonspecific`, a Java force we had dropped from the validation scope. It is needed here, and it is checked through this case study.
- **Cost:** Java took 4–38 h per run on 5 cores. Our port should take well under that, but the full sweep is long, so I will prepare the scripts and a small quick version, and you run the full sweep.
- **Output:** `Validation/C_paper/C01_coaggregation/`, with the same layout as the other cases.

## 6. Decisions for you to confirm

1. A model without `"mode"` runs in base. Your existing playground scripts will then fail to load until they say `"mode": "updated"`; step 10 does that.
2. Updated mode keeps Java's collision laws for now: linear contact force, and the minimum contact force. We can revisit them later.
3. In updated mode `brownian` and `friction` are refused rather than silently ignored.
4. The time-step check refuses unsafe models in both modes. You can still override it with `PORT_SKIP_STABILITY_CHECKS = 1`.

## 7. Not included unless you ask

- Bell-type (force-dependent) detachment for surface bonds.
- An iDynoMiCS-style "grow, then relax" mode for very large colonies.
- Hydrodynamic interactions between cells.

## 8. Order and size

Steps 1–6 are the engine work (Rust), done in that order because each builds
on the previous one. Step 7 is short. Steps 8 and 9 are the largest: about 25
cases to rerun or rewrite, 4 new ones and the paper case study. Step 10 is
short. I will report after each step, and nothing is committed until you say so.
