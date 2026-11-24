"""Layer 4: the composites build and run inside process-bigraph."""
import pathlib

import process_bigraph as pb
import pytest
import yaml

from viva_simbiotics.core import build_core
from viva_simbiotics.processes.mixing_controller import MixingController
from viva_simbiotics.processes.simbiotics_process import SimbioticsProcess

COMPOSITES = pathlib.Path(__file__).resolve().parents[1] / "viva_simbiotics" / "composites"


def composite(name):
    doc = yaml.safe_load((COMPOSITES / f"{name}.composite.yaml").read_text())
    return pb.Composite({"state": doc["state"]}, core=build_core())


def test_core_registers_processes():
    core = build_core()
    assert core.link_registry["SimbioticsProcess"] is SimbioticsProcess
    assert core.link_registry["MixingController"] is MixingController


def test_stress_test_composite_runs():
    c = composite("stress_test")
    c.run(120.0)
    stores = c.state["stores"]
    assert stores["time"] == pytest.approx(120.0)
    assert stores["population"] == 3907.0


def test_colony_growth_composite_grows():
    c = composite("colony_growth")
    c.run(1200.0)
    stores = c.state["stores"]
    assert stores["population"] > 20.0
    assert len(stores["agent_positions"]) == int(stores["population"])


def test_controller_composite_switches_mixing_off():
    c = composite("stress_test_controlled")
    c.run(540.0)
    speed_on = c.state["stores"]["mean_speed"]
    c.run(600.0)  # now inside the 600-1200 s "no mixing" window
    speed_off = c.state["stores"]["mean_speed"]
    assert c.state["stores"]["force_parameters"]["brownian"] == 0.0
    assert speed_off < 0.5 * speed_on


def test_coaggregation_composite_forms_bonds():
    c = composite("coaggregation")
    c.run(3.0)
    stores = c.state["stores"]
    assert stores["population"] == 1000.0
    assert stores["bonds"] > 100.0
    assert "IPTG" in stores["chemicals"]
