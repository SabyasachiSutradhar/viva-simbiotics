"""Model description -> Rust World.

A Simbiotics *model* in Java is a class whose ``build()`` calls ``define*``
methods, or a JSON file written by the Simbiotics GUI/workbench. Here a
model is either

* a **spec dict** (YAML-friendly, so it can sit inside a process-bigraph
  composite) - the format is documented in ``docs/SPEC.md``; or
* a **Simbiotics GUI model** (``examples/models/*.json`` from Simbiotics
  1.1), passed as a file path or as the parsed dict.

Both are parsed in Rust (``simbiotics_core::spec``), so Python and Rust
always agree on what a model means. A minimal spec::

    spec = {
        "domain": {"size": [x, y, z]},                 # defineWorldSize
        "boundaries": {"y": {"min": "solid", "max": "inactive"}, "x": "cyclical"},
        "constants": {"TIME_STEP": 0.1},              # Constants.defineConstant
        "forces": [{"type": "collisions"},             # definePhysics(StandardPhysics(...))
                   {"type": "brownian", "constant": 2.4},
                   {"type": "friction", "constant": 2.0}],
        "species": [{"name": "species_a", "diameter": 1.0,      # defineCellSpecies
                     "behaviours": [{"type": "constant_growth", "rate": 0.01},
                                    {"type": "mitosis"}]}],
        "populations": [{"species": "species_a", "count": 1000}],  # definePopulation
        "seed": 1, "threads": 2,
    }
"""
from __future__ import annotations

import json
import pathlib
import warnings

from viva_simbiotics import simbiotics_core


#: The repository root (the folder holding ``pyproject.toml``).
REPO_ROOT = pathlib.Path(__file__).resolve().parents[1]


def resolve_path(path) -> pathlib.Path:
    """A model file path as given, or else relative to the repository root, so
    ``crates/...`` works from any working directory (an IDE often runs from
    ``tests/`` or the script's folder)."""
    p = pathlib.Path(path).expanduser()
    if p.is_absolute() or p.exists():
        return p
    q = REPO_ROOT / p
    if q.exists():
        return q
    raise FileNotFoundError(f"model file '{path}' not found in {pathlib.Path.cwd()} or {REPO_ROOT}")


def load_world(spec):
    """Build a ``simbiotics_core.World`` from a spec dict, a Simbiotics GUI
    model dict, JSON text, or a path to a ``.json`` file."""
    if isinstance(spec, pathlib.Path) or (isinstance(spec, str) and spec.strip().endswith(".json")):
        text = resolve_path(spec).read_text()
    elif isinstance(spec, str):
        text = spec
    else:
        text = json.dumps(spec)
    world = simbiotics_core.World.from_json(text)
    # The engine collects non-fatal notes while building the model (an alias it
    # resolved, a quirk constant it ignored). Nothing read them before, so they
    # were invisible to every caller.
    for note in world.warnings():
        warnings.warn(f"simbiotics: {note}", RuntimeWarning, stacklevel=2)
    return world


def suspension_skin(x: float, cells: int) -> float:
    """Verlet skin for a dilute suspension (mirrors ``models::suspension_skin``):
    half the radius of the sphere holding one cell, clamped to [3, 25] um.
    A port-only performance knob; results do not depend on it."""
    import math

    rho = max(cells, 1) / (x ** 3)
    r = (3.0 / (4.0 * math.pi * rho)) ** (1.0 / 3.0)
    return min(max(r / 2.0, 3.0), 25.0)


def stress_test_spec(x: float, cells: int, seed: int = 1, threads: int = 2) -> dict:
    """``BETA_both_x{X}_c{C}`` (Figure 9) as a spec dict."""
    return {
        "domain": {"size": [x, x, x]},
        "constants": {"TIME_STEP": 0.1, "SPACE_BETWEEN_CELLS": 0.5, "PORT_NEIGHBOUR_SKIN": suspension_skin(x, cells)},
        "forces": [
            {"type": "collisions"},
            {"type": "brownian", "constant": 2.4},
            {"type": "friction", "constant": 2.0},
        ],
        "species": [{"name": "species_a", "diameter": 1.0}],
        "populations": [{"species": "species_a", "count": int(cells)}],
        "seed": seed,
        "threads": threads,
    }


def fig10_spec(kind: str, x: float = 1000.0, cells: int = 100000, seed: int = 1, threads: int = 2) -> dict:
    """Figure 10 suspensions (``StressTest_Planktonic100thouCapsules`` and its
    sphere counterpart) as a spec dict; ``kind`` is "rods" or "spheres"."""
    rods = kind == "rods"
    forces = (
        [{"type": "collisions_extended", "max_range": 5.0}, {"type": "interactions"}] if rods else [{"type": "collisions"}]
    ) + [{"type": "brownian", "constant": 1.2}, {"type": "friction", "constant": 2.0}]
    morphology = (
        {"type": "bacillus", "radius": 0.5, "ends": [[0, 0, 0], [3, 0, 0]]} if rods else {"type": "sphere", "diameter": 1.0}
    )
    return {
        "domain": {"size": [x, x, x]},
        "constants": {"TIME_STEP": 0.1, "SPAWN_BOUNDARY_MARGIN": 10.0, "SPACE_BETWEEN_CELLS": 3.0,
                      "INITIAL_VOLUME_VARIATION": 0.2, "PORT_NEIGHBOUR_SKIN": suspension_skin(x, cells)},
        "forces": forces,
        "species": [{"name": "species_a", "morphology": morphology}],
        "populations": [{"species": "species_a", "count": int(cells)}],
        "seed": seed,
        "threads": threads,
    }
