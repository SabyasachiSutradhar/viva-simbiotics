//! Cell morphologies (`library.morphologies.*`): how an agent's body is built
//! from nodes, how it grows, when and how it divides.
//!
//! * `Sphere` - a bare `Sphere(d)` geometry handed to `CellSpecies` (what the
//!   Figure 9 stress tests use): one node, no variation.
//! * `Coccus` - `CoccusMorphology(radius)`: one node whose *density* is set
//!   so the cell's target diameter is drawn from
//!   `d * U[1 - v/2, 1 + v/2]`, `v = INITIAL_VOLUME_VARIATION`
//!   (`setDensityByTargetDiameter`). Growth then re-derives the diameter from
//!   mass / density, so cells are born with slightly different sizes.
//! * `Bacillus` - `BacillusMorphology` + `CapsularBody`: a rod made of two
//!   end spheres of radius `r` joined by an internal "tubular" spine bond
//!   (`INTERNAL_SPRING_CONSTANT`, extension limit 125 %, rest length = the
//!   spine length `L`). The body's volume is `pi r^2 (L + 4 r / 3)`; Java
//!   writes `(4/3)*r`, integer division, so mode base uses `pi r^2 (L + r)`
//!   (`PORT_SPHERE_MASS_PREFACTOR`, see `Rod`). Each end sphere carries half
//!   the mass. Growth adds mass and lengthens the spine; the rod divides when
//!   `L >= 2 L_birth + 2 r` into two rods of length `L_birth` laid end to end
//!   along the old axis (`CapsularBody.divide`). Rod-rod contacts are
//!   resolved by the segment-segment `collisions_extended` force.
//! * `Chained` / `Branching` - `ChainedMorphology` / `BranchingMorphology`:
//!   spheres joined by internal bonds into a chain or a tree (bond rest
//!   length `r1 + r2`, spring offset = initial gap, never breaks). Java's
//!   chained and branching bodies do not divide; growth acts on the parent
//!   sphere.

use crate::agent::{Agent, Bond, BondKind, Node, Rod};
use crate::behaviour::Species;
use crate::geometry::{volume_of_sphere, Sphere};
use crate::json::Json;
use crate::rng::Rng;
use crate::vec3::{self, V3, ZERO};
use crate::world::World;

/// One sphere of a chained / branching body.
#[derive(Clone, Debug, PartialEq)]
pub struct BodyNode {
    /// Position relative to the spawn point (along +x before rotation).
    pub offset: V3,
    pub diameter: f64,
    /// Index of the node it is bonded to (ignored for node 0, the parent).
    pub parent: usize,
}

#[derive(Clone, Debug, PartialEq)]
pub enum Morphology {
    Sphere {
        diameter: f64,
    },
    Coccus {
        radius: f64,
    },
    /// Rod: end-sphere radius and the two end offsets (parent first).
    Bacillus {
        radius: f64,
        ends: [V3; 2],
    },
    Chained {
        nodes: Vec<BodyNode>,
    },
    Branching {
        nodes: Vec<BodyNode>,
    },
}

impl Morphology {
    /// `BacillusMorphology(length, radius)` with its default blueprint:
    /// spheres at `-L/2` and `+L/2` along x.
    pub fn bacillus(length: f64, radius: f64) -> Self {
        Morphology::Bacillus {
            radius,
            ends: [[-length / 2.0, 0.0, 0.0], [length / 2.0, 0.0, 0.0]],
        }
    }

    pub fn node_diameter(&self) -> f64 {
        match self {
            Morphology::Sphere { diameter } => *diameter,
            Morphology::Coccus { radius } | Morphology::Bacillus { radius, .. } => 2.0 * radius,
            Morphology::Chained { nodes } | Morphology::Branching { nodes } => {
                nodes.iter().map(|n| n.diameter).fold(0.0, f64::max)
            }
        }
    }
    pub fn type_name(&self) -> &'static str {
        match self {
            Morphology::Sphere { .. } => "sphere",
            Morphology::Coccus { .. } => "coccus",
            Morphology::Bacillus { .. } => "bacillus",
            Morphology::Chained { .. } => "chained",
            Morphology::Branching { .. } => "branching",
        }
    }
    /// Bodies with more than one node (`body_type == "extended"`).
    pub fn is_extended(&self) -> bool {
        !matches!(self, Morphology::Sphere { .. } | Morphology::Coccus { .. })
    }
}

