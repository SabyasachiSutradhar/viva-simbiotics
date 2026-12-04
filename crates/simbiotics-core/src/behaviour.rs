//! Cell behaviours (`plugs.base.Behaviour` and `library.behaviour.*`) and
//! species (`plugs.base.CellSpecies` / `SpeciesTemplate`).
//!
//! Java contract kept here: every behaviour of every cell `run()`s against
//! the same committed state, and only afterwards are the results applied. In
//! this port `run` may write the cell's own *future* buffers (intracellular
//! chemicals, states) and the extracellular field's future. Anything that
//! touches bodies, other cells or the agent list is pushed as an [`Effect`]
//! into `Scratch::fx`; the world commits all effects after every cell has
//! run. This is exactly Java's `run()`/`apply()` split, with `apply()` folded
//! into the effect list.
//!
//! Each cell owns its own behaviour instances (cloned from the species
//! template at birth), so links and triggers can switch a behaviour on or off
//! in one cell only - as in Java.
//!
//! Where each behaviour lives:
//!
//! | Kind | Java class | Rust module |
//! |---|---|---|
//! | `ConstantGrowth`, `Mitosis` | `metabolism.*` | here |
//! | `Membrane`, `Secretor`, `Degrader`, `Toxicity` | `membrane.*` | here |
//! | `CellAdhesion`, `NonSpecific`, `Hertzian` | `aggregation.*` | `adhesion` |
//! | `RunTumble`, `Chemotaxis`, `RandomWalk` | `motility.*` | `motility` |
//! | `Conjugation`, `EpsSecretion`, `Properties` | `gene_transfer`, `eps`, `general` | `transfer` |
//! | `PressureDeath` | `death.PressureDeath` | here |
//! | `Gillespie`, `Ode`, `BooleanGrn`, `Reporter`, `BooleanReporter` | `metabolism`, `grn.systems`, `reporter` | `intracellular` |
//! | `Trigger`, `PeriodicAction` (and legacy `membrane.Sensor`) | `general.CellularTrigger`, `general.PeriodicAction` | `triggers` |

use crate::chemistry::Field;
use crate::json::Json;
use crate::rng::Rng;
use crate::world::{Ctx, Effect, Scratch, World};

/// `structures.MembraneFlux`.
#[derive(Clone, Debug, PartialEq)]
pub struct MembraneFlux {
    pub chem: usize,
    pub permeation: f64,
    /// true = passive (osmotic, down the gradient); false = active pump.
    pub osmotic: bool,
    /// Draw the transported amount from a Poisson distribution.
    pub poisson: bool,
    /// Use the Shepard-interpolated extracellular concentration.
    pub interpolated: bool,
}

/// One behaviour instance on one cell.
#[derive(Clone, Debug)]
pub struct Behaviour {
    /// `behaviour_id` (links, triggers and actions refer to it).
    pub id: String,
    pub active: bool,
    /// `inheritance_probability`: chance a daughter receives a copy.
    pub inheritance: f64,
    pub kind: Kind,
}

#[derive(Clone, Debug)]
pub enum Kind {
    // ---- M1: metabolism ----------------------------------------------------
    /// `ConstantGrowth(rate, deviation)`: mass += dt * U[rate(1-dev), rate(1+dev)].
    /// Port extension: with `specific`, `rate` is a specific rate mu (1/s)
    /// and the step adds dt * U[...] * mass, so growth scales with the
    /// cell's own mass and a daughter inherits mu, not an absolute rate.
    ConstantGrowth {
        rate: f64,
        deviation: f64,
        specific: bool,
    },
    /// `Mitosis`: divide when the morphology says so (cocci: volume >= 2 x
    /// volume at birth diameter; rods: length >= 2 x birth length + diameter).
    Mitosis,
    /// `Mitosis(action_id)`: divide, then execute the action on the parent.
    MitosisThen(Box<crate::triggers::Action>),

