//! Port of `simbiotics.core.model.World`, the per-step pipeline of
//! `core.scheduler.MultiThreadScheduler.simulateAStep()` + `World.step()`,
//! and `library.physics.systems.physics.StandardPhysics`.
//!
//! ## Tables
//! `nodes` (physical spheres), `agents` (cells / EPS / solutes, each owning
//! nodes) and `bonds` (springs between nodes or to a surface) - see `agent.rs`.
//!
//! ## One step (same order as Java)
//! `simulateAStep`:
//! 1. **biology run**   - every agent's behaviours compute from committed state
//!    (writing only the agent's own futures and the field's future).
//! 2. **biology apply** - behaviours emit [`Effect`]s (growth, division, death,
//!    bonds, ...), which are committed; then states update and links apply.
//! 3. **diffusion**     - `StandardDiffusion.solve` on the extracellular field.
//! 4. **physics run**   - bonds update, then the force on every node is summed.
//! 5. **physics apply** - Verlet integration + `World.collideWithBoundary`;
//!    then intracellular and extracellular chemicals are committed.
//! 6. `world_time += TIME_STEP`.
//!
//! `World.step()` (after the scheduler step): delayed trigger actions, devices
//! (chemical sources/sinks/pools, measurement devices), schedules.
//!
//! ## Verlet as Simbiotics writes it
//! `x' = x + dt*v + dt^2*F/m`, `v' = (x' - x)/dt` (no 1/2 - the Java code).
//!
//! ## Parallelism and determinism
//! Physics is data-parallel over nodes (each node sums the forces from all
//! its contacts and bonds; pair forces are antisymmetric, so totals equal the
//! Java pairwise scheme). Diffusion is parallel over voxels. Biology runs
//! sequentially, as Java's basic scheduler does. All random numbers come from
//! streams keyed by (seed, step, id), so results do not depend on threads.

use std::time::Instant;

use crate::agent::{Agent, AgentKind, Bond, BondKind, BoundaryContact, Node, State};
use crate::behaviour::{Behaviour, Species};
use crate::boundary::{BoundaryKind, Bounds};
use crate::chemistry::{ChemicalDef, ChemicalInterface, DiffusionMode, Field};
use crate::constants::Constants;
use crate::forces::Force;
use crate::geometry::{volume_of_sphere, Sphere};
use crate::morphology::Morphology;
use crate::rng::{splitmix64, Rng};
use crate::spatial::SpatialGrid;
use crate::vec3::{self, V3, ZERO};

const TAG_PHYSICS: u64 = 0x5048_5953;
const TAG_BIOLOGY: u64 = 0x4249_4F4C;
const TAG_DIVIDE: u64 = 0x4449_5644;
const TAG_SPAWN: u64 = 0x5350_574E;
const TAG_SITEBOND: u64 = 0x5349_5445;

/// Something a behaviour asks the world to do in the apply phase.
#[derive(Clone, Debug)]
pub enum Effect {
    /// `changeMassByAmount` on the agent's body (parent node).
    ChangeMass(usize, f64),
    /// `Cell.divide()` with the Java random ratio.
    Divide(usize),
    /// `Cell.kill()`: release diffusable intracellular chemicals, remove.
    Kill(usize),
    /// Form a bond (cell-cell, cell-surface, ...).
    AddBond(Bond),
    /// Break every bond of an agent.
    BreakBonds(usize),
    /// Set a state's future value / activity.
    SetState {
        agent: usize,
        name: String,
        value: Option<f64>,
        active: Option<bool>,
    },
    /// Switch a behaviour on or off.
    SetBehaviourActive {
        agent: usize,
        id: String,
        active: bool,
    },
    /// Give an agent a new behaviour (gene transfer, triggers).
    AddBehaviour {
        agent: usize,
        behaviour: Behaviour,
    },
    RemoveBehaviour {
        agent: usize,
        id: String,
    },
    /// Spawn a new agent of a species next to a position.
    Spawn {
        species: usize,
        position: V3,
        parent: Option<usize>,
    },
    /// Change an agent's colour.
    SetColour(usize, [u8; 4]),
    /// `Geometry.applyForce(f)` from a behaviour: added to the node's force
    /// sum in this step's physics (`pressure` also counts it as pressure).
    Push {
        node: usize,
        force: V3,
        pressure: bool,
    },
    /// Add `delta` to a named per-agent property (interaction counters...).
    AddProperty {
        agent: usize,
        name: String,
        delta: f64,
    },
    /// Set a named per-agent property.
    SetProperty {
        agent: usize,
        name: String,
        value: f64,
    },
    /// Divide with a given daughter volume ratio (trigger action `divide`).
    DivideWithRatio(usize, f64),
    /// Point every node of an agent in a direction (`setDirection`).
    SetDirection {
        agent: usize,
        direction: V3,
    },
    /// Spawn an EPS particle (`EPSParticle.generateStandardEPS`).
    SpawnEps {
        position: V3,
        forms_bonds: bool,
    },
    /// Resize a cell to a volume (`SBMLModule.setAgent`).
    ResizeToVolume {
        agent: usize,
        volume: f64,
    },
    /// Queue delayed trigger actions (`TriggerManager.schedule`).
    Schedule(crate::triggers::Scheduled),
}

/// The mutable, per-agent buffers a behaviour may write during `run`.
pub struct Scratch {
    pub chem_future: Vec<f64>,
    pub states: Vec<State>,
    /// Effects to commit after every agent has run (Java `apply()`).
    pub fx: Vec<Effect>,
    /// Cell-cell bonds formed this step TOWARDS each agent (index = agent)
    /// by agents that ran before it. Java's `CellAdhesion` increments the
    /// partner's counter as soon as a bond forms, so later cells already see
    /// it in `hasMaxCellBonds()`; carried from agent to agent like `fx`.
    /// Empty outside the biology pass (treated as all zero).
    pub cell_bonds_to: Vec<i64>,
}

/// Read-only view of the world handed to behaviours during `run`.
pub struct Ctx<'a> {
    pub dt: f64,
    pub time: f64,
    pub step: u64,
    pub seed: u64,
    pub constants: &'a Constants,
    pub bounds: &'a Bounds,
    pub nodes: &'a [Node],
    pub agents: &'a [Agent],
    pub bonds: &'a [Bond],
    pub species: &'a [Species],
    pub chemicals: &'a [ChemicalDef],
    pub interactions: &'a crate::interactions::Interactions,
    pub surfaces: &'a [[Option<String>; 2]; 3],
    pub triggers: &'a crate::triggers::TriggerSet,
    nbr_start: &'a [u32],
    nbr_idx: &'a [u32],
    bond_start: &'a [u32],
    bond_idx: &'a [u32],
}

impl<'a> Ctx<'a> {
    /// `Geometry.getContactingGeometries()`: nodes overlapping `node`.
    pub fn contacts(&self, node: usize) -> impl Iterator<Item = usize> + '_ {
        let (s, e) = if node + 1 < self.nbr_start.len() {
            (
                self.nbr_start[node] as usize,
                self.nbr_start[node + 1] as usize,
            )
        } else {
            (0, 0)
        };
        let me = &self.nodes[node];
        self.nbr_idx[s..e]
            .iter()
            .map(|&j| j as usize)
            .filter(move |&j| {
                let o = &self.nodes[j];
                let d = vec3::norm(
                    self.bounds
                        .shortest_vector(me.body.position, o.body.position),
                );
                d < me.body.radius() + o.body.radius()
            })
    }
    /// Nodes within `range` of `node` (neighbour-list superset filtered).
    pub fn neighbours(&self, node: usize) -> impl Iterator<Item = usize> + '_ {
        let (s, e) = if node + 1 < self.nbr_start.len() {
            (
                self.nbr_start[node] as usize,
                self.nbr_start[node + 1] as usize,
            )
        } else {
            (0, 0)
        };
        self.nbr_idx[s..e].iter().map(|&j| j as usize)
    }
    pub fn bonds_of(&self, node: usize) -> impl Iterator<Item = &Bond> + '_ {
        let (s, e) = if node + 1 < self.bond_start.len() {
            (
                self.bond_start[node] as usize,
                self.bond_start[node + 1] as usize,
            )
        } else {
            (0, 0)
        };
        self.bond_idx[s..e]
            .iter()
            .map(move |&b| &self.bonds[b as usize])
    }
    pub fn have_bonded(&self, a: usize, b: usize) -> bool {
        self.bonds_of(a)
            .any(|bd| bd.involves(a as u32) && bd.involves(b as u32))
    }
    /// `Mitosis.run` division test.
    pub fn ready_to_divide(&self, agent: usize) -> bool {
        let ag = &self.agents[agent];
        let sp = &self.species[ag.species as usize];
        crate::morphology::ready_to_divide(&sp.morphology, ag, self.nodes)
    }
    /// `getVolumeOfActiveBiomass()`: capsule volume for rods, else the
    /// parent sphere (Java chained/branching bodies report the parent only).
    pub fn volume_of(&self, agent: usize) -> f64 {
        crate::morphology::volume(&self.agents[agent], self.nodes)
    }
    pub fn mass_of(&self, agent: usize) -> f64 {
        crate::morphology::mass(&self.agents[agent], self.nodes)
    }
    pub fn surface_area_of(&self, agent: usize) -> f64 {
        crate::morphology::surface_area(&self.agents[agent], self.nodes)
    }
    /// Summed contact-force magnitude on the agent's nodes last step
    /// (`Geometry.getPressure`).
    pub fn pressure_of(&self, agent: usize) -> f64 {
        self.agents[agent]
            .nodes
            .iter()
            .map(|&n| self.nodes[n as usize].body.pressure)
            .sum()
    }
    /// Position of the agent's parent node.
    pub fn position_of(&self, agent: usize) -> V3 {
        self.nodes[self.agents[agent].parent()].body.position
    }
    /// Distinct agents with a node overlapping one of `agent`'s nodes.
    pub fn touching_agents(&self, agent: usize) -> Vec<usize> {
        let mut v: Vec<usize> = Vec::new();
        for &n in &self.agents[agent].nodes {
            for o in self.contacts(n as usize) {
                let oa = self.nodes[o].agent as usize;
                if oa != agent && !v.contains(&oa) {
                    v.push(oa);
                }
            }
        }
        v
    }
    /// Number of bonds on the agent's nodes (`interactions` property).
    pub fn bond_count(&self, agent: usize) -> usize {
        let mut c = 0;
        for &n in &self.agents[agent].nodes {
            for b in self.bonds_of(n as usize) {
                if !matches!(b.kind, BondKind::Spine | BondKind::Branch) {
                    c += 1;
                }
            }
        }
        c
    }
    /// Has any of the agent's nodes touched a boundary face this step?
    pub fn touched_surface(&self, agent: usize) -> Option<(u8, u8)> {
        self.agents[agent].nodes.iter().find_map(|&n| {
            self.nodes[n as usize]
                .boundary
                .as_ref()
                .map(|b| (b.axis, b.face))
        })
    }
}

pub struct World {
    pub constants: Constants,
    pub bounds: Bounds,
    /// Surface property ("structures" binding sites) per boundary face.
    pub surfaces: [[Option<String>; 2]; 3],
    /// Named surface properties (`surface_properties`: id -> structures).
    pub surface_properties: Vec<(String, String)>,
    pub forces: Vec<Force>,
    pub species: Vec<Species>,
    pub chemicals: Vec<ChemicalDef>,
    pub field: Option<Field>,
    pub diffusion: (DiffusionMode, u32),
    pub chemical_interfaces: Vec<ChemicalInterface>,
    pub interactions: crate::interactions::Interactions,
    pub devices: Vec<crate::devices::Installed>,
    pub exporters: Vec<crate::exporters::Exporter>,
    pub schedules: Vec<crate::schedules::Schedule>,
    /// Named cells (`initial_cell_position.cell_name`) -> agent id.
    pub named_cells: Vec<(String, u64)>,
    /// Where exporters write their CSV files (None = keep in memory only).
    pub output_dir: Option<std::path::PathBuf>,
    /// Set by `save_and_exit`; `run_until`/`run_steps` stop.
    pub finished: bool,
    devices_ready: bool,
    pub triggers: crate::triggers::TriggerSet,
    pub nodes: Vec<Node>,
    pub agents: Vec<Agent>,
    pub bonds: Vec<Bond>,
    pub time: f64,
    pub step_count: u64,
    pub seed: u64,
    pub threads: usize,
    /// Temperature (K), used by temperature-dependent models and schedules.
    pub temperature: f64,
    /// Model mode (`"mode"` in the spec): Java base or the updated physics.
    pub mode: crate::mode::Mode,
    /// Updated mode: viscosity, temperature, rod drag, buoyancy.
    pub dynamics: Option<crate::mode::Dynamics>,
    /// Non-fatal notes from building the model (e.g. overridden mode defaults).
    pub warnings: Vec<String>,
    next_node_id: u64,
    next_agent_id: u64,
    /// Species of the agent whose body is being built (see `new_node`).
    pub(crate) pending_species: u16,
    /// Set once any agent gained a behaviour at runtime (gene transfer, triggers).
    pub(crate) dynamic_behaviours: bool,
    next_bond_id: u64,
    setup_rng: Rng,
    grid: SpatialGrid,
    scratch_force: Vec<V3>,
    scratch_pressure: Vec<f64>,
    /// The `brownian` part of each node's force this step, kept apart so
    /// `rod_drag_anisotropy` can scale it across a rod's axis.
    scratch_brownian: Vec<V3>,
    /// Forces applied by behaviours this step, keyed by node id.
    pending_push: Vec<(u64, V3, bool)>,
    /// Wall-clock nanoseconds spent inside `step()` (the `ExecutionTime` sample).
    pub exec_ns: u128,
    /// Neighbour candidates examined in the last step (performance metric).
    pub last_pair_checks: u64,
    /// Number of neighbour-list rebuilds so far (performance metric).
    pub grid_rebuilds: u64,
    /// Counters for devices (`BondDetector`), births, deaths.
    pub bonds_formed: u64,
    pub bonds_broken: u64,
    pub births: u64,
    pub deaths: u64,
    grid_valid: bool,
    /// `rod_harmonic_adhesion`: cached rod pairs (agent indices, a < b)
    /// within `range + skin`, the rod ends and radius of every agent when
    /// the list was built (None = not a living rod), and whether the cell
    /// set has changed since.
    rod_field_pairs: Vec<(u32, u32)>,
    rod_field_ref: Vec<Option<(V3, V3, f64)>>,
    rod_field_valid: bool,
    /// Number of times the rod pair list was rebuilt (diagnostics).
    pub rod_field_builds: u64,
    /// `site_adhesion`: live site-to-site bonds, their keys (one bond per
    /// pair of sites), and counters.
    pub site_bonds: Vec<crate::sitebonds::SiteBond>,
    pub site_bond_keys: std::collections::HashSet<crate::sitebonds::SiteKey>,
    pub site_bonds_formed: u64,
    pub site_bonds_broken: u64,
    grid_cutoff: f64,
    grid_ref_positions: Vec<V3>,
    nbr_start: Vec<u32>,
    nbr_idx: Vec<u32>,
    /// node -> bonds, CSR (empty when there are no bonds).
    bond_start: Vec<u32>,
    bond_idx: Vec<u32>,
    /// Number of bonds covered by the CSR (later ones are appended).
    bonds_csr_len: usize,
    /// The CSR must be rebuilt (bonds removed or node indices changed).
    pub(crate) bonds_dirty: bool,
}

