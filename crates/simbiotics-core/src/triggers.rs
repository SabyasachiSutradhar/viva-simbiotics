//! Triggers (`library.links.triggers.*`, `behaviour.general.CellularTrigger`,
//! `behaviour.general.PeriodicAction`, `TriggerManager`).
//!
//! A trigger behaviour holds a list of **conditions** and a list of
//! **actions**. Both are given as strings joined by `" AND "`: each part is
//! either an inline relation (`"age > 50"`, `"GENE_A == true"`) or the id of
//! a named condition / action defined in the model's `conditions` /
//! `actions` sections. When every condition holds the actions run (once, if
//! `one_shot`). `PeriodicAction` runs its actions every `period` seconds.
//!
//! Inline operands (Java `cCondition` / `TriggerManager`): a static property
//! (`age`, `time`, `world_time`, `interactions`, `mass`, `volume`,
//! `pressure`, `neighbours`, `touched_surface`), a number, `true`/`false`,
//! `intra_<chem>` (intracellular quantity), `extra_<chem>` (quantity in the
//! cell's voxel), or else the name of one of the cell's states (its value,
//! or its activity when compared with a boolean).
//!
//! In Java, actions run immediately inside `run()`; here they become
//! [`Effect`]s (or direct writes to the cell's own states), committed with
//! every other effect after all cells ran.

use crate::behaviour::{Behaviour, Kind};
use crate::chemistry::Field;
use crate::json::Json;
use crate::rng::Rng;
use crate::vec3::{self, V3};
use crate::world::{Ctx, Effect, Scratch, World};

#[derive(Clone, Copy, Debug, PartialEq)]
pub enum Rel {
    Gt,
    Ge,
    Lt,
    Le,
    Eq,
    Ne,
}

