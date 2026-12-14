//! Port of `simbiotics.core.engine.Constants`.
//!
//! Java keeps a process-global `HashT<String, Double>` that models mutate in
//! `build()` (e.g. `Constants.defineConstant("TIME_STEP", 0.1)`). Here the
//! table is owned by each `World`, so two worlds in one process (two Vivarium
//! processes in one composite) never interfere.
//!
//! Base units (from `utils.tools.Units.loadDefault`): length um, mass ug,
//! time second.

use std::collections::BTreeMap;

#[derive(Clone, Debug)]
pub struct Constants {
    map: BTreeMap<String, f64>,
}

/// Every default from `Constants.loadDefault()`, verbatim.
pub const DEFAULTS: &[(&str, f64)] = &[
    ("TIME_STEP", 0.01),
    ("COLLISION_ELASTICITY", 1.0),
    ("SPRING_OFFSET", 0.1),
    ("SPRING_EXTENSION", 0.5),
    ("DIVISION_OFFSET", 0.1),
    ("PIXELS_PER_MICRON", 1.0),
    ("COLLISION_SPRING_CONSTANT", 75.0),
    ("INTERNAL_SPRING_CONSTANT", 200.0),
    ("EPS_TO_CELL_SPRING_CONSTANT", 20.0),
    ("EPS_TO_EPS_SPRING_CONSTANT", 25.0),
    ("ADHESION_SPRING_CONSTANT", 0.1),
    ("NON_SPECIFIC_SCALE_CONSTANT", 5.0),
    ("NON_SPECIFIC_SPRING_CONSTANT", 1.0),
    ("DEFAULT_RANGE_FACTOR", 2.0),
    ("DEFAULT_THRESHOLD_FACTOR", 1.2),
    ("FLAGELLAR_FORCE_CONSTANT", 5.0),
    ("SURFACE_BOND_CONSTANT", 20.0),
    ("P_END_RUN", 0.25),
    ("P_END_TUMBLE", 0.35),
    ("P_CONJUGATION", 0.5),
    ("BOND_CELL_SPRING_CONSTANT", 30.0),
    ("BOND_CELL_LENGTH_RESTING", 20.0),
    ("BOND_CELL_LENGTH_BREAKING", 100.0),
    ("BOND_SURFACE_SPRING_CONSTANT", 10.0),
    ("BOND_SURFACE_LENGTH_RESTING", 16.0),
    ("BOND_SURFACE_LENGTH_BREAKING", 100.0),
    ("SPHERE_DEFAULT_DIAMETER", 1.0),
    ("SPHERE_DEFAULT_MASS", 1.0),
    ("EPS_DEFAULT_DIAMETER", 1.0),
    ("SOLUTE_DEFAULT_DIAMETER", 0.5),
    ("GROWTH_RATE", 25.0),
    ("DEFAULT_GROWTH_DEVIATION", 0.2),
    ("INITIAL_VOLUME_VARIATION", 0.2),
    ("DEFAULT_INTERACTION_RATE", 50.0),
    ("SPACE_BETWEEN_CELLS", 1.0),
    ("SPAWN_BOUNDARY_MARGIN", 1.0),
];

impl Default for Constants {
    fn default() -> Self {
        let mut map = BTreeMap::new();
        for (k, v) in DEFAULTS {
            map.insert((*k).to_string(), *v);
        }
        Constants { map }
    }
}

impl Constants {
    /// `Constants.get(name)`. Panics on an unknown name.
    ///
    /// This is NOT reachable from user input: every door into the table
    /// (`spec::build`, the Python `define_constant`) checks the name against
    /// `keys::known_constant` first, and every name the engine reads is in
    /// `DEFAULTS` or `keys::CONSTANTS_EXTRA`, which
    /// `tests/keys.rs::every_constant_the_engine_reads_is_known` pins. A panic
    /// here therefore means an engine bug, not a bad model.
    pub fn get(&self, name: &str) -> f64 {
        *self
            .map
            .get(name)
            .unwrap_or_else(|| panic!("unknown Simbiotics constant: {name}"))
    }
    pub fn try_get(&self, name: &str) -> Option<f64> {
        self.map.get(name).copied()
    }
    /// `Constants.defineConstant(name, value)`.
    pub fn define(&mut self, name: &str, value: f64) {
        self.map.insert(name.to_string(), value);
    }
    pub fn time_step(&self) -> f64 {
        self.get("TIME_STEP")
    }
    pub fn iter(&self) -> impl Iterator<Item = (&String, &f64)> {
        self.map.iter()
    }
}
