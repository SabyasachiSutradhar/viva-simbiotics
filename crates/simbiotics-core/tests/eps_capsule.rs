//! The EPS capsule (`eps_capsule`): a soft shell that sets both the standoff
//! between neighbours and the rest length of their bonds.
//!
//! The point of the capsule is that secreted matrix sits *between* cells: it
//! holds neighbours apart while still binding them. Before it, every
//! `site_adhesion` bond rested at `r_a + r_b` and was tension-only, so bonds
//! pulled cells into contact and nothing ever made room for matrix. These
//! tests pin the three things that must hold for the shell to mean anything:
//! it pushes capsules apart without the bodies touching, bonds rest at the
//! capsule distance rather than at contact, and a cell that divides hands both
//! daughters the shell it had itself.

use simbiotics_core::capsule::{surface_area, AMOUNT, RADIUS};
use simbiotics_core::spec::{world_from_json, world_from_json_unchecked};
use simbiotics_core::World;

const R: f64 = 0.4;
const R_MAX: f64 = 0.3;

/// A box of two spheres with a capsule, and optionally site bonds.
/// `half` is the EPS surface density at half the maximum shell thickness.
fn world(bonds: bool, half: f64) -> World {
    let bond_force = if bonds {
        r#",{"type": "site_adhesion", "range": 0.5, "strength": 20.0,
             "rate": 1e9, "sites": 1, "slots": 6, "k0": 0.0, "f0": 1e9}"#
    } else {
        ""
    };
    let text = format!(
        r#"{{
        "domain": {{"size": [40.0, 40.0, 40.0]}},
        "seed": 7, "threads": 2,
        "mode": "updated",
        "dynamics": {{"viscosity": 1.0, "temperature": 0.0}},
        "constants": {{"TIME_STEP": 0.01, "INITIAL_VOLUME_VARIATION": 0.0}},
        "boundaries": {{"x": "solid", "y": "solid", "z": "solid"}},
        "forces": [
            {{"type": "collisions_complete", "k": 100.0}},
            {{"type": "eps_capsule", "r_max": {R_MAX}, "half": {half},
              "hill": 1.0, "stiffness": 5.0}}
            {bond_force}
        ],
        "species": [
            {{"name": "ball", "diameter": {d}, "sites": 1}}
        ],
        "populations": []
    }}"#,
        d = 2.0 * R
    );
    world_from_json_unchecked(&text).expect("model loads")
}

fn ball(w: &mut World, x: f64) -> usize {
    w.spawn_agent_public(0, [x, 0.0, 0.0], None)
}

fn pos(w: &World, a: usize) -> f64 {
    w.nodes[w.agents[a].nodes[0] as usize].body.position[0]
}

fn separation(w: &World, a: usize, b: usize) -> f64 {
    (pos(w, b) - pos(w, a)).abs()
}

fn shell(w: &World, a: usize) -> f64 {
    w.agents[a].property(RADIUS).unwrap_or(0.0)
}

fn run(w: &mut World, steps: usize) {
    for _ in 0..steps {
        w.step();
    }
}

/// The amount that gives a sphere of radius `R` a half-maximum shell, for a
/// capsule whose half-density is `half`.
fn amount_for_half_shell(half: f64) -> f64 {
    half * surface_area(R, 0.0)
}

/// Two cells whose bodies are well clear of each other, but whose capsules
/// overlap, must push apart - and must come to rest at the capsule distance,
/// not at body contact.
#[test]
fn overlapping_capsules_push_apart_to_the_shell_distance() {
    let half = 1.0;
    let mut w = world(false, half);
    // saturate both shells so r_eps is close to R_MAX
    let e = amount_for_half_shell(half) * 1e4;
    let (a, b) = (ball(&mut w, -0.6), ball(&mut w, 0.6));
    w.step(); // derive the shells
    let ids: Vec<u64> = vec![w.agents[a].id, w.agents[b].id];
    assert_eq!(w.set_cell_eps_amounts(&ids, &[e, e]), 2);
    run(&mut w, 2000);

    let r_eps = shell(&w, a);
    assert!(
        (r_eps - R_MAX).abs() < 1e-3,
        "a saturated shell should sit at r_max: {r_eps}"
    );
    let want = 2.0 * (R + r_eps);
    let got = separation(&w, a, b);
    assert!(
        (got - want).abs() < 2e-2,
        "capsules must rest at R_eff_a + R_eff_b = {want}, got {got}"
    );
    // and that is strictly further than the bodies touching
    assert!(got > 2.0 * R + 0.5, "the bodies must not be in contact: {got}");
}