impl Rel {
    /// `Library.valid_relations`, in Java's search order.
    pub const ALL: [(&'static str, Rel); 6] = [
        (">=", Rel::Ge),
        (">", Rel::Gt),
        ("<=", Rel::Le),
        ("<", Rel::Lt),
        ("==", Rel::Eq),
        ("!=", Rel::Ne),
    ];
    pub fn parse(s: &str) -> Option<Rel> {
        Rel::ALL.iter().find(|(t, _)| *t == s.trim()).map(|x| x.1)
    }
    pub fn test(&self, l: f64, r: f64) -> bool {
        match self {
            Rel::Gt => l > r,
            Rel::Ge => l >= r,
            Rel::Lt => l < r,
            Rel::Le => l <= r,
            Rel::Eq => l == r,
            Rel::Ne => l != r,
        }
    }
}

/// One side of an inline relation.
#[derive(Clone, Debug, PartialEq)]
pub enum Operand {
    State(String),
    Property(String),
    Value(f64),
    Bool(bool),
    Intra(usize),
    Extra(usize),
}

const PROPERTIES: [&str; 9] = [
    "age",
    "interactions",
    "mass",
    "volume",
    "pressure",
    "touched_surface",
    "neighbours",
    "world_time",
    "time",
];

impl Operand {
    /// `cCondition.parseCondition` classification.
    pub fn parse(s: &str, w: &World) -> Operand {
        let s = s.replace(' ', "");
        if PROPERTIES.contains(&s.as_str()) {
            return Operand::Property(s);
        }
        if let Ok(x) = s.parse::<f64>() {
            return Operand::Value(x);
        }
        if s == "true" || s == "false" {
            return Operand::Bool(s == "true");
        }
        if let Some(c) = s.strip_prefix("intra_").and_then(|c| w.chemical_index(c)) {
            return Operand::Intra(c);
        }
        if let Some(c) = s.strip_prefix("extra_").and_then(|c| w.chemical_index(c)) {
            return Operand::Extra(c);
        }
        Operand::State(s)
    }
}

/// A value as Java's `Object` would carry it.
#[derive(Clone, Copy, Debug, PartialEq)]
enum Val {
    Num(f64),
    Bool(bool),
}

impl Val {
    fn num(self) -> f64 {
        match self {
            Val::Num(x) => x,
            Val::Bool(b) => {
                if b {
                    1.0
                } else {
                    0.0
                }
            }
        }
    }
    /// `Boolean.valueOf(String.valueOf(x))`: only "true" is true.
    fn boolean(self) -> bool {
        matches!(self, Val::Bool(true))
    }
}

/// Named conditions (`library.links.triggers.conditions.*`).
#[derive(Clone, Debug, PartialEq)]
pub enum Condition {
    /// `general_condition` (`cCondition`): `lhs relation rhs`.
    General {
        lhs: Operand,
        rel: Rel,
        rhs: Operand,
    },
    /// `concentration_threshold`: intracellular concentration (or the state
    /// of that name, or the extracellular concentration) vs a value.
    ConcThreshold {
        chem: Option<usize>,
        state: String,
        rel: Rel,
        value: f64,
        use_state: bool,
        use_extracellular: bool,
    },
    /// `concentration_vs_concentration`: two extracellular concentrations.
    ConcCompare { a: usize, rel: Rel, b: usize },
    /// `has_interactions`: number of the cell's bonds made by an interaction.
    HasInteraction {
        interaction: String,
        rel: Rel,
        value: f64,
    },
    /// `world_time`.
    WorldTime { rel: Rel, time: f64 },
    /// `touched_surface_with`: touching a face (with these structures, or
    /// any face if empty).
    TouchedSurface { structures: String },
    /// `touched_cell`: touching a cell of this species.
    TouchedCell { species: String },
    /// `cell_age` (`cCellAge`): older than `age`.
    CellAge { age: f64 },
    /// `cStateVsValue`.
    StateVsValue { state: String, rel: Rel, value: f64 },
}

/// Actions (`library.links.triggers.actions.*`).
#[derive(Clone, Debug, PartialEq)]
pub enum Action {
    /// `general_action` (`aAction`): `state = value|state|true|false`,
    /// `state + x`, `state - x`.
    General {
        state: String,
        op: char,
        rhs: Operand,
    },
    Divide {
        ratio: f64,
    },
    ChangeColour([u8; 4]),
    /// `change_state`: "true"/"false" set the activity, else the value.
    ChangeState {
        state: String,
        value: String,
    },
    NewBehaviour(String),
    RemoveBehaviour(String),
    /// `produce_child`: spawn a cell of `species` next to this one.
    ProduceChild {
        species: String,
        range: f64,
        force_child_position: bool,
        child: V3,
    },
    Kill,
    /// `behaviour_activity`.
    BehaviourActivity {
        behaviour: String,
        active: bool,
    },
    Probabilistic {
        probability: f64,
        actions: Vec<Action>,
    },
    /// `break_interactions`: break every non-internal bond of the cell.
    BreakInteractions,
    /// `delayed_action`: run `actions` once `world_time > t_install + delay`
    /// (Java takes the time at which the action was installed on the cell).
    Delayed {
        delay: f64,
        actions: Vec<Action>,
    },
}

/// `CellularTrigger`.
#[derive(Clone, Debug, PartialEq)]
pub struct CellTrigger {
    pub conditions: Vec<Condition>,
    pub actions: Vec<Action>,
    pub one_shot: bool,
    pub fired: bool,
}

impl CellTrigger {
    /// Java's `getCopy` does not copy `fired`.
    pub fn reset_for_daughter(&mut self) {
        self.fired = false;
    }
}

/// `PeriodicAction`.
#[derive(Clone, Debug, PartialEq)]
pub struct PeriodicAction {
    pub actions: Vec<Action>,
    pub period: f64,
    pub last_run: f64,
}

/// Actions waiting for their time (`TriggerManager.scheduled_actions`).
#[derive(Clone, Debug, PartialEq)]
pub struct Scheduled {
    pub agent_id: u64,
    pub due: f64,
    pub actions: Vec<Action>,
}

/// Model-level registry: named conditions and actions, the behaviour
/// library (for `new_behaviour`), and scheduled actions.
#[derive(Clone, Debug, Default)]
pub struct TriggerSet {
    pub conditions: Vec<(String, Condition)>,
    pub actions: Vec<(String, Action)>,
    pub behaviours: Vec<Behaviour>,
    pub scheduled: Vec<Scheduled>,
}

impl TriggerSet {
    pub fn condition(&self, id: &str) -> Option<&Condition> {
        self.conditions.iter().find(|c| c.0 == id).map(|c| &c.1)
    }
    pub fn action(&self, id: &str) -> Option<&Action> {
        self.actions.iter().find(|c| c.0 == id).map(|c| &c.1)
    }
    pub fn behaviour(&self, id: &str) -> Option<&Behaviour> {
        self.behaviours.iter().find(|b| b.id == id)
    }
}

// ---------------------------------------------------------------- evaluation

fn state_val<'a>(s: &'a Scratch, name: &str) -> Option<&'a crate::agent::State> {
    s.states.iter().find(|x| x.name == name)
}

