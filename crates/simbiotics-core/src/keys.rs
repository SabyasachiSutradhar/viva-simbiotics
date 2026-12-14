//! Key validation for the spec loader.
//!
//! The loader refuses an unknown *type* name (`spec.rs`, `forces.rs`,
//! `behaviour.rs`). Without this module it accepted any *parameter* key, so a
//! misspelled `strength` on `site_adhesion`, or a misspelled `TIME_STEP`, loaded
//! and then ran at the default. That is the worst failure mode the design
//! allows: a model that looks like the one on paper, runs to completion, and
//! reports a plausible wrong number.
//!
//! Every object the loader reads is therefore checked against an allow-list of
//! the keys that object's own parser reads, aliases included. An unknown key is
//! an error, with the nearest known key named when one is close.
//!
//! The lists must stay in step with the parsers. A key added to a parser and
//! not to its list here is refused at load, which is loud and easy to fix; the
//! reverse (a list entry no parser reads) is caught by
//! `tests/keys.rs::every_allowed_key_is_read_by_some_parser`.
//!
//! Not yet covered: behaviour, device, exporter, schedule, trigger and link
//! objects. Those have about 70 types between them; their parameter keys are
//! still accepted without checking.

use crate::json::Json;

/// Keys accepted on any object: the type tag and a free-text note.
const UNIVERSAL: &[&str] = &["type", "id", "comment", "note"];

/// Check that every key of `j` is one the parser for `context` reads.
pub fn check(context: &str, j: &Json, allowed: &[&str]) -> Result<(), String> {
    let Some(map) = j.as_obj() else { return Ok(()) };
    for k in map.keys() {
        if UNIVERSAL.contains(&k.as_str()) || allowed.contains(&k.as_str()) {
            continue;
        }
        let mut msg = format!("{context}: unknown key '{k}'");
        if let Some(near) = suggest(k, allowed) {
            msg.push_str(&format!(" (did you mean '{near}'?)"));
        } else {
            let mut known: Vec<&str> = allowed.to_vec();
            known.sort_unstable();
            msg.push_str(&format!("; keys it reads: {}", known.join(", ")));
        }
        return Err(msg);
    }
    Ok(())
}

/// The closest allowed key, if one is within a third of the word's length.
fn suggest(unknown: &str, allowed: &[&str]) -> Option<String> {
    let budget = (unknown.len() / 3).max(1);
    allowed
        .iter()
        .map(|a| (distance(unknown, a), *a))
        .filter(|(d, _)| *d <= budget)
        .min_by_key(|(d, _)| *d)
        .map(|(_, a)| a.to_string())
}

/// Levenshtein distance, case-insensitive.
fn distance(a: &str, b: &str) -> usize {
    let a: Vec<char> = a.to_ascii_lowercase().chars().collect();
    let b: Vec<char> = b.to_ascii_lowercase().chars().collect();
    let mut prev: Vec<usize> = (0..=b.len()).collect();
    let mut row = vec![0usize; b.len() + 1];
    for (i, ca) in a.iter().enumerate() {
        row[0] = i + 1;
        for (j, cb) in b.iter().enumerate() {
            let cost = usize::from(ca != cb);
            row[j + 1] = (prev[j] + cost).min(prev[j + 1] + 1).min(row[j] + 1);
        }
        std::mem::swap(&mut prev, &mut row);
    }
    prev[b.len()]
}

// ---------------------------------------------------------------- top level

/// Sections of a spec, as `spec::build` and the modules it calls read them.
pub const TOP_LEVEL: &[&str] = &[
    // engine setup
    "domain",
    "seed",
    "threads",
    "mode",
    "constants",
    "dynamics",
    "physics",
    "boundaries",
    "surfaces",
    "surface_properties",
    "forces",
    // chemistry
    "chemicals",
    "diffusion",
    "initial_chemicals",
    "chemical_interfaces",
    // model-level libraries
    "interaction_mechanisms",
    "interactions",
    "conditions",
    "actions",
    "behaviours",
    "states",
    "links",
    "species",
    // initial conditions
    "cells",
    "populations",
    "initial_conditions",
    // output
    "devices",
    "exporters",
    "schedules",
    "output_dir",
];

/// `species_from_json`.
pub const SPECIES: &[&str] = &[
    "name",
    "morphology",
    "diameter",
    "density",
    "colour",
    "color",
    "kind",
    "adherence",
    "forms_bonds",
    "immune_to",
    "sites",
    "behaviours",
    "states",
    "links",
    "initial_chemicals",
];

// ------------------------------------------------------------------ forces

