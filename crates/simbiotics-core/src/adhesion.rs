//! Aggregation behaviours (`library.behaviour.aggregation.*`).
//!
//! * [`Adhesion`] - `CellAdhesion`: specific, site-to-site spring bonds
//!   between cells (via a `SpecificInteraction` and its `SpringMechanism`),
//!   to surfaces whose property lists matching structures, and to EPS.
//! * [`NonSpecific`] - `NonSpecific`: long-range `k/d^2 - k/range^2`
//!   attraction between nearby cells, no bond.
//! * [`Hertzian`] - `HertzianTheory`: an extra contact repulsion.
//!
//! Java adds new bonds during `run()` (immediately visible to the next
//! cell); here they are pushed as `Effect::AddBond` and committed after all
//! cells ran. Because only the lower-id node of a pair proposes a bond, and
//! `World::add_bond` drops duplicates, the result is the same bond set.
//! The per-cell bond counters (`surface_bonds`, `cell_bonds`) are recomputed
//! from the bond table after every commit (`interactions::recount_adhesion`).

use crate::agent::{AgentKind, Bond, BondKind};
use crate::behaviour::Kind;
use crate::interactions::SpringMechanism;
use crate::json::Json;
use crate::rng::Rng;
use crate::vec3::{self, ZERO};
use crate::world::{Ctx, Effect, Scratch, World};

#[derive(Clone, Debug, PartialEq)]
pub struct Adhesion {
    pub sites: Vec<String>,
    pub max_surface_bonds: i64,
    pub max_cell_bonds: i64,
    /// Port extension: when > 0, substrate bonds are limited PER NODE (per
    /// end cap of a rod) to this many, instead of per cell by
    /// `max_surface_bonds`, and they no longer use up cell-bond slots.
    /// 0 keeps the Java behaviour.
    pub max_surface_bonds_per_node: i64,
    /// Port extension, used with `max_surface_bonds_per_node` > 0: a node
    /// may bond to a surface while its CENTRE is within this distance (um)
    /// of the face; `None` = the node's own radius (the node touching the
    /// face). The bond is anchored on the face, below the node's centre.
    /// Java's rule - bond only on a step in which the node was pushed into
    /// the face, anchored 0.01 um inside the box - is kept for the per-cell
    /// mode.
    pub surface_range: Option<f64>,
    pub local_factor: f64,
    pub can_bond_to_self: bool,
    pub surface_bonds: i64,
    pub cell_bonds: i64,
}

impl Adhesion {
    pub fn new(sites: &[&str]) -> Self {
        Adhesion {
            sites: sites.iter().map(|s| s.to_string()).collect(),
            max_surface_bonds: 3,
            max_cell_bonds: 10,
            max_surface_bonds_per_node: 0,
            surface_range: None,
            local_factor: 1.0,
            can_bond_to_self: false,
            surface_bonds: 0,
            cell_bonds: 0,
        }
    }
    /// `hasMaxCellBonds()`: surface bonds use up cell-bond slots too.
    /// With `max_surface_bonds_per_node` set, the two kinds are separate.
    pub fn has_max_cell_bonds(&self) -> bool {
        self.at_cap(0)
    }
    /// `hasMaxCellBonds()` counting `extra` bonds formed towards this cell
    /// earlier in the current step (`Scratch::cell_bonds_to`).
    pub fn at_cap(&self, extra: i64) -> bool {
        let cell = self.cell_bonds + extra;
        if self.max_surface_bonds_per_node > 0 {
            return cell >= self.max_cell_bonds;
        }
        cell >= self.max_cell_bonds - self.surface_bonds
    }
}

/// Bonds formed towards agent `a` earlier this step (0 outside biology).
fn bonds_to(s: &Scratch, a: usize) -> i64 {
    s.cell_bonds_to.get(a).copied().unwrap_or(0)
}

/// Record a new cell-cell bond from agent `me` to agent `other`: Java's
/// `cellBondFormed()` on both (twice on one cell for a self-bond).
fn note_cell_bond(ad: &mut Adhesion, s: &mut Scratch, other: usize) {
    ad.cell_bonds += 1;
    if let Some(c) = s.cell_bonds_to.get_mut(other) {
        *c += 1;
    }
}

