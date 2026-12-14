//! Port of `simbiotics.library.physics.forces.*` (the force components a
//! `PhysicsSolver` sums) and `physics.systems.collisions.StandardCollisions`.
//!
//! In Java each force is a class with `double[] getForce(Geometry g)`. A Rust
//! `enum` gives the same "pluggable list of forces" without dynamic dispatch,
//! and every variant is plain data, so a whole force list is a JSON list.
//!
//! *Single-body* forces depend on one node only. *Pair* forces are evaluated
//! for every neighbour j of node i as "force on i from j"; each Java pair
//! force is antisymmetric, so summing from both ends equals Java's
//! visit-once-and-apply-to-both scheme. Stochastic pair forces draw ONE random
//! number per pair per step from a stream keyed by both node ids, so both
//! ends see the same draw.
//!
//! Units: um, ug, s. Forces are ug*um/s^2.

use crate::agent::{Agent, Node};
use crate::behaviour::Species;
use crate::boundary::Bounds;
use crate::constants::Constants;
use crate::geometry::Sphere;
use crate::rng::{splitmix64, Rng};
use crate::vec3::{self, V3, ZERO};

const TAG_PAIR: u64 = 0x5041_4952;

#[derive(Clone, Debug, PartialEq)]
pub enum Force {
    /// `Brownian(k)`: uniform noise in [-k/sqrt(dt), k/sqrt(dt)] per axis.
    Brownian { constant: f64 },
    /// `Friction(k)` / `FrictionHertzian(k)`: -k * v.
    Friction { constant: f64 },
    /// `Gravity(g)`: (0, -m*g, 0). Simbiotics' vertical axis is Y.
    Gravity { constant: f64 },
    /// `StokesLaw(eta)`: -6*pi*eta*r * v.
    StokesLaw { viscosity: f64 },
    /// `RandomWalkForce(k, rate)`: a Brownian kick with probability rate*dt.
    RandomWalk { constant: f64, rate: f64 },
    /// `Collisions()` / `CollisionsRange` + `StandardCollisions`: linear
    /// spring repulsion between overlapping spheres
    /// (`COLLISION_SPRING_CONSTANT`), with a minimum push of min(r)*dt.
    Collisions,
    /// `Interactions()`: the spring force of every bond on the node.
    Interactions,
    /// `CollisionsNonSpecific(p, range_factor, k)`: non-specific (surface
    /// charge) attraction between non-touching cells within
    /// `range_factor * r`, applied to a pair with probability p*dt:
    /// `|F| = k/d^2 - k/range^2` towards each other.
    NonSpecific {
        p_adhesion: f64,
        range_factor: f64,
        spring_constant: f64,
    },
    /// `CollisionsHertzian(p, range_factor, k)`. Java writes
    /// `k * (r1+r2)^(1/2) * overlap^(3/2)` with integer exponents
    /// (1/2 = 0, 3/2 = 1), so the force is actually LINEAR, `k * overlap`,
    /// applied with probability p*dt. Reproduced as written.
    Hertzian {
        p_interaction: f64,
        range_factor: f64,
        spring_constant: f64,
    },
    /// `DLVO`: `(Ces*kappa*e^(-kappa d) - CvdW/d^2)` along the line towards
    /// the partner, within 5 um, with d >= 6/kappa (Java sign convention).
    Dlvo { ces: f64, cvdw: f64, kappa: f64 },
    /// `AdhesiveCollisions` solver: quadratic contact repulsion plus a
    /// linear attraction out to twice the contact distance, scaled by both
    /// cells' `adherence` and `ADHESION_SPRING_CONSTANT`. As in Java the
    /// direction vector is the raw centre difference (not normalised).
    AdhesiveCollisions,
    /// `SolidAdhesiveCollisions` / `SolidCollisions` momentum-exchange
    /// solver: on overlap, an impulse `(1+e) m1 m2/(m1+m2) / dt` times the
    /// relative normal velocity.
    SolidCollisions,
    /// `StickyCollisions`: Java applies `k * gap^2` (raw direction) only to
    /// *separated* pairs - reproduced as written.
    StickyCollisions,
    /// `CollisionsCapsular(max_range)` ("collisions_extended"): rod-rod
    /// segment collisions (see `morphology::segment_collision`).
    CapsuleCollisions { max_range: f64 },
    /// `PhysicalBondsRigid` ("physical_bonds"): bond springs plus an angular
    /// stiffness for nodes between two chain bonds.
    RigidBonds,
    /// `CollisionsCompleteFixed` ("collisions_complete"): one force for
    /// mixed populations - standard sphere-sphere contacts between spheres
    /// and chain segments, sphere-rod and rod-rod contacts with `k * overlap`.
    /// Ported symmetrically (Java's per-case bookkeeping is lopsided).
    CompleteCollisions { k: f64, range: f64 },
    /// Port extension (not in Java) - `wall_repulsion`: a soft push away from
    /// every non-periodic face, `strength * (1 - gap / range)` for a node
    /// whose surface is within `range` um of the wall (capped at `strength`
    /// once it touches). The face's own condition still applies on contact.
    WallRepulsion { strength: f64, range: f64 },
    /// Port extension (not in Java) - `species_pairs`: a short-range force
    /// between cells by species pair. For a pair whose surfaces are `gap` um
    /// apart (0 < gap < `range`) the force is `s * (1 - gap / range)` along
    /// the line of centres; `s > 0` attracts, `s < 0` repels. Contact itself
    /// is left to the collision force. `pairs` holds the (a, b, s) entries by
    /// species name; `table` is the resolved `n x n` matrix (see `resolve`).
    SpeciesPairs {
        range: f64,
        pairs: Vec<(String, String, f64)>,
        table: Vec<f64>,
        n: usize,
    },
    /// Port extension (not in Java): adhesion between cells mediated by a
    /// local chemical, e.g. a secreted EPS matrix field.
    ///
    /// For a pair whose surfaces are `gap` um apart (0 < gap < `range`):
    ///
    /// ```text
    /// C = concentration of `chem` midway between the two centres
    /// s = strength * C^hill / (half^hill + C^hill)
    /// f = s * (1 - gap / range)        along the line of centres, attractive
    /// ```
    ///
    /// So two cells stick only where there is matrix between them. `hill = 1`
    /// is Michaelis-Menten; larger values make it a sharper switch. The
    /// concentration is read with the interpolated (Shepard) field value, so
    /// the force does not jump at voxel boundaries.
    ChemicalAdhesion {
        chem_name: String,
        chem: usize,
        range: f64,
        strength: f64,
        half: f64,
        hill: f64,
    },
    /// Port extension (not in Java): adhesion proportional to an ANALYTIC
    /// matrix (EPS) profile around each cell - no chemical field, no grid.
    ///
    /// For two nodes of different cells whose centres are `r` um apart
    /// (0 < r < `range`):
    ///
    /// ```text
    /// K   = lambda / 2
    /// EPS = (e_i + e_j) * K^hill / (K^hill + r^hill)
    /// f   = strength * EPS            along the line of centres, attractive
    /// ```
    ///
    /// `e_i` is the cell's `eps_level` property (set per cell with
    /// `set_cell_eps_levels`), or `eps` for a cell that has none. The two
    /// cells' contributions ADD, so two high-EPS cells pull hardest.
    /// `max_bonds` > 0 caps the partners by the "mutual nearest" rule
    /// (applied in the force loop, `world::eps_bond_cutoffs`): a pair pulls
    /// only if each node is among the other's `max_bonds` nearest partners
    /// (ranked by distance, then node index), so it acts on both nodes or on
    /// neither and momentum is conserved; 0 means every partner within
    /// `range`.
    EpsAdhesion {
        range: f64,
        strength: f64,
        lambda: f64,
        hill: f64,
        eps: f64,
        max_bonds: usize,
    },
    /// Port extension (not in Java): a harmonic attraction FIELD between
    /// rods (`rod_harmonic_adhesion`). No bonds are stored: every step, each
    /// pair of rods attracts through three point pairs along their overlap,
    /// `F_i = (strength * e / 3) * max(d_i - rest_length, 0)` while the
    /// surface gap is under `range`, split onto each rod's end nodes by the
    /// lever rule (so pulls turn the rods). See `crate::rodfield`.
    /// (It replaced the earlier persistent spring bonds, `rod_spring_adhesion`,
    /// which were removed.)
    ///
    /// Pairs are found from a cached list of rod pairs whose axes are within
    /// `range + skin` (surface gap), rebuilt only when a rod end has moved
    /// more than `skin / 2` since the last build, or cells were added or
    /// removed; `skin` (um, default 1) only affects speed.
    RodHarmonicAdhesion {
        range: f64,
        strength: f64,
        rest_length: f64,
        skin: f64,
    },
    /// Port extension (not in Java): site-to-site spring bonds between cells
    /// (`site_adhesion`). A rod has `sites` binding sites along its spine
    /// (1: middle; 2: ends; more: evenly spaced, ends included), a sphere
    /// one at its centre; each site holds at most `slots` bonds and at most
    /// one bond to a given partner cell. Free pairs of sites of different
    /// cells within `range` (surface gap) attach at rate `rate * e` (checked
    /// every `form_interval` s; `e` = mean `eps_level`); a bond pulls with
    /// `strength * e * max(d - (r_a + r_b), 0)`, detaches at the Bell rate
    /// `k0 * exp(|F| / f0)` and breaks at once beyond `range`. See
    /// `crate::sitebonds`.
    SiteAdhesion {
        range: f64,
        strength: f64,
        rate: f64,
        sites: usize,
        slots: usize,
        k0: f64,
        f0: f64,
        form_interval: f64,
    },
    /// Port extension (not in Java): direction-dependent drag on rods
    /// (`rod_drag_anisotropy`). On each end node of a rod, adds
    /// `-(perpendicular_factor - 1) * gamma * v_perp`, where `gamma` is the
    /// sum of the model's `friction` constants and `v_perp` the node's
    /// velocity across the rod axis: drag `gamma` along the rod,
    /// `perpendicular_factor * gamma` across it. Spheres are unaffected.
    ///
    /// With `scale_brownian` (default true) the `brownian` force on those
    /// nodes is scaled across the axis by `sqrt(perpendicular_factor)`, so
    /// its variance grows with the drag (fluctuation-dissipation): a rod
    /// then diffuses at `kT / (factor gamma)` across its axis, not
    /// `kT / (factor^2 gamma)`. The noise along the axis is unchanged, and no
    /// extra random numbers are drawn. `false` restores the earlier
    /// behaviour (isotropic noise with anisotropic drag).
    RodDragAnisotropy { perpendicular_factor: f64, scale_brownian: bool },
    /// Port extension (not in Java): the EPS capsule, a soft shell of secreted
    /// matrix around each cell. Thickness `r_max * s^h / (half^h + s^h)` where
    /// `s` is the cell's `eps_amount` per unit of its own surface; the shell
    /// both repels neighbours with the soft spring `stiffness` and sets the
    /// rest length of their bonds, so cells sit a matrix thickness apart
    /// instead of in contact. See `crate::capsule`.
    EpsCapsule { r_max: f64, half: f64, hill: f64, stiffness: f64 },
}