    // ---- M2: membrane ------------------------------------------------------
    /// `Membrane` with its `MembraneFlux`es.
    Membrane {
        fluxes: Vec<MembraneFlux>,
    },
    /// `Secretor(chem, rate)`: add U[0.75, 1.25] * rate * dt to the field.
    Secretor {
        chem: usize,
        rate: f64,
    },
    /// `Degrader(chem, rate)`. NOTE: Java adds `+amount` exactly like Secretor
    /// (the name notwithstanding); reproduced - give a negative rate to remove.
    Degrader {
        chem: usize,
        rate: f64,
    },
    /// `Toxicity(chem, threshold)`: die when extracellular conc > threshold.
    Toxicity {
        chem: usize,
        threshold: f64,
    },

    // ---- M3: aggregation ---------------------------------------------------
    CellAdhesion(Box<crate::adhesion::Adhesion>),
    NonSpecific(Box<crate::adhesion::NonSpecific>),
    Hertzian(Box<crate::adhesion::Hertzian>),

    // ---- M5: intracellular dynamics ----------------------------------------
    Gillespie(Box<crate::intracellular::Gillespie>),
    Ode(Box<crate::intracellular::Ode>),
    BooleanGrn(Box<crate::intracellular::BooleanGrn>),
    Reporter(Box<crate::intracellular::Reporter>),
    BooleanReporter(Box<crate::intracellular::BooleanReporter>),
    Sbml(Box<crate::sbml::Sbml>),
    Trigger(Box<crate::triggers::CellTrigger>),
    PeriodicAction(Box<crate::triggers::PeriodicAction>),

    // ---- M6: motility, gene transfer, death, EPS ---------------------------
    RunTumble(Box<crate::motility::RunTumble>),
    Chemotaxis(Box<crate::motility::Chemotaxis>),
    RandomWalk(Box<crate::motility::RandomWalk>),
    Conjugation(Box<crate::transfer::Conjugation>),
    /// Port extension (not in Java) - `random_death(rate)`: the cell dies
    /// with probability `rate * dt` each step (an exponential lifetime with
    /// mean 1/rate seconds).
    RandomDeath {
        rate: f64,
    },
    /// `PressureDeath(threshold)`: die when the summed contact force exceeds it.
    PressureDeath {
        threshold: f64,
    },
    EpsSecretion(Box<crate::transfer::EpsSecretion>),
    /// `EPSParticle.adhere` for EPS that `forms_bonds`.
    EpsAdhere,
    /// `CellularProperties`: a bag of named numbers other code reads.
    Properties(Vec<(String, f64)>),
}

impl Behaviour {
    pub fn new(id: &str, kind: Kind) -> Self {
        Behaviour {
            id: id.to_string(),
            active: true,
            inheritance: 1.0,
            kind,
        }
    }

    pub fn id(&self) -> &str {
        &self.id
    }
    pub fn is_active(&self) -> bool {
        self.active
    }
    pub fn set_active(&mut self, a: bool) {
        self.active = a;
    }

