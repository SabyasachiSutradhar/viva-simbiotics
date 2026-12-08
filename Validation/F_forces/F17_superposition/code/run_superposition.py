"""F17 - superposition: the forces of a model add.

GOAL
    F01-F16 test each force alone. A model lists many; the engine must apply
    each exactly as it would alone and add them, with no force reading
    another's intermediate result. Also check that the random part of the
    motion does not depend on the force list, so adding a force does not
    change a seeded run's noise.

SYSTEM (composite.yaml)
    40 um box, x z periodic, y solid floor. A crowded cluster: 3 rods (radius
    0.4, spine 2.0, equal caps: one crossing another with 0.1 um overlap,
    one at 30 deg) and 2 spheres (r 0.5; one touching a rod's cap), next to
    the floor. TIME_STEP 0.01 s. `interactions` (the rod spines) is always
    listed; it is zero at t = 0.
    base (Java forces only; the port extensions and per-cell eps levels are
    refused): units gravity 0.5, friction 3, stokes_law 0.05,
    collisions_complete k 100; each cell has its own initial velocity.
      (a) each unit alone, and all together, one step;
      (b) brownian 0.3 and random_walk 0.3 at 50/s: alone, and added to all
          the deterministic forces.
    updated (every updated-mode force, extensions included; dynamics:
    viscosity ETA = 1 pN s/um^2): units buoyant weight (delta_rho 5000
    kg/m^3 in the dynamics block), wall_repulsion (2, range 1),
    collisions_complete (k 100), species_pairs (rod-ball -1, rod-rod 0.5,
    range 1), eps_adhesion (0.5, lambda 2, range 3), rod_harmonic_adhesion
    (5, rest 0.8, range 1), chemical_adhesion (2, half 1, range 1, uniform
    static field 1.0), site_adhesion (strength 2, range 0.5, rate 2/s, so
    bond formation draws random numbers); each cell its own eps level.
    No initial velocities (the overdamped update has no velocity memory).
      (a) each unit alone, and all together, one step at temperature 0;
      (b) thermal noise, temperature 298.15 K: spine only, repeated; with
          all forces; with all forces in reverse order.

PREDICTION
    base: F_all = sum_i F_i on every node, F = m_n (x_1 - x_0 - dt v_0)/dt^2.
      Random forces: F_(all + random) - F_all = F_(random alone), node by
      node, and a repeat run gives the same kicks.
    updated: one step moves a node by dx = dt M F + xi, M = 1/gamma for a
      sphere (gamma = 6 pi ETA r) and uu/g_par + (I - uu)/g_perp for a rod
      end node (u the axis at the start of the step, vk.rod_cap_drag). M
      depends only on the start positions, which all probes share, so
      F = M^-1 dx/dt (T = 0) adds exactly: F_all = sum_i F_i. A site bond
      formed during step 1 pulls only from step 2, so site_adhesion adds 0
      here; it is listed to check it does not disturb the others.
      Thermal noise: xi is drawn per (step, node id) from its own stream,
      with variance 2 kT dt / gamma per principal direction, so
      xi = dx(T) - dx(T = 0) is the same node by node whatever the force
      list or its order, and identical in a repeat run.

MEASUREMENT / PASS
    (a) max |F_all - sum F_i| within 1e-12 x max |F_all|.
    (b) repeat runs identical; with all forces (and, updated, reversed) the
        random part equals the part alone within 1e-9 of its own size (the
        subtraction carries the rounding of the deterministic step).
        updated also prints the noise size against sqrt(2 kT dt / gamma).

Run:  PYTHONPATH=$PWD python Validation/F_forces/F17_superposition/code/run_superposition.py --mode base|updated
"""
from __future__ import annotations

import copy
import pathlib
import sys

import numpy as np

HERE = pathlib.Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[2] / "common"))
import valkit as vk  # noqa: E402