/// What a pair force may read.
pub struct PairEnv<'a> {
    pub bounds: &'a Bounds,
    /// The extracellular field, when the world has one. Read-only during the
    /// force pass (diffusion runs in its own phase), so threads may share it.
    pub field: Option<&'a crate::chemistry::Field>,
    pub k: f64,
    pub dt: f64,
    pub constants: &'a Constants,
    pub nodes: &'a [Node],
    pub agents: &'a [Agent],
    pub species: &'a [Species],
    pub seed: u64,
    pub step: u64,
}

impl<'a> PairEnv<'a> {
    #[inline]
    fn pair_rng(&self, i: usize, j: usize) -> Rng {
        let (a, b) = (self.nodes[i].id, self.nodes[j].id);
        let (lo, hi) = if a < b { (a, b) } else { (b, a) };
        Rng::stream(self.seed ^ TAG_PAIR ^ splitmix64(self.step), lo, hi)
    }
    #[inline]
    pub fn is_rod(&self, i: usize) -> bool {
        let n = &self.nodes[i];
        n.multi
            && matches!(
                self.species[n.species as usize].morphology,
                crate::morphology::Morphology::Bacillus { .. }
            )
    }
    #[inline]
    fn same_body(&self, i: usize, j: usize) -> bool {
        let (a, b) = (&self.nodes[i], &self.nodes[j]);
        a.multi && a.agent == b.agent
    }
}

