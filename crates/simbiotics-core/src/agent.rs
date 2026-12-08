//! The three tables a Simbiotics world is made of.
//!
//! * [`Node`] = Java `plugs.base.Geometry`: one physical sphere. Physics
//!   (forces, Verlet, collisions, boundaries) works on nodes only.
//! * [`Agent`] = Java `plugs.base.Agent` / `library.agents.{Cell, EPSParticle,
//!   SoluteParticle}`: the biological individual. It owns one or more nodes
//!   (1 for a coccus; 2 joined by a spine bond for a rod; n for chains and
//!   branches), its behaviours, states, links and intracellular chemicals.
//! * [`Bond`] = Java `core.objects.PhysicalBond`: a spring between two nodes
//!   (cell-cell adhesion, the spine of a rod, EPS tethers, DNA
//!   hybridisation) or between a node and a fixed surface point
//!   (cell-surface adhesion).

use crate::geometry::Sphere;
use crate::vec3::V3;

/// Which wall a node touched in the last boundary pass
/// (Java `Geometry.getBoundaryData()` + "surface_contact_point"/"depth").
#[derive(Clone, Debug, PartialEq)]
pub struct BoundaryContact {
    pub axis: u8,
    pub face: u8,
    pub point: V3,
    pub depth: f64,
}

#[derive(Clone, Debug)]
pub struct Node {
    pub id: u64,
    /// Index of the owning agent in `World::agents`.
    pub agent: u32,
    /// The owner's species (cached here so physics never touches agents).
    pub species: u16,
    /// Part of a multi-node body (rod, chain, branch).
    pub multi: bool,
    pub body: Sphere,
    pub boundary: Option<BoundaryContact>,
    /// `PhysicalNode.geometric`: non-geometric nodes (surface anchors, chemical
    /// interfaces) do not collide.
    pub geometric: bool,
    /// Unit vector used by rods and motility (`Geometry.direction`).
    pub direction: V3,
    /// `Geometry.wrapped`: net crossings of each periodic boundary.
    pub wrapped: [i32; 3],
    /// Set when the node touched a `NoReturn` face this step.
    pub escaped: bool,
    /// Counting faces crossed this step: bit `2 * axis + face` (face 0 =
    /// MIN, 1 = MAX). A mask, so a node crossing faces on two axes in one
    /// step counts on both (as Java, which counts per axis).
    pub crossed: u8,
}

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum AgentKind {
    Cell,
    /// `library.agents.EPSParticle` (extracellular polymeric substance).
    Eps,
    /// `library.agents.SoluteParticle` (an explicitly simulated molecule).
    Solute,
}

impl AgentKind {
    pub fn name(&self) -> &'static str {
        match self {
            AgentKind::Cell => "cell",
            AgentKind::Eps => "eps",
            AgentKind::Solute => "solute",
        }
    }
}

/// `plugs.base.State`: a named value with a double buffer (`setValue` writes
/// the future, `update` commits) and an on/off `active` flag.
#[derive(Clone, Debug, PartialEq)]
pub struct State {
    pub name: String,
    /// "state", "chemical" (mirrors an intracellular chemical), "mass", "gene", ...
    pub kind: String,
    pub active: bool,
    pub value: f64,
    pub future: f64,
    pub future_active: bool,
    /// Value at the last chemical sync (`Cell.species_quantity`).
    pub snapshot: f64,
    /// False for a pure on/off state (Java `State` with no data): samples
    /// then report its activity as 1/0.
    pub has_data: bool,
}

impl State {
    pub fn new(name: &str, kind: &str, value: f64, active: bool) -> Self {
        State {
            name: name.to_string(),
            kind: kind.to_string(),
            active,
            value,
            future: value,
            future_active: active,
            snapshot: value,
            has_data: true,
        }
    }
    /// An on/off state without a value.
    pub fn flag(name: &str, active: bool) -> Self {
        let mut s = State::new(name, "state", 0.0, active);
        s.has_data = false;
        s
    }
    /// `setValue`: write the future value (committed by `update`).
    pub fn set(&mut self, v: f64) {
        self.future = v;
    }
    /// `Species.addData`: accumulate into the future value.
    pub fn add(&mut self, dv: f64) {
        self.future += dv;
    }
    /// `setActive` is immediate in Java (the flag is not double-buffered).
    pub fn set_active(&mut self, a: bool) {
        self.active = a;
        self.future_active = a;
    }
    pub fn update(&mut self) {
        self.value = self.future;
        self.active = self.future_active;
    }
}

