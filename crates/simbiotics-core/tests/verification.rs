//! Ports of Java Simbiotics' own verification models
//! (`simbiotics/verification/{physics,motion,collisions,mitosis}`), each
//! checked against an analytic answer for the *discrete* Simbiotics scheme:
//!
//!   x' = x + dt*v + dt^2*F/m ,   v' = (x' - x)/dt  =>  v' = v + dt*F/m

use simbiotics_core::{Behaviour, BoundaryKind, Force, Species, World};

fn single_cell(forces: Vec<Force>, v0: [f64; 3]) -> World {
    let mut w = World::new([1000.0; 3], 1);
    w.define_constant("TIME_STEP", 0.01);
    for f in forces {
        w.add_force(f);
    }
    let s = w.add_species(Species::sphere("a", 1.0));
    w.spawn_at(s, [0.0, 0.0, 0.0]);
    w.body_mut(0).velocity = v0;
    w.threads = 1;
    w
}

/// VER_ConstantVelocity: no forces -> uniform motion.
#[test]
fn ver_constant_velocity() {
    let mut w = single_cell(vec![], [1.0, -2.0, 0.5]);
    w.run_steps(1000);
    let p = w.body(0).position;
    let t = w.time;
    assert!(
        (p[0] - t).abs() < 1e-9 && (p[1] + 2.0 * t).abs() < 1e-9 && (p[2] - 0.5 * t).abs() < 1e-9
    );
}

/// VER_Friction: v_n = v0 * (1 - k*dt/m)^n exactly.
#[test]
fn ver_friction_geometric_decay() {
    let k = 2.0;
    let mut w = single_cell(vec![Force::Friction { constant: k }], [3.0, 0.0, 0.0]);
    let m = w.body(0).mass;
    let dt = w.dt();
    let n = 200;
    w.run_steps(n);
    let expected = 3.0 * (1.0 - k * dt / m).powi(n as i32);
    assert!((w.body(0).velocity[0] - expected).abs() < 1e-12);
}

/// VER_SingleCellConstantForce: gravity -> v_y = -g*n*dt (force m*g / mass m).
#[test]
fn ver_constant_force() {
    let g = 0.5;
    let mut w = single_cell(vec![Force::Gravity { constant: g }], [0.0; 3]);
    w.run_steps(100);
    let vy = w.body_mut(0).velocity[1];
    assert!((vy + g * 100.0 * w.dt()).abs() < 1e-9);
}

/// VER_WallVelocity / VER_SingleCellWall: an elastic solid wall reverses the
/// normal velocity and preserves speed.
#[test]
fn ver_wall_bounce_preserves_speed() {
    let mut w = World::new([10.0; 3], 1);
    w.define_constant("TIME_STEP", 0.01);
    let s = w.add_species(Species::sphere("a", 1.0));
    w.spawn_at(s, [3.0, 0.0, 0.0]);
    w.body_mut(0).velocity = [5.0, 0.0, 0.0];
    w.run_steps(200);
    let v = w.body(0).velocity;
    assert!((v[0].abs() - 5.0).abs() < 1e-9);
    // after 2 s at 5 um/s it has hit the +x wall (at 4.5) and come back
    assert!(v[0] < 0.0 || w.body(0).position[0] < 4.5);
}

/// VER_WallVelocity, inelastic variant: elasticity scales the rebound.
#[test]
fn ver_wall_inelastic() {
    let mut w = World::new([10.0; 3], 1);
    w.define_constant("TIME_STEP", 0.01);
    w.define_constant("COLLISION_ELASTICITY", 0.5);
    let s = w.add_species(Species::sphere("a", 1.0));
    w.spawn_at(s, [4.0, 0.0, 0.0]);
    w.body_mut(0).velocity = [5.0, 0.0, 0.0];
    w.run_steps(20);
    assert!((w.body(0).velocity[0] + 2.5).abs() < 1e-9);
}

/// VER_TwoCellsColliding: head-on collision, no friction. Pair forces are
/// equal and opposite and masses are equal, so momentum is conserved and the
/// cells end up moving apart.
#[test]
fn ver_two_cells_colliding_conserve_momentum() {
    let mut w = World::new([100.0; 3], 1);
    w.define_constant("TIME_STEP", 0.001);
    w.add_force(Force::Collisions);
    let s = w.add_species(Species::sphere("a", 1.0));
    w.spawn_at(s, [-2.0, 0.0, 0.0]);
    w.spawn_at(s, [2.0, 0.0, 0.0]);
    w.body_mut(0).velocity = [1.0, 0.0, 0.0];
    w.body_mut(1).velocity = [-1.0, 0.0, 0.0];
    let p0: f64 = w
        .nodes
        .iter()
        .map(|c| c.body.mass * c.body.velocity[0])
        .sum();
    w.run_steps(6000);
    let p1: f64 = w
        .nodes
        .iter()
        .map(|c| c.body.mass * c.body.velocity[0])
        .sum();
    assert!((p1 - p0).abs() < 1e-9);
    assert!(w.body(0).velocity[0] < 0.0 && w.body(1).velocity[0] > 0.0);
    assert!(w.body(1).position[0] - w.body(0).position[0] > 1.0);
}

