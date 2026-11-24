#!/usr/bin/env python3
"""
VALIDATION 5b - CHEMOTAXIS: SINGLE-CELL TRACKING, UNIFORM vs GRADIENT
=====================================================================

GOAL
----
Show directly that a chemotactic cell climbs a concentration gradient, by
tracking ONE bacterium at a time and comparing the ensemble of its
trajectories against the ensemble obtained with no gradient at all.

The uniform-attractant case is the control. It is the essential half of the
experiment: a cell performing run-and-tumble wanders a long way on its own, so
without the control there is no way to tell directed migration from a random
walk that happened to go upward.

    condition 1  UNIFORM     C(z) = C_mid everywhere
    condition 2  GRADIENT    C(z) rises linearly from the bottom of the box to
                             the top (low at the bottom, high at the top)

MODEL AND METHOD
----------------
Geometry    one sphere, radius 0.5 um, mass m = (4/3) pi r^3, in a 200 um cube
            with solid walls. z is the vertical axis.
Drag        `friction`, c = 20, so the run speed is v_run = run_force/c = 1 um/s.
Forces      friction only; no Brownian force and no collisions (there is a
            single cell), so the ONLY source of motion is the chemotaxis
            behaviour itself.
Field       one chemical with diffusion 0 and a `static` solver, written once
            before the run, so the gradient is exactly the imposed one and
            cannot relax or be depleted by the cell.
Sensing     `interpolated: true`. This is essential: with the port's default
            `interpolated: false` the cell reads the raw voxel value, which is
            constant across a voxel, so it senses no change and does not
            chemotax at all (see the main write-up).

Each replicate is an INDEPENDENT world with its own RNG seed and exactly one
cell, released at the bottom of the box (z = -80 um). N_SEEDS replicates per
condition give the ensemble. Because the cell is alone, replicates are
statistically independent by construction.

WHAT IS MEASURED
----------------
    <z>(t)          ensemble mean height, with the standard error of the mean
    z_i(t)          every individual trajectory, kept for the figure and csv
    net displacement and climb speed, uniform vs gradient
    the fraction of replicates that finish in the upper half of the box

PREDICTIONS
-----------
Uniform:  no preferred direction, so <z>(t) - z_0 stays at zero within the
          standard error, while individual trajectories still wander widely
          (the run-and-tumble random walk of experiment A, which spreads as
          sqrt(6 D_eff t) with D_eff = f_run v_run^2 / (3 p_end_run)).
Gradient: <z>(t) climbs approximately linearly at the drift speed, until the
          ensemble piles up against the top wall.

The quantitative drift speed is not predicted in closed form; the comparison
against the uniform control is the test, and the main write-up covers the
mechanism (the tumble-rate asymmetry and `p_tumble_pivot`).

OUTPUT
------
data/       F_trajectories_<condition>.csv   (one column per replicate)
            F_ensemble.csv                   (mean +/- sem for both conditions)
            F_summary.csv
figures/    fig3_gradient_vs_uniform.svg     (editable svg + png)
animations/ anim_uniform.mp4 / .gif, anim_gradient.mp4 / .gif,
            anim_side_by_side.mp4 / .gif
"""

from __future__ import annotations

import pathlib
import sys

import numpy as np

HERE = pathlib.Path(__file__).resolve().parent
ROOT = HERE.parent.parent
sys.path.insert(0, str(ROOT / "common"))
sys.path.insert(0, str(ROOT.parent))

import matplotlib.pyplot as plt                                 # noqa: E402
from matplotlib import animation                                # noqa: E402
import valkit as vk                                             # noqa: E402
from viva_simbiotics.schema import load_world                   # noqa: E402

DATA = ROOT / "05_motility_chemotaxis" / "data"
FIGS = ROOT / "05_motility_chemotaxis" / "figures"
ANIM = ROOT / "05_motility_chemotaxis" / "animations"
for d in (DATA, FIGS, ANIM):
    d.mkdir(parents=True, exist_ok=True)

