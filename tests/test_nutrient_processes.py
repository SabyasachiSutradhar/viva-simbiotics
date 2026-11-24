"""MonodKinetics, NutrientDiffusion and per-cell growth rates."""
import numpy as np
import process_bigraph as pb

from viva_simbiotics.processes.monod_kinetics import MonodKinetics
from viva_simbiotics.processes.nutrient_diffusion import NutrientDiffusion
from viva_simbiotics.schema import load_world


def _monod(**kw):
    cfg = {"mu_max": 1e-3, "ks": 0.1, "yield": 2.0, "bounds_min": [0, 0, 0],
           "voxel": [1, 1, 1], "shape": [4, 4, 4]}
    cfg.update(kw)
    return MonodKinetics(cfg, core=pb.allocate_core())


def test_monod_rate_and_uptake():
    p = _monod()
    field = np.full((4, 4, 4), 0.1)        # S = Ks -> mu = mu_max / 2
    out = p.update({"agent_ids": [7], "agent_positions": [[1.5, 1.5, 1.5]],
                    "agent_volumes": [4.0], "nutrient": field}, 10.0)
    assert np.isclose(out["cell_mu"]["7"], 5e-4)
    assert np.isclose(out["cell_growth_rates"]["7"], 5e-4 * 4.0)
    # uptake = mu V dt / Y, in concentration units of a 1 um^3 voxel
    assert np.isclose(out["nutrient_uptake"][1, 1, 1], 5e-4 * 4 * 10 / 2)
    assert np.isclose(out["nutrient_uptake"].sum(), out["nutrient_uptake"][1, 1, 1])


def test_monod_cannot_eat_more_than_is_there():
    p = _monod(ks=1e-6)
    field = np.full((4, 4, 4), 1e-3)
    out = p.update({"agent_ids": [1, 2], "agent_positions": [[0.5] * 3, [0.6] * 3],
                    "agent_volumes": [100.0, 100.0], "nutrient": field}, 100.0)
    assert out["nutrient_uptake"][0, 0, 0] <= 0.9 * 1e-3 + 1e-15
    assert out["cell_mu"]["1"] < 1e-3


def test_diffusion_conserves_and_spreads():
    for mode in ("diffusive", "well_mixed"):
        p = NutrientDiffusion({"bulk": mode, "diffusion": 1.0, "diffusion_colony": 0.1,
                               "voxel": [1, 1, 1], "shape": [6, 6, 6]}, core=pb.allocate_core())
        s = np.zeros((6, 6, 6)); s[0, 0, 0] = 1.0
        out = p.update({"nutrient": s, "nutrient_uptake": np.zeros_like(s),
                        "agent_positions": [], "agent_radii": []}, 5.0)
        assert np.isclose(out["nutrient"].sum(), 1.0)
        assert out["nutrient"][0, 0, 0] < 1.0 and out["nutrient"].min() >= 0


def test_well_mixed_liquid_and_colony_gradient():
    shape = [4, 20, 4]
    p = NutrientDiffusion({"bulk": "well_mixed", "diffusion_colony": 0.2, "bounds_min": [0, 0, 0],
                           "voxel": [1, 1, 1], "shape": shape}, core=pb.allocate_core())
    s = np.full(shape, 1.0)
    pos = [[x + 0.5, 3.0, z + 0.5] for x in range(4) for z in range(4)]   # colony up to y = 4
    uptake = np.zeros(shape); uptake[:, :4, :] = 0.5
    out = p.update({"nutrient": s, "nutrient_uptake": uptake, "agent_positions": pos,
                    "agent_radii": [1.0] * len(pos)}, 10.0)
    prof = out["nutrient"].mean(axis=(0, 2))
    assert out["colony_mask"][:, :4, :].all() and not out["colony_mask"][:, 5:, :].any()
    assert np.allclose(prof[5:], prof[-1])            # liquid is uniform
    assert prof[0] < prof[3] < prof[-1]               # depleted towards the base


