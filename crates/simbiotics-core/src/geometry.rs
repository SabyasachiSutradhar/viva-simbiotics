//! Port of `simbiotics.plugs.base.Geometry` + `simbiotics.library.geometry.Sphere`.
//!
//! A `Sphere` is the physical body of a coccoid cell: position, velocity,
//! mass, diameter, density, and the per-step force/pressure bookkeeping that
//! the physics solver reads and writes.
//!
//! ## The `(4/3)` quirk (corrected by default, configurable)
//! Java `Geometry.setDiameter(d, update_mass=true)` computes
//! `setMass((4/3) * Math.PI * Math.pow(d/2, 3))`. In Java `4/3` is *integer*
//! division and equals `1`, so a 1 um sphere gets mass pi/8 = 0.393 instead of
//! the volume-consistent 0.524. Mass divides the force in the integrator, so
//! this changes the dynamics.
//!
//! **This port uses the volume-consistent `mass_prefactor = 4/3` by default**,
//! so that `mass == density * volume` holds and
//! `volume() == (4/3) * pi * r^3` is consistent with the mass a sphere is
//! given at birth. Set the constant `PORT_SPHERE_MASS_PREFACTOR = 1.0` to
//! reproduce Java's integer-division behaviour bit for bit.
//!
//! Why the default was flipped: with `mass_prefactor = 1` a freshly spawned
//! sphere has an implied density of 3/4, but `set_mass` recomputes the
//! diameter from `mass / density` with `density` still at its default of 1.
//! A cell's volume therefore dropped 25% on its first growth step, and because
//! `mitosis` compares against the birth volume recorded at spawn, the first
//! division happened at 8/3 (not 2) times the birth mass. Validation 04
//! measured both effects; with the 4/3 prefactor density is 1 from the start
//! and both artefacts disappear.

use crate::rng::Rng;
use crate::vec3::{self, V3, ZERO};

/// 6/pi as written in Java (`1.90985932`).
pub const SIX_OVER_PI: f64 = 1.909_859_32;

/// `Maths.radiusOfSphere(volume)`.
#[inline]
pub fn radius_of_sphere(volume: f64) -> f64 {
    (volume * SIX_OVER_PI).cbrt() / 2.0
}

/// `Maths.volumeOfSphere(radius)`.
#[inline]
pub fn volume_of_sphere(radius: f64) -> f64 {
    (4.0 / 3.0) * std::f64::consts::PI * radius * radius * radius
}

#[derive(Clone, Debug)]
pub struct Sphere {
    pub position: V3,          // mass_location
    pub previous_position: V3, // mass_previous_location
    pub velocity: V3,          // mass_velocity
    pub force: V3,             // force applied in the last integration
    pub diameter: f64,         // diam
    pub mass: f64,
    pub density: f64,
    pub birth_diameter: f64,
    pub birth_mass: f64,
    pub pressure: f64,
}

impl Sphere {
    /// `new Sphere(birth_diameter)` - reproduces the Java constructor chain:
    /// `setBirthMass(1); setMass(1); setDiameter(d); setBirthDiameter(d)`.
    pub fn new(birth_diameter: f64, mass_prefactor: f64) -> Self {
        let mut s = Sphere {
            position: ZERO,
            previous_position: ZERO,
            velocity: ZERO,
            force: ZERO,
            diameter: 1.0,
            mass: 1.0,
            density: 1.0,
            birth_diameter,
            birth_mass: 1.0,
            pressure: 0.0,
        };
        s.set_mass(1.0, true);
        s.set_diameter(birth_diameter, true, mass_prefactor);
        s
    }

    #[inline]
    pub fn radius(&self) -> f64 {
        self.diameter / 2.0
    }

    /// `Geometry.getVolume()`.
    #[inline]
    pub fn volume(&self) -> f64 {
        (4.0 / 3.0) * std::f64::consts::PI * self.diameter.powi(3) / 8.0
    }

    pub fn surface_area(&self) -> f64 {
        4.0 * std::f64::consts::PI * self.radius().powi(2)
    }

