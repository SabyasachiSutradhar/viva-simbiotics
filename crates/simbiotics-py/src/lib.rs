//! Python bindings (pyo3) for simbiotics-core.
//!
//! This is the *only* place Rust meets Python. A `World` is built either
//! from a model description (`World.from_json(text)`: the spec format of
//! `simbiotics_core::spec` or a Simbiotics GUI model) or with the small
//! builder API below, then advanced with `run_until` / `run_steps` (the GIL
//! is released while Rust runs). Readbacks return plain Python lists/tuples
//! so they can go straight into process-bigraph stores.
//!
//! Errors from the Rust side (bad specs, unknown names) are raised as
//! `ValueError`; nothing here panics on user input.

use std::collections::HashMap;

use pyo3::exceptions::PyValueError;
use pyo3::prelude::*;

use ::simbiotics_core::json::Json;
use ::simbiotics_core::{keys, models, spec, AgentKind, BoundaryKind, Force, World as CoreWorld};

fn err(e: impl std::fmt::Display) -> PyErr {
    PyValueError::new_err(e.to_string())
}

fn axis_index(axis: &str) -> PyResult<usize> {
    spec::axis(axis).map_err(err)
}

fn face_index(face: &str) -> PyResult<usize> {
    spec::face(face).map_err(err)
}

type P3 = (f64, f64, f64);

fn p3(v: [f64; 3]) -> P3 {
    (v[0], v[1], v[2])
}

#[pyclass]
pub struct World {
    inner: CoreWorld,
}

impl World {
    fn chem(&self, name: &str) -> PyResult<usize> {
        self.inner.chemical_index(name).ok_or_else(|| err(format!("unknown chemical: {name}")))
    }
    /// Port-extension setters are refused in base mode (Java Simbiotics).
    fn require_updated(&self, what: &str) -> PyResult<()> {
        if self.inner.mode == ::simbiotics_core::Mode::Base {
            return Err(err(format!(
                "mode base: {what} is a port extension, not in Java Simbiotics; use \"mode\": \"updated\""
            )));
        }
        Ok(())
    }
    fn species_idx(&self, name: &str) -> PyResult<usize> {
        self.inner.species_index(name).ok_or_else(|| err(format!("unknown species: {name}")))
    }
    /// Indices of live cells (agents of kind "cell").
    fn cells(&self) -> Vec<usize> {
        (0..self.inner.agents.len()).filter(|&i| self.inner.agents[i].alive && self.inner.agents[i].kind == AgentKind::Cell).collect()
    }
}

#[pymethods]
impl World {
    /// World(size=(x, y, z), seed=0): an empty box centred on the origin
    /// with solid walls.
    #[new]
    #[pyo3(signature = (size, seed=0))]
    fn new(size: P3, seed: u64) -> Self {
        World { inner: CoreWorld::new([size.0, size.1, size.2], seed) }
    }

    /// Build a world from JSON text: a spec (see docs/SPEC.md) or a
    /// Simbiotics GUI model (`examples/models/*.json`).
    #[staticmethod]
    fn from_json(text: &str) -> PyResult<Self> {
        Ok(World { inner: spec::world_from_json(text).map_err(err)? })
    }

    /// Build a world from a Simbiotics GUI model with an explicit diffusion
    /// grid depth (the run config's `node_depth`).
    #[staticmethod]
    #[pyo3(signature = (text, node_depth=3))]
    fn from_simbiotics_model(text: &str, node_depth: u32) -> PyResult<Self> {
        let j = Json::parse(text).map_err(err)?;
        Ok(World { inner: spec::world_from_simbiotics(&j, node_depth).map_err(err)? })
    }

    /// One of the 21 Figure 9 stress-test worlds (`BETA_both_x{X}_c{C}`).
    #[staticmethod]
    #[pyo3(signature = (x, cells, seed=1))]
    fn stress_test(x: f64, cells: usize, seed: u64) -> Self {
        World { inner: models::stress_test(x, cells, seed) }
    }

    /// The Figure 10 suspensions: kind = "spheres" or "rods".
    #[staticmethod]
    #[pyo3(signature = (kind, x, cells, seed=1))]
    fn fig10(kind: &str, x: f64, cells: usize, seed: u64) -> PyResult<Self> {
        let inner = match kind {
            "spheres" => models::fig10_spheres(x, cells, seed),
            "rods" => models::fig10_rods(x, cells, seed),
            other => return Err(err(format!("unknown fig10 kind: {other} (spheres|rods)"))),
        };
        Ok(World { inner })
    }

