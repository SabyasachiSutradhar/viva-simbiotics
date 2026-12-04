"""Validation suite of the methods paper, written in Python against the
viva_simbiotics World API.

Each case builds a small model, runs the Rust engine through the Python
bindings, compares the result with an analytic prediction, writes a CSV
(same columns as the Rust program examples/validation.rs) and prints
PASS/FAIL.

Usage (from the repository root, with the .venv active):

    python docs/Method/scripts/run_validation.py                 # -> docs/Method/data_python
    python docs/Method/scripts/run_validation.py --out my_dir
    python docs/Method/scripts/plot_validation.py --data docs/Method/data_python --out my_figures

Takes about a minute.
"""
import argparse
import csv
import json
import math
import pathlib
import time

import numpy as np

from viva_simbiotics.schema import load_world

HERE = pathlib.Path(__file__).resolve().parents[1]
RESULTS = []          # (case, passed, detail)


# ----------------------------------------------------------------- helpers
def world(spec):
    """Build a World from a spec dict (see docs/SPEC.md)."""
    return load_world(json.loads(json.dumps(spec)))


def write(out, name, header, rows):
    with open(out / name, "w", newline="") as f:
        w = csv.writer(f)
        w.writerow(header)
        w.writerows(rows)


def check(case, passed, detail):
    RESULTS.append((case, bool(passed), detail))
    print(f"  [{'PASS' if passed else 'FAIL'}] {case}: {detail}", flush=True)


def one_cell(forces, dt, constants=None, size=1000.0, position=(0.0, 0.0, 0.0)):
    c = {"TIME_STEP": dt}
    c.update(constants or {})
    return world({
        "domain": {"size": size}, "seed": 1, "threads": 1, "constants": c,
        "forces": forces,
        "species": [{"name": "a", "diameter": 1.0}],
        "cells": [{"species": "a", "position": list(position)}],
    })


# ------------------------------------------------------------------- cases
def friction(out):
    """Friction F = -g v. The integrator v' = v + dt F/m gives exactly
    v_n = v0 (1 - g dt/m)^n, which tends to v0 exp(-g t/m) as dt -> 0."""
    g, rows, worst = 2.0, [], 0.0
    for dt in (0.01, 0.1):
        w = one_cell([{"type": "friction", "constant": g}], dt)
        w.set_velocity(w.cell_ids()[0], (1.0, 0.0, 0.0))
        m = w.masses()[0]
        for n in range(int(round(2.0 / dt)) + 1):
            v = w.velocities()[0][0]
            scheme = (1 - g * dt / m) ** n
            worst = max(worst, abs(v - scheme))
            rows.append((dt, n * dt, v, scheme, math.exp(-g * n * dt / m), m))
            w.step()
    write(out, "friction.csv", ["dt", "t", "v_sim", "v_scheme", "v_continuum", "mass"], rows)
    check("friction decay", worst < 1e-12, f"max |v - v0(1-g dt/m)^n| = {worst:.1e}")


def terminal(out):
    """Gravity g plus friction: speed approaches the terminal value m g / gamma."""
    g, k, dt, rows = 1.0, 2.0, 0.01, []
    w = one_cell([{"type": "gravity", "constant": g}, {"type": "friction", "constant": k}], dt)
    m = w.masses()[0]
    # 6 s = 23 relaxation times m/gamma for the (4/3) pi r^3 mass, so the
    # remaining transient (1 - gamma dt/m)^n is ~1e-10, below the 1e-6 test
    for n in range(601):
        t = n * dt
        rows.append((t, -w.velocities()[0][1], m * g / k * (1 - math.exp(-k * t / m)), m * g / k))
        w.step()
    write(out, "terminal.csv", ["t", "v_sim", "v_continuum", "v_terminal"], rows)
    err = abs(rows[-1][1] - m * g / k) / (m * g / k)
    check("gravity + friction", err < 1e-6, f"final speed {rows[-1][1]:.6f}, m g / gamma = {m * g / k:.6f}")


