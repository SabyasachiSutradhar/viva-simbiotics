//! Load a model (spec JSON or a Simbiotics GUI model such as
//! `examples/models/1_aggregation.json`) and run it.
//!
//! `cargo run --release --example run_model -- <model.json> [seconds] [threads] [output_dir]`
use simbiotics_core::spec::world_from_json;

fn main() {
    let args: Vec<String> = std::env::args().collect();
    if args.len() < 2 {
        eprintln!("usage: run_model <model.json> [seconds] [threads] [output_dir]");
        std::process::exit(2);
    }
    let text = std::fs::read_to_string(&args[1]).expect("read model");
    let mut w = match world_from_json(&text) {
        Ok(w) => w,
        Err(e) => {
            eprintln!("{}: {e}", args[1]);
            std::process::exit(1);
        }
    };
    let secs: f64 = args.get(2).and_then(|s| s.parse().ok()).unwrap_or(1.0);
    if let Some(t) = args.get(3).and_then(|s| s.parse().ok()) {
        w.threads = t;
    }
    if let Some(d) = args.get(4) {
        w.output_dir = Some(d.into());
    }
    let t0 = std::time::Instant::now();
    w.run_until(secs);
    w.export_all();
    println!(
        "{}: t={:.2}s steps={} cells={} agents={} bonds={} chemicals={} wall={:.2}s",
        args[1],
        w.time,
        w.step_count,
        w.population(),
        w.agent_count(),
        w.bonds.len(),
        w.chemicals.len(),
        t0.elapsed().as_secs_f64()
    );
}
