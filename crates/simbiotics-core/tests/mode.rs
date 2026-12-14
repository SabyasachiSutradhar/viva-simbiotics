//! Model modes: "base" (Java Simbiotics) and "updated" (overdamped Langevin
//! dynamics with size-dependent drag, thermal noise and buoyant gravity).

use simbiotics_core::drag::{kt, rod_cap_drag, sphere_drag};
use simbiotics_core::spec::{world_from_json, world_from_json_unchecked};
use simbiotics_core::{Mode, World};

fn err(text: &str) -> String {
    world_from_json(text).err().expect("model should be refused")
}

// ---------------------------------------------------------------- the switch

#[test]
fn absent_mode_is_base_with_java_constants() {
    let w = world_from_json(r#"{"domain": {"size": 20}}"#).unwrap();
    assert_eq!(w.mode, Mode::Base);
    assert_eq!(w.constants.get("PORT_ROD_DIVISION_JAVA"), 1.0);
    assert_eq!(w.constants.get("PORT_SPHERE_MASS_PREFACTOR"), 1.0);
}

#[test]
fn unknown_mode_is_refused() {
    assert!(err(r#"{"domain": {"size": 20}, "mode": "turbo"}"#).contains("turbo"));
}

#[test]
fn explicit_constant_overrides_base_with_a_warning() {
    let w = world_from_json(
        r#"{"domain": {"size": 20}, "mode": "base", "constants": {"PORT_ROD_DIVISION_JAVA": 0}}"#,
    )
    .unwrap();
    assert_eq!(w.constants.get("PORT_ROD_DIVISION_JAVA"), 0.0);
    assert!(!w.warnings.is_empty());
}

#[test]
fn base_refuses_port_extensions() {
    let e = err(r#"{"domain": {"size": 20}, "mode": "base",
        "forces": [{"type": "site_adhesion", "range": 1.0}]}"#);
    assert!(e.contains("site_adhesion") && e.contains("base"), "{e}");
    let e = err(r#"{"domain": {"size": 20},
        "forces": [{"type": "rod_harmonic_adhesion", "range": 1.0, "rest_length": 1.0}]}"#);
    assert!(e.contains("rod_harmonic_adhesion"), "{e}");
    let e = err(r#"{"domain": {"size": 20},
        "species": [{"name": "a", "behaviours": [{"type": "random_death", "rate": 0.1}]}]}"#);
    assert!(e.contains("random_death"), "{e}");
    let e = err(r#"{"domain": {"size": 20},
        "species": [{"name": "a", "behaviours": [{"type": "constant_growth", "growth_rate": 0.1, "specific": true}]}]}"#);
    assert!(e.contains("specific"), "{e}");
    let e = err(r#"{"domain": {"size": 20}, "dynamics": {"viscosity": 1}}"#);
    assert!(e.contains("dynamics"), "{e}");
}

#[test]
fn updated_needs_dynamics_and_refuses_java_drag_and_noise() {
    let e = err(r#"{"domain": {"size": 20}, "mode": "updated"}"#);
    assert!(e.contains("dynamics"), "{e}");
    // each force gets a parameter it actually reads: the loader now refuses an
    // unknown key before it reaches the mode check (keys.rs)
    for (f, param) in [
        ("brownian", r#""constant": 1"#),
        ("friction", r#""constant": 1"#),
        ("stokes_law", r#""constant": 1"#),
        ("gravity", r#""constant": 1"#),
        ("rod_drag_anisotropy", r#""perpendicular_factor": 2"#),
    ] {
        let e = err(&format!(
            r#"{{"domain": {{"size": 20}}, "mode": "updated", "dynamics": {{"viscosity": 1}},
                "forces": [{{"type": "{f}", {param}}}]}}"#
        ));
        assert!(e.contains(f) && e.contains("dynamics"), "{f}: {e}");
    }
    let w = world_from_json(
        r#"{"domain": {"size": 20}, "mode": "updated", "dynamics": {"viscosity": 1},
            "forces": [{"type": "site_adhesion", "range": 1.0}]}"#,
    )
    .unwrap();
    assert_eq!(w.mode, Mode::Updated);
    // updated keeps the port's defaults (half-mass division, (4/3) pi r^3)
    assert!(w.constants.try_get("PORT_ROD_DIVISION_JAVA").is_none());
}

/// Base mode is exactly today's engine with Java's two constants.
#[test]
fn base_equals_engine_with_java_constants() {
    let model = |mode: &str, constants: &str| {
        format!(
            r#"{{"domain": {{"size": 60}}, "seed": 3, {mode} "threads": 2,
                "constants": {{"TIME_STEP": 0.01 {constants}}},
                "forces": [{{"type": "interactions"}}, {{"type": "collisions_complete"}},
                           {{"type": "brownian", "constant": 0.3}}, {{"type": "friction", "constant": 2}}],
                "species": [{{"name": "rod", "morphology": {{"type": "bacillus", "length": 2.0, "radius": 0.5}},
                              "behaviours": [{{"type": "constant_growth", "growth_rate": 0.3, "deviation": 0.0}},
                                             {{"type": "mitosis"}}]}},
                            {{"name": "s", "morphology": {{"type": "coccus", "radius": 0.5}}}}],
                "populations": [{{"species": "rod", "count": 6}}, {{"species": "s", "count": 6}}]}}"#
        )
    };
    let mut a = world_from_json(&model(r#""mode": "base","#, "")).unwrap();
    let mut b = world_from_json_unchecked(&model(
        "",
        r#", "PORT_ROD_DIVISION_JAVA": 1, "PORT_SPHERE_MASS_PREFACTOR": 1"#,
    ))
    .unwrap();
    a.run_steps(1500);
    b.run_steps(1500);
    assert!(a.population() > 12, "no division in the test");
    assert_eq!(a.population(), b.population());
    for (x, y) in a.nodes.iter().zip(&b.nodes) {
        assert_eq!(x.body.position, y.body.position);
        assert_eq!(x.body.mass, y.body.mass);
    }
}

// ------------------------------------------------------- overdamped dynamics

fn updated(dynamics: &str, body: &str) -> World {
    world_from_json(&format!(
        r#"{{"domain": {{"size": 200}}, "seed": 5, "mode": "updated",
            "boundaries": {{"x": "inactive", "y": "inactive", "z": "inactive"}},
            "dynamics": {dynamics}, {body}}}"#
    ))
    .unwrap()
}

/// Buoyant weight on a sphere moves it at exactly F / (6 pi eta r).
#[test]
fn constant_force_moves_at_f_over_gamma() {
    let mut w = updated(
        r#"{"viscosity": 1.0, "temperature": 0, "delta_rho": 1000}"#,
        r#""constants": {"TIME_STEP": 0.01},
           "species": [{"name": "s", "morphology": {"type": "coccus", "radius": 1.0}}],
           "cells": [{"species": "s", "position": [0, 0, 0]}]"#,
    );
    let y0 = w.nodes[0].body.position[1];
    w.run_steps(100);
    let f = 1000.0 * 4.0 / 3.0 * std::f64::consts::PI * 9.81e-6;
    let expected = -100.0 * 0.01 * f / sphere_drag(1.0, 1.0);
    let moved = w.nodes[0].body.position[1] - y0;
    assert!(((moved - expected) / expected).abs() < 1e-9, "{moved} vs {expected}");
}

/// A stretched spine relaxes geometrically with factor 1 - 2 k dt / gamma_par
/// and never overshoots.
#[test]
fn spine_relaxes_without_overshoot() {
    let mut w = updated(
        r#"{"viscosity": 1.0, "temperature": 0}"#,
        r#""constants": {"TIME_STEP": 0.001},
           "forces": [{"type": "interactions"}],
           "species": [{"name": "rod", "morphology": {"type": "bacillus", "length": 2.0, "radius": 0.5}}],
           "cells": [{"species": "rod", "position": [0, 0, 0]}]"#,
    );
    let (n0, n1) = (w.agents[0].nodes[0] as usize, w.agents[0].nodes[1] as usize);
    w.nodes[n1].body.position[0] += 0.01;
    let spine = |w: &World| (w.nodes[n1].body.position[0] - w.nodes[n0].body.position[0]).abs();
    let mut lengths = vec![spine(&w)];
    for _ in 0..40 {
        w.run_steps(1);
        lengths.push(spine(&w));
    }
    let k = w.constants.get("INTERNAL_SPRING_CONSTANT");
    let (g_par, _) = rod_cap_drag(1.0, 0.5, 2.0);
    let factor = 1.0 - 2.0 * k * 0.001 / g_par;
    assert!(factor > 0.0 && factor < 1.0);
    for i in 0..30 {
        let d0 = lengths[i] - lengths[i + 1];
        let d1 = lengths[i + 1] - lengths[i + 2];
        assert!(d0 > 0.0 && d1 > 0.0, "overshoot at step {i}");
        assert!((d1 / d0 - factor).abs() < 2e-3, "ratio {} vs {factor}", d1 / d0);
    }
}

/// A rod sinks (buoyant weight along -y) faster when it points along y than
/// when it lies across: the ratio of speeds is gamma_perp / gamma_par.
#[test]
fn rod_moves_more_easily_along_its_axis() {
    let run = |orient: &str| {
        let mut w = updated(
            r#"{"viscosity": 1.0, "temperature": 0, "delta_rho": 1000}"#,
            &format!(
                r#""constants": {{"TIME_STEP": 0.001}},
                   "forces": [{{"type": "interactions"}}],
                   "species": [{{"name": "rod", "morphology": {{"type": "bacillus", "length": 2.0, "radius": 0.5}}}}],
                   "cells": [{{"species": "rod", "position": [0, 0, 0], "orientation": {orient}}}]"#
            ),
        );
        let y0 = w.nodes[0].body.position[1] + w.nodes[1].body.position[1];
        w.run_steps(10);
        (y0 - w.nodes[0].body.position[1] - w.nodes[1].body.position[1]) / 2.0
    };
    let along = run("[0, 1, 0]");
    let across = run("[1, 0, 0]");
    let (g_par, g_perp) = rod_cap_drag(1.0, 0.5, 2.0);
    assert!(along > 0.0 && across > 0.0);
    assert!(((along / across) / (g_perp / g_par) - 1.0).abs() < 1e-9, "{along} {across}");
}

/// Free spheres diffuse at D = kT / (6 pi eta r): doubling r halves D.
#[test]
fn spheres_diffuse_by_stokes_einstein() {
    let (eta, dt, steps, n) = (0.01, 0.01, 200, 4000);
    for r in [0.5, 1.0, 2.0] {
        let mut w = updated(
            &format!(r#"{{"viscosity": {eta}, "temperature": 298.15}}"#),
            &format!(
                r#""constants": {{"TIME_STEP": {dt}}},
                   "species": [{{"name": "s", "morphology": {{"type": "coccus", "radius": {r}}}}}],
                   "populations": [{{"species": "s", "count": {n}, "area": {{"min": [-80,-80,-80], "max": [80,80,80]}}}}]"#
            ),
        );
        let p0: Vec<[f64; 3]> = w.nodes.iter().map(|x| x.body.position).collect();
        w.run_steps(steps);
        let msd: f64 = w
            .nodes
            .iter()
            .zip(&p0)
            .map(|(x, p)| {
                let d = simbiotics_core::vec3::sub(x.body.position, *p);
                simbiotics_core::vec3::dot(d, d)
            })
            .sum::<f64>()
            / n as f64;
        let d = msd / (6.0 * steps as f64 * dt);
        let predicted = kt(298.15) / sphere_drag(eta, r);
        // relative s.e. ~ sqrt(2/(3n)) = 1.3 %
        assert!((d / predicted - 1.0).abs() < 0.05, "r = {r}: D = {d}, predicted {predicted}");
    }
}

#[test]
fn thermal_noise_does_not_depend_on_thread_count() {
    let run = |threads: usize| {
        let mut w = world_from_json(&format!(
            r#"{{"domain": {{"size": 40}}, "seed": 9, "mode": "updated", "threads": {threads},
                "dynamics": {{"viscosity": 0.75}},
                "constants": {{"TIME_STEP": 0.01}},
                "forces": [{{"type": "interactions"}}, {{"type": "collisions_complete"}}],
                "species": [{{"name": "rod", "morphology": {{"type": "bacillus", "length": 2.0, "radius": 0.4}}}}],
                "populations": [{{"species": "rod", "count": 200}}]}}"#
        ))
        .unwrap();
        w.run_steps(200);
        w.nodes.iter().map(|x| x.body.position).collect::<Vec<_>>()
    };
    assert_eq!(run(1), run(4));
}

#[test]
fn no_thermal_motion_off_the_plane_in_2d() {
    let mut w = world_from_json(
        r#"{"domain": {"size": 40}, "seed": 2, "mode": "updated",
            "physics": {"dimensions": 2, "axis": "z", "plane": 0},
            "dynamics": {"viscosity": 0.01},
            "constants": {"TIME_STEP": 0.01},
            "species": [{"name": "s", "morphology": {"type": "coccus", "radius": 0.5}}],
            "populations": [{"species": "s", "count": 50}]}"#,
    )
    .unwrap();
    w.run_steps(100);
    assert!(w.nodes.iter().all(|x| x.body.position[2] == 0.0));
}

#[test]
fn unstable_time_step_is_refused_with_the_limit() {
    let model = |eta: f64, dt: f64| {
        format!(
            r#"{{"domain": {{"size": 40}}, "mode": "updated",
                "dynamics": {{"viscosity": {eta}}},
                "constants": {{"TIME_STEP": {dt}}},
                "forces": [{{"type": "interactions"}}],
                "species": [{{"name": "rod", "morphology": {{"type": "bacillus", "length": 2.0, "radius": 0.4}}}}]}}"#
        )
    };
    let e = err(&model(1e-3, 0.05));
    assert!(e.contains("TIME_STEP <") && e.contains("INTERNAL_SPRING_CONSTANT"), "{e}");
    assert!(e.contains("3.34e-5"), "{e}");
    assert!(world_from_json(&model(0.75, 0.02)).is_ok());
}

/// collisions_complete between spheres uses COLLISION_SPRING_CONSTANT, so
/// the stability check must see it even when the force's own k is small.
#[test]
fn stability_check_sees_the_sphere_contact_spring() {
    let model = |c: f64| {
        format!(
            r#"{{"domain": {{"size": 40}}, "mode": "updated",
                "dynamics": {{"viscosity": 0.0064}},
                "constants": {{"TIME_STEP": 0.02, "COLLISION_SPRING_CONSTANT": {c}}},
                "forces": [{{"type": "collisions_complete", "k": 2}}],
                "species": [{{"name": "s", "morphology": {{"type": "coccus", "radius": 0.5}}}}]}}"#
        )
    };
    // gamma = 6 pi 0.0064 0.5 = 0.060: k = 2 alone allows dt < 0.030,
    // the sphere contact spring 75 needs dt < 8e-4
    let e = err(&model(75.0));
    assert!(e.contains("COLLISION_SPRING_CONSTANT"), "{e}");
    assert!(world_from_json(&model(2.0)).is_ok());
}

