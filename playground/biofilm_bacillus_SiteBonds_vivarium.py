#!/usr/bin/env python3
"""
biofilm_bacillus_SiteBonds.py run as a VIVARIUM (process-bigraph) COMPOSITE.

Same model, parameters and figures as biofilm_bacillus_SiteBonds.py, but the
loop that called the engine directly is replaced by a composite of two
processes wired through stores:

    simbiotics  SimbioticsProcess (Process, interval CONTROL_DT): the Rust
                World - rods, collisions, site_adhesion bonds, substrate
                bonds, growth and division. Seeded from the spec's `cells`.
    biology     PlateNutrientEPS (Step): the well-mixed plate, the per-cell
                growth factor, Monod growth and EPS level (the old
                PlateNutrient / GrowthFactors / biology_step).

    stores/time, agent_ids, agent_ends, agent_masses   simbiotics -> biology
    stores/cell_growth_rates, cell_eps_levels           biology -> simbiotics
    stores/plate_level, cell_eps, bond_counts, ...      read by this script

The step runs after each simbiotics update, so the rates and EPS levels are
set from the rods at time t and used from t on, as in the original loop. The
script advances the composite with Composite.run(CONTROL_DT) and only READS
the stores (and, at the end, the World's bond points) for figures and
animations.

bacillus_ridges.mp4 here shows the SMOOTHED top-surface height on the left
(the dome kept) and, on the right as before, the smoothed height with the
dome removed.

Everything below the parameters is the original description.

Derived from biofilm_bacillus_SiteBonds_EPSColor.py. Differences:
  * nutrient: one plate-wide pool instead of a per-patch reservoir (glucose
    mixes across a ~60 um colony in r^2/D ~ 6 s, faster than CONTROL_DT), and
    the height fall-off is offset by the rod radius, so the bottom layer sees
    the full agar level;
  * parameters chosen for a sharp soft/stiff step between layers
    (DECAY 0.4 um, SITE_RANGE 0.8 um, CELL_SPRING_K 2, F0 0.5);
  * each cell grows at its own rate (factor drawn at birth, GROWTH_CV), so
    divisions do not run in lockstep on the uniform plate;
  * an animation of the top-surface height with the colony dome removed,
    and ring spectra testing for a preferred ridge spacing.

MODEL
-----
Cells are rods (r = 0.4 um, spine 2.0 um at birth) growing flat on an agar
floor at y = y_floor; the top view is the x-z plane.

  Nutrient    The plate holds N_PLATE biomass worth of nutrient. Its level
              S(t) = (what is left) / N_PLATE is the same under every cell.
              A cell whose centre is at height y sees
                  n = S(t) * exp(-max(y - y_floor - R_ROD, 0) / DECAY)
              (the bottom layer, centred at y_floor + R_ROD, sees S itself),
              grows at  MU_MAX * monod,  monod = n/(KS + n),  and the biomass
              made by all cells is drawn from the pool.
  EPS         eps = EPS_MIN_FRAC + (1 - EPS_MIN_FRAC) (1 - monod)^EPS_HILL.
              With S = 1: bottom layer ~0.14, second ~0.53, third ~0.89.
  Cell-cell   Engine force `site_adhesion` (sitebonds.rs): SITES sites per
  bonds       spine, SLOTS bonds per site, attach at BOND_RATE * e below
              SITE_RANGE, pull with CELL_SPRING_K * e * max(d - 2 R_ROD, 0),
              detach at K0 * exp(F / F0), break beyond SITE_RANGE.
  Substrate   Up to MAX_SUB_BONDS_PER_CAP springs per end cap to the agar.
  Motion      "mode": "updated": overdamped Langevin dynamics. Drag from each
              rod's size (slender-body, along and across the axis) at
              VISCOSITY, thermal noise at TEMPERATURE, and a downward push
              DELTA_RHO * V * g (see docs/SPEC.md, Model mode).

OUTPUT (under sitebonds_ridges_vivarium/)
------
    animations/bacillus_ridges.mp4   left: top-surface height smoothed over
                                     RIDGE_SMOOTH; right: the same minus its
                                     azimuthal mean at each radius (the dome
                                     removed): ridges red, troughs blue
    animations/bacillus_top_eps.mp4  top view, rods in translucent grey,
                                     the 5 seed cells in colour
    data/tracked_cells.npz           centres of the seed cells over time
    data/history.npz, history.csv    colony height, radius, bonds, S ... every
                                     REPORT_DT (rewritten as the run goes)
    figures/nutrient_layers.svg/.png S(t), and EPS / growth vs height
    figures/ridge_map.svg/.png       final height map: raw, dome removed,
                                     dome removed and smoothed
    figures/ring_spectra.svg/.png    height around rings at 0.5 and 0.75 R,
                                     its power vs wavelength (against a
                                     shuffled noise floor) and over time
    figures/bacillus_density.svg/.png
    data/colony.npz                  final rods, EPS, height maps, S(t)

RUN
---
    .venv/bin/python playground/biofilm_bacillus_SiteBonds_vivarium.py
    .venv/bin/python playground/biofilm_bacillus_SiteBonds_vivarium.py --hours 2   # shorter run
"""

