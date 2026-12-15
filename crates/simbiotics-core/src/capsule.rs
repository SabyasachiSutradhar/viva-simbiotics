//! Port extension (not in Java): the EPS capsule, a soft shell around each
//! cell that sets both the standoff between neighbours and the rest length of
//! their bonds.
//!
//! Cells secrete EPS when starved or stressed, and the secreted matrix sits
//! *around* each cell and *between* cells: it holds neighbours apart while
//! still binding them. Without it every bond pulls cells into contact
//! (`sitebonds::Params::tension` is tension-only with a rest length of
//! `r_a + r_b`), so nothing ever makes room for matrix.
//!
//! # The model
//!
//! Each cell carries an EPS **amount** `E` as the agent property
//! `eps_amount`, and derives a shell thickness from the amount per unit of
//! its own surface:
//!
//! ```text
//! A      = 2 pi r L_spine + 4 pi r^2        the cell's own surface area
//! sigma  = E / A                            EPS per unit surface
//! r_eps  = r_max * sigma^h / (half^h + sigma^h)
//! ```
//!
//! The effective radius `R_eff = r + r_eps` then drives **both** interactions:
//! a soft repulsion `k_eps` on overlap of the capsules, and (through
//! `SiteBody::radius`) the bond rest length. At `d = R_eff_a + R_eff_b` both
//! are zero, so a pair sits at a well-defined standoff with a continuous,
//! piecewise-linear, two-sided spring: slope `k_eps` below, bond stiffness
//! above. The curvature is bounded everywhere, so `overdamped::check_stability`
//! keeps working and the time step need not shrink.
//!
//! # Why density and not amount
//!
//! `sigma` is intensive. A rod that doubles in length doubles its EPS, but its
//! capsule should not double in thickness. Density also makes division
//! consistent: the mother splits `E` and `A` together, so both daughters
//! inherit the same `sigma` and the same shell, where splitting on amount
//! alone would halve each daughter's capsule at every division. The residual
//! real effect is that two daughters carry four end caps where the mother had
//! two, so the total area rises by `2 pi r^2` - at `L = 4.8`, `r = 0.4` that is
//! 14.08 -> 15.08, a 6.7% dilution of the shell at division, which is new
//! surface genuinely needing cover.
//!
//! # Why `r_eps` saturates
//!
//! Besides being the shape the biology asks for, saturation bounds the
//! neighbour search: the grid cell stays a known constant (`2 * r_max`) instead
//! of growing with whatever the whole-cell model emits.
//!
//! # Growth dilution is the loss term
//!
//! Tracking `E` and deriving `sigma = E / A` means a growing cell dilutes its
//! own capsule at rate `mu` for free, and the feedback runs the right way: a
//! starved cell has low `mu`, dilutes slowly, and builds a thick capsule. There
//! is deliberately no `k_shed` yet; it is only needed if capsules must shrink
//! in stationary phase, where `mu ~ 0` and dilution stalls.
//!
//! # What this must not touch
//!
//! **Not `body.radius()`.** That feeds drag (`sphere_drag`, `rod_cap_drag`),
//! node mass and volume, gravity through `delta_rho * volume`, and the division
//! threshold. EPS is roughly water density and must not add weight or drag like
//! cytoplasm. The shell lives in its own agent property, `eps_radius`, read
//! only by the two forces that want it.
//!
//! # Rejected: a Lennard-Jones shell
//!
//! An earlier form of this idea put a 12-6 Lennard-Jones potential on the
//! rod-rod minimum distance. Recorded here so it is not proposed again:
//!
//! - **Stiffness.** LJ curvature is `(4e/r^2)[156(s/r)^12 - 42(s/r)^6]`. With
//!   `s = 1 um`, `e = 1 pN um` the spring constant is 57 at the well bottom but
//!   2 340 at `0.9 s`, 13 200 at `0.8 s` and 185 000 at `0.7 s`. The engine's
//!   budget at `dt = 0.025` and `gamma ~ 5` is `k < 200`. A growing colony
//!   lives at 0.7-0.9 `s`, so the time step would have to fall 60-900x, and
//!   `check_stability` could not even gate it: LJ has no finite `k_max`.
//! - **A single application point un-aligns rods.** Measured in this repo: a
//!   single-point attraction between rods turns them *away* from parallel. The
//!   three-sample scheme in `rodfield::samples` exists to fix exactly that.
//! - **Pairwise LJ double-counts a many-body matrix**: one blob shared by six
//!   cells is counted fifteen times.
//!
//! The real deficiency was the rest length, not the functional form.

