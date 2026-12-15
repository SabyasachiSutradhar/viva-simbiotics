"""PlateNutrientEPS - well-mixed plate nutrient, per-cell growth and EPS (Vivarium step).

The biology of the agar-plate biofilm model (``playground/biofilm_bacillus_Capsule_EPS.py``;
earlier variants in ``playground/Old_Stuff/``) as a process-bigraph ``Step``, so
the colony runs as a composite: ``SimbioticsProcess`` owns the bodies, bonds and
mechanics; this step owns the nutrient and the cells' growth and EPS. After every
``SimbioticsProcess`` update the step reads the rods and sets what the engine
uses over the next interval:

    S          = n0 * left / n_plate                      plate level, same under every cell
    n_i        = S * exp(-max(y_i - y_floor - r_rod, 0) / decay)
    monod_i    = n_i / (ks + n_i)
    mu_i       = mu_max * monod_i * f_i                    f_i ~ N(1, growth_cv), clipped 0.5-1.5,
                                                           redrawn when the cell divides
    uptake_i   = mu_i * m_i                                carbon the cell takes up (mass/s)
    eps_i      = eps_min + (1 - eps_min) (1 - monod_i)^eps_hill  -> cell_eps_levels
    rate_i     = (1 - eps_i) * uptake_i                    -> cell_growth_rates (mass/s)
    synth_i    = eps_i * uptake_i                          -> cell_eps_synthesis_rates
    left      -= sum_i uptake_i * dt                       one budget: what the cells take up

``eps_i`` is a *fraction diverted*, not an independent demand: a cell spends
``eps_i`` of its uptake on matrix and the rest on biomass, so carbon is
conserved and the plate empties at the same rate whether or not the colony
makes matrix. The synthesis rate therefore peaks at intermediate stress and
falls to zero at both ends - a well-fed cell diverts little, and a wholly
starved cell has nothing to divert. The capsule still thickens in starvation,
because the shell is derived from EPS per unit surface and a cell that is not
growing is not diluting it (see ``simbiotics_core::capsule``).

y_i is the height of the rod centre (mean of its two end caps). A cell whose
mass falls below ``division_drop`` of its last value has divided (the mother
keeps its id) and draws a new f_i.

Why a Step: process-bigraph runs a step after the processes it reads from
update, so the rates and EPS levels are computed from the rods at time t and
used by the engine from t on (no one-interval lag). process-bigraph can run a
step twice for the same state (once at the end of ``Composite.run`` and again
at the start of the next call), so the step is idempotent in the engine time:
a repeat call at the same ``time`` returns the cached update and draws no
nutrient.

Ports
-----
inputs:  time, agent_ids, agent_ends, agent_masses   (SimbioticsProcess, emit_detail on)
outputs: cell_growth_rates {id: mass/s}            -> SimbioticsProcess
         cell_eps_levels   {id: level}             -> SimbioticsProcess
         cell_eps_synthesis_rates {id: amount/s}   -> SimbioticsProcess (eps_capsule)
         plate_level       S at this time, before this interval's draw
         cell_eps          [level, ...] in agent_ids order, for analysis
"""
from __future__ import annotations

import numpy as np
from process_bigraph import Step


def nutrient_at_height(y, plate_level, y_floor, r_rod, decay):
    """Nutrient seen by a cell whose centre is at height `y`: the plate level,
    falling off exponentially with the height above the bottom layer (whose
    centres sit at ``y_floor + r_rod``).

    This is the single definition of the profile: `PlateNutrientEPS.update`
    calls it, and so do the playground scripts that plot it.
    """
    above = np.maximum(np.asarray(y, dtype=float) - y_floor - r_rod, 0.0)
    return plate_level * np.exp(-above / decay)


def eps_level(monod, eps_min_frac, eps_hill):
    """EPS level from the Monod factor: `eps_min` at saturation, rising to 1
    as the nutrient runs out. The single definition, as above."""
    return eps_min_frac + (1 - eps_min_frac) * (1 - np.asarray(monod, dtype=float)) ** eps_hill


