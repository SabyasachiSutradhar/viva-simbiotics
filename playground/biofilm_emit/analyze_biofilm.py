#!/usr/bin/env python3
"""
Figures, animations and summary tables for a run of run_biofilm.py, made only
from the data its emitters saved (no simulation here).

INPUT (playground/biofilm_emit/out_<format>/data/, written by run_biofilm.py)
-----
    series   every CONTROL_DT: time, rods, plate level S, bond counts, wall s
    frames   every FRAME_DT and at the end: rod end caps, ids, EPS levels
    run_info.json, final_bonds.npz

The figure and animation code is the same as in
biofilm_bacillus_SiteBonds_vivarium.py. The parameters are imported from
run_biofilm.py, so the two scripts share one set of values. The colony
history is computed here from the frames, so it has one row every FRAME_DT
(the original logged every REPORT_DT).

OUTPUT (under out_<format>/)
------
    data/history.npz, history.csv    height, radius, bonds, S, EPS by layer
    data/colony.npz                  final rods, EPS, height maps, S(t)
    data/tracked_cells.npz           centres of the seed cells over time
    figures/nutrient_layers.svg/.png S(t), and EPS / growth vs height
    figures/ridge_map.svg/.png       final height map: raw, dome removed,
                                     dome removed and smoothed
    figures/ring_spectra.svg/.png    ring height spectra
    figures/bacillus_density.svg/.png
    animations/bacillus_ridges.mp4   smoothed height map; the same with the
                                     dome removed
    animations/bacillus_top_eps.mp4  top view, seed cells in colour

RUN
---
    .venv/bin/python playground/biofilm_emit/analyze_biofilm.py --format parquet
    .venv/bin/python playground/biofilm_emit/analyze_biofilm.py --format xarray --no-anim
"""

from __future__ import annotations

import argparse
import json
import logging
import pathlib
import sys
import time
import warnings

import numpy as np

HERE = pathlib.Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))

import matplotlib                                        # noqa: E402
matplotlib.use("Agg")                 # headless: render to files, no window
import matplotlib.pyplot as plt                          # noqa: E402

warnings.filterwarnings("ignore", message=".*findfont.*")
logging.getLogger("matplotlib.font_manager").setLevel(logging.ERROR)

from run_biofilm import (                                # noqa: E402
    FORMATS, out_dir,
    R_ROD, DECAY, KS, EPS_MIN_FRAC, EPS_HILL,
    SITES, SLOTS, SITE_RANGE, CELL_SPRING_K, BOND_RATE, K0, F0, GROWTH_CV,
    BIN, ANIM_FPS, GREY_ALPHA, TRACK_COLORS, HMAP_BIN, RADIAL_BIN,
    RIDGE_SMOOTH, RING_FRACS, RING_BAND,
)

# set in main() for the chosen run
DATA = FIGS = ANIM = None

plt.rcParams.update({
    "svg.fonttype": "none",
    "font.family": ["Arial", "Liberation Sans", "Helvetica", "DejaVu Sans"],
    "font.size": 12, "axes.labelsize": 12, "axes.titlesize": 12,
    "xtick.labelsize": 12, "ytick.labelsize": 12,
    "xtick.direction": "in", "ytick.direction": "in",
    "xtick.top": True, "ytick.right": True, "axes.linewidth": 0.9,
})


# =============================================================================
# READING THE EMITTER OUTPUT
# =============================================================================
# A frame is the tuple the figure and animation code uses:
#     (t, p0, p1, site_bonds, eps, S, ids, surface_bonds)
# p0, p1: (n, 3) float32 end caps; eps: (n,) float32; ids: (n,) int64.

def _frame(t, n, ends, eps, ids, S, site, surface):
    e = np.asarray(ends, dtype=np.float32)[:6 * n].reshape(n, 2, 3)
    return (float(t), e[:, 0, :].copy(), e[:, 1, :].copy(), int(site),
            np.asarray(eps, dtype=np.float32)[:n],
            float(S), np.asarray(ids, dtype=np.int64)[:n], int(surface))


def load_parquet(data):
    import polars as pl
    series = pl.read_parquet(str(data / "parquet/series/history/*.pq")).sort("time")
    df = pl.read_parquet(str(data / "parquet/frames/history/*.pq")).sort("time")
    frames = [_frame(r["time"], r["n_rods"], r["agent_ends"], r["cell_eps"],
                     r["agent_ids"], r["plate_level"], r["site_bonds"],
                     r["surface_bonds"])
              for r in df.iter_rows(named=True)]
    return {k: series[k].to_numpy() for k in series.columns}, frames