impl Force {
    /// Java's force id string (used by `Geometry.feelsForce` immunity lists).
    pub fn id(&self) -> &'static str {
        match self {
            Force::Brownian { .. } => "brownian",
            Force::Friction { .. } => "friction",
            Force::Gravity { .. } => "gravity",
            Force::StokesLaw { .. } => "stokes_law",
            Force::RandomWalk { .. } => "random_walk",
            Force::Collisions => "collisions",
            Force::Interactions => "interactions_force",
            Force::NonSpecific { .. } => "collisions_nonspecific",
            Force::Hertzian { .. } => "collisions_hertzian",
            Force::Dlvo { .. } => "dlvo",
            Force::AdhesiveCollisions => "collisions_adhesive",
            Force::SolidCollisions => "collisions_solid",
            Force::StickyCollisions => "collisions_sticky",
            Force::CapsuleCollisions { .. } => "collisions_extended",
            Force::RigidBonds => "physical_bonds",
            Force::CompleteCollisions { .. } => "collisions_complete",
            Force::WallRepulsion { .. } => "wall_repulsion",
            Force::SpeciesPairs { .. } => "species_pairs",
            Force::ChemicalAdhesion { .. } => "chemical_adhesion",
            Force::EpsAdhesion { .. } => "eps_adhesion",
            Force::RodHarmonicAdhesion { .. } => "rod_harmonic_adhesion",
            Force::SiteAdhesion { .. } => "site_adhesion",
            Force::RodDragAnisotropy { .. } => "rod_drag_anisotropy",
            Force::EpsCapsule { .. } => "eps_capsule",
        }
    }

    pub fn is_pair_force(&self) -> bool {
        matches!(
            self,
            Force::Collisions
                | Force::NonSpecific { .. }
                | Force::Hertzian { .. }
                | Force::Dlvo { .. }
                | Force::AdhesiveCollisions
                | Force::SolidCollisions
                | Force::StickyCollisions
                | Force::CompleteCollisions { .. }
                | Force::SpeciesPairs { .. }
                | Force::ChemicalAdhesion { .. }
                | Force::EpsAdhesion { .. }
        )
    }

    /// Does this force need the neighbour list?
    pub fn needs_neighbours(&self) -> bool {
        self.is_pair_force() || matches!(self, Force::CapsuleCollisions { .. })
    }

    /// Largest centre-centre distance at which this force can act, given the
    /// largest node radius (sets the neighbour-list cutoff).
    pub fn range(&self, max_radius: f64) -> f64 {
        match *self {
            Force::Collisions | Force::Hertzian { .. } => 2.0 * max_radius,
            Force::NonSpecific { range_factor, .. } => {
                (range_factor * max_radius).max(2.0 * max_radius)
            }
            Force::Dlvo { .. } => 5.0,
            Force::AdhesiveCollisions => 4.0 * max_radius,
            Force::SolidCollisions => 2.0 * max_radius,
            Force::StickyCollisions => 4.0 * max_radius,
            Force::CompleteCollisions { .. } => 2.0 * max_radius,
            Force::SpeciesPairs { range, .. } => 2.0 * max_radius + range,
            Force::ChemicalAdhesion { range, .. } => 2.0 * max_radius + range,
            Force::EpsAdhesion { range, .. } => range,
            // the capsule repulsion runs on its own body-centre
            // grid, but the reach must still carry 2 * r_max or a
            // capsule-only contact is lost the way cap-to-cap
            // contacts were before the contact-search fix
            Force::EpsCapsule { r_max, .. } => 2.0 * max_radius + 2.0 * r_max,
            _ => 0.0,
        }
    }

    /// The one-body part of the force on node `n`.
    #[inline]
    pub fn single_body(&self, n: &Node, dt: f64, _temperature: f64, rng: &mut Rng) -> V3 {
        let s: &Sphere = &n.body;
        match *self {
            Force::Brownian { constant } => rng.random_noise3(constant / dt.sqrt()),
            Force::Friction { constant } => vec3::scale(-constant, s.velocity),
            Force::Gravity { constant } => [0.0, -s.mass * constant, 0.0],
            Force::StokesLaw { viscosity } => vec3::scale(
                -6.0 * std::f64::consts::PI * viscosity * s.radius(),
                s.velocity,
            ),
            Force::RandomWalk { constant, rate } => {
                if rng.next_f64() > rate * dt {
                    ZERO
                } else {
                    rng.random_noise3(constant / dt.sqrt())
                }
            }
            _ => ZERO,
        }
    }

    /// Force on node `i` from node `j` (pair forces only).
    #[inline]
    pub fn pair(&self, env: &PairEnv, i: usize, j: usize) -> Option<V3> {
        let (ni, nj) = (&env.nodes[i], &env.nodes[j]);
        if !nj.geometric || !ni.geometric {
            return None;
        }
        match *self {
            Force::Collisions => {
                if env.same_body(i, j) {
                    return None; // rods/chains: internal spheres are held by the spine
                }
                collision_force(
                    env.bounds,
                    ni.body.position,
                    ni.body.radius(),
                    nj.body.position,
                    nj.body.radius(),
                    env.k,
                    env.dt,
                )
            }
            Force::Hertzian {
                p_interaction,
                spring_constant,
                ..
            } => {
                if env.same_body(i, j) {
                    return None;
                }
                if env.pair_rng(i, j).next_f64() > p_interaction * env.dt {
                    return None;
                }
                collision_force(
                    env.bounds,
                    ni.body.position,
                    ni.body.radius(),
                    nj.body.position,
                    nj.body.radius(),
                    spring_constant,
                    env.dt,
                )
            }
            Force::NonSpecific {
                p_adhesion,
                range_factor,
                spring_constant,
            } => {
                if ni.agent == nj.agent {
                    return None;
                }
                let line = env
                    .bounds
                    .shortest_vector(ni.body.position, nj.body.position);
                let distance = vec3::norm(line);
                let (r1, r2) = (ni.body.radius(), nj.body.radius());
                // range from the lower-id node (Java processes the pair there)
                let r_low = if ni.id < nj.id { r1 } else { r2 };
                let range = range_factor * r_low;
                if distance > range || distance <= (r1 + r2) * 1.01 {
                    return None;
                }
                if env.pair_rng(i, j).next_f64() > p_adhesion * env.dt {
                    return None;
                }
                let dir = vec3::normalize(line); // from j to i
                let mut f =
                    spring_constant / (distance * distance) - spring_constant / (range * range);
                // Java: |F| below min(r)*dt is raised to min(r)*dt (same direction).
                let floor = r1.min(r2) * env.dt;
                if f != 0.0 && f.abs() < floor {
                    f = floor * f.signum();
                }
                Some(vec3::scale(-f, dir)) // attraction: towards j
            }
            Force::Dlvo { ces, cvdw, kappa } => {
                let line = env
                    .bounds
                    .shortest_vector(nj.body.position, ni.body.position); // i -> j
                let mut d = vec3::norm(line);
                if d > 5.0 {
                    return None;
                }
                if d < 6.0 / kappa {
                    d = 6.0 / kappa;
                }
                let mag = ces * kappa * (-kappa * d).exp() - cvdw * d.powi(-2);
                if mag == 0.0 {
                    return None;
                }
                Some(vec3::scale(mag, vec3::normalize(line)))
            }
            Force::SpeciesPairs {
                range,
                ref table,
                n,
                ..
            } => {
                if ni.agent == nj.agent {
                    return None;
                }
                let (a, b) = (ni.species as usize, nj.species as usize);
                if a >= n || b >= n {
                    return None;
                }
                let strength = table[a * n + b];
                if strength == 0.0 {
                    return None;
                }
                let line = env
                    .bounds
                    .shortest_vector(ni.body.position, nj.body.position); // j -> i
                let distance = vec3::norm(line);
                let gap = distance - ni.body.radius() - nj.body.radius();
                if gap <= 0.0 || gap >= range {
                    return None;
                }
                let f = strength * (1.0 - gap / range);
                Some(vec3::scale(-f, vec3::normalize(line))) // f > 0: towards j
            }
            Force::ChemicalAdhesion {
                chem,
                range,
                strength,
                half,
                hill,
                ..
            } => {
                if ni.agent == nj.agent {
                    return None;
                }
                let field = env.field?;
                let line = env
                    .bounds
                    .shortest_vector(ni.body.position, nj.body.position); // j -> i
                let distance = vec3::norm(line);
                let gap = distance - ni.body.radius() - nj.body.radius();
                if gap <= 0.0 || gap >= range {
                    return None;
                }
                // the matrix between them, halfway along the line of centres
                let mid = env
                    .bounds
                    .into_bounds(vec3::add(nj.body.position, vec3::scale(0.5, line)));
                let c = field.sheppard_concentration(chem, mid);
                if c <= 0.0 {
                    return None;
                }
                let ch = if hill == 1.0 { c } else { c.powf(hill) };
                let kh = if hill == 1.0 { half } else { half.powf(hill) };
                let s = strength * ch / (kh + ch);
                if s == 0.0 {
                    return None;
                }
                let f = s * (1.0 - gap / range);
                Some(vec3::scale(-f, vec3::normalize(line)))
            }
            Force::EpsAdhesion { .. } => self.eps_pair(env, i, j).map(|(_, f)| f),
            Force::CompleteCollisions { .. } => {
                // sphere-sphere part only; anything touching a rod is
                // handled in the rod pass
                if ni.agent == nj.agent || env.is_rod(i) || env.is_rod(j) {
                    return None;
                }
                collision_force(
                    env.bounds,
                    ni.body.position,
                    ni.body.radius(),
                    nj.body.position,
                    nj.body.radius(),
                    env.k,
                    env.dt,
                )
            }
            Force::AdhesiveCollisions => {
                if env.same_body(i, j) {
                    return None;
                }
                let (r1, r2) = (ni.body.radius(), nj.body.radius());
                let raw = env
                    .bounds
                    .shortest_vector(ni.body.position, nj.body.position); // c1 - c2
                let distance = vec3::norm(raw);
                let delta = r1 + r2 - distance;
                let sticky = (r1 + r2) * 2.0 - distance;
                let floor = r1.min(r2) * env.dt;
                let mut f = if delta > 0.0 {
                    vec3::scale(delta * delta * env.k, raw)
                } else if sticky > 0.0 {
                    let a1 = env.species[ni.species as usize].adherence;
                    let a2 = env.species[nj.species as usize].adherence;
                    let k = a1 * a2 * -env.constants.get("ADHESION_SPRING_CONSTANT");
                    vec3::scale(sticky * k, raw)
                } else {
                    return None;
                };
                if vec3::norm(f) < floor {
                    f = vec3::scale(floor, vec3::normalize(f));
                }
                Some(f)
            }
            Force::SolidCollisions => {
                let (r1, r2) = (ni.body.radius(), nj.body.radius());
                let line = env
                    .bounds
                    .shortest_vector(nj.body.position, ni.body.position); // c2 - c1
                let distance = vec3::norm(line);
                if r1 + r2 - distance <= 0.0 {
                    return None;
                }
                let rel = vec3::sub(nj.body.velocity, ni.body.velocity);
                let ll = vec3::dot(line, line);
                if ll == 0.0 {
                    return None;
                }
                let hit = vec3::scale(vec3::dot(rel, line) / ll, line);
                let e = env.constants.get("COLLISION_ELASTICITY");
                let (m1, m2) = (ni.body.mass, nj.body.mass);
                let ratio = ((1.0 + e) * (m1 * m2)) / (m1 + m2);
                Some(vec3::scale(ratio / env.dt, hit))
            }
            Force::StickyCollisions => {
                let (r1, r2) = (ni.body.radius(), nj.body.radius());
                let raw = env
                    .bounds
                    .shortest_vector(ni.body.position, nj.body.position);
                let delta = r1 + r2 - vec3::norm(raw);
                if delta >= 0.0 {
                    return None;
                }
                let mut f = vec3::scale(delta * delta * env.k, raw);
                let floor = r1.min(r2) * env.dt;
                if vec3::norm(f) < floor {
                    f = vec3::scale(floor, vec3::normalize(f));
                }
                Some(f)
            }
            _ => None,
        }
    }
}

