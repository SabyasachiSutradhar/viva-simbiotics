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
//!
//!   `r_a` here is the EFFECTIVE radius `SiteBody::radius`, which is the body
//!   radius plus any `eps_capsule` shell, not `body.radius()`. Without a
//!   capsule the two are the same and the bond rests at body contact, as
//!   above. With one, the bond rests a matrix thickness apart, and at that
//!   same distance the capsule's own repulsion is zero, so the two halves of
//!   the well meet continuously instead of fighting. See `crate::capsule`.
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

    /// A bond breaks at once beyond the range. The arguments are the SQUARED
    /// centre distance and the contact distance `r_a + r_b`, so the force pass
    /// can test it without a square root. This is the only definition of the
    /// rule: `world::site_adhesion` calls it per bond, per step.
    #[inline]
    pub fn breaks(&self, d2: f64, rest: f64) -> bool {
        let reach = rest + self.range;
        d2 > reach * reach
    }

    /// Tension of the bond: `strength * e * (d - rest)`, zero while the cells
    /// overlap (the collision force handles overlap). `d` is the centre
    /// distance, `rest = r_a + r_b`. The force on site a is this along
    /// `(p_b - p_a) / d`.
    #[inline]
    pub fn tension(&self, d: f64, rest: f64, e: f64) -> f64 {
        if d <= rest {
            0.0
        } else {
            self.stiffness(e) * (d - rest)
        }
    }

    /// Probability that a free pair of sites in range attaches within
    /// `interval` seconds (Poisson, rate `rate * e`).
    pub fn form_probability(&self, e: f64, interval: f64) -> f64 {
        1.0 - (-self.rate * e.clamp(0.0, 1.0) * interval).exp()
    }

    /// Detachment rate under force `f`: `k0 * exp(|f| / f0)` (Bell).
    /// `world::site_adhesion` adds `detach_rate(f) * dt` to each bond's
    /// hazard every step and detaches it once the hazard reaches its budget.
    #[inline]
    pub fn detach_rate(&self, f: f64) -> f64 {
        self.k0 * (f.abs() / self.f0).exp()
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

    /// The length of the body's axis; 0 for a sphere.
    pub fn spine_length(&self) -> f64 {
        match *self {
            SiteBody::Rod { d01, .. } => vec3::norm(d01),
            SiteBody::Sphere { .. } => 0.0,
        }
    }

    /// The soft capsule repulsion of this body against `other`, pushed onto
    /// `out` as forces on **this** body's nodes only.
    ///
    /// Each body is visited in turn and computes its own side, so the pair is
    /// symmetric without a shared accumulator. `other` is first mapped into
    /// this body's periodic frame, so a pair touching across a cyclical face
    /// is one contact rather than two bodies a box apart.
    pub fn repel_from(
        &self,
        other: &SiteBody,
        k: f64,
        bounds: &crate::boundary::Bounds,
        out: &mut Vec<(usize, V3)>,
    ) {
        use crate::morphology::{point_segment_collision, segment_collision};
        let anchor = match *self {
            SiteBody::Rod { p0, .. } => p0,
            SiteBody::Sphere { p, .. } => p,
        };
        // `other`, re-expressed relative to `anchor`
        let near = |p: V3| vec3::add(anchor, bounds.shortest_vector(p, anchor));
        match (*self, *other) {
            (SiteBody::Rod { n0, n1, p0, d01, r }, SiteBody::Rod { p0: q0, d01: e01, r: r2, .. }) => {
                let b0 = near(q0);
                if let Some((f0, f1)) =
                    segment_collision(p0, vec3::add(p0, d01), r, b0, vec3::add(b0, e01), r2, k)
                {
                    out.push((n0, f0));
                    out.push((n1, f1));
                }
            }
            (SiteBody::Rod { n0, n1, p0, d01, r }, SiteBody::Sphere { p: q, r: r2, .. }) => {
                // (force on the sphere, on n0, on n1) - keep the rod's share
                if let Some((_, f0, f1)) =
                    point_segment_collision(near(q), r2, p0, vec3::add(p0, d01), r, k)
                {
                    out.push((n0, f0));
                    out.push((n1, f1));
                }
            }
            (SiteBody::Sphere { n, p, r }, SiteBody::Rod { p0: q0, d01: e01, r: r2, .. }) => {
                let b0 = near(q0);
                if let Some((fs, _, _)) =
                    point_segment_collision(p, r, b0, vec3::add(b0, e01), r2, k)
                {
                    out.push((n, fs));
                }
            }
            (SiteBody::Sphere { n, p, r }, SiteBody::Sphere { p: q, r: r2, .. }) => {
                let d = vec3::sub(p, near(q));
                let dist = vec3::norm(d);
                let overlap = r + r2 - dist;
                if dist > 1e-12 && overlap > 0.0 {
                    out.push((n, vec3::scale(k * overlap / dist, d)));
                }
            }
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


// ---------------------------------------------------------------------------
// The `site_adhesion` world passes: force and detachment, attachment, the
// bond moves at division, and the readouts.
//
// The force law itself is `Params::tension`, `Params::breaks` and
// `Params::detach_rate` above; these are the passes that apply it to a World.
// ---------------------------------------------------------------------------

use crate::forces::Force;
use crate::rng::Rng;
use crate::boundary::Bounds;
use crate::rng::splitmix64;
use crate::agent::{Agent, AgentKind, Node};
use crate::world::World;

/// Random-stream tag of the site-bond attachment draw.
const TAG_SITEBOND: u64 = 0x5349_5445;

impl World {
    /// Both site positions of every `site_adhesion` bond (bonds whose cell
    /// has died since the last step are left out).
    pub fn site_bond_points(&self) -> Vec<(V3, V3)> {
        let Some((params, _)) = self.site_params() else {
            return Vec::new();
        };
        self.site_bonds
            .iter()
            .filter_map(|bd| {
                let ba = Self::site_body(&self.agents, &self.nodes, &self.bounds, bd.a as usize)?;
                let bb = Self::site_body(&self.agents, &self.nodes, &self.bounds, bd.b as usize)?;
                Some((ba.site(&params, bd.sa as usize), bb.site(&params, bd.sb as usize)))
            })
            .collect()
    }

    /// A cell as seen by `site_adhesion`: a living rod (its two end
    /// nodes) or a living single-node cell; EPS and solute particles and
    /// chains are left out.
    pub(crate) fn site_body(
        agents: &[Agent],
        nodes: &[Node],
        bounds: &Bounds,
        a: usize,
    ) -> Option<crate::sitebonds::SiteBody> {
        use crate::sitebonds::SiteBody;
        let ag = agents.get(a)?;
        if !ag.alive || ag.kind != AgentKind::Cell {
            return None;
        }
        // The EPS capsule, if the model has one. This is the single hook for
        // the whole bond side: `SiteBody` carries one radius, read only
        // through `radius()`, and that one value already sets the bond rest
        // length, the break range and the attachment-search radius. Adding
        // the shell here therefore makes bonds rest at `R_eff_a + R_eff_b`
        // (neighbours held apart by their matrix) instead of `r_a + r_b`
        // (neighbours pulled into contact). Zero without an `eps_capsule`
        // force, so nothing changes for a model that has none.
        let shell = ag.property(crate::capsule::RADIUS).unwrap_or(0.0).max(0.0);
        if ag.rod.is_some() && ag.nodes.len() >= 2 {
            let (n0, n1) = (ag.nodes[0] as usize, ag.nodes[1] as usize);
            let p0 = nodes[n0].body.position;
            let d01 = bounds.shortest_vector(nodes[n1].body.position, p0);
            Some(SiteBody::Rod {
                n0,
                n1,
                p0,
                d01,
                r: nodes[n0].body.radius() + shell,
            })
        } else if ag.nodes.len() == 1 {
            let n = ag.nodes[0] as usize;
            Some(SiteBody::Sphere {
                n,
                p: nodes[n].body.position,
                r: nodes[n].body.radius() + shell,
            })
        } else {
            None
        }
    }

    pub(crate) fn site_params(&self) -> Option<(crate::sitebonds::Params, f64)> {
        self.forces.iter().find_map(|f| match *f {
            Force::SiteAdhesion {
                range,
                strength,
                rate,
                sites,
                slots,
                k0,
                f0,
                form_interval,
            } => Some((
                crate::sitebonds::Params {
                    range,
                    strength,
                    rate,
                    sites,
                    slots,
                    k0,
                    f0,
                },
                form_interval,
            )),
            _ => None,
        })
    }

    /// Random-stream key of a pair of sites.
    pub(crate) fn site_hash(key: crate::sitebonds::SiteKey) -> u64 {
        let ((ia, sa), (ib, sb)) = key;
        splitmix64(splitmix64(ia ^ ((sa as u64) << 48)) ^ ib ^ ((sb as u64) << 32))
    }

    /// `site_adhesion` (see `crate::sitebonds`): (1) every bond pulls, adds
    /// its Bell hazard and detaches once the hazard reaches its budget, or
    /// breaks beyond the range; (2) every `form_interval`, every free pair
    /// of sites in range attaches with its Poisson probability; the
    /// successes are committed in a fixed pseudo-random order while both
    /// sites have a free slot and no bond to the same partner. Bonds made
    /// this step act from the next one. Each cell's geometry and EPS level
    /// are computed once per call; distances are compared squared, and the
    /// one `sqrt` of a stretched bond serves force, load and pressure.
    /// Parallel over bonds / cells for large counts; results do not depend
    /// on the thread count.
    pub(crate) fn site_adhesion(&mut self, _fi: usize, threads: usize) {
        use crate::sitebonds::{site_key, SiteBody, SiteBond};
        let Some((params, form_interval)) = self.site_params() else {
            return;
        };
        let dt = self.dt();
        let (seed, step) = (self.seed, self.step_count);
        // per-cell cache: geometry (None = no sites) and EPS level
        let cells: Vec<Option<SiteBody>> = (0..self.agents.len())
            .map(|a| Self::site_body(&self.agents, &self.nodes, &self.bounds, a))
            .collect();
        let eps: Vec<f64> = self
            .agents
            .iter()
            .map(|ag| ag.property("eps_level").unwrap_or(0.0).clamp(0.0, 1.0))
            .collect();

        // ---- 1. existing bonds: force; Bell hazard; detach or break
        let mut ended: Vec<usize> = Vec::new();
        if !self.site_bonds.is_empty() {
            let n = self.site_bonds.len();
            let nth = if n < 4096 { 1 } else { threads.max(1).min(n) };
            let chunk = n.div_ceil(nth).max(1);
            let (cells_r, eps_r, params_r) = (&cells, &eps, &params);
            let bounds = &self.bounds;
            let k0dt = params.k0 * dt;
            let work = move |ci: usize, part: &mut [SiteBond]| {
                // (node, force, pressure contribution)
                let mut out: Vec<(usize, V3, f64)> = Vec::with_capacity(part.len() * 4);
                let mut gone = Vec::new();
                for (k, bd) in part.iter_mut().enumerate() {
                    let (Some(ba), Some(bb)) = (cells_r[bd.a as usize], cells_r[bd.b as usize]) else {
                        gone.push(ci * chunk + k);
                        continue;
                    };
                    let (sa, sb) = (bd.sa as usize, bd.sb as usize);
                    let line = bounds.shortest_vector(bb.site(params_r, sb), ba.site(params_r, sa));
                    let d2 = vec3::dot(line, line);
                    let rest = ba.radius() + bb.radius();
                    if params_r.breaks(d2, rest) {
                        gone.push(ci * chunk + k); // beyond the range
                        continue;
                    }
                    if d2 <= rest * rest {
                        // slack: no force, unloaded hazard (= detach_rate(0) dt)
                        bd.hazard += k0dt;
                        if bd.hazard >= bd.budget {
                            gone.push(ci * chunk + k);
                        }
                        continue;
                    }
                    let d = d2.sqrt();
                    let e = 0.5 * (eps_r[bd.a as usize] + eps_r[bd.b as usize]);
                    let fmag = params_r.tension(d, rest, e);
                    if k0dt > 0.0 {
                        bd.hazard += params_r.detach_rate(fmag) * dt;
                        if bd.hazard >= bd.budget {
                            gone.push(ci * chunk + k);
                            continue;
                        }
                    }
                    if fmag == 0.0 {
                        continue;
                    }
                    let f = vec3::scale(fmag / d, line);
                    let (fa, na) = ba.spread(params_r, sa, f);
                    let (fb, nb) = bb.spread(params_r, sb, vec3::scale(-1.0, f));
                    // pressure: the split of |F| (no further sqrt)
                    let share = |body: &SiteBody, j: usize, slot: usize| match body {
                        SiteBody::Rod { .. } => {
                            let s = params_r.fraction(j);
                            if slot == 0 { (1.0 - s) * fmag } else { s * fmag }
                        }
                        SiteBody::Sphere { .. } => fmag,
                    };
                    for (slot, &(node, v)) in fa[..na].iter().enumerate() {
                        out.push((node, v, share(&ba, sa, slot)));
                    }
                    for (slot, &(node, v)) in fb[..nb].iter().enumerate() {
                        out.push((node, v, share(&bb, sb, slot)));
                    }
                }
                (out, gone)
            };
            let parts: Vec<(Vec<(usize, V3, f64)>, Vec<usize>)> = if nth == 1 {
                vec![work(0, &mut self.site_bonds)]
            } else {
                std::thread::scope(|scope| {
                    let hs: Vec<_> = self
                        .site_bonds
                        .chunks_mut(chunk)
                        .enumerate()
                        .map(|(ci, part)| scope.spawn(move || work(ci, part)))
                        .collect();
                    hs.into_iter()
                        .map(|h| h.join().expect("site bond thread"))
                        .collect()
                })
            };
            for (out, gone) in parts {
                for (node, f, pr) in out {
                    self.scratch_force[node] = vec3::add(self.scratch_force[node], f);
                    self.scratch_pressure[node] += pr;
                }
                ended.extend(gone);
            }
        }
        if !ended.is_empty() {
            ended.sort_unstable();
            for &k in ended.iter().rev() {
                let bd = self.site_bonds.swap_remove(k);
                self.site_bond_keys.remove(&bd.key());
            }
            self.site_bonds_broken += ended.len() as u64;
        }

        // ---- 2. attachment, every `form_interval`
        let every = ((form_interval / dt).round() as u64).max(1);
        if params.rate <= 0.0 || self.step_count % every != 0 {
            return;
        }
        let interval = every as f64 * dt;
        let agents = &self.agents;
        let bounds = &self.bounds;
        let present: Vec<(usize, SiteBody)> = cells
            .iter()
            .enumerate()
            .filter_map(|(a, c)| Some((a, (*c)?)))
            .collect();
        if present.len() < 2 {
            return;
        }
        // flat per-site bookkeeping (no hashing): slots in use, and the
        // partner ids already bonded at each site (u64::MAX = empty)
        let ns = params.sites.max(1);
        let slots = params.slots;
        let mut used: Vec<u16> = vec![0; agents.len() * ns];
        let mut partner: Vec<u64> = vec![u64::MAX; agents.len() * ns * slots];
        let add_partner = |used: &mut Vec<u16>, partner: &mut Vec<u64>, a: u32, j: u16, other: u64| {
            let si = a as usize * ns + j as usize;
            let u = used[si] as usize;
            if u < slots {
                partner[si * slots + u] = other;
            }
            used[si] += 1;
        };
        for bd in &self.site_bonds {
            add_partner(&mut used, &mut partner, bd.a, bd.sa, bd.id_b);
            add_partner(&mut used, &mut partner, bd.b, bd.sb, bd.id_a);
        }
        let has_partner = |used: &[u16], partner: &[u64], a: usize, j: usize, other: u64| {
            let si = a * ns + j;
            let u = (used[si] as usize).min(slots);
            partner[si * slots..si * slots + u].contains(&other)
        };
        let (lmax, rmax) = present.iter().fold((0.0f64, 0.0f64), |(l, r), (_, b)| {
            let len = match *b {
                SiteBody::Rod { d01, .. } => vec3::norm(d01),
                SiteBody::Sphere { .. } => 0.0,
            };
            (l.max(len), r.max(b.radius()))
        });
        let items: Vec<(u32, V3)> = present
            .iter()
            .enumerate()
            .map(|(k, (_, b))| (k as u32, bounds.into_bounds(b.centre())))
            .collect();
        let grid = crate::rodfield::CentreGrid::new(lmax + 2.0 * rmax + params.range, &items, bounds);
        let nth = if present.len() < 1024 {
            1
        } else {
            threads.max(1).min(present.len())
        };
        let chunk = present.len().div_ceil(nth).max(1);
        let (present_r, grid_r, items_r, eps_r, params_r) = (&present, &grid, &items, &eps, &params);
        let (used_r, partner_r) = (&used, &partner);
        let work = move |lo: usize, hi: usize| {
            // (commit order, bond) for every successful draw
            let mut out: Vec<(u64, SiteBond)> = Vec::new();
            let mut near: Vec<u32> = Vec::new();
            let mut pa: Vec<V3> = Vec::new();
            for ka in lo..hi {
                let (ia, ba) = present_r[ka];
                grid_r.near(items_r[ka].1, &mut near);
                near.sort_unstable();
                let na = ba.n_sites(params_r);
                pa.clear();
                pa.extend((0..na).map(|i| ba.site(params_r, i)));
                for &kb in &near {
                    if (kb as usize) <= ka {
                        continue;
                    }
                    let (ib, bb) = present_r[kb as usize];
                    let e = 0.5 * (eps_r[ia] + eps_r[ib]);
                    let p = params_r.form_probability(e, interval);
                    if p <= 0.0 {
                        continue;
                    }
                    let reach = params_r.range + ba.radius() + bb.radius();
                    let reach2 = reach * reach;
                    // b's sites in a's frame (no wrap inside a pair)
                    let shift = vec3::sub(
                        vec3::add(ba.centre(), bounds.shortest_vector(bb.centre(), ba.centre())),
                        bb.centre(),
                    );
                    let (id_a, id_b) = (agents[ia].id, agents[ib].id);
                    for (i, &pi) in pa.iter().enumerate() {
                        if used_r[ia * ns + i] as usize >= slots
                            || has_partner(used_r, partner_r, ia, i, id_b)
                        {
                            continue;
                        }
                        for j in 0..bb.n_sites(params_r) {
                            if used_r[ib * ns + j] as usize >= slots
                                || has_partner(used_r, partner_r, ib, j, id_a)
                            {
                                continue;
                            }
                            let dv = vec3::sub(vec3::add(bb.site(params_r, j), shift), pi);
                            if vec3::dot(dv, dv) >= reach2 {
                                continue; // gap >= range
                            }
                            let key = site_key((id_a, i as u16), (id_b, j as u16));
                            let h = Self::site_hash(key);
                            let mut rng = Rng::stream(seed ^ TAG_SITEBOND, step, h);
                            if rng.next_f64() < p {
                                // unit-exponential detachment budget
                                let budget = -(1.0 - rng.next_f64()).ln();
                                out.push((
                                    splitmix64(h ^ splitmix64(step)),
                                    SiteBond::new(
                                        ia as u32, ib as u32, id_a, id_b, i as u16, j as u16, budget,
                                    ),
                                ));
                            }
                        }
                    }
                }
            }
            out
        };
        let parts: Vec<Vec<(u64, SiteBond)>> = if nth == 1 {
            vec![work(0, present.len())]
        } else {
            std::thread::scope(|scope| {
                let hs: Vec<_> = (0..present.len())
                    .step_by(chunk)
                    .map(|lo| {
                        let hi = (lo + chunk).min(present.len());
                        scope.spawn(move || work(lo, hi))
                    })
                    .collect();
                hs.into_iter()
                    .map(|h| h.join().expect("site attachment thread"))
                    .collect()
            })
        };
        let mut fresh = parts.concat();
        // fixed pseudo-random order: who attaches first does not depend on
        // positions or on the thread count
        fresh.sort_by(|x, y| x.0.cmp(&y.0).then_with(|| x.1.key().cmp(&y.1.key())));
        for (_, bd) in fresh {
            let (ai, bi) = (bd.a as usize, bd.b as usize);
            if used[ai * ns + bd.sa as usize] as usize >= slots
                || used[bi * ns + bd.sb as usize] as usize >= slots
                || has_partner(&used, &partner, ai, bd.sa as usize, bd.id_b)
                || has_partner(&used, &partner, bi, bd.sb as usize, bd.id_a)
            {
                continue;
            }
            if self.site_bond_keys.insert(bd.key()) {
                add_partner(&mut used, &mut partner, bd.a, bd.sa, bd.id_b);
                add_partner(&mut used, &mut partner, bd.b, bd.sb, bd.id_a);
                self.site_bonds.push(bd);
                self.site_bonds_formed += 1;
            }
        }
    }

    /// At division of rod `a` into `a` (parent, re-laid) and `d`
    /// (daughter): each bond moves to the nearest site of the two new cells
    /// (`sitebonds::division_order`: ties go to the site nearer the
    /// partner). If that site is full or already bonded to the same
    /// partner, the bond is dropped (counted as ended). `moves` = (bond,
    /// `a` is side a, world position of the old site).
    pub(crate) fn move_site_bonds_on_division(&mut self, a: usize, d: usize, moves: &[(usize, bool, V3)]) {
        use crate::sitebonds::division_order;
        let Some((params, _)) = self.site_params() else {
            return;
        };
        let (Some(bp), Some(bdg)) = (
            Self::site_body(&self.agents, &self.nodes, &self.bounds, a),
            Self::site_body(&self.agents, &self.nodes, &self.bounds, d),
        ) else {
            return;
        };
        let (id_p, id_d) = (self.agents[a].id, self.agents[d].id);
        // candidate sites: (cell index, cell id, site, position)
        let mut cand: Vec<(usize, u64, u16, V3)> = Vec::new();
        for j in 0..bp.n_sites(&params) {
            cand.push((a, id_p, j as u16, bp.site(&params, j)));
        }
        for j in 0..bdg.n_sites(&params) {
            cand.push((d, id_d, j as u16, bdg.site(&params, j)));
        }
        let moving: std::collections::HashSet<usize> = moves.iter().map(|m| m.0).collect();
        // occupancy from the bonds that stay where they are
        let mut used: std::collections::HashMap<(u32, u16), usize> = std::collections::HashMap::new();
        let mut linked: std::collections::HashSet<(u64, u16, u64)> = std::collections::HashSet::new();
        for (k, bd) in self.site_bonds.iter().enumerate() {
            if moving.contains(&k) {
                continue;
            }
            *used.entry((bd.a, bd.sa)).or_default() += 1;
            *used.entry((bd.b, bd.sb)).or_default() += 1;
            linked.insert((bd.id_a, bd.sa, bd.id_b));
            linked.insert((bd.id_b, bd.sb, bd.id_a));
        }
        let mut dropped: Vec<usize> = Vec::new();
        for &(k, side_a, old) in moves {
            let bond = self.site_bonds[k];
            let (pi, ps, pid) = if side_a {
                (bond.b as usize, bond.sb, bond.id_b)
            } else {
                (bond.a as usize, bond.sa, bond.id_a)
            };
            let partner = Self::site_body(&self.agents, &self.nodes, &self.bounds, pi)
                .map(|b| b.site(&params, ps as usize))
                .unwrap_or(old);
            let dist: Vec<f64> = cand
                .iter()
                .map(|c| vec3::norm(self.bounds.shortest_vector(c.3, old)))
                .collect();
            let to_partner: Vec<f64> = cand
                .iter()
                .map(|c| vec3::norm(self.bounds.shortest_vector(c.3, partner)))
                .collect();
            let (ci, cid, cs, _) = cand[division_order(&dist, &to_partner)[0]];
            if used.get(&(ci as u32, cs)).copied().unwrap_or(0) >= params.slots
                || linked.contains(&(cid, cs, pid))
            {
                dropped.push(k);
                continue;
            }
            *used.entry((ci as u32, cs)).or_default() += 1;
            linked.insert((cid, cs, pid));
            let old_key = bond.key();
            let b = &mut self.site_bonds[k];
            if side_a {
                b.a = ci as u32;
                b.id_a = cid;
                b.sa = cs;
            } else {
                b.b = ci as u32;
                b.id_b = cid;
                b.sb = cs;
            }
            let new_key = b.key();
            if new_key != old_key {
                self.site_bond_keys.remove(&old_key);
                self.site_bond_keys.insert(new_key);
            }
        }
        if !dropped.is_empty() {
            dropped.sort_unstable();
            for &k in dropped.iter().rev() {
                let bd = self.site_bonds.swap_remove(k);
                self.site_bond_keys.remove(&bd.key());
            }
            self.site_bonds_broken += dropped.len() as u64;
        }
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
            k0: 0.01,
            f0: 0.5,
        }
    }

    #[test]
    fn the_spring_pulls_to_contact_and_breaks_beyond_range() {
        // These are the definitions `world::site_adhesion` calls, so this
        // tests the engine's force law and not a second copy of it.
        let p = params();
        let (r, e) = (0.4, 0.5);
        let rest = 2.0 * r; // 0.8
        assert_eq!(p.tension(0.8, rest, e), 0.0, "rest = touching");
        assert_eq!(p.tension(0.6, rest, e), 0.0, "slack in overlap");
        // strength 2 * e 0.5 * extension 0.5
        assert!((p.tension(1.3, rest, e) - 0.5).abs() < 1e-12);
        assert!(!p.breaks(1.79 * 1.79, rest), "gap 0.99 < range");
        assert!(p.breaks(1.81 * 1.81, rest), "gap 1.01 > range");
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
        // the hazard the force pass adds per step rises with the load
        let dt = 0.1;
        assert!(p.detach_rate(1.0) * dt > p.detach_rate(0.0) * dt);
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