def load_sqlite(data):
    from viva_emitters import load_history
    db = str(data / "history.db")
    rows = sorted(load_history(db, "series"), key=lambda r: r["time"])
    series = {k: np.array([r[k] for r in rows]) for k in rows[0]}
    frames = [_frame(r["time"], r["n_rods"], r["agent_ends"], r["cell_eps"],
                     r["agent_ids"], r["plate_level"], r["site_bonds"],
                     r["surface_bonds"])
              for r in sorted(load_history(db, "frames"),
                              key=lambda r: r["time"])]
    return series, frames


def _zarr_group(store, record):
    import xarray as xr
    tree = xr.open_datatree(str(store), engine="zarr")
    return tree[f"experiment_id={record}/variant=0/lineage_seed=0"]


def _zarr_var(g, name):
    """The (emit steps, ...) data array of variable `name` in group g."""
    return g[name].ds["generation=1"]


def load_xarray(data):
    g = _zarr_group(data / "series.zarr", "series")
    t = g.ds["time_gen=1"].values.astype(float)
    series = {"time": t}
    for k in g.children:
        series[k] = _zarr_var(g, k).values
    g = _zarr_group(data / "frames.zarr", "frames")
    t = g.ds["time_gen=1"].values.astype(float)
    n = _zarr_var(g, "n_rods").values.astype(int)
    S = _zarr_var(g, "plate_level").values
    site = _zarr_var(g, "site_bonds").values
    surf = _zarr_var(g, "surface_bonds").values
    ends, eps, ids = (_zarr_var(g, k) for k in ("agent_ends", "cell_eps",
                                                "agent_ids"))
    frames = []
    for i in np.argsort(t):          # one row at a time: the padding is large
        frames.append(_frame(t[i], n[i], ends[i, :6 * n[i]].values,
                             eps[i, :n[i]].values, ids[i, :n[i]].values,
                             S[i], site[i], surf[i]))
    order = np.argsort(series["time"])
    return {k: v[order] for k, v in series.items()}, frames


LOADERS = {"parquet": load_parquet, "sqlite": load_sqlite,
           "xarray": load_xarray}


# =============================================================================
# NUTRIENT (the same formulas as the PlateNutrientEPS step)
# =============================================================================
def nutrient(y, y_floor, S):
    """Nutrient at centre height y: the plate level S, falling off with the
    height above the bottom layer (centres at y_floor + R_ROD)."""
    above = np.maximum(np.asarray(y) - y_floor - R_ROD, 0.0)
    return S * np.exp(-above / DECAY)


def eps_level(monod):
    return EPS_MIN_FRAC + (1 - EPS_MIN_FRAC) * (1 - monod) ** EPS_HILL


# =============================================================================
# THE TOP SURFACE
# =============================================================================
def top_surface(p0, p1, y_floor, lim):
    """Height of the colony top above the agar on a HMAP_BIN grid over
    [-lim, lim]^2: the highest rod surface (centre + R_ROD) over each bin,
    sampling 7 points along every spine. NaN where there are no cells.
    Returned as [z, x] for imshow."""
    edges = np.arange(-lim, lim + HMAP_BIN, HMAP_BIN)
    n = len(edges) - 1
    s = np.linspace(0.0, 1.0, 7)[None, :, None]
    pts = (1 - s) * p0[:, None, :] + s * p1[:, None, :]      # (rods, 7, 3)
    pts = pts.reshape(-1, 3)
    i = np.clip(((pts[:, 0] + lim) / HMAP_BIN).astype(int), 0, n - 1)
    k = np.clip(((pts[:, 2] + lim) / HMAP_BIN).astype(int), 0, n - 1)
    h = np.full((n, n), -np.inf)
    np.maximum.at(h, (k, i), pts[:, 1] - y_floor + R_ROD)
    h[~np.isfinite(h)] = np.nan
    return h, edges


def colony_centre(h, edges):
    """Centre of the colony footprint (occupied bins)."""
    mid = 0.5 * (edges[:-1] + edges[1:])
    X, Z = np.meshgrid(mid, mid)
    ok = np.isfinite(h)
    return (X[ok].mean(), Z[ok].mean()) if ok.any() else (0.0, 0.0)


