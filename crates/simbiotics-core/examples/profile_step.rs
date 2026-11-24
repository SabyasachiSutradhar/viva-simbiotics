//! Times individual steps of a large stress-test world (performance aid).
//!   cargo run --release --example profile_step -- <X_um> <cells> [threads]
use simbiotics_core::models::stress_test;
use std::time::Instant;

fn main() {
    let a: Vec<String> = std::env::args().collect();
    let x: f64 = a[1].parse().unwrap();
    let c: usize = a[2].parse().unwrap();
    let threads: usize = a.get(3).map(|s| s.parse().unwrap()).unwrap_or(2);
    let t = Instant::now();
    let mut w = stress_test(x, c, 1);
    w.threads = threads;
    eprintln!("setup {:.2}s", t.elapsed().as_secs_f64());
    for _ in 0..8 {
        let t = Instant::now();
        let r0 = w.grid_rebuilds;
        w.step();
        eprintln!(
            "step {:.3}s rebuilt={} pair_checks={}",
            t.elapsed().as_secs_f64(),
            w.grid_rebuilds - r0,
            w.last_pair_checks
        );
    }
}
