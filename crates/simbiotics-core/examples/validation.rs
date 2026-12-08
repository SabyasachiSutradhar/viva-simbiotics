//! Validation suite for the methods paper (docs/Method).
//!
//! Each case runs the engine and writes a CSV next to the analytic answer,
//! so `docs/Method/scripts/plot_validation.py` can draw the figures:
//!
//!   cargo run -p simbiotics-core --release --example validation -- <out_dir>

use simbiotics_core::spec::world_from_json;
use simbiotics_core::{BondKind, Force, Species, World};
use std::fmt::Write as _;
use std::fs;
use std::path::Path;

fn save(dir: &Path, name: &str, header: &str, rows: &str) {
    fs::write(dir.join(name), format!("{header}\n{rows}")).unwrap();
    println!("wrote {name}");
}

fn single(forces: Vec<Force>, v0: [f64; 3], dt: f64) -> World {
    let mut w = World::new([1000.0; 3], 1);
    w.define_constant("TIME_STEP", dt);
    for f in forces {
        w.add_force(f);
    }
    let s = w.add_species(Species::sphere("a", 1.0));
    w.spawn_at(s, [0.0; 3]);
    w.body_mut(0).velocity = v0;
    w.threads = 1;
    w
}

/// 1. Friction: v_n = v0 (1 - k dt / m)^n (scheme) vs v0 exp(-k t / m).
fn friction(dir: &Path) {
    let k = 2.0;
    let mut out = String::new();
    for dt in [0.01, 0.1] {
        let mut w = single(vec![Force::Friction { constant: k }], [1.0, 0.0, 0.0], dt);
        let m = w.body(0).mass;
        for n in 0..=((2.0 / dt) as usize) {
            let t = n as f64 * dt;
            let v = w.body(0).velocity[0];
            let scheme = (1.0 - k * dt / m).powi(n as i32);
            let exact = (-k * t / m).exp();
            writeln!(out, "{dt},{t},{v},{scheme},{exact},{m}").unwrap();
            w.step();
        }
    }
    save(dir, "friction.csv", "dt,t,v_sim,v_scheme,v_continuum,mass", &out);
}

/// 2. Constant force + friction: terminal velocity m g / k.
fn terminal(dir: &Path) {
    let (k, g, dt) = (2.0, 1.0, 0.01);
    let mut w = single(
        vec![Force::Gravity { constant: g }, Force::Friction { constant: k }],
        [0.0; 3],
        dt,
    );
    let m = w.body(0).mass;
    let mut out = String::new();
    for n in 0..=300 {
        let t = n as f64 * dt;
        let v = -w.body(0).velocity[1];
        let exact = m * g / k * (1.0 - (-k * t / m).exp());
        writeln!(out, "{t},{v},{exact},{}", m * g / k).unwrap();
        w.step();
    }
    save(dir, "terminal.csv", "t,v_sim,v_continuum,v_terminal", &out);
}

/// 3. Brownian + friction: MSD(t) -> (B/k)^2 t in 3D.
fn brownian(dir: &Path) {
    let (b, k, dt) = (2.4, 2.0, 0.1);
    let mut w = World::new([4000.0; 3], 11);
    w.define_constant("TIME_STEP", dt);
    w.add_force(Force::Brownian { constant: b });
    w.add_force(Force::Friction { constant: k });
    let s = w.add_species(Species::sphere("a", 1.0));
    for i in 0..4000 {
        w.spawn_at(s, [0.0, 0.0, (i % 11) as f64]);
    }
    w.threads = 2;
    let p0: Vec<[f64; 3]> = w.nodes.iter().map(|c| c.body.position).collect();
    let mut out = String::new();
    let mut t_next = 0.0;
    while w.time <= 200.0 + 1e-9 {
        if w.time >= t_next - 1e-9 {
            let msd: f64 = w
                .nodes
                .iter()
                .zip(&p0)
                .map(|(c, q)| {
                    let d = [c.body.position[0] - q[0], c.body.position[1] - q[1], c.body.position[2] - q[2]];
                    d[0] * d[0] + d[1] * d[1] + d[2] * d[2]
                })
                .sum::<f64>()
                / w.nodes.len() as f64;
            writeln!(out, "{},{msd},{}", w.time, (b / k) * (b / k) * w.time).unwrap();
            t_next += 2.0;
        }
        w.step();
    }
    save(dir, "brownian_msd.csv", "t,msd_sim,msd_theory", &out);
}

