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
    cell: f64,
    /// (cell key, item), sorted by key then item
    entries: Vec<(i64, u32)>,
}

impl CentreGrid {
    const BITS: i64 = 21; // 2^21 cells per axis, ample for any box

    fn coord(&self, x: f64) -> i64 {
        (x / self.cell).floor() as i64
    }

    fn key(c: [i64; 3]) -> i64 {
        let off = 1i64 << (Self::BITS - 1);
        let m = (1i64 << Self::BITS) - 1;
        (((c[0] + off) & m) << (2 * Self::BITS)) | (((c[1] + off) & m) << Self::BITS) | ((c[2] + off) & m)
    }

    /// Build from `(item, centre)` pairs.
    pub fn new(cell: f64, items: &[(u32, V3)]) -> Self {
        let mut g = CentreGrid {
            cell: cell.max(1e-9),
            entries: Vec::with_capacity(items.len()),
        };
        for &(i, p) in items {
            let c = [g.coord(p[0]), g.coord(p[1]), g.coord(p[2])];
            g.entries.push((Self::key(c), i));
        }
        g.entries.sort_unstable();
        g
    }

    /// Items in the 27 cells around `p` (including the item at `p` itself).
    pub fn near(&self, p: V3, out: &mut Vec<u32>) {
        out.clear();
        let c = [self.coord(p[0]), self.coord(p[1]), self.coord(p[2])];
        for dx in -1..=1 {
            for dy in -1..=1 {
                for dz in -1..=1 {
                    let k = Self::key([c[0] + dx, c[1] + dy, c[2] + dz]);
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
        let g = CentreGrid::new(5.0, &items);
        let mut out = Vec::new();
        g.near([0.0, 0.0, 0.0], &mut out);
        out.sort_unstable();
        assert_eq!(out, vec![0, 1, 2]);
        g.near([-1e3, 0.0, 0.0], &mut out);
        assert_eq!(out, vec![4]);
    }
}
