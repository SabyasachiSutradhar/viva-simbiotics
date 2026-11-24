//! Site-to-site spring bonds between cells - the `site_adhesion` force.
//!
//! Port extension (not in Java). Every cell carries binding SITES: a rod
//! (bacillus) has `sites` points evenly spaced along its spine, both ends
//! included (fractions `j / (sites - 1)`); a sphere has one, its centre. Each
//! site holds at most `slots` bonds.
//!
//! - **Forming.** Every `form_interval`, two sites of different cells whose
//!   surface gap `d - r_a - r_b` is under `range` bond with probability
//!   `1 - exp(-rate * e * interval)` (`e` = mean `eps_level` of the two
//!   cells). Rod with rod: any pair of their sites; rod with sphere: the rod
//!   site closest to the sphere's centre; sphere with sphere: the centres.
//!   At most one bond per pair of sites. When slots run short, the closest
//!   pairs bond first. A bond uses one slot at each of its two sites.
//! - **Force.** `F = strength * e * max(d - (r_a + r_b), 0)` along the line
//!   between the sites: rest length = the cells touching, tension only (the
//!   collision force handles overlap). A rod site's force is split between
//!   the rod's end nodes by its fraction along the spine.
//! - **Breaking.** When the surface gap is stretched beyond `range`.
//! - **Division.** A rod's old site `j` goes to the matching site of the
//!   half that holds it ([`divided_site`]); the middle site (odd `sites`)
//!   becomes the two new inner ends, and each of its bonds goes to the inner
//!   end nearer its partner. Sites in between start empty. A sphere's bonds
//!   stay with the parent; the daughter starts with none.
//!
//! This module holds the pure parts; the world-level passes (force, break,
//! form, divide, compact) live in `world.rs`.

use crate::rodfield::{at, split};
use crate::vec3::{self, V3};

/// Parameters of `site_adhesion`.
#[derive(Clone, Copy, Debug, PartialEq)]
pub struct Params {
    /// Surface gap (um) under which two sites bond and beyond which a bond
    /// breaks.
    pub range: f64,
    /// Spring constant at `e = 1`.
    pub strength: f64,
    /// Bonding rate (1/s) at `e = 1`, per pair of sites.
    pub rate: f64,
    /// Sites along a rod's spine, both ends included (>= 2).
    pub sites: usize,
    /// Maximum bonds per site (>= 1).
    pub slots: usize,
}

impl Params {
    /// Spring constant `strength * e`, `e` clamped to 0..1.
    pub fn stiffness(&self, e: f64) -> f64 {
        self.strength * e.clamp(0.0, 1.0)
    }

    /// Two sites may bond while their surface gap is under the range.
    pub fn can_form(&self, gap: f64) -> bool {
        gap < self.range
    }

    /// A bond breaks once its surface gap is beyond the range.
    pub fn breaks(&self, gap: f64) -> bool {
        gap > self.range
    }

    /// Probability that a free pair of sites in range bonds within
    /// `interval` seconds (Poisson).
    pub fn form_probability(&self, e: f64, interval: f64) -> f64 {
        1.0 - (-self.rate * e.clamp(0.0, 1.0) * interval).exp()
    }

    /// Fraction along a rod's spine of site `j`.
    pub fn fraction(&self, j: usize) -> f64 {
        if self.sites <= 1 {
            0.0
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
/// agents' stable ids (used in the key).
#[derive(Clone, Copy, Debug, PartialEq)]
pub struct SiteBond {
    pub a: u32,
    pub b: u32,
    pub id_a: u64,
    pub id_b: u64,
    pub sa: u16,
    pub sb: u16,
}

impl SiteBond {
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

/// Where a rod's old site `j` (of `n`) goes at division. The parent keeps
/// the node-1 half (its new node 0 is the inner end), the daughter the
/// node-0 half (its node 0 is the inner end too, its node 1 the old node 0).
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum SiteMove {
    Parent(u16),
    Daughter(u16),
    /// The middle site: becomes site 0 (the inner end) of parent or
    /// daughter, whichever is nearer the bond's partner.
    Middle,
}

pub fn divided_site(n: usize, j: usize) -> SiteMove {
    let twice = 2 * j as i64 - (n as i64 - 1);
    if twice > 0 {
        SiteMove::Parent(twice as u16)
    } else if twice < 0 {
        SiteMove::Daughter((n as i64 - 1 - 2 * j as i64) as u16)
    } else {
        SiteMove::Middle
    }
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
        // forms only where it holds
        assert!(p.can_form(0.99) && !p.can_form(1.0));
    }

    #[test]
    fn stiffness_and_rate_follow_eps() {
        let p = params();
        assert_eq!(p.stiffness(0.0), 0.0);
        assert!((p.stiffness(0.5) - 1.0).abs() < 1e-12);
        assert!((p.stiffness(3.0) - 2.0).abs() < 1e-12, "e clamped");
        assert_eq!(p.form_probability(0.0, 1.0), 0.0);
        assert!((p.form_probability(1.0, 1.0) - (1.0 - (-1.0f64).exp())).abs() < 1e-12);
    }

    #[test]
    fn sites_are_evenly_spaced_and_forces_split_by_fraction() {
        let p = params();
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
        assert_eq!(f[0], (7, [0.0, 0.0, 2.0]));
        assert_eq!(f[1], (8, [0.0, 0.0, 2.0]));
        let (f, _) = rod.spread(&p, 2, [0.0, 0.0, 4.0]);
        assert_eq!((f[0].1[2], f[1].1[2]), (0.0, 4.0), "end site: all on node 1");
        let sphere = SiteBody::Sphere {
            n: 3,
            p: [1.0, 2.0, 3.0],
            r: 0.5,
        };
        assert_eq!(sphere.n_sites(&p), 1);
        assert_eq!(sphere.spread(&p, 0, [1.0, 0.0, 0.0]).1, 1);
    }

    #[test]
    fn division_maps_sites_to_the_half_that_holds_them() {
        // 3 sites: ends stay on their side, the middle splits
        assert_eq!(divided_site(3, 2), SiteMove::Parent(2));
        assert_eq!(divided_site(3, 0), SiteMove::Daughter(2));
        assert_eq!(divided_site(3, 1), SiteMove::Middle);
        // 5 sites: 0, .25, .5, .75, 1 -> even sites of the halves
        assert_eq!(divided_site(5, 3), SiteMove::Parent(2));
        assert_eq!(divided_site(5, 4), SiteMove::Parent(4));
        assert_eq!(divided_site(5, 1), SiteMove::Daughter(2));
        assert_eq!(divided_site(5, 0), SiteMove::Daughter(4));
        assert_eq!(divided_site(5, 2), SiteMove::Middle);
        // 4 sites: no middle
        assert_eq!(divided_site(4, 2), SiteMove::Parent(1));
        assert_eq!(divided_site(4, 1), SiteMove::Daughter(1));
        assert_eq!(divided_site(4, 0), SiteMove::Daughter(3));
        assert_eq!(divided_site(4, 3), SiteMove::Parent(3));
    }

    #[test]
    fn keys_are_order_independent() {
        let b = SiteBond {
            a: 0,
            b: 1,
            id_a: 9,
            id_b: 4,
            sa: 2,
            sb: 0,
        };
        assert_eq!(b.key(), site_key((4, 0), (9, 2)));
    }
}
