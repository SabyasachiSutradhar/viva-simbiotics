"""Vivarium tutorial, step 4: make the matrix DO something, and measure it.

So far EPS has been bookkeeping. A biofilm matrix earns its name by holding
the colony together against flow. Here we close that loop and find the
threshold where a loose clump becomes a biofilm.

An important modelling decision, stated openly
----------------------------------------------
Simbiotics represents EPS as discrete 0.6 um particles. They occupy volume and
bond to each other, but at physiological secretion rates they are far too
sparse to glue a colony: in a 6 h run you get a few hundred particles around a
dozen cells, and almost none of them are touching a cell at the moment a bond
could form. Discrete beads are a poor stand-in for a hydrated gel.

So we do what biofilm models normally do: the matrix is tracked as an amount,
and that amount sets how strongly cells adhere to each other. One process now
writes to two stores - the per-cell secretion rate (so particles still appear,
and you can see the matrix) and a global cohesion strength. That is a modelling
choice, not a law, and you should argue with it.

Run: PYTHONPATH=. python playground/tutorial/step4_matrix_cohesion.py
"""
import numpy as np
import process_bigraph as pb
from process_bigraph import Process

from viva_simbiotics.core import build_core

GROW_HOURS = 3.0          # matrix accumulates (cells quiescent, as in a young microcolony)
WASH_SECONDS = 300.0      # then a hard wash (high Brownian) tests cohesion
INTERVAL = 30.0
EPS_BASE = 6e-5           # um^3/s, the physiological rate from step 1


class MatrixCohesion(Process):
    """Per-cell EPS secretion, and the cohesion that the accumulated matrix buys.

    cohesion = k_cohesion * (matrix volume per cell), saturating. The shape is
    a guess; the point of the exercise is that the guess is explicit and in
    one place."""

    config_schema = {
        "eps_rate": {"_type": "float", "_default": EPS_BASE},
        # Keep this below ~9 at TIME_STEP 0.05. A pair force of ~10 over a
        # 0.8 um range is stiff enough to go unstable and fling cells apart,
        # which looks exactly like "the biofilm fell apart". If cohesion rises
        # and retention gets WORSE, suspect the integrator, not the biology.
        "k_cohesion": {"_type": "float", "_default": 9.0},
        "half_matrix": {"_type": "float", "_default": 1.5},   # um^3 per cell for half-max
        # Spawn visible EPS particles too. Off by default: at these densities
        # the particles wedge between cells and push them apart, which is a
        # real artefact of representing a gel as hard spheres. Turn it on to
        # see that happen - it is worth seeing once.
        "show_particles": {"_type": "boolean", "_default": False},
    }

    def initialize(self, config):
        self.matrix_per_cell = 0.0

    def inputs(self):
        return {"agent_ids": "list", "eps_count": "float"}

    def outputs(self):
        return {"cell_eps_rates": "overwrite[map[float]]",
                "force_parameters": "overwrite[map[string,float]]",
                "matrix_per_cell": "overwrite[float]"}

    def initial_state(self):
        return {"cell_eps_rates": {}, "force_parameters": {}, "matrix_per_cell": 0.0}

    def update(self, state, interval):
        ids = [str(i) for i in state["agent_ids"]]
        c = self.config
        # Matrix is an amount the process integrates itself: um^3 per cell.
        # (Counting spawned particles would work too, but then the number you
        # control and the number you measure drift apart.)
        self.matrix_per_cell += c["eps_rate"] * interval
        cohesion = c["k_cohesion"] * self.matrix_per_cell / (c["half_matrix"] + self.matrix_per_cell)
        rate = c["eps_rate"] if c["show_particles"] else 0.0
        return {
            "cell_eps_rates": {i: rate for i in ids},
            "force_parameters": {"species_pairs": cohesion},
            "matrix_per_cell": self.matrix_per_cell,
        }


