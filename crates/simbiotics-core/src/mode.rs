//! Model mode: `"mode": "base"` (Java Simbiotics as it is, quirks included)
//! or `"mode": "updated"` (overdamped dynamics with size-dependent drag,
//! thermal noise, buoyant gravity, and the port extensions).
//!
//! The mode is read by the spec loader (`spec::world_from_spec`), which sets
//! the mode's defaults before any cell is created and checks, once the model
//! is built, that it uses only what the mode allows. `World::new` alone
//! (the raw engine API used by unit tests) starts in `Base` without checks.

use crate::behaviour::Kind;
use crate::json::Json;
use crate::world::World;

#[derive(Clone, Copy, Debug, PartialEq, Eq, Default)]
pub enum Mode {
    /// Java Simbiotics: Newtonian dynamics, Java's division and mass rules,
    /// no port extensions.
    #[default]
    Base,
    /// Overdamped Langevin dynamics, drag from size, thermal noise, buoyant
    /// gravity, port extensions allowed.
    Updated,
}

impl Mode {
    pub fn parse(s: &str) -> Result<Mode, String> {
        match s.to_ascii_lowercase().as_str() {
            "base" | "java" => Ok(Mode::Base),
            "updated" => Ok(Mode::Updated),
            other => Err(format!("unknown mode '{other}' (use \"base\" or \"updated\")")),
        }
    }

    pub fn name(self) -> &'static str {
        match self {
            Mode::Base => "base",
            Mode::Updated => "updated",
        }
    }
}

/// How a rod's drag is split between its axis and the sideways direction.
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum RodDrag {
    SlenderBody,
    Isotropic,
}

/// The `"dynamics"` block of an updated-mode model.
#[derive(Clone, Copy, Debug, PartialEq)]
pub struct Dynamics {
    /// Viscosity in pN s / um^2 (water = 1e-3).
    pub viscosity: f64,
    /// Temperature in K; `None` uses `World::temperature`.
    pub temperature: Option<f64>,
    pub rod_drag: RodDrag,
    /// Cell density minus medium density, kg / m^3 (0 = no gravity).
    pub delta_rho: f64,
    /// Gravitational acceleration, m / s^2 (acts along -y).
    pub g: f64,
}

impl Dynamics {
    pub fn from_json(j: &Json) -> Result<Dynamics, String> {
        let viscosity = j
            .get("viscosity")
            .and_then(Json::as_f64)
            .ok_or("dynamics: 'viscosity' (pN s/um^2; water = 0.001) is required")?;
        if !(viscosity > 0.0) {
            return Err("dynamics: 'viscosity' must be > 0".into());
        }
        let temperature = j.get("temperature").and_then(Json::as_f64);
        if let Some(t) = temperature {
            if t < 0.0 {
                return Err("dynamics: 'temperature' (K) must be >= 0".into());
            }
        }
        let rod_drag = match j.s("rod_drag", "slender_body") {
            "slender_body" | "slender" => RodDrag::SlenderBody,
            "isotropic" => RodDrag::Isotropic,
            other => {
                return Err(format!(
                    "dynamics: unknown rod_drag '{other}' (use \"slender_body\" or \"isotropic\")"
                ))
            }
        };
        Ok(Dynamics {
            viscosity,
            temperature,
            rod_drag,
            delta_rho: j.f("delta_rho", 0.0),
            g: j.f("g", 9.81),
        })
    }
}

/// Forces a base model may not use (port extensions).
pub const BASE_FORBIDDEN_FORCES: &[&str] = &[
    "wall_repulsion",
    "species_pairs",
    "site_adhesion",
    "rod_harmonic_adhesion",
    "rod_drag_anisotropy",
    "eps_adhesion",
    "chemical_adhesion",
    "eps_capsule",
];

/// Forces an updated model may not use: drag, noise and gravity come from the
/// `"dynamics"` block instead.
pub const UPDATED_FORBIDDEN_FORCES: &[&str] = &[
    "brownian",
    "friction",
    "stokes_law",
    "random_walk",
    "rod_drag_anisotropy",
    "gravity",
    // an impulse proportional to the relative velocity over dt; overdamped
    // dynamics has no momentum, so the force has no meaning there
    "collisions_solid",
];