# ----------------------------------------------------------------- parameters
BOX = 100.0
RADIUS = 0.5
C_DRAG = 20.0
RUN_FORCE = 20.0                  # -> v_run = 1.0 um/s
V_RUN = RUN_FORCE / C_DRAG
DT = 0.005
DEPTH = 5                         # 2^5 = 32 voxels per axis -> h = 3.125 um
RES = 2 ** DEPTH
H = BOX / RES

P_ASC, P_DESC = 10.0, 85.0        # the asymmetry that produces the drift

Z_START = -40.0                   # released near the bottom
N_SEEDS = 60
T_END = 300.0
SAMPLE = 1.0

C_LOW, C_HIGH = 0.1, 2.0          # gradient endpoints
C_MID = 0.5 * (C_LOW + C_HIGH)    # the uniform control sits in the middle
SLOPE = (C_HIGH - C_LOW) / BOX    # per micrometre, +z

CONDITIONS = ("uniform", "gradient")


def spec(seed):
    return {
        "domain": {"size": [BOX, BOX, BOX]},
        "boundaries": {"x": "solid", "y": "solid", "z": "solid"},
        "constants": {"TIME_STEP": DT},
        "chemicals": [{"name": "A", "diffusion": 0.0, "degradation": 0.0}],
        "diffusion": {"type": "static", "depth": DEPTH},
        "initial_chemicals": [{"chemical": "A", "concentration": C_MID}],
        "forces": [{"type": "friction", "constant": C_DRAG}],
        "species": [{
            "name": "cell",
            "morphology": {"type": "sphere", "diameter": 2 * RADIUS},
            "behaviours": [{
                "type": "chemotaxis", "chemical_id": "A",
                "run_force": RUN_FORCE,
                "p_tumble_if_ascending": P_ASC,
                "p_tumble_if_descending": P_DESC,
                "interpolated": True,
            }],
        }],
        "populations": [],
        "seed": seed,
    }


def concentration_at_z(z, condition):
    """The imposed profile. z is measured from the centre of the box."""
    if condition == "uniform":
        return C_MID
    return max(C_LOW + SLOPE * (z + BOX / 2.0), 1e-6)


def _field_values(condition):
    """The imposed profile as a flat voxel array, x varying fastest.

    Built once per condition and reused for every replicate."""
    centres = -BOX / 2 + (np.arange(RES) + 0.5) * H
    col = np.array([concentration_at_z(z, condition) for z in centres])
    # the profile depends on z only, so broadcast it across x and y
    arr = np.repeat(col, RES * RES).reshape(RES, RES, RES)   # [k, j, i]
    return arr.ravel().tolist()


_FIELD_CACHE = {}


def impose_field(w, condition):
    """Install the static profile in one call.

    `set_concentration_field` writes the whole grid at once; doing it voxel by
    voxel through `set_extracellular_concentration` costs one Python->Rust call
    per voxel (32768 here) and dominated the runtime before."""
    vals = _FIELD_CACHE.setdefault(condition, _field_values(condition))
    w.set_concentration_field("A", vals)


def track_one(seed, condition):
    """One independent world, one cell, released at the bottom."""
    w = load_world(spec(seed))
    impose_field(w, condition)
    w.spawn_at("cell", (0.0, 0.0, Z_START))
    n = int(round(T_END / SAMPLE))
    xyz = np.empty((n + 1, 3))
    xyz[0] = w.positions()[0]
    for k in range(n):
        w.run_until(w.time() + SAMPLE)
        xyz[k + 1] = w.positions()[0]
    return xyz


def run_condition(condition):
    print(f"    {condition:9s}: ", end="", flush=True)
    traj = []
    for s in range(1, N_SEEDS + 1):
        traj.append(track_one(1000 + s, condition))
        if s % 10 == 0:
            print(f"{s} ", end="", flush=True)
    print()
    return np.array(traj)                     # (seed, time, 3)


