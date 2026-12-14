//! Overdamped Langevin dynamics for `"mode": "updated"` (port extension, not
//! in Java).
//!
//! Each step a node moves by `dx = M F dt + noise`, where the mobility `M`
//! is `1/gamma` for a sphere and, for a rod's end node with unit axis `u`,
//! `uu/gamma_par + (I - uu)/gamma_perp`. The thermal displacement has
//! variance `2 kT dt / gamma` per direction (along and across a rod
//! separately), so a free node diffuses at `D = kT / gamma` (Stokes-Einstein)
//! and drag and noise obey fluctuation-dissipation. There is no mass and no
//! velocity memory; the reported velocity is `dx / dt`.
//!
//! Explicit Euler for a spring `k` between two nodes of drag `gamma` is
//! stable for `dt < gamma / k` (the extension is multiplied by
//! `1 - 2 k dt / gamma` each step); `check_stability` refuses models past it.

use crate::drag::{kt, rod_cap_drag, rod_cap_drag_isotropic, sphere_drag};
use crate::forces::Force;
use crate::mode::{Dynamics, RodDrag};
use crate::morphology::Morphology;
use crate::rng::Rng;
use crate::vec3::{self, V3};
use crate::world::World;

/// Drag of one node: along the rod axis, across it, and the axis (None for
/// spheres and other bodies, which are isotropic with `par`).
#[derive(Clone, Copy, Debug, PartialEq)]
pub struct NodeDrag {
    pub par: f64,
    pub perp: f64,
    pub axis: Option<V3>,
}

/// Displacement `M F dt` for one node.
#[inline]
pub fn mobility_step(force: V3, d: &NodeDrag, dt: f64) -> V3 {
    match d.axis {
        None => vec3::scale(dt / d.par, force),
        Some(u) => {
            let fp = vec3::scale(vec3::dot(force, u), u);
            let fq = vec3::sub(force, fp);
            vec3::add(vec3::scale(dt / d.par, fp), vec3::scale(dt / d.perp, fq))
        }
    }
}

/// Thermal displacement for one node: Gaussian with variance
/// `2 kT dt / gamma` along each principal direction.
#[inline]
pub fn thermal_step(kt: f64, dt: f64, d: &NodeDrag, rng: &mut Rng) -> V3 {
    let xi = [rng.normal(), rng.normal(), rng.normal()];
    let a_par = (2.0 * kt * dt / d.par).sqrt();
    match d.axis {
        None => vec3::scale(a_par, xi),
        Some(u) => {
            let a_perp = (2.0 * kt * dt / d.perp).sqrt();
            let xp = vec3::scale(vec3::dot(xi, u), u);
            let xq = vec3::sub(xi, xp);
            vec3::add(vec3::scale(a_par, xp), vec3::scale(a_perp, xq))
        }
    }
}


fn rod_drag(dynamics: &Dynamics, r: f64, spine: f64) -> (f64, f64) {
    match dynamics.rod_drag {
        RodDrag::SlenderBody => rod_cap_drag(dynamics.viscosity, r, spine),
        RodDrag::Isotropic => rod_cap_drag_isotropic(dynamics.viscosity, r, spine),
    }
}

/// Drag and volume of every node, from the current sizes (cells grow, so
/// this is recomputed each step). Allocates; `node_drags_into` is the
/// per-step entry point and reuses the caller's buffers.
pub fn node_drags(w: &World, dynamics: &Dynamics) -> (Vec<NodeDrag>, Vec<f64>) {
    let mut drags = Vec::new();
    let mut volumes = Vec::new();
    node_drags_into(w, dynamics, &mut drags, &mut volumes);
    (drags, volumes)
}

