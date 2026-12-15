# Model spec reference

A model is one JSON object (or the same thing as YAML inside a composite).
`simbiotics_core::spec::world_from_json` (Rust) and
`viva_simbiotics.schema.load_world` (Python) both read it. The same function
also accepts a **Simbiotics GUI model** (`examples/models/*.json` from
Simbiotics 1.1). Those are converted first (`simbiotics_json.rs`), so every
example model shipped with Simbiotics runs unchanged.

Parameter names follow the Java field names (`chemical_id`,
`growth_rate`, `behaviour_type`, ...). Where it helps, a shorter alias is
accepted too (`chemical`, `rate`, `type`). Numbers may also be given as
strings (`"100"`), the way the Simbiotics GUI saves them. Sections are
applied in the order listed below, which is the order of Java's
`build()`/`SelfComposingModel`.

Units are those of Simbiotics: micrometres, seconds, molecules, and
molecules per cubic micrometre for concentrations.

**Unknown keys are refused.** Every top-level section, every force object,
every species object and every constant name is checked against the names
that part of the loader actually reads, aliases included. A misspelled key
(`brownain_constant`, `diamter`, `TIEM_STEP`) is an error naming the nearest
known name, not a silent fall-back to the default. The lists are in
`crates/simbiotics-core/src/keys.rs`, and `tests/keys.rs` pins them to the
parsers. Behaviour, device, exporter, schedule and trigger objects are not
checked yet; their parameter keys are still accepted without comment.

---

## Model mode: base or updated

Every model chooses one of two modes with the top-level key `"mode"`.
A model without it runs in **base**.

