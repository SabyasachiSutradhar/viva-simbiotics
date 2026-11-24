//! `site_adhesion` (site-to-site spring bonds) and `rod_drag_anisotropy`,
//! checked at the world level: which sites bond, slot limits, pull into
//! contact, breaking, rod-sphere bonds, hand-over at division, compaction,
//! determinism, and the direction-dependent drag.

use simbiotics_core::sitebonds::{site_key, SiteBond};
use simbiotics_core::spec::world_from_json;
use simbiotics_core::World;

const R: f64 = 0.4;
const X: [f64; 3] = [1.0, 0.0, 0.0];

/// Rods (species 0, spine 2 um) and spheres (species 1, radius R), no
/// gravity or noise; `extra` adds keys to the `site_adhesion` force.
fn world(range: f64, rate: f64, extra: &str) -> World {
    let text = format!(
        r#"{{
        "domain": {{"size": [20, 20, 20]}},
        "seed": 3, "threads": 2,
        "constants": {{"TIME_STEP": 0.01}},
        "boundaries": {{"x": "solid", "y": "solid", "z": "solid"}},
        "forces": [
            {{"type": "collisions_complete", "k": 100.0}},
            {{"type": "friction", "constant": 10.0}},
            {{"type": "site_adhesion", "strength": 20.0, "range": {range},
              "rate": {rate} {extra}}},
            {{"type": "interactions"}}
        ],
        "species": [
            {{"name": "rod", "morphology": {{"type": "bacillus", "length": 2.0, "radius": {R}}}}},
            {{"name": "ball", "morphology": {{"type": "coccus", "radius": {R}}}}}
        ],
        "populations": []
    }}"#
    );
    world_from_json(&text).expect("model loads")
}

fn rod(w: &mut World, p: [f64; 3], dir: [f64; 3], eps: f64) -> usize {
    let a = w.spawn_agent_public(0, p, Some(dir));
    let id = w.agents[a].id;
    w.set_cell_eps_levels(&[id], &[eps]);
    a
}

fn ball(w: &mut World, p: [f64; 3], eps: f64) -> usize {
    let a = w.spawn_agent_public(1, p, None);
    let id = w.agents[a].id;
    w.set_cell_eps_levels(&[id], &[eps]);
    a
}

fn caps(w: &World, a: usize) -> ([f64; 3], [f64; 3]) {
    let ns = &w.agents[a].nodes;
    (
        w.nodes[ns[0] as usize].body.position,
        w.nodes[ns[ns.len() - 1] as usize].body.position,
    )
}

fn sub(a: [f64; 3], b: [f64; 3]) -> [f64; 3] {
    [a[0] - b[0], a[1] - b[1], a[2] - b[2]]
}
fn norm(a: [f64; 3]) -> f64 {
    (a[0] * a[0] + a[1] * a[1] + a[2] * a[2]).sqrt()
}

/// Sites of the bonds touching agent `a`, as (own site, partner, partner site).
fn bonds_of(w: &World, a: usize) -> Vec<(u16, usize, u16)> {
    let mut v: Vec<_> = w
        .site_bonds
        .iter()
        .filter_map(|b| {
            if b.a as usize == a {
                Some((b.sa, b.b as usize, b.sb))
            } else if b.b as usize == a {
                Some((b.sb, b.a as usize, b.sa))
            } else {
                None
            }
        })
        .collect();
    v.sort();
    v
}

fn keys_consistent(w: &World) -> bool {
    let keys: std::collections::HashSet<_> = w.site_bonds.iter().map(|b| b.key()).collect();
    keys == w.site_bond_keys && keys.len() == w.site_bonds.len()
}

/// Two parallel rods 0.3 um apart: the three facing site pairs (end-end,
/// middle-middle, end-end) bond, the diagonal pairs (gap 0.69) do not, and
/// the springs pull the rods into contact, still parallel. The range (0.4)
/// is below the diagonal pairs' gap at contact (sqrt(1 + 0.8^2) - 0.8 =
/// 0.48), so no diagonal bond forms on the way in; one would stay stretched
/// and squeeze the rods together.
#[test]
fn parallel_rods_bond_site_to_site_and_are_pulled_together() {
    let mut w = world(0.4, 1e6, "");
    let a = rod(&mut w, [0.0, 0.0, 0.0], X, 1.0);
    let b = rod(&mut w, [0.0, 0.0, 2.0 * R + 0.3], X, 1.0);
    w.run_steps(2);
    assert_eq!(bonds_of(&w, a), vec![(0, b, 0), (1, b, 1), (2, b, 2)]);
    assert!(keys_consistent(&w));
    w.run_until(10.0);
    let (ca, cb) = (caps(&w, a), caps(&w, b));
    let gap0 = norm(sub(cb.0, ca.0)) - 2.0 * R;
    let gap1 = norm(sub(cb.1, ca.1)) - 2.0 * R;
    assert!(gap0.abs() < 0.02 && gap1.abs() < 0.02, "gaps {gap0} {gap1}");
    assert_eq!(w.site_bonds.len(), 3, "bonds at contact do not break");
}

