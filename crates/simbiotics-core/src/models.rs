//! Java Simbiotics ships ~450 model classes (`library/models/**`). Each is a
//! `build()` method calling the same dozen `define*` functions with different
//! numbers. In the port a model is *data*: a function that configures a
//! `World` (here) or, from Python, a spec dict / composite YAML.
//!
//! This file holds the 21 Figure 9 stress tests,
//! `library/models/stresstests/beta/both/BETA_both_x{X}_c{C}.java`.

use crate::behaviour::Species;
use crate::forces::Force;
use crate::world::World;

/// (X um, C cells) for the 21 `BETA_both` models, grouped by Figure 9 panel.
pub const FIG9_PANEL_A: &[(f64, usize)] = &[
    (2500.0, 3907),
    (3750.0, 13186),
    (5000.0, 31250),
    (6250.0, 61035),
    (7500.0, 74074),
    (8750.0, 117627),
    (10000.0, 250000),
];
pub const FIG9_PANEL_B: &[(f64, usize)] = &[
    (2500.0, 7813),
    (3750.0, 26372),
    (5000.0, 62500),
    (6250.0, 122070),
    (7500.0, 148148),
    (8750.0, 235254),
    (10000.0, 500000),
];
pub const FIG9_PANEL_C: &[(f64, usize)] = &[
    (2500.0, 15625),
    (3750.0, 52744),
    (5000.0, 125000),
    (6250.0, 244140),
    (7500.0, 296296),
    (8750.0, 470508),
    (10000.0, 1000000),
];

/// `BETA_both_x{X}_c{C}.build()`, line by line:
/// ```java
/// Constants.defineConstant("TIME_STEP", 0.1);
/// Constants.defineConstant("SPACE_BETWEEN_CELLS", 0.5);
/// defineWorldSize(x, x, x);
/// definePhysics(new StandardPhysics(new Collisions(), new Brownian(2.4), new Friction(2)));
/// defineDiffusion(new StaticField(0));          // no diffusion
/// defineCollisions(new StandardCollisions());
/// defineCellSpecies(new CellSpecies("species_a", colour, new Sphere(1.0)));
/// definePopulation("species_a", cells);
/// Sampler(60): world_time, simulation_time;     // every 60 s simulated
/// ```
pub fn stress_test(x: f64, cells: usize, seed: u64) -> World {
    let mut w = World::new([x, x, x], seed);
    w.define_constant("TIME_STEP", 0.1);
    w.define_constant("SPACE_BETWEEN_CELLS", 0.5);
    // Java's sphere birth mass, pi r^3 (see `mode::BASE_CONSTANTS`). `World::new`
    // alone does not apply the mode defaults, so a preset built here has to set
    // it to match the same model written as a base-mode spec.
    w.define_constant("PORT_SPHERE_MASS_PREFACTOR", 1.0);
    // Port-only tuning (no effect on results, see World::ensure_grid): these
    // suspensions are very sparse, so a wide Verlet skin keeps neighbour
    // lists tiny while making rebuilds rare.
    w.define_constant("PORT_NEIGHBOUR_SKIN", suspension_skin(x, cells));
    w.add_force(Force::Collisions);
    w.add_force(Force::Brownian { constant: 2.4 });
    w.add_force(Force::Friction { constant: 2.0 });
    let s = w.add_species(Species::sphere("species_a", 1.0));
    w.populate(s, cells);
    w
}

/// Figure 10 rods: `stresstests/StressTest_Planktonic100thouCapsules.build()`:
/// ```java
/// Constants.defineConstant("TIME_STEP", 0.1);
/// Constants.defineConstant("SPAWN_BOUNDARY_MARGIN", 10.0);
/// Constants.defineConstant("SPACE_BETWEEN_CELLS", 3.0);
/// defineWorldSize(1000, 1000, 1000);
/// definePhysics(new StandardPhysics(new CollisionsCapsular(5), new Interactions(),
///                                   new Brownian(1.2), new Friction(2)));
/// BacillusMorphology body = new BacillusMorphology();
/// body.addGeometry(sphere, {0,0,0}, true); body.addGeometry(sphere, {3,0,0});
/// defineCellSpecies(new CellSpecies("species_a", colour, body));
/// definePopulation("species_a", 100000);
/// ```
/// Each rod is two end spheres (Java installs library spheres with the
/// morphology's default radius 0.5, not the `Sphere(1.0)` passed in) whose
/// centres are 3 um apart, aligned along x (Java's random rotation is
/// commented out).
pub fn fig10_rods(x: f64, cells: usize, seed: u64) -> World {
    let mut w = fig10_base(x, seed);
    w.add_force(Force::CapsuleCollisions { max_range: 5.0 });
    w.add_force(Force::Interactions);
    w.add_force(Force::Brownian { constant: 1.2 });
    w.add_force(Force::Friction { constant: 2.0 });
    let mut sp = Species::sphere("species_a", 1.0);
    sp.morphology = crate::morphology::Morphology::Bacillus {
        radius: 0.5,
        ends: [[0.0, 0.0, 0.0], [3.0, 0.0, 0.0]],
    };
    let s = w.add_species(sp);
    w.populate(s, cells);
    w
}

/// Figure 10 spheres: the same suspension (constants, box, Brownian 1.2,
/// friction 2) with unit spheres and ordinary sphere collisions.
pub fn fig10_spheres(x: f64, cells: usize, seed: u64) -> World {
    let mut w = fig10_base(x, seed);
    w.add_force(Force::Collisions);
    w.add_force(Force::Brownian { constant: 1.2 });
    w.add_force(Force::Friction { constant: 2.0 });
    let s = w.add_species(Species::sphere("species_a", 1.0));
    w.populate(s, cells);
    w
}

fn fig10_base(x: f64, seed: u64) -> World {
    let mut w = World::new([x, x, x], seed);
    w.define_constant("TIME_STEP", 0.1);
    w.define_constant("SPAWN_BOUNDARY_MARGIN", 10.0);
    w.define_constant("SPACE_BETWEEN_CELLS", 3.0);
    w.define_constant("INITIAL_VOLUME_VARIATION", 0.2);
    w.define_constant("PORT_NEIGHBOUR_SKIN", suspension_skin(x, 100_000));
    // Java's sphere birth mass, as in `stress_test` above.
    w.define_constant("PORT_SPHERE_MASS_PREFACTOR", 1.0);
    w
}

/// Verlet skin for a dilute suspension of `cells` in a cube of side `x`:
/// half the radius of the sphere that holds one cell on average, clamped to
/// [3, 25] um. Wider skins make neighbour-list rebuilds rarer, and in a
/// dilute suspension the lists stay nearly empty anyway. Results do not
/// depend on the skin (`World::ensure_grid`).
pub fn suspension_skin(x: f64, cells: usize) -> f64 {
    let rho = cells.max(1) as f64 / (x * x * x);
    let r = (3.0 / (4.0 * std::f64::consts::PI * rho)).cbrt();
    (r / 2.0).clamp(3.0, 25.0)
}
