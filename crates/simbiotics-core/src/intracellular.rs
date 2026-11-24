//! Intracellular dynamics:
//!
//! * [`Gillespie`] - `GillespieReactions` + `utils.maths.stochastic.Gillespie`
//!   + `structures.ComplexReaction`: the stochastic simulation algorithm
//!   run over each time step on the cell's species counts (its states).
//!   Propensity = `rate * product(reactant counts)` (Java multiplies by the
//!   count of each reactant once, whatever its stoichiometry).
//! * [`Ode`] - `DifferentialGRNexp4j`: user equations `dS/dt = f(S, k)`
//!   integrated with one classic RK4 step per time step
//!   (`OdeSolver.rungeKutta45`).
//! * [`BooleanGrn`] - `BooleanGRN` + `utils.logic.network`: a synchronous
//!   Boolean network; each node's rule is the left fold of its incoming
//!   edges (`ACTIVATES` = x, `INHIBITS` = !x; `AND`/`OR`/`XOR`), updated
//!   every `update_period` s and written to the cell's state activities.
//! * [`Reporter`], [`BooleanReporter`] - colour the cell by an intracellular
//!   quantity or a state's activity.
//!
//! Species live in the cell's states. With `use_extracellular_chemicals`
//! the states are of kind "chemical" and mirror the intracellular chemical
//! of the same name (see `links::sync_chemical_states`), so reactions,
//! membranes and diffusion all act on the same molecules.

use crate::agent::{Agent, State};
use crate::behaviour::Kind;
use crate::chemistry::Field;
use crate::expr::Expr;
use crate::json::Json;
use crate::rng::Rng;
use crate::world::{Ctx, Effect, Scratch, World};

/// `ComplexReaction`: `reactants -> products` at `rate`.
#[derive(Clone, Debug, PartialEq)]
pub struct Reaction {
    pub id: String,
    pub rate: f64,
    pub active: bool,
    /// (state slot in `Gillespie::species`, stoichiometry)
    pub reactants: Vec<(usize, f64)>,
    pub products: Vec<(usize, f64)>,
}

#[derive(Clone, Debug, PartialEq)]
pub struct Gillespie {
    pub species: Vec<String>,
    pub reactions: Vec<Reaction>,
    pub use_extracellular_chemicals: bool,
}

/// `ComplexReaction.resolveReactants`: `"2(A) + B"` -> [(A, 2), (B, 1)].
pub fn parse_side(s: &str) -> Result<Vec<(String, f64)>, String> {
    let mut out: Vec<(String, f64)> = Vec::new();
    for tok in s.split('+').map(str::trim).filter(|t| !t.is_empty()) {
        let (n, id) = match tok.split_once('(') {
            Some((n, rest)) => (
                n.trim()
                    .parse::<f64>()
                    .map_err(|_| format!("bad stoichiometry in '{tok}'"))?,
                rest.replace(')', ""),
            ),
            None => (1.0, tok.to_string()),
        };
        let id = id.replace(' ', "");
        // Java's addReactant overwrites a repeated species
        match out.iter_mut().find(|x| x.0 == id) {
            Some(x) => x.1 = n,
            None => out.push((id, n)),
        }
    }
    Ok(out)
}

impl Gillespie {
    /// Gillespie SSA over `[t, t + dt]` on `counts` (Java `Gillespie.run`).
    pub fn step(&self, counts: &mut [f64], t0: f64, dt: f64, rng: &mut Rng) -> usize {
        let end = t0 + dt;
        let mut t = t0;
        let mut fired = 0;
        let mut prop = vec![0.0; self.reactions.len()];
        while t <= end {
            let r1 = rng.next_f64();
            let r2 = rng.next_f64();
            let mut total = 0.0;
            for (k, r) in self.reactions.iter().enumerate() {
                let mut p = r.rate;
                for &(s, n) in &r.reactants {
                    p *= if counts[s] >= n { counts[s] } else { 0.0 };
                }
                prop[k] = p;
                total += p;
            }
            let step = (1.0 / total) * (1.0 / r1).ln();
            if !step.is_finite() {
                break;
            }
            if t + step <= end {
                let mut upper = 0.0;
                for (k, r) in self.reactions.iter().enumerate() {
                    let lower = upper;
                    upper += prop[k] / total;
                    if r2 >= lower && r2 < upper {
                        if r.reactants.iter().all(|&(s, n)| counts[s] >= n) {
                            for &(s, n) in &r.reactants {
                                counts[s] -= n;
                            }
                            for &(s, n) in &r.products {
                                counts[s] += n;
                            }
                            fired += 1;
                        }
                        break;
                    }
                }
            }
            t += step;
        }
        fired
    }
}

