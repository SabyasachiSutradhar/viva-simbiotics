//! `cell_adhesion` `max_cell_bonds` with Java's sequential counting.
//!
//! Java's `CellAdhesion.cellAdhesion` checks the cap of the cell itself once
//! per node, before looping over its contacts, and the partner's cap before
//! each bond; both counters rise as soon as a bond forms. Only the node with
//! the smaller id of a pair attempts. So, with bonding certain (rate dt >= 1):
//! * a hub with the SMALLEST id bonds every contact in one pass (its own cap
//!   is not re-checked inside the loop - a Java quirk, kept);
//! * a hub with the LARGEST id is bonded by its partners in turn, and the
//!   partners stop once its counter reaches the cap.

use simbiotics_core::spec::world_from_json;
use simbiotics_core::{BondKind, World};

const PARTNERS: [[f64; 3]; 6] = [
    [1.9, 0.0, 0.0],
    [-1.9, 0.0, 0.0],
    [0.0, 1.9, 0.0],
    [0.0, -1.9, 0.0],
    [0.0, 0.0, 1.9],
    [0.0, 0.0, -1.9],
];

/// Spheres r = 1, one adhesin each, rate 50/s with dt 0.02 (rate dt = 1),
/// max_cell_bonds 2; no forces, so nothing moves.
fn world() -> World {
    let text = r#"{
        "domain": {"size": [40, 40, 40]},
        "seed": 1, "threads": 1,
        "constants": {"TIME_STEP": 0.02},
        "boundaries": {"x": "inactive", "y": "inactive", "z": "inactive"},
        "forces": [],
        "interaction_mechanisms": [{"id": "m", "spring_constant": 40, "spring_offset": 0.1,
                                    "extension_percentage": 0.5, "rate": 50}],
        "interactions": [{"id": "i", "partner_a": "ad", "partner_b": "ad", "mechanism": "m"}],
        "species": [{"name": "cell", "diameter": 2.0,
                     "behaviours": [{"type": "cell_adhesion", "sites": [{"site_id": "ad"}],
                                     "max_cell_bonds": 2}]}],
        "populations": []
    }"#;
    world_from_json(text).expect("model loads")
}

/// Cell-cell bonds of the cell with id `hub` after `steps` steps.
fn hub_bonds(hub_first: bool, steps: u64) -> usize {
    let mut w = world();
    if hub_first {
        w.spawn_agent_public(0, [0.0; 3], None);
    }
    for p in PARTNERS {
        w.spawn_agent_public(0, p, None);
    }
    if !hub_first {
        w.spawn_agent_public(0, [0.0; 3], None);
    }
    let hub_id = if hub_first { 0 } else { PARTNERS.len() as u64 };
    w.run_steps(steps);
    let hub_node = w.agents[w.agent_by_id(hub_id).expect("hub alive")].nodes[0];
    w.bonds
        .iter()
        .filter(|b| b.kind == BondKind::CellCell && b.involves(hub_node))
        .count()
}

#[test]
fn hub_with_the_smallest_id_bonds_all_contacts_in_one_pass() {
    assert_eq!(hub_bonds(true, 1), 6);
    assert_eq!(hub_bonds(true, 5), 6);
}

#[test]
fn hub_with_the_largest_id_stops_at_the_cap() {
    assert_eq!(hub_bonds(false, 1), 2);
    assert_eq!(hub_bonds(false, 5), 2);
}