    // ---- building -------------------------------------------------------

    fn define_constant(&mut self, name: &str, value: f64) -> PyResult<()> {
        // The spec loader refuses a constant the engine never reads; this door
        // into the same table has to refuse it too, or a typo here is inert.
        if !keys::known_constant(name) {
            return Err(err(keys::unknown_constant(name)));
        }
        self.inner.define_constant(name, value);
        Ok(())
    }

    fn constants(&self) -> HashMap<String, f64> {
        self.inner.constants.iter().map(|(k, v)| (k.clone(), *v)).collect()
    }

    /// set_boundary("x", "min", "solid" | "cyclical" | "inactive" | "friction" | "no_return" | ...)
    fn set_boundary(&mut self, axis: &str, face: &str, kind: &str) -> PyResult<()> {
        let k = BoundaryKind::parse(kind).ok_or_else(|| err(format!("unknown boundary kind: {kind}")))?;
        self.inner.set_boundary(axis_index(axis)?, face_index(face)?, k);
        Ok(())
    }

    /// add_force("collisions"), add_force("brownian", constant=2.4), or any
    /// spec force with its parameters as a JSON object string:
    /// add_force("collisions_nonspecific", params='{"p_adhesion": 1, ...}').
    #[pyo3(signature = (kind, constant=0.0, rate=0.0, params=None))]
    fn add_force(&mut self, kind: &str, constant: f64, rate: f64, params: Option<&str>) -> PyResult<()> {
        let mut j = match params {
            Some(p) => Json::parse(p).map_err(err)?,
            None => Json::parse("{}").unwrap(),
        };
        if let Json::Obj(m) = &mut j {
            m.insert("type".into(), Json::Str(kind.to_string()));
            // `constant` and `rate` are convenience arguments for the force
            // types that read them. Setting them on a type that does not now
            // trips the loader's key check, so only pass them on where they
            // mean something.
            let allowed = keys::force(&kind.to_ascii_lowercase()).unwrap_or(&[]);
            if allowed.contains(&"constant") {
                m.entry("constant".into()).or_insert(Json::Num(constant));
            }
            if allowed.contains(&"rate") {
                m.entry("rate".into()).or_insert(Json::Num(rate));
            }
        }
        self.inner.add_force(spec::force_from_json(&j).map_err(err)?);
        Ok(())
    }

