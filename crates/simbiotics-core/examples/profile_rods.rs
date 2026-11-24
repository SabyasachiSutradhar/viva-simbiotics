//! Times parts of the Figure 10 rod model (performance aid).
use simbiotics_core::models::fig10_rods;
use std::time::Instant;
fn main() {
    let a: Vec<String> = std::env::args().collect();
    let n: usize = a.get(1).map(|s| s.parse().unwrap()).unwrap_or(100000);
    let mut w = fig10_rods(1000.0, n, 1);
    w.threads = 2;
    for _ in 0..3 {
        w.step();
    }
    let t = Instant::now();
    let r0 = w.grid_rebuilds;
    for _ in 0..50 {
        w.step();
    }
    eprintln!(
        "50 steps {:.3}s rebuilds {} pair_checks {}",
        t.elapsed().as_secs_f64(),
        w.grid_rebuilds - r0,
        w.last_pair_checks
    );
}