def remove_dome(h, edges):
    """Subtract from each bin the mean top height of its ring (RADIAL_BIN
    wide, about the colony footprint's centre), leaving ridges (> 0) and
    troughs (< 0)."""
    mid = 0.5 * (edges[:-1] + edges[1:])
    X, Z = np.meshgrid(mid, mid)
    ok = np.isfinite(h)
    if not ok.any():
        return h
    cx, cz = colony_centre(h, edges)
    r = np.hypot(X - cx, Z - cz)
    ring = (r / RADIAL_BIN).astype(int)
    nr = ring.max() + 1
    tot = np.bincount(ring[ok], weights=h[ok], minlength=nr)
    cnt = np.bincount(ring[ok], minlength=nr)
    mean = np.where(cnt > 0, tot / np.maximum(cnt, 1), np.nan)
    return h - mean[ring]


def smooth(m):
    """Gaussian smoothing over RIDGE_SMOOTH um that ignores empty bins
    (normalised convolution), so the colony edge is not dragged to 0."""
    from scipy.ndimage import gaussian_filter
    ok = np.isfinite(m)
    sig = RIDGE_SMOOTH / HMAP_BIN
    num = gaussian_filter(np.where(ok, m, 0.0), sig)
    den = gaussian_filter(ok.astype(float), sig)
    out = num / np.maximum(den, 1e-9)
    out[~ok] = np.nan
    return out


def ring_profile(m, edges, centre, r0):
    """Height along the ring of radius r0 (um) about centre: the mean of
    the occupied bins within RING_BAND / 2 of r0, in angular bins about
    1 um of arc long. Returns (angles, values); empty angular bins take the
    ring mean (0 after the dome is removed)."""
    mid = 0.5 * (edges[:-1] + edges[1:])
    X, Z = np.meshgrid(mid, mid)
    r = np.hypot(X - centre[0], Z - centre[1])
    th = np.arctan2(Z - centre[1], X - centre[0]) % (2 * np.pi)
    nb = max(int(2 * np.pi * r0 / HMAP_BIN), 8)
    sel = (np.abs(r - r0) <= RING_BAND / 2) & np.isfinite(m)
    k = np.minimum((th[sel] / (2 * np.pi) * nb).astype(int), nb - 1)
    tot = np.bincount(k, weights=m[sel], minlength=nb)
    cnt = np.bincount(k, minlength=nb)
    v = np.where(cnt > 0, tot / np.maximum(cnt, 1), 0.0)
    v = v - v.mean()
    return (np.arange(nb) + 0.5) * 2 * np.pi / nb, v, (cnt > 0).mean()


def ring_spectrum(v, r0):
    """Power of the ring profile against angular mode m >= 1, and the
    wavelength 2 pi r0 / m of each mode."""
    P = np.abs(np.fft.rfft(v)) ** 2 / len(v)
    m = np.arange(len(P))
    return m[1:], 2 * np.pi * r0 / m[1:], P[1:]


def colony_radius(h, edges, centre):
    """Radius holding 95% of the occupied bins."""
    mid = 0.5 * (edges[:-1] + edges[1:])
    X, Z = np.meshgrid(mid, mid)
    ok = np.isfinite(h)
    return float(np.percentile(np.hypot(X[ok] - centre[0], Z[ok] - centre[1]), 95))


def ridge_series(frames, y_floor):
    """For every frame, on one common grid: the raw and smoothed
    dome-removed maps, the colony centre, radius and highest point."""
    lim = colony_lim(frames[-1][1], frames[-1][2])
    out = []
    for t, a, b, *_ in frames:
        h, edges = top_surface(a.astype(float), b.astype(float), y_floor, lim)
        raw = remove_dome(h, edges)
        c = colony_centre(h, edges)
        out.append(dict(t=t, raw=raw, smooth=smooth(raw), height=smooth(h),
                        centre=c,
                        R=colony_radius(h, edges, c), hmax=float(np.nanmax(h)),
                        edges=edges))
    return lim, out


def colony_lim(p0, p1):
    return max(np.abs(np.r_[p0[:, [0, 2]], p1[:, [0, 2]]]).max() * 1.06, 10.0)


# =============================================================================
# HISTORY (one row per frame)
# =============================================================================
HISTORY_KEYS = ("t_h", "rods", "height_max", "height_p99", "height_mean_top",
                "radius_max", "radius_p95", "footprint_area", "cell_bonds",
                "substrate_bonds", "S", "eps_base", "eps_upper", "wall_s")


