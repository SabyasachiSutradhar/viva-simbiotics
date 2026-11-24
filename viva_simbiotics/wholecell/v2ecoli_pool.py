"""V2EcoliPool - put the full v2ecoli whole-cell model inside Simbiotics cells.

v2ecoli (vivarium-collective/v2ecoli) is vEcoli rebuilt as a process-bigraph
Composite of ~55 processes. Its documented entry point is

    from v2ecoli.composite import make_composite
    composite = make_composite(cache_dir=..., seed=..., features=[])
    composite.run(seconds)

and it needs a ParCa cache (initial_state.json, sim_data_cache.dill,
cache_version.json) built for the same v2ecoli version.

UNTESTED TEMPLATE. The v2ecoli repository was not reachable from the session
that wrote this, so the store paths below follow vEcoli's conventions:

    boundary.external[<mol>]        external concentration, mM      (read by ExchangeData/Metabolism)
    environment.exchange[<mol>]     molecules exchanged this step, counts, negative = uptake
    listeners.mass.dry_mass         fg
    divide                          set True by the division detector

Check them against your checkout (print ``composite.state`` once) and change
``PATHS`` if they differ. Everything else (the bridge, Simbiotics, the field)
is unchanged when you swap this pool in for CoarseEcoliPool.

Cost: one v2ecoli cell runs roughly 10x faster than real time on one core, so
a whole colony of them is a cluster job. v2ecoli's own colony demo runs 1
whole-cell model among 9 cheap surrogates; ``MixedPool`` below does the same.
"""
from __future__ import annotations

import numpy as np

from viva_simbiotics.wholecell.base import CellPool, StepResult

AVOGADRO = 6.02214076e23
MOLAR_MASS = {"glucose": 180.156}                 # g/mol
V2_NAME = {"glucose": "GLC"}                      # our nutrient -> v2ecoli molecule id
PATHS = {
    "external": ("boundary", "external"),
    "exchange": ("environment", "exchange"),
    "dry_mass": ("listeners", "mass", "dry_mass"),
    "divide": ("divide",),
}


def _get(state, path):
    for k in path:
        state = state[k]
    return state


def _set(state, path, value):
    for k in path[:-1]:
        state = state.setdefault(k, {})
    state[path[-1]] = value


class V2EcoliPool(CellPool):
    nutrients = ("glucose",)

    def __init__(self, cache_dir, features=(), seed=0, cell_root=()):
        from v2ecoli.composite import make_composite   # imported lazily: optional dependency
        self.make = lambda s: make_composite(cache_dir=cache_dir, seed=int(s), features=list(features))
        self.root = tuple(cell_root)     # path to the cell inside composite.state, if nested
        self.cells = {}
        self.seed = seed

    def ids(self):
        return list(self.cells)

    def _cell_state(self, comp):
        return _get(comp.state, self.root) if self.root else comp.state

    def create(self, cell_id, rng):
        self.cells[cell_id] = self.make(rng.integers(2**31))

    def step(self, ids, external, dt, uptake_cap=None):
        mass, divide = np.zeros(len(ids)), np.zeros(len(ids), dtype=bool)
        uptake = {n: np.zeros(len(ids)) for n in self.nutrients}
        for k, cid in enumerate(ids):
            comp = self.cells[cid]
            st = self._cell_state(comp)
            for n in self.nutrients:   # g/L -> mM
                _set(st, PATHS["external"] + (V2_NAME[n],), float(external[n][k]) / MOLAR_MASS[n] * 1e3)
                _set(st, PATHS["exchange"] + (V2_NAME[n],), 0)
            comp.run(dt)
            st = self._cell_state(comp)
            for n in self.nutrients:   # counts (negative = uptake) -> fg taken up
                counts = float(_get(st, PATHS["exchange"] + (V2_NAME[n],)))
                uptake[n][k] = -counts / AVOGADRO * MOLAR_MASS[n] * 1e15
            mass[k] = float(_get(st, PATHS["dry_mass"]))
            divide[k] = bool(_get(st, PATHS["divide"]))
        return StepResult(dry_mass=mass, uptake=uptake, divide=divide)

    def divide(self, mother, daughter):
        # As in v2ecoli's colony demo: both daughters restart from a fresh
        # whole-cell state. For true partitioning, call v2ecoli's
        # Division/BulkDivision on the mother's state here instead.
        self.cells[mother] = self.make(hash((mother, "a")) % 2**31)
        self.cells[daughter] = self.make(hash((mother, "b")) % 2**31)
        return 0.5

    def rename(self, old, new):
        self.cells[new] = self.cells.pop(old)

    def remove(self, cell_id):
        self.cells.pop(cell_id, None)


class MixedPool(CellPool):
    """Some cells run an expensive model, the rest a cheap one.

    ``choose(cell_id) -> bool`` picks the expensive model for a new cell;
    daughters stay in their mother's pool."""

    def __init__(self, expensive: CellPool, cheap: CellPool, choose):
        self.pools = (expensive, cheap)
        self.choose = choose
        self.where = {}
        self.nutrients = cheap.nutrients

    def ids(self):
        return list(self.where)

    def create(self, cell_id, rng):
        pool = self.pools[0] if self.choose(cell_id) else self.pools[1]
        pool.create(cell_id, rng)
        self.where[cell_id] = pool

    def step(self, ids, external, dt, uptake_cap=None):
        out = StepResult(np.zeros(len(ids)), {n: np.zeros(len(ids)) for n in self.nutrients},
                         np.zeros(len(ids), dtype=bool), {})
        for pool in self.pools:
            idx = [k for k, c in enumerate(ids) if self.where[c] is pool]
            if not idx:
                continue
            sub = lambda d: None if d is None else {n: np.asarray(v)[idx] for n, v in d.items()}
            r = pool.step([ids[k] for k in idx], sub(external), dt, sub(uptake_cap))
            out.dry_mass[idx], out.divide[idx] = r.dry_mass, r.divide
            for n in self.nutrients:
                out.uptake[n][idx] = r.uptake[n]
            out.readouts.setdefault("whole_cell", np.zeros(len(ids)))[idx] = 1.0 if pool is self.pools[0] else 0.0
        return out

    def divide(self, mother, daughter):
        pool = self.where[mother]
        self.where[daughter] = pool
        return pool.divide(mother, daughter)

    def rename(self, old, new):
        pool = self.where.pop(old)
        self.where[new] = pool
        pool.rename(old, new)

    def remove(self, cell_id):
        self.where.pop(cell_id).remove(cell_id)


__all__ = ["V2EcoliPool", "MixedPool", "PATHS"]