/// Contact stiffness of `collisions_extended` (Java `CollisionsCapsular`),
/// which takes no parameter for it. `world::capsule_collisions` applies it and
/// `overdamped::check_stability` reads it, so the two cannot drift apart.
pub const CAPSULE_COLLISION_K: f64 = 100.0;

/// Force types added by later milestones (rods, rotation...).
pub fn from_json_extra(name: &str, j: &crate::json::Json) -> Result<Force, String> {
    match name {
        "wall_repulsion" | "repulsive_walls" => Ok(Force::WallRepulsion {
            strength: j.f("strength", j.f("constant", 1.0)),
            range: j.f("range", 1.0).max(1e-9),
        }),
        "species_pairs" | "species_interactions" => {
            let mut pairs = Vec::new();
            for p in j.arr("pairs") {
                let a = p.s("a", p.s("species_a", "")).to_string();
                let b = p.s("b", p.s("species_b", "")).to_string();
                if a.is_empty() || b.is_empty() {
                    return Err("species_pairs: each pair needs 'a' and 'b' species names".into());
                }
                pairs.push((a, b, p.f("strength", 0.0)));
            }
            Ok(Force::SpeciesPairs {
                range: j.f("range", 2.0).max(1e-9),
                pairs,
                table: Vec::new(),
                n: 0,
            })
        }
        "chemical_adhesion" | "matrix_adhesion" => {
            let chem_name = j.s("chemical", j.s("chem", ""));
            if chem_name.is_empty() {
                return Err("chemical_adhesion: needs 'chemical' (the field name)".into());
            }
            Ok(Force::ChemicalAdhesion {
                chem_name: chem_name.to_string(),
                chem: usize::MAX,
                range: j.f("range", 1.0).max(1e-9),
                strength: j.f("strength", j.f("constant", 1.0)),
                half: j.f("half", j.f("half_saturation", 1.0)).max(1e-12),
                hill: j.f("hill", 1.0).max(1e-9),
            })
        }
        "rod_harmonic_adhesion" => {
            let rest_length = j.f("rest_length", 0.0);
            if rest_length <= 0.0 {
                return Err("rod_harmonic_adhesion: needs 'rest_length' > 0 (um, axis to axis)".into());
            }
            Ok(Force::RodHarmonicAdhesion {
                range: j.f("range", 1.0).max(1e-9),
                strength: j.f("strength", j.f("k", 1.0)),
                rest_length,
                skin: j.f("skin", 1.0).max(0.0),
            })
        }
        "site_adhesion" => {
            let sites = j.f("sites", 3.0);
            if sites < 1.0 || sites.fract() != 0.0 {
                return Err("site_adhesion: 'sites' must be a whole number >= 1 (sites along a rod's spine: 1 middle, 2 ends, more evenly spaced)".into());
            }
            let slots = j.f("slots", 4.0);
            if slots < 1.0 || slots.fract() != 0.0 {
                return Err("site_adhesion: 'slots' must be a whole number >= 1 (bonds per site)".into());
            }
            let range = j.f("range", 0.0);
            if range <= 0.0 {
                return Err("site_adhesion: needs 'range' > 0 (um, surface gap)".into());
            }
            let k0 = j.f("k0", 0.0);
            if k0 < 0.0 {
                return Err("site_adhesion: 'k0' (detachment rate at zero force, 1/s) must be >= 0".into());
            }
            let f0 = j.f("f0", 1.0);
            if f0 <= 0.0 {
                return Err("site_adhesion: 'f0' (characteristic detachment force) must be > 0".into());
            }
            Ok(Force::SiteAdhesion {
                range,
                strength: j.f("strength", j.f("k", 1.0)),
                rate: j.f("rate", 1.0).max(0.0),
                sites: sites as usize,
                slots: slots as usize,
                k0,
                f0,
                form_interval: j.f("form_interval", 0.0).max(0.0),
            })
        }
        "rod_drag_anisotropy" => {
            let f = j.f("perpendicular_factor", 2.0);
            if f < 1.0 {
                return Err("rod_drag_anisotropy: 'perpendicular_factor' must be >= 1".into());
            }
            Ok(Force::RodDragAnisotropy {
                perpendicular_factor: f,
                scale_brownian: j.b("scale_brownian", true),
            })
        }
        "eps_adhesion" => Ok(Force::EpsAdhesion {
            range: j.f("range", 1.0).max(1e-9),
            strength: j.f("strength", j.f("constant", 1.0)),
            lambda: j.f("lambda", 1.0).max(1e-9),
            hill: j.f("hill", 1.0).max(1e-9),
            eps: j.f("eps", 1.0),
            max_bonds: j.f("max_bonds", 0.0).max(0.0) as usize,
        }),
        "eps_capsule" => {
            let r_max = j.f("r_max", j.f("r_eps_max", 0.0));
            if r_max < 0.0 {
                return Err("eps_capsule: 'r_max' (saturated shell thickness, um) must be >= 0".into());
            }
            let half = j.f("half", j.f("half_density", 1.0));
            if half <= 0.0 {
                return Err(
                    "eps_capsule: 'half' (the EPS surface density at half the maximum \
                     thickness) must be > 0"
                        .into(),
                );
            }
            let hill = j.f("hill", 1.0);
            if hill <= 0.0 {
                return Err("eps_capsule: 'hill' must be > 0".into());
            }
            let stiffness = j.f("stiffness", j.f("k", 1.0));
            if stiffness < 0.0 {
                return Err("eps_capsule: 'stiffness' (pN/um) must be >= 0".into());
            }
            if stiffness > CAPSULE_COLLISION_K {
                return Err(format!(
                    "eps_capsule: 'stiffness' {stiffness} is above the body contact stiffness \
                     {CAPSULE_COLLISION_K}; EPS is a hydrated gel, far softer than the \
                     envelope, and a shell this stiff would act as rigid armour instead"
                ));
            }
            Ok(Force::EpsCapsule { r_max, half, hill, stiffness })
        }
        _ => Err(format!("unknown force type '{name}'")),
    }
}