/// Rotate `v` by the rotation taking +x onto unit vector `o` (Rodrigues).
pub fn rotate_x_to(o: V3, v: V3) -> V3 {
    let x = [1.0, 0.0, 0.0];
    let c = vec3::dot(x, o);
    let axis = [0.0, -o[2], o[1]]; // x cross o
    let s = vec3::norm(axis);
    if s < 1e-12 {
        return if c > 0.0 { v } else { [-v[0], -v[1], v[2]] };
    }
    let k = vec3::scale(1.0 / s, axis);
    let kv = [
        k[1] * v[2] - k[2] * v[1],
        k[2] * v[0] - k[0] * v[2],
        k[0] * v[1] - k[1] * v[0],
    ];
    let kdv = vec3::dot(k, v);
    [
        v[0] * c + kv[0] * s + k[0] * kdv * (1.0 - c),
        v[1] * c + kv[1] * s + k[1] * kdv * (1.0 - c),
        v[2] * c + kv[2] * s + k[2] * kdv * (1.0 - c),
    ]
}

/// What `build_body` produced: nodes (parent first), internal bonds, and the
/// capsule state for rods.
pub struct BuiltBody {
    pub nodes: Vec<u32>,
    pub bonds: Vec<Bond>,
    pub rod: Option<Rod>,
}

fn internal_bond(kind: BondKind, a: u32, b: u32, k: f64, ext: f64, offset: f64, rest: f64) -> Bond {
    Bond {
        id: 0,
        kind,
        a,
        b: Some(b),
        anchor: ZERO,
        spring_constant: k,
        extension_percentage: ext,
        spring_offset: offset,
        resting_length: rest,
        unbreakable: false,
        interaction: String::new(),
        extension: 0.0,
        orientation: ZERO,
        alive: true,
    }
}

/// `INITIAL_VOLUME_VARIATION` draw: `d - v/2 + U*v`, `v = d * variation`.
fn varied(d: f64, w: &World, rng: &mut Rng) -> f64 {
    let v = d * w.constants.get("INITIAL_VOLUME_VARIATION");
    d - v / 2.0 + rng.next_f64() * v
}

