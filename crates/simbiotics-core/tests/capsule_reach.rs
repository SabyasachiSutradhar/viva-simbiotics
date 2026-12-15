//! Candidate search of the rod contact pass (`collisions_extended` /
//! `collisions_complete`).
//!
//! Two capsules overlap when the closest points of their AXES are within
//! `r_a + r_b`. Those points can lie in the middle of both rods, far from
//! any end cap, so a candidate search that only asks whether two rods have
//! end caps near each other misses contacts as soon as the rods are longer
//! than the search radius. These tests pin the contacts that a cap-to-cap
//! search drops: long staggered-parallel and crossed rods, a sphere at a
//! long rod's midpoint, and pairs that touch across a periodic face. They
//! also pin the invariant that `PORT_NEIGHBOUR_SKIN` is a speed knob and
//! changes no result.

use simbiotics_core::rodfield::closest_fractions;
use simbiotics_core::spec::world_from_json_unchecked;
use simbiotics_core::World;

const R: f64 = 0.4;
/// Spine of a rod about to divide in the biofilm model (birth 2.0).
const LONG: f64 = 4.8;
/// Surface gap of the starting overlap: 0.1 um of overlap.
const TOUCH: f64 = 2.0 * R - 0.1;

/// A box with the biofilm model's contact force and the spine springs.
/// `skin` is `PORT_NEIGHBOUR_SKIN`; `periodic` switches the faces.
fn world(spine: f64, skin: f64, periodic: bool, size: f64) -> World {
    let face = if periodic { "periodic" } else { "solid" };
    let text = format!(
        r#"{{
        "domain": {{"size": [{size}, {size}, {size}]}},
        "seed": 3, "threads": 2,
        "constants": {{"TIME_STEP": 0.01, "INITIAL_VOLUME_VARIATION": 0.0,
                       "PORT_NEIGHBOUR_SKIN": {skin}}},
        "boundaries": {{"x": "{face}", "y": "{face}", "z": "{face}"}},
        "forces": [
            {{"type": "collisions_complete", "k": 100.0}},
            {{"type": "friction", "constant": 10.0}},
            {{"type": "interactions"}}
        ],
        "species": [
            {{"name": "rod",
              "morphology": {{"type": "bacillus", "length": {spine}, "radius": {R}}}}},
            {{"name": "ball", "diameter": 0.8}}
        ],
        "populations": []
    }}"#
    );
    world_from_json_unchecked(&text).expect("model loads")
}

fn rod(w: &mut World, p: [f64; 3], dir: [f64; 3]) -> usize {
    w.spawn_agent_public(0, p, Some(dir))
}

