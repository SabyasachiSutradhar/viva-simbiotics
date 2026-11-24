#!/usr/bin/env python3
"""
BIOFILM WRINKLING ON AN AGAR PLATE
==================================
A colony grown from a central inoculum on nutrient agar, with the three rules
that produce radial ridges in the top view.

THE SETUP
---------
Nutrient comes from the agar and falls off exponentially with height above it:

        N(y) = N0 * exp(-(y - y_agar) / DECAY)                         (1)

That single assumption drives everything else, because both growth and matrix
production are read from it:

  bottom of the film          top of the film
  ------------------          ---------------
  nutrient-rich               nutrient-poor
  grows fast                  barely grows
  binds the AGAR strongly     does not touch the agar
  weak cell-cell attraction   strong cell-cell attraction (lots of EPS)

Growth follows Monod in the local nutrient, mu(N) = mu_max * N/(Ks+N).
EPS secretion is the inverse, so a starved cell stops dividing and makes matrix
instead. Cell-cell attraction is then read FROM the matrix field: the
`chemical_adhesion` force pulls two neighbours together in proportion to the
EPS concentration MIDWAY BETWEEN THEM, so it asks "is there matrix between
these two cells", not "is either of them a secretor". A cell pushed into a
matrix-rich region therefore sticks there, which is how biofilms recruit
passers-by.

WHY RIDGES APPEAR
-----------------
A sheet glued to a substratum and growing in-plane is in COMPRESSION: it wants
more area than it is allowed. It relieves that by buckling out of plane. Two
ingredients are essential, and both were found the hard way here:

  * The film must be ANCHORED to the agar. Cells carry a binding site, the agar
    face carries the matching structure, and the ONLY interaction declared is
    site <-> surface - so this makes substrate bonds and no cell-cell bonds at
    all. Without the anchor an early version slid outward and spread to the box
    wall as a flat 6 um disc: growth relieved itself by spreading and no
    compression ever built up.

  * The film must grow THICKER than the nutrient reaches, or nothing is ever
    starved, no matrix is made, and there is no cohesion to hold a fold up. So
    DECAY must be a few micrometres - smaller than the film thickness. An
    earlier run with an effective depth of 15 um never starved a single cell:
    mean nutrient stayed at 0.96 and the colony just spread.

A third, smaller point: matrix production needs a constitutive FLOOR
(EPS_MIN_FRAC). With purely starvation-induced EPS a young film is well fed, so
it makes none, so it has no cohesion, so it spreads into a monolayer and never
thickens enough for anything to starve. The floor breaks that circle.

WHAT THIS IS AND IS NOT
-----------------------
Each particle is a coarse-grained CLUSTER of about eight E. coli (a 1 um-radius
sphere), not one bacterium: a real wrinkled colony is centimetres across and
holds of order 10^11 cells, so no particle model resolves it. The 100 founders
are 100 founder clusters. R_CELL = 0.5 gives literal single cells - it is
roughly 40x slower and reaches a much smaller colony.

The ridges produced here are a thickness modulation of a spreading film. Real
colony wrinkling also involves localized cell death as a stress focus, matrix
anisotropy, osmotic swelling and delamination from the agar, none of which are
modelled. Read the output as "these rules, with this mechanics, give radial
ridges", not as evidence that nature takes this route.

OUTPUT
------
    figures/density_heatmap.svg / .png   the final top-down density map
    data/final_state.npz                 positions and radii, to replot

Set MAKE_ANIMATION = True for the top-view movie as well.

RUN
---
    PYTHONPATH=/path/to/viva-simbiotics python biofilm_wrinkles.py
"""

from __future__ import annotations

import pathlib
import sys
import time

import numpy as np

HERE = pathlib.Path(__file__).resolve().parent
ROOT = HERE.parent.parent
sys.path.insert(0, str(ROOT))

import logging                                          # noqa: E402
import warnings                                          # noqa: E402

import matplotlib                                        # noqa: E402
matplotlib.use("Agg")
import matplotlib.pyplot as plt                          # noqa: E402

