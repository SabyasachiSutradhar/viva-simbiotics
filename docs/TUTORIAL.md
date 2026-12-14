# Incorporating Simbiotics into Vivarium - a step-by-step guide

This guide walks through how this repository was built, in the order it was
built, so you can repeat the process for the rest of Simbiotics (see
`ROADMAP.md`) or for any other simulator. Each step has a goal, what was done,
why, and a checklist with the commands to run on your Mac.

The end goal is Figure 9 of Naylor et al. 2017 (ACS Synth. Biol. 6:1194), the
Simbiotics performance stress test. Steps 1-8 build the core and reproduce it.
Step 9 explains how the rest of Simbiotics was ported: chemistry, adhesion,
rods, GRNs, triggers, devices and the JSON model loader. Step 10 reproduces
Figure 10.

---

## The big picture: five layers

```
 Layer 5  workspace/studies/fig9-stress-test     a study: runs, figures, verdict (vivarium-workbench)
 Layer 4  viva_simbiotics/composites/*.yaml       composites: processes wired to shared stores
 Layer 3  viva_simbiotics/processes/*.py          Process classes: ports + update(state, interval)
 Layer 2  crates/simbiotics-py  (pyo3 -> .so)     Python bindings: World.step(), World.positions(), ...
 Layer 1  crates/simbiotics-core (pure Rust)      the simulator itself: physics, biology, geometry
```

Each layer only talks to the one directly below it:

- The Rust engine (1) knows nothing about Python or Vivarium. That is why it
  can be tested on its own with `cargo test`.
- The Process (3) never touches Rust internals. It only calls the binding
  methods (2).
- A composite (4) only knows process *names* and *port names*. That is what
  lets you swap engines or add a controller without editing either side.

viva-biofilm uses exactly this layering (`crates/biofilm-core`,
`crates/biofilm-py`, `viva_biofilm/processes`, `viva_biofilm/composites`,
`workspace/studies`). This repo mirrors it file for file.

| viva-biofilm | viva-simbiotics | role |
|---|---|---|
| `crates/biofilm-core/src/world.rs` | `crates/simbiotics-core/src/world.rs` | engine step |
| `crates/biofilm-py/src/lib.rs` | `crates/simbiotics-py/src/lib.rs` | pyo3 bindings |
| `viva_biofilm/schema.py` | `viva_simbiotics/schema.py` | spec dict -> World |
| `viva_biofilm/processes/biofilm_process.py` | `viva_simbiotics/processes/simbiotics_process.py` | the Process |
| `viva_biofilm/processes/controller_process.py` | `viva_simbiotics/processes/mixing_controller.py` | composability demo |
| `viva_biofilm/core.py` | `viva_simbiotics/core.py` | process registry |
| `viva_biofilm/composites/*.yaml` | `viva_simbiotics/composites/*.yaml` | wiring |
| `workspace/studies/*` | `workspace/studies/fig9-stress-test` | reproduction study |

---

## Step 1 - Read the Java and find the science

**Goal:** know exactly which code a target result depends on, before writing any.

Simbiotics is ~160k lines, but Figure 9 depends on a small slice of it. The
21 curves in the figure correspond one-to-one to 21 Java classes:
`src/simbiotics/library/models/stresstests/beta/both/BETA_both_x{X}_c{C}.java`.
Each has one `build()` method:

```java
Constants.defineConstant("TIME_STEP", 0.1);
Constants.defineConstant("SPACE_BETWEEN_CELLS", 0.5);
defineWorldSize(x, x, x);
definePhysics(new StandardPhysics(new Collisions(), new Brownian(2.4), new Friction(2)));
defineDiffusion(new StaticField(0));               // i.e. no chemistry
defineCollisions(new StandardCollisions());
defineCellSpecies(new CellSpecies("species_a", colour, new Sphere(1.0)));
definePopulation("species_a", cells);
Sampler(60) + WorldTime + ExecutionTime            // the two axes of Figure 9
```

Following every call from there gives the reading list: `StandardPhysics`,
`Brownian`, `Friction`, `Collisions`, `StandardCollisions`, `Sphere` and its
base `Geometry`, `World` (boundaries, populate), `MultiThreadScheduler.simulateAStep`,
`Constants`, `Sampler`.

Things found by reading that you would not guess:

1. **Brownian noise is uniform, not Gaussian.** `Matrix.randomNoise(k, 3)`
   draws each component from U[-k, k], with k = B/sqrt(dt).