impl World {
    /// `Model.defineWorldSize(x, y, z)` with default solid walls.
    pub fn new(size: [f64; 3], seed: u64) -> Self {
        World {
            constants: Constants::default(),
            bounds: Bounds::centred(size),
            surfaces: Default::default(),
            surface_properties: Vec::new(),
            forces: Vec::new(),
            species: Vec::new(),
            chemicals: Vec::new(),
            field: None,
            diffusion: (DiffusionMode::Static, 0),
            chemical_interfaces: Vec::new(),
            interactions: Default::default(),
            devices: Vec::new(),
            exporters: Vec::new(),
            schedules: Vec::new(),
            named_cells: Vec::new(),
            output_dir: None,
            finished: false,
            devices_ready: false,
            triggers: Default::default(),
            nodes: Vec::new(),
            agents: Vec::new(),
            bonds: Vec::new(),
            time: 0.0,
            step_count: 0,
            seed,
            threads: std::thread::available_parallelism()
                .map(|n| n.get())
                .unwrap_or(1),
            temperature: 298.15,
            mode: crate::mode::Mode::Base,
            dynamics: None,
            warnings: Vec::new(),
            next_node_id: 0,
            next_agent_id: 0,
            pending_species: 0,
            dynamic_behaviours: false,
            next_bond_id: 0,
            setup_rng: Rng::new(splitmix64(seed ^ 0x5E70)),
            grid: SpatialGrid::new(),
            scratch_force: Vec::new(),
            scratch_pressure: Vec::new(),
            scratch_brownian: Vec::new(),
            pending_push: Vec::new(),
            exec_ns: 0,
            last_pair_checks: 0,
            grid_rebuilds: 0,
            bonds_formed: 0,
            bonds_broken: 0,
            births: 0,
            deaths: 0,
            grid_valid: false,
            rod_field_pairs: Vec::new(),
            rod_field_ref: Vec::new(),
            rod_field_valid: false,
            rod_field_builds: 0,
            site_bonds: Vec::new(),
            site_bond_keys: Default::default(),
            site_bonds_formed: 0,
            site_bonds_broken: 0,
            grid_cutoff: 0.0,
            grid_ref_positions: Vec::new(),
            nbr_start: Vec::new(),
            nbr_idx: Vec::new(),
            bond_start: Vec::new(),
            bond_idx: Vec::new(),
            bonds_csr_len: 0,
            bonds_dirty: true,
        }
    }

    // ------------------------------------------------------------------
    // Model building (the Java `Model.build()` vocabulary)
    // ------------------------------------------------------------------

    pub fn define_constant(&mut self, name: &str, value: f64) {
        self.constants.define(name, value);
    }

    /// `World.installBoundary(axis, face, kind)`. `face`: 0 = MIN, 1 = MAX.
    pub fn set_boundary(&mut self, axis: usize, face: usize, kind: BoundaryKind) {
        self.bounds.kinds[axis][face] = kind;
    }

    /// Attach an `AdhesiveProperty("site_a AND site_b")` to a boundary face.
    pub fn set_surface(&mut self, axis: usize, face: usize, structures: &str) {
        self.surfaces[axis][face] = Some(structures.to_string());
    }

    pub fn add_force(&mut self, force: Force) {
        self.forces.push(force);
    }

    pub fn add_species(&mut self, species: Species) -> usize {
        self.species.push(species);
        self.species.len() - 1
    }

    pub fn species_index(&self, name: &str) -> Option<usize> {
        self.species.iter().position(|s| s.name == name)
    }

    /// `defineChemicalSpecies(new Chemical(...))`. Returns the chemical index.
    pub fn add_chemical(&mut self, def: ChemicalDef) -> usize {
        if let Some(i) = self.chemical_index(&def.name) {
            self.chemicals[i] = def;
            return i;
        }
        self.chemicals.push(def);
        if let Some(f) = self.field.as_mut() {
            f.add_chemical();
        }
        for a in self.agents.iter_mut() {
            a.chem.push(0.0);
            a.chem_future.push(0.0);
        }
        self.chemicals.len() - 1
    }

    pub fn chemical_index(&self, name: &str) -> Option<usize> {
        self.chemicals.iter().position(|c| c.name == name)
    }

    /// `defineDiffusion(new StandardDiffusion(depth))` / `StaticField(depth)`.
    pub fn set_diffusion(&mut self, mode: DiffusionMode, depth: u32) {
        self.diffusion = (mode, depth);
        let mut f = Field::new(
            self.bounds.min,
            self.bounds.max,
            depth,
            self.chemicals.len(),
            mode,
        );
        if let Some(old) = self.field.take() {
            if old.depth == depth {
                f.quantity = old.quantity;
                f.future = old.future;
            }
        }
        self.field = Some(f);
    }

    fn ensure_field(&mut self) -> &mut Field {
        if self.field.is_none() {
            let (m, d) = self.diffusion;
            self.field = Some(Field::new(
                self.bounds.min,
                self.bounds.max,
                d,
                self.chemicals.len(),
                m,
            ));
        }
        self.field.as_mut().unwrap()
    }

    /// Initial conditions on the extracellular field (applied immediately).
    pub fn set_extracellular_quantity(&mut self, chem: usize, position: Option<V3>, q: f64) {
        let f = self.ensure_field();
        match position {
            Some(p) => f.set_quantity(chem, p, q),
            None => f.set_quantity_everywhere(chem, q),
        }
        f.commit();
    }
    pub fn set_extracellular_concentration(&mut self, chem: usize, position: Option<V3>, c: f64) {
        let f = self.ensure_field();
        match position {
            Some(p) => f.set_concentration(chem, p, c),
            None => f.set_concentration_everywhere(chem, c),
        }
        f.commit();
    }

    pub fn add_chemical_interface(&mut self, ci: ChemicalInterface) {
        self.ensure_field();
        self.chemical_interfaces.push(ci);
    }

    pub fn mass_prefactor(&self) -> f64 {
        self.constants
            .try_get("PORT_SPHERE_MASS_PREFACTOR")
            .unwrap_or(4.0 / 3.0)
    }

    pub(crate) fn new_node(&mut self, agent: u32, body: Sphere) -> u32 {
        let id = self.next_node_id;
        self.next_node_id += 1;
        let species = if (agent as usize) < self.agents.len() {
            self.agents[agent as usize].species
        } else {
            self.pending_species
        };
        self.nodes.push(Node {
            id,
            agent,
            species,
            multi: false,
            body,
            boundary: None,
            geometric: true,
            direction: [1.0, 0.0, 0.0],
            wrapped: [0; 3],
            escaped: false,
            crossed: 0,
        });
        self.grid_valid = false;
        self.rod_field_valid = false;
        (self.nodes.len() - 1) as u32
    }

    /// A random unit vector (in the 2D plane if the physics is 2D), from
    /// the setup stream.
    pub fn random_orientation(&mut self) -> V3 {
        let mut u = self.setup_rng.random_unit_vector();
        if let Some(a) = self.constants.try_get("PORT_2D_AXIS") {
            u[a as usize] = 0.0;
            u = vec3::normalize(u);
        }
        u
    }

    /// The species used for secreted EPS (created on first use):
    /// `EPS_DEFAULT_DIAMETER` spheres, kind `eps`.
    pub fn eps_species(&mut self, forms_bonds: bool) -> usize {
        let name = if forms_bonds { "eps_bonding" } else { "eps" };
        if let Some(i) = self.species_index(name) {
            return i;
        }
        let mut sp = Species::sphere(name, self.constants.get("EPS_DEFAULT_DIAMETER"));
        sp.kind = AgentKind::Eps;
        sp.colour = [136, 220, 98, 150];
        if forms_bonds {
            sp.behaviours.push(Behaviour::new(
                "eps_adhere",
                crate::behaviour::Kind::EpsAdhere,
            ));
        }
        self.add_species(sp)
    }

    pub(crate) fn new_bond_id(&mut self) -> u64 {
        let id = self.next_bond_id;
        self.next_bond_id += 1;
        id
    }

    /// `World.spawnCell(type, position)` - build the body from the species'
    /// morphology and install behaviours/states/links/chemicals.
    pub fn spawn_at(&mut self, species: usize, position: V3) -> u64 {
        let idx = self.spawn_agent(species, position, None);
        self.agents[idx].id
    }

    /// Spawn and return the agent's index (orientation for rods).
    pub fn spawn_agent_public(
        &mut self,
        species: usize,
        position: V3,
        orientation: Option<V3>,
    ) -> usize {
        self.spawn_agent(species, position, orientation)
    }

    pub(crate) fn spawn_agent(
        &mut self,
        species: usize,
        position: V3,
        orientation: Option<V3>,
    ) -> usize {
        let sp = self.species[species].clone();
        let id = self.next_agent_id;
        self.next_agent_id += 1;
        let agent_idx = self.agents.len() as u32;
        let mut rng = Rng::stream(self.seed ^ TAG_SPAWN, self.step_count, id);
        let prefactor = self.mass_prefactor();
        self.pending_species = species as u16;
        let built = crate::morphology::build_body(
            self,
            &sp,
            agent_idx,
            position,
            orientation,
            prefactor,
            &mut rng,
        );
        let nodes = built.nodes;
        for b in built.bonds {
            self.push_bond(b);
        }
        let multi = nodes.len() > 1;
        for &n in &nodes {
            self.nodes[n as usize].multi = multi;
        }
        let nchem = self.chemicals.len();
        let mut chem = vec![0.0; nchem];
        for &(c, q) in &sp.initial_chem {
            if c < nchem {
                chem[c] = q;
            }
        }
        let mut agent = Agent {
            id,
            species: species as u16,
            kind: sp.kind,
            nodes,
            behaviours: sp.behaviours.clone(),
            states: sp.states.clone(),
            links: sp.links.clone(),
            chem_future: chem.clone(),
            chem,
            sites: sp.sites.clone(),
            creation_time: self.time,
            alive: true,
            colour: sp.colour,
            properties: Vec::new(),
            rod: built.rod,
        };
        for b in sp.behaviours.iter() {
            b.install(&mut agent, &self.chemicals);
        }
        crate::links::sync_chemical_states(&mut agent, &self.chemicals);
        self.agents.push(agent);
        self.agents.len() - 1
    }

    /// `definePopulation(species, n)` -> `World.generateRandomFreePosition()`:
    /// uniform in the box shrunk by `SPAWN_BOUNDARY_MARGIN`, retrying while a
    /// centre lies within `SPACE_BETWEEN_CELLS` of an existing node.
    pub fn populate(&mut self, species: usize, n: usize) {
        let margin = self.constants.get("SPAWN_BOUNDARY_MARGIN");
        let lo = [
            self.bounds.min[0] + margin,
            self.bounds.min[1] + margin,
            self.bounds.min[2] + margin,
        ];
        let hi = [
            self.bounds.max[0] - margin,
            self.bounds.max[1] - margin,
            self.bounds.max[2] - margin,
        ];
        self.populate_in(species, n, lo, hi);
    }

