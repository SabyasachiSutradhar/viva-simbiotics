"""U03 - Sedimentation equilibrium: a barometric height profile above a floor.

GOAL
    Check that buoyant weight and thermal noise in the updated dynamics
    together give the Boltzmann (barometric) height distribution of
    non-interacting spheres resting above a solid floor, with the
    sedimentation length l = kT / (delta_rho V g).

MODES = updated only (the base model has no temperature or buoyancy).
    Outputs in data/updated/, figures/updated/.

SYSTEM (composite.yaml, then swept here)
    2000 non-interacting spheres, r = 1 um (V = 4.19 um^3), x and z periodic
    (100 um), solid floor at y_min and a solid ceiling 15 l above it. No
    forces; dynamics: water eta = 1e-3 pN s/um^2, T = 298.15 K, g = 9.81,
    delta_rho in {25, 50} kg/m^3, i.e. l = 4.01 um and 2.00 um (a few um).
    Every cell starts at the same height z0 = 2 l (random x, z), twice the
    equilibrium mean, so the approach to equilibrium is visible.
    TIME_STEP chosen so the per-step noise sqrt(2 D dt) = 0.05 l.
    Equilibrate 12 l^2/D, then sample every 0.25 l^2/D for 12 l^2/D.

PREDICTION
    Height of the centre above floor contact: z = y - (y_min + r). In the
    bulk a cell drifts down at v = F/gamma, F = delta_rho V g 1e-6 pN, and
    diffuses with D = kT/gamma, gamma = 6 pi eta r. The stationary
    Smoluchowski density is p(z) = exp(-z/l)/l with l = D/v = kT/F. The same
    holds exactly for the engine's discrete Euler chain in the bulk: an
    exponential exp(-z/l') is stationary under z -> z - v dt + N(0, 2 D dt)
    iff E[exp(xi/l')] = 1, i.e. -v dt/l' + D dt/l'^2 = 0, l' = D/v = l.
    The solid floor clamps a node to contact, which perturbs the density only
    within a few noise steps (0.05 l) of the floor; the fit therefore uses
    heights above z_c = 0.5 l only, where the exponential is memoryless:
    E[z - z_c | z > z_c] = l.
    Equilibration time: the slowest relaxation of the barometric problem is
    the edge of the continuous spectrum of the Smoluchowski operator, rate
    v^2/(4D) = D/(4 l^2), so deviations decay on 4 l^2/D (times an
    algebraic factor). 12 l^2/D before sampling is three such times; the
    mean height trace (figure, a) is flat well before the sampling window.

MEASUREMENT
    l_hat = mean of (z - z_c) over all samples with z > z_c in the sampling
    window. Cells are independent, so the s.e. is the spread of l_hat over 40
    groups of 50 cells / sqrt(40). Equilibrium check: the mean height of the
    first and second halves of the window agree within 3 s.e. (group spread).
    A log-histogram fit is also reported (not a pass criterion).

PASS
    For each delta_rho: |l_hat - l| < 3 s.e.; the two half-window mean
    heights agree within 3 s.e.

Run:  PYTHONPATH=$PWD python Validation/U_updated/U03_sedimentation/code/run_sedimentation.py --mode updated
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
G = 9.81
R = 1.0
DRHOS = (25.0, 50.0)
N_CELLS = 2000
N_GROUPS = 40
SIGMA = 0.05           # per-step noise / l
EQUIL = 12.0           # x l^2/D
SAMPLE = 12.0          # x l^2/D
FRAME = 0.25           # x l^2/D
Z_CUT = 0.5            # x l
HEIGHT = 15.0          # ceiling height above the floor, x l


def sed_length(drho):
    V = vk.sphere_volume(R)
    return vk.kT(T) / (drho * V * G * 1e-6)


def run(drho, seed):
    l = sed_length(drho)
    D = vk.kT(T) / vk.sphere_drag(ETA, R)
    dt = (SIGMA * l) ** 2 / (2 * D)
    tl = l * l / D
    per = int(round(FRAME * tl / dt))
    every = per * dt
    n_frames = int(round((EQUIL + SAMPLE) / FRAME))
    H = HEIGHT * l + 2 * R
    y_min = -H / 2
    doc = vk.load_composite_doc(HERE / "composite.yaml")
    vk.set_mode(doc, MODE, {"viscosity": ETA, "temperature": T, "delta_rho": drho, "g": G})
    spec = vk.sim_config(doc)["spec"]
    spec["domain"]["size"][1] = H
    spec["constants"]["TIME_STEP"] = dt
    rng = np.random.default_rng(seed)
    y0 = y_min + R + 2 * l
    spec["cells"] = [{"species": "ball", "position": [float(x), y0, float(z)]}
                     for x, z in rng.uniform(-50, 50, (N_CELLS, 2))]
    spec["seed"] = seed
    doc["state"]["simbiotics"]["interval"] = every
    c = vk.build(doc)
    rec = vk.record(c, n_frames * every - 0.5 * dt, every, ["agent_ids", "agent_positions"])
    assert all(ids == rec["agent_ids"][0] for ids in rec["agent_ids"]), "a cell was lost"
    Y = np.array(rec["agent_positions"])[:, :, 1]
    z = Y - (y_min + R)
    t = rec["time"]
    return dict(l=l, D=D, dt=dt, tl=tl, t=t, z=z)


def analyse(S):
    l, tl, t, z = S["l"], S["tl"], S["t"], S["z"]
    win = t > EQUIL * tl - 1e-9
    zw = z[win]                                          # (frames, cells)
    zc = Z_CUT * l
    groups = np.array_split(np.arange(zw.shape[1]), N_GROUPS)

    def lhat(a):
        a = a[a > zc]
        return (a - zc).mean()

    l_all = lhat(zw.ravel())
    l_g = np.array([lhat(zw[:, g].ravel()) for g in groups])
    l_se = l_g.std(ddof=1) / np.sqrt(N_GROUPS)
    half = zw.shape[0] // 2
    m1 = np.array([zw[:half, g].mean() for g in groups])
    m2 = np.array([zw[half:, g].mean() for g in groups])
    dm = m2 - m1
    dm_se = dm.std(ddof=1) / np.sqrt(N_GROUPS)
    # histogram fit (reported only): Poisson-weighted line through log counts
    edges = np.linspace(0, 6 * l, 49)
    cnt, _ = np.histogram(zw.ravel(), edges)
    mid = 0.5 * (edges[1:] + edges[:-1])
    dens = cnt / (cnt.sum() * np.diff(edges))
    use = (mid > zc) & (cnt > 20)
    b = np.polyfit(mid[use], np.log(cnt[use]), 1, w=np.sqrt(cnt[use]))[0]
    return dict(l_hat=l_all, l_se=l_se, dm=dm.mean(), dm_se=dm_se,
                mean_t=z.mean(axis=1), mid=mid, dens=dens, l_hist=-1 / b,
                frac_floor=(zw < 1e-12).mean())


def main():
    print(vk.banner(f"U03 sedimentation  [mode {MODE}]"))
    all_ok = True
    rows, res = [], []
    for j, drho in enumerate(DRHOS):
        S = run(drho, seed=1 + j)
        A = analyse(S)
        l = S["l"]
        z = (A["l_hat"] - l) / A["l_se"]
        ok = abs(z) < 3
        ok_eq = abs(A["dm"]) < 3 * A["dm_se"]
        all_ok &= ok and ok_eq
        print(f"delta_rho = {drho} kg/m^3: l = {l:.4f} um, D = {S['D']:.4f} um^2/s, "
              f"l^2/D = {S['tl']:.1f} s, dt = {S['dt']:.4f} s, run {S['t'][-1]:.0f} s")
        print(f"   l_hat (z > {Z_CUT} l) = {A['l_hat']:.4f} +- {A['l_se']:.4f}  pred {l:.4f}  "
              f"z = {z:+.2f}  {vk.verdict(ok)}")
        print(f"   equilibrium: mean height 2nd - 1st half of window = {A['dm']:+.4f} +- "
              f"{A['dm_se']:.4f} um  {vk.verdict(ok_eq)}")
        print(f"   [reported] histogram fit l = {A['l_hist']:.4f}; fraction of samples at the "
              f"floor contact {A['frac_floor']:.4f}")
        rows.append((drho, l, S["D"], S["tl"], S["dt"], A["l_hat"], A["l_se"], z, A["l_hist"],
                     A["dm"], A["dm_se"], vk.verdict(ok and ok_eq)))
        res.append((drho, S, A))
    vk.write_csv(DATA / "sedimentation_summary.csv",
                 ["delta_rho_kg_m3", "l_pred_um", "D_um2_s", "l2_over_D_s", "dt_s", "l_fit_um",
                  "l_fit_se", "z", "l_hist_fit_um", "half_window_mean_diff", "half_window_se",
                  "verdict"], rows)
    vk.write_csv(DATA / "sedimentation_profile.csv", ["delta_rho", "z_um", "density_per_um", "pred"],
                 [(d, m, p, np.exp(-m / S["l"]) / S["l"]) for d, S, A in res
                  for m, p in zip(A["mid"], A["dens"])])
    vk.write_csv(DATA / "sedimentation_mean_height.csv", ["delta_rho", "t_s", "mean_z_um"],
                 [(d, t, m) for d, S, A in res for t, m in zip(S["t"], A["mean_t"])])

    plt = vk.plt
    fig, (ax1, ax2) = plt.subplots(1, 2, figsize=(10, 4.0))
    for j, (d, S, A) in enumerate(res):
        col = vk.COLORS[j]
        ax1.plot(S["t"] / S["tl"], A["mean_t"] / S["l"], "-", color=col,
                 label=f"$\\Delta\\rho$ = {d:g} (l = {S['l']:.2f} $\\mu$m)")
        ax2.plot(A["mid"] / S["l"], A["dens"] * S["l"], "o", ms=3.5, mfc="none", color=col,
                 label=f"$\\Delta\\rho$ = {d:g}: engine")
    ax1.axhline(1.0, color="k", lw=0.8, ls="--", label="equilibrium <z> = l")
    ax1.axvspan(EQUIL, EQUIL + SAMPLE, color="0.9", zorder=0)
    ax1.set_xlabel("t D / l$^2$")
    ax1.set_ylabel("mean height <z> / l")
    ax1.set_title("(a) approach to equilibrium (grey: sampled)")
    ax1.legend(frameon=False, fontsize=9)
    s = np.linspace(0, 6, 100)
    ax2.plot(s, np.exp(-s), "-", color="k", lw=1.0, label="exp(-z/l)")
    ax2.axvline(Z_CUT, color="0.6", lw=0.8, ls=":")
    ax2.set_yscale("log")
    ax2.set_xlabel("height above floor contact z / l")
    ax2.set_ylabel("density x l")
    ax2.set_title("(b) equilibrium height profile")
    ax2.legend(frameon=False, fontsize=9)
    fig.tight_layout()
    vk.save(fig, FIGS / "sedimentation.svg")
    print(f"\nOVERALL: {vk.verdict(all_ok)}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
