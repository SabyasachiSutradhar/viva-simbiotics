"""U04 - No bounce: stretched springs relax without overshoot in updated mode.

GOAL
    Show that the updated (overdamped) dynamics relax a displaced spring
    geometrically, step by step, with no overshoot or rebound, for the three
    kinds of spring in the model: a rod spine, a sphere-sphere contact and a
    site_adhesion bond. Then show, with the user's base-mode parameters, that
    the Newtonian base update makes the same spine ring.

MODES = updated (the base comparison is built inside the updated run as a
    second composite with mode "base"). Outputs in data/updated/,
    figures/updated/.

SYSTEM (composite.yaml, then edited per system)
    400 um periodic box, one or two cells, no other forces.
    updated: viscosity eta = 0.75 pN s/um^2, temperature 0 (no noise),
    TIME_STEP 0.005 s.
      (a) spine: a rod, radius r = 0.4, caps spawned 2.2 um apart. In the
          first step a negative constant_growth removes the mass of 0.2 um of
          spine, so the spine's rest length becomes 2.0 um (the rest length
          follows the mass, CapsularBody) and the spine is stretched by
          e0 = 0.2 um. INTERNAL_SPRING_CONSTANT k = 200. Force: interactions.
      (b) contact: two spheres r = 0.5, centres 0.8 apart (overlap 0.2);
          force collisions, COLLISION_SPRING_CONSTANT k_c = 75.
      (c) bond: two spheres r = 0.5, centres 1.3 apart (gap 0.3); force
          site_adhesion strength s = 50, range 1, eps_level 1 on both, rate
          1e6 (the bond forms in the first step), k0 = 0 (never detaches).
    base (the user's parameters): the spine system (a) with mode base,
    friction 5 per node, k = 200, TIME_STEP 0.05, base Newtonian update.

PREDICTION
    updated (x' = x + dt F / gamma per node, no noise at T = 0):
    (a) both caps have the same axial drag g_par (vk.rod_cap_drag at the
        current cap distance d_n, recomputed every step) and feel k e_n
        towards each other along the axis, so
            e_{n+1} = e_n (1 - 2 k dt / g_par(d_n)),   g_par ~ 5.0,
        factor ~ 0.60: geometric, never changes sign.
    (b) forces.rs collision_force: F = k_c delta along the line of centres
        on each sphere (delta = overlap), raised to a minimum of r dt. While
        k_c delta > r dt each sphere moves k_c delta dt / g away, g = 6 pi
        eta r, so
            delta_{n+1} = delta_n (1 - 2 k_c dt / g)  (= 0.8939);
        below that, delta drops by 2 r dt^2 / g per step until the spheres
        separate; then the force is zero and they stay put (no rebound).
    (c) sitebonds.rs: F = s e max(gap, 0) pulling the centres together, so
            gap_{n+1} = gap_n (1 - 2 s e dt / g)  (= 0.9293)
        from the step after the bond forms; gap stays > 0.
    base: node mass m_n = pi r^2 (r + L) / 2 (Java rod volume, density 1,
    L = 2.0), x' = x + dt v + dt^2 F/m, v' = (x' - x)/dt, F = spring -
    c v. For the extension (v_0 = 0, so e_{-1} = e_0):
        e_{n+1} = e_n + q (e_n - e_{n-1}) - (2 k dt^2 / m_n) e_n,
        q = 1 - c dt / m_n.
    Characteristic roots of lambda^2 - (1 + q - 2 k dt^2/m_n) lambda + q = 0
    are complex: |lambda| = sqrt(q), angle theta, and the equivalent damping
    ratio zeta = -ln|lambda| / sqrt(ln^2|lambda| + theta^2) ~ 0.16. The
    extension changes sign about every two steps (it rings).

PASS
    updated (a): per-step ratios equal the predicted factor to 1e-6 and the
        extension never changes sign (no value below -1e-12 um);
    updated (b): per-step ratios equal 1 - 2 k_c dt/g to 1e-6 while
        k_c delta > r dt; centre distance never decreases; the pair ends at
        rest with 0 <= gap < 2 r dt^2 / g;
    updated (c): per-step ratios equal 1 - 2 s dt/g to 1e-6; gap never
        negative and never increases;
    base: trajectory equals the recurrence to 1e-9 of e0; the extension
        changes sign; zeta fitted from the engine trajectory (two-term
        linear recurrence, least squares) equals the predicted zeta to 1e-6.

Run:  PYTHONPATH=$PWD python Validation/U_updated/U04_no_bounce/code/run_no_bounce.py --mode updated
"""
from __future__ import annotations

import pathlib
import sys

import numpy as np

HERE = pathlib.Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[2] / "common"))
import valkit as vk  # noqa: E402