def brownian(out):
    """Brownian (uniform noise +-B/sqrt(dt) per axis) with friction gamma:
    long-time mean squared displacement (B/gamma)^2 t in 3D."""
    b, k, dt = 2.4, 2.0, 0.1
    cells = [{"species": "a", "position": [0, 0, i % 11]} for i in range(4000)]
    w = world({"domain": {"size": 4000}, "seed": 11, "threads": 2, "constants": {"TIME_STEP": dt},
               "forces": [{"type": "brownian", "constant": b}, {"type": "friction", "constant": k}],
               "species": [{"name": "a", "diameter": 1.0}], "cells": cells})
    p0, rows = np.array(w.positions()), []
    for i in range(101):
        t = 2.0 * i
        w.run_until(t)
        msd = float(np.mean(np.sum((np.array(w.positions()) - p0) ** 2, axis=1)))
        rows.append((w.time(), msd, (b / k) ** 2 * w.time()))
    write(out, "brownian_msd.csv", ["t", "msd_sim", "msd_theory"], rows)
    ratio = np.mean([r[1] / r[2] for r in rows if r[0] >= 50])
    check("Brownian MSD", abs(ratio - 1) < 0.03, f"mean MSD / theory (t >= 50 s) = {ratio:.3f}")


def collision(out):
    """Head-on collision of two equal spheres without friction: pair forces
    are equal and opposite, so total momentum stays exactly zero."""
    w = world({"domain": {"size": 100}, "seed": 1, "threads": 1, "constants": {"TIME_STEP": 0.001},
               "forces": [{"type": "collisions"}], "species": [{"name": "a", "diameter": 1.0}],
               "cells": [{"species": "a", "position": [-1.5, 0, 0]}, {"species": "a", "position": [1.5, 0, 0]}]})
    ids = w.cell_ids()
    w.set_velocity(ids[0], (1.0, 0.0, 0.0))
    w.set_velocity(ids[1], (-1.0, 0.0, 0.0))
    m, rows = w.masses(), []
    for n in range(4001):
        if n % 10 == 0:
            v = [u[0] for u in w.velocities()]
            x = [p[0] for p in w.positions()]
            rows.append((w.time(), v[0], v[1], m[0] * v[0] + m[1] * v[1],
                         0.5 * m[0] * v[0] ** 2 + 0.5 * m[1] * v[1] ** 2, x[1] - x[0] - 1.0))
        w.step()
    write(out, "collision.csv", ["t", "v1", "v2", "momentum", "kinetic_energy", "surface_gap"], rows)
    p = max(abs(r[3]) for r in rows)
    check("head-on collision", p < 1e-12 and rows[-1][1] < 0 < rows[-1][2],
          f"max |momentum| = {p:.1e}; final velocities {rows[-1][1]:+.4f}, {rows[-1][2]:+.4f}")


def wall(out):
    """Solid wall with elasticity e: the normal velocity becomes -e v."""
    rows, ok, detail = [], True, []
    for e in (1.0, 0.5):
        w = one_cell([], 0.01, {"COLLISION_ELASTICITY": e}, size=10.0, position=(2.0, 0.0, 0.0))
        w.set_velocity(w.cell_ids()[0], (5.0, 0.0, 0.0))
        for _ in range(151):
            rows.append((e, w.time(), w.positions()[0][0], w.velocities()[0][0]))
            w.step()
        ok &= abs(rows[-1][3] + 5.0 * e) < 1e-9
        detail.append(f"e={e:g}: {rows[-1][3]:+.6f}")
    write(out, "wall.csv", ["elasticity", "t", "x", "vx"], rows)
    check("solid wall rebound", ok, "; ".join(detail) + " (expected -5 e)")


def rod_stability(out):
    """Rods (two end nodes + spine spring k) are stable only if
    S = (k dt^2 + gamma dt) / m_half < 2 (docs/Method, Eq. 11). Unstable rods
    break their spine and die. The load-time check is switched off here."""
    k, r, gamma, rows = 200.0, 0.5, 2.0, []
    for dt in (0.1, 0.05):
        for i in range(27):
            gap = round(1.0 + 0.1 * i, 1)
            w = world({"domain": {"size": 60}, "seed": 3, "threads": 2,
                       "constants": {"TIME_STEP": dt, "SPACE_BETWEEN_CELLS": 1.0, "PORT_SKIP_STABILITY_CHECKS": 1},
                       "forces": [{"type": "interactions"}, {"type": "brownian", "constant": 1.0},
                                  {"type": "friction", "constant": gamma}],
                       "species": [{"name": "rod", "morphology": {"type": "bacillus", "radius": r,
                                                                  "ends": [[0, 0, 0], [gap, 0, 0]]}}],
                       "populations": [{"species": "rod", "count": 200}]})
            w.run_until(30.0)
            half = math.pi * r * r * (r + gap) / 2
            rows.append((dt, gap, w.population() / 200, k * dt * dt / half, (k * dt * dt + gamma * dt) / half))
    write(out, "rod_stability.csv", ["dt", "cap_gap_um", "fraction_intact", "spring_only_number", "stability_number"], rows)
    wrong = [x for x in rows if (x[4] < 1.9 and x[2] < 0.95) or (x[4] > 2.0 and x[2] > 0.05)]
    check("rod spine stability", not wrong,
          f"{len(rows)} rod lengths; all with S < 1.9 survive, all with S > 2.0 break" if not wrong
          else f"{len(wrong)} lengths on the wrong side of S = 2")


