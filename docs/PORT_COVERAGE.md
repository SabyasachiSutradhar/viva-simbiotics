# Which parts of Java Simbiotics are ported to Rust

Source: `simbiotics-1.1/src/simbiotics` (Java, 1,308 files). Port: `crates/simbiotics-core`.
Checked on 2026-12-08 against the code, not against earlier notes.

## How this was checked

1. **The building blocks a model uses.** Java registers every component a model can name
   (forces, behaviours, links, devices, exporters, ...) in `core/engine/Library.java`, under a
   string key such as `"cell_adhesion"`. I listed all 175 distinct entries (the appendix lists each one) and searched the Rust parser
   for each key. The Rust parser **raises an error on any key it does not know**, so a key that
   is not found cannot be silently ignored. A few display-only keys (cameras, images) are
   accepted on purpose and skipped; they are marked "skipped" below.
2. **Everything else.** For the classes outside the Library (engine, solvers, helpers, test
   variants), I searched the Rust source and `docs/ROADMAP.md` for each class name and read the
   Java of the ones not found.

Status words used below:

| Status | Meaning |
|---|---|
| **Ported** | Same update rule as Java; the Java key loads. Most are covered by a Rust test or a `Validation/` case. |
| **Skipped** | The key loads but does nothing (pictures and cameras only). |
| **Not ported** | The key is refused with "unknown ... type". A model that uses it will not load. |
| **Not ported, by design** | Outside the science layer (GUI, rendering, networking). |

## Summary

| Part of Java Simbiotics | Status |
|---|---|
| Physics engine: integrator, forces, collisions, boundaries, bonds | Ported |
| Morphologies: spheres, rods (bacillus), chains, branches, EPS particles | Ported |
| Growth, division, death, motility, conjugation, EPS secretion | Ported |
| Chemistry: diffusion field, sources, sinks, pools, membranes | Ported |
| Intracellular: states, Boolean networks, ODEs, Gillespie, SBML, reporters | Ported |
| Triggers: all 7 conditions and 12 actions | Ported |
| Initial conditions: all 12 | Ported |
| Devices: chemostat, bactostat, OD600, MSD, VAC, RDF, biofilm height, bonds, aggregates | Ported |
| Data export: sampler with all 19 samples, CSV exporters | Ported (8 exporters not ported, listed below) |
| Simbiotics GUI model files (`examples/models/*.json`) | Ported: 22 of 28 load unchanged; the other 6 need files that are not shipped, or classes Java also rejects |
| Links: 5 of 8 | 3 not ported, including `biofilm_sensor` |
| Behaviours: 22 of 30 | 7 not ported (kinetic growth and hard-coded gene circuits), 1 alias missing |
| GUI, 3D rendering, video, POV-Ray, distributed `cx3dp` | Not ported, by design |
| The 454 hard-coded Java model classes in `library/models/` | Not ported as code; each becomes a JSON/YAML spec |

## 1. Library components, key by key

### Ported in full

