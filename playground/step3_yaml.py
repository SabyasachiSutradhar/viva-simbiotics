import os, pathlib, sys
import yaml
import process_bigraph as pb
from viva_simbiotics.core import build_core

ROOT = pathlib.Path(__file__).resolve().parents[1]
os.chdir(ROOT)                      # model_file paths in the YAML are relative to the repo
name = sys.argv[1] if len(sys.argv) > 1 else "colony_growth"
updates = int(sys.argv[2]) if len(sys.argv) > 2 else 10
doc = yaml.safe_load((ROOT / "viva_simbiotics/composites" / f"{name}.composite.yaml").read_text())
print(doc["description"])

sim = pb.Composite({"state": doc["state"]}, core=build_core())
interval = doc["state"]["simbiotics"]["interval"]
for _ in range(updates):
    sim.run(interval)
    s = sim.state["stores"]
    print(f"t = {s['time']:7.1f} s  cells = {s['population']:6.0f}  bonds = {s['bonds']:6.0f}  "
          f"speed = {s['mean_speed']:.3f}  chemicals = {s['chemicals']}")