use crate::agent::{Agent, AgentKind};
use crate::forces::Force;
use crate::sitebonds::SiteBody;
use crate::vec3::{self, V3};
use crate::world::World;

/// The agent property holding the EPS amount `E` a cell has accumulated.
/// Set from outside through [`World::set_cell_eps_amounts`].
pub const AMOUNT: &str = "eps_amount";

/// The agent property holding a cell's EPS synthesis rate (amount per
/// second), set from outside through [`World::set_cell_eps_synthesis_rates`].
/// The engine integrates it into [`AMOUNT`] once per step.
///
/// The engine owns this integration rather than the controlling process
/// because cells divide between control intervals: the engine splits the
/// accumulated amount with the mass at the moment of division, where a
/// process pushing absolute amounts on its own schedule would overwrite that
/// split with a daughter it had never seen.
pub const RATE: &str = "eps_rate";

/// The agent property holding the derived shell thickness `r_eps`.
/// Recomputed from [`AMOUNT`] once per step by [`World::refresh_eps_shells`];
/// read by `sitebonds::site_body` and by the capsule repulsion pass. Zero
/// unless the model lists an `eps_capsule` force, so a model without one
/// behaves exactly as before.
pub const RADIUS: &str = "eps_radius";

/// Parameters of `eps_capsule`, as parsed from the force block.
#[derive(Clone, Copy, Debug)]
pub struct Params {
    /// `r_eps_max`: the thickness a saturated shell reaches, um.
    pub r_max: f64,
    /// The surface density `sigma` at which the shell is half of `r_max`.
    /// Parameterised this way, rather than as a raw `K_eps`, because
    /// `sigma`'s units are whatever the source of `eps_amount` emits.
    pub half: f64,
    /// Hill coefficient `h`. 1 is pure Monod, matching `eps_hill` in
    /// `PlateNutrientEPS`.
    pub hill: f64,
    /// `k_eps`: the soft spring constant of the shell, pN/um. Deliberately
    /// far below the body contact stiffness (`forces::CAPSULE_COLLISION_K`,
    /// 100): EPS is a hydrated gel, orders of magnitude softer than the
    /// envelope, and one radius with one stiffness would make a 0.3 um shell
    /// into rigid armour.
    pub stiffness: f64,
}

/// The surface area of a cell: a cylinder of length `l_spine` capped by a
/// sphere of radius `r`. `l_spine == 0` gives the sphere `4 pi r^2`.
#[inline]
pub fn surface_area(r: f64, l_spine: f64) -> f64 {
    use std::f64::consts::PI;
    2.0 * PI * r * l_spine.max(0.0) + 4.0 * PI * r * r
}

/// The shell thickness for an EPS surface density `sigma`.
///
/// Saturating Hill form, so the thickness is bounded by `r_max` however much
/// EPS the cell accumulates.
#[inline]
pub fn thickness(p: &Params, sigma: f64) -> f64 {
    let s = sigma.max(0.0);
    if s == 0.0 || p.r_max <= 0.0 {
        return 0.0;
    }
    let (sh, kh) = (s.powf(p.hill), p.half.max(1e-12).powf(p.hill));
    p.r_max * sh / (kh + sh)
}

impl World {
    /// The `eps_capsule` parameters, if the model lists the force.
    pub(crate) fn capsule_params(&self) -> Option<Params> {
        self.forces.iter().find_map(|f| match *f {
            Force::EpsCapsule { r_max, half, hill, stiffness } => {
                Some(Params { r_max, half, hill, stiffness })
            }
            _ => None,
        })
    }

