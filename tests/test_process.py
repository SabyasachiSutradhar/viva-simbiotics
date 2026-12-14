"""Layer 3: SimbioticsProcess behaves as a process-bigraph Process."""
import pytest
import process_bigraph as pb

from viva_simbiotics.processes.mixing_controller import MixingController
from viva_simbiotics.processes.simbiotics_process import SimbioticsProcess
from viva_simbiotics.schema import stress_test_spec


def make(spec, emit_agents=True):
    return SimbioticsProcess({"spec": spec, "emit_agents": emit_agents}, core=pb.allocate_core())


def test_update_advances_by_interval_and_reports():
    p = make(stress_test_spec(300.0, 200))
    out = p.update({}, 60.0)
    assert out["time"] == pytest.approx(60.0)
    assert out["population"] == 200.0
    assert len(out["agent_positions"]) == 200
    out = p.update({}, 60.0)
    assert out["time"] == pytest.approx(120.0)
    assert out["execution_time"] > 0.0


def test_emit_agents_false_keeps_ports_empty():
    out = make(stress_test_spec(300.0, 200), emit_agents=False).update({}, 6.0)
    assert out["agent_positions"] == [] and out["population"] == 200.0


def test_force_parameters_input_reaches_the_engine():
    spec = stress_test_spec(300.0, 300, seed=5)
    still = make(spec)
    moving = make(spec)
    a = still.update({"force_parameters": {"brownian": 0.0}}, 30.0)
    b = moving.update({"force_parameters": {}}, 30.0)
    assert a["mean_speed"] < 0.1 * b["mean_speed"]


def test_mixing_controller_schedule():
    c = MixingController({"force": "brownian", "schedule": [[0, 2.4], [600, 0.0], [1200, 2.4]]},
                         core=pb.allocate_core())
    assert c.initial_state() == {"force_parameters": {"brownian": 2.4}}
    vals = [c.update({}, 60.0)["force_parameters"]["brownian"] for _ in range(25)]
    assert vals[8] == 2.4 and vals[9] == 0.0 and vals[19] == 2.4  # t = 540, 600, 1200


def test_growth_rates_input_drives_division():
    spec = {
        "domain": {"size": [30.0, 30.0, 30.0]}, "seed": 1, "constants": {"TIME_STEP": 0.1},
        "forces": [{"type": "collisions"}, {"type": "friction", "constant": 2.0}],
        "species": [{"name": "a", "diameter": 1.0,
                     "behaviours": [{"type": "constant_growth", "growth_rate": 0.0, "deviation": 0},
                                    {"type": "mitosis"}]}],
        "populations": [{"species": "a", "count": 5}],
    }
    p = make(spec)
    assert p.update({}, 600.0)["population"] == 5.0
    out = p.update({"growth_rates": {"a": 0.002}}, 1200.0)
    assert out["population"] > 5.0
    p.update({"growth_rates": {"all": 0.0}}, 1.0)
    n = p.update({}, 1200.0)["population"]
    assert p.update({}, 1200.0)["population"] == n


def test_death_rates_input_kills_cells():
    # random_death is a port extension, so the model runs in updated mode.
    # Temperature 0 switches the thermal noise off: the cells sit still and
    # only the death rate matters.
    spec = {
        "domain": {"size": [100.0, 100.0, 100.0]}, "seed": 1, "constants": {"TIME_STEP": 0.1},
        "mode": "updated", "dynamics": {"viscosity": 1.0, "temperature": 0.0},
        "forces": [],
        "species": [{"name": "a", "diameter": 1.0, "behaviours": [{"type": "random_death", "rate": 0.0}]}],
        "populations": [{"species": "a", "count": 500}],
    }
    p = make(spec)
    assert p.update({}, 100.0)["population"] == 500.0
    n = p.update({"death_rates": {"all": 0.01}}, 100.0)["population"]
    assert 120 < n < 250          # ~500 * e^-1 = 184
