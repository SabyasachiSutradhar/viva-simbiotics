#!/usr/bin/env python3
"""
BIOFILM WRINKLING WITH ROD-SHAPED CELLS (BACILLUS)
==================================================

THE HYPOTHESIS
--------------
Ridge formation comes from the GEOMETRIC ANISOTROPY of rod-shaped cells, not
from the nutrient and adhesion rules alone. A growing monolayer of rods
develops NEMATIC ORDER; that order is frustrated at +1/2 TOPOLOGICAL DEFECTS;
cells verticalize at those defects; and that out-of-plane escape is what seeds
buckling and, at colony scale, ridges.

REAL CELL DIMENSIONS, NOT COARSE-GRAINED
----------------------------------------
r = 0.4 um, L_birth = 2.0 um (so 2.8 um end to end) - an actual E. coli. The
sphere model had to coarse-grain 8 cells into a particle for speed; that is not
available here, because the aspect ratio IS the mechanism. The cost is a
smaller colony. Measured constraint: the spine spring needs
(k*dt^2 + friction*dt)/half_mass < 2, and this rod is refused at load for
dt = 0.1 but accepted at dt = 0.05 with friction 6 and the default k = 200.
The engine refuses rather than going quietly unstable, which is why the
timestep below is 0.05 and not 0.1.

OUTPUT
------
    figures/bacillus_density.svg/.png  final colony density from above
    animations/bacillus_top.mp4/.gif   the colony growing, viewed from above
    data/colony.npz                    final rod end positions

RUN
---
    PYTHONPATH=/path/to/viva-simbiotics python biofilm_bacillus.py
"""

from __future__ import annotations

import logging
import pathlib
import sys
import time
import warnings

import numpy as np

HERE = pathlib.Path(__file__).resolve().parent
ROOT = HERE.parent.parent
sys.path.insert(0, str(ROOT))
sys.path.insert(0, str(HERE))

import matplotlib                                        # noqa: E402
matplotlib.use("Agg")
import matplotlib.pyplot as plt                          # noqa: E402

warnings.filterwarnings("ignore", message=".*findfont.*")
logging.getLogger("matplotlib.font_manager").setLevel(logging.ERROR)

from viva_simbiotics.schema import load_world            # noqa: E402

DATA = HERE / "data"
FIGS = HERE / "figures"
ANIM = HERE / "animations"

# =============================================================================
# PARAMETERS
# =============================================================================
# The engine's vertical is Y (gravity acts along -y, `surfaces` names faces the
# same way), so the agar is the y_min face and the top view is the x-z plane.
R_ROD = 0.4             # um, rod radius          }  a real E. coli,
L_BIRTH = 2.0           # um, spine at birth      }  2.8 um end to end
DT = 0.05               # s - 0.1 is REFUSED for this rod (see the docstring)

# --- nutrient: imposed exponential profile above the agar -------------------
N0 = 1.0
DECAY = 0.5             # um. Must be below the film thickness or nothing starves.
KS = 0.15
MU_MAX = np.log(2) / 1200.0       # 20 min doubling where nutrient saturates

# --- the agar as a FINITE, LOCALLY CONSUMED reservoir ------------------------
# The substrate plane is no longer an inexhaustible source. It is a 2D field
# S(x, z) of what is left under each patch of agar, and the cells above a patch
# draw it down in proportion to the biomass they make. The vertical profile is
# unchanged - still exp(-(y-y0)/DECAY) - but its amplitude is now local:
#
#     N(x, y, z) = S(x, z) * exp(-(y - y_floor) / DECAY)              (1)
#
# The core of the colony has had cells on top of it for longest and has the
# most biomass above it, so S falls there first. The rim keeps advancing over
# fresh agar. That is what makes the core stop dividing and switch to matrix.
NUT_BIN = 2.50           # um, lateral bin of the agar reservoir
CAPACITY = 4.0          # biomass (engine mass units) one um^2 of agar can
                        # support before S falls from N0 to 0. A rod is ~1.27
                        # mass units, so 4.0 is roughly three rod-layers' worth
                        # of growth per um^2 before that patch is exhausted.
