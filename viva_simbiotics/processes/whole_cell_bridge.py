"""WholeCellBridge - a whole-cell model inside every Simbiotics cell (Vivarium process).

The counterpart of v2ecoli's ``EcoliWCM`` colony bridge. Simbiotics keeps the
bodies (position, contact, adhesion, mass); a ``CellPool`` (see
``viva_simbiotics/wholecell``) keeps what is inside each cell. Every interval:

    1. bookkeeping: daughters made by Simbiotics last update take over the
       state that was set aside for them when their mother divided;
    2. each cell reads the nutrient in its voxel (its ``boundary.external``);
    3. the pool advances every cell by one interval;
    4. what the cells took up is removed from the field (``nutrient_uptake``);
    5. each body is grown so its mass follows the whole-cell dry mass
       (``cell_growth_rates``; mass_body = mass_per_fg * dry mass);
    6. cells whose whole-cell model says "divide" are split: the pool splits
       the internal state, and ``divide_cells`` asks Simbiotics to split the
       body with the same ratio.

So the whole-cell model owns the cell cycle and metabolism, and Simbiotics owns
space. The species in the Simbiotics spec should have ``constant_growth`` (the
bridge sets its rate) and no ``mitosis`` (the bridge decides divisions).

Ports
-----
inputs:  agent_ids, agent_positions, agent_masses, divisions (from SimbioticsProcess)
         nutrient (field, g/L)
outputs: cell_growth_rates, divide_cells        -> SimbioticsProcess
         nutrient_uptake                         -> NutrientDiffusion
         cell_readouts {"ids": [...], <name>: [...]}, for analysis
"""
from __future__ import annotations

import numpy as np
from process_bigraph import Process

from viva_simbiotics.processes.monod_kinetics import voxel_index
from viva_simbiotics.wholecell import make_pool

PENDING = "pending:"


class WholeCellBridge(Process):
    config_schema = {
        "model": {"_type": "string", "_default": "coarse_ecoli"},
        "model_config": "tree",
        "nutrient": {"_type": "string", "_default": "glucose"},
        "mass_per_fg": {"_type": "float", "_default": 0.01},   # Simbiotics mass units per fg dry mass
        "bounds_min": {"_type": "list[float]", "_default": [0.0, 0.0, 0.0]},
        "voxel": {"_type": "list[float]", "_default": [1.0, 1.0, 1.0]},
        "shape": {"_type": "list[integer]", "_default": [1, 1, 1]},
        "max_uptake_fraction": {"_type": "float", "_default": 0.9},
        "seed": {"_type": "integer", "_default": 0},
    }

    def initialize(self, config):
        self.pool = make_pool(config["model"], config.get("model_config") or {}, config["seed"])
        self.rng = np.random.default_rng(config["seed"])
        self.h = np.asarray(config["voxel"], dtype=float)
        self.shape = tuple(int(n) for n in config["shape"])
        self.bmin = np.asarray(config["bounds_min"], dtype=float)
        self.voxel_volume = float(np.prod(self.h))
        self.pending_age = {}

    def inputs(self):
        return {"agent_ids": "list", "agent_positions": "list", "agent_masses": "list",
                "divisions": "map[string]", "nutrient": "node"}

    def outputs(self):
        return {"cell_growth_rates": "overwrite[map[float]]", "divide_cells": "overwrite[map[float]]",
                "nutrient_uptake": "overwrite[node]", "cell_readouts": "overwrite[node]"}

    def update(self, state, interval):
        pool, nut = self.pool, self.config["nutrient"]
        field = np.asarray(state["nutrient"], dtype=float)
        ids = [str(i) for i in state["agent_ids"]]
        if not ids:
            return {"cell_growth_rates": {}, "divide_cells": {}, "nutrient_uptake": np.zeros(self.shape),
                    "cell_readouts": {"ids": []}}
        pos = np.asarray(state["agent_positions"], dtype=float).reshape(-1, 3)
        body_mass = dict(zip(ids, np.asarray(state["agent_masses"], dtype=float)))
        where = dict(zip(ids, pos))

        # 1. bookkeeping
        for daughter, mother in (state.get("divisions") or {}).items():
            key = PENDING + str(mother)
            if key in set(pool.ids()):
                pool.rename(key, str(daughter))
                self.pending_age.pop(key, None)
        alive = set(ids)
        for cid in list(pool.ids()):
            if cid.startswith(PENDING):
                self.pending_age[cid] = self.pending_age.get(cid, 0) + 1
                # Drop it if its mother is gone (it will never be born), or if
                # Simbiotics has not divided that cell in three steps. Without
                # the first test a motherless pending cell kept being placed at
                # another cell's position, so it read the wrong local nutrient.
                if cid[len(PENDING):] not in alive or self.pending_age[cid] > 3:
                    pool.remove(cid); self.pending_age.pop(cid)
            elif cid not in alive:
                pool.remove(cid)
        known = set(pool.ids())
        for cid in ids:
            if cid not in known:
                pool.create(cid, self.rng)
        step_ids = ids + [c for c in pool.ids() if c.startswith(PENDING)]
        # every pending cell's mother is alive (checked above), so `where` has
        # an entry for each of these; the default is only for a cell added
        # between the prune and here
        step_pos = np.array([where.get(c[len(PENDING):] if c.startswith(PENDING) else c, pos[0])
                             for c in step_ids])

        # 2. local environment and what each cell could find in its voxel
        flat = np.ravel_multi_index(voxel_index(step_pos, self.bmin, self.h, self.shape).T, self.shape)
        S = np.maximum(field.ravel()[flat], 0.0)
        crowd = np.bincount(flat, minlength=field.size)[flat]
        cap = self.config["max_uptake_fraction"] * S * self.voxel_volume / crowd

        # 3. advance every cell's internal model
        res = pool.step(step_ids, {nut: S}, float(interval), {nut: cap})

        # 4. uptake -> field (g/L = fg/um^3)
        up = np.minimum(np.maximum(res.uptake[nut], 0.0), cap)
        uptake = np.bincount(flat, weights=up / self.voxel_volume, minlength=field.size).reshape(self.shape)

        # 5. bodies follow the whole-cell dry mass; 6. divisions
        k = self.config["mass_per_fg"]
        rates, divide = {}, {}
        for n, cid in enumerate(step_ids):
            if cid.startswith(PENDING):
                continue
            if res.divide[n]:
                divide[cid] = float(pool.divide(cid, PENDING + cid))
                self.pending_age[PENDING + cid] = 0
                rates[cid] = 0.0
            else:
                rates[cid] = max(k * res.dry_mass[n] - body_mass[cid], 0.0) / interval

        n_real = len(ids)
        readouts = {"ids": ids, "dry_mass": res.dry_mass[:n_real].tolist(), "nutrient": S[:n_real].tolist(),
                    "uptake": up[:n_real].tolist()}
        for name, arr in res.readouts.items():
            readouts[name] = np.asarray(arr)[:n_real].tolist()
        return {"cell_growth_rates": rates, "divide_cells": divide,
                "nutrient_uptake": uptake, "cell_readouts": readouts}