def frame_stats(fr, y_floor, wall):
    """One row of the colony's size history. Heights are of the rod
    surfaces above the agar (centre + R_ROD): the highest, the 99th
    percentile, and the mean of the top surface over the footprint (on
    the HMAP_BIN grid). Radii are of rod centres about the colony's centre
    of mass in x-z: the farthest and the 95th percentile. footprint_area
    is the covered area of the HMAP_BIN grid (um^2)."""
    t, p0, p1, n_site, eps, S, ids, n_surface = fr
    p0, p1 = p0.astype(float), p1.astype(float)
    cx = 0.5 * (p0 + p1)
    top = cx[:, 1] - y_floor + R_ROD
    com = cx[:, [0, 2]].mean(axis=0)
    r = np.hypot(cx[:, 0] - com[0], cx[:, 2] - com[1])
    h, _ = top_surface(p0, p1, y_floor, colony_lim(p0, p1))
    base = top < 3 * R_ROD
    return dict(t_h=t / 3600, rods=len(cx),
                height_max=float(top.max()),
                height_p99=float(np.percentile(top, 99)),
                height_mean_top=float(np.nanmean(h)),
                radius_max=float(r.max()), radius_p95=float(np.percentile(r, 95)),
                footprint_area=float(np.isfinite(h).sum() * HMAP_BIN ** 2),
                cell_bonds=int(n_site), substrate_bonds=int(n_surface),
                S=float(S),
                eps_base=float(eps[base].mean()) if base.any() else np.nan,
                eps_upper=float(eps[~base].mean()) if (~base).any() else np.nan,
                wall_s=float(wall))


def save_history(history):
    """history.npz and history.csv in DATA, with the run's SITES and SLOTS
    so scans can be collected from the files."""
    cols = {k: np.array([row[k] for row in history]) for k in HISTORY_KEYS}
    np.savez(DATA / "history.npz", sites=SITES, slots=SLOTS, **cols)
    with open(DATA / "history.csv", "w") as f:
        f.write(f"# SITES={SITES} SLOTS={SLOTS}\n" + ",".join(HISTORY_KEYS) + "\n")
        for row in history:
            f.write(",".join(f"{row[k]:.6g}" for k in HISTORY_KEYS) + "\n")
    print(f"data -> {DATA / 'history.csv'}")


def track_paths(frames, tracked):
    """Centre (x, y, z) of each tracked cell at every frame, NaN once it is
    gone: arrays t (frames,) and centres (frames, len(tracked), 3)."""
    t = np.array([f[0] for f in frames])
    c = np.full((len(frames), len(tracked), 3), np.nan)
    for k, f in enumerate(frames):
        pos = {int(i): j for j, i in enumerate(f[6])}
        for m, cid in enumerate(tracked):
            j = pos.get(cid)
            if j is not None:
                c[k, m] = 0.5 * (f[1][j] + f[2][j])
    return t, c


# =============================================================================
# FIGURES
# =============================================================================
def figure_colony(cx, t_h, n):
    """Rods per BIN x BIN column, from above."""
    lim = max(np.abs(cx[:, 0]).max(), np.abs(cx[:, 2]).max()) * 1.05 + BIN
    edges = np.arange(-lim, lim + BIN, BIN)
    h, _, _ = np.histogram2d(cx[:, 2], cx[:, 0], bins=[edges, edges])
    fig, ax = plt.subplots(figsize=(6.6, 5.6))
    im = ax.imshow(h, origin="lower",
                   extent=(edges[0], edges[-1], edges[0], edges[-1]),
                   cmap="magma", interpolation="nearest")
    fig.colorbar(im, ax=ax,
                 label=f"rods per {BIN:g} x {BIN:g} " r"$\mu$m$^2$ column")
    ax.set_aspect("equal")
    ax.set_xlabel(r"$x$ ($\mu$m)"); ax.set_ylabel(r"$z$ ($\mu$m)")
    ax.set_title(f"bacillus biofilm from above\nt = {t_h:.1f} h, {n} rods")
    fig.tight_layout()
    fig.savefig(FIGS / "bacillus_density.svg", bbox_inches="tight")
    fig.savefig(FIGS / "bacillus_density.png", bbox_inches="tight", dpi=150)
    plt.close(fig)
    print(f"figure -> {FIGS / 'bacillus_density.svg'}")