/// `TriggerManager.getPropertyFromAgent`.
fn property(name: &str, me: usize, ctx: &Ctx) -> Val {
    let a = &ctx.agents[me];
    match name {
        "age" => Val::Num(ctx.time - a.creation_time),
        "time" | "world_time" => Val::Num(ctx.time),
        "interactions" => Val::Num(
            a.nodes
                .iter()
                .map(|&n| ctx.bonds_of(n as usize).count())
                .sum::<usize>() as f64,
        ),
        "mass" => Val::Num(ctx.mass_of(me)),
        "volume" => Val::Num(ctx.volume_of(me)),
        "pressure" => Val::Num(ctx.pressure_of(me)),
        "neighbours" => Val::Num(ctx.neighbours(a.parent()).count() as f64),
        "touched_surface" => Val::Bool(ctx.touched_surface(me).is_some()),
        _ => Val::Num(0.0),
    }
}

fn operand(
    o: &Operand,
    me: usize,
    ctx: &Ctx,
    s: &Scratch,
    field: &Option<Field>,
    as_bool: bool,
) -> Val {
    match o {
        Operand::State(n) => match state_val(s, n) {
            Some(st) if as_bool => Val::Bool(st.active),
            Some(st) => Val::Num(st.value),
            None => Val::Num(0.0),
        },
        Operand::Property(p) => property(p, me, ctx),
        Operand::Value(x) => Val::Num(*x),
        Operand::Bool(b) => Val::Bool(*b),
        Operand::Intra(c) => Val::Num(ctx.agents[me].chem[*c]),
        Operand::Extra(c) => Val::Num(
            field
                .as_ref()
                .map(|f| f.quantity_at(*c, ctx.position_of(me)))
                .unwrap_or(0.0),
        ),
    }
}

/// `Condition.isTrue()`.
pub fn eval(c: &Condition, me: usize, ctx: &Ctx, s: &Scratch, field: &Option<Field>) -> bool {
    let pos = ctx.position_of(me);
    let ext = |chem: usize| {
        field
            .as_ref()
            .map(|f| f.concentration_at(chem, pos))
            .unwrap_or(0.0)
    };
    match c {
        Condition::General { lhs, rel, rhs } => {
            let boolean = matches!(lhs, Operand::Bool(_)) || matches!(rhs, Operand::Bool(_));
            let l = operand(lhs, me, ctx, s, field, boolean);
            let r = operand(rhs, me, ctx, s, field, boolean);
            if boolean {
                match rel {
                    Rel::Eq => return l.boolean() == r.boolean(),
                    Rel::Ne => return l.boolean() != r.boolean(),
                    _ => {}
                }
            }
            rel.test(l.num(), r.num())
        }
        Condition::ConcThreshold {
            chem,
            state,
            rel,
            value,
            use_state,
            use_extracellular,
        } => {
            let c = if *use_extracellular {
                chem.map(ext).unwrap_or(0.0)
            } else if *use_state {
                state_val(s, state).map(|x| x.value).unwrap_or(0.0)
            } else {
                let v = ctx.volume_of(me);
                chem.map(|k| {
                    if v > 0.0 {
                        ctx.agents[me].chem[k] / v
                    } else {
                        0.0
                    }
                })
                .unwrap_or(0.0)
            };
            !matches!(rel, Rel::Eq | Rel::Ne) && rel.test(c, *value)
        }
        Condition::ConcCompare { a, rel, b } => {
            !matches!(rel, Rel::Eq | Rel::Ne) && rel.test(ext(*a), ext(*b))
        }
        Condition::HasInteraction {
            interaction,
            rel,
            value,
        } => {
            let mut n = 0usize;
            for &nd in &ctx.agents[me].nodes {
                n += ctx
                    .bonds_of(nd as usize)
                    .filter(|b| b.interaction == *interaction)
                    .count();
            }
            !matches!(rel, Rel::Eq | Rel::Ne) && rel.test(n as f64, *value)
        }
        Condition::WorldTime { rel, time } => !matches!(rel, Rel::Ne) && rel.test(ctx.time, *time),
        Condition::TouchedSurface { structures } => match ctx.touched_surface(me) {
            None => false,
            Some(_) if structures.is_empty() => true,
            Some((axis, face)) => {
                ctx.surfaces[axis as usize][face as usize].as_deref() == Some(structures.as_str())
            }
        },
        Condition::TouchedCell { species } => ctx
            .touching_agents(me)
            .iter()
            .any(|&o| ctx.species[ctx.agents[o].species as usize].name == *species),
        Condition::CellAge { age } => ctx.time > ctx.agents[me].creation_time + age,
        Condition::StateVsValue { state, rel, value } => {
            let v = state_val(s, state).map(|x| x.value).unwrap_or(0.0);
            !matches!(rel, Rel::Eq | Rel::Ne) && rel.test(v, *value)
        }
    }
}

