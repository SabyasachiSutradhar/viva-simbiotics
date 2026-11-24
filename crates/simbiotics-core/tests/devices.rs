//! Milestone 7: measurement devices, actuators, exporters and schedules.

use simbiotics_core::devices;
use simbiotics_core::spec::world_from_json;
use simbiotics_core::World;

fn world(extra: &str) -> World {
    let text = format!(
        r#"{{"domain": {{"size": 200}}, "seed": 5, "constants": {{"TIME_STEP": 0.1}}, {extra}}}"#
    );
    world_from_json(&text).unwrap_or_else(|e| panic!("{e}"))
}

/// MSD of free Brownian cells grows as (B/k)^2 t (see verification tests);
/// the sampler exporter records it through the `msd` device.
#[test]
fn msd_device_and_sampler() {
    let mut w = world(
        r#""forces": [{"type": "brownian", "constant": 2.4}, {"type": "friction", "constant": 2}],
           "species": [{"name": "s"}],
           "populations": [{"species": "s", "count": 400, "area": {"min": [-50, -50, -50], "max": [50, 50, 50]}}],
           "devices": [{"device_id": "msd", "device_type": "msd"}, {"device_id": "vac", "device_type": "vac"}],
           "exporters": [{"exporter_id": "sampler", "exporter_type": "sampler", "period": 5.0,
                          "samples": {"WorldTime": {"title": "time"}, "MSD": {"device_id": "msd", "title": "msd"},
                                      "VAC": {"device_id": "vac", "title": "vac"}, "CellNumber": {"species_id": "s", "title": "n"}}}]"#,
    );
    w.run_until(50.0);
    let msd = w.measure_device("msd");
    let slope = msd / 50.0;
    assert!((slope - 1.44).abs() / 1.44 < 0.15, "MSD/t = {slope}");
    let e = &w.exporters[0];
    assert_eq!(e.rows.len(), 10, "{:?}", e.rows);
    assert!(e.header.contains("msd") && e.header.contains("time") && e.header.contains("vac"));
    let last: Vec<f64> = e
        .rows
        .last()
        .unwrap()
        .split(',')
        .map(|x| x.parse().unwrap())
        .collect();
    assert!(last.contains(&400.0));
}

/// Optical density: zero for an empty world, grows with the population.
#[test]
fn spectrophotometer_od_grows_with_cells() {
    let mut a = world(
        r#""species": [{"name": "s"}], "devices": [{"device_id": "spectrophotometer", "device_type": "spectrophotometer", "x_resolution": 1.0, "y_resolution": 1.0}]"#,
    );
    assert!(a.measure_device("spectrophotometer").abs() < 1e-12);
    let mut b = world(
        r#""species": [{"name": "s", "diameter": 4}], "populations": [{"species": "s", "count": 500}],
           "devices": [{"device_id": "spectrophotometer", "device_type": "spectrophotometer", "x_resolution": 1.0, "y_resolution": 1.0}]"#,
    );
    let mut c = world(
        r#""species": [{"name": "s", "diameter": 4}], "populations": [{"species": "s", "count": 2000}],
           "devices": [{"device_id": "spectrophotometer", "device_type": "spectrophotometer", "x_resolution": 1.0, "y_resolution": 1.0}]"#,
    );
    let (ob, oc) = (
        b.measure_device("spectrophotometer"),
        c.measure_device("spectrophotometer"),
    );
    assert!(ob > 0.0 && oc > 2.0 * ob, "OD {ob} vs {oc}");
}

/// Chemostat: each step adds rate * cross-section over the whole face.
#[test]
fn chemostat_feeds_through_a_face() {
    let mut w = world(
        r#""chemicals": [{"chemical_id": "food", "diffusion_constant": 1, "degradation_constant": 0}],
           "diffusion": {"type": "standard", "depth": 3},
           "devices": [{"device_id": "c", "device_type": "chemostat",
                        "chemical_fluxes": [{"chemical_id": "food", "rate": 0.01}],
                        "environment_interfaces": [{"axis": "Y", "axis_face": "MIN"}]}]"#,
    );
    w.run_steps(10);
    // the last addition is still in the future buffer
    let expected = 0.01 * 200.0 * 200.0 * 9.0;
    assert!(
        (w.total_extracellular(0) - expected).abs() / expected < 1e-9,
        "{}",
        w.total_extracellular(0)
    );
}