D_AGAR = 0.0            # um^2/s, lateral resupply within the agar.
# D_AGAR = 0 means each patch of agar is its own reservoir. That is the right
# limit when the colony is much wider than the distance nutrient diffuses over
# a growth time - which is the real, millimetre-scale case. Note that putting
# the TRUE small-molecule diffusivity here (hundreds of um^2/s) would smear
# depletion right across a 250 um colony in minutes and destroy the core/rim
# contrast entirely: over 20 s, sqrt(4*D*t) with D = 100 is ~90 um. So this is
# an effective parameter standing in for a colony far larger than the box, not
# a physical diffusivity. Raise it for partial resupply, with eyes open.

# --- matrix (EPS) ------------------------------------------------------------
# EPS_MODEL picks how EPS and the cell-cell attraction are computed:
#
#   "hill"       EPS around a cell is an analytic Hill function of the distance
#                r from its centre - no chemical field, no voxel grid:
#
#                    EPS_i(r) = e_i * K^h / (K^h + r^h),   K = LAMBDA_EPS / 2,
#                                                          h = EPS_HILL
#
#                e_i is the cell's EPS output (EPS_MAX when fully starved, see
#                biology_step). Two cells r apart attract with a force directly
#                proportional to the EPS they make together (ADDITIVE):
#
#                    f = ADH_STRENGTH * (e_i + e_j) * K^h / (K^h + r^h)
#                    f = 0   for r >= ADH_RANGE
#
#                Each cell end is pulled by at most MAX_CELL_BONDS nearest
#                partners inside ADH_RANGE (0 = no limit, all of them).
#                D_EPS, K_EPS and ADH_HILL are NOT used.
#
#   "diffusion"  the old model: EPS is a secreted chemical that diffuses
#                (D_EPS) and degrades (K_EPS) on the voxel grid, and the
#                `chemical_adhesion` force reads that field with a saturating
#                Hill term (ADH_HILL). LAMBDA_EPS enters only through K_EPS;
#                EPS_HILL and MAX_CELL_BONDS are not used by the force.
EPS_MODEL = "hill"       # "hill" or "diffusion"

LAMBDA_EPS = 2.0        # um. hill: EPS is half-maximal at r = LAMBDA_EPS/2.
                         #     diffusion: decay length sqrt(D_EPS/K_EPS)
EPS_HILL = 1.0           # Hill coefficient of the EPS profile (hill model)
EPS_MAX = 0.80           # EPS output of a fully starved cell
EPS_MIN_FRAC = 0.01      # EPS output of a well-fed cell, as a fraction of EPS_MAX
EPS_STARVE_HILL = 1.0    # how sharply EPS output rises with starvation
                         # (this was called EPS_HILL before)

D_EPS = 0.8                         # diffusion model only
K_EPS = D_EPS / LAMBDA_EPS ** 2     # diffusion model only

# --- mechanics ---------------------------------------------------------------
ADH_STRENGTH = 1.0       # force per unit EPS
ADH_RANGE = 2 * LAMBDA_EPS   # um, cutoff. hill: centre-to-centre distance of
                         # two cell ends (they touch at 2*R_ROD = 0.8 um, so
                         # ADH_RANGE must be larger than that to do anything).
                         # diffusion: surface-to-surface gap.
MAX_CELL_BONDS = 5       # hill model: nearest partners per cell end; 0 = all
ADH_HILL = 1.0           # diffusion model only
SUB_SPRING = 10.0
SUB_RATE = 100.0
SUB_EXTENSION = 0.5
MAX_SUB_BONDS = 1
DRAG = 10.0
BROWNIAN = 0.15
GRAVITY = 0.45

# --- colony ------------------------------------------------------------------
BOX_XZ = 250.0
BOX_Y = 50.0
SEED_N = 5
SEED_RADIUS = 10.0
T_END = 10 * 3600.0
MAX_RODS = 30000
MAX_WALL_S = 28800
CONTROL_DT = 20.0
REPORT_DT = 120.0
BIN = 2.5

MAKE_ANIMATION = True   # write animations/bacillus_top.mp4 + .gif
FRAME_DT = 120.0        # s of simulated time between animation frames
ANIM_FPS = 12
CROSS_SLAB = 12.0       # um, thickness of the z-slab shown in cross-section

DEPTH = 5
SEED = 1

plt.rcParams.update({
    "svg.fonttype": "none",
    "font.family": ["Arial", "Liberation Sans", "Helvetica", "DejaVu Sans"],
    "font.size": 12, "axes.labelsize": 12, "axes.titlesize": 12,
    "xtick.labelsize": 12, "ytick.labelsize": 12,
    "xtick.direction": "in", "ytick.direction": "in",
    "xtick.top": True, "ytick.right": True, "axes.linewidth": 0.9,
})