/// `Morphology.install(cell, position)`: create the body's nodes and bonds.
pub fn build_body(
    w: &mut World,
    sp: &Species,
    agent: u32,
    position: V3,
    orientation: Option<V3>,
    prefactor: f64,
    rng: &mut Rng,
) -> BuiltBody {
    let place = |off: V3| -> V3 {
        let off = match orientation {
            Some(o) => rotate_x_to(o, off),
            None => off,
        };
        vec3::add(position, off)
    };
    match &sp.morphology {
        Morphology::Sphere { diameter } => {
            let mut b = Sphere::new(*diameter, prefactor);
            if sp.density != 1.0 {
                b.density = sp.density;
            }
            b.position = position;
            b.previous_position = position;
            BuiltBody {
                nodes: vec![w.new_node(agent, b)],
                bonds: vec![],
                rod: None,
            }
        }
        Morphology::Coccus { radius } => {
            let d = 2.0 * radius;
            let mut b = Sphere::new(d, prefactor);
            // CoccusMorphology.install: target diameter d*U[1-v/2, 1+v/2]
            let target = varied(d, w, rng);
            b.set_density_by_target_diameter(target);
            b.position = position;
            b.previous_position = position;
            BuiltBody {
                nodes: vec![w.new_node(agent, b)],
                bonds: vec![],
                rod: None,
            }
        }
        Morphology::Bacillus { radius, ends } => {
            let d = 2.0 * radius;
            let p0 = place(ends[0]);
            let p1 = place(ends[1]);
            let mut b0 = Sphere::new(d, prefactor);
            b0.position = p0;
            b0.previous_position = p0;
            let mut b1 = Sphere::new(d, prefactor);
            // Java varies only the child sphere's diameter (not its mass).
            b1.diameter = varied(d, w, rng);
            b1.position = p1;
            b1.previous_position = p1;
            if sp.density != 1.0 {
                b0.density = sp.density;
                b1.density = sp.density;
            }
            let length = vec3::norm(vec3::sub(p1, p0));
            let mut rod = Rod {
                length,
                birth_length: length,
                mass: 0.0,
                radius: *radius,
                density: b0.density,
                cap: prefactor,
            };
            let mass = rod.volume() * rod.density; // CapsularBody.calculateMass
            rod.set_mass(mass);
            b0.mass = mass / 2.0;
            b1.mass = mass / 2.0;
            let n0 = w.new_node(agent, b0);
            let n1 = w.new_node(agent, b1);
            let k = w.constants.get("INTERNAL_SPRING_CONSTANT");
            let spine = internal_bond(BondKind::Spine, n0, n1, k, 1.25, 0.0, rod.length);
            BuiltBody {
                nodes: vec![n0, n1],
                bonds: vec![spine],
                rod: Some(rod),
            }
        }
        Morphology::Chained { nodes } | Morphology::Branching { nodes } => {
            let branching = matches!(sp.morphology, Morphology::Branching { .. });
            let k = w.constants.get("INTERNAL_SPRING_CONSTANT");
            let mut ids: Vec<u32> = Vec::with_capacity(nodes.len());
            let mut pos: Vec<V3> = Vec::with_capacity(nodes.len());
            let mut bonds = Vec::new();
            for (i, bn) in nodes.iter().enumerate() {
                // Java BranchingBody puts the parent at the spawn point itself.
                let p = if branching && i == 0 {
                    position
                } else {
                    place(bn.offset)
                };
                let mut b = Sphere::new(bn.diameter, prefactor);
                // `setDiameter(varied, update_mass = true)`
                b.set_diameter(varied(bn.diameter, w, rng), true, prefactor);
                if sp.density != 1.0 {
                    b.density = sp.density;
                }
                b.position = p;
                b.previous_position = p;
                let id = w.new_node(agent, b.clone());
                if i > 0 {
                    let pi = if branching {
                        bn.parent.min(i - 1)
                    } else {
                        i - 1
                    };
                    let gap = vec3::norm(vec3::sub(pos[pi], p))
                        - w.nodes[ids[pi] as usize].body.radius()
                        - b.radius();
                    let kind = if branching {
                        BondKind::Branch
                    } else {
                        BondKind::Spine
                    };
                    bonds.push(internal_bond(kind, ids[pi], id, k, 99999.0, gap, 0.0));
                }
                ids.push(id);
                pos.push(p);
            }
            BuiltBody {
                nodes: ids,
                bonds,
                rod: None,
            }
        }
    }
}

/// `Mitosis.run` test (cocci vs capsules).
pub fn ready_to_divide(m: &Morphology, agent: &Agent, nodes: &[Node]) -> bool {
    if let Some(r) = &agent.rod {
        return r.length >= 2.0 * r.birth_length + 2.0 * r.radius;
    }
    match m {
        Morphology::Chained { .. } | Morphology::Branching { .. } => false,
        _ => {
            // `getVolumeOfActiveBiomass`: minus inert biomass (EPS)
            let b = &nodes[agent.parent()].body;
            b.volume() - agent.property("inert_volume").unwrap_or(0.0)
                >= volume_of_sphere(b.birth_diameter / 2.0) * 2.0
        }
    }
}

/// `Cell.getVolumeOfActiveBiomass()` / `iBody.getVolume()`.
pub fn volume(agent: &Agent, nodes: &[Node]) -> f64 {
    match &agent.rod {
        Some(r) => r.volume(),
        None => nodes[agent.parent()].body.volume(),
    }
}

