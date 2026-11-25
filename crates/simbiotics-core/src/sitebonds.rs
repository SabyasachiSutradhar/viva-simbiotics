//! Site-to-site spring bonds between cells - the `site_adhesion` force.
//!
//! Port extension (not in Java). Every cell carries binding SITES: a rod
//! (bacillus) has `sites` of them along its spine (1: the middle; 2: the two
//! ends; n >= 2: evenly spaced, ends included, at fractions `j / (n - 1)`);
//! a sphere has one, its centre. Each site holds at most `slots` bonds, and
//! at most ONE bond to any given partner cell.
//!
//! - **Attachment.** Every `form_interval`, every free pair of sites of two
//!   different cells whose surface gap `d - r_a - r_b` is under `range`
//!   attaches with probability `1 - exp(-rate * e * interval)`, `e` = mean
//!   `eps_level` of the two cells (attachment scales with EPS). It does not
//!   matter which sites attach: attempts that compete for slots are
//!   committed in a fixed pseudo-random order.
//! - **Force.** `F = strength * e * max(d - (r_a + r_b), 0)` along the line
//!   between the sites: rest length = the cells touching, tension only (the
//!   collision force handles overlap). A rod site's force is split between
//!   the rod's end nodes by its fraction along the spine.
//! - **Detachment.** A bond detaches with the Bell (slip-bond) rate
//!   `k0 * exp(|F| / f0)`. It is simulated with a hazard budget: at
//!   attachment the bond draws `budget = -ln(u)` (unit exponential); every
//!   step it adds `rate * dt` to its accumulated `hazard` and detaches once
//!   `hazard >= budget`, which is exact for a rate that changes in time and
//!   needs no random numbers per step (an unloaded bond adds the constant
//!   `k0 * dt`, no `exp`). Bonds
//!   that cannot relax (diagonals, rods of different lengths, awkward
//!   angles) carry force and turn over faster, relaxed ones live ~`1 / k0`,
//!   so the bond network settles towards relaxed bonds. A bond whose surface
//!   gap exceeds `range` breaks at once.
//! - **Division.** Each bond of a dividing rod moves to the nearest site of
//!   the two new cells (ties, e.g. the middle site's two new inner ends,
//!   go to the one nearer the partner site); if that site is full or already
//!   bonded to the same partner, the bond is dropped. A sphere's bonds stay
//!   with the parent; the daughter starts with none.
//!
//! This module holds the pure parts; the world-level passes (force,
//! detachment, attachment, divide, compact) live in `world.rs`.

use crate::rodfield::{at, split};
use crate::vec3::{self, V3};

/// Parameters of `site_adhesion`.
#[derive(Clone, Copy, Debug, PartialEq)]
pub struct Params {
    /// Surface gap (um) under which two sites attach and beyond which a
    /// bond breaks.
    pub range: f64,
    /// Spring constant at `e = 1`.
    pub strength: f64,
    /// Attachment rate (1/s) at `e = 1`, per free pair of sites.
    pub rate: f64,
    /// Binding sites along a rod's spine (>= 1).
    pub sites: usize,
    /// Maximum bonds per site (>= 1).
    pub slots: usize,
    /// Detachment rate at zero force (1/s).
    pub k0: f64,
    /// Characteristic force of the force-dependent detachment (> 0).
    pub f0: f64,
}

impl Params {
    /// Spring constant `strength * e`, `e` clamped to 0..1.
    pub fn stiffness(&self, e: f64) -> f64 {
        self.strength * e.clamp(0.0, 1.0)
    }

    /// Two sites may attach while their surface gap is under the range.
    pub fn can_form(&self, gap: f64) -> bool {
        gap < self.range
    }

    /// A bond breaks at once beyond the range.
    pub fn breaks(&self, gap: f64) -> bool {
        gap > self.range
    }

    /// Probability that a free pair of sites in range attaches within
    /// `interval` seconds (Poisson, rate `rate * e`).
    pub fn form_probability(&self, e: f64, interval: f64) -> f64 {
        1.0 - (-self.rate * e.clamp(0.0, 1.0) * interval).exp()
    }

    /// Detachment rate under force `f`: `k0 * exp(|f| / f0)`.
    pub fn detach_rate(&self, f: f64) -> f64 {
        self.k0 * (f.abs() / self.f0).exp()
    }

    /// Probability that a bond under force `f` detaches within `dt`.
    pub fn detach_probability(&self, f: f64, dt: f64) -> f64 {
        1.0 - (-self.detach_rate(f) * dt).exp()
    }

    /// Fraction along a rod's spine of site `j` (one site: the middle).
    pub fn fraction(&self, j: usize) -> f64 {
        if self.sites <= 1 {
            0.5
        } else {
            j as f64 / (self.sites - 1) as f64
        }
    }
}

