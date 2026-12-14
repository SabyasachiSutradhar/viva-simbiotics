"""SimbioticsProcess - the Rust Simbiotics World as a process-bigraph Process.

How Vivarium drives it
----------------------
A process-bigraph ``Process`` declares typed **ports** (``inputs()`` /
``outputs()``). A composite wires each port to a **store** in a shared state
tree. Every ``interval`` (here: simulated seconds) the engine calls
``update(state, interval)`` with the current values of the input stores and
applies the returned dict to the output stores.

Inside ``update`` we just advance the long-lived Rust ``World`` by
``interval`` simulated seconds (many internal Simbiotics ``TIME_STEP``s) and
report observables. The Rust world never sees Vivarium; Vivarium never sees
the Rust internals. That separation is what lets other processes (a
controller, a chemistry model, an analysis step) compose with Simbiotics.

Configuration
-------------
* ``spec`` - a spec dict (``docs/SPEC.md``) or a Simbiotics GUI model dict;
* ``model_file`` - or a path to either kind of ``.json`` model;
* ``emit_agents`` - emit per-cell arrays (expensive for 10^5+ cells);
* ``output_dir`` - where the model's exporters write CSVs (optional);
* ``initial_velocities`` - ``[[vx, vy, vz], ...]`` in the order the spec's
  ``cells`` are listed (= ``cell_ids()`` order at t = 0), set on every node of
  each cell before the first step (validation cases start from a known state);
* ``initial_eps_levels`` - ``[e, ...]`` in the same order, the per-cell
  ``eps_level`` read by ``eps_adhesion`` / ``site_adhesion``;
* ``emit_detail`` - also emit ``agent_velocities``, ``agent_ends``,
  ``bond_counts`` and ``eps_positions`` (off by default: they cost a pass over
  every cell, bond and EPS particle).

Port semantics
--------------
* ``overwrite[...]`` ports replace the store value each update (absolute
  readings such as ``time`` or ``population``).
* ``force_parameters`` / ``constants`` inputs let another process change the
  physics at runtime, e.g. a controller that ramps the Brownian "mixing"
  constant (see ``composites/stress_test_controlled.composite.yaml``).
* ``growth_rates`` input: ``{species_name: rate}`` (or ``{"all": rate}``) sets
  the ``constant_growth`` rate of living and future cells each update.
* ``death_rates`` input: the same for the ``random_death`` rate (1/s).
* ``cell_growth_rates`` input: ``{cell_id (str): rate}`` sets the
  ``constant_growth`` rate (mass/s) of individual cells, e.g. from a per-cell
  nutrient model such as ``MonodKinetics``. Applied after ``growth_rates``.
  Daughters inherit the absolute rate, so a controller must reset them.
* ``cell_specific_growth_rates`` input: ``{cell_id (str): mu}`` (1/s) switches
  those cells' ``constant_growth`` to specific mode, adding dt * mu * mass
  per step; daughters inherit mu (``MonodKinetics`` with
  ``growth_output: specific``). Applied after ``cell_growth_rates``.
* ``agent_volumes`` / ``agent_masses`` report each cell's volume (um^3) and mass.
* ``cell_eps_rates`` input: ``{cell_id (str): rate}`` sets the ``eps_secretion``
  rate (inert volume/s) of individual cells, so an EPS model outside Simbiotics
  controls how much matrix each cell lays down (EPS as discrete particles).
* ``cell_eps_synthesis_rates`` input: ``{cell_id (str): rate}`` sets each
  cell's EPS *amount* synthesis rate, which the engine integrates into the
  ``eps_capsule`` shell and splits with the mass at division. Distinct from
  ``cell_eps_rates`` above: that one spawns free EPS particles, this one
  thickens the cell's own capsule.
* ``cell_eps_levels`` input: ``{cell_id (str): level}`` sets each cell's
  ``eps_level``, the factor ``eps_adhesion`` / ``site_adhesion`` scale bond
  strength and rate by (e.g. from ``PlateNutrientEPS``). Applied every update;
  daughters inherit the mother's level until the next update.
* ``cell_secretion_rates`` input: the same, but for the ``secretor`` behaviour,
  which puts the chemical named by the config entry ``secreted_chemical`` into
  the diffusing field (EPS as a local concentration). This is the port a
  whole-cell model drives when matrix is modelled as a field.
* ``agent_growth_rates`` output: ``{cell_id (str): specific growth rate, 1/s}``.
  The engine stores growth as mass per second; this port divides by the cell's
  mass to give (dm/dt)/m. **Seconds are the base time unit everywhere in this
  package** - ``interval``, ``TIME_STEP``, every rate. Convert to 1/h only when
  you print or plot. ``eps_count`` is the number of matrix particles.
* ``divide_cells`` input: ``{mother_id (str): ratio}`` divides those cells at
  the start of the update, the mother keeping ``ratio`` of its volume (for an
  external cell-cycle model such as a whole-cell model). ``divisions`` output
  reports ``{daughter_id: mother_id}`` for the divisions made this update.
* ``chemicals`` reports total quantity per chemical; ``bonds`` the number of
  bonds (adhesion, rod spines...).
* With ``emit_detail``: ``agent_velocities`` is each cell's velocity (um/s;
  for a rod, its first end node - use ``agent_ends`` over time for both caps),
  ``agent_ends`` each rod's two end-node positions (``None`` for spheres),
  ``bond_counts`` the stored bonds by kind (``spine``, ``surface``, ...) plus
  ``site`` (live ``site_adhesion`` bonds), ``site_formed`` and ``site_ended``.
"""
from __future__ import annotations