// ------------------------------------------------------------ capsule volume

const ROD: &str = r#""constants": {"INITIAL_VOLUME_VARIATION": 0},
    "forces": [{"type": "interactions"}],
    "species": [{"name": "rod", "morphology": {"type": "bacillus", "length": 2.0, "radius": 0.4}}],
    "cells": [{"species": "rod", "position": [0, 0, 0], "orientation": [1, 0, 0]}]"#;

/// Updated mode: a rod's volume is the true capsule pi r^2 (L + 4 r / 3),
/// in its mass, and in the buoyant weight (both caps together carry it).
#[test]
fn updated_rod_has_true_capsule_volume() {
    let mut w = updated(r#"{"viscosity": 1.0, "temperature": 0, "delta_rho": 1000}"#, ROD);
    let rod = w.agents[0].rod.unwrap();
    let v = std::f64::consts::PI * 0.16 * (2.0 + 4.0 / 3.0 * 0.4);
    assert!((rod.volume() - v).abs() < 1e-12, "{} vs {v}", rod.volume());
    assert!((rod.mass - v).abs() < 1e-12);
    // the rod lies across y, so both caps sink at W/2 / gamma_perp
    let y0 = w.nodes[0].body.position[1];
    w.run_steps(1);
    let dt = w.constants.get("TIME_STEP");
    let (_, g_perp) = rod_cap_drag(1.0, 0.4, 2.0);
    let weight = 1000.0 * v * 9.81e-6; // delta_rho V g, pN
    let expect = weight / 2.0 / g_perp * dt;
    let got = y0 - w.nodes[0].body.position[1];
    assert!((got / expect - 1.0).abs() < 1e-9, "{got} vs {expect}");
}

/// Base mode keeps Java's (4/3) == 1: pi r^2 (L + r).
#[test]
fn base_rod_keeps_java_volume() {
    let w = world_from_json(&format!(r#"{{"domain": {{"size": 50}}, "mode": "base", {ROD}}}"#)).unwrap();
    let rod = w.agents[0].rod.unwrap();
    let v = std::f64::consts::PI * 0.16 * (2.0 + 0.4);
    assert!((rod.volume() - v).abs() < 1e-12);
}

#[test]
fn updated_refuses_java_volume_factor() {
    let e = err(r#"{"domain": {"size": 20}, "mode": "updated",
        "dynamics": {"viscosity": 1.0}, "constants": {"PORT_SPHERE_MASS_PREFACTOR": 1}}"#);
    assert!(e.contains("PORT_SPHERE_MASS_PREFACTOR"), "{e}");
}
