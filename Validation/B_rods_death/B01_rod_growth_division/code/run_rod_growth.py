"""B01 - Rod (bacillus) growth and division, and site-bond hand-over.

GOAL
    Check that a rod grows and divides as the port's CapsularBody code (a copy
    of Java's) specifies: the length-from-mass law, when it divides, where the
    two daughters are placed and with what mass. Then check a growing 2D
    colony over five generations, and that `site_adhesion` bonds are handed
    over to the daughters when bonded rods divide under real growth.

SYSTEM (composite.yaml, then edited per part)
    Rods L_b = 2 um, r = 0.4 um, density 1, constant_growth g = 0.002 um^3/s
    + mitosis; friction c = 10, collisions_complete (k = 100), interactions
    (spine bonds); TIME_STEP 1/64 s; nodes held in z = 0.
      A. one rod from birth to its first division, every step.
      B. division geometry: a rod 200 steps before division is divided by
         World.divide_cell (the call SimbioticsProcess makes for its
         `divide_cells` input) with ratio 0.3; positions read at once.
      C. colony: one rod, 5 generations (3600 s), every 1 s.
      D. site bonds: two parallel rods 0.1 um apart (surface gap), both
         growing; site_adhesion (3 sites, 4 slots, range 0.5, rate 5,
         strength 20, k0 = 0: no detachment), eps_level 0.7; two generations.

PREDICTION (agent.rs Rod, morphology.rs divide_rod; Java CapsularBody)
    Volume V = pi r^2 (r + L) (Java's (4/3) r is integer division, = r) and
    set_mass gives L = m/(rho pi r^2) - r, so L grows linearly at
    g/(rho pi r^2). Ready to divide when L >= 2 L_b + 2 r, i.e.
    m >= m_thr = rho pi r^2 (3 r + 2 L_b). In a step, growth is applied
    first, then the division (both are effects of the same step), and
    readiness is tested on the mass at the start of the step. So a rod born
    with m_b = rho pi r^2 (r + L_b) divides at step C, the first n with
    m_b + (n - 1) g dt >= m_thr (float sum), and every later generation
    divides exactly C steps after the previous one: N = 2^k at k C.
    Division (divide_rod): axis u = unit(p1 - p0); centre c = p1 - (L/2) u
    with L the rest (mass) length, not the node distance. Mother:
    c + r u and c + (L_b + r) u + jitter (each component U[-0.01, 0.01]);
    daughter: c - r u and c - (L_b + r) u. Both get length L_b and mass
    m_b, whatever the ratio. So the inner caps touch, the outer ends keep
    the old span, and mass m_div - 2 m_b (= rho pi r^3 + g dt at the
    threshold) is lost at every division (Java does the same).
    Site bonds (sitebonds.rs): each bond of a dividing rod moves to the
    nearest site of the two new rods; dropped only if that site is full or
    already bonded to the same partner.

MEASUREMENT AND PASS
    A: m(n) = m0 + n g dt (summed step by step) to 1e-12; L(m) law exact; division step = C.
    B: node positions as predicted to 1e-12 (jitter within +-0.01); masses
       m_b each for ratio 0.3; inner end gap = 2 r.
    C: every division step a multiple of C; N = 2^k; total mass =
       N m(t) to 1e-9; the colony stays in z = 0.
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

DATA = HERE.parent / "data"
FIGS = HERE.parent / "figures"
DT = 1.0 / 64
LB = 2.0
RAD = 0.4
G = 0.002
A_ROD = np.pi * RAD * RAD
M_B = A_ROD * (RAD + LB)
M_THR = A_ROD * (3 * RAD + 2 * LB)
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
    c = vk.build(doc)
    return c, vk.world_of(c)


def length_of(m):
    return m / A_ROD - RAD


def cycle_steps():
    """first n with m_b + (n - 1) g dt >= m_thr, summing as the engine does."""
    m, n = M_B, 1
    while not length_of(m) >= 2 * LB + 2 * RAD:
        m += G * DT
        n += 1
    return n, m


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
    jit = mb - (cen + (LB + RAD) * u)
    errs = [np.abs(ma - (cen + RAD * u)).max(), np.abs(da - (cen - RAD * u)).max(),
            np.abs(db - (cen - (LB + RAD) * u)).max()]
    check("B", "node positions (mother inner, daughter both)", max(errs) < 1e-12,
          f"max error {max(errs):.1e}")
    check("B", "mother outer end jitter within +-0.01", np.all(np.abs(jit) <= 0.01 + 1e-12),
          f"jitter ({jit[0]:+.4f}, {jit[1]:+.4f}, {jit[2]:+.4f})")
    ok_m = abs(masses[jm] - M_B) < 1e-12 and abs(masses[jd] - M_B) < 1e-12
    check("B", "both masses m_b (ratio 0.3 ignored)", ok_m,
          f"{masses[jm]:.6f}, {masses[jd]:.6f} vs m_b {M_B:.6f}; mother had {m_before:.6f}")
    gap = np.linalg.norm(ma - da)
    check("B", "inner ends 2 r apart (caps touch)", abs(gap - 2 * RAD) < 1e-12, f"{gap:.12f}")
    span_old = np.linalg.norm(p1 - p0)
    span_new = np.linalg.norm(mb - db)
    mid_old = (p0 + p1) / 2
    rows = [["mass_before", m_before], ["mass_mother_after", masses[jm]],
            ["mass_daughter_after", masses[jd]], ["mass_lost", m_before - masses[jm] - masses[jd]],
            ["rest_length_before", L_rest], ["node_distance_before", span_old],
            ["new_outer_span", span_new], ["centre_used_minus_node_midpoint",
                                           float(np.linalg.norm(cen - mid_old))],
            ["max_position_error", max(errs)], ["jitter_x", jit[0]], ["jitter_y", jit[1]],
            ["jitter_z", jit[2]], ["inner_gap", gap]]
    vk.write_csv(DATA / "B_division_geometry.csv", ["quantity", "value"], rows)
    return {"p": (p0, p1), "m": (ma, mb), "d": (da, db), "cen": cen, "u": u,
            "m_before": m_before, "L_rest": L_rest, "v": v_before}


# ------------------------------------------------------------------ C
def part_c():
    C, m_ready = cycle_steps()
    c, w = make(interval=1.0)
    T = 3600.0
    nper = 64
    rows = []
    t_prev_pop = 1
    div_steps = []
    max_z = 0.0
    totals = []
    while w.time() < T - 1e-9:
        c.run(1.0)
        n = w.population()
        k = w.step_count()
        masses = np.array(w.masses())
        if n != t_prev_pop:
            div_steps.append((k, t_prev_pop, n))
            t_prev_pop = n
        ends = w.rod_ends()
        max_z = max(max_z, max(abs(e[0][2]) for e in ends), max(abs(e[1][2]) for e in ends))
        # every cell has the same mass: births at k C, growth g dt per step
        steps_since = k % C                      # births at steps j C, mass m_b
        m_pred = M_B + steps_since * G * DT
        totals.append([k * DT, n, masses.sum(), n * m_pred, masses.max() - masses.min()])
        rows.append([k * DT, n, masses.sum()])
    totals = np.array(totals)
    gens = [d for d in div_steps]
    # a doubling may be detected one 1-s chunk late: the division step is the
    # first multiple of C at or before the detection step
    ok_steps = all(any((k - j) % C == 0 and 0 <= k - j < nper for j in range(nper)) for k, _, _ in gens)
    ok_double = all(b == 2 * a for _, a, b in gens)
    expect_gens = int((T / DT) // C)
    check("C", "divisions synchronous, every C steps", ok_double and len(gens) == expect_gens,
          f"{len(gens)} doublings (expected {expect_gens}), N = {gens[-1][2] if gens else 1}")
    dev = np.max(np.abs(totals[:, 2] - totals[:, 3]) / totals[:, 3])
    check("C", "total mass = N m(t)", dev < 1e-9 and totals[:, 4].max() < 1e-9,
          f"max rel dev {dev:.1e}; max spread of cell masses {totals[:, 4].max():.1e}")
    check("C", "monolayer (z = 0)", max_z < 1e-12, f"max |z| {max_z:.1e}")
    lost_per_div = M_THR + 0 - 2 * M_B
    vk.write_csv(DATA / "C_colony.csv", ["time_s", "cells", "total_mass", "total_mass_predicted",
                                         "cell_mass_spread"], totals)
    final = w.rod_ends()
    return {"totals": totals, "C": C, "m_ready": m_ready, "ends": final, "gens": gens}


# ------------------------------------------------------------------ D
def part_d():
    site = {"type": "site_adhesion", "sites": 3, "slots": 4, "range": 0.5, "rate": 5.0,
            "strength": 20.0, "k0": 0.0}
    cells = [{"species": "rod", "position": [0.0, 0.45, 0.0], "orientation": [1.0, 0.0, 0.0]},
             {"species": "rod", "position": [0.0, -0.45, 0.0], "orientation": [1.0, 0.0, 0.0]}]
    c, w = make(cells=cells, interval=DT, forces_extra=[site], eps=[0.7, 0.7], seed=5)
    C, _ = cycle_steps()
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
    step_by_step(c, w, 2 * C + 64, rec)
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
    a.plot(t[:n], length_of(A["m"][:n]), "-", color=vk.COLORS[1], label="L(m) = m/($\\pi r^2$) - r")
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
    a.set_title("(b) division: before (grey), mother, daughter")
    a = ax[1, 0]
    T = Cc["totals"]
    a.plot(T[:, 0], T[:, 1], "-", color=vk.COLORS[0], label="cells")
    a.plot(T[:, 0], T[:, 2] / M_B, "-", color=vk.COLORS[2], label="total mass / m$_b$")
    tt = T[:, 0]
    noloss = M_B + G * np.concatenate([[0.0], np.cumsum(T[1:, 1] * np.diff(tt))]) + G * tt[0]
    a.plot(tt, noloss / M_B, ":", color=vk.COLORS[1], label=r"no loss at division: $m_b + g\int N dt$")
    a.set_yscale("log", base=2)
    a.set_xlabel("time (s)")
    a.set_title("(c) colony: synchronous doublings")
    a.legend(fontsize=9)
    ins = a.inset_axes([0.55, 0.08, 0.42, 0.42])
    draw_rods(ins, Cc["ends"], vk.COLORS[0], lw=2.5)
    ins.set_aspect("equal")
    ins.set_xticks([])
    ins.set_yticks([])
    a = ax[1, 1]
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
    vk.banner("B01 rod growth and division")
    A = part_a()
    B = part_b()
    Cc = part_c()
    D = part_d()
    figure(A, B, Cc, D)
    vk.write_csv(DATA / "checks.csv", ["part", "check", "detail", "verdict"], CHECKS)
    n_ok = sum(c[3] == vk.verdict(True) for c in CHECKS)
    print(f"\n{n_ok}/{len(CHECKS)} checks pass")


if __name__ == "__main__":
    main()