/// `node_drags` into buffers the caller keeps between steps, so the hot path
/// does not allocate two `O(n)` vectors every step.
pub fn node_drags_into(
    w: &World,
    dynamics: &Dynamics,
    drags: &mut Vec<NodeDrag>,
    volumes: &mut Vec<f64>,
) {
    let eta = dynamics.viscosity;
    let n = w.nodes.len();
    drags.clear();
    drags.reserve(n);
    volumes.clear();
    volumes.reserve(n);
    for node in &w.nodes {
        let g = sphere_drag(eta, node.body.radius());
        drags.push(NodeDrag { par: g, perp: g, axis: None });
        volumes.push(w.mass_prefactor() * std::f64::consts::PI * node.body.radius().powi(3));
    }
    for ag in &w.agents {
        if !ag.alive || ag.rod.is_none() || ag.nodes.len() < 2 {
            continue;
        }
        let (n0, n1) = (ag.nodes[0] as usize, ag.nodes[1] as usize);
        let axis = w
            .bounds
            .shortest_vector(w.nodes[n1].body.position, w.nodes[n0].body.position);
        let spine = vec3::norm(axis);
        let r = w.nodes[n0].body.radius();
        let (par, perp) = rod_drag(dynamics, r, spine);
        let u = if spine > 0.0 { Some(vec3::scale(1.0 / spine, axis)) } else { None };
        let d = NodeDrag { par, perp, axis: u };
        // half the rod's volume pi r^2 (L + cap r), at the current spine
        let cap = ag.rod.map_or(4.0 / 3.0, |rod| rod.cap);
        let v = std::f64::consts::PI * r * r * (spine + cap * r) / 2.0;
        for n in [n0, n1] {
            drags[n] = if u.is_some() { d } else { NodeDrag { par, perp: par, axis: None } };
            volumes[n] = v;
        }
    }
}

/// Temperature used for the thermal noise.
pub fn temperature(w: &World, dynamics: &Dynamics) -> f64 {
    dynamics.temperature.unwrap_or(w.temperature)
}

/// Per-node thermal displacement for this step; one random stream per
/// (step, node id), so the result does not depend on the thread count.
pub fn thermal_displacements(w: &World, dynamics: &Dynamics, drags: &[NodeDrag]) -> Vec<V3> {
    let mut out = Vec::new();
    thermal_displacements_into(w, dynamics, drags, &mut out);
    out
}

/// `thermal_displacements` into a buffer the caller keeps between steps.
pub fn thermal_displacements_into(
    w: &World,
    dynamics: &Dynamics,
    drags: &[NodeDrag],
    out: &mut Vec<V3>,
) {
    let t = temperature(w, dynamics);
    let dt = w.dt();
    let flat = crate::morphology::plane_constraint(&w.constants).map(|(a, _)| a);
    out.clear();
    out.reserve(w.nodes.len());
    if t <= 0.0 {
        out.resize(w.nodes.len(), [0.0; 3]);
        return;
    }
    let e = kt(t);
    for (n, d) in w.nodes.iter().zip(drags) {
        let mut rng = Rng::stream(w.seed ^ 0x7E3A_1D0B_u64, w.step_count, n.id);
        let mut x = thermal_step(e, dt, d, &mut rng);
        if let Some(a) = flat {
            x[a] = 0.0;
        }
        out.push(x);
    }
}

/// Buoyant weight of a node of volume `v` (um^3): `delta_rho v g 1e-6` pN
/// along -y (delta_rho in kg/m^3, g in m/s^2).
#[inline]
pub fn buoyant_weight(dynamics: &Dynamics, v: f64) -> V3 {
    [0.0, -dynamics.delta_rho * v * dynamics.g * 1e-6, 0.0]
}

