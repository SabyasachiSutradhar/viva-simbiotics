"""B02 - Cell death: `random_death` and `pressure_death`.

MODES
    base: parts B and C (pressure, pressure_death). random_death is a port
      extension and is refused in base, so part A does not run there.
    updated: parts A, B and C.

GOAL
    Check the two death behaviours against their rules (behaviour.rs; Java
    PressureDeath, and the port's random_death), including the
    SimbioticsProcess `death_rates` input that lets another process set the
    death rate at run time.

SYSTEM (composite.yaml, then edited per part)
    Spheres r = 0.5 um, TIME_STEP 1/64 s.
    base: friction c = 2; sphere mass m = pi r^3 = 0.3927 (Java).
    updated: no friction force; "dynamics" viscosity eta = 1 pN s/um^2, so
      gamma = 6 pi eta r = 9.42 per cell; temperature 0 in A and B, 298.15 K
      in C (the death rule must hold with thermal motion too). Stability:
      dt = 0.0156 < gamma / k = 0.094 (k = 100).
      A. random_death: 2000 cells on a 2 um grid, no contacts, 600 s,
         every step; rate 0.002, 0.01, 0.05 /s set in the spec, and 0.01
         set through the `death_rates` store with 0 in the spec.
      B. pressure, two cells: a pair overlapping (centres 0.8 um apart),
         collisions_complete (k = 100), every step for 2 s: pressure against
         the contact force recovered from the motion.
      C. pressure_death in a crowded colony: one cell growing (constant_growth
         0.01 um^3/s, mitosis) in a 5 um solid box with collisions_complete;
         threshold = the 90th percentile of pressure in a pilot run without
         death; 400 s, every step.

PREDICTION
    random_death: each step a cell dies with probability q = rate dt, so
    survival after n steps is (1 - q)^n and lifetimes are geometric(q).
    pressure: a node's pressure is the sum of the magnitudes of the pair
    forces on it in the last physics step, so for an isolated pair it is
      base     |F| = |m (v' - v)/dt + c v|   (x' = x + dt v + dt^2 F/m,
               F = contact - c v, so contact = m (v' - v)/dt + c v)
      updated  |F| = gamma |v'|              (x' = x + dt F / gamma at T = 0,
               v' = dx / dt).
    pressure_death: in step n + 1 a cell dies iff its pressure after step n
    (behaviours run before physics) exceeds the threshold - exactly.

MEASUREMENT AND PASS
    A: q from deaths / cell-steps within 3 s.e. of rate dt; survival at
       100 .. 600 s within 3 s.e. (binomial) of (1 - q)^n; the death_rates
       case identical in law.
    B: |pressure - |F|| / |F| < 1e-9 on every step.
    C: the set of cells that died in each step equals the set predicted from
       the previous step's pressures, for every step.

Run:  PYTHONPATH=$PWD python Validation/B_rods_death/B02_death/code/run_death.py
"""
from __future__ import annotations

import pathlib
import sys

import numpy as np

HERE = pathlib.Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[2] / "common"))
import valkit as vk  # noqa: E402

MODES = ("base", "updated")
DATA = FIGS = None              # data/<mode>, figures/<mode>; set in main
MODE = "base"
DT = 1.0 / 64
R_CELL = 0.5
C_FR = 2.0                      # base friction
ETA = 1.0                       # updated viscosity
GAMMA = vk.sphere_drag(ETA, R_CELL)
CHECKS = []


def check(part, name, ok, detail):
    CHECKS.append((part, name, detail, vk.verdict(ok)))
    print(f"{part} {name:46s} {detail}  {vk.verdict(ok)}")
    return ok


def make(cells, behaviours=None, forces=None, box=None, interval=1.0, seed=1, death_store=None,
         temperature=0.0):
    doc = vk.load_composite_doc(HERE / "composite.yaml")
    sp = vk.sim_config(doc)["spec"]
    sp["cells"] = [{"species": "cell", "position": list(map(float, p))} for p in cells]
    if behaviours is not None:
        sp["species"][0]["behaviours"] = behaviours
    if forces is not None:
        sp["forces"] = forces
    if box is not None:
        sp["domain"]["size"] = [box] * 3
    sp["seed"] = seed
    if death_store is not None:
        doc["state"]["stores"]["death_rates"] = death_store
    doc["state"]["simbiotics"]["interval"] = interval
    vk.set_mode(doc, MODE, {"viscosity": ETA, "temperature": temperature}
                if MODE == "updated" else None)
    c = vk.build(doc)
    return c, vk.world_of(c)


def step_by_step(c, w, n, every):
    start = w.step_count()
    while w.step_count() < start + n:
        before = w.step_count()
        c.run(DT)
        assert w.step_count() == before + 1
        every(w)


