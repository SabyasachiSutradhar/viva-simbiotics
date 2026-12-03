#!/usr/bin/env python3
"""
Rod-shaped (bacillus) biofilm on a depleting agar, with site-to-site
cell-cell spring bonds, ANIMATED WITH EACH ROD COLOURED BY ITS NUMBER OF
BONDS (0-9; 9 = 9 or more). A copy of biofilm_bacillus_SiteBonds.py: the
model and parameters are the same, only the animation colouring, the
output folder and the saved bond counts differ.

MODEL
-----
Cells are rods (r = 0.4 um, spine 2.0 um at birth) growing flat on an agar
floor at y = y_floor; the top view is the x-z plane.

  Nutrient    The agar is a 2D reservoir S(x, z) on NUT_BIN patches, starting
              at N0. A cell sees  n = S(x, z) * exp(-(y - y_floor) / DECAY)
              at its centre, grows at  MU_MAX * monod,  monod = n/(KS + n),
              and the biomass it makes is drawn from the patch under it
              (CAPACITY mass per um^2 empties a patch).
  EPS         A per-cell level in [0, 1], set each control step from the
              same Monod factor:
                  eps = EPS_MIN_FRAC + (1 - EPS_MIN_FRAC) (1 - monod)^EPS_HILL
              Starved cells (depleted core, upper layers) carry the most.
  Cell-cell   Engine force `site_adhesion` (sitebonds.rs). Each rod has
  bonds       SITES binding sites along its spine (ends included), each
              holding up to SLOTS bonds and at most one bond to a given
              partner. Every BOND_CHECK_DT, free pairs of sites of different
              rods whose surface gap is under SITE_RANGE attach at rate
              BOND_RATE * e (e = mean EPS of the two cells). A bond pulls with
                  CELL_SPRING_K * e * max(d - 2 R_ROD, 0)
              (rest length = rods touching; tension only, so overlap is left
              to the collision force), detaches at the Bell rate
                  K0 * exp(F / F0)
              (strained bonds turn over faster, so the network settles to
              relaxed bonds) and breaks once its surface gap exceeds
              SITE_RANGE. At division each bond moves to the nearest site of
              the two new cells.
  Substrate   Up to MAX_SUB_BONDS_PER_CAP springs per end cap to the agar
  bonds       (SUB_SPRING, SUB_RATE, breaking stretch SUB_EXTENSION).

  Drag        friction DRAG along a rod, ROD_DRAG_FACTOR * DRAG across it
              (`rod_drag_anisotropy`); spheres DRAG.

DT = 0.05 s: the spine spring of this rod is refused by the engine at 0.1 s;
with the sideways drag the limit is DRAG * ROD_DRAG_FACTOR < ~14 at 0.05 s.

OUTPUT (under sitebonds_bondcolor/)
------
    figures/bacillus_density.svg/.png    final colony density from above
    figures/nutrient_depletion.svg/.png  agar reservoir + radial profiles
    animations/bacillus_top_bondcount.mp4  top view, rods coloured by
                                         their number of cell bonds
                                         (0-9+), over the nutrient left
                                         in the agar
    data/colony.npz                      final rod ends, reservoir, bond
                                         positions and bonds per rod

RUN
---
    .venv/bin/python playground/biofilm_wrinkles/biofilm_bacillus_SiteBonds_BondColor.py
"""

from __future__ import annotations

import logging
import pathlib
import sys
import time
import warnings

import numpy as np

HERE = pathlib.Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parent.parent))     # the repo root

import matplotlib                                        # noqa: E402
matplotlib.use("Agg")                 # headless: render to files, no window
import matplotlib.pyplot as plt                          # noqa: E402

warnings.filterwarnings("ignore", message=".*findfont.*")
logging.getLogger("matplotlib.font_manager").setLevel(logging.ERROR)

from viva_simbiotics.schema import load_world            # noqa: E402

OUT = HERE / "sitebonds_bondcolor"
DATA = OUT / "data"
FIGS = OUT / "figures"
ANIM = OUT / "animations"

# =============================================================================
# PARAMETERS
# =============================================================================
# --- cells -------------------------------------------------------------------
R_ROD = 0.4              # um, rod radius
L_BIRTH = 2.0            # um, spine length at birth (2.8 um end to end)
DT = 0.05                # s, engine timestep