MODES = ("base", "updated")
DT = 0.01
TOL = 1e-12
ETA = 1.0                         # pN s / um^2 (updated)
TEMP = 298.15                     # K (updated, part b)
DELTA_RHO = 5000.0                # kg / m^3 (updated, buoyant weight unit)
BASE_FORCES = ("gravity", "friction", "stokes_law", "collisions_complete")
UPDATED_EXTRA = [
    {"type": "chemical_adhesion", "chemical": "matrix", "strength": 2.0, "half": 1.0,
     "hill": 1.0, "range": 1.0},
    {"type": "site_adhesion", "strength": 2.0, "range": 0.5, "rate": 2.0, "sites": 3,
     "slots": 4, "k0": 0.0, "f0": 0.5, "form_interval": 0.0},
]
WEIGHT = "buoyant weight (dynamics)"


def base_doc(mode):
    doc = vk.load_composite_doc(HERE / "composite.yaml")
    cfg = vk.sim_config(doc)
    spec = cfg["spec"]
    if mode == "base":
        spec["forces"] = [f for f in spec["forces"]
                          if f["type"] in BASE_FORCES + ("interactions",)]
        cfg.pop("initial_eps_levels", None)
    else:
        spec["forces"] = [f for f in spec["forces"] if f["type"] not in vk.UPDATED_FORBIDDEN]
        spec["forces"] = spec["forces"][:-1] + copy.deepcopy(UPDATED_EXTRA) + spec["forces"][-1:]
        spec["chemicals"] = [{"name": "matrix", "diffusion": 0.0, "degradation": 0.0}]
        spec["diffusion"] = {"type": "static", "depth": 4}
        spec["initial_chemicals"] = [{"chemical": "matrix", "concentration": 1.0}]
        cfg.pop("initial_velocities", None)
    return doc


def deterministic(mode):
    return [f for f in vk.sim_config(base_doc(mode))["spec"]["forces"]
            if f["type"] != "interactions"]


def run_step(mode, force_list, delta_rho=0.0, temperature=0.0):
    """One step. Returns (x0 nodes, x1 nodes, per-node radius, masses, v0)
    as lists per cell."""
    doc = base_doc(mode)
    cfg = vk.sim_config(doc)
    cfg["spec"]["forces"] = copy.deepcopy(force_list) + [{"type": "interactions"}]
    if mode == "updated":
        vk.set_mode(doc, "updated", dynamics={"viscosity": ETA, "temperature": temperature,
                                              "delta_rho": delta_rho})
    else:
        vk.set_mode(doc, "base")
    comp = vk.build(doc)
    rec = vk.record(comp, DT, DT, ["agent_positions", "agent_masses", "agent_ends"])
    radii = list(vk.world_of(comp).radii())
    x0s, x1s = [], []
    for e0, e1, p0, p1 in zip(rec["agent_ends"][0], rec["agent_ends"][1],
                              rec["agent_positions"][0], rec["agent_positions"][1]):
        x0s.append(np.array(e0) if e0 is not None else np.array([p0]))
        x1s.append(np.array(e1) if e1 is not None else np.array([p1]))
    v0 = np.array(cfg.get("initial_velocities", [[0, 0, 0]] * len(x0s)), float)
    return x0s, x1s, radii, rec["agent_masses"][0], v0


def forces_of(mode, step):
    """Per-node force (n_nodes, 3) from one step's motion, inverting the
    mode's update rule."""
    x0s, x1s, radii, masses, v0 = step
    out = []
    for k, (x0, x1) in enumerate(zip(x0s, x1s)):
        dx = x1 - x0
        if mode == "base":
            out.append(masses[k] / len(x0) * (dx - DT * v0[k]) / DT**2)
        elif len(x0) == 1:
            out.append(vk.sphere_drag(ETA, radii[k]) * dx / DT)
        else:
            axis = x0[1] - x0[0]
            spine = np.linalg.norm(axis)
            u = axis / spine
            g_par, g_perp = vk.rod_cap_drag(ETA, radii[k], spine)
            d_par = (dx @ u)[:, None] * u
            out.append((g_par * d_par + g_perp * (dx - d_par)) / DT)
    return np.vstack(out)