/// Make a spring bond from a mechanism (`new PhysicalBond(a, b, mechanism)`).
pub fn spring_bond(
    kind: BondKind,
    a: usize,
    b: Option<usize>,
    anchor: vec3::V3,
    m: &SpringMechanism,
    interaction: &str,
) -> Bond {
    Bond {
        id: 0,
        kind,
        a: a as u32,
        b: b.map(|x| x as u32),
        anchor,
        spring_constant: m.spring_constant,
        extension_percentage: m.extension_percentage,
        spring_offset: m.spring_offset,
        resting_length: 0.0,
        unbreakable: false,
        interaction: interaction.to_string(),
        extension: 0.0,
        orientation: ZERO,
        alive: true,
    }
}

/// The first `SpecificInteraction` between any of `mine` and `theirs`.
/// (Java's nested loop `break`s only the inner loop, so it actually keeps
/// the match for the *last* of its own sites; with one site per cell - every
/// shipped model - both agree.)
fn find_interaction<'a>(
    ctx: &'a Ctx,
    mine: &[String],
    theirs: &[String],
) -> Option<&'a crate::interactions::SpecificInteraction> {
    for a in mine {
        for b in theirs {
            if let Some(i) = ctx.interactions.find(a, b) {
                return Some(i);
            }
        }
    }
    None
}

/// `CellAdhesion.run()`: `surfaceAdhesion` then `cellAdhesion` per node.
pub fn run_adhesion(ad: &mut Adhesion, me: usize, ctx: &Ctx, s: &mut Scratch, rng: &mut Rng) {
    if ad.max_surface_bonds_per_node > 0 {
        return run_adhesion_per_node(ad, me, ctx, s, rng);
    }
    let dt = ctx.dt;
    let agent = &ctx.agents[me];
    for &n in &agent.nodes {
        let n = n as usize;
        let node = &ctx.nodes[n];
        // ---- surface adhesion
        if ad.surface_bonds < ad.max_surface_bonds {
            if let Some(contact) = &node.boundary {
                if let Some(structures) =
                    &ctx.surfaces[contact.axis as usize][contact.face as usize]
                {
                    let mut others: Vec<&str> = structures
                        .split(" AND ")
                        .filter(|x| !x.is_empty())
                        .collect();
                    // Fisher-Yates, as `CellAdhesion.shuffle`
                    for i in (1..others.len()).rev() {
                        let k = (rng.next_f64() * (i + 1) as f64) as usize;
                        others.swap(i, k.min(i));
                    }
                    for other in others {
                        let Some(inter) = ad
                            .sites
                            .iter()
                            .find_map(|site| ctx.interactions.find(site, other))
                        else {
                            break;
                        };
                        let m = ctx.interactions.mechanism(inter);
                        if rng.next_f64() > m.rate * dt {
                            break;
                        }
                        s.fx.push(Effect::AddBond(spring_bond(
                            BondKind::CellSurface,
                            n,
                            None,
                            contact.point,
                            m,
                            &inter.id,
                        )));
                        ad.surface_bonds += 1;
                    }
                }
            }
        }
        // ---- cell adhesion
        if ad.at_cap(bonds_to(s, me)) {
            continue;
        }
        for o in ctx.contacts(n) {
            let other = &ctx.nodes[o];
            if node.id > other.id {
                continue;
            }
            let oa = other.agent as usize;
            if oa == me && !ad.can_bond_to_self {
                continue;
            }
            if ctx.have_bonded(n, o) {
                continue;
            }
            let other_agent = &ctx.agents[oa];
            if other_agent.kind == AgentKind::Eps {
                let m = SpringMechanism {
                    id: String::new(),
                    spring_constant: ctx.constants.get("EPS_TO_CELL_SPRING_CONSTANT"),
                    extension_percentage: ctx.constants.get("SPRING_EXTENSION"),
                    spring_offset: ctx.constants.get("SPRING_OFFSET"),
                    rate: 0.0,
                };
                s.fx.push(Effect::AddBond(spring_bond(
                    BondKind::CellEps,
                    n,
                    Some(o),
                    ZERO,
                    &m,
                    "",
                )));
                continue;
            }
            if other_agent.kind != AgentKind::Cell {
                continue;
            }
            let other_ad = other_agent.behaviours.iter().find_map(|b| match &b.kind {
                Kind::CellAdhesion(x) if b.active => Some(x),
                _ => None,
            });
            let Some(other_ad) = other_ad else { continue };
            if other_ad.at_cap(bonds_to(s, oa)) {
                continue;
            }
            let Some(inter) = find_interaction(ctx, &ad.sites, &other_ad.sites) else {
                return; // Java: `if(interaction == null) return;`
            };
            let m = ctx.interactions.mechanism(inter);
            if rng.next_f64() > ad.local_factor * m.rate * dt {
                continue;
            }
            s.fx.push(Effect::AddBond(spring_bond(
                BondKind::CellCell,
                n,
                Some(o),
                ZERO,
                m,
                &inter.id,
            )));
            note_cell_bond(ad, s, oa);
        }
    }
}

