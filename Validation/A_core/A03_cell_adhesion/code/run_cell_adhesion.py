"""A03 - Cell-cell adhesion: Java's `CellAdhesion` bonds, applied by `interactions`.

GOAL
    Check, one ingredient at a time, when two touching cells bond, the force
    the bond exerts, when it breaks, how the per-cell bond cap works, and what
    these rules do to a population (aggregation, cf. Naylor et al. 2017
    Fig. 6). Composite port of validation 03 (numbers in data/*_v1.csv).

MODES
    base:    Java Newtonian update x' = x + dt v + dt^2 F/m, friction c = 2,
             sphere mass pi r^3.
    updated: overdamped x' = x + dt F/gamma (+ noise), viscosity
             eta = 2/(6 pi) = 0.1061 pN s/um^2 so gamma = 2 = c for r = 1;
             temperature 0 in A-E (no noise). F uses its own parameters
             (below). The bond rules (A, B, E) do not depend on the dynamics.

SYSTEM (composite.yaml, then edited per experiment)
    Spheres r = 1 um with one adhesin site; one interaction ad-ad with a
    spring mechanism (k, spring_offset o, extension_percentage p, rate);
    forces `interactions` (+ friction c = 2 in base), no collisions unless
    stated. TIME_STEP 0.02 s.
      A. kinetics: 300 pairs, 1.9 um apart, 6 um between pairs, recorded
         every step. rate 0.5, 1, 2 /s; rate 1 with local_factor 0.25 on the
         FIRST cell of each pair (lower id) and, separately, on the SECOND.
      B. contact: a pair exactly 2r apart, and 2r - 1e-9 apart, rate dt = 1.
      C. spring law: a pair from 1.9 um, rate dt = 1, (k, o) in
         {(5, 0), (5, 0.1), (40, 0.1), (40, 0.3)}, 6 s, every step.
      D. breaking, k = 5, o = 0.1, p in {0.2, 0.5, 0.8} (fast pull) and
         p = 0.5 (slow pull, too slow to break).
         base: no friction, the pair launched apart at +-v from 1.9 um,
         v = 2 um/s (fast) or 0.5 um/s (slow).
         updated: no velocity memory, so the pull is a buoyant weight: a
         cell r_a = 1 above a cell r_b = 1.5 (same site), 2.4 um apart
         (contact < 2.5). A sphere sinks freely at W/gamma =
         delta_rho g 1e-6 (2/9) r^2/eta, so the lower, larger cell pulls
         away at dv = delta_rho g 1e-6 (2/9)(r_b^2 - r_a^2)/eta;
         delta_rho is set for dv = 20 um/s (fast) or 2 um/s (slow).
      E. cap: a hub touching 6 partners (1.9 um on +-x, +-y, +-z; partners
         2.69 um apart, not touching), max_cell_bonds 2, rate dt = 1; hub
         first (smallest id) or last (largest id).
      F. aggregation: 250 cells, 40 um solid box, 600 s; rate 0, 0.02,
         0.05, 0.1, 0.3, 1 /s. base: brownian B = 2, friction,
         collisions_complete (between spheres it uses COLLISION_SPRING_CONSTANT,
         default 75), bond k = 40. updated: T = 298.15 K,
         eta = 3.183e-3 (gamma = 0.06, D = kT/gamma = 0.0686 um^2/s);
         collision spring 2 (COLLISION_SPRING_CONSTANT, which is what
         collisions_complete uses between spheres, and its k) and bond k = 2,
         because the overdamped step is stable only for dt < gamma/k
         (0.03 s here).

PREDICTION (adhesion.rs::run_adhesion, interactions.rs, Java CellAdhesion)
    Contact: centres STRICTLY closer than r_a + r_b. Only the node with the
    smaller id of a pair attempts, once per step, with probability
    local_factor(lower id) * rate * dt, so P(no bond after n steps) =
    (1 - q)^n, q = lf * rate * dt (a pair bonds at ~rate, not 2 rate).
    Bond: rest R = (r_a + r_b)(1 + o); force k (d - R) along the line of
    centres on both cells; removed at the start of the first step after
    d - R > p R (so it pulls once more at the stretched length).
    Spring relaxation (C): base, the two-body Newtonian integrator with
    friction (numpy). updated: x_a' = x_a + dt k (d - R) u/gamma and the
    opposite for b, so d - R shrinks by the factor 1 - 2 k dt/gamma each step
    (numpy reference of the same two-body update).
    Updated D: with the bond, d obeys dd/dt = dv - k (d - R)(1/g_a + 1/g_b),
    so d -> R + x*, x* = dv/(k (1/g_a + 1/g_b)) = 4.8 um (fast; > p R for
    every p, so the bond breaks) or 0.48 um (slow; < 0.5 R = 1.375, holds).
    Cap (max_cell_bonds): a cell's own cap is checked once per node BEFORE
    the contact loop (Java quirk: a hub with the smallest id bonds all its
    contacts in one pass); the partner's cap before each bond, counting
    bonds formed earlier in the same step (Java increments both counters at
    once). Hub first -> 6 bonds; hub last -> 2.

MEASUREMENT AND PASS
    A: interval-censored geometric MLE of q per case; |q - q_pred| < 3 s.e.
    B: no bond at exactly 2r after 100 steps; a bond after 1 step at 2r - 1e-9.
    C: engine trajectory vs the integrator in numpy (two bodies, spring +
       friction) from the first bonded state: max |dx| < 1e-9 um; final
       separation within 1e-6 of R.
    D: the bond is present after the first step with d > R(1 + p) and gone
       after the next; the slow pair keeps its bond and max d < R(1 + p);
       updated also: the slow pair's final d = R + x* to 1e-6.
    E: 6 and 2 bonds on the hub after 1 and after 5 steps.
    F: reported; pass if rate 0 forms no bond and the final mean aggregate
       size never falls as the rate rises.

Run:  PYTHONPATH=$PWD python Validation/A_core/A03_cell_adhesion/code/run_cell_adhesion.py
"""
from __future__ import annotations