/// Sites beyond the range never bond; a bond stretched beyond the range
/// breaks.
#[test]
fn bonds_form_only_in_range_and_break_beyond_it() {
    let mut w = world(0.5, 1e6, "");
    rod(&mut w, [0.0, 0.0, 0.0], X, 1.0);
    let b = rod(&mut w, [0.0, 0.0, 2.0 * R + 0.6], X, 1.0);
    w.run_steps(5);
    assert!(w.site_bonds.is_empty());

    let mut w = world(0.5, 1e6, "");
    rod(&mut w, [0.0, 0.0, 0.0], X, 1.0);
    let _ = b;
    let b = rod(&mut w, [0.0, 0.0, 2.0 * R + 0.3], X, 1.0);
    w.run_steps(2);
    assert_eq!(w.site_bonds.len(), 3);
    // pull rod b 2 um away: every bond is stretched beyond the range
    for &n in &w.agents[b].nodes.clone() {
        w.nodes[n as usize].body.position[2] += 2.0;
        w.nodes[n as usize].body.previous_position[2] += 2.0;
    }
    w.run_steps(1);
    assert!(w.site_bonds.is_empty());
    assert_eq!(w.site_bonds_broken, 3);
}

/// With one slot per site, a rod between two neighbours bonds each of its
/// sites to only one of them.
#[test]
fn slots_limit_bonds_per_site() {
    let mut w = world(0.5, 1e6, r#", "slots": 1"#);
    let m = rod(&mut w, [0.0, 0.0, 0.0], X, 1.0);
    rod(&mut w, [0.0, 0.0, 2.0 * R + 0.3], X, 1.0);
    rod(&mut w, [0.0, 0.0, -(2.0 * R + 0.3)], X, 1.0);
    w.run_steps(2);
    let mine = bonds_of(&w, m);
    assert_eq!(mine.len(), 3, "one bond per site of the middle rod");
    let mut sites: Vec<u16> = mine.iter().map(|x| x.0).collect();
    sites.dedup();
    assert_eq!(sites, vec![0, 1, 2]);
    assert_eq!(w.site_bonds.len(), 3, "the other rod's sites stay free");
}

/// No EPS on either cell: no bonds. One cell with EPS is enough (mean).
#[test]
fn bonding_needs_eps() {
    let mut w = world(0.5, 1e6, "");
    rod(&mut w, [0.0, 0.0, 0.0], X, 0.0);
    rod(&mut w, [0.0, 0.0, 2.0 * R + 0.3], X, 0.0);
    w.run_steps(5);
    assert!(w.site_bonds.is_empty());
    let mut w = world(0.5, 1e6, "");
    rod(&mut w, [0.0, 0.0, 0.0], X, 0.0);
    rod(&mut w, [0.0, 0.0, 2.0 * R + 0.3], X, 1.0);
    w.run_steps(2);
    assert_eq!(w.site_bonds.len(), 3);
}

/// A sphere bonds once, to the rod site closest to its centre, and is
/// pulled to touch it.
#[test]
fn sphere_bonds_to_the_closest_rod_site() {
    let mut w = world(0.6, 1e6, "");
    let r = rod(&mut w, [0.0, 0.0, 0.0], X, 1.0); // sites at x = -1, 0, 1
    let s = ball(&mut w, [0.9, 0.0, 2.0 * R + 0.3], 1.0); // nearest: site 2
    w.run_steps(2);
    assert_eq!(bonds_of(&w, s), vec![(0, r, 2)]);
    w.run_until(10.0);
    let site2 = caps(&w, r).1;
    let c = w.nodes[w.agents[s].nodes[0] as usize].body.position;
    assert!((norm(sub(c, site2)) - 2.0 * R).abs() < 0.03);
}

/// Division of a 3-site rod: the end-site bonds stay on their side (old
/// site 2 -> parent site 2, old site 0 -> daughter site 2), a middle-site
/// bond goes to the inner end nearer its partner, and the new middles start
/// empty. The daughter of a sphere starts with no bonds.
#[test]
fn division_hands_bonds_to_the_matching_sites() {
    let mut w = world(0.5, 0.0, ""); // rate 0: only the bonds placed here
    let m = rod(&mut w, [0.0, 0.0, 0.0], X, 0.7);
    // partners: near m's node-1 end, near its node-0 end, and one beside
    // its middle but on the node-1 side of it
    let p1 = rod(&mut w, [1.0, 0.0, 1.5], X, 0.7);
    let p0 = rod(&mut w, [-1.0, 0.0, -1.5], X, 0.7);
    let pm = rod(&mut w, [0.6, 0.0, -1.5], [0.0, 0.0, 1.0], 0.7);
    let id = |w: &World, a: usize| w.agents[a].id;
    for (partner, site_m, site_p) in [(p1, 2u16, 0u16), (p0, 0, 2), (pm, 1, 2)] {
        let bd = SiteBond {
            a: m as u32,
            b: partner as u32,
            id_a: id(&w, m),
            id_b: id(&w, partner),
            sa: site_m,
            sb: site_p,
        };
        w.site_bond_keys.insert(bd.key());
        w.site_bonds.push(bd);
    }
    let d = w.divide(m).expect("rod divides");
    assert!(keys_consistent(&w));
    assert_eq!(w.site_bonds.len(), 3);
    assert_eq!(bonds_of(&w, m), vec![(0, pm, 2), (2, p1, 0)], "parent");
    assert_eq!(bonds_of(&w, d), vec![(2, p0, 2)], "daughter");
    assert!(w.site_bond_keys.contains(&site_key((id(&w, d), 2), (id(&w, p0), 2))));

    // spheres: the parent keeps its bond, the daughter starts with none
    let mut w = world(0.5, 0.0, "");
    let s = ball(&mut w, [0.0, 0.0, 0.0], 0.7);
    let q = ball(&mut w, [0.0, 0.0, 1.0], 0.7);
    let bd = SiteBond {
        a: s as u32,
        b: q as u32,
        id_a: id(&w, s),
        id_b: id(&w, q),
        sa: 0,
        sb: 0,
    };
    w.site_bond_keys.insert(bd.key());
    w.site_bonds.push(bd);
    let d = w.divide(s).expect("sphere divides");
    assert_eq!(bonds_of(&w, s), vec![(0, q, 0)]);
    assert!(bonds_of(&w, d).is_empty());
}

/// Killing a rod and compacting drops its bonds and remaps the rest.
#[test]
fn compaction_drops_bonds_of_removed_cells() {
    let mut w = world(0.5, 1e6, "");
    for z in [0.0, 2.0 * R + 0.3, 2.0 * (2.0 * R + 0.3)] {
        rod(&mut w, [0.0, 0.0, z], X, 1.0);
    }
    w.run_steps(2);
    assert_eq!(w.site_bonds.len(), 6, "3 sites x 2 neighbouring pairs");
    w.kill(0);
    w.compact();
    assert_eq!(w.site_bonds.len(), 3);
    assert!(keys_consistent(&w));
    for b in &w.site_bonds {
        assert!(w.agents[b.a as usize].alive && w.agents[b.b as usize].alive);
    }
    w.run_steps(5); // indices still valid
}

/// A packed colony gives the same result on 1 and 4 threads (bonding and
/// forces both run in parallel above their thresholds).
#[test]
fn results_do_not_depend_on_thread_count() {
    let run = |threads: usize| {
        let n = 2000usize;
        let side = (5.0 * n as f64).sqrt();
        let text = format!(
            r#"{{
            "domain": {{"size": [{b}, 10, {b}]}},
            "seed": 7, "threads": {threads},
            "constants": {{"TIME_STEP": 0.04}},
            "boundaries": {{"x": "solid", "y": "solid", "z": "solid"}},
            "forces": [
                {{"type": "collisions_complete", "k": 100.0}},
                {{"type": "site_adhesion", "strength": 0.5, "range": 0.6,
                  "rate": 5.0, "slots": 4, "form_interval": 0.5}},
                {{"type": "friction", "constant": 10.0}},
                {{"type": "rod_drag_anisotropy", "perpendicular_factor": 2.0}},
                {{"type": "brownian", "constant": 0.15}},
                {{"type": "gravity", "constant": 0.45}},
                {{"type": "interactions"}}
            ],
            "species": [{{"name": "rod", "morphology": {{"type": "bacillus", "length": 2.0, "radius": {R}}}}}],
            "populations": []
        }}"#,
            b = side + 10.0
        );
        let mut w = world_from_json(&text).unwrap();
        let mut ids = Vec::new();
        for i in 0..n {
            let u = ((i as f64) * 0.618_033_988_75).fract();
            let v = ((i as f64) * 0.754_877_666_25).fract();
            let th = ((i as f64) * 0.569_840_290_99).fract() * std::f64::consts::PI;
            let a = w.spawn_agent_public(
                0,
                [(u - 0.5) * side, -5.0 + R, (v - 0.5) * side],
                Some([th.cos(), 0.0, th.sin()]),
            );
            ids.push(w.agents[a].id);
        }
        w.set_cell_eps_levels(&ids, &vec![0.6; n]);
        w.run_steps(100);
        assert!(w.site_bonds.len() > 4096, "bonds {} (parallel path)", w.site_bonds.len());
        let pos: Vec<[f64; 3]> = w.nodes.iter().map(|n| n.body.position).collect();
        (pos, w.site_bonds.len())
    };
    assert_eq!(run(1), run(4));
}