/// 4. Head-on collision of two spheres without friction: momentum and energy.
fn collision(dir: &Path) {
    let mut w = World::new([100.0; 3], 1);
    w.define_constant("TIME_STEP", 0.001);
    w.add_force(Force::Collisions);
    let s = w.add_species(Species::sphere("a", 1.0));
    w.spawn_at(s, [-1.5, 0.0, 0.0]);
    w.spawn_at(s, [1.5, 0.0, 0.0]);
    w.body_mut(0).velocity = [1.0, 0.0, 0.0];
    w.body_mut(1).velocity = [-1.0, 0.0, 0.0];
    w.threads = 1;
    let mut out = String::new();
    for n in 0..=4000 {
        if n % 10 == 0 {
            let (a, c) = (w.body(0).clone(), w.body(1).clone());
            let p = a.mass * a.velocity[0] + c.mass * c.velocity[0];
            let e = 0.5 * a.mass * a.velocity[0].powi(2) + 0.5 * c.mass * c.velocity[0].powi(2);
            let gap = c.position[0] - a.position[0] - 1.0;
            writeln!(out, "{},{},{},{p},{e},{gap}", w.time, a.velocity[0], c.velocity[0]).unwrap();
        }
        w.step();
    }
    save(dir, "collision.csv", "t,v1,v2,momentum,kinetic_energy,surface_gap", &out);
}

/// 5. Solid wall rebound with elasticity e: v_out = -e v_in.
fn wall(dir: &Path) {
    let mut out = String::new();
    for e in [1.0, 0.5] {
        let mut w = World::new([10.0; 3], 1);
        w.define_constant("TIME_STEP", 0.01);
        w.define_constant("COLLISION_ELASTICITY", e);
        let s = w.add_species(Species::sphere("a", 1.0));
        w.spawn_at(s, [2.0, 0.0, 0.0]);
        w.body_mut(0).velocity = [5.0, 0.0, 0.0];
        w.threads = 1;
        for _ in 0..=150 {
            writeln!(out, "{e},{},{},{}", w.time, w.body(0).position[0], w.body(0).velocity[0]).unwrap();
            w.step();
        }
    }
    save(dir, "wall.csv", "elasticity,t,x,vx", &out);
}

/// 6. Rod spine stability: survival vs rod length; predicted limit
/// k dt^2 / m_half = 2.
fn rod_stability(dir: &Path) {
    let mut out = String::new();
    let (k, r) = (200.0, 0.5);
    for dt in [0.1, 0.05] {
        let mut l = 1.0;
        while l <= 3.6 + 1e-9 {
            // world built by hand (the spec loader refuses unstable rods)
            let mut w = World::new([60.0; 3], 3);
            w.define_constant("TIME_STEP", dt);
            w.define_constant("SPACE_BETWEEN_CELLS", 1.0);
            w.add_force(Force::Interactions);
            w.add_force(Force::Brownian { constant: 1.0 });
            w.add_force(Force::Friction { constant: 2.0 });
            let mut sp = Species::sphere("rod", 1.0);
            sp.morphology = simbiotics_core::Morphology::Bacillus {
                radius: r,
                ends: [[0.0, 0.0, 0.0], [l, 0.0, 0.0]],
            };
            let s = w.add_species(sp);
            w.populate(s, 200);
            w.threads = 2;
            w.run_until(30.0);
            let half = std::f64::consts::PI * r * r * (l + w.mass_prefactor() * r) / 2.0;
            let gamma = 2.0;
            writeln!(
                out,
                "{dt},{l},{},{},{}",
                w.agents.len() as f64 / 200.0,
                k * dt * dt / half,
                (k * dt * dt + gamma * dt) / half
            )
            .unwrap();
            l += 0.1;
        }
    }
    save(dir, "rod_stability.csv", "dt,cap_gap_um,fraction_intact,spring_only_number,stability_number", &out);
}

