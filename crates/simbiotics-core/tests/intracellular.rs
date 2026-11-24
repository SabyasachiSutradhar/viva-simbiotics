//! Milestone 5: states, links, triggers, ODEs, Gillespie, Boolean GRNs and
//! reporters - built through the spec loader so parsing is covered too.

use simbiotics_core::spec::world_from_json;
use simbiotics_core::World;

fn world(extra: &str) -> World {
    let text = format!(
        r#"{{"domain": {{"size": 40}}, "seed": 7, "constants": {{"TIME_STEP": 0.1}}, {extra}}}"#
    );
    world_from_json(&text).unwrap_or_else(|e| panic!("{e}"))
}

fn state(w: &World, a: usize, name: &str) -> f64 {
    w.agents[a].state(name).unwrap().value
}

/// Gillespie decay S -> 0 at rate g: E[S(t)] = S0 exp(-g t).
#[test]
fn gillespie_decay_mean_matches_exponential() {
    let mut w = world(
        r#""states": [{"state_id": "S", "state_type": "quantitative_species", "value": 200}],
           "behaviours": [{"behaviour_id": "rx", "behaviour_type": "gillespie", "use_extracellular_chemicals": false,
                           "reactions": [{"id": "decay", "rate": 0.05, "reactants": "S", "products": ""}]}],
           "species": [{"name": "c", "behaviours": ["rx"], "states": ["S"]}],
           "populations": [{"species": "c", "count": 60}]"#,
    );
    w.run_until(20.0);
    let mean: f64 = (0..60).map(|i| state(&w, i, "S")).sum::<f64>() / 60.0;
    let expect = 200.0 * (-0.05f64 * 20.0).exp();
    assert!(
        (mean - expect).abs() / expect < 0.05,
        "mean {mean}, expected {expect}"
    );
    // counts stay integral
    assert!((0..60).all(|i| state(&w, i, "S").fract() == 0.0));
}

/// Gillespie birth-death 0 -> S (k), S -> 0 (g S): stationary mean k/g.
/// With `use_extracellular_chemicals` the species is an intracellular chemical.
#[test]
fn gillespie_birth_death_into_intracellular_chemical() {
    let mut w = world(
        r#""chemicals": [{"chemical_id": "S", "diffusion_constant": 1, "degradation_constant": 0, "diffusable": true}],
           "behaviours": [{"behaviour_id": "rx", "behaviour_type": "gillespie",
                           "reactions": [{"id": "make", "rate": 5, "reactants": "", "products": "S"},
                                         {"id": "lose", "rate": 0.1, "reactants": "S", "products": ""}]}],
           "species": [{"name": "c", "behaviours": ["rx"]}],
           "populations": [{"species": "c", "count": 40}]"#,
    );
    w.run_until(60.0);
    let mean: f64 = w.agents.iter().map(|a| a.chem[0]).sum::<f64>() / 40.0;
    assert!((mean - 50.0).abs() < 5.0, "mean {mean}");
    // the chemical state mirrors the chemical
    assert_eq!(state(&w, 0, "S"), w.agents[0].chem[0]);
}

/// RK4 on dA/dt = -k A, and production into a chemical state.
#[test]
fn ode_decay_and_production() {
    let mut w = world(
        r#""chemicals": [{"chemical_id": "X", "diffusion_constant": 1, "degradation_constant": 0}],
           "behaviours": [{"behaviour_id": "decay", "behaviour_type": "differential_equations",
                           "use_extracellular_chemicals": false, "species_list": "A", "parameters": "k = 0.3",
                           "equations": [{"id": "A", "equation": "-k * A"}]},
                          {"behaviour_id": "make", "behaviour_type": "differential_equations",
                           "species_list": "X", "parameters": "k1 = 2.5",
                           "equations": [{"id": "X", "equation": "k1"}]}],
           "states": [{"state_id": "A", "state_type": "state", "value": 10}],
           "species": [{"name": "c", "behaviours": ["decay", "make"], "states": ["A"]}],
           "cells": [{"species": "c", "position": [0, 0, 0]}]"#,
    );
    w.run_until(5.0);
    let a = state(&w, 0, "A");
    assert!((a - 10.0 * (-1.5f64).exp()).abs() < 1e-5, "A = {a}");
    assert!(
        (w.agents[0].chem[0] - 12.5).abs() < 1e-9,
        "X = {}",
        w.agents[0].chem[0]
    );
}