pub fn run_gillespie(
    g: &mut Gillespie,
    _me: usize,
    ctx: &Ctx,
    s: &mut Scratch,
    _field: &mut Option<Field>,
    rng: &mut Rng,
) {
    let before: Vec<f64> = g
        .species
        .iter()
        .map(|n| {
            s.states
                .iter()
                .find(|x| x.name == *n)
                .map(|x| x.value)
                .unwrap_or(0.0)
        })
        .collect();
    let mut counts = before.clone();
    g.step(&mut counts, ctx.time, ctx.dt, rng);
    for (k, n) in g.species.iter().enumerate() {
        let d = counts[k] - before[k];
        if d != 0.0 {
            if let Some(st) = s.states.iter_mut().find(|x| x.name == *n) {
                st.add(d); // `Species.addData`
            }
        }
    }
}

/// `DifferentialGRNexp4j`.
#[derive(Clone, Debug, PartialEq)]
pub struct Ode {
    pub species: Vec<String>,
    /// One equation per species (`None` = no equation: dS/dt = 0).
    pub equations: Vec<Option<Expr>>,
    /// Parameter values, in slots after the species.
    pub params: Vec<(String, f64)>,
    pub use_extracellular_chemicals: bool,
}

impl Ode {
    fn derivs(&self, y: &[f64], vars: &mut Vec<f64>, dy: &mut [f64]) {
        vars.clear();
        vars.extend_from_slice(y);
        vars.extend(self.params.iter().map(|p| p.1));
        for (i, e) in self.equations.iter().enumerate() {
            dy[i] = e.as_ref().map(|e| e.eval(vars)).unwrap_or(0.0);
        }
    }
    /// `OdeSolver.rungeKutta45`: one classic RK4 step.
    pub fn rk4(&self, y: &mut [f64], dt: f64) {
        let n = y.len();
        let mut vars = Vec::with_capacity(n + self.params.len());
        let (mut k1, mut k2, mut k3, mut k4) =
            (vec![0.0; n], vec![0.0; n], vec![0.0; n], vec![0.0; n]);
        let mut tmp = vec![0.0; n];
        self.derivs(y, &mut vars, &mut k1);
        for i in 0..n {
            tmp[i] = y[i] + 0.5 * dt * k1[i];
        }
        self.derivs(&tmp, &mut vars, &mut k2);
        for i in 0..n {
            tmp[i] = y[i] + 0.5 * dt * k2[i];
        }
        self.derivs(&tmp, &mut vars, &mut k3);
        for i in 0..n {
            tmp[i] = y[i] + dt * k3[i];
        }
        self.derivs(&tmp, &mut vars, &mut k4);
        for i in 0..n {
            y[i] += dt * (k1[i] / 6.0 + k2[i] / 3.0 + k3[i] / 3.0 + k4[i] / 6.0);
        }
    }
}

pub fn run_ode(o: &mut Ode, _me: usize, ctx: &Ctx, s: &mut Scratch, _field: &mut Option<Field>) {
    if o.species.is_empty() {
        return;
    }
    let mut y: Vec<f64> = o
        .species
        .iter()
        .map(|n| {
            s.states
                .iter()
                .find(|x| x.name == *n)
                .map(|x| x.value)
                .unwrap_or(0.0)
        })
        .collect();
    o.rk4(&mut y, ctx.dt);
    for (k, n) in o.species.iter().enumerate() {
        if let Some(st) = s.states.iter_mut().find(|x| x.name == *n) {
            st.set(y[k]);
        }
    }
}

/// One incoming edge of a Boolean node.
#[derive(Clone, Copy, Debug, PartialEq)]
pub struct Edge {
    pub from: usize,
    pub inhibits: bool,
    /// operator joining this edge to the previous ones: b'&', b'|', b'^'
    pub op: u8,
}

#[derive(Clone, Debug, PartialEq)]
pub struct BooleanGrn {
    pub update_period: f64,
    pub last_update: f64,
    pub nodes: Vec<String>,
    pub state: Vec<bool>,
    pub inputs: Vec<Vec<Edge>>,
}

impl BooleanGrn {
    /// `BooleanNetwork.run`: evaluate every node, then update all.
    pub fn tick(&mut self) {
        let old = self.state.clone();
        for (i, edges) in self.inputs.iter().enumerate() {
            if edges.is_empty() {
                continue;
            }
            let lit = |e: &Edge| old[e.from] != e.inhibits;
            let mut v = lit(&edges[0]);
            for e in &edges[1..] {
                let x = lit(e);
                v = match e.op {
                    b'|' => v || x,
                    b'^' => v ^ x,
                    _ => v && x,
                };
            }
            self.state[i] = v;
        }
    }
}