/// Constants a base model sets to reproduce Java, unless the model sets them.
pub const BASE_CONSTANTS: &[(&str, f64)] = &[
    ("PORT_ROD_DIVISION_JAVA", 1.0),
    ("PORT_SPHERE_MASS_PREFACTOR", 1.0),
];

/// Apply the mode's default constants. `explicit` are the constants the model
/// file sets itself; those win, with a warning.
pub fn apply_defaults(w: &mut World, explicit: &[String]) {
    if w.mode != Mode::Base {
        return;
    }
    for (name, value) in BASE_CONSTANTS {
        if explicit.iter().any(|e| e == name) {
            let v = w.constants.get(name);
            if v != *value {
                w.warnings.push(format!(
                    "mode base: {name} = {v} set by the model overrides Java's value {value}"
                ));
            }
        } else {
            w.define_constant(name, *value);
        }
    }
}

/// Check that a built model uses only what its mode allows.
pub fn check(w: &World) -> Result<(), String> {
    let mode = w.mode;
    match mode {
        Mode::Base => {
            if w.dynamics.is_some() {
                return Err("mode base: the 'dynamics' block is only for \"mode\": \"updated\"".into());
            }
            for f in &w.forces {
                if BASE_FORBIDDEN_FORCES.contains(&f.id()) {
                    return Err(format!(
                        "mode base: force '{}' is a port extension, not in Java Simbiotics; \
                         use \"mode\": \"updated\"",
                        f.id()
                    ));
                }
            }
            if w.constants.try_get("EPS_BONDS_TO_CELLS").unwrap_or(0.0) != 0.0 {
                return Err("mode base: EPS_BONDS_TO_CELLS is a port extension; use \"mode\": \"updated\"".into());
            }
            let all = w
                .species
                .iter()
                .map(|s| (s.name.as_str(), &s.behaviours))
                .chain(std::iter::once(("(library)", &w.triggers.behaviours)));
            for (sp, list) in all {
                for b in list.iter() {
                    let bad = match &b.kind {
                        Kind::RandomDeath { .. } => Some("random_death"),
                        Kind::ConstantGrowth { specific: true, .. } => {
                            Some("constant_growth with 'specific'")
                        }
                        Kind::CellAdhesion(a) if a.max_surface_bonds_per_node > 0 => {
                            Some("cell_adhesion with 'max_surface_bonds_per_cap'")
                        }
                        _ => None,
                    };
                    if let Some(what) = bad {
                        return Err(format!(
                            "mode base: species '{sp}': {what} is a port extension, not in Java \
                             Simbiotics; use \"mode\": \"updated\""
                        ));
                    }
                }
            }
        }
        Mode::Updated => {
            if w.dynamics.is_none() {
                return Err("mode updated: a 'dynamics' block is required, e.g. \
                     \"dynamics\": {\"viscosity\": 0.75, \"temperature\": 298.15, \"delta_rho\": 100}"
                    .into());
            }
            for f in &w.forces {
                if UPDATED_FORBIDDEN_FORCES.contains(&f.id()) {
                    return Err(format!(
                        "mode updated: force '{}' is replaced by the 'dynamics' block \
                         (drag from viscosity and cell size, thermal noise from temperature, \
                         buoyant gravity from delta_rho); remove it",
                        f.id()
                    ));
                }
            }
            // spheres and rods use the true volumes (4/3) pi r^3 and
            // pi r^2 (L + 4 r / 3) in this mode
            if let Some(v) = w.constants.try_get("PORT_SPHERE_MASS_PREFACTOR") {
                if (v - 4.0 / 3.0).abs() > 1e-12 {
                    return Err(format!(
                        "mode updated: PORT_SPHERE_MASS_PREFACTOR = {v} is Java's volume quirk; \
                         this mode uses the true sphere and capsule volumes (4/3); remove it"
                    ));
                }
            }
            // `morphology::divide_rod` reads this at every division, with no
            // mode check of its own, so an updated model that sets it silently
            // gets Java's mass-losing division back (-7.7 % per division).
            if let Some(v) = w.constants.try_get("PORT_ROD_DIVISION_JAVA") {
                if v != 0.0 {
                    return Err(format!(
                        "mode updated: PORT_ROD_DIVISION_JAVA = {v} restores Java's rod division, \
                         which resets both daughters to the birth size and loses 7.7 % of the \
                         mass; this mode divides a rod's mass in half; remove it"
                    ));
                }
            }
        }
    }
    Ok(())
}
