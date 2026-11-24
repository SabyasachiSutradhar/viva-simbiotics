# Simbiotics in Vivarium: a hands-on guide

Oct 29, 2026 · Sabyasachi Sutradhar

## Before you start

This guide takes you from a single Python call to a full investigation with charts, in nine steps of about 15 minutes each, ending with a recreation of the paper's Figure 8f. Every code block was run against this repo; copy them as they are.

Each session, open a terminal and run:

```bash
cd ~/Projects/AgmonLab/viva-simbiotics
source .venv/bin/activate
maturin develop --release -m crates/simbiotics-py/Cargo.toml   # once, to pick up the 29 Oct engine update
python -m pytest -q        # should print: 26 passed
```

Every script in this guide is already in the repo's `playground/` folder, so you can run them straight away or retype them to learn. Work from there:

```bash
mkdir -p playground && cd playground
```

Run every script below from `playground/` with `python <file>.py`. The model files are referred to by paths relative to the repo, so the scripts start with `ROOT = pathlib.Path(__file__).resolve().parents[1]`.

| Folder | What lives there |
| --- | --- |
| `crates/simbiotics-core` | The Rust engine; `tests/data/models/` holds 28 Simbiotics 1.1 example models |
| `viva_simbiotics/` | Python: `schema.py` (model loading), `processes/`, `composites/` (YAML), `core.py` |
| `workspace/studies/` | One folder per study: scripts, data, charts, `study.yaml` |
| `workspace/investigations/` | Groups studies around a question (`investigation.yaml`) |
| `docs/` | `SPEC.md` (model format), `TUTORIAL.md` (how the port was built), `ROADMAP.md` |

## Vivarium in five minutes

Vivarium (the `process-bigraph` library) runs models built from independent **processes** that only exchange data through shared **stores**. Simbiotics becomes one process; anything else you write plugs in beside it. Five terms cover it:

| Term | Meaning | In this repo |
| --- | --- | --- |
| Process | A class with `inputs()`, `outputs()` and `update(state, interval)` | `SimbioticsProcess`, `MixingController` |
| Port | A typed input or output of a process | `force_parameters`, `mean_speed`, `time`, ... |
| Store | A named value in the shared state tree | `state["stores"]["mean_speed"]` |
| Composite | Processes + stores + the wiring between them; runs with `.run(T)` | `viva_simbiotics/composites/*.yaml` |
| Core | The registry that maps `local:Name` addresses to classes | `build_core()` in `core.py` |

![The Step 4 composite: two processes that share two stores](guide/vivarium_composite.png)

Each process updates on its own `interval`; the engine applies what it returns to the stores, and the next process reads the new values. The Rust engine sits inside `SimbioticsProcess` and never sees Vivarium. Steps 1 and 2 show those two layers one at a time.

## Step 1: Run a model directly with World

The Rust `World` is the engine itself; Vivarium is not involved yet. You describe a model as a dict, build a world from it, advance time and read results back.

Save as `playground/step1_world.py`:

```python
from viva_simbiotics.schema import load_world

spec = {
    "domain": {"size": [100.0, 100.0, 100.0]},          # um, centred on the origin
    "constants": {"TIME_STEP": 0.1, "SPACE_BETWEEN_CELLS": 0.5},
    "forces": [
        {"type": "collisions"},
        {"type": "brownian", "constant": 2.4},
        {"type": "friction", "constant": 2.0},
    ],
    "species": [{"name": "species_a", "diameter": 1.0}],
    "populations": [{"species": "species_a", "count": 2000}],
    "seed": 1,
    "threads": 2,
}

world = load_world(spec)
print("cells:", world.population(), " dt:", world.dt(), "s")

for _ in range(5):
    world.run_until(world.time() + 60.0)          # advance one simulated minute
    print(f"t = {world.time():6.1f} s   mean speed = {world.mean_speed():.3f} um/s   "
          f"wall = {world.execution_seconds():.2f} s")

xyz = world.positions()                           # list of (x, y, z) per cell
print("first cell at", [round(v, 2) for v in xyz[0]])
```

Expected output (timings vary with your machine):

```text
cells: 2000  dt: 0.1 s
t =   60.0 s   mean speed = 2.083 um/s   wall = 0.59 s
...
t =  300.0 s   mean speed = 2.115 um/s   wall = 2.57 s
```

What to notice:

- `run_until(t)` takes many internal steps of `TIME_STEP` (here 600 steps per minute).
- The same `seed` gives the same result on every run and thread count.
- Try it: set the Brownian constant to `0.0` and the mean speed collapses to near zero. Raise `count` to 200000 to feel the cost per step.

The main read-outs, all returning plain Python numbers or lists:

| Read-out | Returns |
| --- | --- |
| `time()`, `population()`, `total_mass()`, `mean_speed()`, `bond_count()` | One number |
| `positions()`, `velocities()`, `radii()`, `cell_species()`, `cell_ids()` | One entry per cell, same order |
| `rod_ends()`, `bonds()`, `aggregate_sizes()` | Rod geometry, bond list, cluster sizes |
| `intracellular(chem)`, `states(name)` | Per-cell chemistry and gene states |
| `concentration_field(chem)`, `total_chemical(chem)` | Extracellular chemistry |
| `optical_density(dx, dy)`, `biofilm_height(dx, dz)`, `measure(device_id)` | Measurements |

## Step 2: Wrap it as a process and run a composite

Now the same engine runs inside Vivarium. A composite is a state tree: one node is the `SimbioticsProcess`, the other nodes are stores, and the process's ports are wired to stores by path.

Save as `playground/step2_composite.py`:

```python
import process_bigraph as pb
from viva_simbiotics.core import build_core
from viva_simbiotics.schema import stress_test_spec

OUTPUTS = ["time", "population", "total_mass", "mean_speed", "execution_time", "bonds",
           "chemicals", "agent_ids", "agent_species", "agent_positions", "agent_radii"]

state = {
    "simbiotics": {
        "_type": "process",
        "address": "local:SimbioticsProcess",
        "config": {"spec": stress_test_spec(200.0, 2000), "emit_agents": False},
        "inputs": {"force_parameters": ["stores", "force_parameters"],
                   "constants": ["stores", "constants"]},
        "outputs": {name: ["stores", name] for name in OUTPUTS},
        "interval": 30.0,                      # simulated seconds per update
    },
    "stores": {"force_parameters": {}, "constants": {}},
}

sim = pb.Composite({"state": state}, core=build_core())

history = []
for _ in range(10):
    sim.run(30.0)                              # one process update
    s = sim.state["stores"]
    history.append((s["time"], s["mean_speed"]))
    print(f"t = {s['time']:5.0f} s  population = {s['population']:.0f}  mean speed = {s['mean_speed']:.3f}")
```

Expected: ten lines from `t = 30 s` to `t = 300 s`, population 2000, mean speed about 2.1 um/s.

How the pieces map:

- `address: local:SimbioticsProcess` names the class; `build_core()` registers it, so always pass `core=build_core()`.
- `config` is read once, when the process is created: the model (`spec` or `model_file`), `emit_agents`, `output_dir`.
- `inputs` / `outputs` map each port to a store path. `["stores", "time"]` means `state["stores"]["time"]`.
- `interval` is how often Vivarium calls `update()`, in simulated seconds. Inside each call the engine still takes 0.1 s steps.
- `sim.run(T)` advances the whole composite by T; `sim.state` is the current tree.

`stress_test_spec(x, cells)` builds the Figure 9 model for any box size and cell count. `fig10_spec("rods")` does the same for Figure 10.

## Step 3: Run the ready-made YAML composites

The four composites in `viva_simbiotics/composites/` are the same state tree as Step 2, written as YAML so they can be shared and versioned. One runner script works for all of them.

Save as `playground/step3_yaml.py`:

```python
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
```

Run each one; the second argument is the number of updates:

| Command | Model | What you should see |
| --- | --- | --- |
| `python step3_yaml.py stress_test` | Figure 9 smallest model, 3,907 spheres | Population fixed, speed about 2.1 um/s |
| `python step3_yaml.py colony_growth 40` | 20 growing, dividing cells | 20 → 40 by 1,080 s, about 168 by 2,040 s |
| `python step3_yaml.py coaggregation` | Simbiotics 1.1 GUI model, loaded unchanged | Bonds climb past 1,400 in 10 s as cells stick |
| `python step3_yaml.py stress_test_controlled 20` | Two processes sharing a store | Speed drops to near zero between 600 and 1,200 s (Step 4) |

Open one YAML file beside its output. The `config` block is the model; `stores` lists every store with its starting value. Copy a file, change a number (a growth `rate`, a `count`, a force `constant`) and run it under the new name: that is the whole loop of model editing.

## Step 4: Write your own process and close a feedback loop

This is the step where Vivarium starts to pay off. You write a small process that reads one Simbiotics output (`mean_speed`) and writes one Simbiotics input (`force_parameters`). The two processes share stores and know nothing else about each other. The result is a controller that holds the cells' speed at a target.

Save as `playground/step4_feedback.py`:

```python
import process_bigraph as pb
from process_bigraph import Process
from viva_simbiotics.core import build_core
from viva_simbiotics.schema import stress_test_spec


class SpeedController(Process):
    """Reads the cells' mean speed and nudges the Brownian constant toward a target."""
    config_schema = {
        "target": {"_type": "float", "_default": 1.0},
        "gain": {"_type": "float", "_default": 0.5},
        "start": {"_type": "float", "_default": 2.4},
    }

    def initialize(self, config):
        self.brownian = config["start"]

    def inputs(self):
        return {"mean_speed": "float"}

    def outputs(self):
        return {"force_parameters": "overwrite[map[string,float]]"}

    def update(self, state, interval):
        error = self.config["target"] - state["mean_speed"]
        self.brownian = max(0.0, self.brownian + self.config["gain"] * error)
        return {"force_parameters": {"brownian": self.brownian}}


core = build_core()
core.register_link("SpeedController", SpeedController)

OUTPUTS = ["time", "population", "total_mass", "mean_speed", "execution_time", "bonds",
           "chemicals", "agent_ids", "agent_species", "agent_positions", "agent_radii"]
state = {
    "controller": {
        "_type": "process",
        "address": "local:SpeedController",
        "config": {"target": 1.0, "gain": 0.5},
        "inputs": {"mean_speed": ["stores", "mean_speed"]},
        "outputs": {"force_parameters": ["stores", "force_parameters"]},
        "interval": 10.0,
    },
    "simbiotics": {
        "_type": "process",
        "address": "local:SimbioticsProcess",
        "config": {"spec": stress_test_spec(200.0, 2000), "emit_agents": False},
        "inputs": {"force_parameters": ["stores", "force_parameters"],
                   "constants": ["stores", "constants"]},
        "outputs": {name: ["stores", name] for name in OUTPUTS},
        "interval": 10.0,
    },
    "stores": {"force_parameters": {}, "constants": {}, "mean_speed": 0.0},
}

sim = pb.Composite({"state": state}, core=core)
for _ in range(15):
    sim.run(10.0)
    s = sim.state["stores"]
    print(f"t = {s['time']:5.0f} s   brownian = {s['force_parameters'].get('brownian', 2.4):.2f}   "
          f"mean speed = {s['mean_speed']:.2f} um/s")
```

Expected: the speed starts near 2.1 um/s, overshoots below 1, then settles at 1.00 um/s by about 120 s with the Brownian constant near 1.15.

The pattern to remember:

1. A process declares typed ports: `inputs()` and `outputs()`.
2. `update(state, interval)` receives the input values and returns a dict of output values.
3. `overwrite[...]` replaces a store's value; a plain `float` output would be added to it.
4. Register the class on the core, then refer to it by `address`.
5. Wire both processes to the same store path. That shared path is the only coupling.

Try it: change `target` to 0.5, or `gain` to 2.0 and watch the loop oscillate. The YAML version of this idea, with a fixed schedule instead of feedback, is `stress_test_controlled.composite.yaml`.

## Step 5: Write your own model, or load a Simbiotics one

A model is a dict with a fixed set of sections; `docs/SPEC.md` lists every key. Here you build a quorum-sensing colony from scratch. It uses chemistry, a cell state, a trigger and growth, so it exercises most of the format. Steps 6 and 8 reuse it, so it lives in an importable file.

Save as `playground/quorum_model.py`:

```python
"""A quorum-sensing colony: cells grow on a surface, secrete AHL, and switch
QS_ON (and turn green) once the AHL concentration at the cell passes a threshold."""
from viva_simbiotics.schema import load_world


def quorum_spec(threshold=0.25, secretion=1.0, seed=7, cells=10):
    return {
        "domain": {"size": [40.0, 20.0, 40.0]},            # um, centred on the origin
        "seed": seed,
        "threads": 2,
        "constants": {"TIME_STEP": 0.1},
        "boundaries": {"y": {"min": "solid", "max": "inactive"}, "x": "cyclical", "z": "cyclical"},
        "forces": [
            {"type": "collisions"},
            {"type": "gravity", "constant": 1.0},             # settles cells onto the y = -10 floor
            {"type": "brownian", "constant": 0.2},
            {"type": "friction", "constant": 2.0},
        ],
        "chemicals": [{"name": "AHL", "diffusion": 5.0, "degradation": 0.01}],   # um^2/s, 1/s
        "diffusion": {"type": "standard", "depth": 3},      # 2^3 = 8 voxels per axis
        "states": [{"state_id": "QS_ON", "state_type": "state", "active": False}],
        "conditions": [
            {"condition_id": "ahl_high", "type": "concentration_threshold", "chemical_id": "AHL",
             "relation": ">", "value": threshold, "use_extracellular": True},    # per um^3, at the cell
        ],
        "actions": [
            {"action_id": "switch_on", "type": "change_state", "state_id": "QS_ON", "value": "true"},
            {"action_id": "turn_green", "type": "change_colour", "r": 0, "g": 200, "b": 0, "a": 255},
        ],
        "behaviours": [
            {"behaviour_id": "grow", "behaviour_type": "constant_growth", "growth_rate": 0.001, "deviation": 0.2},
            {"behaviour_id": "divide", "behaviour_type": "mitosis"},
            {"behaviour_id": "make_ahl", "behaviour_type": "secretor", "chemical_id": "AHL", "rate": secretion},
            {"behaviour_id": "sense", "behaviour_type": "trigger",
             "conditions": ["ahl_high"], "actions": ["switch_on", "turn_green"], "one_shot": True},
        ],
        "species": [{"name": "sender", "morphology": {"type": "coccus", "radius": 0.5},
                     "behaviours": ["grow", "divide", "make_ahl", "sense"], "states": ["QS_ON"]}],
        "populations": [{"species": "sender", "count": cells}],
    }


def qs_on(world):
    """Number of cells whose QS_ON state is active."""
    return sum(1 for s in world.states("QS_ON") if s and s[1])


if __name__ == "__main__":
    world = load_world(quorum_spec())
    for _ in range(12):
        world.run_until(world.time() + 300.0)
        print(f"t = {world.time()/60:5.0f} min  cells = {world.population():4d}  "
              f"AHL total = {world.total_chemical('AHL'):9.2f}  QS on = {qs_on(world)}")
```

Run `python quorum_model.py`. No cell is on while the colony is small; the switch happens between 30 and 45 minutes (about 30 to 60 cells), and by 45 minutes 88 of 89 cells are on.

How the sections fit together:

- **Libraries.** `behaviours`, `states`, `conditions` and `actions` at the top level are named entries. A species lists the ids it uses, so one behaviour can serve many species.
- **Triggers** run their `actions` when all `conditions` hold. Lists and `" AND "`-joined strings (Java's form) both work.
- **Units.** Lengths are um, time is s, diffusion is um²/s, degradation is 1/s, concentration is quantity per um³.
- **Inline relations.** `"age > 50"` or `"QS_ON == true"` can stand in for a named condition. Note that `extra_AHL` in an inline relation is the *quantity* in the cell's voxel, as in Java; use `concentration_threshold` with `use_extracellular` for a concentration.

Two rules the engine enforces:

- **Diffusion stability.** The explicit solver needs `D × TIME_STEP / h² ≤ 1/6`, where h is the smallest voxel side. A model past that limit is refused with a message giving the number. Fix it with a smaller `diffusion`, a smaller `TIME_STEP` or a smaller `depth`.
- **Unknown types** are an error that names the section (`unknown force type 'warp_drive'`). Unknown *parameter* keys are ignored and fall back to defaults, so a misspelt `growth_rat` fails silently; check spellings against `docs/SPEC.md`.

### Loading a Simbiotics model

Files saved by the Simbiotics GUI load unchanged; `load_world` detects the format. Save as `playground/step5_gui_model.py`:

```python
import pathlib
from viva_simbiotics.schema import load_world

ROOT = pathlib.Path(__file__).resolve().parents[1]
MODELS = ROOT / "crates/simbiotics-core/tests/data/models"

world = load_world(MODELS / "3_biofilm.json")          # a Simbiotics 1.1 GUI model, unchanged
print("species:", world.species_names(), " chemicals:", world.chemical_names())
print("forces:", world.forces())
for _ in range(5):
    world.run_until(world.time() + 60.0)
    print(f"t = {world.time():5.0f} s  cells = {world.population()}  bonds = {world.bond_count()}")
```

Expected: two species, five forces, and a biofilm growing from 40 to 336 cells and 854 bonds in 5 minutes. Swap in any of the 22 runnable examples, such as `8_colony.json`, `18_chemotaxis.json`, `13_differential_equations.json` or `22_conjugation.json`. Inside a composite, the same file goes in `config: {model_file: ...}`.

## Step 6: Visualise a run

One script runs the quorum model for an hour and draws four views: a time series, a snapshot, a chemical field and an interactive 3D scene. Everything comes from `World` read-outs, so the same pattern works for any model.

Save as `playground/step6_plots.py` (next to `quorum_model.py`):

```python
"""Run the quorum model once and draw four views of it into playground/figures/."""
import pathlib
import matplotlib
matplotlib.use("Agg")
import matplotlib.pyplot as plt
import numpy as np
import plotly.graph_objects as go
from viva_simbiotics.schema import load_world
from quorum_model import quorum_spec, qs_on

OUT = pathlib.Path(__file__).resolve().parent / "figures"
OUT.mkdir(exist_ok=True)

world = load_world(quorum_spec())
rows = []                                          # (minutes, cells, cells on, mean AHL conc)
for _ in range(60):                                # 60 x 1 min = 1 h
    world.run_until(world.time() + 60.0)
    (nx, ny, nz), field = world.concentration_field("AHL")
    rows.append((world.time() / 60, world.population(), qs_on(world), float(np.mean(field))))
    if len(rows) == 38:                            # keep a snapshot mid-switch, at 38 min
        snap_xyz = np.array(world.positions())
        snap_on = np.array([bool(s and s[1]) for s in world.states("QS_ON")])
t, cells, on, ahl = map(np.array, zip(*rows))

# 1. Time series: population and the fraction switched on
fig, ax = plt.subplots(1, 2, figsize=(10, 3.8))
ax[0].plot(t, cells, label="all cells")
ax[0].plot(t, on, label="QS on")
ax[0].set(xlabel="time (min)", ylabel="cells", yscale="log", title="Growth and switching")
ax[0].legend()
ax[1].plot(cells, on / cells, marker=".")
ax[1].set(xlabel="cells in the colony", ylabel="fraction QS on", xscale="log", title="The quorum")
fig.tight_layout()
fig.savefig(OUT / "quorum_timeseries.png", dpi=150)

# 2. Top-down snapshot of the colony at 38 min, coloured by state
fig, ax = plt.subplots(figsize=(5, 5))
ax.scatter(snap_xyz[~snap_on, 0], snap_xyz[~snap_on, 2], s=12, c="0.6", label="off")
ax.scatter(snap_xyz[snap_on, 0], snap_xyz[snap_on, 2], s=12, c="tab:green", label="QS on")
ax.set(xlabel="x (um)", ylabel="z (um)", aspect="equal", xlim=(-20, 20), ylim=(-20, 20),
       title="t = 38 min, top view")
ax.legend()
fig.savefig(OUT / "quorum_snapshot.png", dpi=150)

xyz = np.array(world.positions())                  # final state, 60 min
state = np.array([bool(s and s[1]) for s in world.states("QS_ON")])

# 3. AHL at 60 min in the voxel layer touching the floor
#    (the field is x-fastest, so reshape it to z, y, x)
c = np.array(field).reshape(nz, ny, nx)
fig, ax = plt.subplots(figsize=(5, 4.2))
im = ax.imshow(c[:, 0, :], origin="lower", extent=[-20, 20, -20, 20], cmap="viridis")
ax.scatter(xyz[:, 0], xyz[:, 2], s=2, c="white")
fig.colorbar(im, label="AHL (per um^3)")
ax.set(xlabel="x (um)", ylabel="z (um)", title="AHL at the floor")
fig.savefig(OUT / "quorum_ahl_field.png", dpi=150)

# 4. Interactive 3D view (open the HTML in a browser; drag to rotate)
radii = np.array(world.radii())
go.Figure(go.Scatter3d(
    x=xyz[:, 0], y=xyz[:, 2], z=xyz[:, 1], mode="markers",
    marker=dict(size=4, color=np.where(state, "green", "lightgray")),
    text=[f"r = {r:.2f} um" for r in radii],
)).update_layout(scene=dict(xaxis_title="x", yaxis_title="z", zaxis_title="height y",
                            aspectmode="data")).write_html(OUT / "quorum_3d.html")

print(f"{world.population()} cells, {qs_on(world)} on; figures in {OUT}")
```

Run `python step6_plots.py` (about a minute), then `open figures` to see the results:

| File | What it shows |
| --- | --- |
| `quorum_timeseries.png` | Left: growth from 10 to 228 cells, and the QS-on curve rising from 32 minutes. Right: the switch happens between about 35 and 80 cells. |
| `quorum_snapshot.png` | At 38 minutes, cells in the crowded corner are on while scattered cells are still off: sensing is local. |
| `quorum_ahl_field.png` | The AHL field at the floor, highest where cells are densest. |
| `quorum_3d.html` | Open in a browser and drag to rotate the colony. |

Read-outs to reach for in other models:

- **Rods:** `rod_ends()` gives two end points per rod (`None` for spheres). Draw each as a line segment.
- **Adhesion:** `aggregate_sizes()` gives cluster sizes; a histogram shows aggregation. `bonds()` lists every bond for a network plot.
- **Biofilms:** `biofilm_height(dx, dz)` returns the height map's mean, standard deviation and coefficient of variation (%).
- **Gene networks:** `states(name)` and `intracellular(chem)` give one value per cell, in the same order as `positions()`.
- **The model's own exporters** (if it defines them) write CSVs: call `world.set_output_dir("out")` before running, and `world.export_all()` at the end.

## Step 7: Investigations and studies

Once a question needs more than one run, organise the work the way viva-biofilm does. A **study** is one experiment: a folder with the scripts that run and plot it, its raw data, its charts and a `study.yaml` that records the question, conditions, tests and verdict. An **investigation** groups studies under one larger question in `investigation.yaml`. The two Figure studies are complete examples to copy.

```text
workspace/
  investigations/simbiotics-port/investigation.yaml   question, claim, evidence, members
  studies/fig9-stress-test/
    run_sweep.py        runs the 21 models, writes data/x{X}_c{C}.csv + summary.json
    plot_fig9.py        reads data/, writes charts/*.png + comparison.csv
    data/  charts/
    study.yaml          question, conditions, tests (passed/failed), result, verdict
  studies/fig10-spheres-vs-rods/   same layout
  references/papers.bib            citations, referred to as [naylor2017]
reports/figures/                   charts copied out for sharing
```

### Rerun Figure 9 on your Mac

The sweep calls a compiled Rust benchmark, so build it first. Then try one panel with a short budget before committing to the full run (21 models × 90 s is about 32 minutes). The runs overwrite the shipped `data/` files, so copy the folder first if you want to keep the cloud numbers.

```bash
cp -r workspace/studies/fig9-stress-test/data /tmp/fig9_cloud_data      # keep the shipped numbers
cargo build --release --examples -p simbiotics-core
python workspace/studies/fig9-stress-test/run_sweep.py --only a --budget 10 --threads 2
python workspace/studies/fig9-stress-test/plot_fig9.py
open workspace/studies/fig9-stress-test/charts/fig9_reproduction.png
```

For the real comparison, drop `--only` and use `--budget 90`. Figure 10 is `python workspace/studies/fig10-spheres-vs-rods/run_fig10.py --budget 600` then `plot_fig10.py` (about 20 minutes). Your Mac's cores are faster than the cloud machine's, so expect higher throughput than the shipped numbers.

### Browse it in the workbench

`vivarium-workbench` (installed with the dev extras) serves the workspace as a dashboard of investigations, studies, composites and charts:

```bash
vivarium-workbench serve --workspace . --port 8099
```

Then open http://localhost:8099. This is the same command viva-biofilm uses; `vivarium-workbench --help` lists the others.

### What a good study.yaml records

| Field | Write down |
| --- | --- |
| `question` | One answerable question, before running anything |
| `conditions` | Baseline composite or spec, and each variant's changed parameters |
| `tests` | Named checks with `primary` / `secondary` and `passed` / `failed` |
| `report.result` | Numbers, with units and the seeds used |
| `report.interpretation` | What the numbers mean, and the caveats |
| `visualizations` | The charts, each with a one-line caption |
| `report.verdict`, `status` | `pass` / `fail` / `inconclusive`; `complete` when done |

## Step 8: Your first investigation, worked through

Question: **how does the AHL threshold set the colony size at which quorum sensing switches on?** The answer comes out in under a minute: 21, 58 and 126 cells for thresholds of 0.1, 0.25 and 0.5. The quorum grows roughly in proportion to the threshold.

1. **Make the study folder** (from the repo root):

   ```bash
   mkdir -p workspace/studies/quorum-threshold
   ```
2. **Write the run script**, `workspace/studies/quorum-threshold/run_study.py`. It sweeps three thresholds × three seeds and stops each run once half the cells are on:

   ```python
   """How does the AHL threshold set the colony size at which quorum sensing switches on?
   
   For each threshold and seed, grow the quorum colony minute by minute until half
   the cells are on (or 90 minutes pass) and record the colony size at that moment.
   Writes data/runs.csv.
   """
   import csv
   import pathlib
   import sys
   
   HERE = pathlib.Path(__file__).resolve().parent
   ROOT = HERE.parents[2]
   sys.path.insert(0, str(ROOT / "playground"))           # quorum_model.py lives there
   
   from viva_simbiotics.schema import load_world           # noqa: E402
   from quorum_model import quorum_spec, qs_on             # noqa: E402
   
   THRESHOLDS = [0.1, 0.25, 0.5]                           # AHL per um^3
   SEEDS = [1, 2, 3]
   
   (HERE / "data").mkdir(exist_ok=True)
   with open(HERE / "data" / "runs.csv", "w", newline="") as f:
       out = csv.writer(f)
       out.writerow(["threshold", "seed", "minutes", "cells", "cells_on", "switched"])
       for threshold in THRESHOLDS:
           for seed in SEEDS:
               world = load_world(quorum_spec(threshold=threshold, seed=seed))
               while world.time() < 90 * 60:
                   world.run_until(world.time() + 60.0)
                   if qs_on(world) >= 0.5 * world.population():
                       break
               switched = qs_on(world) >= 0.5 * world.population()
               row = [threshold, seed, round(world.time() / 60), world.population(), qs_on(world), switched]
               out.writerow(row)
               print(row, flush=True)
   ```
3. **Write the plot script**, `workspace/studies/quorum-threshold/plot_study.py`:

   ```python
   """Plot data/runs.csv: colony size at the switch against the threshold."""
   import csv
   import pathlib
   from collections import defaultdict
   import matplotlib
   matplotlib.use("Agg")
   import matplotlib.pyplot as plt
   
   HERE = pathlib.Path(__file__).resolve().parent
   rows = list(csv.DictReader(open(HERE / "data" / "runs.csv")))
   by = defaultdict(list)
   for r in rows:
       if r["switched"] == "True":
           by[float(r["threshold"])].append(int(r["cells"]))
   
   (HERE / "charts").mkdir(exist_ok=True)
   fig, ax = plt.subplots(figsize=(5, 3.8))
   for th, sizes in sorted(by.items()):
       ax.scatter([th] * len(sizes), sizes, color="tab:blue", alpha=0.6)
       ax.plot(th, sum(sizes) / len(sizes), "k_", markersize=20)
   ax.set(xlabel="AHL threshold (per um^3)", ylabel="colony size when half are on",
          title="A higher threshold needs a bigger quorum")
   fig.tight_layout()
   fig.savefig(HERE / "charts" / "quorum_size_vs_threshold.png", dpi=150)
   for th, sizes in sorted(by.items()):
       print(f"threshold {th}: {sizes}  mean {sum(sizes)/len(sizes):.0f} cells")
   ```
4. **Run both** from the repo root:

   ```bash
   python workspace/studies/quorum-threshold/run_study.py
   python workspace/studies/quorum-threshold/plot_study.py
   ```

   Expected (on the cloud machine; the seeds are fixed, so yours should be the same or within a cell or two, since floating-point maths can differ slightly between chips):

   | Threshold (per um³) | Colony size at half on, seeds 1 / 2 / 3 | Mean | Minutes to switch |
   | --- | --- | --- | --- |
   | 0.1 | 22 / 20 / 21 | 21 | 20–23 |
   | 0.25 | 56 / 60 / 58 | 58 | 34–40 |
   | 0.5 | 124 / 131 / 122 | 126 | 44–53 |
5. **Record it** in `workspace/studies/quorum-threshold/study.yaml`:

   ```yaml
   schema_version: 4
   name: quorum-threshold
   investigation: quorum-sensing
   title: "Quorum size vs AHL threshold"
   created: '2026-10-29'
   status: complete
   question: |
     In a colony that secretes AHL at a fixed rate, how does the AHL threshold
     for switching set the colony size at which half the cells are on?
   report:
     title: Quorum size vs AHL threshold
     verdict: pass
     confidence: medium
     evidence_quality: three seeds per threshold; one geometry (40 x 20 x 40 um, cyclical x/z)
     result: |
       Half the cells were on at 21 cells (threshold 0.1 per um^3), 58 cells (0.25)
       and 126 cells (0.5); seed-to-seed spread was under 10%.
     interpretation: |
       The quorum size grows roughly in proportion to the threshold, as expected
       when steady-state AHL scales with cell number (secretion / degradation).
   conditions:
     baseline: {spec: "playground/quorum_model.py: quorum_spec()", params: {threshold: 0.25}}
     variants:
     - {name: low, params: {threshold: 0.1}}
     - {name: high, params: {threshold: 0.5}}
   tests:
   - name: monotone
     classification: primary
     status: passed
     question: "Does the colony size at the switch increase with the threshold?"
   visualizations:
   - name: Quorum size vs threshold
     address: image:charts/quorum_size_vs_threshold.png
     config: {caption: "Colony size when half the cells are on; dots = seeds, bar = mean"}
   runs: []
   ```
6. **Group it** under an investigation: copy `workspace/investigations/simbiotics-port/investigation.yaml` to `workspace/investigations/quorum-sensing/`, rewrite its question and claim, and list `quorum-threshold` under `members`.

Next studies for the same investigation, each a copy of this folder with one change:

- **Secretion rate:** sweep `secretion` at a fixed threshold. Does doubling secretion halve the quorum?
- **Diffusion:** a smaller AHL `diffusion` keeps signal local. Does switching become patchier (check with the Step 6 snapshot)?
- **Flow:** make `y` max a `no_return` boundary or add a `sink` chemical interface. How much does washing AHL away raise the quorum?

## Step 9: Recreate Figure 8f (bottom row)

Figure 8f's bottom row shows simulated biofilms of three *E. coli* strains seen from above. The strains differ only in how strongly cells stick to each other: DH5α barely, csrA a little, pgaA strongly. The port reproduces the clearest feature, pgaA's islands. It does not reproduce the difference between DH5α and csrA; the last part of this step explains why and what to try.

![Simulated bottom layers after 4 h: DH5α and csrA cover 43% of the floor as an even monolayer; pgaA covers 14% in separate islands](guide/fig8f_bottom_row.png)

### The model, from the paper's Table 4

| Parameter | Symbol | Value | In the spec |
| --- | --- | --- | --- |
| Cell diameter | r | 1.0 um | `coccus`, radius 0.5 |
| Brownian, planktonic / sessile | K\_Rp / K\_Rs | 2.2 / 1.0 | `brownian` 1.0 for all + `random_walk` √(2.2²−1²) = 1.96 while not sessile |
| Friction | K\_F | 2.0 | `friction` |
| Gravity | K\_G | 0.0002 | `gravity` |
| Growth rate | G\_R | 0.00025 | `constant_growth` |
| Cell–surface strength, rate | K\_S, P\_S | 10, 10 | spring mechanism `to_surface` on the `glass` floor |
| Cell–cell strength, rate | K\_C, P\_C | DH5α 0.1 / csrA 0.25 / pgaA 10 | spring mechanism `to_cell` |

"Sessile" (any cell holding a bond) is a state set by two triggers; a link switches the planktonic `random_walk` off while it is on. The paper's run used 3,000 cells in 300 × 50 × 300 um for 12 h (750,000 cells by the end, 20 h on 5 cores). This version keeps the paper's cell density and height but uses an 80 × 50 × 80 um floor (213 cells) and 4 h, so all three strains run in about 20 minutes.

Save as `playground/biofilm_model.py`:

```python
"""The Naylor et al. 2017 biofilm case study (Table 4), one E. coli strain per run.

Strains differ only in their specific interactions (Figure 8 a-c):
  DH5a : surface K_S = 10, P_S = 10;  cell-cell K_C = 0.1,  P_C = 0.1
  csrA : surface K_S = 10, P_S = 10;  cell-cell K_C = 0.25, P_C = 0.25
  pgaA : surface K_S = 10, P_S = 10;  cell-cell K_C = 10,   P_C = 10
Cells start planktonic; any cell holding a bond is SESSILE and loses its extra
planktonic motion (Brownian K_Rp = 2.2 planktonic, K_Rs = 1.0 sessile).

Two options go beyond the paper's Table 4 and are off by default. They follow
Simbiotics' later BIOFILM_BaseModel: `sessile_growth_only` (planktonic cells do
not grow) and `washout` (cells reaching the top face are removed).
"""
import math

STRAINS = {
    "DH5a": {"KC": 0.1, "PC": 0.1},
    "csrA": {"KC": 0.25, "PC": 0.25},
    "pgaA": {"KC": 10.0, "PC": 10.0},
}


def biofilm_spec(strain, size=(80.0, 50.0, 80.0), density=3000 / (300 * 50 * 300),
                 growth_rate=0.00025, sessile_growth_only=False, washout=False, seed=1, threads=2):
    s = STRAINS[strain]
    k_rp, k_rs = 2.2, 1.0
    cells = round(density * size[0] * size[1] * size[2])
    return {
        "domain": {"size": list(size)},
        "seed": seed,
        "threads": threads,
        "constants": {"TIME_STEP": 0.1},
        "boundaries": {"x": "cyclical", "z": "cyclical", "y": {"min": "solid", "max": "no_return" if washout else "solid"}},
        "surfaces": {"y": {"min": "glass"}},                       # adhesive substratum
        "forces": [
            {"type": "collisions"},
            {"type": "interactions"},                               # bond springs
            {"type": "gravity", "constant": 0.0002},                # K_G
            {"type": "brownian", "constant": k_rs},                 # everyone: K_Rs
            {"type": "friction", "constant": 2.0},                  # K_F
        ],
        "interaction_mechanisms": [
            {"mechanism_id": "to_surface", "spring_constant": 10.0, "rate": 10.0},       # K_S, P_S
            {"mechanism_id": "to_cell", "spring_constant": s["KC"], "rate": s["PC"]},    # K_C, P_C
        ],
        "interactions": [
            {"interaction_id": "surface", "partner_a": "adhesin", "partner_b": "glass", "mechanism_id": "to_surface"},
            {"interaction_id": "cell", "partner_a": "adhesin", "partner_b": "adhesin", "mechanism_id": "to_cell"},
        ],
        "states": [{"state_id": "SESSILE", "state_type": "state", "active": False}],
        "behaviours": [
            {"behaviour_id": "adhesion", "behaviour_type": "cell_adhesion", "sites": [{"site_id": "adhesin"}]},
            # planktonic cells move more: extra noise so the total equals K_Rp
            {"behaviour_id": "swim", "behaviour_type": "random_walk",
             "random_constant": math.sqrt(k_rp ** 2 - k_rs ** 2)},
            {"behaviour_id": "attach", "behaviour_type": "trigger", "conditions": ["interactions > 0"],
             "actions": ["SESSILE = true"], "one_shot": False},
            {"behaviour_id": "detach", "behaviour_type": "trigger", "conditions": ["interactions == 0"],
             "actions": ["SESSILE = false"], "one_shot": False},
            {"behaviour_id": "grow", "behaviour_type": "constant_growth", "growth_rate": growth_rate, "deviation": 0.2},
            {"behaviour_id": "divide", "behaviour_type": "mitosis"},
        ],
        "links": [
            {"link_id": "sessile_stops_swimming", "link_type": "state_to_behaviour",
             "state_id": "SESSILE", "behaviour_id": "swim", "inverted": True},
        ] + ([{"link_id": "only_sessile_grows", "link_type": "state_to_behaviour",
               "state_id": "SESSILE", "behaviour_id": "grow"}] if sessile_growth_only else []),
        "species": [{"name": strain, "morphology": {"type": "coccus", "radius": 0.5},
                     "behaviours": ["adhesion", "swim", "attach", "detach", "grow", "divide"],
                     "states": ["SESSILE"],
                     "links": ["sessile_stops_swimming"] + (["only_sessile_grows"] if sessile_growth_only else [])}],
        "populations": [{"species": strain, "count": cells}],
    }


def bottom_layer(world, thickness=1.0):
    """x, z of cells whose centre lies within `thickness` um of the floor."""
    (lo, hi) = world.bounds()
    return [(p[0], p[2]) for p in world.positions() if p[1] < lo[1] + thickness]
```

Save as `playground/fig8f.py`:

```python
"""Figure 8f, bottom row: top-down views of the first cell layer for DH5a, csrA
and pgaA biofilms. Runs one simulation per strain, saves each bottom layer to
figures/fig8f_<strain>.csv and draws figures/fig8f_bottom_row.png.

Usage: python fig8f.py [hours]        (default 4 h of biofilm growth)
"""
import csv
import pathlib
import sys
import time

import matplotlib
matplotlib.use("Agg")
import matplotlib.pyplot as plt
from matplotlib.collections import EllipseCollection

from viva_simbiotics.schema import load_world
from biofilm_model import STRAINS, biofilm_spec, bottom_layer

HOURS = float(sys.argv[1]) if len(sys.argv) > 1 else 4.0
OUT = pathlib.Path(__file__).resolve().parent / "figures"
OUT.mkdir(exist_ok=True)

layers = {}
for strain in STRAINS:
    world = load_world(biofilm_spec(strain))
    t0 = time.time()
    while world.time() < HOURS * 3600:
        world.run_until(world.time() + 1800.0)            # report every 30 simulated minutes
        print(f"{strain}: {world.time() / 3600:4.1f} h  cells = {world.population():6d}  "
              f"bottom layer = {len(bottom_layer(world)):5d}  wall = {time.time() - t0:5.0f} s", flush=True)
    layers[strain] = bottom_layer(world)
    with open(OUT / f"fig8f_{strain}.csv", "w", newline="") as f:
        csv.writer(f).writerows([("x_um", "z_um"), *layers[strain]])

lo, hi = world.bounds()
fig, axes = plt.subplots(1, 3, figsize=(10.5, 3.9), facecolor="black")
for ax, (strain, cells) in zip(axes, layers.items()):
    ax.set_facecolor("black")
    if cells:                                             # one 1 um disc per cell, drawn to scale
        ax.add_collection(EllipseCollection(
            widths=1.0, heights=1.0, angles=0, units="xy", offsets=cells,
            transOffset=ax.transData, facecolors="#39d353", alpha=0.9))
    ax.set(xlim=(lo[0], hi[0]), ylim=(lo[2], hi[2]), aspect="equal", xticks=[], yticks=[])
    coverage = 100 * len(cells) * 0.785 / ((hi[0] - lo[0]) * (hi[2] - lo[2]))
    ax.set_title(f"{strain}  ({coverage:.0f}% of the floor)", color="white", fontsize=11)
fig.suptitle(f"Simulated biofilm bottom layer after {HOURS:g} h (cf. Naylor et al. 2017, Fig. 8f)",
             color="white", fontsize=12)
fig.tight_layout()
fig.savefig(OUT / "fig8f_bottom_row.png", dpi=150, facecolor="black")
print("saved", OUT / "fig8f_bottom_row.png")
```

Run it from `playground/` (about 20 minutes on the cloud machine, likely faster on your Mac):

```bash
python fig8f.py 4
open figures/fig8f_bottom_row.png
```

It prints progress every 30 simulated minutes. Each strain grows from 213 to about 6,000 cells in 4 h; the bottom-layer cell positions are saved to `figures/fig8f_<strain>.csv`.

### How it compares with the paper

| Strain | Paper (Fig. 8f, bottom row) | This run (4 h) | Match |
| --- | --- | --- | --- |
| DH5α | Sparse, evenly spaced small dots | Even monolayer, 43% of the floor | Even spacing yes; sparseness no |
| csrA | Dense mesh with holes | Same as DH5α, 43% | No |
| pgaA | Large irregular islands, bare floor between | Separate islands, 14% of the floor | Yes |

**Why DH5α and csrA look the same.** At K\_C = 0.1 or 0.25, a cell–cell spring is far weaker than the Brownian kicks, so the bond is soon stretched past its breaking length. In a 30-minute test run, DH5α held 1 cell–cell bond and csrA 2, against 104 for pgaA. Both strains therefore behave as non-sticky cells, and every cell that reaches the floor stays there. The paper does not give the bond-breaking length (`SPRING_EXTENSION`, default 0.5) or say how P maps to a per-step probability, and those details decide whether a K of 0.25 can hold.

**What to try next**, each a one-line change:

- Make csrA stickier, e.g. `STRAINS["csrA"] = {"KC": 2.0, "PC": 2.0}`, to find where the mesh appears between the uniform and island patterns.
- Raise the breaking length with `"constants": {"TIME_STEP": 0.1, "SPRING_EXTENSION": 2.0}` so weak bonds survive longer.
- Turn on `washout=True` and `sessile_growth_only=True`. These follow Simbiotics' later `BIOFILM_BaseModel` (planktonic cells removed at the top, and only attached cells grow), and the experiment did wash the well before imaging. On their own they did not separate DH5α from csrA (both covered 20% of the floor at 4 h in a test run), but combined with the two changes above they may.
- Run longer (`python fig8f.py 8`) or on a larger floor (`size=(150.0, 50.0, 150.0)`) once you have a setting you like. Cost grows with cell number, which doubles about every 50 simulated minutes.

To make this a study, copy the Step 8 layout: `workspace/studies/fig8f-biofilm/` with the run script, `data/` for the CSVs, `charts/` for the figure and a `study.yaml` that records the table above as the result.

## Troubleshooting and cheat sheet

| Symptom | Cause | Fix |
| --- | --- | --- |
| `No module named 'process_bigraph'`, or paths under `Python.framework/Versions/3.11` | A Python other than `.venv`'s is running | `source .venv/bin/activate`, `hash -r`, use `python -m pytest` |
| `cannot import name 'simbiotics_core'` | Same as above, or the Rust module was never built | Activate `.venv`; run `maturin develop --release -m crates/simbiotics-py/Cargo.toml` |
| Rust changes have no effect in Python | The module is compiled; Python does not rebuild it | Rerun `maturin develop --release ...` |
| `does not appear to be a Python project` / `manifest path ... does not exist` | Running from a subfolder | `cd` to the repo root (`ls` shows `pyproject.toml`) |
| `No such file` for a `model_file` in a composite | Paths are relative to where Python runs | Run from the repo root, or `os.chdir(ROOT)` as in Step 3 |
| `diffusion: ... exceeds the stability limit 1/6` | Explicit diffusion would blow up | Lower `diffusion`, `TIME_STEP` or `depth` |
| A parameter seems to do nothing | Misspelt key; unknown keys are ignored | Check the spelling in `docs/SPEC.md` |
| Very slow with many cells | Per-cell outputs copied every update | `emit_agents: false`; raise `interval`; more `threads` |

Commands you will use daily:

```bash
source .venv/bin/activate                                   # every new terminal
python -m pytest -q                                         # Python tests (26)
cargo test -p simbiotics-core --release                     # Rust tests (105)
maturin develop --release -m crates/simbiotics-py/Cargo.toml   # after editing Rust
cargo run -p simbiotics-core --release --example run_model -- \
    crates/simbiotics-core/tests/data/models/8_colony.json 60 2 out/   # any model, 60 s, from the shell
vivarium-workbench serve --workspace . --port 8099          # dashboard
```

Where to look things up: `docs/SPEC.md` for every model key; `viva_simbiotics/processes/simbiotics_process.py` for the process ports; the `World` methods in `crates/simbiotics-py/src/lib.rs` for read-outs.
