"""PlateNutrientEPS step, and SimbioticsProcess's cell_eps_levels input."""
import numpy as np
import process_bigraph as pb
import pytest

from viva_simbiotics.core import build_core
from viva_simbiotics.processes.plate_nutrient_eps import PlateNutrientEPS

Y_FLOOR = -10.0
R = 0.4


def rods(heights):
    """Flat rods whose centres sit `heights` above the agar."""
    return [[[0.0, Y_FLOOR + h, 0.0], [2.0, Y_FLOOR + h, 0.0]] for h in heights]


def step(**config):
    cfg = {"y_floor": Y_FLOOR, "r_rod": R, "growth_cv": 1e-12, "n_plate": 100.0,
           "control_dt": 10.0}
    cfg.update(config)
    return PlateNutrientEPS(config=cfg, core=build_core())


def test_rates_and_eps_follow_height():
    s = step()
    out = s.update({"time": 0.0, "agent_ids": ["1", "2"],
                    "agent_ends": rods([R, R + 1.6]), "agent_masses": [1.0, 1.0]})
    c = s.config
    n = np.array([1.0, np.exp(-1.6 / c["decay"])])          # S = 1 at t = 0
    monod = n / (c["ks"] + n)
    assert out["plate_level"] == pytest.approx(1.0)
    eps = c["eps_min_frac"] + (1 - c["eps_min_frac"]) * (1 - monod)
    assert out["cell_eps"] == pytest.approx(eps)
    assert out["cell_eps_levels"]["2"] > out["cell_eps_levels"]["1"]   # upper layer stiffer
    # EPS is a diversion of uptake, so growth is what is left after matrix
    uptake = c["mu_max"] * monod
    assert [out["cell_growth_rates"][k] for k in ("1", "2")] == pytest.approx((1 - eps) * uptake)
    assert [out["cell_eps_synthesis_rates"][k] for k in ("1", "2")] == pytest.approx(eps * uptake)
    # the plate pays for the UPTAKE, which is the same whether the carbon
    # ends up as biomass or as matrix
    assert s.left == pytest.approx(100.0 - uptake.sum() * 10.0)


def test_carbon_is_conserved_between_growth_and_matrix():
    """The whole point of the diversion: growth + matrix = uptake, cell by
    cell, so making matrix never creates carbon the plate did not lose."""
    s = step()
    out = s.update({"time": 0.0, "agent_ids": ["1", "2", "3"],
                    "agent_ends": rods([R, R + 1.0, R + 3.0]),
                    "agent_masses": [1.0, 2.0, 0.5]})
    drawn = (100.0 - s.left) / 10.0          # control_dt = 10 s
    made = sum(out["cell_growth_rates"].values()) + sum(out["cell_eps_synthesis_rates"].values())
    assert made == pytest.approx(drawn)


def test_synthesis_peaks_at_intermediate_stress():
    """A well-fed cell diverts little; a wholly starved one has nothing to
    divert. So the absolute synthesis rate is non-monotone in height, even
    though the diverted FRACTION rises all the way up."""
    heights = [R + h for h in np.linspace(0.0, 12.0, 60)]
    ids = [str(i) for i in range(len(heights))]
    s = step(decay=1.0)
    out = s.update({"time": 0.0, "agent_ids": ids, "agent_ends": rods(heights),
                    "agent_masses": [1.0] * len(heights)})
    synth = np.array([out["cell_eps_synthesis_rates"][i] for i in ids])
    frac = np.array([out["cell_eps_levels"][i] for i in ids])
    # the fraction rises monotonically with height
    assert np.all(np.diff(frac) > 0)
    # the rate does not: it rises, peaks inside the range, then falls away
    peak = int(np.argmax(synth))
    assert 0 < peak < len(heights) - 1, f"peak at the edge: {peak}"
    assert synth[-1] < 0.25 * synth[peak], "a starved cell should barely secrete"


def test_repeat_call_at_same_time_draws_nothing():
    s = step()
    state = {"time": 5.0, "agent_ids": ["1"], "agent_ends": rods([R]), "agent_masses": [2.0]}
    first = s.update(state)
    left = s.left
    assert s.update(state) is first
    assert s.left == left
    s.update({**state, "time": 25.0})
    assert s.left < left


def test_eps_levels_reach_the_engine_through_a_composite():
    spec = {
        "domain": {"size": [40.0, 20.0, 40.0]},
        "boundaries": {"x": "solid", "y": "solid", "z": "solid"},
        "constants": {"TIME_STEP": 0.05},
        # cell_eps_levels is a port extension, so the model runs in updated
        # mode, as the agar-plate scripts in playground/ do. Viscosity 2.0
        # keeps the explicit step stable against the spine spring at dt = 0.05.
        "mode": "updated",
        "dynamics": {"viscosity": 2.0, "temperature": 0.0},
        "forces": [{"type": "collisions_complete", "k": 100.0}, {"type": "interactions"}],
        "species": [{"name": "cell",
                     "morphology": {"type": "bacillus", "length": 2.0, "radius": R},
                     "behaviours": [{"type": "constant_growth", "rate": 0.0}]}],
        "cells": [{"species": "cell", "position": [0.0, Y_FLOOR + R, 0.0],
                   "orientation": [1.0, 0.0, 0.0]}],
        "populations": [], "seed": 1,
    }
    doc = {
        "simbiotics": {"_type": "process", "address": "local:SimbioticsProcess",
                       "config": {"spec": spec, "emit_detail": True}, "interval": 10.0,
                       "inputs": {"cell_growth_rates": ["stores", "cell_growth_rates"],
                                  "cell_eps_levels": ["stores", "cell_eps_levels"]},
                       "outputs": {k: ["stores", k] for k in
                                   ("time", "agent_ids", "agent_ends", "agent_masses")}},
        "biology": {"_type": "step", "address": "local:PlateNutrientEPS",
                    "config": {"y_floor": Y_FLOOR, "r_rod": R, "control_dt": 10.0},
                    "inputs": {k: ["stores", k] for k in
                               ("time", "agent_ids", "agent_ends", "agent_masses")},
                    "outputs": {k: ["stores", k] for k in
                                ("cell_growth_rates", "cell_eps_levels", "plate_level", "cell_eps")}},
        "stores": {},
    }
    c = pb.Composite({"state": doc}, core=build_core())
    w = c.state["simbiotics"]["instance"].world
    m0 = float(w.masses()[0])
    c.run(0.0)
    c.run(30.0)
    st = c.state["stores"]
    assert st["time"] == pytest.approx(30.0)
    assert float(w.masses()[0]) > m0                       # the step's growth rate is used
    assert float(w.cell_growth_rates()[0]) > 0.0
    assert st["plate_level"] < 1.0                         # and the plate is drawn down
