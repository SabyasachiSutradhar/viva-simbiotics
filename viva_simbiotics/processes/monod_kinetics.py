"""MonodKinetics - nutrient-limited growth of individual cells (Vivarium process).

Adapted from ``spatio_flux.processes.monod_kinetics.MonodKinetics``
(vivarium-collective/spatio-flux, Apache-2.0). spatio-flux applies Monod
kinetics to a lumped biomass in each lattice site or particle; here the same
law runs once per Simbiotics cell, reading the nutrient at the cell's position.

For every cell i with biomass (volume) V_i at nutrient concentration S:

    mu_i     = mu_max * S / (Ks + S)          specific growth rate (1/s)
    dV_i/dt  = mu_i * V_i                     growth rate handed to Simbiotics
    uptake_i = mu_i * V_i * dt / Y            nutrient removed from the cell's voxel

``mu_cv`` > 0 gives every cell its own persistent mu_max, drawn from a
log-normal with that coefficient of variation (real generation times vary by
~20 %); without it, cells born together all divide together.

If the cells in a voxel would take more than ``max_uptake_fraction`` of the
nutrient it holds during one interval, their uptake and growth are scaled down
together (mass balance: a cell cannot eat nutrient that is not there).

``growth_output`` chooses what is handed to Simbiotics:

* ``"absolute"`` (default): ``cell_growth_rates`` = mu V (volume/s), held
  constant over the interval; uptake mu V dt / Y. A daughter born during the
  interval inherits its mother's absolute rate, and keeps it in the next
  interval (Monod's map has only the mother's id), so divisions add biomass
  the nutrient did not pay for (Validation A04).
* ``"specific"``: ``cell_specific_growth_rates`` = mu (1/s); Simbiotics adds
  dt mu m per step, so growth compounds and daughters inherit mu. Uptake
  charges the compounded growth, V (exp(mu dt) - 1) / Y, and the cap scales
  that growth (mu is reduced so that exp(mu dt) - 1 shrinks by the factor).

Ports
-----
inputs:  agent_ids, agent_positions, agent_volumes (from SimbioticsProcess),
         nutrient (concentration field, from NutrientDiffusion)
outputs: cell_growth_rates {id: dV/dt}  -> SimbioticsProcess (growth_output "absolute")
         cell_specific_growth_rates {id: mu} -> SimbioticsProcess (growth_output "specific")
         nutrient_uptake   field of concentration removed this interval -> NutrientDiffusion
         cell_mu           {id: mu} (1/s), for analysis
"""
from __future__ import annotations

import numpy as np
from process_bigraph import Process


def voxel_index(positions, bounds_min, h, shape):
    """Voxel (i, j, k) of each position, clipped to the grid."""
    p = (np.asarray(positions, dtype=float).reshape(-1, 3) - np.asarray(bounds_min)) / np.asarray(h)
    idx = np.floor(p).astype(int)
    return np.clip(idx, 0, np.asarray(shape) - 1)