    /// The Java `behaviour_type` string.
    pub fn type_name(&self) -> &'static str {
        match &self.kind {
            Kind::ConstantGrowth { .. } => "constant_growth",
            Kind::Mitosis | Kind::MitosisThen(_) => "mitosis",
            Kind::Membrane { .. } => "membrane",
            Kind::Secretor { .. } => "secretor",
            Kind::Degrader { .. } => "degrader",
            Kind::Toxicity { .. } => "toxicity",
            Kind::CellAdhesion(_) => "cell_adhesion",
            Kind::NonSpecific(_) => "non_specific",
            Kind::Hertzian(_) => "hertzian",
            Kind::Gillespie(_) => "gillespie",
            Kind::Ode(_) => "differential_equations",
            Kind::BooleanGrn(_) => "boolean_grn",
            Kind::Reporter(_) => "reporter",
            Kind::BooleanReporter(_) => "boolean_reporter",
            Kind::Sbml(_) => "sbml",
            Kind::Trigger(_) => "trigger",
            Kind::PeriodicAction(_) => "periodic_action",
            Kind::RunTumble(_) => "run_tumble",
            Kind::Chemotaxis(_) => "chemotaxis",
            Kind::RandomWalk(_) => "random_walk",
            Kind::Conjugation(_) => "conjugation",
            Kind::PressureDeath { .. } => "pressure_death",
            Kind::RandomDeath { .. } => "random_death",
            Kind::EpsSecretion(_) => "eps_secretion",
            Kind::EpsAdhere => "eps_adhere",
            Kind::Properties(_) => "property_holder",
        }
    }

    // Convenience constructors (id = Java behaviour_type).
    pub fn constant_growth(rate: f64, deviation: f64) -> Self {
        Behaviour::new("constant_growth", Kind::ConstantGrowth { rate, deviation, specific: false })
    }
    pub fn mitosis() -> Self {
        Behaviour::new("mitosis", Kind::Mitosis)
    }
    pub fn membrane(fluxes: Vec<MembraneFlux>) -> Self {
        Behaviour::new("membrane", Kind::Membrane { fluxes })
    }
    pub fn secretor(chem: usize, rate: f64) -> Self {
        Behaviour::new("secretor", Kind::Secretor { chem, rate })
    }
    pub fn toxicity(chem: usize, threshold: f64) -> Self {
        Behaviour::new("toxicity", Kind::Toxicity { chem, threshold })
    }

    /// `Behaviour.execute()` -> `run()` (only when active). Results go to the
    /// agent's future buffers in `s` and to `s.fx`.
    pub fn run(
        &mut self,
        me: usize,
        ctx: &Ctx,
        s: &mut Scratch,
        field: &mut Option<Field>,
        rng: &mut Rng,
    ) {
        if !self.active {
            return;
        }
        let dt = ctx.dt;
        let agent = &ctx.agents[me];
        let node = &ctx.nodes[agent.parent()];
        match &mut self.kind {
            Kind::ConstantGrowth { rate, deviation, specific } => {
                let mut dm =
                    dt * (*rate - *rate * *deviation + rng.next_f64() * 2.0 * *rate * *deviation);
                if *specific {
                    dm *= crate::morphology::mass(agent, ctx.nodes);
                }
                if dm != 0.0 {
                    s.fx.push(Effect::ChangeMass(me, dm));
                }
            }
            Kind::Mitosis => {
                if ctx.ready_to_divide(me) {
                    s.fx.push(Effect::Divide(me));
                }
            }
            Kind::MitosisThen(action) => {
                if ctx.ready_to_divide(me) {
                    s.fx.push(Effect::Divide(me));
                    crate::triggers::exec(action, me, ctx, s, field, rng);
                }
            }
            Kind::Membrane { fluxes } => {
                if let Some(f) = field.as_mut() {
                    for fl in fluxes.iter() {
                        membrane_flux(fl, me, ctx, s, f, rng);
                    }
                }
            }
            Kind::Secretor { chem, rate } | Kind::Degrader { chem, rate } => {
                if let Some(f) = field.as_mut() {
                    let amount = *rate - *rate / 4.0 + (*rate / 2.0) * rng.next_f64();
                    f.add_quantity(*chem, node.body.position, amount * dt);
                }
            }
            Kind::Toxicity { chem, threshold } => {
                if let Some(f) = field.as_ref() {
                    if f.concentration_at(*chem, node.body.position) > *threshold {
                        s.fx.push(Effect::Kill(me));
                    }
                }
            }
            Kind::CellAdhesion(a) => crate::adhesion::run_adhesion(a, me, ctx, s, rng),
            Kind::NonSpecific(n) => crate::adhesion::run_non_specific(n, me, ctx, s, rng),
            Kind::Hertzian(h) => crate::adhesion::run_hertzian(h, me, ctx, s, rng),
            Kind::Gillespie(g) => crate::intracellular::run_gillespie(g, me, ctx, s, field, rng),
            Kind::Ode(o) => crate::intracellular::run_ode(o, me, ctx, s, field),
            Kind::BooleanGrn(g) => crate::intracellular::run_boolean_grn(g, ctx, s),
            Kind::Reporter(r) => crate::intracellular::run_reporter(r, me, s),
            Kind::BooleanReporter(r) => crate::intracellular::run_boolean_reporter(r, me, s),
            Kind::Sbml(x) => crate::sbml::run_sbml(x, me, ctx, s, field),
            Kind::Trigger(t) => crate::triggers::run_cell_trigger(t, me, ctx, s, field, rng),
            Kind::PeriodicAction(p) => {
                crate::triggers::run_periodic_action(p, me, ctx, s, field, rng)
            }
            Kind::RunTumble(r) => crate::motility::run_run_tumble(r, me, ctx, s, rng),
            Kind::Chemotaxis(c) => crate::motility::run_chemotaxis(c, me, ctx, s, field, rng),
            Kind::RandomWalk(r) => crate::motility::run_random_walk(r, me, ctx, s, rng),
            Kind::Conjugation(c) => crate::transfer::run_conjugation(c, me, ctx, s, rng),
            Kind::PressureDeath { threshold } => {
                if ctx.pressure_of(me) > *threshold {
                    s.fx.push(Effect::Kill(me));
                }
            }
            Kind::RandomDeath { rate } => {
                if *rate > 0.0 && rng.next_f64() < *rate * ctx.dt {
                    s.fx.push(Effect::Kill(me));
                }
            }
            Kind::EpsSecretion(e) => crate::transfer::run_eps(e, me, ctx, s, rng),
            Kind::EpsAdhere => crate::transfer::run_eps_adhere(me, ctx, s),
            Kind::Properties(_) => {}
        }
    }

    /// Does this behaviour need the contact / neighbour list during `run`?
    pub fn needs_contacts(&self) -> bool {
        match &self.kind {
            Kind::CellAdhesion(_)
            | Kind::NonSpecific(_)
            | Kind::Hertzian(_)
            | Kind::Conjugation(_)
            | Kind::EpsAdhere => true,
            Kind::EpsSecretion(_) => true,
            Kind::Trigger(_) | Kind::PeriodicAction(_) => true,
            Kind::RunTumble(r) => r.needs_neighbours(),
            _ => false,
        }
    }

    /// Neighbour reach this behaviour needs (sets the neighbour-list cutoff).
    pub fn range(&self, max_radius: f64) -> f64 {
        match &self.kind {
            Kind::NonSpecific(n) => n.range_factor * max_radius,
            Kind::Hertzian(h) => h.range_factor,
            _ => 2.0 * max_radius,
        }
    }

    /// `Behaviour.divide(ratio)` -> `getCopy()`: the daughter's instance.
    pub fn divided_copy(&self) -> Behaviour {
        let mut c = self.clone();
        match &mut c.kind {
            Kind::CellAdhesion(a) => {
                a.surface_bonds = 0;
                a.cell_bonds = 0;
            }
            Kind::Trigger(t) => t.reset_for_daughter(),
            Kind::Sbml(x) => x.initialised = true,
            _ => {}
        }
        c
    }

    /// `Behaviour.setAgent`: create the states this behaviour needs.
    pub fn install(&self, a: &mut crate::agent::Agent, chems: &[crate::chemistry::ChemicalDef]) {
        crate::intracellular::install_states(&self.kind, a, chems);
        if let Kind::Properties(p) = &self.kind {
            for (k, v) in p {
                a.set_property(k, *v);
            }
        }
    }

    /// Binding sites this behaviour puts on the cell surface.
    pub fn sites(&self) -> Vec<String> {
        match &self.kind {
            Kind::CellAdhesion(a) => a.sites.clone(),
            _ => Vec::new(),
        }
    }
}

