"""Naylor et al. 2017 Figure 5(e), magenta group (4.0x density), as base-mode specs.

Geometry, constants and forces are COAGGREGATION_mixed.java verbatim. The three
cases differ only in which species are present:
    gordonii  strep only          oris  actino only        mixed  half and half
so all three start from the same total cell count, which is why the figure's
three curves share a starting OD.

One Java quirk is NOT copied. NonSpecific.getForce() overwrites spring_constant
per species pair from strep_strep_k / actino_actino_k / actino_strep_k, and
COAGGREGATION_mixed never sets them, so in the authors' own script they are 0.0
and the nonspecific force does nothing at all. The 35 and 38 it does set are
clearly the intended values, and with 0 the monoculture curves would not decay,
which the figure shows they do. So the intended values are used and the quirk is
recorded here.
"""
# Figure 5(d,e) vary density around the sweep scripts' baseline of 10,000 cells
# in a 182^3 box, so 4.0x is 40,000 there: 6.64e-3 cells/um^3. Running that box
# whole is ~7e10 cell-steps, so the C01 column is reused: the full 182 um of
# height, which sets the sedimentation time, with a 24 um square cross-section
# at the same density. 24*182*24 um^3 at 4.0x gives 696 cells.
COLUMN_XZ, COLUMN_Y = 24.0, 182.0
DENSITY_1X = 10000.0 / 182.0 ** 3                # cells per um^3
DT, COLLISION_K, SPAWN_MARGIN = 0.01, 80.0, 5.0
GRAVITY, BROWNIAN, FRICTION = 0.1, 2.0, 2.0      # script values, not Table 3's
K_STREP, K_ACTINO, K_CROSS = 35.0, 38.0, 0.0     # nonspecific, per pair
RANGE_FACTOR, P_ADHESION = 3.0, 100.0
SPECIFIC_K, SPECIFIC_RATE = 60.0, 20.0           # adhesin_a <-> adhesin_b
T_END = 18000.0                                  # s = 300 min, the figure's axis
N_1X = 2000                                      # strep 1000 + actino 1000

def _species(name, site, k_self):
    return {"name": name, "morphology": {"type": "sphere", "diameter": 1.0},
            "behaviours": [
                {"type": "non_specific", "p_adhesion": P_ADHESION,
                 "spring_constant": k_self, "range_factor": RANGE_FACTOR,
                 "strep_strep_k": K_STREP if name == "strep" else K_CROSS,
                 "actino_actino_k": K_ACTINO if name == "actino" else K_CROSS,
                 "actino_strep_k": K_CROSS},
                {"type": "cell_adhesion", "sites": [{"site_id": site}]}]}

def spec(case, density=4.0, seed=1, threads=1):
    n = int(round(DENSITY_1X * density * COLUMN_XZ * COLUMN_Y * COLUMN_XZ))
    if case == "gordonii":   pops = [("strep", n)]
    elif case == "oris":     pops = [("actino", n)]
    elif case == "mixed":    pops = [("strep", n // 2), ("actino", n // 2)]
    else: raise ValueError(case)
    return {
        "mode": "base",
        "domain": {"size": [COLUMN_XZ, COLUMN_Y, COLUMN_XZ]},
        "boundaries": {"x": "cyclical", "y": "solid", "z": "cyclical"},
        "threads": threads,
        "constants": {"TIME_STEP": DT, "COLLISION_SPRING_CONSTANT": COLLISION_K,
                      "SPAWN_BOUNDARY_MARGIN": SPAWN_MARGIN},
        "forces": [{"type": "collisions"}, {"type": "gravity", "constant": GRAVITY},
                   {"type": "interactions"}, {"type": "physical_bonds"},
                   {"type": "brownian", "constant": BROWNIAN},
                   {"type": "friction", "constant": FRICTION}],
        "interaction_mechanisms": [
            {"id": "coaggregation", "spring_constant": SPECIFIC_K,
             "extension_percentage": 0.5, "spring_offset": 0.1,
             "rate": SPECIFIC_RATE}],
        "interactions": [{"id": "interaction2", "partner_a": "adhesin_a",
                          "partner_b": "adhesin_b", "mechanism": "coaggregation"}],
        "species": [_species("strep", "adhesin_a", K_STREP),
                    _species("actino", "adhesin_b", K_ACTINO)],
        "populations": [{"species": s, "count": c} for s, c in pops],
        "seed": seed,
    }