impl Force {
    /// `eps_adhesion` for one pair: (centre distance, force on node `i`).
    /// The distance is returned so the caller can apply the `max_bonds`
    /// mutual-nearest cap.
    #[inline]
    pub fn eps_pair(&self, env: &PairEnv, i: usize, j: usize) -> Option<(f64, V3)> {
        if let Force::EpsAdhesion {
            range,
            strength,
            lambda,
            hill,
            eps,
            ..
        } = *self
        {
            let (ni, nj) = (&env.nodes[i], &env.nodes[j]);
            if ni.agent == nj.agent {
                return None;
            }
            let line = env
                .bounds
                .shortest_vector(ni.body.position, nj.body.position); // j -> i
            let r = vec3::norm(line);
            if r <= 0.0 || r >= range {
                return None;
            }
            let level = |a: u32| {
                env.agents[a as usize]
                    .property("eps_level")
                    .unwrap_or(eps)
            };
            let amp = level(ni.agent) + level(nj.agent);
            let k = 0.5 * lambda;
            let (kh, rh) = if hill == 1.0 {
                (k, r)
            } else {
                (k.powf(hill), r.powf(hill))
            };
            let f = strength * amp * kh / (kh + rh);
            if f == 0.0 {
                return None;
            }
            Some((r, vec3::scale(-f / r, line))) // f > 0: towards j
        } else {
            None
        }
    }

