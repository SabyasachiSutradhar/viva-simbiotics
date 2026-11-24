"""Whole-cell bridge: CoarseEcoli pool, divide_cell, and the coupled composite."""
import numpy as np
import process_bigraph as pb

from viva_simbiotics.core import build_core
from viva_simbiotics.schema import load_world
from viva_simbiotics.wholecell import CoarseEcoliPool, make_pool


def _lineage(S, hours=10.0, dt=10.0):
    p = CoarseEcoliPool(seed=1)
    p._append("x", 300.0, 0.07, 0.32, 1.0, [np.inf] * 4)
    births, t = [], 0.0
    while t < hours * 3600:
        r = p.step(["x"], {"glucose": np.array([S])}, dt)
        if r.divide[0]:
            births.append(t)
            p.divide("x", "y"); p.remove("y")
        t += dt
    return np.diff(births[-5:]).mean() / 60, p.phi[0], r.readouts["growth_rate"][0]


def test_growth_laws():
    gen_rich, phi_rich, lam_rich = _lineage(5.0)
    gen_poor, phi_poor, lam_poor = _lineage(0.01)
    assert 25 < gen_rich < 35                  # ~30 min doubling in rich medium
    assert gen_poor > 2 * gen_rich             # starved cells grow slower...
    assert phi_poor < phi_rich                 # ...with fewer ribosomes (growth law)


def test_pool_division_conserves_mass_and_rename():
    p = make_pool("coarse_ecoli", {}, seed=3)
    rng = np.random.default_rng(0)
    for i in range(5):
        p.create(str(i), rng)
    m = p.M[p.row["2"]]
    r = p.divide("2", "pending:2")
    assert np.isclose(p.M[p.row["2"]] + p.M[p.row["pending:2"]], m)
    assert np.isclose(p.M[p.row["2"]] / m, r)
    p.rename("pending:2", "9"); p.remove("0")
    assert sorted(p.ids()) == ["1", "2", "3", "4", "9"]
    res = p.step(p.ids(), {"glucose": np.full(5, 1.0)}, 10.0, {"glucose": np.zeros(5)})
    assert np.all(res.uptake["glucose"] <= 1e-12)          # capped: nothing to eat


def test_divide_cell_binding():
    w = load_world({"domain": {"size": [20, 20, 20]}, "boundaries": {"x": "solid", "y": "solid", "z": "solid"},
                    "constants": {"TIME_STEP": 0.05},
                    "forces": [{"type": "collisions_complete"}, {"type": "friction", "constant": 2.0}],
                    "species": [{"name": "b", "morphology": {"type": "sphere", "diameter": 2.0}, "behaviours": []}],
                    "populations": [], "seed": 1})
    a = w.spawn_at("b", (0.0, 0.0, 0.0))
    w.run_until(1.0)
    m = w.masses()[0]
    d = w.divide_cell(a, 0.6)
    masses = dict(zip(w.cell_ids(), w.masses()))
    assert d != a and np.isclose(masses[a], 0.6 * m) and np.isclose(masses[d], 0.4 * m)


def test_bridge_composite_grows_divides_and_eats():
    shape, lo = [10, 20, 10], [-5.0, -10.0, -5.0]
    spec = {"domain": {"size": [10, 20, 10]}, "boundaries": {"x": "solid", "y": "solid", "z": "solid"},
            "constants": {"TIME_STEP": 0.05},
            "forces": [{"type": "collisions_complete"}, {"type": "friction", "constant": 2.0}],
            "species": [{"name": "e", "morphology": {"type": "sphere", "diameter": 2.0},
                         "behaviours": [{"type": "constant_growth", "growth_rate": 0.0, "deviation": 0.0}]}],
            "populations": [], "seed": 1}
    out = ["agent_ids", "agent_positions", "agent_radii", "agent_masses", "divisions"]
    state = {
        "sim": {"_type": "process", "address": "local:SimbioticsProcess", "config": {"spec": spec},
                "inputs": {"cell_growth_rates": ["s", "rates"], "divide_cells": ["s", "divide"]},
                "outputs": {k: ["s", k] for k in out}, "interval": 10.0},
        "wc": {"_type": "process", "address": "local:WholeCellBridge",
               "config": {"model": "coarse_ecoli", "model_config": {}, "mass_per_fg": 4.19 / 400,
                          "bounds_min": lo, "voxel": [1, 1, 1], "shape": shape, "seed": 2},
               "inputs": {"agent_ids": ["s", "agent_ids"], "agent_positions": ["s", "agent_positions"],
                          "agent_masses": ["s", "agent_masses"], "divisions": ["s", "divisions"],
                          "nutrient": ["s", "nutrient"]},
               "outputs": {"cell_growth_rates": ["s", "rates"], "divide_cells": ["s", "divide"],
                           "nutrient_uptake": ["s", "uptake"], "cell_readouts": ["s", "readouts"]},
               "interval": 10.0},
        "field": {"_type": "process", "address": "local:NutrientDiffusion",
                  "config": {"bulk": "diffusive", "diffusion": 50.0, "voxel": [1, 1, 1], "shape": shape},
                  "inputs": {"nutrient": ["s", "nutrient"], "nutrient_uptake": ["s", "uptake"],
                             "agent_positions": ["s", "agent_positions"], "agent_radii": ["s", "agent_radii"]},
                  "outputs": {"nutrient": ["s", "nutrient"], "nutrient_total": ["s", "total"],
                              "colony_mask": ["s", "mask"]}, "interval": 10.0},
        "s": {"nutrient": np.full(shape, 5.0), "uptake": np.zeros(shape), "total": 10000.0, "mask": np.zeros(shape),
              "rates": {}, "divide": {}, "divisions": {}, "readouts": {"ids": []},
              "agent_ids": [], "agent_positions": [], "agent_radii": [], "agent_masses": []},
    }
    sim = pb.Composite({"state": state}, core=build_core())
    w = sim.state["sim"]["instance"].world
    for x in (-2.0, 2.0):
        w.spawn_at("e", (x, -9.0, 0.0))
    sim.run(3600.0)
    s = sim.state["s"]
    assert w.population() >= 4                          # ~2 doublings in an hour
    assert 0 < s["total"] < 10000.0 - 500                # glucose was eaten
    pool = sim.state["wc"]["instance"].pool
    real = [i for i in pool.ids() if not i.startswith("pending:")]
    assert set(real) <= {str(i) for i in w.cell_ids()}
    ro = s["readouts"]
    body = dict(zip(map(str, s["agent_ids"]), s["agent_masses"]))
    for cid, dm in zip(ro["ids"], ro["dry_mass"]):       # bodies track whole-cell dry mass
        assert abs(body[cid] - 4.19 / 400 * dm) < 0.5
