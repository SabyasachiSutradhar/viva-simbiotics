//! Milestone 3: bonds, specific adhesion (cell-cell, cell-surface), and
//! non-specific attraction. Checked against the behaviour of the Java
//! `PhysicalBond`/`CellAdhesion`/`NonSpecific` code and simple mechanics.

use simbiotics_core::adhesion::{spring_bond, Adhesion, NonSpecific};
use simbiotics_core::behaviour::Kind;
use simbiotics_core::interactions::{SpecificInteraction, SpringMechanism};
use simbiotics_core::world::Effect;
use simbiotics_core::{Behaviour, BondKind, Force, Species, World};

fn mech(k: f64, rate: f64) -> SpringMechanism {
    SpringMechanism {
        id: "m".into(),
        spring_constant: k,
        extension_percentage: 0.5,
        spring_offset: 0.1,
        rate,
    }
}

fn distance(w: &World, a: usize, b: usize) -> f64 {
    let (p, q) = (w.agent_position(a), w.agent_position(b));
    ((p[0] - q[0]).powi(2) + (p[1] - q[1]).powi(2) + (p[2] - q[2]).powi(2)).sqrt()
}

/// A damped spring relaxes to rest length (r_a + r_b)(1 + offset).
#[test]
fn bonded_pair_relaxes_to_rest_length() {
    let mut w = World::new([20.0; 3], 1);
    w.define_constant("TIME_STEP", 0.01);
    w.add_force(Force::Interactions);
    w.add_force(Force::Friction { constant: 2.0 });
    let s = w.add_species(Species::sphere("a", 1.0));
    w.spawn_at(s, [0.0; 3]);
    w.spawn_at(s, [1.4, 0.0, 0.0]);
    let (na, nb) = (w.agents[0].parent(), w.agents[1].parent());
    w.apply_effects(vec![Effect::AddBond(spring_bond(
        BondKind::CellCell,
        na,
        Some(nb),
        [0.0; 3],
        &mech(20.0, 0.0),
        "i",
    ))]);
    w.run_until(30.0);
    assert_eq!(w.bonds.len(), 1);
    assert!(
        (distance(&w, 0, 1) - 1.1).abs() < 1e-3,
        "{}",
        distance(&w, 0, 1)
    );
    // the pair's centre of mass did not move (forces are equal and opposite)
    let c = (w.agent_position(0)[0] + w.agent_position(1)[0]) / 2.0;
    assert!((c - 0.7).abs() < 1e-9);
}

/// An undamped bond oscillates about its rest length, with the amplitude
/// bounded (Simbiotics' Verlet form is symplectic Euler: energy is not
/// exactly conserved but does not drift).
#[test]
fn undamped_spring_oscillates() {
    let mut w = World::new([20.0; 3], 1);
    w.define_constant("TIME_STEP", 0.001);
    w.add_force(Force::Interactions);
    let s = w.add_species(Species::sphere("a", 1.0));
    w.spawn_at(s, [0.0; 3]);
    w.spawn_at(s, [1.3, 0.0, 0.0]);
    let (na, nb) = (w.agents[0].parent(), w.agents[1].parent());
    w.apply_effects(vec![Effect::AddBond(spring_bond(
        BondKind::CellCell,
        na,
        Some(nb),
        [0.0; 3],
        &mech(10.0, 0.0),
        "i",
    ))]);
    let mut dmin = f64::MAX;
    for _ in 0..3000 {
        w.step();
        let d = distance(&w, 0, 1);
        dmin = dmin.min(d);
        assert!(d < 1.3 * 1.01, "amplitude grew: {d}");
    }
    // the spring is two-sided: it overshoots to ~1.1 - 0.2 = 0.9
    assert!((dmin - 0.9).abs() < 0.02, "minimum distance {dmin}");
}

/// Over-stretched breakable bonds are destroyed; unbreakable ones are not.
#[test]
fn bonds_break_past_extension_limit() {
    let mut w = World::new([20.0; 3], 1);
    w.define_constant("TIME_STEP", 0.01);
    w.add_force(Force::Interactions);
    let s = w.add_species(Species::sphere("a", 1.0));
    for x in [0.0, 1.0, 4.0, 5.0] {
        w.spawn_at(s, [x, 0.0, 0.0]);
    }
    let n: Vec<usize> = (0..4).map(|i| w.agents[i].parent()).collect();
    let mut keep = spring_bond(
        BondKind::CellCell,
        n[2],
        Some(n[3]),
        [0.0; 3],
        &mech(1.0, 0.0),
        "keep",
    );
    keep.unbreakable = true;
    w.apply_effects(vec![
        Effect::AddBond(spring_bond(
            BondKind::CellCell,
            n[0],
            Some(n[1]),
            [0.0; 3],
            &mech(1.0, 0.0),
            "weak",
        )),
        Effect::AddBond(keep),
    ]);
    // pull cell 1 far away: extension 3 - 1.1 > 0.5 * 1.1
    w.body_mut(1).position = [3.0, 0.0, 0.0];
    w.body_mut(1).previous_position = [3.0, 0.0, 0.0];
    w.body_mut(3).position = [8.0, 0.0, 0.0];
    w.body_mut(3).previous_position = [8.0, 0.0, 0.0];
    w.step();
    assert_eq!(w.bonds.len(), 1);
    assert_eq!(w.bonds[0].interaction, "keep");
    assert_eq!(w.bonds_broken, 1);
}