/// Port extension of `run_adhesion` (`max_surface_bonds_per_node` > 0):
///
/// * substrate bonds are counted per node (per rod end cap) against
///   `max_surface_bonds_per_node`, not per cell;
/// * they do not use up cell-bond slots;
/// * a node may bond to a surface while its centre is within
///   `surface_range` of the face (default: its radius), not only on steps
///   in which it was pushed into the face (Java's contact rule);
/// * every node gets its substrate step first, so a cap touching another
///   cell no longer makes the other cap skip substrate binding (the Java
///   `return` on a missing cell-cell interaction ended the whole cell's
///   turn), and a missing interaction just skips that contact.
fn run_adhesion_per_node(ad: &mut Adhesion, me: usize, ctx: &Ctx, s: &mut Scratch, rng: &mut Rng) {
    let dt = ctx.dt;
    let agent = &ctx.agents[me];
    // ---- surface adhesion, every node: every face that carries surface
    // structures and whose distance from the node's CENTRE is within
    // `surface_range` (default: the node's radius, i.e. touching). Unlike
    // Java, the node need not have been pushed into the face this step.
    for &n in &agent.nodes {
        let n = n as usize;
        let node = &ctx.nodes[n];
        let p = node.body.position;
        let reach = ad.surface_range.unwrap_or_else(|| node.body.radius());
        let mut have = ctx
            .bonds_of(n)
            .filter(|b| b.kind == BondKind::CellSurface && b.a as usize == n)
            .count() as i64;
        for axis in 0..3 {
            for face in 0..2 {
                if have >= ad.max_surface_bonds_per_node {
                    break;
                }
                let Some(structures) = &ctx.surfaces[axis][face] else {
                    continue;
                };
                let (plane, inward) = if face == 0 {
                    (ctx.bounds.min[axis], 1.0)
                } else {
                    (ctx.bounds.max[axis], -1.0)
                };
                // centre-to-face distance; 1e-9 um absorbs the rounding of a
                // node clamped exactly onto the face (at plane +- radius)
                let dist = inward * (p[axis] - plane);
                if dist > reach + 1e-9 {
                    continue;
                }
                // anchor: the node's foot ON the face. (Java anchors 0.01 um
                // inside the box; with rest length = radius that compresses
                // the bond of a node resting on the face and pushes it out
                // of range. On the face, a resting node feels no force.)
                let mut anchor = p;
                anchor[axis] = plane;
                let mut others: Vec<&str> = structures
                    .split(" AND ")
                    .filter(|x| !x.is_empty())
                    .collect();
                for i in (1..others.len()).rev() {
                    let k = (rng.next_f64() * (i + 1) as f64) as usize;
                    others.swap(i, k.min(i));
                }
                for other in others {
                    if have >= ad.max_surface_bonds_per_node {
                        break;
                    }
                    let Some(inter) = ad
                        .sites
                        .iter()
                        .find_map(|site| ctx.interactions.find(site, other))
                    else {
                        continue;
                    };
                    let m = ctx.interactions.mechanism(inter);
                    if rng.next_f64() > m.rate * dt {
                        continue;
                    }
                    s.fx.push(Effect::AddBond(spring_bond(
                        BondKind::CellSurface,
                        n,
                        None,
                        anchor,
                        m,
                        &inter.id,
                    )));
                    ad.surface_bonds += 1;
                    have += 1;
                }
            }
        }
    }
    // ---- cell adhesion, every node
    for &n in &agent.nodes {
        let n = n as usize;
        if ad.at_cap(bonds_to(s, me)) {
            return;
        }
        let node = &ctx.nodes[n];
        for o in ctx.contacts(n) {
            let other = &ctx.nodes[o];
            if node.id > other.id {
                continue;
            }
            let oa = other.agent as usize;
            if (oa == me && !ad.can_bond_to_self) || ctx.have_bonded(n, o) {
                continue;
            }
            let other_agent = &ctx.agents[oa];
            if other_agent.kind != AgentKind::Cell {
                continue;
            }
            let other_ad = other_agent.behaviours.iter().find_map(|b| match &b.kind {
                Kind::CellAdhesion(x) if b.active => Some(x),
                _ => None,
            });
            let Some(other_ad) = other_ad else { continue };
            if other_ad.at_cap(bonds_to(s, oa)) {
                continue;
            }
            let Some(inter) = find_interaction(ctx, &ad.sites, &other_ad.sites) else {
                continue;
            };
            let m = ctx.interactions.mechanism(inter);
            if rng.next_f64() > ad.local_factor * m.rate * dt {
                continue;
            }
            s.fx.push(Effect::AddBond(spring_bond(
                BondKind::CellCell,
                n,
                Some(o),
                ZERO,
                m,
                &inter.id,
            )));
            note_cell_bond(ad, s, oa);
            if ad.at_cap(bonds_to(s, me)) {
                return;
            }
        }
    }
}

