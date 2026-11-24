import process_bigraph as pb
from viva_simbiotics.core import build_core
from viva_simbiotics.schema import stress_test_spec

OUTPUTS = ["time", "population", "total_mass", "mean_speed", "execution_time", "bonds",
           "chemicals", "agent_ids", "agent_species", "agent_positions", "agent_radii"]

state = {
    "simbiotics": {
        "_type": "process",
        "address": "local:SimbioticsProcess",
        "config": {"spec": stress_test_spec(200.0, 2000), "emit_agents": False},
        "inputs": {"force_parameters": ["stores", "force_parameters"],
                   "constants": ["stores", "constants"]},
        "outputs": {name: ["stores", name] for name in OUTPUTS},
        "interval": 30.0,                      # simulated seconds per update
    },
    "stores": {"force_parameters": {}, "constants": {}},
}

sim = pb.Composite({"state": state}, core=build_core())

history = []
for _ in range(10):
    sim.run(30.0)                              # one process update
    s = sim.state["stores"]
    history.append((s["time"], s["mean_speed"]))
    print(f"t = {s['time']:5.0f} s  population = {s['population']:.0f}  mean speed = {s['mean_speed']:.3f}")
