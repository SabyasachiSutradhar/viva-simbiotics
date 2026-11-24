//! Milestone 2: chemistry, diffusion and membranes, checked against the Java
//! verification models `verification/{diffusion,membrane}/VER_*` and against
//! analytic results for the discrete scheme.

use simbiotics_core::behaviour::MembraneFlux;
use simbiotics_core::chemistry::ChemicalInterface;
use simbiotics_core::{Behaviour, ChemicalDef, DiffusionMode, Species, World};

/// VER_RadialDiffuse: a point quantity spreads with <r^2> = 6 D t (plus the
/// initial voxel's own spread, 3 h^2 / 12), and total mass is conserved.
#[test]
fn ver_radial_diffuse_second_moment() {
    let mut w = World::new([100.0; 3], 1);
    w.define_constant("TIME_STEP", 0.05);
    let s1 = w.add_chemical(ChemicalDef::new("S1", 2.0, 0.0));
    w.set_diffusion(DiffusionMode::Standard, 5); // 32^3 voxels, h = 3.125
    w.set_extracellular_quantity(s1, Some([1.0, 1.0, 1.0]), 100_000.0);
    let f0 = w.field.as_ref().unwrap();
    let c0 = f0.centre(f0.voxel_of([1.0, 1.0, 1.0]));
    let h = f0.voxel_size()[0];
    let t = 20.0;
    w.run_until(t);
    let f = w.field.as_ref().unwrap();
    let total = f.total(s1);
    assert!(
        (total - 100_000.0).abs() < 1e-6,
        "mass not conserved: {total}"
    );
    let mut m2 = 0.0;
    for v in 0..f.n_voxels() {
        let c = f.centre(v);
        let d = [c[0] - c0[0], c[1] - c0[1], c[2] - c0[2]];
        m2 += f.quantity[s1][v] * (d[0] * d[0] + d[1] * d[1] + d[2] * d[2]);
    }
    m2 /= total;
    let theory = 6.0 * 2.0 * t;
    let rel = (m2 - theory).abs() / theory;
    assert!(
        rel < 0.08 + 3.0 * h * h / 12.0 / theory,
        "<r^2> = {m2:.1}, theory {theory:.1}"
    );
}

/// VER_RadialSource: a ChemicalSource adds rate * dt every step.
#[test]
fn ver_radial_source_accumulates_linearly() {
    let mut w = World::new([200.0; 3], 1);
    w.define_constant("TIME_STEP", 0.01);
    let s1 = w.add_chemical(ChemicalDef::new("S1", 10.0, 0.0));
    w.set_diffusion(DiffusionMode::Standard, 4);
    w.add_chemical_interface(ChemicalInterface::Source {
        position: [0.0; 3],
        chem: s1,
        rate: 50.0,
        active: true,
    });
    w.run_steps(1000);
    // the device adds after each step; the last addition is still uncommitted
    let f = w.field.as_ref().unwrap();
    let committed = f.total(s1);
    assert!(
        (committed - 50.0 * 0.01 * 999.0).abs() < 1e-6,
        "{committed}"
    );
}

#[test]
fn first_order_degradation_matches_closed_form() {
    let mut w = World::new([10.0; 3], 1);
    w.define_constant("TIME_STEP", 0.1);
    let c = w.add_chemical(ChemicalDef::new("X", 0.0, 0.05));
    w.set_diffusion(DiffusionMode::Standard, 0);
    w.set_extracellular_quantity(c, None, 1000.0);
    w.run_steps(100);
    let expected = 1000.0 * (1.0 - 0.05 * 0.1f64).powi(100);
    assert!((w.total_extracellular(c) - expected).abs() < 1e-6);
}

fn membrane_world(osmotic: bool, poisson: bool, permeation: f64) -> (World, usize) {
    // VER_Membrane_*: world 10 um, grid depth 0, one 1-um cell, arabinose
    // (D 0.1, k 0) at 1e6 everywhere, MembraneFlux(arabinose, P, osmotic, poisson)
    let mut w = World::new([10.0; 3], 3);
    w.define_constant("TIME_STEP", 0.01);
    let ara = w.add_chemical(ChemicalDef::new("arabinose", 0.1, 0.0));
    w.set_diffusion(DiffusionMode::Standard, 0);
    let mut sp = Species::sphere("sender", 1.0);
    sp.behaviours.push(Behaviour::membrane(vec![MembraneFlux {
        chem: ara,
        permeation,
        osmotic,
        poisson,
        interpolated: false,
    }]));
    let s = w.add_species(sp);
    w.spawn_at(s, [0.0; 3]);
    w.set_extracellular_quantity(ara, None, 1_000_000.0);
    (w, ara)
}

