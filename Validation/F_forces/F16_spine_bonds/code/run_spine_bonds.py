"""F16 - the rod spine: a spring between a rod's two end caps.

MODES
    base and updated.

GOAL
    Check the bond that holds a rod together (applied by `interactions`, or
    by `physical_bonds`): its spring law k (d - L) with k =
    INTERNAL_SPRING_CONSTANT and L = the spine length; that it breaks once
    stretched by more than 1.25 L and that this kills the cell; and that the
    force follows the CURRENT cap distance at every step while the rod moves.
    Also: without `interactions` the caps are not held together at all.
    updated: a stretched spine relaxes geometrically, without overshoot,
    under the overdamped update (base rings; shown alongside).

SYSTEM (composite.yaml; edited per part)
    40 um box, x z periodic, y solid; a rod (radius 0.4, spine L = 2.0, equal
    caps) standing upright, its lower cap held to the floor by a stiff
    substrate bond (k 100; cell_adhesion without the per-cap limit, which is
    a port extension: only the lower cap is in range of the floor anyway).
    dt 0.01 s.
  base: gravity -G lifts both caps (m_n G each); friction 2.
      (a) static: spine k in {1, 5}, G in {0.25, 0.5, 1, 2} x k, 40 s;
      (b) breaking: spine k 1, G = 0.9 G* and 1.1 G*, G* = 1.25 L k / m_n;
      (c) dynamics: spine k 1, lifted with G = 1 for 20 s, then gravity and
          friction set to 0 (World.set_force_constant): the upper cap now
          feels the spine alone; 5 s. Run with `interactions` and with
          `physical_bonds`;
      (d) gravity 1 DOWN for 40 s, with `interactions` (control) and without
          any bond force.
  updated: no friction/gravity forces; "dynamics" viscosity eta = 0.25,
      temperature 0. The lift is a buoyant weight with delta_rho < 0: force
      c V_node upwards per node, c = |delta_rho| g 1e-6 (pN/um^3; values far
      above biology, chosen to give pN pulls), V_node = (pi r^2 d + 4/3 pi
      r^3)/2 with d the CURRENT spine length. Stability: k_max = 100 (hold
      bond), smallest drag g_par = 1.67 at birth, so dt < 0.017.
      (a) static: k in {1, 5}, c in {0.25, 0.5, 1, 1.5} x k, 120 s;
      (b) breaking: k 1, c = 0.9 c* and 1.1 c* (c* below), 120 s;
      (c) relaxation: a free rod (centre y = 0, along x, no floor contact),
          k 1; constant_growth at -30 um^3/s for ONE step, then rate 0: the
          rest length drops from L = 2 to L' = L - 30 dt / (pi r^2) = 1.403
          while the caps are still 2 apart, so the spine starts stretched by
          0.597 and relaxes; 10 s. With `interactions` and `physical_bonds`.
          The same protocol in base (friction 2 and 0.5) is run for the figure.
      (d) weight DOWN (delta_rho > 0, c = 1), 120 s, with `interactions` and
          without any bond force.

PREDICTION (morphology.rs internal_bond, interactions.rs update_bonds / bond_force)
    Spine: k = INTERNAL_SPRING_CONSTANT, rest L, breaks when d - L > 1.25 L
    (then the cell is killed). Force on each cap k (d - L) towards the other.
  base:
    (a) the upper cap pulls the spine with m_n G: d = L + m_n G / k.
    (b) holds for G < G* = 1.25 L k / m_n; above, the cell dies.
    (c) F_upper,n = m_n (x_{n+1} - 2 x_n + x_{n-1}) / dt^2 = -k (d_n - L) u_n
        at every step (d_n, u_n from the positions at step n).
    (d) with the spine the upper cap is held at d = L - m_n g / k; without
        it the upper cap falls onto the floor next to the lower one (d -> 0).
  updated (statics do not depend on drag; the pull grows with d):
    (a) k (d - L) = c (pi r^2 d + 4/3 pi r^3) / 2, so
        d = (L + c (4/3) pi r^3 / (2k)) / (1 - c pi r^2 / (2k)).
    (b) the cell survives iff that d < 2.25 L, i.e. c < c* with
        c* = 1.25 L k / V_node(2.25 L) = 1.976 (k 1).
    (c) both caps move along the axis with drag g_par(d_n) of one end node
        (valkit.rod_cap_drag, from the current spine length); explicit Euler
        of a spring between two equal drags:
            e_{n+1} = e_n (1 - 2 k dt / g_par(d_n)),   e = d - L'
        a geometric decay (factor 0.988 here) that never changes sign: no
        overshoot. (Base, for comparison: the stretch obeys m_n e'' = -2 k e
        - gamma e', damping ratio zeta = gamma / (2 sqrt(2 k m_n)), m_n =
        0.603: zeta = 0.91 at friction 2, which barely rings, and 0.23 at
        friction 0.5, which overshoots below L' by ~ e_0 exp(-pi zeta /
        sqrt(1 - zeta^2)) = 0.48 e_0 in the continuous limit. Both are run
        for the figure, not graded.)
    (d) with the spine: k (L - d) = c V_node(d), so
        d = (L - c (4/3) pi r^3 / (2k)) / (1 + c pi r^2 / (2k));
        without it the upper cap sinks onto the lower one (d -> 0).

MEASUREMENT / PASS
  base: (a) d within 1e-6 of the prediction; (b) cell alive iff G < G*;
    (c) per-step force error within 1e-9 x max |F|; physical_bonds identical
    to interactions; (d) control within 1e-6, collapse to d < 0.01 um.
  updated: (a) d within 1e-6; (b) alive iff c < c*; (c) every step's e_n
    equals the iterated prediction to 1e-9 x e_0, e_n > 0 at every step (no
    overshoot) and decreasing; physical_bonds identical; (d) control within
    1e-6, collapse to d < 0.01 um.

Run:  PYTHONPATH=$PWD python Validation/F_forces/F16_spine_bonds/code/run_spine_bonds.py
      (add --mode updated, or set VALIDATION_MODE)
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
DT = 0.01
L = 2.0


def make(k_spine, G, bond_force="interactions", friction=2.0):
    doc = vk.load_composite_doc(HERE / "composite.yaml")
    spec = vk.sim_config(doc)["spec"]
    spec["constants"]["INTERNAL_SPRING_CONSTANT"] = k_spine
    spec["forces"] = [{"type": "friction", "constant": friction},
                      {"type": "gravity", "constant": -G}]
    if bond_force:
        spec["forces"].append({"type": bond_force})
    vk.set_mode(doc, "base")
    comp = vk.build(doc)
    w = vk.world_of(comp)
    m_n = comp.state["simbiotics"]["instance"]._readout()["agent_masses"][0] / 2
    return comp, w, m_n


def step_to(comp, w, n):
    while w.step_count() < n:
        comp.run(DT)


def spine(w):
    e = w.rod_ends()
    if not e or e[0] is None:
        return None
    a, b = np.array(e[0][0]), np.array(e[0][1])
    return a, b


def part_a(rows):
    ok_all, pts = True, []
    for k in (1.0, 5.0):
        for G in (0.25, 0.5, 1.0, 2.0):
            comp, w, m_n = make(k, G * k)        # lift scales with k: same stretch range
            step_to(comp, w, 4000)
            a, b = spine(w)
            d = np.linalg.norm(b - a)
            pred = L + m_n * G * k / k
            ok = abs(d - pred) < 1e-6 and len(w.cell_ids()) == 1
            ok_all &= ok
            print(f"(a) spine k {k:g}, lift {G * k:g}: length {d:.8f} (predicted L + m_n G/k = "
                  f"{pred:.8f})  {vk.verdict(ok)}")
            rows.append(("a", k, G * k, d, pred, "alive", vk.verdict(ok)))
            pts.append((k, G * k, d, pred, m_n))
    return ok_all, pts


def part_b(rows):
    ok_all = True
    _c, _w, m_n = make(1.0, 0.0)
    gstar = 1.25 * L * 1.0 / m_n
    for f in (0.9, 1.1):
        comp, w, _m = make(1.0, f * gstar)
        step_to(comp, w, 4000)
        alive = len(w.cell_ids()) == 1
        sp = spine(w)
        d = np.linalg.norm(sp[1] - sp[0]) if (alive and sp) else float("nan")
        ok = alive == (f < 1)
        ok_all &= ok
        print(f"(b) spine k 1, lift {f} G* ({f * gstar:.4f}): cell {'alive' if alive else 'killed'}"
              + (f", spine {d:.6f} (break at {L * 2.25:g})" if alive else "") + f"  {vk.verdict(ok)}")
        rows.append(("b", 1.0, f * gstar, d, L + m_n * f * gstar, "alive" if alive else "killed",
                     vk.verdict(ok)))
    return ok_all, gstar


def part_c(rows):
    ok_all, traces = True, {}
    for bf in ("interactions", "physical_bonds"):
        comp, w, m_n = make(1.0, 1.0, bond_force=bf)
        step_to(comp, w, 2000)
        w.set_force_constant("gravity", 0.0)
        w.set_force_constant("friction", 0.0)
        xs, ds = [], []
        n0 = w.step_count()
        for n in range(n0, n0 + 501):
            step_to(comp, w, n)
            a, b = spine(w)
            xs.append(b.copy())
            ds.append((a, b))
        xs = np.array(xs)
        F = m_n * (xs[2:] - 2 * xs[1:-1] + xs[:-2]) / DT**2      # force at steps n0+1 ..
        pred = []
        for a, b in ds[1:-1]:
            d = np.linalg.norm(b - a)
            pred.append(-1.0 * (d - L) * (b - a) / d)
        pred = np.array(pred)
        err = np.abs(F - pred).max() / np.abs(pred).max()
        ok = err < 1e-9
        ok_all &= ok
        lengths = np.array([np.linalg.norm(b - a) for a, b in ds])
        traces[bf] = (np.arange(len(lengths)) * DT, lengths, F[:, 1], pred[:, 1])
        print(f"(c) {bf:<15} upper cap, 499 steps of free motion: force error {err:.1e} "
              f"(/ max |F| {np.abs(pred).max():.4f}); spine length {lengths.min():.4f} .. "
              f"{lengths.max():.4f}  {vk.verdict(ok)}")
        rows.append(("c", 1.0, bf, lengths.min(), lengths.max(), f"err {err:.1e}", vk.verdict(ok)))
    same = np.abs(traces["interactions"][1] - traces["physical_bonds"][1]).max()
    ok = same == 0.0
    ok_all &= ok
    print(f"(c) physical_bonds vs interactions: largest difference in spine length {same:.1e}  "
          f"{vk.verdict(ok)}")
    return ok_all, traces


def part_d(rows):
    """Gravity DOWN: without `interactions` nothing holds the upper cap up."""
    ok_all = True
    for bf in ("interactions", None):
        comp, w, m_n = make(1.0, -1.0, bond_force=bf)
        step_to(comp, w, 4000)          # 40 s: slowest mode 0.61/s, e^-24 left
        a, b = spine(w)
        d = np.linalg.norm(b - a)
        if bf:
            pred = L - m_n * 1.0 / 1.0
            ok = abs(d - pred) < 1e-6
            note = f"held up, spine {d:.6f} (predicted L - m_n g/k = {pred:.6f})"
        else:
            ok = d < 0.01
            note = f"collapsed, caps {d:.2e} um apart (rest {L:g})"
        ok_all &= ok
        print(f"(d) gravity down, {bf or 'no interactions force':<24} {note}  {vk.verdict(ok)}")
        rows.append(("d", 1.0, bf or "none", d, "", "", vk.verdict(ok)))
    return ok_all


def main_base():
    rows = []
    ok_a, pts = part_a(rows)
    ok_b, gstar = part_b(rows)
    ok_c, traces = part_c(rows)
    ok_d = part_d(rows)
    all_ok = ok_a and ok_b and ok_c and ok_d
    vk.write_csv(DATA / "spine_bonds.csv", ["part", "spine_k", "lift_or_force", "length_or_min",
                                            "predicted_or_max", "state", "verdict"], rows)
    t, lengths, F, P = traces["interactions"]
    vk.write_csv(DATA / "spine_free_motion.csv", ["time_since_release", "spine_length",
                                                  "Fy_upper_engine", "Fy_upper_predicted"],
                 [(round(a, 4), b, c, d) for a, b, c, d in zip(t[1:-1], lengths[1:-1], F, P)])

    plt = vk.plt
    fig, (a, b) = plt.subplots(1, 2, figsize=(11, 3.9))
    for k, col in ((1.0, vk.COLORS[0]), (5.0, vk.COLORS[1])):
        sel = [p for p in pts if p[0] == k]
        ff = np.linspace(0, max(p[1] for p in sel) * 1.05, 50)
        a.plot(ff * sel[0][4], L + ff * sel[0][4] / k, "-", color=col, lw=1, label=f"k = {k:g}: L + F/k")
        a.plot([p[1] * p[4] for p in sel], [p[2] for p in sel], "o", mfc="none", color=col)
    a.axhline(2.25 * L, color="0.5", ls=":", lw=0.8)
    a.text(0.05, 2.25 * L - 0.12, "breaks above 2.25 L", fontsize=8, color="0.4")
    a.set_xlabel("pull on the upper cap m$_n$ G")
    a.set_ylabel("spine length (um)")
    a.set_title("base: static spring law (o engine)")
    a.legend(frameon=False, fontsize=9)
    b.plot(t[1:-1], F, "-", color=vk.COLORS[2], lw=1.4, label="engine m(x$_{n+1}$-2x$_n$+x$_{n-1}$)/dt$^2$")
    b.plot(t[1:-1], P, "--", color="k", lw=0.8, label="-k (d$_n$ - L)")
    b.set_xlabel("time after release (s)")
    b.set_ylabel("force on the upper cap, y (model units)")
    b.set_title("free motion, k = 1")
    b.legend(frameon=False, fontsize=9)
    fig.tight_layout()
    vk.save(fig, FIGS / "spine_bonds.svg")
    return all_ok


# ------------------------------------------------------------------ updated
ETA = 0.25
R = 0.4
G_EARTH = 9.81
T_STATIC = 12000                 # steps (120 s): slowest static mode ~e^-30
GROWTH_JUMP = -30.0              # um^3/s for one step (part c)
A_ROD = np.pi * R * R


def v_node(d):
    """volume carried by one end node: half the rod at spine length d"""
    return (A_ROD * d + 4.0 / 3.0 * np.pi * R**3) / 2.0


def d_lift(c, k):
    return (L + c * (4.0 / 3.0) * np.pi * R**3 / (2 * k)) / (1 - c * A_ROD / (2 * k))


def d_sink(c, k):
    return (L - c * (4.0 / 3.0) * np.pi * R**3 / (2 * k)) / (1 + c * A_ROD / (2 * k))


def make_updated(k_spine, c_up, bond_force="interactions", cells=None, growth=None):
    """c_up > 0 lifts (delta_rho < 0), c_up < 0 sinks; pN / um^3"""
    doc = vk.load_composite_doc(HERE / "composite.yaml")
    spec = vk.sim_config(doc)["spec"]
    spec["constants"]["INTERNAL_SPRING_CONSTANT"] = k_spine
    spec["forces"] = [{"type": bond_force}] if bond_force else []
    if cells is not None:
        spec["cells"] = cells
    else:
        # lower cap embedded 0.04 um (not 0.005): an overdamped cap rises at
        # once (up to 0.03 um in the first step at the largest lift), and the
        # substrate bond forms only if the cap still touches the floor after
        # that step
        spec["cells"][0]["position"] = [0.0, -18.64, 0.0]
    if growth is not None:
        spec["species"][0]["behaviours"].append(
            {"type": "constant_growth", "rate": growth, "deviation": 0.0})
    drho = -c_up * 1e6 / G_EARTH
    vk.set_mode(doc, "updated", {"viscosity": ETA, "temperature": 0.0, "delta_rho": drho,
                                 "g": G_EARTH})
    comp = vk.build(doc)
    return comp, vk.world_of(comp)


def length(w):
    sp = spine(w)
    return np.linalg.norm(sp[1] - sp[0])


def upart_a(rows):
    ok_all, pts = True, []
    for k in (1.0, 5.0):
        for G in (0.25, 0.5, 1.0, 1.5):
            c = G * k
            comp, w = make_updated(k, c)
            step_to(comp, w, T_STATIC)
            d = length(w)
            pred = d_lift(c, k)
            ok = abs(d - pred) < 1e-6 and len(w.cell_ids()) == 1
            ok_all &= ok
            print(f"(a) spine k {k:g}, lift c = {c:g} pN/um^3: length {d:.8f} (predicted "
                  f"{pred:.8f}; pull at rest {c * v_node(pred):.4f})  {vk.verdict(ok)}")
            rows.append(("a", k, c, d, pred, "alive", vk.verdict(ok)))
            pts.append((k, c, d, pred))
    return ok_all, pts


def upart_b(rows):
    ok_all = True
    cstar = 1.25 * L * 1.0 / v_node(2.25 * L)
    for f in (0.9, 1.1):
        comp, w = make_updated(1.0, f * cstar)
        step_to(comp, w, T_STATIC)
        alive = len(w.cell_ids()) == 1
        d = length(w) if alive else float("nan")
        ok = alive == (f < 1)
        ok_all &= ok
        print(f"(b) spine k 1, lift {f} c* ({f * cstar:.4f}; c* = {cstar:.4f}): cell "
              f"{'alive' if alive else 'killed'}"
              + (f", spine {d:.6f} (predicted {d_lift(f * cstar, 1.0):.6f}, break at {2.25 * L:g})"
                 if alive else "") + f"  {vk.verdict(ok)}")
        rows.append(("b", 1.0, f * cstar, d, d_lift(f * cstar, 1.0), "alive" if alive else "killed",
                     vk.verdict(ok)))
    return ok_all, cstar


def jump_run(mode, bond_force="interactions", friction=2.0, n_steps=1000):
    """free rod; the rest length drops by one step of negative growth; returns
    the spine length after every step, from the step after the jump on"""
    cells = [{"species": "rod", "position": [0.0, 0.0, 0.0], "orientation": [1.0, 0.0, 0.0]}]
    if mode == "updated":
        comp, w = make_updated(1.0, 0.0, bond_force, cells=cells, growth=GROWTH_JUMP)
    else:
        doc = vk.load_composite_doc(HERE / "composite.yaml")
        spec = vk.sim_config(doc)["spec"]
        spec["constants"]["INTERNAL_SPRING_CONSTANT"] = 1.0
        spec["forces"] = [{"type": "friction", "constant": friction}, {"type": bond_force}]
        spec["cells"] = cells
        spec["species"][0]["behaviours"].append(
            {"type": "constant_growth", "rate": GROWTH_JUMP, "deviation": 0.0})
        vk.set_mode(doc, "base")
        comp = vk.build(doc)
        w = vk.world_of(comp)
    m0 = w.masses()[0]
    ds = {0: length(w)}
    step_to(comp, w, 1)
    w.set_growth_rate(0.0, None)
    ds[w.step_count()] = length(w)
    m1 = w.masses()[0]
    for n in range(2, n_steps + 1):
        step_to(comp, w, n)
        ds[w.step_count()] = length(w)     # a composite chunk may advance 2 steps
    steps = np.array(sorted(ds))
    ds = np.array([ds[k] for k in steps])
    rest = vk.rod_length_from_mass(m1, R, mode)     # m / (pi r^2) - c r
    return steps, ds, rest, m0, m1


def upart_c(rows):
    ok_all, traces = True, {}
    for bf in ("interactions", "physical_bonds"):
        steps, ds, rest, m0, m1 = jump_run("updated", bf)
        rest_pred = vk.rod_length_from_mass(m0 + GROWTH_JUMP * DT, R, "updated")
        # iterate the overdamped update from d_0 = L (growth runs before physics)
        pred = [ds[0]]
        for _ in range(steps[-1]):
            d = pred[-1]
            g_par, _g = vk.rod_cap_drag(ETA, R, d)
            pred.append(rest_pred + (d - rest_pred) * (1 - 2 * 1.0 * DT / g_par))
        pred = np.array(pred)[steps]
        e, e_pred = ds - rest_pred, pred - rest_pred
        err = np.max(np.abs(e - e_pred)) / e[0]
        mono = np.all(e > 0) and np.all(np.diff(e) < 0)
        ok = err < 1e-9 and mono and abs(rest - rest_pred) < 1e-12
        ok_all &= ok
        g0 = vk.rod_cap_drag(ETA, R, ds[0])[0]
        traces[bf] = (steps * DT, ds, pred, rest_pred)
        print(f"(c) {bf:<15} rest {L:g} -> {rest_pred:.6f}; stretch {e[0]:.6f} relaxes, factor "
              f"1 - 2 k dt / g_par = {1 - 2 * DT / g0:.6f} at the start; max |e - e_pred| / e_0 "
              f"{err:.1e}; e > 0 and falling every step: {mono}; e after 10 s {e[-1]:.2e}  "
              f"{vk.verdict(ok)}")
        rows.append(("c", 1.0, bf, ds.min(), ds.max(), f"err {err:.1e}", vk.verdict(ok)))
    same = np.abs(traces["interactions"][1] - traces["physical_bonds"][1]).max()
    ok = same == 0.0
    ok_all &= ok
    print(f"(c) physical_bonds vs interactions: largest difference in spine length {same:.1e}  "
          f"{vk.verdict(ok)}")
    base = {}
    for fr in (2.0, 0.5):
        steps, ds, rest, _m0, _m1 = jump_run("base", friction=fr)
        base[fr] = (steps * DT, ds, rest)
        print(f"    for comparison, base (friction {fr:g}): spine min {ds.min():.4f} vs rest "
              f"{rest:.4f} (undershoot {rest - ds.min():.2e}); not graded")
    return ok_all, traces, base


def upart_d(rows):
    ok_all = True
    for bf in ("interactions", None):
        comp, w = make_updated(1.0, -1.0, bond_force=bf)
        step_to(comp, w, T_STATIC)
        d = length(w)
        if bf:
            pred = d_sink(1.0, 1.0)
            ok = abs(d - pred) < 1e-6
            note = f"held up, spine {d:.6f} (predicted {pred:.6f})"
        else:
            ok = d < 0.01
            note = f"collapsed, caps {d:.2e} um apart (rest {L:g})"
        ok_all &= ok
        print(f"(d) weight down, {bf or 'no interactions force':<24} {note}  {vk.verdict(ok)}")
        rows.append(("d", 1.0, bf or "none", d, "", "", vk.verdict(ok)))
    return ok_all


def main_updated():
    rows = []
    ok_a, pts = upart_a(rows)
    ok_b, cstar = upart_b(rows)
    ok_c, traces, base = upart_c(rows)
    ok_d = upart_d(rows)
    all_ok = ok_a and ok_b and ok_c and ok_d
    vk.write_csv(DATA / "spine_bonds.csv", ["part", "spine_k", "lift_or_force", "length_or_min",
                                            "predicted_or_max", "state", "verdict"], rows)
    t, ds, pred, rest = traces["interactions"]
    tb, db, _rb = base[2.0]
    tb5, db5, _ = base[0.5]
    vk.write_csv(DATA / "spine_relaxation.csv",
                 ["mode", "time_s", "spine_length", "spine_predicted"],
                 [("updated", round(a, 4), b, c) for a, b, c in zip(t, ds, pred)]
                 + [("base friction 2", round(a, 4), b, "") for a, b in zip(tb, db)]
                 + [("base friction 0.5", round(a, 4), b, "") for a, b in zip(tb5, db5)])

    plt = vk.plt
    fig, (a, b) = plt.subplots(1, 2, figsize=(11, 3.9))
    for k, col in ((1.0, vk.COLORS[0]), (5.0, vk.COLORS[1])):
        sel = [p for p in pts if p[0] == k]
        cc = np.linspace(0, max(p[1] for p in sel) * 1.05, 50)
        a.plot(cc, d_lift(cc, k), "-", color=col, lw=1, label=f"k = {k:g}: predicted")
        a.plot([p[1] for p in sel], [p[2] for p in sel], "o", mfc="none", color=col)
    a.axhline(2.25 * L, color="0.5", ls=":", lw=0.8)
    a.text(0.05, 2.25 * L - 0.15, "breaks above 2.25 L", fontsize=8, color="0.4")
    a.set_xlabel("buoyant lift c = |$\\Delta\\rho$| g 10$^{-6}$ (pN/um$^3$)")
    a.set_ylabel("spine length (um)")
    a.set_title("updated: static stretch (o engine)")
    a.legend(frameon=False, fontsize=9)
    b.plot(tb, db - rest, "-", color="0.6", lw=1.0, label="base, friction 2")
    b.plot(tb5, db5 - rest, "-", color=vk.COLORS[3], lw=1.0, label="base, friction 0.5")
    b.plot(t, ds - rest, "-", color=vk.COLORS[2], lw=2.2, label="updated (engine)")
    b.plot(t, pred - rest, "--", color="k", lw=0.8, label="e$_n$ (1 - 2 k dt / g$_\\parallel$)")
    b.axhline(0.0, color="0.4", lw=0.6)
    b.set_xlabel("time after the rest length drops (s)")
    b.set_ylabel("spine stretch d - L' (um)")
    b.set_title("relaxation of a stretched spine, k = 1")
    b.legend(frameon=False, fontsize=9)
    fig.tight_layout()
    vk.save(fig, FIGS / "spine_bonds.svg")
    return all_ok


def main():
    global DATA, FIGS
    mode = vk.current_mode(MODES)
    DATA, FIGS = vk.out_dirs(HERE.parent, mode)
    print(vk.banner(f"F16 spine bonds (mode {mode})"))
    all_ok = main_base() if mode == "base" else main_updated()
    print(f"\nOVERALL: {vk.verdict(all_ok)}")
    return 0 if all_ok else 1


if __name__ == "__main__":
    raise SystemExit(main())
