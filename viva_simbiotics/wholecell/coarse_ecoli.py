"""CoarseEcoli - a fast, coarse-grained whole-cell surrogate of E. coli.

A stand-in with the same boundary as v2ecoli (see ``base.py``), cheap enough to
run in every cell of a colony. Each cell carries its own internal state:

    M      dry mass (fg)
    a      precursor (amino acid) pool, fg per fg dry mass
    phi_R  ribosomal share of the proteome (phi_T = 1 - phi_Q - phi_R are transporters)
    n_ori  replication origins, plus the timers of chromosome rounds in progress

Dynamics (proteome allocation, after Scott et al. 2010 Science, 2014 MSB):

    J        = k_T phi_T S / (K_S + S)          glucose uptake per fg dry mass
    lambda   = k_R phi_R a / (a + K_a)          growth rate (translation by ribosomes)
    da/dt    = Y J - lambda (1 + a)             precursors made from glucose, used and diluted
    dphi_R/dt = (phi_R* - phi_R) / tau_R,  phi_R* = phi_min + (phi_max - phi_min) a / (a + K_reg)
    dM/dt    = lambda M

phi_R* rising with the precursor pool is ppGpp-like regulation: starved cells
make fewer ribosomes and more transporters. At steady state it gives the
bacterial growth law (ribosome fraction rises linearly with growth rate).

Cell cycle (Cooper-Helmstetter / Donachie): a round of replication starts when
the mass per origin reaches M_init; the cell divides C + D seconds later. So
division is set by the cell's own growth history, not by a fixed size, and
fast-growing cells are born bigger (the nutrient growth law of cell size).
"""
from __future__ import annotations

import numpy as np

from viva_simbiotics.wholecell.base import CellPool, StepResult

DEFAULTS = dict(
    phi_Q=0.45, phi_min=0.05, phi_max=0.40,
    k_R=0.0016,     # 1/s: translation capacity per ribosomal proteome fraction
    K_a=0.02,       # precursor half-saturation
    k_T=0.004,      # fg glucose / fg / s per transporter fraction
    K_S=0.05,       # g/L glucose half-saturation
    Y=0.5,          # fg dry mass per fg glucose
    K_reg=0.02,     # regulation half-point
    tau_R=600.0,    # s, ribosome-content relaxation
    M_init=180.0,   # fg dry mass per origin at initiation
    C_plus_D=3600.0,  # s, replication (C ~ 40 min) + division (D ~ 20 min)
    division_cv=0.04,  # spread of the division ratio around 1/2
    library_S=5.0,  # g/L: medium in which the starting cells were growing
)
SLOTS = 4  # rounds of replication that can be in progress at once