def figure_nutrient_layers(s_hist, cx, y_floor, eps, monod):
    """Left: plate level S(t). Right: EPS level and growth rate against the
    height of the rod centre above the agar (the layering that should make
    a soft base under a stiff top)."""
    h = cx[:, 1] - y_floor
    fig, ax = plt.subplots(1, 2, figsize=(12.0, 4.6))
    ax[0].plot(s_hist[:, 0] / 3600, s_hist[:, 1], color="#55A868")
    ax[0].set_xlabel("time (h)"); ax[0].set_ylabel("plate nutrient level $S$")
    ax[0].set_ylim(0, 1.05); ax[0].set_title("well-mixed plate")

    edges = np.arange(0.0, h.max() + 0.4, 0.4)
    mid = 0.5 * (edges[:-1] + edges[1:])
    which = np.clip(np.digitize(h, edges) - 1, 0, len(mid) - 1)
    cnt = np.bincount(which, minlength=len(mid))
    keep = cnt > 0
    me = np.bincount(which, weights=eps, minlength=len(mid))[keep] / cnt[keep]
    mm = np.bincount(which, weights=monod, minlength=len(mid))[keep] / cnt[keep]
    ax[1].plot(mid[keep], me, "-^", ms=3, color="#C44E52", label="EPS level")
    ax[1].plot(mid[keep], mm, "-s", ms=3, color="#4C72B0",
               label=r"growth rate / $\mu_{max}$")
    for layer in range(1, int(h.max() / (2 * R_ROD)) + 2):
        ax[1].axvline(layer * 2 * R_ROD - R_ROD, color="0.85", lw=0.8, zorder=0)
    ax[1].set_xlabel(r"rod centre height above the agar ($\mu$m)")
    ax[1].set_ylabel("fraction of maximum"); ax[1].set_ylim(-0.05, 1.05)
    ax[1].set_title(f"layering (DECAY = {DECAY:g} um; grey: layer centres)")
    ax[1].legend(loc="center right")
    fig.tight_layout()
    fig.savefig(FIGS / "nutrient_layers.svg", bbox_inches="tight")
    fig.savefig(FIGS / "nutrient_layers.png", bbox_inches="tight", dpi=150)
    plt.close(fig)
    print(f"figure -> {FIGS / 'nutrient_layers.svg'}")


def figure_ridges(h, ridge, edges, t_h):
    """Final top-surface height, and the same with the dome removed."""
    ext = (edges[0], edges[-1], edges[0], edges[-1])
    v = max(np.nanpercentile(np.abs(ridge), 99), 0.4)
    fig, ax = plt.subplots(1, 3, figsize=(19.0, 5.4))
    sm = smooth(ridge)
    vs = max(np.nanpercentile(np.abs(sm), 99), 0.2)
    im2 = ax[2].imshow(sm, origin="lower", extent=ext, cmap="RdBu_r",
                       vmin=-vs, vmax=vs, interpolation="nearest")
    fig.colorbar(im2, ax=ax[2], label=r"smoothed height minus ring mean ($\mu$m)")
    ax[2].set_title(f"dome removed, smoothed over {RIDGE_SMOOTH:g} um")
    im0 = ax[0].imshow(h, origin="lower", extent=ext, cmap="viridis",
                       interpolation="nearest")
    fig.colorbar(im0, ax=ax[0], label=r"top height above agar ($\mu$m)")
    ax[0].set_title(f"top surface, t = {t_h:.1f} h")
    im1 = ax[1].imshow(ridge, origin="lower", extent=ext, cmap="RdBu_r",
                       vmin=-v, vmax=v, interpolation="nearest")
    fig.colorbar(im1, ax=ax[1], label=r"height minus ring mean ($\mu$m)")
    ax[1].set_title("dome removed: ridges red, troughs blue")
    for a in ax:
        a.set_aspect("equal"); a.set_facecolor("0.92")
        a.set_xlabel(r"$x$ ($\mu$m)"); a.set_ylabel(r"$z$ ($\mu$m)")
    fig.tight_layout()
    fig.savefig(FIGS / "ridge_map.svg", bbox_inches="tight")
    fig.savefig(FIGS / "ridge_map.png", bbox_inches="tight", dpi=150)
    plt.close(fig)
    print(f"figure -> {FIGS / 'ridge_map.svg'}")