def test_set_cell_growth_rates_per_cell():
    w = load_world({"domain": {"size": [20, 20, 20]}, "boundaries": {"x": "solid", "y": "solid", "z": "solid"},
                    "constants": {"TIME_STEP": 0.05},
                    "forces": [{"type": "collisions_complete"}, {"type": "friction", "constant": 2.0}],
                    "species": [{"name": "b", "morphology": {"type": "sphere", "diameter": 2.0},
                                 "behaviours": [{"type": "constant_growth", "growth_rate": 0.0, "deviation": 0.0}]}],
                    "populations": [], "seed": 1})
    a = w.spawn_at("b", (-5.0, 0.0, 0.0)); b = w.spawn_at("b", (5.0, 0.0, 0.0))
    m0 = dict(zip(w.cell_ids(), w.masses()))
    assert w.set_cell_growth_rates([a], [0.1]) == 1
    w.run_until(10.0)
    m1 = dict(zip(w.cell_ids(), w.masses()))
    assert np.isclose(m1[a] - m0[a], 1.0, rtol=0.02) and m1[b] == m0[b]


def test_per_cell_eps_rate_and_matrix():
    """EPS secretion is controllable per cell and reports back."""
    w = load_world({"domain": {"size": [20, 20, 20]},
                    "boundaries": {"x": "solid", "y": "solid", "z": "solid"},
                    "constants": {"TIME_STEP": 0.05, "EPS_DEFAULT_DIAMETER": 0.6,
                                  "EPS_BONDS_TO_CELLS": 1},
                    "forces": [{"type": "collisions_complete"}, {"type": "interactions"},
                               {"type": "friction", "constant": 2.0}],
                    "species": [{"name": "b", "morphology": {"type": "sphere", "diameter": 1.0},
                                 "behaviours": [{"type": "eps_secretion", "growth_rate": 0.0,
                                                 "deviation": 0.0, "volume_threshold": 0.113,
                                                 "max_secretions": 1e9, "forms_bonds": 1}]}],
                    "populations": [], "seed": 1})
    a = w.spawn_at("b", (-3.0, 0.0, 0.0))
    b = w.spawn_at("b", (3.0, 0.0, 0.0))
    assert w.eps_count() == 0
    assert w.set_cell_eps_rates([a], [1e-3]) == 1      # only cell a secretes
    w.run_until(1200.0)
    n_a = w.eps_count()
    assert n_a > 0
    # all the matrix is near cell a, none near b
    xs = [p[0] for p in w.eps_positions()]
    assert max(xs) < 0.0
    w.set_cell_eps_rates([a], [0.0])                   # switch it off
    w.run_until(2400.0)
    assert w.eps_count() == n_a


def test_set_force_constant_species_pairs():
    w = load_world({"domain": {"size": [20, 20, 20]},
                    "boundaries": {"x": "solid", "y": "solid", "z": "solid"},
                    "constants": {"TIME_STEP": 0.05},
                    "forces": [{"type": "collisions_complete"},
                               {"type": "species_pairs", "range": 0.8,
                                "pairs": [{"a": "b", "b": "b", "strength": 0.0}]},
                               {"type": "friction", "constant": 2.0}],
                    "species": [{"name": "b", "morphology": {"type": "sphere", "diameter": 1.0},
                                 "behaviours": []}],
                    "populations": [], "seed": 1})
    for x in (-0.6, 0.6):
        w.spawn_at("b", (x, 0.0, 0.0))
    assert w.set_force_constant("species_pairs", 5.0) == 1
    w.run_until(20.0)
    p = w.positions()
    assert abs(p[0][0] - p[1][0]) < 1.4          # pulled into contact


def _eps_field_spec(behaviours, forces, seed=1):
    return {"domain": {"size": [20, 20, 20]},
            "boundaries": {"x": "solid", "y": "solid", "z": "solid"},
            "constants": {"TIME_STEP": 0.02, "SPACE_BETWEEN_CELLS": 0.5},
            "chemicals": [{"name": "eps", "diffusion": 1.0, "degradation": 0.5}],
            "diffusion": {"mode": "standard", "depth": 5},
            "forces": forces,
            "species": [{"name": "ecoli", "morphology": {"type": "sphere", "diameter": 1.0},
                         "behaviours": behaviours}],
            "populations": [], "seed": seed}


