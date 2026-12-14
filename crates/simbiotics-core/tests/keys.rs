//! The allow-lists in `keys.rs` are hand-written, so they can drift from the
//! parsers they describe. These tests read the parser source and pin both
//! directions of the match.

use simbiotics_core::keys;

const SPEC_RS: &str = include_str!("../src/spec.rs");
const FORCES_RS: &str = include_str!("../src/forces.rs");

/// Every parameter name a force parser reads with `j.f(..)`, `j.s(..)`,
/// `j.b(..)`, `j.arr(..)` or `j.get(..)`, across both force parsers.
fn keys_read_by_force_parsers() -> Vec<String> {
    let mut out = Vec::new();
    for src in [SPEC_RS, FORCES_RS] {
        for pat in ["f.f(\"", "f.s(\"", "f.b(\"", "f.arr(\"", "f.get(\"", "j.f(\"",
                    "j.s(\"", "j.b(\"", "j.arr(\"", "j.get(\""] {
            let mut rest = src;
            while let Some(i) = rest.find(pat) {
                rest = &rest[i + pat.len()..];
                if let Some(j) = rest.find('"') {
                    out.push(rest[..j].to_string());
                }
            }
        }
    }
    out.sort();
    out.dedup();
    out
}

#[test]
fn every_allowed_force_key_is_read_by_some_parser() {
    // The force types the loader knows, by every name and alias it accepts.
    const NAMES: &[&str] = &[
        "collisions", "collisions_range", "geometric_collisions", "geometry_collisions",
        "collisions_extended", "collisions_capsular", "capsule_collisions",
        "collisions_complete", "physical_bonds", "physical_bonds_rigid", "rigid_bonds",
        "rotational_drag", "interactions", "interactions_force", "bonds", "brownian",
        "friction", "friction_hertzian", "gravity", "stokes_law", "stokes", "random_walk",
        "random_walk_force", "collisions_nonspecific", "nonspecific", "non_specific",
        "collisions_hertzian", "hertzian", "dlvo", "collisions_adhesive",
        "adhesive_collisions", "collisions_solid", "solid_collisions",
        "solid_adhesive_collisions", "collisions_sticky", "sticky_collisions",
        "wall_repulsion", "repulsive_walls", "species_pairs", "species_interactions",
        "chemical_adhesion", "matrix_adhesion", "rod_harmonic_adhesion", "site_adhesion",
        "rod_drag_anisotropy", "eps_adhesion",
    ];
    let read = keys_read_by_force_parsers();
    let mut stale = Vec::new();
    for name in NAMES {
        let allowed = keys::force(name)
            .unwrap_or_else(|| panic!("keys::force has no entry for '{name}'"));
        for k in allowed {
            if !read.iter().any(|r| r == k) {
                stale.push(format!("{name}: '{k}'"));
            }
        }
    }
    assert!(stale.is_empty(), "allow-list entries no parser reads: {stale:?}");
}

#[test]
fn every_force_type_the_loader_knows_has_an_allow_list() {
    // A type name that parses but has no entry would skip the key check.
    for name in [
        "collisions", "collisions_complete", "dlvo", "site_adhesion", "eps_adhesion",
        "rod_harmonic_adhesion", "species_pairs", "chemical_adhesion", "wall_repulsion",
        "rod_drag_anisotropy", "collisions_hertzian", "collisions_sticky",
        "collisions_solid", "collisions_adhesive", "stokes_law", "random_walk",
    ] {
        assert!(keys::force(name).is_some(), "no allow-list for '{name}'");
    }
    assert!(keys::force("no_such_force").is_none());
}

#[test]
fn every_constant_the_engine_reads_is_known() {
    // `constants::get` panics on a name outside the table, and every door into
    // the table now refuses a name `known_constant` rejects. So a name the
    // engine reads but `known_constant` does not accept is an engine bug.
    let mut src = String::new();
    for f in std::fs::read_dir("src").unwrap() {
        let p = f.unwrap().path();
        if p.extension().is_some_and(|e| e == "rs") {
            src.push_str(&std::fs::read_to_string(&p).unwrap());
        }
    }
    let mut missing = Vec::new();
    for pat in ["constants.get(\"", "constants.try_get(\""] {
        let mut rest = src.as_str();
        while let Some(i) = rest.find(pat) {
            rest = &rest[i + pat.len()..];
            if let Some(j) = rest.find('"') {
                let name = &rest[..j];
                if !keys::known_constant(name) {
                    missing.push(name.to_string());
                }
            }
        }
    }
    missing.sort();
    missing.dedup();
    assert!(missing.is_empty(), "constants the engine reads but keys.rs does not know: {missing:?}");
}

#[test]
fn every_listed_section_is_accepted_by_the_loader() {
    // TOP_LEVEL and `spec::build` must agree on the spelling of every section:
    // a name listed here that the loader does not read is dead, and a name the
    // loader reads but is not listed makes a valid spec fail to load.
    for name in keys::TOP_LEVEL {
        let value = match *name {
            "domain" => continue,          // always present below
            "seed" | "threads" => "1",
            "mode" => "\"base\"",
            "output_dir" => "\"\"",
            "dynamics" => r#"{"viscosity": 0.001}"#,
            "constants" | "physics" | "boundaries" | "surface_properties" | "diffusion" => "{}",
            _ => "[]",
        };
        // the dynamics block belongs to updated mode
        let mode = if *name == "dynamics" { r#", "mode": "updated""# } else { "" };
        let spec = format!(r#"{{"domain": {{"size": 20}}{mode}, "{name}": {value}}}"#);
        simbiotics_core::spec::world_from_json(&spec)
            .unwrap_or_else(|e| panic!("section '{name}' is listed but the loader refuses it: {e}"));
    }
}