/// Knuth's Poisson sampler, as in `MembraneFlux.getPoisson`.
pub fn poisson(lambda: f64, rng: &mut Rng) -> f64 {
    if lambda <= 0.0 {
        return 0.0;
    }
    if lambda > 500.0 {
        // exp(-lambda) underflows; Java would loop forever-ish. Normal approx.
        return (lambda + lambda.sqrt() * rng.normal()).round().max(0.0);
    }
    let l = (-lambda).exp();
    let mut p = 1.0;
    let mut k = 0u64;
    loop {
        k += 1;
        p *= rng.next_f64();
        if p <= l {
            break;
        }
    }
    (k - 1) as f64
}

/// `MembraneFlux.passiveMechanism` / `activeMechanism`.
///
/// Passive (faithful to Java, including `dt` appearing twice):
/// `D = P * dt;  amount = D * (C_out - C_in) * surface_area * dt`.
/// Active: `amount = P * dt` pumped inward (negative = outward).
/// Both are clamped to the *future* quantity available on the source side.
fn membrane_flux(
    fl: &MembraneFlux,
    me: usize,
    ctx: &Ctx,
    s: &mut Scratch,
    field: &mut Field,
    rng: &mut Rng,
) {
    let dt = ctx.dt;
    let agent = &ctx.agents[me];
    let node = &ctx.nodes[agent.parent()];
    let pos = node.body.position;
    let c = fl.chem;
    let mut amount;
    if fl.osmotic {
        let c_out = if fl.interpolated {
            field.sheppard_concentration(c, pos)
        } else {
            field.concentration_at(c, pos)
        };
        let vol = ctx.volume_of(me);
        let c_in = if vol > 0.0 { agent.chem[c] / vol } else { 0.0 };
        let diff = c_out - c_in;
        if diff == 0.0 {
            return;
        }
        let d = fl.permeation * dt;
        amount = d * diff * node.body.surface_area() * dt;
    } else {
        amount = fl.permeation * dt;
    }
    if fl.poisson {
        let sign = if amount >= 0.0 { 1.0 } else { -1.0 };
        amount = sign * poisson(amount.abs(), rng);
    }
    let ext_avail = if fl.interpolated && !fl.osmotic {
        field.sheppard_concentration(c, pos) * field.voxel_volume()
    } else {
        field.future_at(c, pos)
    };
    if amount > 0.0 && ext_avail < amount {
        amount = if fl.poisson {
            ext_avail.floor()
        } else {
            ext_avail
        };
    }
    let int_avail = s.chem_future[c];
    if amount < 0.0 && int_avail < -amount {
        amount = if fl.poisson && fl.osmotic {
            -int_avail.floor()
        } else {
            -int_avail
        };
    }
    s.chem_future[c] += amount;
    field.add_quantity(c, pos, -amount);
}