# Arial is usually absent on Linux. Liberation Sans is metrically identical and
# matplotlib substitutes it silently once these are quietened; the SVG still
# names Arial first, so it renders as Arial anywhere Arial exists.
warnings.filterwarnings("ignore", message=".*findfont.*")
logging.getLogger("matplotlib.font_manager").setLevel(logging.ERROR)

from viva_simbiotics.schema import load_world            # noqa: E402

DATA = HERE / "data"
FIGS = HERE / "figures"
ANIM = HERE / "animations"

# =============================================================================
# PARAMETERS - everything worth turning is here
# =============================================================================
# NOTE ON AXES: this engine's vertical is Y, not Z - `gravity` is applied along
# -y and the `surfaces` spec names faces the same way. So the agar is the y_min
# face, nutrient falls off in +y, and the top view is the x-z plane.
BOX_XZ = 150.0          # um, lateral extent
BOX_Y = 36.0            # um, height above the agar
R_CELL = 1.0            # um, particle radius (a coarse-grained cell cluster)
SEED_N = 100            # founder particles on the agar
SEED_RADIUS = 12.0      # um, radius of the central inoculum disc
Y_FLOOR = -BOX_Y / 2    # the agar surface

# --- nutrient: an imposed exponential profile, equation (1) ------------------
N0 = 1.0                # concentration at the agar surface
DECAY = 4.5             # um. MUST be smaller than the film thickness, or
                        # nothing starves and no ridges form.
KS = 0.15               # Monod half-saturation
MU_MAX = np.log(2) / 1200.0     # 20 min doubling where nutrient saturates

# --- matrix (EPS), which mediates cell-cell attraction ----------------------
LAMBDA_EPS = 8.0        # um, how far matrix influence reaches, = sqrt(D/k)
D_EPS = 0.8             # um^2/s - a polymer, so slow
K_EPS = D_EPS / LAMBDA_EPS ** 2
EPS_MAX = 0.30          # secretion of a fully starved cell
EPS_MIN_FRAC = 0.10     # constitutive floor (see the docstring)
EPS_HILL = 3.0          # sharpness of the starvation switch

# --- mechanics ---------------------------------------------------------------
ADH_RANGE = 1.2         # um surface gap over which matrix pulls
ADH_STRENGTH = 7.0      # cell-cell attraction; above ~9 the integrator suffers
ADH_HILL = 2.0          # >1 sharpens the matrix switch
SUB_SPRING = 55.0       # substrate bond stiffness
SUB_RATE = 40.0         # substrate bonding rate (1/s), gated per cell
SUB_EXTENSION = 0.7     # substrate bond breaks past 70% extension
MAX_SURFACE_BONDS = 4
DRAG = 6.0
BROWNIAN = 0.2
GRAVITY = 0.45          # settles cells onto the agar

# --- run ---------------------------------------------------------------------
DEPTH = 5               # 2^5 = 32 field voxels per axis (EPS only)
DT = 0.10               # s, engine timestep
CONTROL_DT = 20.0       # s, how often the biology is recomputed
T_END = 10.0 * 3600.0   # s
MAX_CELLS = 20000       # stop here (memory and wall clock)
MAX_WALL_S = 5400       # stop here too, rather than run forever
SEED = 20261110

MAKE_ANIMATION = False  # True also writes animations/biofilm_top.mp4 + .gif
FRAME_DT = 120.0        # s between reports (and animation frames)
BIN = 2.5               # um, bin size of the density heatmap

RES = 2 ** DEPTH
HX = BOX_XZ / RES
HY = BOX_Y / RES

plt.rcParams.update({
    "svg.fonttype": "none",            # keep SVG text editable
    "font.family": ["Arial", "Liberation Sans", "Helvetica", "DejaVu Sans"],
    "font.size": 12, "axes.labelsize": 12, "axes.titlesize": 12,
    "xtick.labelsize": 12, "ytick.labelsize": 12,
    "xtick.direction": "in", "ytick.direction": "in",
    "xtick.top": True, "ytick.right": True,
    "axes.linewidth": 0.9,
})


def nutrient(y):
    """Equation (1): the imposed exponential profile above the agar."""
    return N0 * np.exp(-(y - Y_FLOOR) / DECAY)


