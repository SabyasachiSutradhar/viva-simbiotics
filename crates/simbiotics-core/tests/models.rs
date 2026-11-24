//! Milestone 8: initial conditions and the Simbiotics JSON model loader,
//! exercised on the example models shipped with Simbiotics 1.1
//! (`tests/data/models`, copied from `simbiotics-1.1/examples/models`).

use simbiotics_core::spec::world_from_json;
use simbiotics_core::{BondKind, World};

fn model(name: &str) -> String {
    let p = std::path::Path::new(env!("CARGO_MANIFEST_DIR"))
        .join("tests/data/models")
        .join(name);
    std::fs::read_to_string(&p).unwrap_or_else(|e| panic!("{}: {e}", p.display()))
}

fn load(name: &str) -> World {
    world_from_json(&model(name)).unwrap_or_else(|e| panic!("{name}: {e}"))
}

/// Every example that uses only modules registered in Simbiotics'
/// `Library` loads and runs; the rest fail with a clear message.
#[test]
fn example_models_load_and_run() {
    let ok = [
        "1_aggregation.json",
        "2_boundaries.json",
        "3_biofilm.json",
        "4_boolean_grn.json",
        "5_nutrients.json",
        "6_morphogenesis_toy.json",
        "6_ode_grn.json",
        "7_membrane_transport.json",
        "8_colony.json",
        "11_boundary_interfaces.json",
        "12_triggers.json",
        "13_differential_equations.json",
        "14_hertzian_contact.json",
        "16_gillespie.json",
        "17_biofilm_2D.json",
        "18_chemotaxis.json",
        "22_conjugation.json",
        "biofilm_colonisation.json",
        "coaggregation.json",
        "colony_growth.json",
        "tut4_triggers.json",
        "tut5_logicgates.json",
    ];
    for name in ok {
        let mut w = load(name);
        w.threads = 2;
        w.run_until(0.5);
        assert!(w.time >= 0.49, "{name} did not run");
    }
    // unregistered in Java's Library, or needing external files
    for (name, why) in [
        ("raf.json", "raf_reporter"),
        ("form_basemodel.json", "form_pulser_grn"),
        ("9_sbml.json", "sbml"),
        ("load_colony.json", "small_colony.csv"),
        ("10_microscopy_loading.json", "image1.csv"),
    ] {
        let e = world_from_json(&model(name))
            .err()
            .unwrap_or_else(|| panic!("{name} should fail"));
        assert!(e.contains(why), "{name}: {e}");
    }
}

/// The coaggregation workbench: 500 + 500 adhesive cells in a 20x40x20 box
/// with three specific interactions; bonds form within a second.
#[test]
fn coaggregation_model() {
    let mut w = load("coaggregation.json");
    assert_eq!(w.population(), 1000);
    assert_eq!(w.bounds.size(), [20.0, 40.0, 20.0]);
    assert_eq!(w.interactions.interactions.len(), 3);
    assert_eq!(w.dt(), 0.01);
    assert_eq!(w.devices.len(), 2);
    w.threads = 2;
    w.run_until(1.0);
    assert!(
        w.bonds
            .iter()
            .filter(|b| b.kind == BondKind::CellCell)
            .count()
            > 100
    );
}

/// 12_triggers: cells start growing (and turn red) once older than 50 s.
#[test]
fn triggers_model() {
    let mut w = load("12_triggers.json");
    w.threads = 2;
    w.run_until(50.5);
    assert!(w
        .agents
        .iter()
        .all(|a| a.behaviours.iter().any(|b| b.id == "growth")));
    assert!(w.agents.iter().all(|a| a.colour == [255, 0, 0, 150]));
}

/// 4_boolean_grn: the network drives GENE_A, and triggers colour the cells.
#[test]
fn boolean_grn_model() {
    let mut w = load("4_boolean_grn.json");
    w.run_until(3.0);
    let a = w
        .agents
        .iter()
        .find(|a| a.state("GENE_A").is_some())
        .expect("GRN cells");
    assert!(a.state("GENE_B").is_some() && a.state("GENE_C").is_some());
}

/// 2D models put every node on the y = 0 plane in a world 1 um thick.
#[test]
fn two_d_world() {
    let mut w = load("17_biofilm_2D.json");
    w.run_until(1.0);
    for n in &w.nodes {
        assert_eq!(n.body.position[1], 0.0);
    }
}

fn spec(extra: &str) -> World {
    world_from_json(&format!(
        r#"{{"domain": {{"size": [40, 40, 40]}}, "seed": 3, {extra}}}"#
    ))
    .unwrap_or_else(|e| panic!("{e}"))
}