/// `CellSpecies(name, colour, morphology, behaviours...)`.
#[derive(Clone, Debug)]
pub struct Species {
    pub name: String,
    pub morphology: crate::morphology::Morphology,
    pub density: f64,
    pub behaviours: Vec<Behaviour>,
    /// Force ids this species does not feel (`Geometry.addForceImmunity`).
    pub immune_to: Vec<String>,
    /// Binding sites on the surface (for adhesion / specific interactions).
    pub sites: Vec<String>,
    /// Initial states (`the_states`).
    pub states: Vec<crate::agent::State>,
    pub links: Vec<crate::links::Link>,
    /// Initial intracellular quantities by chemical index.
    pub initial_chem: Vec<(usize, f64)>,
    pub kind: crate::agent::AgentKind,
    pub colour: [u8; 4],
    /// `Geometry.adherence` (used by the adhesive collision solver).
    pub adherence: f64,
}

impl Species {
    pub fn sphere(name: &str, diameter: f64) -> Self {
        Species {
            name: name.to_string(),
            morphology: crate::morphology::Morphology::Sphere { diameter },
            density: 1.0,
            behaviours: Vec::new(),
            immune_to: Vec::new(),
            sites: Vec::new(),
            states: Vec::new(),
            links: Vec::new(),
            initial_chem: Vec::new(),
            kind: crate::agent::AgentKind::Cell,
            colour: [115, 156, 220, 175],
            adherence: 1.0,
        }
    }

    pub fn feels(&self, force_id: &str) -> bool {
        !self.immune_to.iter().any(|f| f == force_id)
    }

