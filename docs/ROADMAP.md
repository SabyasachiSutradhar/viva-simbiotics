# Porting Simbiotics to Rust - roadmap and checklist

Source: `simbiotics-1.1/src` (Java, GPLv3), 1,308 files / ~160k lines. Scope agreed:
**the science and algorithm layer**. Not ported, by design:
* the Swing/Java3D GUI and `visualisation/` (~10k lines);
* the `cx3dp` distributed sockets + GUI (~21k lines); its neighbour search is replaced by `spatial.rs`;
* video/camera devices;
* executables (Exit/Pause/ExportPNG);
* the 454 hard-coded model classes (~60k lines), which become **specs** (JSON/YAML) instead of code. Simbiotics' own GUI model files load unchanged.

**Status: all eight milestones done.** The core crate is about 16.6k lines of Rust.
There are 190 Rust tests and 46 Python tests. Each milestone ends with the Java
`verification/` models for that area (where they exist) ported as Rust tests.

Legend: `[x]` done and tested; `[-]` deliberately not ported (reason given).
For a key-by-key list of what is and is not ported, see `docs/PORT_COVERAGE.md`.

---

## M1 - Core physics engine -> Figure 9

- [x] `core.engine.Constants` -> `constants.rs`
- [x] `Matrix` / `Maths` subset -> `vec3.rs`, `rng.rs` (seeded streams, thread-independent)
- [x] `core.boundaries.*`, `SolidBoundary`, `CyclicalBoundary`, `InactiveBoundary`, `World.collideWithBoundary` -> `boundary.rs`
- [x] `Geometry` + `Sphere` (Java's `(4/3)` integer-division mass available
      as an opt-in; the default is the volume-consistent 4/3) -> `geometry.rs`
- [x] `cx3dp.spacialOrganisation` -> `spatial.rs` hash grid + Verlet neighbour list with node reordering
- [x] `Brownian`, `Friction`, `Gravity`, `StokesLaw`, `RandomWalkForce`, `Collisions` + `StandardCollisions` -> `forces.rs`
- [x] `StandardPhysics` (two-phase Verlet) + `MultiThreadScheduler.simulateAStep` -> `world.rs`
- [x] `ConstantGrowth`, `Mitosis`, `Cell.divide` -> `behaviour.rs`, `world.rs`
- [x] 21 `stresstests.beta.both.*` models -> `models.rs`; study `fig9-stress-test`
- [x] Verification: `VER_ConstantVelocity`, `VER_Friction`, `VER_WallVelocity`, `VER_SingleCellConstantForce`, `VER_MotionEnergy`, `VER_TwoCellsColliding`, `VER_SingleCellWall(Inelastic)`, `VER_MitosisCells`

## M2 - Chemistry and diffusion (`chemistry.rs`, `behaviour.rs`)

