"""F03 - gravity, -m g on every node along -y.

GOAL
    Check that `gravity` pulls each node down with m_node g, that a body
    falling against friction reaches the terminal velocity m_node g / gamma
    along the exact discrete path the integrator predicts, and that it comes
    to rest on a solid floor at y_min + r. For a rod, check that each end
    node carries half the rod's mass, so the rod falls with
    (m/2) g / gamma per node, level, with its spine intact.

SYSTEM (composite.yaml, then swept here)
    20 um box, y from -10 to 10 with a solid floor and ceiling, periodic x, z;
    forces gravity (g), friction gamma = 2, interactions (spine bonds).
    Released at rest at y = 8:
      * a sphere, r = 0.5 (m = 0.5236), g in {0.1, 1, 10};
      * a rod, radius 0.4, spine 2.0 (m = 1.2064), lying along x, g = 1.
    TIME_STEP 0.01 s; recorded every 0.5 s until settled.

PREDICTION (per node, mass m_n; sphere m_n = m, rod m_n = m/2)
    v' = q v - g dt with q = 1 - gamma dt / m_n, so from rest
        v_n = v_inf (1 - q^n),        v_inf = -m_n g / gamma
        y_n = y0 + dt v_inf [n - q (1 - q^n) / (1 - q)]
    until the node reaches y_min + r; the solid floor then holds it there.

PASS
    Before contact, y agrees with the prediction to 1e-9 of the drop height;
    the settled node sits at y_min + r to 1e-12; the rod's two ends agree
    with each other to 1e-12 (it stays level) and its spine survives.

Run:  PYTHONPATH=$PWD python Validation/F_forces/F03_gravity/code/run_gravity.py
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


def main():
    DATA.mkdir(exist_ok=True)
    FIGS.mkdir(exist_ok=True)
    print(vk.banner("F03 gravity"))
    rows, curves, all_ok = [], [], True
    for kind, g in CASES:
        t, steps, ys, m, m_n, r, spines = run(kind, g)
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
    ax.set_title("fall onto the floor: engine (o) vs prediction")
    ax.legend(frameon=False, fontsize=10)
    fig.tight_layout()
    vk.save(fig, FIGS / "gravity_fall.svg")
    print(f"\nOVERALL: {vk.verdict(all_ok)}")
    return 0 if all_ok else 1


if __name__ == "__main__":
    raise SystemExit(main())
