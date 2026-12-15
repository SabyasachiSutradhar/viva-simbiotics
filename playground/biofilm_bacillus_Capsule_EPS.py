#!/usr/bin/env python3
"""
VARIANT: updated mode, 3 sites x 3 slots, with the EPS CAPSULE.

Standalone: edit the constants below, then run it.
    .venv/bin/python playground/biofilm_bacillus_Capsule_EPS.py
    .venv/bin/python playground/biofilm_bacillus_Capsule_EPS.py --hours 2
    .venv/bin/python playground/biofilm_bacillus_Capsule_EPS.py --rmax 0.10 --half 0.25

The agar-plate biofilm toy model, run as a VIVARIUM (process-bigraph)
COMPOSITE of two processes wired through stores:

    simbiotics  SimbioticsProcess (Process, interval CONTROL_DT): the Rust
                World - rods, collisions, site_adhesion bonds, substrate
                bonds, growth, division AND the eps_capsule shell.
    biology     PlateNutrientEPS (Step): the well-mixed plate, the per-cell
                growth factor, Monod growth, the EPS diversion fraction and
                the EPS synthesis rate.

    stores/time, agent_ids, agent_ends, agent_masses    simbiotics -> biology
    stores/cell_growth_rates, cell_eps_levels,
           cell_eps_synthesis_rates                      biology -> simbiotics
    stores/plate_level, cell_eps, bond_counts, ...       read by this script

WHAT IS NEW HERE, AGAINST THE SiteBonds RUNS
--------------------------------------------
The four SiteBonds / EndBonds scripts have no matrix: a bond rests at body
contact, 2 R_ROD, and two cells that are not bonded are stopped by the stiff
body collision at the same distance. The colony therefore packs at the
density of bare rods, and the only thing EPS does is scale bond strength.

This run gives every cell a real matrix shell. Three things change.

  1. SYNTHESIS IS PAID FOR.  PlateNutrientEPS now DIVERTS carbon rather than
     conjuring matrix for free:

         uptake_i = mu_max * monod_i * f_i * m_i
         growth_i = (1 - eps_i) * uptake_i      -> biomass
         synth_i  = eps_i * uptake_i * EPS_YIELD -> matrix
         plate   -= sum_i uptake_i * dt

     so a cell that invests in matrix grows more slowly, and the plate empties
     at the same rate either way. Because eps_i rises as the nutrient falls
     while uptake_i falls with it, the synthesis RATE peaks at intermediate
     stress and goes to zero at both ends. A well-fed cell spends little on
     matrix; a wholly starved cell has nothing to spend.

  2. THE SHELL IS A DENSITY, NOT AN AMOUNT.  The engine keeps the accumulated
     amount E and derives the shell from the amount per unit of the cell's own
     surface:

         A     = 2 pi r L + 4 pi r^2          L = spine length
         sigma = E / A
         r_eps = R_EPS_MAX * sigma^h / (EPS_HALF^h + sigma^h)

     A growing cell therefore DILUTES its own shell, and a starved cell that
     is barely growing keeps a thick one even at a modest synthesis rate.
     That is the second, mechanical route by which starvation thickens the
     matrix, and it is independent of route 1 above.

  3. THE SHELL SETS BOTH SIDES OF THE CONTACT.  R_eff = r + r_eps drives a
     soft repulsion (K_EPS, well below the body contact at COLLISION_K) and
     the rest length of every site_adhesion bond. Two cells therefore settle
     at R_eff_a + R_eff_b whether they arrive from inside or from outside,
     and the gap between them IS the matrix. Validated in
     Validation/F_forces/F18_eps_capsule (26/26 checks).

  The shell changes the standoff and NOTHING else. Drag, node mass, volume,
  the buoyant weight and the division threshold all still come from
  body.radius(), so a capsuled cell sediments and diffuses exactly like a bare
  one of the same body size (F18 check 5, with positive controls).

TWO PARAMETER CHANGES THIS FORCES, WORTH READING BEFORE YOU SCAN
----------------------------------------------------------------
  * SITE_RANGE.  A bond breaks beyond SITE_RANGE. With a saturated shell two
    cells rest at 2 (R_ROD + R_EPS_MAX) = 1.10 um, which is past the 1.0 um
    the SiteBonds runs use, so the bonds would snap exactly where the matrix
    is thickest. SITE_RANGE is raised to 1.4 um here: still "nearest
    neighbours only" in the capsuled geometry, with 0.3 um of margin.
  * N_PLATE and GRAVITY are NOT retuned here, and they probably should be.
    An inflated effective radius packs the colony more loosely, so for the
    same nutrient budget the colony spreads further and stands taller than
    the SiteBonds runs. Those two are the recalibration knobs; this script
    leaves them at the SiteBonds values so the first run is a clean
    like-for-like comparison, and prints the packing numbers you need to
    retune them.

TUNING EPS_HALF
---------------
sigma is an EPS amount (engine mass units, density 1 so mass = volume in
um^3) per um^2 of cell surface, and its scale follows from the model rather
than from a measurement:

    at steady state  dE/dm = synth/growth = eps_i / (1 - eps_i) * EPS_YIELD
    so  sigma ~ m/A * eps_i/(1 - eps_i)  and with m/A ~ 0.2 um for these rods

    bottom layer   eps ~ 0.14   ->  sigma ~ 0.03
    second layer   eps ~ 0.43   ->  sigma ~ 0.15
    third layer    eps ~ 0.79   ->  sigma ~ 0.75  (approached slowly: the
                                    cell is barely growing, so it is still
                                    climbing out of what it inherited)

EPS_HALF is set to 0.15, the middle of that range on a log scale, so the
shell is thin at the productive base and thick on the starved top rather than
saturated or absent everywhere. If your run comes out with every cell on one
side of the switch, the figure `capsule_state.svg` panel B shows the sigma
histogram with EPS_HALF marked: move EPS_HALF onto the body of that
histogram, or rescale the whole thing with EPS_YIELD, which multiplies sigma
without touching the diversion.

WHAT A 3.5 h RUN AT THESE DEFAULTS ACTUALLY DOES (462 rods, measured)
---------------------------------------------------------------------
The colony goes multilayer at about 1.7 h and reaches 4.2 um. The base shell
plateaus early, as it should, because a well-fed cell both diverts little and
dilutes fast; the upper shell is still climbing at the end, because a starved
cell does neither:

    t (h)   1.0     1.7     2.3     3.0     3.5
    base    0.020   0.023   0.024   0.025   0.025   um   (plateaued)
    upper     -     0.026   0.035   0.041   0.042   um   (still rising)
    sigma95 0.027   0.032   0.047   0.079   0.091        (still rising)

So the stratification is real and in the right direction, but at 3.5 h it is
only a factor of 1.7 and both shells are far below R_EPS_MAX: the mean
effective radius is 0.434 um, a 1.08x inflation. Carry it to 6 h and the gap
widens, because sigma_upper is still on the steep part while sigma_base has
stopped.

If you want a sharper base-to-top contrast than that, the knob is SHELL_HILL,
not EPS_HALF. Lowering EPS_HALF moves every cell right along the same curve
and thickens both ends, which barely changes their ratio; raising SHELL_HILL
steepens the curve between them. With sigma_base and sigma_upper a factor of
3 apart and EPS_HALF at their geometric mean, the shell ratio is 1.7 at
SHELL_HILL = 1, 3.0 at 2, and 5.2 at 3.

MODEL (unchanged from the SiteBonds runs except where said above)
-----
Cells are rods (r = 0.4 um, spine 2.0 um at birth) growing flat on an agar
floor at y = y_floor; the top view is the x-z plane.

  Nutrient    One plate-wide pool. S(t) = (what is left) / N_PLATE is the
              same under every cell; a cell at height y sees
                  n = S(t) * exp(-max(y - y_floor - R_ROD, 0) / DECAY)
              and grows at MU_MAX * n/(KS + n) * f, f ~ N(1, GROWTH_CV).
  Diversion   eps = EPS_MIN_FRAC + (1 - EPS_MIN_FRAC) (1 - monod)^EPS_HILL,
              the fraction of uptake spent on matrix. It also scales
              site_adhesion bond strength, as before.
  Capsule     eps_capsule: shell R_EPS_MAX, half-density EPS_HALF, Hill
              SHELL_HILL, spring K_EPS. See above.
  Cell-cell   site_adhesion (sitebonds.rs): SITES sites per spine, SLOTS
  bonds       bonds per site, attach at BOND_RATE * e below SITE_RANGE, pull
              with CELL_SPRING_K * e * max(d - rest, 0) where rest is now
              R_eff_a + R_eff_b, detach at K0 * exp(F / F0).
  Substrate   Up to MAX_SUB_BONDS_PER_CAP springs per end cap to the agar.
  Motion      "mode": "updated": overdamped Langevin. Slender-body drag at
              VISCOSITY, thermal noise at TEMPERATURE, downward push
              DELTA_RHO * V * g (docs/SPEC.md, Model mode).

OUTPUT (under playground/capsule_eps_plate/)
------
    figures/capsule_state.svg/.png   THE capsule figure:
                                     A shell thickness and sigma vs height
                                     B sigma histogram with EPS_HALF marked
                                       (the tuning aid)
                                     C carbon budget: plate drawn, biomass
                                       made, matrix made, and their closure
                                     D shell thickness and standoff over
                                       time, base layer against upper layers
    figures/nutrient_layers.svg/.png S(t), and EPS / growth vs height
    figures/ridge_map.svg/.png       final height map: raw, dome removed,
                                     dome removed and smoothed
    figures/ring_spectra.svg/.png    height around rings at 0.5 and 0.75 R,
                                     power vs wavelength, and over time
    figures/bacillus_density.svg/.png  rods per column from above
    animations/bacillus_ridges.mp4   smoothed height, and the dome removed
    animations/bacillus_top_shell.mp4 top view, rods drawn at r + r_eps so
                                     the matrix is visible, coloured by shell
    data/history.npz, history.csv    every REPORT_DT, rewritten as it runs
    data/colony.npz                  final rods, shells, height maps, S(t)
    data/tracked_cells.npz           centres of the seed cells over time

RUN
---
    .venv/bin/python playground/biofilm_bacillus_Capsule_EPS.py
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

OUT = HERE / "capsule_eps_plate"

# =============================================================================
# PARAMETERS
# =============================================================================
# --- cells -------------------------------------------------------------------
R_ROD = 0.4              # um, rod radius (the BODY: drag, mass, weight, division)
L_BIRTH = 2.0            # um, spine length at birth (2.8 um end to end)
DT = 0.025               # s, engine timestep. Updated mode refuses a step at
                         # or above gamma_min / k_max; here that is the end-cap
                         # drag 6.69 pN s/um over the spine spring 200, so
                         # 0.0334 s. K_EPS is far below both and does not
                         # tighten it. The loader prints the limit if passed.

# --- nutrient ----------------------------------------------------------------
N0 = 1.0                 # agar nutrient level at t = 0
DECAY = 0.50             # um, fall-off of nutrient with height above the
                         # bottom layer (layers are 2 R_ROD = 0.8 um apart,
                         # a little more once the shells push them apart)
KS = 0.15                # Monod half-saturation
MU_MAX = np.log(2) / 1200.0   # 1/s, 20 min doubling at saturation
N_PLATE = 1e6            # biomass the whole plate can feed. NOT retuned for
                         # the capsule: see the header.

# --- growth-rate variability -------------------------------------------------
GROWTH_CV = 0.15         # each cell grows at MU * f, f ~ N(1, GROWTH_CV)
                         # (clipped 0.5-1.5), drawn at birth and kept for life
DIVISION_DROP = 0.7      # a cell whose mass falls below this fraction of its
                         # last value has divided: redraw its f

# --- EPS diversion (PlateNutrientEPS) ----------------------------------------
EPS_MIN_FRAC = 0.01      # fraction of uptake diverted at saturating nutrient
EPS_HILL = 1.0           # Hill exponent of the diversion in (1 - monod)
EPS_YIELD = 1.0          # EPS amount made per unit of diverted carbon. This
                         # is the single knob that rescales sigma without
                         # touching the diversion or the plate budget.

# --- the EPS capsule (eps_capsule) -------------------------------------------
R_EPS_MAX = 0.15         # um, the thickest shell a cell can grow. The
                         # effective radius is therefore at most 0.55 um,
                         # 37% above the body, which is what loosens the
                         # packing. Lower it to stay nearer the SiteBonds
                         # geometry; raise it for a matrix-dominated colony.
EPS_HALF = 0.15          # EPS per um^2 at which the shell is half grown.
                         # See TUNING EPS_HALF in the header.
SHELL_HILL = 1.0         # Hill exponent of the shell in sigma. 1 is a gentle
                         # saturating rise; raise it for a sharper switch
                         # between a bare base and a capsuled top.
K_EPS = 5.0              # pN/um, the shell spring. Soft against the body
                         # contact (COLLISION_K = 100) so the matrix is
                         # squeezable and the body is not, and the engine
                         # refuses K_EPS above COLLISION_K outright.

# --- cell-cell bonds (site_adhesion) -----------------------------------------
SITES = 3                # binding sites along a spine (ends + middle)
SLOTS = 3                # bonds per site
SITE_RANGE = 1.4         # um. MUST exceed 2 (R_ROD + R_EPS_MAX) = 1.10 um,
                         # the standoff of two saturated cells, or bonds snap
                         # exactly where the matrix is thickest. See header.
CELL_SPRING_K = 0.10     # spring constant of each bond at e = 1 (k = K * e)
BOND_RATE = 10.0         # 1/s per free pair of sites at e = 1
BOND_CHECK_DT = 1.0      # s between searches for new bonds
K0 = 0.0001              # 1/s, detachment rate of an unloaded bond
F0 = 100.0               # characteristic detachment force

# --- substrate bonds ---------------------------------------------------------
SUB_SPRING = 0.1
SUB_RATE = 10.0          # 1/s
SUB_EXTENSION = 0.75
MAX_SUB_BONDS_PER_CAP = 1

# --- other mechanics ---------------------------------------------------------
COLLISION_K = 100.0
# --- dynamics block ("mode": "updated") --------------------------------------
VISCOSITY = 1.0          # pN s/um^2 (water 0.001). A rod end cap's drag along
                         # the axis is 5.0 pN s/um, across it 6.1.
TEMPERATURE = 0          # K, thermal noise (0 switches it off)
GRAVITY = 0.005 + 6.9e-4  # pN/um^3, the downward push per unit VOLUME. NOT
                         # retuned for the capsule: see the header.
DELTA_RHO = GRAVITY / 9.81e-6   # the same force expressed as a density
                         # difference (kg/m^3)

# --- run ---------------------------------------------------------------------
BOX_XZ = 350.0           # um, box width (x and z)
BOX_Y = 50.0             # um, box height
SEED_N = 5               # rods at t = 0 ...
SEED_RADIUS = 10.0       # ... in a disc of this radius (um)
SEED = 1
THREADS = 2              # measured on the 3.5 h / 462 rod case, M1 Pro
                         # (6 performance + 2 efficiency cores): 1 -> 258 s,
                         # 2 -> 194 s, 4 -> 196 s, 6 -> 228 s, 8 -> 263 s.
                         # It plateaus at 2 and then goes backwards, because
                         # the force loops chunk rods evenly and the join
                         # waits on whichever chunk landed on an efficiency
                         # core. Results do not depend on this: chunks are
                         # summed in a fixed order whatever the count, which
                         # results_do_not_depend_on_thread_count pins.
T_END = 6 * 3600.0       # s
MAX_RODS = 80000
MAX_WALL_S = 12 * 3600   # s of wall-clock time
CONTROL_DT = 20.0        # s between nutrient / growth / EPS updates
REPORT_DT = 120.0        # s between log lines
BIN = 1                  # um, bin of the density figure

# --- animation ---------------------------------------------------------------
MAKE_ANIMATION = True
FRAME_DT = 180.0         # s of simulated time per frame
ANIM_FPS = 12
GREY_ALPHA = 0.5
HMAP_BIN = 1.0           # um, bin of the top-surface height map
RADIAL_BIN = 2.0         # um, ring width for the azimuthal mean height
RIDGE_SMOOTH = 1         # um, Gaussian width that hides single-rod speckle
RING_FRACS = (0.5, 0.75)
RING_BAND = 4.0          # um, radial width averaged along each ring
TRACK_COLORS = ["#E6194B", "#3CB44B", "#4363D8", "#F58231", "#911EB4"]

plt.rcParams.update({
    "svg.fonttype": "none",
    "font.family": ["Arial", "Liberation Sans", "Helvetica", "DejaVu Sans"],
    "font.size": 12, "axes.labelsize": 12, "axes.titlesize": 12,
    "xtick.labelsize": 12, "ytick.labelsize": 12,
    "xtick.direction": "in", "ytick.direction": "in",
    "xtick.top": True, "ytick.right": True, "axes.linewidth": 0.9,
})

DATA = OUT / "data"
FIGS = OUT / "figures"
ANIM = OUT / "animations"


# =============================================================================
# THE CAPSULE, IN NUMPY
# =============================================================================
# These three mirror simbiotics_core::capsule exactly. They are used ONLY to
# predict and to plot: every shell the figures show is the engine's own,
# read back through cell_eps_radii(). Nothing here feeds the simulation.
def surface_area(l_spine):
    """A capped cylinder's surface: the barrel plus the two hemispheres."""
    return 2 * np.pi * R_ROD * np.maximum(l_spine, 0.0) + 4 * np.pi * R_ROD ** 2


