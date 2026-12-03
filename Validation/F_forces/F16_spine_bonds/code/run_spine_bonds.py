"""F16 - the rod spine: a spring between a rod's two end caps.

GOAL
    Check the bond that holds a rod together (applied by `interactions`, or
    by `physical_bonds`): its spring law k (d - L) with k =
    INTERNAL_SPRING_CONSTANT and L = the spine length; that it breaks once
    stretched by more than 1.25 L and that this kills the cell; and that the
    force follows the CURRENT cap distance at every step while the rod moves.
    Also: without `interactions` the caps are not held together at all.

SYSTEM (composite.yaml; edited per part)
    40 um box, x z periodic, y solid; a rod (radius 0.4, spine L = 2.0, equal
    caps) standing upright, its lower cap held to the floor by a stiff
    substrate bond (k 100); gravity -G lifts both caps (m_n G each); friction 2.
    dt 0.01 s.
      (a) static: spine k in {1, 5}, G in {0.25, 0.5, 1, 2} x m-scaled, 40 s;
      (b) breaking: spine k 1, G = 0.9 G* and 1.1 G*, G* = 1.25 L k / m_n;
      (c) dynamics: spine k 1, lifted with G = 1 for 20 s, then gravity and
          friction set to 0 (World.set_force_constant): the upper cap now
          feels the spine alone; 5 s. Run with `interactions` and with
          `physical_bonds`;
      (d) gravity 1 DOWN for 40 s, with `interactions` (control) and without
          any bond force.

PREDICTION (morphology.rs internal_bond, interactions.rs update_bonds / bond_force)
    Spine: k = INTERNAL_SPRING_CONSTANT, rest L, breaks when d - L > 1.25 L
    (then the cell is killed). Force on each cap k (d - L) towards the other.
    (a) the upper cap pulls the spine with m_n G: d = L + m_n G / k.
    (b) holds for G < G* = 1.25 L k / m_n; above, the cell dies.
    (c) F_upper,n = m_n (x_{n+1} - 2 x_n + x_{n-1}) / dt^2 = -k (d_n - L) u_n
        at every step (d_n, u_n from the positions at step n).
    (d) with the spine the upper cap is held at d = L - m_n g / k; without
        it the upper cap falls onto the floor next to the lower one (d -> 0).

MEASUREMENT / PASS
    (a) d within 1e-6 of the prediction; (b) cell alive iff G < G*;
    (c) per-step force error within 1e-9 x max |F|; physical_bonds identical
    to interactions; (d) control within 1e-6, collapse to d < 0.01 um.

Run:  PYTHONPATH=$PWD python Validation/F_forces/F16_spine_bonds/code/run_spine_bonds.py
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
L = 2.0


def make(k_spine, G, bond_force="interactions", friction=2.0):
    doc = vk.load_composite_doc(HERE / "composite.yaml")
    spec = vk.sim_config(doc)["spec"]
    spec["constants"]["INTERNAL_SPRING_CONSTANT"] = k_spine
    spec["forces"] = [{"type": "friction", "constant": friction},
                      {"type": "gravity", "constant": -G}]
    if bond_force:
        spec["forces"].append({"type": bond_force})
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


def main():
    DATA.mkdir(exist_ok=True)
    FIGS.mkdir(exist_ok=True)
    print(vk.banner("F16 spine bonds"))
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
    a.set_title("static spring law (o engine)")
    a.legend(frameon=False, fontsize=9)
    b.plot(t[1:-1], F, "-", color=vk.COLORS[2], lw=1.4, label="engine m(x$_{n+1}$-2x$_n$+x$_{n-1}$)/dt$^2$")
    b.plot(t[1:-1], P, "--", color="k", lw=0.8, label="-k (d$_n$ - L)")
    b.set_xlabel("time after release (s)")
    b.set_ylabel("force on the upper cap, y (model units)")
    b.set_title("free motion, k = 1")
    b.legend(frameon=False, fontsize=9)
    fig.tight_layout()
    vk.save(fig, FIGS / "spine_bonds.svg")
    print(f"\nOVERALL: {vk.verdict(all_ok)}")
    return 0 if all_ok else 1


if __name__ == "__main__":
    raise SystemExit(main())
