#!/usr/bin/env python3
"""
BIOFILM WRINKLING WITH ROD-SHAPED CELLS (BACILLUS)
==================================================

THE HYPOTHESIS
--------------
Ridge formation comes from the GEOMETRIC ANISOTROPY of rod-shaped cells, not
from the nutrient and adhesion rules alone. A growing monolayer of rods
develops NEMATIC ORDER; that order is frustrated at +1/2 TOPOLOGICAL DEFECTS;
cells verticalise at those defects; and that out-of-plane escape is what seeds
buckling and, at colony scale, ridges.

WHY THE SPHERE MODEL FAILED, AND WHY THAT IS EVIDENCE FOR THIS
--------------------------------------------------------------
The same nutrient and adhesion rules with SPHERICAL cells
(`biofilm_wrinkles.py`) produced a perfectly smooth dome: 18045 particles,
aspect ratio 4.6, angular modulation rms 0.036 with no dominant mode. Reducing
the nutrient decay length more than twofold changed the aspect ratio by 2% and
still gave nothing. That is what you expect if the ordering field is missing
entirely: spheres have no orientation, so there are no defects, so no point on
the colony is a preferred site for out-of-plane growth, and stress is relieved
isotropically by doming.

So this is a test of a mechanism, not a parameter sweep.

WHAT THE ROD GEOMETRY BUYS, ALL OF IT ALREADY IN THE ENGINE
-----------------------------------------------------------
  * Division is AXIAL. `divide_rod` lays the two daughters end to end along
    the mother's current axis, so a rod lying flat makes daughters lying flat.
    The monolayer is planar automatically - no division-direction control is
    needed, which a sphere model would have had to add by hand.
  * Alignment is STERIC. A bacillus is two end spheres joined by a spine bond,
    and rod-rod contacts resolve through the segment-segment
    `collisions_extended` force. Two rods pushed together minimise overlap by
    lying parallel, so alignment emerges from contact alone.
  * Growth is ANISOTROPIC. Mass lengthens the spine and the rod divides when
    L >= 2*L_birth + 2r, so growth itself pushes in-plane - that is the
    compression source.
  * The symmetry is ALREADY BROKEN. `divide_rod` puts a +-0.01 um jitter on
    the daughter's far end, which is the seed a buckling instability needs.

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
DECAY = 0.50             # um. Must be below the film thickness or nothing starves.
KS = 0.15
MU_MAX = np.log(2) / 1200.0       # 20 min doubling where nutrient saturates

# --- matrix (EPS) ------------------------------------------------------------
LAMBDA_EPS = 1.0        # um, matrix influence range, = sqrt(D/k)
D_EPS = 0.8
K_EPS = D_EPS / LAMBDA_EPS ** 2
EPS_MAX = 0.80
EPS_MIN_FRAC = 0.01
EPS_HILL = 1.0

# --- mechanics ---------------------------------------------------------------
ADH_RANGE = 0.5
ADH_STRENGTH = 1.0
ADH_HILL = 2.0
SUB_SPRING = 20.0
SUB_RATE = 1.0
SUB_EXTENSION = 0.5
MAX_SURFACE_BONDS = 1
DRAG = 10.0
BROWNIAN = 0.15
GRAVITY = 0.45

# --- colony ------------------------------------------------------------------
BOX_XZ = 250.0
BOX_Y = 50.0
SEED_N = 5
SEED_RADIUS = 10.0
T_END = 6 * 3600.0
MAX_RODS = 14000
MAX_WALL_S = 3000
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


def nutrient(y, y_floor):
    return N0 * np.exp(-(y - y_floor) / DECAY)


def model(box_xz, box_y, adhesion_half, with_eps=True):
    res = 2 ** DEPTH
    hmin = min(box_xz / res, box_y / res)
    cfl = D_EPS * DT / hmin ** 2
    if with_eps and cfl > 1 / 6:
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
        {"type": "constant_growth", "rate": 0.0, "deviation": 0.08},
        {"type": "mitosis"},
        {"type": "cell_adhesion",
         "sites": [{"site_id": "adhesin"}],
         "max_surface_bonds": MAX_SURFACE_BONDS,
         "max_cell_bonds": MAX_SURFACE_BONDS,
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
    if with_eps:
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


def biology_step(w, y_floor, with_eps=True):
    """Growth, matrix and substrate adhesion from the local nutrient."""
    p0, p1 = rod_ends(w)
    centre_y = 0.5 * (p0[:, 1] + p1[:, 1])
    ids = list(w.cell_ids())
    mass = np.array(w.masses(), dtype=float)

    n_local = nutrient(centre_y, y_floor)
    monod = n_local / (KS + n_local)
    w.set_cell_growth_rates(ids, (MU_MAX * monod * mass).tolist())
    w.set_cell_adhesion_factors(ids, monod.tolist())
    if with_eps:
        eps = EPS_MAX * (EPS_MIN_FRAC +
                         (1 - EPS_MIN_FRAC) * (1 - monod) ** EPS_HILL)
        w.set_cell_secretion_rates(ids, eps.tolist(), "eps")
    return p0, p1, n_local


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
    half = calibrate_half()
    print(f"  adhesion half-saturation, one cell width from a lone secretor: "
          f"{half:.3e}")
    w = load_world(model(BOX_XZ, BOX_Y, half, with_eps=True))
    n = seed_flat(w, SEED_N, SEED_RADIUS, y_floor, np.random.default_rng(SEED))
    print(f"  seeded {n} rods flat in a {SEED_RADIUS:g} um disc\n")

    t0, next_report, next_frame, stop = time.time(), 0.0, 0.0, ""
    frames = []
    while w.time() < T_END:
        if w.population() >= MAX_RODS:
            stop = f"rod cap {MAX_RODS}"; break
        if time.time() - t0 > MAX_WALL_S:
            stop = f"wall-clock budget {MAX_WALL_S:g} s"; break
        p0, p1, n_local = biology_step(w, y_floor, with_eps=True)
        cx = 0.5 * (p0 + p1)
        if np.hypot(cx[:, 0], cx[:, 2]).max() > 0.88 * BOX_XZ / 2:
            stop = "colony reached the box wall"; break
        if MAKE_ANIMATION and w.time() >= next_frame:
            # keep both end caps: a rod drawn as a segment shows the in-plane
            # alignment, which a dot at its centre would throw away
            frames.append((w.time(), p0.copy(), p1.copy()))
            next_frame += FRAME_DT
        if w.time() >= next_report:
            print(f"    t = {w.time()/3600:5.2f} h   rods {w.population():6d}"
                  f"   height {cx[:,1].max()-y_floor:5.1f} um"
                  f"   radius {np.hypot(cx[:,0],cx[:,2]).max():5.1f} um"
                  f"   <N> {n_local.mean():.3f}   bonds {w.bond_count()}",
                  flush=True)
            next_report += REPORT_DT
        w.run_until(w.time() + CONTROL_DT)

    p0, p1 = rod_ends(w)
    cx = 0.5 * (p0 + p1)
    print(f"\n  stopped ({stop or 'T_END'}): {w.population()} rods, "
          f"{w.time()/3600:.2f} h in {time.time()-t0:.0f} s wall")
    np.savez_compressed(DATA / "colony.npz", p0=p0, p1=p1, t=w.time())
    figure_colony(cx, w.time() / 3600, len(cx))
    if MAKE_ANIMATION and frames:
        animate(frames, y_floor)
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


def animate(frames, y_floor):
    """Top view of the colony over time, each rod drawn as a segment.

    Rods are drawn as line segments rather than points because the orientation
    is the whole reason for using rods: a scatter of centres would look like
    the sphere model and hide the alignment. Colour is height above the agar,
    so a cell leaving the basal plane stands out - that escape is what the
    competition between substrate and cell-cell adhesion is supposed to drive.

    LineCollection is used instead of one plot call per rod because at ~10^4
    rods per frame the per-artist overhead dominates and the render crawls."""
    from matplotlib.collections import LineCollection
    from matplotlib import animation

    lim = max(np.abs(np.r_[frames[-1][1][:, [0, 2]],
                           frames[-1][2][:, [0, 2]]]).max() * 1.06, 10.0)
    hmax = max(float((0.5 * (a[:, 1] + b[:, 1])).max()) for _, a, b in frames)
    hmax = max(hmax - y_floor, 1e-6)

    fig, ax = plt.subplots(figsize=(6.4, 5.8))
    ax.set_xlim(-lim, lim); ax.set_ylim(-lim, lim); ax.set_aspect("equal")
    ax.set_xlabel(r"$x$ ($\mu$m)"); ax.set_ylabel(r"$z$ ($\mu$m)")
    lc = LineCollection([], cmap="magma", norm=plt.Normalize(0.0, hmax),
                        capstyle="round")
    ax.add_collection(lc)
    fig.colorbar(lc, ax=ax, label=r"height above agar ($\mu$m)")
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
        title.set_text(f"t = {t/3600:5.2f} h    {len(a)} rods")
        return lc, title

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
