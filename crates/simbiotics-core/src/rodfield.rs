//! Harmonic rod-rod attraction - the `rod_harmonic_adhesion` force.
//!
//! Port extension (not in Java). A force FIELD between rods (bacillus
//! agents), not a set of bonds: nothing is stored between steps, nothing
//! forms or breaks. Every step, every pair of rods whose surfaces come within
//! `range` attracts through three point pairs spread along the part of the
//! rods that overlaps:
//!
//! ```text
//! overlap   = rod b projected onto rod a's axis, clipped to rod a: [lo, hi]
//! samples   s_i = lo, (lo + hi)/2, hi on rod a; P_b,i = the FACING point
//!           of rod b, the one whose projection onto a's axis is P_a,i.
//!           b straight across a's axis (zero-width projection): b's two
//!           ends and middle, all facing the one point of a.
//!           No overlap (tip to tip, a T past a tip): all three samples are
//!           the segments' single closest-point pair.
//! d_i       = |P_b,i - P_a,i|,  g_i = d_i - r_a - r_b      (surface gap)
//! F_i       = (strength * e / 3) * max(d_i - rest_length, 0)  along a -> b,
//!           only while g_i < range
//! ```
//!
//! i.e. the gradient of `U = sum_i (k/6) (d_i - rest_length)^2` with
//! `k = strength * e` and `e` the mean of the two cells' `eps_level`. Each
//! F_i is split between its rod's end nodes by the lever rule, so an
//! off-centre pull turns the rod; pulling at three points along the overlap
//! makes a crossed or angled pair turn towards lying side by side (more of
//! the two rods close = lower energy). Tension only: at or below the rest
//! length the field is slack and the collision force alone pushes back.
//!
//! The pair is evaluated from its lower-index rod (rod a); forces are equal
//! and opposite along the line between the points, so momentum and angular
//! momentum are conserved.
//!
//! This module also holds the segment geometry, the lever split and the
//! rod-centre grid used to find candidate pairs; the world-level pass lives
//! in `world.rs` (`rod_harmonic_adhesion`).

use crate::boundary::Bounds;
use crate::vec3::{self, V3};

/// Parameters of `rod_harmonic_adhesion`.
#[derive(Clone, Copy, Debug, PartialEq)]
pub struct Params {
    /// Surface gap (um) under which a point pair attracts.
    pub range: f64,
    /// Spring constant at `e = 1` (shared between the three points).
    pub strength: f64,
    /// Axis-to-axis rest length (um); `r_a + r_b` = the rods touching.
    pub rest_length: f64,
}

/// Number of point pairs per rod pair.
pub const SAMPLES: usize = 3;

/// The three sample pairs `(s, t)` (fractions along rod a and rod b).
///
/// `a0`, `da` = rod a's node 0 and `node1 - node0`; same for b, with b
/// already in a's periodic frame.
pub fn samples(a0: V3, da: V3, b0: V3, db: V3) -> [(f64, f64); SAMPLES] {
    let la2 = vec3::dot(da, da);
    if la2 > 1e-12 {
        let sb0 = vec3::dot(vec3::sub(b0, a0), da) / la2;
        let sb1 = vec3::dot(vec3::sub(vec3::add(b0, db), a0), da) / la2;
        let lo = sb0.min(sb1).max(0.0);
        let hi = sb0.max(sb1).min(1.0);
        let span = sb1 - sb0;
        if lo <= hi && span.abs() > 1e-9 {
            let mut out = [(0.0, 0.0); SAMPLES];
            for (k, s) in [lo, 0.5 * (lo + hi), hi].into_iter().enumerate() {
                // the point of b facing s (pairing nearest points instead
                // would bunch all three at b's near tip and turn angled rods
                // AWAY from parallel)
                out[k] = (s, ((s - sb0) / span).clamp(0.0, 1.0));
            }
            return out;
        }
        if lo <= hi {
            // b straight across a's axis: its whole length faces one point
            // of a (the limit of the case above as the width goes to 0)
            let s = sb0.clamp(0.0, 1.0);
            return [(s, 0.0), (s, 0.5), (s, 1.0)];
        }
    }
    let st = closest_fractions(a0, vec3::add(a0, da), b0, vec3::add(b0, db));
    [st; SAMPLES]
}

/// Force contributions of one rod pair: `(s, t, F)` with `F` acting on rod
/// a at fraction `s` (rod b gets `-F` at `t`). Zero-force samples are left
/// out. `e` is the pair's EPS level (mean of the two cells', 0..1).
pub fn pair_forces(
    p: &Params,
    a0: V3,
    da: V3,
    ra: f64,
    b0: V3,
    db: V3,
    rb: f64,
    e: f64,
) -> Vec<(f64, f64, V3)> {
    let (f, n) = pair_forces_fixed(p, a0, da, ra, b0, db, rb, e);
    f[..n].to_vec()
}

/// [`pair_forces`] without allocating: the first `n` entries of the array
/// are the contributions (used by the world-level pass, once per pair per
/// step).
#[allow(clippy::too_many_arguments)]
pub fn pair_forces_fixed(
    p: &Params,
    a0: V3,
    da: V3,
    ra: f64,
    b0: V3,
    db: V3,
    rb: f64,
    e: f64,
) -> ([(f64, f64, V3); SAMPLES], usize) {
    let mut out = [(0.0, 0.0, [0.0; 3]); SAMPLES];
    let mut n = 0;
    let k = p.strength * e.clamp(0.0, 1.0) / SAMPLES as f64;
    if k == 0.0 {
        return (out, 0);
    }
    for (s, t) in samples(a0, da, b0, db) {
        let line = vec3::sub(at(b0, db, t), at(a0, da, s));
        let d = vec3::norm(line);
        if d - ra - rb >= p.range || d <= p.rest_length {
            continue;
        }
        out[n] = (s, t, vec3::scale(k * (d - p.rest_length) / d, line));
        n += 1;
    }
    (out, n)
}