2. **The Verlet update has no 1/2.** `x' = x + dt*v + dt^2*F/m`, `v' = (x'-x)/dt`.
3. **`(4/3)` is integer division in Java**, so `Geometry.setDiameter` gives a
   1 um sphere mass pi/8 = 0.393, not the volume 0.524. Since mass divides the
   force, this changes the dynamics, and because `setMass` recomputes the
   diameter from `mass / density` it also makes a cell's volume drop 25% on its
   first growth step and divide at 8/3 (not 2) times its birth mass.
   **This port uses the corrected 4/3 by default**
   (`PORT_SPHERE_MASS_PREFACTOR` = 4/3, so mass == volume and density == 1);
   set it to `1.0` to reproduce Java bit for bit. Validation 04 measures both
   conventions.
4. **Units are um, ug, s** (`Units.loadDefault`). So `TIME_STEP 0.1` is 0.1 s,
   and Figure 9's "simulated hours" means steps x 0.1 / 3600.
5. **The model files and the caption disagree.** Panel (a)'s models are at
   2.5x10^5 cells/mL, not the captioned 1.25x10^5. In every panel, the X=7500
   and X=8750 models are about 30% below their panel's density.

**Checklist**
- [ ] Open `BETA_both_x2500_c3907.java` and trace each `define*` call into the library.
- [ ] Write down each update rule as an equation before porting it.

---

## Step 2 - Port the engine to Rust (Layer 1)

**Goal:** a library that runs a Simbiotics model with no Python at all.

Module map (`crates/simbiotics-core/src/`):

