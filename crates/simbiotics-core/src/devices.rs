//! Devices (`library.devices.*`): things that act on, or measure, the whole
//! world once per step (`World.step` -> `device.run()`).
//!
//! Actuators
//! * `chemical_source` / `chemical_sink` / `chemical_pool` - a point that
//!   adds, removes or holds a chemical (see `chemistry::ChemicalInterface`).
//! * `chemostat` (`Chemostat`) - every step, for each environment interface
//!   (a boundary face) and each `ChemicalFlux`, add `rate * cross_section`
//!   to every voxel touching the face (cross section = voxel face area;
//!   Java's rate is per step, not per second - reproduced).
//! * `bactostat` (`Bactostat`) - for each `BacterialFlux`, with probability
//!   `rate * dt` per step, a new cell of that species appears at a random
//!   point of each interface (inset by `SPAWN_BOUNDARY_MARGIN`).
//!
//! Measurement devices (read by samples/exporters through `measure`)
//! * `msd` (`MeanSquaredDisplacement`) - mean squared displacement of the
//!   cells present at the start (or of named cells), from their unwrapped
//!   positions. Java's periodic unwrapping formula is off by one box length;
//!   this uses `position + wraps * L`.
//! * `vac` (`VelocityAutoCorrelation`) - mean `v(0).v(t)`; a cell whose
//!   initial velocity was zero takes its first non-zero one as `v(0)`.
//! * `spectrophotometer` (`Spectrophotometer`) - OD = ln(1 / transmitted
//!   fraction) of light rays on an x-y grid shadowed by the spheres.
//! * `biofilm_height` (`BiofilmHeight`) - mean, s.d. and CV of the top
//!   surface of sessile cells over an x-z grid.
//! * Bond and aggregate statistics (`BondDetector`, `AggregateSize`) and
//!   the radial distribution function are world functions in this module.
//! * `camera` and video devices are visualisation and are accepted but
//!   ignored.

use crate::agent::{AgentKind, BondKind};
use crate::chemistry::ChemicalInterface;
use crate::json::Json;
use crate::rng::Rng;
use crate::vec3::{self, V3};
use crate::world::World;

/// A boundary face (`EnvironmentInterface`).
#[derive(Clone, Copy, Debug, PartialEq)]
pub struct Face {
    pub axis: usize,
    pub face: usize,
}

#[derive(Clone, Debug)]
pub enum Device {
    Chemical(ChemicalInterface),
    Chemostat {
        fluxes: Vec<(usize, f64)>,
        faces: Vec<Face>,
    },
    Bactostat {
        fluxes: Vec<(usize, f64)>,
        faces: Vec<Face>,
    },
    Msd {
        names: Vec<String>,
        origin: Vec<(u64, V3)>,
        ready: bool,
    },
    Vac {
        names: Vec<String>,
        v0: Vec<(u64, V3)>,
        ready: bool,
    },
    Spectrophotometer {
        x_resolution: f64,
        y_resolution: f64,
    },
    BiofilmHeight {
        x_resolution: f64,
        z_resolution: f64,
    },
    /// Visualisation devices (camera, video): no effect.
    Ignored(String),
}

/// A named device as installed in the world.
#[derive(Clone, Debug)]
pub struct Installed {
    pub id: String,
    pub active: bool,
    pub device: Device,
}

const TAG_DEVICE: u64 = 0x4445_5643;

/// Unwrapped (absolute) position of an agent's parent node.
pub fn absolute_position(w: &World, a: usize) -> V3 {
    let n = &w.nodes[w.agents[a].parent()];
    let size = w.bounds.size();
    let mut p = n.body.position;
    for i in 0..3 {
        p[i] += n.wrapped[i] as f64 * size[i];
    }
    p
}

fn tracked(w: &World, names: &[String]) -> Vec<usize> {
    if names.is_empty() {
        return (0..w.agents.len())
            .filter(|&i| w.agents[i].alive && w.agents[i].kind == AgentKind::Cell)
            .collect();
    }
    names.iter().filter_map(|n| w.named_cell(n)).collect()
}

