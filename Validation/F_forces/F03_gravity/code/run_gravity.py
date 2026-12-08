"""F03 - gravity: Java's -m g per node (base) and buoyant weight (updated).

MODES
    base and updated.

GOAL
    base: check that the `gravity` force pulls each node down with m_node g,
    that a body falling against friction reaches the terminal velocity
    m_node g / gamma along the exact discrete path the integrator predicts,
    and that it comes to rest on a solid floor at y_min + r. For a rod, check
    that each end node carries half the rod's mass, so the rod falls with
    (m/2) g / gamma per node, level, with its spine intact.
    updated: check the buoyant weight delta_rho V g 1e-6 pN of the
    "dynamics" block (no `gravity` force, no mass): a sphere sinks at once
    at its Stokes terminal velocity; a rod's two end nodes each carry half
    the rod's volume and move with the slender-body mobility, so a rod falls
    faster along its axis than across it, and a tilted rod drifts sideways.

SYSTEM (composite.yaml, then swept here)
    20 um box, y from -10 to 10 with a solid floor and ceiling, periodic x, z;
    TIME_STEP 0.01 s; released at rest at y = 8 (rod: its centre).
    base: forces gravity (g), friction gamma = 2, interactions (spine).
      * a sphere, r = 0.5 (m = pi r^3 = 0.3927, Java's integer 4/3 = 1),
        g in {0.1, 1, 10};
      * a rod, radius 0.4, spine 2.0 (m = pi r^2 (r + L) = 1.2064), lying
        along x, g = 1.
    updated: forces interactions only; dynamics viscosity 1e-3 pN s/um^2
    (water), temperature 0 (no noise), g = 9.81 m/s^2.
      * a sphere, r = 0.5, delta_rho in {100, 300, 1000} kg/m^3;
      * a rod, radius 0.4, spine 2.0, delta_rho = 300, its axis along x
        (across), along y (along) and at 45 deg in the x-y plane.
      INTERNAL_SPRING_CONSTANT = 0.1 for the rods: the stability rule
      dt < gamma_min / k needs k < 0.67 in water at dt = 0.01 (the Java
      default 200 would need dt < 3e-5 s); a uniformly falling rod does not
      load its spine, so k matters only for the upright rod at rest.

PREDICTION
  base (per node, mass m_n; sphere m_n = m, rod m_n = m/2):
    v' = q v - g dt with q = 1 - gamma dt / m_n, so from rest
        v_n = v_inf (1 - q^n),        v_inf = -m_n g / gamma
        y_n = y0 + dt v_inf [n - q (1 - q^n) / (1 - q)]
    until the node reaches y_min + r; the solid floor then holds it there.
  updated (x' = x + dt M F, no memory):
    weight of a node F = -delta_rho V g 1e-6 y_hat pN with V = (4/3) pi r^3
    (sphere) or (pi r^2 L + (4/3) pi r^3) / 2 (each rod end node: half the
    rod). The terminal velocity is reached in the first step:
        sphere   v = F / (6 pi eta r)
        rod node v = (F.u) u / g_par + (F - (F.u) u) / g_perp
    (g_par, g_perp: slender-body drag of one end node, valkit.rod_cap_drag),
    so y_n = y0 + n dt v_y and x_n = x0 + n dt v_x until the first contact.
    At rest: every node that touches the floor sits at y_min + r. The
    upright rod's upper cap compresses the spine until k (L - d) = F(d),
    with F(d) = delta_rho g 1e-6 (pi r^2 d + 4/3 pi r^3)/2 (the node volume
    follows the current spine length d):
        d = (L - c (4/3) pi r^3 / (2k)) / (1 + c pi r^2 / (2k)),
        c = delta_rho g 1e-6.
    The tilted rod tips over and lies flat: both caps at y_min + r, d = L.

PASS
  base: before contact, y agrees with the prediction to 1e-9 of the drop
    height; the settled node sits at y_min + r to 1e-12; the rod's two ends
    agree with each other to 1e-12 (it stays level) and its spine survives;
    the engine mass is pi r^3 (sphere) to 1e-12.
  updated: the first-step velocity of every node equals the prediction to
    1e-9 (relative); positions before contact follow x0 + n dt v to 1e-9 of
    the drop; at rest every node on the floor at y_min + r to 1e-12; upright
    rod d within 1e-6 of the prediction; tilted rod flat (|d - L| < 1e-6,
    caps level to 1e-9); spine intact.

Run:  PYTHONPATH=$PWD python Validation/F_forces/F03_gravity/code/run_gravity.py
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
GAMMA = 2.0
DT = 0.01
EVERY = 0.5
Y0 = 8.0
Y_MIN = -10.0
CASES = [("sphere", 0.1), ("sphere", 1.0), ("sphere", 10.0), ("rod", 1.0)]


def predicted(y0, m_n, g, steps):
    q = 1 - GAMMA * DT / m_n
    v_inf = -m_n * g / GAMMA
    n = np.asarray(steps, float)
    y = y0 + DT * v_inf * (n - q * (1 - q**n) / (1 - q))
    v = v_inf * (1 - q**n)
    return y, v, v_inf


def run(kind, g):
    doc = vk.load_composite_doc(HERE / "composite.yaml")
    spec = vk.sim_config(doc)["spec"]
    spec["forces"][0]["constant"] = g
    vk.set_mode(doc, "base")
    if kind == "rod":
        spec["cells"] = [{"species": "rod", "position": [0.0, Y0, 0.0],
                          "orientation": [1.0, 0.0, 0.0]}]
    c = vk.build(doc)
    m = vk.world_of(c).masses()[0]
    r = 0.5 if kind == "sphere" else 0.4
    m_n = m if kind == "sphere" else m / 2
    fall = (Y0 - (Y_MIN + r)) / (m_n * g / GAMMA)
    t_end = EVERY * np.ceil((1.3 * fall + 10 * m_n / GAMMA) / EVERY)
    rec = vk.record(c, t_end, EVERY, ["agent_positions", "agent_ends", "bond_counts"])
    if kind == "sphere":
        ys = np.array([[p[0][1]] for p in rec["agent_positions"]])
    else:
        ys = np.array([[e[0][0][1], e[0][1][1]] for e in rec["agent_ends"]])
    spines = [b.get("spine", 0.0) for b in rec["bond_counts"]]
    return rec["time"], rec["step"], ys, m, m_n, r, spines


def main_base():
    rows, curves, all_ok = [], [], True
    for kind, g in CASES:
        t, steps, ys, m, m_n, r, spines = run(kind, g)
        if kind == "sphere":
            ok_m = abs(m / vk.sphere_mass_mode(r, "base") - 1) < 1e-12
            all_ok &= ok_m
            if g == CASES[0][1]:
                print(f"sphere engine mass {m:.10f} vs pi r^3 {vk.sphere_mass_mode(r, 'base'):.10f}  "
                      f"{vk.verdict(ok_m)}")
        y_pred, v_pred, v_inf = predicted(Y0, m_n, g, steps)
        rest = Y_MIN + r
        free = y_pred > rest + 1e-9               # before the floor is reached
        err_fall = np.max(np.abs(ys[free] - y_pred[free, None])) / (Y0 - rest)
        err_rest = np.max(np.abs(ys[-1] - rest))
        level = np.max(np.abs(ys[:, 0] - ys[:, -1]))
        spine_ok = kind == "sphere" or min(spines) == 1.0
        # terminal velocity from the last two free-fall samples
        i = np.nonzero(free)[0][-1]
        v_meas = (ys[i, 0] - ys[i - 1, 0]) / (t[i] - t[i - 1])
        ok = err_fall < 1e-9 and err_rest < 1e-12 and level < 1e-12 and spine_ok
        all_ok &= ok
        rows.append((kind, g, m, m_n, v_inf, v_meas, err_fall, err_rest, level, vk.verdict(ok)))
        print(f"{kind:<6} g={g:<5} m={m:.4f} m_node={m_n:.4f}  v_inf {v_inf:+.5f} "
              f"(last free-fall sample {v_meas:+.5f})  fall err {err_fall:.1e}  "
              f"rest err {err_rest:.1e}  level {level:.1e}  {vk.verdict(ok)}")
        curves.append((kind, g, t, ys[:, 0], y_pred, rest))
    vk.write_csv(DATA / "gravity_summary.csv",
                 ["body", "g", "mass", "node_mass", "v_terminal_predicted",
                  "v_measured_before_contact", "max_fall_err_over_drop",
                  "rest_err", "rod_level_diff", "verdict"], rows)
    traj = [(kind, g, tt, yy, yp) for kind, g, t, y, ypr, rest in curves
            for tt, yy, yp in zip(t, y, np.maximum(ypr, rest))]
    vk.write_csv(DATA / "gravity_trajectories.csv",
                 ["body", "g", "t", "y_engine", "y_predicted_with_floor"], traj)

    plt = vk.plt
    fig, ax = plt.subplots(figsize=(5.2, 3.8))
    for k, (kind, g, t, y, yp, rest) in enumerate(curves):
        col = vk.COLORS[k]
        ax.plot(t, np.maximum(yp, rest), "-", color=col, lw=1.2,
                label=f"{kind}, g = {g:g}")
        k_step = max(1, len(t) // 40)
        ax.plot(t[::k_step], y[::k_step], "o", ms=3, mfc="none", color=col)
    ax.set_xscale("log")
    ax.set_xlabel("time (s)")
    ax.set_ylabel("height y (um)")
    ax.set_title("base: fall onto the floor, engine (o) vs prediction")
    ax.legend(frameon=False, fontsize=10)
    fig.tight_layout()
    vk.save(fig, FIGS / "gravity_fall.svg")
    return all_ok


# ------------------------------------------------------------------ updated
ETA = 1e-3                      # water, pN s / um^2
G_EARTH = 9.81
K_SPINE_UPDATED = 0.1
R_ROD, L_ROD, R_BALL = 0.4, 2.0, 0.5
SQ = np.sqrt(0.5)
U_CASES = [("sphere", 100.0, None), ("sphere", 300.0, None), ("sphere", 1000.0, None),
           ("rod across", 300.0, [1.0, 0.0, 0.0]), ("rod along", 300.0, [0.0, 1.0, 0.0]),
           ("rod 45 deg", 300.0, [SQ, SQ, 0.0])]


def node_volume(kind, spine=L_ROD):
    if kind == "sphere":
        return 4.0 / 3.0 * np.pi * R_BALL**3
    return (np.pi * R_ROD**2 * spine + 4.0 / 3.0 * np.pi * R_ROD**3) / 2.0


def node_velocity(kind, drho, axis):
    """terminal (= first-step) velocity of one node, from x' = x + dt M F"""
    F = np.array([0.0, -drho * node_volume(kind) * G_EARTH * 1e-6, 0.0])
    if kind == "sphere":
        return F / vk.sphere_drag(ETA, R_BALL), F
    u = np.array(axis) / np.linalg.norm(axis)
    g_par, g_perp = vk.rod_cap_drag(ETA, R_ROD, L_ROD)
    fp = (F @ u) * u
    return fp / g_par + (F - fp) / g_perp, F