# ------------------------------------------------------------------ A
def part_a():
    grid = [(x, y, z) for x in np.arange(-19, 19, 2.0) for y in np.arange(-19, 19, 2.0)
            for z in np.arange(-9, 9, 2.0)][:2000]
    cases = [("rate 0.002 (spec)", 0.002, 0.002, None), ("rate 0.01 (spec)", 0.01, 0.01, None),
             ("rate 0.05 (spec)", 0.05, 0.05, None),
             ("rate 0.01 via death_rates input", 0.0, 0.01, {"cell": 0.01})]
    rows, curves = [], {}
    nsteps = int(600 / DT)
    for name, spec_rate, rate, store in cases:
        c, w = make(grid, behaviours=[{"type": "random_death", "rate": spec_rate}],
                    interval=DT, seed=17, death_store=store)
        N0 = w.population()
        alive = [N0]
        step_by_step(c, w, nsteps, lambda w: alive.append(w.population()))
        alive = np.array(alive)
        q = rate * DT
        deaths = N0 - alive[-1]
        exposure = alive[:-1].sum()
        qh = deaths / exposure
        se = np.sqrt(qh * (1 - qh) / exposure)
        z = (qh - q) / se
        check("A", f"q = rate dt, {name}", abs(z) < 3, f"{qh:.3e} +- {se:.1e} vs {q:.3e} (z {z:+.2f})")
        zs = []
        for t in (100, 200, 300, 400, 500, 600):
            n = int(t / DT)
            S = (1 - q) ** n
            zs.append((alive[n] - N0 * S) / np.sqrt(N0 * S * (1 - S)))
        zs = np.array(zs)
        check("A", f"survival (1-q)^n, {name}", np.all(np.abs(zs) < 3),
              f"z at 100..600 s: {' '.join(f'{v:+.1f}' for v in zs)}")
        rows.append([name, rate, q, qh, se, z, alive[-1], N0 * (1 - q) ** nsteps])
        curves[name] = (np.arange(nsteps + 1) * DT, alive, N0 * (1 - q) ** np.arange(nsteps + 1))
    vk.write_csv(DATA / "A_random_death.csv",
                 ["case", "rate", "q_predicted", "q_measured", "q_se", "z", "alive_600s", "alive_600s_predicted"],
                 rows)
    return rows, curves


# ------------------------------------------------------------------ B
def part_b():
    forces = [{"type": "collisions_complete", "k": 100.0}, {"type": "friction", "constant": C_FR}]
    # (set_mode drops friction in updated mode)
    c, w = make([(-0.4, 0, 0), (0.4, 0, 0)], behaviours=[], forces=forces, box=20.0, interval=DT)
    V = [np.array(w.velocities())]
    Pr = [np.array(w.pressures())]

    def rec(w):
        V.append(np.array(w.velocities()))
        Pr.append(np.array(w.pressures()))
    step_by_step(c, w, 128, rec)
    V, Pr = np.array(V), np.array(Pr)
    if MODE == "base":
        m = vk.sphere_mass_mode(R_CELL, "base")
        assert np.allclose(w.masses(), m, rtol=1e-12, atol=0)
        F = m * (V[1:] - V[:-1]) / DT + C_FR * V[:-1]
    else:
        F = GAMMA * V[1:]
    Fm = np.linalg.norm(F, axis=2)
    on = Fm > 1e-9
    err = np.max(np.abs(Pr[1:][on] - Fm[on]) / Fm[on])
    zero = np.all(Pr[1:][~on] == 0)
    check("B", "pressure = |contact force| (pair)", err < 1e-9 and zero,
          f"max rel err {err:.1e} over {on.sum()} cell-steps with contact")
    vk.write_csv(DATA / "B_pair_pressure.csv", ["step", "pressure_cell0", "force_cell0", "pressure_cell1",
                                                "force_cell1"],
                 [[k + 1, Pr[k + 1, 0], Fm[k, 0], Pr[k + 1, 1], Fm[k, 1]] for k in range(len(Fm))])
    return Pr[1:, 0], Fm[:, 0]


# ------------------------------------------------------------------ C
def colony(threshold, nsteps, seed=23):
    t = 298.15
    forces = [{"type": "collisions_complete", "k": 100.0}, {"type": "friction", "constant": C_FR}]
    beh = [{"type": "constant_growth", "rate": 0.01, "deviation": 0.0}, {"type": "mitosis"}]
    if threshold is not None:
        beh.append({"type": "pressure_death", "threshold": threshold})
    c, w = make([(0.0, 0.0, 0.0)], behaviours=beh, forces=forces, box=5.0, interval=DT, seed=seed,
                temperature=t)
    return c, w