impl Device {
    /// `Device.init(model)` - called before the first step.
    pub fn init(&mut self, w: &World) {
        match self {
            Device::Msd {
                names,
                origin,
                ready,
            } => {
                *origin = tracked(w, names)
                    .into_iter()
                    .map(|a| (w.agents[a].id, absolute_position(w, a)))
                    .collect();
                *ready = true;
            }
            Device::Vac { names, v0, ready } => {
                *v0 = tracked(w, names)
                    .into_iter()
                    .map(|a| (w.agents[a].id, w.nodes[w.agents[a].parent()].body.velocity))
                    .collect();
                *ready = true;
            }
            _ => {}
        }
    }

    /// `Device.run()` - once per step, after the scheduler step.
    pub fn run(&mut self, w: &mut World) {
        match self {
            Device::Chemical(ci) => {
                let dt = w.dt();
                if let Some(f) = w.field.as_mut() {
                    ci.run(f, dt);
                }
            }
            Device::Chemostat { fluxes, faces } => {
                let Some(f) = w.field.as_mut() else { return };
                let h = f.voxel_size();
                for face in faces.iter() {
                    let (u, v) = ((face.axis + 1) % 3, (face.axis + 2) % 3);
                    let area = h[u] * h[v];
                    let layer = if face.face == 0 {
                        0
                    } else {
                        f.n[face.axis] - 1
                    };
                    for i in 0..f.n[u] {
                        for j in 0..f.n[v] {
                            let mut c = [0usize; 3];
                            c[face.axis] = layer;
                            c[u] = i;
                            c[v] = j;
                            let vox = f.idx(c[0], c[1], c[2]);
                            for &(chem, rate) in fluxes.iter() {
                                f.future[chem][vox] += rate * area;
                            }
                        }
                    }
                }
            }
            Device::Bactostat { fluxes, faces } => {
                let dt = w.dt();
                let margin = w.constants.get("SPAWN_BOUNDARY_MARGIN");
                let mut rng = Rng::stream(w.seed ^ TAG_DEVICE, w.step_count, 0xBAC7);
                let fl = fluxes.clone();
                for (species, rate) in fl {
                    if rng.next_f64() > rate * dt {
                        continue;
                    }
                    for face in faces.iter() {
                        let mut p = [0.0; 3];
                        for (i, x) in p.iter_mut().enumerate() {
                            *x = w.bounds.min[i]
                                + rng.next_f64() * (w.bounds.max[i] - w.bounds.min[i]);
                        }
                        p[face.axis] = if face.face == 0 {
                            w.bounds.min[face.axis] + margin
                        } else {
                            w.bounds.max[face.axis] - margin
                        };
                        w.spawn_agent_public(species, p, None);
                        w.births += 1;
                    }
                }
            }
            Device::Msd { ready, .. } | Device::Vac { ready, .. } => {
                if !*ready {
                    self.init(w);
                }
            }
            _ => {}
        }
    }

    /// `automate()`: the device's current reading.
    pub fn measure(&mut self, w: &World) -> f64 {
        match self {
            Device::Msd { origin, .. } => {
                let mut total = 0.0;
                let mut n = 0usize;
                for (id, o) in origin.iter() {
                    if let Some(a) = w.agent_by_id(*id) {
                        let d = vec3::sub(*o, absolute_position(w, a));
                        total += vec3::dot(d, d);
                        n += 1;
                    }
                }
                if n == 0 {
                    0.0
                } else {
                    total / n as f64
                }
            }
            Device::Vac { v0, .. } => {
                let mut total = 0.0;
                let mut n = 0usize;
                for (id, v) in v0.iter_mut() {
                    if let Some(a) = w.agent_by_id(*id) {
                        let vel = w.nodes[w.agents[a].parent()].body.velocity;
                        if vec3::norm(*v) == 0.0 {
                            *v = vel;
                        }
                        total += vec3::dot(*v, vel);
                        n += 1;
                    }
                }
                if n == 0 {
                    0.0
                } else {
                    total / n as f64
                }
            }
            Device::Spectrophotometer {
                x_resolution,
                y_resolution,
            } => optical_density(w, *x_resolution, *y_resolution),
            Device::BiofilmHeight {
                x_resolution,
                z_resolution,
            } => biofilm_height(w, *x_resolution, *z_resolution).0,
            _ => 0.0,
        }
    }