def upright_rest_length(drho, k):
    c = drho * G_EARTH * 1e-6
    return (L_ROD - c * (4.0 / 3.0) * np.pi * R_ROD**3 / (2 * k)) / (1 + c * np.pi * R_ROD**2 / (2 * k))


def run_updated(kind, drho, axis, t_end):
    doc = vk.load_composite_doc(HERE / "composite.yaml")
    spec = vk.sim_config(doc)["spec"]
    spec["forces"] = [{"type": "interactions"}]
    spec["constants"]["INTERNAL_SPRING_CONSTANT"] = K_SPINE_UPDATED
    if kind != "sphere":
        spec["cells"] = [{"species": "rod", "position": [0.0, Y0, 0.0], "orientation": axis}]
    vk.set_mode(doc, "updated", {"viscosity": ETA, "temperature": 0.0, "delta_rho": drho,
                                 "g": G_EARTH})
    doc["state"]["simbiotics"]["interval"] = DT              # so the first record is one step
    c = vk.build(doc)
    keys = ["agent_positions", "agent_ends", "bond_counts"]
    first = vk.record(c, DT, DT, keys)                       # steps 0 and 1
    assert list(first["step"]) == [0, 1]
    rec = vk.record(c, t_end, EVERY, keys)

    def nodes(r, i):
        if kind == "sphere":
            return np.array([r["agent_positions"][i][0]])
        return np.array(r["agent_ends"][i][0])
    n_first = np.array([nodes(first, i) for i in range(len(first["step"]))])
    n_all = np.array([nodes(rec, i) for i in range(len(rec["step"]))])
    steps = np.concatenate([first["step"], rec["step"][1:]])
    xs = np.concatenate([n_first, n_all[1:]])
    spines = [b.get("spine", 0.0) for b in first["bond_counts"] + rec["bond_counts"]]
    return steps, xs, n_first, spines