/// Mean EPS level of a rod pair's two cells.
#[inline]
pub fn pair_eps(eps_a: f64, eps_b: f64) -> f64 {
    0.5 * (eps_a + eps_b)
}

/// Point at fraction `s` along `p0 -> p1` (`d01 = p1 - p0`).
#[inline]
pub fn at(p0: V3, d01: V3, s: f64) -> V3 {
    vec3::add(p0, vec3::scale(s, d01))
}

/// Closest points of segments `p1 -> q1` and `p2 -> q2` (Ericson, Real-Time
/// Collision Detection 5.1.9). Returns the fractions `(s, t)` in [0, 1].
pub fn closest_fractions(p1: V3, q1: V3, p2: V3, q2: V3) -> (f64, f64) {
    const EPS: f64 = 1e-12;
    let d1 = vec3::sub(q1, p1);
    let d2 = vec3::sub(q2, p2);
    let r = vec3::sub(p1, p2);
    let a = vec3::dot(d1, d1);
    let e = vec3::dot(d2, d2);
    let f = vec3::dot(d2, r);
    if a <= EPS && e <= EPS {
        return (0.0, 0.0);
    }
    if a <= EPS {
        return (0.0, (f / e).clamp(0.0, 1.0));
    }
    let c = vec3::dot(d1, r);
    if e <= EPS {
        return ((-c / a).clamp(0.0, 1.0), 0.0);
    }
    let b = vec3::dot(d1, d2);
    let denom = a * e - b * b;
    let mut s = if denom > EPS * a * e {
        ((b * f - c * e) / denom).clamp(0.0, 1.0)
    } else {
        0.0 // parallel: any s works, pick the start (the field
        // samples the overlap instead in that case)
    };
    let mut t = (b * s + f) / e;
    if t < 0.0 {
        t = 0.0;
        s = (-c / a).clamp(0.0, 1.0);
    } else if t > 1.0 {
        t = 1.0;
        s = ((b - c) / a).clamp(0.0, 1.0);
    }
    (s, t)
}

/// Lever split of a force applied at fraction `s` along a rod:
/// `(1-s) F` on node 0, `s F` on node 1.
#[inline]
pub fn split(f: V3, s: f64) -> (V3, V3) {
    (vec3::scale(1.0 - s, f), vec3::scale(s, f))
}

/// Uniform grid over rod CENTRES, to find bonding candidates without
/// widening the node neighbour list (which would also make every collision
/// and pair-force pass scan far more neighbours).
///
/// Two rods can come within `range` of touching only if their centres are
/// within `L_a/2 + L_b/2 + r_a + r_b + range` <= `cell`, so with cells of
/// that size every candidate of a rod is in its own or the 26 adjacent cells.
/// Cells per `reach` along each axis in a `CentreGrid`.
///
/// Finer cells bound the reach sphere more tightly, but every extra cell per
/// axis costs a column, and a column costs a binary search into `entries` -
/// which is what the search actually spends its time on, not the candidates
/// it returns. Measured over a colony at the biofilm model's density
/// (`probe_cost::report_candidates_per_body`), per body:
///
/// | cells per reach | candidates | near + sort |
/// |---|---|---|
/// | 1 | 31.4 | 0.305 us |
/// | 2 | 21.3 | 0.729 us |
/// | 3 | 9.8  | 0.638 us |
///
/// so 1 wins: nine columns, and the z run inside each is still clipped to
/// the reach, which is where 103 candidates become 31.
const CELLS_PER_REACH: usize = 1;

/// Cells probed per axis: `2 * span + 1`, and `span <= CELLS_PER_REACH`
/// because `cell >= reach / CELLS_PER_REACH` always. Sizing the probe array
/// from the same constant keeps the two in step - at 3 cells per reach an
/// array of 5 silently truncated the probe and dropped real neighbours.
const AXIS_CELLS: usize = 2 * CELLS_PER_REACH + 1;

pub struct CentreGrid {
    /// Cell size per axis: `reach / CELLS_PER_REACH`, except on a periodic
    /// axis, where it is widened so a whole number of cells spans the box.
    cell: [f64; 3],
    /// Cells per axis on a PERIODIC axis, so the search wraps across the
    /// face; 0 on an axis that does not wrap.
    wrap: [i64; 3],
    /// The reach the grid was built for: the greatest centre separation at
    /// which the caller's pair law can do anything. `near` returns every
    /// item whose CELL comes within this distance of the query point, and
    /// nothing whose cell is further - see `near` for why that matters.
    reach: f64,
    /// Cells that `reach` spans on each axis: the probe half-width.
    span: [i64; 3],
    /// (cell key, item), sorted by key then item
    entries: Vec<(i64, u32)>,
}

impl CentreGrid {
    const BITS: i64 = 21; // 2^21 cells per axis, ample for any box

    /// Cell size and wrap count per axis. A periodic axis is cut into a
    /// whole number `n` of cells, each at least `cell` wide, so cell `n - 1`
    /// and cell `0` really are neighbours across the face: the box is then
    /// an exact multiple of the cell size, and `floor(x / cell) mod n` is
    /// the periodic cell index whatever the parity of `n`. An axis under
    /// three cells wide collapses to one cell, which simply makes every
    /// body on it a candidate - what the geometry says anyway.
    fn layout(cell: f64, bounds: &Bounds) -> ([f64; 3], [i64; 3]) {
        let size = bounds.size();
        let (mut c, mut wrap) = ([cell; 3], [0i64; 3]);
        for i in 0..3 {
            if !bounds.is_periodic(i) {
                continue;
            }
            let n = (size[i] / cell).floor() as i64;
            if n < 3 {
                c[i] = size[i].max(1e-9);
                wrap[i] = 1;
            } else {
                c[i] = size[i] / n as f64;
                wrap[i] = n;
            }
        }
        (c, wrap)
    }

    fn coord(&self, axis: usize, x: f64) -> i64 {
        let c = (x / self.cell[axis]).floor() as i64;
        if self.wrap[axis] > 0 {
            c.rem_euclid(self.wrap[axis])
        } else {
            c
        }
    }