# --- nutrient ----------------------------------------------------------------
N0 = 1.0                 # agar nutrient at t = 0
DECAY = 2.0              # um, fall-off of nutrient with height above the agar
KS = 0.15                # Monod half-saturation
MU_MAX = np.log(2) / 1200.0   # 1/s, 20 min doubling at saturation
NUT_BIN = 2.0            # um, patch size of the agar reservoir
CAPACITY = 3.0           # biomass per um^2 of agar (~3 rod layers per patch)

# --- EPS level ---------------------------------------------------------------
EPS_MIN_FRAC = 0.01      # level at saturating nutrient (monod -> 1)
EPS_HILL = 1.0

# --- cell-cell bonds (site_adhesion) -------------------------------------------
SITES = 3                # binding sites along a spine (ends + middle)
SLOTS = 3                # bonds per site
SITE_RANGE = 0.50         # um, surface gap: attach below it, break beyond it
CELL_SPRING_K = 1.0      # spring constant of each bond at e = 1 (k = K * e)
BOND_RATE = 0.10          # 1/s per free pair of sites at e = 1
BOND_CHECK_DT = 1.0      # s between searches for new bonds
K0 = 0.001                # 1/s, detachment rate of an unloaded bond (~10 s)
F0 = 1.0                 # characteristic detachment force. Compare with the
                         # bond force per um of stretch, K * e = 0.08 (well
                         # fed, e ~ 0.16) to 0.5 (starved): F0 / (K e) of
                         # 0.2-1.25 um, the lenient side of the two-cell
                         # tests (strained bonds survive long enough to pull
                         # cells together and align them)
# --- substrate bonds ---------------------------------------------------------
SUB_SPRING = 10.0
SUB_RATE = 10.0           # 1/s
SUB_EXTENSION = 0.5
MAX_SUB_BONDS_PER_CAP = 1

# --- other mechanics ---------------------------------------------------------
COLLISION_K = 100.0
DRAG = 5.0               # friction along a rod (and on spheres)
ROD_DRAG_FACTOR = 2.0    # rods: drag across the axis = this * DRAG (10)
BROWNIAN = 0.10
GRAVITY = 0.45

# --- run ---------------------------------------------------------------------
BOX_XZ = 250.0           # um, box width (x and z)
BOX_Y = 50.0             # um, box height
SEED_N = 5               # rods at t = 0 ...
SEED_RADIUS = 10.0       # ... in a disc of this radius (um)
SEED = 1
T_END = 4 * 3600.0       # s
MAX_RODS = 30000
MAX_WALL_S = 28800       # s of wall-clock time
CONTROL_DT = 20.0        # s between nutrient / growth / EPS updates
REPORT_DT = 120.0        # s between log lines
BIN = 2.5                # um, bin of the density figure

# --- animation ---------------------------------------------------------------
MAKE_ANIMATION = True
FRAME_DT = 120.0         # s of simulated time per frame
ANIM_FPS = 12
ROD_ALPHA = 0.8          # rod opacity

plt.rcParams.update({
    "svg.fonttype": "none",
    "font.family": ["Arial", "Liberation Sans", "Helvetica", "DejaVu Sans"],
    "font.size": 12, "axes.labelsize": 12, "axes.titlesize": 12,
    "xtick.labelsize": 12, "ytick.labelsize": 12,
    "xtick.direction": "in", "ytick.direction": "in",
    "xtick.top": True, "ytick.right": True, "axes.linewidth": 0.9,
})


# =============================================================================
# NUTRIENT
# =============================================================================
class SurfaceNutrient:
    """The agar reservoir S(x, z): what is left under each patch."""

    def __init__(self):
        self.bin = NUT_BIN
        self.half = BOX_XZ / 2.0
        self.n = int(np.ceil(BOX_XZ / self.bin))
        self.S = np.full((self.n, self.n), float(N0))
        self.initial_total = float(self.S.sum())

    def _idx(self, x, z):
        i = np.clip(((np.asarray(x) + self.half) / self.bin).astype(int),
                    0, self.n - 1)
        k = np.clip(((np.asarray(z) + self.half) / self.bin).astype(int),
                    0, self.n - 1)
        return i, k

    def at(self, x, z):
        """Remaining nutrient under (x, z)."""
        i, k = self._idx(x, z)
        return self.S[k, i]

    def consume(self, x, z, biomass):
        """Draw the patches under these cells down by the biomass they made.
        Cells sharing a patch add up (np.subtract.at)."""
        i, k = self._idx(x, z)
        np.subtract.at(self.S, (k, i), np.asarray(biomass, dtype=float)
                       / (CAPACITY * self.bin ** 2))
        np.maximum(self.S, 0.0, out=self.S)

    def fraction_left(self):
        return float(self.S.sum() / self.initial_total)