| | `"base"` | `"updated"` |
|---|---|---|
| Purpose | Java Simbiotics as it is, quirks included | Physically consistent dynamics plus the port extensions |
| Motion | Newtonian: `x' = x + dt v + dt^2 F/m` (Java) | Overdamped Langevin: `x' = x + dt M F + noise`, no mass |
| Drag | `friction` or `stokes_law` forces | From each node's size: sphere `6 pi eta r`; rod end node slender-body drag along and across the axis (Tirado and Garcia de la Torre), recomputed every step |
| Random motion | `brownian` (fixed amplitude, same for all) | Thermal: Gaussian, variance `2 kT dt / gamma` per direction, so `D = kT / gamma` |
| Gravity | `gravity` force (mass x constant) | Buoyant weight `delta_rho V g 1e-6` pN along -y |
| Rod division | Java: daughters reset to the birth size | Each daughter gets half the mother's mass |
| Sphere birth mass | `pi r^3` (Java's integer 4/3) | `(4/3) pi r^3` |
| Rod volume (and mass, and length from mass) | `pi r^2 (L + r)` (Java's integer 4/3) | True capsule `pi r^2 (L + 4 r / 3)`, used for growth, division, drag and buoyant weight |
| Port extensions (marked "port extension" in this file) | Refused at load, with the name of the extension | Allowed |
| `brownian`, `friction`, `stokes_law`, `random_walk`, `gravity`, `rod_drag_anisotropy` | Allowed (except `rod_drag_anisotropy`, an extension) | Refused (the `dynamics` block replaces them) |

Base sets `PORT_ROD_DIVISION_JAVA = 1` and `PORT_SPHERE_MASS_PREFACTOR = 1`;
a model that sets either constant itself keeps its value and gets a warning
(`World.warnings()`). In base the Python setters `set_cell_eps_levels`,
`set_cell_eps_rates` and `set_cell_specific_growth_rates` (and the matching
`SimbioticsProcess` inputs) raise an error.

Updated mode needs a `dynamics` block:

```json
"mode": "updated",
"dynamics": {"viscosity": 0.75, "temperature": 298.15,
             "rod_drag": "slender_body", "delta_rho": 100, "g": 9.81}
```

* `viscosity` (required): pN s/um^2. Water is 0.001; a cell in matrix near agar is far more viscous.
* `temperature` (K, default `World.temperature` = 298.15); 0 switches the noise off.
* `rod_drag`: `slender_body` (default) or `isotropic` (one drag, the
  orientation average of the mobility: `3 / (1/g_par + 2/g_perp)`).
* `delta_rho` (kg/m^3, default 0 = no gravity), `g` (m/s^2, default 9.81).

The load refuses an updated model whose `TIME_STEP` is not below
`gamma_min / k_max` (smallest node drag over the stiffest spring: spine,
contact, bond) and states the largest safe step. Example: rods r = 0.4 um,
spine 2 um, spine k = 200 in water need `TIME_STEP < 3.3e-5 s`; at viscosity
0.75 they need `< 0.025 s`. `PORT_SKIP_STABILITY_CHECKS = 1` overrides.
Thermal noise is drawn from one random stream per (step, node), so results
do not depend on the number of threads. In 2D models there is no noise off
the plane.

## World

| key | meaning |
|---|---|
| `domain` | `{"size": [x, y, z]}` (or a number for a cube) - box side lengths, centred on the origin (`defineWorldSize`) |
| `seed` | random seed (all randomness is reproducible, whatever the thread count) |
| `threads` | worker threads |
| `output_dir` | where exporters write CSV files |
| `constants` | `{"NAME": value}` - `Constants.defineConstant`; see `constants.rs` for every default |
| `physics` | `{"dimensions": 2, "axis": "y", "plane": 0}` - `StandardPhysics2D`: every node is held on the plane. As in `Simulator.constrainTo2D()`, the world is made 1 um thick on that axis and **the boundary on it is removed** (set to `inactive`), overriding whatever the model declared for that axis: the slab is exactly one cell thick, so a solid wall there would touch the cell and kick it off the plane. The plane is then maintained by the fact that no force acquires a component along a flat axis. |
| `boundaries` | per axis, a kind for both faces or `{"min": kind, "max": kind}`. Kinds: `solid`, `cyclical`, `inactive`, `friction`, `no_return` (cells touching the face are removed), `cyclical_counting`, `bactostat` (counts cells leaving) |
| `surface_properties` | `[{"id", "surface_structures": "s1 AND s2"}]` - named `AdhesiveProperty`s |
| `surfaces` | `{"y": {"min": "s1 AND s2"}}` - binding structures on a face (for `cell_adhesion`) |

Port-only constants (they never change the science):
* `PORT_NEIGHBOUR_SKIN` is the Verlet neighbour-list skin, in µm.
* `PORT_SPHERE_MASS_PREFACTOR` is the end-cap factor in both body volumes:
  a sphere's birth mass `prefactor * pi * r^3`, and a rod's volume
  `pi r^2 (L + prefactor * r)` (and the length a rod's mass gives,
  `L = m / (rho pi r^2) - prefactor * r`). **It defaults to 4/3**, the volume-consistent value,
  so `mass == volume == (4/3) pi r^3` and density is 1. Set it to `1.0` to
  reproduce Java, where `(4/3)` is integer division and equals 1, giving
  `mass = pi r^3` and an implied density of 3/4, and rods of volume
  `pi r^2 (L + r)`. Mode base sets 1; mode updated refuses any value but 4/3. Validation 04 documents what
  the Java value does to growth and division.
* `PORT_RANDOM_ORIENTATION` set to 1 randomises the orientation of new rods. Java's spawner has this commented out.

Port constant that changes the science:
* `PORT_ROD_DIVISION_JAVA` set to 1 restores Java's rod division, which resets both daughters to the birth length and mass and so loses at least `rho pi r^3` per division. By default each daughter gets half the mother's mass and the length that mass gives (Validation B01).

## Forces

`"forces": [{"type": ..., params}]`. The type may also be given as Java's `id`.

| type | Java | params |
|---|---|---|
| `collisions` (`collisions_range`) | `Collisions` + `StandardCollisions` | uses `COLLISION_SPRING_CONSTANT` |
| `interactions` / `interactions_force` | `Interactions` (bond springs) | - |
| `brownian` | `Brownian` | `brownian_constant` / `constant` |
| `rotational_drag` | `RotationalDrag` (= Brownian noise) | `brownian_constant` |
| `friction` (`friction_hertzian`) | `Friction` | `friction_constant` |
| `gravity` | `Gravity` (along -y) | `gravity_constant` |
| `stokes_law` | `StokesLaw` | `viscosity` |
| `random_walk` | `RandomWalkForce` | `constant`, `rate` |
| `collisions_nonspecific` | `CollisionsNonSpecific` | `p_adhesion`, `range_factor`, `spring_constant` |
| `collisions_hertzian` | `CollisionsHertzian` | `p_interaction`, `range_factor`, `spring_constant` |
| `dlvo` | `DLVO` | `Ces`, `CvdW`, `k` |
| `collisions_extended` (`collisions_capsular`) | `CollisionsCapsular` (rod-rod segments) | `max_range` |
| `collisions_complete` (`geometric_collisions`) | `CollisionsCompleteFixed` (spheres, chains, rods mixed) | `k`, `range` |
| `physical_bonds` | `PhysicalBondsRigid` (bonds + chain angular stiffness) | - |
| `collisions_adhesive` | `AdhesiveCollisions` solver | uses `ADHESION_SPRING_CONSTANT` and species `adherence` |
| `collisions_solid` | `SolidAdhesiveCollisions` / `SolidCollisions` (momentum exchange) | uses `COLLISION_ELASTICITY` |
| `collisions_sticky` | `StickyCollisions` | - |
| `wall_repulsion` | port extension (not in Java) | `strength`, `range` (um): soft push `strength * (1 - gap/range)` away from every non-periodic face |
| `species_pairs` | port extension (not in Java) | `range` (um of surface gap), `pairs: [{"a", "b", "strength"}]`: `strength > 0` attracts, `< 0` repels, fading to 0 at `range`; symmetric. Acts between nodes, so a `bacillus` rod feels it at its two end caps |
| `site_adhesion` | port extension (not in Java) | `range` (um of surface gap, required), `strength`/`k`, `rate` (1/s), `sites` (per rod spine: 1 middle, 2 ends, more evenly spaced; default 3), `slots` (bonds per site, default 4), `k0` (1/s, default 0), `f0` (default 1), `form_interval` (s, default 0 = every step). Persistent spring bonds between binding sites of cells (a sphere has one site, its centre); a site holds at most `slots` bonds and at most one bond to a given partner. Free pairs of sites within `range` attach at rate `rate * e` (`e` = mean `eps_level` of the two cells); a bond pulls with `strength * e * max(d - (r_a + r_b), 0)` (rest length = touching, tension only), detaches at the Bell rate `k0 * exp(abs(F) / f0)` and breaks beyond `range`. At division a rod's bonds move to the nearest site of the two new cells; a sphere's daughter starts with none. Python: `site_bond_count()`, `site_bond_events()` (formed, ended), `site_bond_points()` |
| `rod_harmonic_adhesion` | port extension (not in Java) | `range` (um of surface gap), `strength`/`k`, `rest_length` (um, axis to axis, required), `skin` (um, default 1). No bonds: every step each pair of rods attracts through three point pairs along their overlap, `(strength * e / 3) * max(d - rest_length, 0)` while the gap is under `range`; pairs come from a cached list within `range + skin`. Python: `rod_field_builds()`, `rod_field_pair_count()` |
| `rod_drag_anisotropy` | port extension (not in Java) | `perpendicular_factor` (>= 1, default 2): extra drag `-(factor - 1) * gamma * v_perp` on rod end nodes (`gamma` = summed `friction` constants), so rods are slowed by `gamma` along their axis and `factor * gamma` across it; spheres unaffected. `scale_brownian` (default true) multiplies the `brownian` force on those nodes across the axis by `sqrt(factor)`, so noise and drag obey fluctuation-dissipation (sideways diffusion `D/factor`, not `D/factor^2`); `false` keeps the noise isotropic. The rod stability check at load uses the larger drag |

| `eps_capsule` | port extension (not in Java) | `r_max`/`r_eps_max` (um, the thickness a saturated shell reaches; default 0), `half`/`half_density` (the EPS surface density at half that thickness, default 1), `hill` (default 1 = pure Monod), `stiffness`/`k` (pN/um, default 1; refused above the body contact stiffness 100, because EPS is a hydrated gel and a shell that rigid is armour). A soft shell of secreted matrix around each cell. Thickness `r_eps = r_max * s^hill / (half^hill + s^hill)` where `s` is the cell's `eps_amount` per unit of its own surface `2*pi*r*L + 4*pi*r^2`. The effective radius `R_eff = r + r_eps` drives BOTH a soft repulsion on capsule overlap AND (through `SiteBody::radius`) the `site_adhesion` rest length, break range and attachment radius, so a bonded pair rests a matrix thickness apart instead of in contact; at `d = R_eff_a + R_eff_b` both are zero, giving a continuous two-sided spring. Deriving the shell from a DENSITY rather than an amount makes division consistent: the amount splits with the mass, so both daughters keep the mother's shell apart from the two fresh end caps (about 7% at `L = 4.8`, `r = 0.4`). Growth dilution is the only loss term, so a starved cell (low `mu`) builds a thick capsule. Does NOT change `body.radius()`, which feeds drag, mass, gravity and the division threshold: EPS is roughly water density and must not weigh or drag like cytoplasm. Python: `set_cell_eps_amounts(ids, amounts)`, `cell_eps_amounts()`, `cell_eps_radii()` |

**Per-cell EPS level** (port extension): `World.set_cell_eps_levels(ids, levels)` stores a level in 0..1 on each cell (property `eps_level`, inherited at division); `site_adhesion` and `rod_harmonic_adhesion` scale with the mean level of the two cells. All three rod/cell forces above need `interactions` in the force list when rods are present: it applies each rod's spine spring, without which the two end nodes move independently.

## Chemistry

| key | meaning |
|---|---|
| `chemicals` | `[{"name"/"chemical_id", "diffusion"/"diffusion_constant", "degradation"/"degradation_constant", "diffusable"}]` |
| `diffusion` | `{"type": "standard" \| "static", "depth": d}` - grid of `2^d` voxels per axis (`StandardDiffusion`'s octree leaves) |
| stability | explicit diffusion needs `D * TIME_STEP / h^2 <= 1/6` (h = smallest voxel side); a model past it is refused at load |
| `initial_chemicals` | `[{"chemical", "quantity" or "concentration", "position"?}]` (no position = everywhere) |
| `chemical_interfaces` | `[{"type": "source" \| "sink" \| "pool", "chemical", "rate" or "concentration", "position"}]` |

## Interactions (adhesion)

```json
"interaction_mechanisms": [{"mechanism_id": "m1", "spring_constant": 40, "extension_percentage": 0.5,
                            "spring_offset": 0.1, "rate": 30}],
"interactions": [{"interaction_id": "i1", "partner_a": "adhesin_a", "partner_b": "adhesin_b", "mechanism_id": "m1"}]
```

`cell_adhesion` also takes `max_surface_bonds_per_cap` (alias `max_surface_bonds_per_node`; port extension, default 0 = Java behaviour): at most this many cell-surface bonds per end node of a rod, counted separately from cell-cell bonds. In this mode a node may bond to a surface while its centre is within `surface_range` um of the face (default: the node's radius, i.e. touching), with probability `rate * dt` per step, and the bond is anchored on the face below the node. (Java's per-cell mode bonds only on steps in which the node was pushed into the face, anchored 0.01 um inside the box.)

## Triggers: conditions and actions

Named conditions and actions are referred to by id from trigger behaviours,
either as a JSON list (`["c1", "age > 5"]`) or Java's `" AND "`-joined string. An inline relation
(`"age > 50"`, `"GENE_A == true"`, `"intra_X >= 5"`) can stand in for a
named condition. In an inline relation, an operand can be any of these:
* a static property: `age`, `time`, `interactions`, `mass`, `volume`, `pressure`, `neighbours` or `touched_surface`;
* a number, or `true`/`false`;
* `intra_<chemical>` or `extra_<chemical>`;
* otherwise, the name of one of the cell's states.

| condition `type` | params |
|---|---|
| `general_condition` | `lhs`, `relation`, `rhs` |
| `concentration_threshold` | `chemical_id`, `relation`, `value`, `use_state`, `use_extracellular` |
| `concentration_vs_concentration` | `chemical_id`, `relation`, `chemical_id2` |
| `has_interactions` | `interaction_id`, `relation`, `value` |
| `world_time` | `relation`, `time` |
| `touched_surface_with` | `surface_property` |
| `touched_cell` | `species_id` |
| `cell_age` | `age` |
| `state_vs_value` | `state_id`, `relation`, `value` |

| action `type` | params |
|---|---|
| `general_action` | `lhs` (state), `operator` (`=`, `+`, `-`), `rhs` |
| `divide` | `ratio` |
| `change_colour` | `r`, `g`, `b`, `a` |
| `change_state` | `state_id`, `value` (`"true"`/`"false"` set activity) |
| `new_behaviour` / `remove_behaviour` | `behaviour_id` (from the behaviour library) |
| `produce_child` | `species_id`, `child_x/y/z`, `force_child_position` |
| `kill_cell`, `break_interactions` | - |
| `behaviour_activity` | `behaviour_id`, `active` |
| `probabilistic_action` | `the_actions`, `probability` |
| `delayed_action` | `the_actions`, `delay_time` |

## Behaviours, states, links, species

`behaviours`, `states` and `links` at the top level are **libraries**.
Species refer to their entries by id (`"behaviours": ["growth", "mitosis"]`)
or define them inline. Every behaviour takes `behaviour_id`, `active` and
`inheritance_probability`.

| `behaviour_type` | Java | main params |
|---|---|---|
| `constant_growth` | `ConstantGrowth` | `growth_rate`, `deviation`, `specific` (port extension: the rate is mu in 1/s and each step adds dt mu m; daughters inherit mu). The rate can be changed during a run: `World.set_growth_rate(rate, species=None)`, or the `SimbioticsProcess` input `growth_rates` (`{species: rate}` or `{"all": rate}`) |
| `mitosis` | `Mitosis` | `action_id` (run after dividing) |
| `membrane` | `Membrane` + `MembraneFlux` | `membrane_fluxes: [{chemical_id, permeation_coefficient, osmotic, poisson, interpolated}]` |
| `secretor` / `degrader` | `Secretor` / `Degrader` | `chemical_id`, `rate` |
| `toxicity` | `Toxicity` | `chemical_id`, `threshold` |
| `pressure_death` | `PressureDeath` | `threshold` |
| `random_death` | port extension (not in Java) | `rate` (1/s): dies with probability `rate * dt` per step. Settable during a run: `World.set_death_rate(rate, species=None)` or the `SimbioticsProcess` input `death_rates` |

**Per-cell growth rates** (port extension): `World.set_cell_growth_rates(ids, rates)` sets the `constant_growth` rate (mass/s) of individual cells; the `SimbioticsProcess` input `cell_growth_rates` (`{cell_id: rate}`) does the same each update, and the output `agent_volumes` reports each cell's volume. `World.set_cell_specific_growth_rates(ids, mus)` and the input `cell_specific_growth_rates` set a specific rate mu (1/s) instead, switching the cells' `constant_growth` to specific mode; `MonodKinetics` sends that with `growth_output: specific`, which A04 recommends (daughters inherit mu, not an absolute rate). `MonodKinetics` and `NutrientDiffusion` (in `viva_simbiotics/processes`) use these to drive growth from a nutrient field; `Validation/A_core/A04_growth_monod` runs the three together as a composite and checks every hand-off.

**EPS as a concentration field** (port extensions). The alternative to EPS particles: declare a chemical with slow diffusion `D` and turnover `k`, and have cells `secretor` into it. A steadily secreting cell then sits in a halo whose steady state falls off as `exp(-r/lambda)/r` with **lambda = sqrt(D/k)**, so the gradient's steepness is a physical parameter rather than a cutoff (total at steady state = secretion/degradation, a useful check). `World.set_cell_secretion_rates(ids, rates, chem)` sets the `secretor` rate of individual cells, exposed as the `SimbioticsProcess` input `cell_secretion_rates` (the chemical is the config entry `secreted_chemical`).

The force `chemical_adhesion` (alias `matrix_adhesion`) then makes neighbours stick *only where matrix lies between them*. Fields: `chemical` (required), `range` (surface gap, um), `strength`, `half`, `hill`. For a pair whose surfaces are `gap` apart it reads the concentration `C` midway between the centres and applies `s = strength * C^hill / (half^hill + C^hill)` and `f = s * (1 - gap/range)` along the line of centres. `hill = 1` is Michaelis-Menten; larger sharpens the switch. The concentration is read with Shepard interpolation so the force does not jump at voxel boundaries; `World.extracellular_concentration_interpolated(chem, pos)` exposes the same read to Python. `set_force_constant("chemical_adhesion", v)` sets `strength`. Unlike a global cohesion constant, two patches of cells in one world under this one force behave differently depending on whether they secrete. The force is validated in `Validation/F_forces/F10_chemical_adhesion`, and the secreted field it reads in `Validation/A_core/A06_eps`.

**EPS / matrix control** (port extensions): `eps_secretion` takes `forms_bonds` (non-zero spawns the `eps_bonding` species, which bonds to touching EPS); the constant `EPS_BONDS_TO_CELLS` (non-zero) also lets EPS bond to touching cells. `World.set_cell_eps_rates(ids, rates)` sets the secretion rate (inert volume/s) of individual cells and lifts their `max_secretions` cap; `World.eps_count()` / `eps_positions()` read the matrix back. `World.cell_growth_rates()` reports each cell's `constant_growth` rate (mass/s). On `SimbioticsProcess` these are the input `cell_eps_rates` and the outputs `agent_growth_rates` (a map of cell id to specific growth rate in 1/s; seconds are the base time unit everywhere in this package) and `eps_count`. `set_force_constant("species_pairs", v)` sets every species pair to strength `v`, so a matrix model can tune cohesion at run time.

**EPS as a capsule** (port extension, updated mode only). The third representation, and the only one in which matrix occupies space between cells rather than beside them: see the `eps_capsule` force above. A cell accumulates an amount through `World.set_cell_eps_synthesis_rates(ids, rates)` (amount/s, integrated by the engine each step and split with the mass at division), or has one set outright with `set_cell_eps_amounts`; `cell_eps_amounts()` and `cell_eps_radii()` read back the amount and the shell it gives. On `SimbioticsProcess` the setter is the input `cell_eps_synthesis_rates`.

**Three ports with similar names, three different mechanisms.** Wiring the wrong one is silent, so:

| Port | Sets | What it does |
|---|---|---|
| `cell_eps_rates` | `eps_secretion` rate (inert volume/s) | spawns **free EPS particles** that occupy space and are pushed around (Java's behaviour) |
| `cell_eps_levels` | `eps_level`, 0..1 | scales the **strength and attachment rate** of `site_adhesion` / `rod_harmonic_adhesion` / `eps_adhesion`; creates no matter |
| `cell_eps_synthesis_rates` | `eps_rate`, amount/s | feeds the **capsule shell** that sets the standoff and the bond rest length |

Validated in `Validation/A_core/A06_eps` (particles and field) and `Validation/F_forces/F18_eps_capsule` (the capsule).

**External division** (port extension): `World.divide_cell(id, ratio=None)` divides a cell now, the mother keeping `ratio` of its volume, and returns the daughter's id. The `SimbioticsProcess` input `divide_cells` (`{mother_id: ratio}`) does the same at the start of an update and the output `divisions` reports `{daughter_id: mother_id}`. Used by `WholeCellBridge` so a whole-cell model decides when cells divide (see `docs/WHOLE_CELL.md`).

| `cell_adhesion` | `CellAdhesion` | `sites: [{site_id}]`, `max_surface_bonds`, `max_cell_bonds`, `local_factor`, `can_bond_to_self` |
| `non_specific` | `NonSpecific` | `p_adhesion`, `range_factor`, `spring_constant`, `actino_actino_k`... |
| `hertzian` | `HertzianTheory` | `p_adhesion`, `range_factor` |
| `run_tumble` | `RunTumble` | `p_end_run`, `p_end_tumble`, `run_force` |
| `chemotaxis` | `Chemotaxis` | `chemical_id`, `run_force`, `p_tumble_if_ascending/descending`, `p_tumble_pivot`, `interpolated`, `function` (`NORMAL`/`SIGMOIDAL`) |
| `random_walk` | `RandomWalk` | `random_constant` |
| `conjugation` | `Conjugation` | `gene_id` (a state), `rate` |
| `eps_secretion` | `EPSProduction` | `growth_rate`, `deviation`, `volume_threshold`, `max_secretions` |
| `gillespie` | `GillespieReactions` | `reactions: [{id, rate, reactants: "2(A) + B", products}]`, `use_extracellular_chemicals` |
| `differential_equations` | `DifferentialGRNexp4j` | `species_list: "A, B"`, `parameters: "k1 = 0.1, k2 = 2"`, `equations: [{id: "A", equation: "k1 - k2*A"}]` |
| `boolean_grn` | `BooleanGRN` | `update_period`, `network: {nodes: [{state_id, state}], edges: [{state_a, transition: ACTIVATES\|INHIBITS, state_b, operator: AND\|OR\|XOR}]}` |
| `reporter` / `boolean_reporter` | `Reporter` / `BooleanReporter` | `chemical_id`, `factor` / `state_id` |
| `trigger` | `CellularTrigger` | `conditions`, `actions`, `one_shot` |
| `periodic_action` | `PeriodicAction` | `actions`, `period` |
| `sbml` | `SBMLModule` | `sbml_file`, `time_step`, `sbml_time_step`, `volume_conversion_factor`, `use_extracellular_chemicals` |
| `property_holder` | `CellularProperties` | `properties: {name: value}` |

The SBML reader covers SBML core: compartments, species, global and local
parameters, and reactions with a MathML `kineticLaw`. Rules, events,
function definitions and constraints are rejected with an error that names
them.

**States**: `[{"state_id", "state_type": "state" | "quantitative_species" | "chemical" | "mass", "active", "value"}]`.
* A `chemical` state mirrors the cell's intracellular chemical of the same name.
* A `mass` state mirrors the body mass.

**Links**: `[{"link_id", "link_type", ...}]`, where `link_type` is one of:
* `state_to_behaviour` (`state_id`, `behaviour_id`, `inverted`)
* `behaviour_to_state`
* `state_to_state` (`state_a_id`, `state_b_id`, `delay`, `inverted`)
* `state_is_external_concentration` (`state_id`, `chemical_id`)
* `surface_sensor` (`behaviour_id` of a `cell_adhesion`, `state_id`)

**Species**: `{"name", "morphology", "behaviours", "states", "links",
"initial_chemicals": {"X": q}, "colour": {"r","g","b","a"}, "density",
"adherence", "immune_to": [force ids], "kind": "cell" | "eps", "forms_bonds"}`.

**Morphologies**:

| `type` | params |
|---|---|
| `sphere` | `diameter` (a bare `Sphere(d)`, no size variation) |
| `coccus` | `radius` (`CoccusMorphology`: target size varied by `INITIAL_VOLUME_VARIATION`) |
| `bacillus` | `length`, `radius`, or `ends: [[x,y,z],[x,y,z]]` (`BacillusMorphology`/`CapsularBody` rod). The spine spring needs `(INTERNAL_SPRING_CONSTANT * TIME_STEP^2 + friction * TIME_STEP) / half-mass < 2` (derivation in `docs/Method`): end caps at least 2.3 um apart for a 0.5 um radius at the defaults with friction 2 and TIME_STEP 0.1; shorter rods are refused at load. A rod divides when L >= 2 L_b + 2 r into two rods end to end, each with half the mass (see `PORT_ROD_DIVISION_JAVA`). Use `collisions_complete` (spheres and rods together) or `collisions_extended` (rods only) plus `interactions` |
| `chained` / `branching` | `nodes: [{position, diameter, parent}]` or `segments`, `radius` |

## Initial conditions

| key | meaning |
|---|---|
| `populations` | `[{"species", "count", "area": {"min", "max"}?}]` |
| `cells` | `[{"species", "position", "orientation"?, "name"?, "intracellular": {"X": q}?}]` |
| `initial_conditions` | the Java list. Each entry is `{"type" / "initial_condition_key", ...}` with one of the keys below |

The `initial_conditions` keys:
* `initial_population`, `initial_population_in_area`
* `initial_cell_position` (`cell_name` names a cell for samples)
* `initial_grid_of_cells`
* `initial_chemical_concentration(_everywhere)`, `initial_chemical_quantity(_everywhere)`
* `initial_intracellular_chemical_quantity`, `initial_cell_state_activity`
* `initial_population_image` (a geometry-snapshot CSV, `rods`)
* `initial_population_microscopy_image` (a `type,x,y,z` CSV with `image_*` and `area_*` sizes)

Entries with `"on": false` are skipped.

## Devices, exporters, schedules

| device `type` | effect / reading |
|---|---|
| `chemical_source`, `chemical_sink`, `chemical_pool` | point sources (`fluxes: [{chemical_id, rate}]`, `position_x/y/z`) |
| `chemostat` | `chemical_fluxes`, `environment_interfaces: [{axis, axis_face}]` |
| `bactostat` | `bacterial_fluxes: [{species_id, rate}]`, `environment_interfaces` |
| `msd`, `vac` | mean squared displacement / velocity autocorrelation (`cell_name` to track one cell) |
| `spectrophotometer` | optical density (`x_resolution`, `y_resolution`) |
| `biofilm_height` | mean height of sessile cells |
| `camera` | accepted, ignored (visualisation) |

Exporters: `[{"exporter_id", "exporter_type", "period", "start_time", "file_path", "file_extension", ...}]`.
* `sampler` takes a list of `samples`, each `[{"type": ..., "title": ...}]`.
* The sample types are listed in `exporters.rs`. Among them are `WorldTime`, `ExecutionTime`, `CellNumber`, `MSD`, `VAC`, `OpticalDensity`, `TotalChemicalQuantity`, `AverageCellularState` and `CellCondition`.
* The other exporter types are `timers`, `msd`, `vac`, `od600`, `bonds`, `aggregate_size`, `biofilm_height`, `velocity`, `positional_cell_chemical`, `positions`, `orientation` and `grid_sampler`.
* Image exporters are skipped.

Schedules: `[{"schedule_id", "schedule_type", "period", ...}]`, where `schedule_type` is one of:
* `export_periodically`
* `save_and_exit` (`conditions`, e.g. `"time >= 3600"`)
* `pipette_event` (`chemical_id`, `position_x/y/z`, `time`, `value`, `is_concentration`)
* `temperature_sweep` (`rate`)

---

## Not ported (by design)

* **The GUI and visualisation**: drawers, cameras/video, PNG and POV-Ray exporters.
* **The distributed `cx3dp` runtime**: neighbour search is replaced by a grid and a Verlet list; parallelism by threads.
* **The hard-coded Java model classes**: the paper's stress tests are in `models.rs`, and the example models load from their JSON files.
* **Experimental classes in `_testing` folders, and Java classes not registered in Simbiotics' `Library`**. These include:
  * `ReactionKineticGrowth`/`KineticReaction`, `network.CellNetwork` and `synthetic.BandSensor`;
  * the model-specific GRN and reporter classes, for example `CharlesGRN`, `LacBacteriumGRN`, `GFP` and `MCherry`;
  * the forces `AngularBonds` and `PaperDisplacement`;
  * the devices `FluidShearing`, `BouyancyPressure` and `HeightProfiler`;
  * the model-specific spawning schedules.

  Example models that use the unregistered classes (`raf.json`, `form_basemodel.json`) also fail in Java's JSON loader.
