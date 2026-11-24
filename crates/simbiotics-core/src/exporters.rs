//! Exporters and samples (`library.exporters.*`).
//!
//! An exporter records rows every `period` simulated seconds from
//! `start_time` on, and writes them as CSV when exported (by an
//! `export_periodically` / `save_and_exit` schedule, or by the caller).
//!
//! * `sampler` (`Sampler`) - one column per sample (list below).
//! * `timers` (`TimersExporter`) - world time and wall-clock time (Figure 9).
//! * `msd`, `vac`, `od600`, `bonds`, `aggregates`, `biofilm_height` - one
//!   measurement per row.
//! * `positional_cell_chemical` (`CellChemicalExporter`), `positions`,
//!   `orientation` (`CellOrientationExporter`) - one block of per-cell rows
//!   per snapshot.
//! * `grid_sampler` - the extracellular concentration of a chemical on the
//!   diffusion grid, one block per snapshot.
//! * Image / POV-Ray exporters are visualisation and are not ported.
//!
//! Samples (`exporters.sampler.samples.*`): `WorldTime`, `ExecutionTime`,
//! `CellNumber`, `GeometryNumber`, `CellCondition`, `CellChemicalQuantity`,
//! `CellChemicalConcentration`, `CellularChemicalQuantity`,
//! `CellularState`, `AverageCellularState`, `TotalCellularState`,
//! `AverageIntracellularQuantity`, `AverageIntracellularConcentration`,
//! `TotalChemicalQuantity`, `TotalIntracellularChemicalQuantity`,
//! `TotalExtracellularChemicalQuantity`, `ExtracellularChemicalConcentration`,
//! `ChemicalConcentrationAtPosition`, `TotalBiomass`, `AverageVelocity`,
//! `TotalVelocity`, `MSD`, `VAC`, `OpticalDensity`, `WorldTemperature`, plus
//! `BondsFormed`, `BondsBroken`, `Bonds`, `AggregateSize`, `BiofilmHeight`.
//! Single-cell samples follow the named cell (`cell_name`, set by
//! `initial_cell_position`), else the first cell (Java picks one at random).

use crate::agent::AgentKind;
use crate::json::Json;
use crate::triggers::Condition;
use crate::vec3::{self, V3};
use crate::world::World;

#[derive(Clone, Debug)]
pub enum SampleKind {
    WorldTime,
    ExecutionTime,
    CellNumber(Option<usize>),
    GeometryNumber(Option<usize>),
    CellCondition(Vec<Condition>),
    CellChemicalQuantity {
        chem: usize,
        cell: Option<String>,
    },
    CellChemicalConcentration {
        chem: usize,
        cell: Option<String>,
    },
    CellularState {
        state: String,
        cell: Option<String>,
    },
    AverageCellularState(String),
    TotalCellularState(String),
    AverageIntracellularQuantity(usize),
    AverageIntracellularConcentration(usize),
    TotalChemicalQuantity(usize),
    TotalIntracellularChemicalQuantity(usize),
    TotalExtracellularChemicalQuantity(usize),
    ExtracellularChemicalConcentration(usize),
    ChemicalConcentrationAtPosition {
        chem: usize,
        position: V3,
    },
    TotalBiomass(Option<usize>),
    AverageVelocity,
    TotalVelocity,
    /// Reads the named device (`msd`, `vac`, `spectrophotometer`, ...).
    Device(String),
    WorldTemperature,
    BondsFormed,
    BondsBroken,
    Bonds,
    AggregateSize,
    BiofilmHeight,
}

#[derive(Clone, Debug)]
pub enum ExporterKind {
    Sampler(Vec<(String, SampleKind)>),
    Timers,
    /// One sample per row.
    Single(String, SampleKind),
    PositionalCellChemical(Option<usize>),
    Positions,
    Orientation,
    Grid(usize),
}

#[derive(Clone, Debug)]
pub struct Exporter {
    pub id: String,
    pub kind: ExporterKind,
    pub period: f64,
    pub start_time: f64,
    pub file: String,
    last: f64,
    pub header: String,
    pub rows: Vec<String>,
}

fn pick_cell(w: &World, name: &Option<String>) -> Option<usize> {
    match name {
        Some(n) if !n.is_empty() => w.named_cell(n),
        _ => w
            .agents
            .iter()
            .position(|a| a.alive && a.kind == AgentKind::Cell),
    }
}