def diffusion(out):
    """A point release spreads with per-axis variance 2 D t (until it feels the
    no-flux walls); the total quantity is conserved."""
    d, L = 2.0, 64.0
    w = world({"domain": {"size": L}, "constants": {"TIME_STEP": 0.05},
               "chemicals": [{"name": "X", "diffusion": d, "degradation": 0}],
               "diffusion": {"type": "standard", "depth": 6},
               "initial_chemicals": [{"chemical": "X", "quantity": 1000, "position": [0.5, 0.5, 0.5]}]})
    (lo, hi) = w.bounds()
    rows = []
    for i in range(31):
        w.run_until(2.0 * i)
        (nx, ny, nz), field = w.concentration_field("X")
        c = np.array(field).reshape(nz, ny, nx)          # x varies fastest
        h = (hi[0] - lo[0]) / nx
        xc = lo[0] + (np.arange(nx) + 0.5) * h
        px = c.sum(axis=(0, 1))                           # profile along x
        mean = np.sum(px * xc) / px.sum()
        var = np.sum(px * xc ** 2) / px.sum() - mean ** 2
        rows.append((w.time(), var, 2 * d * w.time(), w.total_extracellular("X")))
    write(out, "diffusion.csv", ["t", "variance_x", "two_D_t", "total_quantity"], rows)
    early = max(abs(r[1] - r[2]) / r[2] for r in rows if 0 < r[0] <= 20)
    mass = max(abs(r[3] - 1000) for r in rows) / 1000
    check("diffusion", early < 0.01 and mass < 1e-9, f"variance error to 20 s {early:.2%}; mass drift {mass:.0e}")


def growth(out):
    """Constant growth G; a sphere divides at twice its birth volume V_b, so
    the cycle is T = rho V_b / G. The first cycle is (2 rho V_b - m_0) / G:
    equal to T with the default birth mass (4/3) pi r^3, longer with Java's
    pi r^3 (PORT_SPHERE_MASS_PREFACTOR = 1)."""
    g = 0.002
    w = world({"domain": {"size": 400}, "seed": 5, "threads": 2,
               "constants": {"TIME_STEP": 0.1, "DIVISION_OFFSET": 0.0},
               "forces": [{"type": "friction", "constant": 2.0}],
               "species": [{"name": "a", "diameter": 1.0, "behaviours": [
                   {"type": "constant_growth", "growth_rate": g, "deviation": 0}, {"type": "mitosis"}]}],
               "populations": [{"species": "a", "count": 50}]})
    m_init = w.masses()[0]
    v_birth = 4 / 3 * math.pi * 0.5 ** 3
    t1, cycle = (2 * v_birth - m_init) / g, v_birth / g
    rows = []
    for i in range(241):
        w.run_until(5.0 * i)
        t = w.time()
        k = 0 if t < t1 else 1 + math.floor((t - t1) / cycle)
        rows.append((t, w.population(), 50 * 2 ** k, t1, cycle))
    write(out, "growth.csv", ["t", "cells", "predicted_cells", "first_division_s", "cycle_s"], rows)
    hits = sum(r[1] == r[2] for r in rows)
    check("growth and division", hits == len(rows),
          f"{hits}/{len(rows)} checkpoints match (first division {t1:.0f} s, cycle {cycle:.0f} s)")


def death(out):
    """random_death at rate r: survivors N0 exp(-r t)."""
    r, n0 = 0.01, 5000
    w = world({"domain": {"size": 400}, "seed": 2, "threads": 2, "constants": {"TIME_STEP": 0.1},
               "forces": [{"type": "friction", "constant": 2.0}],
               "species": [{"name": "a", "diameter": 1.0, "behaviours": [{"type": "random_death", "rate": r}]}],
               "populations": [{"species": "a", "count": n0}]})
    rows = []
    for i in range(61):
        w.run_until(5.0 * i)
        rows.append((w.time(), w.population(), n0 * math.exp(-r * w.time())))
    write(out, "death.csv", ["t", "survivors", "predicted"], rows)
    fit = -np.polyfit([x[0] for x in rows], np.log([x[1] for x in rows]), 1)[0]
    check("random death", abs(fit - r) / r < 0.05, f"fitted rate {fit:.5f} /s (set {r})")