/// VER_Membrane_oT_pF: passive transport equilibrates concentrations, and
/// the molecules are conserved.
#[test]
fn ver_membrane_passive_equilibrates() {
    let (mut w, ara) = membrane_world(true, false, 100.0);
    w.run_until(100.0);
    let total = w.total_chemical(ara);
    assert!((total - 1_000_000.0).abs() < 1e-3, "{total}");
    let c_out = w.extracellular_concentration(ara, [0.0; 3]);
    let c_in = w.intracellular_concentration(0, ara);
    assert!(c_in > 0.0);
    assert!(
        (c_in - c_out).abs() / c_out < 0.02,
        "inside {c_in}, outside {c_out}"
    );
}

/// VER_Membrane_oF_pF: an active pump moves P * dt per step inward.
#[test]
fn ver_membrane_active_pumps_linearly() {
    let (mut w, ara) = membrane_world(false, false, 10.0);
    w.run_steps(100);
    assert!((w.agents[0].chem[ara] - 10.0 * 0.01 * 100.0).abs() < 1e-9);
    assert!((w.total_chemical(ara) - 1_000_000.0).abs() < 1e-6);
}

/// VER_Membrane (Poisson): integer molecule counts, still conserved.
#[test]
fn ver_membrane_poisson_is_integer_and_conserved() {
    let (mut w, ara) = membrane_world(false, true, 10.0);
    w.run_steps(500);
    let q = w.agents[0].chem[ara];
    assert_eq!(q, q.round());
    assert!(
        (q - 50.0).abs() < 25.0,
        "mean should be ~P*dt*n = 50, got {q}"
    );
    assert!((w.total_chemical(ara) - 1_000_000.0).abs() < 1e-6);
}

#[test]
fn secretor_adds_rate_times_time_on_average() {
    let mut w = World::new([20.0; 3], 9);
    w.define_constant("TIME_STEP", 0.1);
    let x = w.add_chemical(ChemicalDef::new("X", 1.0, 0.0));
    w.set_diffusion(DiffusionMode::Standard, 1);
    let mut sp = Species::sphere("s", 1.0);
    sp.behaviours.push(Behaviour::secretor(x, 2.0));
    let s = w.add_species(sp);
    for i in 0..20 {
        w.spawn_at(s, [-5.0 + i as f64 * 0.5, 0.0, 0.0]);
    }
    w.run_until(50.0);
    let expected = 20.0 * 2.0 * 50.0;
    assert!((w.total_extracellular(x) - expected).abs() / expected < 0.03);
}

/// Toxicity kills a cell once the outside concentration passes the
/// threshold, and the dead cell's diffusable contents return to the field.
#[test]
fn toxicity_kills_and_releases_contents() {
    let mut w = World::new([10.0; 3], 1);
    w.define_constant("TIME_STEP", 0.1);
    let tox = w.add_chemical(ChemicalDef::new("toxin", 0.1, 0.0));
    w.set_diffusion(DiffusionMode::Standard, 0);
    let mut sp = Species::sphere("victim", 1.0);
    sp.initial_chem.push((tox, 5.0));
    sp.behaviours.push(Behaviour::toxicity(tox, 0.5));
    let s = w.add_species(sp);
    w.spawn_at(s, [0.0; 3]);
    w.run_steps(3);
    assert_eq!(w.population(), 1);
    w.set_extracellular_concentration(tox, None, 1.0);
    let before = w.total_chemical(tox);
    w.run_steps(2);
    assert_eq!(w.population(), 0);
    assert!((w.total_extracellular(tox) - before).abs() < 1e-9);
}

/// Division splits intracellular chemicals by the volume ratio.
#[test]
fn division_splits_intracellular_chemicals() {
    let mut w = World::new([20.0; 3], 4);
    w.define_constant("TIME_STEP", 0.1);
    let c = w.add_chemical(ChemicalDef::intracellular("plasmid_protein"));
    let mut sp = Species::sphere("s", 1.0);
    sp.initial_chem.push((c, 1000.0));
    let s = w.add_species(sp);
    w.spawn_at(s, [0.0; 3]);
    w.divide(0).expect("division");
    let q: Vec<f64> = w.agents.iter().map(|a| a.chem[c]).collect();
    assert_eq!(q.len(), 2);
    assert!((q[0] + q[1] - 1000.0).abs() < 1e-9);
    assert!(q[0] > 390.0 && q[0] < 610.0);
}