    /// Resolve species names to indices (`species_pairs`). Pairs are
    /// symmetric: (a, b, s) also sets (b, a). Unknown names are an error.
    pub fn resolve(&mut self, species: &[Species]) -> Result<(), String> {
        self.resolve_with(species, &[])
    }

    /// As `resolve`, and also binds `chemical_adhesion` to its chemical index.
    pub fn resolve_with(
        &mut self,
        species: &[Species],
        chemicals: &[crate::chemistry::ChemicalDef],
    ) -> Result<(), String> {
        if let Force::ChemicalAdhesion { chem_name, chem, .. } = self {
            if !chemicals.is_empty() || *chem == usize::MAX {
                *chem = chemicals
                    .iter()
                    .position(|c| &c.name == chem_name)
                    .ok_or_else(|| {
                        format!("chemical_adhesion: no chemical named '{chem_name}' in this world")
                    })?;
            }
            return Ok(());
        }
        if let Force::SpeciesPairs { pairs, table, n, .. } = self {
            let idx = |name: &str| {
                species
                    .iter()
                    .position(|sp| sp.name == name)
                    .ok_or_else(|| format!("species_pairs: unknown species '{name}'"))
            };
            let m = species.len();
            let mut t = vec![0.0; m * m];
            for (a, b, s) in pairs.iter() {
                let (ia, ib) = (idx(a)?, idx(b)?);
                t[ia * m + ib] = *s;
                t[ib * m + ia] = *s;
            }
            *table = t;
            *n = m;
        }
        Ok(())
    }