    /// `InitialPopulationInArea`: same rule restricted to a box.
    pub fn populate_in(&mut self, species: usize, n: usize, lo: V3, hi: V3) {
        let spacing = self.constants.get("SPACE_BETWEEN_CELLS");
        let flat = self.constants.try_get("PORT_2D_AXIS").map(|a| a as usize);
        let bin = spacing.max(1e-9);
        let key = |p: V3| -> (i64, i64, i64) {
            (
                (p[0] / bin).floor() as i64,
                (p[1] / bin).floor() as i64,
                (p[2] / bin).floor() as i64,
            )
        };
        let mut occ: std::collections::HashMap<(i64, i64, i64), Vec<V3>> =
            std::collections::HashMap::new();
        for nd in &self.nodes {
            occ.entry(key(nd.body.position))
                .or_default()
                .push(nd.body.position);
        }
        let mut placed = 0;
        let mut attempts: u64 = 0;
        let max_attempts = 1000 * n as u64 + 1000;
        while placed < n {
            attempts += 1;
            assert!(
                attempts < max_attempts,
                "populate: could not place {n} cells with spacing {spacing}"
            );
            let mut p = [
                lo[0] + (hi[0] - lo[0]) * self.setup_rng.next_f64(),
                lo[1] + (hi[1] - lo[1]) * self.setup_rng.next_f64(),
                lo[2] + (hi[2] - lo[2]) * self.setup_rng.next_f64(),
            ];
            if let Some(a) = flat {
                p[a] = self.constants.try_get("PORT_2D_PLANE").unwrap_or(0.0);
            }
            let (kx, ky, kz) = key(p);
            let mut clash = false;
            'outer: for dx in -1..=1 {
                for dy in -1..=1 {
                    for dz in -1..=1 {
                        if let Some(v) = occ.get(&(kx + dx, ky + dy, kz + dz)) {
                            if v.iter().any(|q| vec3::norm(vec3::sub(p, *q)) < spacing) {
                                clash = true;
                                break 'outer;
                            }
                        }
                    }
                }
            }
            if clash {
                continue;
            }
            occ.entry((kx, ky, kz)).or_default().push(p);
            // Java's SpeciesSpawner has the random rotation commented out, so
            // extended bodies spawn along +x unless PORT_RANDOM_ORIENTATION=1.
            let random = self
                .constants
                .try_get("PORT_RANDOM_ORIENTATION")
                .unwrap_or(0.0)
                != 0.0;
            let orient = if self.species[species].morphology.is_extended() && random {
                let mut u = self.setup_rng.random_unit_vector();
                if let Some(a) = flat {
                    u[a] = 0.0;
                    u = vec3::normalize(u);
                }
                Some(u)
            } else {
                None
            };
            self.spawn_agent(species, p, orient);
            placed += 1;
        }
    }

    // ------------------------------------------------------------------
    // Simulation
    // ------------------------------------------------------------------

    pub fn dt(&self) -> f64 {
        self.constants.time_step()
    }

    /// One Simbiotics iteration: `scheduler.simulateOneStep(); world.step();`.
    pub fn step(&mut self) {
        let t0 = Instant::now();
        if !self.devices_ready {
            // `Device.init(model)` before the first step
            let mut devices = std::mem::take(&mut self.devices);
            for d in devices.iter_mut() {
                d.device.init(self);
            }
            self.devices = devices;
            self.devices_ready = true;
        }
        let has_biology = self.has_biology();
        let needs_contacts = self.forces.iter().any(|f| f.needs_neighbours())
            || (has_biology
                && self.agents.iter().any(|a| {
                    a.behaviours
                        .iter()
                        .any(|b| b.is_active() && b.needs_contacts())
                }));
        if needs_contacts && !self.nodes.is_empty() {
            self.ensure_grid();
        }
        self.rebuild_node_bonds();
        if has_biology {
            self.biology();
        }
        let dt = self.dt();
        let threads = self.threads;
        if let Some(f) = self.field.as_mut() {
            f.solve(&self.chemicals, dt, threads);
        }
        self.physics();
        // applyChangesOnChemicals (intracellular) + diffusion node applyCalculations
        for a in self
            .agents
            .iter_mut()
            .filter(|_| !self.chemicals.is_empty())
        {
            for (q, f) in a.chem.iter_mut().zip(a.chem_future.iter_mut()) {
                if *f < 0.0 {
                    *f = 0.0;
                }
                *q = *f;
            }
        }
        if let Some(f) = self.field.as_mut() {
            f.commit();
        }
        self.time += dt;
        self.step_count += 1;
        self.world_step();
        self.exec_ns += t0.elapsed().as_nanos();
    }

    /// `World.step()`: triggers, devices, chemical interfaces, schedules.
    fn world_step(&mut self) {
        crate::triggers::run_scheduled(self);
        let dt = self.dt();
        if let Some(f) = self.field.as_mut() {
            for ci in &self.chemical_interfaces {
                ci.run(f, dt);
            }
        }
        let mut devices = std::mem::take(&mut self.devices);
        for d in devices.iter_mut().filter(|d| d.active) {
            d.device.run(self);
        }
        self.devices = devices;
        let mut exporters = std::mem::take(&mut self.exporters);
        for e in exporters.iter_mut() {
            e.maybe_record(self);
        }
        self.exporters = exporters;
        let mut schedules = std::mem::take(&mut self.schedules);
        for s in schedules.iter_mut() {
            s.run(self);
        }
        self.schedules = schedules;
    }

    pub fn run_steps(&mut self, n: u64) {
        for _ in 0..n {
            if self.finished {
                return;
            }
            self.step();
        }
    }

    /// Advance until `world time >= t_end` (or a `save_and_exit` fires).
    pub fn run_until(&mut self, t_end: f64) {
        let dt = self.dt();
        while self.time + 0.5 * dt < t_end && !self.finished {
            self.step();
        }
    }

    /// Agent index of a named cell.
    /// Set the `constant_growth` rate (mass/s) of a species, or of every
    /// species with `None`: the species template (future cells) and every
    /// living cell. Returns how many behaviours changed. Lets another process
    /// drive growth at run time.
    pub fn set_growth_rate(&mut self, species: Option<usize>, rate: f64) -> usize {
        self.set_rate(species, rate, false)
    }

    /// Set the `random_death` rate (1/s) of a species, or of every species
    /// with `None`, for living and future cells. Returns how many changed.
    pub fn set_death_rate(&mut self, species: Option<usize>, rate: f64) -> usize {
        self.set_rate(species, rate, true)
    }

    /// Set the `eps_secretion` rate (inert volume per second) of individual
    /// living cells, by agent id, and lift their secretion cap so an external
    /// model (e.g. a whole-cell model computing EPS synthesis) stays in
    /// control. Unknown or dead ids are skipped; returns how many changed.
    /// Set the `cell_adhesion` `local_factor` of individual living cells.
    ///
    /// `local_factor` multiplies the bonding rate in `run_adhesion`, so this is
    /// the hook for making stickiness depend on something a model outside
    /// Simbiotics computes - local nutrient, starvation, EPS, cell age.
    /// Returns how many behaviours changed.
    pub fn set_cell_adhesion_factors(&mut self, ids: &[u64], factors: &[f64]) -> usize {
        let mut n = 0;
        for (&id, &factor) in ids.iter().zip(factors) {
            if let Some(a) = self.agent_by_id(id) {
                for b in self.agents[a].behaviours.iter_mut() {
                    if let crate::behaviour::Kind::CellAdhesion(x) = &mut b.kind {
                        x.local_factor = factor;
                        n += 1;
                    }
                }
            }
        }
        n
    }
    /// Set the `eps_level` of individual living cells: the EPS amplitude the
    /// `eps_adhesion` force uses for that cell. Daughters inherit it at
    /// division. Returns how many cells changed.
    pub fn set_cell_eps_levels(&mut self, ids: &[u64], levels: &[f64]) -> usize {
        let mut n = 0;
        for (&id, &level) in ids.iter().zip(levels) {
            if let Some(a) = self.agent_by_id(id) {
                self.agents[a].set_property("eps_level", level);
                n += 1;
            }
        }
        n
    }
    pub fn set_cell_eps_rates(&mut self, ids: &[u64], rates: &[f64]) -> usize {
        let mut n = 0;
        for (&id, &rate) in ids.iter().zip(rates) {
            if let Some(a) = self.agent_by_id(id) {
                for b in self.agents[a].behaviours.iter_mut() {
                    if let crate::behaviour::Kind::EpsSecretion(e) = &mut b.kind {
                        e.growth_rate = rate;
                        e.deviation = 0.0;
                        e.max_secretions = i64::MAX;
                        n += 1;
                    }
                }
            }
        }
        n
    }

    /// The `constant_growth` rate (mass per second) of each living cell, in
    /// the same order as the other per-cell readouts; 0 for a cell with no
    /// `constant_growth` behaviour. A specific-mode rate is reported as
    /// mu * mass (its rate this step, without the deviation noise).
    pub fn cell_growth_rates(&self) -> Vec<f64> {
        (0..self.agents.len())
            .filter(|&i| self.agents[i].alive && self.agents[i].kind == AgentKind::Cell)
            .map(|i| {
                self.agents[i]
                    .behaviours
                    .iter()
                    .find_map(|b| match &b.kind {
                        crate::behaviour::Kind::ConstantGrowth { rate, specific, .. } => Some(
                            if *specific {
                                *rate * crate::morphology::mass(&self.agents[i], &self.nodes)
                            } else {
                                *rate
                            },
                        ),
                        _ => None,
                    })
                    .unwrap_or(0.0)
            })
            .collect()
    }

    /// Set the `secretor` rate of individual living cells for one chemical,
    /// by agent id. Returns how many behaviours changed.
    pub fn set_cell_secretion_rates(&mut self, ids: &[u64], rates: &[f64], chem: usize) -> usize {
        let mut n = 0;
        for (&id, &rate) in ids.iter().zip(rates) {
            if let Some(a) = self.agent_by_id(id) {
                for b in self.agents[a].behaviours.iter_mut() {
                    if let crate::behaviour::Kind::Secretor { chem: c, rate: r } = &mut b.kind {
                        if *c == chem {
                            *r = rate;
                            n += 1;
                        }
                    }
                }
            }
        }
        n
    }

    /// Number of live EPS particles.
    pub fn eps_count(&self) -> usize {
        self.agents
            .iter()
            .filter(|a| a.alive && a.kind == AgentKind::Eps)
            .count()
    }

    /// Positions of live EPS particles.
    pub fn eps_positions(&self) -> Vec<V3> {
        (0..self.agents.len())
            .filter(|&i| self.agents[i].alive && self.agents[i].kind == AgentKind::Eps)
            .map(|i| self.agent_position(i))
            .collect()
    }

    /// Set the `constant_growth` rate (mass per second) of individual living
    /// cells, by agent id. Daughters inherit their parent's rate at division,
    /// so a per-cell controller (e.g. a Monod nutrient process) should set the
    /// rates again every update. Unknown or dead ids are skipped; returns how
    /// many behaviours changed.
    pub fn set_cell_growth_rates(&mut self, ids: &[u64], rates: &[f64]) -> usize {
        let mut n = 0;
        for (&id, &rate) in ids.iter().zip(rates) {
            if let Some(a) = self.agent_by_id(id) {
                for b in self.agents[a].behaviours.iter_mut() {
                    if let crate::behaviour::Kind::ConstantGrowth { rate: r, specific, .. } = &mut b.kind {
                        *r = rate;
                        *specific = false;
                        n += 1;
                    }
                }
            }
        }
        n
    }

    /// Set a specific growth rate mu (1/s) on individual living cells, by
    /// agent id: their `constant_growth` switches to specific mode, adding
    /// dt * mu * mass per step. Daughters inherit mu, which stays right for
    /// them (mu is intensive), unlike an absolute rate. Returns how many
    /// behaviours changed.
    pub fn set_cell_specific_growth_rates(&mut self, ids: &[u64], mus: &[f64]) -> usize {
        let mut n = 0;
        for (&id, &mu) in ids.iter().zip(mus) {
            if let Some(a) = self.agent_by_id(id) {
                for b in self.agents[a].behaviours.iter_mut() {
                    if let crate::behaviour::Kind::ConstantGrowth { rate, specific, .. } = &mut b.kind {
                        *rate = mu;
                        *specific = true;
                        n += 1;
                    }
                }
            }
        }
        n
    }

    fn set_rate(&mut self, species: Option<usize>, rate: f64, death: bool) -> usize {
        let mut n = 0;
        let mut set = |b: &mut Behaviour| {
            match &mut b.kind {
                crate::behaviour::Kind::ConstantGrowth { rate: r, specific, .. } if !death => {
                    *r = rate;
                    *specific = false;
                    n += 1;
                }
                crate::behaviour::Kind::RandomDeath { rate: r } if death => {
                    *r = rate;
                    n += 1;
                }
                _ => {}
            }
        };
        for (i, sp) in self.species.iter_mut().enumerate() {
            if species.is_none_or(|s| s == i) {
                sp.behaviours.iter_mut().for_each(&mut set);
            }
        }
        for a in self.agents.iter_mut() {
            if species.is_none_or(|s| s == a.species as usize) {
                a.behaviours.iter_mut().for_each(&mut set);
            }
        }
        n
    }

    pub fn named_cell(&self, name: &str) -> Option<usize> {
        let id = self.named_cells.iter().find(|x| x.0 == name)?.1;
        self.agent_by_id(id)
    }

    /// Agent index by agent id (alive agents only).
    pub fn agent_by_id(&self, id: u64) -> Option<usize> {
        // agents are kept in id order except after compaction/divisions,
        // so try a binary search first and fall back to a scan
        if let Ok(i) = self.agents.binary_search_by_key(&id, |a| a.id) {
            if self.agents[i].alive {
                return Some(i);
            }
        }
        self.agents.iter().position(|a| a.id == id && a.alive)
    }

    /// Reading of the named measurement device (`automate()`).
    pub fn measure_device(&mut self, id: &str) -> f64 {
        let Some(k) = self.devices.iter().position(|d| d.id == id) else {
            return 0.0;
        };
        let mut d = self.devices[k].device.clone();
        if !self.devices_ready {
            d.init(self);
        }
        let v = d.measure(self);
        self.devices[k].device = d;
        v
    }

    /// `World.finishExporters`: write every exporter to `output_dir`.
    pub fn export_all(&mut self) {
        if let Some(dir) = self.output_dir.clone() {
            let _ = std::fs::create_dir_all(&dir);
            for e in &self.exporters {
                let _ = e.write(&dir);
            }
        }
    }

    /// Run `f` with a context and the agent's own buffers, as if inside its
    /// `run` (used by samples that evaluate conditions).
    pub fn with_agent_ctx<R>(
        &mut self,
        i: usize,
        f: impl FnOnce(&Ctx, &Scratch, &Option<Field>) -> R,
    ) -> R {
        let scratch = Scratch {
            chem_future: std::mem::take(&mut self.agents[i].chem_future),
            states: std::mem::take(&mut self.agents[i].states),
            fx: Vec::new(),
            cell_bonds_to: Vec::new(),
        };
        let field = self.field.take();
        let r = {
            let ctx = self.ctx();
            f(&ctx, &scratch, &field)
        };
        self.field = field;
        self.agents[i].chem_future = scratch.chem_future;
        self.agents[i].states = scratch.states;
        r
    }

    /// Does any agent possibly have behaviours or links to run?
    fn has_biology(&self) -> bool {
        self.dynamic_behaviours
            || self
                .species
                .iter()
                .any(|s| !s.behaviours.is_empty() || !s.links.is_empty() || !s.states.is_empty())
    }

    pub(crate) fn ctx(&self) -> Ctx<'_> {
        Ctx {
            dt: self.dt(),
            time: self.time,
            step: self.step_count,
            seed: self.seed,
            constants: &self.constants,
            bounds: &self.bounds,
            nodes: &self.nodes,
            agents: &self.agents,
            bonds: &self.bonds,
            species: &self.species,
            chemicals: &self.chemicals,
            interactions: &self.interactions,
            surfaces: &self.surfaces,
            triggers: &self.triggers,
            nbr_start: &self.nbr_start,
            nbr_idx: &self.nbr_idx,
            bond_start: &self.bond_start,
            bond_idx: &self.bond_idx,
        }
    }

    // --- biology: run, then apply (synchronous update) ------------------
    fn biology(&mut self) {
        let n = self.agents.len();
        if n == 0 {
            return;
        }
        // run(): sync chemical states, then each behaviour; effects buffered.
        let mut fx: Vec<Effect> = Vec::new();
        let mut cell_bonds_to = vec![0i64; n];
        for i in 0..n {
            if !self.agents[i].alive {
                continue;
            }
            crate::links::sync_chemical_states(&mut self.agents[i], &self.chemicals);
            if self.agents[i].states.iter().any(|s| s.kind == "mass") {
                let m = crate::morphology::mass(&self.agents[i], &self.nodes);
                for s in self.agents[i]
                    .states
                    .iter_mut()
                    .filter(|s| s.kind == "mass")
                {
                    s.value = m;
                    s.future = m;
                }
            }
            if self.agents[i].behaviours.is_empty() {
                continue;
            }
            let mut behaviours = std::mem::take(&mut self.agents[i].behaviours);
            let mut scratch = Scratch {
                chem_future: std::mem::take(&mut self.agents[i].chem_future),
                states: std::mem::take(&mut self.agents[i].states),
                fx: std::mem::take(&mut fx),
                cell_bonds_to: std::mem::take(&mut cell_bonds_to),
            };
            let mut rng = Rng::stream(self.seed ^ TAG_BIOLOGY, self.step_count, self.agents[i].id);
            {
                let mut field = self.field.take();
                let ctx = self.ctx();
                for b in behaviours.iter_mut() {
                    b.run(i, &ctx, &mut scratch, &mut field, &mut rng);
                }
                drop(ctx);
                self.field = field;
            }
            let a = &mut self.agents[i];
            a.behaviours = behaviours;
            a.chem_future = scratch.chem_future;
            a.states = scratch.states;
            fx = scratch.fx;
            cell_bonds_to = scratch.cell_bonds_to;
        }
        // apply(): commit effects; states update; links.
        self.apply_effects(fx);
        crate::interactions::recount_adhesion(self);
        let mut link_fx = Vec::new();
        for i in 0..self.agents.len() {
            if !self.agents[i].alive {
                continue;
            }
            for s in self.agents[i].states.iter_mut() {
                s.update();
            }
            crate::links::apply_links(self, i, &mut link_fx);
            crate::links::update_chemicals_from_states(&mut self.agents[i], &self.chemicals);
            // a "mass" state sets the body mass (`getBody().setMass(value)`)
            if let Some(v) = self.agents[i]
                .states
                .iter()
                .find(|s| s.kind == "mass")
                .map(|s| s.value)
            {
                let m = crate::morphology::mass(&self.agents[i], &self.nodes);
                if v != m {
                    crate::morphology::change_mass(self, i, v - m);
                }
            }
        }
        self.apply_effects(link_fx);
        self.compact();
    }

    /// Commit effects in order.
    pub fn apply_effects(&mut self, fx: Vec<Effect>) {
        for e in fx {
            match e {
                Effect::ChangeMass(a, dm) => {
                    if self.agents[a].alive {
                        crate::morphology::change_mass(self, a, dm);
                    }
                }
                Effect::Divide(a) => {
                    if self.agents[a].alive {
                        self.divide(a);
                    }
                }
                Effect::Kill(a) => self.kill(a),
                Effect::AddBond(b) => self.add_bond(b),
                Effect::BreakBonds(a) => {
                    let nodes: Vec<u32> = self.agents[a].nodes.clone();
                    let before = self.bonds.len();
                    self.bonds.retain(|b| {
                        b.unbreakable
                            || matches!(b.kind, BondKind::Spine | BondKind::Branch)
                            || !nodes.iter().any(|&n| b.involves(n))
                    });
                    self.bonds_broken += (before - self.bonds.len()) as u64;
                    self.bonds_dirty = true;
                    self.rebuild_node_bonds();
                    crate::interactions::recount_adhesion(self);
                }
                Effect::SetState {
                    agent,
                    name,
                    value,
                    active,
                } => {
                    let ag = &mut self.agents[agent];
                    if ag.state_index(&name).is_none() {
                        ag.states.push(State::new(&name, "state", 0.0, false));
                    }
                    let st = ag.state_mut(&name).unwrap();
                    if let Some(v) = value {
                        st.set(v);
                    }
                    if let Some(a) = active {
                        st.set_active(a);
                    }
                }
                Effect::SetBehaviourActive { agent, id, active } => {
                    if let Some(b) = self.agents[agent]
                        .behaviours
                        .iter_mut()
                        .find(|b| b.id() == id)
                    {
                        b.set_active(active);
                    }
                }
                Effect::AddBehaviour { agent, behaviour } => {
                    self.dynamic_behaviours = true;
                    let ag = &mut self.agents[agent];
                    if !ag.behaviours.iter().any(|b| b.id() == behaviour.id()) {
                        behaviour.install(ag, &self.chemicals);
                        ag.behaviours.push(behaviour);
                        crate::links::sync_chemical_states(ag, &self.chemicals);
                    }
                }
                Effect::Schedule(sch) => self.triggers.scheduled.push(sch),
                Effect::ResizeToVolume { agent, volume } => {
                    if let Some(mut r) = self.agents[agent].rod {
                        let len = volume / (std::f64::consts::PI * r.radius * r.radius) - r.cap * r.radius;
                        r.length = len;
                        r.birth_length = len;
                        r.mass = volume * r.density;
                        self.agents[agent].rod = Some(r);
                        crate::morphology::change_mass(self, agent, 0.0);
                    } else {
                        let n = self.agents[agent].parent();
                        let b = &mut self.nodes[n].body;
                        b.set_diameter_by_target_volume(volume);
                        b.birth_diameter = b.diameter;
                        b.mass = volume * b.density;
                    }
                    self.grid_valid = false;
                    self.rod_field_valid = false;
                }
                Effect::SetDirection { agent, direction } => {
                    for &n in &self.agents[agent].nodes {
                        self.nodes[n as usize].direction = direction;
                    }
                }
                Effect::SpawnEps {
                    position,
                    forms_bonds,
                } => {
                    let s = self.eps_species(forms_bonds);
                    let p = self.bounds.into_bounds(position);
                    self.spawn_agent(s, p, None);
                }
                Effect::RemoveBehaviour { agent, id } => {
                    self.agents[agent].behaviours.retain(|b| b.id() != id);
                }
                Effect::Spawn {
                    species,
                    position,
                    parent: _,
                } => {
                    let p = self.bounds.into_bounds(position);
                    self.spawn_agent(species, p, None);
                    self.births += 1;
                }
                Effect::SetColour(a, c) => self.agents[a].colour = c,
                Effect::Push {
                    node,
                    force,
                    pressure,
                } => {
                    if node < self.nodes.len() {
                        self.pending_push
                            .push((self.nodes[node].id, force, pressure));
                    }
                }
                Effect::AddProperty { agent, name, delta } => {
                    let a = &mut self.agents[agent];
                    let v = a.property(&name).unwrap_or(0.0) + delta;
                    a.set_property(&name, v);
                }
                Effect::SetProperty { agent, name, value } => {
                    self.agents[agent].set_property(&name, value)
                }
                Effect::DivideWithRatio(a, ratio) => {
                    if self.agents[a].alive {
                        let mut rng =
                            Rng::stream(self.seed ^ TAG_DIVIDE, self.step_count, self.agents[a].id);
                        self.divide_with_ratio(a, ratio, &mut rng);
                    }
                }
            }
        }
    }

    pub(crate) fn add_bond(&mut self, b: Bond) {
        // Java `bonds_to_add` -> `applyPhysicalBond`: ignore duplicates.
        // Bonds present at the last CSR build are found through the node's
        // bond list; newer ones by scanning the (short) tail.
        if let Some(bn) = b.b {
            let a = b.a as usize;
            let mut dup = false;
            if a + 1 < self.bond_start.len() {
                dup = self.bond_idx[self.bond_start[a] as usize..self.bond_start[a + 1] as usize]
                    .iter()
                    .any(|&k| self.bonds[k as usize].involves(bn));
            }
            if !dup {
                dup = self.bonds[self.bonds_csr_len.min(self.bonds.len())..]
                    .iter()
                    .any(|x| x.involves(b.a) && x.involves(bn));
            }
            if dup {
                return;
            }
        }
        self.push_bond(b);
        self.bonds_formed += 1;
    }

    /// Add a bond without the duplicate check (internal spines).
    pub(crate) fn push_bond(&mut self, mut b: Bond) {
        b.id = self.new_bond_id();
        b.alive = true;
        self.bonds.push(b);
        self.bonds_dirty = true;
    }

    /// Index of the spine bond `a -> b` via the node bond lists (if current).
    ///
    /// Only a spine matches, so a caller that wants the rod's own spine cannot
    /// pick up some other bond that happens to join the same two nodes.
    pub(crate) fn spine_bond_index(&self, a: u32, b: u32) -> Option<usize> {
        let ai = a as usize;
        if self.bonds_dirty || ai + 1 >= self.bond_start.len() {
            return None;
        }
        self.bond_idx[self.bond_start[ai] as usize..self.bond_start[ai + 1] as usize]
            .iter()
            .map(|&k| k as usize)
            .find(|&k| {
                let bond = &self.bonds[k];
                bond.kind == BondKind::Spine && bond.a == a && bond.b == Some(b)
            })
    }

    /// Call after editing `bonds` directly, so the per-node bond lists are
    /// rebuilt.
    pub fn mark_bonds_changed(&mut self) {
        self.bonds_dirty = true;
    }

    /// `Cell.divide()`: ratio U[0.5 - DIVISION_OFFSET, 0.5 + DIVISION_OFFSET].
    pub fn divide(&mut self, a: usize) -> Option<usize> {
        let offset = self.constants.get("DIVISION_OFFSET");
        let mut rng = Rng::stream(self.seed ^ TAG_DIVIDE, self.step_count, self.agents[a].id);
        let ratio = (0.5 - offset) + offset * 2.0 * rng.next_f64();
        self.divide_with_ratio(a, ratio, &mut rng)
    }

    /// Divide the living cell with this id now, the mother keeping `ratio` of
    /// its volume (None: the usual random ratio). For an external cell-cycle
    /// model (e.g. a whole-cell model) that decides when cells divide.
    /// Returns the daughter's id.
    pub fn divide_cell(&mut self, id: u64, ratio: Option<f64>) -> Option<u64> {
        let a = self.agent_by_id(id)?;
        let d = match ratio {
            Some(r) => {
                let mut rng = Rng::stream(self.seed ^ TAG_DIVIDE, self.step_count, id);
                self.divide_with_ratio(a, r.clamp(0.05, 0.95), &mut rng)?
            }
            None => self.divide(a)?,
        };
        Some(self.agents[d].id)
    }

    pub fn divide_with_ratio(&mut self, a: usize, ratio: f64, rng: &mut Rng) -> Option<usize> {
        let species = self.agents[a].species as usize;
        let morph = self.species[species].morphology.clone();
        let prefactor = self.mass_prefactor();
        // site bonds on this rod: (bond, this cell is side a, world
        // position of its old site) - a sphere keeps its bonds
        let site_moves: Vec<(usize, bool, V3)> = match (
            self.site_bonds.is_empty() || self.agents[a].rod.is_none(),
            self.site_params(),
            Self::site_body(&self.agents, &self.nodes, &self.bounds, a),
        ) {
            (false, Some((params, _)), Some(body)) => self
                .site_bonds
                .iter()
                .enumerate()
                .filter_map(|(k, bd)| {
                    if bd.a as usize == a {
                        Some((k, true, body.site(&params, bd.sa as usize)))
                    } else if bd.b as usize == a {
                        Some((k, false, body.site(&params, bd.sb as usize)))
                    } else {
                        None
                    }
                })
                .collect(),
            _ => Vec::new(),
        };
        let (new_nodes, new_bonds, new_rod) =
            crate::morphology::divide_body(self, a, &morph, ratio, rng, prefactor)?;
        for b in new_bonds {
            self.push_bond(b);
        }
        let parent = &self.agents[a];
        let id = self.next_agent_id;
        self.next_agent_id += 1;
        // Behaviours: inherited with their inheritance probability (Cell.divide).
        let mut behaviours = Vec::new();
        for b in &parent.behaviours {
            let p = b.inheritance;
            if p >= 1.0 || (p > 0.0 && p >= rng.next_f64()) {
                behaviours.push(b.divided_copy());
            }
        }
        let chem_d: Vec<f64> = parent.chem.iter().map(|q| q * (1.0 - ratio)).collect();
        let mut daughter = Agent {
            id,
            species: parent.species,
            kind: parent.kind,
            nodes: new_nodes.clone(),
            behaviours,
            states: parent.states.clone(),
            links: parent.links.clone(),
            chem_future: chem_d.clone(),
            chem: chem_d,
            sites: parent.sites.clone(),
            creation_time: self.time,
            alive: true,
            colour: parent.colour,
            properties: parent.properties.clone(),
            rod: new_rod,
        };
        let didx = self.agents.len() as u32;
        let multi = new_nodes.len() > 1;
        for &n in &new_nodes {
            self.nodes[n as usize].agent = didx;
            self.nodes[n as usize].species = parent.species;
            self.nodes[n as usize].multi = multi;
        }
        let p = &mut self.agents[a];
        for (q, f) in p.chem.iter_mut().zip(p.chem_future.iter_mut()) {
            *q *= ratio;
            *f = *q;
        }
        crate::links::sync_chemical_states(&mut daughter, &self.chemicals);
        crate::links::sync_chemical_states(&mut self.agents[a], &self.chemicals);
        self.agents.push(daughter);
        self.births += 1;
        self.grid_valid = false;
        self.rod_field_valid = false;
        let d = self.agents.len() - 1;
        if !site_moves.is_empty() {
            self.move_site_bonds_on_division(a, d, &site_moves);
        }
        Some(d)
    }

    /// `Cell.kill()`: diffusable intracellular chemicals go to the field.
    pub fn kill(&mut self, a: usize) {
        if !self.agents[a].alive {
            return;
        }
        let pos = self.nodes[self.agents[a].parent()].body.position;
        if let Some(f) = self.field.as_mut() {
            for (c, def) in self.chemicals.iter().enumerate() {
                if def.diffusable {
                    f.add_quantity(c, pos, self.agents[a].chem_future[c]);
                }
            }
        }
        self.agents[a].alive = false;
        self.deaths += 1;
    }

    /// Remove dead agents (and their nodes and bonds); remap indices.
    pub fn compact(&mut self) {
        if self.agents.iter().all(|a| a.alive) {
            return;
        }
        let mut agent_map = vec![u32::MAX; self.agents.len()];
        let mut keep_agents = Vec::with_capacity(self.agents.len());
        for (i, a) in std::mem::take(&mut self.agents).into_iter().enumerate() {
            if a.alive {
                agent_map[i] = keep_agents.len() as u32;
                keep_agents.push(a);
            }
        }
        self.agents = keep_agents;
        let mut node_map = vec![u32::MAX; self.nodes.len()];
        let mut keep_nodes = Vec::with_capacity(self.nodes.len());
        for (i, mut nd) in std::mem::take(&mut self.nodes).into_iter().enumerate() {
            let na = agent_map[nd.agent as usize];
            if na != u32::MAX {
                nd.agent = na;
                node_map[i] = keep_nodes.len() as u32;
                keep_nodes.push(nd);
            }
        }
        self.nodes = keep_nodes;
        for a in self.agents.iter_mut() {
            for n in a.nodes.iter_mut() {
                *n = node_map[*n as usize];
            }
        }
        let before = self.bonds.len();
        self.bonds.retain(|b| {
            node_map[b.a as usize] != u32::MAX
                && b.b.is_none_or(|x| node_map[x as usize] != u32::MAX)
        });
        self.bonds_broken += (before - self.bonds.len()) as u64;
        for b in self.bonds.iter_mut() {
            b.a = node_map[b.a as usize];
            if let Some(x) = b.b.as_mut() {
                *x = node_map[*x as usize];
            }
        }
        // site bonds: follow the agent remap, drop those of removed agents
        if !self.site_bonds.is_empty() {
            let before = self.site_bonds.len();
            self.site_bonds.retain_mut(|bd| {
                let (na, nb) = (agent_map[bd.a as usize], agent_map[bd.b as usize]);
                bd.a = na;
                bd.b = nb;
                na != u32::MAX && nb != u32::MAX
            });
            self.site_bonds_broken += (before - self.site_bonds.len()) as u64;
            self.site_bond_keys = self.site_bonds.iter().map(|bd| bd.key()).collect();
        }
        self.grid_valid = false;
        self.rod_field_valid = false;
        self.bonds_dirty = true;
        self.rebuild_node_bonds();
        crate::interactions::recount_adhesion(self);
    }

    pub(crate) fn rebuild_node_bonds(&mut self) {
        if !self.bonds_dirty {
            return;
        }
        self.bonds_dirty = false;
        self.bond_start.clear();
        self.bond_idx.clear();
        self.bonds_csr_len = self.bonds.len();
        if self.bonds.is_empty() {
            return;
        }
        let n = self.nodes.len();
        let mut count = vec![0u32; n + 1];
        for b in &self.bonds {
            count[b.a as usize + 1] += 1;
            if let Some(x) = b.b {
                count[x as usize + 1] += 1;
            }
        }
        for i in 0..n {
            count[i + 1] += count[i];
        }
        self.bond_idx.resize(count[n] as usize, 0);
        let mut fill = count.clone();
        for (i, b) in self.bonds.iter().enumerate() {
            self.bond_idx[fill[b.a as usize] as usize] = i as u32;
            fill[b.a as usize] += 1;
            if let Some(x) = b.b {
                self.bond_idx[fill[x as usize] as usize] = i as u32;
                fill[x as usize] += 1;
            }
        }
        self.bond_start = count;
    }

    /// Keep the Verlet neighbour list valid, rebuilding only when needed.
    ///
    /// This is the idea behind Java's `verlet_update` setting. Every node
    /// stores the nodes within `max_diameter + skin` of it. That list stays a
    /// superset of its true contacts until some node has moved more than
    /// `skin / 2` since the build, so between rebuilds the force loop only
    /// walks short lists. On each rebuild the nodes are also re-ordered by
    /// grid bin so neighbours sit next to each other in memory (cache
    /// locality); agent and bond references are remapped. None of this
    /// changes any result: forces use current positions, and random streams
    /// are keyed by ids, not slots.
    fn ensure_grid(&mut self) {
        let skin = self.constants.try_get("PORT_NEIGHBOUR_SKIN").unwrap_or(1.0);
        let n = self.nodes.len();
        let max_d = self
            .nodes
            .iter()
            .map(|c| c.body.diameter)
            .fold(0.0f64, f64::max);
        // Pair forces with a longer reach (non-specific attraction, DLVO)
        // widen the list.
        let mut reach = self
            .forces
            .iter()
            .map(|f| f.range(max_d / 2.0))
            .fold(max_d, f64::max);
        // ... and so do behaviours that look at neighbours (non-specific, Hertzian).
        for sp in &self.species {
            for b in &sp.behaviours {
                if b.needs_contacts() {
                    reach = reach.max(b.range(max_d / 2.0));
                }
            }
        }
        // Rod segment contacts: any overlapping pair has end nodes within
        // L_max + 2 r_max of each other.
        if self
            .forces
            .iter()
            .any(|f| matches!(f, Force::CapsuleCollisions { .. }))
        {
            let lmax = self
                .agents
                .iter()
                .filter_map(|a| a.rod.map(|r| r.length))
                .fold(0.0f64, f64::max);
            reach = reach.max(lmax + max_d);
        }
        let max_d = reach;
        let mut rebuild = !self.grid_valid
            || self.grid_ref_positions.len() != n
            || max_d + skin > self.grid_cutoff + 1e-12;
        if !rebuild {
            let limit2 = (skin / 2.0) * (skin / 2.0);
            let threads = self.threads.max(1).min(n.max(1));
            let chunk = n.div_ceil(threads).max(1);
            let bounds = &self.bounds;
            // threads only pay off for large worlds (a spawn costs ~10s of us)
            rebuild = if n < 200_000 || threads == 1 {
                self.nodes
                    .iter()
                    .zip(&self.grid_ref_positions)
                    .any(|(c, p0)| {
                        let d = bounds.shortest_vector(c.body.position, *p0);
                        vec3::dot(d, d) > limit2
                    })
            } else {
                std::thread::scope(|scope| {
                    let hs: Vec<_> = self
                        .nodes
                        .chunks(chunk)
                        .zip(self.grid_ref_positions.chunks(chunk))
                        .map(|(ns, ps)| {
                            scope.spawn(move || {
                                ns.iter().zip(ps).any(|(c, p0)| {
                                    let d = bounds.shortest_vector(c.body.position, *p0);
                                    vec3::dot(d, d) > limit2
                                })
                            })
                        })
                        .collect();
                    hs.into_iter()
                        .map(|h| h.join().unwrap())
                        .fold(false, |a, b| a | b)
                })
            };
        }
        if !rebuild {
            return;
        }
        let cutoff = max_d + skin;
        let positions: Vec<V3> = self.nodes.iter().map(|c| c.body.position).collect();
        self.grid.rebuild(&positions, &self.bounds, cutoff);
        // Reorder nodes into grid order, remapping agent/bond references.
        let order: Vec<u32> = self.grid.order.clone();
        let mut map = vec![0u32; n];
        for (newi, &old) in order.iter().enumerate() {
            map[old as usize] = newi as u32;
        }
        let mut old: Vec<Option<Node>> = std::mem::take(&mut self.nodes)
            .into_iter()
            .map(Some)
            .collect();
        self.nodes = order
            .iter()
            .map(|&k| old[k as usize].take().expect("permutation"))
            .collect();
        for a in self.agents.iter_mut() {
            for x in a.nodes.iter_mut() {
                *x = map[*x as usize];
            }
        }
        for b in self.bonds.iter_mut() {
            b.a = map[b.a as usize];
            if let Some(x) = b.b.as_mut() {
                *x = map[*x as usize];
            }
        }
        self.grid.set_identity_order();
        self.bonds_dirty = true;
        self.grid_ref_positions.clear();
        self.grid_ref_positions
            .extend(self.nodes.iter().map(|c| c.body.position));
        self.grid_cutoff = cutoff;
        self.grid_valid = true;
        self.grid_rebuilds += 1;
        self.build_neighbour_lists(cutoff);
        self.rebuild_node_bonds();
    }

    /// Fill the CSR neighbour list from the grid, in parallel chunks.
    fn build_neighbour_lists(&mut self, cutoff: f64) {
        let n = self.nodes.len();
        let threads = self.threads.max(1).min(n.max(1));
        let chunk = n.div_ceil(threads).max(1);
        let c2 = cutoff * cutoff;
        let pos = &self.grid_ref_positions;
        let grid = &self.grid;
        let bounds = &self.bounds;
        let parts: Vec<(Vec<u32>, Vec<u32>)> = std::thread::scope(|scope| {
            let handles: Vec<_> = (0..threads)
                .map(|t| {
                    scope.spawn(move || {
                        let lo = (t * chunk).min(n);
                        let hi = ((t + 1) * chunk).min(n);
                        let mut counts = Vec::with_capacity(hi - lo);
                        let mut idx = Vec::new();
                        for i in lo..hi {
                            let before = idx.len();
                            grid.for_each_candidate(pos[i], |j| {
                                if j != i {
                                    let d = bounds.shortest_vector(pos[i], pos[j]);
                                    if vec3::dot(d, d) < c2 {
                                        idx.push(j as u32);
                                    }
                                }
                            });
                            counts.push((idx.len() - before) as u32);
                        }
                        (counts, idx)
                    })
                })
                .collect();
            handles
                .into_iter()
                .map(|h| h.join().expect("neighbour thread"))
                .collect()
        });
        self.nbr_start.clear();
        self.nbr_start.reserve(n + 1);
        self.nbr_idx.clear();
        let mut acc = 0u32;
        self.nbr_start.push(0);
        for (counts, idx) in parts {
            for c in counts {
                acc += c;
                self.nbr_start.push(acc);
            }
            self.nbr_idx.extend(idx);
        }
    }

    // --- physics: run (forces), then apply (integrate) ------------------
    fn physics(&mut self) {
        let n = self.nodes.len();
        if n == 0 {
            return;
        }
        let dt = self.dt();
        let k = self.constants.get("COLLISION_SPRING_CONSTANT");
        let elasticity = self.constants.get("COLLISION_ELASTICITY");
        // species_pairs tables follow the species list (added late via Python too)
        let n_species = self.species.len();
        for f in self.forces.iter_mut() {
            if let Force::SpeciesPairs { n, .. } = f {
                if *n != n_species {
                    let _ = f.resolve(&self.species);
                }
            }
            if let Force::ChemicalAdhesion { chem, .. } = f {
                if *chem == usize::MAX {
                    let _ = f.resolve_with(&self.species, &self.chemicals);
                }
            }
        }
        let has_collisions = self.forces.iter().any(|f| f.needs_neighbours());
        if has_collisions && !self.grid_valid {
            self.ensure_grid();
        }
        // Bonds: PhysicalBond.run() - update extension, break overstretched.
        let spine_broken = crate::interactions::update_bonds(self);
        self.rebuild_node_bonds();

        self.scratch_force.clear();
        self.scratch_force.resize(n, ZERO);
        self.scratch_pressure.clear();
        self.scratch_pressure.resize(n, 0.0);
        self.scratch_brownian.clear();
        self.scratch_brownian.resize(n, ZERO);

        let threads = self.threads.max(1).min(n);
        let chunk = n.div_ceil(threads);
        let pair_checks = std::sync::atomic::AtomicU64::new(0);
        // feels[species * n_forces + f]: `Geometry.feelsForce`, precomputed.
        let nf = self.forces.len();
        let feels: Vec<bool> = self
            .species
            .iter()
            .flat_map(|sp| self.forces.iter().map(move |f| sp.feels(f.id())))
            .collect();
        {
            let feels = &feels;
            let nodes = &self.nodes;
            let agents = &self.agents;
            let species = &self.species;
            let forces = &self.forces;
            let bounds = &self.bounds;
            // read-only here: diffusion runs in its own phase
            let field = self.field.as_ref();
            let nbr_start = &self.nbr_start;
            let nbr_idx = &self.nbr_idx;
            let bond_start = &self.bond_start;
            let bond_idx = &self.bond_idx;
            let bonds = &self.bonds;
            let constants = &self.constants;
            let temperature = self.temperature;
            let seed = self.seed;
            let step = self.step_count;
            let pc = &pair_checks;
            // eps_adhesion with a bond cap (`max_bonds` = n > 0): pass 1, each
            // node's cut-off = its n-th nearest partner, ranked by (distance,
            // node index) so ties break strictly. See `eps_bond_cutoffs`.
            let eps_cut: Vec<Option<Vec<(f64, u32)>>> = {
                let env = crate::forces::PairEnv {
                    bounds,
                    field,
                    k,
                    dt,
                    constants,
                    nodes,
                    agents,
                    species,
                    seed,
                    step,
                };
                forces
                    .iter()
                    .enumerate()
                    .map(|(fi, f)| match *f {
                        Force::EpsAdhesion { max_bonds, .. } if max_bonds > 0 => {
                            let feels_f =
                                |i: usize| feels[nodes[i].species as usize * nf + fi];
                            Some(eps_bond_cutoffs(
                                f, &env, &feels_f, max_bonds, nbr_start, nbr_idx, threads,
                            ))
                        }
                        _ => None,
                    })
                    .collect()
            };
            let eps_cut = &eps_cut;
            std::thread::scope(|scope| {
                for (t, ((fslice, pslice), bslice)) in self
                    .scratch_force
                    .chunks_mut(chunk)
                    .zip(self.scratch_pressure.chunks_mut(chunk))
                    .zip(self.scratch_brownian.chunks_mut(chunk))
                    .enumerate()
                {
                    scope.spawn(move || {
                        let start = t * chunk;
                        let mut checks = 0u64;
                        let env = crate::forces::PairEnv {
                            bounds,
                            field,
                            k,
                            dt,
                            constants,
                            nodes,
                            agents,
                            species,
                            seed,
                            step,
                        };
                        for (off, ((fout, pout), bout)) in fslice
                            .iter_mut()
                            .zip(pslice.iter_mut())
                            .zip(bslice.iter_mut())
                            .enumerate()
                        {
                            let i = start + off;
                            let c = &nodes[i];
                            let row = c.species as usize * nf;
                            let mut rng = Rng::stream(seed ^ TAG_PHYSICS, step, c.id);
                            let mut total = ZERO;
                            let mut pressure = 0.0;
                            for (fi, f) in forces.iter().enumerate() {
                                if !feels[row + fi] {
                                    continue;
                                }
                                if f.is_pair_force() {
                                    let (s, e) = if i + 1 < nbr_start.len() {
                                        (nbr_start[i] as usize, nbr_start[i + 1] as usize)
                                    } else {
                                        (0, 0)
                                    };
                                    // eps_adhesion with a bond cap: pass 2, a
                                    // pair pulls only if each node is within
                                    // the other's cut-off (mutual nearest), so
                                    // it acts on both nodes or on neither
                                    if let Some(cut) = eps_cut[fi].as_ref() {
                                        for &j in &nbr_idx[s..e] {
                                            checks += 1;
                                            let ju = j as usize;
                                            if let Some((r, fp)) = f.eps_pair(&env, i, ju) {
                                                if within_cut(r, j, cut[i])
                                                    && within_cut(r, i as u32, cut[ju])
                                                {
                                                    total = vec3::add(total, fp);
                                                    pressure += vec3::norm(fp);
                                                }
                                            }
                                        }
                                        continue;
                                    }
                                    for &j in &nbr_idx[s..e] {
                                        checks += 1;
                                        if let Some(fp) = f.pair(&env, i, j as usize) {
                                            total = vec3::add(total, fp);
                                            pressure += vec3::norm(fp);
                                        }
                                    }
                                } else if let Force::Interactions | Force::RigidBonds = f {
                                    if i + 1 < bond_start.len() {
                                        for &b in &bond_idx
                                            [bond_start[i] as usize..bond_start[i + 1] as usize]
                                        {
                                            let bd = &bonds[b as usize];
                                            if bd.alive {
                                                total = vec3::add(
                                                    total,
                                                    crate::interactions::bond_force(bd, i as u32),
                                                );
                                            }
                                        }
                                    }
                                } else if let Force::WallRepulsion { .. } = f {
                                    total = vec3::add(total, f.wall(bounds, c));
                                } else {
                                    let fs = f.single_body(c, dt, temperature, &mut rng);
                                    if let Force::Brownian { .. } = f {
                                        *bout = vec3::add(*bout, fs);
                                    }
                                    total = vec3::add(total, fs);
                                }
                            }
                            *fout = total;
                            *pout = pressure;
                        }
                        pc.fetch_add(checks, std::sync::atomic::Ordering::Relaxed);
                    });
                }
            });
        }
        self.last_pair_checks = pair_checks.into_inner();

        // Forces applied by behaviours (motility, non-specific adhesion...).
        if !self.pending_push.is_empty() {
            let pushes = std::mem::take(&mut self.pending_push);
            let mut by_id: std::collections::HashMap<u64, Vec<(V3, bool)>> =
                std::collections::HashMap::new();
            for (id, f, p) in pushes {
                by_id.entry(id).or_default().push((f, p));
            }
            for (i, nd) in self.nodes.iter().enumerate() {
                if let Some(list) = by_id.get(&nd.id) {
                    for &(f, p) in list {
                        self.scratch_force[i] = vec3::add(self.scratch_force[i], f);
                        if p {
                            self.scratch_pressure[i] += vec3::norm(f);
                        }
                    }
                }
            }
        }

        // Chains: `PhysicalBondsRigid` angular term.
        if self.forces.iter().any(|f| matches!(f, Force::RigidBonds)) {
            let mut fs = std::mem::take(&mut self.scratch_force);
            crate::morphology::rigid_chain_forces(self, &mut fs);
            self.scratch_force = fs;
        }
        // Rods: `CollisionsCapsular` segment-segment contacts.
        if let Some(fi) = self.forces.iter().position(|f| {
            matches!(
                f,
                Force::CapsuleCollisions { .. } | Force::CompleteCollisions { .. }
            )
        }) {
            self.capsule_collisions(fi, threads);
        }
        // Rods: harmonic attraction field along the overlap.
        if let Some(fi) = self
            .forces
            .iter()
            .position(|f| matches!(f, Force::RodHarmonicAdhesion { .. }))
        {
            self.rod_harmonic_adhesion(fi, threads);
        }
        // Cells: site-to-site spring bonds.
        if let Some(fi) = self
            .forces
            .iter()
            .position(|f| matches!(f, Force::SiteAdhesion { .. }))
        {
            self.site_adhesion(fi, threads);
        }
        // Rods: extra drag across the axis.
        if let Some((factor, scale)) = self.forces.iter().find_map(|f| match *f {
            Force::RodDragAnisotropy { perpendicular_factor, scale_brownian } => {
                Some((perpendicular_factor, scale_brownian))
            }
            _ => None,
        }) {
            self.rod_drag_anisotropy(factor, scale);
        }

        // Updated mode: overdamped Langevin dynamics. Drag from each node's
        // current size, buoyant weight, and the thermal displacement.
        let overdamped: Option<(Vec<crate::overdamped::NodeDrag>, Vec<V3>)> =
            match (self.mode, self.dynamics) {
                (crate::mode::Mode::Updated, Some(dyn_)) => {
                    let (drags, volumes) = crate::overdamped::node_drags(self, &dyn_);
                    if dyn_.delta_rho != 0.0 {
                        for (i, v) in volumes.iter().enumerate() {
                            self.scratch_force[i] = vec3::add(
                                self.scratch_force[i],
                                crate::overdamped::buoyant_weight(&dyn_, *v),
                            );
                        }
                    }
                    let noise = crate::overdamped::thermal_displacements(self, &dyn_, &drags);
                    Some((drags, noise))
                }
                _ => None,
            };
        let overdamped = overdamped.as_ref();

        // Phase "apply": Verlet + boundary, each thread owns a chunk of nodes.
        let forces = &self.scratch_force;
        let pressures = &self.scratch_pressure;
        let bounds = &self.bounds;
        let plane = crate::morphology::plane_constraint(&self.constants);
        std::thread::scope(|scope| {
            for (t, cs) in self.nodes.chunks_mut(chunk).enumerate() {
                scope.spawn(move || {
                    let start = t * chunk;
                    for (off, c) in cs.iter_mut().enumerate() {
                        let i = start + off;
                        let b = &mut c.body;
                        b.previous_position = b.position;
                        b.force = forces[i];
                        b.pressure = pressures[i];
                        if let Some((drags, noise)) = overdamped {
                            let dx = vec3::add(
                                crate::overdamped::mobility_step(b.force, &drags[i], dt),
                                noise[i],
                            );
                            b.position = vec3::add(b.position, dx);
                        } else {
                            let a = vec3::scale(dt * dt / b.mass, b.force);
                            b.position =
                                vec3::add(vec3::add(b.position, vec3::scale(dt, b.velocity)), a);
                        }
                        if let Some((axis, value)) = plane {
                            b.position[axis] = value;
                        }
                        b.velocity =
                            vec3::scale(1.0 / dt, vec3::sub(b.position, b.previous_position));
                        let r = bounds.collide(b, elasticity, &mut c.wrapped);
                        c.boundary = r.contact;
                        c.escaped = r.escaped;
                        c.crossed = r.crossed;
                    }
                });
            }
        });
        if self.bounds.has_event_faces() {
            crate::boundary::apply_surface_effects(self);
        }
        if !spine_broken.is_empty() {
            for a in spine_broken {
                self.kill(a);
            }
            self.compact();
        }
    }

    /// The two end nodes of a living rod agent.
    fn rod_caps(agents: &[Agent], a: usize) -> Option<(usize, usize)> {
        let ag = agents.get(a)?;
        if !ag.alive || ag.rod.is_none() || ag.nodes.len() < 2 {
            return None;
        }
        Some((ag.nodes[0] as usize, ag.nodes[1] as usize))
    }

    /// `rod_harmonic_adhesion`: the harmonic rod-rod field (see
    /// `crate::rodfield`). Walks the cached pair list (rebuilt when needed,
    /// see `rod_field_needs_rebuild`), in parallel over pairs for large
    /// lists; forces are summed in list order, so results do not depend on
    /// the thread count.
    fn rod_harmonic_adhesion(&mut self, fi: usize, threads: usize) {
        use crate::rodfield::{self as rf, pair_forces_fixed, Params};
        let (params, skin) = match self.forces[fi] {
            Force::RodHarmonicAdhesion {
                range,
                strength,
                rest_length,
                skin,
            } => (
                Params {
                    range,
                    strength,
                    rest_length,
                },
                skin,
            ),
            _ => return,
        };
        if self.rod_field_needs_rebuild(skin) {
            self.rebuild_rod_field_pairs(params.range + skin, threads);
        }
        if self.rod_field_pairs.is_empty() {
            return;
        }
        let nodes = &self.nodes;
        let agents = &self.agents;
        let bounds = &self.bounds;
        let eps = |a: usize| agents[a].property("eps_level").unwrap_or(0.0);
        // rod a's caps as (node0, node1, p0, d01 = p1 - p0, radius)
        let rod = |a: usize| {
            let (n0, n1) = Self::rod_caps(agents, a)?;
            let p0 = nodes[n0].body.position;
            let d01 = bounds.shortest_vector(nodes[n1].body.position, p0);
            Some((n0, n1, p0, d01, nodes[n0].body.radius()))
        };
        let pairs = &self.rod_field_pairs;
        let nth = if pairs.len() < 4096 {
            1
        } else {
            threads.max(1).min(pairs.len())
        };
        let chunk = pairs.len().div_ceil(nth).max(1);
        let (rod, eps) = (&rod, &eps);
        // per pair: the summed force on each of its four end nodes, and the
        // summed magnitudes of the point-pair forces there (contact pressure)
        let work = move |part: &[(u32, u32)]| {
            let mut out: Vec<(usize, V3, f64)> = Vec::with_capacity(part.len() * 4);
            for &(a, b) in part {
                let (a, b) = (a as usize, b as usize);
                // a rod that died since the build is skipped
                let (Some((a0n, a1n, pa0, da, rad_a)), Some((b0n, b1n, pb0, db, rad_b))) =
                    (rod(a), rod(b))
                else {
                    continue;
                };
                let e = rf::pair_eps(eps(a), eps(b));
                if e <= 0.0 {
                    continue;
                }
                // b in a's frame (no wrap inside a pair)
                let pb0l = vec3::add(pa0, bounds.shortest_vector(pb0, pa0));
                let (fs, n) = pair_forces_fixed(&params, pa0, da, rad_a, pb0l, db, rad_b, e);
                if n == 0 {
                    continue;
                }
                let mut f4 = [[0.0; 3]; 4];
                let mut p4 = [0.0; 4];
                for &(s, t, f) in &fs[..n] {
                    let (fa0, fa1) = rf::split(f, s);
                    let (fb0, fb1) = rf::split(vec3::scale(-1.0, f), t);
                    for (k, v) in [fa0, fa1, fb0, fb1].into_iter().enumerate() {
                        f4[k] = vec3::add(f4[k], v);
                        p4[k] += vec3::norm(v);
                    }
                }
                for (k, node) in [a0n, a1n, b0n, b1n].into_iter().enumerate() {
                    out.push((node, f4[k], p4[k]));
                }
            }
            out
        };
        let parts: Vec<Vec<(usize, V3, f64)>> = if nth == 1 {
            vec![work(pairs)]
        } else {
            std::thread::scope(|scope| {
                let hs: Vec<_> = pairs
                    .chunks(chunk)
                    .map(|part| scope.spawn(move || work(part)))
                    .collect();
                hs.into_iter()
                    .map(|h| h.join().expect("rod field thread"))
                    .collect()
            })
        };
        for part in parts {
            for (n, f, pressure) in part {
                self.scratch_force[n] = vec3::add(self.scratch_force[n], f);
                self.scratch_pressure[n] += pressure;
            }
        }
    }

    /// Both site positions of every `site_adhesion` bond (bonds whose cell
    /// has died since the last step are left out).
    pub fn site_bond_points(&self) -> Vec<(V3, V3)> {
        let Some((params, _)) = self.site_params() else {
            return Vec::new();
        };
        self.site_bonds
            .iter()
            .filter_map(|bd| {
                let ba = Self::site_body(&self.agents, &self.nodes, &self.bounds, bd.a as usize)?;
                let bb = Self::site_body(&self.agents, &self.nodes, &self.bounds, bd.b as usize)?;
                Some((ba.site(&params, bd.sa as usize), bb.site(&params, bd.sb as usize)))
            })
            .collect()
    }

    /// Number of rod pairs in the `rod_harmonic_adhesion` pair list.
    pub fn rod_field_pair_count(&self) -> usize {
        self.rod_field_pairs.len()
    }

    /// The rod pair list must be rebuilt if cells were added or removed, a
    /// new rod appeared, or some rod end has moved (plus any growth of its
    /// radius) by `skin / 2` or more since the last build. The distance
    /// between two rod axes changes by at most the largest move of their
    /// four ends, so until then no pair outside `range + skin` can come
    /// within `range`. `skin = 0` rebuilds every step.
    fn rod_field_needs_rebuild(&self, skin: f64) -> bool {
        if !self.rod_field_valid || self.rod_field_ref.len() != self.agents.len() {
            return true;
        }
        let limit = 0.5 * skin;
        for (a, reference) in self.rod_field_ref.iter().enumerate() {
            let now = Self::rod_caps(&self.agents, a).map(|(n0, n1)| {
                (
                    self.nodes[n0].body.position,
                    self.nodes[n1].body.position,
                    self.nodes[n0].body.radius(),
                )
            });
            match (reference, now) {
                (Some((p0, p1, r)), Some((q0, q1, rq))) => {
                    let moved = vec3::norm(self.bounds.shortest_vector(q0, *p0))
                        .max(vec3::norm(self.bounds.shortest_vector(q1, *p1)))
                        + (rq - r).max(0.0);
                    if moved >= limit {
                        return true;
                    }
                }
                (None, Some(_)) => return true,
                // died since the build: its pairs are skipped
                _ => {}
            }
        }
        false
    }

    /// Rebuild the rod pair list: every pair of living rods whose axes are
    /// within `cutoff` (surface gap), from a grid over rod centres, in
    /// parallel over rods; pairs are listed by lower rod index, then by the
    /// partner's index.
    fn rebuild_rod_field_pairs(&mut self, cutoff: f64, threads: usize) {
        use crate::rodfield::{self as rf, CentreGrid};
        let nodes = &self.nodes;
        let agents = &self.agents;
        let bounds = &self.bounds;
        self.rod_field_ref = (0..agents.len())
            .map(|a| {
                Self::rod_caps(agents, a).map(|(n0, n1)| {
                    (
                        nodes[n0].body.position,
                        nodes[n1].body.position,
                        nodes[n0].body.radius(),
                    )
                })
            })
            .collect();
        self.rod_field_valid = true;
        self.rod_field_builds += 1;
        // rods: (agent, p0, d01, radius)
        let rods: Vec<(usize, V3, V3, f64)> = (0..agents.len())
            .filter_map(|a| {
                let (n0, n1) = Self::rod_caps(agents, a)?;
                let p0 = nodes[n0].body.position;
                let d01 = bounds.shortest_vector(nodes[n1].body.position, p0);
                Some((a, p0, d01, nodes[n0].body.radius()))
            })
            .collect();
        if rods.len() < 2 {
            self.rod_field_pairs.clear();
            return;
        }
        let (lmax, rmax) = rods.iter().fold((0.0f64, 0.0f64), |(l, r), x| {
            (l.max(vec3::norm(x.2)), r.max(x.3))
        });
        let items: Vec<(u32, V3)> = rods
            .iter()
            .enumerate()
            .map(|(k, x)| (k as u32, bounds.into_bounds(rf::at(x.1, x.2, 0.5))))
            .collect();
        // two rods within `cutoff` have centres within
        // L_a/2 + L_b/2 + r_a + r_b + cutoff <= the cell size
        let grid = CentreGrid::new(lmax + 2.0 * rmax + cutoff, &items);
        let nth = if rods.len() < 1024 {
            1
        } else {
            threads.max(1).min(rods.len())
        };
        let chunk = rods.len().div_ceil(nth).max(1);
        let (rods, grid, items) = (&rods, &grid, &items);
        let work = move |lo: usize, hi: usize| {
            let mut out: Vec<(u32, u32)> = Vec::new();
            let mut near: Vec<u32> = Vec::new();
            for ka in lo..hi {
                let (ia, pa0, da, rad_a) = rods[ka];
                grid.near(items[ka].1, &mut near);
                near.sort_unstable();
                for &kb in &near {
                    if (kb as usize) <= ka {
                        continue;
                    }
                    let (ib, pb0, db, rad_b) = rods[kb as usize];
                    let pb0l = vec3::add(pa0, bounds.shortest_vector(pb0, pa0));
                    let (s, t) =
                        rf::closest_fractions(pa0, vec3::add(pa0, da), pb0l, vec3::add(pb0l, db));
                    let gap = vec3::norm(vec3::sub(rf::at(pb0l, db, t), rf::at(pa0, da, s)))
                        - rad_a
                        - rad_b;
                    if gap < cutoff {
                        out.push((ia as u32, ib as u32));
                    }
                }
            }
            out
        };
        let parts: Vec<Vec<(u32, u32)>> = if nth == 1 {
            vec![work(0, rods.len())]
        } else {
            std::thread::scope(|scope| {
                let hs: Vec<_> = (0..rods.len())
                    .step_by(chunk)
                    .map(|lo| {
                        let hi = (lo + chunk).min(rods.len());
                        scope.spawn(move || work(lo, hi))
                    })
                    .collect();
                hs.into_iter()
                    .map(|h| h.join().expect("rod pair list thread"))
                    .collect()
            })
        };
        self.rod_field_pairs = parts.concat();
    }

    /// A cell as seen by `site_adhesion`: a living rod (its two end
    /// nodes) or a living single-node cell; EPS and solute particles and
    /// chains are left out.
    fn site_body(
        agents: &[Agent],
        nodes: &[Node],
        bounds: &Bounds,
        a: usize,
    ) -> Option<crate::sitebonds::SiteBody> {
        use crate::sitebonds::SiteBody;
        let ag = agents.get(a)?;
        if !ag.alive || ag.kind != AgentKind::Cell {
            return None;
        }
        if ag.rod.is_some() && ag.nodes.len() >= 2 {
            let (n0, n1) = (ag.nodes[0] as usize, ag.nodes[1] as usize);
            let p0 = nodes[n0].body.position;
            let d01 = bounds.shortest_vector(nodes[n1].body.position, p0);
            Some(SiteBody::Rod {
                n0,
                n1,
                p0,
                d01,
                r: nodes[n0].body.radius(),
            })
        } else if ag.nodes.len() == 1 {
            let n = ag.nodes[0] as usize;
            Some(SiteBody::Sphere {
                n,
                p: nodes[n].body.position,
                r: nodes[n].body.radius(),
            })
        } else {
            None
        }
    }

    fn site_params(&self) -> Option<(crate::sitebonds::Params, f64)> {
        self.forces.iter().find_map(|f| match *f {
            Force::SiteAdhesion {
                range,
                strength,
                rate,
                sites,
                slots,
                k0,
                f0,
                form_interval,
            } => Some((
                crate::sitebonds::Params {
                    range,
                    strength,
                    rate,
                    sites,
                    slots,
                    k0,
                    f0,
                },
                form_interval,
            )),
            _ => None,
        })
    }

    /// Random-stream key of a pair of sites.
    fn site_hash(key: crate::sitebonds::SiteKey) -> u64 {
        let ((ia, sa), (ib, sb)) = key;
        splitmix64(splitmix64(ia ^ ((sa as u64) << 48)) ^ ib ^ ((sb as u64) << 32))
    }

    /// `site_adhesion` (see `crate::sitebonds`): (1) every bond pulls, adds
    /// its Bell hazard and detaches once the hazard reaches its budget, or
    /// breaks beyond the range; (2) every `form_interval`, every free pair
    /// of sites in range attaches with its Poisson probability; the
    /// successes are committed in a fixed pseudo-random order while both
    /// sites have a free slot and no bond to the same partner. Bonds made
    /// this step act from the next one. Each cell's geometry and EPS level
    /// are computed once per call; distances are compared squared, and the
    /// one `sqrt` of a stretched bond serves force, load and pressure.
    /// Parallel over bonds / cells for large counts; results do not depend
    /// on the thread count.
    fn site_adhesion(&mut self, _fi: usize, threads: usize) {
        use crate::sitebonds::{site_key, SiteBody, SiteBond};
        let Some((params, form_interval)) = self.site_params() else {
            return;
        };
        let dt = self.dt();
        let (seed, step) = (self.seed, self.step_count);
        // per-cell cache: geometry (None = no sites) and EPS level
        let cells: Vec<Option<SiteBody>> = (0..self.agents.len())
            .map(|a| Self::site_body(&self.agents, &self.nodes, &self.bounds, a))
            .collect();
        let eps: Vec<f64> = self
            .agents
            .iter()
            .map(|ag| ag.property("eps_level").unwrap_or(0.0).clamp(0.0, 1.0))
            .collect();

        // ---- 1. existing bonds: force; Bell hazard; detach or break
        let mut ended: Vec<usize> = Vec::new();
        if !self.site_bonds.is_empty() {
            let n = self.site_bonds.len();
            let nth = if n < 4096 { 1 } else { threads.max(1).min(n) };
            let chunk = n.div_ceil(nth).max(1);
            let (cells_r, eps_r, params_r) = (&cells, &eps, &params);
            let bounds = &self.bounds;
            let k0dt = params.k0 * dt;
            let inv_f0 = 1.0 / params.f0;
            let work = move |ci: usize, part: &mut [SiteBond]| {
                // (node, force, pressure contribution)
                let mut out: Vec<(usize, V3, f64)> = Vec::with_capacity(part.len() * 4);
                let mut gone = Vec::new();
                for (k, bd) in part.iter_mut().enumerate() {
                    let (Some(ba), Some(bb)) = (cells_r[bd.a as usize], cells_r[bd.b as usize]) else {
                        gone.push(ci * chunk + k);
                        continue;
                    };
                    let (sa, sb) = (bd.sa as usize, bd.sb as usize);
                    let line = bounds.shortest_vector(bb.site(params_r, sb), ba.site(params_r, sa));
                    let d2 = vec3::dot(line, line);
                    let rest = ba.radius() + bb.radius();
                    let reach = rest + params_r.range;
                    if d2 > reach * reach {
                        gone.push(ci * chunk + k); // beyond the range
                        continue;
                    }
                    if d2 <= rest * rest {
                        // slack: no force, unloaded hazard
                        bd.hazard += k0dt;
                        if bd.hazard >= bd.budget {
                            gone.push(ci * chunk + k);
                        }
                        continue;
                    }
                    let d = d2.sqrt();
                    let e = 0.5 * (eps_r[bd.a as usize] + eps_r[bd.b as usize]);
                    let fmag = params_r.strength * e * (d - rest);
                    if k0dt > 0.0 {
                        bd.hazard += k0dt * (fmag * inv_f0).exp();
                        if bd.hazard >= bd.budget {
                            gone.push(ci * chunk + k);
                            continue;
                        }
                    }
                    if fmag == 0.0 {
                        continue;
                    }
                    let f = vec3::scale(fmag / d, line);
                    let (fa, na) = ba.spread(params_r, sa, f);
                    let (fb, nb) = bb.spread(params_r, sb, vec3::scale(-1.0, f));
                    // pressure: the split of |F| (no further sqrt)
                    let share = |body: &SiteBody, j: usize, slot: usize| match body {
                        SiteBody::Rod { .. } => {
                            let s = params_r.fraction(j);
                            if slot == 0 { (1.0 - s) * fmag } else { s * fmag }
                        }
                        SiteBody::Sphere { .. } => fmag,
                    };
                    for (slot, &(node, v)) in fa[..na].iter().enumerate() {
                        out.push((node, v, share(&ba, sa, slot)));
                    }
                    for (slot, &(node, v)) in fb[..nb].iter().enumerate() {
                        out.push((node, v, share(&bb, sb, slot)));
                    }
                }
                (out, gone)
            };
            let parts: Vec<(Vec<(usize, V3, f64)>, Vec<usize>)> = if nth == 1 {
                vec![work(0, &mut self.site_bonds)]
            } else {
                std::thread::scope(|scope| {
                    let hs: Vec<_> = self
                        .site_bonds
                        .chunks_mut(chunk)
                        .enumerate()
                        .map(|(ci, part)| scope.spawn(move || work(ci, part)))
                        .collect();
                    hs.into_iter()
                        .map(|h| h.join().expect("site bond thread"))
                        .collect()
                })
            };
            for (out, gone) in parts {
                for (node, f, pr) in out {
                    self.scratch_force[node] = vec3::add(self.scratch_force[node], f);
                    self.scratch_pressure[node] += pr;
                }
                ended.extend(gone);
            }
        }
        if !ended.is_empty() {
            ended.sort_unstable();
            for &k in ended.iter().rev() {
                let bd = self.site_bonds.swap_remove(k);
                self.site_bond_keys.remove(&bd.key());
            }
            self.site_bonds_broken += ended.len() as u64;
        }

        // ---- 2. attachment, every `form_interval`
        let every = ((form_interval / dt).round() as u64).max(1);
        if params.rate <= 0.0 || self.step_count % every != 0 {
            return;
        }
        let interval = every as f64 * dt;
        let agents = &self.agents;
        let bounds = &self.bounds;
        let present: Vec<(usize, SiteBody)> = cells
            .iter()
            .enumerate()
            .filter_map(|(a, c)| Some((a, (*c)?)))
            .collect();
        if present.len() < 2 {
            return;
        }
        // flat per-site bookkeeping (no hashing): slots in use, and the
        // partner ids already bonded at each site (u64::MAX = empty)
        let ns = params.sites.max(1);
        let slots = params.slots;
        let mut used: Vec<u16> = vec![0; agents.len() * ns];
        let mut partner: Vec<u64> = vec![u64::MAX; agents.len() * ns * slots];
        let add_partner = |used: &mut Vec<u16>, partner: &mut Vec<u64>, a: u32, j: u16, other: u64| {
            let si = a as usize * ns + j as usize;
            let u = used[si] as usize;
            if u < slots {
                partner[si * slots + u] = other;
            }
            used[si] += 1;
        };
        for bd in &self.site_bonds {
            add_partner(&mut used, &mut partner, bd.a, bd.sa, bd.id_b);
            add_partner(&mut used, &mut partner, bd.b, bd.sb, bd.id_a);
        }
        let has_partner = |used: &[u16], partner: &[u64], a: usize, j: usize, other: u64| {
            let si = a * ns + j;
            let u = (used[si] as usize).min(slots);
            partner[si * slots..si * slots + u].contains(&other)
        };
        let (lmax, rmax) = present.iter().fold((0.0f64, 0.0f64), |(l, r), (_, b)| {
            let len = match *b {
                SiteBody::Rod { d01, .. } => vec3::norm(d01),
                SiteBody::Sphere { .. } => 0.0,
            };
            (l.max(len), r.max(b.radius()))
        });
        let items: Vec<(u32, V3)> = present
            .iter()
            .enumerate()
            .map(|(k, (_, b))| (k as u32, bounds.into_bounds(b.centre())))
            .collect();
        let grid = crate::rodfield::CentreGrid::new(lmax + 2.0 * rmax + params.range, &items);
        let nth = if present.len() < 1024 {
            1
        } else {
            threads.max(1).min(present.len())
        };
        let chunk = present.len().div_ceil(nth).max(1);
        let (present_r, grid_r, items_r, eps_r, params_r) = (&present, &grid, &items, &eps, &params);
        let (used_r, partner_r) = (&used, &partner);
        let work = move |lo: usize, hi: usize| {
            // (commit order, bond) for every successful draw
            let mut out: Vec<(u64, SiteBond)> = Vec::new();
            let mut near: Vec<u32> = Vec::new();
            let mut pa: Vec<V3> = Vec::new();
            for ka in lo..hi {
                let (ia, ba) = present_r[ka];
                grid_r.near(items_r[ka].1, &mut near);
                near.sort_unstable();
                let na = ba.n_sites(params_r);
                pa.clear();
                pa.extend((0..na).map(|i| ba.site(params_r, i)));
                for &kb in &near {
                    if (kb as usize) <= ka {
                        continue;
                    }
                    let (ib, bb) = present_r[kb as usize];
                    let e = 0.5 * (eps_r[ia] + eps_r[ib]);
                    let p = params_r.form_probability(e, interval);
                    if p <= 0.0 {
                        continue;
                    }
                    let reach = params_r.range + ba.radius() + bb.radius();
                    let reach2 = reach * reach;
                    // b's sites in a's frame (no wrap inside a pair)
                    let shift = vec3::sub(
                        vec3::add(ba.centre(), bounds.shortest_vector(bb.centre(), ba.centre())),
                        bb.centre(),
                    );
                    let (id_a, id_b) = (agents[ia].id, agents[ib].id);
                    for (i, &pi) in pa.iter().enumerate() {
                        if used_r[ia * ns + i] as usize >= slots
                            || has_partner(used_r, partner_r, ia, i, id_b)
                        {
                            continue;
                        }
                        for j in 0..bb.n_sites(params_r) {
                            if used_r[ib * ns + j] as usize >= slots
                                || has_partner(used_r, partner_r, ib, j, id_a)
                            {
                                continue;
                            }
                            let dv = vec3::sub(vec3::add(bb.site(params_r, j), shift), pi);
                            if vec3::dot(dv, dv) >= reach2 {
                                continue; // gap >= range
                            }
                            let key = site_key((id_a, i as u16), (id_b, j as u16));
                            let h = Self::site_hash(key);
                            let mut rng = Rng::stream(seed ^ TAG_SITEBOND, step, h);
                            if rng.next_f64() < p {
                                // unit-exponential detachment budget
                                let budget = -(1.0 - rng.next_f64()).ln();
                                out.push((
                                    splitmix64(h ^ splitmix64(step)),
                                    SiteBond::new(
                                        ia as u32, ib as u32, id_a, id_b, i as u16, j as u16, budget,
                                    ),
                                ));
                            }
                        }
                    }
                }
            }
            out
        };
        let parts: Vec<Vec<(u64, SiteBond)>> = if nth == 1 {
            vec![work(0, present.len())]
        } else {
            std::thread::scope(|scope| {
                let hs: Vec<_> = (0..present.len())
                    .step_by(chunk)
                    .map(|lo| {
                        let hi = (lo + chunk).min(present.len());
                        scope.spawn(move || work(lo, hi))
                    })
                    .collect();
                hs.into_iter()
                    .map(|h| h.join().expect("site attachment thread"))
                    .collect()
            })
        };
        let mut fresh = parts.concat();
        // fixed pseudo-random order: who attaches first does not depend on
        // positions or on the thread count
        fresh.sort_by(|x, y| x.0.cmp(&y.0).then_with(|| x.1.key().cmp(&y.1.key())));
        for (_, bd) in fresh {
            let (ai, bi) = (bd.a as usize, bd.b as usize);
            if used[ai * ns + bd.sa as usize] as usize >= slots
                || used[bi * ns + bd.sb as usize] as usize >= slots
                || has_partner(&used, &partner, ai, bd.sa as usize, bd.id_b)
                || has_partner(&used, &partner, bi, bd.sb as usize, bd.id_a)
            {
                continue;
            }
            if self.site_bond_keys.insert(bd.key()) {
                add_partner(&mut used, &mut partner, bd.a, bd.sa, bd.id_b);
                add_partner(&mut used, &mut partner, bd.b, bd.sb, bd.id_a);
                self.site_bonds.push(bd);
                self.site_bonds_formed += 1;
            }
        }
    }

    /// At division of rod `a` into `a` (parent, re-laid) and `d`
    /// (daughter): each bond moves to the nearest site of the two new cells
    /// (`sitebonds::division_order`: ties go to the site nearer the
    /// partner). If that site is full or already bonded to the same
    /// partner, the bond is dropped (counted as ended). `moves` = (bond,
    /// `a` is side a, world position of the old site).
    fn move_site_bonds_on_division(&mut self, a: usize, d: usize, moves: &[(usize, bool, V3)]) {
        use crate::sitebonds::division_order;
        let Some((params, _)) = self.site_params() else {
            return;
        };
        let (Some(bp), Some(bdg)) = (
            Self::site_body(&self.agents, &self.nodes, &self.bounds, a),
            Self::site_body(&self.agents, &self.nodes, &self.bounds, d),
        ) else {
            return;
        };
        let (id_p, id_d) = (self.agents[a].id, self.agents[d].id);
        // candidate sites: (cell index, cell id, site, position)
        let mut cand: Vec<(usize, u64, u16, V3)> = Vec::new();
        for j in 0..bp.n_sites(&params) {
            cand.push((a, id_p, j as u16, bp.site(&params, j)));
        }
        for j in 0..bdg.n_sites(&params) {
            cand.push((d, id_d, j as u16, bdg.site(&params, j)));
        }
        let moving: std::collections::HashSet<usize> = moves.iter().map(|m| m.0).collect();
        // occupancy from the bonds that stay where they are
        let mut used: std::collections::HashMap<(u32, u16), usize> = std::collections::HashMap::new();
        let mut linked: std::collections::HashSet<(u64, u16, u64)> = std::collections::HashSet::new();
        for (k, bd) in self.site_bonds.iter().enumerate() {
            if moving.contains(&k) {
                continue;
            }
            *used.entry((bd.a, bd.sa)).or_default() += 1;
            *used.entry((bd.b, bd.sb)).or_default() += 1;
            linked.insert((bd.id_a, bd.sa, bd.id_b));
            linked.insert((bd.id_b, bd.sb, bd.id_a));
        }
        let mut dropped: Vec<usize> = Vec::new();
        for &(k, side_a, old) in moves {
            let bond = self.site_bonds[k];
            let (pi, ps, pid) = if side_a {
                (bond.b as usize, bond.sb, bond.id_b)
            } else {
                (bond.a as usize, bond.sa, bond.id_a)
            };
            let partner = Self::site_body(&self.agents, &self.nodes, &self.bounds, pi)
                .map(|b| b.site(&params, ps as usize))
                .unwrap_or(old);
            let dist: Vec<f64> = cand
                .iter()
                .map(|c| vec3::norm(self.bounds.shortest_vector(c.3, old)))
                .collect();
            let to_partner: Vec<f64> = cand
                .iter()
                .map(|c| vec3::norm(self.bounds.shortest_vector(c.3, partner)))
                .collect();
            let (ci, cid, cs, _) = cand[division_order(&dist, &to_partner)[0]];
            if used.get(&(ci as u32, cs)).copied().unwrap_or(0) >= params.slots
                || linked.contains(&(cid, cs, pid))
            {
                dropped.push(k);
                continue;
            }
            *used.entry((ci as u32, cs)).or_default() += 1;
            linked.insert((cid, cs, pid));
            let old_key = bond.key();
            let b = &mut self.site_bonds[k];
            if side_a {
                b.a = ci as u32;
                b.id_a = cid;
                b.sa = cs;
            } else {
                b.b = ci as u32;
                b.id_b = cid;
                b.sb = cs;
            }
            let new_key = b.key();
            if new_key != old_key {
                self.site_bond_keys.remove(&old_key);
                self.site_bond_keys.insert(new_key);
            }
        }
        if !dropped.is_empty() {
            dropped.sort_unstable();
            for &k in dropped.iter().rev() {
                let bd = self.site_bonds.swap_remove(k);
                self.site_bond_keys.remove(&bd.key());
            }
            self.site_bonds_broken += dropped.len() as u64;
        }
    }

    /// `rod_drag_anisotropy`: on each end node of a living rod, add
    /// `-(factor - 1) * gamma * v_perp` (`gamma` = summed friction
    /// constants, `v_perp` = the node's velocity across the rod axis).
    /// Extra drag `-(factor - 1) gamma v_perp` on rod end nodes and, with
    /// `scale_brownian`, `(sqrt(factor) - 1)` times the node's Brownian force
    /// across the axis, so the noise variance across the axis is `factor`
    /// times that along it, as the drag is (fluctuation-dissipation).
    fn rod_drag_anisotropy(&mut self, factor: f64, scale_brownian: bool) {
        let gamma: f64 = self
            .forces
            .iter()
            .map(|f| match *f {
                Force::Friction { constant } => constant,
                _ => 0.0,
            })
            .sum();
        let c = (factor - 1.0) * gamma;
        let noise = if scale_brownian { factor.sqrt() - 1.0 } else { 0.0 };
        if c == 0.0 && noise == 0.0 {
            return;
        }
        for a in 0..self.agents.len() {
            let Some((n0, n1)) = Self::rod_caps(&self.agents, a) else {
                continue;
            };
            let axis = self
                .bounds
                .shortest_vector(self.nodes[n1].body.position, self.nodes[n0].body.position);
            let l = vec3::norm(axis);
            if l <= 0.0 {
                continue;
            }
            let u = vec3::scale(1.0 / l, axis);
            let perp = |x: V3| vec3::sub(x, vec3::scale(vec3::dot(x, u), u));
            for n in [n0, n1] {
                let mut f = vec3::scale(-c, perp(self.nodes[n].body.velocity));
                if noise != 0.0 {
                    f = vec3::add(f, vec3::scale(noise, perp(self.scratch_brownian[n])));
                }
                self.scratch_force[n] = vec3::add(self.scratch_force[n], f);
            }
        }
    }

    /// Rod-rod (and, for `collisions_complete`, rod-sphere) contacts,
    /// parallel over rod spines. Each rod sums the forces on its own two end
    /// nodes from every overlapping rod; Java visits each pair once and
    /// pushes all four nodes, which gives the same totals. The pass walks the
    /// spine bonds (a compact array) rather than the agents.
    fn capsule_collisions(&mut self, force_index: usize, threads: usize) {
        let rod_species: Vec<bool> = self
            .species
            .iter()
            .map(|sp| matches!(sp.morphology, Morphology::Bacillus { .. }))
            .collect();
        let fid = self.forces[force_index].id();
        let feels: Vec<bool> = self.species.iter().map(|sp| sp.feels(fid)).collect();
        // spines of rods: (n0, n1)
        let spines: Vec<(u32, u32)> = self
            .bonds
            .iter()
            .filter(|b| b.kind == BondKind::Spine && b.resting_length > 0.0)
            .filter_map(|b| b.b.map(|x| (b.a, x)))
            .filter(|&(a, _)| {
                let sp = self.nodes[a as usize].species as usize;
                rod_species[sp] && feels[sp]
            })
            .collect();
        if spines.is_empty() {
            return;
        }
        // node -> its rod partner (u32::MAX if none)
        let mut partner = vec![u32::MAX; self.nodes.len()];
        for &(a, b) in &spines {
            partner[a as usize] = b;
            partner[b as usize] = a;
        }
        let (strength, sphere_k) = match self.forces[force_index] {
            Force::CompleteCollisions { k, .. } => (k, Some(k)),
            _ => (100.0, None),
        };
        let nodes = &self.nodes;
        let nbr_start = &self.nbr_start;
        let nbr_idx = &self.nbr_idx;
        let partner = &partner;
        let threads = threads.max(1).min(spines.len());
        let chunk = spines.len().div_ceil(threads).max(1);
        let parts: Vec<Vec<(usize, V3)>> = std::thread::scope(|scope| {
            let handles: Vec<_> = spines
                .chunks(chunk)
                .map(|part| {
                    scope.spawn(move || {
                        let mut out = Vec::new();
                        let mut seen: Vec<u32> = Vec::new();
                        let mut spheres: Vec<usize> = Vec::new();
                        for &(a, b) in part {
                            let (n0, n1) = (a as usize, b as usize);
                            seen.clear();
                            spheres.clear();
                            for &n in &[n0, n1] {
                                if n + 1 >= nbr_start.len() {
                                    continue;
                                }
                                for &j in &nbr_idx[nbr_start[n] as usize..nbr_start[n + 1] as usize]
                                {
                                    let ju = j as usize;
                                    if ju == n0 || ju == n1 {
                                        continue;
                                    }
                                    let pj = partner[ju];
                                    if pj != u32::MAX {
                                        // identify the other rod by its lower node index
                                        let key = j.min(pj);
                                        if !seen.contains(&key) {
                                            seen.push(key);
                                        }
                                    } else if sphere_k.is_some() && !spheres.contains(&ju) {
                                        spheres.push(ju);
                                    }
                                }
                            }
                            if seen.is_empty() && spheres.is_empty() {
                                continue;
                            }
                            let r_of = |x: usize, y: usize| {
                                let hi = if nodes[x].id > nodes[y].id { x } else { y };
                                nodes[hi].body.radius()
                            };
                            let r1 = r_of(n0, n1);
                            if let Some(k) = sphere_k {
                                for &j in &spheres {
                                    if let Some((fs, fa, fb)) =
                                        crate::morphology::point_segment_collision(
                                            nodes[j].body.position,
                                            nodes[j].body.radius(),
                                            nodes[n0].body.position,
                                            nodes[n1].body.position,
                                            nodes[n0].body.radius(),
                                            k,
                                        )
                                    {
                                        out.push((j, fs));
                                        out.push((n0, fa));
                                        out.push((n1, fb));
                                    }
                                }
                            }
                            for &key in &seen {
                                let m0 = key as usize;
                                let m1 = partner[m0] as usize;
                                let r2 = r_of(m0, m1);
                                if let Some((fa, fb)) = crate::morphology::segment_collision(
                                    nodes[n0].body.position,
                                    nodes[n1].body.position,
                                    r1,
                                    nodes[m0].body.position,
                                    nodes[m1].body.position,
                                    r2,
                                    strength,
                                ) {
                                    out.push((n0, fa));
                                    out.push((n1, fb));
                                }
                            }
                        }
                        out
                    })
                })
                .collect();
            handles
                .into_iter()
                .map(|h| h.join().expect("capsule thread"))
                .collect()
        });
        for part in parts {
            for (n, f) in part {
                self.scratch_force[n] = vec3::add(self.scratch_force[n], f);
                self.scratch_pressure[n] += vec3::norm(f);
            }
        }
    }

    // ------------------------------------------------------------------
    // Readbacks (what samplers / exporters / Vivarium ports read)
    // ------------------------------------------------------------------

    pub fn population(&self) -> usize {
        self.agents
            .iter()
            .filter(|a| a.alive && a.kind == AgentKind::Cell)
            .count()
    }

    pub fn agent_count(&self) -> usize {
        self.agents.len()
    }

    pub fn population_of(&self, species: usize) -> usize {
        self.agents
            .iter()
            .filter(|c| c.alive && c.species as usize == species)
            .count()
    }

    pub fn total_mass(&self) -> f64 {
        self.nodes.iter().map(|c| c.body.mass).sum()
    }

    /// Mean speed |v| over all nodes (um/s).
    pub fn mean_speed(&self) -> f64 {
        if self.nodes.is_empty() {
            return 0.0;
        }
        self.nodes
            .iter()
            .map(|c| vec3::norm(c.body.velocity))
            .sum::<f64>()
            / self.nodes.len() as f64
    }

    /// Cells per mL (1 mL = 1e12 um^3) - the density used in Figure 9.
    pub fn density_per_ml(&self) -> f64 {
        self.population() as f64 / (self.bounds.volume() * 1e-12)
    }

    /// Position of an agent's parent node.
    pub fn agent_position(&self, a: usize) -> V3 {
        self.nodes[self.agents[a].parent()].body.position
    }

    /// The parent node's body of agent `a`.
    pub fn body(&self, a: usize) -> &Sphere {
        &self.nodes[self.agents[a].parent()].body
    }
    pub fn body_mut(&mut self, a: usize) -> &mut Sphere {
        let n = self.agents[a].parent();
        &mut self.nodes[n].body
    }

    /// Total quantity of a chemical: field + all intracellular
    /// (`TotalChemicalQuantity`).
    pub fn total_chemical(&self, chem: usize) -> f64 {
        self.field.as_ref().map(|f| f.total(chem)).unwrap_or(0.0) + self.total_intracellular(chem)
    }
    pub fn total_intracellular(&self, chem: usize) -> f64 {
        self.agents.iter().map(|a| a.chem[chem]).sum()
    }
    pub fn total_extracellular(&self, chem: usize) -> f64 {
        self.field.as_ref().map(|f| f.total(chem)).unwrap_or(0.0)
    }
    pub fn extracellular_concentration(&self, chem: usize, p: V3) -> f64 {
        self.field
            .as_ref()
            .map(|f| f.concentration_at(chem, p))
            .unwrap_or(0.0)
    }
    /// Intracellular concentration of agent `a` (quantity / parent volume).
    pub fn intracellular_concentration(&self, a: usize, chem: usize) -> f64 {
        let v = self.body(a).volume();
        if v > 0.0 {
            self.agents[a].chem[chem] / v
        } else {
            0.0
        }
    }

    /// Number of distinct contacting node pairs right now.
    pub fn contact_pairs(&mut self) -> usize {
        let n = self.nodes.len();
        if n == 0 {
            return 0;
        }
        self.grid_valid = false;
        self.ensure_grid();
        let mut count = 0;
        for i in 0..n {
            let ci = &self.nodes[i];
            for &j in &self.nbr_idx[self.nbr_start[i] as usize..self.nbr_start[i + 1] as usize] {
                let j = j as usize;
                if j > i {
                    let cj = &self.nodes[j];
                    let d = vec3::norm(
                        self.bounds
                            .shortest_vector(ci.body.position, cj.body.position),
                    );
                    if d < ci.body.radius() + cj.body.radius() {
                        count += 1;
                    }
                }
            }
        }
        count
    }

    /// Run `f` with a fresh, exact neighbour list (devices that inspect contacts).
    pub fn with_ctx<R>(&mut self, f: impl FnOnce(&Ctx) -> R) -> R {
        if !self.nodes.is_empty() {
            self.ensure_grid();
        }
        self.rebuild_node_bonds();
        let ctx = self.ctx();
        f(&ctx)
    }
}