    fn key(c: [i64; 3]) -> i64 {
        let off = 1i64 << (Self::BITS - 1);
        let m = (1i64 << Self::BITS) - 1;
        (((c[0] + off) & m) << (2 * Self::BITS)) | (((c[1] + off) & m) << Self::BITS) | ((c[2] + off) & m)
    }

    /// Shortest distance from a point `off` into its own cell to the slab of
    /// the cell `d` away on the same axis. Zero for the point's own cell.
    fn slab_dist(off: f64, cell: f64, d: i64) -> f64 {
        if d > 0 {
            d as f64 * cell - off
        } else if d < 0 {
            off - (d + 1) as f64 * cell
        } else {
            0.0
        }
    }

    /// Whether every cell on `axis` is inside the probe window, which happens
    /// on a periodic axis only a few cells wide. The window would then wrap
    /// onto the same cell twice, so the axis is walked once end to end
    /// instead, with distance 0 - conservative, and what the geometry of such
    /// a box says anyway.
    fn axis_full(&self, axis: usize) -> bool {
        self.wrap[axis] > 0 && 2 * self.span[axis] + 1 >= self.wrap[axis]
    }

    /// The cells to probe on `axis` and the SQUARED shortest distance from
    /// the query point to each, worked out once per query rather than once
    /// per column. `cell >= reach / CELLS_PER_REACH` always, so the span is
    /// at most CELLS_PER_REACH and at most 2 * span + 1 = 5 cells come back;
    /// an axis that wraps onto fewer cells than that is walked end to end
    /// with distance 0, and `axis_full` guarantees it has AXIS_CELLS or fewer.
    fn axis_probe(&self, axis: usize, base: i64, off: f64) -> ([(i64, f64); AXIS_CELLS], usize) {
        let mut out = [(0i64, 0.0f64); AXIS_CELLS];
        if self.axis_full(axis) {
            let n = self.wrap[axis] as usize;
            for (k, slot) in out.iter_mut().enumerate().take(n) {
                *slot = (k as i64, 0.0);
            }
            return (out, n);
        }
        let (s, w, cell) = (self.span[axis], self.wrap[axis], self.cell[axis]);
        let n = (2 * s + 1) as usize;
        debug_assert!(n <= AXIS_CELLS, "probe of {n} cells into {AXIS_CELLS} slots");
        for (k, slot) in out.iter_mut().enumerate().take(n) {
            let d = k as i64 - s;
            let dist = Self::slab_dist(off, cell, d);
            let c = if w > 0 { (base + d).rem_euclid(w) } else { base + d };
            *slot = (c, dist * dist);
        }
        (out, n)
    }

    /// Push every item in cells `(x, y, z0..=z1)`. The key packs x, y, z in
    /// that order, so for a fixed column the z cells are one contiguous run
    /// of `entries` and the whole run costs a single binary search.
    fn push_column(&self, x: i64, y: i64, z0: i64, z1: i64, out: &mut Vec<u32>) {
        let lo_key = Self::key([x, y, z0]);
        let hi_key = Self::key([x, y, z1]);
        let start = self.entries.partition_point(|e| e.0 < lo_key);
        for e in &self.entries[start..] {
            if e.0 > hi_key {
                break;
            }
            out.push(e.1);
        }
    }

    /// Build from `(item, centre)` pairs. `reach` is the greatest centre
    /// separation at which the caller's pair law can act; every caller
    /// already states it (`lmax + 2 r_max`, plus a bond range or cutoff).
    pub fn new(reach: f64, items: &[(u32, V3)], bounds: &Bounds) -> Self {
        let reach = reach.max(1e-9);
        // Cells FINER than the reach. One cell per reach would make the
        // 3x3x3 probe box 27 reach^3 against a 4.19 reach^3 sphere, and no
        // cell could ever be skipped, because from anywhere in the middle
        // cell a sphere of radius `reach` touches all 26 others. Halving
        // the cell lets whole columns fall outside the reach and be
        // skipped, which is where the saving comes from.
        // `key` packs each axis into BITS bits, so a cell index has to stay
        // inside that. Finer cells halve the headroom, so floor the cell at
        // the size that still fits the widest axis with room to spare. A
        // coarser cell only ever widens the search, never narrows it.
        let widest = bounds.size().iter().fold(0.0f64, |a, &b| a.max(b));
        let floor_cell = widest / (1i64 << (Self::BITS - 2)) as f64;
        let (cell, wrap) = Self::layout((reach / CELLS_PER_REACH as f64).max(floor_cell), bounds);
        let span = [
            (reach / cell[0]).ceil() as i64,
            (reach / cell[1]).ceil() as i64,
            (reach / cell[2]).ceil() as i64,
        ];
        let mut g = CentreGrid {
            cell,
            wrap,
            reach,
            span,
            entries: Vec::with_capacity(items.len()),
        };
        for &(i, p) in items {
            let c = [g.coord(0, p[0]), g.coord(1, p[1]), g.coord(2, p[2])];
            g.entries.push((Self::key(c), i));
        }
        g.entries.sort_unstable();
        g
    }

