"""Layer 2: the pyo3 bindings expose the Rust engine faithfully."""
import math

import pytest

from viva_simbiotics import simbiotics_core
from viva_simbiotics.schema import load_world


def test_world_builds_steps_and_reports():
    w = simbiotics_core.World((50.0, 50.0, 50.0), 1)
    w.define_constant("TIME_STEP", 0.1)
    w.add_force("collisions")
    w.add_force("brownian", 2.4)
    w.add_force("friction", 2.0)
    w.add_species("a", 1.0)
    w.populate("a", 100)
    w.run_steps(10)
    assert w.population() == 100
    assert w.time() == pytest.approx(1.0)
    assert len(w.positions()) == len(w.radii()) == 100
    # Volume-consistent default: mass == volume == (4/3) pi r^3, density 1.
    v = 4 / 3 * math.pi * 0.5 ** 3
    assert w.masses()[0] == pytest.approx(v)
    assert w.volumes()[0] == pytest.approx(v)


def test_java_integer_division_quirk_is_available_as_an_opt_in():
    """PORT_SPHERE_MASS_PREFACTOR = 1 reproduces Java's mass = pi r^3."""
    w = simbiotics_core.World((50.0, 50.0, 50.0), 1)
    w.define_constant("TIME_STEP", 0.1)
    w.define_constant("PORT_SPHERE_MASS_PREFACTOR", 1.0)
    w.add_species("a", 1.0)
    w.populate("a", 1)
    assert w.masses()[0] == pytest.approx(math.pi / 8)
    # ... and the volume is unchanged by the prefactor, which is exactly why
    # the Java convention implies a density of 3/4
    assert w.volumes()[0] == pytest.approx(4 / 3 * math.pi * 0.5 ** 3)


def test_runs_are_deterministic_for_a_seed():
    def run():
        w = simbiotics_core.World.stress_test(200.0, 500, 9)
        w.run_steps(50)
        return sorted(zip(w.cell_ids(), w.positions()))
    assert run() == run()


def test_bad_names_raise_value_error():
    w = simbiotics_core.World((10.0, 10.0, 10.0))
    with pytest.raises(ValueError):
        w.add_force("antigravity", 1.0)
    with pytest.raises(ValueError):
        w.set_boundary("q", "min", "solid")
    with pytest.raises(ValueError):
        w.populate("nobody", 3)


def test_force_constant_can_change_at_runtime():
    w = simbiotics_core.World((50.0, 50.0, 50.0), 2)
    w.add_force("brownian", 2.4)
    assert w.set_force_constant("brownian", 0.0) == 1
    w.add_species("a", 1.0)
    w.spawn_at("a", (0.0, 0.0, 0.0))
    w.run_steps(100)
    assert w.positions()[0] == (0.0, 0.0, 0.0)  # no noise, no motion


def test_growth_and_mitosis_through_bindings():
    w = simbiotics_core.World((40.0, 40.0, 40.0), 1)
    w.define_constant("TIME_STEP", 0.1)
    w.add_force("collisions")
    w.add_species("g", 1.0, 1.0, 0.01, 0.0, True)
    w.populate("g", 5)
    w.run_until(200.0)
    assert w.population() > 5


def test_rods_chemistry_and_readbacks():
    w = simbiotics_core.World.fig10("rods", 200.0, 50, 3)
    w.run_steps(5)
    ends = w.rod_ends()
    assert len(ends) == 50 and all(e is not None for e in ends)
    assert w.bond_count() == 50  # one spine per rod
    assert all(k == "spine" for _, _, k in w.bonds())
    w2 = simbiotics_core.World((20.0, 20.0, 20.0), 1)
    w2.add_force("collisions_nonspecific", params='{"p_adhesion": 1, "range_factor": 3, "spring_constant": 1}')
    assert w2.forces() == ["collisions_nonspecific"]


def test_measurements():
    w = simbiotics_core.World.stress_test(100.0, 500, 2)
    assert w.optical_density(1.0, 1.0) > 0.0
    assert w.aggregate_sizes() == []
    h = w.biofilm_height()
    assert len(h) == 3


def test_set_velocity_and_stability_override():
    w = load_world({"domain": {"size": 100}, "constants": {"TIME_STEP": 0.01},
                    "species": [{"name": "a", "diameter": 1.0}],
                    "cells": [{"species": "a", "position": [0, 0, 0]}]})
    w.set_velocity(w.cell_ids()[0], (2.0, 0.0, 0.0))
    w.run_steps(100)                                  # no forces: uniform motion
    assert abs(w.positions()[0][0] - 2.0) < 1e-9
    with pytest.raises(ValueError):
        w.set_velocity(999, (0.0, 0.0, 0.0))
    rods = {"domain": {"size": 40}, "constants": {"TIME_STEP": 0.1},
            "forces": [{"type": "interactions"}, {"type": "friction", "constant": 2.0}],
            "species": [{"name": "r", "morphology": {"type": "bacillus", "radius": 0.5, "length": 1.0}}],
            "populations": [{"species": "r", "count": 5}]}
    with pytest.raises(ValueError, match="numerically unstable"):
        load_world(rods)
    rods["constants"]["PORT_SKIP_STABILITY_CHECKS"] = 1
    assert load_world(rods).population() == 5


def test_set_concentration_field_bulk_write_survives_stepping():
    """The bulk field setter must write the `future` buffer and commit.

    The field is double-buffered: writes land in `future` and `commit` copies
    them into `quantity`. A setter that writes `quantity` directly reads back
    correctly from Python and is then silently thrown away by the next step,
    which makes an imposed gradient look installed while having no effect on
    behaviour. This pins that trap."""
    model = {
        "domain": {"size": [100.0, 100.0, 100.0]},
        "boundaries": {"x": "solid", "y": "solid", "z": "solid"},
        "constants": {"TIME_STEP": 0.1},
        "chemicals": [{"name": "A", "diffusion": 0.0, "degradation": 0.0}],
        "diffusion": {"type": "static", "depth": 4},
        "initial_chemicals": [{"chemical": "A", "concentration": 1.0}],
        "species": [{"name": "c",
                     "morphology": {"type": "sphere", "diameter": 1.0},
                     "behaviours": []}],
        "populations": [],
        "seed": 1,
    }
    w = load_world(model)
    (nx, ny, nz), _ = w.concentration_field("A")
    h = 100.0 / nz
    # a linear ramp in z, x varying fastest
    want = []
    for k in range(nz):
        val = 0.1 + 0.019 * (-50.0 + (k + 0.5) * h + 50.0)
        want.extend([val] * (nx * ny))
    w.set_concentration_field("A", want)

    probe = (0.0, 0.0, 40.0)
    before = w.extracellular_concentration("A", probe)
    assert before > 1.5, before                      # the ramp, not the 1.0 initial
    w.spawn_at("c", (0.0, 0.0, 0.0))
    w.run_until(2.0)
    assert w.extracellular_concentration("A", probe) == pytest.approx(before)

    # and the field really is a gradient, not a constant
    low = w.extracellular_concentration("A", (0.0, 0.0, -40.0))
    assert low < before / 3, (low, before)

    # wrong-sized input is rejected rather than silently partially applied
    with pytest.raises(ValueError):
        w.set_concentration_field("A", [1.0, 2.0, 3.0])
