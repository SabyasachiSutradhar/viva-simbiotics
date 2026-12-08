//! `site_adhesion` (site-to-site spring bonds with force-dependent
//! detachment) and `rod_drag_anisotropy`, checked at the world level: which
//! sites attach, slots and one bond per site per partner, pull into contact,
//! Bell detachment (lifetime, relaxing strained bonds), breaking beyond the
//! range, rod-sphere bonds, hand-over at division, compaction, determinism,
//! and the direction-dependent drag.

use simbiotics_core::sitebonds::{site_key, SiteBond};
use simbiotics_core::spec::world_from_json_unchecked;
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
    world_from_json_unchecked(&text).expect("model loads")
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

/// Sites (agent-relative) of every bond, as sorted (site, partner, partner
/// site) per agent; and no site bonded twice to the same partner.
fn one_per_site_per_partner(w: &World) -> bool {
    let mut seen = std::collections::HashSet::new();
    w.site_bonds
        .iter()
        .all(|b| seen.insert((b.id_a, b.sa, b.id_b)) && seen.insert((b.id_b, b.sb, b.id_a)))
}

/// Smallest surface gap between the caps of rods `a` and `b` (end to end
/// pairs only; enough for parallel rods side by side).
fn side_gaps(w: &World, a: usize, b: usize) -> (f64, f64) {
    let (ca, cb) = (caps(w, a), caps(w, b));
    (norm(sub(cb.0, ca.0)) - 2.0 * R, norm(sub(cb.1, ca.1)) - 2.0 * R)
}

/// Two parallel rods 0.3 um apart (range 0.5): the three facing site pairs
/// attach (the diagonal pairs, gap 0.69, are out of range) and pull the rods
/// into contact, still parallel.
#[test]
fn parallel_rods_attach_site_to_site_and_are_pulled_together() {
    let mut w = world(0.5, 1e6, "");
    let a = rod(&mut w, [0.0, 0.0, 0.0], X, 1.0);
    let b = rod(&mut w, [0.0, 0.0, 2.0 * R + 0.3], X, 1.0);
    w.run_steps(2);
    assert_eq!(bonds_of(&w, a), vec![(0, b, 0), (1, b, 1), (2, b, 2)]);
    assert!(keys_consistent(&w) && one_per_site_per_partner(&w));
    w.run_until(10.0);
    let (g0, g1) = side_gaps(&w, a, b);
    assert!(g0.abs() < 0.02 && g1.abs() < 0.02, "gaps {g0} {g1}");
    assert_eq!(w.site_bonds.len(), 3, "k0 = 0: no detachment");
}

/// With a large range every site may attach to any site of the partner, but
/// only once per partner: at most 3 bonds between two 3-site rods, some of
/// them diagonal. Without detachment (k0 = 0) the diagonals can never relax
/// and squeeze the rods into each other; with force-dependent detachment
/// they let go and are replaced, and the rods end touching without overlap.
#[test]
fn bell_detachment_relaxes_strained_bonds() {
    let run = |k0: f64| {
        let extra = format!(r#", "k0": {k0}, "f0": 0.5, "form_interval": 0.5"#);
        let mut w = world(1.5, 2.0, &extra);
        let a = rod(&mut w, [0.0, 0.0, 0.0], X, 1.0);
        let b = rod(&mut w, [0.0, 0.0, 2.0 * R + 1.0], X, 1.0);
        w.run_until(150.0);
        assert!(one_per_site_per_partner(&w));
        assert!(w.site_bonds.len() <= 3);
        let (g0, g1) = side_gaps(&w, a, b);
        (g0.min(g1), w.site_bonds_formed, w.site_bonds_broken)
    };
    let (gap_fixed, _, ended_fixed) = run(0.0);
    let (gap_bell, formed, ended) = run(0.05);
    assert_eq!(ended_fixed, 0, "k0 = 0: bonds never detach");
    assert!(gap_fixed < -0.05, "strained diagonals squeeze the rods: {gap_fixed}");
    assert!(ended > 0 && formed > 3, "bonds turned over ({formed} formed, {ended} ended)");
    assert!(gap_bell > -0.03, "relaxed: touching, not squeezed: {gap_bell}");
}

/// Unloaded bonds detach at rate k0: of 150 touching sphere pairs bonded at
/// t = 0 (no re-attachment), about exp(-k0 t) survive.
#[test]
fn unloaded_bonds_live_one_over_k0() {
    let text = format!(
        r#"{{
        "domain": {{"size": [200, 20, 20]}}, "seed": 5,
        "constants": {{"TIME_STEP": 0.01}},
        "forces": [{{"type": "site_adhesion", "range": 0.2, "rate": 1e6,
                     "k0": 1.0, "f0": 1.0, "form_interval": 1000}}],
        "species": [{{"name": "ball", "morphology": {{"type": "coccus", "radius": {R}}}}}],
        "populations": []
    }}"#
    );
    let mut w = world_from_json_unchecked(&text).unwrap();
    let mut ids = Vec::new();
    for k in 0..150 {
        let x = -95.0 + k as f64 * 1.2; // pairs 0.4 um apart: out of range
        for z in [0.0, 2.0 * R] {
            let a = w.spawn_agent_public(0, [x, 0.0, z], None);
            ids.push(w.agents[a].id);
        }
    }
    w.set_cell_eps_levels(&ids, &vec![1.0; ids.len()]);
    w.run_steps(1);
    assert_eq!(w.site_bonds.len(), 150);
    w.run_until(1.0);
    let n = w.site_bonds.len() as f64;
    let expect = 150.0 * (-1.0f64).exp(); // 55.2, sd ~5.9
    assert!((n - expect).abs() < 4.0 * 5.9, "{n} survived, expected ~{expect:.0}");
}