    /// Every item whose cell comes within `reach` of `p`, including the item
    /// at `p` itself, wrapping across periodic faces. No duplicates.
    ///
    /// This is a SUPERSET of the pairs the caller's law can act on and a
    /// subset of the old 3x3x3 box, so a caller that applies its own exact
    /// pair test - all of them do, and all of them sort what comes back -
    /// gets identical forces in an identical order, for less work.
    ///
    /// Columns are walked x, then y, then the z run: once two axes are
    /// fixed, the reach left for the third is `sqrt(reach^2 - dx^2 - dy^2)`,
    /// which gives the exact z range and skips the column outright when the
    /// first two already use the budget up.
    pub fn near(&self, p: V3, out: &mut Vec<u32>) {
        out.clear();
        let r2 = self.reach * self.reach;
        let (mut base, mut off) = ([0i64; 3], [0f64; 3]);
        for i in 0..3 {
            let f = (p[i] / self.cell[i]).floor();
            base[i] = f as i64;
            off[i] = p[i] - f * self.cell[i]; // where p sits inside its cell
        }
        let (ax, nx) = self.axis_probe(0, base[0], off[0]);
        let (ay, ny) = self.axis_probe(1, base[1], off[1]);
        let (az, nz) = self.axis_probe(2, base[2], off[2]);
        let z_full = self.axis_full(2);
        for &(x, dx2) in ax.iter().take(nx) {
            if dx2 > r2 {
                continue;
            }
            for &(y, dy2) in ay.iter().take(ny) {
                let left = r2 - dx2 - dy2;
                if left < 0.0 {
                    continue;
                }
                if z_full {
                    self.push_column(x, y, 0, self.wrap[2] - 1, out);
                    continue;
                }
                // The z cells still in reach are those whose slab distance
                // squared fits in what x and y have left. Distance grows
                // with |d| either side of the query's own cell, so they are
                // one contiguous run: find its ends by walking the five.
                let (mut lo, mut hi) = (usize::MAX, 0usize);
                for (k, &(_, dz2)) in az.iter().take(nz).enumerate() {
                    if dz2 <= left {
                        if lo == usize::MAX {
                            lo = k;
                        }
                        hi = k;
                    }
                }
                if lo == usize::MAX {
                    continue;
                }
                let s = self.span[2];
                let z0 = base[2] + lo as i64 - s;
                let z1 = base[2] + hi as i64 - s;
                match self.wrap[2] {
                    0 => self.push_column(x, y, z0, z1, out),
                    w => {
                        let (a, b) = (z0.rem_euclid(w), z1.rem_euclid(w));
                        if a <= b {
                            self.push_column(x, y, a, b, out);
                        } else {
                            // the run straddles the face: two runs, no overlap
                            self.push_column(x, y, a, w - 1, out);
                            self.push_column(x, y, 0, b, out);
                        }
                    }
                }
            }
        }
    }
}


// ---------------------------------------------------------------------------
// The `rod_harmonic_adhesion` force pass and its cached pair list.
//
// Lives here, with the `Params` and the pair geometry it uses, rather than in
// `world.rs`: the pass and the law it applies change together.
// ---------------------------------------------------------------------------

use crate::forces::Force;
use crate::world::World;

impl World {
    /// `rod_harmonic_adhesion`: the harmonic rod-rod field (see
    /// `crate::rodfield`). Walks the cached pair list (rebuilt when needed,
    /// see `rod_field_needs_rebuild`), in parallel over pairs for large
    /// lists; forces are summed in list order, so results do not depend on
    /// the thread count.
    pub(crate) fn rod_harmonic_adhesion(&mut self, fi: usize, threads: usize) {
        use crate::rodfield::{self as rf, pair_forces_fixed, Params};
        let (params, skin) = match self.forces[fi] {
            Force::RodHarmonicAdhesion {
                range,
                strength,
                rest_length,
                skin,
            } => (
                Params {
                    range,
                    strength,
                    rest_length,
                },
                skin,
            ),
            _ => return,
        };
        if self.rod_field_needs_rebuild(skin) {
            self.rebuild_rod_field_pairs(params.range + skin, threads);
        }
        if self.rod_field_pairs.is_empty() {
            return;
        }
        let nodes = &self.nodes;
        let agents = &self.agents;
        let bounds = &self.bounds;
        let eps = |a: usize| agents[a].property("eps_level").unwrap_or(0.0);
        // rod a's caps as (node0, node1, p0, d01 = p1 - p0, radius)
        let rod = |a: usize| {
            let (n0, n1) = Self::rod_caps(agents, a)?;
            let p0 = nodes[n0].body.position;
            let d01 = bounds.shortest_vector(nodes[n1].body.position, p0);
            Some((n0, n1, p0, d01, nodes[n0].body.radius()))
        };
        let pairs = &self.rod_field_pairs;
        let nth = if pairs.len() < 4096 {
            1
        } else {
            threads.max(1).min(pairs.len())
        };
        let chunk = pairs.len().div_ceil(nth).max(1);
        let (rod, eps) = (&rod, &eps);
        // per pair: the summed force on each of its four end nodes, and the
        // summed magnitudes of the point-pair forces there (contact pressure)
        let work = move |part: &[(u32, u32)]| {
            let mut out: Vec<(usize, V3, f64)> = Vec::with_capacity(part.len() * 4);
            for &(a, b) in part {
                let (a, b) = (a as usize, b as usize);
                // a rod that died since the build is skipped
                let (Some((a0n, a1n, pa0, da, rad_a)), Some((b0n, b1n, pb0, db, rad_b))) =
                    (rod(a), rod(b))
                else {
                    continue;
                };
                let e = rf::pair_eps(eps(a), eps(b));
                if e <= 0.0 {
                    continue;
                }
                // b in a's frame (no wrap inside a pair)
                let pb0l = vec3::add(pa0, bounds.shortest_vector(pb0, pa0));
                let (fs, n) = pair_forces_fixed(&params, pa0, da, rad_a, pb0l, db, rad_b, e);
                if n == 0 {
                    continue;
                }
                let mut f4 = [[0.0; 3]; 4];
                let mut p4 = [0.0; 4];
                for &(s, t, f) in &fs[..n] {
                    let (fa0, fa1) = rf::split(f, s);
                    let (fb0, fb1) = rf::split(vec3::scale(-1.0, f), t);
                    for (k, v) in [fa0, fa1, fb0, fb1].into_iter().enumerate() {
                        f4[k] = vec3::add(f4[k], v);
                        p4[k] += vec3::norm(v);
                    }
                }
                for (k, node) in [a0n, a1n, b0n, b1n].into_iter().enumerate() {
                    out.push((node, f4[k], p4[k]));
                }
            }
            out
        };
        let parts: Vec<Vec<(usize, V3, f64)>> = if nth == 1 {
            vec![work(pairs)]
        } else {
            std::thread::scope(|scope| {
                let hs: Vec<_> = pairs
                    .chunks(chunk)
                    .map(|part| scope.spawn(move || work(part)))
                    .collect();
                hs.into_iter()
                    .map(|h| h.join().expect("rod field thread"))
                    .collect()
            })
        };
        for part in parts {
            for (n, f, pressure) in part {
                self.scratch_force[n] = vec3::add(self.scratch_force[n], f);
                self.scratch_pressure[n] += pressure;
            }
        }
    }