    /// Change the constant of existing forces of `kind` at runtime (the
    /// Vivarium `force_parameters` port). Returns how many changed.
    /// Set the constant_growth rate of one species (or all, species=None)
    /// for living and future cells; returns how many behaviours changed.
    #[pyo3(signature = (rate, species=None))]
    fn set_growth_rate(&mut self, rate: f64, species: Option<&str>) -> PyResult<usize> {
        let idx = match species {
            Some(name) => Some(self.species_idx(name)?),
            None => None,
        };
        Ok(self.inner.set_growth_rate(idx, rate))
    }
    /// Set the constant_growth rate (mass/s) of individual living cells:
    /// `ids` and `rates` are parallel lists. Returns how many changed.
    fn set_cell_growth_rates(&mut self, ids: Vec<u64>, rates: Vec<f64>) -> PyResult<usize> {
        if ids.len() != rates.len() {
            return Err(err("ids and rates must have the same length"));
        }
        Ok(self.inner.set_cell_growth_rates(&ids, &rates))
    }
    /// Set a specific growth rate mu (1/s) on individual living cells: their
    /// constant_growth adds dt * mu * mass per step from now on, and their
    /// daughters inherit mu. Returns how many changed.
    fn set_cell_specific_growth_rates(&mut self, ids: Vec<u64>, mus: Vec<f64>) -> PyResult<usize> {
        self.require_updated("set_cell_specific_growth_rates (specific growth)")?;
        if ids.len() != mus.len() {
            return Err(err("ids and mus must have the same length"));
        }
        Ok(self.inner.set_cell_specific_growth_rates(&ids, &mus))
    }
    /// Set the eps_secretion rate (inert volume/s) of individual living
    /// cells: `ids` and `rates` are parallel lists. The per-cell secretion
    /// cap is lifted so the caller stays in control. Returns how many changed.
    fn set_cell_eps_rates(&mut self, ids: Vec<u64>, rates: Vec<f64>) -> PyResult<usize> {
        self.require_updated("set_cell_eps_rates")?;
        if ids.len() != rates.len() {
            return Err(err("ids and rates must have the same length"));
        }
        Ok(self.inner.set_cell_eps_rates(&ids, &rates))
    }
    /// Set the `cell_adhesion` `local_factor` of individual living cells:
    /// `ids` and `factors` are parallel lists. The factor multiplies that
    /// cell's bonding rate, so it is the hook for stickiness that depends on
    /// something computed outside Simbiotics - local nutrient, starvation,
    /// EPS. Returns how many behaviours changed.
    fn set_cell_adhesion_factors(&mut self, ids: Vec<u64>, factors: Vec<f64>) -> PyResult<usize> {
        if ids.len() != factors.len() {
            return Err(err("ids and factors must have the same length"));
        }
        Ok(self.inner.set_cell_adhesion_factors(&ids, &factors))
    }
    /// Set the EPS amplitude (`eps_level`) of individual living cells, read
    /// by the `eps_adhesion` force: `ids` and `levels` are parallel lists.
    /// Daughters inherit it at division. Returns how many changed.
    fn set_cell_eps_levels(&mut self, ids: Vec<u64>, levels: Vec<f64>) -> PyResult<usize> {
        self.require_updated("set_cell_eps_levels")?;
        if ids.len() != levels.len() {
            return Err(err("ids and levels must have the same length"));
        }
        Ok(self.inner.set_cell_eps_levels(&ids, &levels))
    }
    /// Set the EPS **amount** of individual living cells: the quantity the
    /// `eps_capsule` shell thickness is derived from, through the cell's EPS
    /// per unit of its own surface. Distinct from `set_cell_eps_levels`,
    /// which sets the 0-1 amplitude that `eps_adhesion` and the site-bond
    /// attachment rate read. The amount splits with the mass at division, so
    /// both daughters keep the mother's shell.
    fn set_cell_eps_amounts(&mut self, ids: Vec<u64>, amounts: Vec<f64>) -> PyResult<usize> {
        self.require_updated("set_cell_eps_amounts")?;
        if ids.len() != amounts.len() {
            return Err(err("ids and amounts must have the same length"));
        }
        Ok(self.inner.set_cell_eps_amounts(&ids, &amounts))
    }
    /// Set the EPS **synthesis rate** (amount per second) of individual
    /// living cells. The engine integrates it into each cell's `eps_amount`
    /// every step and splits the accumulated amount with the mass at
    /// division, so a cell that divides between control intervals hands both
    /// daughters the right share without the caller tracking it.
    ///
    /// Distinct from `set_cell_eps_rates`, which drives the `secretor`
    /// behaviour that spawns free EPS particles.
    fn set_cell_eps_synthesis_rates(&mut self, ids: Vec<u64>, rates: Vec<f64>) -> PyResult<usize> {
        self.require_updated("set_cell_eps_synthesis_rates")?;
        if ids.len() != rates.len() {
            return Err(err("ids and rates must have the same length"));
        }
        Ok(self.inner.set_cell_eps_synthesis_rates(&ids, &rates))
    }
    /// The EPS amount of each living cell, in cell order.
    fn cell_eps_amounts(&self) -> Vec<f64> {
        self.inner.cell_eps_amounts()
    }
    /// The derived EPS shell thickness (um) of each living cell, in cell
    /// order. Zero unless the model lists an `eps_capsule` force.
    fn cell_eps_radii(&self) -> Vec<f64> {
        self.inner.cell_eps_radii()
    }
    /// The constant_growth rate (mass/s) of each cell, in cell order.
    fn cell_growth_rates(&self) -> Vec<f64> {
        self.inner.cell_growth_rates()
    }
    /// Set the `secretor` rate of individual living cells for one chemical:
    /// `ids` and `rates` are parallel lists, in quantity per second. Use this
    /// to let a model outside Simbiotics decide how much each cell secretes
    /// (e.g. EPS as a diffusing field). Returns how many changed.
    fn set_cell_secretion_rates(
        &mut self,
        ids: Vec<u64>,
        rates: Vec<f64>,
        chemical: &str,
    ) -> PyResult<usize> {
        if ids.len() != rates.len() {
            return Err(err("ids and rates must have the same length"));
        }
        let c = self.chem(chemical)?;
        Ok(self.inner.set_cell_secretion_rates(&ids, &rates, c))
    }
    /// Number of EPS particles secreted so far and still present.
    fn eps_count(&self) -> usize {
        self.inner.eps_count()
    }
    /// Positions of the EPS particles.
    fn eps_positions(&self) -> Vec<P3> {
        self.inner.eps_positions().into_iter().map(p3).collect()
    }
    /// Divide the cell with this id now; the mother keeps `ratio` of its
    /// volume (default: the usual random ratio). Returns the daughter's id.
    #[pyo3(signature = (cell_id, ratio=None))]
    fn divide_cell(&mut self, cell_id: u64, ratio: Option<f64>) -> PyResult<u64> {
        self.inner
            .divide_cell(cell_id, ratio)
            .ok_or_else(|| err(format!("cell {cell_id} could not divide (dead, or no room)")))
    }
    /// Set the random_death rate (1/s) of one species (or all) for living
    /// and future cells; returns how many behaviours changed.
    #[pyo3(signature = (rate, species=None))]
    fn set_death_rate(&mut self, rate: f64, species: Option<&str>) -> PyResult<usize> {
        let idx = match species {
            Some(name) => Some(self.species_idx(name)?),
            None => None,
        };
        Ok(self.inner.set_death_rate(idx, rate))
    }
    fn set_force_constant(&mut self, kind: &str, value: f64) -> PyResult<usize> {
        let mut n = 0;
        for f in self.inner.forces.iter_mut() {
            if f.id() != kind {
                continue;
            }
            match f {
                Force::Brownian { constant } | Force::Friction { constant } | Force::Gravity { constant } | Force::RandomWalk { constant, .. } => {
                    *constant = value
                }
                Force::StokesLaw { viscosity } => *viscosity = value,
                Force::NonSpecific { spring_constant, .. } | Force::Hertzian { spring_constant, .. } => *spring_constant = value,
                Force::CapsuleCollisions { max_range } => *max_range = value,
                Force::CompleteCollisions { k, .. } => *k = value,
                // Port extension: set every species pair to the same strength,
                // so an EPS/matrix model can tune cohesion at run time.
                Force::SpeciesPairs { pairs, table, .. } => {
                    pairs.iter_mut().for_each(|p| p.2 = value);
                    table.iter_mut().for_each(|t| *t = value);
                }
                Force::ChemicalAdhesion { strength, .. } => *strength = value,
                Force::EpsAdhesion { strength, .. } => *strength = value,
                _ => return Err(err(format!("force {kind} has no constant; set COLLISION_SPRING_CONSTANT etc. instead"))),
            }
            n += 1;
        }
        if n == 0 {
            return Err(err(format!("no force of kind {kind} in this world")));
        }
        Ok(n)
    }