/// 7. Diffusion of a point release: per-axis variance grows as 2 D t.
fn diffusion(dir: &Path) {
    let d = 2.0;
    let mut w = world_from_json(&format!(
        r#"{{"domain": {{"size": 64}}, "constants": {{"TIME_STEP": 0.05}},
            "chemicals": [{{"name": "X", "diffusion": {d}, "degradation": 0}}],
            "diffusion": {{"type": "standard", "depth": 6}},
            "initial_chemicals": [{{"chemical": "X", "quantity": 1000, "position": [0.5, 0.5, 0.5]}}]}}"#
    ))
    .unwrap();
    let mut out = String::new();
    let mut t_next = 0.0;
    while w.time <= 60.0 + 1e-9 {
        if w.time >= t_next - 1e-9 {
            let f = w.field.as_ref().unwrap();
            let (mut tot, mut m1, mut m2) = (0.0, 0.0, 0.0);
            for v in 0..f.n_voxels() {
                let q = f.quantity[0][v];
                let c = f.centre(v);
                tot += q;
                m1 += q * c[0];
                m2 += q * c[0] * c[0];
            }
            let var = m2 / tot - (m1 / tot).powi(2);
            writeln!(out, "{},{var},{},{tot}", w.time, 2.0 * d * w.time).unwrap();
            t_next += 2.0;
        }
        w.step();
    }
    save(dir, "diffusion.csv", "t,variance_x,two_D_t,total_quantity", &out);
}

/// 8. Growth and division: a sphere divides when its volume reaches twice its
/// birth volume V_b. Mass = density x volume after the first growth step, so
/// with constant growth G the cycle is T = rho V_b / G. Java's initial mass is
/// pi r^3 (not 4/3 pi r^3), so the first cycle is (2 rho V_b - pi r^3) / G.
fn growth(dir: &Path) {
    let g = 0.002;
    let mut w = world_from_json(&format!(
        r#"{{"domain": {{"size": 400}}, "seed": 5, "constants": {{"TIME_STEP": 0.1, "DIVISION_OFFSET": 0.0}},
            "forces": [{{"type": "friction", "constant": 2.0}}],
            "species": [{{"name": "a", "diameter": 1.0, "behaviours": [
                {{"type": "constant_growth", "growth_rate": {g}, "deviation": 0}}, {{"type": "mitosis"}}]}}],
            "populations": [{{"species": "a", "count": 50}}]}}"#
    ))
    .unwrap();
    let m_init = w.nodes[0].body.mass; // pi r^3
    let v_birth = simbiotics_core::geometry::volume_of_sphere(0.5);
    let t1 = (2.0 * v_birth - m_init) / g;
    let cycle = v_birth / g;
    let mut out = String::new();
    let mut t_next = 0.0;
    while w.time <= 1200.0 + 1e-9 {
        if w.time >= t_next - 1e-9 {
            let k = if w.time < t1 { 0.0 } else { 1.0 + ((w.time - t1) / cycle).floor() };
            let predicted = 50.0 * 2f64.powf(k);
            writeln!(out, "{},{},{predicted},{t1},{cycle}", w.time, w.agents.len()).unwrap();
            t_next += 5.0;
        }
        w.step();
    }
    save(dir, "growth.csv", "t,cells,predicted_cells,first_division_s,cycle_s", &out);
}

/// 9. Random death: survivors N0 exp(-r t).
fn death(dir: &Path) {
    let r = 0.01;
    let mut w = world_from_json(&format!(
        r#"{{"domain": {{"size": 400}}, "seed": 2, "constants": {{"TIME_STEP": 0.1}},
            "forces": [{{"type": "friction", "constant": 2.0}}],
            "species": [{{"name": "a", "diameter": 1.0, "behaviours": [{{"type": "random_death", "rate": {r}}}]}}],
            "populations": [{{"species": "a", "count": 5000}}]}}"#
    ))
    .unwrap();
    let mut out = String::new();
    let mut t_next = 0.0;
    while w.time <= 300.0 + 1e-9 {
        if w.time >= t_next - 1e-9 {
            writeln!(out, "{},{},{}", w.time, w.agents.len(), 5000.0 * (-r * w.time).exp()).unwrap();
            t_next += 5.0;
        }
        w.step();
    }
    save(dir, "death.csv", "t,survivors,predicted", &out);
}