def binding(out):
    """400 cells resting on a sticky floor bind with probability P dt per
    step: the unbound fraction is (1 - P dt)^n ~ exp(-P t)."""
    rows, detail, ok = [], [], True
    cells = [{"species": "c", "position": [-28.5 + 3 * i, -1.5, -28.5 + 3 * j]} for i in range(20) for j in range(20)]
    for p in (0.2, 1.0):
        w = world({"domain": {"size": [60, 4, 60]}, "seed": 7, "constants": {"TIME_STEP": 0.01},
                   "surfaces": {"y": {"min": "glass"}},
                   "forces": [{"type": "interactions"}, {"type": "gravity", "constant": 50.0},
                              {"type": "friction", "constant": 2.0}],
                   "interaction_mechanisms": [{"mechanism_id": "m", "spring_constant": 50, "rate": p}],
                   "interactions": [{"interaction_id": "s", "partner_a": "ad", "partner_b": "glass", "mechanism_id": "m"}],
                   "species": [{"name": "c", "diameter": 1.0, "behaviours": [
                       {"type": "cell_adhesion", "sites": [{"site_id": "ad"}], "max_surface_bonds": 1}]}],
                   "cells": cells})
        series = []
        for i in range(41):
            w.run_until(0.25 * i)
            bound = sum(1 for _, partner, kind in w.bonds() if kind == "cell_surface")
            f = 1 - bound / 400
            rows.append((p, w.time(), f, math.exp(-p * w.time())))
            series.append((w.time(), f))
        pts = [(t, f) for t, f in series if f > 0.02]
        fit = -np.polyfit([t for t, _ in pts], np.log([f for _, f in pts]), 1)[0]
        ok &= abs(fit - p) / p < 0.10
        detail.append(f"P={p:g}: fitted {fit:.3f}")
    write(out, "binding.csv", ["rate", "t", "unbound_fraction", "exp_minus_Pt"], rows)
    check("surface binding kinetics", ok, "; ".join(detail) + " (within 10%)")


def sorting(out):
    """species_pairs: like cells attract, unlike repel. Like contacts should
    grow far above the no-force control and unlike contacts vanish."""
    rows, final = [], {}
    for s in (0.0, 5.0):
        w = world({"domain": {"size": 40}, "seed": 1, "threads": 2, "constants": {"TIME_STEP": 0.01},
                   "forces": [{"type": "collisions"},
                              {"type": "species_pairs", "range": 2.0, "pairs": [
                                  {"a": "a", "b": "a", "strength": s}, {"a": "b", "b": "b", "strength": s},
                                  {"a": "a", "b": "b", "strength": -s}]},
                              {"type": "brownian", "constant": 2.4}, {"type": "friction", "constant": 2.0}],
                   "species": [{"name": "a", "diameter": 1.0}, {"name": "b", "diameter": 1.0}],
                   "populations": [{"species": "a", "count": 300}, {"species": "b", "count": 300}]})
        for i in range(31):
            w.run_until(4.0 * i)
            x = np.array(w.positions())
            sp = np.array(w.cell_species())
            d2 = np.sum((x[:, None] - x[None]) ** 2, axis=2)
            touch = np.triu(d2 < 1.3 ** 2, 1)
            same = sp[:, None] == sp[None]
            like, unlike = int(np.sum(touch & same)), int(np.sum(touch & ~same))
            rows.append((s, w.time(), like, unlike))
        final[s] = (like, unlike)
    write(out, "sorting.csv", ["strength", "t", "like_contacts", "unlike_contacts"], rows)
    (cl, cu), (fl, fu) = final[0.0], final[5.0]
    check("species_pairs sorting", fl > 20 * max(cl, 1) and fu <= cu,
          f"at 120 s: like {fl} (control {cl}), unlike {fu} (control {cu})")


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--out", default=str(HERE / "data_python"))
    out = pathlib.Path(ap.parse_args().out)
    out.mkdir(parents=True, exist_ok=True)
    t0 = time.time()
    for case in (friction, terminal, brownian, collision, wall, rod_stability,
                 diffusion, growth, death, binding, sorting):
        print(f"{case.__name__} ...", flush=True)
        case(out)
    passed = sum(ok for _, ok, _ in RESULTS)
    print(f"\n{passed}/{len(RESULTS)} cases passed in {time.time() - t0:.0f} s; CSVs in {out}")
    raise SystemExit(0 if passed == len(RESULTS) else 1)


if __name__ == "__main__":
    main()
