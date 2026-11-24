"""The Naylor et al. 2017 biofilm case study (Table 4), one E. coli strain per run.

Strains differ only in their specific interactions (Figure 8 a-c):
  DH5a : surface K_S = 10, P_S = 10;  cell-cell K_C = 0.1,  P_C = 0.1
  csrA : surface K_S = 10, P_S = 10;  cell-cell K_C = 0.25, P_C = 0.25
  pgaA : surface K_S = 10, P_S = 10;  cell-cell K_C = 10,   P_C = 10
Cells start planktonic; any cell holding a bond is SESSILE and loses its extra
planktonic motion (Brownian K_Rp = 2.2 planktonic, K_Rs = 1.0 sessile).

Two options go beyond the paper's Table 4 and are off by default. They follow
Simbiotics' later BIOFILM_BaseModel: `sessile_growth_only` (planktonic cells do
not grow) and `washout` (cells reaching the top face are removed).
"""
import math

STRAINS = {
    "DH5a": {"KC": 0.1, "PC": 0.1},
    "csrA": {"KC": 0.25, "PC": 0.25},
    "pgaA": {"KC": 10.0, "PC": 10.0},
}


def biofilm_spec(strain, size=(80.0, 50.0, 80.0), density=3000 / (300 * 50 * 300),
                 growth_rate=0.00025, sessile_growth_only=False, washout=False, seed=1, threads=2):
    s = STRAINS[strain]
    k_rp, k_rs = 2.2, 1.0
    cells = round(density * size[0] * size[1] * size[2])
    return {
        "domain": {"size": list(size)},
        "seed": seed,
        "threads": threads,
        "constants": {"TIME_STEP": 0.1},
        "boundaries": {"x": "cyclical", "z": "cyclical", "y": {"min": "solid", "max": "no_return" if washout else "solid"}},
        "surfaces": {"y": {"min": "glass"}},                       # adhesive substratum
        "forces": [
            {"type": "collisions"},
            {"type": "interactions"},                               # bond springs
            {"type": "gravity", "constant": 0.0002},                # K_G
            {"type": "brownian", "constant": k_rs},                 # everyone: K_Rs
            {"type": "friction", "constant": 2.0},                  # K_F
        ],
        "interaction_mechanisms": [
            {"mechanism_id": "to_surface", "spring_constant": 10.0, "rate": 10.0},       # K_S, P_S
            {"mechanism_id": "to_cell", "spring_constant": s["KC"], "rate": s["PC"]},    # K_C, P_C
        ],
        "interactions": [
            {"interaction_id": "surface", "partner_a": "adhesin", "partner_b": "glass", "mechanism_id": "to_surface"},
            {"interaction_id": "cell", "partner_a": "adhesin", "partner_b": "adhesin", "mechanism_id": "to_cell"},
        ],
        "states": [{"state_id": "SESSILE", "state_type": "state", "active": False}],
        "behaviours": [
            {"behaviour_id": "adhesion", "behaviour_type": "cell_adhesion", "sites": [{"site_id": "adhesin"}]},
            # planktonic cells move more: extra noise so the total equals K_Rp
            {"behaviour_id": "swim", "behaviour_type": "random_walk",
             "random_constant": math.sqrt(k_rp ** 2 - k_rs ** 2)},
            {"behaviour_id": "attach", "behaviour_type": "trigger", "conditions": ["interactions > 0"],
             "actions": ["SESSILE = true"], "one_shot": False},
            {"behaviour_id": "detach", "behaviour_type": "trigger", "conditions": ["interactions == 0"],
             "actions": ["SESSILE = false"], "one_shot": False},
            {"behaviour_id": "grow", "behaviour_type": "constant_growth", "growth_rate": growth_rate, "deviation": 0.2},
            {"behaviour_id": "divide", "behaviour_type": "mitosis"},
        ],
        "links": [
            {"link_id": "sessile_stops_swimming", "link_type": "state_to_behaviour",
             "state_id": "SESSILE", "behaviour_id": "swim", "inverted": True},
        ] + ([{"link_id": "only_sessile_grows", "link_type": "state_to_behaviour",
               "state_id": "SESSILE", "behaviour_id": "grow"}] if sessile_growth_only else []),
        "species": [{"name": strain, "morphology": {"type": "coccus", "radius": 0.5},
                     "behaviours": ["adhesion", "swim", "attach", "detach", "grow", "divide"],
                     "states": ["SESSILE"],
                     "links": ["sessile_stops_swimming"] + (["only_sessile_grows"] if sessile_growth_only else [])}],
        "populations": [{"species": strain, "count": cells}],
    }


def bottom_layer(world, thickness=1.0):
    """x, z of cells whose centre lies within `thickness` um of the floor."""
    (lo, hi) = world.bounds()
    return [(p[0], p[2]) for p in world.positions() if p[1] < lo[1] + thickness]
