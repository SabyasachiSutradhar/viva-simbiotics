//! Substrate bonds in the per-cap mode (`max_surface_bonds_per_cap` > 0):
//! a cap bonds while its CENTRE is within `surface_range` of a surface face
//! (default: its radius, i.e. touching), with probability rate * dt per
//! step - no push into the face is needed. Java's per-cell mode keeps its
//! rule (bond only on a step in which the node was pushed into the face).

use simbiotics_core::spec::world_from_json_unchecked;
use simbiotics_core::{BondKind, World};

const R: f64 = 0.4;
const FLOOR: f64 = -8.0;

/// A 16 um box, y solid with "agar" on the floor, no gravity, friction 5;
/// rods radius 0.4, spine 2; mechanism rate 100/s (rate dt = 1: a cap in
/// range bonds on its first attempt).
fn world(limits: &str) -> World {
    let text = format!(
        r#"{{
        "domain": {{"size": [16, 16, 16]}},
        "seed": 1, "threads": 1,
        "constants": {{"TIME_STEP": 0.01, "INITIAL_VOLUME_VARIATION": 0.0}},
        "boundaries": {{"x": "periodic", "y": "solid", "z": "periodic"}},
        "forces": [{{"type": "friction", "constant": 5.0}}, {{"type": "interactions"}}],
        "interaction_mechanisms": [{{"id": "m", "spring_constant": 1.0,
            "extension_percentage": 0.5, "spring_offset": 0.0, "rate": 100.0}}],
        "interactions": [{{"id": "i", "partner_a": "adhesin", "partner_b": "agar",
                           "mechanism": "m"}}],
        "surface_properties": [{{"id": "s", "surface_structures": "agar"}}],
        "surfaces": {{"y": {{"min": "agar"}}}},
        "species": [{{
            "name": "rod",
            "morphology": {{"type": "bacillus", "length": 2.0, "radius": {R}}},
            "behaviours": [{{"type": "cell_adhesion", "sites": [{{"site_id": "adhesin"}}],
                             {limits}}}]
        }}],
        "populations": []
    }}"#
    );
    world_from_json_unchecked(&text).expect("model loads")
}

fn surface_bonds(w: &World) -> usize {
    w.bonds.iter().filter(|b| b.kind == BondKind::CellSurface).count()
}

/// A rod lying along x with its axis `height` above the floor.
fn rod_at(w: &mut World, height: f64) {
    w.spawn_agent_public(0, [0.0, FLOOR + height, 0.0], Some([1.0, 0.0, 0.0]));
}

#[test]
fn resting_rod_bonds_without_being_pushed() {
    let mut w = world(r#""max_surface_bonds_per_cap": 1"#);
    rod_at(&mut w, R); // exactly touching, no gravity
    w.run_steps(3);
    assert_eq!(surface_bonds(&w), 2, "both caps bond while touching");
}

#[test]
fn range_defaults_to_the_radius_and_can_be_set() {
    // 0.1 um above touching: out of the default range (the radius) ...
    let mut w = world(r#""max_surface_bonds_per_cap": 1"#);
    rod_at(&mut w, R + 0.1);
    w.run_steps(50);
    assert_eq!(surface_bonds(&w), 0, "hovering 0.1 um: no bond by default");
    // ... and inside a range of 0.6 um (centre to floor 0.5)
    let mut w = world(r#""max_surface_bonds_per_cap": 1, "surface_range": 0.6"#);
    rod_at(&mut w, R + 0.1);
    w.run_steps(3);
    assert_eq!(surface_bonds(&w), 2, "within surface_range: both caps bond");
}

#[test]
fn per_cap_limit_still_holds() {
    let mut w = world(r#""max_surface_bonds_per_cap": 2"#);
    rod_at(&mut w, R);
    w.run_steps(20);
    assert_eq!(surface_bonds(&w), 4);
}

#[test]
fn java_per_cell_mode_keeps_the_contact_rule() {
    // per-cell mode, resting exactly on the floor, nothing pushing: Java's
    // rule never registers contact, so no bond forms
    let mut w = world(r#""max_surface_bonds": 3"#);
    rod_at(&mut w, R);
    w.run_steps(50);
    assert_eq!(surface_bonds(&w), 0);
}