# -------------------------------------------------------------------- figures
def fig_compare(ts, traj, stats):
    fig, ax = plt.subplots(1, 3, figsize=(16.5, 5.2))

    # ---- panel 0: the two imposed profiles
    zz = np.linspace(-BOX / 2, BOX / 2, 400)
    for i, cond in enumerate(CONDITIONS):
        ax[0].plot([concentration_at_z(z, cond) for z in zz], zz,
                   color=vk.COLORS[i], label=cond)
    ax[0].axhline(Z_START, color="0.4", ls=":", lw=1.0)
    ax[0].annotate("release", (ax[0].get_xlim()[1], Z_START),
                   va="bottom", ha="right", color="0.3")
    ax[0].set_xlabel("attractant concentration")
    ax[0].set_ylabel(r"height $z$ ($\mu$m)")
    ax[0].set_title("imposed profiles")
    ax[0].legend(loc="lower right")

    # ---- panel 1: all single-cell trajectories, both conditions
    for i, cond in enumerate(CONDITIONS):
        z = traj[cond][:, :, 2]
        for k in range(z.shape[0]):
            ax[1].plot(ts, z[k], color=vk.COLORS[i], lw=0.4, alpha=0.25)
    for i, cond in enumerate(CONDITIONS):
        ax[1].plot(ts, traj[cond][:, :, 2].mean(axis=0), color=vk.COLORS[i],
                   lw=2.4, label=f"{cond}, mean")
    ax[1].axhline(Z_START, color="0.4", ls=":", lw=1.0)
    ax[1].axhline(BOX / 2 - RADIUS, color="0.6", lw=0.8)
    ax[1].set_xlabel("time (s)")
    ax[1].set_ylabel(r"height $z$ ($\mu$m)")
    ax[1].set_title(f"single-cell tracks ($N$={N_SEEDS} each)")
    ax[1].legend(loc="upper left")

    # ---- panel 2: ensemble mean with SEM
    for i, cond in enumerate(CONDITIONS):
        z = traj[cond][:, :, 2]
        m = z.mean(axis=0)
        sem = z.std(axis=0, ddof=1) / np.sqrt(z.shape[0])
        ax[2].fill_between(ts, m - sem, m + sem, color=vk.COLORS[i], alpha=0.25,
                           linewidth=0)
        ax[2].plot(ts, m, color=vk.COLORS[i], lw=1.8, label=cond)
    ax[2].axhline(Z_START, color="0.4", ls=":", lw=1.0,
                  label="release height")
    ax[2].set_xlabel("time (s)")
    ax[2].set_ylabel(r"$\langle z\rangle$ ($\mu$m)")
    ax[2].set_title("ensemble mean $\\pm$ s.e.m.")
    ax[2].legend(loc="upper left")

    fig.tight_layout()
    vk.save(fig, FIGS / "fig3_gradient_vs_uniform")


# ----------------------------------------------------------------- animations
def _field_background(ax, condition):
    """Shade the box by concentration so the gradient is visible."""
    zz = np.linspace(-BOX / 2, BOX / 2, 256)
    img = np.array([[concentration_at_z(z, condition)] for z in zz])
    ax.imshow(img, extent=(-BOX / 2, BOX / 2, -BOX / 2, BOX / 2),
              origin="lower", aspect="auto", cmap="BuPu",
              vmin=C_LOW, vmax=C_HIGH, zorder=0, alpha=0.85)


def _setup_axes(ax, condition, title):
    _field_background(ax, condition)
    ax.set_xlim(-BOX / 2, BOX / 2)
    ax.set_ylim(-BOX / 2, BOX / 2)
    ax.set_xlabel(r"$x$ ($\mu$m)")
    ax.set_ylabel(r"$z$ ($\mu$m)")
    ax.set_title(title)
    ax.axhline(Z_START, color="0.35", ls=":", lw=1.0, zorder=1)


def _write(anim, stem, fps):
    """Save mp4 when ffmpeg is there, and always a gif."""
    out = []
    try:
        anim.save(ANIM / f"{stem}.mp4", writer=animation.FFMpegWriter(
            fps=fps, bitrate=2400, extra_args=["-preset", "veryfast",
                                               "-pix_fmt", "yuv420p"]))
        out.append(f"{stem}.mp4")
    except Exception as exc:                      # ffmpeg missing or failed
        print(f"      (mp4 skipped: {exc})")
    anim.save(ANIM / f"{stem}.gif", writer=animation.PillowWriter(fps=fps))
    out.append(f"{stem}.gif")
    return out