def displacements(step):
    x0s, x1s = step[0], step[1]
    return np.vstack([x1 - x0 for x0, x1 in zip(x0s, x1s)])


def units(mode):
    """(name, force list, delta_rho) per unit."""
    out = [(f["type"], [f], 0.0) for f in deterministic(mode)]
    if mode == "updated":
        out.insert(0, (WEIGHT, [], DELTA_RHO))
    return out


def part_a(mode):
    us = units(mode)
    alone = {name: forces_of(mode, run_step(mode, fl, rho)) for name, fl, rho in us}
    spine = forces_of(mode, run_step(mode, []))
    det = deterministic(mode)
    f_all = forces_of(mode, run_step(mode, det, DELTA_RHO if mode == "updated" else 0.0))
    total = sum(alone[n] for n, _f, _r in us) - (len(us) - 1) * spine
    scale = np.abs(f_all).max()
    err = np.abs(f_all - total).max() / scale
    ok = err < TOL
    print(f"(a) {len(us)} force units on {len(f_all)} nodes: |F_all| up to {scale:.3f}; "
          f"max |F_all - sum of alone| / max |F_all| = {err:.1e}  {vk.verdict(ok)}")
    rows = []
    for name, _fl, _r in us:
        mag = np.linalg.norm(alone[name] - spine, axis=1)
        print(f"      {name:<32} largest node force {mag.max():10.4e}")
        rows.append((name, *np.round(np.linalg.norm(alone[name], axis=1), 12)))
    rows.append(("ALL", *np.round(np.linalg.norm(f_all, axis=1), 12)))
    rows.append(("SUM of alone", *np.round(np.linalg.norm(total, axis=1), 12)))
    print(f"   (spine alone at t = 0: largest node force {np.abs(spine).max():.1e})")
    return ok, err, us, alone, spine, f_all, total, rows


def part_b_base(f_all, spine):
    mode = "base"
    det = deterministic(mode)
    ok_all, rows = True, []
    for rf in ({"type": "brownian", "constant": 0.3},
               {"type": "random_walk", "constant": 0.3, "rate": 50.0}):
        r_alone = forces_of(mode, run_step(mode, [rf])) - spine
        r_again = forces_of(mode, run_step(mode, [rf])) - spine
        r_in = forces_of(mode, run_step(mode, det + [rf])) - f_all
        s = np.abs(r_alone).max()
        e1 = np.abs(r_alone - r_again).max() / max(s, 1e-300)
        e2 = np.abs(r_in - r_alone).max() / max(s, 1e-300)
        nz = int((np.linalg.norm(r_alone, axis=1) > 0).sum())
        ok = e1 == 0.0 and e2 < 1e-9 and s > 0
        ok_all &= ok
        print(f"(b) {rf['type']:<12} kicked {nz}/{len(f_all)} nodes, |kick| up to {s:.3f}: repeat "
              f"run identical ({e1:.1e}); with all forces added, its part differs by {e2:.1e}  "
              f"{vk.verdict(ok)}")
        rows.append((rf["type"], nz, s, e1, e2, vk.verdict(ok)))
    return ok_all, rows