class MonodKinetics(Process):
    config_schema = {
        "mu_max": {"_type": "float", "_default": float(np.log(2) / 1800.0)},  # 1/s (30 min doubling)
        "ks": {"_type": "float", "_default": 0.002},       # half-saturation concentration
        "yield": {"_type": "float", "_default": 1.0},      # biomass volume (um^3) per unit nutrient
        "bounds_min": {"_type": "list[float]", "_default": [0.0, 0.0, 0.0]},
        "voxel": {"_type": "list[float]", "_default": [1.0, 1.0, 1.0]},  # voxel edge lengths (um)
        "shape": {"_type": "list[integer]", "_default": [1, 1, 1]},
        "max_uptake_fraction": {"_type": "float", "_default": 0.9},
        "mu_cv": {"_type": "float", "_default": 0.0},     # cell-to-cell variation of mu_max
        "seed": {"_type": "integer", "_default": 0},
        "growth_output": {"_type": "string", "_default": "absolute"},  # or "specific"
    }

    def initialize(self, config):
        self.h = np.asarray(config["voxel"], dtype=float)
        self.shape = tuple(int(n) for n in config["shape"])
        self.bmin = np.asarray(config["bounds_min"], dtype=float)
        self.voxel_volume = float(np.prod(self.h))
        # A typo here used to fall through to the absolute branch, which reports
        # a growth RATE where the composite expects a SPECIFIC rate: the cells
        # then grow at the wrong rate and nothing says so.
        self.growth_output = config["growth_output"]
        if self.growth_output not in ("absolute", "specific"):
            raise ValueError(
                "growth_output must be 'absolute' or 'specific', "
                f"not {self.growth_output!r}"
            )
        self.factor = {}   # per-cell mu_max multiplier (mu_cv > 0)

    def _factors(self, ids):
        cv = self.config["mu_cv"]
        if cv <= 0:
            return 1.0
        sigma = np.sqrt(np.log(1 + cv**2))
        # drop the cells that are gone, so the cache tracks the population
        # rather than every cell that has ever lived (as PlateNutrientEPS does)
        live = set(ids)
        if len(self.factor) > len(live):
            self.factor = {i: f for i, f in self.factor.items() if i in live}
        out = np.empty(len(ids))
        for n, i in enumerate(ids):
            f = self.factor.get(i)
            if f is None:
                g = np.random.default_rng([int(self.config["seed"]), int(i)])
                f = self.factor[i] = float(g.lognormal(-sigma**2 / 2, sigma))
            out[n] = f
        return out

    def inputs(self):
        return {
            "agent_ids": "list",
            "agent_positions": "list",
            "agent_volumes": "list",
            "nutrient": "node",
        }

    def outputs(self):
        return {
            "cell_growth_rates": "overwrite[map[float]]",
            "cell_specific_growth_rates": "overwrite[map[float]]",
            "nutrient_uptake": "overwrite[node]",
            "cell_mu": "overwrite[map[float]]",
        }

    def update(self, state, interval):
        ids = list(state["agent_ids"])
        field = np.asarray(state["nutrient"], dtype=float)
        uptake = np.zeros(self.shape)
        if not ids:
            return {"cell_growth_rates": {}, "cell_specific_growth_rates": {},
                    "nutrient_uptake": uptake, "cell_mu": {}}
        specific = self.growth_output == "specific"
        vol = np.asarray(state["agent_volumes"], dtype=float)
        ijk = voxel_index(state["agent_positions"], self.bmin, self.h, self.shape)
        flat = np.ravel_multi_index(ijk.T, self.shape)

        s = np.maximum(field.ravel()[flat], 0.0)
        mu = self.config["mu_max"] * self._factors(ids) * s / (self.config["ks"] + s)

        # demand per voxel (concentration units) and the mass-balance cap
        if specific:   # growth compounds over the interval: V (e^{mu dt} - 1)
            demand_cell = vol * np.expm1(mu * interval) / self.config["yield"] / self.voxel_volume
        else:
            demand_cell = mu * vol * interval / self.config["yield"] / self.voxel_volume
        demand = np.bincount(flat, weights=demand_cell, minlength=field.size)
        avail = self.config["max_uptake_fraction"] * np.maximum(field.ravel(), 0.0)
        scale = np.ones(field.size)
        over = demand > avail
        scale[over] = np.where(demand[over] > 0, avail[over] / demand[over], 0.0)
        if specific:
            mu = np.log1p(scale[flat] * np.expm1(mu * interval)) / interval
        else:
            mu = mu * scale[flat]

        uptake = np.bincount(flat, weights=demand_cell * scale[flat], minlength=field.size).reshape(self.shape)
        keys = [str(int(i)) for i in ids]
        if specific:
            return {
                "cell_growth_rates": {},
                "cell_specific_growth_rates": dict(zip(keys, mu.tolist())),
                "nutrient_uptake": uptake,
                "cell_mu": dict(zip(keys, mu.tolist())),
            }
        return {
            "cell_growth_rates": dict(zip(keys, (mu * vol).tolist())),
            "cell_specific_growth_rates": {},
            "nutrient_uptake": uptake,
            "cell_mu": dict(zip(keys, mu.tolist())),
        }
