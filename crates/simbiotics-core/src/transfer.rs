//! Gene transfer, EPS and cell properties:
//!
//! * [`Conjugation`] - `gene_transfer.Conjugation`: on every contact, with
//!   probability `rate * dt`, a plasmid state (`gene_id`) is shared: a donor
//!   switches the recipient's state on, a non-carrier touching a carrier
//!   switches its own on.
//! * [`EpsSecretion`] - `eps.EPSProduction`: inert biomass accumulates at
//!   `U[rate - dev, rate + dev] * dt`; once over `volume_threshold` an EPS
//!   particle (`EPSParticle`, diameter `EPS_DEFAULT_DIAMETER`) is placed next
//!   to the cell, up to `max_secretions`. The inert volume does not count
//!   towards division (`Cell.getVolumeOfActiveBiomass`).
//! * EPS particles that `forms_bonds` (`EpsAdhere`) bond to touching EPS
//!   with `EPS_TO_EPS_SPRING_CONSTANT`.
//! * `property_holder` (`CellularProperties`): named numbers copied onto the
//!   cell's `properties` at birth.

use crate::agent::{AgentKind, BondKind};
use crate::behaviour::Kind;
use crate::interactions::SpringMechanism;
use crate::json::Json;
use crate::rng::Rng;
use crate::vec3::{self, ZERO};
use crate::world::{Ctx, Effect, Scratch, World};

#[derive(Clone, Debug, PartialEq)]
pub struct Conjugation {
    pub gene: String,
    pub rate: f64,
}

pub fn run_conjugation(c: &mut Conjugation, me: usize, ctx: &Ctx, s: &mut Scratch, rng: &mut Rng) {
    let p = ctx.agents[me].parent();
    for o in ctx.contacts(p) {
        let oa = ctx.nodes[o].agent as usize;
        if oa == me || ctx.agents[oa].kind != AgentKind::Cell {
            continue;
        }
        if rng.next_f64() >= c.rate * ctx.dt {
            continue;
        }
        let Some(mine) = s.states.iter().find(|x| x.name == c.gene).map(|x| x.active) else {
            return;
        };
        let Some(theirs) = ctx.agents[oa].state(&c.gene).map(|x| x.active) else {
            continue;
        };
        if !mine {
            if theirs {
                if let Some(st) = s.states.iter_mut().find(|x| x.name == c.gene) {
                    st.set_active(true);
                }
            }
            continue;
        }
        s.fx.push(Effect::SetState {
            agent: oa,
            name: c.gene.clone(),
            value: None,
            active: Some(true),
        });
    }
}

#[derive(Clone, Debug, PartialEq)]
pub struct EpsSecretion {
    pub growth_rate: f64,
    pub deviation: f64,
    pub volume_threshold: f64,
    pub max_secretions: i64,
    pub secretions: i64,
    pub volume: f64,
    /// Port extension (not in Java): spawn EPS of the `eps_bonding` species,
    /// which bonds to touching EPS, so the matrix holds the colony together.
    pub forms_bonds: bool,
}

pub fn run_eps(e: &mut EpsSecretion, me: usize, ctx: &Ctx, s: &mut Scratch, rng: &mut Rng) {
    let p = ctx.agents[me].parent();
    let g = &ctx.nodes[p];
    if e.volume > e.volume_threshold {
        let eps_d = ctx.constants.get("EPS_DEFAULT_DIAMETER");
        let distance = g.body.radius() + eps_d / 2.0;
        let pos = ctx.bounds.into_bounds(vec3::add(
            g.body.position,
            vec3::scale(distance, rng.random_unit_vector()),
        ));
        // `positionIsAvailable`: no node may contain the point
        let blocked = ctx
            .neighbours(p)
            .chain(std::iter::once(p))
            .any(|o| ctx.nodes[o].body.contains_point(pos));
        if blocked {
            return;
        }
        if e.secretions > e.max_secretions {
            return;
        }
        e.secretions += 1;
        s.fx.push(Effect::SpawnEps {
            position: pos,
            forms_bonds: e.forms_bonds,
        });
        e.volume = 0.0;
    } else {
        let dv = (e.growth_rate - e.deviation + rng.next_f64() * 2.0 * e.deviation) * ctx.dt;
        e.volume += dv;
    }
    s.fx.push(Effect::SetProperty {
        agent: me,
        name: "inert_volume".into(),
        value: e.volume,
    });
}

/// `EPSParticle.adhere`: bond to touching EPS particles.
///
/// Port extension (not in Java): with the constant `EPS_BONDS_TO_CELLS` set to
/// a non-zero value, EPS also bonds to touching cells, so the secreted matrix
/// physically holds the colony together instead of only holding itself.
pub fn run_eps_adhere(me: usize, ctx: &Ctx, s: &mut Scratch) {
    let p = ctx.agents[me].parent();
    let to_cells = ctx.constants.try_get("EPS_BONDS_TO_CELLS").unwrap_or(0.0) != 0.0;
    for o in ctx.contacts(p) {
        if ctx.have_bonded(p, o) {
            continue;
        }
        let other = ctx.agents[ctx.nodes[o].agent as usize].kind;
        // EPS-EPS is symmetric (both run this), so let the lower node id win;
        // EPS-cell is not (cells have no `eps_adhere`), so it has no guard.
        let eps_eps = other == AgentKind::Eps;
        if eps_eps && ctx.nodes[p].id > ctx.nodes[o].id {
            continue;
        }
        if eps_eps || (to_cells && other == AgentKind::Cell) {
            let m = SpringMechanism {
                id: String::new(),
                spring_constant: ctx.constants.get("EPS_TO_EPS_SPRING_CONSTANT"),
                extension_percentage: ctx.constants.get("SPRING_EXTENSION"),
                spring_offset: ctx.constants.get("SPRING_OFFSET"),
                rate: 0.0,
            };
            s.fx.push(Effect::AddBond(crate::adhesion::spring_bond(
                BondKind::CellEps,
                p,
                Some(o),
                ZERO,
                &m,
                "",
            )));
        }
    }
}

pub fn from_json(t: &str, j: &Json, w: &World) -> Result<Kind, String> {
    Ok(match t {
        "conjugation" => Kind::Conjugation(Box::new(Conjugation {
            gene: j.s("gene_id", "").to_string(),
            rate: j.f("rate", w.constants.try_get("P_CONJUGATION").unwrap_or(0.0)),
        })),
        "eps_secretion" => Kind::EpsSecretion(Box::new(EpsSecretion {
            growth_rate: j.f("growth_rate", 0.01),
            deviation: j.f("deviation", 0.5),
            volume_threshold: j.f("volume_threshold", 0.25),
            max_secretions: j.f("max_secretions", 10.0) as i64,
            secretions: 0,
            volume: 0.0,
            forms_bonds: j.f("forms_bonds", 0.0) != 0.0,
        })),
        "eps_adhere" => Kind::EpsAdhere,
        _ => {
            let mut props = Vec::new();
            if let Some(Json::Obj(m)) = j.get("properties") {
                for (k, v) in m {
                    if let Some(x) = v.as_f64() {
                        props.push((k.clone(), x));
                    }
                }
            }
            Kind::Properties(props)
        }
    })
}