fn cells(w: &World) -> impl Iterator<Item = (usize, &crate::agent::Agent)> {
    w.agents
        .iter()
        .enumerate()
        .filter(|(_, a)| a.alive && a.kind == AgentKind::Cell)
}

fn state_number(a: &crate::agent::Agent, s: &str) -> Option<f64> {
    a.state(s).map(|st| {
        if !st.has_data {
            if st.active {
                1.0
            } else {
                0.0
            }
        } else {
            st.value
        }
    })
}

/// `Sample.takeSample()`.
pub fn take(kind: &SampleKind, w: &mut World) -> f64 {
    match kind {
        SampleKind::WorldTime => w.time,
        SampleKind::ExecutionTime => w.exec_ns as f64,
        SampleKind::CellNumber(sp) => cells(w)
            .filter(|(_, a)| sp.is_none_or(|s| a.species as usize == s))
            .count() as f64,
        SampleKind::GeometryNumber(sp) => w
            .nodes
            .iter()
            .filter(|n| sp.is_none_or(|s| w.agents[n.agent as usize].species as usize == s))
            .count() as f64,
        SampleKind::CellCondition(conds) => {
            // number of cells for which every condition holds
            let idx: Vec<usize> = cells(w).map(|(i, _)| i).collect();
            let mut n = 0;
            for i in idx {
                let ok = w.with_agent_ctx(i, |ctx, s, f| {
                    conds.iter().all(|c| crate::triggers::eval(c, i, ctx, s, f))
                });
                if ok {
                    n += 1;
                }
            }
            n as f64
        }
        SampleKind::CellChemicalQuantity { chem, cell } => pick_cell(w, cell)
            .map(|a| w.agents[a].chem_future[*chem])
            .unwrap_or(0.0),
        SampleKind::CellChemicalConcentration { chem, cell } => pick_cell(w, cell)
            .map(|a| w.intracellular_concentration(a, *chem))
            .unwrap_or(0.0),
        SampleKind::CellularState { state, cell } => pick_cell(w, cell)
            .and_then(|a| state_number(&w.agents[a], state))
            .unwrap_or(0.0),
        SampleKind::AverageCellularState(s) | SampleKind::TotalCellularState(s) => {
            let v: Vec<f64> = cells(w).filter_map(|(_, a)| state_number(a, s)).collect();
            let t: f64 = v.iter().sum();
            if matches!(kind, SampleKind::TotalCellularState(_)) {
                t
            } else {
                t / v.len() as f64
            }
        }
        SampleKind::AverageIntracellularQuantity(c) => {
            let v: Vec<f64> = cells(w).map(|(_, a)| a.chem[*c]).collect();
            v.iter().sum::<f64>() / v.len().max(1) as f64
        }
        SampleKind::AverageIntracellularConcentration(c) => {
            let idx: Vec<usize> = cells(w).map(|(i, _)| i).collect();
            idx.iter()
                .map(|&i| w.intracellular_concentration(i, *c))
                .sum::<f64>()
                / idx.len().max(1) as f64
        }
        SampleKind::TotalChemicalQuantity(c) => w.total_chemical(*c),
        SampleKind::TotalIntracellularChemicalQuantity(c) => w.total_intracellular(*c),
        SampleKind::TotalExtracellularChemicalQuantity(c) => w.total_extracellular(*c),
        SampleKind::ExtracellularChemicalConcentration(c) => {
            w.total_extracellular(*c) / w.bounds.volume()
        }
        SampleKind::ChemicalConcentrationAtPosition { chem, position } => {
            w.extracellular_concentration(*chem, *position)
        }
        SampleKind::TotalBiomass(sp) => {
            let idx: Vec<usize> = cells(w)
                .filter(|(_, a)| sp.is_none_or(|s| a.species as usize == s))
                .map(|(i, _)| i)
                .collect();
            idx.iter()
                .map(|&i| {
                    crate::morphology::volume(&w.agents[i], &w.nodes)
                        - w.agents[i].property("inert_volume").unwrap_or(0.0)
                })
                .sum()
        }
        SampleKind::AverageVelocity => {
            let v: Vec<f64> = cells(w)
                .map(|(_, a)| vec3::norm(w.nodes[a.parent()].body.velocity))
                .collect();
            v.iter().sum::<f64>() / v.len().max(1) as f64
        }
        SampleKind::TotalVelocity => {
            let mut t = [0.0; 3];
            for (_, a) in cells(w) {
                t = vec3::add(t, w.nodes[a.parent()].body.velocity);
            }
            vec3::norm(t)
        }
        SampleKind::Device(id) => w.measure_device(id),
        SampleKind::WorldTemperature => w.temperature,
        SampleKind::BondsFormed => w.bonds_formed as f64,
        SampleKind::BondsBroken => w.bonds_broken as f64,
        SampleKind::Bonds => crate::devices::bond_statistics(w).3 as f64 / 2.0,
        SampleKind::AggregateSize => crate::devices::mean_aggregate_size(w),
        SampleKind::BiofilmHeight => crate::devices::biofilm_height(w, 1.0, 1.0).0,
    }
}

