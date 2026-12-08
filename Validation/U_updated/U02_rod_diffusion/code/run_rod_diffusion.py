"""U02 - Rod diffusion: translation along and across the axis, and rotation.

GOAL
    Check that a free rod in the updated (overdamped) dynamics translates
    with the slender-body drags along and across its axis, and that its axis
    turns with the rotational diffusion coefficient that the two-node rod
    implies. Report how far that two-node rotation is from the slender-body
    rotational drag of a continuous rod.

MODES = updated only (the base model has no viscosity or temperature).
    Outputs in data/updated/, figures/updated/.

SYSTEM (composite.yaml, then swept here)
    1000 independent rods (radius r = 0.4 um, equal caps), random positions in
    the central 120 um of a 400 um box with inactive walls, random
    orientations (uniform on the sphere). Forces: interactions only (the
    spine). Water eta = 1e-3 pN s/um^2, T = 298.15 K, rod_drag slender_body.
    Aspect ratio p = L / (2 r) in {2, 3.5, 6}, L = spine + 2 r, so the spine
    (cap-to-cap distance) l = 0.8, 2.0, 4.0 um.
    Per p, the spine stiffness k = kT / (0.015 l)^2 keeps the thermal spine
    length spread at 1.5 % of l, and TIME_STEP = 0.1 g_par / k keeps the
    axial relaxation factor 1 - 2 k dt / g_par = 0.8 (stable, as the engine
    requires dt < g_min / k). Run 0.8 / D_r, 200 frames.

PREDICTION
    Per-node drags (vk.rod_cap_drag, written out independently of the
    engine): g_par, g_perp, half of the rod's slender-body drags.
    Translation. Each end node gets, each step, Gaussian noise of variance
    2 kT dt / g_par along u and 2 kT dt / g_perp across it, and the spine
    force is equal and opposite on the two nodes with the same mobility, so
    it cancels on the centre c = (x0 + x1)/2. The centre therefore moves by
    the mean of two independent noises: variance kT dt / g_par along u, i.e.
        D_par = kT / (2 g_par),   D_perp = kT / (2 g_perp)
    (the rod's total drags are 2 g_par and 2 g_perp).
    Rotation (two-node rod). Across the axis, each node moves by an
    independent Gaussian of variance 2 kT dt / g_perp per perpendicular
    direction (spine forces act only along u). The axis turns by
    dtheta = (dx1_perp - dx0_perp) / l, variance 4 kT dt / (g_perp l^2) per
    perpendicular direction. For rotational diffusion <dtheta^2> = 2 D_r dt,
    so
        D_r = 2 kT / (g_perp l^2) = kT / (2 g_perp (l/2)^2),
    i.e. two point drags g_perp at lever arm l/2, rotational drag
    2 g_perp (l/2)^2. In 3D the axis autocorrelation is
        <u(t) . u(0)> = exp(-2 D_r t).
    Slender-body rod (reported only): D_r,sb = 3 kT (ln p + delta_r) /
    (pi eta L^3), delta_r = -0.662 + 0.917/p - 0.050/p^2. A two-node rod has
    no drag along its body between the caps and uses l, not L, as its length,
    so it rotates faster than a real rod, most at small p. That gap is a
    known limit of the two-node model, not an engine error.

MEASUREMENT
    Centre and axis of each rod from the two cap positions at every frame.
    D_par, D_perp from one-frame lags (D_r tau = 0.004): centre displacement
    projected on the mid-lag axis (u0 + u1, normalised; this removes the
    first-order mixing of D_par into D_perp as the rod turns), <dc_par^2>/(2 tau) and
    <|dc_perp|^2>/(4 tau), averaged over origins per rod; mean and s.e. over
    the 1000 rods. D_r: C(t) = <u(t0+t).u(t0)> over rods and origins,
    lags up to half the run; -ln C = 2 D_r t fitted through the origin. The
    s.e. of D_r is the spread of the same fit over 20 groups of 50 rods.

PASS
    D_par, D_perp and D_r each within 3 s.e. of the predictions above, for
    every p; all spines intact. The slender-body D_r ratio is reported only.

Run:  PYTHONPATH=$PWD python Validation/U_updated/U02_rod_diffusion/code/run_rod_diffusion.py --mode updated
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

ETA = 1.0e-3
T = 298.15
KT = vk.kT(T)
R = 0.4
ASPECTS = (2.0, 3.5, 6.0)
N_RODS = 1000
SPREAD = 0.015         # thermal spine length spread / l
AXIAL = 0.1            # k dt / g_par
RUN_DR = 0.8           # run length x D_r
N_FRAMES = 200
N_GROUPS = 20


def predictions(p):
    L = 2 * R * p
    l = L - 2 * R
    g_par, g_perp = vk.rod_cap_drag(ETA, R, l)
    dr_two = KT / (2 * g_perp * (l / 2) ** 2)
    delta_r = -0.662 + 0.917 / p - 0.050 / p ** 2
    dr_sb = 3 * KT * (np.log(p) + delta_r) / (np.pi * ETA * L ** 3)
    return dict(L=L, l=l, g_par=g_par, g_perp=g_perp, D_par=KT / (2 * g_par),
                D_perp=KT / (2 * g_perp), D_r=dr_two, D_r_sb=dr_sb)


def run(p, seed):
    P = predictions(p)
    k = KT / (SPREAD * P["l"]) ** 2
    dt = AXIAL * P["g_par"] / k
    t_end = RUN_DR / P["D_r"]
    per = max(1, int(round(t_end / N_FRAMES / dt)))
    every = per * dt
    doc = vk.load_composite_doc(HERE / "composite.yaml")
    vk.set_mode(doc, MODE, {"viscosity": ETA, "temperature": T, "rod_drag": "slender_body"})
    spec = vk.sim_config(doc)["spec"]
    spec["constants"]["TIME_STEP"] = dt
    spec["constants"]["INTERNAL_SPRING_CONSTANT"] = k
    spec["species"][0]["morphology"]["length"] = P["l"]
    rng = np.random.default_rng(seed)
    u = rng.normal(size=(N_RODS, 3))
    u /= np.linalg.norm(u, axis=1)[:, None]
    spec["cells"] = [{"species": "rod", "position": [float(v) for v in rng.uniform(-60, 60, 3)],
                      "orientation": [float(v) for v in x]} for x in u]
    spec["seed"] = seed
    doc["state"]["simbiotics"]["interval"] = every
    c = vk.build(doc)
    rec = vk.record(c, N_FRAMES * every - 0.5 * dt, every, ["agent_ids", "agent_ends", "bond_counts"])
    assert all(ids == rec["agent_ids"][0] for ids in rec["agent_ids"]), "a rod was lost"
    steps = rec["step"]
    E = np.array(rec["agent_ends"])                    # (frames, rods, 2, 3)
    spines = min(b.get("spine", 0.0) for b in rec["bond_counts"])
    return P, k, dt, steps, E, spines


def analyse(P, dt, steps, E):
    centre = E.mean(axis=2)
    axis = E[:, :, 1] - E[:, :, 0]
    length = np.linalg.norm(axis, axis=2)
    u = axis / length[..., None]
    # translation, one-frame lags (skip any frame pair that is not one interval)
    gaps = np.diff(steps)
    tau = gaps * dt
    dc = np.diff(centre, axis=0)                        # (frames-1, rods, 3)
    um = u[:-1] + u[1:]                                 # mid-lag axis: removes the
    um /= np.linalg.norm(um, axis=2)[..., None]         # first-order rotation mixing
    par = np.einsum("frk,frk->fr", dc, um)
    perp2 = (dc ** 2).sum(axis=2) - par ** 2
    dpar_rod = (par ** 2 / (2 * tau[:, None])).mean(axis=0)
    dperp_rod = (perp2 / (4 * tau[:, None])).mean(axis=0)
    sem = lambda x: x.std(ddof=1) / np.sqrt(len(x))     # noqa: E731
    # rotation: axis autocorrelation on the frame grid (frames are evenly spaced)
    assert np.all(gaps == gaps[0]), "uneven frames"
    n_lag = (len(steps) - 1) // 2
    lags = np.arange(1, n_lag + 1)
    t_lag = lags * gaps[0] * dt
    corr = np.array([np.einsum("frk,frk->fr", u[m:], u[:-m]).mean(axis=0) for m in lags])  # (lags, rods)

    def fit_dr(cm):
        y = -np.log(cm)
        return float((t_lag @ y) / (t_lag @ t_lag)) / 2

    C = corr.mean(axis=1)
    dr = fit_dr(C)
    groups = np.array_split(np.arange(corr.shape[1]), N_GROUPS)
    dr_g = np.array([fit_dr(corr[:, g].mean(axis=1)) for g in groups])
    return dict(D_par=dpar_rod.mean(), D_par_se=sem(dpar_rod),
                D_perp=dperp_rod.mean(), D_perp_se=sem(dperp_rod),
                D_r=dr, D_r_se=dr_g.std(ddof=1) / np.sqrt(N_GROUPS),
                t_lag=t_lag, C=C, len_mean=length.mean(), len_sd=length.std())


def main():
    print(vk.banner(f"U02 rod diffusion  [mode {MODE}]"))
    all_ok = True
    rows, curves = [], []
    for j, p in enumerate(ASPECTS):
        P, k, dt, steps, E, spines = run(p, seed=1 + j)
        A = analyse(P, dt, steps, E)
        print(f"p = {p}: L = {P['L']:.2f} um, spine l = {P['l']:.2f} um, per-node g_par = "
              f"{P['g_par']:.4e}, g_perp = {P['g_perp']:.4e} pN s/um; k = {k:.3f}, dt = {dt:.3e} s, "
              f"spine length {A['len_mean']:.4f} +- {A['len_sd']:.4f} (sd)")
        ok_sp = spines == float(N_RODS)
        all_ok &= ok_sp
        print(f"   all {N_RODS} spines intact: {vk.verdict(ok_sp)}")
        for name in ("D_par", "D_perp", "D_r"):
            z = (A[name] - P[name]) / A[name + "_se"]
            ok = abs(z) < 3
            all_ok &= ok
            print(f"   {name:<6} = {A[name]:.5f} +- {A[name + '_se']:.5f}  pred {P[name]:.5f}  "
                  f"z = {z:+.2f}  {vk.verdict(ok)}")
        ratio = A["D_r"] / P["D_r_sb"]
        print(f"   slender-body D_r = {P['D_r_sb']:.5f} 1/s; two-node / slender-body = "
              f"{P['D_r'] / P['D_r_sb']:.3f} (predicted), {ratio:.3f} (measured)  [reported only]")
        rows.append((p, P["L"], P["l"], P["g_par"], P["g_perp"], k, dt,
                     P["D_par"], A["D_par"], A["D_par_se"], P["D_perp"], A["D_perp"], A["D_perp_se"],
                     P["D_r"], A["D_r"], A["D_r_se"], P["D_r_sb"], A["len_mean"], A["len_sd"]))
        curves.append((p, A["t_lag"], A["C"], P["D_r"], P["D_r_sb"]))
    vk.write_csv(DATA / "rod_diffusion_summary.csv",
                 ["p", "L_um", "spine_um", "g_par_node", "g_perp_node", "k_spine", "dt_s",
                  "D_par_pred", "D_par", "D_par_se", "D_perp_pred", "D_perp", "D_perp_se",
                  "D_r_two_node_pred", "D_r", "D_r_se", "D_r_slender_body", "spine_mean", "spine_sd"],
                 rows)
    vk.write_csv(DATA / "rod_axis_correlation.csv", ["p", "t_s", "D_r_pred_t", "C_measured"],
                 [(p, t, t * dr, c) for p, tl, C, dr, _ in curves for t, c in zip(tl, C)])

    plt = vk.plt
    fig, (ax1, ax2) = plt.subplots(1, 2, figsize=(10, 4.0))
    x = np.arange(len(ASPECTS))
    for off, name, col, lab in ((-0.12, "D_par", vk.COLORS[0], "D$_\\parallel$"),
                                (0.12, "D_perp", vk.COLORS[1], "D$_\\perp$")):
        i_pred = 7 if name == "D_par" else 10
        pred = [r[i_pred] for r in rows]
        meas = [r[i_pred + 1] for r in rows]
        se = [r[i_pred + 2] for r in rows]
        ax1.plot(x + off, pred, "_", ms=18, mew=2, color=col, label=f"{lab} = kT/(2 g)")
        ax1.errorbar(x + off, meas, yerr=3 * np.array(se), fmt="o", mfc="none", color=col,
                     label=f"{lab} engine (3 s.e.)")
    ax1.set_xticks(x, [f"p = {p:g}" for p in ASPECTS])
    ax1.set_ylabel("D of the rod centre ($\\mu$m$^2$/s)")
    ax1.set_title("(a) translation in the rod frame")
    ax1.legend(frameon=False, fontsize=9)
    for j, (p, tl, C, dr, drsb) in enumerate(curves):
        col = vk.COLORS[j]
        s = dr * tl
        ax2.plot(s, C, "o", ms=3, mfc="none", color=col, label=f"p = {p:g} engine")
        ax2.plot(s, np.exp(-2 * s), "-", color=col, lw=1.0)
        ax2.plot(s, np.exp(-2 * drsb * tl), "--", color=col, lw=1.0)
    ax2.set_yscale("log")
    ax2.set_xlabel("D$_r$ t   (D$_r$ = two-node prediction)")
    ax2.set_ylabel("<u(t) . u(0)>")
    ax2.set_title("(b) axis: exp(-2D$_r$t) (solid), slender body (dashed)")
    ax2.legend(frameon=False, fontsize=9)
    fig.tight_layout()
    vk.save(fig, FIGS / "rod_diffusion.svg")
    print(f"\nOVERALL: {vk.verdict(all_ok)}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