class SurfaceNutrient:
    """The agar reservoir: what is left under each patch of substrate.

    Holds S(x, z) on a lateral grid. Cells draw it down where they sit; the
    vertical fall-off above a patch is still exponential, but scaled by that
    patch's remaining S - equation (1)."""

    def __init__(self, box_xz, bin_um=NUT_BIN, n0=N0):
        self.bin = float(bin_um)
        self.half = box_xz / 2.0
        self.n = int(np.ceil(box_xz / self.bin))
        self.S = np.full((self.n, self.n), float(n0))
        self.initial_total = float(self.S.sum())

    def _idx(self, x, z):
        i = np.clip(((np.asarray(x) + self.half) / self.bin).astype(int),
                    0, self.n - 1)
        k = np.clip(((np.asarray(z) + self.half) / self.bin).astype(int),
                    0, self.n - 1)
        return i, k

    def at(self, x, z):
        """Remaining nutrient at the substrate under (x, z)."""
        i, k = self._idx(x, z)
        return self.S[k, i]

    def consume(self, x, z, biomass):
        """Draw down the patches under these cells by the biomass they made.

        `biomass` is the mass each cell gained this step. Dividing by CAPACITY
        and the bin area converts it into a drop in S. Several cells can share
        a patch, so the subtraction is accumulated with np.add.at rather than
        by assignment, which would keep only the last cell's draw."""
        i, k = self._idx(x, z)
        drop = np.asarray(biomass, dtype=float) / (CAPACITY * self.bin ** 2)
        np.subtract.at(self.S, (k, i), drop)
        np.maximum(self.S, 0.0, out=self.S)

    def diffuse(self, dt):
        """Lateral resupply within the agar, if D_AGAR > 0.

        Sub-stepped: an explicit 2D Laplacian needs D*dt/h^2 <= 1/4, and the
        control interval is far too long to satisfy that in one go, so the
        step is split into as many pieces as stability requires."""
        if D_AGAR <= 0.0:
            return
        h2 = self.bin ** 2
        n_sub = max(1, int(np.ceil(D_AGAR * dt / (0.2 * h2))))
        sub = dt / n_sub
        f = D_AGAR * sub / h2
        for _ in range(n_sub):
            lap = (-4.0 * self.S
                   + np.roll(self.S, 1, 0) + np.roll(self.S, -1, 0)
                   + np.roll(self.S, 1, 1) + np.roll(self.S, -1, 1))
            self.S += f * lap
        np.maximum(self.S, 0.0, out=self.S)

    def fraction_left(self):
        return float(self.S.sum() / self.initial_total)


def nutrient(y, y_floor, surface=N0):
    """Equation (1): the exponential profile, scaled by the local reservoir."""
    return surface * np.exp(-(y - y_floor) / DECAY)