/// `Action.execute()`.
pub fn exec(
    a: &Action,
    me: usize,
    ctx: &Ctx,
    s: &mut Scratch,
    field: &Option<Field>,
    rng: &mut Rng,
) {
    match a {
        Action::General { state, op, rhs } => {
            let boolean = matches!(rhs, Operand::Bool(_));
            let v = operand(rhs, me, ctx, s, field, false);
            if let Some(st) = s.states.iter_mut().find(|x| x.name == *state) {
                match op {
                    '=' if boolean => st.set_active(v.boolean()),
                    '=' => st.set(v.num()),
                    '+' => st.set(st.value + v.num()),
                    '-' => st.set(st.value - v.num()),
                    _ => {}
                }
            }
        }
        Action::Divide { ratio } => s.fx.push(Effect::DivideWithRatio(me, *ratio)),
        Action::ChangeColour(c) => s.fx.push(Effect::SetColour(me, *c)),
        Action::ChangeState { state, value } => {
            if let Some(st) = s.states.iter_mut().find(|x| x.name == *state) {
                match value.trim() {
                    "true" => st.set_active(true),
                    "false" => st.set_active(false),
                    v => {
                        if let Ok(x) = v.parse() {
                            st.set(x)
                        }
                    }
                }
            }
        }
        Action::NewBehaviour(id) => {
            if let Some(b) = ctx.triggers.behaviour(id) {
                s.fx.push(Effect::AddBehaviour {
                    agent: me,
                    behaviour: b.clone(),
                });
            }
        }
        Action::RemoveBehaviour(id) => s.fx.push(Effect::RemoveBehaviour {
            agent: me,
            id: id.clone(),
        }),
        Action::ProduceChild {
            species,
            range: _,
            force_child_position,
            child,
        } => {
            if let Some(sp) = ctx.species.iter().position(|x| x.name == *species) {
                let p = ctx.position_of(me);
                // Java names are inverted: force_child_position -> free spot
                let pos = if *force_child_position {
                    let r = ctx.nodes[ctx.agents[me].parent()].body.radius();
                    vec3::add(p, vec3::scale(r * 2.0, rng.random_unit_vector()))
                } else {
                    vec3::add(p, *child)
                };
                s.fx.push(Effect::Spawn {
                    species: sp,
                    position: pos,
                    parent: Some(me),
                });
            }
        }
        Action::Kill => s.fx.push(Effect::Kill(me)),
        Action::BehaviourActivity { behaviour, active } => s.fx.push(Effect::SetBehaviourActive {
            agent: me,
            id: behaviour.clone(),
            active: *active,
        }),
        Action::Probabilistic {
            probability,
            actions,
        } => {
            if rng.next_f64() < *probability {
                for x in actions {
                    exec(x, me, ctx, s, field, rng);
                }
            }
        }
        Action::BreakInteractions => s.fx.push(Effect::BreakBonds(me)),
        Action::Delayed { delay, actions } => s.fx.push(Effect::Schedule(Scheduled {
            agent_id: ctx.agents[me].id,
            due: ctx.agents[me].creation_time + delay,
            actions: actions.clone(),
        })),
    }
}