- [x] `ChemicalPool`, `ChemicalSource`, `ChemicalSink` -> `ChemicalInterface`
- [x] `StandardDiffusion`, `StaticField` -> `Field` (finite volume on the octree's uniform leaf grid; threaded; quantity/future double buffer)
- [x] `MembraneFlux` + `Membrane` (passive/osmotic, active, Poisson, Shepard-interpolated), `Secretor`, `Degrader`, `Toxicity`
- [x] Intracellular chemicals split on division and released on death
- [x] Verification: `VER_RadialDiffuse`, `VER_RadialSource`, `VER_Membrane_*` (passive, active, Poisson), degradation closed form

## M3 - Interactions, adhesion, bonds (`interactions.rs`, `adhesion.rs`, `forces.rs`)

- [x] `PhysicalBond` (springs, extension limit, surface anchors), `SpringMechanism`, `SpecificInteraction`, `BindingSite`, `AdhesiveProperty`
- [x] `CellAdhesion` (cell-cell, cell-surface, cell-EPS bonds; bond caps), `NonSpecific`, `HertzianTheory`
- [x] Forces `Interactions`, `CollisionsNonSpecific`, `CollisionsHertzian`, `DLVO`; collision solvers `AdhesiveCollisions`, `SolidAdhesiveCollisions`/`SolidCollisions`, `StickyCollisions`, `ModularCollisions` (= standard)
- [x] `FrictionBoundary`, `NoReturnBoundary`, `CyclicalCountingBoundary`, `BactostatTestBoundary`
- [x] Tests: spring relaxation/oscillation (`VER_SpringEnergy`), bond breaking, coaggregation (bonds only between matching adhesins), surface colonisation, non-specific attraction

## M4 - Morphologies (`morphology.rs`) -> Figure 10

- [x] `CoccusMorphology`, `BacillusMorphology` + `CapsularBody` (rod volume and mass, length from mass, spine bond, length-based mitosis, end-to-end division)
- [x] `ChainedMorphology`/`ChainedBody`, `BranchingMorphology`/`BranchingBody`
- [x] `CollisionsCapsular` (segment-segment), `CollisionsCompleteFixed` (mixed spheres/chains/rods), `PhysicalBondsRigid`, `RotationalDrag`
- [x] `StandardPhysics2D` / `TubularPhysics2D` (plane constraint)
- [x] `StressTest_Planktonic100thouCapsules` -> `models::fig10_rods`; study `fig10-spheres-vs-rods`
- [x] Tests: rod geometry, growth and division along the axis, rod collisions, 2D rod colony, chains and trees

## M5 - Intracellular dynamics (`intracellular.rs`, `triggers.rs`, `links.rs`, `expr.rs`, `sbml.rs`)

- [x] States (`State`, quantitative `Species`, `chemical` and `mass` states mirroring the cell)
- [x] `GillespieReactions` + `Gillespie` + `ComplexReaction`
- [x] `DifferentialGRNexp4j` (exp4j expressions -> `expr.rs` compiler, RK4 `OdeSolver`)
- [x] `BooleanGRN` + `BooleanNetwork` (synchronous, left-folded propositions)
- [x] `Reporter`, `BooleanReporter`
- [x] Links: `BindStateToBehaviourActivity`, `BindBehaviourActivityToState`, `StateStateLink` (delay), `StateIsExternalConcentration`, `SurfaceSensor`
- [x] Triggers: `CellularTrigger`, `PeriodicAction`, `TriggerManager` (static properties, delayed actions), all 9 conditions and 12 actions in `Library`
- [x] `SBMLModule`: SBML core reader + RK4 (no libSBML needed)
- [x] Tests: Gillespie decay and birth-death means, ODE closed forms, Boolean ring oscillator, age triggers adding/removing behaviours, links, compound/delayed/probabilistic actions, SBML conversion
- [-] `ReactionKineticGrowth`/`KineticReaction` and the hard-coded GRN/reporter classes (`CharlesGRN`, `GFP`, ...): not in Simbiotics' `Library`; write them as `differential_equations` / `gillespie` / `reporter` specs

## M6 - Motility, transfer, death, EPS (`motility.rs`, `transfer.rs`)

- [x] `RunTumble`, `Chemotaxis` (normal and sigmoidal), `RandomWalk`
- [x] `Conjugation`
- [x] `PressureDeath`
- [x] `EPSProduction` + `EPSParticle` (inert biomass excluded from division volume; EPS-EPS bonding)
- [x] `CellularProperties`
- [x] Tests: straight runs at F/gamma, random-walk spreading, chemotaxis up a gradient, plasmid spreading, pressure death, EPS secretion
- [-] `network.CellNetwork` (Library key `logic`): not ported; use states with `boolean_grn` and links. `synthetic.BandSensor`: model-specific, not in `Library`

## M7 - Measurement devices and exporters (`devices.rs`, `exporters.rs`, `schedules.rs`)

- [x] `MeanSquaredDisplacement`, `VelocityAutoCorrelation`, `RadialDistributonFunction`, `Spectrophotometer`, `BiofilmHeight`, `BondDetector`, `AggregateSize`
- [x] `Chemostat`, `Bactostat`, chemical source/sink/pool devices
- [x] `Sampler` with all `Library` samples (+ bonds, aggregates, biofilm height), `TimersExporter`, MSD/VAC/OD600/velocity/position/orientation/cell-chemical/grid exporters (CSV)
- [x] Schedules `ExportPeriodically`, `SaveAndExit`, `PipetteEvent`, `TemperatureSweep`
- [x] Tests: MSD = (B/k)^2 t through a sampler, OD vs density, chemostat flux, bactostat arrivals, aggregates/bonds/height/RDF, pipette + save-and-exit + CSV export
- [-] `FluidShearing`, `BouyancyPressure`, `HeightProfiler`, image/POV-Ray exporters, cameras

## M8 - Initial conditions and the Simbiotics JSON model loader (`initial.rs`, `simbiotics_json.rs`, `spec.rs`)

- [x] All 12 `Library` initial conditions, including geometry-snapshot CSVs (`initial_population_image`, rods paired) and microscopy CSVs
- [x] `JSONModelParser` + populators + `SelfComposingModel` -> `simbiotics_json::convert` (GUI model tree -> spec)
- [x] 22 of the 28 example models in `examples/models` load and run unchanged. Of the other six:
  * `9_sbml` and `sbml_example` need SBML files that are not shipped;
  * `load_colony` and `10_microscopy_loading` need CSV files that are not shipped;
  * `raf` and `form_basemodel` use classes that Java's loader also rejects.
- [x] Python: `World.from_json`, `load_world(path | dict)`, `SimbioticsProcess(model_file=...)`, composite `coaggregation`

---

## How each module was ported

1. Read the Java class and everything it calls, and write down the exact update rule.
2. Note the quirks (integer division, uniform vs Gaussian noise, ordering) and decide:
   reproduce them (the default), or fix them (only with a named constant or a documented reason).
3. Translate to plain-data Rust (enums for pluggable components, no globals).
   Behaviours run against committed state and return `Effect`s, which mirrors Java's run/apply split.
4. Port the matching `verification/VER_*` model as a Rust test with an analytic
   or Java-reference answer.
5. Accept the Java field names in the spec parser, so GUI models load unchanged.
6. Expose it to Python (`simbiotics-py`) and add a composite or study.