/// `rod_drag_anisotropy`: a rod moving across its axis is slowed by
/// `factor * gamma`, along its axis by `gamma`; spheres by `gamma`.
#[test]
fn rod_drag_is_stronger_across_the_axis() {
    let text = format!(
        r#"{{
        "domain": {{"size": [40, 40, 40]}},
        "constants": {{"TIME_STEP": 0.001}},
        "forces": [{{"type": "friction", "constant": 1.0}},
                   {{"type": "rod_drag_anisotropy", "perpendicular_factor": 2.0}},
                   {{"type": "interactions"}}],
        "species": [
            {{"name": "rod", "morphology": {{"type": "bacillus", "length": 2.0, "radius": {R}}}}},
            {{"name": "ball", "morphology": {{"type": "coccus", "radius": {R}}}}}
        ],
        "populations": []
    }}"#
    );
    let speed_after = |vel: [f64; 3], species: usize| {
        let mut w = world_from_json(&text).unwrap();
        let a = w.spawn_agent_public(species, [0.0, 0.0, 0.0], Some(X));
        let ns = w.agents[a].nodes.clone();
        for &n in &ns {
            w.nodes[n as usize].body.velocity = vel;
        }
        let m = w.nodes[ns[0] as usize].body.mass;
        w.run_steps(1);
        (norm(w.nodes[ns[0] as usize].body.velocity), m)
    };
    let dt = 0.001;
    let (along, m) = speed_after([1.0, 0.0, 0.0], 0);
    let (across, _) = speed_after([0.0, 0.0, 1.0], 0);
    assert!((along - (1.0 - dt / m)).abs() < 1e-9, "along: {along}");
    assert!((across - (1.0 - 2.0 * dt / m)).abs() < 1e-9, "across: {across}");
    let (ball_speed, mb) = speed_after([0.0, 0.0, 1.0], 1);
    assert!((ball_speed - (1.0 - dt / mb)).abs() < 1e-9, "sphere unaffected");
}