    pub fn from_json(j: &Json, w: &World) -> Result<Installed, String> {
        let t = j.s("type", j.s("device_type", ""));
        let id = j.s("id", j.s("device_id", t)).to_string();
        let active = j.b("active", true);
        let faces = |key: &str| -> Result<Vec<Face>, String> {
            let mut v = Vec::new();
            for e in j.arr(key) {
                v.push(Face {
                    axis: crate::spec::axis(e.s("axis", "X"))?,
                    face: crate::spec::face(e.s("axis_face", e.s("face", "MIN")))?,
                });
            }
            Ok(v)
        };
        let position = [
            j.f("position_x", 0.0),
            j.f("position_y", 0.0),
            j.f("position_z", 0.0),
        ];
        let device = match t {
            "chemical_source" | "chemical_sink" | "chemical_pool" => {
                // the Java devices carry a list of fluxes at one position
                let list = if j.get("fluxes").is_some() {
                    j.arr("fluxes").to_vec()
                } else {
                    vec![j.clone()]
                };
                let f = list.first().ok_or("chemical device needs a flux")?;
                let chem = crate::spec::chem(w, f.s("chemical_id", f.s("chemical", "")))?;
                let rate = f.f("rate", 0.0);
                let pos = if j.get("position").is_some() {
                    j.v3("position", position)
                } else {
                    position
                };
                Device::Chemical(match t {
                    "chemical_sink" => ChemicalInterface::Sink {
                        position: pos,
                        chem,
                        rate,
                        active,
                    },
                    "chemical_pool" => ChemicalInterface::Pool {
                        position: pos,
                        chem,
                        concentration: f.f("concentration", rate),
                        active,
                    },
                    _ => ChemicalInterface::Source {
                        position: pos,
                        chem,
                        rate,
                        active,
                    },
                })
            }
            "chemostat" => {
                let mut fluxes = Vec::new();
                for f in j.arr("chemical_fluxes") {
                    fluxes.push((
                        crate::spec::chem(w, f.s("chemical_id", ""))?,
                        f.f("rate", 0.0),
                    ));
                }
                Device::Chemostat {
                    fluxes,
                    faces: faces("environment_interfaces")?,
                }
            }
            "bactostat" => {
                let mut fluxes = Vec::new();
                for f in j.arr("bacterial_fluxes") {
                    let s = f.s("species_id", "");
                    fluxes.push((
                        w.species_index(s)
                            .ok_or_else(|| format!("bactostat: unknown species '{s}'"))?,
                        f.f("rate", 0.0),
                    ));
                }
                Device::Bactostat {
                    fluxes,
                    faces: faces("environment_interfaces")?,
                }
            }
            "msd" => Device::Msd {
                names: names(j),
                origin: Vec::new(),
                ready: false,
            },
            "vac" => Device::Vac {
                names: names(j),
                v0: Vec::new(),
                ready: false,
            },
            "spectrophotometer" | "od600" => Device::Spectrophotometer {
                x_resolution: j.f("x_resolution", 0.2),
                y_resolution: j.f("y_resolution", 0.2),
            },
            "biofilm_height" => Device::BiofilmHeight {
                x_resolution: j.f("x_resolution", 1.0),
                z_resolution: j.f("z_resolution", 1.0),
            },
            "camera" | "video" | "video_recorder" | "camera_animated" => {
                Device::Ignored(t.to_string())
            }
            other => return Err(format!("unknown device type '{other}'")),
        };
        Ok(Installed { id, active, device })
    }
}

fn names(j: &Json) -> Vec<String> {
    let mut v: Vec<String> = j
        .arr("cells")
        .iter()
        .filter_map(|x| x.as_str().map(String::from))
        .collect();
    if let Some(n) = j.get("cell_name").and_then(Json::as_str) {
        if !n.is_empty() {
            v.push(n.to_string());
        }
    }
    v
}

