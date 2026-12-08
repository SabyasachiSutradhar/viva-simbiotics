//! `rod_harmonic_adhesion` (the harmonic rod-rod attraction field) and the
//! per-cap substrate-bond limit (`max_surface_bonds_per_cap`), checked at
//! the world level: pull into contact, range and EPS gating, turning
//! towards parallel, and contact left to the collision force.

use simbiotics_core::rodfield::closest_fractions;
use simbiotics_core::spec::world_from_json_unchecked;
use simbiotics_core::{BondKind, World};

const R: f64 = 0.4;
/// Rest length, axis to axis: the rods just touching.
const L0: f64 = 2.0 * R;

/// A box with the field (range 1 um), collisions, drag and the spine springs
/// (`interactions`); EPS is a per-cell level (`eps_level`).
fn world() -> World {
    let text = format!(
        r#"{{
        "domain": {{"size": [16, 16, 16]}},
        "seed": 3, "threads": 2,
        "constants": {{"TIME_STEP": 0.01}},
        "boundaries": {{"x": "solid", "y": "solid", "z": "solid"}},
        "forces": [
            {{"type": "collisions_complete", "k": 100.0}},
            {{"type": "friction", "constant": 10.0}},
            {{"type": "rod_harmonic_adhesion", "strength": 50.0, "range": 1.0,
              "rest_length": {L0}}},
            {{"type": "interactions"}}
        ],
        "species": [{{
            "name": "cell",
            "morphology": {{"type": "bacillus", "length": 2.0, "radius": {R}}}
        }}],
        "populations": []
    }}"#
    );
    world_from_json_unchecked(&text).expect("model loads")
}

/// A rod with axis `dir` at `p` and EPS level `eps`; returns its agent index.
fn rod(w: &mut World, p: [f64; 3], dir: [f64; 3], eps: f64) -> usize {
    let a = w.spawn_agent_public(0, p, Some(dir));
    let id = w.agents[a].id;
    w.set_cell_eps_levels(&[id], &[eps]);
    a
}

fn caps(w: &World, a: usize) -> ([f64; 3], [f64; 3]) {
    let ns = &w.agents[a].nodes;
    (
        w.nodes[ns[0] as usize].body.position,
        w.nodes[ns[1] as usize].body.position,
    )
}

fn sub(a: [f64; 3], b: [f64; 3]) -> [f64; 3] {
    [a[0] - b[0], a[1] - b[1], a[2] - b[2]]
}
fn norm(a: [f64; 3]) -> f64 {
    (a[0] * a[0] + a[1] * a[1] + a[2] * a[2]).sqrt()
}
fn at(a: ([f64; 3], [f64; 3]), s: f64) -> [f64; 3] {
    let d = sub(a.1, a.0);
    [a.0[0] + s * d[0], a.0[1] + s * d[1], a.0[2] + s * d[2]]
}

/// Surface gap between rods `a` and `b` (closest points of the axes).
fn gap(w: &World, a: usize, b: usize) -> f64 {
    let (ca, cb) = (caps(w, a), caps(w, b));
    let (s, t) = closest_fractions(ca.0, ca.1, cb.0, cb.1);
    norm(sub(at(cb, t), at(ca, s))) - 2.0 * R
}

/// Angle between the two rods' axes, 0..90 deg.
fn angle(w: &World, a: usize, b: usize) -> f64 {
    let (ca, cb) = (caps(w, a), caps(w, b));
    let (u, v) = (sub(ca.1, ca.0), sub(cb.1, cb.0));
    let c = (u[0] * v[0] + u[1] * v[1] + u[2] * v[2]).abs() / (norm(u) * norm(v));
    c.clamp(0.0, 1.0).acos().to_degrees()
}

fn spine(w: &World, a: usize) -> f64 {
    let c = caps(w, a);
    norm(sub(c.1, c.0))
}

const X: [f64; 3] = [1.0, 0.0, 0.0];