impl Exporter {
    pub fn new(id: &str, kind: ExporterKind, period: f64) -> Self {
        let header = match &kind {
            ExporterKind::Sampler(s) => {
                s.iter().map(|x| x.0.as_str()).collect::<Vec<_>>().join(",")
            }
            ExporterKind::Timers => "world_time,simulation_time_s".into(),
            ExporterKind::Single(t, _) => format!("world_time,{t}"),
            ExporterKind::PositionalCellChemical(_) => {
                "world_time,cell_id,species,x,y,z,quantity,concentration".into()
            }
            ExporterKind::Positions => "world_time,cell_id,species,x,y,z".into(),
            ExporterKind::Orientation => "world_time,cell_id,species,ox,oy,oz".into(),
            ExporterKind::Grid(_) => "world_time,i,j,k,concentration".into(),
        };
        Exporter {
            id: id.to_string(),
            kind,
            period,
            start_time: 0.0,
            file: String::new(),
            last: f64::NEG_INFINITY,
            header,
            rows: Vec::new(),
        }
    }

    /// Record a row if one is due.
    pub fn maybe_record(&mut self, w: &mut World) {
        if w.time + 1e-9 < self.start_time || w.time + 1e-9 < self.last + self.period {
            return;
        }
        self.last = w.time;
        self.record(w);
    }

    pub fn record(&mut self, w: &mut World) {
        let t = w.time;
        match &self.kind {
            ExporterKind::Sampler(samples) => {
                let v: Vec<String> = samples
                    .iter()
                    .map(|(_, k)| take(k, w).to_string())
                    .collect();
                self.rows.push(v.join(","));
            }
            ExporterKind::Timers => self.rows.push(format!("{t},{}", w.exec_ns as f64 * 1e-9)),
            ExporterKind::Single(_, k) => {
                let v = take(k, w);
                self.rows.push(format!("{t},{v}"));
            }
            ExporterKind::PositionalCellChemical(c) => {
                for (i, a) in cells(w) {
                    let p = w.nodes[a.parent()].body.position;
                    let (q, conc) = c
                        .map(|c| (a.chem[c], w.intracellular_concentration(i, c)))
                        .unwrap_or((0.0, 0.0));
                    self.rows.push(format!(
                        "{t},{},{},{},{},{},{q},{conc}",
                        a.id, w.species[a.species as usize].name, p[0], p[1], p[2]
                    ));
                }
            }
            ExporterKind::Positions => {
                for (_, a) in cells(w) {
                    let p = w.nodes[a.parent()].body.position;
                    self.rows.push(format!(
                        "{t},{},{},{},{},{}",
                        a.id, w.species[a.species as usize].name, p[0], p[1], p[2]
                    ));
                }
            }
            ExporterKind::Orientation => {
                for (_, a) in cells(w) {
                    let o = if a.nodes.len() > 1 {
                        vec3::normalize(vec3::sub(
                            w.nodes[a.nodes[1] as usize].body.position,
                            w.nodes[a.nodes[0] as usize].body.position,
                        ))
                    } else {
                        w.nodes[a.parent()].direction
                    };
                    self.rows.push(format!(
                        "{t},{},{},{},{},{}",
                        a.id, w.species[a.species as usize].name, o[0], o[1], o[2]
                    ));
                }
            }
            ExporterKind::Grid(c) => {
                if let Some(f) = w.field.as_ref() {
                    let vol = f.voxel_volume();
                    for v in 0..f.n_voxels() {
                        let [i, j, k] = f.coords(v);
                        self.rows
                            .push(format!("{t},{i},{j},{k},{}", f.quantity[*c][v] / vol));
                    }
                }
            }
        }
    }