    /// Number of rod pairs in the `rod_harmonic_adhesion` pair list.
    pub fn rod_field_pair_count(&self) -> usize {
        self.rod_field_pairs.len()
    }

    /// The rod pair list must be rebuilt if cells were added or removed, a
    /// new rod appeared, or some rod end has moved (plus any growth of its
    /// radius) by `skin / 2` or more since the last build. The distance
    /// between two rod axes changes by at most the largest move of their
    /// four ends, so until then no pair outside `range + skin` can come
    /// within `range`. `skin = 0` rebuilds every step.
    pub(crate) fn rod_field_needs_rebuild(&self, skin: f64) -> bool {
        if !self.rod_field_valid || self.rod_field_ref.len() != self.agents.len() {
            return true;
        }
        let limit = 0.5 * skin;
        for (a, reference) in self.rod_field_ref.iter().enumerate() {
            let now = Self::rod_caps(&self.agents, a).map(|(n0, n1)| {
                (
                    self.nodes[n0].body.position,
                    self.nodes[n1].body.position,
                    self.nodes[n0].body.radius(),
                )
            });
            match (reference, now) {
                (Some((p0, p1, r)), Some((q0, q1, rq))) => {
                    let moved = vec3::norm(self.bounds.shortest_vector(q0, *p0))
                        .max(vec3::norm(self.bounds.shortest_vector(q1, *p1)))
                        + (rq - r).max(0.0);
                    if moved >= limit {
                        return true;
                    }
                }
                (None, Some(_)) => return true,
                // died since the build: its pairs are skipped
                _ => {}
            }
        }
        false
    }