/// `NonSpecific`: per-species-pair spring constants by agent type name
/// ("actino"/"strep" in the Java model), else `spring_constant`.
#[derive(Clone, Debug, PartialEq)]
pub struct NonSpecific {
    pub spring_constant: f64,
    pub p_adhesion: f64,
    pub range_factor: f64,
    pub actino_actino_k: f64,
    pub actino_strep_k: f64,
    pub strep_strep_k: f64,
}

pub fn run_non_specific(
    ns: &mut NonSpecific,
    me: usize,
    ctx: &Ctx,
    s: &mut Scratch,
    rng: &mut Rng,
) {
    let dt = ctx.dt;
    let pi = ctx.agents[me].parent();
    let g = &ctx.nodes[pi];
    let range = ns.range_factor * g.body.radius();
    let my_type = ctx.species[ctx.agents[me].species as usize].name.as_str();
    for o in ctx.neighbours(pi) {
        let other = &ctx.nodes[o];
        if !other.geometric || g.id > other.id || other.agent as usize == me {
            continue;
        }
        let line = ctx
            .bounds
            .shortest_vector(g.body.position, other.body.position);
        let distance = vec3::norm(line);
        if distance > range {
            continue;
        }
        if rng.next_f64() > ns.p_adhesion * dt {
            continue;
        }
        let (r1, r2) = (g.body.radius(), other.body.radius());
        if distance <= (r1 + r2) * 1.01 {
            continue;
        }
        let dir = vec3::normalize(line);
        let their_type = ctx.species[ctx.agents[other.agent as usize].species as usize]
            .name
            .as_str();
        match (my_type, their_type) {
            ("actino", "actino") => ns.spring_constant = ns.actino_actino_k,
            ("actino", "strep") | ("strep", "actino") => ns.spring_constant = ns.actino_strep_k,
            ("strep", "strep") => ns.spring_constant = ns.strep_strep_k,
            _ => {}
        }
        let force =
            ns.spring_constant / (distance * distance) - ns.spring_constant / (range * range);
        let mut total = vec3::scale(force, dir);
        let floor = r1.min(r2) * dt;
        if vec3::norm(total) < floor {
            total = vec3::scale(floor, vec3::normalize(total));
        }
        s.fx.push(Effect::Push {
            node: pi,
            force: vec3::scale(-1.0, total),
            pressure: false,
        });
        s.fx.push(Effect::Push {
            node: o,
            force: total,
            pressure: false,
        });
        s.fx.push(Effect::AddProperty {
            agent: me,
            name: "non_specific_interactions".into(),
            delta: 1.0,
        });
        s.fx.push(Effect::AddProperty {
            agent: other.agent as usize,
            name: "non_specific_interactions".into(),
            delta: 1.0,
        });
    }
}