from __future__ import annotations

import argparse
import logging
import pathlib
import sys
import time
import warnings

import numpy as np

HERE = pathlib.Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parent))            # the repo root

import matplotlib                                        # noqa: E402
matplotlib.use("Agg")                 # headless: render to files, no window
import matplotlib.pyplot as plt                          # noqa: E402

warnings.filterwarnings("ignore", message=".*findfont.*")
logging.getLogger("matplotlib.font_manager").setLevel(logging.ERROR)

import process_bigraph as pb                             # noqa: E402

from viva_simbiotics.core import build_core              # noqa: E402

OUT = HERE / "sitebonds_ridges_vivarium"
DATA = OUT / "data"
FIGS = OUT / "figures"
ANIM = OUT / "animations"

# =============================================================================
# PARAMETERS
# =============================================================================
# --- cells -------------------------------------------------------------------
R_ROD = 0.4              # um, rod radius
L_BIRTH = 2.0            # um, spine length at birth (2.8 um end to end)
DT = 0.02                # s, engine timestep (updated mode needs < 0.025 s:
                         # drag 5.0 per cap over the spine spring 200)

# --- nutrient ----------------------------------------------------------------
N0 = 1.0                 # agar nutrient level at t = 0
DECAY = 0.50              # um, fall-off of nutrient with height above the
                         # bottom layer (layers are 2 R_ROD = 0.8 um apart)
KS = 0.15                # Monod half-saturation
MU_MAX = np.log(2) / 1200.0   # 1/s, 20 min doubling at saturation
N_PLATE = 1e6          # biomass the whole plate can feed. The previous
                         # per-patch model held 4 per um^2 over the 250 um box
                         # (2.5e5) and lost ~7% in 6 h; 1e6 keeps S > ~0.9

# --- growth-rate variability -------------------------------------------------
GROWTH_CV = 0.15         # each cell grows at MU * f, f ~ N(1, GROWTH_CV)
                         # (clipped to 0.5-1.5), drawn at birth and kept for
                         # the cell's life: with a uniform plate the cells
                         # otherwise divide in lockstep (the per-step
                         # `deviation` noise averages out)
DIVISION_DROP = 0.7      # a cell whose mass falls below this fraction of
                         # its last value has divided: redraw its f

# --- EPS level ---------------------------------------------------------------
EPS_MIN_FRAC = 0.01      # level at saturating nutrient (monod -> 1)
EPS_HILL = 1.0