MODES = ("updated",)
MODE = vk.current_mode(MODES)
DATA, FIGS = vk.out_dirs(HERE.parent, MODE)

ETA = 0.75
DT_UP = 0.005
R_ROD = 0.4
L0 = 2.2               # spawned cap distance
L_REST = 2.0           # rest length after the first-step shrink
K_SPINE = 200.0
R_BALL = 0.5
K_COLL = 75.0
S_BOND = 50.0
FRICTION_BASE = 5.0
DT_BASE = 0.05
N_UP = 120
N_BASE = 40
TOL = 1e-6


def make(system, mode="updated"):
    doc = vk.load_composite_doc(HERE / "composite.yaml")
    cfg = vk.sim_config(doc)
    spec = cfg["spec"]
    spec["constants"]["INTERNAL_SPRING_CONSTANT"] = K_SPINE
    spec["constants"]["COLLISION_SPRING_CONSTANT"] = K_COLL
    if system == "contact":
        spec["forces"] = [{"type": "collisions"}]
        spec["cells"] = [{"species": "ball", "position": [0.0, 0.0, 0.0]},
                         {"species": "ball", "position": [0.8, 0.0, 0.0]}]
    elif system == "bond":
        spec["forces"] = [{"type": "site_adhesion", "strength": S_BOND, "range": 1.0, "rate": 1.0e6,
                           "sites": 1, "slots": 1, "k0": 0.0, "f0": 1.0, "form_interval": 0.0}]
        spec["cells"] = [{"species": "ball", "position": [0.0, 0.0, 0.0]},
                         {"species": "ball", "position": [1.3, 0.0, 0.0]}]
        cfg["initial_eps_levels"] = [1.0, 1.0]
    if mode == "base":
        vk.set_mode(doc, "base")
        spec["forces"] = [{"type": "friction", "constant": FRICTION_BASE}, {"type": "interactions"}]
        spec["constants"]["TIME_STEP"] = DT_BASE
        doc["state"]["simbiotics"]["interval"] = DT_BASE
    else:
        vk.set_mode(doc, "updated", {"viscosity": ETA, "temperature": 0.0, "rod_drag": "slender_body"})
        spec["constants"]["TIME_STEP"] = DT_UP
        doc["state"]["simbiotics"]["interval"] = DT_UP
    return doc


def by_step(rec, values, n):
    """Values on a full step grid 0..n (NaN where a snapshot was skipped)."""
    out = np.full(n + 1, np.nan)
    for s, v in zip(rec["step"], values):
        if s <= n:
            out[s] = v
    return out


def run_spine(mode):
    """Spine extension e_n = d_n - L_REST at every step (step 0: e = 0.2)."""
    c = vk.build(make("spine", mode))
    w = vk.world_of(c)
    dt = w.dt()
    m0 = c.state["simbiotics"]["instance"]._readout()["agent_masses"][0]
    # one step of negative growth: remove the mass of (L0 - L_REST) of spine
    c_cap = vk.cap_factor(mode)                      # V = pi r^2 (L + c r)
    w.set_growth_rate(-m0 * (L0 - L_REST) / (L0 + c_cap * R_ROD) / dt)
    n = N_UP if mode == "updated" else N_BASE
    rec0 = {"step": [0], "ends": [w.rod_ends()[0]]}
    c.run(dt)
    w.set_growth_rate(0.0)
    m1 = w.masses()[0]
    rest = (m1 / m0) * (L0 + c_cap * R_ROD) - c_cap * R_ROD   # Rod.set_mass: L = m/(rho pi r^2) - c r
    rec = vk.record(c, n * dt, dt, ["agent_ends", "bond_counts"])
    steps = list(rec0["step"]) + list(rec["step"])
    ends = rec0["ends"] + [e[0] for e in rec["agent_ends"]]
    d = np.array([np.linalg.norm(np.subtract(b, a)) for a, b in ends])
    e = by_step({"step": steps}, d - L_REST, n)
    spine_ok = all(b.get("spine", 0.0) == 1.0 for b in rec["bond_counts"])
    return dict(e=e, dt=dt, rest=rest, m_node=m1 / 2, spine_ok=spine_ok)


def run_pair(system):
    c = vk.build(make(system))
    dt = vk.world_of(c).dt()
    rec = vk.record(c, N_UP * dt, dt, ["agent_positions", "bond_counts"])
    P = np.array(rec["agent_positions"])
    d = np.linalg.norm(P[:, 1] - P[:, 0], axis=1)
    sites = by_step(rec, [b.get("site", 0.0) for b in rec["bond_counts"]], N_UP)
    return dict(d=by_step(rec, d, N_UP), sites=sites, dt=dt)


def ratios(x, from_step=0):
    """(n, x_{n+1}/x_n) for consecutive recorded steps n >= from_step."""
    n = np.arange(len(x) - 1)
    ok = ~np.isnan(x[:-1]) & ~np.isnan(x[1:]) & (n >= from_step)
    return n[ok], x[1:][ok] / x[:-1][ok]