    fn forces(&self) -> Vec<String> {
        self.inner.forces.iter().map(|f| f.id().to_string()).collect()
    }

    /// add_species(name, diameter, density=1.0, growth_rate=None,
    ///             growth_deviation=0.2, mitosis=False, immune_to=[]) -> index
    #[pyo3(signature = (name, diameter, density=1.0, growth_rate=None, growth_deviation=0.2, mitosis=false, immune_to=Vec::new()))]
    fn add_species(
        &mut self,
        name: &str,
        diameter: f64,
        density: f64,
        growth_rate: Option<f64>,
        growth_deviation: f64,
        mitosis: bool,
        immune_to: Vec<String>,
    ) -> PyResult<usize> {
        if self.inner.species_index(name).is_some() {
            return Err(err(format!("species already defined: {name}")));
        }
        let mut s = ::simbiotics_core::Species::sphere(name, diameter);
        s.density = density;
        if let Some(rate) = growth_rate {
            s.behaviours.push(::simbiotics_core::Behaviour::constant_growth(rate, growth_deviation));
        }
        if mitosis {
            s.behaviours.push(::simbiotics_core::Behaviour::mitosis());
        }
        s.immune_to = immune_to;
        Ok(self.inner.add_species(s))
    }

    /// Add a species from a spec JSON object (morphology, behaviours, ...).
    fn add_species_json(&mut self, text: &str) -> PyResult<usize> {
        let j = Json::parse(text).map_err(err)?;
        let s = spec::species_from_spec(&self.inner, &j).map_err(err)?;
        Ok(self.inner.add_species(s))
    }