# --- cell-cell bonds (site_adhesion) -------------------------------------------
SITES = 3                # binding sites along a spine (ends + middle)
SLOTS = 3               # bonds per site
SITE_RANGE = 1.0        # um, one layer spacing: nearest neighbours only
CELL_SPRING_K = 2.0      # spring constant of each bond at e = 1 (k = K * e)
BOND_RATE = 1.0          # 1/s per free pair of sites at e = 1
BOND_CHECK_DT = 1.0      # s between searches for new bonds
K0 = 0.0001              # 1/s, detachment rate of an unloaded bond
F0 = 100.0             # characteristic detachment force: an upper-layer
                         # bond (K e ~ 1.8) stretched 0.2 um feels F ~ 0.36
                         # and turns over only ~2x faster than unloaded
# --- substrate bonds ---------------------------------------------------------
SUB_SPRING = 10.0
SUB_RATE = 1.0           # 1/s
SUB_EXTENSION = 0.5
MAX_SUB_BONDS_PER_CAP = 1

# --- other mechanics ---------------------------------------------------------
COLLISION_K = 100.0
# Previous values (Newtonian engine), kept for reference:
#   DRAG = 5.0, ROD_DRAG_FACTOR = 1.3, BROWNIAN = 0.2, GRAVITY = 0.1 + 6.9e-4
# --- dynamics block ("mode": "updated") --------------------------------------
VISCOSITY = 0.75         # pN s/um^2 (water 0.001). Chosen so a rod end cap's
                         # drag along the axis is 5.0, as DRAG was; across the
                         # axis it is 6.1 (slender-body ratio 1.22, was 1.3)
TEMPERATURE = 298.15     # K, thermal noise (D along a rod ~ 4e-4 um^2/s)
GRAVITY = 0.1 + 6.9e-4   # the old push per unit mass (not real gravity); it is
DELTA_RHO = GRAVITY / 9.81e-6   # expressed as an effective density difference
                         # (kg/m^3) so the downward force per volume is the same

# --- run ---------------------------------------------------------------------
BOX_XZ = 350.0           # um, box width (x and z); room for 10 h
BOX_Y = 50.0             # um, box height
SEED_N = 5               # rods at t = 0 ...
SEED_RADIUS = 10.0       # ... in a disc of this radius (um)
SEED = 1
T_END = 10 * 3600.0      # s
MAX_RODS = 80000
MAX_WALL_S = 12 * 3600    # s of wall-clock time
CONTROL_DT = 20.0        # s between nutrient / growth / EPS updates
REPORT_DT = 120.0        # s between log lines
BIN = 1                # um, bin of the density figure

# --- animation ---------------------------------------------------------------
MAKE_ANIMATION = True
FRAME_DT = 180.0         # s of simulated time per frame
ANIM_FPS = 12
ROD_ALPHA = 0.8          # rod opacity
GREY_ALPHA = 0.5         # opacity of the grey rods in bacillus_top_eps.mp4:
                         # stacked rods add up darker, so thick and ridged
                         # regions show as darker grey
TRACK_COLORS = ["#E6194B", "#3CB44B", "#4363D8", "#F58231", "#911EB4"]
                         # the SEED_N seed cells, drawn solid in these
                         # colours (a cell keeps its id when it divides, so
                         # each colour follows the same rod all run)
HMAP_BIN = 1.0           # um, bin of the top-surface height map
RADIAL_BIN = 2.0         # um, ring width for the azimuthal mean height
RIDGE_SMOOTH = 1       # um, Gaussian width that hides single-rod speckle
RING_FRACS = (0.5, 0.75) # rings (fraction of colony radius) for the spectra
RING_BAND = 4.0          # um, radial width averaged along each ring

plt.rcParams.update({
    "svg.fonttype": "none",
    "font.family": ["Arial", "Liberation Sans", "Helvetica", "DejaVu Sans"],
    "font.size": 12, "axes.labelsize": 12, "axes.titlesize": 12,
    "xtick.labelsize": 12, "ytick.labelsize": 12,
    "xtick.direction": "in", "ytick.direction": "in",
    "xtick.top": True, "ytick.right": True, "axes.linewidth": 0.9,
})