    /// Diameter of one node of this morphology.
    pub fn diameter(&self) -> f64 {
        self.morphology.node_diameter()
    }
}

impl Behaviour {
    /// Parse one behaviour. `type` (or Java's `behaviour_type`) selects the
    /// class; `id` defaults to the type (Java `behaviour_id`). Parameter
    /// names are the Java field names, with a few friendlier aliases.
    pub fn from_json(j: &Json, w: &World) -> Result<Behaviour, String> {
        let t = j.s("type", j.s("behaviour_type", ""));
        let id = j.s("id", j.s("behaviour_id", t)).to_string();
        let chem = |key: &str| -> Result<usize, String> {
            let name = j.s(key, j.s("chemical_id", ""));
            crate::spec::chem(w, name)
        };
        let kind = match t {
            "constant_growth" => Kind::ConstantGrowth {
                rate: j.f("rate", j.f("growth_rate", 0.1)),
                deviation: j.f("deviation", w.constants.get("DEFAULT_GROWTH_DEVIATION")),
                specific: j.b("specific", false),
            },
            "mitosis" => match j.s("action_id", "") {
                "" => Kind::Mitosis,
                a => Kind::MitosisThen(Box::new(
                    crate::triggers::resolve_actions(a, w)?
                        .into_iter()
                        .next()
                        .ok_or("mitosis: empty action")?,
                )),
            },
            "membrane" => {
                let mut fluxes = Vec::new();
                let list = if j.get("fluxes").is_some() {
                    j.arr("fluxes")
                } else {
                    j.arr("membrane_fluxes")
                };
                for f in list {
                    let name = f.s("chemical", f.s("chemical_id", ""));
                    let c = crate::spec::chem(w, name)?;
                    let osmotic = match f.get("transport").and_then(Json::as_str) {
                        Some(tt) => tt.eq_ignore_ascii_case("passive"),
                        None => f.b("osmotic", true),
                    };
                    fluxes.push(MembraneFlux {
                        chem: c,
                        permeation: f.f(
                            "permeation",
                            f.f("permeation_coefficient", w.chemicals[c].diffusion),
                        ),
                        osmotic,
                        poisson: f.b("poisson", false),
                        interpolated: f.b("interpolated", false),
                    });
                }
                Kind::Membrane { fluxes }
            }
            "secretor" => Kind::Secretor {
                chem: chem("chemical")?,
                rate: j.f("rate", j.f("secretion_rate", 0.0)),
            },
            "degrader" => Kind::Degrader {
                chem: chem("chemical")?,
                rate: j.f("rate", j.f("degradation_rate", 0.0)),
            },
            "toxicity" => Kind::Toxicity {
                chem: chem("chemical")?,
                threshold: j.f("threshold", 0.0),
            },
            "random_death" | "death_rate" => Kind::RandomDeath {
                rate: j.f("rate", j.f("death_rate", 0.0)),
            },
            "pressure_death" => Kind::PressureDeath {
                threshold: j.f("threshold", 0.0),
            },
            "cell_adhesion" | "non_specific" | "hertzian" => crate::adhesion::from_json(t, j, w)?,
            "gillespie"
            | "differential_equations"
            | "ode_grn"
            | "boolean_grn"
            | "reporter"
            | "boolean_reporter" => crate::intracellular::from_json(t, j, w)?,
            "trigger" | "periodic_action" | "sensor" => {
                crate::triggers::behaviour_from_json(t, j, w)?
            }
            "run_tumble" | "chemotaxis" | "random_walk" => crate::motility::from_json(t, j, w)?,
            "conjugation"
            | "eps_secretion"
            | "eps_adhere"
            | "property_holder"
            | "cellular_properties" => crate::transfer::from_json(t, j, w)?,
            "sbml" => crate::sbml::from_json(j, w)?,
            other => return Err(format!("unknown behaviour type '{other}'")),
        };
        Ok(Behaviour {
            id,
            active: j.b("active", true),
            inheritance: j.f("inheritance_probability", j.f("inheritance", 1.0)),
            kind,
        })
    }
}