/// `iBody.getSurfaceArea()`.
pub fn surface_area(agent: &Agent, nodes: &[Node]) -> f64 {
    match &agent.rod {
        Some(r) => r.surface_area(),
        None => nodes[agent.parent()].body.surface_area(),
    }
}

/// `iBody.getMass()`.
pub fn mass(agent: &Agent, nodes: &[Node]) -> f64 {
    match &agent.rod {
        Some(r) => r.mass,
        None => nodes[agent.parent()].body.mass,
    }
}

/// `iBody.changeMassByAmount`.
pub fn change_mass(w: &mut World, a: usize, dm: f64) {
    if let Some(mut r) = w.agents[a].rod {
        r.set_mass(r.mass + dm);
        let (n0, n1) = (w.agents[a].nodes[0] as usize, w.agents[a].nodes[1] as usize);
        w.nodes[n0].body.mass = r.mass / 2.0;
        w.nodes[n1].body.mass = r.mass / 2.0;
        w.agents[a].rod = Some(r);
        set_spine_rest(w, a, r.length);
        return;
    }
    let n = w.agents[a].parent();
    w.nodes[n].body.change_mass_by_amount(dm);
}

/// `spine_bond.forceRestingLength(length)` (`CapsularBody.apply`).
fn set_spine_rest(w: &mut World, a: usize, length: f64) {
    let (n0, n1) = (w.agents[a].nodes[0], w.agents[a].nodes[1]);
    // The per-node bond lists go stale whenever a bond is pushed, and a single
    // division in this step does that. Rebuilding them costs O(bonds) once;
    // without it every growing rod falls through to the scan below, which is
    // O(rods * bonds) a step and dominates a colony of any size.
    if w.bonds_dirty {
        w.rebuild_node_bonds();
    }
    if let Some(k) = w.spine_bond_index(n0, n1) {
        w.bonds[k].resting_length = length;
        return;
    }
    for b in w.bonds.iter_mut() {
        if b.kind == BondKind::Spine && b.a == n0 && b.b == Some(n1) {
            b.resting_length = length;
            return;
        }
    }
}

/// `iBody.divide(ratio)`: returns the daughter's nodes (owner index is set by
/// the caller) and its internal bonds, or None if the body cannot divide.
pub fn divide_body(
    w: &mut World,
    a: usize,
    m: &Morphology,
    ratio: f64,
    rng: &mut Rng,
    prefactor: f64,
) -> Option<(Vec<u32>, Vec<Bond>, Option<Rod>)> {
    if let Some(r) = w.agents[a].rod {
        return divide_rod(w, a, r, rng, prefactor);
    }
    match m {
        Morphology::Chained { .. } | Morphology::Branching { .. } => None,
        _ => {
            let n = w.agents[a].parent();
            let bounds = w.bounds.clone();
            let place = |p: V3| {
                let p = bounds.into_bounds(p);
                if bounds.contains(p) {
                    Some(p)
                } else {
                    None
                }
            };
            let daughter = w.nodes[n].body.divide(ratio, rng, place, prefactor)?;
            Some((vec![w.new_node(u32::MAX, daughter)], vec![], None))
        }
    }
}