# =============================================================================
# NUTRIENT (the run uses the PlateNutrientEPS step; these two formulas are the
# same, kept for the final layering figure)
# =============================================================================
def nutrient(y, y_floor, S):
    """Nutrient at centre height y: the plate level S, falling off with the
    height above the bottom layer (centres at y_floor + R_ROD)."""
    above = np.maximum(np.asarray(y) - y_floor - R_ROD, 0.0)
    return S * np.exp(-above / DECAY)


def eps_level(monod):
    return EPS_MIN_FRAC + (1 - EPS_MIN_FRAC) * (1 - monod) ** EPS_HILL


# =============================================================================
# THE ENGINE MODEL
# =============================================================================
def model():
    return {
        "mode": "updated",
        "dynamics": {"viscosity": VISCOSITY, "temperature": TEMPERATURE,
                     "rod_drag": "slender_body", "delta_rho": DELTA_RHO},
        "domain": {"size": [BOX_XZ, BOX_Y, BOX_XZ]},
        "boundaries": {"x": "solid", "y": "solid", "z": "solid"},
        "constants": {"TIME_STEP": DT},
        "forces": [
            # rod-rod contacts, segment to segment
            {"type": "collisions_complete", "k": COLLISION_K},
            {"type": "site_adhesion", "range": SITE_RANGE,
             "strength": CELL_SPRING_K, "rate": BOND_RATE,
             "sites": SITES, "slots": SLOTS, "k0": K0, "f0": F0,
             "form_interval": BOND_CHECK_DT},
            {"type": "interactions"},   # applies the spine and substrate bonds
        ],
        # substrate bonds: the cells' "adhesin" sites bind the "agar" floor
        "interaction_mechanisms": [{
            "id": "substratum_bond", "spring_constant": SUB_SPRING,
            "extension_percentage": SUB_EXTENSION, "spring_offset": 0.0,
            "rate": SUB_RATE,
        }],
        "interactions": [{"id": "i_sub", "partner_a": "adhesin",
                          "partner_b": "agar", "mechanism": "substratum_bond"}],
        "surface_properties": [{"id": "substratum",
                                "surface_structures": "agar"}],
        "surfaces": {"y": {"min": "agar"}},
        "species": [{
            "name": "cell",
            "morphology": {"type": "bacillus", "length": L_BIRTH,
                           "radius": R_ROD},
            "behaviours": [
                # growth rate is set per cell from the nutrient each step
                {"type": "constant_growth", "rate": 0.0, "deviation": 0.1},
                {"type": "mitosis"},
                {"type": "cell_adhesion", "sites": [{"site_id": "adhesin"}],
                 "max_surface_bonds_per_cap": MAX_SUB_BONDS_PER_CAP,
                 "can_bond_to_self": False},
            ],
        }],
        "populations": [], "seed": SEED,
    }


def seed_cells(y_floor, rng):
    """SEED_N rods lying flat on the agar at random in-plane angles, so any
    alignment has to emerge rather than be imposed: the spec's `cells`
    list (the engine spawns each with spawn_oriented's code path)."""
    spacing = (L_BIRTH + 2 * R_ROD) * 1.25
    y = y_floor + R_ROD
    placed, cells = [], []
    tries = 0
    while len(placed) < SEED_N and tries < 20000:
        tries += 1
        r = SEED_RADIUS * np.sqrt(rng.random())
        a = rng.uniform(0, 2 * np.pi)
        c = np.array([r * np.cos(a), r * np.sin(a)])
        if placed and np.min(np.linalg.norm(np.array(placed) - c, axis=1)) < spacing:
            continue
        th = rng.uniform(0, np.pi)
        cells.append({"species": "cell", "position": [float(c[0]), y, float(c[1])],
                      "orientation": [float(np.cos(th)), 0.0, float(np.sin(th))]})
        placed.append(c)
    return cells


# =============================================================================
# THE COMPOSITE
# =============================================================================
SIM_OUTPUTS = ("time", "population", "agent_ids", "agent_masses", "agent_ends",
               "bond_counts")
