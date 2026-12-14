//! Build a [`World`] from a JSON model spec - this port's model format.
//!
//! Every section mirrors a `define*` call of a Java `Model.build()`; the
//! sections are applied in the same order Java's build/initialisation runs.
//! See `docs/SPEC.md` for the full reference. Abbreviated:
//!
//! ```json
//! {
//!   "domain": {"size": [x, y, z]},                       // defineWorldSize
//!   "seed": 1, "threads": 2, "output_dir": "results/",
//!   "constants": {"TIME_STEP": 0.1},                      // defineConstant
//!   "physics": {"dimensions": 2, "axis": "y", "plane": 0},// StandardPhysics2D
//!   "boundaries": {"y": {"min": "solid", "max": "inactive"}, "x": "cyclical"},
//!   "surface_properties": [{"id": "glass", "surface_structures": "s1 AND s2"}],
//!   "surfaces": {"y": {"min": "s1 AND s2"}},              // AdhesiveProperty on a face
//!   "forces": [{"type": "collisions"}, {"type": "brownian", "constant": 2.4}],
//!   "chemicals": [{"name": "S1", "diffusion": 1, "degradation": 0}],
//!   "diffusion": {"type": "standard", "depth": 4},        // defineDiffusion
//!   "initial_chemicals": [...], "chemical_interfaces": [...],
//!   "interaction_mechanisms": [...], "interactions": [...],
//!   "conditions": [...], "actions": [...],                // trigger library
//!   "behaviours": [...], "states": [...], "links": [...], // libraries (by id)
//!   "species": [{"name": "a", "morphology": {"type": "coccus", "radius": 0.5},
//!                "behaviours": ["growth", {...}], "states": [...], "links": [...]}],
//!   "populations": [...], "cells": [...], "initial_conditions": [...],
//!   "devices": [...], "exporters": [...], "schedules": [...]
//! }
//! ```
//!
//! A Simbiotics GUI model (`examples/models/*.json`) is converted to this
//! format first (`simbiotics_json`), so `world_from_json` accepts both.

use crate::agent::{AgentKind, State};
use crate::behaviour::{Behaviour, Species};
use crate::boundary::BoundaryKind;
use crate::chemistry::{ChemicalDef, ChemicalInterface, DiffusionMode};
use crate::forces::Force;
use crate::json::Json;
use crate::morphology::Morphology;
use crate::world::World;

pub type SpecResult<T> = Result<T, String>;

pub fn axis(a: &str) -> SpecResult<usize> {
    match a.to_ascii_lowercase().as_str() {
        "x" | "0" => Ok(0),
        "y" | "1" => Ok(1),
        "z" | "2" => Ok(2),
        _ => Err(format!("unknown axis '{a}' (use x, y or z)")),
    }
}

pub fn face(f: &str) -> SpecResult<usize> {
    match f.to_ascii_lowercase().as_str() {
        "min" => Ok(0),
        "max" => Ok(1),
        _ => Err(format!("unknown face '{f}' (use min or max)")),
    }
}

/// Resolve a chemical by name (error if missing).
pub fn chem(w: &World, name: &str) -> SpecResult<usize> {
    w.chemical_index(name)
        .ok_or_else(|| format!("unknown chemical '{name}'"))
}

pub fn colour(j: &Json, default: [u8; 4]) -> [u8; 4] {
    match j.get("colour").or_else(|| j.get("color")) {
        Some(Json::Arr(a)) if a.len() >= 3 => {
            let c = |i: usize, d: u8| {
                a.get(i)
                    .and_then(Json::as_f64)
                    .map(|v| v.clamp(0.0, 255.0) as u8)
                    .unwrap_or(d)
            };
            [
                c(0, default[0]),
                c(1, default[1]),
                c(2, default[2]),
                c(3, 255),
            ]
        }
        Some(o @ Json::Obj(_)) => [
            o.f("r", default[0] as f64) as u8,
            o.f("g", default[1] as f64) as u8,
            o.f("b", default[2] as f64) as u8,
            o.f("a", 255.0) as u8,
        ],
        _ => default,
    }
}

