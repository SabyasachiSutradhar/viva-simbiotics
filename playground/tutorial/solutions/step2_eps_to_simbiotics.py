"""Vivarium tutorial, step 2: wire your process to Simbiotics.

Step 1's EpsProducer produced numbers that went nowhere. Now we hand them to
the Simbiotics engine, which turns them into physical matrix particles.

The link needs two things:
  1. a new input port on SimbioticsProcess, `cell_eps_rates`, which calls
     World.set_cell_eps_rates(ids, rates) at the start of each update;
  2. a new output port, `agent_growth_rates`, so EpsProducer can read how fast
     each cell is actually growing.

Both are added in viva_simbiotics/processes/simbiotics_process.py (see the
tutorial doc, docs/TUTORIAL_VIVARIUM_EPS.md, step 2).

The loop closes: Simbiotics -> growth rates -> EpsProducer -> eps rates ->
Simbiotics. Neither process imports the other.

Run: PYTHONPATH=. python playground/tutorial/step2_eps_to_simbiotics.py
"""
import process_bigraph as pb

from viva_simbiotics.core import build_core
from playground.tutorial.solutions.step1_first_process import EpsProducer

BOX = 20.0
N_CELLS = 12
T_END = 4 * 3600.0
INTERVAL = 10.0

spec = {
    "domain": {"size": [BOX, BOX, BOX]},
    "boundaries": {"x": "solid", "y": "solid", "z": "solid"},
    "constants": {
        "TIME_STEP": 0.05,
        "EPS_DEFAULT_DIAMETER": 0.6,      # um, one matrix particle
        "EPS_BONDS_TO_CELLS": 1,          # matrix sticks to cells (port extension)
        "EPS_TO_EPS_SPRING_CONSTANT": 40,
    },
    "forces": [
        {"type": "collisions_complete"},
        {"type": "interactions"},          # the springs that hold bonds together
        {"type": "brownian", "constant": 0.5},
        {"type": "friction", "constant": 2.0},
    ],
    "species": [{
        "name": "ecoli",
        "morphology": {"type": "sphere", "diameter": 1.0},
        "behaviours": [
            # growth_rate 0 here: the rate is set per cell, every update, from
            # outside. volume_threshold is how much matrix accumulates before
            # one particle is released.
            {"type": "eps_secretion", "growth_rate": 0.0, "deviation": 0.0,
             # one particle is released per 0.113 um^3 of matrix, the volume of
             # a 0.6 um sphere - keep these two consistent or the matrix you
             # see will not be the matrix the cell paid for
             "volume_threshold": 0.113, "max_secretions": 1e9, "forms_bonds": 1},
        ],
    }],
    "populations": [],
    "seed": 1,
}

core = build_core()
core.register_link("EpsProducer", EpsProducer)

state = {
    "simbiotics": {
        "_type": "process", "address": "local:SimbioticsProcess",
        "config": {"spec": spec, "emit_agents": True},
        "inputs": {"cell_eps_rates": ["stores", "eps_rates"]},
        "outputs": {"agent_ids": ["stores", "agent_ids"],
                    "agent_growth_rates": ["stores", "growth_rates"],
                    "eps_count": ["stores", "eps_count"],
                    "bonds": ["stores", "bonds"]},
        "interval": INTERVAL,
    },
    "eps": {
        "_type": "process", "address": "local:EpsProducer",
        "config": {"eps_max": 6e-5, "k_slow_per_hour": 0.3},
        "inputs": {"growth_rates": ["stores", "growth_rates"]},
        "outputs": {"eps_rates": ["stores", "eps_rates"]},
        "interval": INTERVAL,
    },
    "stores": {"growth_rates": {}, "eps_rates": {}, "agent_ids": [],
               "eps_count": 0.0, "bonds": 0.0},
}
sim = pb.Composite({"state": state}, core=core)

# Seed the world. Reaching into the engine like this is fine for setup;
# during the run everything goes through ports.
world = sim.state["simbiotics"]["instance"].world
for i in range(N_CELLS):
    x, y = (i % 4 - 1.5) * 1.3, (i // 4 - 1.0) * 1.3
    world.spawn_at("ecoli", (float(x), float(y), 0.0))

print(f"{'t (h)':>6} {'cells':>6} {'EPS':>6} {'bonds':>6}")
for step in range(int(T_END / INTERVAL)):
    sim.run(INTERVAL)
    if (step + 1) % 180 == 0:
        s = sim.state["stores"]
        print(f"{world.time()/3600:6.2f} {len(s['agent_ids']):6d} "
              f"{int(s['eps_count']):6d} {int(s['bonds']):6d}")

print(f"""
What to notice
  * EPS particles appeared because EpsProducer wrote numbers into a store that
    SimbioticsProcess happened to read. No import, no function call.
  * Cells are not growing here, so every growth rate is 0 and every cell
    secretes at eps_max. Step 3 makes growth real.
  * Try setting eps_max to 0 in the config: the matrix disappears, everything
    else is unchanged.
  * 12 cells at 6e-5 um^3/s take ~30 min of simulated time to make one 0.6 um
    particle each. Matrix is slow. Budget simulated hours, not minutes.
""")