/// A cell with no EPS has no shell, so the capsule force must change nothing:
/// the pair settles at body contact exactly as before.
#[test]
fn without_eps_there_is_no_shell_and_no_extra_force() {
    let mut w = world(false, 1.0);
    let (a, b) = (ball(&mut w, -0.35), ball(&mut w, 0.35));
    run(&mut w, 2000);
    assert_eq!(shell(&w, a), 0.0, "no EPS, no shell");
    let got = separation(&w, a, b);
    assert!(
        (got - 2.0 * R).abs() < 1e-2,
        "with no capsule the pair rests at body contact {}, got {got}",
        2.0 * R
    );
}

/// The whole point: a bond between two capsuled cells must rest at the
/// capsule distance, holding a layer of matrix between them, where before it
/// pulled them into contact. `SiteBody::radius()` is the single hook that
/// makes this true for rest length, break range and attachment radius at once.
#[test]
fn bonds_rest_at_the_capsule_distance_not_at_contact() {
    let half = 1.0;
    let e = amount_for_half_shell(half) * 1e4;

    // Both arms start at a separation of 1.1 um, which is inside the bond
    // attachment reach of each: the capsule arm's rest length is 1.4 and the
    // control's is 0.8, with a range of 0.5 on top. So the capsule arm must
    // push OUT to 1.4 (the compression side of the two-sided spring) while
    // the control pulls IN to 0.8, from the same starting point.
    let mut w = world(true, half);
    let (a, b) = (ball(&mut w, -0.55), ball(&mut w, 0.55));
    w.step();
    let ids: Vec<u64> = vec![w.agents[a].id, w.agents[b].id];
    w.set_cell_eps_amounts(&ids, &[e, e]);
    // `site_adhesion` attachment is scaled by the 0-1 `eps_level` amplitude,
    // which is a separate quantity from the capsule's `eps_amount`: without
    // it no bond forms at all and the test would prove nothing.
    w.set_cell_eps_levels(&ids, &[1.0, 1.0]);
    run(&mut w, 2000);
    let with = separation(&w, a, b);
    let want = 2.0 * (R + shell(&w, a));
    assert!(
        (with - want).abs() < 3e-2,
        "a bonded pair must rest at the capsule distance {want}, got {with}"
    );

    // the same model with no EPS pulls all the way in to contact
    let mut w2 = world(true, half);
    let (c, d) = (ball(&mut w2, -0.55), ball(&mut w2, 0.55));
    w2.step();
    let ids2: Vec<u64> = vec![w2.agents[c].id, w2.agents[d].id];
    w2.set_cell_eps_levels(&ids2, &[1.0, 1.0]);
    run(&mut w2, 2000);
    let without = separation(&w2, c, d);
    assert!(
        (without - 2.0 * R).abs() < 3e-2,
        "with no capsule the bond pulls to contact {}, got {without}",
        2.0 * R
    );
    assert!(
        with > without + 0.4,
        "the capsule must hold the bonded pair further apart: {with} vs {without}"
    );
}