def model(box_xz, box_y, adhesion_half, with_eps=True):
    res = 2 ** DEPTH
    hmin = min(box_xz / res, box_y / res)
    cfl = D_EPS * DT / hmin ** 2
    diffusing = with_eps and EPS_MODEL == "diffusion"
    if diffusing and cfl > 1 / 6:
        raise SystemExit(f"EPS diffusion unstable: {cfl:.3f} > 1/6")
    forces = [
        # rod-rod contacts as segment-segment: this is what makes two rods
        # prefer to lie parallel, which is what aligns neighbouring cells
        {"type": "collisions_complete", "k": 100.0, "range": 20.0},
        {"type": "friction", "constant": DRAG},
        {"type": "brownian", "constant": BROWNIAN},
        {"type": "gravity", "constant": GRAVITY},
        {"type": "interactions"},
    ]
    behaviours = [
        {"type": "constant_growth", "rate": 0.0, "deviation": 0.2},
        {"type": "mitosis"},
        {"type": "cell_adhesion",
         "sites": [{"site_id": "adhesin"}],
         "max_surface_bonds": MAX_SUB_BONDS,
         "max_cell_bonds": MAX_CELL_BONDS,
         "local_factor": 1.0, "can_bond_to_self": False},
    ]
    m = {
        "domain": {"size": [box_xz, box_y, box_xz]},
        "boundaries": {"x": "solid", "y": "solid", "z": "solid"},
        "constants": {"TIME_STEP": DT},
        "interaction_mechanisms": [{
            "id": "substratum_bond", "spring_constant": SUB_SPRING,
            "extension_percentage": SUB_EXTENSION, "spring_offset": 0.0,
            "rate": SUB_RATE,
        }],
        # site <-> surface only: substrate bonds, no cell-cell bonds
        "interactions": [{"id": "i_sub", "partner_a": "adhesin",
                          "partner_b": "agar",
                          "mechanism": "substratum_bond"}],
        "surface_properties": [{"id": "substratum",
                                "surface_structures": "agar"}],
        "surfaces": {"y": {"min": "agar"}},
        "forces": forces,
        "species": [{
            "name": "cell",
            "morphology": {"type": "bacillus", "length": L_BIRTH,
                           "radius": R_ROD},
            "behaviours": behaviours,
        }],
        "populations": [], "seed": SEED,
    }
    if with_eps and EPS_MODEL == "hill":
        # analytic EPS: attraction proportional to the two cells' summed EPS
        m["forces"].insert(1, {"type": "eps_adhesion",
                               "range": ADH_RANGE, "strength": ADH_STRENGTH,
                               "lambda": LAMBDA_EPS, "hill": EPS_HILL,
                               "eps": EPS_MAX * EPS_MIN_FRAC,
                               "max_bonds": MAX_CELL_BONDS})
    elif diffusing:
        m["chemicals"] = [{"name": "eps", "diffusion": D_EPS,
                           "degradation": K_EPS}]
        m["diffusion"] = {"type": "standard", "depth": DEPTH}
        m["forces"].insert(1, {"type": "chemical_adhesion", "chemical": "eps",
                               "range": ADH_RANGE, "strength": ADH_STRENGTH,
                               "half": adhesion_half, "hill": ADH_HILL})
        m["species"][0]["behaviours"].insert(
            2, {"type": "secretor", "chemical": "eps", "rate": 0.0})
    return m


def rod_ends(w):
    """(first end cap, second end cap) of every rod, as two (n,3) arrays.

    `positions()` returns the PARENT node only - one end cap of a rod, not its
    centre - so the axis cannot be recovered from it. `cell_end_positions()`
    gives both caps."""
    e = np.array(w.cell_end_positions(), dtype=float)   # (n, 2, 3)
    return e[:, 0, :], e[:, 1, :]


def seed_flat(w, n, radius, y_floor, rng, spacing=None):
    """Rods lying FLAT on the agar, at random in-plane angles.

    Flat because the hypothesis is about a planar monolayer, and at random
    angles because seeding them aligned would impose the alignment that is
    supposed to emerge on its own."""
    spacing = spacing or (L_BIRTH + 2 * R_ROD) * 1.25
    y = y_floor + R_ROD
    placed = []
    tries = 0
    while len(placed) < n and tries < 20000:
        tries += 1
        r = radius * np.sqrt(rng.random())
        a = rng.uniform(0, 2 * np.pi)
        c = np.array([r * np.cos(a), r * np.sin(a)])
        if placed and np.min(np.linalg.norm(np.array(placed) - c, axis=1)) < spacing:
            continue
        th = rng.uniform(0, np.pi)
        w.spawn_oriented("cell", (float(c[0]), y, float(c[1])),
                         (float(np.cos(th)), 0.0, float(np.sin(th))))
        placed.append(c)
    return len(placed)


def biology_step(w, y_floor, surf=None, with_eps=True, dt=None):
    """Growth, matrix and substrate adhesion from the local nutrient.

    With a `surf` reservoir the nutrient a cell sees is the local remaining
    substrate times the exponential fall-off, and the biomass it makes this
    step is charged back to the patch it is standing on."""
    p0, p1 = rod_ends(w)
    centre = 0.5 * (p0 + p1)
    ids = list(w.cell_ids())
    mass = np.array(w.masses(), dtype=float)

    if surf is None:
        s_local = np.full(len(mass), float(N0))
    else:
        s_local = surf.at(centre[:, 0], centre[:, 2])
    n_local = nutrient(centre[:, 1], y_floor, s_local)

    monod = n_local / (KS + n_local)
    mu = MU_MAX * monod
    w.set_cell_growth_rates(ids, (mu * mass).tolist())
    w.set_cell_adhesion_factors(ids, monod.tolist())
    if with_eps:
        eps = EPS_MAX * (EPS_MIN_FRAC +
                         (1 - EPS_MIN_FRAC) * (1 - monod) ** EPS_STARVE_HILL)
        if EPS_MODEL == "hill":
            w.set_cell_eps_levels(ids, eps.tolist())     # e_i of each cell
        else:
            w.set_cell_secretion_rates(ids, eps.tolist(), "eps")

    if surf is not None:
        step = CONTROL_DT if dt is None else dt
        surf.consume(centre[:, 0], centre[:, 2], mu * mass * step)
        surf.diffuse(step)
    return p0, p1, n_local, s_local


