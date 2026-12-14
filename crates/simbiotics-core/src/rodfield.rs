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
pub struct CentreGrid {
    /// Cell size per axis: the size asked for, except on a periodic axis,
    /// where it is widened so a whole number of cells spans the box.
    cell: [f64; 3],
    /// Cells per axis on a PERIODIC axis, so the search wraps across the
    /// face; 0 on an axis that does not wrap.
    wrap: [i64; 3],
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

    /// The distinct cell coordinates to probe on `axis` around `c`: `c - 1`,
    /// `c`, `c + 1`, wrapped on a periodic axis and with repeats dropped (a
    /// box one or two cells wide wraps several offsets onto one cell).
    fn probes(&self, axis: usize, c: i64) -> ([i64; 3], usize) {
        let (mut out, mut k) = ([0i64; 3], 0usize);
        for d in -1..=1 {
            let v = if self.wrap[axis] > 0 {
                (c + d).rem_euclid(self.wrap[axis])
            } else {
                c + d
            };
            if !out[..k].contains(&v) {
                out[k] = v;
                k += 1;
            }
        }
        (out, k)
    }

    /// Build from `(item, centre)` pairs.
    pub fn new(cell: f64, items: &[(u32, V3)], bounds: &Bounds) -> Self {
        let (cell, wrap) = Self::layout(cell.max(1e-9), bounds);
        let mut g = CentreGrid {
            cell,
            wrap,
            entries: Vec::with_capacity(items.len()),
        };
        for &(i, p) in items {
            let c = [g.coord(0, p[0]), g.coord(1, p[1]), g.coord(2, p[2])];
            g.entries.push((Self::key(c), i));
        }
        g.entries.sort_unstable();
        g
    }

    /// Items in the (up to) 27 cells around `p`, including the item at `p`
    /// itself, wrapping across periodic faces.
    pub fn near(&self, p: V3, out: &mut Vec<u32>) {
        out.clear();
        let (px, nx) = self.probes(0, self.coord(0, p[0]));
        let (py, ny) = self.probes(1, self.coord(1, p[1]));
        let (pz, nz) = self.probes(2, self.coord(2, p[2]));
        for &x in &px[..nx] {
            for &y in &py[..ny] {
                for &z in &pz[..nz] {
                    let k = Self::key([x, y, z]);
                    let lo = self.entries.partition_point(|e| e.0 < k);
                    for e in &self.entries[lo..] {
                        if e.0 != k {
                            break;
                        }
                        out.push(e.1);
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
}