/// Parallel rods 0.6 um apart (inside the 1 um range) are pulled side by
/// side into contact, stay parallel, and stay rigid.
#[test]
fn parallel_rods_in_range_are_pulled_into_contact() {
    let mut w = world();
    let a = rod(&mut w, [0.0, 0.0, 0.0], X, 1.0);
    let b = rod(&mut w, [0.0, 0.0, 2.0 * R + 0.6], X, 1.0);
    w.run_until(20.0);
    let g = gap(&w, a, b);
    assert!(g.abs() < 0.02, "gap {g} should close to contact");
    assert!(angle(&w, a, b) < 0.5, "still parallel");
    for r in [a, b] {
        assert!((spine(&w, r) - 2.0).abs() < 0.01, "rod {r} stays rigid");
    }
}

/// Rods further apart than the range feel nothing.
#[test]
fn rods_out_of_range_do_not_attract() {
    let mut w = world();
    let a = rod(&mut w, [0.0, 0.0, 0.0], X, 1.0);
    let b = rod(&mut w, [0.0, 0.0, 2.0 * R + 1.5], X, 1.0);
    w.run_until(5.0);
    assert!((gap(&w, a, b) - 1.5).abs() < 1e-9);
}

/// With no EPS on either cell (or no `eps_level` at all) nothing attracts;
/// one cell with EPS is enough (the pair uses the mean).
#[test]
fn attraction_needs_eps_on_at_least_one_cell() {
    let mut w = world();
    let a = rod(&mut w, [0.0, 0.0, 0.0], X, 0.0);
    let b = rod(&mut w, [0.0, 0.0, 2.0 * R + 0.6], X, 0.0);
    let c = w.spawn_agent_public(0, [0.0, 3.0, 0.0], Some(X)); // no level
    let d = w.spawn_agent_public(0, [0.0, 3.0, 2.0 * R + 0.6], Some(X));
    w.run_until(5.0);
    assert!((gap(&w, a, b) - 0.6).abs() < 1e-9);
    assert!((gap(&w, c, d) - 0.6).abs() < 1e-9);

    let mut w = world();
    let a = rod(&mut w, [0.0, 0.0, 0.0], X, 0.0);
    let b = rod(&mut w, [0.0, 0.0, 2.0 * R + 0.6], X, 1.0);
    w.run_until(5.0);
    assert!(gap(&w, a, b) < 0.5, "mean level 0.5 attracts");
}

/// Rods at 45 deg turn towards parallel as they are pulled together.
#[test]
fn angled_rods_turn_towards_parallel() {
    let mut w = world();
    let h = std::f64::consts::FRAC_1_SQRT_2;
    let a = rod(&mut w, [0.0, 0.0, 0.0], X, 1.0);
    let b = rod(&mut w, [0.0, 0.0, 2.0 * R + 0.3 + h], [h, 0.0, h], 1.0);
    let before = angle(&w, a, b);
    w.run_until(20.0);
    let after = angle(&w, a, b);
    assert!(after < before - 5.0, "angle {before:.1} -> {after:.1} should fall");
}

/// Rods pushed into overlap: the field is slack there, and the collision
/// force alone separates them back to contact.
#[test]
fn overlapping_rods_are_separated_by_collisions_only() {
    let mut w = world();
    let a = rod(&mut w, [0.0, 0.0, 0.0], X, 1.0);
    let b = rod(&mut w, [0.0, 0.0, 2.0 * R - 0.2], X, 1.0);
    w.run_until(20.0);
    let g = gap(&w, a, b);
    assert!(g.abs() < 0.02, "gap {g} should settle at contact");
}

/// `rest_length` is required (no silent default).
#[test]
fn rest_length_is_required() {
    let text = r#"{"domain": {"size": [8, 8, 8]},
        "forces": [{"type": "rod_harmonic_adhesion", "range": 1.0}],
        "species": [], "populations": []}"#;
    let err = world_from_json_unchecked(text).err().expect("must be refused");
    assert!(err.contains("rest_length"), "{err}");
}