/// Sites beyond the range never attach; a bond stretched beyond the range
/// breaks at once.
#[test]
fn bonds_form_only_in_range_and_break_beyond_it() {
    let mut w = world(0.5, 1e6, "");
    rod(&mut w, [0.0, 0.0, 0.0], X, 1.0);
    rod(&mut w, [0.0, 0.0, 2.0 * R + 0.6], X, 1.0);
    w.run_steps(5);
    assert!(w.site_bonds.is_empty());

    let mut w = world(0.5, 1e6, "");
    rod(&mut w, [0.0, 0.0, 0.0], X, 1.0);
    let b = rod(&mut w, [0.0, 0.0, 2.0 * R + 0.3], X, 1.0);
    w.run_steps(2);
    assert_eq!(w.site_bonds.len(), 3);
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
    let mut sites: Vec<u16> = mine.iter().map(|x| x.0).collect();
    sites.sort();
    assert_eq!(sites, vec![0, 1, 2], "each site of the middle rod once");
    assert_eq!(w.site_bonds.len(), 3);
}

/// No EPS on either cell: no bonds. One cell with EPS is enough (mean).
#[test]
fn attachment_needs_eps() {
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

/// One site per rod (the middle) and two (the ends) both work.
#[test]
fn one_and_two_sites_per_rod() {
    let mut w = world(0.5, 1e6, r#", "sites": 1"#);
    let a = rod(&mut w, [0.0, 0.0, 0.0], X, 1.0);
    let b = rod(&mut w, [0.0, 0.0, 2.0 * R + 0.3], X, 1.0);
    w.run_steps(2);
    assert_eq!(bonds_of(&w, a), vec![(0, b, 0)], "middle to middle");
    w.run_until(10.0);
    let (g0, g1) = side_gaps(&w, a, b);
    assert!(g0.abs() < 0.02 && g1.abs() < 0.02, "still parallel: {g0} {g1}");
    let mut w = world(0.5, 1e6, r#", "sites": 2"#);
    let a = rod(&mut w, [0.0, 0.0, 0.0], X, 1.0);
    let b = rod(&mut w, [0.0, 0.0, 2.0 * R + 0.3], X, 1.0);
    w.run_steps(2);
    assert_eq!(bonds_of(&w, a), vec![(0, b, 0), (1, b, 1)], "end to end");
}

/// A sphere attaches once to a rod (one site, one bond per partner), to a
/// rod site in range, and is pulled to touch it.
#[test]
fn sphere_bonds_to_a_rod_site_in_range() {
    let mut w = world(0.6, 1e6, "");
    let r = rod(&mut w, [0.0, 0.0, 0.0], X, 1.0); // sites at x = -1, 0, 1
    let s = ball(&mut w, [0.9, 0.0, 2.0 * R + 0.3], 1.0); // only site 2 in range
    w.run_steps(2);
    assert_eq!(bonds_of(&w, s), vec![(0, r, 2)]);
    w.run_until(10.0);
    let site2 = caps(&w, r).1;
    let c = w.nodes[w.agents[s].nodes[0] as usize].body.position;
    assert!((norm(sub(c, site2)) - 2.0 * R).abs() < 0.03);
}

/// Division of a 3-site rod grown to 4.8 um: each bond moves to the nearest
/// site of the two new cells - the old ends' bonds to the new outer ends,
/// the old middle's bond to the new inner end nearer its partner. A
/// sphere's daughter starts with no bonds.
#[test]
fn division_moves_bonds_to_the_nearest_new_site() {
    let mut w = world(0.5, 0.0, ""); // rate 0: only the bonds placed here
    let m = rod(&mut w, [0.0, 0.0, 0.0], X, 0.7);
    // stretch m to a dividing length: spine 4.8 um (= 2 * 2.0 + 2 * 0.4)
    let ns = w.agents[m].nodes.clone();
    w.nodes[ns[0] as usize].body.position = [-2.4, 0.0, 0.0];
    w.nodes[ns[1] as usize].body.position = [2.4, 0.0, 0.0];
    if let Some(rd) = w.agents[m].rod.as_mut() {
        rd.length = 4.8;
    }
    // partners: beyond m's node-1 end, beyond its node-0 end, and beside
    // its middle, slightly on the node-1 side
    let p1 = rod(&mut w, [3.4, 0.0, 1.5], X, 0.7);
    let p0 = rod(&mut w, [-3.4, 0.0, -1.5], X, 0.7);
    let pm = rod(&mut w, [0.6, 0.0, -1.5], [0.0, 0.0, 1.0], 0.7);
    let id = |w: &World, a: usize| w.agents[a].id;
    for (partner, site_m, site_p) in [(p1, 2u16, 0u16), (p0, 0, 2), (pm, 1, 2)] {
        let bd = SiteBond::new(m as u32, partner as u32, id(&w, m), id(&w, partner), site_m, site_p, f64::INFINITY);
        w.site_bond_keys.insert(bd.key());
        w.site_bonds.push(bd);
    }
    let d = w.divide(m).expect("rod divides");
    assert!(keys_consistent(&w) && one_per_site_per_partner(&w));
    assert_eq!(w.site_bonds.len(), 3);
    // the parent keeps the node-1 half: inner end site 0, outer end site 2
    assert_eq!(bonds_of(&w, m), vec![(0, pm, 2), (2, p1, 0)], "parent");
    // the daughter's node 1 is the old node-0 end: site 2
    assert_eq!(bonds_of(&w, d), vec![(2, p0, 2)], "daughter");
    assert!(w.site_bond_keys.contains(&site_key((id(&w, d), 2), (id(&w, p0), 2))));

    // spheres: the parent keeps its bond, the daughter starts with none
    let mut w = world(0.5, 0.0, "");
    let s = ball(&mut w, [0.0, 0.0, 0.0], 0.7);
    let q = ball(&mut w, [0.0, 0.0, 1.0], 0.7);
    let bd = SiteBond::new(s as u32, q as u32, id(&w, s), id(&w, q), 0, 0, f64::INFINITY);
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
    assert_eq!(w.site_bonds.len(), 6, "3 facing pairs x 2 neighbours");
    w.kill(0);
    w.compact();
    assert_eq!(w.site_bonds.len(), 3);
    assert!(keys_consistent(&w));
    for b in &w.site_bonds {
        assert!(w.agents[b.a as usize].alive && w.agents[b.b as usize].alive);
    }
    w.run_steps(5);
}

/// A packed colony with attachment and Bell detachment gives the same result
/// on 1 and 4 threads (bonds, attachment and forces run in parallel above
/// their thresholds).
#[test]
fn results_do_not_depend_on_thread_count() {
    let run = |threads: usize| {
        let n = 2500usize;
        let side = (5.0 * n as f64).sqrt();
        let text = format!(
            r#"{{
            "domain": {{"size": [{b}, 10, {b}]}},
            "seed": 7, "threads": {threads},
            "constants": {{"TIME_STEP": 0.04}},
            "boundaries": {{"x": "solid", "y": "solid", "z": "solid"}},
            "forces": [
                {{"type": "collisions_complete", "k": 100.0}},
                {{"type": "site_adhesion", "strength": 0.5, "range": 1.0,
                  "rate": 5.0, "slots": 4, "k0": 0.05, "f0": 0.1, "form_interval": 0.5}},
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
        let mut w = world_from_json_unchecked(&text).unwrap();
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
        assert!(w.site_bonds_broken > 0, "detachment active");
        let pos: Vec<[f64; 3]> = w.nodes.iter().map(|n| n.body.position).collect();
        (pos, w.site_bonds.len(), w.site_bonds_broken)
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
        let mut w = world_from_json_unchecked(&text).unwrap();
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
        world_from_json_unchecked(&format!(
            r#"{{"domain": {{"size": [8, 8, 8]}}, "forces": [{forces}],
               "species": [{{"name": "rod", "morphology": {{"type": "bacillus", "length": 2.0, "radius": {R}}}}}],
               "populations": []}}"#
        ))
    };
    assert!(load(r#"{"type": "site_adhesion", "strength": 1}"#).err().unwrap().contains("range"));
    assert!(load(r#"{"type": "site_adhesion", "range": 0.5, "sites": 0}"#).err().unwrap().contains("sites"));
    assert!(load(r#"{"type": "site_adhesion", "range": 0.5, "sites": 1}"#).is_ok(), "one site (middle) is allowed");
    assert!(load(r#"{"type": "site_adhesion", "range": 0.5, "f0": 0}"#).err().unwrap().contains("f0"));
    assert!(load(r#"{"type": "site_adhesion", "range": 0.5, "k0": -1}"#).err().unwrap().contains("k0"));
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

/// `rod_drag_anisotropy` scales the Brownian force across a rod's axis by
/// sqrt(factor), so noise and drag obey fluctuation-dissipation: a rod's
/// centre-of-mass velocity has the same variance across its axis as along
/// it (equipartition). With `scale_brownian: false` (isotropic noise) the
/// sideways variance is 1/factor of the axial one.
#[test]
fn rod_brownian_noise_is_scaled_across_the_axis() {
    let ratio = |scale: bool| {
        let text = format!(
            r#"{{
            "domain": {{"size": [400, 400, 400]}},
            "boundaries": {{"x": "cyclical", "y": "cyclical", "z": "cyclical"}},
            "seed": 11, "constants": {{"TIME_STEP": 0.01}},
            "forces": [{{"type": "brownian", "constant": 1.0}},
                       {{"type": "friction", "constant": 1.0}},
                       {{"type": "rod_drag_anisotropy", "perpendicular_factor": 4.0,
                         "scale_brownian": {scale}}},
                       {{"type": "interactions"}}],
            "species": [{{"name": "rod", "morphology": {{"type": "bacillus", "length": 2.0, "radius": {R}}}}}],
            "populations": [{{"species": "rod", "count": 400}}]
        }}"#
        );
        let mut w = world_from_json_unchecked(&text).unwrap();
        w.run_steps(500);
        let (mut par, mut perp, mut n) = (0.0, 0.0, 0.0);
        for _ in 0..300 {
            w.run_steps(10);
            for a in &w.agents {
                let (i0, i1) = (a.nodes[0] as usize, a.nodes[1] as usize);
                let (b0, b1) = (&w.nodes[i0].body, &w.nodes[i1].body);
                let d = [b1.position[0] - b0.position[0], b1.position[1] - b0.position[1],
                         b1.position[2] - b0.position[2]];
                let u = { let l = norm(d); [d[0] / l, d[1] / l, d[2] / l] };
                let v = [(b0.velocity[0] + b1.velocity[0]) / 2.0,
                         (b0.velocity[1] + b1.velocity[1]) / 2.0,
                         (b0.velocity[2] + b1.velocity[2]) / 2.0];
                let vp = v[0] * u[0] + v[1] * u[1] + v[2] * u[2];
                par += vp * vp;
                perp += (norm(v).powi(2) - vp * vp) / 2.0; // per component
                n += 1.0;
            }
        }
        (perp / n) / (par / n)
    };
    // discrete-time prediction: (2 - g dt/m) / (2 - f g dt/m) = 1.016 with
    // scaling; 1/f of that, 0.254, without
    let with = ratio(true);
    let without = ratio(false);
    eprintln!("perp/par velocity variance: scaled {with:.4}, isotropic {without:.4}");
    assert!((with - 1.016).abs() < 0.06, "scaled: perp/par variance {with}");
    assert!((without - 0.254).abs() < 0.03, "isotropic: perp/par variance {without}");
}
