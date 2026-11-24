//! Bonds and specific interactions (`core.objects.PhysicalBond`,
//! `plugs.base.SpringMechanism`, `library.interactions.SpecificInteraction`).
//! Milestone 3 adds adhesion; this file holds the bond mechanics.

use crate::agent::{Bond, BondKind};
use crate::vec3::{self, V3, ZERO};
use crate::world::World;

/// `SpringMechanism`.
#[derive(Clone, Debug, PartialEq)]
pub struct SpringMechanism {
    pub id: String,
    pub spring_constant: f64,
    pub extension_percentage: f64,
    pub spring_offset: f64,
    /// Bond formation rate (1/s); a contact bonds with probability rate*dt.
    pub rate: f64,
}

/// `SpecificInteraction(partner_a, partner_b, mechanism)`.
#[derive(Clone, Debug, PartialEq)]
pub struct SpecificInteraction {
    pub id: String,
    pub partner_a: String,
    pub partner_b: String,
    pub mechanism: usize,
}

#[derive(Clone, Debug, Default)]
pub struct Interactions {
    pub mechanisms: Vec<SpringMechanism>,
    pub interactions: Vec<SpecificInteraction>,
}

impl Interactions {
    /// `World.getInteraction(site_a, site_b)`.
    pub fn find(&self, a: &str, b: &str) -> Option<&SpecificInteraction> {
        self.interactions.iter().find(|i| {
            (i.partner_a == a && i.partner_b == b) || (i.partner_a == b && i.partner_b == a)
        })
    }
    pub fn mechanism(&self, i: &SpecificInteraction) -> &SpringMechanism {
        &self.mechanisms[i.mechanism]
    }
}

/// `PhysicalBond.run()` for every bond: update extension and orientation,
/// destroy over-stretched breakable bonds. A broken rod spine kills its
/// cell (`CapsularBody.apply`: `if(!spine_bond.isAlive()) agent.kill()`);
/// the agents to kill are returned.
pub fn update_bonds(w: &mut World) -> Vec<usize> {
    let mut dead = Vec::new();
    if w.bonds.is_empty() {
        return dead;
    }
    // compute extension/orientation in parallel; flag over-stretched bonds
    let threads = if w.bonds.len() < 50_000 {
        1
    } else {
        w.threads.max(1).min(w.bonds.len())
    };
    let chunk = w.bonds.len().div_ceil(threads).max(1);
    let nodes = &w.nodes;
    let bounds = &w.bounds;
    let work = move |bs: &mut [Bond]| -> bool {
        let mut any = false;
        for b in bs.iter_mut() {
            let pa = nodes[b.a as usize].body.position;
            let (pb, rb) = match b.b {
                Some(x) => (
                    nodes[x as usize].body.position,
                    nodes[x as usize].body.radius(),
                ),
                None => (b.anchor, 0.0),
            };
            let line = bounds.shortest_vector(pa, pb);
            let actual = vec3::norm(line);
            b.orientation = vec3::normalize(line);
            let mut rest = if b.resting_length == 0.0 {
                nodes[b.a as usize].body.radius() + rb
            } else {
                b.resting_length
            };
            rest += rest * b.spring_offset;
            b.extension = actual - rest;
            if b.extension >= 0.0 && !b.unbreakable && b.extension > rest * b.extension_percentage {
                b.alive = false;
                any = true;
            }
        }
        any
    };
    let any_broken = if threads == 1 {
        work(&mut w.bonds)
    } else {
        std::thread::scope(|scope| {
            let hs: Vec<_> = w
                .bonds
                .chunks_mut(chunk)
                .map(|bs| scope.spawn(move || work(bs)))
                .collect();
            hs.into_iter()
                .map(|h| h.join().unwrap())
                .fold(false, |a, b| a | b)
        })
    };
    if !any_broken {
        return dead;
    }
    let before = w.bonds.len();
    for b in w.bonds.iter().filter(|b| !b.alive) {
        if b.kind == BondKind::Spine {
            dead.push(w.nodes[b.a as usize].agent as usize);
        }
    }
    w.bonds.retain(|b| b.alive);
    w.bonds_broken += (before - w.bonds.len()) as u64;
    w.bonds_dirty = true;
    w.rebuild_node_bonds();
    recount_adhesion(w);
    dead
}

