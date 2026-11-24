"""Run the Figure 10 stress test: 100 000 spheres vs 100 000 rods.

Both suspensions use the Java model `StressTest_Planktonic100thouCapsules`
settings (1000 um box, TIME_STEP 0.1, Brownian 1.2, friction 2, spawn
margin 10, spacing 3); the rods are two 0.5 um spheres 3 um apart joined by
a spine and collide with `collisions_extended`, the spheres use ordinary
collisions. Each runs for a wall-clock budget on 2 threads, sampling world
time vs execution time.

Usage (after `cargo build --release --examples -p simbiotics-core`):
    python workspace/studies/fig10-spheres-vs-rods/run_fig10.py --budget 600
"""
from __future__ import annotations

import argparse
import json
import pathlib
import subprocess

HERE = pathlib.Path(__file__).resolve().parent
ROOT = HERE.parents[2]


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--budget", type=float, default=600.0)
    ap.add_argument("--threads", type=int, default=2)
    ap.add_argument("--cells", type=int, default=100000)
    ap.add_argument("--x", type=float, default=1000.0)
    ap.add_argument("--period", type=float, default=10.0)
    ap.add_argument("--binary", default=str(ROOT / "target" / "release" / "examples" / "stress_test"))
    args = ap.parse_args()
    out = HERE / "data"
    out.mkdir(exist_ok=True)
    summary = {}
    for kind in ("spheres", "rods"):
        csv = out / f"{kind}.csv"
        res = subprocess.run(
            [args.binary, str(args.x), str(args.cells), str(args.budget), str(args.threads), str(args.period), str(csv), f"fig10_{kind}"],
            capture_output=True, text=True, check=True,
        )
        line = res.stderr.strip().splitlines()[-1]
        print(f"[{kind}] {line}", flush=True)
        summary[kind] = {"X_um": args.x, "cells": args.cells, "budget_s": args.budget, "threads": args.threads, "log": line}
    (out / "summary.json").write_text(json.dumps(summary, indent=2))


if __name__ == "__main__":
    main()
