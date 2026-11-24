"""MixingController - a tiny process that drives a Simbiotics force on a schedule.

It has no inputs and one output, ``force_parameters``, wired (through a shared
store) to SimbioticsProcess' input of the same name. The schedule is a list of
``[time, value]`` points, held piecewise-constant. Its purpose is to show the
core Vivarium idea: two independently written processes coupled only through
a store, neither knowing about the other's internals.
"""
from __future__ import annotations

from process_bigraph import Process


class MixingController(Process):
    config_schema = {
        "force": {"_type": "string", "_default": "brownian"},
        "schedule": "tree",  # [[t0, v0], [t1, v1], ...]
    }

    def initialize(self, config):
        pts = sorted((float(t), float(v)) for t, v in config["schedule"])
        if not pts:
            raise ValueError("MixingController needs a non-empty schedule")
        self.schedule = pts
        self.force = config.get("force", "brownian")
        self.t = 0.0

    def inputs(self):
        return {}

    def outputs(self):
        return {"force_parameters": "overwrite[map[string,float]]"}

    def _value(self, t):
        v = self.schedule[0][1]
        for tp, vp in self.schedule:
            if tp <= t:
                v = vp
            else:
                break
        return v

    def initial_state(self):
        return {"force_parameters": {self.force: self._value(0.0)}}

    def update(self, state, interval):
        self.t += interval
        return {"force_parameters": {self.force: self._value(self.t)}}