# =============================================================================
# THE COLONY
# =============================================================================
def calibrate_half():
    m = model(BOX_XZ, BOX_Y, 1.0, with_eps=True)
    m["forces"] = [f for f in m["forces"] if f["type"] != "chemical_adhesion"]
    w = load_world(m)
    y_floor = -BOX_Y / 2
    w.spawn_oriented("cell", (0.0, y_floor + R_ROD, 0.0), (1.0, 0.0, 0.0))
    w.set_cell_secretion_rates(list(w.cell_ids()), [EPS_MAX], "eps")
    w.run_until(600.0)
    return float(w.extracellular_concentration_interpolated(
        "eps", (L_BIRTH / 2 + 2 * R_ROD, y_floor + R_ROD, 0.0)))


def run_colony():
    print("\n" + "=" * 76)
    print("COLONY")
    print("=" * 76)
    y_floor = -BOX_Y / 2
    if EPS_MODEL not in ("hill", "diffusion"):
        raise SystemExit(f"EPS_MODEL must be 'hill' or 'diffusion', "
                         f"not {EPS_MODEL!r}")
    if EPS_MODEL == "diffusion":
        half = calibrate_half()
        print(f"  EPS model: diffusion. adhesion half-saturation, one cell "
              f"width from a lone secretor: {half:.3e}")
    else:
        half = 1.0      # not used by the hill model
        print(f"  EPS model: hill. K = LAMBDA_EPS/2 = {LAMBDA_EPS/2:g} um, "
              f"h = {EPS_HILL:g}, cutoff {ADH_RANGE:g} um, "
              f"max partners {MAX_CELL_BONDS or 'all'}")
    w = load_world(model(BOX_XZ, BOX_Y, half, with_eps=True))
    n = seed_flat(w, SEED_N, SEED_RADIUS, y_floor, np.random.default_rng(SEED))
    surf = SurfaceNutrient(BOX_XZ)
    print(f"  seeded {n} rods flat in a {SEED_RADIUS:g} um disc")
    print(f"  agar reservoir: {surf.n}x{surf.n} patches of {surf.bin:g} um, "
          f"capacity {CAPACITY:g} mass/um^2, lateral resupply "
          f"D_AGAR = {D_AGAR:g} um^2/s\n")

    t0, next_report, next_frame, stop = time.time(), 0.0, 0.0, ""
    frames = []
    nut_frames = []     # agar reservoir S(x, z) at each frame, for the top view
    while w.time() < T_END:
        if w.population() >= MAX_RODS:
            stop = f"rod cap {MAX_RODS}"; break
        if time.time() - t0 > MAX_WALL_S:
            stop = f"wall-clock budget {MAX_WALL_S:g} s"; break
        p0, p1, n_local, s_local = biology_step(w, y_floor, surf,
                                                with_eps=True)
        cx = 0.5 * (p0 + p1)
        if np.hypot(cx[:, 0], cx[:, 2]).max() > 0.88 * BOX_XZ / 2:
            stop = "colony reached the box wall"; break
        if MAKE_ANIMATION and w.time() >= next_frame:
            # keep both end caps: a rod drawn as a segment shows the in-plane
            # alignment, which a dot at its centre would throw away
            frames.append((w.time(), p0.copy(), p1.copy()))
            nut_frames.append(surf.S.copy())
            next_frame += FRAME_DT
        if w.time() >= next_report:
            # core vs rim is the whole point, so report them separately: a
            # single mean would hide the core shutting down behind a rim that
            # is still growing hard.
            rad = np.hypot(cx[:, 0], cx[:, 2])
            r_max = max(rad.max(), 1e-9)
            core = rad < 0.35 * r_max
            rim = rad > 0.75 * r_max
            s_core = s_local[core].mean() if core.any() else np.nan
            s_rim = s_local[rim].mean() if rim.any() else np.nan
            print(f"    t = {w.time()/3600:5.2f} h   rods {w.population():6d}"
                  f"   height {cx[:,1].max()-y_floor:5.1f} um"
                  f"   radius {r_max:5.1f} um"
                  f"   S core {s_core:5.3f} / rim {s_rim:5.3f}"
                  f"   agar left {100*surf.fraction_left():4.1f}%"
                  f"   bonds {w.bond_count()}", flush=True)
            next_report += REPORT_DT
        w.run_until(w.time() + CONTROL_DT)

    p0, p1 = rod_ends(w)
    cx = 0.5 * (p0 + p1)
    print(f"\n  stopped ({stop or 'T_END'}): {w.population()} rods, "
          f"{w.time()/3600:.2f} h in {time.time()-t0:.0f} s wall")
    np.savez_compressed(DATA / "colony.npz", p0=p0, p1=p1, t=w.time(),
                        surface_nutrient=surf.S, nut_bin=surf.bin,
                        box_xz=BOX_XZ)
    figure_depletion(surf, cx, y_floor)
    figure_colony(cx, w.time() / 3600, len(cx))
    if MAKE_ANIMATION and frames:
        animate(frames, y_floor, nut_frames, surf.half)
        animate_cross_section(frames, y_floor)
    return cx