def animate(ts, traj, n_show=30, stride=2, fps=20):
    """Side-by-side animation, and one per condition.

    Each dot is an INDEPENDENT replicate (one cell in its own world); showing
    them together is a way to watch the ensemble, not a many-cell simulation.
    The heavy marker is the ensemble mean height."""
    frames = range(0, len(ts), stride)

    # ---------- side by side
    fig, axes = plt.subplots(1, 2, figsize=(9.6, 5.0))
    arts = []
    for ax, cond in zip(axes, CONDITIONS):
        _setup_axes(ax, cond, cond)
        z = traj[cond][:n_show, :, 2]
        x = traj[cond][:n_show, :, 0]
        dots, = ax.plot([], [], "o", ms=4.5, color="#D55E00", mec="k",
                        mew=0.4, zorder=3)
        mean_mk, = ax.plot([], [], "_", ms=34, mew=2.6, color="k", zorder=4)
        trail = [ax.plot([], [], "-", lw=0.7, color="#D55E00", alpha=0.45,
                         zorder=2)[0] for _ in range(n_show)]
        txt = ax.text(0.03, 0.97, "", transform=ax.transAxes, va="top", zorder=5)
        arts.append((x, z, dots, mean_mk, trail, txt, cond))
    fig.tight_layout()

    def init():
        out = []
        for x, z, dots, mean_mk, trail, txt, cond in arts:
            dots.set_data([], []); mean_mk.set_data([], []); txt.set_text("")
            for t in trail:
                t.set_data([], [])
            out += [dots, mean_mk, txt, *trail]
        return out

    def update(fi):
        out = []
        for x, z, dots, mean_mk, trail, txt, cond in arts:
            dots.set_data(x[:, fi], z[:, fi])
            zbar = traj[cond][:, fi, 2].mean()
            mean_mk.set_data([0.0], [zbar])
            for k, t in enumerate(trail):
                lo = max(0, fi - 60)
                t.set_data(x[k, lo:fi + 1], z[k, lo:fi + 1])
            txt.set_text(f"$t$ = {ts[fi]:5.0f} s\n"
                         rf"$\langle z\rangle$ = {zbar:+6.1f} $\mu$m")
            out += [dots, mean_mk, txt, *trail]
        return out

    anim = animation.FuncAnimation(fig, update, frames=frames, init_func=init,
                                   blit=False, interval=1000 / fps)
    print("    side_by_side:", ", ".join(_write(anim, "anim_side_by_side", fps)))
    plt.close(fig)

    # ---------- one per condition
    for i, cond in enumerate(CONDITIONS):
        fig, ax = plt.subplots(figsize=(5.2, 5.2))
        _setup_axes(ax, cond, f"chemotaxis - {cond} attractant")
        x = traj[cond][:n_show, :, 0]
        z = traj[cond][:n_show, :, 2]
        dots, = ax.plot([], [], "o", ms=5, color="#D55E00", mec="k", mew=0.4,
                        zorder=3)
        mean_mk, = ax.plot([], [], "_", ms=40, mew=2.8, color="k", zorder=4)
        trail = [ax.plot([], [], "-", lw=0.8, color="#D55E00", alpha=0.45,
                         zorder=2)[0] for _ in range(n_show)]
        txt = ax.text(0.03, 0.97, "", transform=ax.transAxes, va="top", zorder=5)
        fig.tight_layout()

        def update_one(fi, x=x, z=z, cond=cond, dots=dots, mean_mk=mean_mk,
                       trail=trail, txt=txt):
            dots.set_data(x[:, fi], z[:, fi])
            zbar = traj[cond][:, fi, 2].mean()
            mean_mk.set_data([0.0], [zbar])
            for k, t in enumerate(trail):
                lo = max(0, fi - 60)
                t.set_data(x[k, lo:fi + 1], z[k, lo:fi + 1])
            txt.set_text(f"$t$ = {ts[fi]:5.0f} s\n"
                         rf"$\langle z\rangle$ = {zbar:+6.1f} $\mu$m")
            return [dots, mean_mk, txt, *trail]

        anim = animation.FuncAnimation(fig, update_one, frames=frames,
                                       blit=False, interval=1000 / fps)
        print(f"    {cond}:", ", ".join(_write(anim, f"anim_{cond}", fps)))
        plt.close(fig)