def check_stability():
    """Explicit diffusion needs D*dt/min(h)^2 <= 1/6 (six neighbours in 3D).

    The engine refuses a model that violates this; failing here with a useful
    message beats failing in the loader."""
    cfl = D_EPS * DT / min(HX, HY) ** 2
    if cfl > 1 / 6:
        raise SystemExit(
            f"EPS diffusion unstable: D*dt/h^2 = {cfl:.3f} > 1/6. "
            f"Lower DT or D_EPS, or raise BOX_Y / lower DEPTH.")
    return cfl


def model(adhesion_half):
    return {
        "domain": {"size": [BOX_XZ, BOX_Y, BOX_XZ]},
        "boundaries": {"x": "solid", "y": "solid", "z": "solid"},
        "constants": {"TIME_STEP": DT},
        # only EPS is a field; nutrient is the analytic profile above
        "chemicals": [{"name": "eps", "diffusion": D_EPS,
                       "degradation": K_EPS}],
        "diffusion": {"type": "standard", "depth": DEPTH},
        # --- substrate adhesion: cell site <-> agar surface, nothing else ----
        "interaction_mechanisms": [{
            "id": "substratum_bond",
            "spring_constant": SUB_SPRING,
            "extension_percentage": SUB_EXTENSION,
            "spring_offset": 0.0,
            "rate": SUB_RATE,
        }],
        "interactions": [{"id": "i_sub", "partner_a": "adhesin",
                          "partner_b": "agar",
                          "mechanism": "substratum_bond"}],
        "surface_properties": [{"id": "substratum",
                                "surface_structures": "agar"}],
        "surfaces": {"y": {"min": "agar"}},
        "forces": [
            {"type": "collisions_complete"},
            # cell-cell attraction, strong only where matrix lies between
            {"type": "chemical_adhesion", "chemical": "eps",
             "range": ADH_RANGE, "strength": ADH_STRENGTH,
             "half": adhesion_half, "hill": ADH_HILL},
            {"type": "friction", "constant": DRAG},
            {"type": "brownian", "constant": BROWNIAN},
            {"type": "gravity", "constant": GRAVITY},
            {"type": "interactions"},        # makes the substrate bonds pull
        ],
        "species": [{
            "name": "cell",
            "morphology": {"type": "sphere", "diameter": 2 * R_CELL},
            "behaviours": [
                {"type": "constant_growth", "rate": 0.0, "deviation": 0.08},
                {"type": "mitosis"},
                {"type": "secretor", "chemical": "eps", "rate": 0.0},
                {"type": "cell_adhesion",
                 "sites": [{"site_id": "adhesin"}],
                 "max_surface_bonds": MAX_SURFACE_BONDS,
                 "max_cell_bonds": MAX_SURFACE_BONDS,
                 "local_factor": 1.0,
                 "can_bond_to_self": False},
            ],
        }],
        "populations": [],
        "seed": SEED,
    }


def calibrate_adhesion_half():
    """Set the matrix switch from the model rather than by eye.

    `half` is the EPS concentration one cell diameter from a lone steady
    secretor, so attraction turns on exactly when a neighbour is close enough
    to touch. Picking this number by hand is the easiest way to get a picture
    that looks right for the wrong reason."""
    m = model(adhesion_half=1.0)
    m["forces"] = [f for f in m["forces"] if f["type"] != "chemical_adhesion"]
    w = load_world(m)
    cid = w.spawn_at("cell", (0.0, 0.0, 0.0))
    w.set_cell_secretion_rates([cid], [EPS_MAX], "eps")
    w.run_until(600.0)                       # settle to steady state
    return float(w.extracellular_concentration_interpolated(
        "eps", (2 * R_CELL, 0.0, 0.0)))