    fn species_names(&self) -> Vec<String> {
        self.inner.species.iter().map(|s| s.name.clone()).collect()
    }

    fn spawn_at(&mut self, species: &str, position: P3) -> PyResult<u64> {
        let s = self.species_idx(species)?;
        Ok(self.inner.spawn_at(s, [position.0, position.1, position.2]))
    }

    /// Spawn a cell at `position` with a chosen `orientation`.
    ///
    /// For a rod (bacillus) the orientation is its long axis, so this is how a
    /// model lays cells down flat on a surface instead of accepting the random
    /// orientation `spawn_at` gives. The vector need not be normalised.
    /// Returns the new cell's id.
    fn spawn_oriented(&mut self, species: &str, position: P3,
                      orientation: P3) -> PyResult<u64> {
        let s = self.species_idx(species)?;
        let idx = self.inner.spawn_agent_public(
            s,
            [position.0, position.1, position.2],
            Some([orientation.0, orientation.1, orientation.2]),
        );
        Ok(self.inner.agents[idx].id)
    }

    /// The two END-CAP positions of every cell, in cell order.
    ///
    /// A bacillus is two end spheres joined by a spine, and `positions()`
    /// returns only the parent node - one end cap, not the centre - so the
    /// rod's axis and true centre cannot be recovered from it. This returns
    /// (first node, last node) per cell; for a single-node cell both are the
    /// same point, so callers can treat every morphology uniformly.
    fn cell_end_positions(&self) -> Vec<(P3, P3)> {
        self.cells()
            .into_iter()
            .map(|a| {
                let ns = &self.inner.agents[a].nodes;
                let first = self.inner.nodes[ns[0] as usize].body.position;
                let last = self.inner.nodes[ns[ns.len() - 1] as usize].body.position;
                (p3(first), p3(last))
            })
            .collect()
    }

    fn populate(&mut self, species: &str, n: usize) -> PyResult<()> {
        let s = self.species_idx(species)?;
        self.inner.populate(s, n);
        Ok(())
    }

    fn set_threads(&mut self, n: usize) {
        self.inner.threads = n.max(1);
    }

    /// Directory where exporters write CSVs (`export_all`, schedules).
    fn set_output_dir(&mut self, path: &str) {
        self.inner.output_dir = Some(path.into());
    }

    #[pyo3(signature = (chemical, value, position=None))]
    fn set_extracellular_concentration(&mut self, chemical: &str, value: f64, position: Option<P3>) -> PyResult<()> {
        let c = self.chem(chemical)?;
        self.inner.set_extracellular_concentration(c, position.map(|p| [p.0, p.1, p.2]), value);
        Ok(())
    }

    // ---- running ----------------------------------------------------------

    fn step(&mut self) {
        self.inner.step();
    }

    fn run_steps(&mut self, py: Python<'_>, n: u64) {
        py.allow_threads(|| self.inner.run_steps(n));
    }

    /// Advance until world time >= t_end (seconds), or a `save_and_exit`
    /// schedule fires (see `finished`).
    fn run_until(&mut self, py: Python<'_>, t_end: f64) {
        py.allow_threads(|| self.inner.run_until(t_end));
    }

    fn finished(&self) -> bool {
        self.inner.finished
    }

    fn export_all(&mut self) {
        self.inner.export_all();
    }

    /// CSV text of one exporter.
    fn exporter_csv(&self, id: &str) -> PyResult<String> {
        self.inner.exporters.iter().find(|e| e.id == id).map(|e| e.csv()).ok_or_else(|| err(format!("no exporter {id}")))
    }

    fn exporter_ids(&self) -> Vec<String> {
        self.inner.exporters.iter().map(|e| e.id.clone()).collect()
    }

    /// Reading of a measurement device (msd, vac, spectrophotometer, ...).
    fn measure(&mut self, device_id: &str) -> f64 {
        self.inner.measure_device(device_id)
    }