#[derive(Clone, Debug)]
pub struct Agent {
    pub id: u64,
    pub species: u16,
    pub kind: AgentKind,
    /// Node indices; `nodes[0]` is the parent geometry.
    pub nodes: Vec<u32>,
    pub behaviours: Vec<crate::behaviour::Behaviour>,
    pub states: Vec<State>,
    pub links: Vec<crate::links::Link>,
    /// Intracellular quantity per world chemical (committed / future).
    pub chem: Vec<f64>,
    pub chem_future: Vec<f64>,
    /// Binding sites displayed on the surface (`BindingSite.site_id`).
    pub sites: Vec<String>,
    pub creation_time: f64,
    pub alive: bool,
    pub colour: [u8; 4],
    /// Free-form per-cell properties (`CellularProperties`).
    pub properties: Vec<(String, f64)>,
    /// Capsule body state (`CapsularBody`), for rod-shaped cells.
    pub rod: Option<Rod>,
}

/// `CapsularBody` bookkeeping: two end spheres joined by a spine bond.
/// Volume is `pi r^2 (L + cap r)`: a cylinder plus the two hemispherical
/// end caps. The correct capsule has `cap = 4/3`; Java writes `(4/3)*r`,
/// which is integer division, so Java's rods have `cap = 1`. `cap` is the
/// world's `PORT_SPHERE_MASS_PREFACTOR` (4/3 by default, 1 in mode base),
/// the same factor that sets a sphere's volume `cap pi r^3`. Node masses
/// are half the body mass each.
#[derive(Clone, Copy, Debug, PartialEq)]
pub struct Rod {
    /// Spine length (centre-to-centre distance at rest).
    pub length: f64,
    pub birth_length: f64,
    pub mass: f64,
    pub radius: f64,
    pub density: f64,
    /// End-cap volume factor: 4/3 (a true capsule) or 1 (Java).
    pub cap: f64,
}

impl Rod {
    pub fn volume(&self) -> f64 {
        std::f64::consts::PI * self.radius * self.radius * (self.length + self.cap * self.radius)
    }
    pub fn surface_area(&self) -> f64 {
        2.0 * std::f64::consts::PI * self.radius * (2.0 * self.radius + self.length)
    }
    /// `CapsularBody.setMass` -> `updateLengthFromMass`.
    pub fn set_mass(&mut self, mass: f64) {
        self.mass = mass;
        self.length = (mass / self.density) / (std::f64::consts::PI * self.radius * self.radius)
            - self.cap * self.radius;
    }
}

impl Agent {
    pub fn parent(&self) -> usize {
        self.nodes[0] as usize
    }
    pub fn state(&self, name: &str) -> Option<&State> {
        self.states.iter().find(|s| s.name == name)
    }
    pub fn state_mut(&mut self, name: &str) -> Option<&mut State> {
        self.states.iter_mut().find(|s| s.name == name)
    }
    pub fn state_index(&self, name: &str) -> Option<usize> {
        self.states.iter().position(|s| s.name == name)
    }
    pub fn behaviour_index(&self, id: &str) -> Option<usize> {
        self.behaviours.iter().position(|b| b.id() == id)
    }
    pub fn property(&self, name: &str) -> Option<f64> {
        self.properties.iter().find(|p| p.0 == name).map(|p| p.1)
    }
    pub fn set_property(&mut self, name: &str, v: f64) {
        if let Some(p) = self.properties.iter_mut().find(|p| p.0 == name) {
            p.1 = v;
        } else {
            self.properties.push((name.to_string(), v));
        }
    }
}

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum BondKind {
    CellCell,
    CellSurface,
    CellEps,
    /// The spine of a capsule / chain (`setBondGeometry("tubular")`).
    Spine,
    /// Bond between two segments of a branching body.
    Branch,
    Hybridisation,
}

impl BondKind {
    pub fn name(&self) -> &'static str {
        match self {
            BondKind::CellCell => "cell_cell",
            BondKind::CellSurface => "cell_surface",
            BondKind::CellEps => "cell_eps",
            BondKind::Spine => "spine",
            BondKind::Branch => "branch",
            BondKind::Hybridisation => "hybridisation",
        }
    }
}

/// `PhysicalBond`. `b == None` means the far end is a fixed surface point.
#[derive(Clone, Debug)]
pub struct Bond {
    pub id: u64,
    pub kind: BondKind,
    pub a: u32,
    pub b: Option<u32>,
    pub anchor: V3,
    pub spring_constant: f64,
    pub extension_percentage: f64,
    pub spring_offset: f64,
    /// 0 = `getRestingLength()` uses r_a + r_b.
    pub resting_length: f64,
    pub unbreakable: bool,
    pub interaction: String,
    // state computed each step by `run`
    pub extension: f64,
    pub orientation: V3,
    pub alive: bool,
}

impl Bond {
    pub fn other(&self, n: u32) -> Option<u32> {
        if self.a == n {
            self.b
        } else {
            Some(self.a)
        }
    }
    pub fn involves(&self, n: u32) -> bool {
        self.a == n || self.b == Some(n)
    }
}