/// VER_MotionEnergy / MSD: Brownian(B) + Friction(k). For this scheme the
/// long-time mean squared displacement is MSD(t) = (B^2 / k^2) * t in 3D
/// (independent of dt and of the cell mass), i.e. D = B^2 / (6 k^2).
#[test]
fn ver_brownian_msd_matches_theory() {
    let (b, k) = (2.4, 2.0);
    let mut w = World::new([2000.0; 3], 11);
    w.define_constant("TIME_STEP", 0.1);
    w.add_force(Force::Brownian { constant: b });
    w.add_force(Force::Friction { constant: k });
    let s = w.add_species(Species::sphere("a", 1.0));
    let n = 4000;
    for i in 0..n {
        // non-interacting (no Collisions force), all start at the origin-ish
        w.spawn_at(s, [0.0, 0.0, (i % 7) as f64]);
    }
    let start: Vec<[f64; 3]> = w.nodes.iter().map(|c| c.body.position).collect();
    let t = 200.0;
    w.run_until(t);
    let msd: f64 = w
        .nodes
        .iter()
        .zip(&start)
        .map(|(c, p0)| {
            let d = [
                c.body.position[0] - p0[0],
                c.body.position[1] - p0[1],
                c.body.position[2] - p0[2],
            ];
            d[0] * d[0] + d[1] * d[1] + d[2] * d[2]
        })
        .sum::<f64>()
        / n as f64;
    let theory = b * b / (k * k) * t; // 288 um^2
    let rel = (msd - theory).abs() / theory;
    assert!(
        rel < 0.06,
        "MSD {msd:.1} vs theory {theory:.1} (rel err {rel:.3})"
    );
}

/// VER_MitosisCells: constant growth + mitosis. A cell born at diameter d
/// divides at volume 2*V(d); with growth rate g the first division happens
/// at about t = (2V - m0)/g (density 1, so mass == volume after the first
/// growth step re-derives the diameter from mass).
#[test]
fn ver_mitosis_first_division_time() {
    let mut w = World::new([200.0; 3], 3);
    w.define_constant("TIME_STEP", 0.1);
    let mut sp = Species::sphere("a", 1.0);
    let g = 0.01;
    sp.behaviours = vec![Behaviour::constant_growth(g, 0.0), Behaviour::mitosis()];
    let s = w.add_species(sp);
    w.spawn_at(s, [0.0; 3]);
    let m0 = w.body(0).mass;
    let v_birth = std::f64::consts::PI / 6.0; // volume of a 1 um sphere
    let expected = (2.0 * v_birth - m0) / g;
    let dt = w.dt();
    while w.population() == 1 && w.time < 2.0 * expected {
        w.step();
    }
    assert_eq!(w.population(), 2);
    assert!(
        (w.time - expected).abs() <= 2.0 * dt + 1e-9,
        "divided at {} expected {}",
        w.time,
        expected
    );
    let total: f64 = w.nodes.iter().map(|c| c.body.mass).sum();
    assert!(
        (total - (m0 + g * (w.time - dt))).abs() < 1e-6 || (total - (m0 + g * w.time)).abs() < 1e-6
    );
}

/// Periodic boundaries keep every cell inside and conserve the population.
#[test]
fn cyclical_box_wraps_cells() {
    let mut w = World::new([20.0; 3], 5);
    for a in 0..3 {
        w.set_boundary(a, 0, BoundaryKind::Cyclical);
        w.set_boundary(a, 1, BoundaryKind::Cyclical);
    }
    w.define_constant("TIME_STEP", 0.1);
    w.add_force(Force::Collisions);
    w.add_force(Force::Brownian { constant: 2.4 });
    w.add_force(Force::Friction { constant: 2.0 });
    let s = w.add_species(Species::sphere("a", 1.0));
    w.populate(s, 300);
    w.run_steps(500);
    assert_eq!(w.population(), 300);
    for c in &w.nodes {
        assert!(w.bounds.contains(c.body.position));
    }
}