class PlateNutrientEPS(Step):
    config_schema = {
        "n0": {"_type": "float", "_default": 1.0},              # plate level at t = 0
        "n_plate": {"_type": "float", "_default": 1e5},         # biomass the plate can feed
        "decay": {"_type": "float", "_default": 0.5},           # um, fall-off with height
        "ks": {"_type": "float", "_default": 0.15},             # Monod half-saturation
        "mu_max": {"_type": "float", "_default": float(np.log(2) / 1200.0)},  # 1/s
        "r_rod": {"_type": "float", "_default": 0.4},           # um
        "y_floor": {"_type": "float", "_default": -25.0},       # um, agar height
        "eps_min_frac": {"_type": "float", "_default": 0.01},
        "eps_hill": {"_type": "float", "_default": 1.0},
        # amount of EPS made per unit of diverted carbon. 1.0 keeps the
        # capsule's `half` parameter in the same units as biomass; raise or
        # lower it to rescale matrix yield without touching the diversion.
        "eps_yield": {"_type": "float", "_default": 1.0},
        "growth_cv": {"_type": "float", "_default": 0.15},
        "division_drop": {"_type": "float", "_default": 0.7},
        "control_dt": {"_type": "float", "_default": 20.0},     # s, the FIRST step only;
        #   after that the draw uses the time elapsed since the last call
        "seed": {"_type": "integer", "_default": 2},
    }

    def describe(self):
        return {
            "summary": "Well-mixed plate nutrient that sets every rod's growth rate "
                       "and EPS level from its height above the agar.",
            "description": (
                "One nutrient pool for the whole plate (level S). A cell's nutrient "
                "falls off exponentially with its centre height above the bottom "
                "layer; Monod growth sets its mass growth rate (with a persistent "
                "per-cell factor), the EPS level rises as growth falls, and the "
                "biomass the cells will make over the next interval is drawn from "
                "the pool. Drives SimbioticsProcess's cell_growth_rates and "
                "cell_eps_levels inputs (EPS scales site_adhesion bonds)."),
            "ports": {
                "time": "engine time (s)",
                "agent_ids": "cell ids, in engine order",
                "agent_ends": "each rod's two end-cap positions (um)",
                "agent_masses": "cell masses (engine mass units)",
                "cell_growth_rates": "per-cell growth rate (mass/s) for the next interval",
                "cell_eps_levels": "per-cell EPS level, also the fraction of uptake diverted to matrix (dimensionless, 0-1)",
                "cell_eps_synthesis_rates": "per-cell EPS synthesis rate (amount/s) for the next interval",
                "plate_level": "plate nutrient level S (dimensionless, n0 at t = 0)",
                "cell_eps": "EPS level per cell in agent_ids order (dimensionless)",
            },
        }

    def initialize(self, config):
        self.left = float(config["n_plate"])
        self.rng = np.random.default_rng(int(config["seed"]))
        self.factor: dict[str, float] = {}
        self.last_mass: dict[str, float] = {}
        self._last_time = None
        self._last_update = None

    def inputs(self):
        return {"time": "overwrite[float]", "agent_ids": "list",
                "agent_ends": "list", "agent_masses": "list"}

    def outputs(self):
        return {"cell_growth_rates": "overwrite[map[float]]",
                "cell_eps_levels": "overwrite[map[float]]",
                "cell_eps_synthesis_rates": "overwrite[map[float]]",
                "plate_level": "overwrite[float]",
                "cell_eps": "overwrite[list]"}

    # -- the model ----------------------------------------------------------
    @property
    def level(self):
        c = self.config
        return c["n0"] * self.left / c["n_plate"]

    def _factors(self, ids, mass):
        c = self.config
        out = np.empty(len(ids))
        for j, (i, m) in enumerate(zip(ids, mass)):
            last = self.last_mass.get(i)
            if last is None or m < c["division_drop"] * last:
                self.factor[i] = float(np.clip(self.rng.normal(1.0, c["growth_cv"]), 0.5, 1.5))
            self.last_mass[i] = m
            out[j] = self.factor[i]
        return out

    def update(self, state):
        t = float(state.get("time") or 0.0)
        if self._last_time is not None and t == self._last_time:
            return self._last_update
        c = self.config
        ids = [str(i) for i in state.get("agent_ids") or []]
        S = self.level
        if not ids:
            upd = {"cell_growth_rates": {}, "cell_eps_levels": {},
                   "cell_eps_synthesis_rates": {}, "plate_level": S, "cell_eps": []}
        else:
            ends = np.array(state["agent_ends"], dtype=float).reshape(-1, 2, 3)
            y = 0.5 * (ends[:, 0, 1] + ends[:, 1, 1])
            mass = np.asarray(state["agent_masses"], dtype=float)
            n = nutrient_at_height(y, S, c["y_floor"], c["r_rod"], c["decay"])
            monod = n / (c["ks"] + n)
            uptake = c["mu_max"] * monod * self._factors(ids, mass) * mass
            eps = eps_level(monod, c["eps_min_frac"], c["eps_hill"])
            # EPS is a DIVERSION of uptake, not a second draw on the plate:
            # matrix and biomass come from the same carbon, so a cell that
            # spends eps_i of its uptake on matrix grows by the rest. Charging
            # synthesis separately would let a starving colony make matrix out
            # of carbon it never took up.
            synth = eps * uptake * c["eps_yield"]
            rate = (1.0 - eps) * uptake
            # Draw against the time that has actually passed since the last
            # call, not a configured constant: `control_dt` had to be kept
            # equal to the SimbioticsProcess interval by hand, and a mismatch
            # drained the plate at the wrong rate without saying so. It is now
            # only the first call's step, before there is an elapsed time.
            dt = c["control_dt"]
            if self._last_time is not None and t > self._last_time:
                dt = t - self._last_time
            # the draw is the UPTAKE, which is what left the plate; how the
            # cells split it between biomass and matrix is their business
            self.left = max(self.left - float(uptake.sum()) * dt, 0.0)
            upd = {"cell_growth_rates": dict(zip(ids, rate.tolist())),
                   "cell_eps_levels": dict(zip(ids, eps.tolist())),
                   "cell_eps_synthesis_rates": dict(zip(ids, synth.tolist())),
                   "plate_level": S, "cell_eps": eps.tolist()}
            alive = set(ids)
            for d in (self.factor, self.last_mass):
                for k in [k for k in d if k not in alive]:
                    del d[k]
        self._last_time, self._last_update = t, upd
        return upd