    /// The spine length of agent `a`, or 0 for a single-node cell.
    pub(crate) fn agent_spine_length(&self, a: usize) -> f64 {
        let ag = &self.agents[a];
        if ag.rod.is_some() && ag.nodes.len() >= 2 {
            let (n0, n1) = (ag.nodes[0] as usize, ag.nodes[1] as usize);
            let p0 = self.nodes[n0].body.position;
            vec3::norm(self.bounds.shortest_vector(self.nodes[n1].body.position, p0))
        } else {
            0.0
        }
    }

    /// Recompute every living cell's `eps_radius` from its `eps_amount` and
    /// its current surface area.
    ///
    /// Called once per step, before the force passes, so the shell a cell
    /// shows to the repulsion and the shell it shows to its bonds are the same
    /// number. A model with no `eps_capsule` force leaves every `eps_radius`
    /// at zero and so is unaffected.
    pub(crate) fn refresh_eps_shells(&mut self) {
        let Some(p) = self.capsule_params() else {
            return;
        };
        let dt = self.dt();
        for a in 0..self.agents.len() {
            if !self.agents[a].alive || self.agents[a].kind != AgentKind::Cell {
                continue;
            }
            let Some(&n0) = self.agents[a].nodes.first() else {
                continue;
            };
            let r = self.nodes[n0 as usize].body.radius();
            let area = surface_area(r, self.agent_spine_length(a));
            // integrate this cell's synthesis over the step before deriving
            // the shell, so a rate set by a controlling process turns into
            // matrix at the engine's own time resolution
            let rate = self.agents[a].property(RATE).unwrap_or(0.0);
            let mut amount = self.agents[a].property(AMOUNT).unwrap_or(0.0).max(0.0);
            if rate != 0.0 {
                amount = (amount + rate * dt).max(0.0);
                self.agents[a].set_property(AMOUNT, amount);
            }
            let sigma = if area > 0.0 { amount / area } else { 0.0 };
            self.agents[a].set_property(RADIUS, thickness(&p, sigma));
        }
    }

    /// Set the EPS **amount** `E` of individual living cells, the quantity the
    /// capsule thickness is derived from.
    ///
    /// Distinct from [`World::set_cell_eps_levels`], which sets the 0-1
    /// `eps_level` amplitude that the `eps_adhesion` force reads. Returns how
    /// many cells changed.
    pub fn set_cell_eps_amounts(&mut self, ids: &[u64], amounts: &[f64]) -> usize {
        let mut n = 0;
        for (&id, &amount) in ids.iter().zip(amounts) {
            if let Some(a) = self.agent_by_id(id) {
                self.agents[a].set_property(AMOUNT, amount.max(0.0));
                n += 1;
            }
        }
        n
    }

    /// Set the EPS **synthesis rate** (amount per second) of individual living
    /// cells. The engine integrates it into the cell's `eps_amount` every
    /// step, and splits the accumulated amount with the mass at division.
    ///
    /// Named apart from `set_cell_eps_rates`, which sets the `secretor`
    /// behaviour's rate for EPS *particles* - a different mechanism that
    /// spawns free agents rather than thickening a shell.
    pub fn set_cell_eps_synthesis_rates(&mut self, ids: &[u64], rates: &[f64]) -> usize {
        let mut n = 0;
        for (&id, &rate) in ids.iter().zip(rates) {
            if let Some(a) = self.agent_by_id(id) {
                self.agents[a].set_property(RATE, rate.max(0.0));
                n += 1;
            }
        }
        n
    }

    /// The EPS amounts of the living cells, in `cell_ids` order.
    pub fn cell_eps_amounts(&self) -> Vec<f64> {
        self.agents
            .iter()
            .filter(|ag| ag.alive && ag.kind == AgentKind::Cell)
            .map(|ag| ag.property(AMOUNT).unwrap_or(0.0))
            .collect()
    }

