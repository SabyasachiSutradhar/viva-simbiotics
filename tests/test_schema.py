"""The spec dict -> World loader."""
import pytest

from viva_simbiotics.schema import load_world, stress_test_spec


def test_stress_test_spec_matches_rust_preset():
    from viva_simbiotics import simbiotics_core

    a = load_world(stress_test_spec(300.0, 800, seed=4))
    b = simbiotics_core.World.stress_test(300.0, 800, 4)
    a.run_steps(20)
    b.run_steps(20)
    assert sorted(zip(a.cell_ids(), a.positions())) == sorted(zip(b.cell_ids(), b.positions()))


def test_boundaries_constants_and_cells():
    w = load_world({
        "domain": {"size": 20},
        "boundaries": {"x": "cyclical", "y": {"min": "solid", "max": "inactive"}},
        "constants": {"TIME_STEP": 0.05, "COLLISION_ELASTICITY": 0.0},
        "forces": [{"type": "gravity", "constant": 1.0}],
        "species": [{"name": "s", "diameter": 2.0}],
        "cells": [{"species": "s", "position": [0, 5, 0]}],
    })
    assert w.dt() == pytest.approx(0.05)
    assert w.radii() == [1.0]
    w.run_until(10.0)
    x, y, z = w.positions()[0]
    assert y == pytest.approx(-10.0 + 1.0)  # fell onto the (inelastic) solid floor


def test_unknown_behaviour_is_rejected():
    with pytest.raises(ValueError, match="warp_drive"):
        load_world({"domain": {"size": 10}, "species": [{"name": "s", "behaviours": [{"type": "warp_drive"}]}]})


def test_simbiotics_gui_model_file_loads():
    w = load_world("crates/simbiotics-core/tests/data/models/coaggregation.json")
    assert w.population() == 1000
    assert w.bounds() == ((-10.0, -20.0, -10.0), (10.0, 20.0, 10.0))
    w.set_threads(2)
    w.run_until(0.5)
    assert w.bond_count() > 0


def test_full_behaviour_set_from_spec():
    w = load_world({
        "domain": {"size": 30},
        "constants": {"TIME_STEP": 0.1},
        "chemicals": [{"name": "X", "diffusion": 1.0, "degradation": 0.0}],
        "diffusion": {"depth": 2},
        "behaviours": [{"behaviour_id": "make", "behaviour_type": "differential_equations",
                        "species_list": "X", "parameters": "k = 2", "equations": [{"id": "X", "equation": "k"}]}],
        "species": [{"name": "s", "behaviours": ["make", {"type": "run_tumble", "run_force": 1.0}]}],
        "cells": [{"species": "s", "position": [0, 0, 0]}],
    })
    w.run_until(1.0)
    assert w.intracellular("X")[0] == pytest.approx(2.0)
    assert w.total_chemical("X") == pytest.approx(2.0)


def test_unstable_diffusion_is_refused():
    spec = {
        "domain": {"size": 10},
        "constants": {"TIME_STEP": 0.1},
        "chemicals": [{"name": "X", "diffusion": 100.0}],
        "diffusion": {"depth": 3},           # h = 1.25 um -> D dt / h^2 = 6.4 > 1/6
    }
    with pytest.raises(ValueError, match="stability limit"):
        load_world(spec)
    spec["chemicals"][0]["diffusion"] = 1.0  # 0.064: fine
    load_world(spec)


def test_model_paths_work_from_any_folder(tmp_path, monkeypatch):
    monkeypatch.chdir(tmp_path)              # as when an IDE runs tests from elsewhere
    w = load_world("crates/simbiotics-core/tests/data/models/coaggregation.json")
    assert w.population() > 0
    with pytest.raises(FileNotFoundError, match="not found"):
        load_world("no/such/model.json")