pub fn force_from_json(f: &Json) -> SpecResult<Force> {
    let t = f.s("type", f.s("id", ""));
    let lower = t.to_ascii_lowercase();
    // A misspelled parameter would otherwise load and run at its default.
    if let Some(allowed) = crate::keys::force(&lower) {
        crate::keys::check(&format!("force '{t}'"), f, allowed)?;
        if lower == "species_pairs" || lower == "species_interactions" {
            for p in f.arr("pairs") {
                crate::keys::check(
                    &format!("force '{t}': pair"),
                    p,
                    crate::keys::SPECIES_PAIR,
                )?;
            }
        }
    }
    let c = f.f("constant", 0.0);
    Ok(match lower.as_str() {
        "collisions" | "collisions_range" => Force::Collisions,
        "geometric_collisions" | "geometry_collisions" => Force::CompleteCollisions {
            k: f.f("k", 50.0),
            range: 10.0,
        },
        "collisions_extended" | "collisions_capsular" | "capsule_collisions" => {
            Force::CapsuleCollisions {
                max_range: f.f("max_range", 10.0),
            }
        }
        "collisions_complete" => Force::CompleteCollisions {
            k: f.f("k", 50.0),
            range: f.f("range", 20.0),
        },
        "physical_bonds" | "physical_bonds_rigid" | "rigid_bonds" => Force::RigidBonds,
        "rotational_drag" => Force::Brownian {
            constant: f.f("brownian_constant", c),
        },
        "interactions" | "interactions_force" | "bonds" => Force::Interactions,
        "brownian" => Force::Brownian {
            constant: f.f("brownian_constant", c),
        },
        "friction" | "friction_hertzian" => Force::Friction {
            constant: f.f("friction_constant", c),
        },
        "gravity" => Force::Gravity {
            constant: f.f("gravity_constant", c),
        },
        "stokes_law" | "stokes" => Force::StokesLaw {
            viscosity: f.f("dynamic_viscosity", f.f("viscosity", c)),
        },
        "random_walk" | "random_walk_force" => Force::RandomWalk {
            constant: f.f("brownian_constant", c),
            rate: f.f("rate", 0.0),
        },
        "collisions_nonspecific" | "nonspecific" | "non_specific" => Force::NonSpecific {
            p_adhesion: f.f("p_adhesion", 1.0),
            range_factor: f.f("range_factor", 2.0),
            spring_constant: f.f("spring_constant", 40.0),
        },
        "collisions_hertzian" | "hertzian" => Force::Hertzian {
            p_interaction: f.f("p_interaction", 100.0),
            range_factor: f.f("range_factor", 3.0),
            spring_constant: f.f("spring_constant", 80.0),
        },
        "dlvo" => Force::Dlvo {
            ces: f.f("ces", f.f("Ces", 1e-10)),
            cvdw: f.f("cvdw", f.f("CvdW", 1e-13)),
            kappa: f.f("k", f.f("kappa", 50.0)),
        },
        "collisions_adhesive" | "adhesive_collisions" => Force::AdhesiveCollisions,
        "collisions_solid" | "solid_collisions" | "solid_adhesive_collisions" => {
            Force::SolidCollisions
        }
        "collisions_sticky" | "sticky_collisions" => Force::StickyCollisions,
        other => return crate::forces::from_json_extra(other, f),
    })
}

pub fn morphology_from_json(m: Option<&Json>, sp: &Json) -> SpecResult<Morphology> {
    let Some(m) = m else {
        return Ok(Morphology::Sphere {
            diameter: sp.f("diameter", 1.0),
        });
    };
    let t = m.s("type", m.s("morphology_type", "sphere"));
    Ok(match t.to_ascii_lowercase().as_str() {
        "sphere" => Morphology::Sphere {
            diameter: m.f("diameter", sp.f("diameter", 1.0)),
        },
        "coccus" => Morphology::Coccus {
            radius: m.f("radius", 0.5),
        },
        other => crate::morphology::from_json(other, m)?,
    })
}

pub fn state_from_json(j: &Json) -> SpecResult<State> {
    let name = j.s("name", j.s("state_id", ""));
    if name.is_empty() {
        return Err("state needs a name".into());
    }
    let kind = j.s("kind", j.s("state_type", "state"));
    let has_value = j.get("value").is_some() || j.get("data").and_then(Json::as_f64).is_some();
    if kind == "state" && !has_value {
        return Ok(State::flag(name, j.b("active", true)));
    }
    Ok(State::new(
        name,
        kind,
        j.f("value", j.f("data", 0.0)),
        j.b("active", true),
    ))
}

