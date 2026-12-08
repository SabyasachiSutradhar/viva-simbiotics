"""Run every validation in the suite and print one line per validation.

Each validation is a self-contained script (code/run_*.py) that rebuilds its
composite, writes data/*.csv and figures/*.svg, and prints its checks. This
driver runs them one after another (or only those whose folder name matches
the arguments) and summarises the PASS/FAIL count each printed.

    PYTHONPATH=$PWD python Validation/run_all.py            # everything
    PYTHONPATH=$PWD python Validation/run_all.py A05 B01    # a selection
    PYTHONPATH=$PWD python Validation/run_all.py --list
    PYTHONPATH=$PWD python Validation/run_all.py --mode updated F   # one mode
    PYTHONPATH=$PWD python Validation/run_all.py --mode both        # both modes

Each run script declares `MODES = (...)`; a case is skipped in a mode it does
not declare. The default mode is base.

The A and B validations take minutes each (A05 about 30 min); the F ones
seconds.
"""
from __future__ import annotations

import os
import pathlib
import re
import subprocess
import sys
import time

HERE = pathlib.Path(__file__).resolve().parent
ROOT = HERE.parent
GROUPS = ["A_core", "B_rods_death", "F_forces", "U_updated", "C_paper"]


def scripts():
    out = []
    for g in GROUPS:
        if not (HERE / g).is_dir():
            continue
        for d in sorted((HERE / g).iterdir()):
            if d.is_dir():
                out.extend((d.name, s) for s in sorted((d / "code").glob("run_*.py")))
    return out


def declared_modes(script):
    m = re.search(r"^MODES\s*=\s*\(([^)]*)\)", script.read_text(), re.M)
    return re.findall(r"[\"'](\w+)[\"']", m.group(1)) if m else ["base"]


def main(argv):
    argv = list(argv)
    mode = "base"
    if "--mode" in argv:
        i = argv.index("--mode")
        mode = argv[i + 1]
        del argv[i:i + 2]
    modes = ["base", "updated"] if mode == "both" else [mode]
    todo = scripts()
    if "--list" in argv:
        for name, s in todo:
            print(f"{name:32s} {','.join(declared_modes(s)):14s} {s.relative_to(ROOT)}")
        return 0
    if argv:
        todo = [(n, s) for n, s in todo if any(a in n for a in argv)]
    todo = [(n, s, m) for m in modes for n, s in todo if m in declared_modes(s)]
    failed = 0
    for name, s, m in todo:
        env = dict(os.environ, VALIDATION_MODE=m,
                   PYTHONPATH=str(ROOT) + os.pathsep + os.environ.get("PYTHONPATH", ""))
        t0 = time.time()
        r = subprocess.run([sys.executable, str(s)], cwd=ROOT, env=env, capture_output=True, text=True)
        log = r.stdout + r.stderr
        n_pass = len(re.findall(r"\bPASS\b", r.stdout))
        n_fail = len(re.findall(r"\bFAIL\b", r.stdout))
        ok = r.returncode == 0 and n_fail == 0
        failed += not ok
        print(f"{name:32s} {m:8s} {'ok  ' if ok else 'FAIL'} {n_pass:3d} pass {n_fail:3d} fail  "
              f"{time.time() - t0:7.0f} s")
        if not ok:
            print("\n".join("    " + line for line in log.strip().splitlines()[-15:]))
    print(f"\n{len(todo) - failed}/{len(todo)} validations ok")
    return 1 if failed else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
