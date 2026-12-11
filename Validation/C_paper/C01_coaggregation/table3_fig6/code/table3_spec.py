"""Naylor coaggregation case study from the PAPER, not from the Java scripts.

Everything here is Table 3 plus the Computational Details paragraph:

  r_gordonii = r_oris = 0.5 um        KR (brownian)  = 2.2
  KF (friction) = 2.0                 KG (gravity)   = 0.0002
  KE (nonspecific)  = 25-50  -> 37.5  rE (range)     = 3.0
  KS (specific)     = 6-7    -> 6.5   PS (probability) = 0.1-10 -> 5.05

Every parameter given as a range is taken at its mean.

Density comes from "between 20 000 and 160 000 cellular agents in a cubic
simulation domain of length 368 um" at 0.5x / 2.0x / 4.0x, so 4.0x is 160 000
in 368^3 = 3.2105e-3 cells/um^3. Simulating that box whole is ~3e11 cell-steps,
so a 60 um cubic sub-volume at the SAME density is used: 693 cells. Gravity at
Table 3's value moves a cell 0.7 um in 5 h, so there is no sedimentation and no
preferred direction; all three boundaries are cyclical, making this a bulk
sample of the fluid rather than a cuvette.

Unlike COAGGREGATION_mixed.java, the per-pair nonspecific constants are all set
to KE. The Java script leaves them at 0.0, which switches its own nonspecific
force off entirely.
"""
BOX = 60.0
DENSITY_4X = 160000.0 / 368.0 ** 3
DT, COLLISION_K, SPAWN_MARGIN = 0.01, 80.0, 5.0
GRAVITY, BROWNIAN, FRICTION = 0.0002, 2.2, 2.0
KE, RANGE_FACTOR, P_ADHESION = 37.5, 3.0, 100.0
KS, PS = 6.5, 5.05
T_END = 18000.0                                   # 5 h, the paper's run length

def _species(name, site):
    return {"name": name, "morphology": {"type": "sphere", "diameter": 1.0},
            "behaviours": [
                {"type": "non_specific", "p_adhesion": P_ADHESION,
                 "spring_constant": KE, "range_factor": RANGE_FACTOR,
                 "strep_strep_k": KE, "actino_actino_k": KE,
                 "actino_strep_k": KE},
                {"type": "cell_adhesion", "sites": [{"site_id": site}]}]}

def spec(case, density=4.0, seed=1, threads=1):
    n = int(round(DENSITY_4X * (density / 4.0) * BOX ** 3))
    if case == "gordonii":   pops = [("strep", n)]
    elif case == "oris":     pops = [("actino", n)]
    elif case == "mixed":    pops = [("strep", n // 2), ("actino", n // 2)]
    else: raise ValueError(case)
    return {
        "mode": "base",
        "domain": {"size": [BOX, BOX, BOX]},
        "boundaries": {"x": "cyclical", "y": "cyclical", "z": "cyclical"},
        "threads": threads,
        "constants": {"TIME_STEP": DT, "COLLISION_SPRING_CONSTANT": COLLISION_K,
                      "SPAWN_BOUNDARY_MARGIN": SPAWN_MARGIN},
        "forces": [{"type": "collisions"}, {"type": "gravity", "constant": GRAVITY},
                   {"type": "interactions"}, {"type": "physical_bonds"},
                   {"type": "brownian", "constant": BROWNIAN},
                   {"type": "friction", "constant": FRICTION}],
        "interaction_mechanisms": [
            {"id": "coaggregation", "spring_constant": KS,
             "extension_percentage": 0.5, "spring_offset": 0.1, "rate": PS}],
        "interactions": [{"id": "interaction2", "partner_a": "adhesin_a",
                          "partner_b": "adhesin_b", "mechanism": "coaggregation"}],
        "species": [_species("strep", "adhesin_a"), _species("actino", "adhesin_b")],
        "populations": [{"species": s, "count": c} for s, c in pops],
        "seed": seed,
    }