def spec():
    return {
        "domain": {"size": [30.0, 30.0, 30.0]},
        "boundaries": {"x": "solid", "y": "solid", "z": "solid"},
        "constants": {"TIME_STEP": 0.05, "SPACE_BETWEEN_CELLS": 0.5,
                      "EPS_DEFAULT_DIAMETER": 0.6, "EPS_BONDS_TO_CELLS": 1,
                      "EPS_TO_EPS_SPRING_CONSTANT": 40},
        "forces": [
            {"type": "collisions_complete"},
            {"type": "interactions"},
            # strength 0 at t=0; MatrixCohesion raises it as matrix accumulates
            {"type": "species_pairs", "range": 0.8,
             "pairs": [{"a": "ecoli", "b": "ecoli", "strength": 0.0}]},
            # gentle while the microcolony sits and builds matrix; the wash
            # below raises this to 3.0
            {"type": "brownian", "constant": 0.05},
            {"type": "friction", "constant": 2.0},
        ],
        "species": [{
            "name": "ecoli",
            "morphology": {"type": "sphere", "diameter": 1.0},
            "behaviours": [{"type": "eps_secretion", "growth_rate": 0.0, "deviation": 0.0,
                            "volume_threshold": 0.113, "max_secretions": 1e9,
                            "forms_bonds": 1}],
        }],
        "populations": [], "seed": 1,
    }


def run(eps_multiplier):
    core = build_core()
    core.register_link("MatrixCohesion", MatrixCohesion)
    state = {
        "simbiotics": {
            "_type": "process", "address": "local:SimbioticsProcess",
            "config": {"spec": spec(), "emit_agents": True},
            "inputs": {"cell_eps_rates": ["stores", "cell_eps_rates"],
                       "force_parameters": ["stores", "force_parameters"]},
            "outputs": {"agent_ids": ["stores", "agent_ids"],
                        "agent_positions": ["stores", "agent_positions"],
                        "eps_count": ["stores", "eps_count"]},
            "interval": INTERVAL,
        },
        "matrix": {
            "_type": "process", "address": "local:MatrixCohesion",
            "config": {"eps_rate": EPS_BASE * eps_multiplier},
            "inputs": {"agent_ids": ["stores", "agent_ids"],
                       "eps_count": ["stores", "eps_count"]},
            "outputs": {"cell_eps_rates": ["stores", "cell_eps_rates"],
                        "force_parameters": ["stores", "force_parameters"],
                        "matrix_per_cell": ["stores", "matrix_per_cell"]},
            "interval": INTERVAL,
        },
        "stores": {"cell_eps_rates": {}, "force_parameters": {}, "agent_ids": [],
                   "agent_positions": [], "eps_count": 0.0, "matrix_per_cell": 0.0},
    }
    sim = pb.Composite({"state": state}, core=core)
    world = sim.state["simbiotics"]["instance"].world
    for x in (-1.1, 0, 1.1):
        for y in (-1.1, 0, 1.1):
            for z in (-0.55, 0.55):
                world.spawn_at("ecoli", (float(x), float(y), float(z)))

    sim.run(GROW_HOURS * 3600)
    s = sim.state["stores"]
    cohesion = s["force_parameters"].get("species_pairs", 0.0)

    # the wash: crank Brownian up and see what is left standing together
    world.set_force_constant("brownian", 3.0)
    world.run_until(world.time() + WASH_SECONDS)
    p = np.array(world.positions())
    rg = float(np.sqrt(((p - p.mean(0)) ** 2).sum(1).mean()))
    return dict(mult=eps_multiplier, eps=world.eps_count(),
                matrix=s["matrix_per_cell"], cohesion=cohesion, rg=rg)


if __name__ == "__main__":
    print(f"{'x rate':>7} {'EPS':>6} {'matrix/cell':>12} {'cohesion':>9} {'Rg after wash':>14}  verdict")
    for mult in (0, 2, 6, 15):
        r = run(mult)
        verdict = "holds together" if r["rg"] < 3.0 else "washed away"
        print(f"{r['mult']:7g} {r['eps']:6d} {r['matrix']:12.3f} {r['cohesion']:9.2f} "
              f"{r['rg']:14.2f}  {verdict}")

    print("""
What to notice
  * There is a threshold, not a gradual trend. Below it the colony disperses;
    above it the colony survives the wash almost unchanged. That sharpness is
    the collective property - no single cell decides to be a biofilm.
  * One process wrote to two different stores, read by the same consumer in
    two different ways (a per-cell map and a global force constant).
  * aggregate_sizes() will NOT show you this: it only counts cell-cell bonds,
    and here cohesion is a force, not a bond. When a built-in metric answers a
    different question from the one you are asking, compute your own from
    world.bonds() / world.positions(). That is most of the work in practice.

Argue with the model
  * cohesion saturating in matrix/cell is a guess. Try a sharp threshold, or
    make cohesion local (cells in a matrix-rich voxel stick, others do not).
  * EPS particles here are steric only. Making them a true gel - a matrix
    concentration field with its own diffusion, like the nutrient field - is
    the better long-term representation, and is a good next project.
""")
