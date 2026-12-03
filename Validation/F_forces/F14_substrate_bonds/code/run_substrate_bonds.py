"""F14 - substrate bonds: `cell_adhesion` to a surface, applied by `interactions`.

GOAL
    Check the substrate (cell-surface) bonds that hold the Ridges colony to
    the agar: when a node counts as touching the floor, the formation
    probability per step, the per-cap limit (port extension
    `max_surface_bonds_per_cap`) against the Java per-cell limit, the spring
    force of a bond and the extension at which it breaks - by lifting cells
    off the floor with a negative gravity.

SYSTEM (composite.yaml = the Ridges substrate set-up; edited per part)
    100 x 20 x 100 um box, x and z periodic, y solid; the floor (y = -10)
    carries "agar"; cells carry an "adhesin" site; mechanism k, extension
    percentage p, spring offset o, rate. Rods radius 0.4, spine 2.0, equal
    caps; spheres r = 0.5. Forces: friction, gravity, interactions. dt 0.01 s.
      A. kinetics and contact: 300 rods lying on the floor, embedded 0.001 um,
         rate 1/s, per-cap limit 1: (i) gravity 0.1 presses them down every
         step; (ii) gravity 0: the floor is touched on the first step only.
      B. limits, rate 100/s (a contact bonds with certainty): 20 rods with
         max_surface_bonds_per_cap 1, 2, 3; Java per-cell mode
         (max_surface_bonds_per_cap 0, max_surface_bonds 3) for 20 rods and
         20 spheres. 0.5 s.
      C. lift-off: one sphere, rate 100/s, friction 2, gravity -G (upwards)
         from the start, for (k, p, o) = (1, 0.5, 0), (1, 0.5, 0.1),
         (2, 0.5, 0) and G = (0.25, 0.5, 0.75, 0.9, 1.1, 1.5) G*. 40 s.
      D. the Ridges rod (k 1, p 0.5, o 0, 1 bond per cap) lifted with
         G = 0.8 G* and 1.2 G*.

PREDICTION (adhesion.rs, boundary.rs collide, interactions.rs update_bonds)
    Contact: a node counts as touching a face in a step when it ends that
    step's move within one radius of it (before the solid face clamps it);
    the next step its cell_adhesion behaviour bonds with probability
    rate * dt per surface structure. So after N steps, with contact every
    step, P(cap bonded) = 1 - (1 - rate dt)^(N - 1). A cell resting exactly
    at the floor with nothing pushing it down is not in contact.
    The bond is anchored at the node's (x, z) at y = floor + 0.01, rest
    length R = r (1 + o); force k (d - R) along the bond (it also pushes when
    compressed); it breaks once d - R > p R.
    Lift-off: in equilibrium k (d - R) = m_node G, so the bond holds iff
    G < G* = k p R / m_node, and the node then sits at
    y = floor + 0.01 + R + m_node G / k.

MEASUREMENT / PASS
    A. bonded fraction of caps vs step within 4 binomial s.e.; (ii) all
       bonds form on step 2 (one attempt).
    B. bonds per rod = 2 x limit; Java mode: 3 per cell.
    C, D. bond alive iff G < G*; where it holds, final height within 1e-6 um.

Run:  PYTHONPATH=$PWD python Validation/F_forces/F14_substrate_bonds/code/run_substrate_bonds.py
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
DT = 0.01
FLOOR = -10.0
R_ROD, R_BALL = 0.4, 0.5
X = [1.0, 0.0, 0.0]


def make(cells, gravity, friction=5.0, mech=None, limits=None):
    """cells: list of (species, position). mech: mechanism overrides.
    limits: cell_adhesion overrides (both species)."""
    doc = vk.load_composite_doc(HERE / "composite.yaml")
    spec = vk.sim_config(doc)["spec"]
    spec["forces"][0]["constant"] = friction
    spec["forces"][1]["constant"] = gravity
    spec["interaction_mechanisms"][0].update(mech or {})
    for sp in spec["species"]:
        sp["behaviours"][0].update(limits or {})
    spec["cells"] = [{"species": s, "position": list(map(float, p)), **({"orientation": X} if s == "rod" else {})}
                     for s, p in cells]
    comp = vk.build(doc)
    return comp, vk.world_of(comp)


def step_to(comp, w, n):
    while w.step_count() < n:
        comp.run(DT)


def rod_grid(n, embed=0.001):
    side = int(np.ceil(np.sqrt(n)))
    return [("rod", [-45.0 + 90.0 * (k % side) / side, FLOOR + R_ROD - embed,
                     -45.0 + 90.0 * (k // side) / side]) for k in range(n)]


def mass_of(species):
    comp, _w = make([(species, [0.0, 0.0, 0.0])], 0.0)
    return comp.state["simbiotics"]["instance"]._readout()["agent_masses"][0]


def surface_bonds_per_cell(w):
    ids = list(w.cell_ids())
    cnt = {i: 0 for i in ids}
    for a, _b, kind in w.bonds():
        if kind == "cell_surface":
            cnt[a] += 1
    return np.array([cnt[i] for i in ids])


# ---------------------------------------------------------------- part A
def part_a(rows):
    n_rods, rate, n_steps = 300, 1.0, 300
    out, ok_all = {}, True
    for label, g in [("gravity 0.1", 0.1), ("gravity 0", 0.0)]:
        comp, w = make(rod_grid(n_rods), g, mech={"rate": rate})
        frac, first = [], {}
        for n in range(1, n_steps + 1):
            step_to(comp, w, n)
            nb = w.surface_bond_count()
            frac.append(nb / (2 * n_rods))
            if nb and not first:
                first = {"step": n}
        frac = np.array(frac)
        steps = np.arange(1, n_steps + 1)
        p = rate * DT
        if g > 0:
            pred = 1 - (1 - p) ** (steps - 1)
        else:
            pred = np.where(steps >= 2, p, 0.0)          # one attempt, on step 2
        z = (frac - pred) / np.sqrt(np.maximum(pred * (1 - pred), 1e-12) / (2 * n_rods))
        ok = np.abs(z).max() < 4 and (g > 0 or np.all(frac[1:] == frac[1]))
        ok_all &= ok
        print(f"A. {label:<12} caps bonded after {n_steps * DT:g} s: {frac[-1]:.3f} "
              f"(predicted {pred[-1]:.3f}); first bond on step {first.get('step')}; "
              f"max |z| {np.abs(z).max():.2f}  {vk.verdict(ok)}")
        out[label] = (steps * DT, frac, pred)
        for t, f_, p_ in zip(steps * DT, frac, pred):
            rows.append(("A", label, round(t, 4), f_, p_, ""))
    return ok_all, out


# ---------------------------------------------------------------- part B
def part_b(rows):
    ok_all = True
    cases = [("per cap 1 (rods)", "rod", {"max_surface_bonds_per_cap": 1}, 2),
             ("per cap 2 (rods)", "rod", {"max_surface_bonds_per_cap": 2}, 4),
             ("per cap 3 (rods)", "rod", {"max_surface_bonds_per_cap": 3}, 6),
             ("Java per cell, max 3 (rods)", "rod",
              {"max_surface_bonds_per_cap": 0, "max_surface_bonds": 3}, 3),
             ("Java per cell, max 3 (spheres)", "ball",
              {"max_surface_bonds_per_cap": 0, "max_surface_bonds": 3}, 3)]
    for label, sp, lim, expect in cases:
        cells = rod_grid(20) if sp == "rod" else \
            [("ball", [-45.0 + 20.0 * (k % 5), FLOOR + R_BALL - 0.001, -45.0 + 20.0 * (k // 5)])
             for k in range(20)]
        comp, w = make(cells, 0.1, mech={"rate": 100.0}, limits=lim)
        step_to(comp, w, 50)
        per = surface_bonds_per_cell(w)
        ok = bool(np.all(per == expect))
        ok_all &= ok
        print(f"B. {label:<31} substrate bonds per cell {sorted(set(per.tolist()))} "
              f"(expected {expect})  {vk.verdict(ok)}")
        rows.append(("B", label, ",".join(map(str, sorted(set(per.tolist())))), expect, "", vk.verdict(ok)))
    return ok_all


# ---------------------------------------------------------------- parts C, D
def lift(species, mech, G, t_end=40.0):
    r = R_BALL if species == "ball" else R_ROD
    cells = [(species, [0.0, FLOOR + r - 0.001, 0.0])]
    comp, w = make(cells, -G, friction=2.0, mech={"rate": 100.0, **mech})
    ys, ts = [], []
    n_end = int(round(t_end / DT))
    for n in range(1, n_end + 1, 10):
        step_to(comp, w, n)
        ends = w.rod_ends()[0]
        y = np.mean([ends[0][1], ends[1][1]]) if ends is not None else w.positions()[0][1]
        ys.append(y)
        ts.append(w.time())
    step_to(comp, w, n_end)
    ends = w.rod_ends()[0]
    y_end = np.mean([ends[0][1], ends[1][1]]) if ends is not None else w.positions()[0][1]
    return w.surface_bond_count(), y_end, np.array(ts), np.array(ys), w


def part_cd(rows):
    ok_all = True
    traces = []
    mass_ball = mass_of("ball")
    sets = [("k 1, p 0.5, o 0", {"spring_constant": 1.0, "extension_percentage": 0.5, "spring_offset": 0.0}),
            ("k 1, p 0.5, o 0.1", {"spring_constant": 1.0, "extension_percentage": 0.5, "spring_offset": 0.1}),
            ("k 2, p 0.5, o 0", {"spring_constant": 2.0, "extension_percentage": 0.5, "spring_offset": 0.0})]
    for label, mech in sets:
        k, p, o = mech["spring_constant"], mech["extension_percentage"], mech["spring_offset"]
        R = R_BALL * (1 + o)
        gstar = k * p * R / mass_ball
        for fG in (0.25, 0.5, 0.75, 0.9, 1.1, 1.5):
            G = fG * gstar
            nb, y_end, ts, ys, _w = lift("ball", mech, G)
            holds = fG < 1
            y_pred = FLOOR + 0.01 + R + mass_ball * G / k
            ok = (nb == 1) == holds and (not holds or abs(y_end - y_pred) < 1e-6)
            ok_all &= ok
            print(f"C. sphere {label:<18} G = {fG:<4} G* ({G:.4f}): bond {'held' if nb else 'broke'}"
                  + (f", height {y_end - FLOOR:.6f} (predicted {y_pred - FLOOR:.6f})" if nb else "")
                  + f"  {vk.verdict(ok)}")
            rows.append(("C", f"sphere {label}", fG, G, nb, y_end - FLOOR,
                         y_pred - FLOOR if holds else "", vk.verdict(ok)))
            if label == sets[0][0]:
                traces.append((f"G = {fG:g} G*", ts, ys - FLOOR, y_pred - FLOOR if holds else None))
    # D: the Ridges rod, one bond per cap
    mech = {"spring_constant": 1.0, "extension_percentage": 0.5, "spring_offset": 0.0}
    m_rod = mass_of("rod")
    gstar = 1.0 * 0.5 * R_ROD / (m_rod / 2)
    for fG in (0.8, 1.2):
        G = fG * gstar
        nb, y_end, _t, _y, _w = lift("rod", mech, G)
        holds = fG < 1
        y_pred = FLOOR + 0.01 + R_ROD + (m_rod / 2) * G / 1.0
        ok = (nb == 2) == holds and (holds or nb == 0) and (not holds or abs(y_end - y_pred) < 1e-6)
        ok_all &= ok
        print(f"D. Ridges rod (mass {m_rod:.4f}), G = {fG} G* ({G:.4f}): "
              f"{nb} cap bonds left" + (f", height {y_end - FLOOR:.6f} (predicted {y_pred - FLOOR:.6f})"
                                        if nb else "") + f"  {vk.verdict(ok)}")
        rows.append(("D", "Ridges rod", fG, G, nb, y_end - FLOOR, y_pred - FLOOR if holds else "",
                     vk.verdict(ok)))
    print(f"   G* for the Ridges rod = {gstar:.4f} (in units of the GRAVITY constant; "
          f"Ridges uses 0.1 downwards)")
    return ok_all, traces, gstar


def main():
    DATA.mkdir(exist_ok=True)
    FIGS.mkdir(exist_ok=True)
    print(vk.banner("F14 substrate bonds"))
    ra, rb, rc = [], [], []
    ok_a, kin = part_a(ra)
    ok_b = part_b(rb)
    ok_c, traces, gstar_rod = part_cd(rc)
    all_ok = ok_a and ok_b and ok_c
    vk.write_csv(DATA / "A_kinetics.csv", ["part", "condition", "time", "fraction_caps_bonded",
                                           "predicted", "_"], ra)
    vk.write_csv(DATA / "B_limits.csv", ["part", "case", "bonds_per_cell", "expected", "_",
                                         "verdict"], rb)
    vk.write_csv(DATA / "CD_liftoff.csv", ["part", "case", "G_over_Gstar", "G", "bonds_left",
                                           "height_um", "height_predicted", "verdict"], rc)

    plt = vk.plt
    fig, (a, b) = plt.subplots(1, 2, figsize=(11, 3.9))
    for k, (label, (t, f, p)) in enumerate(kin.items()):
        a.plot(t, f, "-", color=vk.COLORS[k], lw=1.2, label=label)
        a.plot(t, p, "--", color="k", lw=0.8)
    a.set_xlabel("time (s)")
    a.set_ylabel("fraction of caps bonded to the floor")
    a.set_title("A. formation, rate 1/s (dashed: 1-(1-rate dt)$^{N-1}$)")
    a.legend(frameon=False, fontsize=9)
    for k, (label, t, y, yp) in enumerate(traces):
        b.plot(t, y, "-", color=vk.COLORS[k % len(vk.COLORS)], lw=1.2, label=label)
        if yp is not None:
            b.axhline(yp, color=vk.COLORS[k % len(vk.COLORS)], lw=0.6, ls=":")
    b.set_ylim(0.45, 0.9)
    b.set_xlabel("time (s)")
    b.set_ylabel("sphere centre above the floor (um)")
    b.set_title("C. lift-off, k 1, p 0.5 (dotted: 0.01 + r + mG/k)")
    b.legend(frameon=False, fontsize=8, ncol=2)
    fig.tight_layout()
    vk.save(fig, FIGS / "substrate_bonds.svg")
    print(f"\nOVERALL: {vk.verdict(all_ok)}")
    return 0 if all_ok else 1


if __name__ == "__main__":
    raise SystemExit(main())
