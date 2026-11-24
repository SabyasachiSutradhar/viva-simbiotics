//! Chemistry: `library.chemistry.Chemical` + the extracellular field
//! (`cx3dp.physics.diffusion.DiffusionNode` leaves solved by
//! `library.physics.systems.diffusion.{StandardDiffusion, StaticField}`).
//!
//! ## The field
//! Java keeps an octree of diffusion nodes inside each partition and refines
//! it to `node_depth`. `World.getGridCellSize` = world width / 2^depth, so
//! the leaves form a uniform grid. Here that grid is stored directly:
//! `2^depth` voxels per axis (depth 0 = one well-mixed voxel).
//!
//! Each voxel holds, per chemical, a committed `quantity` and a `future`
//! (Java `Chemical.quantity` / `future_quantity`). Everything that changes the
//! field during a step (secretion, membrane transport, diffusion, sources)
//! adds to `future`; `commit()` copies future -> quantity, clamped at 0
//! (`Chemical.applyCalculations`). Readers always see the committed value.
//!
//! ## Diffusion (StandardDiffusion.solve, explicit finite volume)
//! For every voxel and every face neighbour:
//! ```text
//! J      = D * (C_other - C_this) / distance
//! amount = J * cross_section * dt              (clamped to what is available)
//! future_this += amount
//! ```
//! preceded by first-order degradation `future -= k * quantity * dt`.
//! Walls are no-flux (a leaf only exchanges with existing neighbours).
//! Stable for `D * dt / h^2 <= 1/6`; `Field::stability_number` reports it.
//!
//! Units: length um, time s; a *quantity* is an amount (molecules or any
//! unit), a *concentration* is quantity / um^3.

use crate::vec3::{self, V3};

#[derive(Clone, Debug, PartialEq)]
pub struct ChemicalDef {
    pub name: String,
    /// um^2/s
    pub diffusion: f64,
    /// 1/s
    pub degradation: f64,
    /// `Chemical.diffusable`: false = intracellular only.
    pub diffusable: bool,
    pub colour: [u8; 4],
}

impl ChemicalDef {
    /// `new Chemical(id, D, k)` (diffusable).
    pub fn new(name: &str, diffusion: f64, degradation: f64) -> Self {
        ChemicalDef {
            name: name.to_string(),
            diffusion,
            degradation,
            diffusable: true,
            colour: [0, 255, 255, 255],
        }
    }
    /// `new Chemical(id)`: intracellular-only species with no diffusion/degradation.
    pub fn intracellular(name: &str) -> Self {
        ChemicalDef {
            name: name.to_string(),
            diffusion: 0.0,
            degradation: 0.0,
            diffusable: false,
            colour: [0, 255, 255, 255],
        }
    }
}

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum DiffusionMode {
    /// `StandardDiffusion`: diffuse + degrade every step.
    Standard,
    /// `StaticField`: concentrations exist but never change by themselves.
    Static,
}

#[derive(Clone, Debug)]
pub struct Field {
    pub mode: DiffusionMode,
    pub depth: u32,
    pub n: [usize; 3],
    pub h: [f64; 3],
    pub min: [f64; 3],
    /// quantity[chem][voxel]
    pub quantity: Vec<Vec<f64>>,
    pub future: Vec<Vec<f64>>,
}

impl Field {
    pub fn new(
        min: [f64; 3],
        max: [f64; 3],
        depth: u32,
        n_chem: usize,
        mode: DiffusionMode,
    ) -> Self {
        let per = 1usize << depth;
        let n = [per, per, per];
        let h = [
            (max[0] - min[0]) / per as f64,
            (max[1] - min[1]) / per as f64,
            (max[2] - min[2]) / per as f64,
        ];
        let nv = per * per * per;
        Field {
            mode,
            depth,
            n,
            h,
            min,
            quantity: vec![vec![0.0; nv]; n_chem],
            future: vec![vec![0.0; nv]; n_chem],
        }
    }

    pub fn n_voxels(&self) -> usize {
        self.n[0] * self.n[1] * self.n[2]
    }
    /// `World.getGridCellSize()`.
    pub fn voxel_size(&self) -> [f64; 3] {
        self.h
    }
    pub fn voxel_volume(&self) -> f64 {
        self.h[0] * self.h[1] * self.h[2]
    }
    pub fn add_chemical(&mut self) {
        let nv = self.n_voxels();
        self.quantity.push(vec![0.0; nv]);
        self.future.push(vec![0.0; nv]);
    }