/// `PhysicalBond.getForceOn(geometry)`.
#[inline]
pub fn bond_force(b: &Bond, node: u32) -> V3 {
    if !b.alive {
        return ZERO;
    }
    let sign = if node == b.a { -1.0 } else { 1.0 };
    vec3::scale(sign * b.spring_constant * b.extension, b.orientation)
}

/// Recompute the per-cell `CellAdhesion` bond counters from the bond table
/// (Java increments/decrements them as bonds form and break).
pub fn recount_adhesion(w: &mut World) {
    let has_adhesion = w.agents.iter().any(|a| {
        a.behaviours
            .iter()
            .any(|b| matches!(b.kind, crate::behaviour::Kind::CellAdhesion(_)))
    });
    if !has_adhesion {
        return;
    }
    let n = w.agents.len();
    let mut surface = vec![0i64; n];
    let mut cell = vec![0i64; n];
    for b in &w.bonds {
        let aa = w.nodes[b.a as usize].agent as usize;
        match b.kind {
            BondKind::CellSurface => surface[aa] += 1,
            BondKind::CellCell => {
                cell[aa] += 1;
                if let Some(x) = b.b {
                    let ab = w.nodes[x as usize].agent as usize;
                    if ab != aa {
                        cell[ab] += 1;
                    }
                }
            }
            _ => {}
        }
    }
    for (i, a) in w.agents.iter_mut().enumerate() {
        for b in a.behaviours.iter_mut() {
            if let crate::behaviour::Kind::CellAdhesion(ad) = &mut b.kind {
                ad.surface_bonds = surface[i];
                ad.cell_bonds = cell[i];
            }
        }
    }
}

/// `interaction_mechanisms` + `interactions` spec sections.
///
/// ```json
/// "interaction_mechanisms": [{"id": "m1", "spring_constant": 40, "extension_percentage": 0.5,
///                             "spring_offset": 0.1, "rate": 30}],
/// "interactions": [{"id": "i1", "partner_a": "adhesin_a", "partner_b": "adhesin_b", "mechanism": "m1"}]
/// ```
pub fn from_json(w: &mut World, j: &crate::json::Json) -> Result<(), String> {
    for m in j.arr("interaction_mechanisms") {
        let id = m.s("id", m.s("mechanism_id", "")).to_string();
        w.interactions.mechanisms.push(SpringMechanism {
            spring_constant: m.f(
                "spring_constant",
                w.constants
                    .try_get("BOND_CELL_SPRING_CONSTANT")
                    .unwrap_or(30.0),
            ),
            extension_percentage: m.f("extension_percentage", w.constants.get("SPRING_EXTENSION")),
            spring_offset: m.f("spring_offset", w.constants.get("SPRING_OFFSET")),
            rate: m.f(
                "rate",
                w.constants
                    .try_get("DEFAULT_INTERACTION_RATE")
                    .unwrap_or(50.0),
            ),
            id,
        });
    }
    for i in j.arr("interactions") {
        let mech = i.s("mechanism", i.s("mechanism_id", ""));
        let mi = w
            .interactions
            .mechanisms
            .iter()
            .position(|m| m.id == mech)
            .ok_or_else(|| format!("interaction: unknown mechanism '{mech}'"))?;
        w.interactions.interactions.push(SpecificInteraction {
            id: i.s("id", i.s("interaction_id", "")).to_string(),
            partner_a: i.s("partner_a", "").to_string(),
            partner_b: i.s("partner_b", "").to_string(),
            mechanism: mi,
        });
    }
    Ok(())
}
