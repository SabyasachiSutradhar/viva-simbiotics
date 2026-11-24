//! Figure 9 stress test runner.
//!
//! Runs one `BETA_both_x{X}_c{C}` model for a wall-clock budget and writes
//! the Sampler rows (every 60 s of simulated time, as in the Java model) to
//! CSV: world_time_s, execution_time_s, population, steps.
//!
//!   cargo run --release --example stress_test -- <X_um> <cells> <wall_seconds> <threads> [sample_period_s] [out.csv] [model]
//!
//! `model` is `fig9` (default, `BETA_both`), `fig10_spheres` or `fig10_rods`.
//!
//! `sample_period_s` defaults to 60 (the Java `new Sampler(60)`); short
//! benchmark runs use a finer period so curves have enough points.

use std::time::Instant;

use simbiotics_core::models::{fig10_rods, fig10_spheres, stress_test};
use simbiotics_core::Sampler;

fn main() {
    let args: Vec<String> = std::env::args().collect();
    if args.len() < 5 {
        eprintln!("usage: stress_test <X_um> <cells> <wall_seconds> <threads> [sample_period_s] [out.csv]");
        std::process::exit(2);
    }
    let x: f64 = args[1].parse().expect("X");
    let cells: usize = args[2].parse().expect("cells");
    let budget: f64 = args[3].parse().expect("wall seconds");
    let threads: usize = args[4].parse().expect("threads");

    let t_setup = Instant::now();
    let mut w = match args.get(7).map(String::as_str).unwrap_or("fig9") {
        "fig10_rods" => fig10_rods(x, cells, 1),
        "fig10_spheres" => fig10_spheres(x, cells, 1),
        _ => stress_test(x, cells, 1),
    };
    w.threads = threads;
    // port-only tuning knob (results do not depend on it): Verlet skin
    if let Some(skin) = std::env::var("PORT_NEIGHBOUR_SKIN").ok().and_then(|s| s.parse::<f64>().ok()) {
        w.define_constant("PORT_NEIGHBOUR_SKIN", skin);
    }
    let setup_s = t_setup.elapsed().as_secs_f64();

    let period: f64 = args
        .get(5)
        .map(|s| s.parse().expect("period"))
        .unwrap_or(60.0);
    let mut sampler = Sampler::new(period);
    sampler.maybe_sample(&w);
    while (w.exec_ns as f64) * 1e-9 < budget {
        w.step();
        sampler.maybe_sample(&w);
    }
    let exec = w.exec_ns as f64 * 1e-9;
    eprintln!(
        "X={x} C={cells} threads={threads}: setup {setup_s:.2}s, {} steps, simulated {:.1} s ({:.3} h) in {:.2} s wall; {:.3e} cell-steps/s; density {:.3e}/mL; pair checks last step {}",
        w.step_count,
        w.time,
        w.time / 3600.0,
        exec,
        (w.step_count as f64 * cells as f64) / exec,
        w.density_per_ml(),
        w.last_pair_checks
    );
    // Always record the final state too.
    if sampler.rows.last().map(|r| r.steps) != Some(w.step_count) {
        sampler.rows.push(simbiotics_core::sampler::Sample {
            world_time: w.time,
            execution_ns: w.exec_ns,
            population: w.population(),
            steps: w.step_count,
        });
    }
    if let Some(path) = args.get(6) {
        std::fs::write(path, sampler.to_csv()).expect("write csv");
    }
}