/// `CapsularBody.divide`: two rods laid end to end along the current axis,
/// around the old centre, inner caps touching. The parent keeps the `+axis`
/// half (with a +-0.01 jitter on its far end), the daughter the `-axis` half.
///
/// Port fix (default): each daughter gets half the mother's mass, and its
/// length follows from that mass (`Rod::set_mass`), so division conserves
/// mass. Java (`PORT_ROD_DIVISION_JAVA = 1`) resets both to the birth length
/// and its mass, which discards `rho pi r^3` (+ any overshoot) per division.
/// The birth length itself, which sets the division threshold
/// `2 L_b + 2 r`, is the species' and does not change. Returns None (no
/// division) if half the mass is too small for a rod (length <= 0).
fn divide_rod(
    w: &mut World,
    a: usize,
    r: Rod,
    rng: &mut Rng,
    prefactor: f64,
) -> Option<(Vec<u32>, Vec<Bond>, Option<Rod>)> {
    let java = w.constants.try_get("PORT_ROD_DIVISION_JAVA").unwrap_or(0.0) != 0.0;
    let mut rod = Rod {
        length: r.birth_length,
        birth_length: r.birth_length,
        mass: 0.0,
        radius: r.radius,
        density: r.density,
        cap: r.cap,
    };
    if java {
        rod.mass = rod.volume() * rod.density;
        rod.set_mass(rod.mass);
    } else {
        rod.set_mass(r.mass / 2.0);
        if rod.length <= 0.0 {
            return None;
        }
    }
    let (n0, n1) = (w.agents[a].nodes[0] as usize, w.agents[a].nodes[1] as usize);
    let p0 = w.nodes[n0].body.position;
    let p1 = w.nodes[n1].body.position;
    let axis = vec3::normalize(w.bounds.shortest_vector(p1, p0));
    // CapsularBody.getMassLocation: second + (L/2) * unit(parent - second)
    let centre = vec3::add(p1, vec3::scale(r.length / 2.0, vec3::scale(-1.0, axis)));
    // daughter spine length: L_b (Java) or from half the mass (default)
    let (rad, lb) = (r.radius, if java { r.birth_length } else { rod.length });
    let dev = 0.01;
    let mut jitter = [0.0; 3];
    for j in jitter.iter_mut().rev() {
        *j = -dev + rng.next_f64() * 2.0 * dev;
    }
    let pa1 = w
        .bounds
        .into_bounds(vec3::add(centre, vec3::scale(rad, axis)));
    let pb1 = w.bounds.into_bounds(vec3::add(
        vec3::add(centre, vec3::scale(lb + rad, axis)),
        jitter,
    ));
    let pa2 = w
        .bounds
        .into_bounds(vec3::add(centre, vec3::scale(-rad, axis)));
    let pb2 = w
        .bounds
        .into_bounds(vec3::add(centre, vec3::scale(-lb - rad, axis)));
    for (n, p) in [(n0, pa1), (n1, pb1)] {
        let b = &mut w.nodes[n].body;
        b.position = p;
        b.previous_position = p;
        b.diameter = 2.0 * rad;
        b.mass = rod.mass / 2.0;
    }
    w.agents[a].rod = Some(rod);
    set_spine_rest(w, a, rod.length);
    let mut d0 = Sphere::new(2.0 * rad, prefactor);
    d0.density = r.density;
    d0.position = pa2;
    d0.previous_position = pa2;
    d0.mass = rod.mass / 2.0;
    let mut d1 = d0.clone();
    d1.position = pb2;
    d1.previous_position = pb2;
    let i0 = w.new_node(u32::MAX, d0);
    let i1 = w.new_node(u32::MAX, d1);
    let k = w.constants.get("INTERNAL_SPRING_CONSTANT");
    let spine = internal_bond(BondKind::Spine, i0, i1, k, 1.25, 0.0, lb);
    Some((vec![i0, i1], vec![spine], Some(rod)))
}