pub fn run_boolean_grn(g: &mut BooleanGrn, ctx: &Ctx, s: &mut Scratch) {
    if ctx.time >= g.last_update + g.update_period {
        g.last_update = ctx.time;
        g.tick();
    }
    // apply(): writeStatesToCell (every step)
    for (i, n) in g.nodes.iter().enumerate() {
        if let Some(st) = s.states.iter_mut().find(|x| x.name == *n) {
            st.set_active(g.state[i]);
        }
    }
}

#[derive(Clone, Debug, PartialEq)]
pub struct Reporter {
    pub chem: usize,
    pub factor: f64,
}

pub fn run_reporter(r: &mut Reporter, me: usize, s: &mut Scratch) {
    let q = s.chem_future.get(r.chem).copied().unwrap_or(0.0);
    let g = (q * r.factor) as i64;
    s.fx.push(Effect::SetColour(me, [0, g.clamp(0, 255) as u8, 0, 255]));
}

#[derive(Clone, Debug, PartialEq)]
pub struct BooleanReporter {
    pub state: String,
}

pub fn run_boolean_reporter(r: &mut BooleanReporter, me: usize, s: &mut Scratch) {
    let on = s
        .states
        .iter()
        .find(|x| x.name == r.state)
        .map(|x| x.active)
        .unwrap_or(false);
    s.fx.push(Effect::SetColour(
        me,
        if on {
            [180, 80, 0, 255]
        } else {
            [0, 80, 190, 255]
        },
    ));
}

/// `setAgent` hooks: create the states these behaviours expect.
pub fn install_states(kind: &Kind, a: &mut Agent, chems: &[crate::chemistry::ChemicalDef]) {
    let mut ensure = |name: &str, k: &str, active: bool| {
        if a.state(name).is_none() {
            a.states.push(State::new(name, k, 0.0, active));
        }
    };
    match kind {
        Kind::Gillespie(g) => {
            let k = if g.use_extracellular_chemicals {
                "chemical"
            } else {
                "state"
            };
            for c in chems {
                ensure(&c.name, k, true);
            }
            for n in &g.species {
                ensure(n, k, true);
            }
        }
        Kind::Ode(o) => {
            let k = if o.use_extracellular_chemicals {
                "chemical"
            } else {
                "state"
            };
            for n in &o.species {
                ensure(n, k, true);
            }
        }
        Kind::BooleanGrn(g) => {
            for n in &g.nodes {
                if a.state(n).is_none() {
                    a.states.push(State::flag(n, true));
                }
            }
        }
        _ => {}
    }
}

