import process_bigraph as pb
from process_bigraph import Process
from viva_simbiotics.core import build_core
from viva_simbiotics.schema import stress_test_spec


class SpeedController(Process):
    """Reads the cells' mean speed and nudges the Brownian constant toward a target."""
    config_schema = {
        "target": {"_type": "float", "_default": 1.0},
        "gain": {"_type": "float", "_default": 0.5},
        "start": {"_type": "float", "_default": 2.4},
    }

    def initialize(self, config):
        self.brownian = config["start"]

    def inputs(self):
        return {"mean_speed": "float"}

    def outputs(self):
        return {"force_parameters": "overwrite[map[string,float]]"}

    def update(self, state, interval):
        error = self.config["target"] - state["mean_speed"]
        self.brownian = max(0.0, self.brownian + self.config["gain"] * error)
        return {"force_parameters": {"brownian": self.brownian}}


core = build_core()
core.register_link("SpeedController", SpeedController)

OUTPUTS = ["time", "population", "total_mass", "mean_speed", "execution_time", "bonds",
           "chemicals", "agent_ids", "agent_species", "agent_positions", "agent_radii"]
state = {
    "controller": {
        "_type": "process",
        "address": "local:SpeedController",
        "config": {"target": 1.0, "gain": 0.5},
        "inputs": {"mean_speed": ["stores", "mean_speed"]},
        "outputs": {"force_parameters": ["stores", "force_parameters"]},
        "interval": 10.0,
    },
    "simbiotics": {
        "_type": "process",
        "address": "local:SimbioticsProcess",
        "config": {"spec": stress_test_spec(200.0, 2000), "emit_agents": False},
        "inputs": {"force_parameters": ["stores", "force_parameters"],
                   "constants": ["stores", "constants"]},
        "outputs": {name: ["stores", name] for name in OUTPUTS},
        "interval": 10.0,
    },
    "stores": {"force_parameters": {}, "constants": {}, "mean_speed": 0.0},
}

sim = pb.Composite({"state": state}, core=core)
for _ in range(15):
    sim.run(10.0)
    s = sim.state["stores"]
    print(f"t = {s['time']:5.0f} s   brownian = {s['force_parameters'].get('brownian', 2.4):.2f}   "
          f"mean speed = {s['mean_speed']:.2f} um/s")