/// `eps_adhesion` bond cap, pass 1: for every node, the rank key
/// `(distance, node index)` of its `max_bonds`-th nearest partner within the
/// force's range - the cut-off a partner must not exceed. A node with fewer
/// partners, or one that does not feel the force, accepts every partner
/// (`(inf, u32::MAX)`). Pass 2 (the force loop) keeps a pair only when each
/// node is within the other's cut-off: the "mutual nearest" rule. It is
/// symmetric, so a pair pulls both nodes or neither (momentum is conserved),
/// and no node is pulled by more than `max_bonds` partners. Ranking by
/// (distance, index) makes the choice strict when distances tie.
fn eps_bond_cutoffs(
    f: &Force,
    env: &crate::forces::PairEnv,
    feels: &(dyn Fn(usize) -> bool + Sync),
    max_bonds: usize,
    nbr_start: &[u32],
    nbr_idx: &[u32],
    threads: usize,
) -> Vec<(f64, u32)> {
    let n = env.nodes.len();
    let none = (f64::INFINITY, u32::MAX);
    let one = |i: usize, keys: &mut Vec<(f64, u32)>| -> (f64, u32) {
        if !feels(i) || i + 1 >= nbr_start.len() {
            return none;
        }
        keys.clear();
        for &j in &nbr_idx[nbr_start[i] as usize..nbr_start[i + 1] as usize] {
            if let Some((r, _)) = f.eps_pair(env, i, j as usize) {
                keys.push((r, j));
            }
        }
        if keys.len() <= max_bonds {
            return none;
        }
        let cmp = |a: &(f64, u32), b: &(f64, u32)| a.0.total_cmp(&b.0).then(a.1.cmp(&b.1));
        keys.select_nth_unstable_by(max_bonds - 1, cmp);
        keys[max_bonds - 1]
    };
    let nth = threads.max(1).min(n.max(1));
    if nth == 1 || n < 1024 {
        let mut keys = Vec::new();
        return (0..n).map(|i| one(i, &mut keys)).collect();
    }
    let chunk = n.div_ceil(nth);
    let one = &one;
    std::thread::scope(|scope| {
        let hs: Vec<_> = (0..n)
            .step_by(chunk)
            .map(|lo| {
                scope.spawn(move || {
                    let mut keys = Vec::new();
                    (lo..(lo + chunk).min(n)).map(|i| one(i, &mut keys)).collect::<Vec<_>>()
                })
            })
            .collect();
        hs.into_iter()
            .flat_map(|h| h.join().expect("eps cut-off thread"))
            .collect()
    })
}