BIO_OUTPUTS = ("cell_growth_rates", "cell_eps_levels", "plate_level", "cell_eps")


def colony_composite(y_floor):
    """The process-bigraph document: SimbioticsProcess and PlateNutrientEPS
    wired through `stores`."""
    spec = model()
    spec["cells"] = seed_cells(y_floor, np.random.default_rng(SEED))
    return {
        "simbiotics": {
            "_type": "process", "address": "local:SimbioticsProcess",
            "config": {"spec": spec, "emit_agents": True, "emit_detail": True},
            "interval": CONTROL_DT,
            "inputs": {"cell_growth_rates": ["stores", "cell_growth_rates"],
                       "cell_eps_levels": ["stores", "cell_eps_levels"]},
            "outputs": {k: ["stores", k] for k in SIM_OUTPUTS},
        },
        "biology": {
            "_type": "step", "address": "local:PlateNutrientEPS",
            "config": {"n0": N0, "n_plate": N_PLATE, "decay": DECAY, "ks": KS,
                       "mu_max": MU_MAX, "r_rod": R_ROD, "y_floor": y_floor,
                       "eps_min_frac": EPS_MIN_FRAC, "eps_hill": EPS_HILL,
                       "growth_cv": GROWTH_CV, "division_drop": DIVISION_DROP,
                       "control_dt": CONTROL_DT, "seed": SEED + 1},
            "inputs": {k: ["stores", k] for k in
                       ("time", "agent_ids", "agent_ends", "agent_masses")},
            "outputs": {k: ["stores", k] for k in BIO_OUTPUTS},
        },
        "stores": {},
    }


def store_rods(st):
    """End caps (p0, p1), EPS levels and ids of the rods in the stores."""
    e = np.array(st["agent_ends"], dtype=float).reshape(-1, 2, 3)
    return (e[:, 0, :], e[:, 1, :], np.asarray(st["cell_eps"], dtype=float),
            np.array([int(i) for i in st["agent_ids"]], dtype=np.int64))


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