/// A site: (agent id, site index).
pub type Site = (u64, u16);
/// Order-independent key of a pair of sites.
pub type SiteKey = (Site, Site);

pub fn site_key(x: Site, y: Site) -> SiteKey {
    if x <= y {
        (x, y)
    } else {
        (y, x)
    }
}

/// One bond between site `sa` of agent `a` and site `sb` of agent `b`.
/// `a`, `b` are agent INDICES (remapped on compaction); `id_a`, `id_b` the
/// agents' stable ids (used in the key). `hazard` is the detachment hazard
/// accumulated since attachment, `budget` the unit-exponential draw it must
/// reach for the bond to detach.
#[derive(Clone, Copy, Debug, PartialEq)]
pub struct SiteBond {
    pub a: u32,
    pub b: u32,
    pub id_a: u64,
    pub id_b: u64,
    pub sa: u16,
    pub sb: u16,
    pub hazard: f64,
    pub budget: f64,
}

impl SiteBond {
    /// A new bond with no accumulated hazard and the given budget
    /// (`f64::INFINITY`: never detaches by the Bell rate).
    pub fn new(a: u32, b: u32, id_a: u64, id_b: u64, sa: u16, sb: u16, budget: f64) -> Self {
        SiteBond {
            a,
            b,
            id_a,
            id_b,
            sa,
            sb,
            hazard: 0.0,
            budget,
        }
    }

    pub fn key(&self) -> SiteKey {
        site_key((self.id_a, self.sa), (self.id_b, self.sb))
    }
}

/// A cell as seen by the site bonds.
#[derive(Clone, Copy, Debug, PartialEq)]
pub enum SiteBody {
    /// End nodes, node 0's position, `node1 - node0`, radius.
    Rod {
        n0: usize,
        n1: usize,
        p0: V3,
        d01: V3,
        r: f64,
    },
    /// The node, its position, radius.
    Sphere { n: usize, p: V3, r: f64 },
}

impl SiteBody {
    pub fn n_sites(&self, p: &Params) -> usize {
        match self {
            SiteBody::Rod { .. } => p.sites,
            SiteBody::Sphere { .. } => 1,
        }
    }

    pub fn radius(&self) -> f64 {
        match *self {
            SiteBody::Rod { r, .. } | SiteBody::Sphere { r, .. } => r,
        }
    }

    pub fn centre(&self) -> V3 {
        match *self {
            SiteBody::Rod { p0, d01, .. } => at(p0, d01, 0.5),
            SiteBody::Sphere { p, .. } => p,
        }
    }

    /// World position of site `j`.
    pub fn site(&self, p: &Params, j: usize) -> V3 {
        match *self {
            SiteBody::Rod { p0, d01, .. } => at(p0, d01, p.fraction(j)),
            SiteBody::Sphere { p: c, .. } => c,
        }
    }

    /// The force `f` applied at site `j`, as forces on the body's nodes:
    /// the first `n` entries of the array.
    pub fn spread(&self, p: &Params, j: usize, f: V3) -> ([(usize, V3); 2], usize) {
        match *self {
            SiteBody::Rod { n0, n1, .. } => {
                let (f0, f1) = split(f, p.fraction(j));
                ([(n0, f0), (n1, f1)], 2)
            }
            SiteBody::Sphere { n, .. } => ([(n, f), (n, [0.0; 3])], 1),
        }
    }
}

/// Result of evaluating one bond.
#[derive(Clone, Copy, Debug, PartialEq)]
pub enum Spring {
    /// The bond holds; the force on site a (site b gets the opposite).
    Holds(V3),
    /// Stretched beyond the range.
    Broken,
}

/// The spring between sites at `pa` (radius `ra`) and `pb` (radius `rb`),
/// `line = pb - pa` (periodic-wrapped), EPS level `e`.
pub fn spring(p: &Params, line: V3, ra: f64, rb: f64, e: f64) -> Spring {
    let d = vec3::norm(line);
    let rest = ra + rb;
    if p.breaks(d - rest) {
        return Spring::Broken;
    }
    if d <= rest {
        return Spring::Holds([0.0; 3]); // slack: collisions handle overlap
    }
    Spring::Holds(vec3::scale(p.stiffness(e) * (d - rest) / d, line))
}

