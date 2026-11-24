"""Vivarium tutorial, step 2: wire your process to Simbiotics.  (SCAFFOLD.)

================================================================================
THE POINT OF THIS STEP
================================================================================

Step 1's EpsProducer produced numbers that went nowhere. Now you hand them to
the Simbiotics engine, which turns them into physical matrix particles, and
you read real growth rates back out. The loop closes:

        Simbiotics  --agent_growth_rates-->  EpsProducer
        Simbiotics  <--cell_eps_rates-----   EpsProducer

Neither process imports the other. They are connected because they name the
same two paths in the store tree. That is the only thing holding them together,
and it is why step 6 can drop a 55-process whole-cell model into the right-hand
box without touching the left.

You will reuse step 1's class by importing it. Do not copy-paste it.


================================================================================
THE THREE PORTS YOU NEED (already built into SimbioticsProcess)
================================================================================

    cell_eps_rates        INPUT   {cell_id: um^3/s}
                          Calls World.set_cell_eps_rates(ids, rates) at the
                          start of each update, so an outside model decides how
                          much matrix each cell lays down.

    agent_growth_rates    OUTPUT  {cell_id: specific growth rate in 1/s}
    eps_count             OUTPUT  number of matrix particles currently present
    bonds                 OUTPUT  number of bonds currently present
    agent_ids             OUTPUT  list of live cell ids

A UNIT TRAP WORTH UNDERSTANDING. The engine stores growth internally as MASS
PER SECOND (the `constant_growth` rate). What you want is the SPECIFIC growth
rate, mu = (dm/dt)/m. The port does that division for you:

        mu [1/s] = rate [mass/s] / mass

It does NOT scale to 1/h, deliberately. SECONDS ARE THE BASE TIME UNIT of this
package - interval, TIME_STEP, every rate in every store. A port that quietly
handed you 1/h while its neighbours used 1/s would be a trap: the equation in
step 1 is a dimensionless ratio, so mixing the two is silent and wrong by 3600.
Convert to 1/h only where you print or plot.

When you design your own ports: pick one base unit, carry it everywhere, and
put the unit in the name of anything that departs from it (`k_slow_per_hour`).


================================================================================
THE SIMBIOTICS SPEC
================================================================================

The engine is configured by a dict (the "spec"). The pieces you need here:

    "domain": {"size": [BOX, BOX, BOX]}          a cube, centred on the origin
    "boundaries": {"x": "solid", ...}            walls on all six faces
    "constants": {...}                           global scalars (see below)
    "forces": [...]                              what acts on the bodies
    "species": [...]                             cell types and their behaviours
    "populations": []                            leave empty; you will spawn by hand
    "seed": 1

CONSTANTS you want:

    "TIME_STEP": 0.05            seconds per physics step (NOT the Vivarium
                                 interval; the engine takes many of these per
                                 Vivarium update)
    "EPS_DEFAULT_DIAMETER": 0.6  um, the size of one matrix particle
    "EPS_BONDS_TO_CELLS": 1      port extension: lets matrix bond to cells, not
                                 only to other matrix. 0 = Java behaviour.
    "EPS_TO_EPS_SPRING_CONSTANT": 40     stiffness of a matrix-matrix bond

FORCES you want: a list of dicts, each with a "type".

    {"type": "collisions_complete"}          bodies push each other apart
    {"type": "interactions"}                 the springs that hold bonds together
                                             (without this, bonds form and do nothing)
    {"type": "brownian", "constant": 0.5}    thermal jiggle
    {"type": "friction", "constant": 2.0}    viscous drag; always include one,
                                             or the integrator will not settle

SPECIES: one, called e.g. "ecoli", morphology a 1.0 um sphere, with one
behaviour:

    {"type": "eps_secretion", "growth_rate": 0.0, "deviation": 0.0,
     "volume_threshold": 0.113, "max_secretions": 1e9, "forms_bonds": 1}

    growth_rate 0.0     the rate is supplied from outside, every update, via
                        the port. Leaving a default here would mean the cells
                        secrete on their own before your process speaks up.
    volume_threshold    how much matrix must accumulate before ONE particle is
                        released. KEEP THIS EQUAL TO THE PARTICLE VOLUME, or
                        the matrix you see is not the matrix the cell paid for.
                        A 0.6 um diameter sphere is (4/3)*pi*0.3^3 = 0.113 um^3.
    max_secretions      a per-cell cap in the Java model; set it effectively
                        infinite so your process stays in control.
    forms_bonds 1       port extension: spawn the bonding EPS species.


================================================================================
WHAT TO WRITE
================================================================================

TODO 1 - imports
    process_bigraph as pb
    from viva_simbiotics.core import build_core
    from playground.tutorial.step1_first_process import EpsProducer

    build_core() returns a core with SimbioticsProcess and the other
    viva_simbiotics processes already registered. You still have to register
    your own EpsProducer on it.

TODO 2 - parameters at the top of the file
    BOX = 20.0, N_CELLS = 12, INTERVAL = 10.0, T_END = 4*3600.
    Four simulated HOURS, not minutes - at 6e-5 um^3/s twelve cells need about
    half an hour each to make one particle. If you run for 600 s you will see
    zero matrix and conclude, wrongly, that it is broken.

TODO 3 - build the spec dict described above.

TODO 4 - the core
    core = build_core()
    core.register_link("EpsProducer", EpsProducer)

TODO 5 - the composite state
    Two processes plus one store dict.

    "simbiotics":
        address "local:SimbioticsProcess"
        config  {"spec": spec, "emit_agents": True}
        inputs  cell_eps_rates      <- ["stores", "eps_rates"]
        outputs agent_ids           -> ["stores", "agent_ids"]
                agent_growth_rates  -> ["stores", "growth_rates"]
                eps_count           -> ["stores", "eps_count"]
                bonds               -> ["stores", "bonds"]
        interval INTERVAL

    "eps":
        address "local:EpsProducer"
        config  {"eps_max": 6e-5, "k_slow": 0.3}
        inputs  growth_rates -> ["stores", "growth_rates"]
        outputs eps_rates    -> ["stores", "eps_rates"]
        interval INTERVAL

    "stores":
        growth_rates {}, eps_rates {}, agent_ids [],
        eps_count 0.0, bonds 0.0

    Look carefully at the two paths that appear twice. ["stores","growth_rates"]
    is an OUTPUT of simbiotics and an INPUT of eps. ["stores","eps_rates"] is
    the reverse. That crossing is the whole coupling.

TODO 6 - build and seed
    sim = pb.Composite({"state": state}, core=core)

    Then reach into the engine to place cells:

        world = sim.state["simbiotics"]["instance"].world
        world.spawn_at("ecoli", (x, y, z))

    Reaching in like this is fine for SETUP. During the run, everything should
    go through ports. Lay the 12 cells out in a small clump near the origin
    (e.g. a 4 x 3 grid about 1.3 um apart) so they are within interaction range.

TODO 7 - the run loop
    Loop int(T_END / INTERVAL) times calling sim.run(INTERVAL), and print a row
    every so often: world.time()/3600, number of agent_ids, eps_count, bonds.


================================================================================
EXPECTED OUTPUT
================================================================================

 t (h)  cells    EPS  bonds
  1.00     12     12      0
  2.00     12     36      0
  3.00     12     60      0
  4.00     12     84      1

Roughly 12 cells * 4 h * 3600 s * 6e-5 / 0.113 ~ 90 particles. Your exact
numbers will differ with the seed; the ORDER OF MAGNITUDE is the thing to
check. The cells are not growing yet, so every mu is 0 (1/s) and every cell
secretes at eps_max - which is why the EPS count climbs in a straight line.


================================================================================
EXPERIMENTS WORTH RUNNING
================================================================================

  * Set eps_max to 0 in the config. The matrix vanishes and nothing else
    changes. That is the test that the coupling is real and one-directional.
  * Set volume_threshold to 0.5 while leaving EPS_DEFAULT_DIAMETER at 0.6.
    You now get a quarter as many particles, each still drawn at 0.6 um:
    the matrix volume you see is four times the volume the cells paid for.
    This is the bookkeeping error the warning above is about.
  * Print `world.cell_growth_rates()` (mass/s) next to the port's
    agent_growth_rates (1/h) and convince yourself the conversion is right.

Stuck? solutions/step2_eps_to_simbiotics.py.
"""