/// Deriving the shell from a surface DENSITY rather than an amount is what
/// makes division consistent: the mother splits `E` and her surface together,
/// so both daughters keep her shell, give or take the two fresh end caps.
/// Splitting the derived radius, or the amount against an unchanged area,
/// would halve the capsule at every division.
#[test]
fn division_hands_both_daughters_the_mothers_shell() {
    let half = 1.0;
    let mut w = world(false, half);
    let a = ball(&mut w, 0.0);
    w.step();
    let mother = w.agents[a].id;
    // an unsaturated shell, so a change in density actually moves it
    let e = amount_for_half_shell(half);
    w.set_cell_eps_amounts(&[mother], &[e]);
    w.step();
    let before = shell(&w, a);
    assert!(
        (before - R_MAX / 2.0).abs() < 1e-9,
        "at sigma == half the shell is half of r_max: {before}"
    );

    let daughter = w.divide_cell(mother, Some(0.5)).expect("the cell divides");
    w.step(); // re-derive both shells
    let di = w
        .agents
        .iter()
        .position(|ag| ag.id == daughter)
        .expect("the daughter exists");
    let mi = w
        .agents
        .iter()
        .position(|ag| ag.id == mother)
        .expect("the mother exists");

    // the amount split in two
    let (ea, eb) = (
        w.agents[mi].property(AMOUNT).unwrap_or(0.0),
        w.agents[di].property(AMOUNT).unwrap_or(0.0),
    );
    assert!(
        (ea + eb - e).abs() < 1e-9,
        "EPS is conserved across division: {ea} + {eb} vs {e}"
    );
    assert!((ea - eb).abs() < 1e-9, "an even split: {ea} vs {eb}");

    // and both daughters keep the mother's shell, not half of it
    for (name, i) in [("mother", mi), ("daughter", di)] {
        let after = w.agents[i].property(RADIUS).unwrap_or(0.0);
        assert!(
            after > 0.5 * before * 1.5,
            "{name}'s shell collapsed towards half: {after} from {before}"
        );
        assert!(
            (after - before).abs() < 0.12 * before,
            "{name}'s shell should survive division: {after} from {before}"
        );
    }
}

/// `eps_capsule` is a port extension, so base mode must refuse it rather than
/// silently run a model that Java could not have produced.
#[test]
fn base_mode_refuses_the_capsule() {
    let text = r#"{
        "domain": {"size": [10.0, 10.0, 10.0]},
        "mode": "base",
        "forces": [{"type": "eps_capsule", "r_max": 0.3, "half": 1.0}],
        "species": [{"name": "ball", "diameter": 0.8}],
        "populations": []
    }"#;
    let err = match world_from_json(text) {
        Err(e) => e,
        Ok(_) => panic!("base mode must refuse it"),
    };
    assert!(
        err.contains("eps_capsule") && err.contains("updated"),
        "the error should name the force and the fix: {err}"
    );
}

/// A shell stiffer than the body contact is a modelling error, not a tuning
/// choice: EPS is a hydrated gel, and a shell that rigid is armour.
#[test]
fn a_shell_stiffer_than_the_body_is_refused() {
    let text = r#"{
        "domain": {"size": [10.0, 10.0, 10.0]},
        "mode": "updated",
        "dynamics": {"viscosity": 0.001},
        "forces": [{"type": "eps_capsule", "r_max": 0.3, "half": 1.0,
                    "stiffness": 500.0}],
        "species": [{"name": "ball", "diameter": 0.8}],
        "populations": []
    }"#;
    let err = match world_from_json(text) {
        Err(e) => e,
        Ok(_) => panic!("too stiff a shell must be refused"),
    };
    assert!(err.contains("stiffness"), "the error should name it: {err}");
}

/// The key check must catch a misspelled capsule parameter rather than
/// silently running with the default thickness.
#[test]
fn a_misspelled_capsule_key_is_refused() {
    let text = r#"{
        "domain": {"size": [10.0, 10.0, 10.0]},
        "mode": "updated",
        "dynamics": {"viscosity": 0.001},
        "forces": [{"type": "eps_capsule", "r_mx": 0.3}],
        "species": [{"name": "ball", "diameter": 0.8}],
        "populations": []
    }"#;
    let err = match world_from_json(text) {
        Err(e) => e,
        Ok(_) => panic!("an unknown key must be refused"),
    };
    assert!(
        err.contains("r_mx") && err.contains("r_max"),
        "the error should suggest the right key: {err}"
    );
}