fn coaggregation_world(rate: f64, seed: u64) -> World {
    let mut w = World::new([12.0; 3], seed);
    w.define_constant("TIME_STEP", 0.01);
    w.define_constant("SPACE_BETWEEN_CELLS", 1.0);
    w.add_force(Force::Collisions);
    w.add_force(Force::Interactions);
    w.add_force(Force::Brownian { constant: 2.4 });
    w.add_force(Force::Friction { constant: 2.0 });
    w.interactions.mechanisms.push(mech(40.0, rate));
    // only a-b pairs bond (no a-a, no b-b)
    w.interactions.interactions.push(SpecificInteraction {
        id: "ab".into(),
        partner_a: "adhesin_a".into(),
        partner_b: "adhesin_b".into(),
        mechanism: 0,
    });
    for (name, site) in [("species_a", "adhesin_a"), ("species_b", "adhesin_b")] {
        let mut sp = Species::sphere(name, 1.0);
        sp.behaviours.push(Behaviour::new(
            "aggregate",
            Kind::CellAdhesion(Box::new(Adhesion::new(&[site]))),
        ));
        let s = w.add_species(sp);
        w.populate(s, 150);
    }
    w
}

/// Coaggregation: bonds form only between partners with a defined
/// interaction, and the per-cell counters match the bond table.
#[test]
fn coaggregation_bonds_only_matching_partners() {
    let mut w = coaggregation_world(30.0, 3);
    w.run_until(5.0);
    assert!(w.bonds.len() > 20, "too few bonds: {}", w.bonds.len());
    let mut per_agent = vec![0i64; w.agents.len()];
    for b in &w.bonds {
        assert_eq!(b.kind, BondKind::CellCell);
        let sa = w.agents[w.nodes[b.a as usize].agent as usize].species;
        let sb = w.agents[w.nodes[b.b.unwrap() as usize].agent as usize].species;
        assert_ne!(sa, sb, "a-a or b-b bond formed");
        per_agent[w.nodes[b.a as usize].agent as usize] += 1;
        per_agent[w.nodes[b.b.unwrap() as usize].agent as usize] += 1;
    }
    for (i, a) in w.agents.iter().enumerate() {
        if let Kind::CellAdhesion(ad) = &a.behaviours[0].kind {
            assert_eq!(ad.cell_bonds, per_agent[i]);
            assert!(ad.cell_bonds <= ad.max_cell_bonds);
        }
    }
}

/// With formation rate 0 nothing bonds.
#[test]
fn zero_rate_never_bonds() {
    let mut w = coaggregation_world(0.0, 3);
    w.run_until(1.0);
    assert!(w.bonds.is_empty());
}

/// Surface colonisation: cells that settle on an adhesive floor bond to it,
/// up to `max_surface_bonds`, and bonded cells stay on the floor.
#[test]
fn cells_bond_to_adhesive_surface() {
    let mut w = World::new([10.0, 10.0, 10.0], 5);
    w.define_constant("TIME_STEP", 0.01);
    w.add_force(Force::Collisions);
    w.add_force(Force::Interactions);
    w.add_force(Force::Gravity { constant: 2.0 });
    w.add_force(Force::Brownian { constant: 1.0 });
    w.add_force(Force::Friction { constant: 2.0 });
    w.set_surface(1, 0, "glass_site");
    w.interactions.mechanisms.push(mech(20.0, 50.0));
    w.interactions.interactions.push(SpecificInteraction {
        id: "glass".into(),
        partner_a: "adhesin".into(),
        partner_b: "glass_site".into(),
        mechanism: 0,
    });
    let mut sp = Species::sphere("coloniser", 1.0);
    let mut ad = Adhesion::new(&["adhesin"]);
    ad.max_surface_bonds = 2;
    sp.behaviours
        .push(Behaviour::new("adhesion", Kind::CellAdhesion(Box::new(ad))));
    let s = w.add_species(sp);
    w.populate(s, 40);
    w.run_until(15.0);
    let surface: Vec<_> = w
        .bonds
        .iter()
        .filter(|b| b.kind == BondKind::CellSurface)
        .collect();
    assert!(surface.len() >= 10, "few surface bonds: {}", surface.len());
    for a in &w.agents {
        if let Kind::CellAdhesion(ad) = &a.behaviours[0].kind {
            assert!(ad.surface_bonds <= 2);
        }
    }
    for b in &surface {
        // Java anchors at the face + 0.01 margin (`surface_contact_point`)
        assert!((b.anchor[1] - (w.bounds.min[1] + 0.01)).abs() < 1e-9);
        assert!(w.nodes[b.a as usize].body.position[1] < w.bounds.min[1] + 1.5);
    }
}