    pub fn csv(&self) -> String {
        let mut s = self.header.clone();
        s.push('\n');
        for r in &self.rows {
            s.push_str(r);
            s.push('\n');
        }
        s
    }

    /// Write `<dir>/<file or id>.csv`.
    pub fn write(&self, dir: &std::path::Path) -> std::io::Result<()> {
        let name = if self.file.is_empty() {
            format!("{}.csv", self.id)
        } else {
            self.file.clone()
        };
        std::fs::write(dir.join(name), self.csv())
    }
}

fn sample_from_json(name: &str, j: &Json, w: &World) -> Result<SampleKind, String> {
    let chem = || crate::spec::chem(w, j.s("chemical_id", ""));
    let species = || -> Option<usize> { w.species_index(j.s("species_id", "")) };
    let cell = || -> Option<String> {
        j.get("cell_name")
            .and_then(Json::as_str)
            .filter(|s| !s.is_empty())
            .map(String::from)
    };
    // the Java key may carry a suffix (`CellNumber_0`) to make it unique
    let base = name.split('_').next().unwrap_or(name);
    Ok(match base {
        "WorldTime" => SampleKind::WorldTime,
        "ExecutionTime" => SampleKind::ExecutionTime,
        "CellNumber" => SampleKind::CellNumber(species()),
        "GeometryNumber" => SampleKind::GeometryNumber(w.species_index(j.s("geometry_type", ""))),
        "CellCondition" => SampleKind::CellCondition(crate::triggers::resolve_conditions(
            j.s("conditions", ""),
            w,
        )?),
        "CellChemicalQuantity" | "CellularChemicalQuantity" => SampleKind::CellChemicalQuantity {
            chem: crate::spec::chem(w, j.s("chemical_id", j.s("state_id", "")))?,
            cell: cell(),
        },
        "CellChemicalConcentration" => SampleKind::CellChemicalConcentration {
            chem: chem()?,
            cell: cell(),
        },
        "CellularState" => SampleKind::CellularState {
            state: j.s("state_id", "").to_string(),
            cell: cell(),
        },
        "AverageCellularState" => SampleKind::AverageCellularState(j.s("state_id", "").to_string()),
        "TotalCellularState" => SampleKind::TotalCellularState(j.s("state_id", "").to_string()),
        "AverageIntracellularQuantity" => SampleKind::AverageIntracellularQuantity(chem()?),
        "AverageIntracellularConcentration" => {
            SampleKind::AverageIntracellularConcentration(chem()?)
        }
        "TotalChemicalQuantity" => SampleKind::TotalChemicalQuantity(chem()?),
        "TotalIntracellularChemicalQuantity" => {
            SampleKind::TotalIntracellularChemicalQuantity(chem()?)
        }
        "TotalExtracellularChemicalQuantity" => {
            SampleKind::TotalExtracellularChemicalQuantity(chem()?)
        }
        "ExtracellularChemicalConcentration" => {
            SampleKind::ExtracellularChemicalConcentration(chem()?)
        }
        "ChemicalConcentrationAtPosition" => SampleKind::ChemicalConcentrationAtPosition {
            chem: chem()?,
            position: j.v3("position", [0.0; 3]),
        },
        "TotalBiomass" => SampleKind::TotalBiomass(species()),
        "AverageVelocity" => SampleKind::AverageVelocity,
        "TotalVelocity" => SampleKind::TotalVelocity,
        "MSD" => SampleKind::Device(j.s("device_id", "msd").to_string()),
        "VAC" => SampleKind::Device(j.s("device_id", "vac").to_string()),
        "OpticalDensity" => SampleKind::Device(j.s("device_id", "spectrophotometer").to_string()),
        "WorldTemperature" => SampleKind::WorldTemperature,
        "BondsFormed" => SampleKind::BondsFormed,
        "BondsBroken" => SampleKind::BondsBroken,
        "Bonds" => SampleKind::Bonds,
        "AggregateSize" => SampleKind::AggregateSize,
        "BiofilmHeight" => SampleKind::BiofilmHeight,
        "RDF" => {
            return Err("sample 'RDF' only prints in Java; use devices::radial_distribution".into())
        }
        other => return Err(format!("unknown sample '{other}'")),
    })
}