def figure_ring_spectra(series):
    """Is there a preferred ridge spacing? For rings at RING_FRACS of the
    colony radius: (top) the smoothed height along each ring at the end,
    (middle) its power against wavelength 2 pi r / m, with the power of
    the same ring after shuffling its angular bins (no spatial order, same
    amplitudes) as a noise floor, and (bottom) the spectrum of the outer
    ring over time."""
    last = series[-1]
    fig, ax = plt.subplots(3, 1, figsize=(8.5, 11.0))
    rng = np.random.default_rng(0)
    cols = ["#4C72B0", "#C44E52"]
    for frac, c in zip(RING_FRACS, cols):
        r0 = frac * last["R"]
        th, v, cov = ring_profile(last["smooth"], last["edges"], last["centre"], r0)
        ax[0].plot(np.degrees(th), v, color=c, lw=1.2,
                   label=f"r = {r0:.0f} um ({frac:g} R)")
        m, lam, P = ring_spectrum(v, r0)
        _, _, Pn = ring_spectrum(rng.permutation(v), r0)
        keep = lam <= 2 * np.pi * r0 / 2
        ax[1].plot(lam[keep], P[keep], "-o", ms=3, color=c,
                   label=f"r = {r0:.0f} um")
        ax[1].plot(lam[keep], Pn[keep], ":", color=c, lw=1,
                   label=f"r = {r0:.0f} um, shuffled")
    ax[0].axhline(0, color="0.6", lw=0.8)
    ax[0].set_xlabel("angle around the ring (deg)")
    ax[0].set_ylabel(r"smoothed height minus ring mean ($\mu$m)")
    ax[0].set_title(f"t = {last['t']/3600:.1f} h, colony radius {last['R']:.0f} um")
    ax[0].legend(fontsize=9)
    ax[1].set_xscale("log")
    ax[1].set_xlabel(r"wavelength around the ring, $2\pi r/m$ ($\mu$m)")
    ax[1].set_ylabel("power")
    ax[1].set_title("a peak well above the shuffled curve = a preferred spacing")
    ax[1].legend(fontsize=9)

    frac = RING_FRACS[-1]
    lam_grid = np.geomspace(3.0, 120.0, 80)
    rows, ts = [], []
    for fr in series:
        r0 = frac * fr["R"]
        if r0 < 8:
            continue
        _, v, _ = ring_profile(fr["smooth"], fr["edges"], fr["centre"], r0)
        m, lam, P = ring_spectrum(v, r0)
        o = np.argsort(lam)
        rows.append(np.interp(lam_grid, lam[o], P[o], left=np.nan, right=np.nan))
        ts.append(fr["t"] / 3600)
    if rows:
        im = ax[2].pcolormesh(lam_grid, ts, np.array(rows), shading="nearest",
                              cmap="magma")
        fig.colorbar(im, ax=ax[2], label="power")
        ax[2].set_xscale("log")
    ax[2].set_xlabel(r"wavelength around the ring ($\mu$m)")
    ax[2].set_ylabel("time (h)")
    ax[2].set_title(f"spectrum of the ring at {frac:g} R over time")
    fig.tight_layout()
    fig.savefig(FIGS / "ring_spectra.svg", bbox_inches="tight")
    fig.savefig(FIGS / "ring_spectra.png", bbox_inches="tight", dpi=150)
    plt.close(fig)
    print(f"figure -> {FIGS / 'ring_spectra.svg'}")


# =============================================================================
# ANIMATIONS
# =============================================================================
def _save(anim, out):
    from matplotlib import animation
    anim.save(out, writer=animation.FFMpegWriter(
        fps=ANIM_FPS, bitrate=3600,
        extra_args=["-preset", "veryfast", "-pix_fmt", "yuv420p"]))
    print(f"animation -> {out}")