pub fn run_cell_trigger(
    t: &mut CellTrigger,
    me: usize,
    ctx: &Ctx,
    s: &mut Scratch,
    field: &mut Option<Field>,
    rng: &mut Rng,
) {
    if t.one_shot && t.fired {
        return;
    }
    if !t.conditions.iter().all(|c| eval(c, me, ctx, s, field)) {
        return;
    }
    t.fired = true;
    for a in &t.actions {
        exec(a, me, ctx, s, field, rng);
    }
}

pub fn run_periodic_action(
    p: &mut PeriodicAction,
    me: usize,
    ctx: &Ctx,
    s: &mut Scratch,
    field: &mut Option<Field>,
    rng: &mut Rng,
) {
    if ctx.time < p.last_run + p.period {
        return;
    }
    p.last_run = ctx.time;
    for a in &p.actions {
        exec(a, me, ctx, s, field, rng);
    }
}

/// `TriggerManager.run()` (called from `World.step`): run due actions.
pub fn run_scheduled(w: &mut World) {
    if w.triggers.scheduled.is_empty() {
        return;
    }
    let mut due = Vec::new();
    let t = w.time;
    w.triggers.scheduled.retain(|s| {
        if t > s.due {
            due.push(s.clone());
            false
        } else {
            true
        }
    });
    let mut fx = Vec::new();
    for sch in due {
        let Some(i) = w
            .agents
            .iter()
            .position(|a| a.id == sch.agent_id && a.alive)
        else {
            continue;
        };
        let mut scratch = Scratch {
            chem_future: std::mem::take(&mut w.agents[i].chem_future),
            states: std::mem::take(&mut w.agents[i].states),
            fx: std::mem::take(&mut fx),
            cell_bonds_to: Vec::new(),
        };
        let mut rng = Rng::stream(w.seed ^ 0x5343_4844, w.step_count, sch.agent_id);
        let field = w.field.take();
        {
            let ctx = w.ctx();
            for a in &sch.actions {
                exec(a, i, &ctx, &mut scratch, &field, &mut rng);
            }
        }
        w.field = field;
        let ag = &mut w.agents[i];
        ag.chem_future = scratch.chem_future;
        ag.states = scratch.states;
        for st in ag.states.iter_mut() {
            st.update();
        }
        fx = scratch.fx;
    }
    w.apply_effects(fx);
    w.compact();
}

// ------------------------------------------------------------------- parsing

fn rel_of(j: &Json) -> Result<Rel, String> {
    let r = j.s("relation", ">");
    Rel::parse(r).ok_or_else(|| format!("unknown relation '{r}'"))
}

/// Parse an inline relation `lhs <rel> rhs` (Java search order).
fn split_relation(s: &str) -> Option<(String, Rel, String)> {
    for (tok, rel) in Rel::ALL {
        if let Some(k) = s.find(tok) {
            return Some((
                s[..k].trim().to_string(),
                rel,
                s[k + tok.len()..].trim().to_string(),
            ));
        }
    }
    None
}

/// Resolve a `" AND "`-joined condition string.
pub fn resolve_conditions(text: &str, w: &World) -> Result<Vec<Condition>, String> {
    let mut out = Vec::new();
    for part in text.split(" AND ").map(str::trim).filter(|p| !p.is_empty()) {
        if let Some((l, rel, r)) = split_relation(part) {
            out.push(Condition::General {
                lhs: Operand::parse(&l, w),
                rel,
                rhs: Operand::parse(&r, w),
            });
        } else if let Some(c) = w.triggers.condition(part) {
            out.push(c.clone());
        } else {
            return Err(format!("unknown condition '{part}'"));
        }
    }
    Ok(out)
}