def base_prediction(e0, m_n, n):
    q = 1 - FRICTION_BASE * DT_BASE / m_n
    a = 2 * K_SPINE * DT_BASE ** 2 / m_n
    e = np.zeros(n + 1)
    e[0] = e0
    prev = e0
    for i in range(n):
        e[i + 1] = e[i] + q * (e[i] - prev) - a * e[i]
        prev = e[i]
    lam = np.roots([1.0, -(1 + q - a), q])[0]
    return e, q, a, lam


def zeta_of(lam):
    ln_r = np.log(abs(lam))
    th = abs(np.angle(lam))
    return -ln_r / np.sqrt(ln_r ** 2 + th ** 2)


def main():
    print(vk.banner(f"U04 no bounce  [mode {MODE}]"))
    all_ok = True

    def check(ok, text):
        nonlocal all_ok
        all_ok &= bool(ok)
        print(f"   {text}  {vk.verdict(ok)}")

    # (a) spine, updated
    S = run_spine("updated")
    e = S["e"]
    print(f"(a) spine, updated: rest length after the shrink {S['rest']:.12f} um (target {L_REST}), "
          f"e0 = {e[0]:.6f} um")
    n, rat = ratios(e)
    keep = np.abs(e[n]) > 1e-7
    pred = np.array([1 - 2 * K_SPINE * S["dt"] / vk.rod_cap_drag(ETA, R_ROD, L_REST + e[i])[0]
                     for i in n[keep]])
    err_a = np.max(np.abs(rat[keep] - pred))
    print(f"   predicted factor 1 - 2 k dt / g_par: {pred[0]:.6f} (step 0) .. {pred[-1]:.6f} "
          f"(last checked, {keep.sum()} steps)")
    check(err_a < TOL, f"per-step factor error max {err_a:.1e} (< {TOL:g})")
    check(np.nanmin(e) > -1e-12 and S["spine_ok"],
          f"extension never changes sign (min {np.nanmin(e):.2e} um), spine intact")

    # (b) contact
    C = run_pair("contact")
    g_ball = vk.sphere_drag(ETA, R_BALL)
    delta = 2 * R_BALL - C["d"]
    f_b = 1 - 2 * K_COLL * C["dt"] / g_ball
    n, rat = ratios(delta)
    lin = K_COLL * delta[n] > R_BALL * C["dt"]
    err_b = np.max(np.abs(rat[lin] - f_b))
    print(f"(b) contact, updated: overlap {delta[0]:.3f} um, predicted factor {f_b:.6f}, "
          f"linear regime {lin.sum()} steps")
    check(err_b < TOL, f"per-step factor error max {err_b:.1e} (< {TOL:g})")
    dd = np.diff(C["d"][~np.isnan(C["d"])])
    gap_end = -delta[~np.isnan(delta)][-1]
    lim = 2 * R_BALL * C["dt"] ** 2 / g_ball
    check(dd.min() >= -1e-15 and 0 <= gap_end < lim and abs(dd[-10:]).max() == 0.0,
          f"no rebound: distance never decreases (min step {dd.min():+.1e}), ends at rest "
          f"with gap {gap_end:.2e} um (< {lim:.2e})")

    # (c) site_adhesion bond
    B = run_pair("bond")
    gap = B["d"] - 2 * R_BALL
    f_c = 1 - 2 * S_BOND * 1.0 * B["dt"] / g_ball
    formed = int(np.nanargmax(B["sites"] > 0))
    n, rat = ratios(gap, from_step=formed)
    err_c = np.max(np.abs(rat - f_c))
    print(f"(c) site bond, updated: gap {gap[0]:.3f} um, bond formed at step {formed}, "
          f"predicted factor {f_c:.6f}")
    check(err_c < TOL, f"per-step factor error max {err_c:.1e} (< {TOL:g})")
    gg = gap[~np.isnan(gap)]
    check(gg.min() > 0 and np.diff(gg).max() <= 0 and np.nanmin(B["sites"][formed:]) == 1,
          f"gap never negative (min {gg.min():.2e} um) and never grows; bond kept")

    # base: the same spine with the user's parameters
    Bs = run_spine("base")
    eb = Bs["e"]
    m_n = np.pi * R_ROD ** 2 * (R_ROD + L_REST) / 2
    e_pred, q, a, lam = base_prediction(eb[0], m_n, N_BASE)
    zeta_p = zeta_of(lam)
    ok_idx = ~np.isnan(eb)
    err_base = np.max(np.abs(eb[ok_idx] - e_pred[ok_idx])) / eb[0]
    print(f"(base) spine, base mode: m_node = {m_n:.5f} (engine {Bs['m_node']:.5f}), "
          f"q = 1 - c dt/m = {q:.4f}, 2 k dt^2/m = {a:.4f}")
    print(f"   roots |lambda| = {abs(lam):.4f}, angle {np.degrees(abs(np.angle(lam))):.1f} deg "
          f"per step: predicted damping ratio zeta = {zeta_p:.4f}")
    check(err_base < 1e-9 and abs(m_n - Bs["m_node"]) < 1e-12,
          f"trajectory equals the base recurrence (max error {err_base:.1e} of e0)")
    flips = int(np.sum(np.sign(eb[ok_idx][1:]) != np.sign(eb[ok_idx][:-1])))
    check(np.nanmin(eb) < 0, f"base extension changes sign ({flips} sign changes in {N_BASE} "
          f"steps, min {np.nanmin(eb):+.4f} um): it rings")
    # zeta from the engine trajectory: least-squares e_{n+1} = A e_n + B e_{n-1}
    i = np.arange(1, N_BASE)
    use = ok_idx[i - 1] & ok_idx[i] & ok_idx[i + 1] & (np.abs(eb[i]) > 1e-6 * eb[0])
    M = np.vstack([eb[i][use], eb[i - 1][use]]).T
    A_, B_ = np.linalg.lstsq(M, eb[i + 1][use], rcond=None)[0]
    zeta_m = zeta_of(np.roots([1.0, -A_, -B_])[0])
    check(abs(zeta_m - zeta_p) < TOL and 0.1 < zeta_m < 0.25,
          f"fitted damping ratio {zeta_m:.6f} (predicted {zeta_p:.6f}, about 0.16)")

    rows = []
    for k in range(N_UP + 1):
        rows.append(("spine_updated", k, k * DT_UP, e[k], ""))
        rows.append(("contact_updated", k, k * DT_UP, delta[k], ""))
        rows.append(("bond_updated", k, k * DT_UP, gap[k], ""))
    for k in range(N_BASE + 1):
        rows.append(("spine_base", k, k * DT_BASE, eb[k], e_pred[k]))
    vk.write_csv(DATA / "no_bounce_trajectories.csv",
                 ["system", "step", "t_s", "displacement_um", "base_recurrence_um"], rows)
    vk.write_csv(DATA / "no_bounce_summary.csv",
                 ["system", "predicted_factor_or_zeta", "max_error"],
                 [("spine_updated_factor_step0", pred[0], err_a),
                  ("contact_updated_factor", f_b, err_b),
                  ("bond_updated_factor", f_c, err_c),
                  ("spine_base_zeta", zeta_p, abs(zeta_m - zeta_p)),
                  ("spine_base_trajectory", np.nan, err_base)])

    plt = vk.plt
    fig, (ax1, ax2) = plt.subplots(1, 2, figsize=(10, 4.0))
    tb = np.arange(N_BASE + 1) * DT_BASE
    tu = np.arange(N_UP + 1) * DT_UP
    ax1.axhline(0, color="0.6", lw=0.8)
    ax1.plot(tb, e_pred / eb[0], "-", color=vk.COLORS[1], lw=1.0)
    ax1.plot(tb, eb / eb[0], "o", ms=4, mfc="none", color=vk.COLORS[1],
             label=f"base: friction 5, dt {DT_BASE} ($\\zeta$ = {zeta_p:.2f})")
    ax1.plot(tu, e / e[0], "-", color=vk.COLORS[0],
             label=f"updated: $\\eta$ = {ETA}, dt {DT_UP}")
    ax1.set_xlim(0, 1.5)
    ax1.set_xlabel("time (s)")
    ax1.set_ylabel("spine extension e / e$_0$")
    ax1.set_title("(a) stretched spine, k = 200: base rings")
    ax1.legend(frameon=False, fontsize=9)
    for j, (name, x, f) in enumerate((("spine", e, pred[0]), ("contact overlap", delta, f_b),
                                      ("bond gap", gap, f_c))):
        col = vk.COLORS[j]
        k = np.arange(len(x))
        ax2.plot(k, x / x[0], "o", ms=3, mfc="none", color=col, label=f"{name} (engine)")
        start = formed if name == "bond gap" else 0
        ax2.plot(k[start:], f ** (k[start:] - start) * (x[start] / x[0]), "-", color=col, lw=1.0)
    ax2.set_yscale("log")
    ax2.set_ylim(1e-6, 2)
    ax2.set_xlabel("step")
    ax2.set_ylabel("displacement / initial")
    ax2.set_title("(b) updated, T = 0: geometric decay (lines)")
    ax2.legend(frameon=False, fontsize=9)
    fig.tight_layout()
    vk.save(fig, FIGS / "no_bounce.svg")
    print(f"\nOVERALL: {vk.verdict(all_ok)}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