/// A three-gene ring A -| B -| C -| A cycles with period 6 updates.
#[test]
fn boolean_ring_oscillates() {
    let mut w = world(
        r#""behaviours": [{"behaviour_id": "grn", "behaviour_type": "boolean_grn", "update_period": 1.0,
                           "network": {"nodes": [{"state_id": "A", "state": true}, {"state_id": "B", "state": false},
                                                 {"state_id": "C", "state": false}],
                                       "edges": [{"state_a": "A", "transition": "INHIBITS", "state_b": "B", "operator": "AND"},
                                                 {"state_a": "B", "transition": "INHIBITS", "state_b": "C", "operator": "AND"},
                                                 {"state_a": "C", "transition": "INHIBITS", "state_b": "A", "operator": "AND"}]}},
                          {"behaviour_id": "rep", "behaviour_type": "boolean_reporter", "state_id": "A"}],
           "species": [{"name": "c", "behaviours": ["grn", "rep"]}],
           "cells": [{"species": "c", "position": [0, 0, 0]}]"#,
    );
    let mut seq = Vec::new();
    for _ in 0..12 {
        w.run_until(w.time + 1.0);
        seq.push(w.agents[0].state("A").unwrap().active);
    }
    // period 6: the pattern repeats
    assert_eq!(&seq[0..6], &seq[6..12]);
    assert!(seq.contains(&true) && seq.contains(&false));
    let on = w.agents[0].state("A").unwrap().active;
    assert_eq!(
        w.agents[0].colour,
        if on {
            [180, 80, 0, 255]
        } else {
            [0, 80, 190, 255]
        }
    );
}

/// Triggers: `age > 2` adds a growth behaviour and changes colour once;
/// `age > 4` removes it again (the 12_triggers model).
#[test]
fn age_triggers_add_and_remove_behaviours() {
    let mut w = world(
        r#""actions": [{"action_id": "red", "action_type": "change_colour", "r": "255", "g": 0, "b": 0, "a": 150},
                       {"action_id": "add_growth", "action_type": "new_behaviour", "behaviour_id": "growth"},
                       {"action_id": "remove_growth", "action_type": "remove_behaviour", "behaviour_id": "growth"}],
           "behaviours": [{"behaviour_id": "growth", "behaviour_type": "constant_growth", "growth_rate": 0.02, "deviation": 0},
                          {"behaviour_id": "t1", "behaviour_type": "trigger", "conditions": "age > 2", "actions": "add_growth AND red"},
                          {"behaviour_id": "t2", "behaviour_type": "trigger", "conditions": "age > 4", "actions": "remove_growth"}],
           "species": [{"name": "c", "behaviours": ["t1", "t2"]}],
           "cells": [{"species": "c", "position": [0, 0, 0]}]"#,
    );
    let m0 = w.total_mass();
    w.run_until(2.0);
    assert!(!w.agents[0].behaviours.iter().any(|b| b.id == "growth"));
    w.run_until(3.0);
    assert!(w.agents[0].behaviours.iter().any(|b| b.id == "growth"));
    assert_eq!(w.agents[0].colour, [255, 0, 0, 150]);
    w.run_until(6.0);
    assert!(!w.agents[0].behaviours.iter().any(|b| b.id == "growth"));
    let grown = w.total_mass() - m0;
    // grew for ~2 s at 0.02
    assert!((grown - 0.04).abs() < 0.005, "grew {grown}");
}

/// Links: a state switches a behaviour; a behaviour's activity sets a state;
/// a delayed state-to-state link follows after the delay.
#[test]
fn links_bind_states_and_behaviours() {
    let mut w = world(
        r#""actions": [{"action_id": "off", "action_type": "change_state", "state_id": "GROW", "value": "false"}],
           "behaviours": [{"behaviour_id": "growth", "behaviour_type": "constant_growth", "growth_rate": 0.1, "deviation": 0},
                          {"behaviour_id": "t", "behaviour_type": "trigger", "conditions": "time >= 1", "actions": "off"}],
           "states": [{"state_id": "GROW", "state_type": "state", "active": true},
                      {"state_id": "GROWING", "state_type": "state", "active": false},
                      {"state_id": "ECHO", "state_type": "state", "active": true}],
           "links": [{"link_id": "l1", "link_type": "state_to_behaviour", "state_id": "GROW", "behaviour_id": "growth"},
                     {"link_id": "l2", "link_type": "behaviour_to_state", "behaviour_id": "growth", "state_id": "GROWING"},
                     {"link_id": "l3", "link_type": "state_to_state", "state_a_id": "ECHO", "state_b_id": "GROW", "delay": 1.0}],
           "species": [{"name": "c", "behaviours": ["growth", "t"], "states": ["GROW", "GROWING", "ECHO"], "links": ["l1", "l2", "l3"]}],
           "cells": [{"species": "c", "position": [0, 0, 0]}]"#,
    );
    w.run_until(0.5);
    assert!(w.agents[0].state("GROWING").unwrap().active);
    w.run_until(1.5);
    let a = &w.agents[0];
    assert!(!a.state("GROW").unwrap().active);
    assert!(
        !a.behaviours
            .iter()
            .find(|b| b.id == "growth")
            .unwrap()
            .active
    );
    assert!(!a.state("GROWING").unwrap().active);
    assert!(
        a.state("ECHO").unwrap().active,
        "delayed link fired too early"
    );
    w.run_until(3.0);
    assert!(!w.agents[0].state("ECHO").unwrap().active);
}

