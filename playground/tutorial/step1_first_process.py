"""Vivarium tutorial, step 1: your first Process.  (SCAFFOLD - you write the code.)

================================================================================
WHAT A PROCESS IS
================================================================================

A process-bigraph `Process` is a box with typed holes:

    inputs()                  what it reads from the shared state, each update
    outputs()                 what it writes back
    update(state, interval)   given the inputs, return the outputs

It never calls another process and never knows what else exists. A `Composite`
reads the input stores, calls update(), and applies the result to the output
stores. That is the whole model. Everything else in Vivarium is bookkeeping
around that idea.

Your job in this step: write one process that converts each cell's growth rate
into an EPS secretion rate, then run it two ways (directly, and inside a
composite) to see that the process does not care which.


================================================================================
THE BIOLOGY: WHY EPS PRODUCTION GOES UP WHEN GROWTH GOES DOWN
================================================================================
In E. coli the biofilm matrix genes are, broadly, stationary-phase genes. The
chain of regulation runs roughly:

    growth slows  ->  ppGpp (the stringent-response alarmone) rises
                  ->  RpoS (sigma-S, the stationary-phase sigma factor) accumulates
                  ->  CsgD (the biofilm master regulator) is induced
                  ->  csgBA (curli) and pgaABCD (poly-GlcNAc) are transcribed
                  ->  matrix

So a fast-growing cell in rich medium makes very little matrix, and a slow or
starved cell makes a lot. We are going to collapse that whole cascade into one
function, because at this stage we want to learn Vivarium, not regulation.
Step 6 replaces it with the real thing.

================================================================================
THE EQUATION, AND WHERE eps_max AND k_slow COME FROM
================================================================================

A NOTE ON THE SYMBOL. Specific growth rate is written `mu` throughout this
tutorial, matching the Monod convention you will meet in step 3 (mu_max, Ks).
It is often called lambda in the bacterial-physiology literature, but step 5
needs lambda for something completely different - the decay length of the EPS
halo, sqrt(D/k), in micrometres - so growth is mu here and lambda is always a
length.

You asked about this specifically, so here it is from first principles.

We want a function R(mu) giving the EPS secretion rate of a cell whose
specific growth rate is mu. What do we require of it?

    (1) R >= 0 always                     (a cell cannot un-secrete)
    (2) R is largest when mu = 0      (starved cells make the most matrix)
    (3) R decreases as mu increases   (repression by growth)
    (4) R -> 0 as mu -> infinity      (a flat-out growing cell makes none)
    (5) it has at most a couple of parameters, each with a meaning

A straight line R = A - B*mu fails (1): it goes negative. An exponential
R = A*exp(-mu/B) satisfies everything but B has no clean interpretation.
The function that does satisfy all five, AND has a mechanistic story, is the
hyperbolic repression form:

                            k_slow
        R(mu) = eps_max * -----------------                        (*)
                          k_slow + mu

Read the two parameters off the equation:

    eps_max   the rate at mu = 0. The MAXIMUM, fully de-repressed secretion
              rate of a completely starved cell. Units: volume per second
              (um^3/s) in step 2-4, where EPS is particles; quantity per second
              in step 5, where EPS is a field.

    k_slow    the growth rate at which secretion is HALVED. Put mu = k_slow
              in (*) and you get eps_max/2. It is a half-repression constant,
              in the same units as mu (1/h here). It sets WHERE the
              transition sits on the growth-rate axis; eps_max sets HOW MUCH.

Sanity-check (*) yourself before you code it:
    mu = 0        -> R = eps_max            (full tilt)
    mu = k_slow   -> R = eps_max / 2        (half)
    mu = 3*k_slow -> R = eps_max / 4
    mu -> inf     -> R -> 0

WHY THIS SHAPE IS NOT ARBITRARY. Suppose a repressor protein X sits on the
matrix promoter, and the promoter is active only when X is NOT bound. From
equilibrium binding with dissociation constant Kd, the fraction of time the
promoter is free is

        free fraction = Kd / (Kd + [X])

If the repressor's abundance happens to be proportional to growth rate,
[X] = c*mu, then the free fraction is Kd/(Kd + c*mu), which is exactly
(*) with k_slow = Kd/c. So (*) is the simplest equilibrium-binding model of
"growth represses matrix". That is the justification; it is still a caricature
of the real ppGpp/RpoS/CsgD cascade, and you should say so in any write-up.

MAKING IT SHARPER. Real biofilm induction is somewhat switch-like, not a gentle
hyperbola. The standard generalisation adds a Hill coefficient h:

                            k_slow^h
        R(mu) = eps_max * -------------------------
                          k_slow^h + mu^h

h = 1 recovers (*). h = 2-4 gives a sigmoid that is flat-ish, then drops fast
near mu = k_slow. You will meet the same form again in step 5, where
adhesion switches on with local EPS concentration. Feel free to write the Hill
version here instead; it is the same code with two powf calls.

CHOOSING k_slow. Ask: at what growth rate should matrix production be half
switched off? E. coli grows at roughly mu = 1.4-2.0 /h in rich medium and
~0.5 /h on poor carbon; matrix genes are essentially off during fast
exponential growth and on approaching stationary phase. So you want the
half-point low, somewhere in 0.2-0.4 /h. k_slow = 0.3 /h means:

    mu = 1.4 /h (rich)      -> R = 0.18 * eps_max   (nearly off)
    mu = 0.3 /h             -> R = 0.50 * eps_max
    mu = 0.05 /h (starving) -> R = 0.86 * eps_max   (nearly full)

That is the behaviour we want. Change it and watch step 3 change.

CHOOSING eps_max (this is the one people get wrong). Derive it from a mass
budget rather than picking a round number.

    A 1 um diameter sphere has volume V = (4/3)*pi*0.5^3 = 0.52 um^3.
    Call it 0.5 um^3. It doubles in T = 1800 s (30 min).

    Two different "biomass synthesis rates" come out of that, and they are NOT
    the same number. Be clear about which you mean:

      (a) instantaneous, exponential:  dV/dt = mu * V = V*ln2/T
                                     = 0.5 * 0.693 / 1800 = 1.93e-4 um^3/s
          This is the rate right now, at the moment the cell has volume V.

      (b) cycle average: the cell adds one whole cell volume per generation,
                                       dV/dt = V / T
                                     = 0.5 / 1800 = 2.78e-4 um^3/s
          This is the average over a full division cycle.

    Now take EPS as a fraction f of biomass synthesis. f is the honest unknown
    here. Matrix is a large fraction of a mature biofilm's VOLUME, but much of
    that is water; the synthesis flux as a fraction of carbon throughput is
    smaller. f = 0.1-0.2 is a defensible starting guess, and it is the number
    you should flag as uncertain and later fit.

        eps_max  ~  f * dV/dt  ~  0.2 * 2.78e-4  ~  5.6e-5  ->  call it 6e-5 um^3/s

That is where 6e-5 um^3/s comes from. For scale: one 0.6 um EPS particle has
volume 0.113 um^3, so at 6e-5 um^3/s a cell takes ~1900 s (over half an hour)
to make a single particle. Matrix is slow. If your first run fills the box with
matrix in ten simulated minutes, your rate is about a thousand times too big -
which is exactly the mistake the first draft of this tutorial made.


================================================================================
WHAT TO WRITE
================================================================================

TODO 1 - imports
    You need:
        process_bigraph                 (conventionally imported as pb)
        process_bigraph.Process         the base class

TODO 2 - class EpsProducer(Process)

    2a. config_schema
        A class attribute: a dict describing the knobs, fixed at build time.
        The entry format is  {"_type": <type name>, "_default": <value>}.
        You want two float entries: "eps_max" and "k_slow", defaults 6e-5
        and 0.3 as derived above. Put the derivation in a comment - future you
        will want it.

    2b. initialize(self, config)
        Called once when the process is built. Pull what you need out of
        `config` and store it on self. (You can also read self.config later;
        doing it here is clearer.)

    2c. inputs(self)
        Return a dict mapping port name -> type string.
        One port: "growth_rates", of type "map[float]".
        "map[float]" is a dict {string key: float}. NOTE: keys in a
        process-bigraph map are ALWAYS strings, so cell ids arrive as "17",
        not 17. This bites everybody once.

    2d. outputs(self)
        One port: "eps_rates", of type "overwrite[map[float]]".
        The "overwrite[...]" wrapper means "replace the store's value" rather
        than "merge into it". Without it you would accumulate stale cell ids
        forever as cells divide and die.

    2e. initial_state(self)
        Return what this process puts in its output stores before the first
        update. An empty map is right here: {"eps_rates": {}}.
        (Skipping this is a common cause of "everything is zero on step one".)

    2f. update(self, state, interval)
        `state` holds exactly the keys you declared in inputs().
        `interval` is the number of simulated seconds this update covers.
        Return a dict keyed by your output port names.

        Implement equation (*) for every cell in state["growth_rates"]:
        for each (cell_id, mu) pair, compute the rate and collect it into
        a dict. Guard against a negative mu sneaking in (max(mu, 0.0)) -
        a controller elsewhere could hand you one, and (*) blows up at
        mu = -k_slow.

        This update does not actually need `interval`, because it returns a
        RATE, not an amount. Worth noticing: ports that carry rates are
        timestep-independent, ports that carry amounts are not. Prefer rates.


TODO 3 - run it directly (under `if __name__ == "__main__":`)
    A Process is just an object. Build one and call update() by hand:

        core = pb.allocate_core()               # the type system + registry
        proc = EpsProducer({"eps_max": 6e-5}, core=core)
        out  = proc.update({"growth_rates": {"1": 1.2, "2": 0.3, "3": 0.0}}, 10.0)

    NOTE the `core=` keyword. Constructing a Process without it raises
    "Exception: must provide a core".
    Print the result. Check it against the sanity table above: cell "2" has
    mu = k_slow = 0.3, so it should come out at exactly eps_max/2.

TODO 4 - run the same class inside a Composite
    First register the class under an address so the composite can find it:

        core.register_link("EpsProducer", EpsProducer)

    Then build a state dict. A composite state has two kinds of entry:
    processes, and plain stores.

        state = {
            "eps": {                                  # <- a process
                "_type": "process",
                "address": "local:EpsProducer",       # matches register_link
                "config": {"eps_max": 6e-5},
                "inputs":  {"growth_rates": ["stores", "growth_rates"]},
                "outputs": {"eps_rates":    ["stores", "eps_rates"]},
                "interval": 10.0,                     # simulated seconds
            },
            "stores": {                               # <- plain data
                "growth_rates": {"1": 1.2, "2": 0.3, "3": 0.0},
                "eps_rates": {},
            },
        }

    The lists like ["stores", "growth_rates"] are PATHS into the state tree.
    That is the entire coupling mechanism: two processes are connected when
    they name the same path. Nothing else.

    Then:
        sim = pb.Composite({"state": state}, core=core)
        sim.run(10.0)
        print(sim.state["stores"]["eps_rates"])

    You should get the same three numbers as the direct call.


================================================================================
EXPECTED OUTPUT (so you can check yourself)
================================================================================

With eps_max = 6e-5 and k_slow = 0.3:

    cell "1", mu = 1.2  ->  6e-5 * 0.3/1.5  = 1.20e-05
    cell "2", mu = 0.3  ->  6e-5 * 0.3/0.6  = 3.00e-05     (exactly half)
    cell "3", mu = 0.0  ->  6e-5 * 0.3/0.3  = 6.00e-05     (eps_max)

and the composite must print the same dict.


================================================================================
THINGS TO NOTICE WHEN IT WORKS
================================================================================

  * You wrote the process once and used it two ways. It has no idea whether a
    human or another process filled `growth_rates`. In step 3 a four-process
    feedback loop will fill it and the class will not change by one character.
  * The wiring lives in the composite, not in the process.
  * `interval` is simulated time, not wall-clock time.

Stuck? The working version is in solutions/step1_first_process.py. Try to get
the equation and the ports right before you look.
"""
#I am calculating everything per minute
# biomass doubling rate per min= V*ln2/T=0.5 * 0.693 / 30 = 0.01155 um-3/min
# Assuming 20% of this is the maximum eps, eps_max=0.00231 um-3/min

