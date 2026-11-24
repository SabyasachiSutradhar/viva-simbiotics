
from viva_simbiotics.schema import load_world

spec = {
    "domain": {"size": [100.0, 100.0, 100.0]},
    "constants": {"TIME_STEP": 0.1, "SPACE_BETWEEN_CELLS": 0.5},
    "forces": [
        {"type": "collisions_complete"},  # contact between spheres AND rods
        {"type": "interactions"},  # the spring holding each rod's two ends together
        {"type": "brownian", "constant": 2.4},
        {"type": "friction", "constant": 2.0},
    ],
    "species": [
        {"name": "species_a", "morphology": {"type": "sphere", "diameter": 1.0}},
        {"name": "species_b", "morphology": {"type": "bacillus", "radius": 0.5,
                                             "ends": [[0, 0, 0], [3, 0, 0]]}},
    ],
    "populations": [{"species": "species_a", "count": 200},
                    {"species": "species_b", "count": 200}
                    ],
    "seed": 1,
    "threads": 2,
}

world = load_world(spec)
print("cells:", world.population(), " dt:", world.dt(), "s")

for _ in range(5):
    world.run_until(world.time() + 60.0)          # advance one simulated minute
    print(f"t = {world.time():6.1f} s   mean speed = {world.mean_speed():.3f} um/s   "
          f"wall = {world.execution_seconds():.2f} s")

xyz = world.positions()                           # list of (x, y, z) per cell
print("first cell at", [round(v, 2) for v in xyz[0]])