/// `PhysicalBondsRigid`: an angular stiffness term on every node that sits
/// between two internal (chain) bonds, plus the ordinary bond forces (added
/// by the `Interactions` part of the force pass). Java's alpha uses
/// `len_ik_sq + len_ik_sq` (sic) - reproduced. Serial; chains are few.
pub fn rigid_chain_forces(w: &World, forces: &mut [V3]) {
    let mut first: Vec<Option<u32>> = vec![None; w.nodes.len()];
    let mut second: Vec<Option<u32>> = vec![None; w.nodes.len()];
    for b in &w.bonds {
        if b.kind != BondKind::Spine {
            continue;
        }
        let Some(bb) = b.b else { continue };
        for (me, other) in [(b.a, bb), (bb, b.a)] {
            let m = me as usize;
            if first[m].is_none() {
                first[m] = Some(other);
            } else if second[m].is_none() {
                second[m] = Some(other);
            }
        }
    }
    for i in 0..w.nodes.len() {
        let (Some(j), Some(k)) = (first[i], second[i]) else {
            continue;
        };
        let (j, k) = (j as usize, k as usize);
        let ri = w.nodes[i].body.position;
        let rj = w.nodes[j].body.position;
        let rk = w.nodes[k].body.position;
        let rij = vec3::sub(rj, ri);
        let rik = vec3::sub(rk, ri);
        let angle = vec3::dot(rij, rik);
        let (lij, lik) = (vec3::norm(rij), vec3::norm(rik));
        if lij == 0.0 || lik == 0.0 {
            continue;
        }
        let (lij2, lik2) = (lij * lij, lik * lik);
        let (lij3, lik3) = (lij2 * lij, lik2 * lik);
        let alpha = ((2.0 * lij2) * lik2 - (angle * (lik2 + lik2))) / (lij3 * lik3);
        let beta = (angle - lij2) / (lij3 * lik);
        let gamma = (angle - lik2) / (lij * lik3);
        let kk = 0.1;
        let f = vec3::scale(
            -kk,
            vec3::add(
                vec3::scale(alpha, ri),
                vec3::add(vec3::scale(beta, rj), vec3::scale(gamma, rk)),
            ),
        );
        forces[i] = vec3::add(forces[i], f);
        forces[j] = vec3::add(forces[j], vec3::scale(-0.5, f));
        forces[k] = vec3::add(forces[k], vec3::scale(-0.5, f));
    }
}

/// `CollisionsCapsular.segmentCollision` seen from rod 1: the force on rod
/// 1's two end nodes (`a`, `b`) from rod 2, split by the lever position of
/// the closest point. Linear in the overlap (`E = 100`, Java's `1/2`, `3/2`
/// exponents are integer divisions). `None` if they do not overlap.
#[allow(clippy::too_many_arguments)]
/// Where two segments come closest: the vector from the point on `a` to the
/// point on `b`, how long it is, and how far along `a` that point lies (0 at
/// `p1a`, 1 at `p1b`).
///
/// No radius enters here. That is the whole point: a pair of rods wrapped in
/// a matrix meets TWO contact laws, the hard body at `r_a + r_b` and the soft
/// shell at `R_eff_a + R_eff_b`, and both read the same closest points. One
/// solve serves both, which is what `World::rod_contacts` relies on.
pub struct Closest {
    pub line: V3,
    pub distance: f64,
    pub along_a: f64,
}

pub fn segment_closest(p1a: V3, p1b: V3, p2a: V3, p2b: V3) -> Closest {
    let u = vec3::sub(p1b, p1a);
    let v = vec3::sub(p2b, p2a);
    let w = vec3::sub(p1a, p2a);
    let a = vec3::dot(u, u);
    let b = vec3::dot(u, v);
    let c = vec3::dot(v, v);
    let d = vec3::dot(u, w);
    let e = vec3::dot(v, w);
    let dd = a * c - b * b;
    let (mut s_n, mut t_n);
    let (mut s_d, mut t_d) = (dd, dd);
    let small = 0.000001;
    if dd < small {
        s_n = 0.0;
        s_d = 1.0;
        t_n = e;
        t_d = c;
    } else {
        s_n = b * e - c * d;
        t_n = a * e - b * d;
        if s_n < 0.0 {
            s_n = 0.0;
            t_n = e;
            t_d = c;
        } else if s_n > s_d {
            s_n = s_d;
            t_n = e + b;
            t_d = c;
        }
    }
    if t_n < 0.0 {
        t_n = 0.0;
        if -d < 0.0 {
            s_n = 0.0;
        } else if -d > a {
            s_n = s_d;
        } else {
            s_n = -d;
            s_d = a;
        }
    } else if t_n > t_d {
        t_n = t_d;
        if (-d + b) < 0.0 {
            s_n = 0.0;
        } else if (-d + b) > a {
            s_n = s_d;
        } else {
            s_n = -d + b;
            s_d = a;
        }
    }
    let sc = if s_n.abs() < small { 0.0 } else { s_n / s_d };
    let tc = if t_n.abs() < small { 0.0 } else { t_n / t_d };
    let c1 = vec3::add(w, vec3::scale(sc, u));
    let c2 = vec3::scale(tc, v);
    let line = vec3::sub(c2, c1);
    let distance = vec3::norm(line);
    Closest { line, distance, along_a: sc }
}