fn species_from_json(w: &World, j: &Json, lib: &Library) -> SpecResult<Species> {
    let name = j.s("name", "");
    if name.is_empty() {
        return Err("species needs a name".into());
    }
    crate::keys::check(&format!("species '{name}'"), j, crate::keys::SPECIES)?;
    let morphology = morphology_from_json(j.get("morphology"), j)?;
    let mut sp = Species::sphere(name, 1.0);
    sp.morphology = morphology;
    sp.density = j.f("density", 1.0);
    sp.colour = colour(j, sp.colour);
    sp.kind = match j.s("kind", "cell") {
        "eps" => AgentKind::Eps,
        "solute" => AgentKind::Solute,
        _ => AgentKind::Cell,
    };
    sp.adherence = j.f("adherence", 1.0);
    if sp.kind == AgentKind::Eps && j.b("forms_bonds", false) {
        sp.behaviours.push(Behaviour::new(
            "eps_adhere",
            crate::behaviour::Kind::EpsAdhere,
        ));
    }
    sp.immune_to = j
        .arr("immune_to")
        .iter()
        .filter_map(|x| x.as_str().map(String::from))
        .collect();
    sp.sites = j
        .arr("sites")
        .iter()
        .filter_map(|x| x.as_str().map(String::from))
        .collect();
    // entries are inline objects or ids of the model-level libraries
    for b in j.arr("behaviours") {
        let beh = match b {
            Json::Str(id) => w
                .triggers
                .behaviour(id)
                .cloned()
                .ok_or_else(|| format!("species '{name}': unknown behaviour '{id}'"))?,
            _ => Behaviour::from_json(b, w).map_err(|e| format!("species '{name}': {e}"))?,
        };
        sp.behaviours.push(beh);
    }
    for st in j.arr("states") {
        let state = match st {
            Json::Str(id) => lib
                .states
                .iter()
                .find(|x| x.name == *id)
                .cloned()
                .ok_or_else(|| format!("species '{name}': unknown state '{id}'"))?,
            _ => state_from_json(st)?,
        };
        sp.states.push(state);
    }
    for l in j.arr("links") {
        let link = match l {
            Json::Str(id) => lib
                .links
                .iter()
                .find(|x| x.0 == *id)
                .map(|x| x.1.clone())
                .ok_or_else(|| format!("species '{name}': unknown link '{id}'"))?,
            _ => {
                crate::links::Link::from_json(l, w).map_err(|e| format!("species '{name}': {e}"))?
            }
        };
        sp.links.push(link);
    }
    if let Some(Json::Obj(m)) = j.get("initial_chemicals") {
        for (k, v) in m {
            sp.initial_chem
                .push((chem(w, k)?, v.as_f64().unwrap_or(0.0)));
        }
    }
    // Sites on adhesion behaviours are also the cell's surface sites.
    for b in &sp.behaviours {
        for s in b.sites() {
            if !sp.sites.contains(&s) {
                sp.sites.push(s);
            }
        }
    }
    Ok(sp)
}

/// Parse one species (inline behaviours/states/links only).
pub fn species_from_spec(w: &World, j: &Json) -> SpecResult<Species> {
    species_from_json(w, j, &Library::default())
}

/// Model-level states and links that species refer to by id.
#[derive(Default)]
struct Library {
    states: Vec<State>,
    links: Vec<(String, crate::links::Link)>,
}

/// Parse and build. Errors name the offending section.
///
/// Both formats are accepted: this spec format, and the Simbiotics GUI
/// model format (`examples/models/*.json`), which is converted first with
/// diffusion depth `SIMBIOTICS_NODE_DEPTH` (default 3, as the example
/// run configs).
pub fn world_from_json(text: &str) -> SpecResult<World> {
    let j = Json::parse(text).map_err(|e| e.to_string())?;
    if crate::simbiotics_json::is_simbiotics_model(&j) {
        return world_from_simbiotics(&j, 3);
    }
    world_from_spec(&j)
}

/// Build a world from a Simbiotics GUI model tree.
pub fn world_from_simbiotics(model: &Json, node_depth: u32) -> SpecResult<World> {
    let spec = crate::simbiotics_json::convert(model, node_depth)?;
    world_from_spec(&spec)
}

pub fn world_from_spec(j: &Json) -> SpecResult<World> {
    build(j, true)
}