/// General condition on an intracellular quantity kills the cell; a
/// probabilistic action with p = 1 always runs; delayed actions wait.
#[test]
fn conditions_on_chemicals_and_compound_actions() {
    let mut w = world(
        r#""chemicals": [{"chemical_id": "X", "diffusion_constant": 1, "degradation_constant": 0}],
           "actions": [{"action_id": "die", "action_type": "kill_cell"},
                       {"action_id": "maybe_blue", "action_type": "probabilistic_action", "the_actions": "blue", "probability": 1.0},
                       {"action_id": "blue", "action_type": "change_colour", "r": 0, "g": 0, "b": 255, "a": 255},
                       {"action_id": "later", "action_type": "delayed_action", "the_actions": "green", "delay_time": 3.0},
                       {"action_id": "green", "action_type": "change_colour", "r": 0, "g": 255, "b": 0, "a": 255}],
           "behaviours": [{"behaviour_id": "make", "behaviour_type": "differential_equations", "species_list": "X",
                           "parameters": "k = 1", "equations": [{"id": "X", "equation": "k"}]},
                          {"behaviour_id": "t", "behaviour_type": "trigger", "conditions": "intra_X > 5", "actions": "die"},
                          {"behaviour_id": "p", "behaviour_type": "trigger", "conditions": "time > 0.5", "actions": "maybe_blue"},
                          {"behaviour_id": "d", "behaviour_type": "trigger", "conditions": "time >= 0", "actions": "later"}],
           "species": [{"name": "c", "behaviours": ["make", "t"]}, {"name": "q", "behaviours": ["p"]}, {"name": "r", "behaviours": ["d"]}],
           "cells": [{"species": "c", "position": [0, 0, 0]}, {"species": "q", "position": [5, 0, 0]}, {"species": "r", "position": [-5, 0, 0]}]"#,
    );
    w.run_until(1.0);
    assert_eq!(w.agents.len(), 3);
    let q = w.agents.iter().position(|a| a.species == 1).unwrap();
    assert_eq!(w.agents[q].colour, [0, 0, 255, 255]);
    let r = w.agents.iter().position(|a| a.species == 2).unwrap();
    assert_ne!(w.agents[r].colour, [0, 255, 0, 255]);
    w.run_until(6.0);
    assert_eq!(w.agents.len(), 2, "cell with X > 5 should have died");
    let r = w.agents.iter().position(|a| a.species == 2).unwrap();
    assert_eq!(w.agents[r].colour, [0, 255, 0, 255]);
}

/// Mitosis with an action runs it on division; reporters colour by quantity.
#[test]
fn mitosis_action_and_reporter() {
    let mut w = world(
        r#""chemicals": [{"chemical_id": "GFP", "diffusion_constant": 1, "degradation_constant": 0}],
           "actions": [{"action_id": "count", "action_type": "general_action", "lhs": "DIVS", "operator": "+", "rhs": "1"}],
           "states": [{"state_id": "DIVS", "state_type": "state", "value": 0}],
           "behaviours": [{"behaviour_id": "g", "behaviour_type": "constant_growth", "growth_rate": 0.5, "deviation": 0},
                          {"behaviour_id": "m", "behaviour_type": "mitosis", "action_id": "count"},
                          {"behaviour_id": "rep", "behaviour_type": "reporter", "chemical_id": "GFP", "factor": 2.0}],
           "species": [{"name": "c", "behaviours": ["g", "m", "rep"], "states": ["DIVS"], "initial_chemicals": {"GFP": 60}}],
           "cells": [{"species": "c", "position": [0, 0, 0]}]"#,
    );
    w.step();
    assert_eq!(w.agents[0].colour, [0, 120, 0, 255]);
    w.run_until(3.0);
    assert!(w.agents.len() >= 2);
    assert!(w
        .agents
        .iter()
        .any(|a| a.state("DIVS").unwrap().value >= 1.0));
}

/// Trigger conditions and actions may be JSON lists as well as Java's
/// `" AND "`-joined strings.
#[test]
fn trigger_lists_equal_and_strings() {
    let mut w = world(
        r#""actions": [{"action_id": "red", "action_type": "change_colour", "r": 255, "g": 0, "b": 0, "a": 150},
                       {"action_id": "on", "action_type": "change_state", "state_id": "S", "value": "true"}],
           "states": [{"state_id": "S", "state_type": "state", "active": false}],
           "behaviours": [{"behaviour_id": "t", "behaviour_type": "trigger",
                           "conditions": ["age > 1", "age < 5"], "actions": ["red", "on"]}],
           "species": [{"name": "c", "behaviours": ["t"], "states": ["S"]}],
           "cells": [{"species": "c", "position": [0, 0, 0]}]"#,
    );
    w.run_until(0.5);
    assert_ne!(w.agents[0].colour, [255, 0, 0, 150]);
    w.run_until(2.0);
    assert_eq!(w.agents[0].colour, [255, 0, 0, 150]);
    assert!(w.agents[0].state("S").unwrap().active);
}