def main_updated():
    rows, curves, all_ok = [], [], True
    for kind, drho, axis in U_CASES:
        v, F = node_velocity(kind, drho, axis)
        r = R_BALL if kind == "sphere" else R_ROD
        rest = Y_MIN + r
        drop = Y0 + (0 if kind == "sphere" else 1.0) - rest     # highest node's drop
        t_fall = drop / abs(v[1])
        t_end = EVERY * np.ceil((3.0 * t_fall + 50.0) / EVERY)
        steps, xs, n_first, spines = run_updated(kind, drho, axis, t_end)
        x0 = xs[0]
        # first step: terminal velocity at once
        v1 = (n_first[1] - n_first[0]) / DT
        err_v = np.max(np.abs(v1 - v[None, :])) / np.linalg.norm(v)
        # free fall: until the predicted lowest node reaches the floor
        pred = x0[None, :, :] + (steps * DT)[:, None, None] * v[None, None, :]
        free = pred[:, :, 1].min(axis=1) > rest + 1e-9
        err_fall = np.max(np.abs(xs[free] - pred[free])) / drop
        # at rest
        last = xs[-1]
        d_end = np.linalg.norm(last[-1] - last[0]) if kind != "sphere" else 0.0
        if kind in ("sphere", "rod across", "rod 45 deg"):
            err_rest = np.max(np.abs(last[:, 1] - rest))
            ok_rest = err_rest < 1e-12 if kind != "rod 45 deg" else err_rest < 1e-9
            d_pred = L_ROD if kind != "sphere" else 0.0
            ok_d = abs(d_end - d_pred) < 1e-6
            rest_note = f"rest err {err_rest:.1e}" + (f", spine {d_end:.8f} (L {L_ROD:g})"
                                                     if kind != "sphere" else "")
        else:                                   # upright rod: lower cap on the floor
            low, up = (0, 1) if last[0, 1] < last[1, 1] else (1, 0)
            err_rest = abs(last[low, 1] - rest)
            d_pred = upright_rest_length(drho, K_SPINE_UPDATED)
            ok_rest = err_rest < 1e-12
            ok_d = abs(d_end - d_pred) < 1e-6
            rest_note = (f"lower cap rest err {err_rest:.1e}, spine {d_end:.8f} "
                         f"(predicted {d_pred:.8f})")
        spine_ok = kind == "sphere" or min(spines) == 1.0
        ok = err_v < 1e-9 and err_fall < 1e-9 and ok_rest and ok_d and spine_ok
        all_ok &= ok
        rows.append((kind, drho, np.linalg.norm(F), v[0], v[1], v1[0, 0], v1[0, 1], err_v,
                     err_fall, err_rest, d_end, d_pred, vk.verdict(ok)))
        print(f"{kind:<10} drho={drho:<6g} |F|={np.linalg.norm(F):.4e} pN  v=({v[0]:+.5f}, "
              f"{v[1]:+.5f}) um/s  first-step err {err_v:.1e}  fall err {err_fall:.1e}  "
              f"{rest_note}  {vk.verdict(ok)}")
        curves.append((kind, drho, steps * DT, xs, pred, rest))
    g_par, g_perp = vk.rod_cap_drag(ETA, R_ROD, L_ROD)
    print(f"rod end node drag: g_par {g_par:.5e}, g_perp {g_perp:.5e} pN s/um "
          f"(along/across speed ratio {g_perp / g_par:.4f})")
    vk.write_csv(DATA / "gravity_summary.csv",
                 ["body", "delta_rho", "node_weight_pN", "vx_predicted", "vy_predicted",
                  "vx_first_step", "vy_first_step", "first_step_rel_err",
                  "max_fall_err_over_drop", "rest_err", "spine_end", "spine_end_predicted",
                  "verdict"], rows)
    traj = []
    for kind, drho, t, xs, pred, rest in curves:
        for i in range(len(t)):
            for j in range(xs.shape[1]):
                traj.append((kind, drho, t[i], j, xs[i, j, 0], xs[i, j, 1],
                             pred[i, j, 0], max(pred[i, j, 1], rest)))
    vk.write_csv(DATA / "gravity_trajectories.csv",
                 ["body", "delta_rho", "t", "node", "x_engine", "y_engine",
                  "x_free_fall_predicted", "y_free_fall_predicted_with_floor"], traj)

    plt = vk.plt
    fig, (a, b) = plt.subplots(1, 2, figsize=(11, 4.2), gridspec_kw={"width_ratios": [1.5, 1]})
    for k, (kind, drho, t, xs, pred, rest) in enumerate(curves):
        col = vk.COLORS[k % len(vk.COLORS)]
        j = int(np.argmin(xs[0, :, 1]))                 # lowest node at release
        a.plot(t, np.maximum(pred[:, j, 1], rest), "-", color=col, lw=1.1,
               label=f"{kind}, $\\Delta\\rho$ = {drho:g}")
        k_step = max(1, len(t) // 40)
        a.plot(t[::k_step], xs[::k_step, j, 1], "o", ms=3, mfc="none", color=col)
        if kind.startswith("rod"):
            for jj in range(xs.shape[1]):
                b.plot(xs[:, jj, 0], xs[:, jj, 1], "-", color=col, lw=1.2,
                       label=kind if jj == 0 else None)
            for i in (0, len(t) - 1):
                b.plot(xs[i, :, 0], xs[i, :, 1], "-", color=col, lw=6, alpha=0.35,
                       solid_capstyle="round")
    a.set_xscale("log")
    a.set_xlabel("time (s)")
    a.set_ylabel("height y of the lowest node (um)")
    a.set_title("updated: buoyant fall, engine (o) vs x$_0$ + n dt M F", fontsize=11)
    a.legend(frameon=False, fontsize=8)
    b.axhline(Y_MIN, color="0.4", lw=1)
    b.set_xlabel("x (um)")
    b.set_ylabel("y (um)")
    b.set_title("rods: cap paths, start and rest (thick);\nx and y scales differ", fontsize=11)
    b.legend(frameon=False, fontsize=8)
    fig.tight_layout()
    vk.save(fig, FIGS / "gravity_fall.svg")
    return all_ok


def main():
    global DATA, FIGS
    mode = vk.current_mode(MODES)
    DATA, FIGS = vk.out_dirs(HERE.parent, mode)
    print(vk.banner(f"F03 gravity (mode {mode})"))
    all_ok = main_base() if mode == "base" else main_updated()
    print(f"\nOVERALL: {vk.verdict(all_ok)}")
    return 0 if all_ok else 1


if __name__ == "__main__":
    raise SystemExit(main())