/// `Spectrophotometer.automate`: project all spheres onto an x-y grid of
/// light rays; OD = ln(1 / mean transmitted fraction per row).
pub fn optical_density(w: &World, xres: f64, yres: f64) -> f64 {
    let size = w.bounds.size();
    let (xmax, ymax) = (size[0] / 2.0, size[1] / 2.0);
    let nx = ((2.0 * xmax + xres) / xres) as usize;
    let ny = ((2.0 * ymax + yres) / yres) as usize;
    let mut lit = vec![true; nx * ny];
    let centre = [
        (w.bounds.min[0] + w.bounds.max[0]) / 2.0,
        (w.bounds.min[1] + w.bounds.max[1]) / 2.0,
    ];
    for n in &w.nodes {
        let x = n.body.position[0] - centre[0] + xmax;
        let y = n.body.position[1] - centre[1] + ymax;
        let r = n.body.radius();
        let ys = (((y - r) / yres).floor().max(0.0)) as usize;
        let ye = (((y + r + yres) / yres).floor() as usize).min(ny - 1);
        let xs = (((x - r) / xres).floor().max(0.0)) as usize;
        let xe = (((x + r + xres) / xres).floor() as usize).min(nx - 1);
        for i in ys..ye {
            for jj in xs..xe {
                let dx = jj as f64 * xres - x;
                let dy = i as f64 * yres - y;
                if dx * dx + dy * dy < r * r {
                    lit[i * nx + jj] = false;
                }
            }
        }
    }
    let mut total = 0.0;
    for i in 0..ny {
        let detected = lit[i * nx..(i + 1) * nx].iter().filter(|&&b| b).count() as f64;
        total += detected / nx as f64;
    }
    let average = total / ny as f64;
    (1.0 / average).ln()
}

/// `BiofilmHeight.automate`: (mean, s.d., CV %) of the height map of
/// sessile cells (cells with a `SESSILE` state count only when it is on).
pub fn biofilm_height(w: &World, xres: f64, zres: f64) -> (f64, f64, f64) {
    let size = w.bounds.size();
    let (xmax, ymax, zmax) = (size[0] / 2.0, size[1] / 2.0, size[2] / 2.0);
    let nx = ((2.0 * xmax + xres) / xres) as usize;
    let nz = ((2.0 * zmax + zres) / zres) as usize;
    let mut map = vec![0.0f64; nx * nz];
    let c = [
        (w.bounds.min[0] + w.bounds.max[0]) / 2.0,
        (w.bounds.min[1] + w.bounds.max[1]) / 2.0,
        (w.bounds.min[2] + w.bounds.max[2]) / 2.0,
    ];
    for n in &w.nodes {
        let a = &w.agents[n.agent as usize];
        if a.kind != AgentKind::Cell {
            continue;
        }
        if let Some(s) = a.state("SESSILE") {
            if !s.active {
                continue;
            }
        }
        let x = n.body.position[0] - c[0] + xmax;
        let y = n.body.position[1] - c[1];
        let z = n.body.position[2] - c[2] + zmax;
        let r = n.body.radius();
        let zs = (((z - r) / zres).floor().max(0.0)) as usize;
        let ze = (((z + r + zres) / zres).floor() as usize).min(nz - 1);
        let xs = (((x - r) / xres).floor().max(0.0)) as usize;
        let xe = (((x + r + xres) / xres).floor() as usize).min(nx - 1);
        for i in zs..ze {
            for jj in xs..xe {
                let dx = jj as f64 * xres - x;
                let dz = i as f64 * zres - z;
                if dx * dx + dz * dz < r * r {
                    let h = y + ymax;
                    if h > map[i * nx + jj] {
                        map[i * nx + jj] = h;
                    }
                }
            }
        }
    }
    let n = (nx * nz) as f64;
    let mean = map.iter().sum::<f64>() / n;
    let sd = (map.iter().map(|h| (h - mean).powi(2)).sum::<f64>() / n).sqrt();
    (mean, sd, 100.0 * sd / mean)
}