/// Resolve a `" AND "`-joined action string. Inline actions use `=`, `+=`,
/// `-=` (Java only recognises the comparison operators here, so its inline
/// actions never fire; `==` is accepted as `=`).
pub fn resolve_actions(text: &str, w: &World) -> Result<Vec<Action>, String> {
    let mut out = Vec::new();
    for part in text.split(" AND ").map(str::trim).filter(|p| !p.is_empty()) {
        if let Some(a) = w.triggers.action(part) {
            out.push(a.clone());
            continue;
        }
        let ops = [
            ("+=", '+'),
            ("-=", '-'),
            ("==", '='),
            ("=", '='),
            ("+", '+'),
            ("-", '-'),
        ];
        let mut done = false;
        for (tok, op) in ops {
            if let Some(k) = part.find(tok) {
                let state = part[..k].trim().to_string();
                let rhs = Operand::parse(&part[k + tok.len()..], w);
                out.push(Action::General { state, op, rhs });
                done = true;
                break;
            }
        }
        if !done {
            return Err(format!("unknown action '{part}'"));
        }
    }
    Ok(out)
}

pub fn condition_from_json(j: &Json, w: &World) -> Result<Condition, String> {
    let t = j.s("type", j.s("condition_type", "general_condition"));
    let chem = |k: &str| crate::spec::chem(w, j.s(k, ""));
    Ok(match t {
        "general_condition" | "general" => Condition::General {
            lhs: Operand::parse(j.s("lhs", ""), w),
            rel: Rel::parse(j.s("relation", "==")).ok_or("bad relation")?,
            rhs: Operand::parse(j.s("rhs", ""), w),
        },
        "concentration_threshold" => Condition::ConcThreshold {
            chem: w.chemical_index(j.s("chemical_id", j.s("chemical", ""))),
            state: j.s("chemical_id", j.s("chemical", "")).to_string(),
            rel: rel_of(j)?,
            value: j.f("value", 0.0),
            use_state: j.b("use_state", false),
            use_extracellular: j.b("use_extracellular", false),
        },
        "concentration_vs_concentration" => Condition::ConcCompare {
            a: chem("chemical_id")?,
            rel: rel_of(j)?,
            b: chem("chemical_id2")?,
        },
        "has_interactions" => Condition::HasInteraction {
            interaction: j.s("interaction_id", "").to_string(),
            rel: rel_of(j)?,
            value: j.f("value", 0.0),
        },
        "world_time" => Condition::WorldTime {
            rel: Rel::parse(j.s("relation", ">=")).ok_or("bad relation")?,
            time: j.f("time", 100.0),
        },
        "touched_surface_with" | "touched_surface" => {
            // the condition names a surface property; compare its structures
            let prop = j.s("surface_property", "");
            let structures = w
                .surface_properties
                .iter()
                .find(|p| p.0 == prop)
                .map(|p| p.1.clone())
                .unwrap_or_else(|| prop.to_string());
            Condition::TouchedSurface { structures }
        }
        "touched_cell" => Condition::TouchedCell {
            species: j.s("species_id", "").to_string(),
        },
        "cell_age" => Condition::CellAge {
            age: j.f("age", 0.0),
        },
        "state_vs_value" | "prop_vs_prop" | "state_vs_state" => Condition::StateVsValue {
            state: j.s("state_id", "").to_string(),
            rel: rel_of(j)?,
            value: j.f("value", 0.0),
        },
        other => return Err(format!("unknown condition type '{other}'")),
    })
}

pub fn action_from_json(j: &Json, w: &World) -> Result<Action, String> {
    let t = j.s("type", j.s("action_type", "general_action"));
    Ok(match t {
        "general_action" | "general" => Action::General {
            state: j.s("lhs", "").replace(' ', ""),
            op: match j.s("operator", "=").trim() {
                "+" | "+=" => '+',
                "-" | "-=" => '-',
                _ => '=',
            },
            rhs: Operand::parse(j.s("rhs", ""), w),
        },
        "divide" => Action::Divide {
            ratio: j.f("ratio", 0.5),
        },
        "change_colour" => Action::ChangeColour([
            j.f("r", 0.0) as u8,
            j.f("g", 0.0) as u8,
            j.f("b", 0.0) as u8,
            j.f("a", 0.0) as u8,
        ]),
        "change_state" => Action::ChangeState {
            state: j.s("state_id", "").replace(' ', ""),
            value: match j.get("value") {
                Some(Json::Num(x)) => x.to_string(),
                Some(Json::Bool(b)) => b.to_string(),
                Some(Json::Str(s)) => s.clone(),
                _ => String::new(),
            },
        },
        "new_behaviour" => Action::NewBehaviour(j.s("behaviour_id", "").to_string()),
        "remove_behaviour" => Action::RemoveBehaviour(j.s("behaviour_id", "").to_string()),
        "produce_child" => Action::ProduceChild {
            species: j.s("species_id", "").to_string(),
            range: j.f("range", 1.5),
            force_child_position: j.b("force_child_position", false),
            child: [
                j.f("child_x", 0.0),
                j.f("child_y", 0.0),
                j.f("child_z", 0.0),
            ],
        },
        "kill_cell" | "kill" => Action::Kill,
        "behaviour_activity" => Action::BehaviourActivity {
            behaviour: j.s("behaviour_id", "").to_string(),
            active: j.b("active", true),
        },
        "probabilistic_action" => Action::Probabilistic {
            probability: j.f("probability", 0.5),
            actions: resolve_actions(&and_list(j, "the_actions"), w)?,
        },
        "break_interactions" => Action::BreakInteractions,
        "delayed_action" => Action::Delayed {
            delay: j.f("delay_time", 0.5),
            actions: resolve_actions(&and_list(j, "the_actions"), w)?,
        },
        other => return Err(format!("unknown action type '{other}'")),
    })
}

