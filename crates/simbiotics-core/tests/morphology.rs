//! Milestone 4: rods (`BacillusMorphology`/`CapsularBody`), chains and
//! branches, rod collisions and 2D physics.

use simbiotics_core::morphology::BodyNode;
use simbiotics_core::{Behaviour, BondKind, Force, Morphology, Species, World};

fn rod_species(name: &str, length: f64, radius: f64) -> Species {
    let mut sp = Species::sphere(name, 2.0 * radius);
    sp.morphology = Morphology::bacillus(length, radius);
    sp
}

fn rod_world(seed: u64) -> World {
    let mut w = World::new([60.0, 60.0, 60.0], seed);
    w.define_constant("TIME_STEP", 0.01);
    w.define_constant("INITIAL_VOLUME_VARIATION", 0.0);
    w
}

#[test]
fn rod_body_matches_capsular_body() {
    let mut w = rod_world(1);
    let s = w.add_species(rod_species("rod", 2.0, 0.5));
    w.spawn_at(s, [0.0; 3]);
    let a = &w.agents[0];
    assert_eq!(a.nodes.len(), 2);
    let rod = a.rod.unwrap();
    assert!((rod.length - 2.0).abs() < 1e-12);
    // true capsule volume pi r^2 (L + 4 r / 3)
    let v = std::f64::consts::PI * 0.25 * (2.0 + 4.0 / 3.0 * 0.5);
    assert!((rod.mass - v).abs() < 1e-12);
    assert!((w.nodes[a.nodes[0] as usize].body.mass - v / 2.0).abs() < 1e-12);
    assert_eq!(w.bonds.len(), 1);
    assert_eq!(w.bonds[0].kind, BondKind::Spine);
    assert!((w.bonds[0].resting_length - 2.0).abs() < 1e-12);
    // spawned along +x around the spawn point
    assert_eq!(w.nodes[a.nodes[0] as usize].body.position, [-1.0, 0.0, 0.0]);
    assert_eq!(w.nodes[a.nodes[1] as usize].body.position, [1.0, 0.0, 0.0]);
}

/// Java's `(4/3)*r` is integer division: with PORT_SPHERE_MASS_PREFACTOR = 1
/// (mode base) the rod's volume is pi r^2 (L + r), and its length follows
/// from its mass by the same formula.
#[test]
fn rod_volume_java_factor() {
    let mut w = rod_world(1);
    w.define_constant("PORT_SPHERE_MASS_PREFACTOR", 1.0);
    let s = w.add_species(rod_species("rod", 2.0, 0.5));
    w.spawn_at(s, [0.0; 3]);
    let rod = w.agents[0].rod.unwrap();
    assert!((rod.length - 2.0).abs() < 1e-12);
    assert!((rod.mass - std::f64::consts::PI * 0.25 * 2.5).abs() < 1e-12);
    assert_eq!(rod.cap, 1.0);
}

/// Growth lengthens the spine; at L >= 2 L_b + 2 r the rod splits into two
/// rods laid end to end along its axis, each with half the mother's mass
/// (and the length that mass gives).
fn grow_until_division(java: bool) -> (World, f64) {
    let mut w = rod_world(2);
    if java {
        w.define_constant("PORT_ROD_DIVISION_JAVA", 1.0);
        w.define_constant("PORT_SPHERE_MASS_PREFACTOR", 1.0);
    }
    w.add_force(Force::Interactions);
    w.add_force(Force::Friction { constant: 2.0 });
    let mut sp = rod_species("rod", 2.0, 0.5);
    sp.behaviours = vec![Behaviour::constant_growth(0.2, 0.0), Behaviour::mitosis()];
    let s = w.add_species(sp);
    w.spawn_at(s, [0.0; 3]);
    let l0 = w.agents[0].rod.unwrap().length;
    w.run_steps(100);
    let l1 = w.agents[0].rod.unwrap().length;
    assert!(l1 > l0, "no elongation");
    // spine rest length follows the body length
    assert!((w.bonds[0].resting_length - l1).abs() < 1e-12);
    // run until it divides: need L = 2*2 + 1 = 5
    let mut t = 0;
    let mut m_before = 0.0;
    while w.agents.len() == 1 && t < 20_000 {
        m_before = w.agents[0].rod.unwrap().mass;
        w.step();
        t += 1;
    }
    assert_eq!(w.agents.len(), 2, "never divided");
    // growth is applied in the division step before the division
    let m_div = m_before + 0.2 * 0.01; // TIME_STEP 0.01
    (w, m_div)
}

