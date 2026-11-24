//! Motility behaviours (`library.behaviour.motility.*`).
//!
//! * [`RunTumble`] - two-state motor: RUNNING pushes the cell with
//!   `run_force` along its current direction; TUMBLING picks a new random
//!   direction each step. RUN -> TUMBLE with probability `p_end_run * dt`,
//!   TUMBLE -> RUN with `p_end_tumble * dt`.
//! * [`Chemotaxis`] - biased run and tumble: the cell compares the
//!   concentration it senses now with the remembered one; when it is
//!   descending it tumbles at `p_tumble_if_descending`, when ascending at a
//!   lower rate (`pTumbling`/`pTumblingSigmoidal`). Java's memory counter
//!   resets itself inside `rememberConcentrations`, so the memory is in
//!   effect refreshed every step - reproduced.
//! * [`RandomWalk`] - an extra uniform random force `+-c/sqrt(dt)` per axis.

use crate::behaviour::Kind;
use crate::chemistry::Field;
use crate::json::Json;
use crate::rng::Rng;
use crate::vec3::{self, V3};
use crate::world::{Ctx, Effect, Scratch, World};

#[derive(Clone, Debug, PartialEq)]
pub struct RunTumble {
    pub p_end_run: f64,
    pub p_end_tumble: f64,
    pub run_force: f64,
    pub running: bool,
    pub direction: V3,
}

impl RunTumble {
    pub fn needs_neighbours(&self) -> bool {
        false
    }
}

pub fn run_run_tumble(r: &mut RunTumble, me: usize, ctx: &Ctx, s: &mut Scratch, rng: &mut Rng) {
    let dt = ctx.dt;
    if r.running {
        if rng.next_f64() < r.p_end_run * dt {
            r.running = false;
        }
    } else if rng.next_f64() < r.p_end_tumble * dt {
        r.running = true;
    }
    // apply()
    if r.running {
        let node = ctx.agents[me].parent();
        s.fx.push(Effect::Push {
            node,
            force: vec3::scale(r.run_force, r.direction),
            pressure: false,
        });
    } else {
        r.direction = rng.random_unit_vector();
    }
}

#[derive(Clone, Debug, PartialEq)]
pub struct Chemotaxis {
    pub chem: usize,
    pub memory_duration: f64,
    pub run_force: f64,
    pub p_tumble_if_ascending: f64,
    pub p_tumble_if_descending: f64,
    pub p_tumble_pivot: f64,
    pub interpolated: bool,
    pub sigmoidal: bool,
    /// [now, previous] sensed concentration.
    pub memory: [f64; 2],
}

impl Chemotaxis {
    fn p_tumbling(&self, dt: f64, rng: &mut Rng) -> f64 {
        if self.sigmoidal {
            let d = self.memory[0] - self.memory[1];
            return 100.0 - 100.0 / (1.0 + (-20000.0 * d).exp());
        }
        let ratio = self.memory[0] / self.memory[1];
        if 1.0 > ratio {
            return self.p_tumble_if_descending;
        }
        let p = self.p_tumble_pivot * dt;
        if p / ratio > rng.next_f64() {
            return p / ratio;
        }
        self.p_tumble_if_ascending
    }
}

pub fn run_chemotaxis(
    c: &mut Chemotaxis,
    me: usize,
    ctx: &Ctx,
    s: &mut Scratch,
    field: &mut Option<Field>,
    rng: &mut Rng,
) {
    let node = ctx.agents[me].parent();
    let pos = ctx.nodes[node].body.position;
    // rememberConcentrations (every step, see module docs)
    c.memory[1] = c.memory[0];
    c.memory[0] = match field.as_ref() {
        Some(f) if c.interpolated => f.sheppard_concentration(c.chem, pos),
        Some(f) => f.concentration_at(c.chem, pos),
        None => 0.0,
    };
    let p = c.p_tumbling(ctx.dt, rng);
    if rng.next_f64() < p * ctx.dt {
        s.fx.push(Effect::SetDirection {
            agent: me,
            direction: rng.random_unit_vector(),
        });
    } else {
        let dir = ctx.nodes[node].direction;
        s.fx.push(Effect::Push {
            node,
            force: vec3::scale(c.run_force, dir),
            pressure: false,
        });
    }
}

#[derive(Clone, Debug, PartialEq)]
pub struct RandomWalk {
    pub random_constant: f64,
}

pub fn run_random_walk(r: &mut RandomWalk, me: usize, ctx: &Ctx, s: &mut Scratch, rng: &mut Rng) {
    let node = ctx.agents[me].parent();
    let f = rng.random_noise3(r.random_constant / ctx.dt.sqrt());
    s.fx.push(Effect::Push {
        node,
        force: f,
        pressure: false,
    });
}

pub fn from_json(t: &str, j: &Json, w: &World) -> Result<Kind, String> {
    Ok(match t {
        "run_tumble" => Kind::RunTumble(Box::new(RunTumble {
            p_end_run: j.f(
                "p_end_run",
                w.constants.try_get("P_END_RUN").unwrap_or(0.25),
            ),
            p_end_tumble: j.f(
                "p_end_tumble",
                w.constants.try_get("P_END_TUMBLE").unwrap_or(0.35),
            ),
            run_force: j.f(
                "run_force",
                w.constants
                    .try_get("FLAGELLAR_FORCE_CONSTANT")
                    .unwrap_or(5.0),
            ),
            running: false,
            direction: [1.0, 0.0, 0.0],
        })),
        "chemotaxis" => {
            let asc = j.f("p_tumble_if_ascending", 10.0);
            let desc = j.f("p_tumble_if_descending", 85.0);
            Kind::Chemotaxis(Box::new(Chemotaxis {
                chem: crate::spec::chem(w, j.s("chemical_id", j.s("chemical", "")))?,
                memory_duration: j.f("memory_duration", 5.0),
                run_force: j.f("run_force", 10.0),
                p_tumble_if_ascending: asc,
                p_tumble_if_descending: desc,
                p_tumble_pivot: j.f("p_tumble_pivot", asc + (desc - asc).abs() / 2.0),
                interpolated: j.b("interpolated", false),
                sigmoidal: j.s("function", "NORMAL").eq_ignore_ascii_case("SIGMOIDAL"),
                memory: [0.0; 2],
            }))
        }
        _ => Kind::RandomWalk(Box::new(RandomWalk {
            random_constant: j.f("random_constant", j.f("constant", 1.0)),
        })),
    })
}
