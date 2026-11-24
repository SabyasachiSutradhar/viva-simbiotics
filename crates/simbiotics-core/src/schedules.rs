//! Schedules (`library.schedules.*`), run at the end of every `World.step`.
//!
//! * `export_periodically` (`ExportPeriodically`) - every `period` s, write
//!   every exporter (to `World::output_dir`, if set).
//! * `save_and_exit` (`SaveAndExit`) - every `period` s, if its conditions
//!   hold (world-level conditions such as `world_time`), export and stop:
//!   `World::finished` becomes true and `run_until` returns.
//! * `pipette_event` (`PipetteEvent`) - once `world_time >= time`, add
//!   `value` to the concentration (or quantity) at a point. Java's quantity
//!   branch adds the *concentration* there - reproduced.
//! * `temperature_sweep` (`TemperatureSweep`) - temperature += rate * dt.
//! * `camera_pan` / `camera_rotate` - visualisation, ignored.

use crate::json::Json;
use crate::triggers::Condition;
use crate::vec3::V3;
use crate::world::World;

#[derive(Clone, Debug)]
pub enum Schedule {
    ExportPeriodically {
        period: f64,
        last_run: f64,
    },
    SaveAndExit {
        period: f64,
        last_run: f64,
        conditions: Vec<Condition>,
    },
    Pipette {
        chem: usize,
        position: V3,
        time: f64,
        value: f64,
        is_concentration: bool,
        executed: bool,
    },
    TemperatureSweep {
        rate: f64,
    },
    Ignored(String),
}

/// World-level condition check (no particular cell): only the conditions
/// that do not need a cell make sense here.
fn world_condition(c: &Condition, w: &World) -> bool {
    match c {
        Condition::WorldTime { rel, time } => rel.test(w.time, *time),
        Condition::General { lhs, rel, rhs } => {
            let v = |o: &crate::triggers::Operand| match o {
                crate::triggers::Operand::Property(p) if p == "time" || p == "world_time" => w.time,
                crate::triggers::Operand::Value(x) => *x,
                _ => f64::NAN,
            };
            rel.test(v(lhs), v(rhs))
        }
        _ => false,
    }
}

impl Schedule {
    pub fn from_json(j: &Json, w: &World) -> Result<Schedule, String> {
        let t = j.s("type", j.s("schedule_type", ""));
        Ok(match t {
            "export_periodically" => Schedule::ExportPeriodically {
                period: j.f("period", 1.0),
                last_run: 0.0,
            },
            "save_and_exit" => Schedule::SaveAndExit {
                period: j.f("period", 1.0),
                last_run: 0.0,
                conditions: crate::triggers::resolve_conditions(j.s("conditions", ""), w)?,
            },
            "pipette_event" => Schedule::Pipette {
                chem: crate::spec::chem(w, j.s("chemical_id", ""))?,
                position: [
                    j.f("position_x", 0.0),
                    j.f("position_y", 0.0),
                    j.f("position_z", 0.0),
                ],
                time: j.f("time", 0.0),
                value: j.f("value", 0.0),
                is_concentration: j.b("is_concentration", true),
                executed: false,
            },
            "temperature_sweep" => Schedule::TemperatureSweep {
                rate: j.f("rate", 0.0),
            },
            "camera_pan" | "camera_rotate" | "save_periodically" => {
                Schedule::Ignored(t.to_string())
            }
            other => return Err(format!("unknown schedule type '{other}'")),
        })
    }

    pub fn run(&mut self, w: &mut World) {
        match self {
            Schedule::ExportPeriodically { period, last_run } => {
                if w.time < *last_run + *period {
                    return;
                }
                *last_run = w.time;
                w.export_all();
            }
            Schedule::SaveAndExit {
                period,
                last_run,
                conditions,
            } => {
                if w.time < *last_run + *period {
                    return;
                }
                *last_run = w.time;
                if conditions.iter().all(|c| world_condition(c, w)) {
                    w.export_all();
                    w.finished = true;
                }
            }
            Schedule::Pipette {
                chem,
                position,
                time,
                value,
                is_concentration,
                executed,
            } => {
                if w.time >= *time && !*executed {
                    *executed = true;
                    let c = w.extracellular_concentration(*chem, *position);
                    if *is_concentration {
                        w.set_extracellular_concentration(*chem, Some(*position), *value + c);
                    } else {
                        w.set_extracellular_quantity(*chem, Some(*position), *value + c);
                    }
                }
            }
            Schedule::TemperatureSweep { rate } => w.temperature += *rate * w.dt(),
            Schedule::Ignored(_) => {}
        }
    }
}
