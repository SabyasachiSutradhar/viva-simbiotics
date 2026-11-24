"""Vivarium tutorial, step 3: a four-process composite with real feedback.

Step 2's cells never grew, so every EPS rate was the same. Now we add the two
processes from the nutrient colony, and the growth rate becomes real:

    NutrientDiffusion  --nutrient------->  MonodKinetics
    MonodKinetics      --growth rates---->  SimbioticsProcess  (cells grow, divide)
    MonodKinetics      --uptake---------->  NutrientDiffusion
    SimbioticsProcess  --growth rates---->  EpsProducer        (step 1, unchanged)
    EpsProducer        --eps rates------->  SimbioticsProcess  (matrix appears)

Four processes, one shared store tree, no process importing another. The
EpsProducer from step 1 is reused with no edits at all - that is the point of
the architecture.

The result to look for: as the colony eats its way through the nutrient,
growth falls and EPS production rises. Matrix is a stress response here, which
is roughly what happens in a real E. coli biofilm.

Run: PYTHONPATH=. python playground/tutorial/step3_nutrient_driven_eps.py
"""
import numpy as np
import process_bigraph as pb

from viva_simbiotics.core import build_core
from playground.tutorial.solutions.step1_first_process import EpsProducer

BOX = (16.0, 16.0, 16.0)      # um
VOXEL = 1.0
SHAPE = [int(b / VOXEL) for b in BOX]
LO = [-b / 2 for b in BOX]
S0 = 0.02                      # g/L glucose, uniform at t = 0 (the box holds ~80 cells worth)
MU_MAX = np.log(2) / 1800      # 1/s, 30 min doubling when fed
T_END = 5 * 3600.0
INTERVAL = 10.0

spec = {
    "domain": {"size": list(BOX)},
    "boundaries": {"x": "solid", "y": "solid", "z": "solid"},
    "constants": {"TIME_STEP": 0.05, "SPACE_BETWEEN_CELLS": 0.5,
                  "EPS_DEFAULT_DIAMETER": 0.6, "EPS_BONDS_TO_CELLS": 1,
                  "EPS_TO_EPS_SPRING_CONSTANT": 40},
    "forces": [
        {"type": "collisions_complete"},
        {"type": "interactions"},
        {"type": "brownian", "constant": 0.3},
        {"type": "friction", "constant": 2.0},
    ],
    "species": [{
        "name": "ecoli",
        "morphology": {"type": "sphere", "diameter": 1.0},
        "behaviours": [
            {"type": "constant_growth", "growth_rate": 0.0, "deviation": 0.0},
            {"type": "mitosis"},
            {"type": "eps_secretion", "growth_rate": 0.0, "deviation": 0.0,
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
        "inputs": {"cell_growth_rates": ["stores", "cell_growth_rates"],
                   "cell_eps_rates": ["stores", "eps_rates"]},
        "outputs": {k: ["stores", k] for k in
                    ["agent_ids", "agent_positions", "agent_radii", "agent_volumes",
                     "agent_growth_rates", "eps_count", "bonds", "population"]},
        "interval": INTERVAL,
    },
    "monod": {
        "_type": "process", "address": "local:MonodKinetics",
        "config": {"mu_max": MU_MAX, "ks": 0.004, "yield": 1.0, "mu_cv": 0.15, "seed": 1,
                   "bounds_min": LO, "voxel": [VOXEL] * 3, "shape": SHAPE},
        "inputs": {"agent_ids": ["stores", "agent_ids"],
                   "agent_positions": ["stores", "agent_positions"],
                   "agent_volumes": ["stores", "agent_volumes"],
                   "nutrient": ["stores", "nutrient"]},
        "outputs": {"cell_growth_rates": ["stores", "cell_growth_rates"],
                    "nutrient_uptake": ["stores", "nutrient_uptake"],
                    "cell_mu": ["stores", "cell_mu"]},
        "interval": INTERVAL,
    },
    "diffusion": {
        "_type": "process", "address": "local:NutrientDiffusion",
        "config": {"bulk": "diffusive", "diffusion": 20.0,
                   "bounds_min": LO, "voxel": [VOXEL] * 3, "shape": SHAPE},
        "inputs": {"nutrient": ["stores", "nutrient"],
                   "nutrient_uptake": ["stores", "nutrient_uptake"],
                   "agent_positions": ["stores", "agent_positions"],
                   "agent_radii": ["stores", "agent_radii"]},
        "outputs": {"nutrient": ["stores", "nutrient"],
                    "nutrient_total": ["stores", "nutrient_total"],
                    "colony_mask": ["stores", "colony_mask"]},
        "interval": INTERVAL,
    },
    "eps": {
        "_type": "process", "address": "local:EpsProducer",
        "config": {"eps_max": 6e-5, "k_slow_per_hour": 0.3},
        "inputs": {"growth_rates": ["stores", "agent_growth_rates"]},
        "outputs": {"eps_rates": ["stores", "eps_rates"]},
        "interval": INTERVAL,
    },
    "stores": {
        "nutrient": np.full(SHAPE, S0),
        "nutrient_uptake": np.zeros(SHAPE),
        "nutrient_total": S0 * float(np.prod(BOX)),
        "colony_mask": np.zeros(SHAPE, dtype=bool),
        "cell_growth_rates": {}, "cell_mu": {}, "eps_rates": {},
        "agent_ids": [], "agent_positions": [], "agent_radii": [], "agent_volumes": [],
        "agent_growth_rates": {}, "eps_count": 0.0, "bonds": 0.0, "population": 0.0,
    },
}
sim = pb.Composite({"state": state}, core=core)

world = sim.state["simbiotics"]["instance"].world
rng = np.random.default_rng(1)
for _ in range(8):
    world.spawn_at("ecoli", tuple(float(v) for v in rng.uniform(-3, 3, 3)))
sim.run(INTERVAL)

print(f"{'t (h)':>6} {'cells':>6} {'glucose':>8} {'mu (1/h)':>9} {'mean eps':>9} {'EPS':>6} {'bonds':>6}")
for step in range(int(T_END / INTERVAL)):
    sim.run(INTERVAL)
    if (step + 1) % 90 == 0:
        s = sim.state["stores"]
        # stores hold 1/s; convert to 1/h here, at the display boundary only
        mu = np.mean(list(s["agent_growth_rates"].values())) * 3600 if s["agent_growth_rates"] else 0.0
        eps = np.mean(list(s["eps_rates"].values())) if s["eps_rates"] else 0.0
        print(f"{world.time()/3600:6.2f} {int(s['population']):6d} "
              f"{s['nutrient_total']/(S0*np.prod(BOX)):7.1%} {mu:9.2f} {eps:9.2e} "
              f"{int(s['eps_count']):6d} {int(s['bonds']):6d}")

print("""
What to notice
  * Growth rate falls as glucose runs out, and the mean EPS rate rises to meet
    it - the inverse law from step 1, now driven by a real nutrient field.
  * EpsProducer was not modified. It reads a store; what fills that store went
    from a hand-written dict to a four-process feedback loop.
  * Every process here runs on the same 10 s interval. They need not: try
    giving `diffusion` an interval of 2.0 and watch nothing else break.
""")