/// The soft repulsion of a contact that begins at `sum_r`, as forces on the
/// two nodes of segment `a`. Separated from the solve above so the same
/// `Closest` can be charged at more than one radius.
pub fn contact_force(c: &Closest, sum_r: f64, strength: f64) -> Option<(V3, V3)> {
    if c.distance >= sum_r || c.distance == 0.0 {
        return None;
    }
    let overlap = (c.distance - sum_r).abs();
    let n = vec3::normalize(c.line);
    let f = strength * overlap;
    let p = c.along_a; // |p1 - g1_a| / |u|
    Some((vec3::scale(-(1.0 - p) * f, n), vec3::scale(-p * f, n)))
}

#[allow(clippy::too_many_arguments)]
pub fn segment_collision(
    p1a: V3,
    p1b: V3,
    r1: f64,
    p2a: V3,
    p2b: V3,
    r2: f64,
    strength: f64,
) -> Option<(V3, V3)> {
    contact_force(&segment_closest(p1a, p1b, p2a, p2b), r1 + r2, strength)
}

/// `CollisionsCompleteFixed.collideSingularExtended`: a sphere (centre `p`,
/// radius `r1`) against a tube `l1 -> l2` of radius `r2`, force `k *
/// overlap`. Returns (force on the sphere, on `l1`, on `l2`).
/// Where a point comes closest to a segment: the vector from the point to
/// the segment, its length, and the fraction along the segment. No radius,
/// for the reason `Closest` gives.
pub struct PointClosest {
    pub line: V3,
    pub distance: f64,
    pub frac: f64,
}

pub fn point_segment_closest(p: V3, l1: V3, l2: V3) -> Option<PointClosest> {
    let tube = vec3::sub(l2, l1);
    let tl = vec3::norm(tube);
    if tl == 0.0 {
        return None;
    }
    let mut along = vec3::dot(vec3::sub(p, l1), tube) / tl;
    along = along.clamp(0.0, tl);
    let p2 = vec3::add(l1, vec3::scale(along, vec3::scale(1.0 / tl, tube)));
    let line = vec3::sub(p2, p);
    let distance = vec3::norm(line);
    Some(PointClosest { line, distance, frac: along / tl })
}

/// The repulsion of a point-segment contact beginning at `sum_r`, as forces
/// on (the point, the segment's first node, its second).
pub fn point_contact_force(c: &PointClosest, sum_r: f64, k: f64) -> Option<(V3, V3, V3)> {
    if c.distance >= sum_r || c.distance == 0.0 {
        return None;
    }
    let n = vec3::normalize(c.line);
    let f = k * (sum_r - c.distance);
    Some((
        vec3::scale(-f, n),
        vec3::scale((1.0 - c.frac) * f, n),
        vec3::scale(c.frac * f, n),
    ))
}

pub fn point_segment_collision(
    p: V3,
    r1: f64,
    l1: V3,
    l2: V3,
    r2: f64,
    k: f64,
) -> Option<(V3, V3, V3)> {
    point_contact_force(&point_segment_closest(p, l1, l2)?, r1 + r2, k)
}

/// `StandardPhysics2D`: confine every node to a plane (`PORT_2D_AXIS`,
/// `PORT_2D_PLANE`).
pub fn plane_constraint(c: &crate::constants::Constants) -> Option<(usize, f64)> {
    c.try_get("PORT_2D_AXIS")
        .map(|a| (a as usize, c.try_get("PORT_2D_PLANE").unwrap_or(0.0)))
}

