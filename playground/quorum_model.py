"""A quorum-sensing colony: cells grow on a surface, secrete AHL, and switch
QS_ON (and turn green) once the AHL concentration at the cell passes a threshold."""
from viva_simbiotics.schema import load_world


def quorum_spec(threshold=0.25, secretion=1.0, seed=7, cells=10):
    return {
        "domain": {"size": [40.0, 20.0, 40.0]},            # um, centred on the origin
        "seed": seed,
        "threads": 2,
        "constants": {"TIME_STEP": 0.1},
        "boundaries": {"y": {"min": "solid", "max": "inactive"}, "x": "cyclical", "z": "cyclical"},
        "forces": [
            {"type": "collisions"},
            {"type": "gravity", "constant": 1.0},             # settles cells onto the y = -10 floor
            {"type": "brownian", "constant": 0.2},
            {"type": "friction", "constant": 2.0},
        ],
        "chemicals": [{"name": "AHL", "diffusion": 5.0, "degradation": 0.01}],   # um^2/s, 1/s
        "diffusion": {"type": "standard", "depth": 3},      # 2^3 = 8 voxels per axis
        "states": [{"state_id": "QS_ON", "state_type": "state", "active": False}],
        "conditions": [
            {"condition_id": "ahl_high", "type": "concentration_threshold", "chemical_id": "AHL",
             "relation": ">", "value": threshold, "use_extracellular": True},    # per um^3, at the cell
        ],
        "actions": [
            {"action_id": "switch_on", "type": "change_state", "state_id": "QS_ON", "value": "true"},
            {"action_id": "turn_green", "type": "change_colour", "r": 0, "g": 200, "b": 0, "a": 255},
        ],
        "behaviours": [
            {"behaviour_id": "grow", "behaviour_type": "constant_growth", "growth_rate": 0.001, "deviation": 0.2},
            {"behaviour_id": "divide", "behaviour_type": "mitosis"},
            {"behaviour_id": "make_ahl", "behaviour_type": "secretor", "chemical_id": "AHL", "rate": secretion},
            {"behaviour_id": "sense", "behaviour_type": "trigger",
             "conditions": ["ahl_high"], "actions": ["switch_on", "turn_green"], "one_shot": True},
        ],
        "species": [{"name": "sender", "morphology": {"type": "coccus", "radius": 0.5},
                     "behaviours": ["grow", "divide", "make_ahl", "sense"], "states": ["QS_ON"]}],
        "populations": [{"species": "sender", "count": cells}],
    }


def qs_on(world):
    """Number of cells whose QS_ON state is active."""
    return sum(1 for s in world.states("QS_ON") if s and s[1])


if __name__ == "__main__":
    world = load_world(quorum_spec())
    for _ in range(12):
        world.run_until(world.time() + 300.0)
        print(f"t = {world.time()/60:5.0f} min  cells = {world.population():4d}  "
              f"AHL total = {world.total_chemical('AHL'):9.2f}  QS on = {qs_on(world)}")