def nutrient(y, y_floor, s_local):
    """Nutrient at height y above a patch holding s_local."""
    return s_local * np.exp(-(y - y_floor) / DECAY)


def eps_level(monod):
    return EPS_MIN_FRAC + (1 - EPS_MIN_FRAC) * (1 - monod) ** EPS_HILL


# =============================================================================
# THE ENGINE MODEL
# =============================================================================
def model():
    return {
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
            {"type": "friction", "constant": DRAG},
            {"type": "rod_drag_anisotropy", "perpendicular_factor": ROD_DRAG_FACTOR},
            {"type": "brownian", "constant": BROWNIAN},
            {"type": "gravity", "constant": GRAVITY},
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
                {"type": "constant_growth", "rate": 0.0, "deviation": 0.08},
                {"type": "mitosis"},
                {"type": "cell_adhesion", "sites": [{"site_id": "adhesin"}],
                 "max_surface_bonds_per_cap": MAX_SUB_BONDS_PER_CAP,
                 "can_bond_to_self": False},
            ],
        }],
        "populations": [], "seed": SEED,
    }


def rod_ends(w):
    """Both end caps of every rod, as two (n, 3) arrays."""
    e = np.array(w.cell_end_positions(), dtype=float)   # (n, 2, 3)
    return e[:, 0, :], e[:, 1, :]


def seed_flat(w, y_floor, rng):
    """SEED_N rods lying flat on the agar at random in-plane angles, so any
    alignment has to emerge rather than be imposed."""
    spacing = (L_BIRTH + 2 * R_ROD) * 1.25
    y = y_floor + R_ROD
    placed = []
    tries = 0
    while len(placed) < SEED_N and tries < 20000:
        tries += 1
        r = SEED_RADIUS * np.sqrt(rng.random())
        a = rng.uniform(0, 2 * np.pi)
        c = np.array([r * np.cos(a), r * np.sin(a)])
        if placed and np.min(np.linalg.norm(np.array(placed) - c, axis=1)) < spacing:
            continue
        th = rng.uniform(0, np.pi)
        w.spawn_oriented("cell", (float(c[0]), y, float(c[1])),
                         (float(np.cos(th)), 0.0, float(np.sin(th))))
        placed.append(c)
    return len(placed)


def biology_step(w, y_floor, surf):
    """Set every cell's growth rate and EPS level from its local nutrient,
    and charge the biomass it will make over CONTROL_DT to its patch."""
    p0, p1 = rod_ends(w)
    centre = 0.5 * (p0 + p1)
    ids = list(w.cell_ids())
    mass = np.array(w.masses(), dtype=float)

    s_local = surf.at(centre[:, 0], centre[:, 2])
    n_local = nutrient(centre[:, 1], y_floor, s_local)
    monod = n_local / (KS + n_local)
    mu = MU_MAX * monod
    w.set_cell_growth_rates(ids, (mu * mass).tolist())
    w.set_cell_eps_levels(ids, eps_level(monod).tolist())
    surf.consume(centre[:, 0], centre[:, 2], mu * mass * CONTROL_DT)
    return p0, p1, s_local