def figure_colony(cx, t_h, n):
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
    print(f"  figure -> {FIGS / 'bacillus_density.svg'}")


def figure_depletion(surf, cx, y_floor):
    """What the reservoir did: the depleted map, and radial profiles.

    The claim being evidenced is that the CORE runs out first and switches
    from dividing to making matrix, while the rim keeps growing. A map alone
    would not show that - the radial profiles put remaining nutrient, growth
    rate and EPS rate on the same axis so the crossover is visible."""
    half = BOX_XZ / 2
    rad = np.hypot(cx[:, 0], cx[:, 2])
    s_local = surf.at(cx[:, 0], cx[:, 2])
    n_local = nutrient(cx[:, 1], y_floor, s_local)
    monod = n_local / (KS + n_local)
    mu = MU_MAX * monod
    eps = EPS_MAX * (EPS_MIN_FRAC
                     + (1 - EPS_MIN_FRAC) * (1 - monod) ** EPS_STARVE_HILL)

    fig, ax = plt.subplots(1, 2, figsize=(13.0, 4.8))

    im = ax[0].imshow(surf.S, origin="lower", extent=(-half, half, -half, half),
                      cmap="YlGn", vmin=0.0, vmax=N0)
    fig.colorbar(im, ax=ax[0], label="nutrient left in the agar, $S$")
    ax[0].plot(cx[:, 0], cx[:, 2], ".", ms=0.6, color="0.25", alpha=0.35)
    ax[0].set_aspect("equal")
    ax[0].set_xlabel(r"$x$ ($\mu$m)"); ax[0].set_ylabel(r"$z$ ($\mu$m)")
    ax[0].set_title("substrate reservoir (dots: cells)")

    nb = 24
    edges = np.linspace(0, max(rad.max(), 1e-9), nb + 1)
    mid = 0.5 * (edges[:-1] + edges[1:])
    which = np.clip(np.digitize(rad, edges) - 1, 0, nb - 1)

    def profile(v):
        out = np.full(nb, np.nan)
        for b in range(nb):
            m = which == b
            if m.any():
                out[b] = v[m].mean()
        return out

    ax[1].plot(mid, profile(s_local), "-o", ms=3, color="#55A868",
               label="nutrient left $S$")
    ax[1].plot(mid, profile(mu) / max(MU_MAX, 1e-12), "-s", ms=3,
               color="#4C72B0", label=r"growth rate / $\mu_{max}$")
    ax[1].plot(mid, profile(eps) / max(EPS_MAX, 1e-12), "-^", ms=3,
               color="#C44E52", label="EPS rate / max")
    ax[1].set_xlabel(r"distance from colony centre ($\mu$m)")
    ax[1].set_ylabel("fraction of maximum")
    ax[1].set_ylim(-0.05, 1.05)
    ax[1].set_title("core exhausted, rim still growing")
    ax[1].legend(loc="center right")

    fig.tight_layout()
    fig.savefig(FIGS / "nutrient_depletion.svg", bbox_inches="tight")
    fig.savefig(FIGS / "nutrient_depletion.png", bbox_inches="tight", dpi=150)
    plt.close(fig)
    print(f"  figure -> {FIGS / 'nutrient_depletion.svg'}")