def part_c():
    nsteps = int(400 / DT)
    # pilot without death: the pressure scale late in the run
    c, w = colony(None, nsteps)
    pres = []
    step_by_step(c, w, nsteps, lambda w: pres.extend(w.pressures()) if w.step_count() > nsteps - 640 else None)
    thr = float(np.percentile(pres, 90))
    print(f"   pilot: {w.population()} cells, pressure p50 {np.median(pres):.3f}, threshold (p90) {thr:.3f}")
    c, w = colony(thr, nsteps)
    prev_ids = list(w.cell_ids())
    prev_p = dict(zip(prev_ids, w.pressures()))
    stats = {"steps": 0, "mismatch": 0, "deaths": 0, "pred": 0}
    log = []

    def rec(w):
        ids = list(w.cell_ids())
        now = set(ids)
        died = {i for i in prev_p if i not in now}
        pred = {i for i, p in prev_p.items() if p > thr}
        stats["steps"] += 1
        stats["deaths"] += len(died)
        stats["pred"] += len(pred)
        if died != pred:
            stats["mismatch"] += 1
        prev_p.clear()
        prev_p.update(zip(ids, w.pressures()))
        if w.step_count() % 64 == 0:
            log.append([w.time(), w.population(), stats["deaths"], np.mean(list(prev_p.values()))])
    step_by_step(c, w, nsteps, rec)
    check("C", "deaths = {pressure > threshold} each step", stats["mismatch"] == 0 and stats["deaths"] > 0,
          f"{stats['deaths']} deaths over {stats['steps']} steps; predicted {stats['pred']}; "
          f"mismatched steps {stats['mismatch']}")
    vk.write_csv(DATA / "C_pressure_death.csv", ["time_s", "cells", "deaths_cumulative", "mean_pressure"], log)
    return np.array(log), thr, stats


def figure(Acurves, Bp, Bf, Clog, thr):
    fig, ax = vk.plt.subplots(1, 3, figsize=(15, 4.4))
    a = ax[0]
    if not Acurves:
        a.text(0.5, 0.5, "random_death is a port extension:\nrefused in base mode\n(see figures/updated)",
               ha="center", va="center", transform=a.transAxes, fontsize=11, color="0.4")
        a.set_axis_off()
    for i, (name, (t, alive, pred)) in enumerate(Acurves.items()):
        a.plot(t[::64], alive[::64], "-", color=vk.COLORS[i], lw=1.2 if "input" not in name else 2.5,
               alpha=0.9 if "input" not in name else 0.4, label=name)
        a.plot(t[::640], pred[::640], "k:", lw=0.8)
    if Acurves:
        a.set_yscale("log")
        a.set_xlabel("time (s)")
        a.set_ylabel("living cells")
        a.set_title(r"(a) random_death; dotted: $N_0 (1 - r\Delta t)^n$")
        a.legend(fontsize=8)
    a = ax[1]
    t = np.arange(1, len(Bp) + 1) * DT
    a.plot(t, Bp, "o", ms=3, color=vk.COLORS[0], label="engine pressure")
    a.plot(t, Bf, "-", color=vk.COLORS[1], label="|F| from the motion")
    a.set_xlabel("time (s)")
    a.set_ylabel("pressure (force units)")
    a.set_title(f"(b) an overlapping pair ({MODE})")
    a.legend(fontsize=9)
    a = ax[2]
    a.plot(Clog[:, 0], Clog[:, 1], "-", color=vk.COLORS[0], label="living cells")
    a.plot(Clog[:, 0], Clog[:, 2], "-", color=vk.COLORS[1], label="deaths (cumulative)")
    a.set_xlabel("time (s)")
    a.set_title(f"(c) pressure_death, threshold {thr:.2f}")
    a.legend(fontsize=9)
    fig.tight_layout()
    vk.save(fig, FIGS / "death.svg")


def main():
    global DATA, FIGS, MODE
    MODE = vk.current_mode(MODES)
    DATA, FIGS = vk.out_dirs(HERE.parent, MODE)
    print(vk.banner(f"B02 death (mode {MODE})"))
    if MODE == "updated":
        Arows, Acurves = part_a()
    else:
        print("A random_death: skipped (a port extension, refused in base mode)")
        Acurves = {}
    Bp, Bf = part_b()
    Clog, thr, _ = part_c()
    figure(Acurves, Bp, Bf, Clog, thr)
    vk.write_csv(DATA / "checks.csv", ["part", "check", "detail", "verdict"], CHECKS)
    n_ok = sum(c[3] == vk.verdict(True) for c in CHECKS)
    print(f"\n{n_ok}/{len(CHECKS)} checks pass")
    print(f"OVERALL: {vk.verdict(n_ok == len(CHECKS))}")


if __name__ == "__main__":
    main()