pub fn from_json(t: &str, j: &Json, w: &World) -> Result<Kind, String> {
    Ok(match t {
        "gillespie" => {
            let mut species: Vec<String> = w.chemicals.iter().map(|c| c.name.clone()).collect();
            let mut raw = Vec::new();
            for r in j.arr("reactions") {
                let re = parse_side(r.s("reactants", ""))?;
                let pr = parse_side(r.s("products", ""))?;
                for (n, _) in re.iter().chain(pr.iter()) {
                    if !species.contains(n) {
                        species.push(n.clone());
                    }
                }
                raw.push((
                    r.s("id", "").to_string(),
                    r.f("rate", 0.1),
                    r.b("active", true),
                    re,
                    pr,
                ));
            }
            let slot = |n: &str| species.iter().position(|x| x == n).unwrap();
            let reactions = raw
                .into_iter()
                .map(|(id, rate, active, re, pr)| Reaction {
                    id,
                    rate,
                    active,
                    reactants: re.iter().map(|(n, k)| (slot(n), *k)).collect(),
                    products: pr.iter().map(|(n, k)| (slot(n), *k)).collect(),
                })
                .collect();
            Kind::Gillespie(Box::new(Gillespie {
                species,
                reactions,
                use_extracellular_chemicals: j.b("use_extracellular_chemicals", true),
            }))
        }
        "differential_equations" | "ode_grn" => {
            // `ode_grn` (`DifferentialGRNSimple`) is an abstract base in Java
            // whose derivative is all zeros; it loads as an empty system.
            let species: Vec<String> = j
                .s("species_list", "")
                .split(',')
                .map(|x| x.replace(' ', ""))
                .filter(|x| !x.is_empty())
                .collect();
            let mut params = Vec::new();
            for p in j
                .s("parameters", "")
                .split(',')
                .map(str::trim)
                .filter(|p| !p.is_empty())
            {
                let (k, v) = p
                    .split_once('=')
                    .ok_or_else(|| format!("parameter '{p}' needs 'name = value'"))?;
                params.push((
                    k.replace(' ', ""),
                    v.trim()
                        .parse::<f64>()
                        .map_err(|_| format!("bad parameter value in '{p}'"))?,
                ));
            }
            let mut equations: Vec<Option<Expr>> = vec![None; species.len()];
            let eqs: Vec<&Json> = j.arr("equations").iter().collect();
            for e in eqs {
                let target = e.s("id", e.s("species", ""));
                let Some(i) = species.iter().position(|s| s == target) else {
                    return Err(format!(
                        "equation for '{target}', which is not in species_list"
                    ));
                };
                let src = e.s("equation", "0");
                let ex = Expr::compile(src, |name| {
                    species.iter().position(|s| s == name).or_else(|| {
                        params
                            .iter()
                            .position(|p| p.0 == name)
                            .map(|k| species.len() + k)
                    })
                })
                .map_err(|err| format!("equation d{target}/dt: {err}"))?;
                equations[i] = Some(ex);
            }
            Kind::Ode(Box::new(Ode {
                species,
                equations,
                params,
                use_extracellular_chemicals: j.b("use_extracellular_chemicals", true),
            }))
        }
        "boolean_grn" => {
            let net = j.get("network").unwrap_or(j);
            let mut nodes: Vec<String> = Vec::new();
            let mut state: Vec<bool> = Vec::new();
            for n in net.arr("nodes") {
                nodes.push(n.s("state_id", n.s("id", "")).to_string());
                state.push(n.b("state", true));
            }
            let idx = |name: &str, nodes: &mut Vec<String>, state: &mut Vec<bool>| -> usize {
                match nodes.iter().position(|x| x == name) {
                    Some(i) => i,
                    None => {
                        nodes.push(name.to_string());
                        state.push(true);
                        nodes.len() - 1
                    }
                }
            };
            let mut edges = Vec::new();
            for e in net.arr("edges") {
                let a = idx(e.s("state_a", ""), &mut nodes, &mut state);
                let b = idx(e.s("state_b", ""), &mut nodes, &mut state);
                let op = match e.s("operator", "AND").to_ascii_uppercase().as_str() {
                    "OR" => b'|',
                    "XOR" => b'^',
                    _ => b'&',
                };
                edges.push((
                    a,
                    b,
                    e.s("transition", "ACTIVATES")
                        .eq_ignore_ascii_case("INHIBITS"),
                    op,
                ));
            }
            let mut inputs = vec![Vec::new(); nodes.len()];
            for (a, b, inhibits, op) in edges {
                inputs[b].push(Edge {
                    from: a,
                    inhibits,
                    op,
                });
            }
            Kind::BooleanGrn(Box::new(BooleanGrn {
                update_period: j.f("update_period", 0.0),
                last_update: 0.0,
                nodes,
                state,
                inputs,
            }))
        }
        "reporter" => Kind::Reporter(Box::new(Reporter {
            chem: crate::spec::chem(w, j.s("chemical_id", j.s("chemical", "")))?,
            factor: j.f("factor", 1.0),
        })),
        "boolean_reporter" => Kind::BooleanReporter(Box::new(BooleanReporter {
            state: j.s("state_id", "").to_string(),
        })),
        other => return Err(format!("unknown behaviour type '{other}'")),
    })
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn stoichiometry_parsing() {
        assert_eq!(
            parse_side("2(A) + B").unwrap(),
            vec![("A".into(), 2.0), ("B".into(), 1.0)]
        );
        assert!(parse_side("").unwrap().is_empty());
    }

    #[test]
    fn boolean_fold_matches_java_semantics() {
        // C = A AND !B
        let mut g = BooleanGrn {
            update_period: 0.0,
            last_update: 0.0,
            nodes: vec!["A".into(), "B".into(), "C".into()],
            state: vec![true, false, false],
            inputs: vec![
                vec![],
                vec![],
                vec![
                    Edge {
                        from: 0,
                        inhibits: false,
                        op: b'&',
                    },
                    Edge {
                        from: 1,
                        inhibits: true,
                        op: b'&',
                    },
                ],
            ],
        };
        g.tick();
        assert_eq!(g.state, vec![true, false, true]);
        g.state[1] = true;
        g.tick();
        assert!(!g.state[2]);
    }
}