/// Order of the candidate sites (indices into `dist`) a bond may move to at
/// division: nearest first; distances within 1e-6 um tie, and ties go to
/// the site nearer the bond's partner (`to_partner`).
pub fn division_order(dist: &[f64], to_partner: &[f64]) -> Vec<usize> {
    let mut order: Vec<usize> = (0..dist.len()).collect();
    order.sort_by(|&x, &y| {
        if (dist[x] - dist[y]).abs() <= 1e-6 {
            to_partner[x].total_cmp(&to_partner[y]).then(x.cmp(&y))
        } else {
            dist[x].total_cmp(&dist[y])
        }
    });
    order
}

#[cfg(test)]
mod tests {
    use super::*;

    fn params() -> Params {
        Params {
            range: 1.0,
            strength: 2.0,
            rate: 1.0,
            sites: 3,
            slots: 4,
            k0: 0.01,
            f0: 0.5,
        }
    }

    #[test]
    fn spring_pulls_to_contact_and_breaks_beyond_range() {
        let p = params();
        let (r, e) = (0.4, 0.5);
        let f = |d: f64| spring(&p, [d, 0.0, 0.0], r, r, e);
        assert_eq!(f(0.8), Spring::Holds([0.0; 3]), "rest = touching");
        assert_eq!(f(0.6), Spring::Holds([0.0; 3]), "slack in overlap");
        match f(1.3) {
            Spring::Holds(v) => assert!((v[0] - 2.0 * 0.5 * 0.5).abs() < 1e-12),
            Spring::Broken => panic!("broke inside range"),
        }
        assert!(matches!(f(1.79), Spring::Holds(_)), "gap 0.99 < range");
        assert_eq!(f(1.81), Spring::Broken, "gap 1.01 > range");
        assert!(p.can_form(0.99) && !p.can_form(1.0));
    }

    #[test]
    fn attachment_scales_with_eps_and_detachment_with_force() {
        let p = params();
        assert_eq!(p.form_probability(0.0, 1.0), 0.0, "no EPS, no attachment");
        assert!((p.form_probability(1.0, 1.0) - (1.0 - (-1.0f64).exp())).abs() < 1e-12);
        assert!(p.form_probability(0.5, 1.0) < p.form_probability(1.0, 1.0));
        // Bell: k0 at zero force, e-fold per f0
        assert!((p.detach_rate(0.0) - 0.01).abs() < 1e-15);
        assert!((p.detach_rate(0.5) - 0.01 * 1f64.exp()).abs() < 1e-12);
        assert!((p.detach_rate(1.0) - 0.01 * 2f64.exp()).abs() < 1e-12);
        assert!(p.detach_probability(1.0, 0.1) > p.detach_probability(0.0, 0.1));
        assert!(p.detach_probability(50.0, 1.0) <= 1.0);
    }

    #[test]
    fn sites_follow_n_and_forces_split_by_fraction() {
        let mut p = params();
        let rod = SiteBody::Rod {
            n0: 7,
            n1: 8,
            p0: [0.0, 0.0, 0.0],
            d01: [2.0, 0.0, 0.0],
            r: 0.4,
        };
        assert_eq!(rod.site(&p, 0), [0.0, 0.0, 0.0]);
        assert_eq!(rod.site(&p, 1), [1.0, 0.0, 0.0]);
        assert_eq!(rod.site(&p, 2), [2.0, 0.0, 0.0]);
        let (f, n) = rod.spread(&p, 1, [0.0, 0.0, 4.0]);
        assert_eq!(n, 2);
        assert_eq!((f[0], f[1]), ((7, [0.0, 0.0, 2.0]), (8, [0.0, 0.0, 2.0])));
        p.sites = 1;
        assert_eq!(rod.site(&p, 0), [1.0, 0.0, 0.0], "one site: the middle");
        p.sites = 2;
        assert_eq!((rod.site(&p, 0), rod.site(&p, 1)), ([0.0; 3], [2.0, 0.0, 0.0]));
        let sphere = SiteBody::Sphere {
            n: 3,
            p: [1.0, 2.0, 3.0],
            r: 0.5,
        };
        assert_eq!(sphere.n_sites(&p), 1);
        assert_eq!(sphere.spread(&p, 0, [1.0, 0.0, 0.0]).1, 1);
    }

    #[test]
    fn division_prefers_the_nearest_site_then_the_partner() {
        // nearest wins
        assert_eq!(division_order(&[0.4, 0.1, 2.0], &[9.0, 9.0, 0.0])[0], 1);
        // a tie (the middle's two new inner ends) goes to the one nearer
        // the partner
        assert_eq!(division_order(&[0.4, 0.4, 1.0], &[3.0, 1.0, 0.0])[..2], [1, 0]);
    }

    #[test]
    fn keys_are_order_independent() {
        let b = SiteBond::new(0, 1, 9, 4, 2, 0, f64::INFINITY);
        assert_eq!(b.key(), site_key((4, 0), (9, 2)));
    }
}