/// Largest stable time step: the smallest node drag at birth over the
/// stiffest spring in the model. Errors name both.
pub fn check_stability(w: &World) -> Result<(), String> {
    let Some(dynamics) = w.dynamics.as_ref() else {
        return Ok(());
    };
    let eta = dynamics.viscosity;
    // smallest drag of any species' node at birth
    let mut g_min = f64::INFINITY;
    let mut g_who = String::new();
    let mut has_rods = false;
    for sp in &w.species {
        let g = match &sp.morphology {
            Morphology::Bacillus { radius, ends } => {
                has_rods = true;
                let spine = vec3::norm(vec3::sub(ends[1], ends[0]));
                let (a, b) = rod_drag(dynamics, *radius, spine);
                a.min(b)
            }
            m => sphere_drag(eta, m.node_diameter() / 2.0),
        };
        if g < g_min {
            g_min = g;
            g_who = sp.name.clone();
        }
    }
    if !g_min.is_finite() {
        return Ok(());
    }
    // stiffest spring
    let mut springs: Vec<(f64, String)> = Vec::new();
    if has_rods {
        springs.push((w.constants.get("INTERNAL_SPRING_CONSTANT"), "INTERNAL_SPRING_CONSTANT (rod spine)".into()));
    }
    // The largest radius in the model, for the forces whose stiffness scales
    // with the contact distance.
    let r_max = w
        .species
        .iter()
        .map(|sp| sp.morphology.node_diameter() / 2.0)
        .fold(0.0f64, f64::max);
    // This match is EXHAUSTIVE on purpose: no wildcard arm. A force variant
    // added without declaring its stiffness here fails to compile, instead of
    // escaping the guard and letting an unstable model run to completion.
    for f in &w.forces {
        match *f {
            // --- true linear springs: k is the force per unit extension ---
            Force::Collisions => springs.push((
                w.constants.get("COLLISION_SPRING_CONSTANT"),
                "COLLISION_SPRING_CONSTANT (collisions)".into(),
            )),
            Force::CapsuleCollisions { .. } => springs.push((
                crate::forces::CAPSULE_COLLISION_K,
                format!(
                    "collisions_extended (fixed {})",
                    crate::forces::CAPSULE_COLLISION_K
                ),
            )),
            Force::CompleteCollisions { k, .. } => {
                springs.push((k, "collisions_complete k (rod contacts)".into()));
                // sphere-sphere contacts of collisions_complete use the
                // world's COLLISION_SPRING_CONSTANT, not k
                if w.species.iter().any(|sp| !matches!(sp.morphology, Morphology::Bacillus { .. })) {
                    springs.push((
                        w.constants.get("COLLISION_SPRING_CONSTANT"),
                        "COLLISION_SPRING_CONSTANT (collisions_complete between spheres)".into(),
                    ));
                }
            }
            Force::NonSpecific { spring_constant, .. } => {
                springs.push((spring_constant, "collisions_nonspecific spring_constant".into()))
            }
            Force::Hertzian { spring_constant, .. } => {
                // Java's integer exponents make this force linear in the
                // overlap, so its spring constant is the spring constant.
                springs.push((spring_constant, "collisions_hertzian spring_constant".into()))
            }
            Force::SiteAdhesion { strength, .. } => springs.push((strength, "site_adhesion strength".into())),
            Force::RodHarmonicAdhesion { strength, .. } => {
                springs.push((strength, "rod_harmonic_adhesion strength".into()))
            }

            // --- quadratic contact solvers: |F| = k d^2 * (raw separation),
            // so |dF/dx| is largest at full overlap, about 3 k (2 r_max)^2 ---
            Force::AdhesiveCollisions => {
                let scale = 3.0 * (2.0 * r_max).powi(2);
                springs.push((
                    w.constants.get("COLLISION_SPRING_CONSTANT") * scale,
                    "collisions_adhesive (quadratic COLLISION_SPRING_CONSTANT)".into(),
                ));
                springs.push((
                    w.constants.get("ADHESION_SPRING_CONSTANT") * scale,
                    "collisions_adhesive (quadratic ADHESION_SPRING_CONSTANT)".into(),
                ));
            }
            Force::StickyCollisions => springs.push((
                w.constants.get("COLLISION_SPRING_CONSTANT") * 3.0 * (2.0 * r_max).powi(2),
                "collisions_sticky (quadratic COLLISION_SPRING_CONSTANT)".into(),
            )),

            // --- bounded forces that fade to zero over a length: the largest
            // slope is the amplitude over that length ---
            Force::WallRepulsion { strength, range } => {
                springs.push((strength.abs() / range, "wall_repulsion strength / range".into()))
            }
            Force::SpeciesPairs { range, ref pairs, .. } => {
                let s = pairs.iter().map(|(_, _, s)| s.abs()).fold(0.0f64, f64::max);
                springs.push((s / range, "species_pairs max |strength| / range".into()));
            }
            Force::ChemicalAdhesion { strength, range, .. } => springs.push((
                strength.abs() / range,
                "chemical_adhesion strength / range".into(),
            )),
            Force::EpsCapsule { stiffness, .. } => {
                // a linear soft spring in the capsule overlap: the slope IS
                // the stiffness, which is why the shell was given a bounded
                // piecewise-linear law rather than a Lennard-Jones one whose
                // curvature has no finite maximum to report here
                springs.push((stiffness.abs(), "eps_capsule stiffness".into()));
            }
            Force::EpsAdhesion { strength, lambda, hill, .. } => {
                // F = strength * (e_i + e_j) * K^h / (K^h + r^h), K = lambda/2,
                // eps_level <= 1 so the amplitude is at most 2 * strength. The
                // profile's steepest slope is h / (4 K) times the amplitude.
                springs.push((
                    strength.abs() * hill / lambda,
                    "eps_adhesion strength * hill / lambda".into(),
                ));
            }
            Force::Dlvo { ces, cvdw, kappa } => {
                // Java clamps the separation to d >= 6 / kappa; the slope of
                // Ces kappa e^(-kappa d) - CvdW / d^2 is largest there.
                let d = 6.0 / kappa.max(1e-12);
                springs.push((
                    (ces * kappa * kappa * (-6.0f64).exp()).abs() + (2.0 * cvdw / d.powi(3)).abs(),
                    "dlvo (slope at the 6/kappa clamp)".into(),
                ));
            }

            // --- forces that carry no stiffness of their own ---
            // Bond springs are collected below; the drag, noise and gravity
            // forces are refused in updated mode (`mode::UPDATED_FORBIDDEN_FORCES`).
            Force::Interactions | Force::RigidBonds => {}
            Force::Brownian { .. }
            | Force::Friction { .. }
            | Force::Gravity { .. }
            | Force::StokesLaw { .. }
            | Force::RandomWalk { .. }
            | Force::RodDragAnisotropy { .. } => {}
            // `collisions_solid` exchanges momentum (an impulse proportional to
            // the relative velocity over dt). Overdamped dynamics has no
            // momentum, so it is refused in updated mode and never reaches here.
            Force::SolidCollisions => {}
        }
    }
    // Bond springs. The spine is counted above; cell-cell and cell-surface
    // bonds take their constant from the interaction mechanism, counted below.
    if w.forces
        .iter()
        .any(|f| matches!(f, Force::Interactions | Force::RigidBonds))
    {
        let has_eps = w.species.iter().any(|sp| {
            sp.kind == crate::agent::AgentKind::Eps
                || sp
                    .behaviours
                    .iter()
                    .any(|b| matches!(b.kind, crate::behaviour::Kind::EpsSecretion { .. }))
        });
        if has_eps {
            for name in ["EPS_TO_CELL_SPRING_CONSTANT", "EPS_TO_EPS_SPRING_CONSTANT"] {
                springs.push((w.constants.get(name), format!("{name} (EPS bonds)")));
            }
        }
    }
    for m in &w.interactions.mechanisms {
        springs.push((m.spring_constant, format!("interaction mechanism '{}' spring_constant", m.id)));
    }
    let Some((k_max, k_who)) = springs
        .into_iter()
        .filter(|(k, _)| *k > 0.0)
        .max_by(|a, b| a.0.total_cmp(&b.0))
    else {
        return Ok(());
    };
    let dt_max = g_min / k_max;
    let dt = w.dt();
    if dt >= dt_max {
        return Err(format!(
            "mode updated: TIME_STEP = {dt} s is unstable for the overdamped dynamics: the \
             stiffest spring, {k_who} = {k_max}, with the smallest drag {g_min:.3e} pN s/um \
             (species '{g_who}', viscosity {eta}) needs TIME_STEP < {dt_max:.2e} s; \
             lower TIME_STEP or the spring constant, or raise the viscosity"
        ));
    }
    Ok(())
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn mobility_of_a_sphere_is_dt_over_gamma() {
        let d = NodeDrag { par: 2.0, perp: 2.0, axis: None };
        assert_eq!(mobility_step([1.0, -4.0, 0.5], &d, 0.1), [0.05, -0.2, 0.025]);
    }

    #[test]
    fn rod_moves_more_easily_along_its_axis() {
        let d = NodeDrag { par: 1.0, perp: 2.0, axis: Some([1.0, 0.0, 0.0]) };
        let along = mobility_step([1.0, 0.0, 0.0], &d, 1.0);
        let across = mobility_step([0.0, 1.0, 0.0], &d, 1.0);
        assert_eq!(along, [1.0, 0.0, 0.0]);
        assert_eq!(across, [0.0, 0.5, 0.0]);
    }

    #[test]
    fn thermal_variance_matches_2_kt_dt_over_gamma() {
        let d = NodeDrag { par: 0.5, perp: 2.0, axis: Some([0.0, 0.0, 1.0]) };
        let (e, dt) = (4e-3, 0.1);
        let n = 200_000;
        let (mut s_par, mut s_perp) = (0.0, 0.0);
        for i in 0..n {
            let mut rng = Rng::stream(7, 1, i);
            let x = thermal_step(e, dt, &d, &mut rng);
            s_par += x[2] * x[2];
            s_perp += x[0] * x[0];
        }
        let (v_par, v_perp) = (s_par / n as f64, s_perp / n as f64);
        let (p_par, p_perp) = (2.0 * e * dt / 0.5, 2.0 * e * dt / 2.0);
        // relative s.e. of a variance estimate ~ sqrt(2/n) = 0.32 %
        assert!((v_par / p_par - 1.0).abs() < 0.015, "{v_par} vs {p_par}");
        assert!((v_perp / p_perp - 1.0).abs() < 0.015, "{v_perp} vs {p_perp}");
    }
}