fn check_daughters_on_axis(w: &World) {
    for a in &w.agents {
        let p: Vec<_> = a
            .nodes
            .iter()
            .map(|&n| w.nodes[n as usize].body.position)
            .collect();
        assert!(
            p[0][1].abs() < 0.05 && p[1][1].abs() < 0.05,
            "left the axis: {p:?}"
        );
    }
    assert_eq!(
        w.bonds.iter().filter(|b| b.kind == BondKind::Spine).count(),
        2
    );
    // the two daughters sit on either side of the old centre
    let x0 = w.agent_position(0)[0];
    let x1 = w.agent_position(1)[0];
    assert!(x0 * x1 < 0.0 || (x0 - x1).abs() > 2.0, "{x0} {x1}");
}

#[test]
fn rod_grows_and_divides_along_its_axis_conserving_mass() {
    let (w, m_div) = grow_until_division(false);
    let total: f64 = w.agents.iter().map(|a| a.rod.unwrap().mass).sum();
    assert!((total - m_div).abs() < 1e-12, "mass {total} vs {m_div}");
    let l_half = (m_div / 2.0) / (std::f64::consts::PI * 0.25) - 4.0 / 3.0 * 0.5;
    for a in &w.agents {
        let r = a.rod.unwrap();
        assert!((r.mass - m_div / 2.0).abs() < 1e-12);
        assert!((r.length - l_half).abs() < 1e-9, "{} vs {l_half}", r.length);
        assert!((r.birth_length - 2.0).abs() < 1e-12, "birth length is the species'");
    }
    check_daughters_on_axis(&w);
}

/// `PORT_ROD_DIVISION_JAVA = 1` with Java's volume factor 1 (mode base):
/// Java's CapsularBody.divide - both daughters reset to the birth length and
/// its mass (mass is lost).
#[test]
fn rod_division_java_mode_resets_to_birth_length() {
    let (w, m_div) = grow_until_division(true);
    let m_b = std::f64::consts::PI * 0.25 * (0.5 + 2.0);
    for a in &w.agents {
        let r = a.rod.unwrap();
        assert!((r.length - 2.0).abs() < 1e-9);
        assert!((r.mass - m_b).abs() < 1e-12);
    }
    assert!(m_div - 2.0 * m_b > 0.9 * std::f64::consts::PI * 0.125, "Java loses ~rho pi r^3");
    check_daughters_on_axis(&w);
}

/// Overlapping parallel rods are pushed apart by `collisions_extended`.
#[test]
fn capsule_collisions_separate_overlapping_rods() {
    let mut w = rod_world(3);
    w.add_force(Force::CapsuleCollisions { max_range: 10.0 });
    w.add_force(Force::Interactions);
    w.add_force(Force::Friction { constant: 2.0 });
    let s = w.add_species(rod_species("rod", 3.0, 0.5));
    w.spawn_at(s, [0.0; 3]);
    w.spawn_at(s, [0.5, 0.6, 0.0]);
    w.run_until(3.0);
    let ya: f64 = w.agents[0]
        .nodes
        .iter()
        .map(|&n| w.nodes[n as usize].body.position[1])
        .sum::<f64>()
        / 2.0;
    let yb: f64 = w.agents[1]
        .nodes
        .iter()
        .map(|&n| w.nodes[n as usize].body.position[1])
        .sum::<f64>()
        / 2.0;
    assert!(yb - ya >= 0.99, "rods still overlap: gap {}", yb - ya);
    // rods stay straight (spine intact)
    assert_eq!(w.bonds.len(), 2);
}

/// A 2D rod colony: every node stays on the plane, no spine breaks.
#[test]
fn rod_colony_grows_in_2d() {
    let mut w = rod_world(4);
    w.define_constant("PORT_2D_AXIS", 1.0);
    w.define_constant("PORT_2D_PLANE", 0.0);
    w.add_force(Force::CapsuleCollisions { max_range: 10.0 });
    w.add_force(Force::Interactions);
    w.add_force(Force::Friction { constant: 2.0 });
    let mut sp = rod_species("rod", 2.0, 0.5);
    sp.behaviours = vec![Behaviour::constant_growth(0.3, 0.2), Behaviour::mitosis()];
    let s = w.add_species(sp);
    w.spawn_at(s, [0.0; 3]);
    w.run_until(60.0);
    assert!(w.population() >= 8, "only {} cells", w.population());
    assert_eq!(
        w.bonds.iter().filter(|b| b.kind == BondKind::Spine).count(),
        w.population()
    );
    for n in &w.nodes {
        assert_eq!(n.body.position[1], 0.0);
    }
}