/// Non-specific attraction pulls two separated cells together.
#[test]
fn non_specific_attraction_closes_the_gap() {
    let mut w = World::new([20.0; 3], 2);
    w.define_constant("TIME_STEP", 0.01);
    w.add_force(Force::Collisions);
    w.add_force(Force::Friction { constant: 2.0 });
    let mut sp = Species::sphere("a", 1.0);
    sp.behaviours.push(Behaviour::new(
        "non_specific",
        Kind::NonSpecific(Box::new(NonSpecific {
            spring_constant: 10.0,
            p_adhesion: 100.0,
            range_factor: 6.0,
            actino_actino_k: 10.0,
            actino_strep_k: 10.0,
            strep_strep_k: 10.0,
        })),
    ));
    let s = w.add_species(sp);
    w.spawn_at(s, [0.0; 3]);
    w.spawn_at(s, [2.5, 0.0, 0.0]);
    w.run_until(5.0);
    let d = distance(&w, 0, 1);
    assert!(d < 1.1, "still {d} apart");
    assert!(
        w.agents[0]
            .property("non_specific_interactions")
            .unwrap_or(0.0)
            > 0.0
    );
}

/// `World::set_growth_rate` changes living cells and the template for
/// their future daughters.
#[test]
fn growth_rate_can_be_set_at_run_time() {
    let mut w = simbiotics_core::spec::world_from_json_unchecked(
        r#"{"domain": {"size": 30}, "seed": 1, "constants": {"TIME_STEP": 0.1},
            "forces": [{"type": "collisions"}, {"type": "friction", "constant": 2.0}],
            "species": [{"name": "a", "diameter": 1.0, "behaviours": [{"type": "constant_growth", "growth_rate": 0.0, "deviation": 0}, {"type": "mitosis"}]},
                        {"name": "b", "diameter": 1.0, "behaviours": [{"type": "constant_growth", "growth_rate": 0.0, "deviation": 0}, {"type": "mitosis"}]}],
            "populations": [{"species": "a", "count": 5}, {"species": "b", "count": 5}]}"#,
    )
    .unwrap();
    w.run_until(600.0);
    assert_eq!(w.agents.len(), 10);
    assert_eq!(w.set_growth_rate(Some(0), 0.002), 6); // 5 cells + the template
    w.run_until(1800.0);
    let count = |s: u16| w.agents.iter().filter(|a| a.species == s).count();
    assert!(count(0) > 5, "species a should divide: {}", count(0));
    assert_eq!(count(1), 5);
}

/// Port extension: `random_death` kills at a constant rate, so survivors
/// decay as exp(-rate * t); `set_death_rate` changes it at run time.
#[test]
fn random_death_gives_exponential_survival() {
    let mut w = simbiotics_core::spec::world_from_json_unchecked(
        r#"{"domain": {"size": 200}, "seed": 2, "constants": {"TIME_STEP": 0.1},
            "forces": [{"type": "friction", "constant": 2.0}],
            "species": [{"name": "a", "diameter": 1.0, "behaviours": [{"type": "random_death", "rate": 0.01}]},
                        {"name": "b", "diameter": 1.0, "behaviours": [{"type": "random_death", "rate": 0.0}]}],
            "populations": [{"species": "a", "count": 2000}, {"species": "b", "count": 100}]}"#,
    )
    .unwrap();
    w.run_until(100.0);
    let count = |w: &simbiotics_core::World, s: u16| w.agents.iter().filter(|a| a.species == s).count();
    let expected = 2000.0 * (-1.0_f64).exp(); // rate * t = 1
    let got = count(&w, 0) as f64;
    assert!((got - expected).abs() < 4.0 * expected.sqrt(), "survivors {got}, expected ~{expected:.0}");
    assert_eq!(count(&w, 1), 100);
    assert_eq!(w.set_death_rate(None, 0.0), 2 + count(&w, 0) + 100);
    let before = count(&w, 0);
    w.run_until(200.0);
    assert_eq!(count(&w, 0), before);
}