/// 10. Surface binding kinetics: cells resting on a sticky floor bind with
/// probability P dt per step: unbound fraction (1 - P dt)^n ~ exp(-P t).
fn binding(dir: &Path) {
    let mut out = String::new();
    for p in [0.2, 1.0] {
        let mut w = world_from_json(&format!(
            r#"{{"domain": {{"size": [60, 4, 60]}}, "seed": 7, "constants": {{"TIME_STEP": 0.01}},
                "surfaces": {{"y": {{"min": "glass"}}}},
                "forces": [{{"type": "interactions"}}, {{"type": "gravity", "constant": 50.0}}, {{"type": "friction", "constant": 2.0}}],
                "interaction_mechanisms": [{{"mechanism_id": "m", "spring_constant": 50, "rate": {p}}}],
                "interactions": [{{"interaction_id": "s", "partner_a": "ad", "partner_b": "glass", "mechanism_id": "m"}}],
                "species": [{{"name": "c", "diameter": 1.0, "behaviours": [{{"type": "cell_adhesion", "sites": [{{"site_id": "ad"}}], "max_surface_bonds": 1}}]}}],
                "cells": {}}}"#,
            {
                // 400 cells on a 20 x 20 lattice, already resting on the floor
                let mut v = Vec::new();
                for i in 0..20 {
                    for j in 0..20 {
                        v.push(format!(
                            r#"{{"species": "c", "position": [{}, -1.5, {}]}}"#,
                            -28.5 + 3.0 * i as f64,
                            -28.5 + 3.0 * j as f64
                        ));
                    }
                }
                format!("[{}]", v.join(","))
            }
        ))
        .unwrap();
        let mut t_next = 0.0;
        while w.time <= 10.0 + 1e-9 {
            if w.time >= t_next - 1e-9 {
                let bound = w.bonds.iter().filter(|b| b.kind == BondKind::CellSurface).count();
                writeln!(out, "{p},{},{},{}", w.time, 1.0 - bound as f64 / 400.0, (-p * w.time).exp()).unwrap();
                t_next += 0.25;
            }
            w.step();
        }
    }
    save(dir, "binding.csv", "rate,t,unbound_fraction,exp_minus_Pt", &out);
}

/// 11. species_pairs: like-attracts / unlike-repels vs no pair force.
fn sorting(dir: &Path) {
    let mut out = String::new();
    for s in [0.0, 5.0] {
        let mut w = world_from_json(&format!(
            r#"{{"domain": {{"size": 40}}, "seed": 1, "threads": 2, "constants": {{"TIME_STEP": 0.01}},
                "forces": [{{"type": "collisions"}},
                           {{"type": "species_pairs", "range": 2.0, "pairs": [
                               {{"a": "a", "b": "a", "strength": {s}}}, {{"a": "b", "b": "b", "strength": {s}}},
                               {{"a": "a", "b": "b", "strength": {}}}]}},
                           {{"type": "brownian", "constant": 2.4}}, {{"type": "friction", "constant": 2.0}}],
                "species": [{{"name": "a", "diameter": 1.0}}, {{"name": "b", "diameter": 1.0}}],
                "populations": [{{"species": "a", "count": 300}}, {{"species": "b", "count": 300}}]}}"#,
            -s
        ))
        .unwrap();
        let mut t_next = 0.0;
        while w.time <= 120.0 + 1e-9 {
            if w.time >= t_next - 1e-9 {
                // touching pairs (centres closer than 1.3 um) by kind
                let (mut like, mut unlike) = (0usize, 0usize);
                for i in 0..w.nodes.len() {
                    for j in (i + 1)..w.nodes.len() {
                        let (a, b) = (&w.nodes[i], &w.nodes[j]);
                        let d = w.bounds.shortest_vector(a.body.position, b.body.position);
                        if d[0] * d[0] + d[1] * d[1] + d[2] * d[2] < 1.3 * 1.3 {
                            if a.species == b.species {
                                like += 1
                            } else {
                                unlike += 1
                            }
                        }
                    }
                }
                writeln!(out, "{s},{},{like},{unlike}", w.time).unwrap();
                t_next += 4.0;
            }
            w.step();
        }
    }
    save(dir, "sorting.csv", "strength,t,like_contacts,unlike_contacts", &out);
}

fn main() {
    let dir = std::env::args().nth(1).unwrap_or_else(|| "validation_out".into());
    let dir = Path::new(&dir);
    fs::create_dir_all(dir).unwrap();
    friction(dir);
    terminal(dir);
    brownian(dir);
    collision(dir);
    wall(dir);
    rod_stability(dir);
    diffusion(dir);
    growth(dir);
    death(dir);
    binding(dir);
    sorting(dir);
}