    /// Rebuild the rod pair list: every pair of living rods whose axes are
    /// within `cutoff` (surface gap), from a grid over rod centres, in
    /// parallel over rods; pairs are listed by lower rod index, then by the
    /// partner's index.
    pub(crate) fn rebuild_rod_field_pairs(&mut self, cutoff: f64, threads: usize) {
        use crate::rodfield::{self as rf, CentreGrid};
        let nodes = &self.nodes;
        let agents = &self.agents;
        let bounds = &self.bounds;
        self.rod_field_ref = (0..agents.len())
            .map(|a| {
                Self::rod_caps(agents, a).map(|(n0, n1)| {
                    (
                        nodes[n0].body.position,
                        nodes[n1].body.position,
                        nodes[n0].body.radius(),
                    )
                })
            })
            .collect();
        self.rod_field_valid = true;
        self.rod_field_builds += 1;
        // rods: (agent, p0, d01, radius)
        let rods: Vec<(usize, V3, V3, f64)> = (0..agents.len())
            .filter_map(|a| {
                let (n0, n1) = Self::rod_caps(agents, a)?;
                let p0 = nodes[n0].body.position;
                let d01 = bounds.shortest_vector(nodes[n1].body.position, p0);
                Some((a, p0, d01, nodes[n0].body.radius()))
            })
            .collect();
        if rods.len() < 2 {
            self.rod_field_pairs.clear();
            return;
        }
        let (lmax, rmax) = rods.iter().fold((0.0f64, 0.0f64), |(l, r), x| {
            (l.max(vec3::norm(x.2)), r.max(x.3))
        });
        let items: Vec<(u32, V3)> = rods
            .iter()
            .enumerate()
            .map(|(k, x)| (k as u32, bounds.into_bounds(rf::at(x.1, x.2, 0.5))))
            .collect();
        // two rods within `cutoff` have centres within
        // L_a/2 + L_b/2 + r_a + r_b + cutoff <= the cell size
        let grid = CentreGrid::new(lmax + 2.0 * rmax + cutoff, &items, bounds);
        let nth = if rods.len() < 1024 {
            1
        } else {
            threads.max(1).min(rods.len())
        };
        let chunk = rods.len().div_ceil(nth).max(1);
        let (rods, grid, items) = (&rods, &grid, &items);
        let work = move |lo: usize, hi: usize| {
            let mut out: Vec<(u32, u32)> = Vec::new();
            let mut near: Vec<u32> = Vec::new();
            for ka in lo..hi {
                let (ia, pa0, da, rad_a) = rods[ka];
                grid.near(items[ka].1, &mut near);
                near.sort_unstable();
                for &kb in &near {
                    if (kb as usize) <= ka {
                        continue;
                    }
                    let (ib, pb0, db, rad_b) = rods[kb as usize];
                    let pb0l = vec3::add(pa0, bounds.shortest_vector(pb0, pa0));
                    let (s, t) =
                        rf::closest_fractions(pa0, vec3::add(pa0, da), pb0l, vec3::add(pb0l, db));
                    let gap = vec3::norm(vec3::sub(rf::at(pb0l, db, t), rf::at(pa0, da, s)))
                        - rad_a
                        - rad_b;
                    if gap < cutoff {
                        out.push((ia as u32, ib as u32));
                    }
                }
            }
            out
        };
        let parts: Vec<Vec<(u32, u32)>> = if nth == 1 {
            vec![work(0, rods.len())]
        } else {
            std::thread::scope(|scope| {
                let hs: Vec<_> = (0..rods.len())
                    .step_by(chunk)
                    .map(|lo| {
                        let hi = (lo + chunk).min(rods.len());
                        scope.spawn(move || work(lo, hi))
                    })
                    .collect();
                hs.into_iter()
                    .map(|h| h.join().expect("rod pair list thread"))
                    .collect()
            })
        };
        self.rod_field_pairs = parts.concat();
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    const R: f64 = 0.4;

    fn cross(a: V3, b: V3) -> V3 {
        [
            a[1] * b[2] - a[2] * b[1],
            a[2] * b[0] - a[0] * b[2],
            a[0] * b[1] - a[1] * b[0],
        ]
    }

    fn params() -> Params {
        Params {
            range: 5.0,
            strength: 3.0,
            rest_length: 2.0 * R,
        }
    }

    /// Net force and net torque (about the origin) on rods a and b.
    fn totals(f: &[(f64, f64, V3)], a0: V3, da: V3, b0: V3, db: V3) -> (V3, V3, V3, V3) {
        let (mut fa, mut fb, mut ta, mut tb) = ([0.0; 3], [0.0; 3], [0.0; 3], [0.0; 3]);
        for &(s, t, v) in f {
            let pa = at(a0, da, s);
            let pb = at(b0, db, t);
            fa = vec3::add(fa, v);
            fb = vec3::sub(fb, v);
            ta = vec3::add(ta, cross(pa, v));
            tb = vec3::sub(tb, cross(pb, v));
        }
        (fa, fb, ta, tb)
    }

    #[test]
    fn parallel_rods_are_pulled_evenly_along_their_length() {
        let p = params();
        let (a0, da) = ([0.0, 0.0, 0.0], [2.0, 0.0, 0.0]);
        let (b0, db) = ([0.0, 0.0, 3.0], [2.0, 0.0, 0.0]);
        let f = pair_forces(&p, a0, da, R, b0, db, R, 1.0);
        assert_eq!(f.len(), 3);
        let s: Vec<f64> = f.iter().map(|x| x.0).collect();
        assert_eq!(s, vec![0.0, 0.5, 1.0], "ends and middle of the overlap");
        for &(_, _, v) in &f {
            // k/3 * (3 - 0.8), straight across
            assert!((v[2] - 1.0 * 2.2).abs() < 1e-12 && v[0].abs() < 1e-12);
        }
        // total = full k * stretch, and no torque about a's centre
        let (fa, _, _, _) = totals(&f, a0, da, b0, db);
        assert!((fa[2] - 3.0 * 2.2).abs() < 1e-12);
        let mut torque_about_centre = [0.0; 3];
        for &(s, _, v) in &f {
            let r = vec3::sub(at(a0, da, s), [1.0, 0.0, 0.0]);
            torque_about_centre = vec3::add(torque_about_centre, cross(r, v));
        }
        assert!(vec3::norm(torque_about_centre) < 1e-12);
    }

    #[test]
    fn forces_and_torques_balance() {
        let p = params();
        let (a0, da) = ([0.0, 0.0, 0.0], [2.0, 0.0, 0.0]);
        let (b0, db) = ([0.3, 0.1, 1.5], [1.2, 0.0, 1.6]); // angled, offset
        let f = pair_forces(&p, a0, da, R, b0, db, R, 0.7);
        assert!(!f.is_empty());
        let (fa, fb, ta, tb) = totals(&f, a0, da, b0, db);
        assert!(vec3::norm(vec3::add(fa, fb)) < 1e-12, "momentum");
        assert!(vec3::norm(vec3::add(ta, tb)) < 1e-12, "angular momentum");
    }

    #[test]
    fn angled_rods_feel_a_torque_towards_parallel() {
        // b crosses above a at 45 deg in the x-z plane, centred over a's
        // centre; the pull at the overlap's ends must turn b towards a (x).
        let p = params();
        let (a0, da) = ([-1.0, 0.0, 0.0], [2.0, 0.0, 0.0]);
        let h = std::f64::consts::FRAC_1_SQRT_2;
        let (b0, db) = ([-h, 0.0, 2.0 - h], [2.0 * h, 0.0, 2.0 * h]);
        let f = pair_forces(&p, a0, da, R, b0, db, R, 1.0);
        let centre_b = [0.0, 0.0, 2.0];
        let mut tau = [0.0; 3];
        for &(_, t, v) in &f {
            let r = vec3::sub(at(b0, db, t), centre_b);
            tau = vec3::sub(tau, cross(r, v)); // b gets -v
        }
        // b points along +x+z; turning it towards +x is a rotation about +y
        // (x-z plane, z -> x), i.e. positive y torque
        assert!(tau[1] > 1e-6, "torque {tau:?} should rotate b towards a");
    }

    #[test]
    fn perpendicular_t_is_the_limit_of_nearly_perpendicular() {
        let p = params();
        let (a0, da) = ([-1.0, 0.0, 0.0], [2.0, 0.0, 0.0]);
        // b points straight away from a's middle, its near tip 1 um off
        let f = pair_forces(&p, a0, da, R, [0.0, 0.0, 1.8], [0.0, 0.0, 2.0], R, 1.0);
        assert_eq!(f.len(), 3);
        let t: Vec<f64> = f.iter().map(|x| x.1).collect();
        assert_eq!(t, vec![0.0, 0.5, 1.0], "b's ends and middle");
        for &(s, _, v) in &f {
            assert!((s - 0.5).abs() < 1e-12 && v[0].abs() < 1e-12, "along b's axis");
        }
        // tilted by 1e-6 rad: the same forces, to first order
        let eps = 1e-6;
        let g = pair_forces(&p, a0, da, R, [0.0, 0.0, 1.8], [2.0 * eps, 0.0, 2.0], R, 1.0);
        let total = |x: &[(f64, f64, V3)]| x.iter().fold([0.0; 3], |acc, y| vec3::add(acc, y.2));
        assert!(vec3::norm(vec3::sub(total(&f), total(&g))) < 1e-4);
    }

    #[test]
    fn tip_to_tip_uses_the_single_closest_pair() {
        let p = params();
        let (a0, da) = ([0.0, 0.0, 0.0], [2.0, 0.0, 0.0]);
        let (b0, db) = ([5.0, 0.0, 0.0], [2.0, 0.0, 0.0]);
        let f = pair_forces(&p, a0, da, R, b0, db, R, 1.0);
        assert_eq!(f.len(), 3);
        for &(s, t, v) in &f {
            assert_eq!((s, t), (1.0, 0.0));
            assert!((v[0] - 1.0 * (3.0 - 0.8)).abs() < 1e-12);
        }
    }

    #[test]
    fn slack_at_contact_and_beyond_range_and_without_eps() {
        let p = params();
        let (a0, da) = ([0.0, 0.0, 0.0], [2.0, 0.0, 0.0]);
        let touching = ([0.0, 0.0, 0.8], [2.0, 0.0, 0.0]);
        assert!(pair_forces(&p, a0, da, R, touching.0, touching.1, R, 1.0).is_empty());
        let overlapping = ([0.0, 0.0, 0.6], [2.0, 0.0, 0.0]);
        assert!(pair_forces(&p, a0, da, R, overlapping.0, overlapping.1, R, 1.0).is_empty());
        let far = ([0.0, 0.0, 0.8 + 5.01], [2.0, 0.0, 0.0]);
        assert!(pair_forces(&p, a0, da, R, far.0, far.1, R, 1.0).is_empty());
        let near = ([0.0, 0.0, 2.0], [2.0, 0.0, 0.0]);
        assert!(pair_forces(&p, a0, da, R, near.0, near.1, R, 0.0).is_empty());
    }

    #[test]
    fn closest_points_of_crossing_and_parallel_segments() {
        // crossing in plan view, rod b 1 um above rod a
        let (s, t) = closest_fractions(
            [-1.0, 0.0, 0.0],
            [1.0, 0.0, 0.0],
            [0.0, 1.0, -1.0],
            [0.0, 1.0, 1.0],
        );
        assert!((s - 0.5).abs() < 1e-12 && (t - 0.5).abs() < 1e-12);
        // end-to-end: closest are a's far end and b's near end
        let (s, t) = closest_fractions(
            [0.0, 0.0, 0.0],
            [1.0, 0.0, 0.0],
            [2.0, 0.0, 0.0],
            [3.0, 0.0, 0.0],
        );
        assert_eq!((s, t), (1.0, 0.0));
        // parallel, side by side: a valid pair with distance = separation
        let (p1, q1, p2, q2) = (
            [0.0, 0.0, 0.0],
            [2.0, 0.0, 0.0],
            [0.5, 0.0, 1.0],
            [2.5, 0.0, 1.0],
        );
        let (s, t) = closest_fractions(p1, q1, p2, q2);
        let d = vec3::norm(vec3::sub(
            at(p2, vec3::sub(q2, p2), t),
            at(p1, vec3::sub(q1, p1), s),
        ));
        assert!((d - 1.0).abs() < 1e-12);
    }

    #[test]
    fn lever_split_conserves_force_and_torque() {
        let f = [0.0, 0.0, 3.0];
        let s = 0.25;
        let (f0, f1) = split(f, s);
        assert!((f0[2] + f1[2] - 3.0).abs() < 1e-12);
        // moments about node 0 of a unit rod along x: s * F == f1 * 1
        assert!((f1[2] - s * 3.0).abs() < 1e-12);
    }

    #[test]
    fn centre_grid_finds_every_item_within_one_cell_and_no_far_ones() {
        let items: Vec<(u32, V3)> = vec![
            (0, [0.0, 0.0, 0.0]),
            (1, [4.9, 0.0, 0.0]),   // within one cell (5)
            (2, [-4.9, -4.9, 4.9]), // diagonal neighbour cell
            (3, [10.1, 0.0, 0.0]),  // two cells away
            (4, [-1e3, 0.0, 0.0]),  // far, negative coordinates
        ];
        let g = CentreGrid::new(5.0, &items, &Bounds::centred([1e6; 3]));
        let mut out = Vec::new();
        g.near([0.0, 0.0, 0.0], &mut out);
        out.sort_unstable();
        assert_eq!(out, vec![0, 1, 2]);
        g.near([-1e3, 0.0, 0.0], &mut out);
        assert_eq!(out, vec![4]);
    }

    /// On a periodic axis the search wraps: a body just inside one face is a
    /// candidate of a body just inside the opposite face.
    #[test]
    fn centre_grid_wraps_across_periodic_faces() {
        use crate::boundary::BoundaryKind;
        let mut b = Bounds::centred([60.0, 60.0, 60.0]);
        b.kinds[0] = [BoundaryKind::Cyclical; 2];
        let items = [
            (0u32, [29.5, 0.0, 0.0]),  // just inside the +x face
            (1u32, [-29.5, 0.0, 0.0]), // just inside the -x face, 1 um away
            (2u32, [0.0, 0.0, 0.0]),   // the middle of the box, cells away
        ];
        let g = CentreGrid::new(5.0, &items, &b);
        let mut out = Vec::new();
        g.near([29.5, 0.0, 0.0], &mut out);
        out.sort_unstable();
        assert!(out.contains(&1), "the wrapped neighbour is missing: {out:?}");
        assert!(!out.contains(&2), "the far body should not be a candidate: {out:?}");
        // the same box with solid faces does NOT wrap
        let g = CentreGrid::new(5.0, &items, &Bounds::centred([60.0; 3]));
        g.near([29.5, 0.0, 0.0], &mut out);
        assert!(!out.contains(&1), "a solid face must not wrap: {out:?}");
    }

    /// The reach, not the cell, is what bounds the search. A body in the
    /// corner of the old 3x3x3 box sits up to `sqrt(3) * reach` away, which
    /// no pair law of reach `reach` can act over, and is now skipped.
    #[test]
    fn centre_grid_skips_cells_the_reach_cannot_touch() {
        let items: Vec<(u32, V3)> = vec![
            (0, [0.0, 0.0, 0.0]),
            // 12.1 um away: inside the old one-cell-each-way box, far
            // outside a reach of 5
            (1, [7.0, 7.0, 7.0]),
        ];
        let g = CentreGrid::new(5.0, &items, &Bounds::centred([1e6; 3]));
        let mut out = Vec::new();
        g.near([0.0, 0.0, 0.0], &mut out);
        assert!(out.contains(&0), "the body at the query point is missing");
        assert!(
            !out.contains(&1),
            "a body 12.1 um away is beyond a reach of 5 and must be skipped: {out:?}"
        );
    }

    /// The tightening must not cost a real contact: a body on the body
    /// diagonal, inside the reach, lies in a cell no axis alone reaches and
    /// still has to come back.
    #[test]
    fn centre_grid_keeps_diagonal_neighbours_inside_the_reach() {
        let items: Vec<(u32, V3)> = vec![
            (0, [0.0, 0.0, 0.0]),
            (1, [2.8, 2.8, 2.8]),    // 4.85 um: inside a reach of 5
            (2, [-2.8, 2.8, -2.8]),  // the same, mirrored
        ];
        let g = CentreGrid::new(5.0, &items, &Bounds::centred([1e6; 3]));
        let mut out = Vec::new();
        g.near([0.0, 0.0, 0.0], &mut out);
        out.sort_unstable();
        assert_eq!(out, vec![0, 1, 2], "a diagonal pair inside the reach was dropped");
    }

    /// A column whose z run straddles a periodic face is walked as two runs.
    /// They must not overlap: `near` promises no duplicates, and every
    /// caller sums the forces of what comes back.
    #[test]
    fn centre_grid_returns_no_duplicates_when_a_run_straddles_a_face() {
        use crate::boundary::BoundaryKind;
        let mut b = Bounds::centred([60.0, 60.0, 60.0]);
        b.kinds[2] = [BoundaryKind::Cyclical; 2];
        let items = [
            (0u32, [0.0, 0.0, 3.0]),
            (1u32, [0.0, 0.0, -1.0]), // 4 um away, in a cell below the wrap
            (2u32, [0.0, 0.0, 29.0]), // across the face, 26 um away: too far
        ];
        let g = CentreGrid::new(5.0, &items, &b);
        let mut out = Vec::new();
        g.near([0.0, 0.0, 3.0], &mut out);
        let mut sorted = out.clone();
        sorted.sort_unstable();
        sorted.dedup();
        assert_eq!(sorted.len(), out.len(), "near returned duplicates: {out:?}");
        assert!(out.contains(&1), "the neighbour below the wrap is missing: {out:?}");
        assert!(!out.contains(&2), "a body 26 um away must not be a candidate: {out:?}");
    }
}

#[cfg(test)]
mod probe_cost {
    use super::*;
    use crate::boundary::Bounds;

