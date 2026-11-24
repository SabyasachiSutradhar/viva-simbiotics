"""Vivarium tutorial, step 1: your first Process, run on its own.

A process-bigraph `Process` is a box with typed holes:

    inputs()   what it reads from the shared state, each update
    outputs()  what it writes back
    update(state, interval)  given the inputs, return the outputs

It never calls another process and never knows what else exists. A `Composite`
reads the input stores, calls update(), and applies the result to the output
stores. That is the whole model.

Here: a toy EPS producer. Each cell makes matrix at a rate that depends on how
fast it is growing - fast cells build cells, slow (stressed) cells build
matrix. That inverse relation is the real biology we come back to in step 5.

Run: PYTHONPATH=. python playground/tutorial/step1_first_process.py
"""
import process_bigraph as pb
from process_bigraph import Process


class EpsProducer(Process):
    # Config is fixed at build time: the knobs of the model.
    # "_type"/"_default" is how process-bigraph types a config entry.
    config_schema = {
        # Where 6e-5 comes from: a 0.5 um^3 cell doubling in 30 min lays down
        # 0.5*ln2/1800 = 2.8e-4 um^3/s of biomass. EPS is roughly 10-20% of
        # that, so ~6e-5 um^3/s. Guessing this number is the single easiest way
        # to get a nonsense simulation - derive it.
        "eps_max": {"_type": "float", "_default": 6e-5},   # um^3 matrix / s at full tilt
        # Config is human-friendly (per HOUR, as growth rates are quoted in
        # the literature); initialize() converts it once to the package's base
        # unit, per SECOND. The unit is in the name so it cannot be mixed up.
        "k_slow_per_hour": {"_type": "float", "_default": 0.3},
    }

    def initialize(self, config):
        # Called once. Turn config into whatever the process needs to run.
        self.eps_max = config["eps_max"]
        self.k_slow = config["k_slow_per_hour"] / 3600.0   # -> 1/s, the base unit

    def inputs(self):
        # "map[float]" = a dict {string key: float}. Keys are ALWAYS strings
        # in process-bigraph, so cell ids get str()'d at the boundary.
        return {"growth_rates": "map[float]"}

    def outputs(self):
        # "overwrite[...]" replaces the store value instead of merging into it.
        return {"eps_rates": "overwrite[map[float]]"}

    def initial_state(self):
        # What this process puts in its output stores before the first update.
        return {"eps_rates": {}}

    def update(self, state, interval):
        # `state` holds exactly the keys declared in inputs().
        # `interval` is the simulated seconds this update covers.
        rates = {}
        # mu arrives in 1/s (base unit) and self.k_slow is in 1/s, so the
        # ratio is dimensionless and safe. Mixing the two units here would be
        # silent and wrong by a factor of 3600.
        for cell_id, mu in (state.get("growth_rates") or {}).items():
            # Hill-type repression by growth: slow cells secrete most.
            rates[cell_id] = self.eps_max * self.k_slow / (self.k_slow + max(mu, 0.0))
        return {"eps_rates": rates}


if __name__ == "__main__":
    # --- (a) call it directly: a Process is just an object -------------------
    core = pb.allocate_core()            # the type system + process registry
    proc = EpsProducer({"eps_max": 6e-5}, core=core)
    # growth rates in 1/s: 1.2, 0.3 and 0.0 per HOUR expressed in base units
    out = proc.update({"growth_rates": {"1": 1.2 / 3600, "2": 0.3 / 3600, "3": 0.0}}, 10.0)
    print("direct call:")
    for cid, r in out["eps_rates"].items():
        print(f"   cell {cid}: eps rate = {r:.2e} um^3/s")

    # --- (b) now run it inside a Composite ----------------------------------
    # A composite is a dict of processes plus the stores they share. Each
    # process's "inputs"/"outputs" map a PORT NAME to a PATH in the state tree.
    core.register_link("EpsProducer", EpsProducer)   # address -> class
    state = {
        "eps": {
            "_type": "process",
            "address": "local:EpsProducer",
            "config": {"eps_max": 6e-5},
            "inputs": {"growth_rates": ["stores", "growth_rates"]},
            "outputs": {"eps_rates": ["stores", "eps_rates"]},
            "interval": 10.0,                 # called every 10 simulated seconds
        },
        "stores": {
            "growth_rates": {"1": 1.2 / 3600, "2": 0.3 / 3600, "3": 0.0},
            "eps_rates": {},
        },
    }
    sim = pb.Composite({"state": state}, core=core)
    sim.run(100.0)   # your edit kept: the result is identical to 10.0,
                     # because this process returns a RATE, not an amount
    print("\nthrough a composite:", sim.state["stores"]["eps_rates"])

    print("""
What to notice
  * The process was written once and used two ways. It has no idea whether a
    human or another process filled `growth_rates`.
  * The wiring lives in the composite, not in the process. Swapping in a real
    growth model later changes the composite only.
  * `interval` is simulated time, not wall time - and it is in SECONDS, the
    one base time unit this package uses. Per-hour numbers appear only in
    config names and in printed output.
""")