####### imports
import process_bigraph as pb
from process_bigraph import Process

########## Now create EpsProducer class
class EpsProducer(Process):
    config_schema = {
        "eps_max":{"_type":"float","_default":3.85e-05},
        "k_slow":{"_type":"float","_default":8.3333e-05}
    }

    def initialize(self,config):
        self.eps_max = config["eps_max"]
        self.k_slow = config["k_slow"]

    def inputs(self):
        return{"growth_rates": "map[float]"}

    def outputs(self):
        return{"eps_rates": "overwrite[map[float]]"}

    def initial_state(self):
        return{"eps_rates": {}}

    def update(self,state,interval):
        rates={}
        for cell_id, mu in (state["growth_rates"] or {}).items():
            rates[cell_id] = self.eps_max * self.k_slow / (self.k_slow + max(mu, 0.0))
        return {"eps_rates": rates}


if __name__ == "__main__":
    core = pb.allocate_core()
    proc=EpsProducer({"eps_max":3.85e-05,"k_slow":8.3333e-05},core=core)
    print(proc.config["k_slow"])

    out = proc.update({"growth_rates": {"1": 5.7762e-04 , "2": 2.8881e-04, "3": 0.0}}, 10.0)
    print("direct call:")
    for cid, r in out["eps_rates"].items():
        print(f"   cell {cid}: eps rate = {r:.2e} um^3/min")

############ Now as Vivarium process
    core.register_link("EpsProducer", EpsProducer)  # address -> class

    state={
        "eps":{
            "_type":"process",
            "address":"local:EpsProducer",
            "config":{"eps_max":3.85e-05,"k_slow":8.3333e-05},
            "inputs":{"growth_rates": ["stores", "growth_rates"]},
            "outputs":{"eps_rates":["stores", "eps_rates"]},
            "interval":1

        },
        "stores":{
            "growth_rates":{"1": 5.7762e-04 , "2": 2.8881e-04, "3": 0.0},
            "eps_rates":{}
        }
    }

    sim = pb.Composite({"state": state}, core=core)
    sim.run(10.0)

    print("composite call:")
    for cid, r in sim.state["stores"]["eps_rates"].items():
        print(f"   cell {cid}: eps rate = {r:.2e} um^3/min")