    /// Not an assertion: prints what `near` actually returns for a colony at
    /// the density of the biofilm model, so the probe strategy can be judged
    /// on numbers rather than on a volume argument.
    #[test]
    fn report_candidates_per_body() {
        let (n, reach) = (462usize, 5.74f64);
        // a flat mound: disc of radius 33 um, 5 um tall, like the 3.5 h run
        let mut s = 12345u64;
        let mut rng = || {
            s = s.wrapping_mul(6364136223846793005).wrapping_add(1442695040888963407);
            ((s >> 33) as f64) / ((1u64 << 31) as f64)
        };
        let mut items: Vec<(u32, V3)> = Vec::new();
        for i in 0..n {
            let (r, th) = (33.0 * rng().sqrt(), 6.283185 * rng());
            items.push((i as u32, [r * th.cos(), 5.0 * rng(), r * th.sin()]));
        }
        let g = CentreGrid::new(reach, &items, &Bounds::centred([350.0, 50.0, 350.0]));
        let mut out = Vec::new();
        let mut tot = 0usize;
        for &(_, p) in &items {
            g.near(p, &mut out);
            tot += out.len();
        }
        // brute force: bodies whose CENTRE is within reach
        let mut truth = 0usize;
        for &(_, a) in &items {
            for &(_, b) in &items {
                let d = [a[0] - b[0], a[1] - b[1], a[2] - b[2]];
                if d[0] * d[0] + d[1] * d[1] + d[2] * d[2] <= reach * reach {
                    truth += 1;
                }
            }
        }
        println!(
            "CELLS_PER_REACH {CELLS_PER_REACH}: near returns {:.1} per body; \
             within reach {:.1}; old 3x3x3 rule would be ~103",
            tot as f64 / n as f64,
            truth as f64 / n as f64
        );
        // how long the candidate search itself costs, per body
        let reps = 200;
        let t0 = std::time::Instant::now();
        let mut sink = 0usize;
        for _ in 0..reps {
            for &(_, p) in &items {
                g.near(p, &mut out);
                out.sort_unstable();
                sink += out.len();
            }
        }
        let per = t0.elapsed().as_secs_f64() / (reps * n) as f64;
        println!("near + sort costs {:.3} us per body (sink {sink})", per * 1e6);

        // `truth` is checked pair by pair below, not through this mean
        let got = tot as f64 / n as f64;
        // `near` must never miss a body whose CENTRE is inside the reach:
        // those are exactly the pairs the caller's law can act on. Check it
        // pair by pair - comparing MEANS does not work, because the probe
        // also returns far bodies, so a truncated probe can drop real
        // neighbours and still average more than the truth. Sizing the
        // probe array below the span broke exactly this, silently.
        let mut missed = 0usize;
        for &(ia, a) in &items {
            g.near(a, &mut out);
            for &(ib, b) in &items {
                let d = [a[0] - b[0], a[1] - b[1], a[2] - b[2]];
                if d[0] * d[0] + d[1] * d[1] + d[2] * d[2] <= reach * reach
                    && !out.contains(&ib)
                {
                    if missed == 0 {
                        println!("  first miss: {ia} did not see {ib}");
                    }
                    missed += 1;
                }
            }
        }
        assert_eq!(missed, 0, "the probe dropped {missed} pairs inside the reach");
        // and it must stay well under the old 3x3x3 rule, or the tightening
        // has quietly stopped paying for itself
        assert!(got < 60.0, "the probe has widened back out: {got:.1} per body");
    }
}