    /// The derived shell thicknesses of the living cells, in `cell_ids` order.
    pub fn cell_eps_radii(&self) -> Vec<f64> {
        self.agents
            .iter()
            .filter(|ag| ag.alive && ag.kind == AgentKind::Cell)
            .map(|ag| ag.property(RADIUS).unwrap_or(0.0))
            .collect()
    }

    /// The soft capsule repulsion.
    ///
    /// Runs over the same body-centre grid as `capsule_collisions`, with every
    /// radius inflated by that cell's shell, so the search reach carries
    /// `2 * r_max` and capsule-only contacts are not lost the way cap-to-cap
    /// contacts were.
    ///
    /// A PAIR is skipped when *both* its shells are zero: there is no matrix
    /// between them, and the stiff body contact already owns that range. The
    /// skip cannot be applied per body, because a capsuled cell and a bare one
    /// must still stand off at `R_eff_a + r_b` - dropping the bare cell from
    /// the candidate list would leave the capsuled one with no partner and no
    /// force at all.
    pub(crate) fn eps_capsule_repulsion(&mut self, force_index: usize, threads: usize) {
        let Force::EpsCapsule { stiffness, .. } = self.forces[force_index] else {
            return;
        };
        if stiffness <= 0.0 {
            return;
        }
        let fid = self.forces[force_index].id();
        let feels: Vec<bool> = self.species.iter().map(|sp| sp.feels(fid)).collect();
        let bounds = &self.bounds;
        let nodes = &self.nodes;

        // One entry per living cell that has a shell: its geometry, with the
        // radius already inflated to R_eff.
        let mut bodies: Vec<SiteBody> = Vec::new();
        let mut shells: Vec<bool> = Vec::new();
        let mut items: Vec<(u32, V3)> = Vec::new();
        // Half length and R_eff per body, so the inner loop can reject a
        // candidate on the pair's own numbers instead of the global cell
        // size. See the same bound in `World::capsule_collisions`.
        let mut reach: Vec<(f64, f64)> = Vec::new();
        let (mut lmax, mut rmax) = (0.0f64, 0.0f64);
        let mut any_shell = false;
        for a in 0..self.agents.len() {
            let ag: &Agent = &self.agents[a];
            if !feels.get(ag.species as usize).copied().unwrap_or(false) {
                continue;
            }
            // `site_body` already returns R_eff = r + shell, the same radius
            // the bonds rest at, so the two sides of the spring meet at
            // exactly the same distance and the force is continuous there.
            let Some(body) = Self::site_body(&self.agents, nodes, bounds, a) else {
                continue;
            };
            let has = ag.property(RADIUS).unwrap_or(0.0) > 0.0;
            any_shell |= has;
            let (len, r) = (body.spine_length(), body.radius());
            lmax = lmax.max(len);
            rmax = rmax.max(r);
            items.push((bodies.len() as u32, bounds.into_bounds(body.centre())));
            reach.push((0.5 * len, r));
            bodies.push(body);
            shells.push(has);
        }
        if bodies.len() < 2 || !any_shell {
            return;
        }
        // two capsules can touch only if their centres are within
        // L_a/2 + L_b/2 + R_a + R_b <= lmax + 2 r_max = the cell size
        let grid = crate::rodfield::CentreGrid::new(lmax + 2.0 * rmax, &items, bounds);

        let (bodies, shells, items, grid, reach) = (&bodies, &shells, &items, &grid, &reach);
        let n = bodies.len();
        let threads = threads.max(1).min(n);
        let chunk = n.div_ceil(threads).max(1);
        let parts: Vec<Vec<(usize, V3)>> = std::thread::scope(|scope| {
            let handles: Vec<_> = (0..n)
                .step_by(chunk)
                .map(|lo| {
                    let hi = (lo + chunk).min(n);
                    scope.spawn(move || {
                        let mut out: Vec<(usize, V3)> = Vec::new();
                        let mut near: Vec<u32> = Vec::new();
                        for ka in lo..hi {
                            grid.near(items[ka].1, &mut near);
                            near.sort_unstable();
                            near.dedup();
                            if near.len() < 2 {
                                continue; // only the body itself
                            }
                            let a = &bodies[ka];
                            let (ha, ra) = reach[ka];
                            for &c in near.iter() {
                                let c = c as usize;
                                if c == ka || !(shells[ka] || shells[c]) {
                                    continue; // no matter between them
                                }
                                // `repel_from` touches only when the closest
                                // points of the two axes are within r_a + r_b,
                                // and those points are each within h of their
                                // own centre: beyond h_a + h_b + r_a + r_b the
                                // pair cannot touch, so skip the geometry
                                let (hb, rb) = reach[c];
                                let lim = ha + hb + ra + rb;
                                let dc = bounds.shortest_vector(items[c].1, items[ka].1);
                                if vec3::dot(dc, dc) > lim * lim {
                                    continue;
                                }
                                // each body computes only the force on its own
                                // nodes, so the pair is symmetric without a
                                // shared accumulator
                                a.repel_from(&bodies[c], stiffness, bounds, &mut out);
                            }
                        }
                        out
                    })
                })
                .collect();
            handles
                .into_iter()
                .map(|h| h.join().expect("capsule shell thread"))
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

    const P: Params = Params { r_max: 0.3, half: 2.0, hill: 1.0, stiffness: 5.0 };

    #[test]
    fn the_shell_saturates_at_r_max() {
        assert_eq!(thickness(&P, 0.0), 0.0);
        // at sigma == half the shell is half of r_max
        assert!((thickness(&P, 2.0) - 0.15).abs() < 1e-12);
        // and it never exceeds r_max however much EPS accumulates
        assert!(thickness(&P, 1e9) < 0.3);
        assert!(thickness(&P, 1e9) > 0.2999);
        // monotone
        assert!(thickness(&P, 1.0) < thickness(&P, 4.0));
    }

    #[test]
    fn a_hill_coefficient_sharpens_the_switch() {
        let steep = Params { hill: 4.0, ..P };
        // both pass through half of r_max at sigma == half
        assert!((thickness(&steep, 2.0) - 0.15).abs() < 1e-12);
        // but the steep one is lower below it and higher above
        assert!(thickness(&steep, 1.0) < thickness(&P, 1.0));
        assert!(thickness(&steep, 4.0) > thickness(&P, 4.0));
    }

    #[test]
    fn surface_area_is_the_capped_cylinder() {
        use std::f64::consts::PI;
        // a sphere: no spine
        assert!((surface_area(0.5, 0.0) - 4.0 * PI * 0.25).abs() < 1e-12);
        // a rod: barrel plus the two caps, which together make one sphere
        let (r, l) = (0.4, 4.0);
        let want = 2.0 * PI * r * l + 4.0 * PI * r * r;
        assert!((surface_area(r, l) - want).abs() < 1e-12);
        // longer rod, more area
        assert!(surface_area(r, 5.0) > surface_area(r, 4.0));
    }

    /// The point of deriving the shell from a DENSITY: a mother that splits
    /// its amount in two hands both daughters the shell it had itself, give
    /// or take the new surface the two fresh end caps need.
    #[test]
    fn division_preserves_the_shell_up_to_the_new_end_caps() {
        let (r, l) = (0.4, 4.8);
        let area_mother = surface_area(r, l);
        let e = 30.0;
        let shell_mother = thickness(&P, e / area_mother);
        // each daughter: half the amount, half the spine, its own two caps
        let area_daughter = surface_area(r, l / 2.0);
        let shell_daughter = thickness(&P, (e / 2.0) / area_daughter);
        assert!(shell_daughter < shell_mother, "the new caps must dilute it");
        // but only slightly: the area rises by 2 pi r^2 out of 14.08
        let dilution = 1.0 - shell_daughter / shell_mother;
        assert!(dilution < 0.07, "dilution {dilution} should be a few percent");
        // and splitting on AMOUNT alone would have been far worse
        let naive = thickness(&P, (e / 2.0) / area_mother);
        assert!(naive < shell_daughter * 0.8, "amount-splitting halves the shell");
    }
}
