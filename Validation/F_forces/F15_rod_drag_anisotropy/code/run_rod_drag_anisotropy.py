"""F15 - `rod_drag_anisotropy`: more drag across a rod than along it.

GOAL
    Check the port extension `rod_drag_anisotropy` (Ridges: factor 2): a rod
    feels friction gamma along its axis and factor * gamma across it, where
    gamma is the SUM of all `friction` constants; spheres are unaffected; a
    rod pulled at an angle to its axis therefore drifts sideways, without
    turning.

SYSTEM (composite.yaml; cases placed 20 um apart in one periodic box)
    400 um periodic box (no walls); rods radius 0.4, spine 2.0, equal caps,
    at rest; gravity 1.0 along -y pulls every node; interactions (spine).
    Rods at angles theta = 0 (axis along the pull), 30, 45, 60, 90 deg (in
    the x-y plane) and a sphere r = 0.5, for
      (a) friction 5, factor 1, 2, 4;
      (b) friction 2 + friction 3 (two entries), factor 2 (gamma = 5);
      (c) no friction, factor 2 (the term is then zero: plain free fall).
    TIME_STEP 0.01 s, 3 s.
    B. Brownian noise across the axis: no gravity; brownian B = 1; 60 rods
    at random orientations; friction 5; factor 2 and 4, with
    scale_brownian true (default) and false; TIME_STEP 1/128 s (binary-exact,
    so the composite clock never skips), 600 steps.

PREDICTION (world.rs rod_drag_anisotropy; integrator x' = x + dt v + dt^2 F/m)
    Per node (mass m_n = m/2), with u the axis and the pull F = m_n g:
      along u:   v_par,n  = (F_par  / gamma)        (1 - q_par^n),   q_par  = 1 - gamma dt / m_n
      across u:  v_perp,n = (F_perp / (f gamma))    (1 - q_perp^n),  q_perp = 1 - f gamma dt / m_n
    (exact for this integrator). Terminal drift angle from the pull:
      tan(phi) = sin(theta) cos(theta) (1 - 1/f) / (cos^2 theta + sin^2 theta / f).
    Spheres: v = (F/gamma)(1 - q^n) with q = 1 - gamma dt / m. No turning:
    both caps feel the same force.
    B: each node's Brownian force is uniform on +-B/sqrt(dt) per axis
    (variance s2 = B^2/(3 dt) per component, any direction); with
    scale_brownian its part across the axis is multiplied by sqrt(f)
    (fluctuation-dissipation: noise variance proportional to drag). Summed
    over a rod's two nodes the spine force cancels, so the noise the rod
    received in step n -> n+1 is recovered exactly from three positions:
      S = sum_nodes [ m_n (v_{n+1} - v_n)/dt + gamma v_n + (f-1) gamma perp(v_n) ]
    with v_n = (x_n - x_{n-1})/dt and the axis from x_n. Prediction:
    var(S . u) = 2 s2; var of each component of S across u = 2 f s2 (scaled)
    or 2 s2 (isotropic, the behaviour before the fix).

MEASUREMENT / PASS
    Node velocities (x_{n+1} - x_n)/dt from the cap positions, every step
    (pairs of consecutive steps);
    max deviation from the prediction within 1e-9 of the terminal speed;
    axis direction unchanged to 1e-12.
    B: both variances within 3 standard errors of the prediction (s.e. of a
    variance from N samples: sqrt(2/N), the noise sums being independent
    from step to step).

Run:  PYTHONPATH=$PWD python Validation/F_forces/F15_rod_drag_anisotropy/code/run_rod_drag_anisotropy.py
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
G = 1.0
T_END = 3.0
ANGLES = [0, 30, 45, 60, 90]
TOL = 1e-9
DT_B = 1.0 / 128
B_NOISE = 1.0


def axis(theta):
    """Rod axis at angle theta (deg) from the pull direction (-y), in x-y."""
    t = np.radians(theta)
    return np.array([np.sin(t), -np.cos(t), 0.0])


def run(frictions, factor):
    doc = vk.load_composite_doc(HERE / "composite.yaml")
    spec = vk.sim_config(doc)["spec"]
    forces = [{"type": "friction", "constant": c} for c in frictions]
    if factor is not None:
        forces.append({"type": "rod_drag_anisotropy", "perpendicular_factor": factor})
    forces += [{"type": "gravity", "constant": G}, {"type": "interactions"}]
    spec["forces"] = forces
    cells = [{"species": "rod", "position": [-80.0 + 20.0 * k, 0.0, 0.0],
              "orientation": axis(th).tolist()} for k, th in enumerate(ANGLES)]
    cells.append({"species": "ball", "position": [40.0, 0.0, 0.0]})
    spec["cells"] = cells
    comp = vk.build(doc)
    rec = vk.record(comp, T_END, DT, ["agent_positions", "agent_masses", "agent_ends"])
    return rec


def predict(n, m_node, gamma, f, u):
    """Velocity after n steps of a node pulled by m_node * G along -y."""
    F = np.array([0.0, -m_node * G, 0.0])
    if u is None or f is None:
        f = 1.0
        u = np.array([1.0, 0.0, 0.0])
    Fpar = (F @ u) * u
    Fperp = F - Fpar
    if gamma == 0:
        return (Fpar + Fperp) / m_node * DT * n
    qa = 1 - gamma * DT / m_node
    qp = 1 - f * gamma * DT / m_node
    return Fpar / gamma * (1 - qa**n) + Fperp / (f * gamma) * (1 - qp**n)


def part_b(factor, scale, nrods=60, nsteps=600):
    """recover the Brownian force each rod received, every step."""
    doc = vk.load_composite_doc(HERE / "composite.yaml")
    sim = doc["state"]["simbiotics"]
    sp = sim["config"]["spec"]
    sp["constants"]["TIME_STEP"] = DT_B
    sp["forces"] = [{"type": "brownian", "constant": B_NOISE}, {"type": "friction", "constant": 5.0},
                    {"type": "rod_drag_anisotropy", "perpendicular_factor": factor,
                     "scale_brownian": scale}, {"type": "interactions"}]
    rng = np.random.default_rng(3)
    cells = []
    for k in range(nrods):
        o = rng.normal(size=3)
        cells.append({"species": "rod", "position": [-150.0 + 30.0 * (k % 10), -75.0 + 30.0 * (k // 10), 0.0],
                      "orientation": list(o / np.linalg.norm(o))})
    sp["cells"] = cells
    sim["interval"] = DT_B
    c = vk.build(doc)
    w = vk.world_of(c)
    m_node = np.array(w.masses()) / 2
    xs = [np.array(w.rod_ends(), dtype=float)]                   # (rods, 2, 3)
    for _ in range(nsteps):
        before = w.step_count()
        c.run(DT_B)
        assert w.step_count() == before + 1
        xs.append(np.array(w.rod_ends(), dtype=float))
    xs = np.array(xs)                                             # (t, rods, 2, 3)
    v = np.diff(xs, axis=0) / DT_B                                # v[n] = velocity after step n+1
    gamma = 5.0
    par, perp = [], []
    for n in range(1, len(v)):
        x_n = xs[n]                                               # positions at the start of the step
        u = x_n[:, 1] - x_n[:, 0]
        u /= np.linalg.norm(u, axis=1)[:, None]
        vn, vn1 = v[n - 1], v[n]
        vperp = vn - np.einsum("rnk,rk->rn", vn, u)[..., None] * u[:, None, :]
        S = (m_node[:, None, None] * (vn1 - vn) / DT_B + gamma * vn
             + (factor - 1) * gamma * vperp).sum(axis=1)          # (rods, 3)
        sp_ = np.einsum("rk,rk->r", S, u)
        par.append(sp_)
        perp.append(np.linalg.norm(S - sp_[:, None] * u, axis=1) ** 2 / 2)
    par = np.concatenate(par)
    perp = np.concatenate(perp)
    s2 = B_NOISE ** 2 / (3 * DT_B)
    vpar, vperp_ = np.mean(par ** 2), np.mean(perp)
    pred_par, pred_perp = 2 * s2, 2 * s2 * (factor if scale else 1.0)
    se = np.sqrt(2 / len(par))
    z_par = (vpar / pred_par - 1) / se
    z_perp = (vperp_ / pred_perp - 1) / np.sqrt(1 / len(perp))   # mean of two components
    ok = abs(z_par) < 3 and abs(z_perp) < 3
    print(f"B factor {factor:g}, scale_brownian {str(scale):5s}: noise variance along "
          f"{vpar / s2:.3f} s2 (pred {pred_par / s2:.0f}, z {z_par:+.1f}), across "
          f"{vperp_ / s2:.3f} s2 per component (pred {pred_perp / s2:.0f}, z {z_perp:+.1f}); "
          f"ratio across/along {vperp_ / vpar:.3f}  {vk.verdict(ok)}")
    return ok, (factor, scale, vpar / s2, vperp_ / s2, pred_par / s2, pred_perp / s2, z_par, z_perp)


def main():
    DATA.mkdir(exist_ok=True)
    FIGS.mkdir(exist_ok=True)
    print(vk.banner("F15 rod_drag_anisotropy"))
    conds = [("friction 5, factor 1", [5.0], 1.0), ("friction 5, factor 2", [5.0], 2.0),
             ("friction 5, factor 4", [5.0], 4.0), ("friction 2 + 3, factor 2", [2.0, 3.0], 2.0),
             ("no friction, factor 2", [], 2.0)]
    rows, all_ok, drift = [], True, {}
    for label, fr, f in conds:
        rec = run(fr, f)
        gamma = sum(fr)
        ends = rec["agent_ends"]
        pos = rec["agent_positions"]
        masses = rec["agent_masses"][0]
        steps = np.array(rec["step"])
        worst, turn = 0.0, 0.0
        for k in range(len(ANGLES) + 1):
            is_rod = ends[0][k] is not None
            if is_rod:
                xs = np.array([np.array(e[k]) for e in ends])            # (t, 2, 3)
                m_node = masses[k] / 2
                u = axis(ANGLES[k])
            else:
                xs = np.array([[p[k]] for p in pos])
                m_node = masses[k]
                u = None
            # velocity over one step: (x_{n+1} - x_n)/dt = v_{n+1}; the
            # recording can hold a double step (process-bigraph clock skip),
            # so only consecutive snapshots are used
            one = np.diff(steps) == 1
            v = (np.diff(xs, axis=0) / DT)[one]                           # (t', nodes, 3)
            pred = np.array([predict(n, m_node, gamma, f if is_rod else None, u)
                             for n in steps[1:][one]])
            vinf = np.linalg.norm(predict(10**6, m_node, gamma, f if is_rod else None, u)) \
                if gamma > 0 else np.linalg.norm(pred[-1])
            err = np.abs(v - pred[:, None, :]).max() / vinf
            worst = max(worst, err)
            if is_rod:
                ax_t = xs[:, 1] - xs[:, 0]
                ax_t /= np.linalg.norm(ax_t, axis=1)[:, None]
                turn = max(turn, np.abs(ax_t - ax_t[0]).max())
                vt = v[-1].mean(axis=0)
                phi = np.degrees(np.arctan2(abs(vt[0]), -vt[1]))
                th = np.radians(ANGLES[k])
                ff = f if gamma > 0 else 1.0
                phi_pred = np.degrees(np.arctan2(np.sin(th) * np.cos(th) * (1 - 1 / ff),
                                                 np.cos(th)**2 + np.sin(th)**2 / ff))
                drift.setdefault(label, []).append((ANGLES[k], phi, phi_pred, np.linalg.norm(vt)))
                rows.append((label, f"rod {ANGLES[k]} deg", *vt, phi, phi_pred, err))
            else:
                rows.append((label, "sphere", *v[-1][0], 0.0, 0.0, err))
        ok = worst < TOL and turn < 1e-12
        all_ok &= ok
        sideways = ", ".join(f"{a}:{p:.3f}" for a, p, _pp, _s in drift[label])
        print(f"{label:<26} max velocity error {worst:.1e} (/ terminal speed), axis change "
              f"{turn:.1e}; drift angle from the pull (deg) {sideways}  {vk.verdict(ok)}")
    brows = []
    for f in (2.0, 4.0):
        for scale in (True, False):
            ok_b, row = part_b(f, scale)
            all_ok &= ok_b
            brows.append(row)
    vk.write_csv(DATA / "B_brownian_noise.csv",
                 ["factor", "scale_brownian", "var_along_over_s2", "var_across_over_s2",
                  "pred_along", "pred_across", "z_along", "z_across"], brows)
    vk.write_csv(DATA / "rod_drag_anisotropy.csv",
                 ["condition", "body", "vx_final", "vy_final", "vz_final", "drift_deg",
                  "drift_deg_predicted", "max_err_rel"], rows)

    plt = vk.plt
    fig, (a, b, cax) = plt.subplots(1, 3, figsize=(15.5, 3.9))
    tt = np.linspace(0, 90, 200)
    for k, f in enumerate((1.0, 2.0, 4.0)):
        th = np.radians(tt)
        a.plot(tt, np.degrees(np.arctan2(np.sin(th) * np.cos(th) * (1 - 1 / f),
                                         np.cos(th)**2 + np.sin(th)**2 / f)), "-",
               color=vk.COLORS[k], lw=1.1, label=f"factor {f:g}")
        pts = drift[f"friction 5, factor {f:g}"]
        a.plot([p[0] for p in pts], [p[1] for p in pts], "o", mfc="none", color=vk.COLORS[k])
    pts = drift["friction 2 + 3, factor 2"]
    a.plot([p[0] for p in pts], [p[1] for p in pts], "x", color=vk.COLORS[1],
           label="friction 2 + 3, factor 2")
    a.set_xlabel("angle between rod axis and pull (deg)")
    a.set_ylabel("sideways drift angle (deg)")
    a.set_title("terminal drift direction (o engine, - prediction)")
    a.legend(frameon=False, fontsize=9)
    for k, f in enumerate((1.0, 2.0, 4.0)):
        pts = drift[f"friction 5, factor {f:g}"]
        b.plot([p[0] for p in pts], [p[3] for p in pts], "o-", mfc="none", color=vk.COLORS[k],
               label=f"factor {f:g}")
    b.set_xlabel("angle between rod axis and pull (deg)")
    b.set_ylabel("speed after 3 s (um/s)")
    b.set_title("speed falls as the rod turns across the pull")
    b.legend(frameon=False, fontsize=9)
    xs_ = np.arange(len(brows))
    cax.bar(xs_, [r[3] / r[2] for r in brows], 0.4, color=vk.COLORS[0],
            label="engine: across / along")
    cax.plot(xs_, [r[5] / r[4] for r in brows], "k_", ms=22, mew=2, label="prediction")
    cax.set_xticks(xs_, [f"factor {r[0]:g}\n{'scaled' if r[1] else 'isotropic'}" for r in brows],
                   fontsize=8)
    cax.set_ylabel("Brownian noise variance, across / along")
    cax.set_title("noise across the axis scales with the drag")
    cax.legend(frameon=False, fontsize=8)
    fig.tight_layout()
    vk.save(fig, FIGS / "rod_drag_anisotropy.svg")
    print(f"\nOVERALL: {vk.verdict(all_ok)}")
    return 0 if all_ok else 1


if __name__ == "__main__":
    raise SystemExit(main())