def part_b_updated():
    mode = "updated"
    det = deterministic(mode)
    rho = DELTA_RHO

    def noise(fl, r):
        hot = run_step(mode, fl, r, TEMP)
        cold = run_step(mode, fl, r, 0.0)
        return displacements(hot) - displacements(cold), hot

    xi_alone, hot = noise([], 0.0)
    xi_again, _ = noise([], 0.0)
    xi_all, _ = noise(det, rho)
    xi_rev, _ = noise(det[::-1], rho)
    s = np.abs(xi_alone).max()
    e1 = np.abs(xi_alone - xi_again).max() / s
    e2 = np.abs(xi_all - xi_alone).max() / s
    e3 = np.abs(xi_rev - xi_alone).max() / s
    # size: compare with sqrt(2 kT dt / gamma), per node
    x0s, _x1s, radii = hot[0], hot[1], hot[2]
    sig = []
    for k, x0 in enumerate(x0s):
        if len(x0) == 1:
            g = vk.sphere_drag(ETA, radii[k])
        else:
            gp, gq = vk.rod_cap_drag(ETA, radii[k], np.linalg.norm(x0[1] - x0[0]))
            g = np.sqrt(gp * gq)
        sig += [np.sqrt(2 * vk.kT(TEMP) * DT / g)] * len(x0)
    rms = np.sqrt((xi_alone ** 2).mean())
    ok = e1 == 0.0 and e2 < 1e-9 and e3 < 1e-9 and s > 0
    print(f"(b) thermal noise (T {TEMP} K) on {len(xi_alone)} nodes, |xi| up to {s:.3e} um "
          f"(rms {rms:.3e}; sqrt(2kT dt/gamma) {np.min(sig):.3e} .. {np.max(sig):.3e}): repeat run "
          f"identical ({e1:.1e}); with all forces it differs by {e2:.1e}, with the force list "
          f"reversed by {e3:.1e}  {vk.verdict(ok)}")
    rows = [("thermal noise", len(xi_alone), s, e1, e2, vk.verdict(ok)),
            ("thermal noise, list reversed", len(xi_alone), s, e1, e3, vk.verdict(ok))]
    return ok, rows


def main():
    mode = vk.current_mode(MODES)
    DATA, FIGS = vk.out_dirs(HERE.parent, mode)
    print(vk.banner(f"F17 superposition (mode {mode})"))
    ok_a, err, us, alone, spine, f_all, total, rows = part_a(mode)
    if mode == "base":
        ok_b, rand_rows = part_b_base(f_all, spine)
    else:
        ok_b, rand_rows = part_b_updated()

    vk.write_csv(DATA / "superposition_node_forces.csv",
                 ["force_unit"] + [f"node{i}_|F|" for i in range(len(f_all))], rows)
    vk.write_csv(DATA / "superposition_random.csv",
                 ["random_part", "nodes", "max_size", "repeat_diff_rel", "in_all_diff_rel",
                  "verdict"], rand_rows)

    plt = vk.plt
    fig, (a, b) = plt.subplots(1, 2, figsize=(11, 4.0), gridspec_kw={"width_ratios": [1, 1.3]})
    x, y = total.ravel(), f_all.ravel()
    lim = 1.1 * np.abs(np.r_[x, y]).max()
    a.plot([-lim, lim], [-lim, lim], "-", color="0.7", lw=1)
    a.plot(x, y, "o", ms=5, mfc="none", color=vk.COLORS[0])
    a.set_xscale("symlog", linthresh=0.1)
    a.set_yscale("symlog", linthresh=0.1)
    a.set_xlabel(f"sum of each force alone (x, y, z of {len(f_all)} nodes)")
    a.set_ylabel("all forces together")
    a.set_title(f"{mode}: max deviation {err:.0e} of max |F|")
    names = [n for n, _f, _r in us]
    mags = [max(np.abs(alone[n] - spine).max(), 1e-16) for n in names]
    b.barh(range(len(names)), mags, color=vk.COLORS[1])
    b.set_xscale("log")
    b.set_yticks(range(len(names)), names, fontsize=9)
    b.invert_yaxis()
    b.set_xlabel("largest node force when acting alone (pN)")
    b.set_title("the forces in the cluster")
    fig.tight_layout()
    vk.save(fig, FIGS / "superposition.svg")
    all_ok = ok_a and ok_b
    print(f"\nOVERALL: {vk.verdict(all_ok)}")
    return 0 if all_ok else 1


if __name__ == "__main__":
    raise SystemExit(main())