/// Chains: N spheres, N-1 internal bonds, no division; branches: a tree.
#[test]
fn chained_and_branching_bodies() {
    let mut w = rod_world(5);
    w.add_force(Force::RigidBonds);
    w.add_force(Force::Collisions);
    w.add_force(Force::Brownian { constant: 0.5 });
    w.add_force(Force::Friction { constant: 2.0 });
    let chain: Vec<BodyNode> = (0..4)
        .map(|i| BodyNode {
            offset: [i as f64, 0.0, 0.0],
            diameter: 1.0,
            parent: i.max(1) - 1,
        })
        .collect();
    let mut sp = Species::sphere("chain", 1.0);
    sp.morphology = Morphology::Chained { nodes: chain };
    sp.behaviours = vec![Behaviour::mitosis()];
    let c = w.add_species(sp);
    let tree = vec![
        BodyNode {
            offset: [0.0, 0.0, 0.0],
            diameter: 1.0,
            parent: 0,
        },
        BodyNode {
            offset: [1.0, 0.0, 0.0],
            diameter: 1.0,
            parent: 0,
        },
        BodyNode {
            offset: [-1.0, 0.0, 0.0],
            diameter: 1.0,
            parent: 0,
        },
        BodyNode {
            offset: [0.0, 1.0, 0.0],
            diameter: 1.0,
            parent: 0,
        },
        BodyNode {
            offset: [0.0, 2.0, 0.0],
            diameter: 1.0,
            parent: 3,
        },
    ];
    let mut sp = Species::sphere("tree", 1.0);
    sp.morphology = Morphology::Branching { nodes: tree };
    let b = w.add_species(sp);
    w.spawn_at(c, [-10.0, 0.0, 0.0]);
    w.spawn_at(b, [10.0, 0.0, 0.0]);
    assert_eq!(w.nodes.len(), 9);
    assert_eq!(
        w.bonds.iter().filter(|x| x.kind == BondKind::Spine).count(),
        3
    );
    assert_eq!(
        w.bonds
            .iter()
            .filter(|x| x.kind == BondKind::Branch)
            .count(),
        4
    );
    let deg0 = w
        .bonds
        .iter()
        .filter(|x| x.kind == BondKind::Branch && x.a == w.agents[1].nodes[0])
        .count();
    assert_eq!(deg0, 3, "tree root has three children");
    w.run_until(10.0);
    assert_eq!(w.agents.len(), 2, "chained bodies do not divide");
    assert_eq!(w.bonds.len(), 7);
    // the chain holds together: neighbours stay near contact
    for bd in w.bonds.iter().filter(|x| x.kind == BondKind::Spine) {
        let d = {
            let p = w.nodes[bd.a as usize].body.position;
            let q = w.nodes[bd.b.unwrap() as usize].body.position;
            ((p[0] - q[0]).powi(2) + (p[1] - q[1]).powi(2) + (p[2] - q[2]).powi(2)).sqrt()
        };
        assert!(d < 1.5, "chain link stretched to {d}");
    }
}

/// The spec loader builds rods from `{"type": "bacillus"}`.
#[test]
fn spec_bacillus() {
    let w = simbiotics_core::spec::world_from_json_unchecked(
        r#"{"domain": {"size": 50},
            "forces": [{"type": "collisions_extended", "max_range": 5}, {"type": "interactions"}],
            "species": [{"name": "rod", "morphology": {"type": "bacillus", "length": 3.0, "radius": 0.5}}],
            "populations": [{"species": "rod", "count": 20}]}"#,
    )
    .unwrap();
    assert_eq!(w.population(), 20);
    assert_eq!(w.nodes.len(), 40);
    assert!(w
        .agents
        .iter()
        .all(|a| (a.rod.unwrap().length - 3.0).abs() < 1e-9));
}

/// A spec rod keeps the length its `ends` give, stays intact under Brownian
/// motion, and a rod too short for its spine spring is refused at load.
#[test]
fn spec_rods_keep_their_length_and_short_rods_are_refused() {
    let spec = |morph: &str| {
        format!(
            r#"{{"domain": {{"size": 40}}, "seed": 2, "constants": {{"TIME_STEP": 0.1}},
                "forces": [{{"type": "collisions_complete"}}, {{"type": "interactions"}},
                           {{"type": "brownian", "constant": 2.4}}, {{"type": "friction", "constant": 2.0}}],
                "species": [{{"name": "r", "morphology": {morph}}}, {{"name": "s", "diameter": 1.0}}],
                "populations": [{{"species": "r", "count": 50}}, {{"species": "s", "count": 50}}]}}"#
        )
    };
    let mut w = simbiotics_core::spec::world_from_json_unchecked(&spec(
        r#"{"type": "bacillus", "radius": 0.5, "ends": [[0,0,0],[3,0,0]]}"#,
    ))
    .unwrap();
    w.run_until(30.0);
    assert_eq!(w.agents.len(), 100);
    for a in w.agents.iter().filter(|a| a.rod.is_some()) {
        let d = w.nodes[a.nodes[0] as usize].body.position;
        let e = w.nodes[a.nodes[1] as usize].body.position;
        let len = simbiotics_core::vec3::norm(simbiotics_core::vec3::sub(e, d));
        assert!((len - 3.0).abs() < 0.5, "rod length {len}");
    }
    let err = simbiotics_core::spec::world_from_json_unchecked(&spec(
        r#"{"type": "bacillus", "radius": 0.5, "length": 1.0}"#,
    ))
    .err()
    .unwrap();
    assert!(err.contains("numerically unstable"), "{err}");
}