/// Parameter keys of one force type, by its canonical name or any alias.
/// `None` for a type the loader does not know (it is refused anyway).
pub fn force(type_name: &str) -> Option<&'static [&'static str]> {
    Some(match type_name {
        "collisions" | "collisions_range" => &[],
        "geometric_collisions" | "geometry_collisions" => &["k"],
        "collisions_extended" | "collisions_capsular" | "capsule_collisions" => &["max_range"],
        "collisions_complete" => &["k", "range"],
        "physical_bonds" | "physical_bonds_rigid" | "rigid_bonds" => &[],
        "rotational_drag" => &["brownian_constant", "constant"],
        "interactions" | "interactions_force" | "bonds" => &[],
        "brownian" => &["brownian_constant", "constant"],
        "friction" | "friction_hertzian" => &["friction_constant", "constant"],
        "gravity" => &["gravity_constant", "constant"],
        "stokes_law" | "stokes" => &["dynamic_viscosity", "viscosity", "constant"],
        "random_walk" | "random_walk_force" => &["brownian_constant", "constant", "rate"],
        "collisions_nonspecific" | "nonspecific" | "non_specific" => {
            &["p_adhesion", "range_factor", "spring_constant"]
        }
        "collisions_hertzian" | "hertzian" => {
            &["p_interaction", "range_factor", "spring_constant"]
        }
        "dlvo" => &["ces", "Ces", "cvdw", "CvdW", "k", "kappa"],
        "collisions_adhesive" | "adhesive_collisions" => &[],
        "collisions_solid" | "solid_collisions" | "solid_adhesive_collisions" => &[],
        "collisions_sticky" | "sticky_collisions" => &[],
        // port extensions (`forces::from_json_extra`)
        "wall_repulsion" | "repulsive_walls" => &["strength", "constant", "range"],
        "species_pairs" | "species_interactions" => &["range", "pairs"],
        "chemical_adhesion" | "matrix_adhesion" => &[
            "chemical",
            "chem",
            "range",
            "strength",
            "constant",
            "half",
            "half_saturation",
            "hill",
        ],
        "rod_harmonic_adhesion" => &["range", "strength", "k", "rest_length", "skin"],
        "site_adhesion" => &[
            "range",
            "strength",
            "k",
            "rate",
            "sites",
            "slots",
            "k0",
            "f0",
            "form_interval",
        ],
        "rod_drag_anisotropy" => &["perpendicular_factor", "scale_brownian"],
        "eps_capsule" => &["r_max", "r_eps_max", "half", "half_density", "hill", "stiffness", "k"],
        "eps_adhesion" => &["range", "strength", "constant", "lambda", "hill", "eps", "max_bonds"],
        _ => return None,
    })
}

/// One entry of a `species_pairs` force's `pairs` list.
pub const SPECIES_PAIR: &[&str] = &["a", "b", "species_a", "species_b", "strength"];

// --------------------------------------------------------------- constants

/// Constant names the engine reads that are not in `constants::DEFAULTS`.
/// Every one is a port extension, so every one starts with `PORT_`, except
/// `EPS_BONDS_TO_CELLS`.
pub const CONSTANTS_EXTRA: &[&str] = &[
    "EPS_BONDS_TO_CELLS",
    "PORT_2D_AXIS",
    "PORT_2D_PLANE",
    "PORT_NEIGHBOUR_SKIN",
    "PORT_RANDOM_ORIENTATION",
    "PORT_ROD_DIVISION_JAVA",
    "PORT_SKIP_STABILITY_CHECKS",
    "PORT_SPHERE_MASS_PREFACTOR",
];

/// Is `name` a constant the engine reads? A name that is not is inert, so a
/// model that sets it is almost always a typo.
pub fn known_constant(name: &str) -> bool {
    crate::constants::DEFAULTS.iter().any(|(k, _)| *k == name)
        || CONSTANTS_EXTRA.contains(&name)
}

/// Every name `known_constant` accepts, for an error message.
pub fn constant_names() -> Vec<&'static str> {
    let mut v: Vec<&'static str> = crate::constants::DEFAULTS.iter().map(|(k, _)| *k).collect();
    v.extend_from_slice(CONSTANTS_EXTRA);
    v.sort_unstable();
    v
}

/// The error a model gets for a constant the engine never reads.
pub fn unknown_constant(name: &str) -> String {
    let names = constant_names();
    let mut msg = format!(
        "unknown constant '{name}': the engine never reads it, so setting it would do nothing"
    );
    if let Some(near) = suggest(name, &names) {
        msg.push_str(&format!(" (did you mean '{near}'?)"));
    }
    msg
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn a_misspelled_key_names_the_one_it_meant() {
        let j = Json::parse(r#"{"type":"site_adhesion","stength":2.0}"#).unwrap();
        let e = check("site_adhesion", &j, force("site_adhesion").unwrap()).unwrap_err();
        assert!(e.contains("unknown key 'stength'"), "{e}");
        assert!(e.contains("did you mean 'strength'"), "{e}");
    }

    #[test]
    fn a_key_with_no_near_match_lists_the_ones_that_are_read() {
        let j = Json::parse(r#"{"type":"gravity","repressilator":1.0}"#).unwrap();
        let e = check("gravity", &j, force("gravity").unwrap()).unwrap_err();
        assert!(e.contains("keys it reads: constant, gravity_constant"), "{e}");
    }

    #[test]
    fn aliases_are_allowed() {
        let j = Json::parse(r#"{"type":"brownian","brownian_constant":2.4}"#).unwrap();
        assert!(check("brownian", &j, force("brownian").unwrap()).is_ok());
    }

    #[test]
    fn constants_are_known_or_named_as_typos() {
        assert!(known_constant("TIME_STEP"));
        assert!(known_constant("PORT_SPHERE_MASS_PREFACTOR"));
        assert!(!known_constant("TIEM_STEP"));
        assert!(unknown_constant("TIEM_STEP").contains("did you mean 'TIME_STEP'"));
    }
}