# =============================================================================
# THE RUN
# =============================================================================
def run_colony():
    y_floor = -BOX_Y / 2
    w = load_world(model())
    n = seed_flat(w, y_floor, np.random.default_rng(SEED))
    surf = SurfaceNutrient()
    print(f"seeded {n} rods flat in a {SEED_RADIUS:g} um disc; agar "
          f"{surf.n}x{surf.n} patches of {surf.bin:g} um\n")

    t0, next_report, next_frame, stop = time.time(), 0.0, 0.0, ""
    frames, nut_frames = [], []
    while w.time() < T_END:
        if w.population() >= MAX_RODS:
            stop = f"rod cap {MAX_RODS}"; break
        if time.time() - t0 > MAX_WALL_S:
            stop = f"wall-clock budget {MAX_WALL_S:g} s"; break
        p0, p1, s_local = biology_step(w, y_floor, surf)
        cx = 0.5 * (p0 + p1)
        rad = np.hypot(cx[:, 0], cx[:, 2])
        if rad.max() > 0.88 * BOX_XZ / 2:
            stop = "colony reached the box wall"; break
        if MAKE_ANIMATION and w.time() >= next_frame:
            # bonds per rod, in the order of p0 / p1 (cell_end_positions)
            counts = np.array(w.cell_site_bond_counts(), dtype=int)
            frames.append((w.time(), p0.copy(), p1.copy(), w.site_bond_count(), counts))
            nut_frames.append(surf.S.copy())
            next_frame += FRAME_DT
        if w.time() >= next_report:
            # core and rim separately: a mean would hide the core shutting down
            r_max = max(rad.max(), 1e-9)
            core, rim = rad < 0.35 * r_max, rad > 0.75 * r_max
            s_core = s_local[core].mean() if core.any() else np.nan
            s_rim = s_local[rim].mean() if rim.any() else np.nan
            print(f"  t = {w.time()/3600:5.2f} h   rods {w.population():6d}"
                  f"   height {cx[:,1].max()-y_floor:5.1f} um"
                  f"   radius {r_max:5.1f} um"
                  f"   S core {s_core:5.3f} / rim {s_rim:5.3f}"
                  f"   agar left {100*surf.fraction_left():4.1f}%"
                  f"   cell bonds {w.site_bond_count()}"
                  f"   substrate bonds {w.surface_bond_count()}", flush=True)
            next_report += REPORT_DT
        w.run_until(w.time() + CONTROL_DT)

    p0, p1 = rod_ends(w)
    cx = 0.5 * (p0 + p1)
    print(f"\nstopped ({stop or 'T_END'}): {w.population()} rods, "
          f"{w.time()/3600:.2f} h in {time.time()-t0:.0f} s wall")
    formed, ended = w.site_bond_events()
    print(f"cell bonds {w.site_bond_count()} ({formed} formed, {ended} ended); "
          f"substrate bonds {w.surface_bond_count()}")
    bonds = np.array(w.site_bond_points(), dtype=float).reshape(-1, 2, 3)
    np.savez_compressed(DATA / "colony.npz", p0=p0, p1=p1, t=w.time(),
                        surface_nutrient=surf.S, nut_bin=surf.bin,
                        box_xz=BOX_XZ, bond_points=bonds,
                        bond_counts=np.array(w.cell_site_bond_counts(), dtype=int))
    figure_depletion(surf, cx, y_floor)
    figure_colony(cx, w.time() / 3600, len(cx))
    if MAKE_ANIMATION and frames:
        animate(frames, y_floor, nut_frames, surf.half)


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


def figure_depletion(surf, cx, y_floor):
    """The depleted agar map, and radial profiles of nutrient left, growth
    rate and EPS level, so the core/rim crossover is visible."""
    half = BOX_XZ / 2
    rad = np.hypot(cx[:, 0], cx[:, 2])
    s_local = surf.at(cx[:, 0], cx[:, 2])
    n_local = nutrient(cx[:, 1], y_floor, s_local)
    monod = n_local / (KS + n_local)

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
    ax[1].plot(mid, profile(monod), "-s", ms=3,
               color="#4C72B0", label=r"growth rate / $\mu_{max}$")
    ax[1].plot(mid, profile(eps_level(monod)), "-^", ms=3,
               color="#C44E52", label="EPS level")
    ax[1].set_xlabel(r"distance from colony centre ($\mu$m)")
    ax[1].set_ylabel("fraction of maximum")
    ax[1].set_ylim(-0.05, 1.05)
    ax[1].set_title("core exhausted, rim still growing")
    ax[1].legend(loc="center right")
    fig.tight_layout()
    fig.savefig(FIGS / "nutrient_depletion.svg", bbox_inches="tight")
    fig.savefig(FIGS / "nutrient_depletion.png", bbox_inches="tight", dpi=150)
    plt.close(fig)
    print(f"figure -> {FIGS / 'nutrient_depletion.svg'}")


MAX_COUNT = 9                # colour scale 0..9; 9 = "9 or more"