    /// `Geometry.setMass(mass, update_diameter)`.
    pub fn set_mass(&mut self, mass: f64, update_diameter: bool) {
        self.mass = mass;
        if update_diameter {
            self.set_diameter_by_target_volume(mass / self.density);
        }
    }

    /// `Sphere.setDiameterByTargetVolume(v, update_mass=false)`.
    pub fn set_diameter_by_target_volume(&mut self, target_volume: f64) {
        self.diameter = (target_volume * SIX_OVER_PI).cbrt();
    }

    /// `Geometry.setDiameter(d, update_mass)`; see module docs for the quirk.
    pub fn set_diameter(&mut self, diameter: f64, update_mass: bool, mass_prefactor: f64) {
        self.diameter = diameter;
        if update_mass {
            self.mass = mass_prefactor * std::f64::consts::PI * (diameter / 2.0).powi(3);
        }
    }

    /// `Geometry.setDensityByTargetDiameter(d)`: keep mass and diameter, set
    /// density so that a future `setMass(m, true)` gives diameter `d`.
    pub fn set_density_by_target_diameter(&mut self, target_diameter: f64) {
        self.density =
            ((4.0 / 3.0) * std::f64::consts::PI * target_diameter.powi(3) / 8.0) / self.mass;
    }

    /// `Geometry.changeMassByAmount(amount)` - grows the diameter with it.
    pub fn change_mass_by_amount(&mut self, amount: f64) {
        let m = self.mass + amount;
        self.set_mass(m, true);
    }

    /// `Sphere.containsPoint`.
    pub fn contains_point(&self, p: V3) -> bool {
        let d = vec3::sub(p, self.position);
        vec3::dot(d, d) < self.radius().powi(2)
    }

    /// `Sphere.divide(ratio)`: split mass `ratio : 1-ratio`, place the two
    /// daughters back-to-back along a random direction. `in_bounds` mirrors
    /// `world.positionIntoBounds` + `positionInBounds`. Returns the daughter,
    /// or `None` after 10 failed placement attempts (as in Java).
    pub fn divide(
        &mut self,
        ratio: f64,
        rng: &mut Rng,
        mut place: impl FnMut(V3) -> Option<V3>,
        mass_prefactor: f64,
    ) -> Option<Sphere> {
        let m1 = self.mass * ratio;
        let m2 = self.mass * (1.0 - ratio);
        let r1 = radius_of_sphere(m1 / self.density);
        let r2 = radius_of_sphere(m2 / self.density);
        let mut tries = 0;
        let (p1, p2) = loop {
            if tries > 10 {
                return None;
            }
            tries += 1;
            let dir = vec3::normalize(rng.random_unit_vector());
            let a = place(vec3::add(self.position, vec3::scale(r1, dir)));
            let b = place(vec3::add(self.position, vec3::scale(-r2, dir)));
            if let (Some(a), Some(b)) = (a, b) {
                break (a, b);
            }
        };
        let mut daughter = Sphere::new(self.birth_diameter, mass_prefactor);
        daughter.density = self.density;
        daughter.set_mass(m2, true);
        daughter.position = p2;
        daughter.previous_position = p2; // a new Java Sphere starts at rest
        self.set_mass(m1, true);
        self.position = p1;
        self.previous_position = p1;
        Some(daughter)
    }
}


// ---------------------------------------------------------------------------
// The `collisions_extended` / `collisions_complete` rod pass: segment-segment
// and point-segment contacts over the neighbour grid.
// ---------------------------------------------------------------------------

use crate::forces::Force;
use crate::morphology::Morphology;
use crate::agent::BondKind;
use crate::world::World;