def shell_thickness(sigma):
    """The Hill shell, r_eps(sigma), saturating at R_EPS_MAX."""
    s = np.maximum(np.asarray(sigma, dtype=float), 0.0) ** SHELL_HILL
    return R_EPS_MAX * s / (EPS_HALF ** SHELL_HILL + s)


def nutrient(y, y_floor, S):
    """Nutrient at centre height y: the plate level S, falling off with the
    height above the bottom layer (centres at y_floor + R_ROD)."""
    above = np.maximum(np.asarray(y) - y_floor - R_ROD, 0.0)
    return S * np.exp(-above / DECAY)


def eps_level(monod):
    """The fraction of uptake a cell diverts to matrix."""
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
        "threads": THREADS,
        "forces": [
            # rod-rod body contacts, segment to segment: the hard core
            {"type": "collisions_complete", "k": COLLISION_K},
            # the matrix shell: a soft standoff OUTSIDE the body contact, and
            # the rest length of every site_adhesion bond
            {"type": "eps_capsule", "r_max": R_EPS_MAX, "half": EPS_HALF,
             "hill": SHELL_HILL, "stiffness": K_EPS},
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
    alignment has to emerge rather than be imposed. Spacing allows for the
    shell even though every cell starts with E = 0 and so no shell at all."""
    spacing = (L_BIRTH + 2 * (R_ROD + R_EPS_MAX)) * 1.25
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
SIM_OUTPUTS = ("time", "population", "total_mass", "agent_ids", "agent_masses",
               "agent_ends", "bond_counts")
# cell_eps_synthesis_rates is the NEW wire: the matrix the capsule integrates.
# It is NOT cell_eps_rates, which spawns free EPS particles (the passive-EPS
# run) and is unused here.
BIO_OUTPUTS = ("cell_growth_rates", "cell_eps_levels",
               "cell_eps_synthesis_rates", "plate_level", "cell_eps")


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
                       "cell_eps_levels": ["stores", "cell_eps_levels"],
                       "cell_eps_synthesis_rates":
                           ["stores", "cell_eps_synthesis_rates"]},
            "outputs": {k: ["stores", k] for k in SIM_OUTPUTS},
        },
        "biology": {
            "_type": "step", "address": "local:PlateNutrientEPS",
            "config": {"n0": N0, "n_plate": N_PLATE, "decay": DECAY, "ks": KS,
                       "mu_max": MU_MAX, "r_rod": R_ROD, "y_floor": y_floor,
                       "eps_min_frac": EPS_MIN_FRAC, "eps_hill": EPS_HILL,
                       "eps_yield": EPS_YIELD,
                       "growth_cv": GROWTH_CV, "division_drop": DIVISION_DROP,
                       "control_dt": CONTROL_DT, "seed": SEED + 1},
            "inputs": {k: ["stores", k] for k in
                       ("time", "agent_ids", "agent_ends", "agent_masses")},
            "outputs": {k: ["stores", k] for k in BIO_OUTPUTS},
        },
        "stores": {},
    }


def store_rods(st):
    """End caps (p0, p1), diversion levels and ids of the rods in the stores."""
    e = np.array(st["agent_ends"], dtype=float).reshape(-1, 2, 3)
    return (e[:, 0, :], e[:, 1, :], np.asarray(st["cell_eps"], dtype=float),
            np.array([int(i) for i in st["agent_ids"]], dtype=np.int64))


def capsule_state(w, ids, p0, p1):
    """The engine's own shell, read back: (r_eps, E, sigma) per cell, in the
    store's `ids` order.

    SimbioticsProcess has no capsule output port, so this reads the World
    directly, exactly as the SiteBonds runs read site_bond_points(). It is a
    read, and it is safe here because the store and the World were filled by
    the same readout: the biology step between them sets rates, which cannot
    create or destroy a cell. The reorder below is belt and braces, and the
    length check catches it if that ever stops being true."""
    wid = [int(i) for i in w.cell_ids()]
    if len(wid) != len(ids):
        raise RuntimeError(
            f"the World holds {len(wid)} cells but the store holds {len(ids)}")
    r_eps = np.asarray(w.cell_eps_radii(), dtype=float)
    amount = np.asarray(w.cell_eps_amounts(), dtype=float)
    if wid != list(ids):
        pos = {c: j for j, c in enumerate(wid)}
        idx = np.array([pos[int(c)] for c in ids], dtype=int)
        r_eps, amount = r_eps[idx], amount[idx]
    sigma = amount / surface_area(np.linalg.norm(p1 - p0, axis=1))
    return r_eps, amount, sigma


# =============================================================================
# THE TOP SURFACE
# =============================================================================
def top_surface(p0, p1, y_floor, lim, r_eps=None):
    """Height of the colony top above the agar on a HMAP_BIN grid over
    [-lim, lim]^2: the highest cell surface over each bin, sampling 7 points
    along every spine. NaN where there are no cells. Returned as [z, x] for
    imshow.

    `r_eps` adds each cell's own shell, so the surface is the top of the
    MATRIX; without it, the top of the bodies. The figures show the matrix
    surface, which is what a microscope or a profilometer would see."""
    edges = np.arange(-lim, lim + HMAP_BIN, HMAP_BIN)
    n = len(edges) - 1
    s = np.linspace(0.0, 1.0, 7)[None, :, None]
    pts = (1 - s) * p0[:, None, :] + s * p1[:, None, :]      # (rods, 7, 3)
    top = R_ROD + (0.0 if r_eps is None else np.asarray(r_eps, float))
    top = np.broadcast_to(np.atleast_1d(top)[:, None], pts.shape[:2]).reshape(-1)
    pts = pts.reshape(-1, 3)
    i = np.clip(((pts[:, 0] + lim) / HMAP_BIN).astype(int), 0, n - 1)
    k = np.clip(((pts[:, 2] + lim) / HMAP_BIN).astype(int), 0, n - 1)
    h = np.full((n, n), -np.inf)
    np.maximum.at(h, (k, i), pts[:, 1] - y_floor + top)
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
    """Height along the ring of radius r0 (um) about centre: the mean of the
    occupied bins within RING_BAND / 2 of r0, in angular bins about 1 um of
    arc long. Empty angular bins take the ring mean (0 after the dome is
    removed)."""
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
    """For every frame, on one common grid: the raw and smoothed dome-removed
    maps, the colony centre, radius and highest point. The surface includes
    each cell's shell."""
    lim = colony_lim(frames[-1][1], frames[-1][2])
    out = []
    for f in frames:
        t, a, b = f[0], f[1].astype(float), f[2].astype(float)
        h, edges = top_surface(a, b, y_floor, lim, r_eps=f[7].astype(float))
        raw = remove_dome(h, edges)
        c = colony_centre(h, edges)
        out.append(dict(t=t, raw=raw, smooth=smooth(raw), height=smooth(h),
                        centre=c, R=colony_radius(h, edges, c),
                        hmax=float(np.nanmax(h)), edges=edges))
    return lim, out


def colony_lim(p0, p1):
    return max(np.abs(np.r_[p0[:, [0, 2]], p1[:, [0, 2]]]).max() * 1.06, 10.0)


# =============================================================================
# THE RUN
# =============================================================================
def run_colony(t_end):
    y_floor = -BOX_Y / 2
    sim = pb.Composite({"state": colony_composite(y_floor)}, core=build_core())
    w = sim.state["simbiotics"]["instance"].world       # read only
    plate = sim.state["biology"]["instance"]            # read only, at the end
    st = sim.state["stores"]
    sim.run(0.0)                       # runs the step on the seeded rods
    tracked = [int(i) for i in st["agent_ids"]][:len(TRACK_COLORS)]
    mass0 = float(st["total_mass"])
    print(f"composite: SimbioticsProcess (interval {CONTROL_DT:g} s) + "
          f"PlateNutrientEPS step")
    print(f"seeded {len(tracked)} rods flat in a {SEED_RADIUS:g} um disc; "
          f"well-mixed plate holding {N_PLATE:g} biomass")
    print(f"capsule: r_max {R_EPS_MAX:g} um, half {EPS_HALF:g}/um^2, "
          f"hill {SHELL_HILL:g}, k {K_EPS:g} pN/um, yield {EPS_YIELD:g}; "
          f"saturated standoff {2*(R_ROD+R_EPS_MAX):.2f} um "
          f"vs site range {SITE_RANGE:g} um\n")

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
        p0, p1, div, ids = store_rods(st)
        if len(div) != len(ids):
            raise RuntimeError("PlateNutrientEPS did not run on the current rods")
        r_eps, amount, sigma = capsule_state(w, ids, p0, p1)
        S_now = float(st["plate_level"])
        s_hist.append((t, S_now))
        cx = 0.5 * (p0 + p1)
        rad = np.hypot(cx[:, 0], cx[:, 2])
        if rad.max() > 0.88 * BOX_XZ / 2:
            stop = "colony reached the box wall"; break
        n_site = int(st["bond_counts"].get("site", 0))
        if MAKE_ANIMATION and t >= next_frame:
            frames.append((t, p0.astype(np.float32), p1.astype(np.float32),
                           n_site, div.astype(np.float32), S_now, ids,
                           r_eps.astype(np.float32)))
            next_frame += FRAME_DT
        if t >= next_report:
            h = cx[:, 1] - y_floor
            base = h < 2 * R_ROD
            print(f"  t = {t/3600:5.2f} h   rods {len(ids):6d}"
                  f"   height {h.max():5.1f} um"
                  f"   radius {rad.max():5.1f} um   S {S_now:5.3f}"
                  f"   r_eps base {_m(r_eps[base]):5.3f} /"
                  f" upper {_m(r_eps[~base]):5.3f} um"
                  f"   sigma {_m(sigma):6.3f}"
                  f"   cell bonds {n_site}"
                  f"   substrate bonds {surface_bonds(st)}", flush=True)
            history.append(colony_stats(st, p0, p1, cx, y_floor, div, S_now,
                                        r_eps, amount, sigma, mass0,
                                        time.time() - t0))
            save_history(history)
            next_report += REPORT_DT
        sim.run(CONTROL_DT)            # simbiotics advances, then the step

    p0, p1, div, ids = store_rods(st)
    r_eps, amount, sigma = capsule_state(w, ids, p0, p1)
    cx = 0.5 * (p0 + p1)
    t = float(st["time"])
    print(f"\nstopped ({stop or 't_end'}): {len(cx)} rods, "
          f"{t/3600:.2f} h in {time.time()-t0:.0f} s wall")
    bc = st["bond_counts"]
    print(f"cell bonds {int(bc.get('site', 0))} ({int(bc.get('site_formed', 0))} "
          f"formed, {int(bc.get('site_ended', 0))} ended); "
          f"substrate bonds {surface_bonds(st)}")
    report_budget(st, amount, mass0)
    report_packing(r_eps)

    bonds = np.array(w.site_bond_points(), dtype=float).reshape(-1, 2, 3)
    n_fin = nutrient(cx[:, 1], y_floor, plate.level)
    monod_fin = n_fin / (KS + n_fin)
    final_div = eps_level(monod_fin)
    lim = colony_lim(p0, p1)
    h, edges = top_surface(p0, p1, y_floor, lim, r_eps=r_eps)
    h_body, _ = top_surface(p0, p1, y_floor, lim)
    ridge = remove_dome(h, edges)
    s_hist = np.array(s_hist)
    np.savez_compressed(DATA / "colony.npz", p0=p0, p1=p1, t=t, ids=ids,
                        box_xz=BOX_XZ, bond_points=bonds,
                        eps_levels=final_div, r_eps=r_eps, eps_amount=amount,
                        sigma=sigma, top_height=h, top_height_bodies=h_body,
                        ridge_height=ridge, hmap_edges=edges, S_t=s_hist,
                        r_rod=R_ROD, r_eps_max=R_EPS_MAX, eps_half=EPS_HALF,
                        shell_hill=SHELL_HILL, k_eps=K_EPS,
                        eps_yield=EPS_YIELD)
    if frames:
        tr_t, tr_c = track_paths(frames, tracked)
        np.savez_compressed(DATA / "tracked_cells.npz", ids=np.array(tracked),
                            t=tr_t, centres=tr_c, y_floor=y_floor)
    figure_capsule_state(history, cx, y_floor, r_eps, sigma)
    figure_nutrient_layers(s_hist, cx, y_floor, final_div, monod_fin)
    figure_ridges(h, ridge, edges, t / 3600)
    figure_colony(cx, t / 3600, len(cx))
    if frames:
        lim, series = ridge_series(frames, y_floor)
        figure_ring_spectra(series)
        if MAKE_ANIMATION:
            animate_ridges(frames, series, lim)
            animate(frames, y_floor, tracked)


def _m(a):
    """Mean of a possibly empty selection, as NaN rather than a warning."""
    return float(np.mean(a)) if len(a) else float("nan")


def surface_bonds(st):
    """Substrate (agar) bonds, from the SimbioticsProcess bond_counts."""
    return int(st["bond_counts"].get("cell_surface", 0))


def report_budget(st, amount, mass0):
    """Does the carbon add up? The plate hands out `drawn`; the cells turn
    (1 - eps) of it into biomass and eps of it into matrix. The two should
    account for the draw. They will not match to the last digit, because
    `constant_growth`'s per-step `deviation` of 0.1 is multiplicative noise
    on the realised growth, zero mean but not zero variance; a closure within
    a percent or two over a whole colony is the expected result, and a large
    gap means something else is wrong."""
    drawn = N_PLATE * (N0 - float(st["plate_level"])) / N0
    made = float(st["total_mass"]) - mass0
    matrix = float(np.sum(amount)) / max(EPS_YIELD, 1e-12)
    gap = drawn - made - matrix
    rel = 100.0 * gap / drawn if drawn > 0 else float("nan")
    print(f"carbon: plate gave {drawn:.1f}, biomass {made:.1f} + "
          f"matrix {matrix:.1f} = {made + matrix:.1f}  "
          f"(unaccounted {gap:.2f}, {rel:+.2f}%)")
    print(f"        matrix is {100.0 * matrix / max(made + matrix, 1e-12):.1f}% "
          f"of everything the colony built")


def report_packing(r_eps):
    """The numbers you need to retune N_PLATE and GRAVITY, which this script
    deliberately leaves at the SiteBonds values. A cell takes up a volume
    that goes as the cube of its effective radius, so the mean inflation
    below is roughly the factor by which the colony is looser than the bare
    SiteBonds run at the same biomass."""
    if not len(r_eps):
        return
    f = (R_ROD + r_eps) / R_ROD
    print(f"packing: effective radius {R_ROD + r_eps.mean():.3f} um mean "
          f"({R_ROD + r_eps.min():.3f} to {R_ROD + r_eps.max():.3f}), "
          f"inflation {f.mean():.3f}x -> volume {np.mean(f ** 3):.2f}x")


HISTORY_KEYS = ("t_h", "rods", "height_max", "height_p99", "height_mean_top",
                "radius_max", "radius_p95", "footprint_area", "cell_bonds",
                "substrate_bonds", "S", "div_base", "div_upper",
                "r_eps_mean", "r_eps_base", "r_eps_upper",
                "sigma_mean", "sigma_p05", "sigma_p95",
                "eps_amount_total", "biomass", "drawn", "wall_s")


def colony_stats(st, p0, p1, cx, y_floor, div, S, r_eps, amount, sigma,
                 mass0, wall):
    """One row of the colony's history.

    Heights are of the MATRIX surface above the agar (centre + r + r_eps):
    the highest, the 99th percentile, and the mean of the top surface over
    the footprint on the HMAP_BIN grid. Radii are of rod centres about the
    colony's centre of mass in x-z. `base` is the bottom layer, the cells
    that see the full plate level and so build the thinnest shells."""
    top = cx[:, 1] - y_floor + R_ROD + r_eps
    com = cx[:, [0, 2]].mean(axis=0)
    r = np.hypot(cx[:, 0] - com[0], cx[:, 2] - com[1])
    h, _ = top_surface(p0, p1, y_floor, colony_lim(p0, p1), r_eps=r_eps)
    base = (cx[:, 1] - y_floor) < 2 * R_ROD
    return dict(t_h=float(st["time"]) / 3600, rods=len(cx),
                height_max=float(top.max()),
                height_p99=float(np.percentile(top, 99)),
                height_mean_top=float(np.nanmean(h)),
                radius_max=float(r.max()), radius_p95=float(np.percentile(r, 95)),
                footprint_area=float(np.isfinite(h).sum() * HMAP_BIN ** 2),
                cell_bonds=int(st["bond_counts"].get("site", 0)),
                substrate_bonds=surface_bonds(st), S=float(S),
                div_base=_m(div[base]), div_upper=_m(div[~base]),
                r_eps_mean=float(r_eps.mean()),
                r_eps_base=_m(r_eps[base]), r_eps_upper=_m(r_eps[~base]),
                sigma_mean=float(sigma.mean()),
                sigma_p05=float(np.percentile(sigma, 5)),
                sigma_p95=float(np.percentile(sigma, 95)),
                eps_amount_total=float(amount.sum()),
                biomass=float(st["total_mass"]) - mass0,
                drawn=float(N_PLATE * (N0 - S) / N0),
                wall_s=float(wall))


def save_history(history):
    """history.npz and history.csv in DATA, rewritten at every report so a run
    that is stopped early still leaves its curves behind. The capsule
    parameters travel with the file so scans can be collected from it."""
    cols = {k: np.array([row[k] for row in history]) for k in HISTORY_KEYS}
    np.savez(DATA / "history.npz", sites=SITES, slots=SLOTS,
             r_eps_max=R_EPS_MAX, eps_half=EPS_HALF, shell_hill=SHELL_HILL,
             k_eps=K_EPS, eps_yield=EPS_YIELD, site_range=SITE_RANGE, **cols)
    with open(DATA / "history.csv", "w") as f:
        f.write(f"# SITES={SITES} SLOTS={SLOTS} R_EPS_MAX={R_EPS_MAX} "
                f"EPS_HALF={EPS_HALF} SHELL_HILL={SHELL_HILL} K_EPS={K_EPS} "
                f"EPS_YIELD={EPS_YIELD} SITE_RANGE={SITE_RANGE}\n")
        f.write(",".join(HISTORY_KEYS) + "\n")
        for row in history:
            f.write(",".join(f"{row[k]:.6g}" for k in HISTORY_KEYS) + "\n")


# =============================================================================
# FIGURES
# =============================================================================
def _twin_legend(a, b, **kw):
    """One legend for a pair of twinned axes, so the curve on the right-hand
    axis is not silently dropped from the left-hand axis's legend."""
    ha, la = a.get_legend_handles_labels()
    hb, lb = b.get_legend_handles_labels()
    a.legend(ha + hb, la + lb, **kw)


def figure_capsule_state(history, cx, y_floor, r_eps, sigma):
    """THE capsule figure.

    A  shell thickness and EPS surface density against the height of the rod
       centre above the agar, at the end of the run. The shell should be
       thinnest at the productive base and thickest on the starved top, by
       both routes: a bigger diverted fraction up there, and almost no growth
       to dilute what is made.
    B  the sigma histogram with EPS_HALF marked, over the Hill curve. THE
       TUNING AID: if the histogram sits wholly left of EPS_HALF the colony
       is effectively bare, wholly right and every cell is saturated and the
       layering carries no information. Move EPS_HALF onto the body of the
       histogram, or rescale sigma with EPS_YIELD.
    C  the carbon budget over time: what the plate gave out, and the biomass
       and the matrix it became.
    D  shell thickness over time, bottom layer against everything above it,
       with the standoff 2(r + r_eps) those shells imply on the right axis.
    """
    h = cx[:, 1] - y_floor
    fig, ax = plt.subplots(2, 2, figsize=(13.0, 9.6))

    # --- A: the layering of the shell ---------------------------------------
    a = ax[0, 0]
    edges = np.arange(0.0, h.max() + 0.4, 0.4)
    mid = 0.5 * (edges[:-1] + edges[1:])
    which = np.clip(np.digitize(h, edges) - 1, 0, len(mid) - 1)
    cnt = np.bincount(which, minlength=len(mid))
    keep = cnt > 0
    mr = np.bincount(which, weights=r_eps, minlength=len(mid))[keep] / cnt[keep]
    ms = np.bincount(which, weights=sigma, minlength=len(mid))[keep] / cnt[keep]
    a.plot(mid[keep], mr, "-o", ms=3, color="#C44E52", label=r"shell $r_{eps}$")
    a.axhline(R_EPS_MAX, color="#C44E52", ls=":", lw=1,
              label=r"$r_{max}$ = " f"{R_EPS_MAX:g} " r"$\mu$m")
    a.set_xlabel(r"rod centre height above the agar ($\mu$m)")
    a.set_ylabel(r"shell thickness ($\mu$m)", color="#C44E52")
    a.set_ylim(0, R_EPS_MAX * 1.15)
    a.tick_params(axis="y", colors="#C44E52")
    a2 = a.twinx()
    a2.plot(mid[keep], ms, "-s", ms=3, color="#4C72B0",
            label=r"$\sigma = E/A$")
    a2.axhline(EPS_HALF, color="#4C72B0", ls="--", lw=1)
    a2.set_ylabel(r"EPS surface density $\sigma$ ($\mu$m$^{-2}$)",
                  color="#4C72B0")
    a2.tick_params(axis="y", colors="#4C72B0", direction="in")
    for layer in range(1, int(h.max() / (2 * R_ROD)) + 2):
        a.axvline(layer * 2 * R_ROD - R_ROD, color="0.9", lw=0.8, zorder=0)
    a.set_title("A  the shell is thin at the base, thick on top\n"
                f"(dashed: EPS_HALF = {EPS_HALF:g}; grey: layer centres)",
                fontsize=11)
    _twin_legend(a, a2, loc="upper left", fontsize=9)

    # --- B: the tuning aid ---------------------------------------------------
    b = ax[0, 1]
    pos = sigma[sigma > 0]
    if len(pos) > 1 and pos.max() > pos.min():
        bins = np.geomspace(pos.min(), pos.max(), 40)
        b.hist(pos, bins=bins, color="#DD8452", edgecolor="none", alpha=0.85,
               density=True, label=f"cells (n = {len(pos)})")
        b.set_xscale("log")
        grid = np.geomspace(pos.min(), pos.max(), 200)
    else:
        grid = np.geomspace(max(EPS_HALF / 100, 1e-6), EPS_HALF * 100, 200)
        b.text(0.5, 0.6, "no EPS yet", transform=b.transAxes, ha="center")
        b.set_xscale("log")
    b.axvline(EPS_HALF, color="0.2", ls="--", lw=1.4,
              label=f"EPS_HALF = {EPS_HALF:g}")
    b.set_xlabel(r"$\sigma = E/A$ per cell ($\mu$m$^{-2}$)")
    b.set_ylabel("density of cells")
    b2 = b.twinx()
    b2.plot(grid, shell_thickness(grid) / R_EPS_MAX, color="#4C72B0", lw=1.6,
            label=r"$r_{eps}/r_{max}$")
    b2.set_ylim(0, 1.05)
    b2.set_ylabel(r"$r_{eps} / r_{max}$", color="#4C72B0")
    b2.tick_params(axis="y", colors="#4C72B0", direction="in")
    b.set_title("B  TUNING: is EPS_HALF under the cells?\n"
                "left of them the colony is bare, right of them saturated",
                fontsize=11)
    _twin_legend(b, b2, loc="upper left", fontsize=9)

    # --- C: the carbon budget ------------------------------------------------
    c = ax[1, 0]
    if history:
        t = np.array([r["t_h"] for r in history])
        drawn = np.array([r["drawn"] for r in history])
        bio = np.array([r["biomass"] for r in history])
        mat = np.array([r["eps_amount_total"] for r in history]) / max(EPS_YIELD, 1e-12)
        c.plot(t, drawn, color="#55A868", lw=2, label="drawn from the plate")
        c.plot(t, bio, color="#4C72B0", lw=1.6, label="biomass made")
        c.plot(t, mat, color="#C44E52", lw=1.6, label="matrix made")
        c.plot(t, bio + mat, color="0.3", ls="--", lw=1.2,
               label="biomass + matrix")
        c.set_yscale("symlog", linthresh=1.0)
    c.set_xlabel("time (h)")
    c.set_ylabel("carbon (engine mass units)")
    c.set_title("C  the matrix is paid for out of uptake\n"
                "the dashed curve should lie on the green one", fontsize=11)
    c.legend(loc="upper left", fontsize=9)

    # --- D: the shell over time ---------------------------------------------
    d = ax[1, 1]
    if history:
        t = np.array([r["t_h"] for r in history])
        d.plot(t, [r["r_eps_base"] for r in history], color="#4C72B0", lw=1.8,
               label="bottom layer")
        d.plot(t, [r["r_eps_upper"] for r in history], color="#C44E52", lw=1.8,
               label="everything above it")
        d.plot(t, [r["r_eps_mean"] for r in history], color="0.3", ls="--",
               lw=1.2, label="all cells")
    d.axhline(R_EPS_MAX, color="0.6", ls=":", lw=1)
    d.set_xlabel("time (h)")
    d.set_ylabel(r"shell thickness $r_{eps}$ ($\mu$m)")
    d.set_ylim(0, R_EPS_MAX * 1.15)
    d2 = d.twinx()
    # The right axis is the same quantity rescaled, standoff = 2 (r + r_eps),
    # so the two limits must stay in step with the left ones.
    d2.set_ylim(2 * R_ROD, 2 * (R_ROD + R_EPS_MAX * 1.15))
    d2.set_ylabel(r"standoff $2(r + r_{eps})$ ($\mu$m)")
    d2.tick_params(axis="y", direction="in")
    d2.text(0.98, 2 * (R_ROD + R_EPS_MAX),
            f" saturated standoff {2*(R_ROD+R_EPS_MAX):.2f} " r"$\mu$m",
            transform=d2.get_yaxis_transform(), ha="right", va="bottom",
            fontsize=9, color="0.4")
    # SITE_RANGE is NOT drawn here: main() refuses to start unless it is above
    # the saturated standoff, so the line would always sit off the top of this
    # axis. The guard is in the code, not in the figure.
    d.set_title("D  starvation thickens the shell from above down\n"
                f"(dotted: $r_{{max}}$; bonds break past "
                f"{SITE_RANGE:g} " r"$\mu$m)", fontsize=11)
    d.legend(loc="upper left", fontsize=9)

    fig.tight_layout()
    fig.savefig(FIGS / "capsule_state.svg", bbox_inches="tight")
    fig.savefig(FIGS / "capsule_state.png", bbox_inches="tight", dpi=150)
    plt.close(fig)
    print(f"figure -> {FIGS / 'capsule_state.svg'}")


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


def figure_nutrient_layers(s_hist, cx, y_floor, div, monod):
    """Left: plate level S(t). Right: the diverted fraction and the growth
    rate against the height of the rod centre above the agar."""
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
    me = np.bincount(which, weights=div, minlength=len(mid))[keep] / cnt[keep]
    mm = np.bincount(which, weights=monod, minlength=len(mid))[keep] / cnt[keep]
    ax[1].plot(mid[keep], me, "-^", ms=3, color="#C44E52",
               label="fraction diverted to matrix")
    ax[1].plot(mid[keep], mm, "-s", ms=3, color="#4C72B0",
               label=r"growth rate / $\mu_{max}$")
    ax[1].plot(mid[keep], me * mm, "-o", ms=3, color="#8172B3",
               label="synthesis rate (their product)")
    for layer in range(1, int(h.max() / (2 * R_ROD)) + 2):
        ax[1].axvline(layer * 2 * R_ROD - R_ROD, color="0.85", lw=0.8, zorder=0)
    ax[1].set_xlabel(r"rod centre height above the agar ($\mu$m)")
    ax[1].set_ylabel("fraction of maximum"); ax[1].set_ylim(-0.05, 1.05)
    ax[1].set_title(f"layering (DECAY = {DECAY:g} um; grey: layer centres)")
    ax[1].legend(loc="center right", fontsize=9)
    fig.tight_layout()
    fig.savefig(FIGS / "nutrient_layers.svg", bbox_inches="tight")
    fig.savefig(FIGS / "nutrient_layers.png", bbox_inches="tight", dpi=150)
    plt.close(fig)
    print(f"figure -> {FIGS / 'nutrient_layers.svg'}")


def figure_ridges(h, ridge, edges, t_h):
    """Final matrix-surface height, and the same with the dome removed."""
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
    fig.colorbar(im0, ax=ax[0], label=r"matrix top above agar ($\mu$m)")
    ax[0].set_title(f"top surface including the shell, t = {t_h:.1f} h")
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
    (middle) its power against wavelength 2 pi r / m, with the same ring
    shuffled as a noise floor, and (bottom) the outer ring over time."""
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
    """Left: matrix-surface height above the agar, smoothed over RIDGE_SMOOTH
    um (the dome kept). Right: the same with the dome removed (ridges red,
    troughs blue). Each panel keeps one colour scale for all frames."""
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
             f"matrix top above agar, smoothed over {RIDGE_SMOOTH:g} um "
             r"($\mu$m)"),
            (ax[1], "smooth", "RdBu_r", -v_sm, v_sm,
             f"matrix top minus ring mean, smoothed over {RIDGE_SMOOTH:g} um "
             r"($\mu$m)")):
        a_.set_facecolor("0.92")
        im = a_.imshow(series[0][key], origin="lower", cmap=cmap,
                       vmin=vmin, vmax=vmax, interpolation="nearest",
                       extent=(-lim, lim, -lim, lim))
        a_.set_aspect("equal")
        a_.set_xlabel(r"$x$ ($\mu$m)"); a_.set_ylabel(r"$z$ ($\mu$m)")
        fig.colorbar(im, ax=a_, pad=0.02, shrink=0.85, label=lab)
        ims.append(im)
    ax[0].set_title("smoothed height map (bodies plus shells)")
    ax[1].set_title("dome removed: ridges red, troughs blue")
    label = (f"EPS capsule: r_max = {R_EPS_MAX:g} um, half = {EPS_HALF:g}, "
             f"hill = {SHELL_HILL:g}, k = {K_EPS:g}, yield = {EPS_YIELD:g};  "
             f"{SITES}x{SLOTS} site bonds, K = {CELL_SPRING_K:g}, "
             f"range = {SITE_RANGE:g} um;  DECAY = {DECAY:g} um")
    title = fig.suptitle(f"{label}\nt = 0.00 h", fontsize=10)
    fig.tight_layout()

    def update(i):
        f = series[i]
        ims[0].set_data(f["height"]); ims[1].set_data(f["smooth"])
        S, r_eps = frames[i][5], frames[i][7]
        title.set_text(f"{label}\nt = {f['t']/3600:5.2f} h    "
                       f"{len(frames[i][1])} rods    max height "
                       f"{f['hmax']:4.1f} um    S = {S:.3f}    "
                       f"mean shell {r_eps.mean():.3f} um")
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
    """Top view over time. Every rod is drawn TWICE: once at its matrix width
    2 (r + r_eps) in a colour that reads the shell thickness, and once at its
    body width 2 r in grey on top. The visible colour ring around each grey
    rod IS the matrix, so a thick capsule shows directly as a wide halo and
    the starved upper layers read as a brighter, fatter film.

    LineCollection widths are in points, so both layers are set from the
    axes scale after the first draw and the frame is not rescaled later."""
    from matplotlib.collections import LineCollection
    from matplotlib import animation

    lim = colony_lim(frames[-1][1], frames[-1][2])
    fig, ax = plt.subplots(figsize=(8.2, 6.4))
    ax.set_facecolor("white")
    ax.set_xlim(-lim, lim); ax.set_ylim(-lim, lim); ax.set_aspect("equal")
    ax.set_xlabel(r"$x$ ($\mu$m)"); ax.set_ylabel(r"$z$ ($\mu$m)")

    shell_lc = LineCollection([], capstyle="round", zorder=2,
                              cmap="YlGnBu", norm=plt.Normalize(0, R_EPS_MAX))
    shell_lc.set_array(np.zeros(1))
    ax.add_collection(shell_lc)
    body_lc = LineCollection([], colors="0.25", alpha=GREY_ALPHA,
                             capstyle="round", zorder=3)
    ax.add_collection(body_lc)
    tc = LineCollection([], capstyle="round", zorder=4)
    ax.add_collection(tc)
    fig.colorbar(shell_lc, ax=ax, pad=0.02, shrink=0.85,
                 label=r"shell thickness $r_{eps}$ ($\mu$m)")

    colors = TRACK_COLORS[:len(tracked)]
    handles = [ax.plot([], [], lw=4, color=c, solid_capstyle="round")[0]
               for c in colors]
    legend = ax.legend(handles, [f"cell {cid}" for cid in tracked],
                       loc="upper right", fontsize=8, framealpha=0.85)
    label = (f"EPS capsule: r_max = {R_EPS_MAX:g} um, half = {EPS_HALF:g}, "
             f"k = {K_EPS:g}\n{SITES} sites x {SLOTS} slots, "
             f"K = {CELL_SPRING_K:g}, range = {SITE_RANGE:g} um; "
             f"DECAY = {DECAY:g} um")
    title = ax.set_title(f"{label}\nt = 0.00 h", fontsize=10)
    fig.tight_layout()
    fig.canvas.draw()
    points_per_um = ax.get_window_extent().width / fig.dpi * 72.0 / (2 * lim)
    body_w = max(2 * R_ROD * points_per_um, 0.35)
    body_lc.set_linewidth(body_w)
    tc.set_linewidth(body_w)

    def update(i):
        t, a, b, n_bonds, div, S, ids, r_eps = frames[i]
        segs = np.stack([np.c_[a[:, 0], a[:, 2]], np.c_[b[:, 0], b[:, 2]]],
                        axis=1)
        height = 0.5 * (a[:, 1] + b[:, 1]) - y_floor
        order = np.argsort(height)         # draw the upper layers last
        shell_lc.set_segments(segs[order])
        shell_lc.set_array(r_eps[order])
        shell_lc.set_linewidth(
            np.maximum(2 * (R_ROD + r_eps[order]) * points_per_um, 0.35))
        body_lc.set_segments(segs[order])
        pos = {int(cid): j for j, cid in enumerate(ids)}
        tsegs, tcols = [], []
        for m, cid in enumerate(tracked):
            j = pos.get(cid)
            txt = f"cell {cid}: gone"
            if j is not None:
                tsegs.append(segs[j]); tcols.append(colors[m])
                txt = (f"cell {cid}: height {height[j]:.1f} um, "
                       f"shell {r_eps[j]:.3f}")
            legend.get_texts()[m].set_text(txt)
        tc.set_segments(tsegs)
        tc.set_color(tcols)
        title.set_text(f"{label}\nt = {t/3600:5.2f} h    {len(a)} rods"
                       f"    {n_bonds} bonds    mean shell "
                       f"{r_eps.mean():.3f} um    S = {S:.3f}")
        return shell_lc, body_lc, tc, title

    anim = animation.FuncAnimation(fig, update, frames=range(len(frames)),
                                   blit=False, interval=1000 / ANIM_FPS)
    _save(anim, ANIM / "bacillus_top_shell.mp4")
    plt.close(fig)


# =============================================================================
# ENTRY
# =============================================================================
def main():
    global OUT, DATA, FIGS, ANIM, R_EPS_MAX, EPS_HALF, SHELL_HILL, K_EPS
    global EPS_YIELD, SITE_RANGE, T_END, MAKE_ANIMATION

    p = argparse.ArgumentParser(description=__doc__.split("\n")[1])
    p.add_argument("--hours", type=float, default=T_END / 3600,
                   help="simulated hours (default %(default)g)")
    p.add_argument("--out", type=pathlib.Path, default=OUT,
                   help="output folder (default %(default)s)")
    p.add_argument("--rmax", type=float, default=R_EPS_MAX,
                   help="capsule R_EPS_MAX in um (default %(default)g)")
    p.add_argument("--half", type=float, default=EPS_HALF,
                   help="capsule EPS_HALF per um^2 (default %(default)g)")
    p.add_argument("--hill", type=float, default=SHELL_HILL,
                   help="capsule SHELL_HILL (default %(default)g)")
    p.add_argument("--keps", type=float, default=K_EPS,
                   help="capsule spring K_EPS in pN/um (default %(default)g)")
    p.add_argument("--yield", dest="eps_yield", type=float, default=EPS_YIELD,
                   help="EPS_YIELD, rescales sigma (default %(default)g)")
    p.add_argument("--site-range", type=float, default=None,
                   help="site_adhesion range in um (default: 0.3 um above the "
                        "saturated standoff 2 (R_ROD + rmax))")
    p.add_argument("--no-animation", action="store_true",
                   help="skip the mp4s (much faster)")
    args = p.parse_args()

    R_EPS_MAX, EPS_HALF, SHELL_HILL = args.rmax, args.half, args.hill
    K_EPS, EPS_YIELD, T_END = args.keps, args.eps_yield, args.hours * 3600.0
    SITE_RANGE = (args.site_range if args.site_range is not None
                  else 2 * (R_ROD + R_EPS_MAX) + 0.3)
    MAKE_ANIMATION = not args.no_animation
    OUT = args.out
    DATA, FIGS, ANIM = OUT / "data", OUT / "figures", OUT / "animations"

    if K_EPS > COLLISION_K:
        raise SystemExit(f"K_EPS {K_EPS:g} is at or above the body contact "
                         f"{COLLISION_K:g}: the engine refuses it, and a "
                         f"matrix stiffer than the cell is not a matrix")
    if SITE_RANGE <= 2 * (R_ROD + R_EPS_MAX):
        raise SystemExit(
            f"SITE_RANGE {SITE_RANGE:g} um is at or below the saturated "
            f"standoff {2*(R_ROD+R_EPS_MAX):.2f} um: bonds would break exactly "
            f"where the matrix is thickest")

    print(f"capsule EPS on an agar plate: r_max={R_EPS_MAX:g} half={EPS_HALF:g} "
          f"hill={SHELL_HILL:g} k={K_EPS:g} yield={EPS_YIELD:g} "
          f"site_range={SITE_RANGE:g}")
    print(f"SITES={SITES} SLOTS={SLOTS} threads={THREADS} "
          f"hours={T_END/3600:g} -> {OUT}")
    for d in (DATA, FIGS, ANIM):
        d.mkdir(parents=True, exist_ok=True)
    run_colony(T_END)


if __name__ == "__main__":
    main()