    // ---- readbacks ------------------------------------------------------

    fn time(&self) -> f64 {
        self.inner.time
    }
    fn step_count(&self) -> u64 {
        self.inner.step_count
    }
    fn dt(&self) -> f64 {
        self.inner.dt()
    }
    fn population(&self) -> usize {
        self.inner.population()
    }
    fn population_of(&self, species: &str) -> PyResult<usize> {
        Ok(self.inner.population_of(self.species_idx(species)?))
    }
    fn agent_count(&self) -> usize {
        self.inner.agent_count()
    }
    fn total_mass(&self) -> f64 {
        self.inner.total_mass()
    }
    fn mean_speed(&self) -> f64 {
        self.inner.mean_speed()
    }
    fn density_per_ml(&self) -> f64 {
        self.inner.density_per_ml()
    }
    fn execution_seconds(&self) -> f64 {
        self.inner.exec_ns as f64 * 1e-9
    }
    fn contact_pairs(&mut self) -> usize {
        self.inner.contact_pairs()
    }
    /// All entries of the bond table: rod spines, substrate bonds and
    /// cell-cell bonds. (`rod_harmonic_adhesion` is a force field and keeps
    /// no bonds.)
    fn bond_count(&self) -> usize {
        self.inner.bonds.len()
    }
    /// Crossings counted by `cyclical_counting` / `bactostat` faces:
    /// `[[x_min, x_max], [y_min, y_max], [z_min, z_max]]`.
    fn boundary_crossings(&self) -> [[u64; 2]; 3] {
        self.inner.bounds.escapees
    }
    /// Substrate (cell-surface) bonds only.
    fn surface_bond_count(&self) -> usize {
        self.inner
            .bonds
            .iter()
            .filter(|b| b.kind == ::simbiotics_core::BondKind::CellSurface)
            .count()
    }
    /// Live `site_adhesion` bonds.
    fn site_bond_count(&self) -> usize {
        self.inner.site_bonds.len()
    }
    /// Number of live `site_adhesion` bonds of each cell, in the order of
    /// `cell_ids()` / `cell_end_positions()`.
    fn cell_site_bond_counts(&self) -> Vec<u32> {
        let mut per_agent = vec![0u32; self.inner.agents.len()];
        for b in &self.inner.site_bonds {
            per_agent[b.a as usize] += 1;
            per_agent[b.b as usize] += 1;
        }
        self.cells().into_iter().map(|i| per_agent[i]).collect()
    }
    /// (formed, ended) `site_adhesion` bonds since the start; ended =
    /// detached (force-dependent rate), broken beyond the range, dropped at
    /// division, or lost with a removed cell.
    fn site_bond_events(&self) -> (u64, u64) {
        (self.inner.site_bonds_formed, self.inner.site_bonds_broken)
    }
    /// World positions of both sites of every `site_adhesion` bond, as
    /// (site on cell a, site on cell b) - for drawing the bonds.
    fn site_bond_points(&self) -> Vec<(P3, P3)> {
        self.inner
            .site_bond_points()
            .into_iter()
            .map(|(x, y)| (p3(x), p3(y)))
            .collect()
    }
    /// How many times the `rod_harmonic_adhesion` pair list has been
    /// rebuilt (diagnostics).
    fn rod_field_builds(&self) -> u64 {
        self.inner.rod_field_builds
    }
    /// Rod pairs in the `rod_harmonic_adhesion` pair list (diagnostics).
    fn rod_field_pair_count(&self) -> usize {
        self.inner.rod_field_pair_count()
    }
    fn bounds(&self) -> (P3, P3) {
        (p3(self.inner.bounds.min), p3(self.inner.bounds.max))
    }
    fn temperature(&self) -> f64 {
        self.inner.temperature
    }
    /// The model mode: "base" (Java Simbiotics) or "updated".
    fn mode(&self) -> &'static str {
        self.inner.mode.name()
    }
    /// Non-fatal notes from building the model.
    fn warnings(&self) -> Vec<String> {
        self.inner.warnings.clone()
    }

    // per-cell arrays (cells only, in agent order)
    fn cell_ids(&self) -> Vec<u64> {
        self.cells().into_iter().map(|i| self.inner.agents[i].id).collect()
    }
    fn cell_species(&self) -> Vec<u16> {
        self.cells().into_iter().map(|i| self.inner.agents[i].species).collect()
    }
    fn positions(&self) -> Vec<P3> {
        self.cells().into_iter().map(|i| p3(self.inner.agent_position(i))).collect()
    }
    /// Set the velocity (um/s) of every node of the cell with this id, e.g.
    /// to start a validation case from a known state.
    fn set_velocity(&mut self, cell_id: u64, velocity: P3) -> PyResult<()> {
        let a = self
            .inner
            .agent_by_id(cell_id)
            .ok_or_else(|| err(format!("no living cell with id {cell_id}")))?;
        for &n in &self.inner.agents[a].nodes.clone() {
            self.inner.nodes[n as usize].body.velocity = [velocity.0, velocity.1, velocity.2];
        }
        Ok(())
    }
    fn velocities(&self) -> Vec<P3> {
        self.cells().into_iter().map(|i| p3(self.inner.nodes[self.inner.agents[i].parent()].body.velocity)).collect()
    }
    fn radii(&self) -> Vec<f64> {
        self.cells().into_iter().map(|i| self.inner.nodes[self.inner.agents[i].parent()].body.radius()).collect()
    }
    fn masses(&self) -> Vec<f64> {
        self.cells().into_iter().map(|i| ::simbiotics_core::morphology::mass(&self.inner.agents[i], &self.inner.nodes)).collect()
    }
    fn volumes(&self) -> Vec<f64> {
        self.cells().into_iter().map(|i| ::simbiotics_core::morphology::volume(&self.inner.agents[i], &self.inner.nodes)).collect()
    }
    fn pressures(&self) -> Vec<f64> {
        self.cells()
            .into_iter()
            .map(|i| self.inner.agents[i].nodes.iter().map(|&n| self.inner.nodes[n as usize].body.pressure).sum())
            .collect()
    }
    fn colours(&self) -> Vec<(u8, u8, u8, u8)> {
        self.cells()
            .into_iter()
            .map(|i| {
                let c = self.inner.agents[i].colour;
                (c[0], c[1], c[2], c[3])
            })
            .collect()
    }
    /// Rod end points per cell (`None` for spheres).
    fn rod_ends(&self) -> Vec<Option<(P3, P3)>> {
        self.cells()
            .into_iter()
            .map(|i| {
                let a = &self.inner.agents[i];
                a.rod.map(|_| (p3(self.inner.nodes[a.nodes[0] as usize].body.position), p3(self.inner.nodes[a.nodes[1] as usize].body.position)))
            })
            .collect()
    }
    /// Intracellular quantity of a chemical, per cell.
    fn intracellular(&self, chemical: &str) -> PyResult<Vec<f64>> {
        let c = self.chem(chemical)?;
        Ok(self.cells().into_iter().map(|i| self.inner.agents[i].chem[c]).collect())
    }
    /// A state per cell: (value, active), or None where the cell lacks it.
    fn states(&self, name: &str) -> Vec<Option<(f64, bool)>> {
        self.cells().into_iter().map(|i| self.inner.agents[i].state(name).map(|s| (s.value, s.active))).collect()
    }

    // nodes and bonds
    fn node_positions(&self) -> Vec<P3> {
        self.inner.nodes.iter().map(|n| p3(n.body.position)).collect()
    }
    fn node_radii(&self) -> Vec<f64> {
        self.inner.nodes.iter().map(|n| n.body.radius()).collect()
    }
    /// Bonds as (agent id a, agent id b or None for a surface, kind).
    fn bonds(&self) -> Vec<(u64, Option<u64>, String)> {
        let w = &self.inner;
        w.bonds
            .iter()
            .map(|b| {
                let a = w.agents[w.nodes[b.a as usize].agent as usize].id;
                let o = b.b.map(|x| w.agents[w.nodes[x as usize].agent as usize].id);
                (a, o, b.kind.name().to_string())
            })
            .collect()
    }

    // chemistry
    fn chemical_names(&self) -> Vec<String> {
        self.inner.chemicals.iter().map(|c| c.name.clone()).collect()
    }
    fn total_chemical(&self, chemical: &str) -> PyResult<f64> {
        Ok(self.inner.total_chemical(self.chem(chemical)?))
    }
    fn total_extracellular(&self, chemical: &str) -> PyResult<f64> {
        Ok(self.inner.total_extracellular(self.chem(chemical)?))
    }
    fn total_intracellular(&self, chemical: &str) -> PyResult<f64> {
        Ok(self.inner.total_intracellular(self.chem(chemical)?))
    }
    fn extracellular_concentration(&self, chemical: &str, position: P3) -> PyResult<f64> {
        Ok(self.inner.extracellular_concentration(self.chem(chemical)?, [position.0, position.1, position.2]))
    }
    /// The extracellular concentration at a point, smoothed over the voxel
    /// and its face neighbours (Shepard weights). This is what the
    /// `chemical_adhesion` force reads, so it does not jump at voxel edges;
    /// `extracellular_concentration` returns the raw voxel value instead.
    fn extracellular_concentration_interpolated(&self, chemical: &str, position: P3) -> PyResult<f64> {
        let c = self.chem(chemical)?;
        Ok(self
            .inner
            .field
            .as_ref()
            .map(|f| f.sheppard_concentration(c, [position.0, position.1, position.2]))
            .unwrap_or(0.0))
    }
    /// Overwrite the whole extracellular field for one chemical at once.
    ///
    /// `values` must hold exactly nx*ny*nz concentrations with x varying
    /// fastest, matching the layout `concentration_field` returns. This is the
    /// bulk counterpart of `set_extracellular_concentration`: writing an
    /// imposed profile voxel by voxel from Python costs one call per voxel,
    /// which is ~260k calls on a 64^3 grid, so a static gradient is far
    /// cheaper to install through this method.
    fn set_concentration_field(&mut self, chemical: &str, values: Vec<f64>) -> PyResult<()> {
        let c = self.chem(chemical)?;
        let f = self.inner.field.as_mut().ok_or_else(|| {
            pyo3::exceptions::PyValueError::new_err(
                "this world has no chemical field (no diffusion configured)",
            )
        })?;
        let n = f.n_voxels();
        if values.len() != n {
            return Err(pyo3::exceptions::PyValueError::new_err(format!(
                "expected {} values for a {}x{}x{} field, got {}",
                n, f.n[0], f.n[1], f.n[2], values.len()
            )));
        }
        let v = f.voxel_volume();
        // The field is double-buffered and the convention is that writes land
        // in `future`, which `commit` then copies into `quantity` - exactly
        // what `set_concentration` + `set_extracellular_concentration` do.
        // Writing `quantity` directly instead looks right to an immediate read
        // and is then thrown away by the next commit.
        for (q, conc) in f.future[c].iter_mut().zip(values) {
            *q = conc * v;
        }
        f.commit();
        Ok(())
    }
    /// The extracellular concentration field: ((nx, ny, nz), values with x
    /// varying fastest), or None without diffusion.
    fn concentration_field(&self, chemical: &str) -> PyResult<Option<((usize, usize, usize), Vec<f64>)>> {
        let c = self.chem(chemical)?;
        Ok(self.inner.field.as_ref().map(|f| {
            let v = f.voxel_volume();
            ((f.n[0], f.n[1], f.n[2]), f.quantity[c].iter().map(|q| q / v).collect())
        }))
    }

    // structure measures
    fn aggregate_sizes(&self) -> Vec<usize> {
        ::simbiotics_core::devices::aggregate_sizes(&self.inner)
    }
    #[pyo3(signature = (x_resolution=0.2, y_resolution=0.2))]
    fn optical_density(&self, x_resolution: f64, y_resolution: f64) -> f64 {
        ::simbiotics_core::devices::optical_density(&self.inner, x_resolution, y_resolution)
    }
    #[pyo3(signature = (x_resolution=1.0, z_resolution=1.0))]
    fn biofilm_height(&self, x_resolution: f64, z_resolution: f64) -> (f64, f64, f64) {
        ::simbiotics_core::devices::biofilm_height(&self.inner, x_resolution, z_resolution)
    }
}

#[pymodule]
fn simbiotics_core(m: &Bound<'_, PyModule>) -> PyResult<()> {
    m.add_class::<World>()?;
    m.add("__version__", env!("CARGO_PKG_VERSION"))?;
    Ok(())
}
