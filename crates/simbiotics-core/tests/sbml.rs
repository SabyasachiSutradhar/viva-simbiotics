//! SBML behaviour (`SBMLModule`): A -> 2B at rate k A inside each cell.

use simbiotics_core::spec::world_from_json;

#[test]
fn sbml_conversion_in_cells() {
    let file =
        std::path::Path::new(env!("CARGO_MANIFEST_DIR")).join("tests/data/sbml/conversion.xml");
    let mut w = world_from_json(&format!(
        r#"{{"domain": {{"size": 30}}, "constants": {{"TIME_STEP": 0.01}},
            "behaviours": [{{"behaviour_id": "net", "behaviour_type": "sbml", "sbml_file": "{}", "time_step": 0.05, "sbml_time_step": 0.01}}],
            "species": [{{"name": "c", "behaviours": ["net"]}}],
            "cells": [{{"species": "c", "position": [0, 0, 0]}}]}}"#,
        file.display()
    ))
    .unwrap_or_else(|e| panic!("{e}"));
    let a = w.chemical_index("A").unwrap();
    let b = w.chemical_index("B").unwrap();
    assert!(!w.chemicals[a].diffusable);
    w.run_until(5.0);
    // the cell was resized to the compartment: 1e-15 L * 1e15 = 1 um^3
    assert!(
        (w.body(0).volume() - 1.0).abs() < 1e-6,
        "volume {} d {}",
        w.body(0).volume(),
        w.body(0).diameter
    );
    let qa = w.agents[0].chem[a];
    let qb = w.agents[0].chem[b];
    // integration started after the first step and updates every 0.05 s
    let expect = 1000.0 * (-0.2f64 * (5.0 - 0.05)).exp();
    assert!(
        (qa - expect).abs() / expect < 0.03,
        "A = {qa}, expected ~{expect}"
    );
    assert!((qb - 2.0 * (1000.0 - qa)).abs() < 1e-6, "B = {qb}");
}