    /// `wall_repulsion` on one node: away from each non-periodic face.
    pub fn wall(&self, bounds: &Bounds, n: &Node) -> V3 {
        let Force::WallRepulsion { strength, range } = *self else {
            return ZERO;
        };
        let p = n.body.position;
        let r = n.body.radius();
        let mut f = ZERO;
        for axis in 0..3 {
            for face in 0..2 {
                use crate::boundary::BoundaryKind::*;
                if matches!(bounds.kinds[axis][face], Cyclical | CyclicalCounting) {
                    continue;
                }
                let gap = if face == 0 {
                    p[axis] - r - bounds.min[axis]
                } else {
                    bounds.max[axis] - (p[axis] + r)
                };
                if gap < range {
                    let mag = strength * (1.0 - gap.max(0.0) / range);
                    f[axis] += if face == 0 { mag } else { -mag };
                }
            }
        }
        f
    }
}

/// `StandardCollisions.computeForce(c1, r1, c2, r2)`: the force on sphere 1
/// from sphere 2. Zero if not overlapping; otherwise `k * overlap` along the
/// line of centres. Java then enforces a *minimum* contact force of
/// `min(r1, r2) * TIME_STEP` (so a barely-touching pair is still pushed
/// apart) - reproduced here.
#[inline]
pub fn collision_force(
    bounds: &Bounds,
    c1: V3,
    r1: f64,
    c2: V3,
    r2: f64,
    k: f64,
    dt: f64,
) -> Option<V3> {
    let line = bounds.shortest_vector(c1, c2);
    let d2 = vec3::dot(line, line);
    let reach = r1 + r2;
    if d2 >= reach * reach {
        return None;
    }
    let distance = d2.sqrt();
    let delta = reach - distance;
    let dir = vec3::normalize(line);
    let mut f = vec3::scale(delta * k, dir);
    let floor = r1.min(r2) * dt;
    if vec3::norm(f) < floor {
        f = vec3::scale(floor, dir);
    }
    Some(f)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn collision_is_antisymmetric_and_zero_when_apart() {
        let b = Bounds::centred([100.0; 3]);
        let f12 =
            collision_force(&b, [0.0, 0.0, 0.0], 0.5, [0.8, 0.0, 0.0], 0.5, 75.0, 0.1).unwrap();
        let f21 =
            collision_force(&b, [0.8, 0.0, 0.0], 0.5, [0.0, 0.0, 0.0], 0.5, 75.0, 0.1).unwrap();
        assert!((f12[0] + 15.0).abs() < 1e-9); // 75 * 0.2, pointing -x
        assert_eq!(vec3::add(f12, f21), ZERO);
        assert!(collision_force(&b, ZERO, 0.5, [1.01, 0.0, 0.0], 0.5, 75.0, 0.1).is_none());
    }

    fn node(id: u64, agent: u32, p: V3) -> Node {
        let mut body = Sphere::new(1.0, 1.0);
        body.position = p;
        Node {
            id,
            agent,
            body,
            boundary: None,
            geometric: true,
            direction: [1.0, 0.0, 0.0],
            wrapped: [0; 3],
            escaped: false,
            crossed: 0,
            species: 0,
            multi: false,
        }
    }

    #[test]
    fn brownian_noise_is_bounded_by_k_over_sqrt_dt() {
        let n = node(0, 0, ZERO);
        let mut r = Rng::new(1);
        let f = Force::Brownian { constant: 2.4 };
        let bound = 2.4 / 0.1f64.sqrt();
        for _ in 0..1000 {
            let v = f.single_body(&n, 0.1, 298.0, &mut r);
            assert!(v.iter().all(|c| c.abs() <= bound));
        }
    }

    #[test]
    fn friction_opposes_velocity() {
        let mut n = node(0, 0, ZERO);
        n.body.velocity = [1.0, -2.0, 0.5];
        let f = Force::Friction { constant: 2.0 }.single_body(&n, 0.1, 298.0, &mut Rng::new(0));
        assert_eq!(f, [-2.0, 4.0, -1.0]);
    }

    #[test]
    fn nonspecific_attracts_symmetrically() {
        let b = Bounds::centred([100.0; 3]);
        let c = Constants::default();
        let nodes = vec![node(0, 0, [0.0, 0.0, 0.0]), node(1, 1, [1.5, 0.0, 0.0])];
        let agents: Vec<Agent> = Vec::new();
        let env = PairEnv {
            bounds: &b,
            field: None,
            k: 75.0,
            dt: 0.01,
            constants: &c,
            nodes: &nodes,
            agents: &agents,
            species: &[],
            seed: 1,
            step: 0,
        };
        let f = Force::NonSpecific {
            p_adhesion: 1000.0,
            range_factor: 4.0,
            spring_constant: 1.0,
        };
        let f01 = f.pair(&env, 0, 1).unwrap();
        let f10 = f.pair(&env, 1, 0).unwrap();
        assert!(f01[0] > 0.0, "node 0 pulled towards +x");
        assert!((f01[0] + f10[0]).abs() < 1e-12);
    }
}