/// `AggregateSize.calculateAggregateSizes`: sizes of the connected groups
/// of cells joined by cell-cell bonds (cells without bonds are skipped).
pub fn aggregate_sizes(w: &World) -> Vec<usize> {
    let n = w.agents.len();
    let mut parent: Vec<usize> = (0..n).collect();
    fn find(p: &mut [usize], x: usize) -> usize {
        let mut r = x;
        while p[r] != r {
            r = p[r];
        }
        let mut y = x;
        while p[y] != r {
            let nx = p[y];
            p[y] = r;
            y = nx;
        }
        r
    }
    let mut bonded = vec![false; n];
    for b in &w.bonds {
        let Some(bb) = b.b else { continue };
        if matches!(b.kind, BondKind::Spine | BondKind::Branch) {
            continue;
        }
        let (x, y) = (
            w.nodes[b.a as usize].agent as usize,
            w.nodes[bb as usize].agent as usize,
        );
        if w.agents[x].kind != AgentKind::Cell || w.agents[y].kind != AgentKind::Cell {
            continue;
        }
        bonded[x] = true;
        bonded[y] = true;
        let (rx, ry) = (find(&mut parent, x), find(&mut parent, y));
        if rx != ry {
            parent[rx] = ry;
        }
    }
    let mut count = std::collections::BTreeMap::new();
    for i in 0..n {
        if bonded[i] {
            *count.entry(find(&mut parent, i)).or_insert(0usize) += 1;
        }
    }
    count.into_values().collect()
}

/// Mean aggregate size (`AggregateSize.getAverageAggregateSize`).
pub fn mean_aggregate_size(w: &World) -> f64 {
    let s = aggregate_sizes(w);
    if s.is_empty() {
        0.0
    } else {
        s.iter().sum::<usize>() as f64 / s.len() as f64
    }
}

/// `RadialDistributonFunction.currentValue`: pair counts in shells of width
/// `dr` up to `r_max`, normalised per cell and shell area (Java's formula,
/// including its integer division `count / cells`, is replaced by real
/// division).
pub fn radial_distribution(w: &World, dr: f64, r_max: f64) -> Vec<(f64, f64)> {
    let cells: Vec<V3> = w
        .agents
        .iter()
        .filter(|a| a.kind == AgentKind::Cell)
        .map(|a| w.nodes[a.parent()].body.position)
        .collect();
    let nb = (r_max / dr).ceil() as usize;
    let mut hist = vec![0usize; nb];
    for i in 0..cells.len() {
        for j in i + 1..cells.len() {
            let d = vec3::norm(vec3::sub(cells[i], cells[j]));
            let k = (d / dr) as usize;
            if k < nb && d > k as f64 * dr {
                hist[k] += 1;
            }
        }
    }
    let n = cells.len().max(1) as f64;
    (0..nb)
        .map(|k| {
            let r = k as f64 * dr;
            let shell = 4.0 * std::f64::consts::PI * r * r * dr;
            (
                r,
                if shell > 0.0 {
                    hist[k] as f64 / n / shell
                } else {
                    0.0
                },
            )
        })
        .collect()
}

/// `BondDetector.count`: (cells, bonded, unbonded, bonds on cells, K),
/// K = bonds / unbonded^2 (or bonds if none are unbonded).
pub fn bond_statistics(w: &World) -> (usize, usize, usize, usize, f64) {
    let mut per = vec![0usize; w.agents.len()];
    for b in &w.bonds {
        per[w.nodes[b.a as usize].agent as usize] += 1;
        if let Some(x) = b.b {
            per[w.nodes[x as usize].agent as usize] += 1;
        }
    }
    let (mut cells, mut bonded, mut bonds) = (0, 0, 0);
    for (i, a) in w.agents.iter().enumerate() {
        if a.kind != AgentKind::Cell {
            continue;
        }
        cells += 1;
        bonds += per[i];
        if per[i] > 0 {
            bonded += 1;
        }
    }
    let unbonded = cells - bonded;
    let k = if unbonded == 0 {
        bonds as f64
    } else {
        bonds as f64 / (unbonded as f64).powi(2)
    };
    (cells, bonded, unbonded, bonds, k)
}