import copy
import pathlib
import sys

import numpy as np
from scipy import optimize

HERE = pathlib.Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[2] / "common"))
import valkit as vk  # noqa: E402

MODES = ("base", "updated")
MODE = vk.current_mode(MODES)
DATA, FIGS = vk.out_dirs(HERE.parent, MODE)
DT = 0.02
R = 1.0
C = 2.0                              # base friction; updated drag of r = 1
M = vk.sphere_mass_mode(R, "base")
ETA = C / (6 * np.pi * R)            # updated: gamma(r = 1) = C
ETA_F = 0.06 / (6 * np.pi * R)       # updated, part F: gamma = 0.06 (eta ~ 3x water)
T_F = 298.15
K_F = 2.0                            # updated, part F: spring constants
D_RB = 1.5                           # updated, part D: radius of the lower cell
CHECKS = []


def check(part, name, ok, detail):
    CHECKS.append((part, name, detail, vk.verdict(ok)))
    print(f"{part} {name:44s} {detail}  {vk.verdict(ok)}")
    return ok


def base(**dyn):
    """The composite in this run's mode (updated: T = 0 unless overridden)."""
    doc = vk.load_composite_doc(HERE / "composite.yaml")
    if MODE == "updated":
        vk.set_mode(doc, "updated", {"viscosity": ETA, "temperature": 0.0, **dyn})
    else:
        vk.set_mode(doc, "base")
    return doc


def spec(doc):
    return vk.sim_config(doc)["spec"]


def step_to(c, w, n):
    while w.step_count() < n:
        c.run(DT)


def cell_bonds(w):
    return {(min(a, b), max(a, b)) for a, b, k in w.bonds() if k == "cell_cell"}


# ------------------------------------------------------------------ A
A_CASES = [("rate 0.5", 0.5, 1.0, 1.0), ("rate 1", 1.0, 1.0, 1.0), ("rate 2", 2.0, 1.0, 1.0),
           ("rate 1, lf 0.25 on lower id", 1.0, 0.25, 1.0),
           ("rate 1, lf 0.25 on higher id", 1.0, 1.0, 0.25)]
N_PAIRS = 300