# =============================================================================
# THE RUN
# =============================================================================
def run_colony(t_end):
    y_floor = -BOX_Y / 2
    sim = pb.Composite({"state": colony_composite(y_floor)}, core=build_core())
    w = sim.state["simbiotics"]["instance"].world       # read only, at the end
    plate = sim.state["biology"]["instance"]            # read only, at the end
    st = sim.state["stores"]
    sim.run(0.0)                       # runs the step on the seeded rods
    tracked = [int(i) for i in st["agent_ids"]][:len(TRACK_COLORS)]
    print(f"composite: SimbioticsProcess (interval {CONTROL_DT:g} s) + "
          f"PlateNutrientEPS step\nseeded {len(tracked)} rods flat in a "
          f"{SEED_RADIUS:g} um disc; well-mixed plate holding {N_PLATE:g} biomass\n")

    t0, next_report, next_frame, stop = time.time(), 0.0, 0.0, ""
    history, frames, s_hist = [], [], []
    while True:
        t = float(st["time"])
        if t >= t_end:
            break
        if st["population"] >= MAX_RODS:
            stop = f"rod cap {MAX_RODS}"; break
        if time.time() - t0 > MAX_WALL_S:
            stop = f"wall-clock budget {MAX_WALL_S:g} s"; break
        p0, p1, eps, ids = store_rods(st)
        if len(eps) != len(ids):
            raise RuntimeError("PlateNutrientEPS did not run on the current rods")
        S_now = float(st["plate_level"])
        s_hist.append((t, S_now))
        cx = 0.5 * (p0 + p1)
        rad = np.hypot(cx[:, 0], cx[:, 2])
        if rad.max() > 0.88 * BOX_XZ / 2:
            stop = "colony reached the box wall"; break
        n_site = int(st["bond_counts"].get("site", 0))
        if MAKE_ANIMATION and t >= next_frame:
            frames.append((t, p0.astype(np.float32), p1.astype(np.float32),
                           n_site, eps.astype(np.float32), S_now, ids))
            next_frame += FRAME_DT
        if t >= next_report:
            h = cx[:, 1] - y_floor
            base = h < 2 * R_ROD
            e_base = eps[base].mean() if base.any() else np.nan
            e_up = eps[~base].mean() if (~base).any() else np.nan
            print(f"  t = {t/3600:5.2f} h   rods {len(ids):6d}"
                  f"   height {h.max():5.1f} um"
                  f"   radius {rad.max():5.1f} um   S {S_now:5.3f}"
                  f"   EPS base {e_base:4.2f} / upper {e_up:4.2f}"
                  f"   cell bonds {n_site}"
                  f"   substrate bonds {surface_bonds(st)}", flush=True)
            history.append(colony_stats(st, p0, p1, cx, y_floor, eps, S_now,
                                        time.time() - t0))
            save_history(history)
            next_report += REPORT_DT
        sim.run(CONTROL_DT)            # simbiotics advances, then the step

    p0, p1, _, _ = store_rods(st)
    cx = 0.5 * (p0 + p1)
    t = float(st["time"])
    print(f"\nstopped ({stop or 't_end'}): {len(cx)} rods, "
          f"{t/3600:.2f} h in {time.time()-t0:.0f} s wall")
    bc = st["bond_counts"]
    print(f"cell bonds {int(bc.get('site', 0))} ({int(bc.get('site_formed', 0))} "
          f"formed, {int(bc.get('site_ended', 0))} ended); "
          f"substrate bonds {surface_bonds(st)}")
    bonds = np.array(w.site_bond_points(), dtype=float).reshape(-1, 2, 3)
    n_fin = nutrient(cx[:, 1], y_floor, plate.level)
    monod_fin = n_fin / (KS + n_fin)
    final_eps = eps_level(monod_fin)
    lim = colony_lim(p0, p1)
    h, edges = top_surface(p0, p1, y_floor, lim)
    ridge = remove_dome(h, edges)
    s_hist = np.array(s_hist)
    np.savez_compressed(DATA / "colony.npz", p0=p0, p1=p1, t=t,
                        box_xz=BOX_XZ, bond_points=bonds,
                        eps_levels=final_eps, top_height=h, ridge_height=ridge,
                        hmap_edges=edges, S_t=s_hist)
    if frames:
        tr_t, tr_c = track_paths(frames, tracked)
        np.savez_compressed(DATA / "tracked_cells.npz", ids=np.array(tracked),
                            t=tr_t, centres=tr_c, y_floor=y_floor)
    figure_nutrient_layers(s_hist, cx, y_floor, final_eps, monod_fin)
    figure_ridges(h, ridge, edges, t / 3600)
    figure_colony(cx, t / 3600, len(cx))
    if frames:
        lim, series = ridge_series(frames, y_floor)
        figure_ring_spectra(series)
        if MAKE_ANIMATION:
            animate_ridges(frames, series, lim)
            animate(frames, y_floor, tracked)


def surface_bonds(st):
    """Substrate (agar) bonds, from the SimbioticsProcess bond_counts."""
    return int(st["bond_counts"].get("cell_surface", 0))


HISTORY_KEYS = ("t_h", "rods", "height_max", "height_p99", "height_mean_top",
                "radius_max", "radius_p95", "footprint_area", "cell_bonds",
                "substrate_bonds", "S", "eps_base", "eps_upper", "wall_s")


