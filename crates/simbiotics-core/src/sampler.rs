//! Port of `library.exporters.sampler.Sampler` with the samples Figure 9
//! uses (`WorldTime`, `ExecutionTime`) plus population.
//!
//! Java `new Sampler(60)` takes a row every 60 s of *simulated* time; each
//! row records the world time and the wall-clock time since the simulation
//! started. Plotting one against the other is exactly Figure 9.

use crate::world::World;

#[derive(Clone, Debug, Default)]
pub struct Sample {
    /// `WorldTime` (s of simulated time).
    pub world_time: f64,
    /// `ExecutionTime` (ns of wall-clock time inside `World::step`).
    pub execution_ns: u128,
    pub population: usize,
    pub steps: u64,
}

#[derive(Clone, Debug)]
pub struct Sampler {
    pub period: f64,
    last: f64,
    pub rows: Vec<Sample>,
}

impl Sampler {
    pub fn new(period: f64) -> Self {
        Sampler {
            period,
            last: f64::NEG_INFINITY,
            rows: Vec::new(),
        }
    }

    /// Take a row if `period` simulated seconds have passed since the last.
    pub fn maybe_sample(&mut self, w: &World) -> bool {
        if w.time + 1e-9 < self.last + self.period {
            return false;
        }
        self.last = w.time;
        self.rows.push(Sample {
            world_time: w.time,
            execution_ns: w.exec_ns,
            population: w.population(),
            steps: w.step_count,
        });
        true
    }

    pub fn to_csv(&self) -> String {
        let mut s = String::from("world_time_s,execution_time_s,population,steps\n");
        for r in &self.rows {
            s.push_str(&format!(
                "{},{},{},{}\n",
                r.world_time,
                r.execution_ns as f64 * 1e-9,
                r.population,
                r.steps
            ));
        }
        s
    }
}
