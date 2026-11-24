"""Run the 21 Figure 9 stress-test models with the Rust engine.

Each model (`BETA_both_x{X}_c{C}`) runs for a fixed wall-clock budget on a
fixed number of threads (2, matching "two cores of a single node" in the
paper), sampling world time vs execution time. Output: one CSV per model in
data/ plus data/summary.json.

Usage (from the repo root, after `cargo build --release --examples -p simbiotics-core`):
    python workspace/studies/fig9-stress-test/run_sweep.py --budget 90 --threads 2
"""
from __future__ import annotations

import argparse
import json
import pathlib
import subprocess
import time

HERE = pathlib.Path(__file__).resolve().parent
ROOT = HERE.parents[2]

# (panel, X um, C cells) - copied from library/models/stresstests/beta/both/
MODELS = [
    ("a", 2500, 3907), ("a", 3750, 13186), ("a", 5000, 31250), ("a", 6250, 61035),
    ("a", 7500, 74074), ("a", 8750, 117627), ("a", 10000, 250000),
    ("b", 2500, 7813), ("b", 3750, 26372), ("b", 5000, 62500), ("b", 6250, 122070),
    ("b", 7500, 148148), ("b", 8750, 235254), ("b", 10000, 500000),
    ("c", 2500, 15625), ("c", 3750, 52744), ("c", 5000, 125000), ("c", 6250, 244140),
    ("c", 7500, 296296), ("c", 8750, 470508), ("c", 10000, 1000000),
]


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--budget", type=float, default=90.0, help="wall seconds per model")
    ap.add_argument("--threads", type=int, default=2)
    ap.add_argument("--period", type=float, default=6.0, help="sample period, simulated s")
    ap.add_argument("--binary", default=None, help="path to the stress_test example binary")
    ap.add_argument("--only", default=None, help="comma list of panels to run, e.g. a,c")
    args = ap.parse_args()

    binary = args.binary or str(ROOT / "target" / "release" / "examples" / "stress_test")
    out = HERE / "data"
    out.mkdir(exist_ok=True)
    summary_path = out / "summary.json"
    summary = json.loads(summary_path.read_text()) if summary_path.exists() else {}

    panels = set(args.only.split(",")) if args.only else {"a", "b", "c"}
    for panel, x, c in MODELS:
        if panel not in panels:
            continue
        csv = out / f"x{x}_c{c}.csv"
        t0 = time.time()
        res = subprocess.run(
            [binary, str(x), str(c), str(args.budget), str(args.threads), str(args.period), str(csv)],
            capture_output=True, text=True, check=True,
        )
        line = res.stderr.strip().splitlines()[-1]
        print(f"[{panel}] {line}  ({time.time() - t0:.0f}s incl. setup)", flush=True)
        summary[f"x{x}_c{c}"] = {
            "panel": panel, "X_um": x, "cells": c,
            "density_per_mL": c / (x ** 3 * 1e-12),
            "budget_s": args.budget, "threads": args.threads, "log": line,
        }
        summary_path.write_text(json.dumps(summary, indent=2))


if __name__ == "__main__":
    main()