def animate_ridges(frames, series, lim):
    """Left: top-surface height above the agar, smoothed over RIDGE_SMOOTH
    um (the dome kept). Right: the same smoothed surface with the dome
    removed (ridges red, troughs blue). Each panel keeps one colour scale
    for all frames: the left from the highest smoothed surface of the run,
    the right from the last third."""
    from matplotlib import animation

    def scale(key, floor):
        late = [np.abs(f[key][np.isfinite(f[key])])
                for f in series[2 * len(series) // 3:]]
        late = np.concatenate(late) if late else np.zeros(1)
        return max(float(np.percentile(late, 99)) if late.size else floor, floor)

    h_top = max(max((float(np.nanmax(f["height"])) for f in series
                     if np.isfinite(f["height"]).any()), default=1.0), 2 * R_ROD)
    v_sm = scale("smooth", 0.2)
    fig, ax = plt.subplots(1, 2, figsize=(13.0, 6.0))
    ims = []
    for a_, key, cmap, vmin, vmax, lab in (
            (ax[0], "height", "viridis", 0.0, h_top,
             f"top height above agar, smoothed over {RIDGE_SMOOTH:g} um "
             r"($\mu$m)"),
            (ax[1], "smooth", "RdBu_r", -v_sm, v_sm,
             f"top height minus ring mean, smoothed over {RIDGE_SMOOTH:g} um "
             r"($\mu$m)")):
        a_.set_facecolor("0.92")
        im = a_.imshow(series[0][key], origin="lower", cmap=cmap,
                       vmin=vmin, vmax=vmax, interpolation="nearest",
                       extent=(-lim, lim, -lim, lim))
        a_.set_aspect("equal")
        a_.set_xlabel(r"$x$ ($\mu$m)"); a_.set_ylabel(r"$z$ ($\mu$m)")
        fig.colorbar(im, ax=a_, pad=0.02, shrink=0.85, label=lab)
        ims.append(im)
    ax[0].set_title("smoothed height map")
    ax[1].set_title("dome removed: ridges red, troughs blue")
    label = (f"Vivarium composite; dome removed with rings {RADIAL_BIN:g} um, "
             f"bins {HMAP_BIN:g} um;  DECAY = {DECAY:g} um, K = {CELL_SPRING_K:g}, "
             f"range = {SITE_RANGE:g} um, F0 = {F0:g}, k0 = {K0:g}/s, "
             f"growth CV = {GROWTH_CV:g}")
    title = fig.suptitle(f"{label}\nt = 0.00 h", fontsize=10)
    fig.tight_layout()

    def update(i):
        f = series[i]
        ims[0].set_data(f["height"]); ims[1].set_data(f["smooth"])
        S = frames[i][5]
        title.set_text(f"{label}\nt = {f['t']/3600:5.2f} h    "
                       f"{len(frames[i][1])} rods    max height "
                       f"{f['hmax']:4.1f} um    S = {S:.3f}")
        return (*ims, title)

    anim = animation.FuncAnimation(fig, update, frames=range(len(series)),
                                   blit=False, interval=1000 / ANIM_FPS)
    _save(anim, ANIM / "bacillus_ridges.mp4")
    plt.close(fig)


def animate(frames, y_floor, tracked):
    """Top view over time: rods at their true width in translucent grey
    (GREY_ALPHA), so where rods stack the grey darkens; the seed cells are
    drawn solid on top in TRACK_COLORS, with their height above the agar
    in the legend."""
    from matplotlib.collections import LineCollection
    from matplotlib import animation

    lim = colony_lim(frames[-1][1], frames[-1][2])
    fig, ax = plt.subplots(figsize=(7.6, 6.4))
    ax.set_facecolor("white")
    ax.set_xlim(-lim, lim); ax.set_ylim(-lim, lim); ax.set_aspect("equal")
    ax.set_xlabel(r"$x$ ($\mu$m)"); ax.set_ylabel(r"$z$ ($\mu$m)")
    lc = LineCollection([], colors="0.25", alpha=GREY_ALPHA,
                        capstyle="round", zorder=2)
    ax.add_collection(lc)
    colors = TRACK_COLORS[:len(tracked)]
    tc = LineCollection([], capstyle="round", zorder=3)
    ax.add_collection(tc)
    handles = [ax.plot([], [], lw=4, color=c, solid_capstyle="round")[0]
               for c in colors]
    legend = ax.legend(handles, [f"cell {cid}" for cid in tracked],
                       loc="upper right", fontsize=8, framealpha=0.85)
    label = (f"site bonds: {SITES} sites x {SLOTS} slots, K = {CELL_SPRING_K:g},"
             f" range = {SITE_RANGE:g} um\nrate = {BOND_RATE:g}/s,"
             f" k0 = {K0:g}/s, F0 = {F0:g}; DECAY = {DECAY:g} um")
    title = ax.set_title(f"{label}\nt = 0.00 h", fontsize=10)
    fig.tight_layout()
    fig.canvas.draw()
    points_per_um = ax.get_window_extent().width / fig.dpi * 72.0 / (2 * lim)
    width = max(2 * R_ROD * points_per_um, 0.35)
    lc.set_linewidth(width)
    tc.set_linewidth(width)

    def update(i):
        t, a, b, n_bonds, eps, S, ids, _ = frames[i]
        segs = np.stack([np.c_[a[:, 0], a[:, 2]], np.c_[b[:, 0], b[:, 2]]],
                        axis=1)
        height = 0.5 * (a[:, 1] + b[:, 1]) - y_floor
        order = np.argsort(height)
        lc.set_segments(segs[order])
        pos = {int(cid): j for j, cid in enumerate(ids)}
        tsegs, tcols = [], []
        for m, cid in enumerate(tracked):
            j = pos.get(cid)
            txt = f"cell {cid}: gone"
            if j is not None:
                tsegs.append(segs[j]); tcols.append(colors[m])
                txt = f"cell {cid}: height {height[j]:.1f} um"
            legend.get_texts()[m].set_text(txt)
        tc.set_segments(tsegs)
        tc.set_color(tcols)
        mean = eps.mean() if len(eps) else 0.0
        title.set_text(f"{label}\nt = {t/3600:5.2f} h    {len(a)} rods"
                       f"    {n_bonds} bonds    mean EPS {mean:.2f}    S = {S:.3f}")
        return lc, tc, title

    anim = animation.FuncAnimation(fig, update, frames=range(len(frames)),
                                   blit=False, interval=1000 / ANIM_FPS)
    _save(anim, ANIM / "bacillus_top_eps.mp4")
    plt.close(fig)


# =============================================================================
# MAIN
# =============================================================================
def analyze(fmt, run_dir, make_animation):
    global DATA, FIGS, ANIM
    DATA, FIGS, ANIM = run_dir / "data", run_dir / "figures", run_dir / "animations"
    for d in (FIGS, ANIM):
        d.mkdir(parents=True, exist_ok=True)
    info = json.loads((DATA / "run_info.json").read_text())
    if info["format"] != fmt:
        raise SystemExit(f"{DATA} holds a {info['format']} run, not {fmt}")
    y_floor, tracked = info["y_floor"], info["tracked"]

    t0 = time.perf_counter()
    s, frames = LOADERS[fmt](DATA)
    t_load = time.perf_counter() - t0
    print(f"read {fmt}: {len(s['time'])} series rows, {len(frames)} frames "
          f"in {t_load:.2f} s")

    # history: one row per frame, with the wall time of the nearest series row
    wall = np.interp([f[0] for f in frames], s["time"], s["wall_s"])
    save_history([frame_stats(f, y_floor, w) for f, w in zip(frames, wall)])

    # the final state is the last frame
    t, p0, p1, _, _, S_end, ids, _ = frames[-1]
    p0, p1 = p0.astype(float), p1.astype(float)
    cx = 0.5 * (p0 + p1)
    n_fin = nutrient(cx[:, 1], y_floor, S_end)
    monod_fin = n_fin / (KS + n_fin)
    final_eps = eps_level(monod_fin)
    lim = colony_lim(p0, p1)
    h, edges = top_surface(p0, p1, y_floor, lim)
    ridge = remove_dome(h, edges)
    s_hist = np.c_[s["time"], s["plate_level"]]
    bonds = np.load(DATA / "final_bonds.npz")["bond_points"]
    np.savez_compressed(DATA / "colony.npz", p0=p0, p1=p1, t=t,
                        box_xz=info["params"]["BOX_XZ"], bond_points=bonds,
                        eps_levels=final_eps, top_height=h, ridge_height=ridge,
                        hmap_edges=edges, S_t=s_hist)
    tr_t, tr_c = track_paths(frames, tracked)
    np.savez_compressed(DATA / "tracked_cells.npz", ids=np.array(tracked),
                        t=tr_t, centres=tr_c, y_floor=y_floor)

    figure_nutrient_layers(s_hist, cx, y_floor, final_eps, monod_fin)
    figure_ridges(h, ridge, edges, t / 3600)
    figure_colony(cx, t / 3600, len(cx))
    lim, series = ridge_series(frames, y_floor)
    figure_ring_spectra(series)
    if make_animation:
        animate_ridges(frames, series, lim)
        animate(frames, y_floor, tracked)

    em = info["emitters"]
    print(f"\n{fmt}: run {info['wall_s']:.0f} s wall "
          f"({info['stop']}, {info['rods']} rods); emitter writes "
          f"{em['series']['write_s'] + em['frames']['write_s']:.2f} s; "
          f"{info['output_bytes']/1e6:.1f} MB on disk; read back in {t_load:.2f} s")


def main():
    ap = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    ap.add_argument("--format", choices=FORMATS, required=True,
                    help="which run_biofilm.py output to read")
    ap.add_argument("--run-dir", type=pathlib.Path, default=None,
                    help="run folder (default playground/biofilm_emit/out_<format>)")
    ap.add_argument("--no-anim", action="store_true", help="skip the mp4s")
    args = ap.parse_args()
    analyze(args.format, args.run_dir or out_dir(args.format), not args.no_anim)


if __name__ == "__main__":
    main()
