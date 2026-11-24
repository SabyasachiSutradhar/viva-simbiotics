"""Vivarium tutorial, step 4: make the matrix DO something. (SCAFFOLD.)

================================================================================
THE POINT OF THIS STEP
================================================================================

So far EPS has been bookkeeping: a number that produced particles nobody
reacted to. A biofilm matrix earns its name by holding the colony together
against flow. In this step you close that loop and find the threshold where a
loose clump becomes a biofilm.

You will also meet a modelling decision that has to be made in the open, and
a numerical trap that looks exactly like a biological result.


================================================================================
FIRST: WHAT DOES NOT WORK, AND WHY YOU SHOULD KNOW
================================================================================

The obvious idea is to let the EPS particles themselves be the glue: they are
bodies, they can bond (`forms_bonds`), and with the `EPS_BONDS_TO_CELLS`
constant they can bond to cells too. I tried that and measured it. It fails,
for two reasons worth understanding:

  1. At physiological secretion rates the particles are far too sparse to
     percolate. In a 6 h run you get a few hundred 0.6 um beads around a dozen
     cells, and almost none of them happen to be overlapping a cell at the
     instant a bond could form.

  2. Worse, at high rates the particles WEDGE BETWEEN CELLS. They have
     excluded volume, so they push neighbours apart and out of adhesion range.
     More matrix gave LESS cohesion - the opposite of the intended effect.

Discrete hard spheres are a poor stand-in for a hydrated gel. Both switches
are in the engine if you want to see this for yourself (there is a
`show_particles` flag suggested below). Step 5 fixes it properly by making
matrix a concentration field.

So in THIS step we do what biofilm models normally do: track matrix as an
AMOUNT, and let that amount set how strongly cells adhere.


================================================================================
THE MODEL YOU ARE WRITING
================================================================================

Matrix accumulates by integrating the secretion rate:

        matrix_per_cell(t+dt) = matrix_per_cell(t) + eps_rate * dt     [um^3]

Why integrate it in the process rather than counting the particles the engine
spawned? Because then the number you CONTROL and the number you MEASURE are
the same number. If you count particles you also inherit the spawn threshold,
the "is this position free?" rejection test, and any particle that drifted
away - three sources of drift between intent and measurement.

Cohesion then saturates with matrix:

                              matrix
        cohesion = k_cohesion * ------------------------
                            half_matrix + matrix

This is the same saturating hyperbola as step 1 and as Monod, for the third
time. Read the parameters the same way:

    k_cohesion    the maximum adhesion strength, approached when the cell is
                  swimming in matrix. Units: the force constant of the
                  `species_pairs` force (see below).
    half_matrix   the matrix per cell, in um^3, at which cohesion is half of
                  maximum. It sets WHERE the transition sits.

The shape is a guess. Say so. The point of putting it in one place, in one
process, is that arguing with it later costs one line.

                    *** THE TRAP, READ THIS BEFORE YOU TUNE ***

k_cohesion must stay BELOW ABOUT 9 at TIME_STEP 0.05. A pair force of ~10
acting over a 0.8 um range is stiff enough that the explicit integrator goes
unstable and flings cells apart. On the plot that looks exactly like "the
biofilm fell apart" - and it is non-monotonic, so you will see cohesion 8.7
hold and cohesion 10.6 fail, and conclude something profound about biology.

The general rule: IF A PARAMETER MAKES THE RESULT WORSE WHEN IT SHOULD MAKE IT
BETTER, SUSPECT THE INTEGRATOR BEFORE THE BIOLOGY. (The engine has explicit
stability guards for rods and for diffusion; pair forces are not yet guarded,
which is why you have to know this one.)

The stability condition for a spring-like force of constant k on a body of
mass m with friction gamma is roughly (k*dt^2 + gamma*dt)/m < 2. Work it out
for your numbers if you want to push past 9.


================================================================================
THE OTHER NEW IDEA: ONE PROCESS, TWO KINDS OF OUTPUT
================================================================================

MatrixCohesion writes to two stores that the SAME consumer reads in two
different ways:

    cell_eps_rates     a per-cell map   -> set_cell_eps_rates (particles)
    force_parameters   a global scalar  -> set_force_constant (the glue)

`force_parameters` is a pre-existing SimbioticsProcess input of type
map[string,float], keyed by force name. `set_force_constant("species_pairs",
v)` sets every species pair to strength v.

Note what this means: cohesion here is GLOBAL. Every cell in the world gets
the same stickiness no matter where it is. That is the crude part, and it is
what step 5 fixes.


================================================================================
THE MEASUREMENT: WHY RADIUS OF GYRATION
================================================================================

To ask "did the colony hold together?" you need one number per run.

        Rg = sqrt( mean( |p_i - p_mean|^2 ) )

measured about the cluster's OWN centre of mass, so a clump that merely drifts
across the box still counts as held together. For 18 cells of 1 um diameter a
tight ball gives Rg ~ 1 um; cells scattered through a 30 um box give Rg ~ 13 um.
A threshold of 3 um cleanly separates them.

WHY NOT aggregate_sizes()? Because it counts only cell-cell BONDS, and here
cohesion is a FORCE, not a bond - so it will return an empty list and tell you
nothing. This is the general lesson: when a built-in metric answers a different
question from the one you are asking, compute your own from world.positions()
and world.bonds(). In practice that is most of the work.


================================================================================
WHAT TO WRITE
================================================================================

TODO 1 - imports: numpy, process_bigraph as pb, Process, build_core.

TODO 2 - constants at the top
    GROW_HOURS = 3.0        matrix accumulates; cells quiescent
    WASH_SECONDS = 300.0    then the wash
    INTERVAL = 30.0
    EPS_BASE = 6e-5         the physiological rate derived in step 1

TODO 3 - class MatrixCohesion(Process)

    config_schema:
        eps_rate        float, default EPS_BASE
        k_cohesion      float, default 9.0     (see the trap above)
        half_matrix     float, default 1.5     um^3 per cell
        show_particles  boolean, default False  (spawn visible EPS too; off by
                        default because of the wedging artefact)

    initialize: set self.matrix_per_cell = 0.0

    inputs:   agent_ids "list",  eps_count "float"
    outputs:  cell_eps_rates   "overwrite[map[float]]"
              force_parameters "overwrite[map[string,float]]"
              matrix_per_cell  "overwrite[float]"

    initial_state: all three, zeroed / empty.

    update(state, interval):
        - integrate matrix_per_cell by eps_rate * interval
        - compute cohesion from the saturating formula
        - per-cell rate = eps_rate if show_particles else 0.0
        - return all three outputs; the eps map is keyed by str(cell id)

TODO 4 - a spec() function returning the Simbiotics spec
    Like step 2, but:
      * add the species_pairs force, starting at strength 0:
            {"type": "species_pairs", "range": 0.8,
             "pairs": [{"a": "ecoli", "b": "ecoli", "strength": 0.0}]}
        MatrixCohesion raises it as matrix accumulates. Range 0.8 um is the
        surface-to-surface gap over which the attraction acts.
      * brownian constant 0.05 during the growth phase - GENTLE. The cells
        must stay clustered while matrix accumulates; if they drift apart
        first, the 0.8 um attraction can never reach them at wash time and
        every condition will fail identically. (This cost an hour to find.)

TODO 5 - a run(eps_multiplier) function
    Build core, register MatrixCohesion, build the composite with the two
    processes (simbiotics + matrix) wired through a stores dict, seed 18 cells
    in a compact 3 x 3 x 2 block about 1.1 um apart, then:

        sim.run(GROW_HOURS * 3600)              # accumulate
        cohesion = stores["force_parameters"].get("species_pairs", 0.0)

        world.set_force_constant("brownian", 3.0)      # the wash
        world.run_until(world.time() + WASH_SECONDS)

        p = np.array(world.positions())
        rg = float(np.sqrt(((p - p.mean(0))**2).sum(1).mean()))

    Return a dict of the multiplier, eps count, matrix, cohesion and Rg.

    Note the wash is driven by calling the engine directly rather than through
    a port. That is a deliberate choice: the wash is an EXPERIMENTAL
    INTERVENTION, not part of the model. Keeping interventions out of the
    composite keeps the model honest.

TODO 6 - main: sweep eps_multiplier over (0, 2, 6, 15), print a table, and
         label each row "holds together" if Rg < 3 else "washed away".


================================================================================
EXPECTED OUTPUT
================================================================================

 x rate    EPS  matrix/cell  cohesion  Rg after wash  verdict
      0      0        0.000      0.00          13.45  washed away
      2      0        1.296      4.17          13.09  washed away
      6      0        3.888      6.49           1.20  holds together
     15      0        9.720      7.80           0.98  holds together

A THRESHOLD, NOT A TREND. Below it the colony is scattered across the box;
above it the colony is essentially untouched. That sharpness is the collective
property - no single cell decides to be a biofilm, and nothing in the model
contains a rule saying "become a biofilm". It falls out of many weak pairwise
attractions summed over a cluster.

(EPS reads 0 because show_particles is False. Turn it on to see the wedging.)


================================================================================
ARGUE WITH THE MODEL
================================================================================

  * cohesion saturating in matrix/cell is a guess. Try a sharp Hill threshold
    instead and see whether the transition in the table gets sharper.
  * Cohesion is global. A cell at the colony edge, with matrix only on one
    side, is as sticky as one buried in the middle. Fixing that is step 5.
  * The matrix never decays. Real EPS is sloughed, digested and diluted.
    Add a loss term (-matrix/tau) and see whether a steady state appears.

Stuck? solutions/step4_matrix_cohesion.py.
"""
