"""F14 - substrate bonds: `cell_adhesion` to a surface, applied by `interactions`.

GOAL
    Check the substrate (cell-surface) bonds that hold the Ridges colony to
    the agar: when a node may bond (per-cap mode: its centre within
    `surface_range` of the face, default its radius; Java per-cell mode: only
    on a step in which it was pushed into the face), the formation
    probability per step, the per-cap limit (port extension
    `max_surface_bonds_per_cap`) against the Java per-cell limit, the spring
    force of a bond and the extension at which it breaks - by lifting cells
    off the floor with a negative buoyant weight (cells lighter than the
    medium).

SYSTEM (composite.yaml = the Ridges substrate set-up; edited per part)
    100 x 20 x 100 um box, x and z periodic, y solid; the floor (y = -10)
    carries "agar"; cells carry an "adhesin" site; mechanism k, extension
    percentage p, spring offset o, rate. Rods radius 0.4, spine 2.0, equal
    caps; spheres r = 0.5. Forces: interactions. dt 0.01 s.
    MODE: updated only (max_surface_bonds_per_cap is a port extension;
    base refuses it). Dynamics: temperature 0; the base-era friction and
    gravity forces are replaced by the drag (viscosity) and the buoyant
    weight W = delta_rho V g 1e-6 pN along -y (V = node volume; a rod end
    node carries half the rod).
      A. kinetics and the range rule: 300 rods lying on the floor, rate 1/s,
         viscosity 1: per cap with weight (W_PUSH = 0.05 pN per node, pushes
         the caps onto the floor); per cap with no weight; per cap 0.1 um above
         the floor with the default range and with surface_range 0.6; Java
         per-cell mode resting on the floor with no weight.
      B. limits, rate 100/s (a node in range bonds with certainty), weight
         W_PUSH on every node: 20 rods with max_surface_bonds_per_cap 1, 2, 3;
         Java per-cell mode (max_surface_bonds_per_cap 0, max_surface_bonds
         3) for 20 rods and 20 spheres. 0.5 s.
      C. lift-off: one sphere, rate 100/s, viscosity 0.5, an upward weight W
         (negative delta_rho) from the start, for (k, p, o) = (1, 0.5, 0),
         (1, 0.5, 0.1), (2, 0.5, 0) and W = (0.25, 0.5, 0.75, 0.9, 1.1, 1.5)
         W*. 80 s.
      D. the Ridges rod (k 1, p 0.5, o 0, 1 bond per cap) lifted with
         W = 0.8 W* and 1.2 W* per cap.

PREDICTION (adhesion.rs run_adhesion_per_node; interactions.rs update_bonds)
    Per-cap mode: a node whose centre is within surface_range (default its
    radius r) of a face carrying a matching structure bonds with
    probability rate * dt per step, from the first step: after N steps
    P(cap bonded) = 1 - (1 - rate dt)^N. A node beyond the range never does.
    Java per-cell mode: only on steps in which the node was pushed into the
    face, so a cell resting on the floor with no force on it never bonds.
    Java anchors that bond 0.01 um inside the box with rest length r, so a
    bonded node is pushed off the face by k 0.01 = 0.01 pN; it keeps
    touching (and bonding on later steps) only if its weight exceeds that.
    Base used gravity 0.1 (a weight m_n 0.1 = 0.04 pN for the sphere); here
    W_PUSH = 0.05 pN per node (a realistic delta_rho = 100 kg/m^3 gives only
    6e-4 pN, which the first bond lifts off the floor: 1 bond per node).
    The per-cap bond is anchored on the face below the node; rest length
    R = r (1 + o); force k (d - R) along the bond (two-sided); it breaks once
    d - R > p R.
    Lift-off (updated): the overdamped node relaxes to the force balance
    k (d - R) = W (no inertia, so no overshoot), with W the upward weight of
    the node. The bond holds iff W < W* = k p R, and the node then sits at
    y = floor + R + W / k. The approach is geometric, (1 - k dt/gamma)^n,
    with k/gamma >= 1/4.7 s here (sphere gamma = 6 pi 0.5 r = 4.71, rod end
    node across its axis g_perp = 4.07), so after 80 s the residual is
    below 1e-7 um.

MEASUREMENT / PASS
    A. bonded fraction of caps vs step within 4 binomial s.e. (exactly 0
       where no bond is predicted).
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

MODES = ("updated",)
ETA = 1.0                 # pN s / um^2, parts A, B
ETA_LIFT = 0.5            # parts C, D (faster relaxation, rods still stable)
RHO_WEIGHT = 100.0        # kg / m^3: a realistic weight, for comparison only
W_PUSH = 0.05             # pN per node: keeps nodes pressed onto the floor
G_ACC = 9.81
T_LIFT = 80.0
DT = 0.01
FLOOR = -10.0
R_ROD, R_BALL = 0.4, 0.5
X = [1.0, 0.0, 0.0]


def node_volume(species):
    """Volume carried by one node: a sphere, or half a rod."""
    if species == "ball":
        return 4.0 / 3.0 * np.pi * R_BALL ** 3
    return 0.5 * (np.pi * R_ROD ** 2 * 2.0 + 4.0 / 3.0 * np.pi * R_ROD ** 3)


def rho_for(weight, species):
    """delta_rho (kg/m^3) giving a node of `species` the weight `weight` pN
    along -y (negative weight = lifted)."""
    return weight * 1e6 / (node_volume(species) * G_ACC)


def make(cells, delta_rho, eta=ETA, mech=None, limits=None):
    """cells: list of (species, position). mech: mechanism overrides.
    limits: cell_adhesion overrides (both species)."""
    doc = vk.load_composite_doc(HERE / "composite.yaml")
    spec = vk.sim_config(doc)["spec"]
    spec["interaction_mechanisms"][0].update(mech or {})
    for sp in spec["species"]:
        sp["behaviours"][0].update(limits or {})
    spec["cells"] = [{"species": s, "position": list(map(float, p)), **({"orientation": X} if s == "rod" else {})}
                     for s, p in cells]
    vk.set_mode(doc, "updated", dynamics={"viscosity": eta, "temperature": 0.0,
                                          "delta_rho": delta_rho, "g": G_ACC})
    comp = vk.build(doc)
    return comp, vk.world_of(comp)


def step_to(comp, w, n):
    while w.step_count() < n:
        comp.run(DT)


def rod_grid(n, embed=0.001):
    side = int(np.ceil(np.sqrt(n)))
    return [("rod", [-45.0 + 90.0 * (k % side) / side, FLOOR + R_ROD - embed,
                     -45.0 + 90.0 * (k // side) / side]) for k in range(n)]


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
    p = rate * DT
    steps = np.arange(1, n_steps + 1)
    ramp = 1 - (1 - p) ** steps                    # an attempt every step from step 1
    conds = [  # label, delta_rho, rest height above touching, limits, prediction
        ("per cap, weight on", rho_for(W_PUSH, "rod"), 0.0, {}, ramp),
        ("per cap, no weight", 0.0, 0.0, {}, ramp),
        ("per cap, 0.1 um above, default range", 0.0, 0.1, {}, 0 * ramp),
        ("per cap, 0.1 um above, range 0.6", 0.0, 0.1, {"surface_range": 0.6}, ramp),
        ("Java per cell, no weight", 0.0, 0.0,
         {"max_surface_bonds_per_cap": 0, "max_surface_bonds": 3}, 0 * ramp),
    ]
    out, ok_all = {}, True
    for label, g, lift_h, lim, pred in conds:
        comp, w = make(rod_grid(n_rods, embed=-lift_h), g, mech={"rate": rate}, limits=lim)
        frac = []
        for n in steps:
            step_to(comp, w, n)
            frac.append(w.surface_bond_count() / (2 * n_rods))
        frac = np.array(frac)
        z = (frac - pred) / np.sqrt(np.maximum(pred * (1 - pred), 1e-12) / (2 * n_rods))
        ok = np.abs(z).max() < 4 if pred[-1] > 0 else bool(np.all(frac == 0))
        ok_all &= ok
        print(f"A. {label:<38} caps bonded after {n_steps * DT:g} s: {frac[-1]:.3f} "
              f"(predicted {pred[-1]:.3f}); max |z| {np.abs(z).max():.2f}  {vk.verdict(ok)}")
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
        comp, w = make(cells, rho_for(W_PUSH, sp), mech={"rate": 100.0}, limits=lim)
        step_to(comp, w, 50)
        per = surface_bonds_per_cell(w)
        ok = bool(np.all(per == expect))
        ok_all &= ok
        print(f"B. {label:<31} substrate bonds per cell {sorted(set(per.tolist()))} "
              f"(expected {expect})  {vk.verdict(ok)}")
        rows.append(("B", label, ",".join(map(str, sorted(set(per.tolist())))), expect, "", vk.verdict(ok)))
    return ok_all


# ---------------------------------------------------------------- parts C, D
def lift(species, mech, W, t_end=T_LIFT):
    """Lift one cell with an upward weight W pN per node."""
    r = R_BALL if species == "ball" else R_ROD
    cells = [(species, [0.0, FLOOR + r - 0.001, 0.0])]
    comp, w = make(cells, rho_for(-W, species), eta=ETA_LIFT, mech={"rate": 100.0, **mech})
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
    sets = [("k 1, p 0.5, o 0", {"spring_constant": 1.0, "extension_percentage": 0.5, "spring_offset": 0.0}),
            ("k 1, p 0.5, o 0.1", {"spring_constant": 1.0, "extension_percentage": 0.5, "spring_offset": 0.1}),
            ("k 2, p 0.5, o 0", {"spring_constant": 2.0, "extension_percentage": 0.5, "spring_offset": 0.0})]
    for label, mech in sets:
        k, p, o = mech["spring_constant"], mech["extension_percentage"], mech["spring_offset"]
        R = R_BALL * (1 + o)
        gstar = k * p * R
        for fG in (0.25, 0.5, 0.75, 0.9, 1.1, 1.5):
            G = fG * gstar
            nb, y_end, ts, ys, _w = lift("ball", mech, G)
            holds = fG < 1
            y_pred = FLOOR + R + G / k
            ok = (nb == 1) == holds and (not holds or abs(y_end - y_pred) < 1e-6)
            ok_all &= ok
            print(f"C. sphere {label:<18} W = {fG:<4} W* ({G:.4f} pN): bond {'held' if nb else 'broke'}"
                  + (f", height {y_end - FLOOR:.6f} (predicted {y_pred - FLOOR:.6f})" if nb else "")
                  + f"  {vk.verdict(ok)}")
            rows.append(("C", f"sphere {label}", fG, G, nb, y_end - FLOOR,
                         y_pred - FLOOR if holds else "", vk.verdict(ok)))
            if label == sets[0][0]:
                traces.append((f"W = {fG:g} W*", ts, ys - FLOOR, y_pred - FLOOR if holds else None))
    # D: the Ridges rod, one bond per cap
    mech = {"spring_constant": 1.0, "extension_percentage": 0.5, "spring_offset": 0.0}
    gstar = 1.0 * 0.5 * R_ROD
    for fG in (0.8, 1.2):
        G = fG * gstar
        nb, y_end, _t, _y, _w = lift("rod", mech, G)
        holds = fG < 1
        y_pred = FLOOR + R_ROD + G / 1.0
        ok = (nb == 2) == holds and (holds or nb == 0) and (not holds or abs(y_end - y_pred) < 1e-6)
        ok_all &= ok
        print(f"D. Ridges rod, W = {fG} W* ({G:.4f} pN per cap, delta_rho "
              f"{rho_for(-G, 'rod'):.4g} kg/m^3): "
              f"{nb} cap bonds left" + (f", height {y_end - FLOOR:.6f} (predicted {y_pred - FLOOR:.6f})"
                                        if nb else "") + f"  {vk.verdict(ok)}")
        rows.append(("D", "Ridges rod", fG, G, nb, y_end - FLOOR, y_pred - FLOOR if holds else "",
                     vk.verdict(ok)))
    print(f"   W* per cap of the Ridges rod = k p r = {gstar:.4f} pN; a realistic weight "
          f"(delta_rho {RHO_WEIGHT:g} kg/m^3) is {RHO_WEIGHT * node_volume('rod') * G_ACC * 1e-6:.2e} pN "
          f"downwards")
    return ok_all, traces, gstar


def main():
    mode = vk.current_mode(MODES)
    DATA, FIGS = vk.out_dirs(HERE.parent, mode)
    print(vk.banner(f"F14 substrate bonds (mode {mode})"))
    ra, rb, rc = [], [], []
    ok_a, kin = part_a(ra)
    ok_b = part_b(rb)
    ok_c, traces, gstar_rod = part_cd(rc)
    all_ok = ok_a and ok_b and ok_c
    vk.write_csv(DATA / "A_kinetics.csv", ["part", "condition", "time", "fraction_caps_bonded",
                                           "predicted", "_"], ra)
    vk.write_csv(DATA / "B_limits.csv", ["part", "case", "bonds_per_cell", "expected", "_",
                                         "verdict"], rb)
    vk.write_csv(DATA / "CD_liftoff.csv", ["part", "case", "W_over_Wstar", "W_pN", "bonds_left",
                                           "height_um", "height_predicted", "verdict"], rc)

    plt = vk.plt
    fig, (a, b) = plt.subplots(1, 2, figsize=(11, 3.9))
    # the three bonding conditions draw identical numbers (same seed), so
    # their curves coincide: wide-to-narrow lines keep each one visible
    styles = [("-", 5.0), ("-", 3.0), ("-", 3.0), ("-", 1.2), ("--", 1.2)]
    for k, (label, (t, f, p)) in enumerate(kin.items()):
        ls, lw = styles[k % len(styles)]
        a.plot(t, f, ls, color=vk.COLORS[k], lw=lw, label=label, alpha=0.85)
    for label, (t, f, p) in kin.items():
        a.plot(t, p, ":", color="k", lw=1.0)
    a.set_xlabel("time (s)")
    a.set_ylabel("fraction of caps bonded to the floor")
    a.set_title("A. formation, rate 1/s (dotted: 1-(1-rate dt)$^N$)")
    a.legend(frameon=False, fontsize=7)
    for k, (label, t, y, yp) in enumerate(traces):
        b.plot(t, y, "-", color=vk.COLORS[k % len(vk.COLORS)], lw=1.2, label=label)
        if yp is not None:
            b.axhline(yp, color=vk.COLORS[k % len(vk.COLORS)], lw=0.6, ls=":")
    b.set_ylim(0.45, 0.9)
    b.set_xlabel("time (s)")
    b.set_ylabel("sphere centre above the floor (um)")
    b.set_title("C. lift-off, k 1, p 0.5 (dotted: r + W/k)")
    b.legend(frameon=False, fontsize=8, ncol=2)
    fig.tight_layout()
    vk.save(fig, FIGS / "substrate_bonds.svg")
    print(f"\nOVERALL: {vk.verdict(all_ok)}")
    return 0 if all_ok else 1


if __name__ == "__main__":
    raise SystemExit(main())