/// A condition or action list: either Java's `" AND "`-joined string or a
/// JSON list of ids / inline relations (joined here).
fn and_list(j: &Json, key: &str) -> String {
    match j.get(key) {
        Some(Json::Arr(items)) => items
            .iter()
            .filter_map(|x| match x {
                Json::Str(s) => Some(s.as_str()),
                _ => None,
            })
            .collect::<Vec<_>>()
            .join(" AND "),
        _ => j.s(key, "").to_string(),
    }
}

pub fn behaviour_from_json(t: &str, j: &Json, w: &World) -> Result<Kind, String> {
    Ok(match t {
        "trigger" => Kind::Trigger(Box::new(CellTrigger {
            conditions: resolve_conditions(&and_list(j, "conditions"), w)?,
            actions: resolve_actions(&and_list(j, "actions"), w)?,
            one_shot: j.b("one_shot", true),
            fired: false,
        })),
        "sensor" => {
            // legacy `membrane.Sensor`: run actions while the extracellular
            // concentration is above a threshold
            let c = crate::spec::chem(w, j.s("chemical_id", j.s("substance_id", "")))?;
            Kind::Trigger(Box::new(CellTrigger {
                conditions: vec![Condition::ConcThreshold {
                    chem: Some(c),
                    state: String::new(),
                    rel: Rel::Gt,
                    value: j.f("threshold", 0.0),
                    use_state: false,
                    use_extracellular: true,
                }],
                actions: resolve_actions(&and_list(j, "actions"), w)?,
                one_shot: false,
                fired: false,
            }))
        }
        _ => Kind::PeriodicAction(Box::new(PeriodicAction {
            actions: resolve_actions(&and_list(j, "actions"), w)?,
            period: j.f("period", 1.0),
            last_run: 0.0,
        })),
    })
}

/// `conditions` and `actions` model sections (before species).
pub fn from_json(w: &mut World, j: &Json) -> Result<(), String> {
    for c in j.arr("conditions") {
        let id = c.s("id", c.s("condition_id", "")).to_string();
        let cond = condition_from_json(c, w).map_err(|e| format!("condition '{id}': {e}"))?;
        w.triggers.conditions.push((id, cond));
    }
    // actions may refer to each other (probabilistic/delayed): resolve in
    // order, retrying the ones that failed once the others are known
    let mut pending: Vec<&Json> = j.arr("actions").iter().collect();
    for _ in 0..4 {
        let mut next = Vec::new();
        let mut last_err = String::new();
        for a in pending {
            let id = a.s("id", a.s("action_id", "")).to_string();
            match action_from_json(a, w) {
                Ok(act) => w.triggers.actions.push((id, act)),
                Err(e) => {
                    last_err = format!("action '{id}': {e}");
                    next.push(a);
                }
            }
        }
        if next.is_empty() {
            return Ok(());
        }
        pending = next;
        if !last_err.is_empty() && pending.len() == j.arr("actions").len() {
            return Err(last_err);
        }
    }
    if let Some(a) = pending.first() {
        return Err(format!(
            "action '{}' could not be resolved",
            a.s("action_id", "")
        ));
    }
    Ok(())
}