def animate(frames, y_floor, nut_frames, nut_half):
    """Top view over time: rods as segments at their true width, coloured by
    their number of cell bonds (discrete 0-9, 9 = 9 or more), over the agar
    reservoir; the title gives the rod and bond counts and the mean bonds
    per rod."""
    from matplotlib.collections import LineCollection
    from matplotlib import animation
    from matplotlib.colors import BoundaryNorm, ListedColormap

    lim = max(np.abs(np.r_[frames[-1][1][:, [0, 2]],
                           frames[-1][2][:, [0, 2]]]).max() * 1.06, 10.0)

    # ordinal count -> one sequential colour per value (plasma: stands out
    # against the green nutrient map); 0 bonds in grey
    base = plt.get_cmap("plasma", MAX_COUNT)
    colours = ["#b0b0b0"] + [base(k) for k in range(MAX_COUNT)]
    cmap = ListedColormap(colours)
    norm = BoundaryNorm(np.arange(-0.5, MAX_COUNT + 1.5), cmap.N)

    fig, ax = plt.subplots(figsize=(7.6, 6.0))
    nut = ax.imshow(nut_frames[0], origin="lower", cmap="YlGn",   # S is [z, x]
                    vmin=0.0, vmax=N0, interpolation="nearest", zorder=0,
                    extent=(-nut_half, nut_half, -nut_half, nut_half))
    ax.set_xlim(-lim, lim); ax.set_ylim(-lim, lim); ax.set_aspect("equal")
    ax.set_xlabel(r"$x$ ($\mu$m)"); ax.set_ylabel(r"$z$ ($\mu$m)")
    lc = LineCollection([], cmap=cmap, norm=norm,
                        alpha=ROD_ALPHA, capstyle="round", zorder=2)
    ax.add_collection(lc)
    cb = fig.colorbar(lc, ax=ax, label="cell bonds per rod", pad=0.02,
                      ticks=range(MAX_COUNT + 1))
    # a rod holds at most SITES * SLOTS bonds: "9+" only if more are possible
    top = f"{MAX_COUNT}+" if SITES * SLOTS > MAX_COUNT else str(MAX_COUNT)
    cb.ax.set_yticklabels([str(k) for k in range(MAX_COUNT)] + [top])
    fig.colorbar(nut, ax=ax, label="nutrient left in the agar, $S$", pad=0.02)
    label = (f"site bonds: {SITES} sites x {SLOTS} slots (max {SITES * SLOTS} per rod),"
             f" K = {CELL_SPRING_K:g}\nrange = {SITE_RANGE:g} um,"
             f" rate = {BOND_RATE:g}/s, k0 = {K0:g}/s, F0 = {F0:g}")
    title = ax.set_title(f"{label}\nt = 0.00 h    0 rods    0 bonds", fontsize=10)
    fig.tight_layout()

    # rods at their true width: 2 R_ROD um in points, after tight_layout
    fig.canvas.draw()
    points_per_um = ax.get_window_extent().width / fig.dpi * 72.0 / (2 * lim)
    lc.set_linewidth(max(2 * R_ROD * points_per_um, 0.35))

    def update(i):
        t, a, b, n_bonds, counts = frames[i]
        segs = np.stack([np.c_[a[:, 0], a[:, 2]], np.c_[b[:, 0], b[:, 2]]],
                        axis=1)
        height = 0.5 * (a[:, 1] + b[:, 1]) - y_floor
        order = np.argsort(height)          # tall rods drawn last, on top
        lc.set_segments(segs[order])
        lc.set_array(np.minimum(counts, MAX_COUNT)[order])
        nut.set_data(nut_frames[i])
        mean = counts.mean() if len(counts) else 0.0
        title.set_text(f"{label}\nt = {t/3600:5.2f} h    {len(a)} rods"
                       f"    {n_bonds} bonds    {mean:.2f} per rod")
        return nut, lc, title

    anim = animation.FuncAnimation(fig, update, frames=range(len(frames)),
                                   blit=False, interval=1000 / ANIM_FPS)
    out = ANIM / "bacillus_top_bondcount.mp4"
    anim.save(out, writer=animation.FFMpegWriter(
        fps=ANIM_FPS, bitrate=3600,
        extra_args=["-preset", "veryfast", "-pix_fmt", "yuv420p"]))
    print(f"animation -> {out}")
    plt.close(fig)


def main():
    for d in (DATA, FIGS, ANIM):
        d.mkdir(parents=True, exist_ok=True)
    run_colony()


if __name__ == "__main__":
    main()
