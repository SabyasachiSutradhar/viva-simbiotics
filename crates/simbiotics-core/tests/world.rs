//! World-level behaviour of the engine (M1 physics on the node/agent model).

use simbiotics_core::{Behaviour, Force, Species, World};

fn fig9_world(x: f64, n: usize, threads: usize) -> World {
    let mut w = World::new([x, x, x], 42);
    w.define_constant("TIME_STEP", 0.1);
    w.define_constant("SPACE_BETWEEN_CELLS", 0.5);
    w.add_force(Force::Collisions);
    w.add_force(Force::Brownian { constant: 2.4 });
    w.add_force(Force::Friction { constant: 2.0 });
    let s = w.add_species(Species::sphere("species_a", 1.0));
    w.populate(s, n);
    w.threads = threads;
    w
}

fn positions_by_id(w: &World) -> Vec<(u64, [f64; 3])> {
    let mut v: Vec<(u64, [f64; 3])> = w.nodes.iter().map(|n| (n.id, n.body.position)).collect();
    v.sort_by_key(|x| x.0);
    v
}

#[test]
fn time_advances_by_dt() {
    let mut w = fig9_world(50.0, 100, 1);
    w.run_steps(10);
    assert!((w.time - 1.0).abs() < 1e-9);
    assert_eq!(w.step_count, 10);
}

#[test]
fn results_do_not_depend_on_thread_count() {
    let mut a = fig9_world(40.0, 500, 1);
    let mut b = fig9_world(40.0, 500, 4);
    a.run_steps(50);
    b.run_steps(50);
    assert_eq!(positions_by_id(&a), positions_by_id(&b));
}

#[test]
fn cells_stay_inside_solid_box() {
    let mut w = fig9_world(20.0, 200, 2);
    w.run_steps(300);
    for c in &w.nodes {
        for a in 0..3 {
            assert!(c.body.position[a] >= w.bounds.min[a] + c.body.radius() - 1e-9);
            assert!(c.body.position[a] <= w.bounds.max[a] - c.body.radius() + 1e-9);
        }
    }
}

#[test]
fn growth_and_mitosis_increase_population() {
    let mut w = World::new([60.0; 3], 1);
    w.define_constant("TIME_STEP", 0.1);
    w.add_force(Force::Collisions);
    w.add_force(Force::Friction { constant: 2.0 });
    let mut sp = Species::sphere("grower", 1.0);
    sp.behaviours = vec![Behaviour::constant_growth(0.01, 0.2), Behaviour::mitosis()];
    let s = w.add_species(sp);
    w.populate(s, 10);
    let m0 = w.total_mass();
    w.run_until(200.0);
    assert!(w.population() > 10, "no division happened");
    assert!(w.total_mass() > m0);
    // every agent owns exactly one node and every node points back to it
    for (i, a) in w.agents.iter().enumerate() {
        assert_eq!(a.nodes.len(), 1);
        assert_eq!(w.nodes[a.parent()].agent as usize, i);
    }
}
