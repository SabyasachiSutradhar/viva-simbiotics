"""B01 - Rod (bacillus) growth and division, and site-bond hand-over.

MODES
    base: Java's division rule (PORT_ROD_DIVISION_JAVA = 1, set by the mode:
      both daughters reset to the birth length and mass); parts A, B, C. No
      site bonds: `site_adhesion` is a port extension, refused in base.
    updated: half-mass division (each daughter m/2), parts A, B, C and D
      (site-bond hand-over). Rods move overdamped (no friction force, no
      mass in the motion).

GOAL
    Check that a rod grows and divides as the port's CapsularBody code (a copy
    of Java's) specifies: the length-from-mass law, when it divides, where the
    two daughters are placed and with what mass. Then check a growing 2D
    colony over five generations, and that `site_adhesion` bonds are handed
    over to the daughters when bonded rods divide under real growth.

SYSTEM (composite.yaml, then edited per part)
    Rods L_b = 2 um, r = 0.4 um, density 1, constant_growth g = 0.002 um^3/s
    + mitosis; collisions_complete (k = 100), interactions (spine bonds,
    INTERNAL_SPRING_CONSTANT 50); TIME_STEP 1/64 s; nodes held in z = 0.
    base: friction c = 10 (Newtonian update).
    updated: "dynamics" viscosity 1 pN s/um^2, temperature 298.15 K
      (thermal motion on; the checks below do not depend on positions after
      a step). Stability: smallest drag g_par = 6.69 (birth rod end node),
      stiffest spring 100, so dt = 0.0156 < 0.067.
      A. one rod from birth to its first division, every step.
      B. division geometry: a rod 200 steps before division is divided by
         World.divide_cell (the call SimbioticsProcess makes for its
         `divide_cells` input) with ratio 0.3; positions read at once.
      C. colony: one rod, 5 generations (3600 s), every 1 s, with the mode's
         division rule (base: Java; updated: half mass).
      D. (updated only) site bonds: two parallel rods 0.1 um apart (surface gap), both
         growing; site_adhesion (3 sites, 4 slots, range 0.5, rate 5,
         strength 20, k0 = 0: no detachment), eps_level 0.7; two generations.

PREDICTION (agent.rs Rod, morphology.rs divide_rod; Java CapsularBody)
    Volume V = pi r^2 (L + c r), with end-cap factor c = 4/3 in updated (the
    true capsule) and c = 1 in base (Java writes (4/3) r, integer division).
    set_mass gives L = m/(rho pi r^2) - c r, so L grows linearly at
    g/(rho pi r^2). Ready to divide when L >= 2 L_b + 2 r, i.e.
    m >= m_thr = rho pi r^2 (2 L_b + 2 r + c r). In a step, growth is applied
    first, then the division (both are effects of the same step), and
    readiness is tested on the mass at the start of the step. So a rod born
    with m_b = rho pi r^2 (L_b + c r) divides at step C1, the first n with
    m_b + (n - 1) g dt >= m_thr (float sum), with mass m_div = m + g dt.
    Division, updated (divide_rod, port rule): each daughter gets m_div / 2 (exact in
    floating point) and the length set_mass gives, L_d = m_div/(2 rho pi r^2)
    - c r = L/2 - c r/2, so the outer span grows from L + 2r to
    2 L_d + 4r = L + (4 - c) r. Later cycles start from m_div / 2 ~ m_thr / 2, not m_b,
    so they are shorter; the whole sequence is predicted by iterating the
    per-step rule on one scalar mass (every cell is identical). Mass is
    conserved: total = m_0 + g dt sum_k N_k.
    Placement: axis u = unit(p1 - p0); centre c = p1 - (L/2) u with L the
    rest (mass) length, not the node distance. Mother: c + r u and
    c + (L_d + r) u + jitter (each component U[-0.01, 0.01]); daughter:
    c - r u and c - (L_d + r) u. The ratio is ignored (both halves equal).
    Division, base (Java rule, PORT_ROD_DIVISION_JAVA = 1): both daughters
    reset to L_b and m_b, so m_div - 2 m_b (>= rho pi r^3) is lost at every
    division and every cycle is C1 steps. Placement as above with L_d = L_b:
    the new outer span is 2 L_b + 2 r (+ jitter), whatever the mother's
    length was.
    Site bonds (sitebonds.rs): each bond of a dividing rod moves to the
    nearest site of the two new rods; dropped only if that site is full or
    already bonded to the same partner.

MEASUREMENT AND PASS
    None of the checks reads a velocity or a Newtonian trajectory: growth,
    the division step, masses and the placement (read on the division step,
    before any motion) are the same rule in both modes; only the division
    rule differs.
    A: m(n) = m0 + n g dt (summed step by step) to 1e-12; division step =
       C1; each daughter m_div / 2 with length L_d (updated) or m_b with
       length L_b (base).
    B: node positions as predicted to 1e-12 (jitter within +-0.01); masses
       m/2 (updated) or m_b (base) each for ratio 0.3; inner end gap = 2 r;
       outer span L + r (updated) or 2 L_b + 2 r (base) within the jitter.
    C: N(t) and every cell's mass equal the scalar prediction; the colony
       stays in z = 0; updated: total mass = m_0 + g dt sum N to 1e-12
       (conserved); base: cycles of C1 steps, total mass = N m_cell (mass
       lost at each division).
    D: no bond dropped or broken at any division step (ended counter
       unchanged), every cell bonded after each division, max surface gap of
       any bond < range.

Run:  PYTHONPATH=$PWD python Validation/B_rods_death/B01_rod_growth_division/code/run_rod_growth.py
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
DYNAMICS = {"viscosity": 1.0, "temperature": 298.15}
DT = 1.0 / 64
LB = 2.0
RAD = 0.4
G = 0.002
A_ROD = np.pi * RAD * RAD
CAP = 1.0                       # end-cap factor c in V = pi r^2 (L + c r); set in main
M_B = M_THR = None              # birth and division-threshold masses; set in main
CHECKS = []


def check(part, name, ok, detail):
    CHECKS.append((part, name, detail, vk.verdict(ok)))
    print(f"{part} {name:46s} {detail}  {vk.verdict(ok)}")
    return ok


def make(cells=None, interval=1.0, forces_extra=None, eps=None, seed=1):
    doc = vk.load_composite_doc(HERE / "composite.yaml")
    cfg = vk.sim_config(doc)
    sp = cfg["spec"]
    if cells is not None:
        sp["cells"] = cells
    if forces_extra:
        sp["forces"] = sp["forces"][:-1] + forces_extra + sp["forces"][-1:]
    if eps is not None:
        cfg["initial_eps_levels"] = eps
    sp["seed"] = seed
    doc["state"]["simbiotics"]["interval"] = interval
    vk.set_mode(doc, MODE, DYNAMICS if MODE == "updated" else None)
    c = vk.build(doc)
    return c, vk.world_of(c)


def java():
    return MODE == "base"


def daughter_mass(m_div):
    return M_B if java() else m_div / 2.0


def length_of(m):
    return m / A_ROD - CAP * RAD


def cycle_steps():
    """first n with m_b + (n - 1) g dt >= m_thr, summing as the engine does."""
    m, n = M_B, 1
    while not length_of(m) >= 2 * LB + 2 * RAD:
        m += G * DT
        n += 1
    return n, m


def ready(m):
    return length_of(m) >= 2 * LB + 2 * RAD


def predict_cell(nsteps, java=False):
    """per-step rule on one cell's mass: growth, then division if the mass at
    the start of the step was ready. Returns mass after each step (index 0 =
    initial) and the division steps."""
    m = M_B
    out = [m]
    divs = []
    for k in range(1, nsteps + 1):
        r = ready(m)
        m += G * DT
        if r:
            m = M_B if java else m / 2.0
            divs.append(k)
        out.append(m)
    return np.array(out), divs


def step_by_step(c, w, nsteps, every=lambda w: None):
    start = w.step_count()
    while w.step_count() < start + nsteps:
        before = w.step_count()
        c.run(DT)
        assert w.step_count() == before + 1
        every(w)


# ------------------------------------------------------------------ A
def part_a():
    C, m_ready = cycle_steps()
    c, w = make(interval=DT)
    m = [w.masses()[0]]
    L = [np.linalg.norm(np.subtract(*w.rod_ends()[0]))]
    pop = [1]

    def rec(w):
        m.append(w.masses()[0])
        L.append(np.linalg.norm(np.subtract(*w.rod_ends()[0])))
        pop.append(w.population())
        if pop[-1] == 2 and pop[-2] == 1:
            first_daughters.extend(w.masses())
    first_daughters = []
    step_by_step(c, w, C + 5, rec)
    m, L, pop = np.array(m), np.array(L), np.array(pop)
    n_div = int(np.flatnonzero(pop == 2)[0])
    pre = np.arange(n_div)
    m_pred = [m[0]]
    for _ in range(n_div - 1):
        m_pred.append(m_pred[-1] + G * DT)     # the engine adds g dt each step
    err_m = np.max(np.abs(m[pre] - np.array(m_pred)))
    check("A", "mass grows by g dt per step", err_m < 1e-12, f"max |m - m_pred| {err_m:.1e}")
    check("A", "division step = C", n_div == C,
          f"step {n_div} vs C = {C} ({C*DT:.2f} s); m before = {m[n_div-1]:.6f} >= m_thr {M_THR:.6f}")
    m_div = m[n_div - 1] + G * DT
    md = np.array(first_daughters)              # read on the division step
    m_d = daughter_mass(m_div)
    ok = len(md) == 2 and np.all(np.abs(md - m_d) <= 1e-12 * m_d)
    ld = length_of(m_d)
    rule = "m_b, length L_b (Java)" if java() else "m_div / 2, length L_d"
    check("A", f"daughters each {rule}", ok,
          f"{md[0]:.9f}, {md[1]:.9f} vs {m_d:.9f}; L_d = {ld:.4f} (L_b {LB}); "
          f"lost m_div - sum = {m_div - md[:2].sum():.6f}")
    lag = L[pre] - length_of(m[pre])
    vk.write_csv(DATA / "A_growth.csv", ["step", "time_s", "mass", "rest_length", "node_distance"],
                 [[k, k * DT, m[k], length_of(m[k]), L[k]] for k in range(0, len(m), 64)])
    return {"m": m, "L": L, "n_div": n_div, "C": C, "lag": lag}


# ------------------------------------------------------------------ B
def part_b():
    C, _ = cycle_steps()
    c, w = make(interval=DT, cells=[{"species": "rod", "position": [0.0, 0.0, 0.0],
                                     "orientation": [0.8, 0.6, 0.0]}])
    step_by_step(c, w, C - 200)
    (p0, p1), = w.rod_ends()
    p0, p1 = np.array(p0), np.array(p1)
    m_before = w.masses()[0]
    L_rest = length_of(m_before)
    v_before = np.array(w.velocities()[0])
    mid = w.cell_ids()[0]
    w.divide_cell(int(mid), 0.3)
    ids = list(w.cell_ids())
    ends = w.rod_ends()
    masses = w.masses()
    jm = ids.index(mid)
    jd = 1 - jm
    u = (p1 - p0) / np.linalg.norm(p1 - p0)
    cen = p1 - (L_rest / 2) * u
    ma, mb = np.array(ends[jm][0]), np.array(ends[jm][1])
    da, db = np.array(ends[jd][0]), np.array(ends[jd][1])
    LD = LB if java() else length_of(m_before / 2)
    jit = mb - (cen + (LD + RAD) * u)
    errs = [np.abs(ma - (cen + RAD * u)).max(), np.abs(da - (cen - RAD * u)).max(),
            np.abs(db - (cen - (LD + RAD) * u)).max()]
    check("B", "node positions (mother inner, daughter both)", max(errs) < 1e-12,
          f"max error {max(errs):.1e}")
    check("B", "mother outer end jitter within +-0.01", np.all(np.abs(jit) <= 0.01 + 1e-12),
          f"jitter ({jit[0]:+.4f}, {jit[1]:+.4f}, {jit[2]:+.4f})")
    m_d = daughter_mass(m_before)
    ok_m = abs(masses[jm] - m_d) <= 1e-12 * m_d and abs(masses[jd] - m_d) <= 1e-12 * m_d
    check("B", "both masses " + ("m_b (Java)" if java() else "m/2") + " (ratio 0.3 ignored)", ok_m,
          f"{masses[jm]:.6f}, {masses[jd]:.6f}; mother had {m_before:.6f}")
    gap = np.linalg.norm(ma - da)
    check("B", "inner ends 2 r apart (caps touch)", abs(gap - 2 * RAD) < 1e-12, f"{gap:.12f}")
    span_old = np.linalg.norm(p1 - p0)
    span_new = np.linalg.norm(mb - db)
    mid_old = (p0 + p1) / 2
    rows = [["mass_before", m_before], ["mass_mother_after", masses[jm]],
            ["mass_daughter_after", masses[jd]], ["mass_lost", m_before - masses[jm] - masses[jd]],
            ["rest_length_before", L_rest], ["daughter_length", LD], ["node_distance_before", span_old],
            ["new_outer_span", span_new], ["centre_used_minus_node_midpoint",
                                           float(np.linalg.norm(cen - mid_old))],
            ["max_position_error", max(errs)], ["jitter_x", jit[0]], ["jitter_y", jit[1]],
            ["jitter_z", jit[2]], ["inner_gap", gap]]
    vk.write_csv(DATA / "B_division_geometry.csv", ["quantity", "value"], rows)
    if java():
        span_pred = 2 * LB + 2 * RAD
        check("B", "outer span = 2 L_b + 2 r (Java: daughters at L_b)",
              abs(span_new - span_pred) < 0.02,
              f"span {span_old:.4f} -> {span_new:.4f} (predicted {span_pred:.4f} + jitter)")
    else:
        grow = (2 - CAP) * RAD
        check("B", "outer span grows by (2 - c) r (two new caps)",
              abs((span_new - span_old) - grow) < 0.02,
              f"span {span_old:.4f} -> {span_new:.4f} (L + 2r -> 2 L_d + 4r = L + (4 - c) r; "
              f"growth {span_new - span_old:.4f} vs {grow:.4f})")
    return {"p": (p0, p1), "m": (ma, mb), "d": (da, db), "cen": cen, "u": u,
            "m_before": m_before, "L_rest": L_rest, "v": v_before}


# ------------------------------------------------------------------ C
def part_c():
    jv = java()
    T = 3600.0
    nsteps = int(round(T / DT))
    m_cell, divs = predict_cell(nsteps, jv)
    n_pred = np.ones(nsteps + 1)
    for k in divs:
        n_pred[k:] *= 2
    # the mass a colony would have if nothing were lost: m_0 + g dt sum N
    # (the N after step k-1 grows in step k), summed as the engine does
    noloss = np.empty(nsteps + 1)
    noloss[0] = M_B
    tot = M_B
    for k in range(1, nsteps + 1):
        tot += n_pred[k - 1] * G * DT
        noloss[k] = tot
    c, w = make(interval=1.0)
    rows = []
    max_z = 0.0
    bad_n = 0
    worst_m = 0.0
    while w.time() < T - 1e-9:
        c.run(1.0)
        k = w.step_count()
        n = w.population()
        masses = np.array(w.masses())
        bad_n += n != n_pred[k]
        worst_m = max(worst_m, np.max(np.abs(masses - m_cell[k])))
        ends = w.rod_ends()
        max_z = max(max_z, max(abs(e[0][2]) for e in ends), max(abs(e[1][2]) for e in ends))
        rows.append([k * DT, n, masses.sum(), n_pred[k] * m_cell[k], noloss[k]])
    rows = np.array(rows)
    tag = "C"
    cyc = np.diff([0] + divs)
    check(tag, "N(t) and every cell mass = per-step prediction", bad_n == 0 and worst_m < 1e-9,
          f"{len(divs)} doublings at steps {divs}; cycles {list(map(int, cyc))}; "
          f"N = {int(rows[-1, 1])}; max |m - m_pred| {worst_m:.0e}")
    rel = np.abs(rows[:, 2] - rows[:, 4]) / rows[:, 4]
    if jv:
        check(tag, "cycle = C1 every generation; mass lost at each division",
              len(set(cyc)) == 1 and np.max(np.abs(rows[:, 2] - rows[:, 3]) / rows[:, 3]) < 1e-9,
              f"total mass {rows[-1, 2]:.3f} vs no-loss {rows[-1, 4]:.3f}: {100*rel[-1]:.1f} % low")
    else:
        check(tag, "mass conserved: total = m_0 + g dt sum N", rel.max() < 1e-12,
              f"max rel dev {rel.max():.1e}; total {rows[-1, 2]:.6f} vs {rows[-1, 4]:.6f}")
    check(tag, "monolayer (z = 0)", max_z < 1e-12, f"max |z| {max_z:.1e}")
    vk.write_csv(DATA / "C_colony.csv",
                 ["time_s", "cells", "total_mass", "total_mass_predicted", "total_mass_no_loss"], rows)
    return {"totals": rows, "divs": divs, "ends": w.rod_ends()}


# ------------------------------------------------------------------ D
def part_d():
    site = {"type": "site_adhesion", "sites": 3, "slots": 4, "range": 0.5, "rate": 5.0,
            "strength": 20.0, "k0": 0.0}
    cells = [{"species": "rod", "position": [0.0, 0.45, 0.0], "orientation": [1.0, 0.0, 0.0]},
             {"species": "rod", "position": [0.0, -0.45, 0.0], "orientation": [1.0, 0.0, 0.0]}]
    c, w = make(cells=cells, interval=DT, forces_extra=[site], eps=[0.7, 0.7], seed=5)
    _, divs = predict_cell(int(3000 / DT))
    log = []
    prev = {"n": 2, "ended": 0, "formed": 0, "bonds": 0, "bad": 0}
    events = []
    max_gap = [0.0]

    def rec(w):
        n = w.population()
        formed, ended = w.site_bond_events()
        pts = w.site_bond_points()
        gaps = [np.linalg.norm(np.subtract(a, b)) - 2 * RAD for a, b in pts]
        if gaps:
            max_gap[0] = max(max_gap[0], max(gaps))
        k = w.step_count()
        if n != prev["n"]:
            counts = w.cell_site_bond_counts()
            events.append([k, prev["n"], n, w.site_bond_count(), ended - prev["ended"],
                           min(counts), formed])
        nb = w.site_bond_count()
        if nb != prev["bonds"] + (formed - prev["formed"]) - (ended - prev["ended"]):
            prev["bad"] += 1
        prev["n"], prev["ended"], prev["formed"], prev["bonds"] = n, ended, formed, nb
        if k % 64 == 0:
            log.append([k * DT, n, w.site_bond_count(), formed, ended])
    step_by_step(c, w, divs[1] + 64, rec)
    ok_drop = all(e[4] == 0 for e in events)
    ok_bonded = all(e[5] >= 1 for e in events)
    check("D", "no bond dropped or broken at division", ok_drop and len(events) == 2,
          f"{len(events)} division steps; ended counter changes {[e[4] for e in events]}")
    check("D", "every cell bonded after each division", ok_bonded,
          f"min bonds per cell {[e[5] for e in events]}; bonds {[e[3] for e in events]}")
    formed, ended = w.site_bond_events()
    check("D", "bonds = formed - ended, every step", prev["bad"] == 0,
          f"{formed} formed, {ended} ended (detached or beyond range), {w.site_bond_count()} live; "
          f"max surface gap seen {max_gap[0]:.4f} um (range 0.5)")
    vk.write_csv(DATA / "D_site_bonds.csv", ["time_s", "cells", "bonds", "formed", "ended"], log)
    vk.write_csv(DATA / "D_division_events.csv",
                 ["step", "cells_before", "cells_after", "bonds", "ended_in_step", "min_bonds_per_cell",
                  "formed_total"], events)
    return {"log": np.array(log), "ends": w.rod_ends(), "pts": w.site_bond_points(), "events": events}


# ------------------------------------------------------------------ figures
def draw_rods(ax, ends, color, lw=None):
    for a, b in ends:
        ax.plot([a[0], b[0]], [a[1], b[1]], "-", color=color, lw=lw or 7, solid_capstyle="round", alpha=0.7)


def figure(A, B, Cc, D):
    fig, ax = vk.plt.subplots(2, 2, figsize=(11, 9))
    a = ax[0, 0]
    t = np.arange(len(A["m"])) * DT
    n = A["n_div"]
    a.plot(t[:n:1600], A["L"][:n:1600], "o", ms=5, color=vk.COLORS[0], label="engine node distance")
    a.plot(t[:n], length_of(A["m"][:n]), "-", color=vk.COLORS[1], label="L(m) = m/($\\pi r^2$) - c r")
    a.axhline(2 * LB + 2 * RAD, color="0.5", ls=":", label="2 L$_b$ + 2 r")
    a.axvline(n * DT, color="0.5", ls="--", lw=0.8)
    a.set_xlabel("time (s)")
    a.set_ylabel(r"spine length ($\mu$m)")
    a.set_title(f"(a) growth to division (step {n} = C)")
    a.legend(fontsize=9)
    a = ax[0, 1]
    p0, p1 = B["p"]
    draw_rods(a, [(p0, p1)], "0.6", lw=22)
    draw_rods(a, [B["m"]], vk.COLORS[0], lw=12)
    draw_rods(a, [B["d"]], vk.COLORS[1], lw=12)
    a.plot(*B["cen"][:2], "k+", ms=12)
    a.set_aspect("equal")
    a.set_xlabel(r"x ($\mu$m)")
    a.set_ylabel(r"y ($\mu$m)")
    a.set_title("(b) division: before (grey), mother, daughter\n"
                + ("(Java: each reset to L$_b$, m$_b$)" if java() else "(each m/2; span grows by r)"))
    a = ax[1, 0]
    T = Cc["totals"]
    rule = "Java rule" if java() else "half-mass rule"
    a.plot(T[:, 0], T[:, 1], "-", color=vk.COLORS[0], label=f"cells ({rule})")
    a.plot(T[:, 0], T[:, 2] / M_B, "-", color=vk.COLORS[2], label=f"total mass / m$_b$ ({rule})")
    a.plot(T[:, 0], T[:, 3] / M_B, "--", color="k", lw=0.8, label="N m$_{cell}$ predicted / m$_b$")
    a.plot(T[:, 0], T[:, 4] / M_B, ":", color="k", lw=1.5, label=r"$m_0 + g\,dt\sum N$ (no loss)")
    a.set_yscale("log", base=2)
    a.set_xlabel("time (s)")
    a.set_title("(c) colony: " + ("Java's rule loses mass at each division" if java()
                                   else "half-mass division conserves mass"))
    a.legend(fontsize=8, loc="upper left")
    ins = a.inset_axes([0.55, 0.08, 0.42, 0.42])
    draw_rods(ins, Cc["ends"], vk.COLORS[0], lw=2.5)
    ins.set_aspect("equal")
    ins.set_xticks([])
    ins.set_yticks([])
    a = ax[1, 1]
    if D is None:
        a.text(0.5, 0.5, "(d) site bonds: site_adhesion is a port\nextension, refused in base mode\n"
               "(see figures/updated)", ha="center", va="center", transform=a.transAxes,
               fontsize=11, color="0.4")
        a.set_axis_off()
        fig.tight_layout()
        vk.save(fig, FIGS / "rod_growth_division.svg")
        return
    draw_rods(a, D["ends"], vk.COLORS[0], lw=14)
    for x, y in D["pts"]:
        a.plot([x[0], y[0]], [x[1], y[1]], "-", color=vk.COLORS[1], lw=1.5)
    a.set_aspect("equal")
    a.set_xlabel(r"x ($\mu$m)")
    a.set_ylabel(r"y ($\mu$m)")
    a.set_title(f"(d) site bonds after two generations ({len(D['pts'])} bonds)")
    fig.tight_layout()
    vk.save(fig, FIGS / "rod_growth_division.svg")


def main():
    global DATA, FIGS, MODE, CAP, M_B, M_THR
    MODE = vk.current_mode(MODES)
    DATA, FIGS = vk.out_dirs(HERE.parent, MODE)
    CAP = vk.cap_factor(MODE)
    M_B = vk.rod_volume(RAD, LB, MODE)
    M_THR = vk.rod_volume(RAD, 2 * LB + 2 * RAD, MODE)
    print(vk.banner(f"B01 rod growth and division (mode {MODE})"))
    A = part_a()
    B = part_b()
    Cc = part_c()
    D = part_d() if MODE == "updated" else None
    if D is None:
        print("D site bonds: skipped (site_adhesion is a port extension, refused in base mode)")
    figure(A, B, Cc, D)
    vk.write_csv(DATA / "checks.csv", ["part", "check", "detail", "verdict"], CHECKS)
    n_ok = sum(c[3] == vk.verdict(True) for c in CHECKS)
    print(f"\n{n_ok}/{len(CHECKS)} checks pass")
    print(f"OVERALL: {vk.verdict(n_ok == len(CHECKS))}")


if __name__ == "__main__":
    main()