def animate(frames, y_floor, nut_frames, nut_half):
    """Top view of the colony over time, each rod drawn as a segment.

    Rods are drawn as line segments rather than points because the orientation
    is the whole reason for using rods: a scatter of centres would look like
    the sphere model and hide the alignment. Colour is height above the agar,
    so a cell leaving the basal plane stands out - that escape is what the
    competition between substrate and cell-cell adhesion is supposed to drive.

    Underneath the rods the agar reservoir S(x, z) is drawn as a heatmap, so
    the depletion zone can be watched spreading out from under the core.

    LineCollection is used instead of one plot call per rod because at ~10^4
    rods per frame the per-artist overhead dominates and the render crawls."""
    from matplotlib.collections import LineCollection
    from matplotlib import animation

    lim = max(np.abs(np.r_[frames[-1][1][:, [0, 2]],
                           frames[-1][2][:, [0, 2]]]).max() * 1.06, 10.0)
    hmax = max(float((0.5 * (a[:, 1] + b[:, 1])).max()) for _, a, b in frames)
    hmax = max(hmax - y_floor, 1e-6)

    fig, ax = plt.subplots(figsize=(7.6, 5.8))
    # same orientation as figure_depletion: S is indexed [z, x]
    nut = ax.imshow(nut_frames[0], origin="lower", cmap="YlGn",
                    vmin=0.0, vmax=N0, interpolation="nearest", zorder=0,
                    extent=(-nut_half, nut_half, -nut_half, nut_half))
    ax.set_xlim(-lim, lim); ax.set_ylim(-lim, lim); ax.set_aspect("equal")
    ax.set_xlabel(r"$x$ ($\mu$m)"); ax.set_ylabel(r"$z$ ($\mu$m)")
    lc = LineCollection([], cmap="magma", norm=plt.Normalize(0.0, hmax),
                        capstyle="round", zorder=2)
    ax.add_collection(lc)
    fig.colorbar(lc, ax=ax, label=r"height above agar ($\mu$m)", pad=0.02)
    fig.colorbar(nut, ax=ax, label="nutrient left in the agar, $S$", pad=0.02)
    title = ax.set_title("")
    fig.tight_layout()

    # Draw each rod at its TRUE width. Matplotlib line widths are in points, so
    # a fixed value would make rods look thinner as the view widens, and a
    # confluent monolayer would read as sparse when the cells are in fact
    # touching - exactly the thing this animation is meant to show. Convert
    # 2*R_ROD micrometres into points using the axes size after tight_layout.
    fig.canvas.draw()
    ax_w_in = ax.get_window_extent().width / fig.dpi
    points_per_um = (ax_w_in * 72.0) / (2 * lim)
    lc.set_linewidth(max(2 * R_ROD * points_per_um, 0.35))

    def update(i):
        t, a, b = frames[i]
        segs = np.stack([np.c_[a[:, 0], a[:, 2]], np.c_[b[:, 0], b[:, 2]]],
                        axis=1)
        height = 0.5 * (a[:, 1] + b[:, 1]) - y_floor
        order = np.argsort(height)          # tall rods drawn last, so on top
        lc.set_segments(segs[order])
        lc.set_array(height[order])
        nut.set_data(nut_frames[i])
        title.set_text(f"t = {t/3600:5.2f} h    {len(a)} rods")
        return nut, lc, title

    anim = animation.FuncAnimation(fig, update, frames=range(len(frames)),
                                   blit=False, interval=1000 / ANIM_FPS)
    try:
        anim.save(ANIM / "bacillus_top.mp4", writer=animation.FFMpegWriter(
            fps=ANIM_FPS, bitrate=3600,
            extra_args=["-preset", "veryfast", "-pix_fmt", "yuv420p"]))
        print(f"  animation -> {ANIM / 'bacillus_top.mp4'}")
    except Exception as exc:
        print(f"  (mp4 skipped: {exc})")
    anim.save(ANIM / "bacillus_top.gif",
              writer=animation.PillowWriter(fps=ANIM_FPS))
    print(f"  animation -> {ANIM / 'bacillus_top.gif'}")
    plt.close(fig)