def part_a():
    out, rows = {}, []
    for name, rate, lf1, lf2 in A_CASES:
        doc = base()
        sp = spec(doc)
        sp["interaction_mechanisms"][0]["rate"] = rate
        sp2 = copy.deepcopy(sp["species"][0])
        sp["species"][0]["behaviours"][0]["local_factor"] = lf1
        sp2["name"] = "cell2"
        sp2["behaviours"][0]["local_factor"] = lf2
        sp["species"].append(sp2)
        cells = []
        side = int(np.ceil(np.sqrt(N_PAIRS)))
        for k in range(N_PAIRS):
            x, y = -180 + 6 * (k // side), -180 + 6 * (k % side)
            cells += [{"species": "cell", "position": [x, y, -0.95]},
                      {"species": "cell2", "position": [x, y, 0.95]}]
        sp["cells"] = cells
        c = vk.build(doc)
        w = vk.world_of(c)
        ids = w.cell_ids()
        pairs = [(ids[2 * k], ids[2 * k + 1]) for k in range(N_PAIRS)]
        q = lf1 * rate * DT
        n_steps = int(np.ceil(12 / q))                    # P(unbonded) = e^-12
        first = np.full(N_PAIRS, np.inf)
        last_seen = np.zeros(N_PAIRS)                     # last step seen unbonded
        open_ = set(range(N_PAIRS))
        prev = 0
        for n in range(1, n_steps + 1):
            step_to(c, w, n)
            s = w.step_count()
            if s == prev:
                continue
            got = cell_bonds(w)
            for k in list(open_):
                if (min(pairs[k]), max(pairs[k])) in got:
                    first[k] = s
                    last_seen[k] = prev
                    open_.discard(k)
            for k in open_:
                last_seen[k] = s
            prev = s
        # interval-censored geometric likelihood: bond in step (a, b]
        a, b = last_seen, first

        def nll(qq):
            ll = np.where(np.isfinite(b),
                          np.log((1 - qq) ** a - (1 - qq) ** np.where(np.isfinite(b), b, 0)),
                          a * np.log(1 - qq))
            return -ll.sum()
        qh = optimize.minimize_scalar(nll, bounds=(1e-6, 0.5), method="bounded").x
        h = 1e-6
        info = (nll(qh + h) - 2 * nll(qh) + nll(qh - h)) / h**2
        se = 1 / np.sqrt(info)
        z = (qh - q) / se
        check("A", f"{name}: q per step", abs(z) < 3,
              f"q {qh:.5f} +- {se:.5f} vs lf*rate*dt {q:.5f} ({z:+.2f} s.e.); "
              f"{np.isfinite(first).sum()}/{N_PAIRS} bonded")
        out[name] = (first * DT, q)
        rows += [(name, k, f * DT if np.isfinite(f) else "") for k, f in enumerate(first)]
    vk.write_csv(DATA / "A_first_bond_times.csv", ["case", "pair", "first_bond_time_s"], rows)
    return out


# ------------------------------------------------------------------ B
def part_b():
    for sep, want in ((2 * R, 0), (2 * R - 1e-9, 1)):
        doc = base()
        sp = spec(doc)
        sp["interaction_mechanisms"][0]["rate"] = 1 / DT
        sp["forces"] = []
        sp["cells"][0]["position"] = [0.0, 0.0, -sep / 2]
        sp["cells"][1]["position"] = [0.0, 0.0, sep / 2]
        c = vk.build(doc)
        w = vk.world_of(c)
        step_to(c, w, 1 if want else 100)
        n = len(cell_bonds(w))
        check("B", f"centres {sep:.9f} um apart", n == want,
              f"{n} bond(s) after {w.step_count()} step(s), expected {want}")


# ------------------------------------------------------------------ C
C_CASES = [(5.0, 0.0), (5.0, 0.1), (40.0, 0.1), (40.0, 0.3)]
C_T = 60.0


def reference(x0, v0, k, rest, n):
    x, v = [np.array(x0, float)], [np.array(v0, float)]
    for _ in range(n):
        xa, xb = x[-1]
        d = xb - xa
        L = np.linalg.norm(d)
        f = k * (L - rest) * d / L
        if MODE == "updated":
            xn = np.array([xa + DT * f / C, xb - DT * f / C])
        else:
            F = np.array([f, -f]) - C * v[-1]
            xn = xa + DT * v[-1][0] + DT**2 * F[0] / M, xb + DT * v[-1][1] + DT**2 * F[1] / M
            xn = np.array(xn)
        v.append((xn - x[-1]) / DT)
        x.append(xn)
    return np.array(x)


def part_c():
    res = {}
    for k, o in C_CASES:
        doc = base()
        sp = spec(doc)
        m = sp["interaction_mechanisms"][0]
        m.update(spring_constant=k, spring_offset=o, rate=1 / DT)
        c = vk.build(doc)
        w = vk.world_of(c)
        n_end = int(round(C_T / DT))
        steps, xs = [], []
        x_bond = v_bond = None
        for n in range(1, n_end + 1):
            step_to(c, w, n)
            if steps and w.step_count() == steps[-1]:
                continue
            steps.append(w.step_count())
            xs.append(np.array(w.positions()))
            if x_bond is None and cell_bonds(w):
                s0 = w.step_count()
                x_bond, v_bond = np.array(w.positions()), np.array(w.velocities())
        steps, xs = np.array(steps), np.array(xs)
        rest = 2 * R * (1 + o)
        ref = reference(x_bond, v_bond, k, rest, steps[-1] - s0)
        keep = steps >= s0
        err = np.abs(xs[keep] - ref[steps[keep] - s0]).max()
        d_end = np.linalg.norm(xs[-1][1] - xs[-1][0])
        check("C", f"k {k:g}, offset {o:g}: trajectory vs integrator", err < 1e-9,
              f"max |dx| {err:.1e} um")
        check("C", f"k {k:g}, offset {o:g}: final separation = R", abs(d_end - rest) < 1e-6,
              f"{d_end:.9f} vs {rest:.4f}")
        sep = np.linalg.norm(xs[:, 1] - xs[:, 0], axis=1)
        res[k, o] = (steps * DT, sep, rest)
    return res


# ------------------------------------------------------------------ D
D_CASES = [(0.2, 2.0), (0.5, 2.0), (0.8, 2.0), (0.5, 0.5)]


def d_delta_rho(dv):
    """updated: delta_rho (kg/m^3) giving a free sinking-speed difference dv."""
    return dv * ETA / (9.81e-6 * 2 / 9 * (D_RB**2 - R**2))


def part_d():
    res = {}
    k_d = 5.0
    for p, v in D_CASES:
        if MODE == "updated":
            dv = 20.0 if v > 1 else 2.0
            doc = base(delta_rho=d_delta_rho(dv))
            sp = spec(doc)
            sp2 = copy.deepcopy(sp["species"][0])
            sp2.update(name="big", diameter=2 * D_RB)
            sp["species"].append(sp2)
            sp["cells"] = [{"species": "cell", "position": [0.0, 1.2, 0.0]},
                           {"species": "big", "position": [0.0, -1.2, 0.0]}]
            rest = (R + D_RB) * 1.1
        else:
            doc = base()
            cfg = vk.sim_config(doc)
            cfg["initial_velocities"] = [[0, 0, -v], [0, 0, v]]
            sp = cfg["spec"]
            rest = 2.2
        sp["forces"] = [{"type": "interactions"}]
        sp["interaction_mechanisms"][0].update(spring_constant=k_d, spring_offset=0.1,
                                               extension_percentage=p, rate=1 / DT)
        c = vk.build(doc)
        w = vk.world_of(c)
        thr = rest * (1 + p)
        steps, sep, bonded = [], [], []
        for n in range(1, 400):
            step_to(c, w, n)
            if steps and w.step_count() == steps[-1]:
                continue
            q = np.array(w.positions())
            steps.append(w.step_count())
            sep.append(np.linalg.norm(q[1] - q[0]))
            bonded.append(len(cell_bonds(w)))
        steps, sep, bonded = map(np.array, (steps, sep, bonded))
        res[p, v] = (steps * DT, sep, bonded, thr)
        if v < 1:
            ok = bonded.min() == 1 and sep.max() < thr
            check("D", f"p {p:g}, v {v:g}: bond holds", ok,
                  f"max d {sep.max():.4f} < threshold {thr:.4f}, bond kept")
            if MODE == "updated":
                xs = dv / (k_d * (1 / C + 1 / (C * D_RB)))
                check("D", f"p {p:g}, slow pull: d -> R + dv/(k(1/g_a+1/g_b))",
                      abs(sep[-1] - rest - xs) < 1e-6,
                      f"final d {sep[-1]:.9f} vs {rest + xs:.9f}")
            continue
        i_over = int(np.argmax(sep > thr))            # first sample with d > threshold
        consecutive = steps[i_over + 1] == steps[i_over] + 1
        ok = (consecutive and bonded[i_over] == 1 and bonded[i_over + 1] == 0
              and bonded[:i_over].min() == 1)
        check("D", f"p {p:g}, v {v:g}: breaks the step after d > R(1+p)", ok,
              f"d {sep[i_over - 1]:.4f} -> {sep[i_over]:.4f} (threshold {thr:.4f}) at step "
              f"{steps[i_over]}: bonded {bonded[i_over]}, next step {bonded[i_over + 1]}")
    return res


# ------------------------------------------------------------------ E
def part_e():
    rows = []
    hub, partners = [0.0, 0.0, 0.0], [[1.9, 0, 0], [-1.9, 0, 0], [0, 1.9, 0], [0, -1.9, 0],
                                      [0, 0, 1.9], [0, 0, -1.9]]
    for first, want in ((True, 6), (False, 2)):
        doc = base()
        sp = spec(doc)
        sp["forces"] = []
        sp["interaction_mechanisms"][0]["rate"] = 1 / DT
        sp["species"][0]["behaviours"][0]["max_cell_bonds"] = 2
        order = [hub] + partners if first else partners + [hub]
        sp["cells"] = [{"species": "cell", "position": p} for p in order]
        c = vk.build(doc)
        w = vk.world_of(c)
        hub_id = w.cell_ids()[0 if first else -1]
        got = []
        for n in (1, 5):
            step_to(c, w, n)
            got.append(sum(hub_id in pr for pr in cell_bonds(w)))
        label = "hub first (smallest id)" if first else "hub last (largest id)"
        check("E", f"max_cell_bonds 2, {label}", got == [want, want],
              f"hub bonds after 1 and 5 steps: {got}, expected {want}")
        rows.append((label, *got, want))
    vk.write_csv(DATA / "E_cap.csv", ["hub", "bonds_after_1_step", "bonds_after_5_steps",
                                      "expected"], rows)


# ------------------------------------------------------------------ F
F_RATES = [0.0, 0.02, 0.05, 0.1, 0.3, 1.0]


def part_f():
    curves, rows = {}, []
    g = np.random.default_rng(3)
    starts = g.uniform(-18, 18, (250, 3))
    for rate in F_RATES:
        doc = base()
        sp = spec(doc)
        sp["domain"] = {"size": [40.0, 40.0, 40.0]}
        sp["boundaries"] = {"x": "solid", "y": "solid", "z": "solid"}
        sp["constants"]["SPACE_BETWEEN_CELLS"] = 0.5
        sp["forces"] = [{"type": "collisions_complete"}, {"type": "interactions"},
                        {"type": "friction", "constant": C}, {"type": "brownian", "constant": 2.0}]
        sp["interaction_mechanisms"][0]["rate"] = rate
        if MODE == "updated":
            vk.set_mode(doc, "updated", {"viscosity": ETA_F, "temperature": T_F})
            sp["forces"][0]["k"] = K_F
            # sphere-sphere contacts of collisions_complete use the constant
            # COLLISION_SPRING_CONSTANT (75 by default), not the force's k
            sp["constants"]["COLLISION_SPRING_CONSTANT"] = K_F
            sp["interaction_mechanisms"][0]["spring_constant"] = K_F
        sp["cells"] = [{"species": "cell", "position": [float(v) for v in p]} for p in starts]
        doc["state"]["simbiotics"]["interval"] = 15.0
        c = vk.build(doc)
        w = vk.world_of(c)
        ts, mean, largest = [], [], []
        for k in range(41):
            if k:
                c.run(15.0)
            sizes = list(w.aggregate_sizes())
            alls = sizes + [1] * (w.population() - int(sum(sizes)))
            ts.append(w.time())
            mean.append(float(np.mean(alls)))
            largest.append(int(max(alls)))
        nb = len(cell_bonds(w))
        curves[rate] = (np.array(ts), np.array(mean), np.array(largest), nb)
        rows += [(rate, f"{t:.1f}", f"{m:.4f}", l) for t, m, l in zip(ts, mean, largest)]
        print(f"F rate {rate:<5g} bonds {nb:4d}  mean aggregate {mean[-1]:.2f}  largest {largest[-1]}")
    vk.write_csv(DATA / "F_aggregation.csv", ["rate", "time_s", "mean_aggregate_cells",
                                              "largest_aggregate_cells"], rows)
    finals = [curves[r][1][-1] for r in F_RATES]
    check("F", "rate 0: no bonds", curves[0.0][3] == 0, f"{curves[0.0][3]} bonds")
    check("F", "mean aggregate size non-decreasing in rate",
          all(b >= a for a, b in zip(finals, finals[1:])),
          " ".join(f"{x:.2f}" for x in finals))
    return curves


# ------------------------------------------------------------------ figures
def figures(A, Cres, Dres, F):
    plt = vk.plt
    fig, axs = plt.subplots(1, 3, figsize=(13.5, 3.9))
    a = axs[0]
    for k, (name, (t, q)) in enumerate(A.items()):
        tmax = np.nanmax(t[np.isfinite(t)])
        grid = np.linspace(0, tmax, 300)
        # "lf 0.25 on higher id" reproduces "rate 1" exactly: drawn dashed on top
        a.plot(grid, [(t > g).mean() for g in grid], color=vk.COLORS[k], label=name,
               ls="--" if "higher" in name else "-", lw=2 if "higher" in name else 1.2)
        a.plot(grid, (1 - q) ** (grid / DT), "k:", lw=0.8)
    a.set_yscale("log")
    a.set_ylim(3e-3, 1.2)
    a.set_xlim(0, 12)
    a.set_xlabel("time (s)")
    a.set_ylabel("fraction of pairs unbonded")
    a.set_title("(a) formation: data vs (1 - q)$^n$ (dotted)", fontsize=10)
    a.legend(frameon=False, fontsize=8)
    a = axs[1]
    for k, ((kk, o), (t, sep, rest)) in enumerate(Cres.items()):
        a.plot(t, sep, color=vk.COLORS[k], label=f"k {kk:g}, offset {o:g}")
        a.axhline(rest, color=vk.COLORS[k], ls=":", lw=0.8)
    a.set_xlabel("time (s)")
    a.set_ylabel("separation (um)")
    a.set_title("(b) spring: relaxes to 2r(1 + offset) (dotted)", fontsize=10)
    a.legend(frameon=False, fontsize=8)
    a = axs[2]
    for k, ((p, v), (t, sep, bonded, thr)) in enumerate(Dres.items()):
        lab = f"p {p:g}, v {v:g}" if MODE == "base" else f"p {p:g}, dv {20 if v > 1 else 2:g}"
        a.plot(t, sep, color=vk.COLORS[k], label=lab)
        a.axhline(thr, color=vk.COLORS[k], ls=":", lw=0.8)
        gone = np.argmax(bonded == 0) if (bonded == 0).any() else None
        if gone:
            a.plot(t[gone], sep[gone], "x", color=vk.COLORS[k], ms=8)
    a.set_xlim(0, 2)
    a.set_ylim(1.8, 5 if MODE == "base" else 6)
    a.set_xlabel("time (s)")
    a.set_ylabel("separation (um)")
    a.set_title("(c) breaking: R(1 + p) dotted, x = bond gone", fontsize=10)
    a.legend(frameon=False, fontsize=8)
    fig.tight_layout()
    vk.save(fig, FIGS / "adhesion_rules.svg")

    fig, (a, b) = plt.subplots(1, 2, figsize=(10, 3.9))
    for k, r in enumerate(F_RATES):
        t, m, l, _ = F[r]
        a.plot(t, m, color=vk.COLORS[k % len(vk.COLORS)], label=f"{r:g} /s")
    a.set_xlabel("time (s)")
    a.set_ylabel("mean aggregate size (cells)")
    a.set_title("(a) aggregation over time")
    a.legend(frameon=False, fontsize=9, title="bond rate")
    x = np.array([max(r, 0.01) for r in F_RATES])
    b.semilogx(x, [F[r][1][-1] for r in F_RATES], "o-", label="mean")
    b.semilogx(x, [F[r][2][-1] for r in F_RATES], "s--", label="largest")
    b.set_xlabel("bond rate (1/s; 0 plotted at 0.01)")
    b.set_ylabel("aggregate size at 600 s (cells)")
    b.set_title("(b) aggregation rises with bond rate")
    b.legend(frameon=False)
    fig.tight_layout()
    vk.save(fig, FIGS / "aggregation.svg")


def main():
    print(vk.banner(f"A03 cell-cell adhesion, mode {MODE}"))
    A = part_a()
    part_b()
    Cres = part_c()
    Dres = part_d()
    part_e()
    F = part_f()
    vk.write_csv(DATA / "checks.csv", ["part", "check", "result", "verdict"], CHECKS)
    vk.write_csv(DATA / "C_separation.csv", ["k", "offset", "time_s", "separation_um"],
                 [(k, o, f"{t:.2f}", f"{s:.9f}") for (k, o), (ts, ss, _) in Cres.items()
                  for t, s in zip(ts, ss)])
    vk.write_csv(DATA / "D_breaking.csv", ["extension_percentage", "v0", "time_s",
                                           "separation_um", "bonded"],
                 [(p, v, f"{t:.2f}", f"{s:.6f}", b) for (p, v), (ts, ss, bs, _) in Dres.items()
                  for t, s, b in zip(ts, ss, bs)])
    figures(A, Cres, Dres, F)
    ok = all(c[3] == "PASS" for c in CHECKS)
    print(f"\nOVERALL: {vk.verdict(ok)}  ({sum(c[3] == 'PASS' for c in CHECKS)}/{len(CHECKS)})")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
