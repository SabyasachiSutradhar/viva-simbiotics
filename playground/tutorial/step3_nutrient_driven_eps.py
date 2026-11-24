"""Vivarium tutorial, step 3: a four-process composite with real feedback. (SCAFFOLD.)

================================================================================
THE POINT OF THIS STEP
================================================================================

In step 2 the cells never grew, so every growth rate was 0 and every cell
secreted at eps_max. The inverse law you wrote in step 1 was never actually
exercised. Now you give the cells something to eat, and growth becomes real.

Four processes sharing one store tree:

    NutrientDiffusion --nutrient------>  MonodKinetics
    MonodKinetics     --growth rates-->  SimbioticsProcess   (cells grow, divide)
    MonodKinetics     --uptake-------->  NutrientDiffusion
    SimbioticsProcess --growth rates-->  EpsProducer         (step 1, UNCHANGED)
    EpsProducer       --eps rates----->  SimbioticsProcess   (matrix appears)

The thing to watch: as the colony eats through the glucose, growth falls, and
the mean EPS rate rises to meet it. Matrix becomes a stress response, which is
roughly what happens in a real E. coli biofilm.

The thing to notice: you will import EpsProducer from step 1 and not edit it.
What fills its input store went from a hand-typed dict to a four-process
feedback loop, and the class cannot tell the difference.


================================================================================
THE TWO PROCESSES YOU DID NOT WRITE
================================================================================

Both already exist in viva_simbiotics and are registered by build_core().

MonodKinetics  (viva_simbiotics/processes/monod_kinetics.py)
    Per-cell nutrient-limited growth. For each cell it reads the nutrient in
    the cell's voxel and applies the Monod law:

        mu     = mu_max * S / (Ks + S)       specific growth rate, 1/s
        dV/dt  = mu * V                      -> cell_growth_rates
        uptake = mu * V * dt / Y             -> nutrient_uptake

    Monod (1949) is the same hyperbola as your step 1 equation, but in the
    other direction: there, growth REPRESSED secretion and the parameter was a
    half-repression point; here, substrate PROMOTES growth and Ks is a
    half-saturation constant. S = Ks gives half of mu_max. Worth seeing that
    the same two-parameter saturating form keeps reappearing.

    config you need:
        mu_max   1/s (the base unit). ln(2)/1800 for a 30 min doubling.
        ks       half-saturation concentration, same units as the field.
        yield    um^3 of new cell per unit of nutrient consumed.
        mu_cv    cell-to-cell spread in mu_max (0.15 is reasonable). Without
                 it, cells born together divide in lockstep forever, which
                 produces an unphysical staircase in the population curve.
        seed
        bounds_min, voxel, shape   the field geometry; must match the
                                   NutrientDiffusion config exactly.

    inputs:  agent_ids, agent_positions, agent_volumes, nutrient
    outputs: cell_growth_rates, nutrient_uptake, cell_mu

NutrientDiffusion  (viva_simbiotics/processes/nutrient_diffusion.py)
    The nutrient field. Each update it subtracts what the cells ate, then
    diffuses.

    config:  bulk ("diffusive" here), diffusion (um^2/s),
             bounds_min, voxel, shape
    inputs:  nutrient, nutrient_uptake, agent_positions, agent_radii
    outputs: nutrient, nutrient_total, colony_mask

    Note that "nutrient" is both an input and an output of this process,
    wired to the SAME path. That is normal: it reads the field, advances it,
    and writes it back.


================================================================================
GETTING THE SCALES RIGHT (the part that takes the thinking)
================================================================================

The failure mode here is a run in which nothing interesting happens because
the glucose never runs out. Budget it before you run.

    Box 16 x 16 x 16 um              = 4096 um^3
    S0 = 0.02 (concentration units)  -> total nutrient = 0.02 * 4096 = 82 units
    yield = 1.0 um^3 biomass per unit
    one cell ~ 0.5 um^3

    -> the box can support roughly 82 / 0.5 = ~160 new cells before it is
       exhausted. Starting from 8 cells, that is about 4 doublings.

    At a 30 min doubling that is ~2 h of simulated time, so run for 4-5 h to
    see the whole arc: exponential growth, slowing, matrix rising.

If you keep the S0 = 0.3 that looks "reasonable", the box holds ~2500 cells
worth of food, the colony never notices, growth stays at mu_max, and your EPS
rate is flat for the whole run. (This is exactly what happened on the first
attempt at this step.) Always do the budget arithmetic first.

FIELD GEOMETRY. shape = [16, 16, 16] with voxel = 1.0 um, bounds_min =
[-8, -8, -8]. The SHAPE AND VOXEL MUST MATCH between MonodKinetics and
NutrientDiffusion, and bounds_min must match the Simbiotics domain, or cells
will read the wrong voxel and you will chase a ghost for an hour.

DIFFUSION STABILITY. The explicit scheme is stable only when

        D * dt / h^2  <=  1/6         (1/6 because 3D: six face neighbours)

With h = 1 um and the Vivarium interval as dt, D = 20 um^2/s is fine here
because NutrientDiffusion sub-steps internally. The loader will refuse a
configuration that cannot be made stable, so trust the error if you see one.


================================================================================
WHAT TO WRITE
================================================================================

TODO 1 - imports: numpy, process_bigraph as pb, build_core, and EpsProducer
         from step 1.

TODO 2 - parameters
    BOX = (16.0, 16.0, 16.0); VOXEL = 1.0
    SHAPE = [int(b / VOXEL) for b in BOX]
    LO    = [-b / 2 for b in BOX]          # bounds_min
    S0 = 0.02;  MU_MAX = np.log(2) / 1800
    T_END = 5 * 3600;  INTERVAL = 10.0

TODO 3 - the spec
    As step 2, plus:
      * constants also need "SPACE_BETWEEN_CELLS": 0.5
      * the species needs THREE behaviours now:
            {"type": "constant_growth", "growth_rate": 0.0, "deviation": 0.0}
            {"type": "mitosis"}
            {"type": "eps_secretion", ...}      (as step 2)
        constant_growth with rate 0 is the hook MonodKinetics writes into,
        exactly as eps_secretion with rate 0 is the hook EpsProducer writes
        into. mitosis makes the cell divide when it has doubled.

TODO 4 - the composite: four processes and one store dict.

    simbiotics  inputs : cell_growth_rates <- ["stores","cell_growth_rates"]
                         cell_eps_rates    <- ["stores","eps_rates"]
                outputs: agent_ids, agent_positions, agent_radii,
                         agent_volumes, agent_growth_rates, eps_count,
                         bonds, population   (all -> ["stores", <same name>])

    monod       inputs : agent_ids, agent_positions, agent_volumes, nutrient
                outputs: cell_growth_rates, nutrient_uptake, cell_mu

    diffusion   inputs : nutrient, nutrient_uptake, agent_positions, agent_radii
                outputs: nutrient, nutrient_total, colony_mask

    eps         inputs : growth_rates <- ["stores","agent_growth_rates"]
                outputs: eps_rates    -> ["stores","eps_rates"]

    stores must be PRE-POPULATED with sensible starting values, or the first
    update reads nothing:
        "nutrient":        np.full(SHAPE, S0)
        "nutrient_uptake": np.zeros(SHAPE)
        "nutrient_total":  S0 * float(np.prod(BOX))
        "colony_mask":     np.zeros(SHAPE, dtype=bool)
        plus empty dicts/lists for the rest.

    NOTE the numpy arrays. A numpy array will not pass through a port typed
    "list"; the field ports use the "node" type. You are not declaring those
    ports yourself here, but remember it for when you write your own.

TODO 5 - seed 8 cells at random positions within a few um of the origin
         (np.random.default_rng(1).uniform(-3, 3, 3)), then sim.run(INTERVAL)
         once so the first readout lands in the stores.

TODO 6 - run loop, printing every ~15 min of simulated time:
         t (h), population, fraction of nutrient left, mean growth rate,
         mean eps rate, eps_count, bonds.

         UNITS AT THE DISPLAY BOUNDARY. The stores hold 1/s. Multiply by 3600
         when you print, and say "1/h" in the column header - that is the only
         place the conversion belongs.

         mean growth rate: np.mean(list(stores["agent_growth_rates"].values()))
         guard against an empty dict on the first row.


================================================================================
WHAT SUCCESS LOOKS LIKE
================================================================================

The shape matters more than the exact numbers:

    early    glucose ~100%, mean mu near mu_max (3.85e-4 /s = 1.39 /h), eps LOW
             (because mu >> k_slow, so R = eps_max * k_slow/(k_slow+mu)
             is a small fraction of eps_max)
    middle   population climbing, glucose falling
    late     glucose nearly gone, mu collapsing, mean eps rising toward eps_max

If mean eps is flat for the whole run, your nutrient never ran out: redo the
budget arithmetic in the section above.


================================================================================
EXPERIMENTS WORTH RUNNING
================================================================================

  * Give `diffusion` an interval of 2.0 while everything else stays at 10.0.
    Nothing breaks. Processes do not have to share a clock, and a stiff
    process can be stepped faster than its neighbours.
  * Set eps_max to 0: matrix vanishes, growth is untouched.
  * Raise S0 tenfold: growth stays high longer and EPS stays low longer. You
    have just made a nutrient-dependent biofilm-formation experiment.
  * Set mu_cv to 0 and look at the population curve. The staircase you get is
    why cell-to-cell variation is not optional decoration.

Stuck? solutions/step3_nutrient_driven_eps.py.
"""