/// Engine-level tests only: build without the model-mode rules (no mode
/// defaults, no allowed-feature check), i.e. the raw engine with Newtonian
/// dynamics and every extension available. Models use `world_from_json`.
#[doc(hidden)]
pub fn world_from_json_unchecked(text: &str) -> SpecResult<World> {
    let j = Json::parse(text).map_err(|e| e.to_string())?;
    build(&j, false)
}

fn build(j: &Json, mode_rules: bool) -> SpecResult<World> {
    crate::keys::check("spec", j, crate::keys::TOP_LEVEL)?;
    let domain = j.get("domain").ok_or("spec needs a 'domain'")?;
    let size = domain.v3(
        "size",
        [
            domain.f("x", 100.0),
            domain.f("y", 100.0),
            domain.f("z", 100.0),
        ],
    );
    let seed = j.f("seed", 0.0) as u64;
    let mut w = World::new(size, seed);
    if let Some(t) = j.get("threads").and_then(Json::as_f64) {
        w.threads = (t as usize).max(1);
    }
    // Model mode first: its defaults must be in place before any cell exists.
    w.mode = crate::mode::Mode::parse(j.s("mode", "base"))?;
    let mut explicit_constants: Vec<String> = Vec::new();
    if let Some(Json::Obj(m)) = j.get("constants") {
        for (k, v) in m {
            // An unknown name goes into the table and is then never read, so
            // the model runs at the default and says nothing.
            if !crate::keys::known_constant(k) {
                return Err(crate::keys::unknown_constant(k));
            }
            w.define_constant(
                k,
                v.as_f64()
                    .ok_or_else(|| format!("constant {k} is not a number"))?,
            );
            explicit_constants.push(k.clone());
        }
    }
    if mode_rules {
        crate::mode::apply_defaults(&mut w, &explicit_constants);
    }
    if let Some(d) = j.get("dynamics") {
        w.dynamics = Some(crate::mode::Dynamics::from_json(d)?);
    }
    if let Some(p) = j.get("physics") {
        if p.f("dimensions", 3.0) == 2.0 {
            let a = axis(p.s("axis", "y"))?;
            w.define_constant("PORT_2D_AXIS", a as f64);
            w.define_constant("PORT_2D_PLANE", p.f("plane", 0.0));
        }
    }
    if let Some(Json::Obj(m)) = j.get("boundaries") {
        for (ax, b) in m {
            let a = axis(ax)?;
            match b {
                Json::Str(kind) => {
                    let k = BoundaryKind::parse(kind)
                        .ok_or_else(|| format!("unknown boundary '{kind}'"))?;
                    w.set_boundary(a, 0, k);
                    w.set_boundary(a, 1, k);
                }
                Json::Obj(faces) => {
                    for (f, kind) in faces {
                        let kind = kind.as_str().ok_or("boundary kind must be a string")?;
                        let k = BoundaryKind::parse(kind)
                            .ok_or_else(|| format!("unknown boundary '{kind}'"))?;
                        w.set_boundary(a, face(f)?, k);
                    }
                }
                _ => return Err(format!("bad boundary spec for axis {ax}")),
            }
        }
    }
    // `Simulator.constrainTo2D()` runs after the model is defined and ends with
    // `world.removeBoundary(axis)`, so it overrides whatever the model declared
    // for the flat axis. The 2D slab is exactly 1 um thick, so a solid wall
    // there would touch a 1 um cell and kick it off the plane; Java removes the
    // wall and lets the plane be maintained by the fact that no force ever
    // acquires a component along that axis.
    if let Some(a) = w.constants.try_get("PORT_2D_AXIS") {
        w.set_boundary(a as usize, 0, BoundaryKind::Inactive);
        w.set_boundary(a as usize, 1, BoundaryKind::Inactive);
    }
    if let Some(Json::Obj(m)) = j.get("surfaces") {
        for (ax, faces) in m {
            let a = axis(ax)?;
            for (f, st) in faces.as_obj().ok_or("surfaces: {axis: {face: 'sites'}}")? {
                w.set_surface(a, face(f)?, st.as_str().unwrap_or(""));
            }
        }
    }
    for f in j.arr("forces") {
        let force = force_from_json(f)?;
        // Java's RotationalDrag has no port of its own; it is read as a
        // Brownian kick, which is a different force. Say so rather than let
        // the model think its rods are damped in rotation.
        if f.s("type", f.s("id", "")).eq_ignore_ascii_case("rotational_drag") {
            w.warnings.push(
                "force 'rotational_drag' is read as 'brownian': the port has no rotational \
                 drag of its own, so this adds isotropic noise instead of damping rotation"
                    .into(),
            );
        }
        // `world::physics` dispatches these three on the first match, so a
        // second copy would sit in the list and never be applied.
        if matches!(
            force,
            Force::SiteAdhesion { .. } | Force::CapsuleCollisions { .. } | Force::RodHarmonicAdhesion { .. }
        ) && w.forces.iter().any(|g| std::mem::discriminant(g) == std::mem::discriminant(&force))
        {
            return Err(format!(
                "force '{}' is listed twice; the engine applies only the first, \
                 so the second would be silently inert - keep one",
                force.id()
            ));
        }
        w.add_force(force);
    }
    // chemistry
    for c in j.arr("chemicals") {
        let name = c.s("name", c.s("chemical_id", ""));
        let mut def = ChemicalDef::new(
            name,
            c.f("diffusion", c.f("diffusion_constant", 1.0)),
            c.f("degradation", c.f("degradation_constant", 0.0)),
        );
        def.diffusable = c.b("diffusable", true);
        def.colour = colour(c, def.colour);
        w.add_chemical(def);
    }
    if let Some(d) = j.get("diffusion") {
        let mode = match d.s("type", "standard") {
            "static" | "static_field" => DiffusionMode::Static,
            _ => DiffusionMode::Standard,
        };
        w.set_diffusion(mode, d.f("depth", 0.0) as u32);
    } else if !w.chemicals.is_empty() {
        w.set_diffusion(DiffusionMode::Standard, 0);
    }
    for ic in j.arr("initial_chemicals") {
        let c = chem(&w, ic.s("chemical", ""))?;
        let pos = ic.get("position").map(|_| ic.v3("position", [0.0; 3]));
        if let Some(q) = ic.get("quantity").and_then(Json::as_f64) {
            w.set_extracellular_quantity(c, pos, q);
        } else {
            w.set_extracellular_concentration(c, pos, ic.f("concentration", 0.0));
        }
    }
    for ci in j.arr("chemical_interfaces") {
        let c = chem(&w, ci.s("chemical", ""))?;
        let position = ci.v3("position", [0.0; 3]);
        let active = ci.b("active", true);
        w.add_chemical_interface(match ci.s("type", "source") {
            "sink" => ChemicalInterface::Sink {
                position,
                chem: c,
                rate: ci.f("rate", 0.0),
                active,
            },
            "pool" => ChemicalInterface::Pool {
                position,
                chem: c,
                concentration: ci.f("concentration", 0.0),
                active,
            },
            _ => ChemicalInterface::Source {
                position,
                chem: c,
                rate: ci.f("rate", 0.0),
                active,
            },
        });
    }
    crate::interactions::from_json(&mut w, j)?;
    for p in j.arr("surface_properties") {
        let id = p.s("id", p.s("property_id", "")).to_string();
        let st = p.s("surface_structures", p.s("structures", "")).to_string();
        w.surface_properties.push((id, st));
    }
    // model-level libraries: conditions, actions, behaviours, states, links
    crate::triggers::from_json(&mut w, j)?;
    // SBML behaviours bring their species in as (non-diffusable) chemicals
    let sbml_files: Vec<String> = j
        .arr("behaviours")
        .iter()
        .chain(
            j.arr("species")
                .iter()
                .flat_map(|s| s.arr("behaviours").iter()),
        )
        .filter(|b| b.s("behaviour_type", b.s("type", "")) == "sbml")
        .map(|b| b.s("sbml_file", b.s("file", "")).to_string())
        .collect();
    for f in sbml_files {
        for id in crate::sbml::species_ids(&f)? {
            if w.chemical_index(&id).is_none() {
                let mut d = ChemicalDef::new(&id, 0.0, 0.0);
                d.diffusable = false;
                w.add_chemical(d);
            }
        }
    }
    for b in j.arr("behaviours") {
        let beh = Behaviour::from_json(b, &w)
            .map_err(|e| format!("behaviour '{}': {e}", b.s("behaviour_id", b.s("id", ""))))?;
        w.triggers.behaviours.push(beh);
    }
    let mut lib = Library::default();
    for st in j.arr("states") {
        lib.states.push(state_from_json(st)?);
    }
    for l in j.arr("links") {
        let id = l.s("id", l.s("link_id", "")).to_string();
        lib.links.push((id, crate::links::Link::from_json(l, &w)?));
    }
    for s in j.arr("species") {
        let sp = species_from_json(&w, s, &lib)?;
        w.add_species(sp);
    }
    // initial conditions
    for c in j.arr("cells") {
        let s = w
            .species_index(c.s("species", ""))
            .ok_or_else(|| format!("unknown species '{}'", c.s("species", "")))?;
        let orient = c
            .get("orientation")
            .map(|_| crate::vec3::normalize(c.v3("orientation", [1.0, 0.0, 0.0])));
        let a = w.spawn_agent_public(s, c.v3("position", [0.0; 3]), orient);
        let name = c.s("name", c.s("cell_name", ""));
        if !name.is_empty() {
            let id = w.agents[a].id;
            w.named_cells.push((name.to_string(), id));
        }
        if let Some(Json::Obj(m)) = c.get("intracellular") {
            for (k, v) in m {
                let ci = chem(&w, k)?;
                let q = v.as_f64().unwrap_or(0.0);
                w.agents[a].chem[ci] = q;
                w.agents[a].chem_future[ci] = q;
            }
        }
    }
    for p in j.arr("populations") {
        let s = w
            .species_index(p.s("species", ""))
            .ok_or_else(|| format!("unknown species '{}'", p.s("species", "")))?;
        let n = p.f("count", p.f("population", 0.0)) as usize;
        if let Some(area) = p.get("area") {
            w.populate_in(
                s,
                n,
                area.v3("min", w.bounds.min),
                area.v3("max", w.bounds.max),
            );
        } else {
            w.populate(s, n);
        }
    }
    crate::initial::from_json(&mut w, j)?;
    for d in j.arr("devices") {
        let dev = crate::devices::Device::from_json(d, &w)?;
        w.devices.push(dev);
    }
    for e in j.arr("exporters") {
        match crate::exporters::from_json(e, &mut w) {
            Ok(x) => w.exporters.push(x),
            Err(msg) if msg.starts_with("ignored:") => {}
            Err(msg) => return Err(msg),
        }
    }
    if let Some(dir) = j.get("output_dir").and_then(Json::as_str) {
        w.output_dir = Some(std::path::PathBuf::from(dir));
    }
    for s in j.arr("schedules") {
        w.schedules
            .push(crate::schedules::Schedule::from_json(s, &w)?);
    }
    let species = w.species.clone();
    let chemicals = w.chemicals.clone();
    for f in w.forces.iter_mut() {
        f.resolve_with(&species, &chemicals)?;
    }
    if mode_rules {
        crate::mode::check(&w)?;
    }
    let check_stability = w.constants.try_get("PORT_SKIP_STABILITY_CHECKS").unwrap_or(0.0) == 0.0;
    if w.mode == crate::mode::Mode::Updated {
        if check_stability {
            crate::overdamped::check_stability(&w)?;
        }
        if let Some(f) = w.field.as_ref() {
            let s = f.stability_number(&w.chemicals, w.dt());
            if check_stability && s > 1.0 / 6.0 {
                return Err(format!(
                    "diffusion: D * TIME_STEP / h^2 = {s:.3} exceeds the stability limit 1/6 \
                     (h = smallest voxel side); lower the diffusion constant or TIME_STEP, \
                     or use a coarser grid (smaller diffusion depth)"
                ));
            }
        }
        return Ok(w);
    }
    // A rod's two halves are joined by a spine spring (INTERNAL_SPRING_CONSTANT)
    // integrated with the explicit scheme v' = v + dt F/m, x' = x + dt v'.
    // For the two end nodes (mass m each) with friction gamma the update is
    // stable only if (k dt^2 + gamma dt) / m < 2; past it the spine
    // oscillates, overstretches and breaks, killing the cell. Java has the
    // same limit but no warning.
    // PORT_SKIP_STABILITY_CHECKS = 1 builds the model anyway (used by the
    // validation suite to show where the limits are).
    let k = w.constants.get("INTERNAL_SPRING_CONSTANT");
    let dt = w.dt();
    // with `rod_drag_anisotropy` a rod node feels the larger, sideways drag
    let anisotropy = w
        .forces
        .iter()
        .map(|f| match *f {
            Force::RodDragAnisotropy { perpendicular_factor, .. } => perpendicular_factor,
            _ => 1.0,
        })
        .fold(1.0f64, f64::max);
    let gamma: f64 = anisotropy
        * w.forces
            .iter()
            .map(|f| match *f {
                Force::Friction { constant } => constant,
                _ => 0.0,
            })
            .sum::<f64>();
    for sp in &w.species {
        if let crate::morphology::Morphology::Bacillus { radius, ends } = &sp.morphology {
            let length = crate::vec3::norm(crate::vec3::sub(ends[1], ends[0]));
            let cap = w.mass_prefactor();
            let half_mass = std::f64::consts::PI * radius * radius * (length + cap * radius) * sp.density / 2.0;
            let s = (k * dt * dt + gamma * dt) / half_mass;
            if check_stability && s >= 2.0 {
                let min_len = (k * dt * dt + gamma * dt) / (std::f64::consts::PI * radius * radius * sp.density) - cap * radius;
                return Err(format!(
                    "species '{}': a rod with its end caps {length:.2} um apart is numerically unstable \
                     ((INTERNAL_SPRING_CONSTANT * TIME_STEP^2 + friction * TIME_STEP) / half-mass = {s:.2}, must be < 2); \
                     use end caps at least {min_len:.2} um apart, or lower TIME_STEP or INTERNAL_SPRING_CONSTANT",
                    sp.name
                ));
            }
        }
    }
    // Explicit diffusion is unstable (the field fills with NaN) above
    // D * dt / h^2 = 1/6; Java gives no warning, the port refuses the model.
    if let Some(f) = w.field.as_ref() {
        let s = f.stability_number(&w.chemicals, w.dt());
        if check_stability && s > 1.0 / 6.0 {
            return Err(format!(
                "diffusion: D * TIME_STEP / h^2 = {s:.3} exceeds the stability limit 1/6 \
                 (h = smallest voxel side); lower the diffusion constant or TIME_STEP, \
                 or use a coarser grid (smaller diffusion depth)"
            ));
        }
    }
    Ok(w)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn builds_the_figure9_model() {
        let w = world_from_json(
            r#"{"domain": {"size": [100, 100, 100]}, "seed": 1,
                "constants": {"TIME_STEP": 0.1, "SPACE_BETWEEN_CELLS": 0.5},
                "forces": [{"type": "collisions"}, {"type": "brownian", "constant": 2.4}, {"type": "friction", "constant": 2}],
                "species": [{"name": "species_a", "diameter": 1.0}],
                "populations": [{"species": "species_a", "count": 50}]}"#,
        )
        .unwrap();
        assert_eq!(w.population(), 50);
        assert_eq!(w.forces.len(), 3);
        assert_eq!(w.dt(), 0.1);
    }

    #[test]
    fn reports_errors_by_section() {
        let e = world_from_json(r#"{"domain": {"size": 10}, "forces": [{"type": "warp_drive"}]}"#)
            .err()
            .unwrap();
        assert!(e.contains("warp_drive"), "{e}");
        let e = world_from_json(
            r#"{"domain": {"size": 10}, "populations": [{"species": "ghost", "count": 1}]}"#,
        )
        .err()
        .unwrap();
        assert!(e.contains("ghost"), "{e}");
    }

    #[test]
    fn chemistry_sections() {
        let w = world_from_json(
            r#"{"domain": {"size": 20},
                "chemicals": [{"name": "S1", "diffusion": 1, "degradation": 0.1}],
                "diffusion": {"type": "standard", "depth": 2},
                "initial_chemicals": [{"chemical": "S1", "concentration": 2.0}],
                "chemical_interfaces": [{"type": "sink", "chemical": "S1", "rate": 1, "position": [0,0,0]}],
                "species": [{"name": "a", "morphology": {"type": "coccus", "radius": 0.5},
                             "behaviours": [{"type": "secretor", "chemical": "S1", "rate": 1}],
                             "initial_chemicals": {"S1": 3}}],
                "cells": [{"species": "a", "position": [1, 1, 1]}]}"#,
        )
        .unwrap();
        assert_eq!(w.field.as_ref().unwrap().n, [4, 4, 4]);
        assert!((w.total_extracellular(0) - 2.0 * 20.0f64.powi(3)).abs() < 1e-6);
        assert_eq!(w.agents[0].chem[0], 3.0);
    }
}