/// Parse one exporter. Samples are `{"type": "CellNumber", "species_id":
/// ..., "title": ...}` objects (or Java's `{"CellNumber": {...}}` map).
pub fn from_json(j: &Json, w: &mut World) -> Result<Exporter, String> {
    let t = j.s("type", j.s("exporter_type", "sampler"));
    let id = j.s("id", j.s("exporter_id", t)).to_string();
    let period = j.f("period", 1.0);
    let ensure_device = |w: &mut World, dev: &str, typ: &str| {
        if !w.devices.iter().any(|d| d.id == dev) {
            let spec = Json::parse(&format!(r#"{{"type": "{typ}", "id": "{dev}"}}"#)).unwrap();
            if let Ok(d) = crate::devices::Device::from_json(&spec, w) {
                w.devices.push(d);
            }
        }
    };
    let kind = match t {
        "sampler" => {
            let mut samples = Vec::new();
            let list: Vec<(String, Json)> = match j.get("samples") {
                Some(Json::Arr(a)) => a
                    .iter()
                    .map(|s| (s.s("type", s.s("sample", "")).to_string(), s.clone()))
                    .collect(),
                Some(Json::Obj(m)) => m.iter().map(|(k, v)| (k.clone(), v.clone())).collect(),
                _ => Vec::new(),
            };
            for (name, s) in list {
                let k =
                    sample_from_json(&name, &s, w).map_err(|e| format!("exporter '{id}': {e}"))?;
                match &k {
                    SampleKind::Device(d) if name.starts_with("MSD") => ensure_device(w, d, "msd"),
                    SampleKind::Device(d) if name.starts_with("VAC") => ensure_device(w, d, "vac"),
                    SampleKind::Device(d) => ensure_device(w, d, "spectrophotometer"),
                    _ => {}
                }
                samples.push((s.s("title", &name).to_string(), k));
            }
            ExporterKind::Sampler(samples)
        }
        "timers" | "iteration_time" => ExporterKind::Timers,
        "msd" => {
            ensure_device(w, "msd", "msd");
            ExporterKind::Single("msd".into(), SampleKind::Device("msd".into()))
        }
        "vac" => {
            ensure_device(w, "vac", "vac");
            ExporterKind::Single("vac".into(), SampleKind::Device("vac".into()))
        }
        "od600" => {
            ensure_device(w, "spectrophotometer", "spectrophotometer");
            ExporterKind::Single(
                "od600".into(),
                SampleKind::Device("spectrophotometer".into()),
            )
        }
        "bonds" => ExporterKind::Single("bonds".into(), SampleKind::Bonds),
        "aggregate" | "aggregate_size" => {
            ExporterKind::Single("mean_aggregate_size".into(), SampleKind::AggregateSize)
        }
        "biofilm_height" => {
            ExporterKind::Single("biofilm_height".into(), SampleKind::BiofilmHeight)
        }
        "velocity" => ExporterKind::Single("velocity".into(), SampleKind::AverageVelocity),
        "positional_cell_chemical" => {
            ExporterKind::PositionalCellChemical(w.chemical_index(j.s("chemical_id", "")))
        }
        "positions" | "position" => ExporterKind::Positions,
        "orientation" => ExporterKind::Orientation,
        "grid_sampler" => ExporterKind::Grid(crate::spec::chem(w, j.s("chemical_id", ""))?),
        "geometry_image" | "png" | "population_image" | "povray" | "compartment_counter" => {
            return Err(format!("ignored:{t}"));
        }
        other => return Err(format!("unknown exporter type '{other}'")),
    };
    let mut e = Exporter::new(&id, kind, period);
    e.start_time = j.f("start_time", 0.0);
    let path = j.s("file_path", "");
    if !path.is_empty() {
        e.file = format!("{path}{}", j.s("file_extension", ".csv"));
    }
    Ok(e)
}