/// Bad parameters are refused at load; the rod stability check uses the
/// larger, sideways drag.
#[test]
fn bad_parameters_are_refused() {
    let load = |forces: &str| {
        world_from_json(&format!(
            r#"{{"domain": {{"size": [8, 8, 8]}}, "forces": [{forces}],
               "species": [{{"name": "rod", "morphology": {{"type": "bacillus", "length": 2.0, "radius": {R}}}}}],
               "populations": []}}"#
        ))
    };
    assert!(load(r#"{"type": "site_adhesion", "strength": 1}"#).err().unwrap().contains("range"));
    assert!(load(r#"{"type": "site_adhesion", "range": 0.5, "sites": 1}"#).err().unwrap().contains("sites"));
    assert!(load(r#"{"type": "site_adhesion", "range": 0.5, "slots": 0}"#).err().unwrap().contains("slots"));
    assert!(load(r#"{"type": "rod_drag_anisotropy", "perpendicular_factor": 0.5}"#).is_err());
    // friction 60 alone is stable at the default time step (0.01 s); tripled
    // across the axis it is not
    let friction = r#"{"type": "friction", "constant": 60.0}, {"type": "interactions"}"#;
    assert!(load(friction).is_ok());
    let err = load(&format!(
        r#"{friction}, {{"type": "rod_drag_anisotropy", "perpendicular_factor": 3.0}}"#
    ))
    .err()
    .expect("unstable with the sideways drag");
    assert!(err.contains("unstable"), "{err}");
}
