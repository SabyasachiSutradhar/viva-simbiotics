import pathlib
from viva_simbiotics.schema import load_world

ROOT = pathlib.Path(__file__).resolve().parents[1]
MODELS = ROOT / "crates/simbiotics-core/tests/data/models"

world = load_world(MODELS / "3_biofilm.json")          # a Simbiotics 1.1 GUI model, unchanged
print("species:", world.species_names(), " chemicals:", world.chemical_names())
print("forces:", world.forces())
for _ in range(5):
    world.run_until(world.time() + 60.0)
    print(f"t = {world.time():5.0f} s  cells = {world.population()}  bonds = {world.bond_count()}")