fn ball(w: &mut World, p: [f64; 3]) -> usize {
    w.spawn_agent_public(1, p, None)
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

/// Surface gap between rods `a` and `b`, measured the way the contact law
/// does: closest points of the two axes, minus the two radii.
fn gap(w: &World, a: usize, b: usize) -> f64 {
    let (ca, cb) = (caps(w, a), caps(w, b));
    let (s, t) = closest_fractions(ca.0, ca.1, cb.0, cb.1);
    let line = w.bounds.shortest_vector(at(cb, t), at(ca, s));
    norm(line) - 2.0 * R
}

const X: [f64; 3] = [1.0, 0.0, 0.0];
const Z: [f64; 3] = [0.0, 0.0, 1.0];

fn run(w: &mut World, steps: usize) {
    for _ in 0..steps {
        w.step();
    }
}

/// Two long parallel rods, overlapping, offset by half a length along their
/// axes: the commonest contact in a packed colony. Their nearest end caps
/// are sqrt((L/2)^2 + gap^2) = 2.5 um apart at L = 4.8, so a cap-to-cap
/// search with the default 1.8 um reach never sees the pair.
#[test]
fn long_staggered_parallel_rods_repel() {
    let mut w = world(LONG, 1.0, false, 40.0);
    let a = rod(&mut w, [0.0, 0.0, 0.0], X);
    let b = rod(&mut w, [LONG / 2.0, TOUCH, 0.0], X);
    let before = gap(&w, a, b);
    run(&mut w, 20);
    let after = gap(&w, a, b);
    assert!(before < 0.0, "they should start overlapping: gap {before}");
    assert!(
        after > before + 1e-4,
        "staggered parallel rods must push apart: gap {before} -> {after}"
    );
}

/// Two long rods crossed at their midpoints: every cap-cap distance is
/// sqrt(L^2/2 + gap^2) = 3.47 um at L = 4.8, so the whole pair is invisible
/// to a cap-to-cap search.
#[test]
fn long_crossed_rods_repel() {
    let mut w = world(LONG, 1.0, false, 40.0);
    let a = rod(&mut w, [0.0, 0.0, 0.0], X);
    let b = rod(&mut w, [0.0, TOUCH, 0.0], Z);
    let before = gap(&w, a, b);
    run(&mut w, 20);
    let after = gap(&w, a, b);
    assert!(before < 0.0, "they should start overlapping: gap {before}");
    assert!(
        after > before + 1e-4,
        "crossed rods must push apart: gap {before} -> {after}"
    );
}

/// A sphere resting on the middle of a long rod is 2.4 um from either cap,
/// so a cap-to-cap search drops it too.
#[test]
fn a_sphere_at_a_long_rods_midpoint_is_pushed_off() {
    let mut w = world(LONG, 1.0, false, 40.0);
    let a = rod(&mut w, [0.0, 0.0, 0.0], X);
    let s = ball(&mut w, [0.0, TOUCH, 0.0]);
    let y0 = w.nodes[w.agents[s].nodes[0] as usize].body.position[1];
    run(&mut w, 20);
    let y1 = w.nodes[w.agents[s].nodes[0] as usize].body.position[1];
    assert!(
        y1 > y0 + 1e-4,
        "a sphere overlapping the rod's midpoint must be pushed off: y {y0} -> {y1}"
    );
    let _ = a;
}

/// `PORT_NEIGHBOUR_SKIN` is a speed knob: widening it must not change any
/// force. Before the fix the same pair was missed at skin 1 and found at
/// skin 8, so the two runs diverged.
#[test]
fn contacts_do_not_depend_on_the_neighbour_skin() {
    let mut narrow = world(LONG, 1.0, false, 40.0);
    let mut wide = world(LONG, 8.0, false, 40.0);
    for w in [&mut narrow, &mut wide] {
        rod(w, [0.0, 0.0, 0.0], X);
        rod(w, [LONG / 2.0, TOUCH, 0.0], X);
        rod(w, [0.0, 2.0 * TOUCH, 0.0], Z);
        run(w, 20);
    }
    // compare per AGENT: the grid reorders nodes for locality, and the
    // order depends on the cutoff, so node slots are not comparable.
    assert_eq!(narrow.agents.len(), wide.agents.len());
    for (a, b) in narrow.agents.iter().zip(&wide.agents) {
        assert_eq!(a.id, b.id, "agents must stay in the same order");
        for (&na, &nb) in a.nodes.iter().zip(&b.nodes) {
            let (pa, pb) = (
                narrow.nodes[na as usize].body.position,
                wide.nodes[nb as usize].body.position,
            );
            let d = norm(sub(pa, pb));
            assert!(
                d < 1e-12,
                "the neighbour skin changed cell {} by {d} um: {pa:?} vs {pb:?}",
                a.id
            );
        }
    }
}

/// Rods that overlap across a periodic face must feel the contact: the
/// candidate search has to wrap, as the node neighbour grid does.
#[test]
fn rods_touching_across_a_periodic_face_repel() {
    const SIZE: f64 = 24.0;
    let mut w = world(LONG, 1.0, true, SIZE);
    // both rods lie along z, close to the x = +-12 faces, overlapping
    // through the wrap: their centres are TOUCH apart across the boundary.
    let a = rod(&mut w, [SIZE / 2.0 - TOUCH / 2.0, 0.0, 0.0], Z);
    let b = rod(&mut w, [-SIZE / 2.0 + TOUCH / 2.0, 0.0, 0.0], Z);
    let before = gap(&w, a, b);
    run(&mut w, 20);
    let after = gap(&w, a, b);
    assert!(before < 0.0, "they should start overlapping: gap {before}");
    assert!(
        after > before + 1e-4,
        "rods overlapping across a periodic face must push apart: gap {before} -> {after}"
    );
}

// ---------------------------------------------------------------------------
// The centre-distance bound, at its exact limit
// ---------------------------------------------------------------------------
// The candidate search buckets bodies by CENTRE, so a pair can only touch
// when their centres are within L_a/2 + L_b/2 + r_a + r_b. Any cheap
// rejection test in the inner loop must use exactly that bound: it is tight,
// and it is reached by COLLINEAR rods, which touch cap to cap at the greatest
// centre separation any touching pair can have. A test that only used long
// crossed or staggered rods would pass against a bound that wrongly dropped
// the two radii, because those pairs sit well inside it. These two pin the
// limit itself, for the rod-rod and the rod-sphere branch.

/// Two long rods end to end along the same axis, overlapping by 0.1 um.
/// Their centres are L + 2R - 0.1 = 5.5 um apart against a bound of
/// L/2 + L/2 + R + R = 5.6 um, so the pair sits 0.1 um inside the limit.
#[test]
fn collinear_rods_touching_end_to_end_repel() {
    let mut w = world(LONG, 1.0, false, 40.0);
    let a = rod(&mut w, [0.0, 0.0, 0.0], X);
    let b = rod(&mut w, [LONG + 2.0 * R - 0.1, 0.0, 0.0], X);
    let span = norm(sub(caps(&w, b).0, caps(&w, a).0));
    let before = gap(&w, a, b);
    run(&mut w, 20);
    let after = gap(&w, a, b);
    assert!(
        before < 0.0,
        "they should start overlapping: gap {before} (centres {span} apart)"
    );
    assert!(
        after > before + 1e-4,
        "collinear rods at the edge of the centre bound must push apart: \
         gap {before} -> {after}"
    );
}

/// A sphere off the end cap of a long rod, on the rod's own axis: centres
/// L/2 + R + r_ball - 0.1 = 3.1 um apart against a bound of 3.2 um. This is
/// the rod-sphere branch at its limit, where the sphere contributes no half
/// length and both radii matter.
#[test]
fn a_sphere_off_a_long_rods_end_cap_is_pushed_away() {
    let mut w = world(LONG, 1.0, false, 40.0);
    let a = rod(&mut w, [0.0, 0.0, 0.0], X);
    let s = ball(&mut w, [LONG / 2.0 + 2.0 * R - 0.1, 0.0, 0.0], );
    let start = norm(sub(w.nodes[w.agents[s].nodes[0] as usize].body.position, caps(&w, a).1));
    run(&mut w, 20);
    let end = norm(sub(w.nodes[w.agents[s].nodes[0] as usize].body.position, caps(&w, a).1));
    assert!(
        start < 2.0 * R,
        "the sphere should start overlapping the cap: {start}"
    );
    assert!(
        end > start + 1e-4,
        "a sphere off the end cap must be pushed away: {start} -> {end}"
    );
}