/// The engine, not the controlling process, integrates the synthesis rate.
/// A process runs on a control interval of seconds while the engine steps in
/// hundredths, and cells divide in between: if the process pushed absolute
/// amounts it would overwrite the engine's split with a daughter it had never
/// seen. So the process supplies a rate and the engine accumulates it.
#[test]
fn the_engine_integrates_the_synthesis_rate() {
    let mut w = world(false, 1.0);
    let a = ball(&mut w, 0.0);
    w.step();
    let id = w.agents[a].id;
    let rate = 2.0; // amount per second
    assert_eq!(w.set_cell_eps_synthesis_rates(&[id], &[rate]), 1);

    let steps = 500; // dt = 0.01, so 5 s
    run(&mut w, steps);
    let got = w.agents[a].property(AMOUNT).unwrap_or(0.0);
    let want = rate * 0.01 * steps as f64;
    assert!(
        (got - want).abs() < 1e-9,
        "the engine should have accumulated {want}, got {got}"
    );
    // and the shell followed the amount up
    assert!(shell(&w, a) > 0.0, "a secreting cell must grow a shell");
}

/// A cell that divides mid-interval hands both daughters their share of the
/// accumulated amount AND of the rate, which is proportional to mass.
#[test]
fn division_splits_the_accumulated_amount_and_the_rate() {
    let mut w = world(false, 1.0);
    let a = ball(&mut w, 0.0);
    w.step();
    let mother = w.agents[a].id;
    w.set_cell_eps_synthesis_rates(&[mother], &[2.0]);
    run(&mut w, 500);
    let before = w.agents[a].property(AMOUNT).unwrap_or(0.0);
    assert!(before > 0.0);

    let daughter = w.divide_cell(mother, Some(0.5)).expect("the cell divides");
    let idx = |id: u64| w.agents.iter().position(|ag| ag.id == id).expect("agent");
    let (mi, di) = (idx(mother), idx(daughter));
    let (ea, eb) = (
        w.agents[mi].property(AMOUNT).unwrap_or(0.0),
        w.agents[di].property(AMOUNT).unwrap_or(0.0),
    );
    assert!(
        (ea + eb - before).abs() < 1e-9,
        "the amount is conserved: {ea} + {eb} vs {before}"
    );
    assert!((ea - eb).abs() < 1e-9, "an even split: {ea} vs {eb}");
    let (ra, rb) = (
        w.agents[mi].property(simbiotics_core::capsule::RATE).unwrap_or(0.0),
        w.agents[di].property(simbiotics_core::capsule::RATE).unwrap_or(0.0),
    );
    assert!(
        (ra + rb - 2.0).abs() < 1e-9 && (ra - rb).abs() < 1e-9,
        "the rate follows the mass: {ra} + {rb} vs 2.0"
    );
}

/// A capsuled cell next to a bare one must still stand off at
/// `R_eff_a + r_b`: the matrix belongs to one of them, but it is still
/// between them.
///
/// Regression: the repulsion pass first dropped every body whose own shell
/// was zero, which removed the bare cell from the candidate list and left
/// the capsuled one with no partner and no force at all. The skip belongs
/// on the PAIR (both shells zero), not on the body.
#[test]
fn a_capsuled_cell_stands_off_from_a_bare_one() {
    let half = 1.0;
    let mut w = world(false, half);
    let (a, b) = (ball(&mut w, -0.35), ball(&mut w, 0.35));
    w.step();
    let e = amount_for_half_shell(half) * 1e4; // saturate a's shell only
    let ids: Vec<u64> = vec![w.agents[a].id, w.agents[b].id];
    assert_eq!(w.set_cell_eps_amounts(&ids, &[e, 0.0]), 2);
    run(&mut w, 2000);

    assert!((shell(&w, a) - R_MAX).abs() < 1e-3, "a's shell: {}", shell(&w, a));
    assert_eq!(shell(&w, b), 0.0, "b has no EPS and so no shell");
    let want = 2.0 * R + R_MAX; // R_eff_a + r_b
    let got = separation(&w, a, b);
    assert!(
        (got - want).abs() < 2e-2,
        "one shell between them still holds them at {want}, got {got}"
    );
}
