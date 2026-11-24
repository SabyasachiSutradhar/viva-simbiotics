//! Milestone 6: motility, gene transfer, death and EPS.

use simbiotics_core::spec::world_from_json;
use simbiotics_core::{AgentKind, World};

fn world(extra: &str) -> World {
    let text = format!(
        r#"{{"domain": {{"size": 200}}, "seed": 11, "constants": {{"TIME_STEP": 0.05}}, {extra}}}"#
    );
    world_from_json(&text).unwrap_or_else(|e| panic!("{e}"))
}

fn mean_displacement(w: &World, start: &[[f64; 3]]) -> f64 {
    w.agents
        .iter()
        .zip(start)
        .map(|(a, s)| {
            let p = w.nodes[a.parent()].body.position;
            ((p[0] - s[0]).powi(2) + (p[1] - s[1]).powi(2) + (p[2] - s[2]).powi(2)).sqrt()
        })
        .sum::<f64>()
        / start.len() as f64
}

/// Runners that never stop travel at F / gamma in a straight line.
#[test]
fn run_and_tumble_runs_straight() {
    let mut w = world(
        r#""forces": [{"type": "friction", "constant": 2}],
           "behaviours": [{"behaviour_id": "rt", "behaviour_type": "run_tumble", "p_end_run": 0, "p_end_tumble": 1000, "run_force": 5}],
           "species": [{"name": "swimmer", "behaviours": ["rt"]}],
           "populations": [{"species": "swimmer", "count": 20, "area": {"min": [-20, -20, -20], "max": [20, 20, 20]}}]"#,
    );
    let start: Vec<[f64; 3]> = w
        .agents
        .iter()
        .map(|a| w.nodes[a.parent()].body.position)
        .collect();
    w.run_until(10.0);
    let d = mean_displacement(&w, &start);
    assert!(
        d > 20.0 && d < 25.5,
        "travelled {d}, expected ~2.5 um/s for 10 s"
    );
}

/// Random walk force spreads cells; without it they stay put.
#[test]
fn random_walk_spreads_cells() {
    let spec = |c: f64| {
        format!(
            r#""forces": [{{"type": "friction", "constant": 2}}],
               "behaviours": [{{"behaviour_id": "rw", "behaviour_type": "random_walk", "random_constant": {c}}}],
               "species": [{{"name": "s", "behaviours": ["rw"]}}],
               "populations": [{{"species": "s", "count": 50, "area": {{"min": [-20, -20, -20], "max": [20, 20, 20]}}}}]"#
        )
    };
    let mut a = world(&spec(1.0));
    let mut b = world(&spec(0.0));
    let sa: Vec<[f64; 3]> = a
        .agents
        .iter()
        .map(|x| a.nodes[x.parent()].body.position)
        .collect();
    let sb: Vec<[f64; 3]> = b
        .agents
        .iter()
        .map(|x| b.nodes[x.parent()].body.position)
        .collect();
    a.run_until(10.0);
    b.run_until(10.0);
    assert!(mean_displacement(&a, &sa) > 0.3);
    assert!(mean_displacement(&b, &sb) < 1e-9);
}

/// Chemotaxis up a static linear gradient: the population drifts towards
/// higher concentration.
#[test]
fn chemotaxis_climbs_gradient() {
    let mut w = world(
        r#""forces": [{"type": "friction", "constant": 2}],
           "chemicals": [{"chemical_id": "food", "diffusion_constant": 0, "degradation_constant": 0}],
           "diffusion": {"type": "static", "depth": 5},
           "behaviours": [{"behaviour_id": "ct", "behaviour_type": "chemotaxis", "chemical_id": "food", "run_force": 5,
                           "p_tumble_if_ascending": 1, "p_tumble_if_descending": 20}],
           "species": [{"name": "s", "behaviours": ["ct"]}],
           "populations": [{"species": "s", "count": 100, "area": {"min": [-10, -10, -10], "max": [10, 10, 10]}}]"#,
    );
    {
        let f = w.field.as_mut().unwrap();
        for v in 0..f.n_voxels() {
            let x = f.centre(v)[0];
            f.quantity[0][v] = 1000.0 + 5.0 * x;
            f.future[0][v] = f.quantity[0][v];
        }
    }
    w.run_until(40.0);
    let mean_x: f64 = w
        .agents
        .iter()
        .map(|a| w.nodes[a.parent()].body.position[0])
        .sum::<f64>()
        / 100.0;
    assert!(mean_x > 10.0, "mean x {mean_x}");
}

/// Conjugation spreads a plasmid state from donors to recipients on contact.
#[test]
fn conjugation_spreads_plasmid() {
    let mut w = world(
        r#""forces": [{"type": "collisions"}, {"type": "brownian", "constant": 2.4}, {"type": "friction", "constant": 2}],
           "constants": {"TIME_STEP": 0.05},
           "states": [{"state_id": "plasmid", "state_type": "state", "active": true},
                      {"state_id": "plasmid_off", "state_type": "state", "active": false}],
           "behaviours": [{"behaviour_id": "conj", "behaviour_type": "conjugation", "gene_id": "plasmid", "rate": 20}],
           "species": [{"name": "donor", "behaviours": ["conj"], "states": ["plasmid"]},
                       {"name": "recipient", "behaviours": ["conj"], "states": [{"state_id": "plasmid", "active": false}]}],
           "populations": [{"species": "donor", "count": 30, "area": {"min": [-6, -6, -6], "max": [6, 6, 6]}},
                           {"species": "recipient", "count": 120, "area": {"min": [-6, -6, -6], "max": [6, 6, 6]}}]"#,
    );
    let infected = |w: &World| {
        w.agents
            .iter()
            .filter(|a| a.state("plasmid").unwrap().active)
            .count()
    };
    assert_eq!(infected(&w), 30);
    w.run_until(10.0);
    assert!(infected(&w) > 60, "only {} carry the plasmid", infected(&w));
}

/// Pressure death removes crowded cells; EPS secretion makes EPS particles
/// that are not counted as cells.
#[test]
fn pressure_death_and_eps() {
    let mut w = world(
        r#""forces": [{"type": "collisions"}, {"type": "friction", "constant": 2}],
           "constants": {"SPACE_BETWEEN_CELLS": 0.3},
           "behaviours": [{"behaviour_id": "pd", "behaviour_type": "pressure_death", "threshold": 5}],
           "species": [{"name": "s", "behaviours": ["pd"]}],
           "populations": [{"species": "s", "count": 80, "area": {"min": [-2, -2, -2], "max": [2, 2, 2]}}]"#,
    );
    w.run_steps(3);
    assert!(w.population() < 80, "nobody died");
    let mut e = world(
        r#""forces": [{"type": "collisions"}, {"type": "friction", "constant": 2}],
           "behaviours": [{"behaviour_id": "eps", "behaviour_type": "eps_secretion", "growth_rate": 0.5, "deviation": 0,
                           "volume_threshold": 0.25, "max_secretions": 3}],
           "species": [{"name": "s", "behaviours": ["eps"]}],
           "cells": [{"species": "s", "position": [0, 0, 0]}]"#,
    );
    e.run_until(20.0);
    let eps = e.agents.iter().filter(|a| a.kind == AgentKind::Eps).count();
    assert_eq!(e.population(), 1);
    assert!((1..=4).contains(&eps), "{eps} EPS particles");
}