    #[inline]
    pub fn idx(&self, i: usize, j: usize, k: usize) -> usize {
        i + self.n[0] * (j + self.n[1] * k)
    }
    #[inline]
    pub fn coords(&self, v: usize) -> [usize; 3] {
        let i = v % self.n[0];
        let j = (v / self.n[0]) % self.n[1];
        let k = v / (self.n[0] * self.n[1]);
        [i, j, k]
    }
    /// The voxel containing `p` (clamped into the grid).
    #[inline]
    pub fn voxel_of(&self, p: V3) -> usize {
        let mut c = [0usize; 3];
        for a in 0..3 {
            let f = ((p[a] - self.min[a]) / self.h[a]).floor();
            c[a] = f.clamp(0.0, (self.n[a] - 1) as f64) as usize;
        }
        self.idx(c[0], c[1], c[2])
    }
    pub fn centre(&self, v: usize) -> V3 {
        let c = self.coords(v);
        [
            self.min[0] + (c[0] as f64 + 0.5) * self.h[0],
            self.min[1] + (c[1] as f64 + 0.5) * self.h[1],
            self.min[2] + (c[2] as f64 + 0.5) * self.h[2],
        ]
    }
    /// Face neighbours of voxel `v` (2..6 of them; walls are no-flux).
    #[inline]
    pub fn neighbours(&self, v: usize) -> ([usize; 6], usize) {
        let c = self.coords(v);
        let mut out = [0usize; 6];
        let mut m = 0;
        for a in 0..3 {
            if c[a] > 0 {
                let mut d = c;
                d[a] -= 1;
                out[m] = self.idx(d[0], d[1], d[2]);
                m += 1;
            }
            if c[a] + 1 < self.n[a] {
                let mut d = c;
                d[a] += 1;
                out[m] = self.idx(d[0], d[1], d[2]);
                m += 1;
            }
        }
        (out, m)
    }

    // ---- reading (committed values) -------------------------------------

    pub fn quantity_at(&self, chem: usize, p: V3) -> f64 {
        self.quantity[chem][self.voxel_of(p)]
    }
    /// `DiffusionNode.getChemicalConcentration` (the voxel's value).
    pub fn concentration_at(&self, chem: usize, p: V3) -> f64 {
        self.quantity[chem][self.voxel_of(p)] / self.voxel_volume()
    }
    /// `getChemicalConcentrationInterpolated` (Shepard): weights 1/3^d over
    /// the voxel containing `p` and its face neighbours.
    pub fn sheppard_concentration(&self, chem: usize, p: V3) -> f64 {
        let v = self.voxel_of(p);
        let vol = self.voxel_volume();
        let w0 = 1.0 / 3f64.powf(vec3::norm(vec3::sub(self.centre(v), p)));
        let mut tw = w0;
        let mut ts = w0 * self.quantity[chem][v] / vol;
        let (nb, m) = self.neighbours(v);
        for &u in &nb[..m] {
            let w = 1.0 / 3f64.powf(vec3::norm(vec3::sub(self.centre(u), p)));
            tw += w;
            ts += w * self.quantity[chem][u] / vol;
        }
        ts / tw
    }
    /// `getChemicalGradient`: the vector from `p` to the centre of the face
    /// neighbour with the largest *increase* in concentration (zero if none
    /// increases). Not normalised - that is the Java behaviour.
    pub fn gradient(&self, chem: usize, p: V3) -> V3 {
        let v = self.voxel_of(p);
        let here = self.quantity[chem][v];
        let (nb, m) = self.neighbours(v);
        let mut best = 0.0;
        let mut dir = [0.0; 3];
        for &u in &nb[..m] {
            let d = (self.quantity[chem][u] - here) / self.voxel_volume();
            if d > best {
                best = d;
                dir = vec3::sub(self.centre(u), p);
            }
        }
        dir
    }
    pub fn total(&self, chem: usize) -> f64 {
        self.quantity[chem].iter().sum()
    }

    // ---- writing (future values) ----------------------------------------