fn two_cell_world(extra_force: &str, cells: &str) -> World {
    simbiotics_core::spec::world_from_json_unchecked(&format!(
        r#"{{"domain": {{"size": 20}}, "seed": 1, "constants": {{"TIME_STEP": 0.01}},
            "forces": [{{"type": "collisions"}}, {{"type": "friction", "constant": 2.0}}, {extra_force}],
            "species": [{{"name": "a", "diameter": 1.0}}, {{"name": "b", "diameter": 1.0}}],
            "cells": {cells}}}"#
    ))
    .unwrap()
}

fn gap(w: &World) -> f64 {
    let p = w.nodes[0].body.position;
    let q = w.nodes[1].body.position;
    simbiotics_core::vec3::norm(simbiotics_core::vec3::sub(p, q)) - 1.0
}

/// Port extension: `species_pairs` pulls like cells together and pushes
/// unlike cells apart; beyond `range` nothing happens.
#[test]
fn species_pairs_attract_like_and_repel_unlike() {
    let force = r#"{"type": "species_pairs", "range": 2.0,
                    "pairs": [{"a": "a", "b": "a", "strength": 1.0},
                              {"a": "a", "b": "b", "strength": -1.0}]}"#;
    let mut like = two_cell_world(force, r#"[{"species": "a", "position": [-1, 0, 0]}, {"species": "a", "position": [0.5, 0, 0]}]"#);
    let g0 = gap(&like);
    like.run_until(2.0);
    assert!(gap(&like) < 0.1, "like cells should close a {g0} um gap, now {}", gap(&like));
    let mut unlike = two_cell_world(force, r#"[{"species": "a", "position": [-1, 0, 0]}, {"species": "b", "position": [0.5, 0, 0]}]"#);
    unlike.run_until(5.0);
    assert!(gap(&unlike) > 1.8, "unlike cells should be pushed out towards the range, gap {}", gap(&unlike));
    let mut far = two_cell_world(force, r#"[{"species": "a", "position": [-3, 0, 0]}, {"species": "a", "position": [3, 0, 0]}]"#);
    far.run_until(2.0);
    assert!((gap(&far) - 5.0).abs() < 1e-9);
    assert!(simbiotics_core::spec::world_from_json_unchecked(
        r#"{"domain": {"size": 20}, "forces": [{"type": "species_pairs", "pairs": [{"a": "a", "b": "zz", "strength": 1}]}],
            "species": [{"name": "a"}]}"#
    )
    .is_err());
}

/// Port extension: `wall_repulsion` keeps cells `range` um off solid walls
/// and ignores periodic faces.
#[test]
fn wall_repulsion_pushes_off_solid_walls_only() {
    let mut w = two_cell_world(
        r#"{"type": "wall_repulsion", "strength": 1.0, "range": 2.0}"#,
        r#"[{"species": "a", "position": [9.2, 0, 0]}, {"species": "a", "position": [0, 0, 0]}]"#,
    );
    w.run_until(10.0);
    let x = w.nodes[0].body.position[0];
    assert!(10.0 - (x + 0.5) > 1.8, "cell should sit ~2 um off the wall, x = {x}");
    let mut p = simbiotics_core::spec::world_from_json_unchecked(
        r#"{"domain": {"size": 20}, "constants": {"TIME_STEP": 0.01}, "boundaries": {"x": "cyclical"},
            "forces": [{"type": "friction", "constant": 2.0}, {"type": "wall_repulsion", "strength": 1.0, "range": 2.0}],
            "species": [{"name": "a"}], "cells": [{"species": "a", "position": [9.2, 0, 0]}]}"#,
    )
    .unwrap();
    p.run_until(5.0);
    assert!((p.nodes[0].body.position[0] - 9.2).abs() < 1e-9, "periodic face must not push");
}
