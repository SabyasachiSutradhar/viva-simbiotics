//! Links (`library.links.basic.*`, `links.complex.SurfaceSensor`) and the
//! state <-> intracellular-chemical synchronisation of `library.agents.Cell`.
//!
//! A link ties a cell's state to one of its behaviours (or to another state)
//! and is applied after the states update, every step:
//!
//! | type | Java | effect |
//! |---|---|---|
//! | `state_to_behaviour` | `BindStateToBehaviourActivity` | behaviour.active = state.active (xor inverted) |
//! | `behaviour_to_state` | `BindBehaviourActivityToState` | state.active = behaviour.active (xor inverted) |
//! | `state_to_state` | `StateStateLink` | state_a.active follows state_b.active after `delay` s |
//! | `state_is_external_concentration` | `StateIsExternalConcentration` | state.value = extracellular concentration |
//! | `surface_sensor` | `SurfaceSensor` | state.active = cell bonded to a surface (adhesion behaviour) |

use crate::agent::Agent;
use crate::behaviour::Kind;
use crate::chemistry::ChemicalDef;
use crate::json::Json;
use crate::world::{Effect, World};

#[derive(Clone, Debug, PartialEq)]
pub enum Link {
    StateToBehaviour {
        state: String,
        behaviour: String,
        inverted: bool,
    },
    BehaviourToState {
        behaviour: String,
        state: String,
        inverted: bool,
    },
    StateToState {
        a: String,
        b: String,
        delay: f64,
        inverted: bool,
        counter: f64,
        previous: Option<bool>,
        timer: bool,
    },
    StateIsExternalConcentration {
        state: String,
        chem: usize,
    },
    SurfaceSensor {
        behaviour: String,
        state: String,
        inverted: bool,
    },
}

impl Link {
    pub fn from_json(j: &Json, w: &World) -> Result<Link, String> {
        let t = j.s("type", j.s("link_type", ""));
        let s = |k: &str| j.s(k, "").to_string();
        let inverted = j.b("inverted", false);
        Ok(match t {
            "state_to_behaviour" => Link::StateToBehaviour {
                state: s("state_id"),
                behaviour: s("behaviour_id"),
                inverted,
            },
            "behaviour_to_state" => Link::BehaviourToState {
                behaviour: s("behaviour_id"),
                state: s("state_id"),
                inverted,
            },
            "state_to_state" => Link::StateToState {
                a: s("state_a_id"),
                b: s("state_b_id"),
                delay: j.f("delay", 0.0),
                inverted,
                counter: 0.0,
                previous: None,
                timer: false,
            },
            "state_is_external_concentration" => Link::StateIsExternalConcentration {
                state: s("state_id"),
                chem: crate::spec::chem(w, j.s("chemical_id", ""))?,
            },
            "surface_sensor" => Link::SurfaceSensor {
                behaviour: s("behaviour_id"),
                state: s("state_id"),
                inverted,
            },
            other => return Err(format!("unknown link type '{other}'")),
        })
    }
}

/// `Cell.syncChemicalsAndStates()`: every state of kind "chemical" mirrors
/// the agent's intracellular quantity of the chemical with the same name;
/// a "mass" state mirrors the body mass (set by the caller).
pub fn sync_chemical_states(a: &mut Agent, chems: &[ChemicalDef]) {
    for s in a.states.iter_mut() {
        if s.kind == "chemical" {
            if let Some(c) = chems.iter().position(|d| d.name == s.name) {
                let q = a.chem_future[c];
                s.value = q;
                s.future = q;
                s.snapshot = q;
            }
        }
    }
}

/// `Cell.updateChemicalsAndStates()`: whatever a GRN/ODE/Gillespie changed
/// in a chemical state since the sync is added to the intracellular
/// chemical (committed at once, as Java's `applyCalculations`).
pub fn update_chemicals_from_states(a: &mut Agent, chems: &[ChemicalDef]) {
    for s in a.states.iter_mut() {
        if s.kind != "chemical" {
            continue;
        }
        if let Some(c) = chems.iter().position(|d| d.name == s.name) {
            let diff = s.value - s.snapshot;
            if diff != 0.0 {
                a.chem_future[c] = (a.chem_future[c] + diff).max(0.0);
                a.chem[c] = a.chem_future[c];
            }
            s.value = a.chem_future[c];
            s.future = s.value;
            s.snapshot = s.value;
        }
    }
}

/// `Links.apply()` for one agent.
pub fn apply_links(w: &mut World, agent: usize, _fx: &mut Vec<Effect>) {
    if w.agents[agent].links.is_empty() {
        return;
    }
    let dt = w.dt();
    let pos = w.nodes[w.agents[agent].parent()].body.position;
    let mut links = std::mem::take(&mut w.agents[agent].links);
    for l in links.iter_mut() {
        match l {
            Link::StateToBehaviour {
                state,
                behaviour,
                inverted,
            } => {
                let a = &mut w.agents[agent];
                if let Some(st) = a.state(state).map(|s| s.active) {
                    if let Some(b) = a
                        .behaviours
                        .iter_mut()
                        .find(|b| b.id == *behaviour || b.type_name() == behaviour)
                    {
                        b.active = st != *inverted;
                    }
                }
            }
            Link::BehaviourToState {
                behaviour,
                state,
                inverted,
            } => {
                let a = &mut w.agents[agent];
                if let Some(act) = a
                    .behaviours
                    .iter()
                    .find(|b| b.id == *behaviour || b.type_name() == behaviour)
                    .map(|b| b.active)
                {
                    if let Some(st) = a.state_mut(state) {
                        st.set_active(act != *inverted);
                    }
                }
            }
            Link::StateToState {
                a: sa,
                b: sb,
                delay,
                inverted,
                counter,
                previous,
                timer,
            } => {
                let ag = &mut w.agents[agent];
                let Some(b_active) = ag.state(sb).map(|s| s.active) else {
                    continue;
                };
                let prev = previous.get_or_insert(b_active);
                if *timer {
                    *counter += dt;
                    if *counter > *delay {
                        *counter = 0.0;
                        *timer = false;
                        if let Some(st) = ag.state_mut(sa) {
                            st.set_active(b_active != *inverted);
                        }
                    }
                }
                if *prev != b_active {
                    *prev = b_active;
                    *timer = true;
                }
            }
            Link::StateIsExternalConcentration { state, chem } => {
                let c = w
                    .field
                    .as_ref()
                    .map(|f| f.concentration_at(*chem, pos))
                    .unwrap_or(0.0);
                if let Some(st) = w.agents[agent].state_mut(state) {
                    st.set(c);
                }
            }
            Link::SurfaceSensor {
                behaviour,
                state,
                inverted,
            } => {
                let a = &mut w.agents[agent];
                let bonded = a.behaviours.iter().any(|b| {
                    (b.id == *behaviour || b.type_name() == behaviour)
                        && matches!(&b.kind, Kind::CellAdhesion(ad) if ad.surface_bonds > 0)
                });
                if let Some(st) = a.state_mut(state) {
                    st.set_active(bonded != *inverted);
                }
            }
        }
    }
    w.agents[agent].links = links;
}