/// A packed monolayer of `n` rods with Brownian motion and gravity, the
/// field with the given `skin`, run for `steps` steps; returns the world.
fn colony(n: usize, skin: f64, threads: usize, steps: u64) -> World {
    let side = (5.0 * n as f64).sqrt();
    let text = format!(
        r#"{{
        "domain": {{"size": [{b}, 10, {b}]}},
        "seed": 7, "threads": {threads},
        "constants": {{"TIME_STEP": 0.05}},
        "boundaries": {{"x": "solid", "y": "solid", "z": "solid"}},
        "forces": [
            {{"type": "collisions_complete", "k": 100.0}},
            {{"type": "rod_harmonic_adhesion", "strength": 0.5, "range": 3.0,
              "rest_length": {L0}, "skin": {skin}}},
            {{"type": "friction", "constant": 10.0}},
            {{"type": "brownian", "constant": 0.15}},
            {{"type": "gravity", "constant": 0.45}},
            {{"type": "interactions"}}
        ],
        "species": [{{
            "name": "cell",
            "morphology": {{"type": "bacillus", "length": 2.0, "radius": {R}}}
        }}],
        "populations": []
    }}"#,
        b = side + 10.0
    );
    let mut w = world_from_json_unchecked(&text).expect("model loads");
    // deterministic scatter (no RNG crate in the tests)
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
    let levels: Vec<f64> = (0..n).map(|i| 0.2 + 0.6 * ((i % 5) as f64) / 4.0).collect();
    w.set_cell_eps_levels(&ids, &levels);
    w.run_steps(steps);
    w
}

fn positions(w: &World) -> Vec<[f64; 3]> {
    w.nodes.iter().map(|n| n.body.position).collect()
}

/// The cached pair list gives exactly the same trajectory as finding the
/// pairs afresh every step (skin 0), while rebuilding far less often.
#[test]
fn cached_pair_list_matches_rebuilding_every_step() {
    let cached = colony(300, 1.0, 2, 400);
    let fresh = colony(300, 0.0, 2, 400);
    assert_eq!(positions(&cached), positions(&fresh), "bit-for-bit identical");
    assert_eq!(fresh.rod_field_builds, 400, "skin 0 rebuilds every step");
    assert!(
        cached.rod_field_builds < 100,
        "skin 1 rebuilt {} times in 400 steps",
        cached.rod_field_builds
    );
}

/// Large enough to build and evaluate the list on several threads: the
/// result does not depend on the thread count.
#[test]
fn cached_pair_list_is_independent_of_thread_count() {
    let one = colony(1500, 1.0, 1, 30);
    let four = colony(1500, 1.0, 4, 30);
    assert_eq!(positions(&one), positions(&four));
}

/// Substrate bonds: at most `max_surface_bonds_per_cap` per end cap.
#[test]
fn substrate_bonds_are_limited_per_cap() {
    let text = format!(
        r#"{{
        "domain": {{"size": [16, 16, 16]}},
        "seed": 3, "threads": 2,
        "constants": {{"TIME_STEP": 0.01}},
        "boundaries": {{"x": "solid", "y": "solid", "z": "solid"}},
        "interaction_mechanisms": [{{"id": "sub", "spring_constant": 5.0,
            "extension_percentage": 50.0, "spring_offset": 0.0, "rate": 1000.0}}],
        "interactions": [{{"id": "i_sub", "partner_a": "adhesin",
            "partner_b": "agar", "mechanism": "sub"}}],
        "surfaces": {{"y": {{"min": "agar"}}}},
        "forces": [{{"type": "friction", "constant": 10.0}},
                   {{"type": "gravity", "constant": 1.0}},
                   {{"type": "interactions"}}],
        "species": [{{
            "name": "cell",
            "morphology": {{"type": "bacillus", "length": 2.0, "radius": {R}}},
            "behaviours": [{{"type": "cell_adhesion", "sites": [{{"site_id": "adhesin"}}],
                "max_surface_bonds": 1, "max_surface_bonds_per_cap": 2,
                "max_cell_bonds": 0}}]
        }}],
        "populations": []
    }}"#
    );
    let mut w = world_from_json_unchecked(&text).unwrap();
    w.spawn_agent_public(0, [0.0, -8.0 + R, 0.0], Some([1.0, 0.0, 0.0]));
    w.run_steps(200);
    let per_node = |n: u32| {
        w.bonds
            .iter()
            .filter(|b| b.kind == BondKind::CellSurface && b.a == n)
            .count()
    };
    let ns = w.agents[0].nodes.clone();
    assert_eq!(per_node(ns[0]), 2, "cap 0");
    assert_eq!(per_node(ns[1]), 2, "cap 1");
}