def colony_stats(st, p0, p1, cx, y_floor, eps, S, wall):
    """One row of the colony's size history. Heights are of the rod
    surfaces above the agar (centre + R_ROD): the highest, the 99th
    percentile, and the mean of the top surface over the footprint (on
    the HMAP_BIN grid). Radii are of rod centres about the colony's centre
    of mass in x-z: the farthest and the 95th percentile. footprint_area
    is the covered area of the HMAP_BIN grid (um^2)."""
    top = cx[:, 1] - y_floor + R_ROD
    com = cx[:, [0, 2]].mean(axis=0)
    r = np.hypot(cx[:, 0] - com[0], cx[:, 2] - com[1])
    h, _ = top_surface(p0, p1, y_floor, colony_lim(p0, p1))
    base = top < 3 * R_ROD
    return dict(t_h=float(st["time"]) / 3600, rods=len(cx),
                height_max=float(top.max()),
                height_p99=float(np.percentile(top, 99)),
                height_mean_top=float(np.nanmean(h)),
                radius_max=float(r.max()), radius_p95=float(np.percentile(r, 95)),
                footprint_area=float(np.isfinite(h).sum() * HMAP_BIN ** 2),
                cell_bonds=int(st["bond_counts"].get("site", 0)),
                substrate_bonds=surface_bonds(st), S=float(S),
                eps_base=float(eps[base].mean()) if base.any() else np.nan,
                eps_upper=float(eps[~base].mean()) if (~base).any() else np.nan,
                wall_s=float(wall))


def save_history(history):
    """history.npz and history.csv in DATA, rewritten at every report so
    a run that is stopped early still leaves its curves behind. Includes
    the run's SITES and SLOTS so scans can be collected from the files."""
    cols = {k: np.array([row[k] for row in history]) for k in HISTORY_KEYS}
    np.savez(DATA / "history.npz", sites=SITES, slots=SLOTS, **cols)
    with open(DATA / "history.csv", "w") as f:
        f.write(f"# SITES={SITES} SLOTS={SLOTS}\n" + ",".join(HISTORY_KEYS) + "\n")
        for row in history:
            f.write(",".join(f"{row[k]:.6g}" for k in HISTORY_KEYS) + "\n")


def colony_lim(p0, p1):
    return max(np.abs(np.r_[p0[:, [0, 2]], p1[:, [0, 2]]]).max() * 1.06, 10.0)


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


def _save(anim, out):
    from matplotlib import animation
    anim.save(out, writer=animation.FFMpegWriter(
        fps=ANIM_FPS, bitrate=3600,
        extra_args=["-preset", "veryfast", "-pix_fmt", "yuv420p"]))
    print(f"animation -> {out}")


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


def animate_ridges(frames, series, lim):
    """Left: top-surface height above the agar, smoothed over RIDGE_SMOOTH
    um (the dome kept). Right, as in the original: the same smoothed
    surface with the dome removed (ridges red, troughs blue). Each panel
    keeps one colour scale for all frames: the left from the highest
    smoothed surface of the run, the right from the last third."""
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
        t, a, b, n_bonds, eps, S, ids = frames[i]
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


def main():
    global SITES, SLOTS, OUT, DATA, FIGS, ANIM
    ap = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    ap.add_argument("--hours", type=float, default=T_END / 3600,
                    help=f"simulated hours (default {T_END/3600:g})")
    ap.add_argument("--sites", type=int, default=None,
                    help=f"binding sites per spine (default {SITES})")
    ap.add_argument("--slots", type=int, default=None,
                    help=f"bonds per site (default {SLOTS}); giving --sites or "
                         f"--slots sends output to "
                         f"sitebonds_ridges_vivarium_<SITES>x<SLOTS>/")
    args = ap.parse_args()
    if args.sites is not None or args.slots is not None:
        SITES = args.sites if args.sites is not None else SITES
        SLOTS = args.slots if args.slots is not None else SLOTS
        OUT = HERE / f"sitebonds_ridges_vivarium_{SITES}x{SLOTS}"
        DATA, FIGS, ANIM = OUT / "data", OUT / "figures", OUT / "animations"
    print(f"SITES={SITES} SLOTS={SLOTS} -> {OUT}")
    for d in (DATA, FIGS, ANIM):
        d.mkdir(parents=True, exist_ok=True)
    run_colony(args.hours * 3600)


if __name__ == "__main__":
    main()
