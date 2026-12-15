# viva-simbiotics

**Simbiotics** (Naylor et al., *ACS Synth. Biol.* 2017, 6, 1194-1210), the 3D
individual-based simulator of bacterial populations, ported from Java to
**Rust** and wrapped as **process-bigraph (Vivarium)** processes. The layout
mirrors [viva-biofilm](../viva-biofilm): a pure-Rust engine, pyo3 bindings,
Python `Process` classes, YAML composites, and a vivarium-workbench workspace of
studies.

- Engine validation, one composite per process and force: [`Validation/`](Validation/)
- Current biofilm model (agar plate, rods, site bonds and an EPS capsule, as a Vivarium composite): [`playground/biofilm_bacillus_Capsule_EPS.py`](playground/biofilm_bacillus_Capsule_EPS.py). Earlier variants of the same model (EndBonds, SiteBonds 3x1 and 3x3, passive EPS particles) and their output folders are kept in [`playground/Old_Stuff/`](playground/Old_Stuff/); the `RUN` lines in their headers still give their old top-level paths.
- Goal, port structure, base and updated modules, biofilm toy model: [`docs/Overview/viva_simbiotics_overview.pdf`](docs/Overview/viva_simbiotics_overview.pdf)
- How it was built and how to run it: [`docs/TUTORIAL.md`](docs/TUTORIAL.md)
- What is ported, module by module: [`docs/ROADMAP.md`](docs/ROADMAP.md)
- Model format (spec) reference: [`docs/SPEC.md`](docs/SPEC.md)
- Paper figures reproduced: [`fig9-stress-test`](workspace/studies/fig9-stress-test), [`fig10-spheres-vs-rods`](workspace/studies/fig10-spheres-vs-rods)

## What is in the engine

Everything in Simbiotics' science layer:
* **Physics**: spheres, rods, chains and branches; Brownian motion, friction, gravity, Stokes drag, collisions (sphere, capsule and mixed), DLVO, non-specific and Hertzian contact; springs and bonds; solid, cyclical, friction and no-return walls; 2D and 3D.
* **Chemistry**: diffusion and degradation on a grid; sources, sinks and pools; membranes (passive, active, Poisson); secretion and toxicity.
* **Adhesion**: specific site-to-site interactions with cells, surfaces and EPS.
* **Port extensions for rod-shaped cells** (see `docs/SPEC.md` and `docs/WRITEUP_rod_adhesion.md`): `site_adhesion`, persistent bonds between binding sites along the spine with an EPS-scaled attachment rate and force-dependent (Bell) detachment; `rod_harmonic_adhesion`, a harmonic attraction field between rods; `rod_drag_anisotropy`, larger drag across a rod than along it; per-cell EPS levels; per-cap substrate-bond limits.
* **Intracellular dynamics**: Gillespie reactions, ODE networks (exp4j-style equations), Boolean GRNs, SBML core, reporters, states and links.
* **Triggers**: all of Java's conditions and actions.
* **Behaviours**: motility (run-and-tumble, chemotaxis, random walk), conjugation, pressure death, EPS.
* **Measurement**: MSD, VAC, optical density, biofilm height, aggregates, chemostat, bactostat, samplers and exporters.
* **Model loading**: every initial condition, and a loader for Simbiotics' own JSON model files.

Not ported, by design: the GUI, visualisation, cameras, and the distributed
runtime. See `docs/ROADMAP.md`.

## Layout

```
crates/simbiotics-core/   pure Rust engine (no dependencies)
  src/                    world, agent, geometry, morphology, forces, boundary, spatial,
                          chemistry, behaviour, adhesion, motility, capsule, transfer,
                          intracellular, triggers, links, expr, sbml, devices, exporters,
                          schedules, initial, spec, simbiotics_json, models, json, ...
  tests/                  verification ports + one file per milestone + example models
  tests/data/models/      the Simbiotics 1.1 example models (GUI JSON)
  examples/               stress_test (Fig 9/10 runner), run_model, profilers
crates/simbiotics-py/     pyo3 bindings -> viva_simbiotics.simbiotics_core
viva_simbiotics/
  schema.py               spec dict / model file -> Rust World
  processes/              SimbioticsProcess, MonodKinetics, NutrientDiffusion,
                          PlateNutrientEPS, MixingController, WholeCellBridge
  core.py                 build_core(): registers the processes
  composites/             stress_test, colony_growth, stress_test_controlled, coaggregation
tests/                    pytest: bindings, schema, process, composites, nutrient, whole cell
Validation/               one composite per process and force, base and updated modes
playground/               research scripts, including the agar-plate biofilm model
workspace/                studies + investigations (vivarium-workbench)
docs/                     Overview/, Method/, TUTORIAL.md, ROADMAP.md, SPEC.md,
                          PORT_COVERAGE.md, diagrams/
```

## Quick start (macOS)

```bash
cargo test -p simbiotics-core --release              # engine, verification and model tests
cargo run -p simbiotics-core --release --example run_model -- \
    crates/simbiotics-core/tests/data/models/coaggregation.json 10 2 out/
uv venv -p 3.12 .venv && source .venv/bin/activate
uv pip install -e ".[dev]"
maturin develop --release           # from the repository ROOT: builds viva_simbiotics.simbiotics_core
pytest -q                                             # bindings, process, composites
```

## Licence

Simbiotics is GPL-3.0. This port is a derivative work and is released under
**GPL-3.0-or-later** (see `LICENSE`). Original copyright: Jonathan Naylor,
Newcastle University (2016-2018), using parts of CX3D. The example models in
`crates/simbiotics-core/tests/data/models` are copied from Simbiotics 1.1.