    pub fn future_at(&self, chem: usize, p: V3) -> f64 {
        self.future[chem][self.voxel_of(p)]
    }
    /// `changeChemicalQuantity` - add to the future quantity.
    pub fn add_quantity(&mut self, chem: usize, p: V3, dq: f64) {
        let v = self.voxel_of(p);
        self.future[chem][v] += dq;
    }
    pub fn set_quantity(&mut self, chem: usize, p: V3, q: f64) {
        let v = self.voxel_of(p);
        self.future[chem][v] = q;
    }
    pub fn set_concentration(&mut self, chem: usize, p: V3, c: f64) {
        let v = self.voxel_of(p);
        self.future[chem][v] = c * self.voxel_volume();
    }
    pub fn set_quantity_everywhere(&mut self, chem: usize, q: f64) {
        self.future[chem].iter_mut().for_each(|x| *x = q);
    }
    pub fn set_concentration_everywhere(&mut self, chem: usize, c: f64) {
        let q = c * self.voxel_volume();
        self.set_quantity_everywhere(chem, q);
    }

    /// `D * dt / h^2` for the fastest-diffusing chemical; explicit FV is
    /// stable below 1/6.
    pub fn stability_number(&self, chems: &[ChemicalDef], dt: f64) -> f64 {
        let hmin = self.h[0].min(self.h[1]).min(self.h[2]);
        chems
            .iter()
            .filter(|c| c.diffusable)
            .map(|c| c.diffusion * dt / (hmin * hmin))
            .fold(0.0, f64::max)
    }

    /// One `StandardDiffusion.solve` sweep over all leaves (degradation, then
    /// face fluxes), writing into `future`. Voxels are independent, so the
    /// sweep is split across threads.
    pub fn solve(&mut self, chems: &[ChemicalDef], dt: f64, threads: usize) {
        if self.mode == DiffusionMode::Static {
            return;
        }
        let nv = self.n_voxels();
        let vol = self.voxel_volume();
        let geom = FieldGeom {
            n: self.n,
            h: self.h,
        };
        for (c, def) in chems.iter().enumerate() {
            let q = &self.quantity[c];
            let fut = &mut self.future[c];
            let k = def.degradation;
            let d = if def.diffusable { def.diffusion } else { 0.0 };
            if k == 0.0 && d == 0.0 {
                continue;
            }
            let threads = threads.max(1).min(nv);
            let chunk = nv.div_ceil(threads);
            std::thread::scope(|s| {
                for (t, out) in fut.chunks_mut(chunk).enumerate() {
                    let geom = &geom;
                    s.spawn(move || {
                        let lo = t * chunk;
                        for (off, f) in out.iter_mut().enumerate() {
                            let v = lo + off;
                            if k != 0.0 {
                                *f -= k * q[v] * dt;
                            }
                            if d == 0.0 {
                                continue;
                            }
                            let here = q[v] / vol;
                            let (nb, axes, m) = geom.neighbours_with_axis(v);
                            for x in 0..m {
                                let u = nb[x];
                                let a = axes[x];
                                let diff = q[u] / vol - here;
                                if diff == 0.0 {
                                    continue;
                                }
                                let dist = geom.h[a];
                                let cross = match a {
                                    0 => geom.h[1] * geom.h[2],
                                    1 => geom.h[0] * geom.h[2],
                                    _ => geom.h[0] * geom.h[1],
                                };
                                let mut amount = d * diff / dist * cross * dt;
                                if amount > 0.0 && q[u] < amount {
                                    amount = q[u];
                                }
                                if amount < 0.0 && q[v] < -amount {
                                    amount = -q[v];
                                }
                                *f += amount;
                            }
                        }
                    });
                }
            });
        }
    }

    /// `applyCalculations` on every voxel: quantity = max(future, 0).
    pub fn commit(&mut self) {
        for c in 0..self.quantity.len() {
            let (q, f) = (&mut self.quantity[c], &mut self.future[c]);
            for (a, b) in q.iter_mut().zip(f.iter_mut()) {
                if *b < 0.0 {
                    *b = 0.0;
                }
                *a = *b;
            }
        }
    }
}

/// Copyable grid geometry for the threaded solver.
#[derive(Clone, Copy)]
struct FieldGeom {
    n: [usize; 3],
    h: [f64; 3],
}