impl World {
    /// Rod-rod (and, for `collisions_complete`, rod-sphere) contacts,
    /// parallel over rod spines. Each rod sums the forces on its own two end
    /// nodes from every overlapping rod; Java visits each pair once and
    /// pushes all four nodes, which gives the same totals. The pass walks the
    /// spine bonds (a compact array) rather than the agents.
    /// The EPS shell force, when it can safely ride along with the rod
    /// contact pass instead of running as a second pass over the same pairs.
    ///
    /// Returns its id and stiffness, or None when fusing would change what
    /// the model computes. Three conditions, each of them load-bearing:
    ///
    /// - the model must use `collisions_complete`. `capsule_collisions`
    ///   alone never looks at a sphere, while the shell force does.
    /// - every species feeling the shell must feel the contact force too,
    ///   or the fused loop would not visit its bodies at all.
    /// - every species feeling the shell must be a ROD. The contact pass is
    ///   driven by spines and so never forms a sphere-sphere pair, which the
    ///   standalone shell pass does handle.
    ///
    /// Fail any of them and the caller runs `eps_capsule_repulsion` as before.
    ///
    /// One boundary this does NOT cover: the fused loop is driven by spine
    /// bonds with `resting_length > 0`, while the standalone pass is driven
    /// by agents. A rod carrying a zero-length spine would therefore get the
    /// shell from one and not the other. No model makes one (a cell is born
    /// at `L_BIRTH`), so this is a note, not a guard.
    pub(crate) fn fused_eps(&self, contact_fid: &'static str) -> Option<(&'static str, f64)> {
        let ei = self
            .forces
            .iter()
            .position(|f| matches!(f, Force::EpsCapsule { .. }))?;
        let Force::EpsCapsule { stiffness, .. } = self.forces[ei] else {
            return None;
        };
        if !self
            .forces
            .iter()
            .any(|f| matches!(f, Force::CompleteCollisions { .. }))
        {
            return None;
        }
        let eid = self.forces[ei].id();
        for sp in &self.species {
            if sp.feels(eid)
                && (!sp.feels(contact_fid) || !matches!(sp.morphology, Morphology::Bacillus { .. }))
            {
                return None;
            }
        }
        Some((eid, stiffness))
    }