class CoarseEcoliPool(CellPool):
    nutrients = ("glucose",)

    def __init__(self, seed=0, **params):
        self.p = dict(DEFAULTS, **params)
        self.rng = np.random.default_rng(seed)
        self.row = {}              # cell id -> row
        self.keys = []             # row -> cell id
        n = 0
        self.M = np.zeros(n); self.a = np.zeros(n); self.phi = np.zeros(n)
        self.ori = np.zeros(n); self.timers = np.zeros((n, SLOTS))
        self._library = None

    # ---- bookkeeping ----
    def ids(self):
        return list(self.keys)

    def _append(self, key, M, a, phi, ori, timers):
        self.row[key] = len(self.keys)
        self.keys.append(key)
        self.M = np.append(self.M, M); self.a = np.append(self.a, a)
        self.phi = np.append(self.phi, phi); self.ori = np.append(self.ori, ori)
        self.timers = np.vstack([self.timers, np.asarray(timers, float).reshape(1, SLOTS)])

    def remove(self, cell_id):
        i = self.row.pop(cell_id)
        last = len(self.keys) - 1
        if i != last:   # move the last row into the hole
            k = self.keys[last]
            for arr in (self.M, self.a, self.phi, self.ori):
                arr[i] = arr[last]
            self.timers[i] = self.timers[last]
            self.keys[i] = k
            self.row[k] = i
        self.keys.pop()
        self.M, self.a, self.phi, self.ori = self.M[:-1], self.a[:-1], self.phi[:-1], self.ori[:-1]
        self.timers = self.timers[:-1]

    def rename(self, old, new):
        i = self.row.pop(old)
        self.row[new] = i
        self.keys[i] = new

    # ---- the model ----
    def _advance(self, rows, S, dt, cap=None):
        p = self.p
        M, a, phi = self.M[rows], self.a[rows], self.phi[rows]
        phi_T = 1.0 - p["phi_Q"] - phi
        J = p["k_T"] * phi_T * S / (p["K_S"] + S)            # fg glc / fg / s
        if cap is not None:                                  # cannot eat what is not there
            J = np.minimum(J, cap / np.maximum(M * dt, 1e-12))
        lam = p["k_R"] * phi * a / (a + p["K_a"])
        a = np.maximum(a + dt * (p["Y"] * J - lam * (1.0 + a)), 0.0)
        target = p["phi_min"] + (p["phi_max"] - p["phi_min"]) * a / (a + p["K_reg"])
        phi = phi + (target - phi) * (1.0 - np.exp(-dt / p["tau_R"]))
        uptake = J * M * dt
        M = M * np.exp(lam * dt)
        self.M[rows], self.a[rows], self.phi[rows] = M, a, phi
        # cell cycle: initiation, then division C + D later
        timers = self.timers[rows] - dt
        start = M / self.ori[rows] >= p["M_init"]
        for i in np.flatnonzero(start):
            free = np.flatnonzero(~np.isfinite(timers[i]))
            if len(free):
                timers[i, free[0]] = p["C_plus_D"]
                self.ori[rows[i]] *= 2
        fired = np.isfinite(timers) & (timers <= 0)
        divide = fired.any(axis=1)
        timers[fired] = np.inf
        self.timers[rows] = timers
        return uptake, lam, divide

    def step(self, ids, external, dt, uptake_cap=None):
        rows = np.array([self.row[i] for i in ids], dtype=int)
        S = np.asarray(external["glucose"], dtype=float)
        cap = None if uptake_cap is None else np.asarray(uptake_cap["glucose"], dtype=float)
        n_sub = max(1, int(np.ceil(dt / 5.0)))
        up = np.zeros(len(rows)); div = np.zeros(len(rows), dtype=bool)
        for k in range(n_sub):
            u, lam, d = self._advance(rows, S, dt / n_sub, None if cap is None else (cap - up))
            up += u; div |= d
        return StepResult(dry_mass=self.M[rows].copy(), uptake={"glucose": up}, divide=div,
                          readouts={"growth_rate": lam, "phi_R": self.phi[rows].copy(),
                                    "precursors": self.a[rows].copy(), "origins": self.ori[rows].copy()})

    def divide(self, mother, daughter):
        i = self.row[mother]
        r = float(np.clip(self.rng.normal(0.5, self.p["division_cv"]), 0.3, 0.7))
        M = self.M[i]
        ori = max(1.0, self.ori[i] / 2)
        self.M[i] = M * r
        self.ori[i] = ori
        self._append(daughter, M * (1 - r), self.a[i], self.phi[i], ori, self.timers[i].copy())
        return r

    # ---- starting cells: a random point of a steady cycle ----
    def _build_library(self, hours=8.0, dt=10.0):
        """Grow one lineage in the library medium; keep its states over time."""
        tmp = CoarseEcoliPool(seed=0, **self.p)
        tmp._append("x", 300.0, 0.07, 0.32, 1.0, [np.inf] * SLOTS)
        states, t = [], 0.0
        while t < hours * 3600:
            res = tmp.step(["x"], {"glucose": np.array([self.p["library_S"]])}, dt)
            if res.divide[0]:
                tmp.divide("x", "y"); tmp.remove("y")      # follow one daughter
            if t > hours * 3600 / 2:                       # skip the transient
                i = tmp.row["x"]
                states.append((tmp.M[i], tmp.a[i], tmp.phi[i], tmp.ori[i], tmp.timers[i].copy()))
            t += dt
        self._library = states

    def create(self, cell_id, rng):
        if self._library is None:
            self._build_library()
        M, a, phi, ori, timers = self._library[rng.integers(len(self._library))]
        self._append(cell_id, M, a, phi, ori, timers.copy())