impl FieldGeom {
    #[inline]
    fn neighbours_with_axis(&self, v: usize) -> ([usize; 6], [usize; 6], usize) {
        let i = v % self.n[0];
        let j = (v / self.n[0]) % self.n[1];
        let k = v / (self.n[0] * self.n[1]);
        let c = [i, j, k];
        let idx = |c: [usize; 3]| c[0] + self.n[0] * (c[1] + self.n[1] * c[2]);
        let mut out = [0usize; 6];
        let mut ax = [0usize; 6];
        let mut m = 0;
        for a in 0..3 {
            if c[a] > 0 {
                let mut d = c;
                d[a] -= 1;
                out[m] = idx(d);
                ax[m] = a;
                m += 1;
            }
            if c[a] + 1 < self.n[a] {
                let mut d = c;
                d[a] += 1;
                out[m] = idx(d);
                ax[m] = a;
                m += 1;
            }
        }
        (out, ax, m)
    }
}

/// `library.chemistry.{ChemicalSource, ChemicalSink, ChemicalPool}` - devices
/// at a fixed point that add (rate * dt), remove (rate * dt), or hold a
/// concentration, every step.
#[derive(Clone, Debug, PartialEq)]
pub enum ChemicalInterface {
    Source {
        position: V3,
        chem: usize,
        rate: f64,
        active: bool,
    },
    Sink {
        position: V3,
        chem: usize,
        rate: f64,
        active: bool,
    },
    Pool {
        position: V3,
        chem: usize,
        concentration: f64,
        active: bool,
    },
}

impl ChemicalInterface {
    pub fn run(&self, field: &mut Field, dt: f64) {
        match *self {
            ChemicalInterface::Source {
                position,
                chem,
                rate,
                active,
            } if active => field.add_quantity(chem, position, rate * dt),
            ChemicalInterface::Sink {
                position,
                chem,
                rate,
                active,
            } if active => field.add_quantity(chem, position, -rate * dt),
            ChemicalInterface::Pool {
                position,
                chem,
                concentration,
                active,
            } if active => field.set_concentration(chem, position, concentration),
            _ => {}
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn field(depth: u32) -> Field {
        Field::new([-50.0; 3], [50.0; 3], depth, 1, DiffusionMode::Standard)
    }

    #[test]
    fn grid_cell_size_is_world_over_two_to_the_depth() {
        let f = field(3);
        assert_eq!(f.n, [8, 8, 8]);
        assert_eq!(f.voxel_size(), [12.5; 3]);
        assert_eq!(f.voxel_of([-50.0, -50.0, -50.0]), 0);
        assert_eq!(f.voxel_of([49.9, 49.9, 49.9]), 511);
    }

    #[test]
    fn diffusion_conserves_mass_without_degradation() {
        let mut f = field(3);
        let chems = [ChemicalDef::new("S", 10.0, 0.0)];
        f.set_quantity(0, [0.0; 3], 1000.0);
        f.commit();
        for _ in 0..500 {
            f.solve(&chems, 0.5, 2);
            f.commit();
        }
        assert!((f.total(0) - 1000.0).abs() < 1e-6);
        // spread out: the source voxel no longer holds most of it
        assert!(f.quantity_at(0, [0.0; 3]) < 100.0);
    }

    #[test]
    fn degradation_is_first_order() {
        let mut f = field(0);
        let chems = [ChemicalDef::new("S", 0.0, 0.1)];
        f.set_quantity_everywhere(0, 100.0);
        f.commit();
        for _ in 0..10 {
            f.solve(&chems, 0.1, 1);
            f.commit();
        }
        assert!((f.total(0) - 100.0 * 0.99f64.powi(10)).abs() < 1e-9);
    }

    #[test]
    fn static_field_never_changes() {
        let mut f = Field::new([0.0; 3], [10.0; 3], 2, 1, DiffusionMode::Static);
        f.set_quantity(0, [1.0; 3], 5.0);
        f.commit();
        f.solve(&[ChemicalDef::new("S", 100.0, 1.0)], 1.0, 1);
        f.commit();
        assert_eq!(f.total(0), 5.0);
    }

    #[test]
    fn gradient_points_up_the_slope() {
        let mut f = field(2);
        f.set_quantity(0, [30.0, 0.0, 0.0], 10.0);
        f.commit();
        let g = f.gradient(0, [5.0, 5.0, 5.0]);
        assert!(g[0] > 0.0);
    }
}