/// Is partner `j` at distance `r` within the cut-off `cut` = (distance,
/// index) of the node's `max_bonds`-th nearest partner?
#[inline]
fn within_cut(r: f64, j: u32, cut: (f64, u32)) -> bool {
    r < cut.0 || (r == cut.0 && j <= cut.1)
}

/// Volume of a sphere of the given diameter (helper for division tests).
pub fn sphere_volume(diameter: f64) -> f64 {
    volume_of_sphere(diameter / 2.0)
}

#[allow(dead_code)]
fn _assert_traits() {
    fn send<T: Send>() {}
    send::<World>();
    let _ = BoundaryContact {
        axis: 0,
        face: 0,
        point: ZERO,
        depth: 0.0,
    };
    let _ = Morphology::Sphere { diameter: 1.0 };
    let _ = BoundaryKind::Solid;
}

#[cfg(test)]
mod tests {
    use super::*;

    /// The Verlet skin is an optimisation only. Its invariant: at every step,
    /// every pair of nodes that is actually in contact appears in the
    /// (possibly stale) neighbour list. Checked against brute force O(N^2).
    #[test]
    fn verlet_list_always_contains_every_contact() {
        let mut w = World::new([12.0; 3], 42);
        w.define_constant("TIME_STEP", 0.1);
        w.define_constant("SPACE_BETWEEN_CELLS", 0.5);
        w.define_constant("PORT_NEIGHBOUR_SKIN", 1.5);
        w.add_force(Force::Collisions);
        w.add_force(Force::Brownian { constant: 2.4 });
        w.add_force(Force::Friction { constant: 2.0 });
        let s = w.add_species(Species::sphere("a", 1.0));
        w.populate(s, 400);
        w.threads = 2;
        let mut contacts_seen = 0;
        for _ in 0..200 {
            w.step();
            w.ensure_grid();
            let n = w.nodes.len();
            for i in 0..n {
                let list = &w.nbr_idx[w.nbr_start[i] as usize..w.nbr_start[i + 1] as usize];
                for j in 0..n {
                    if i == j {
                        continue;
                    }
                    let (a, b) = (&w.nodes[i].body, &w.nodes[j].body);
                    let d = vec3::norm(w.bounds.shortest_vector(a.position, b.position));
                    if d < a.radius() + b.radius() {
                        contacts_seen += 1;
                        assert!(
                            list.contains(&(j as u32)),
                            "contact {i}-{j} missing from list"
                        );
                    }
                }
            }
        }
        assert!(contacts_seen > 1000, "test needs a dense system");
        assert!(w.grid_rebuilds < 200, "skin should avoid per-step rebuilds");
    }

    /// Node reordering keeps agent <-> node <-> bond references consistent.
    #[test]
    fn reorder_and_compaction_keep_references_consistent() {
        let mut w = World::new([30.0; 3], 5);
        w.define_constant("TIME_STEP", 0.1);
        w.add_force(Force::Collisions);
        w.add_force(Force::Brownian { constant: 2.4 });
        w.add_force(Force::Friction { constant: 2.0 });
        let s = w.add_species(Species::sphere("a", 1.0));
        w.populate(s, 300);
        for _ in 0..50 {
            w.step();
        }
        for a in (0..w.agents.len()).step_by(3) {
            w.agents[a].alive = false;
        }
        w.compact();
        w.run_steps(20);
        for (i, a) in w.agents.iter().enumerate() {
            for &n in &a.nodes {
                assert_eq!(w.nodes[n as usize].agent as usize, i);
            }
        }
        assert_eq!(w.nodes.len(), w.agents.len());
    }
}