| Rust | Java | notes |
|---|---|---|
| `constants.rs` | `core.engine.Constants` | owned by each World (Java's is a process-global) |
| `rng.rs`, `vec3.rs` | `cx3dp...Matrix`, `utils.maths.Maths` | seeded xoshiro; per-(step, cell) streams |
| `boundary.rs` | `SolidBoundary`, `CyclicalBoundary`, `InactiveBoundary`, `World.collideWithBoundary` | |
| `geometry.rs` | `Geometry`, `Sphere` | mass/diameter/volume, division |
| `forces.rs` | `Brownian`, `Friction`, `Gravity`, `StokesLaw`, `RandomWalkForce`, `Collisions` + `StandardCollisions` | a Rust `enum` instead of a class hierarchy |
| `spatial.rs` | `cx3dp.spacialOrganisation` (~21k lines) | replaced by a hash grid |
| `world.rs` | `World`, `MultiThreadScheduler.simulateAStep`, `StandardPhysics` | the step |
| `behaviour.rs` | `CellSpecies`, `ConstantGrowth`, `Mitosis` | |
| `sampler.rs` | `Sampler`, `WorldTime`, `ExecutionTime` | |
| `models.rs` | `stresstests.beta.both.*` | models as data |

One step is the Java `simulateAStep` order:

1. **Biology run, then apply.** Every behaviour computes from the same
   "before" state, then all changes are committed. This is a synchronous update.
2. **Physics run.** Sum all forces on every cell.
3. **Physics apply.** Verlet integration, then boundary collisions.
4. **Advance time.** `time += TIME_STEP`.

Design decisions, and why:

- **No global state.** Two Simbiotics worlds can live in one Python process,
  for example two Vivarium processes in one composite.
- **Forces are an `enum` of plain data.** A model is then just data, so it can
  come from a YAML file.
- **Parallel and deterministic.** In Java, each pair force is written into both
  cells under a lock. Here each cell sums the forces from *all* its contacts
  (pair forces are antisymmetric, so the totals are the same). No two threads
  ever write the same cell. Random numbers are keyed by (seed, step, cell id),
  so 1 thread and 8 threads give bit-identical runs.
- **Neighbour search.** Two 1 um spheres can only touch if their centres are
  closer than one diameter. A hash grid with bins of at least that size finds
  every possible partner in 27 bins. On top of it sits a **Verlet neighbour
  list** (what Java's `verlet_update` setting refers to). Each cell keeps the
  partners within `diameter + skin`, and the list is rebuilt only after some
  cell has moved more than `skin/2`. This changes speed, never results; a test
  checks the invariant against brute force.

**Checklist**
- [ ] `cd viva-simbiotics && cargo test -p simbiotics-core --release`
- [ ] Read `world.rs::step`, `physics` and `ensure_grid`. They are the heart of it.

---

## Step 3 - Verify the port before trusting it

**Goal:** evidence that the Rust engine does what Java Simbiotics does.

Java Simbiotics ships its own verification models (`src/simbiotics/verification/`).
Each was ported as a Rust test with an *analytic* answer for the discrete scheme
(`crates/simbiotics-core/tests/verification.rs`):

| Java model | what is checked |
|---|---|
| `VER_ConstantVelocity` | no force -> uniform motion |
| `VER_Friction` | v_n = v0 (1 - k dt/m)^n exactly |
| `VER_SingleCellConstantForce` | v_y = -g n dt |
| `VER_WallVelocity`, `VER_SingleCellWall(Inelastic)` | elastic rebound keeps speed; inelastic scales it |
| `VER_TwoCellsColliding` | momentum conserved; cells separate |
| `VER_MotionEnergy` (MSD) | MSD(t) = (B/k)^2 t (see below) |
| `VER_MitosisCells` | first division at t = (2V - m0)/g |

The MSD result is worth knowing. For this integrator, with uniform noise of
amplitude B/sqrt(dt) and friction k, the long-time mean squared displacement in
3D is

    MSD(t) = (B^2 / k^2) * t        =>   D = B^2 / (6 k^2)

It is independent of the time step and of the mass. For Figure 9's B = 2.4 and
k = 2, that gives D = 0.24 um^2/s. The test measures it over 4000 cells and
agrees within a few percent.

**Checklist**
- [ ] `cargo test -p simbiotics-core --release --test verification`

---

## Step 4 - Expose the engine to Python (Layer 2)

**Goal:** `from viva_simbiotics import simbiotics_core; w = simbiotics_core.World(...)`.

`crates/simbiotics-py/src/lib.rs` uses **pyo3**. A `#[pyclass] struct World`
holds a `simbiotics_core::World`, and `#[pymethods]` lists what Python may
call:
* constructors: `World.from_json(text)` for a spec or a Simbiotics model, plus `stress_test` and `fig10`;
* builders: `add_force`, `add_species`, `populate`, ...;
* running: `step`, `run_steps`, `run_until`;
* readbacks: `time`, `population`, `positions`, `rod_ends`, `bonds`, `intracellular`, `states`, `concentration_field`, `measure`, `exporter_csv`, ... Enums cross as strings and are validated, so a typo raises
`ValueError` instead of crashing. Long runs release the GIL (`py.allow_threads`).

**maturin** compiles that crate into a Python extension module. The settings
are in `pyproject.toml` under `[tool.maturin]`: `module-name =
"viva_simbiotics.simbiotics_core"`, so the compiled `.so` lands inside the
Python package.

**Checklist (Mac)**
```bash
cd ~/Projects/AgmonLab/viva-simbiotics
uv venv -p 3.12 .venv && source .venv/bin/activate      # or reuse your viva-biofilm setup
uv pip install -e ".[dev]"                              # process-bigraph, maturin, pytest, ...
maturin develop --release    # from the repository ROOT. Building inside
                             # crates/simbiotics-py installs a separate
                             # simbiotics_core package that nothing imports.
python -c "from viva_simbiotics import simbiotics_core as s; w=s.World.stress_test(2500,3907); w.run_steps(100); print(w.time(), w.population())"
pytest -q tests/test_bindings.py
```
Expected: `10.0 3907`, then the binding tests pass.

---

## Step 5 - Models as data: the spec dict

**Goal:** describe a Simbiotics model in YAML instead of a Java class.

`viva_simbiotics/schema.py::load_world(spec)` hands the dict, as JSON, to the
Rust spec loader (`simbiotics_core::spec`). That loader applies the sections
in the same order Java's `build()` runs, so Python and Rust can never
disagree about what a model means. The Figure 9 model becomes:

```yaml
domain: {size: [2500, 2500, 2500]}
constants: {TIME_STEP: 0.1, SPACE_BETWEEN_CELLS: 0.5}
forces: [{type: collisions}, {type: brownian, constant: 2.4}, {type: friction, constant: 2.0}]
species: [{name: species_a, diameter: 1.0}]
populations: [{species: species_a, count: 3907}]
```

This is how the ~450 Java model classes are handled: as specs, not code. The
full format is in `docs/SPEC.md`. `load_world` also accepts a path to a
Simbiotics GUI model (`examples/models/*.json`), which is converted in Rust
(Step 9.4).

**Checklist**
- [ ] `pytest -q tests/test_schema.py`

---

## Step 6 - Wrap it as a Vivarium Process (Layer 3)

**Goal:** a class the process-bigraph engine can schedule.

`viva_simbiotics/processes/simbiotics_process.py`. Read it alongside this list.

- `config_schema`: what the process needs at construction (`spec`, `emit_agents`).
- `initialize(config)`: build the long-lived Rust `World` once.
- `inputs()` / `outputs()`: the **ports**, each with a bigraph type:
  - `overwrite[float]` means each update *replaces* the store value. Use it for
    absolute readings like `time` and `population`.
  - A plain `map[...]` or `float` would *accumulate*. That is why viva-biofilm
    returns deltas on its accumulate ports.
- `initial_state()`: values written into the stores before the first update.
- `update(state, interval)`: `state` holds the current values of the input
  stores. The process applies them (e.g. `force_parameters: {brownian: 0.0}`),
  advances the Rust world by `interval` simulated seconds, and returns the
  output values.

The process interval and Simbiotics' `TIME_STEP` are independent. One Vivarium
update of 60 s runs 600 internal Simbiotics steps. This mirrors the Java
`Sampler(60)`.

**Checklist**
```bash
pytest -q tests/test_process.py
python - <<'EOF'
import process_bigraph as pb
from viva_simbiotics.processes.simbiotics_process import SimbioticsProcess
from viva_simbiotics.schema import stress_test_spec
p = SimbioticsProcess({"spec": stress_test_spec(2500, 3907), "emit_agents": False}, core=pb.allocate_core())
for _ in range(3):
    out = p.update({}, 60.0); print(out["time"], out["population"], round(out["execution_time"], 3))
EOF
```

---

## Step 7 - Register and compose (Layer 4)

**Goal:** run Simbiotics *inside* a composite, next to other processes.

1. `viva_simbiotics/core.py::build_core()` registers the classes. That way the
   address `local:SimbioticsProcess` in YAML resolves to the Python class.
2. A composite YAML has two kinds of nodes:
   - **Processes:** `_type: process`, an `address`, a `config`, `inputs`,
     `outputs` and an `interval`.
   - **Stores:** plain values under `stores:`.

   Each port maps to a path in the state tree, e.g. `population: [stores, population]`.
3. `pb.Composite({"state": doc["state"]}, core=build_core()).run(T)` runs it.

The three composites:

- `stress_test`: one SimbioticsProcess, the smallest Figure 9 model.
- `colony_growth`: growth + mitosis + gravity. It exercises the biology half
  of the step.
- `stress_test_controlled`: the **composability** demo. `MixingController`
  writes `force_parameters` to a store, and `SimbioticsProcess` reads that same
  store as an input. Neither class imports the other. Between t = 600 and
  1200 s the controller switches the Brownian mixing off, and the cells' mean
  speed collapses. This is the Vivarium idea in one file: models coupled only
  through typed, shared state.

**Checklist**
```bash
pytest -q tests/test_composites.py
python - <<'EOF'
import yaml, process_bigraph as pb
from viva_simbiotics.core import build_core
doc = yaml.safe_load(open("viva_simbiotics/composites/stress_test_controlled.composite.yaml"))
c = pb.Composite({"state": doc["state"]}, core=build_core())
for _ in range(6):
    c.run(300.0); s = c.state["stores"]; print(s["time"], s["force_parameters"], round(s["mean_speed"], 3))
EOF
```

---

## Step 8 - The study: reproduce Figure 9 (Layer 5)

**Goal:** the paper's figure, regenerated from this code, with a verdict.

`workspace/studies/fig9-stress-test/`:

- `run_sweep.py` runs all 21 models with a fixed wall-clock budget on
  2 threads (the paper used "two cores of a single node"). It writes one CSV
  per model: world time vs execution time.
- `plot_fig9.py` produces `charts/fig9_reproduction.png` (the paper's
  layout), `charts/throughput_vs_paper.png` (Rust vs the Java numbers
  digitised from the published figure) and `charts/comparison.csv`.
- `study.yaml` holds the question, result, interpretation and verdict, in the
  same v4 schema as viva-biofilm's studies.

**Checklist (Mac)**
```bash
cargo build --release --examples -p simbiotics-core   # -p: a plain cargo build of the pyo3 crate fails to link on macOS; maturin builds that one
python workspace/studies/fig9-stress-test/run_sweep.py --budget 90 --threads 2   # ~35 min
python workspace/studies/fig9-stress-test/plot_fig9.py
vivarium-workbench serve --workspace . --port 8099                              # browse it
```

---

## Step 9 - The rest of Simbiotics (milestones 2-8)

Every other science module of Simbiotics was ported with the same recipe:
1. Read the Java.
2. Write the update rule down.
3. Port it.
4. Port its `VER_*` test.
5. Accept its Java field names in the spec.

`ROADMAP.md` is the checklist. This step explains the four design decisions
that hold the larger engine together. Each is worth understanding before you
add your own modules.

### 9.1 Run/apply becomes "behaviours return effects"

Java calls `run()` on every behaviour of every cell, then `apply()` on all of
them. Each cell therefore reacts to the same snapshot of the world. In Rust a
behaviour's `run` receives:
* a read-only `Ctx`: positions, neighbours, bonds and other cells' states;
* its own cell's *future* buffers: intracellular chemicals and states;
* the extracellular field.

Anything else is pushed as an `Effect`: grow, divide, kill, add a bond, push
a node, spawn a cell, add or remove a behaviour, and so on. The world commits
all effects after every cell has run (`World::biology`), so the synchronous
semantics hold without any locking.

```rust
// behaviour.rs - the whole of ConstantGrowth and Mitosis
Kind::ConstantGrowth { rate, deviation } => {
    let dm = dt * (*rate - *rate * *deviation + rng.next_f64() * 2.0 * *rate * *deviation);
    s.fx.push(Effect::ChangeMass(me, dm));
}
Kind::Mitosis => if ctx.ready_to_divide(me) { s.fx.push(Effect::Divide(me)) },
```

### 9.2 Nodes, agents, bonds

Java's `Geometry` (a sphere) is the physics unit, and an agent owns one or
more of them. The port keeps three flat tables (`agent.rs`):

* `nodes`: spheres with position, velocity, mass and boundary contact.
* `agents`: cells or EPS, each with node indices, behaviours, states,
  intracellular chemicals and rod state.
* `bonds`: springs between nodes or to a surface point. These cover adhesion,
  rod spines and chain links.

A rod is two nodes plus an unbreakable-ish spine bond. A chain is N nodes
plus N-1 links. Physics never needs to know which kind of cell it is
pushing. Only the rod collision pass (segment-segment) and division do.

### 9.3 Chemistry on a grid

`StandardDiffusion` runs on the leaves of an octree. At a fixed depth that is
a uniform grid of `2^depth` voxels per axis, so `chemistry.rs` uses a flat
array with a quantity/future double buffer, solved in parallel. Membranes,
secretors, Gillespie and ODE systems all read committed values and write
futures. "chemical" states mirror intracellular chemicals, so a GRN, a
membrane and a diffusion field all act on the same molecules.

### 9.4 Models are data - including Simbiotics' own

The Java `Library` registers every module under a string key. The spec
loader (`spec.rs`, reference in `SPEC.md`) uses the same keys and field names.
`simbiotics_json.rs` rewrites the GUI's `{"id", "data"}` tree into a spec, so
**the example models shipped with Simbiotics run unchanged**:

```bash
cargo run --release --example run_model -- crates/simbiotics-core/tests/data/models/coaggregation.json 10 2 out/
```

```python
from viva_simbiotics.schema import load_world
w = load_world("crates/simbiotics-core/tests/data/models/12_triggers.json")
w.run_until(60.0)
print(w.population(), w.colours()[:3])
```

In Vivarium the same file plugs straight into `SimbioticsProcess` via
`config: {model_file: ...}`. See `composites/coaggregation.composite.yaml`.

**Checklist**
- [ ] `cargo test -p simbiotics-core --release` passes: 99 tests, including the
      Simbiotics example models and the verification ports.
- [ ] Run two example models with `run_model` and open the CSVs their exporters wrote.
- [ ] Load `coaggregation.composite.yaml` with `build_core()` and watch `bonds` rise.

---

## Step 10 - Figure 10: spheres vs rods

`workspace/studies/fig10-spheres-vs-rods/` reruns the paper's second
benchmark. It compares 100 000 spherical cells with 100 000 rods, suspended
and mixed by Brownian motion, on 2 threads. The rods are the Java model
`StressTest_Planktonic100thouCapsules`: two end spheres joined by a spine,
colliding as capsules.

```bash
cargo build --release --examples -p simbiotics-core
python workspace/studies/fig10-spheres-vs-rods/run_fig10.py --budget 600
python workspace/studies/fig10-spheres-vs-rods/plot_fig10.py
```

The point to take away is the paper's own: rods cost several times more
per cell than spheres. A rod is two nodes plus a spring, and its contacts
are segment-segment tests. The ratio is similar in the port and in Java.
