//! # simbiotics-core
//!
//! A Rust port of the science/algorithm layer of **Simbiotics** (Naylor et
//! al., ACS Synth. Biol. 2017, 6, 1194-1210; Java source v1.1, GPLv3).
//! Visualisation, GUI and the distributed-socket runtime are intentionally
//! not ported; neighbour search is replaced by a grid (`spatial`), and
//! parallelism by `std::thread`.
//!
//! | Rust module | Java origin |
//! |---|---|
//! | `constants` | `core.engine.Constants` |
//! | `rng`, `vec3` | `cx3dp.utilities.Matrix`, `utils.maths.Maths` |
//! | `boundary` | `core.boundaries.*`, `library.boundaries.*`, `World.collideWithBoundary` |
//! | `geometry` | `plugs.base.Geometry`, `library.geometry.Sphere` |
//! | `spatial` | `cx3dp.spacialOrganisation` (replaced) |
//! | `forces` | `library.physics.forces.*`, `physics.systems.collisions.StandardCollisions` |
//! | `behaviour` | `plugs.base.CellSpecies`, `library.behaviour.metabolism.{ConstantGrowth, Mitosis}` |
//! | `world` | `core.model.World`, `core.scheduler.MultiThreadScheduler`, `physics.systems.physics.StandardPhysics` |
//! | `sampler` | `library.exporters.sampler.*` |
//! | `models` | `library.models.stresstests.*` (as data, not code) |

pub mod adhesion;
pub mod agent;
pub mod behaviour;
pub mod boundary;
pub mod capsule;
pub mod chemistry;
pub mod constants;
pub mod devices;
pub mod drag;
pub mod exporters;
pub mod expr;
pub mod forces;
pub mod geometry;
pub mod initial;
pub mod interactions;
pub mod intracellular;
pub mod json;
pub mod keys;
pub mod links;
pub mod mode;
pub mod models;
pub mod morphology;
pub mod motility;
pub mod overdamped;
pub mod rng;
pub mod rodfield;
pub mod sitebonds;
pub mod sampler;
pub mod sbml;
pub mod schedules;
pub mod simbiotics_json;
pub mod spatial;
pub mod spec;
pub mod transfer;
pub mod triggers;
pub mod vec3;
pub mod world;

pub use agent::{Agent, AgentKind, Bond, BondKind, Node, State};
pub use behaviour::{Behaviour, Species};
pub use boundary::{BoundaryKind, Bounds};
pub use chemistry::{ChemicalDef, DiffusionMode};
pub use forces::Force;
pub use json::Json;
pub use mode::{Dynamics, Mode};
pub use morphology::Morphology;
pub use sampler::Sampler;
pub use world::World;