    pub(crate) fn capsule_collisions(&mut self, force_index: usize, threads: usize) {
        let rod_species: Vec<bool> = self
            .species
            .iter()
            .map(|sp| matches!(sp.morphology, Morphology::Bacillus { .. }))
            .collect();
        let fid = self.forces[force_index].id();
        let feels: Vec<bool> = self.species.iter().map(|sp| sp.feels(fid)).collect();
        // --- the EPS shell, riding along ---------------------------------
        // A matrix-wrapped pair meets two contact laws at two radii, and both
        // read the SAME closest points: `segment_closest` takes no radius at
        // all. Charging them from one solve here retires the separate
        // `eps_capsule_repulsion` pass, which was 64% of contact cost and
        // whose geometry was entirely a repeat of this one. `fused_eps` is
        // None when the two cannot be joined safely, and then that pass still
        // runs on its own.
        let eps_k = self.fused_eps(fid);
        // Shell thickness per NODE, zero where the species does not feel the
        // shell force, so a pair involving it is left to the body law alone.
        let shell_of: Vec<f64> = match eps_k {
            None => Vec::new(),
            Some((eid, _)) => self
                .nodes
                .iter()
                .map(|nd| {
                    if !self.species[nd.species as usize].feels(eid) {
                        return -1.0; // not a member of the shell force
                    }
                    self.agents
                        .get(nd.agent as usize)
                        .and_then(|a| a.property(crate::capsule::RADIUS))
                        .unwrap_or(0.0)
                        .max(0.0)
                })
                .collect(),
        };
        let eps_k = eps_k.map(|(_, k)| k);
        // spines of rods: (n0, n1)
        let spines: Vec<(u32, u32)> = self
            .bonds
            .iter()
            .filter(|b| b.kind == BondKind::Spine && b.resting_length > 0.0)
            .filter_map(|b| b.b.map(|x| (b.a, x)))
            .filter(|&(a, _)| {
                let sp = self.nodes[a as usize].species as usize;
                rod_species[sp] && feels[sp]
            })
            .collect();
        if spines.is_empty() {
            return;
        }
        // node -> its rod partner (u32::MAX if none)
        let mut partner = vec![u32::MAX; self.nodes.len()];
        for &(a, b) in &spines {
            partner[a as usize] = b;
            partner[b as usize] = a;
        }
        let (strength, sphere_k) = match self.forces[force_index] {
            Force::CompleteCollisions { k, .. } => (k, Some(k)),
            _ => (crate::forces::CAPSULE_COLLISION_K, None),
        };
        let nodes = &self.nodes;
        let bounds = &self.bounds;

        // --- candidate search over body CENTRES ---------------------------
        // Two capsules touch when the closest points of their AXES are
        // within r_a + r_b, and those points can lie anywhere along either
        // rod - so a pair may touch with all four end caps far apart. The
        // node neighbour list is built for contacts between single spheres
        // (reach ~ 2 r_max), so asking it for candidates silently drops
        // every contact whose caps are further apart than that: crossed
        // rods above ~2.3 um of spine, half-staggered parallel rods above
        // ~3.3 um. Search a grid over body centres instead, as `rodfield`
        // and the site-bond attachment pass already do. Bodies are the rods
        // of `spines`, then (for `collisions_complete`) every node that is
        // not part of a rod - spheres, chain nodes, EPS particles.
        let n_rods = spines.len();
        let mut items: Vec<(u32, V3)> = Vec::with_capacity(n_rods);
        let (mut lmax, mut rmax) = (0.0f64, 0.0f64);
        // Per body, the half length and radius of its own reach. The grid
        // cell is sized by the GLOBAL longest rod and fattest radius, so it
        // over-collects badly for the average pair; `reach` lets the inner
        // loop reject a candidate on its own numbers with one squared
        // distance, before paying for the closest-points geometry. The
        // radius kept here is the larger of the rod's two nodes, which is an
        // upper bound on both radii the force below can pick: `r_of` takes
        // the higher-id node, the sphere branch takes `n0`.
        let mut reach: Vec<(f64, f64)> = Vec::with_capacity(n_rods);
        // R_eff and shell membership per body, parallel to `items`
        let mut reff: Vec<f64> = Vec::with_capacity(n_rods);
        let mut shells: Vec<bool> = Vec::with_capacity(n_rods);
        let mut in_eps: Vec<bool> = Vec::with_capacity(n_rods);
        for (k, &(a, b)) in spines.iter().enumerate() {
            let (p0, p1) = (nodes[a as usize].body.position, nodes[b as usize].body.position);
            let d01 = bounds.shortest_vector(p1, p0);
            let len = vec3::norm(d01);
            lmax = lmax.max(len);
            let r = nodes[a as usize]
                .body
                .radius()
                .max(nodes[b as usize].body.radius());
            rmax = rmax.max(r);
            let centre = vec3::add(p0, vec3::scale(0.5, d01));
            items.push((k as u32, bounds.into_bounds(centre)));
            // `site_body` builds R_eff from node 0's radius, so match it
            // exactly; the body law keeps its own `r_of` convention below.
            let sh = shell_of.get(a as usize).copied().unwrap_or(-1.0);
            let member = sh >= 0.0;
            let re = if member {
                nodes[a as usize].body.radius() + sh
            } else {
                r
            };
            reff.push(re);
            shells.push(member && sh > 0.0);
            in_eps.push(member);
            rmax = rmax.max(re);
            reach.push((0.5 * len, r.max(re)));
        }
        let mut lone: Vec<usize> = Vec::new();
        if sphere_k.is_some() {
            for (i, nd) in nodes.iter().enumerate() {
                if partner[i] == u32::MAX {
                    rmax = rmax.max(nd.body.radius());
                    items.push(((n_rods + lone.len()) as u32, bounds.into_bounds(nd.body.position)));
                    let sh = shell_of.get(i).copied().unwrap_or(-1.0);
                    let member = sh >= 0.0;
                    let re = if member { nd.body.radius() + sh } else { nd.body.radius() };
                    reff.push(re);
                    shells.push(member && sh > 0.0);
                    in_eps.push(member);
                    rmax = rmax.max(re);
                    reach.push((0.0, nd.body.radius().max(re)));
                    lone.push(i);
                }
            }
        }
        // two bodies can touch only if their centres are within
        // L_a/2 + L_b/2 + r_a + r_b <= lmax + 2 r_max = the cell size
        let grid = crate::rodfield::CentreGrid::new(lmax + 2.0 * rmax, &items, bounds);

        let (spines, items, lone, grid, reach) = (&spines, &items, &lone, &grid, &reach);
        let (reff, shells, in_eps) = (&reff, &shells, &in_eps);
        let threads = threads.max(1).min(n_rods);
        let chunk = n_rods.div_ceil(threads).max(1);
        let parts: Vec<Vec<(usize, V3)>> = std::thread::scope(|scope| {
            let handles: Vec<_> = (0..n_rods)
                .step_by(chunk)
                .map(|lo| {
                    let hi = (lo + chunk).min(n_rods);
                    scope.spawn(move || {
                        let mut out = Vec::new();
                        let mut near: Vec<u32> = Vec::new();
                        for ka in lo..hi {
                            let (a, b) = spines[ka];
                            let (n0, n1) = (a as usize, b as usize);
                            grid.near(items[ka].1, &mut near);
                            near.sort_unstable();
                            near.dedup();
                            if near.len() < 2 {
                                continue; // only the rod itself
                            }
                            let r_of = |x: usize, y: usize| {
                                let hi = if nodes[x].id > nodes[y].id { x } else { y };
                                nodes[hi].body.radius()
                            };
                            let r1 = r_of(n0, n1);
                            // this rod in its own periodic frame, so a pair
                            // that touches across a face is one pair, not two
                            // bodies a box apart
                            let pa0 = nodes[n0].body.position;
                            let pa1 = vec3::add(pa0, bounds.shortest_vector(nodes[n1].body.position, pa0));
                            let (ha, ra) = reach[ka];
                            for &c in near.iter() {
                                let c = c as usize;
                                if c == ka {
                                    continue;
                                }
                                // cheap exact rejection: the closest points of
                                // two axes are at least |c_a - c_b| - h_a - h_b
                                // apart, so no contact is possible beyond
                                // h_a + h_b + r_a + r_b
                                let (hb, rb) = reach[c];
                                let lim = ha + hb + ra + rb;
                                let dc = bounds.shortest_vector(items[c].1, items[ka].1);
                                if vec3::dot(dc, dc) > lim * lim {
                                    continue;
                                }
                                if c < n_rods {
                                    let (m0, m1) = spines[c];
                                    let (m0, m1) = (m0 as usize, m1 as usize);
                                    let r2 = r_of(m0, m1);
                                    let (q0, q1) = (nodes[m0].body.position, nodes[m1].body.position);
                                    let pb0 = vec3::add(pa0, bounds.shortest_vector(q0, pa0));
                                    let pb1 = vec3::add(pb0, bounds.shortest_vector(q1, q0));
                                    // ONE closest-point solve, charged twice:
                                    // the hard body at r_a + r_b, then the
                                    // soft shell at R_eff_a + R_eff_b
                                    let cl = crate::morphology::segment_closest(pa0, pa1, pb0, pb1);
                                    if let Some((fa, fb)) =
                                        crate::morphology::contact_force(&cl, r1 + r2, strength)
                                    {
                                        out.push((n0, fa));
                                        out.push((n1, fb));
                                    }
                                    if let Some(ke) = eps_k {
                                        if in_eps[ka] && in_eps[c] && (shells[ka] || shells[c]) {
                                            if let Some((fa, fb)) = crate::morphology::contact_force(
                                                &cl,
                                                reff[ka] + reff[c],
                                                ke,
                                            ) {
                                                out.push((n0, fa));
                                                out.push((n1, fb));
                                            }
                                        }
                                    }
                                } else if let Some(k) = sphere_k {
                                    let j = lone[c - n_rods];
                                    let pj = vec3::add(
                                        pa0,
                                        bounds.shortest_vector(nodes[j].body.position, pa0),
                                    );
                                    let Some(cl) =
                                        crate::morphology::point_segment_closest(pj, pa0, pa1)
                                    else {
                                        continue;
                                    };
                                    let sum = nodes[j].body.radius() + nodes[n0].body.radius();
                                    if let Some((fs, fa, fb)) =
                                        crate::morphology::point_contact_force(&cl, sum, k)
                                    {
                                        out.push((j, fs));
                                        out.push((n0, fa));
                                        out.push((n1, fb));
                                    }
                                    if let Some(ke) = eps_k {
                                        if in_eps[ka] && in_eps[c] && (shells[ka] || shells[c]) {
                                            if let Some((fs, fa, fb)) =
                                                crate::morphology::point_contact_force(
                                                    &cl,
                                                    reff[c] + reff[ka],
                                                    ke,
                                                )
                                            {
                                                out.push((j, fs));
                                                out.push((n0, fa));
                                                out.push((n1, fb));
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        out
                    })
                })
                .collect();
            handles
                .into_iter()
                .map(|h| h.join().expect("capsule thread"))
                .collect()
        });
        for part in parts {
            for (n, f) in part {
                self.scratch_force[n] = vec3::add(self.scratch_force[n], f);
                self.scratch_pressure[n] += vec3::norm(f);
            }
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn volume_consistent_prefactor_gives_density_one() {
        // the default prefactor: mass == volume == (4/3) pi r^3, so density is 1
        let s = Sphere::new(1.0, 4.0 / 3.0);
        assert_eq!(s.diameter, 1.0);
        let v = (4.0 / 3.0) * std::f64::consts::PI * 0.5_f64.powi(3);
        assert!((s.mass - v).abs() < 1e-12, "mass {} vs volume {}", s.mass, v);
        assert!((s.volume() - v).abs() < 1e-12);
        assert!((s.mass / s.volume() - 1.0).abs() < 1e-12);
    }

    #[test]
    fn volume_is_four_thirds_pi_r_cubed() {
        for d in [0.5, 1.0, 2.0, 3.7] {
            let s = Sphere::new(d, 4.0 / 3.0);
            let r = d / 2.0;
            let expect = (4.0 / 3.0) * std::f64::consts::PI * r * r * r;
            assert!((s.volume() - expect).abs() < 1e-12);
            assert!((volume_of_sphere(r) - expect).abs() < 1e-12);
        }
    }

    #[test]
    fn growth_preserves_volume_continuity_with_default_prefactor() {
        // the artefact validation 04 found must be gone: volume must not jump
        // on the first mass change
        let mut s = Sphere::new(1.0, 4.0 / 3.0);
        let v0 = s.volume();
        s.change_mass_by_amount(1e-6);
        let v1 = s.volume();
        assert!((v1 - v0) / v0 < 1e-3, "volume jumped {} -> {}", v0, v1);
        assert!(v1 > v0, "volume should grow, not shrink");
    }

    #[test]
    fn java_constructor_chain_reproduces_integer_division_quirk() {
        let s = Sphere::new(1.0, 1.0);
        assert_eq!(s.diameter, 1.0);
        assert!((s.mass - std::f64::consts::PI / 8.0).abs() < 1e-12);
        let s43 = Sphere::new(1.0, 4.0 / 3.0);
        assert!((s43.mass - s43.volume()).abs() < 1e-12);
    }

    #[test]
    fn mass_and_volume_round_trip() {
        let mut s = Sphere::new(1.0, 1.0);
        s.set_mass(2.0, true);
        assert!((s.volume() - 2.0).abs() < 1e-6);
    }

    #[test]
    fn division_conserves_mass() {
        let mut s = Sphere::new(1.0, 1.0);
        s.set_mass(1.0, true);
        let mut rng = Rng::new(3);
        let d = s.divide(0.4, &mut rng, Some, 1.0).unwrap();
        assert!((s.mass + d.mass - 1.0).abs() < 1e-12);
        assert!((s.mass - 0.4).abs() < 1e-12);
    }
}

/// The fused EPS shell must compute what the standalone shell pass computed.
///
/// `collisions_complete` lets `fused_eps` join the two, `collisions_extended`
/// does not, and both charge rod-rod contacts at the same stiffness
/// (`CAPSULE_COLLISION_K` is 100). So the same colony run under the two
/// forces isolates exactly one difference: whether the shell rode along with
/// the contact solve or ran as its own pass over the same pairs.
#[cfg(test)]
mod fused_shell {
    use crate::spec::world_from_json_unchecked;
    use crate::World;

    fn world(contact: &str) -> World {
        let text = format!(
            r#"{{
            "domain": {{"size": [40.0, 40.0, 40.0]}},
            "seed": 3, "threads": 2,
            "constants": {{"TIME_STEP": 0.01, "INITIAL_VOLUME_VARIATION": 0.0}},
            "boundaries": {{"x": "solid", "y": "solid", "z": "solid"}},
            "forces": [
                {contact},
                {{"type": "eps_capsule", "r_max": 0.15, "half": 2.0,
                  "hill": 2.0, "stiffness": 5.0}},
                {{"type": "friction", "constant": 10.0}},
                {{"type": "interactions"}}
            ],
            "species": [
                {{"name": "rod",
                  "morphology": {{"type": "bacillus", "length": 4.8, "radius": 0.4}}}}
            ],
            "populations": []
        }}"#
        );
        let mut w = world_from_json_unchecked(&text).expect("model loads");
        // Two rods side by side, 0.75 um apart: inside the body contact at
        // r + r = 0.8 AND inside the shell at R_eff + R_eff, so both laws act.
        for (i, y) in [-0.375f64, 0.375].iter().enumerate() {
            let a = w.spawn_agent_public(0, [0.0, *y, 0.0], Some([1.0, 0.0, 0.0]));
            assert_eq!(a, i);
            w.agents[a].set_property(crate::capsule::AMOUNT, 30.0);
        }
        w
    }

    fn caps(w: &World) -> Vec<[f64; 3]> {
        w.agents
            .iter()
            .flat_map(|a| a.nodes.iter().map(|&n| w.nodes[n as usize].body.position))
            .collect()
    }

    #[test]
    fn the_fused_shell_matches_the_standalone_pass() {
        let mut fused = world(r#"{"type": "collisions_complete", "k": 100.0}"#);
        let mut plain = world(r#"{"type": "collisions_extended", "max_range": 12.0}"#);

        // the two worlds really do take the two different paths
        let cid = fused.forces[0].id();
        assert!(fused.fused_eps(cid).is_some(), "this one must fuse");
        let pid = plain.forces[0].id();
        assert!(plain.fused_eps(pid).is_none(), "this one must not fuse");

        let before = caps(&fused);
        for _ in 0..200 {
            fused.step();
            plain.step();
        }
        let (a, b) = (caps(&fused), caps(&plain));

        // the shell grew, so the second law was not a no-op
        let shell = fused.agents[0].property(crate::capsule::RADIUS).unwrap_or(0.0);
        assert!(shell > 0.01, "shell {shell} should be a real thickness");
        // and the rods actually moved, so the test is not vacuous
        let moved: f64 = a
            .iter()
            .zip(&before)
            .map(|(p, q)| (p[1] - q[1]).abs())
            .fold(0.0, f64::max);
        assert!(moved > 0.05, "rods barely moved ({moved}); nothing was tested");

        for (i, (p, q)) in a.iter().zip(&b).enumerate() {
            for k in 0..3 {
                assert!(
                    (p[k] - q[k]).abs() < 1e-9,
                    "node {i} axis {k}: fused {} vs standalone {}",
                    p[k],
                    q[k]
                );
            }
        }
    }
}