#[test]
fn initial_conditions_place_and_modify_cells() {
    let w = spec(
        r#""chemicals": [{"chemical_id": "X", "diffusion_constant": 1, "degradation_constant": 0}],
           "diffusion": {"depth": 2},
           "species": [{"name": "a"}, {"name": "b"}],
           "initial_conditions": [
             {"type": "initial_cell_state_activity", "species_id": "a", "state_id": "ON", "value": false},
             {"type": "initial_grid_of_cells", "species_id": "a", "pos_x": 0, "pos_y": 0, "pos_z": 0,
              "area_x": 4, "area_y": 0, "area_z": 4, "spacing_x": 2, "spacing_y": 1, "spacing_z": 2},
             {"type": "initial_population_in_area", "species_id": "b", "population": 30,
              "position_x": 10, "position_y": 10, "position_z": 10, "area_x": 6, "area_y": 6, "area_z": 6},
             {"initial_condition_key": "initial_cell_position", "species_id": "b", "position_x": -15, "position_y": 0,
              "position_z": 0, "cell_name": "bob"},
             {"type": "initial_intracellular_chemical_quantity", "species_id": "b", "chemical_id": "X", "quantity": 7},
             {"type": "initial_chemical_concentration_everywhere", "chemical_id": "X", "concentration": 0.5},
             {"type": "initial_chemical_quantity", "chemical_id": "X", "quantity": 100, "position": "[0.0, 0.0, 0.0]"},
             {"type": "initial_population", "species_id": "a", "population": 5, "on": false}
           ]"#,
    );
    let a: Vec<_> = w.agents.iter().filter(|x| x.species == 0).collect();
    assert_eq!(a.len(), 9, "3x3 grid");
    assert!(a.iter().all(|x| !x.state("ON").unwrap().active));
    let b: Vec<_> = w.agents.iter().filter(|x| x.species == 1).collect();
    assert_eq!(b.len(), 31);
    for x in b.iter().take(30) {
        let p = w.nodes[x.parent()].body.position;
        assert!(p.iter().all(|c| (*c - 10.0).abs() <= 3.0), "{p:?}");
    }
    assert!(b.iter().all(|x| x.chem[0] == 7.0));
    let bob = w.named_cell("bob").unwrap();
    assert_eq!(
        w.nodes[w.agents[bob].parent()].body.position,
        [-15.0, 0.0, 0.0]
    );
    let f = w.field.as_ref().unwrap();
    assert_eq!(f.quantity_at(0, [0.0; 3]), 100.0);
    assert!((f.concentration_at(0, [15.0; 3]) - 0.5).abs() < 1e-12);
}

/// Snapshot (geometry image CSV) and microscopy loaders.
#[test]
fn population_from_files() {
    let dir = std::env::temp_dir().join(format!("simb_ic_{}", std::process::id()));
    std::fs::create_dir_all(&dir).unwrap();
    let snap = dir.join("colony.csv");
    let mut text = String::from("h1\nh2\nh3\nh4\nh5\nh6\n");
    // two rods (agent 7 and 9), sphere rows: type,id,agent_type,agent_id,cell_type,body_type,body_class,x,y,z,r,r,g,b,a,p,n,m,bonds
    for (gid, aid, x) in [(1, 7, -1.0), (2, 7, 1.0), (3, 9, 5.0), (4, 9, 7.0)] {
        text.push_str(&format!(
            "sphere,{gid},cell,{aid},rod,extended,capsule,{x},0,0,0.5,1,2,3,4,0,0,1,1\n"
        ));
    }
    std::fs::write(&snap, text).unwrap();
    let micro = dir.join("image.csv");
    std::fs::write(&micro, "a,512,512,25\na,0,0,0\nghost,1,1,1\n").unwrap();
    let w = spec(&format!(
        r#""species": [{{"name": "rod", "morphology": {{"type": "bacillus", "length": 1, "radius": 0.5}}}}, {{"name": "a"}}],
           "initial_conditions": [
             {{"type": "initial_population_image", "species_id": "rod", "image_file": "{}", "rods": true}},
             {{"type": "initial_population_microscopy_image", "image_file": "{}", "image_x": 1024, "image_y": 1024, "image_z": 50,
               "area_x": 10, "area_y": 10, "area_z": 2}}]"#,
        snap.display(),
        micro.display()
    ));
    let rods: Vec<_> = w.agents.iter().filter(|a| a.species == 0).collect();
    assert_eq!(rods.len(), 2);
    let c = w.agent_position(0);
    assert!(c[0].abs() < 0.6, "rod centre {c:?}");
    let a: Vec<_> = w
        .agents
        .iter()
        .filter(|a| a.species == 1)
        .map(|a| w.nodes[a.parent()].body.position)
        .collect();
    assert_eq!(a.len(), 2, "unknown species rows are skipped");
    assert_eq!(a[0], [0.0, 0.0, 0.0]);
    assert_eq!(a[1], [-10.0, -10.0, -2.0]);
    let _ = std::fs::remove_dir_all(&dir);
}