from process_bigraph import Process

from viva_simbiotics.schema import load_world


class SimbioticsProcess(Process):
    config_schema = {
        "spec": "tree",
        "model_file": {"_type": "string", "_default": ""},
        "emit_agents": {"_type": "boolean", "_default": True},
        "output_dir": {"_type": "string", "_default": ""},
        # which chemical the `cell_secretion_rates` input drives
        "secreted_chemical": {"_type": "string", "_default": "eps"},
        "initial_velocities": {"_type": "list", "_default": []},
        "initial_eps_levels": {"_type": "list", "_default": []},
        "emit_detail": {"_type": "boolean", "_default": False},
    }

    def initialize(self, config):
        model_file = config.get("model_file") or ""
        self.world = load_world(model_file if model_file else config["spec"])
        self.emit_agents = bool(config.get("emit_agents", True))
        self.emit_detail = bool(config.get("emit_detail", False))
        self._divisions = {}   # daughter id -> mother id, from the last update
        if config.get("output_dir"):
            self.world.set_output_dir(config["output_dir"])
        ids = list(self.world.cell_ids())
        velocities = config.get("initial_velocities") or []
        if len(velocities) > len(ids):
            raise ValueError(f"initial_velocities has {len(velocities)} entries "
                             f"for {len(ids)} cells")
        for cid, v in zip(ids, velocities):
            self.world.set_velocity(int(cid), tuple(float(x) for x in v))
        eps = config.get("initial_eps_levels") or []
        if len(eps) > len(ids):
            raise ValueError(f"initial_eps_levels has {len(eps)} entries for {len(ids)} cells")
        if eps:
            self.world.set_cell_eps_levels([int(c) for c in ids[:len(eps)]], [float(e) for e in eps])

    def inputs(self):
        return {
            "force_parameters": "map[string,float]",  # {"brownian": 1.2, "friction": 2.0}
            "constants": "map[string,float]",         # {"COLLISION_SPRING_CONSTANT": 50}
            "growth_rates": "map[string,float]",      # {"species_a": 0.001} or {"all": 0.001}
            "death_rates": "map[string,float]",       # {"species_a": 1e-4} or {"all": 1e-4}, per second
            "cell_growth_rates": "map[float]",        # {"17": 0.002, ...} per cell id, mass per second
            "cell_specific_growth_rates": "map[float]",  # {"17": 3.8e-4, ...} per cell id, 1/s (inherited by daughters)
            "divide_cells": "map[float]",             # {"17": 0.5, ...} mother id -> volume ratio kept
            "cell_eps_rates": "map[float]",           # {"17": 0.02, ...} per cell id, inert volume per second
            "cell_eps_levels": "map[float]",          # {"17": 0.6, ...} per cell id, eps_level (eps_/site_adhesion)
            "cell_eps_synthesis_rates": "map[float]", # {"17": 1e-4, ...} per cell id, EPS amount per second (eps_capsule)
            "cell_secretion_rates": "map[float]",     # {"17": 1.0, ...} per cell id, quantity per second into the field
        }

    def outputs(self):
        # The port set is static (does not depend on config); with
        # emit_agents=False the per-cell ports just carry empty lists.
        return {
            "time": "overwrite[float]",
            "population": "overwrite[float]",
            "total_mass": "overwrite[float]",
            "mean_speed": "overwrite[float]",
            "execution_time": "overwrite[float]",
            "bonds": "overwrite[float]",
            "chemicals": "overwrite[map[string,float]]",
            "agent_ids": "overwrite[list]",
            "agent_species": "overwrite[list]",
            "agent_positions": "overwrite[list]",
            "agent_radii": "overwrite[list]",
            "agent_volumes": "overwrite[list]",
            "agent_masses": "overwrite[list]",
            "agent_growth_rates": "overwrite[map[float]]",
            "divisions": "overwrite[map[string]]",
            "eps_count": "overwrite[float]",
            "agent_velocities": "overwrite[list]",
            "agent_ends": "overwrite[list]",
            "bond_counts": "overwrite[map[float]]",
            "eps_positions": "overwrite[list]",
        }

    def initial_state(self):
        return self._readout()

    def _specific_growth_rates(self):
        """{cell id: (dm/dt)/m in 1/s} - the engine keeps mass per second.

        Base unit is the second, as everywhere else in this package. Multiply
        by 3600 at the point of display if you want 1/h."""
        w = self.world
        return {
            str(cid): (float(rate) / float(mass) if mass > 0 else 0.0)
            for cid, rate, mass in zip(w.cell_ids(), w.cell_growth_rates(), w.masses())
        }

    def _readout(self):
        w = self.world
        agents = self.emit_agents
        return {
            "time": float(w.time()),
            "population": float(w.population()),
            "total_mass": float(w.total_mass()),
            "mean_speed": float(w.mean_speed()),
            "execution_time": float(w.execution_seconds()),
            "bonds": float(w.bond_count()),
            "chemicals": {c: float(w.total_chemical(c)) for c in w.chemical_names()},
            "agent_ids": list(w.cell_ids()) if agents else [],
            "agent_species": list(w.cell_species()) if agents else [],
            "agent_positions": [list(p) for p in w.positions()] if agents else [],
            "agent_radii": list(w.radii()) if agents else [],
            "agent_volumes": list(w.volumes()) if agents else [],
            "agent_masses": list(w.masses()) if agents else [],
            "agent_growth_rates": self._specific_growth_rates() if agents else {},
            "divisions": dict(self._divisions),
            "eps_count": float(w.eps_count()),
            **self._detail(),
        }

    def _detail(self):
        if not self.emit_detail:
            return {"agent_velocities": [], "agent_ends": [], "bond_counts": {},
                    "eps_positions": []}
        w = self.world
        counts: dict[str, float] = {}
        for _a, _b, kind in w.bonds():
            counts[kind] = counts.get(kind, 0.0) + 1.0
        formed, ended = w.site_bond_events()
        counts.update(site=float(w.site_bond_count()),
                      site_formed=float(formed), site_ended=float(ended))
        return {
            "agent_velocities": [list(v) for v in w.velocities()],
            "agent_ends": [None if e is None else [list(e[0]), list(e[1])]
                           for e in w.rod_ends()],
            "bond_counts": counts,
            "eps_positions": [list(p) for p in w.eps_positions()],
        }

    def update(self, state, interval):
        state = state or {}
        for kind, value in (state.get("force_parameters") or {}).items():
            self.world.set_force_constant(kind, float(value))
        for name, value in (state.get("constants") or {}).items():
            self.world.define_constant(name, float(value))
        for species, rate in (state.get("growth_rates") or {}).items():
            self.world.set_growth_rate(float(rate), None if species == "all" else species)
        for species, rate in (state.get("death_rates") or {}).items():
            self.world.set_death_rate(float(rate), None if species == "all" else species)
        sec = state.get("cell_secretion_rates") or {}
        if sec:
            self.world.set_cell_secretion_rates(
                [int(k) for k in sec], [float(v) for v in sec.values()],
                self.config["secreted_chemical"])
        eps = state.get("cell_eps_rates") or {}
        if eps:
            self.world.set_cell_eps_rates([int(k) for k in eps], [float(v) for v in eps.values()])
        levels = state.get("cell_eps_levels") or {}
        if levels:
            self.world.set_cell_eps_levels([int(k) for k in levels], [float(v) for v in levels.values()])
        synth = state.get("cell_eps_synthesis_rates") or {}
        if synth:
            self.world.set_cell_eps_synthesis_rates(
                [int(k) for k in synth], [float(v) for v in synth.values()])
        per_cell = state.get("cell_growth_rates") or {}
        if per_cell:
            self.world.set_cell_growth_rates([int(k) for k in per_cell], [float(v) for v in per_cell.values()])
        per_cell_mu = state.get("cell_specific_growth_rates") or {}
        if per_cell_mu:
            self.world.set_cell_specific_growth_rates([int(k) for k in per_cell_mu],
                                                      [float(v) for v in per_cell_mu.values()])
        self._divisions = {}
        divide = state.get("divide_cells") or {}
        if divide:
            # A cell that died or divided earlier this step is gone, and asking
            # for it again is normal. An id that is not a cell at all is a
            # caller's bug, and used to be swallowed by the same `except`.
            live = {int(i) for i in self.world.cell_ids()}
            for mother, ratio in divide.items():
                if int(mother) not in live:
                    continue
                try:
                    daughter = self.world.divide_cell(int(mother), float(ratio))
                except ValueError:
                    # alive but could not divide (no room): legitimate
                    continue
                self._divisions[str(daughter)] = str(mother)
        self.world.run_until(self.world.time() + float(interval))
        return self._readout()