def seed_cells(w, rng, jitter=0.18):
    """SEED_N founders in a central disc on the agar.

    On a jittered hexagonal lattice, NOT by rejection sampling: 100 founders at
    this spacing need ~73% areal coverage, and random sequential placement of
    discs jams near 54%, so a rejection loop never terminates (it hung an early
    version). The jitter removes the crystalline symmetry, which matters
    because a perfectly symmetric inoculum biases which ridge pattern forms."""
    spacing = 2.05 * R_CELL
    y = Y_FLOOR + R_CELL
    pts = []
    n_ring = int(np.ceil(np.sqrt(SEED_N))) + 3
    for row in range(-n_ring, n_ring + 1):
        for col in range(-n_ring, n_ring + 1):
            x = spacing * (col + 0.5 * (row & 1))
            z = spacing * row * np.sqrt(3) / 2
            if np.hypot(x, z) <= SEED_RADIUS:
                pts.append((x, z))
    pts.sort(key=lambda q: q[0] ** 2 + q[1] ** 2)
    if len(pts) < SEED_N:
        raise SystemExit(
            f"SEED_RADIUS {SEED_RADIUS} um fits only {len(pts)} founders at "
            f"{spacing:.2f} um spacing; raise SEED_RADIUS or lower SEED_N.")
    for x, z in pts[:SEED_N]:
        dx, dz = rng.normal(0.0, jitter * R_CELL, 2)
        w.spawn_at("cell", (float(x + dx), y, float(z + dz)))


def density_map(pos, bin_um=BIN):
    """Particles per (x, z) bin, looking straight down - the top view.

    For a film of roughly uniform packing this column count is proportional to
    local THICKNESS, so a ridge reads as a high-density line. That is why the
    density map is the right thing to plot for this question."""
    lim = max(np.abs(pos[:, 0]).max(), np.abs(pos[:, 2]).max()) * 1.05 + bin_um
    edges = np.arange(-lim, lim + bin_um, bin_um)
    h, _, _ = np.histogram2d(pos[:, 2], pos[:, 0], bins=[edges, edges])
    return h, edges


def figure_density(pos, t_h, path):
    h, edges = density_map(pos)
    fig, ax = plt.subplots(figsize=(6.6, 5.6))
    im = ax.imshow(h, origin="lower",
                   extent=(edges[0], edges[-1], edges[0], edges[-1]),
                   cmap="magma", interpolation="nearest")
    cb = fig.colorbar(im, ax=ax)
    cb.set_label(f"particles per {BIN:g} x {BIN:g} " r"$\mu$m$^2$ column")
    ax.set_aspect("equal")
    ax.set_xlabel(r"$x$ ($\mu$m)")
    ax.set_ylabel(r"$z$ ($\mu$m)")
    ax.set_title(f"biofilm density from above\n"
                 f"t = {t_h:.1f} h, {len(pos)} particles")
    fig.tight_layout()
    fig.savefig(path.with_suffix(".svg"), bbox_inches="tight")
    fig.savefig(path.with_suffix(".png"), bbox_inches="tight", dpi=150)
    plt.close(fig)


def animate(frames):
    from matplotlib import animation
    ANIM.mkdir(parents=True, exist_ok=True)
    lim = max(np.abs(frames[-1][1][:, [0, 2]]).max() * 1.08, 10.0)
    hmax = max((p[:, 1] - Y_FLOOR).max() for _, p in frames)
    fig, ax = plt.subplots(figsize=(6.0, 5.6))
    ax.set_xlim(-lim, lim); ax.set_ylim(-lim, lim); ax.set_aspect("equal")
    ax.set_xlabel(r"$x$ ($\mu$m)"); ax.set_ylabel(r"$z$ ($\mu$m)")
    sc = ax.scatter([], [], s=5, c=[], cmap="magma", vmin=0, vmax=hmax,
                    linewidths=0)
    fig.colorbar(sc, ax=ax, label=r"height above agar ($\mu$m)")
    title = ax.set_title("")
    fig.tight_layout()

    def update(i):
        t, p = frames[i]
        y = p[:, 1] - Y_FLOOR
        o = np.argsort(y)
        sc.set_offsets(np.c_[p[o, 0], p[o, 2]])
        sc.set_array(y[o])
        title.set_text(f"t = {t/3600:5.2f} h    {len(p)} particles")
        return sc, title

    anim = animation.FuncAnimation(fig, update, frames=range(len(frames)),
                                   blit=False, interval=80)
    try:
        anim.save(ANIM / "biofilm_top.mp4", writer=animation.FFMpegWriter(
            fps=12, bitrate=3000,
            extra_args=["-preset", "veryfast", "-pix_fmt", "yuv420p"]))
    except Exception as exc:
        print(f"    (mp4 skipped: {exc})")
    anim.save(ANIM / "biofilm_top.gif", writer=animation.PillowWriter(fps=12))
    plt.close(fig)