def test_eps_field_halo_is_steep_and_conserved():
    """A secreting cell sits in an exp(-r/lambda)/r halo, lambda = sqrt(D/k)."""
    w = load_world(_eps_field_spec(
        [{"type": "secretor", "chemical": "eps", "rate": 1.0}],
        [{"type": "collisions_complete"}, {"type": "friction", "constant": 2.0}]))
    w.spawn_at("ecoli", (0.0, 0.0, 0.0))
    w.run_until(300.0)
    # steady state: production = degradation
    assert np.isclose(w.total_extracellular("eps"), 1.0 / 0.5, rtol=0.02)
    c = [w.extracellular_concentration("eps", (r, 0.0, 0.0)) for r in (0.0, 1.25, 2.5, 5.0)]
    assert c[0] > c[1] > c[2] > c[3] > 0
    assert c[1] / c[0] < 0.15          # down to <15% within ~one cell diameter
    assert c[3] / c[0] < 0.01          # essentially gone by 5 um
    # the interpolated read the force uses is smoother but tracks the same halo
    s = w.extracellular_concentration_interpolated("eps", (1.25, 0.0, 0.0))
    assert 0 < s < c[0]


def test_chemical_adhesion_is_local():
    """Two patches, one force: only the patch that secretes holds together."""
    forces = [{"type": "collisions_complete"},
              {"type": "chemical_adhesion", "chemical": "eps", "range": 1.0,
               "strength": 6.0, "half": 0.09, "hill": 2.0},
              {"type": "brownian", "constant": 2.0},
              {"type": "friction", "constant": 2.0}]
    spec = _eps_field_spec([], forces)
    spec["species"] = [
        {"name": "secretor", "morphology": {"type": "sphere", "diameter": 1.0},
         "behaviours": [{"type": "secretor", "chemical": "eps", "rate": 1.0}]},
        {"name": "silent", "morphology": {"type": "sphere", "diameter": 1.0}, "behaviours": []},
    ]
    w = load_world(spec)
    for x in (-1.1, 0.0, 1.1):
        for y in (-1.1, 0.0, 1.1):
            w.spawn_at("secretor", (x - 6.0, y, 0.0))
            w.spawn_at("silent", (x + 6.0, y, 0.0))
    w.run_until(300.0)
    pos, sp = np.array(w.positions()), np.array(w.cell_species())
    rg = {}
    for i, name in enumerate(w.species_names()):
        q = pos[sp == i]
        if len(q):
            rg[name] = float(np.sqrt(((q - q.mean(0)) ** 2).sum(1).mean()))
    assert rg["secretor"] < 3.0        # matrix between them -> stuck
    assert rg["silent"] > 5.0          # same force, no matrix -> gone


def test_chemical_adhesion_needs_the_chemical_to_exist():
    import pytest
    with pytest.raises(Exception):
        load_world(_eps_field_spec(
            [], [{"type": "chemical_adhesion", "chemical": "nope", "range": 1.0,
                  "strength": 1.0, "half": 0.1}]))


def test_set_cell_secretion_rates():
    w = load_world(_eps_field_spec(
        [{"type": "secretor", "chemical": "eps", "rate": 0.0}],
        [{"type": "collisions_complete"}, {"type": "friction", "constant": 2.0}]))
    a = w.spawn_at("ecoli", (-4.0, 0.0, 0.0))
    w.spawn_at("ecoli", (4.0, 0.0, 0.0))
    w.run_until(60.0)
    assert w.total_extracellular("eps") == 0.0
    assert w.set_cell_secretion_rates([a], [1.0], "eps") == 1     # only cell a
    w.run_until(360.0)
    assert np.isclose(w.total_extracellular("eps"), 2.0, rtol=0.05)
    assert (w.extracellular_concentration("eps", (-4.0, 0.0, 0.0))
            > 50 * w.extracellular_concentration("eps", (4.0, 0.0, 0.0)))