/// `HertzianTheory`. The Java exponents `1/2` and `3/2` are integer
/// divisions (0 and 1) and `E = -50` is hard-coded, so the force is
/// `50 * overlap`, applied with pressure - reproduced.
#[derive(Clone, Debug, PartialEq)]
pub struct Hertzian {
    pub spring_constant: f64,
    pub p_adhesion: f64,
    pub range_factor: f64,
}

pub fn run_hertzian(h: &mut Hertzian, me: usize, ctx: &Ctx, s: &mut Scratch, rng: &mut Rng) {
    let dt = ctx.dt;
    let pi = ctx.agents[me].parent();
    let g = &ctx.nodes[pi];
    for o in ctx.neighbours(pi) {
        let other = &ctx.nodes[o];
        if !other.geometric || g.id > other.id {
            continue;
        }
        let line = ctx
            .bounds
            .shortest_vector(g.body.position, other.body.position);
        let distance = vec3::norm(line);
        if distance > h.range_factor {
            continue;
        }
        if rng.next_f64() > h.p_adhesion * dt {
            continue;
        }
        let (r1, r2) = (g.body.radius(), other.body.radius());
        let overlap = (r1 + r2) - distance;
        if overlap <= 0.0 {
            continue;
        }
        let dir = vec3::normalize(line);
        let e = -50.0;
        let force = e * overlap;
        let mut total = vec3::scale(force, dir);
        let floor = r1.min(r2) * dt;
        if vec3::norm(total) < floor {
            total = vec3::scale(floor, vec3::normalize(total));
        }
        s.fx.push(Effect::Push {
            node: pi,
            force: vec3::scale(-1.0, total),
            pressure: true,
        });
        s.fx.push(Effect::Push {
            node: o,
            force: total,
            pressure: true,
        });
    }
}

pub fn from_json(t: &str, j: &Json, w: &World) -> Result<Kind, String> {
    Ok(match t {
        "cell_adhesion" => {
            let mut sites = Vec::new();
            for s in j.arr("sites") {
                match s {
                    Json::Str(x) => sites.push(x.clone()),
                    other => sites.push(other.s("site_id", other.s("id", "")).to_string()),
                }
            }
            if let Some(x) = j.get("site").and_then(Json::as_str) {
                sites.push(x.to_string());
            }
            Kind::CellAdhesion(Box::new(Adhesion {
                sites,
                max_surface_bonds: j.f("max_surface_bonds", 3.0) as i64,
                max_cell_bonds: j.f("max_cell_bonds", 10.0) as i64,
                max_surface_bonds_per_node: j.f(
                    "max_surface_bonds_per_cap",
                    j.f("max_surface_bonds_per_node", 0.0),
                ) as i64,
                surface_range: j.get("surface_range").and_then(Json::as_f64),
                local_factor: j.f("local_factor", 1.0),
                can_bond_to_self: j.b("can_bond_to_self", false),
                surface_bonds: 0,
                cell_bonds: 0,
            }))
        }
        "non_specific" => {
            let k = j.f(
                "spring_constant",
                w.constants
                    .try_get("NON_SPECIFIC_SPRING_CONSTANT")
                    .unwrap_or(1.0),
            );
            Kind::NonSpecific(Box::new(NonSpecific {
                spring_constant: k,
                p_adhesion: j.f("p_adhesion", 1.0),
                range_factor: j.f(
                    "range_factor",
                    w.constants.try_get("DEFAULT_RANGE_FACTOR").unwrap_or(2.0),
                ),
                actino_actino_k: j.f("actino_actino_k", k),
                actino_strep_k: j.f("actino_strep_k", k),
                strep_strep_k: j.f("strep_strep_k", k),
            }))
        }
        _ => Kind::Hertzian(Box::new(Hertzian {
            spring_constant: j.f("spring_constant", 40.0),
            p_adhesion: j.f("p_adhesion", j.f("p_interaction", 1.0)),
            range_factor: j.f("range_factor", 4.0),
        })),
    })
}