def main():
    for d in (DATA, FIGS):
        d.mkdir(parents=True, exist_ok=True)

    print("=" * 74)
    print("BIOFILM ON AGAR - exponential nutrient profile, EPS-mediated adhesion")
    print("=" * 74)
    cfl = check_stability()
    print(f"  box {BOX_XZ:g} x {BOX_Y:g} (up) x {BOX_XZ:g} um, "
          f"voxels {RES}^3 (h = {HX:g} x {HY:g} x {HX:g} um)")
    print(f"  nutrient N(y) = {N0:g} * exp(-(y-y_agar)/{DECAY:g} um);  "
          f"N = {nutrient(Y_FLOOR + 10):.3f} at 10 um above the agar")
    print(f"  EPS: lambda = {LAMBDA_EPS:g} um, D*dt/h^2 = {cfl:.3f} (limit 1/6)")

    half = calibrate_adhesion_half()
    print(f"  adhesion half-saturation, measured one cell diameter from a lone "
          f"secretor: {half:.3e}")

    w = load_world(model(adhesion_half=half))
    seed_cells(w, np.random.default_rng(SEED))
    print(f"  seeded {w.population()} founders in a {SEED_RADIUS:g} um disc\n")

    t0 = time.time()
    frames, next_frame, stop = [], 0.0, ""
    while w.time() < T_END:
        if w.population() >= MAX_CELLS:
            stop = f"cell cap {MAX_CELLS}"
            break
        if time.time() - t0 > MAX_WALL_S:
            stop = f"wall-clock budget {MAX_WALL_S:g} s"
            break

        pos = np.array(w.positions(), dtype=float)
        if np.hypot(pos[:, 0], pos[:, 2]).max() > 0.88 * BOX_XZ / 2:
            stop = ("colony reached the box wall - a confined colony is no "
                    "longer free to choose its own shape")
            break

        ids = list(w.cell_ids())
        mass = np.array(w.masses(), dtype=float)
        n_local = nutrient(pos[:, 1])
        monod = n_local / (KS + n_local)

        mu = MU_MAX * monod                                   # growth
        eps_rate = EPS_MAX * (EPS_MIN_FRAC +                  # matrix
                              (1 - EPS_MIN_FRAC) * (1 - monod) ** EPS_HILL)

        w.set_cell_growth_rates(ids, (mu * mass).tolist())
        w.set_cell_secretion_rates(ids, eps_rate.tolist(), "eps")
        # "bottom: high adhesion to the substrate" - a well-fed cell binds the
        # agar readily, a starved one does not bother
        w.set_cell_adhesion_factors(ids, monod.tolist())

        if w.time() >= next_frame:
            if MAKE_ANIMATION:
                frames.append((w.time(), pos.copy()))
            print(f"    t = {w.time()/3600:5.2f} h   particles {w.population():6d}"
                  f"   height {pos[:, 1].max() - Y_FLOOR:5.1f} um"
                  f"   radius {np.hypot(pos[:, 0], pos[:, 2]).max():5.1f} um"
                  f"   <N> {n_local.mean():.3f}   bonds {w.bond_count()}",
                  flush=True)
            next_frame += FRAME_DT

        w.run_until(w.time() + CONTROL_DT)

    pos = np.array(w.positions(), dtype=float)
    print(f"\n  stopped ({stop or 'reached T_END'}): {w.population()} particles,"
          f" {w.time()/3600:.2f} h in {time.time() - t0:.0f} s wall clock")

    np.savez_compressed(DATA / "final_state.npz", t=w.time(), pos=pos,
                        r=np.array(w.radii(), dtype=float))
    figure_density(pos, w.time() / 3600.0, FIGS / "density_heatmap")
    print(f"  figure -> {FIGS / 'density_heatmap.svg'}")
    if MAKE_ANIMATION and frames:
        animate(frames)
        print(f"  animation -> {ANIM / 'biofilm_top.mp4'}")


if __name__ == "__main__":
    main()