def animate_cross_section(frames, y_floor):
    """Cross-sectional view: the x-y plane, looking along z.

    A SLAB of thickness CROSS_SLAB centred on z = 0 is shown, not the whole
    colony projected flat. Projecting everything would stack the full depth of
    the colony into one image and the vertical structure - how thick the film
    is, which cells have left the basal layer - would be buried under rods
    that are tens of micrometres away.

    Colour is depth within the slab, |z|, because the two things a height
    colour would show are already the y axis here. Depth tells you instead
    which rods are near the cutting plane and which are behind it.

    The agar surface is drawn as a solid line, so a cell leaving the
    substratum is obvious."""
    from matplotlib.collections import LineCollection
    from matplotlib import animation

    half_slab = CROSS_SLAB / 2.0
    xlim = max(np.abs(np.r_[frames[-1][1][:, 0], frames[-1][2][:, 0]]).max()
               * 1.06, 10.0)
    ytop = max(float(max((0.5 * (a[:, 1] + b[:, 1])).max()
                         for _, a, b in frames)) - y_floor, 1.0) * 1.25

    # Size the figure to the data. The aspect is kept EQUAL - a cross-section
    # with a stretched vertical axis would make a flat film look like a tall
    # mound - so the figure has to follow the colony's real proportions, or
    # most of the panel is blank.
    ax_w_in = 6.4
    fig_h = float(np.clip(ax_w_in * (ytop + 0.5) / (2 * xlim) + 1.5, 2.6, 8.0))
    fig, ax = plt.subplots(figsize=(ax_w_in + 1.9, fig_h))
    ax.set_xlim(-xlim, xlim)
    ax.set_ylim(-0.5, ytop)
    ax.set_aspect("equal")
    ax.set_xlabel(r"$x$ ($\mu$m)")
    ax.set_ylabel(r"height above agar, $y$ ($\mu$m)")
    ax.axhline(0.0, color="0.25", lw=1.6, zorder=1)   # the agar surface
    lc = LineCollection([], cmap="viridis", norm=plt.Normalize(0.0, half_slab),
                        capstyle="round", zorder=2)
    ax.add_collection(lc)
    fig.colorbar(lc, ax=ax, label=r"|$z$| from the cutting plane ($\mu$m)")
    title = ax.set_title("")
    fig.tight_layout()

    # true rod width, in points, from the axes size (see animate())
    fig.canvas.draw()
    ax_w_in = ax.get_window_extent().width / fig.dpi
    lc.set_linewidth(max(2 * R_ROD * (ax_w_in * 72.0) / (2 * xlim), 0.35))

    def update(i):
        t, a, b = frames[i]
        zc = 0.5 * (a[:, 2] + b[:, 2])
        keep = np.abs(zc) <= half_slab
        if not keep.any():
            lc.set_segments([])
            lc.set_array(np.array([]))
        else:
            aa, bb = a[keep], b[keep]
            segs = np.stack([np.c_[aa[:, 0], aa[:, 1] - y_floor],
                             np.c_[bb[:, 0], bb[:, 1] - y_floor]], axis=1)
            depth = np.abs(zc[keep])
            order = np.argsort(-depth)      # nearest the plane drawn last
            lc.set_segments(segs[order])
            lc.set_array(depth[order])
        title.set_text(f"t = {t/3600:5.2f} h    {int(keep.sum())} rods "
                       f"within |z| < {half_slab:g} " r"$\mu$m")
        return lc, title

    anim = animation.FuncAnimation(fig, update, frames=range(len(frames)),
                                   blit=False, interval=1000 / ANIM_FPS)
    try:
        anim.save(ANIM / "bacillus_cross_section.mp4",
                  writer=animation.FFMpegWriter(
                      fps=ANIM_FPS, bitrate=3600,
                      extra_args=["-preset", "veryfast", "-pix_fmt", "yuv420p"]))
        print(f"  animation -> {ANIM / 'bacillus_cross_section.mp4'}")
    except Exception as exc:
        print(f"  (mp4 skipped: {exc})")
    anim.save(ANIM / "bacillus_cross_section.gif",
              writer=animation.PillowWriter(fps=ANIM_FPS))
    print(f"  animation -> {ANIM / 'bacillus_cross_section.gif'}")
    plt.close(fig)


def main():
    for d in (DATA, FIGS, ANIM):
        d.mkdir(parents=True, exist_ok=True)
    run_colony()


if __name__ == "__main__":
    main()