| Domain | Keys |
|---|---|
| Forces (10) | `gravity`, `brownian`, `friction`, `interactions_force`, `collisions`, `collisions_extended` (rod capsules), `collisions_complete` (mixed spheres and rods), `collisions_hertzian`, `collisions_nonspecific`, `dlvo` |
| Boundaries (3) | `solid`, `cyclical`, `no_return` |
| Morphologies (2) | `coccus`, `bacillus` |
| Agents, species, geometry, worlds | `cell`, `eps`, `sphere`, `3D_world`, `2D_world` |
| Interactions (3) | `specific_interaction`, `adhesive`, `spring_mechanism` |
| Initial conditions (12) | `initial_population`, `initial_population_in_area`, `initial_population_image`, `initial_population_microscopy_image`, `initial_cell_position`, `initial_grid_of_cells`, `initial_cell_state_activity`, `initial_chemical_concentration`, `initial_chemical_concentration_everywhere`, `initial_chemical_quantity`, `initial_chemical_quantity_everywhere`, `initial_intracellular_chemical_quantity` |
| Trigger conditions (7) | `touched_surface_with`, `touched_cell`, `concentration_threshold`, `concentration_vs_concentration`, `has_interactions`, `world_time`, `general_condition` |
| Trigger actions (12) | `general_action`, `divide`, `change_colour`, `change_state`, `new_behaviour`, `remove_behaviour`, `produce_child`, `kill_cell`, `behaviour_activity`, `probabilistic_action`, `break_interactions`, `delayed_action` |
| States (4) | `state`, `quantitative_species`, `chemical_species` (any state type is read generically) |
| Membrane transport (2) | `active`, `passive` |
| Devices (5 of 7) | `chemostat`, `bactostat`, `chemical_source`, `chemical_sink`, `chemical_pool` |
| Schedules (3 of 5) | `export_periodically`, `pipette_event`, `save_and_exit` |
| Samples (19) | `WorldTime`, `ExecutionTime`, `CellNumber`, `CellCondition`, `CellChemicalQuantity`, `CellChemicalConcentration`, `CellularState`, `AverageCellularState`, `AverageIntracellularQuantity`, `AverageIntracellularConcentration`, `TotalChemicalQuantity`, `TotalIntracellularChemicalQuantity`, `TotalExtracellularChemicalQuantity`, `TotalCellularState`, `TotalBiomass`, `ChemicalConcentrationAtPosition`, `ExtracellularChemicalConcentration`, `MSD`, `VAC` |
| Chemicals (2) | `chemical`, `intracellular_only_chemical` (loaded as an ordinary chemical; the intracellular-only tag is not read) |
| Scheduler | `multi_thread` (replaced by Rust threads; results do not depend on the thread count) |

### Behaviours (Java "modules"): 22 of 30 ported