# ------------------------------------------------------------------- analysis
def summarise(ts, traj):
    rows, stats = [], {}
    for cond in CONDITIONS:
        z = traj[cond][:, :, 2]
        net = z[:, -1] - z[:, 0]
        sem = net.std(ddof=1) / np.sqrt(len(net))
        # climb speed from a straight-line fit to the ensemble mean, taken
        # while the ensemble is still clear of the top wall
        m = z.mean(axis=0)
        lin = m < (BOX / 2 - RADIUS) - 15.0
        speed = np.polyfit(ts[lin], m[lin], 1)[0] if lin.sum() > 5 else np.nan
        upper = float((z[:, -1] > 0.0).mean())
        spread = z[:, -1].std(ddof=1)
        stats[cond] = dict(net=net.mean(), sem=sem, speed=speed,
                           upper=upper, spread=spread)
        rows.append([cond, f"{z[0, 0]:.2f}", f"{m[-1]:.2f}",
                     f"{net.mean():.2f}", f"{sem:.2f}", f"{speed:.5f}",
                     f"{speed / V_RUN:.4f}", f"{upper:.3f}", f"{spread:.2f}"])
        print(f"    {cond:9s}  net <dz> = {net.mean():+7.2f} +/- {sem:.2f} um"
              f"   climb {speed:+.4f} um/s ({100*speed/V_RUN:+.1f}% of v_run)"
              f"   finished in upper half: {100*upper:.0f}%")
    vk.write_csv(DATA / "F_summary.csv",
                 ["condition", "z_start_um", "mean_z_final_um",
                  "net_displacement_um", "sem_um", "climb_speed_um_per_s",
                  "climb_over_v_run", "fraction_in_upper_half",
                  "spread_of_final_z_um"], rows)

    # ensemble curves
    hdr = ["time_s"]
    cols = [ts]
    for cond in CONDITIONS:
        z = traj[cond][:, :, 2]
        hdr += [f"mean_z_{cond}_um", f"sem_z_{cond}_um"]
        cols += [z.mean(axis=0), z.std(axis=0, ddof=1) / np.sqrt(z.shape[0])]
    vk.write_csv(DATA / "F_ensemble.csv", hdr,
                 [[f"{c[i]:.4f}" for c in cols] for i in range(len(ts))])

    # every trajectory
    for cond in CONDITIONS:
        z = traj[cond][:, :, 2]
        vk.write_csv(DATA / f"F_trajectories_{cond}.csv",
                     ["time_s"] + [f"seed{1000+s+1}_z_um" for s in range(z.shape[0])],
                     [[f"{ts[i]:.2f}"] + [f"{z[k, i]:.4f}" for k in range(z.shape[0])]
                      for i in range(len(ts))])
    return stats


def main():
    print("=" * 78)
    print("VALIDATION 5b - CHEMOTAXIS: UNIFORM vs GRADIENT, SINGLE-CELL TRACKS")
    print("=" * 78)
    print(f"  box {BOX:g} um, 2^{DEPTH} voxels/axis (h = {H:g} um), dt {DT} s")
    print(f"  v_run = {V_RUN:g} um/s, p_tumble asc/desc = {P_ASC:g}/{P_DESC:g}")
    print(f"  gradient {C_LOW:g} (bottom) -> {C_HIGH:g} (top), "
          f"slope {SLOPE:.5f} /um;  uniform control at {C_MID:g}")
    print(f"  {N_SEEDS} independent single-cell replicates per condition, "
          f"released at z = {Z_START:g} um, {T_END:g} s")

    ts = np.arange(0, int(round(T_END / SAMPLE)) + 1) * SAMPLE
    print("\n  tracking")
    traj = {c: run_condition(c) for c in CONDITIONS}

    print("\n  results")
    stats = summarise(ts, traj)

    print("\n  figure")
    fig_compare(ts, traj, stats)
    print(f"    {FIGS / 'fig3_gradient_vs_uniform.svg'}")

    print("\n  animations")
    animate(ts, traj)
    print(f"\n  data       -> {DATA}")
    print(f"  figures    -> {FIGS}")
    print(f"  animations -> {ANIM}")


if __name__ == "__main__":
    main()