/// Bactostat: cells arrive at rate * dt per step on the interface.
#[test]
fn bactostat_adds_cells() {
    let mut w = world(
        r#""species": [{"name": "s"}],
           "devices": [{"device_id": "b", "device_type": "bactostat",
                        "bacterial_fluxes": [{"species_id": "s", "rate": 2.0}],
                        "environment_interfaces": [{"axis": "Y", "axis_face": "MAX"}]}]"#,
    );
    w.run_until(100.0);
    let n = w.population() as f64;
    assert!((n - 200.0).abs() < 45.0, "{n} cells");
    assert!(w
        .agents
        .iter()
        .all(|a| (w.nodes[a.parent()].body.position[1] - 99.0).abs() < 1e-9));
}

/// Aggregates, bond statistics, biofilm height and the RDF.
#[test]
fn structure_measures() {
    let mut w = World::new([40.0, 20.0, 40.0], 1);
    let s = w.add_species(simbiotics_core::Species::sphere("s", 1.0));
    // a 4-cell chain and a 2-cell pair, bonded; one loner
    for x in [0.0, 1.0, 2.0, 3.0, 10.0, 11.0, -10.0] {
        w.spawn_at(s, [x, -9.5, 0.0]);
    }
    let m = simbiotics_core::interactions::SpringMechanism {
        id: "m".into(),
        spring_constant: 1.0,
        extension_percentage: 0.5,
        spring_offset: 0.0,
        rate: 0.0,
    };
    let mut fx = Vec::new();
    for (a, b) in [(0, 1), (1, 2), (2, 3), (4, 5)] {
        let (na, nb) = (w.agents[a].parent(), w.agents[b].parent());
        fx.push(simbiotics_core::world::Effect::AddBond(
            simbiotics_core::adhesion::spring_bond(
                simbiotics_core::BondKind::CellCell,
                na,
                Some(nb),
                [0.0; 3],
                &m,
                "i",
            ),
        ));
    }
    w.apply_effects(fx);
    let mut sizes = devices::aggregate_sizes(&w);
    sizes.sort();
    assert_eq!(sizes, vec![2, 4]);
    assert_eq!(devices::mean_aggregate_size(&w), 3.0);
    let (cells, bonded, unbonded, bonds, _) = devices::bond_statistics(&w);
    assert_eq!((cells, bonded, unbonded, bonds), (7, 6, 1, 8));
    // seven cells of diameter 1 lying on the floor (y = -9.5): heights 10.5 under them
    let (mean, _, _) = devices::biofilm_height(&w, 0.25, 0.25);
    assert!(mean > 0.0 && mean < 0.2, "{mean}");
    let rdf = devices::radial_distribution(&w, 0.7, 5.0);
    assert!(rdf.iter().map(|x| x.1).sum::<f64>() > 0.0);
}

/// Schedules: a pipette adds a chemical at a time, `save_and_exit` stops the
/// run and the exporters are written to the output directory.
#[test]
fn schedules_and_export() {
    let dir = std::env::temp_dir().join(format!("simbiotics_export_{}", std::process::id()));
    let _ = std::fs::remove_dir_all(&dir);
    let mut w = world(&format!(
        r#""output_dir": "{}",
           "chemicals": [{{"chemical_id": "dye", "diffusion_constant": 0, "degradation_constant": 0}}],
           "diffusion": {{"type": "standard", "depth": 0}},
           "species": [{{"name": "s"}}],
           "cells": [{{"species": "s", "position": [0, 0, 0], "name": "alice"}}],
           "exporters": [{{"exporter_id": "data", "exporter_type": "sampler", "period": 1.0,
                          "samples": [{{"type": "WorldTime", "title": "t"}},
                                      {{"type": "TotalExtracellularChemicalQuantity", "chemical_id": "dye", "title": "dye"}}]}},
                         {{"exporter_id": "timers", "exporter_type": "timers", "period": 2.0}}],
           "schedules": [{{"schedule_id": "p", "schedule_type": "pipette_event", "chemical_id": "dye", "time": 3.0, "value": 1.0,
                          "is_concentration": true}},
                         {{"schedule_id": "e", "schedule_type": "export_periodically", "period": 5.0}},
                         {{"schedule_id": "x", "schedule_type": "save_and_exit", "conditions": "time >= 8", "period": 1.0}}]"#,
        dir.display()
    ));
    w.run_until(100.0);
    assert!(w.finished);
    assert!(w.time < 9.5, "did not stop: t = {}", w.time);
    assert!((w.total_extracellular(0) - 200.0f64.powi(3)).abs() < 1e-3);
    assert_eq!(w.named_cell("alice"), Some(0));
    let csv = std::fs::read_to_string(dir.join("data.csv")).unwrap();
    assert!(csv.starts_with("t,dye\n"));
    assert!(csv.lines().count() >= 8);
    assert!(dir.join("timers.csv").exists());
    let _ = std::fs::remove_dir_all(&dir);
}