/// Parse `{"type": "bacillus", "length": L, "radius": r}`, or explicit
/// bodies `{"type": "chained"|"branching", "nodes": [{"position": [..],
/// "diameter": d, "parent": i}, ...]}`, or a rod from two `ends`.
pub fn from_json(name: &str, j: &Json) -> Result<Morphology, String> {
    match name {
        "bacillus" | "rod" | "capsule" => {
            let radius = j.f("radius", 0.5);
            if let Some(Json::Arr(e)) = j.get("ends") {
                if e.len() != 2 {
                    return Err("bacillus 'ends' needs two positions".into());
                }
                let p = |x: &Json| -> V3 {
                    let v = x
                        .as_arr()
                        .map(|a| {
                            a.iter()
                                .map(|y| y.as_f64().unwrap_or(0.0))
                                .collect::<Vec<_>>()
                        })
                        .unwrap_or_default();
                    [
                        v.first().copied().unwrap_or(0.0),
                        v.get(1).copied().unwrap_or(0.0),
                        v.get(2).copied().unwrap_or(0.0),
                    ]
                };
                return Ok(Morphology::Bacillus {
                    radius,
                    ends: [p(&e[0]), p(&e[1])],
                });
            }
            Ok(Morphology::bacillus(j.f("length", 1.0), radius))
        }
        "chained" | "chain" | "branching" | "branched" => {
            let mut nodes = Vec::new();
            for (i, n) in j.arr("nodes").iter().enumerate() {
                nodes.push(BodyNode {
                    offset: n.v3("position", [0.0; 3]),
                    diameter: n.f("diameter", 2.0 * n.f("radius", 0.5)),
                    parent: n.f("parent", i.saturating_sub(1) as f64) as usize,
                });
            }
            if nodes.is_empty() {
                // `segments` spheres of diameter d in a line along x
                let segs = j.f("segments", 3.0) as usize;
                let d = 2.0 * j.f("radius", 0.5);
                for i in 0..segs {
                    nodes.push(BodyNode {
                        offset: [i as f64 * d, 0.0, 0.0],
                        diameter: d,
                        parent: i.saturating_sub(1),
                    });
                }
            }
            Ok(if name.starts_with("branch") {
                Morphology::Branching { nodes }
            } else {
                Morphology::Chained { nodes }
            })
        }
        other => Err(format!("unknown morphology '{other}'")),
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn rotation_maps_x_onto_target() {
        for o in [
            [0.0, 1.0, 0.0],
            [0.0, 0.0, -1.0],
            vec3::normalize([1.0, 2.0, 3.0]),
            [-1.0, 0.0, 0.0],
        ] {
            let r = rotate_x_to(o, [2.0, 0.0, 0.0]);
            for i in 0..3 {
                assert!((r[i] - 2.0 * o[i]).abs() < 1e-12, "{o:?} -> {r:?}");
            }
        }
    }

    #[test]
    fn segment_collision_parallel_rods() {
        // two parallel rods 0.8 apart, radius 0.5 -> overlap 0.2, force 20
        let (fa, fb) = segment_collision(
            [0.0; 3],
            [2.0, 0.0, 0.0],
            0.5,
            [0.0, 0.8, 0.0],
            [2.0, 0.8, 0.0],
            0.5,
            100.0,
        )
        .unwrap();
        let total = vec3::add(fa, fb);
        assert!((total[1] + 20.0).abs() < 1e-9, "{total:?}");
        assert!(segment_collision(
            [0.0; 3],
            [2.0, 0.0, 0.0],
            0.5,
            [0.0, 1.2, 0.0],
            [2.0, 1.2, 0.0],
            0.5,
            100.0
        )
        .is_none());
    }

    #[test]
    fn crossing_rods_push_at_the_crossing_point() {
        // rod 2 crosses rod 1 at 3/4 of its length
        let (fa, fb) = segment_collision(
            [0.0; 3],
            [4.0, 0.0, 0.0],
            0.5,
            [3.0, 0.5, -2.0],
            [3.0, 0.5, 2.0],
            0.5,
            100.0,
        )
        .unwrap();
        assert!((fb[1] / fa[1] - 3.0).abs() < 1e-9);
        assert!(fa[1] < 0.0);
    }
}
