//! `eps_adhesion` with a bond cap (`max_bonds`): the "mutual nearest" rule.
//! A pair pulls only when each node is among the other's `max_bonds`
//! nearest partners, so it acts on both nodes or on neither and momentum is
//! conserved (the old per-node rule let a far partner pull a hub that did
//! not pull back). Ties in distance break by node index, so no node is
//! pulled by more than `max_bonds` partners.

use simbiotics_core::spec::world_from_json_unchecked;
use simbiotics_core::World;

const DT: f64 = 0.01;
const STRENGTH: f64 = 1.5;

/// Spheres r = 0.5, only eps_adhesion: strength 1.5, lambda 2 (K = 1),
/// hill 1, range 3, default eps 1 (every cell level 1 -> amplitude 2).
fn world(max_bonds: usize) -> World {
    let text = format!(
        r#"{{
        "domain": {{"size": [40, 40, 40]}},
        "seed": 1, "threads": 1,
        "constants": {{"TIME_STEP": {DT}}},
        "boundaries": {{"x": "periodic", "y": "periodic", "z": "periodic"}},
        "forces": [{{"type": "eps_adhesion", "strength": {STRENGTH}, "lambda": 2.0,
                     "hill": 1.0, "range": 3.0, "eps": 1.0, "max_bonds": {max_bonds}}}],
        "species": [{{"name": "ball", "diameter": 1.0}}],
        "populations": []
    }}"#
    );
    world_from_json_unchecked(&text).expect("model loads")
}

/// |F| of one pair at centre distance r (amplitude 1 + 1).
fn pull(r: f64) -> f64 {
    STRENGTH * 2.0 / (1.0 + r)
}

/// Spawn spheres at `ps`, take one step from rest; return the force on
/// every node (m dv / dt) and the total momentum.
fn one_step(max_bonds: usize, ps: &[[f64; 3]]) -> (Vec<[f64; 3]>, [f64; 3]) {
    let mut w = world(max_bonds);
    let ids: Vec<u64> = ps
        .iter()
        .map(|&p| {
            let a = w.spawn_agent_public(0, p, None);
            w.agents[a].id
        })
        .collect();
    w.step();
    let mut forces = Vec::new();
    let mut mom = [0.0; 3];
    // nodes may be reordered for locality: look each cell up by its id
    for id in ids {
        let a = w.agent_by_id(id).expect("cell alive");
        let node = &w.nodes[w.agents[a].nodes[0] as usize];
        let (m, v) = (node.body.mass, node.body.velocity);
        let f = [m * v[0] / DT, m * v[1] / DT, m * v[2] / DT];
        for k in 0..3 {
            mom[k] += m * v[k];
        }
        forces.push(f);
    }
    (forces, mom)
}

/// The F11 hub: partners at 1.0 (+x), 1.4 (+y), 1.8 (-x), 2.2 (-y).
fn hub() -> Vec<[f64; 3]> {
    vec![
        [0.0, 0.0, 0.0],
        [1.0, 0.0, 0.0],
        [0.0, 1.4, 0.0],
        [-1.8, 0.0, 0.0],
        [0.0, -2.2, 0.0],
    ]
}

#[test]
fn momentum_is_conserved_for_every_cap() {
    for n in [0, 1, 2, 3, 4] {
        let (_f, mom) = one_step(n, &hub());
        let worst = mom.iter().fold(0.0f64, |a, &x| a.max(x.abs()));
        assert!(worst < 1e-12, "max_bonds {n}: net momentum {mom:?}");
    }
}

#[test]
fn hub_is_pulled_by_its_mutual_nearest_partners() {
    // max_bonds 1: the hub's nearest is +x (1.0), whose nearest is the hub
    let (f, _) = one_step(1, &hub());
    assert!((f[0][0] - pull(1.0)).abs() < 1e-9 && f[0][1].abs() < 1e-9, "{:?}", f[0]);
    // max_bonds 2: +x and +y; each has the hub among its own 2 nearest
    let (f, _) = one_step(2, &hub());
    assert!((f[0][0] - pull(1.0)).abs() < 1e-9, "{:?}", f[0]);
    assert!((f[0][1] - pull(1.4)).abs() < 1e-9, "{:?}", f[0]);
    // the far partners, not chosen by the hub, are not pulled by it either
    // (each still pulls on its other mutual neighbours, so check the hub's
    // share: with no cap the hub pulls -x with pull(1.8))
    let (f0, _) = one_step(0, &hub());
    assert!((f[3][0] - f0[3][0]).abs() > 0.5 * pull(1.8), "-x partner still pulled by the hub");
}

#[test]
fn ties_break_by_index_so_the_cap_holds() {
    // three partners at exactly the same distance from the hub, cap 2: the
    // hub must be pulled by exactly two of them, not three
    let ps = vec![[0.0, 0.0, 0.0], [1.0, 0.0, 0.0], [-1.0, 0.0, 0.0], [0.0, 1.0, 0.0]];
    let (f, mom) = one_step(2, &ps);
    let hub = f[0];
    let mag = (hub[0] * hub[0] + hub[1] * hub[1] + hub[2] * hub[2]).sqrt();
    // two pulls of pull(1.0): opposite (+x, -x) -> 0, or at right angles -> sqrt(2)
    let two_opposite = mag < 1e-9;
    let two_square = (mag - pull(1.0) * 2f64.sqrt()).abs() < 1e-9;
    assert!(two_opposite || two_square, "hub |F| {mag}: not exactly two partners");
    // with all three it would be pull(1.0) along +y
    assert!((mag - pull(1.0)).abs() > 1e-6);
    let worst = mom.iter().fold(0.0f64, |a, &x| a.max(x.abs()));
    assert!(worst < 1e-12, "net momentum {mom:?}");
}