| Status | Keys |
|---|---|
| Ported | `mitosis`, `constant_growth`, `random_walk`, `run_tumble`, `chemotaxis`, `eps_secretion` (Java `EPSProduction`), `pressure_death`, `toxicity`, `membrane`, `cell_adhesion`, `non_specific`, `hertzian`, `conjugation`, `sbml`, `gillespie`, `boolean_grn`, `differential_equations`, `ode_grn`, `reporter`, `boolean_reporter`, `trigger`, `periodic_action` |
| Alias missing | `boolean_network`: the same Java class as `boolean_grn`, which is ported. Only the second spelling is refused. |
| Not ported | `reaction_kinetic_growth` (with its kinetic factors `monod`, `basic`, `inhibition`, and the `kinetic_reactions` structure) |
| Not ported | `logic` (Java `CellNetwork`, a container that runs a cell's Boolean state network). The Rust core runs states through `boolean_grn` and links instead. |
| Not ported | Hard-coded gene circuits: `synthesizing_grn`, `promotor_synth_grn`, `reaction_grn`, `repressilator`, `raf_reporter`. Write them as `differential_equations`, `gillespie` or `reporter` specs. |

### Links: 5 of 8 ported

| Status | Keys |
|---|---|
| Ported | `state_to_behaviour`, `behaviour_to_state`, `state_to_state`, `state_is_external_concentration`, `surface_sensor` |
| Not ported | `biofilm_sensor` (state on while the cell is bonded to another cell in the biofilm) |
| Not ported | `sensor_activation`, `reaction_link` |

### Devices, exporters, schedules

| Status | Keys |
|---|---|
| Ported exporters | `sampler`, `timers`, `bonds`, `aggregate`, `aggregate_size`, `biofilm_height`, `grid_sampler` (chemical concentration on a grid), `orientation`, `positional_cell_chemical`; plus the CSV exporters `msd`, `vac`, `od600`, `velocity`, `positions` |
| Skipped (pictures) | `geometry_image`, `compartment_counter`, devices `camera`, schedules `camera_pan`, `camera_rotate` |
| Not ported | Exporters `non_specific_aggregate_size`, `biofilm_map`, `biofilm_profiler`, `radial_concentration`, `microsensor` |
| Not ported | Grid samples `intracellular_concentration`, `cell_state`, `state_at_position` (only the extracellular concentration grid is ported) |
| Not ported | Device `fluid_shearing` |

### Structures

All are ported (`sites`, `nodes`, `edges`, `reactions`, `equations`, `species`, `colour`, `properties`, and the plural flux and interface lists), except `kinetic_reactions` (goes with `reaction_kinetic_growth`). The singular spellings `flux`, `membrane_flux`, `environment_interface` and `boundary_data` are not accepted; their plural or `properties` forms are.

## 2. Outside the Library

| Java package | Status |
|---|---|
| `core/engine`, `core/model`, `core/scheduler`, `core/objects` (cells, nodes, bonds) | Ported |
| `core/solvers` (solver managers) | Ported as plain functions; the manager classes are not needed |
| `physics/systems` `StandardPhysics`, `StandardPhysics2D`, `TubularPhysics2D`, `StandardCollisions` and the adhesive, solid and sticky collision solvers | Ported |
| `physics/systems/diffusion` `StandardDiffusion`, `StaticField` | Ported |
| Physics forces not in the Library: `StokesLaw`, `RandomWalkForce`, `PhysicalBondsRigid`, `RotationalDrag` | Ported |
| `GeometricCollisions`, `GeometryCollisions` | Not ported as such: the keys `geometric_collisions` and `geometry_collisions` load, but run `collisions_complete` (k = 50, range 10) |
| Boundaries not in the Library: `FrictionBoundary`, `CyclicalCountingBoundary`, `BactostatTestBoundary`, `InactiveBoundary` | Ported |
| Morphologies `ChainedMorphology`, `BranchingMorphology` and their bodies | Ported |
| Devices not in the Library: `MeanSquaredDisplacement`, `VelocityAutoCorrelation`, `RadialDistributonFunction`, `Spectrophotometer`, `BiofilmHeight`, `BondDetector`, `AggregateSize` | Ported |
| `schedules/temperature` `TemperatureSweep` | Ported |
| Old or duplicate versions: `OldCollisions`, `StandardCollisionsOutdated`, `CollisionsCapsularNew`, `CollisionsComplete`, `EfficientDiffusion(Old)`, `StandardDiffusionNew`, `SimplePhysics`, `GridSampler(Old)`, the `_testing` folders | Not ported: Java's own Library does not use them |
| `links/complex` (`PressureSensor`, `ThresholdActivator`, `VariableChanger`, `ExpressionActivityBind` and others) | Not ported: not in the Library; used only by hard-coded model classes |
| `devices/chemicals` field imagers and microsensors, `devices/video`, `exporters/imaging`, `exporters/imaging/povray` | Not ported, by design (pictures and video) |
| `HeightProfiler`, `BouyancyPressure`, `FluidShearing` | Not ported |
| `visualisation/` (GUI, Java3D drawers, renderers) | Not ported, by design |
| `cx3dp` distributed sockets and GUI | Not ported, by design; neighbour search replaced by `spatial.rs` |
| `library/loader` (GUI launcher, populators) | Replaced by `simbiotics_json.rs`, which converts a GUI model file to a spec |
| `library/executables` (Exit, Pause, ExportPNG) | Not ported, by design |
| `library/models/` (454 hard-coded model classes) | Not ported as code; write the model as a spec |
| `utils/` | Only what the ported code calls (vector maths, random streams, the exp4j expression parser, the ODE solver) |
| `verification/` (Java's own checks) | Their tests are ported as Rust tests (`docs/ROADMAP.md` lists which) |

## 3. Added in the port, not in Java

These exist only in Rust. `"mode": "base"` refuses all of them, naming the one used; use `"mode": "updated"`.

| Addition | What it does |
|---|---|
| `dynamics` block | Overdamped motion, drag from cell size (Stokes for spheres, slender-body for rods), thermal noise from temperature, buoyant gravity from `delta_rho` |
| `site_adhesion` | Bonds at sites along a rod's spine, with slots per site, attachment rates and force-dependent (Bell) detachment |
| `rod_harmonic_adhesion` | Harmonic attraction along whole rods |
| `rod_drag_anisotropy` | Different drag along and across a rod (Newtonian engine) |
| `eps_adhesion`, `EPS_BONDS_TO_CELLS` | EPS-mediated cell bonds |
| `eps_capsule` | A soft shell of secreted matrix around each cell, setting both the standoff between neighbours and the rest length of their bonds |
| `chemical_adhesion`, `species_pairs`, `wall_repulsion` | Extra pair forces |
| `random_death` | Death at a constant rate |
| `constant_growth` with `specific` | Growth rate per unit mass (needed for Monod growth) |
| `cell_adhesion` with `max_surface_bonds_per_cap` | Substrate bond limit per rod end instead of per cell |
| Constants `PORT_ROD_DIVISION_JAVA`, `PORT_SPHERE_MASS_PREFACTOR` | Choose Java's division rule and Java's volume quirk (base sets both to Java's values) |

## 4. Gaps that block planned work

Reproducing the paper's *E. coli* biofilm (Naylor et al. 2017, Fig 8f) from the authors'
`library/models/biofilms/BIOFILM_BaseModel.java` needs:

| Java piece | Where | Status |
|---|---|---|
| `BiofilmSensor` link | Library key `biofilm_sensor` | Not ported |
| `CellNetwork` behaviour | Library key `logic` | Not ported; can be replaced by states and links |
| `ParameterModifierWithGrowth` | A class inside the model folder, not in the Library | Not ported. When a cell turns sessile it switches adhesion, growth rate and random-walk strength. |
| `EPSProduction`, `RandomWalk`, `SurfaceSensor`, `Bactostat`, cyclical boundaries | Library | Ported |

## Appendix: every Java Library entry

One row per key registered in `core/engine/Library.java` (175 entries): 142 ported, 5 skipped, 28 not ported or alias not accepted. The Rust file is under `crates/simbiotics-core/src/`.

| Domain | Java key | Java class | Rust file | Status |
|---|---|---|---|---|
| Trigger condition | `touched_surface_with` | `cTouchedSurface` | `triggers.rs` | Ported |
| Trigger condition | `touched_cell` | `cTouchedCell` | `triggers.rs` | Ported |
| Trigger condition | `concentration_threshold` | `cConcentrationThreshold` | `triggers.rs` | Ported |
| Trigger condition | `concentration_vs_concentration` | `cConcentrationCompare` | `triggers.rs` | Ported |
| Trigger condition | `has_interactions` | `cHasInteraction` | `triggers.rs` | Ported |
| Trigger condition | `world_time` | `cWorldTime` | `triggers.rs` | Ported |
| Trigger condition | `general_condition` | `cCondition` | `triggers.rs` | Ported |
| Trigger action | `general_action` | `aAction` | `triggers.rs` | Ported |
| Trigger action | `divide` | `aDivide` | `triggers.rs` | Ported |
| Trigger action | `change_colour` | `aChangeColour` | `triggers.rs` | Ported |
| Trigger action | `change_state` | `aChangeStateValue` | `triggers.rs` | Ported |
| Trigger action | `new_behaviour` | `aNewBehaviour` | `triggers.rs` | Ported |
| Trigger action | `remove_behaviour` | `aRemoveBehaviour` | `triggers.rs` | Ported |
| Trigger action | `produce_child` | `aProduceChild` | `triggers.rs` | Ported |
| Trigger action | `kill_cell` | `aKillCell` | `triggers.rs` | Ported |
| Trigger action | `behaviour_activity` | `aBehaviourActivity` | `triggers.rs` | Ported |
| Trigger action | `probabilistic_action` | `aProbabilisticAction` | `triggers.rs` | Ported |
| Trigger action | `break_interactions` | `aBreakInteractions` | `triggers.rs` | Ported |
| Trigger action | `delayed_action` | `aDelayedAction` | `triggers.rs` | Ported |
| Initial condition | `initial_population` | `InitialPopulation` | `initial.rs` | Ported |
| Initial condition | `initial_population_in_area` | `InitialPopulationInArea` | `initial.rs` | Ported |
| Initial condition | `initial_population_image` | `InitialPopulationFromImage` | `initial.rs` | Ported |
| Initial condition | `initial_population_microscopy_image` | `InitialPopulationFromMicroscopyImage` | `initial.rs` | Ported |
| Initial condition | `initial_cell_position` | `InitialCellPosition` | `initial.rs` | Ported |
| Initial condition | `initial_chemical_concentration` | `InitialChemicalConcentration` | `initial.rs` | Ported |
| Initial condition | `initial_chemical_concentration_everywhere` | `InitialChemicalConcentrationEverywhere` | `initial.rs` | Ported |
| Initial condition | `initial_chemical_quantity` | `InitialChemicalQuantity` | `initial.rs` | Ported |
| Initial condition | `initial_chemical_quantity_everywhere` | `InitialChemicalQuantityEverywhere` | `initial.rs` | Ported |
| Initial condition | `initial_grid_of_cells` | `InitialGridOfCells` | `initial.rs` | Ported |
| Initial condition | `initial_intracellular_chemical_quantity` | `InitialIntracellularChemicalQuantity` | `initial.rs` | Ported |
| Initial condition | `initial_cell_state_activity` | `InitialCellStateActivity` | `initial.rs` | Ported |
| Interaction | `specific_interaction` | `SpecificInteraction` | `interactions.rs` | Ported |
| Surface property | `adhesive` | `AdhesiveProperty` | `interactions.rs` | Ported |
| Interaction mechanism | `spring_mechanism` | `SpringMechanism` | `interactions.rs` | Ported |
| Structure | `flux` | `ChemicalFlux` |  | **Alias not accepted (use fluxes)** |
| Structure | `fluxes` | `ChemicalFlux` | `simbiotics_json.rs` | Ported |
| Structure | `chemical_fluxes` | `ChemicalFlux` | `simbiotics_json.rs` | Ported |
| Structure | `bacterial_fluxes` | `BacterialFlux` | `simbiotics_json.rs` | Ported |
| Structure | `membrane_flux` | `MembraneFlux` |  | **Alias not accepted (use membrane_fluxes)** |
| Structure | `membrane_fluxes` | `MembraneFlux` | `simbiotics_json.rs` | Ported |
| Structure | `environment_interface` | `EnvironmentInterface` |  | **Alias not accepted (use environment_interfaces)** |
| Structure | `environment_interfaces` | `EnvironmentInterface` | `simbiotics_json.rs` | Ported |
| Structure | `boundary_data` | `BoundaryData` |  | **Alias not accepted (use properties)** |
| Structure | `properties` | `BoundaryData` | `simbiotics_json.rs` | Ported |
| Structure | `sites` | `BindingSite` | `simbiotics_json.rs` | Ported |
| Structure | `nodes` | `BooleanNetworkNode` | `simbiotics_json.rs` | Ported |
| Structure | `edges` | `BooleanRule` | `simbiotics_json.rs` | Ported |
| Structure | `reactions` | `ComplexReaction` | `simbiotics_json.rs` | Ported |
| Structure | `equations` | `DifferentialEquation` | `simbiotics_json.rs` | Ported |
| Structure | `species` | `Species` | `simbiotics_json.rs` | Ported |
| Structure | `kinetic_reactions` | `KineticReaction` |  | **Not ported** |
| Structure | `colour` | `Colour` | `simbiotics_json.rs` | Ported |
| Link | `state_to_behaviour` | `BindStateToBehaviourActivity` | `links.rs` | Ported |
| Link | `behaviour_to_state` | `BindBehaviourActivityToState` | `links.rs` | Ported |
| Link | `sensor_activation` | `SensorActivation` |  | **Not ported** |
| Link | `reaction_link` | `ReactionLink` |  | **Not ported** |
| Link | `surface_sensor` | `SurfaceSensor` | `links.rs` | Ported |
| Link | `biofilm_sensor` | `BiofilmSensor` |  | **Not ported** |
| Link | `state_to_state` | `StateStateLink` | `links.rs` | Ported |
| Link | `state_is_external_concentration` | `StateIsExternalConcentration` | `links.rs` | Ported |
| State | `state` | `State` | `intracellular.rs` | Ported |
| State | `quantitative_species` | `Species` | `intracellular.rs` | Ported |
| State | `chemical_species` | `Species` | `intracellular.rs` | Ported |
| Network | `boolean_network` | `BooleanNetwork` | `intracellular.rs` | Ported as boolean_grn |
| Behaviour | `mitosis` | `Mitosis` | `behaviour.rs` | Ported |
| Behaviour | `constant_growth` | `ConstantGrowth` | `behaviour.rs` | Ported |
| Behaviour | `reaction_kinetic_growth` | `ReactionKineticGrowth` |  | **Not ported** |
| Behaviour | `random_walk` (behaviour; the force of the same name is above) | `RandomWalk` | `motility.rs` | Ported |
| Behaviour | `eps_secretion` | `EPSProduction` | `transfer.rs` | Ported |
| Behaviour | `pressure_death` | `PressureDeath` | `behaviour.rs` | Ported |
| Behaviour | `toxicity` | `Toxicity` | `behaviour.rs` | Ported |
| Behaviour | `chemotaxis` | `Chemotaxis` | `motility.rs` | Ported |
| Behaviour | `run_tumble` | `RunTumble` | `motility.rs` | Ported |
| Behaviour | `membrane` | `Membrane` | `behaviour.rs` | Ported |
| Behaviour | `hertzian` | `HertzianTheory` | `adhesion.rs` | Ported |
| Behaviour | `cell_adhesion` | `CellAdhesion` | `adhesion.rs` | Ported |
| Behaviour | `non_specific` | `NonSpecific` | `adhesion.rs` | Ported |
| Behaviour | `conjugation` | `Conjugation` | `transfer.rs` | Ported |
| Behaviour | `sbml` | `SBMLModule` | `sbml.rs` | Ported |
| Behaviour | `gillespie` | `GillespieReactions` | `intracellular.rs` | Ported |
| Behaviour | `logic` | `CellNetwork` |  | **Not ported** |
| Behaviour | `boolean_network` | `BooleanGRN` |  | **Not ported (alias; use boolean_grn)** |
| Behaviour | `boolean_grn` | `BooleanGRN` | `intracellular.rs` | Ported |
| Behaviour | `synthesizing_grn` | `SynthesizingGRN` |  | **Not ported** |
| Behaviour | `differential_equations` | `DifferentialGRNexp4j` | `intracellular.rs` | Ported |
| Behaviour | `reaction_grn` | `ReactionGRN` |  | **Not ported** |
| Behaviour | `ode_grn` | `DifferentialGRNSimple` | `intracellular.rs` | Ported |
| Behaviour | `promotor_synth_grn` | `PromotorSynthesizingGRN` |  | **Not ported** |
| Behaviour | `reporter` | `Reporter` | `intracellular.rs` | Ported |
| Behaviour | `trigger` | `CellularTrigger` | `triggers.rs` | Ported |
| Behaviour | `periodic_action` | `PeriodicAction` | `triggers.rs` | Ported |
| Behaviour | `raf_reporter` | `RAFReporter` |  | **Not ported** |
| Behaviour | `boolean_reporter` | `BooleanReporter` | `intracellular.rs` | Ported |
| Behaviour | `repressilator` | `QuorumRepressilator` |  | **Not ported** |
| Membrane transport | `active` | `ActiveTransport` | `behaviour.rs` | Ported |
| Membrane transport | `passive` | `PassiveTransport` | `behaviour.rs` | Ported |
| Agent | `cell` | `Cell` | `agent.rs` | Ported |
| Agent | `eps` | `EPSParticle` | `agent.rs` | Ported |
| World | `3D_world` | `World3D` | `world.rs` | Ported |
| World | `2D_world` | `World2D` | `world.rs` | Ported |
| Species | `cell` | `SpeciesTemplate` | `agent.rs` | Ported |
| Species | `eps` | `EPSTemplate` | `agent.rs` | Ported |
| Geometry | `sphere` | `Sphere` | `geometry.rs` | Ported |
| Chemical | `chemical` | `Chemical` | `chemistry.rs` | Ported |
| Chemical | `intracellular_only_chemical` | `Chemical` | `chemistry.rs` | Ported (tag not read) |
| Force | `gravity` | `Gravity` | `forces.rs` | Ported |
| Force | `brownian` | `Brownian` | `forces.rs` | Ported |
| Force | `friction` | `Friction` | `forces.rs` | Ported |
| Force | `interactions_force` | `Interactions` | `forces.rs` | Ported |
| Force | `collisions` | `Collisions` | `forces.rs` | Ported |
| Force | `collisions_extended` | `CollisionsCapsular` | `forces.rs` | Ported |
| Force | `collisions_complete` | `CollisionsCompleteFixed` | `forces.rs` | Ported |
| Force | `collisions_hertzian` | `CollisionsHertzian` | `forces.rs` | Ported |
| Force | `collisions_nonspecific` | `CollisionsNonSpecific` | `forces.rs` | Ported |
| Force | `dlvo` | `DLVO` | `forces.rs` | Ported |
| Force | `stokes_law` | `StokesLaw` | `forces.rs` | Ported |
| Force | `random_walk` (force; the behaviour of the same name is below) | `RandomWalkForce` | `forces.rs` | Ported |
| Force | `physical_bonds` | `PhysicalBondsRigid` | `forces.rs`, `morphology.rs` | Ported |
| Force | `collisions_adhesive` | `AdhesiveCollisions` | `forces.rs` | Ported |
| Force | `collisions_solid` | `SolidAdhesiveCollisions` | `forces.rs` | Ported |
| Force | `collisions_sticky` | `StickyCollisions` | `forces.rs` | Ported |
| Boundary | `solid` | `SolidBoundary` | `boundary.rs` | Ported |
| Boundary | `cyclical` | `CyclicalBoundary` | `boundary.rs` | Ported |
| Boundary | `no_return` | `NoReturnBoundary` | `boundary.rs` | Ported |
| Device | `fluid_shearing` | `FluidShearing` |  | **Not ported** |
| Device | `chemostat` | `Chemostat` | `devices.rs` | Ported |
| Device | `bactostat` | `Bactostat` | `devices.rs` | Ported |
| Device | `chemical_source` | `ChemicalSource` | `devices.rs` | Ported |
| Device | `chemical_sink` | `ChemicalSink` | `devices.rs` | Ported |
| Device | `chemical_pool` | `ChemicalPool` | `devices.rs` | Ported |
| Device | `camera` | `Camera` | `devices.rs` | **Skipped (picture)** |
| Exporter | `timers` | `TimersExporter` | `exporters.rs` | Ported |
| Exporter | `bonds` | `InteractionExporter` | `exporters.rs` | Ported |
| Exporter | `aggregate` | `AggregateExporter` | `exporters.rs` | Ported |
| Exporter | `aggregate_size` | `AggregateSizeExporter` | `exporters.rs` | Ported |
| Exporter | `non_specific_aggregate_size` | `NonSpecificAggregateSizeExporter` |  | **Not ported** |
| Exporter | `biofilm_height` | `BiofilmHeightExporter` | `exporters.rs` | Ported |
| Exporter | `biofilm_map` | `BiofilmHeightMapExporter` |  | **Not ported** |
| Exporter | `biofilm_profiler` | `BiofilmProfileExporter` |  | **Not ported** |
| Exporter | `sampler` | `Sampler` | `exporters.rs` | Ported |
| Exporter | `grid_sampler` | `GridSampler` | `exporters.rs` | Ported |
| Exporter | `geometry_image` | `GeometryImageExporter` | `exporters.rs` | **Skipped (picture)** |
| Exporter | `radial_concentration` | `MicrosensorRadialExporter` |  | **Not ported** |
| Exporter | `microsensor` | `MicrosensorExporter` |  | **Not ported** |
| Exporter | `compartment_counter` | `CompartmentCounterExporter` | `exporters.rs` | **Skipped** |
| Exporter | `orientation` | `CellOrientationExporter` | `exporters.rs` | Ported |
| Exporter | `positional_cell_chemical` | `CellChemicalExporter` | `exporters.rs` | Ported |
| Sample | `WorldTime` | `WorldTime` | `exporters.rs` | Ported |
| Sample | `ExecutionTime` | `ExecutionTime` | `exporters.rs` | Ported |
| Sample | `CellNumber` | `CellNumber` | `exporters.rs` | Ported |
| Sample | `CellCondition` | `CellCondition` | `exporters.rs` | Ported |
| Sample | `CellChemicalQuantity` | `CellChemicalQuantity` | `exporters.rs` | Ported |
| Sample | `CellChemicalConcentration` | `CellChemicalConcentration` | `exporters.rs` | Ported |
| Sample | `CellularState` | `CellularState` | `exporters.rs` | Ported |
| Sample | `AverageCellularState` | `AverageCellularState` | `exporters.rs` | Ported |
| Sample | `AverageIntracellularQuantity` | `AverageIntracellularQuantity` | `exporters.rs` | Ported |
| Sample | `TotalChemicalQuantity` | `TotalChemicalQuantity` | `exporters.rs` | Ported |
| Sample | `TotalIntracellularChemicalQuantity` | `TotalIntracellularChemicalQuantity` | `exporters.rs` | Ported |
| Sample | `TotalExtracellularChemicalQuantity` | `TotalExtracellularChemicalQuantity` | `exporters.rs` | Ported |
| Sample | `TotalCellularState` | `TotalCellularState` | `exporters.rs` | Ported |
| Sample | `TotalBiomass` | `TotalBiomass` | `exporters.rs` | Ported |
| Sample | `ChemicalConcentrationAtPosition` | `ChemicalConcentrationAtPosition` | `exporters.rs` | Ported |
| Sample | `ExtracellularChemicalConcentration` | `ExtracellularChemicalConcentration` | `exporters.rs` | Ported |
| Sample | `AverageIntracellularConcentration` | `AverageIntracellularConcentration` | `exporters.rs` | Ported |
| Sample | `MSD` | `MSD` | `exporters.rs` | Ported |
| Sample | `VAC` | `VAC` | `exporters.rs` | Ported |
| Grid sample | `extracellular_concentration` | `GridExtracellularConc` | `exporters.rs` | Ported (via grid_sampler) |
| Grid sample | `intracellular_concentration` | `GridIntracellularConc` |  | **Not ported** |
| Grid sample | `cell_state` | `GridCellState` |  | **Not ported** |
| Grid sample | `state_at_position` | `GridPositionalSample` |  | **Not ported** |
| Kinetic factor | `monod` | `MonodKinetic` |  | **Not ported** |
| Kinetic factor | `basic` | `Kinetic` |  | **Not ported** |
| Kinetic factor | `inhibition` | `InhibitingKinetic` |  | **Not ported** |
| Morphology | `bacillus` | `BacillusMorphology` | `morphology.rs` | Ported |
| Morphology | `coccus` | `CoccusMorphology` | `morphology.rs` | Ported |
| Schedule | `export_periodically` | `ExportPeriodically` | `schedules.rs` | Ported |
| Schedule | `camera_pan` | `CameraPan` | `schedules.rs` | **Skipped (picture)** |
| Schedule | `camera_rotate` | `CameraRotate` | `schedules.rs` | **Skipped (picture)** |
| Schedule | `pipette_event` | `PipetteEvent` | `schedules.rs` | Ported |
| Schedule | `save_and_exit` | `SaveAndExit` | `schedules.rs` | Ported |
| Scheduler | `multi_thread` | `MultiThreadScheduler` | `world.rs` | Ported (Rust threads) |
