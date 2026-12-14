#!/usr/bin/env python3
"""
Agar biofilm with PASSIVE EPS PARTICLES, in base mode (Java Simbiotics).

Rods grow flat on an agar floor, bond end to end, and secrete EPS as real
particles. The EPS here is passive in the strict sense: a secreted particle is
an ordinary sphere agent that occupies space and is pushed around by the same
forces as everything else, but it forms no bonds and exerts no adhesion. It
gets in the way; it does not glue.

WHY PASSIVE IS THE BASE-MODE ANSWER
-----------------------------------
The engine's `eps_secretion` behaviour is the port of Java `EPSProduction`,
and it spawns particles exactly as Java does. Its `forms_bonds` flag, and the
`eps_adhesion` force, are port extensions that Java Simbiotics does not have
(see crates/simbiotics-core/src/transfer.rs and mode.rs BASE_FORBIDDEN_FORCES).
Base mode therefore means `forms_bonds: 0` and no `eps_adhesion`: passive
particles. If you later want a matrix that physically holds the colony
together, that is a separate, updated-mode run.

MODEL
-----
  Nutrient    The plate holds N_PLATE biomass worth of nutrient; its level
              S(t) is the same under every cell. A cell centred at height y
              sees n = S(t) * exp(-max(y - y_floor - R_ROD, 0) / DECAY), grows
              at MU_MAX * n/(KS + n), and draws from the shared pool. This is
              the PlateNutrientEPS step, unchanged from the other runs.
  EPS         Each cell accumulates inert volume at EPS_RATE (+/- EPS_DEV) per
              second. When it passes EPS_THRESHOLD the cell sheds one particle
              of diameter EPS_DIAMETER just outside its own body, into a spot
              no other body already occupies, up to EPS_MAX_PER_CELL particles
              over its lifetime. The particle then persists and is inert.
  Cell-cell   Java CellAdhesion: a spring between touching end caps,
  bonds       k = CELL_SPRING_K, rest 2 R_ROD, formed on the first step of
              contact, broken past CELL_BOND_EXTENSION of stretch.
  Substrate   Up to MAX_SURFACE_BONDS springs per cell to the agar.
  Forces      Collisions, friction, Brownian, gravity. EPS particles feel all
              of them, which is what makes them passive rather than decorative.

A NOTE ON THE NUTRIENT
----------------------
EPS particles are not cells, so `cell_ids()` and every per-cell array exclude
them. The nutrient step therefore never sees EPS, and secreting it costs the
cell nothing in biomass. That is Java's behaviour, not an oversight. If you
want EPS to be paid for out of growth, that is a model change worth making
deliberately, and I would do it in the nutrient step, not here.

OUTPUT (under playground/Simbiotics_EPS_passive/)
------
    data/history.csv, history.npz   colony size, bonds, S, EPS count per report
    data/colony.npz                 final rods, EPS positions, S(t)
    figures/colony_top.svg/.png     final top view: rods and EPS particles
    figures/eps_profile.svg/.png    where the EPS ends up, by height and radius
    figures/nutrient_layers.svg/.png  S(t) and growth vs height
    figures/history.svg/.png        rods, EPS, bonds and S over time
    animations/colony_eps.mp4       top view over time, rods grey, EPS green

RUN
---
    .venv/bin/python playground/biofilm_bacillus_EPS_passive.py
"""

from __future__ import annotations

import logging
import pathlib
import sys
import time
import warnings

import numpy as np

HERE = pathlib.Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parent))            # the repo root

from viva_simbiotics.processes.plate_nutrient_eps import (   # noqa: E402
    eps_level as step_eps_level,
    nutrient_at_height,
)

import matplotlib                                        # noqa: E402
matplotlib.use("Agg")                 # headless: render to files, no window
import matplotlib.pyplot as plt                          # noqa: E402
from matplotlib.collections import LineCollection        # noqa: E402
import matplotlib.animation as manim                     # noqa: E402

warnings.filterwarnings("ignore", message=".*findfont.*")
logging.getLogger("matplotlib.font_manager").setLevel(logging.ERROR)

import process_bigraph as pb                             # noqa: E402

from viva_simbiotics.core import build_core              # noqa: E402

OUT = HERE / "Simbiotics_EPS_passive"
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
N0 = 1.0
DECAY = 0.50             # um, fall-off of nutrient with height above the floor
KS = 0.15                # Monod half-saturation
MU_MAX = np.log(2) / 1200.0   # 1/s, 20 min doubling at saturation
N_PLATE = 1e6            # biomass the whole plate can feed

# --- growth-rate variability -------------------------------------------------
GROWTH_CV = 0.15         # each cell grows at MU * f, f ~ N(1, GROWTH_CV)
DIVISION_DROP = 0.7

# --- EPS level (diagnostic only; drives no force in base mode) ----------------
EPS_MIN_FRAC = 0.01
EPS_HILL = 1.0

# --- EPS PARTICLES (the point of this script) --------------------------------
EPS_DIAMETER = 0.8       # um, one secreted particle. Not free to be tiny:
                         # see check_stability(). Below ~0.62 um at DT 0.05
                         # and DRAG 5 the explicit drag term diverges.
# One particle costs EPS_THRESHOLD of inert volume, so a cell sheds one every
# EPS_THRESHOLD / EPS_RATE seconds. Set against the 20 min doubling time: at
# 3e-4 that is one particle per ~830 s, so roughly 1.4 particles per cell per
# generation, or about 0.3 um^3 of EPS per 1.2 um^3 of new biomass. Raising it
# to 0.01 (one per 25 s) buries the colony in ten times more EPS than cells.
EPS_RATE = 3.0e-4        # inert volume per second accumulated by a cell
EPS_DEV = 1.0e-4         # +/- spread on that rate, per step, per cell
EPS_THRESHOLD = 0.25     # inert volume that triggers one particle
EPS_MAX_PER_CELL = 1000000   # particles one LINEAGE will ever shed.
                         # Java caps this per cell (EPSProduction.max_secretions,
                         # default 10) and hands each daughter a fresh budget,
                         # because getCopy() builds a new EPSProduction with
                         # secretions = 0. The port's divided_copy() has no
                         # EpsSecretion case, so a daughter inherits the
                         # mother's spent counter instead: set this to 20 and
                         # the whole colony stops secreting about 8 min in, no
                         # matter how many cells divide afterwards. Until the
                         # port matches Java, leave the cap effectively off and
                         # control the amount with EPS_RATE / EPS_THRESHOLD.
EPS_DENSITY = 1.0        # same as a cell: neutrally heavy in the pile

# --- cell-cell bonds (Java CellAdhesion, end caps only) ----------------------
CELL_SPRING_K = 10.0
CELL_BOND_EXTENSION = 0.5
MAX_CELL_BONDS = 10      # bonds per cell, substrate bonds included (Java)

# --- substrate bonds ---------------------------------------------------------
SUB_SPRING = 1.0
SUB_RATE = 10.0          # 1/s
SUB_EXTENSION = 0.5
MAX_SURFACE_BONDS = 2

# --- other mechanics ---------------------------------------------------------
COLLISION_K = 100.0
DRAG = 5.0               # friction on every node, cells and EPS alike
BROWNIAN = 0.2
GRAVITY = 0.4            # pushes bodies down onto the agar

# --- run ---------------------------------------------------------------------
BOX_XZ = 350.0           # um, box width (x and z)
BOX_Y = 50.0             # um, box height
SEED_N = 5
SEED_RADIUS = 10.0       # um
SEED = 1
T_END = 6 * 3600.0       # s
MAX_RODS = 80000
MAX_WALL_S = 12 * 3600   # s of wall-clock time
CONTROL_DT = 20.0        # s between nutrient / growth updates
REPORT_DT = 120.0        # s between log lines
BIN = 1.0                # um, bin of the density figures

# --- animation ---------------------------------------------------------------
MAKE_ANIMATION = True
FRAME_DT = 180.0         # s of simulated time per frame
ANIM_FPS = 12
ROD_ALPHA = 0.75
EPS_ALPHA = 0.35        # transparent, so piles read as depth

THREADS = 1              # engine threads; 1 is fastest at these colony sizes

plt.rcParams.update({
    "svg.fonttype": "none",
    "font.family": ["Arial", "Liberation Sans", "Helvetica", "DejaVu Sans"],
    "font.size": 12, "axes.labelsize": 12, "axes.titlesize": 12,
    "xtick.labelsize": 12, "ytick.labelsize": 12,
    "xtick.direction": "in", "ytick.direction": "in",
    "xtick.top": True, "ytick.right": True, "axes.linewidth": 0.9,
})

ROD_C = "#555555"
EPS_C = "#E41A1C"       # EPS particles: transparent red


# =============================================================================
# STABILITY
# =============================================================================
def node_mass(volume, density):
    return volume * density


def check_stability():
    """Base mode integrates x' = x + dt v + dt^2 F / m explicitly, so the drag
    force -DRAG * v is stable only while dt * DRAG / m < 2. A light body
    diverges; EPS particles are the lightest things here, and a particle that
    diverges turns its position into NaN rather than failing loudly.

    Rather than let that happen halfway through a run, work out the margin up
    front and say exactly which knob to turn."""
    v_eps = np.pi / 6.0 * EPS_DIAMETER ** 3
    m_eps = node_mass(v_eps, EPS_DENSITY)
    # base mode's capsule volume uses c = 1 (the Java quirk), two nodes per rod
    v_rod = np.pi * R_ROD ** 2 * (L_BIRTH + R_ROD)
    m_rod = node_mass(v_rod, 1.0) / 2.0
    for what, m in (("EPS particle", m_eps), ("newborn rod node", m_rod)):
        ratio = DT * DRAG / m
        print(f"  {what:18s} mass {m:7.4f}   dt*DRAG/m = {ratio:5.2f}"
              f"   {'ok' if ratio < 2 else 'UNSTABLE'}")
    ratio = DT * DRAG / m_eps
    if ratio >= 2.0:
        d_min = (3.0 * DT * DRAG / (np.pi * EPS_DENSITY)) ** (1 / 3.0)
        raise SystemExit(
            f"\nEPS particles are too light for this timestep: "
            f"dt*DRAG/m = {ratio:.2f}, and it has to stay under 2.\n"
            f"Pick any one of these:\n"
            f"  EPS_DIAMETER >= {d_min:.2f} um   (now {EPS_DIAMETER:g})\n"
            f"  EPS_DENSITY  >= {2 * DT * DRAG / v_eps:.2f}      (now {EPS_DENSITY:g})\n"
            f"  DT           <= {2 * m_eps / DRAG:.4f} s  (now {DT:g})\n"
            f"  DRAG         <= {2 * m_eps / DT:.3f}     (now {DRAG:g})")


# =============================================================================
# NUTRIENT (same formulas as the PlateNutrientEPS step, kept for the figures)
# =============================================================================
def nutrient(y, y_floor, S):
    """Nutrient at centre height y: the plate level S, falling off with the
    height above the bottom layer (centres at y_floor + R_ROD). The formula
    itself lives in the step, so the figure cannot drift from the run."""
    return nutrient_at_height(y, S, y_floor, R_ROD, DECAY)


def eps_level(monod):
    return step_eps_level(monod, EPS_MIN_FRAC, EPS_HILL)


# =============================================================================
# THE ENGINE MODEL
# =============================================================================
def model():
    return {
        "mode": "base",          # Java Simbiotics (see docs/SPEC.md, Model mode)
        "domain": {"size": [BOX_XZ, BOX_Y, BOX_XZ]},
        "boundaries": {"x": "solid", "y": "solid", "z": "solid"},
        "threads": THREADS,
        # EPS_DEFAULT_DIAMETER places the particle just outside the cell, so it
        # has to agree with the eps species' own diameter below.
        "constants": {"TIME_STEP": DT, "EPS_DEFAULT_DIAMETER": EPS_DIAMETER},
        "forces": [
            {"type": "collisions_complete", "k": COLLISION_K},
            {"type": "friction", "constant": DRAG},
            {"type": "brownian", "constant": BROWNIAN},
            {"type": "gravity", "constant": GRAVITY},
            {"type": "interactions"},   # applies spine, cell and substrate bonds
        ],
        "interaction_mechanisms": [
            {"id": "substratum_bond", "spring_constant": SUB_SPRING,
             "extension_percentage": SUB_EXTENSION, "spring_offset": 0.0,
             "rate": SUB_RATE},
            # rate * dt = 1: a bond forms on the first step of contact
            {"id": "cell_bond", "spring_constant": CELL_SPRING_K,
             "extension_percentage": CELL_BOND_EXTENSION, "spring_offset": 0.0,
             "rate": 1.0 / DT},
        ],
        "interactions": [
            {"id": "i_sub", "partner_a": "adhesin", "partner_b": "agar",
             "mechanism": "substratum_bond"},
            {"id": "i_cell", "partner_a": "adhesin", "partner_b": "adhesin",
             "mechanism": "cell_bond"},
        ],
        "surface_properties": [{"id": "substratum",
                                "surface_structures": "agar"}],
        "surfaces": {"y": {"min": "agar"}},
        "species": [
            {
                "name": "cell",
                "morphology": {"type": "bacillus", "length": L_BIRTH,
                               "radius": R_ROD},
                "behaviours": [
                    # growth rate is set per cell from the nutrient each step
                    {"type": "constant_growth", "rate": 0.0, "deviation": 0.1},
                    {"type": "mitosis"},
                    {"type": "cell_adhesion",
                     "sites": [{"site_id": "adhesin"}],
                     "max_surface_bonds": MAX_SURFACE_BONDS,
                     "max_cell_bonds": MAX_CELL_BONDS,
                     "can_bond_to_self": False},
                    # Java EPSProduction. forms_bonds stays 0: that flag is a
                    # port extension and base mode is the Java model.
                    {"type": "eps_secretion",
                     "growth_rate": EPS_RATE,
                     "deviation": EPS_DEV,
                     "volume_threshold": EPS_THRESHOLD,
                     "max_secretions": EPS_MAX_PER_CELL,
                     "forms_bonds": 0},
                ],
            },
            # The engine spawns secreted particles as the species named "eps";
            # declaring it here is what makes the size, colour and density ours
            # rather than the engine's defaults. No behaviours: that is passive.
            {
                "name": "eps",
                "kind": "eps",
                "morphology": {"type": "sphere", "diameter": EPS_DIAMETER},
                "density": EPS_DENSITY,
                "colour": [228, 26, 28, 110],
                "behaviours": [],
            },
        ],
        "populations": [], "seed": SEED,
    }


def seed_cells(y_floor, rng):
    """SEED_N rods lying flat on the agar at random in-plane angles."""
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
        cells.append({"species": "cell",
                      "position": [float(c[0]), y, float(c[1])],
                      "orientation": [float(np.cos(th)), 0.0, float(np.sin(th))]})
        placed.append(c)
    return cells


# =============================================================================
# THE COMPOSITE
# =============================================================================
SIM_OUTPUTS = ("time", "population", "agent_ids", "agent_masses", "agent_ends",
               "bond_counts", "eps_count", "eps_positions")
BIO_OUTPUTS = ("cell_growth_rates", "cell_eps_levels", "plate_level", "cell_eps")


def colony_composite(y_floor):
    spec = model()
    spec["cells"] = seed_cells(y_floor, np.random.default_rng(SEED))
    return {
        "simbiotics": {
            "_type": "process", "address": "local:SimbioticsProcess",
            "config": {"spec": spec, "emit_agents": True, "emit_detail": True},
            "interval": CONTROL_DT,
            "inputs": {"cell_growth_rates": ["stores", "cell_growth_rates"]},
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


def store_eps(st):
    """Positions of the passive EPS particles, (n, 3)."""
    p = st.get("eps_positions") or []
    return np.array(p, dtype=float).reshape(-1, 3)


# =============================================================================
# THE RUN
# =============================================================================
HISTORY_KEYS = ("t_h", "rods", "eps", "eps_per_rod", "height_max", "radius_max",
                "cell_bonds", "substrate_bonds", "S", "wall_s")


def colony_stats(st, cx, y_floor, S, wall):
    h = cx[:, 1] - y_floor
    rad = np.hypot(cx[:, 0], cx[:, 2])
    n_rod = len(cx)
    n_eps = int(float(st.get("eps_count", 0.0)))
    return (float(st["time"]) / 3600.0, n_rod, n_eps,
            n_eps / max(n_rod, 1),
            float(h.max()) if n_rod else 0.0,
            float(rad.max()) if n_rod else 0.0,
            int(st["bond_counts"].get("cell_cell", 0)),
            int(st["bond_counts"].get("cell_surface", 0)),
            S, wall)


def save_history(history):
    a = np.array(history, dtype=float)
    np.savez_compressed(DATA / "history.npz", keys=np.array(HISTORY_KEYS), rows=a)
    with open(DATA / "history.csv", "w") as f:
        f.write(",".join(HISTORY_KEYS) + "\n")
        for row in a:
            f.write(",".join(f"{v:g}" for v in row) + "\n")


def run_colony(t_end):
    y_floor = -BOX_Y / 2
    sim = pb.Composite({"state": colony_composite(y_floor)}, core=build_core())
    plate = sim.state["biology"]["instance"]            # read only, at the end
    st = sim.state["stores"]
    sim.run(0.0)                       # runs the step on the seeded rods
    print(f"composite: SimbioticsProcess (interval {CONTROL_DT:g} s) + "
          f"PlateNutrientEPS step\n"
          f"seeded {int(st['population'])} rods flat in a {SEED_RADIUS:g} um "
          f"disc; passive EPS, up to {EPS_MAX_PER_CELL} particles per cell\n")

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
        p0, p1, eps_lvl, ids = store_rods(st)
        if len(eps_lvl) != len(ids):
            raise RuntimeError("PlateNutrientEPS did not run on the current rods")
        S_now = float(st["plate_level"])
        s_hist.append((t, S_now))
        cx = 0.5 * (p0 + p1)
        rad = np.hypot(cx[:, 0], cx[:, 2])
        if rad.max() > 0.88 * BOX_XZ / 2:
            stop = "colony reached the box wall"; break
        if MAKE_ANIMATION and t >= next_frame:
            frames.append((t, p0.astype(np.float32), p1.astype(np.float32),
                           store_eps(st).astype(np.float32), S_now))
            next_frame += FRAME_DT
        if t >= next_report:
            row = colony_stats(st, cx, y_floor, S_now, time.time() - t0)
            print(f"  t = {t/3600:5.2f} h   rods {row[1]:6d}   EPS {row[2]:7d}"
                  f"  ({row[3]:4.1f}/rod)   height {row[4]:5.1f} um"
                  f"   radius {row[5]:5.1f} um   S {S_now:5.3f}"
                  f"   cell bonds {row[6]}   substrate bonds {row[7]}",
                  flush=True)
            history.append(row)
            save_history(history)
            next_report += REPORT_DT
        sim.run(CONTROL_DT)            # simbiotics advances, then the step

    p0, p1, _, _ = store_rods(st)
    ep = store_eps(st)
    cx = 0.5 * (p0 + p1)
    t = float(st["time"])
    print(f"\nstopped ({stop or 't_end'}): {len(cx)} rods, {len(ep)} EPS "
          f"particles, {t/3600:.2f} h in {time.time()-t0:.0f} s wall")
    bc = st["bond_counts"]
    print(f"cell-cell bonds {int(bc.get('cell_cell', 0))}; "
          f"substrate bonds {int(bc.get('cell_surface', 0))}")

    n_fin = nutrient(cx[:, 1], y_floor, plate.level)
    monod_fin = n_fin / (KS + n_fin)
    s_hist = np.array(s_hist)
    np.savez_compressed(DATA / "colony.npz", p0=p0, p1=p1, eps=ep, t=t,
                        box_xz=BOX_XZ, y_floor=y_floor, S_t=s_hist,
                        eps_levels=eps_level(monod_fin))
    if history:
        figure_history(np.array(history, dtype=float))
    figure_colony(p0, p1, ep)
    figure_eps_profile(cx, ep, y_floor)
    figure_nutrient_layers(s_hist, cx, y_floor, monod_fin)
    if frames and MAKE_ANIMATION:
        animate(frames)


# =============================================================================
# FIGURES
# =============================================================================
def _save(fig, stem):
    for ext in ("svg", "png"):
        fig.savefig(FIGS / f"{stem}.{ext}", dpi=200, bbox_inches="tight")
    plt.close(fig)
    print(f"  wrote {FIGS / (stem + '.svg')}")


def colony_lim(p0, p1, ep):
    xs = [p0[:, 0], p1[:, 0]]
    zs = [p0[:, 2], p1[:, 2]]
    if len(ep):
        xs.append(ep[:, 0]); zs.append(ep[:, 2])
    m = max(np.abs(np.concatenate(xs)).max(), np.abs(np.concatenate(zs)).max())
    return 1.05 * m + 2.0


def _pt_per_um(lim, fig_inches):
    """Points per um on a square axes of `fig_inches` spanning -lim..lim, so a
    body can be drawn at its real width instead of an arbitrary marker size."""
    return 72.0 * fig_inches / (2.0 * lim)


def _rod_segments(p0, p1):
    return np.stack([p0[:, [0, 2]], p1[:, [0, 2]]], axis=1)


def figure_colony(p0, p1, ep):
    """Final top view: rods as capsule spines, EPS as particles."""
    lim = colony_lim(p0, p1, ep)
    fig, ax = plt.subplots(figsize=(7, 7))
    ppu = _pt_per_um(lim, 7.0)
    ax.add_collection(LineCollection(_rod_segments(p0, p1), colors=ROD_C,
                                     linewidths=2 * R_ROD * ppu,
                                     alpha=ROD_ALPHA, capstyle="round"))
    if len(ep):
        # s is an area in points^2, so a real-size circle is (diameter * ppu)^2
        ax.scatter(ep[:, 0], ep[:, 2], s=(EPS_DIAMETER * ppu) ** 2, c=EPS_C,
                   alpha=EPS_ALPHA, linewidths=0, label=f"EPS ({len(ep)})")
        ax.legend(loc="upper right", frameon=False)
    ax.set_xlim(-lim, lim); ax.set_ylim(-lim, lim); ax.set_aspect("equal")
    ax.set_xlabel("x (um)"); ax.set_ylabel("z (um)")
    ax.set_title(f"{len(p0)} rods, {len(ep)} passive EPS particles")
    _save(fig, "colony_top")


def figure_eps_profile(cx, ep, y_floor):
    """Where the EPS ends up: against height, and against radius."""
    fig, axes = plt.subplots(1, 2, figsize=(11, 4.2))
    h_cell = cx[:, 1] - y_floor
    h_eps = ep[:, 1] - y_floor if len(ep) else np.array([])
    top = max(h_cell.max(), h_eps.max() if len(h_eps) else 0.0) + BIN
    bins = np.arange(0, top + BIN, BIN)
    axes[0].hist(h_cell, bins=bins, orientation="horizontal", color=ROD_C,
                 alpha=0.7, label="rods")
    if len(h_eps):
        axes[0].hist(h_eps, bins=bins, orientation="horizontal", color=EPS_C,
                     alpha=0.7, label="EPS")
    axes[0].set_xlabel("count"); axes[0].set_ylabel("height above agar (um)")
    axes[0].set_title("vertical distribution"); axes[0].legend(frameon=False)

    r_cell = np.hypot(cx[:, 0], cx[:, 2])
    r_eps = np.hypot(ep[:, 0], ep[:, 2]) if len(ep) else np.array([])
    rmax = max(r_cell.max(), r_eps.max() if len(r_eps) else 0.0) + BIN
    rb = np.arange(0, rmax + 2 * BIN, 2 * BIN)
    # per unit area, so the edge of a disc is not flattered by its circumference
    area = np.pi * (rb[1:] ** 2 - rb[:-1] ** 2)
    nc = np.histogram(r_cell, bins=rb)[0] / area
    axes[1].plot(0.5 * (rb[1:] + rb[:-1]), nc, color=ROD_C, label="rods")
    if len(r_eps):
        ne = np.histogram(r_eps, bins=rb)[0] / area
        axes[1].plot(0.5 * (rb[1:] + rb[:-1]), ne, color=EPS_C, label="EPS")
    axes[1].set_xlabel("distance from colony centre (um)")
    axes[1].set_ylabel("count per um^2")
    axes[1].set_title("radial density"); axes[1].legend(frameon=False)
    fig.tight_layout()
    _save(fig, "eps_profile")


def figure_nutrient_layers(s_hist, cx, y_floor, monod):
    fig, axes = plt.subplots(1, 2, figsize=(11, 4.2))
    if len(s_hist):
        axes[0].plot(s_hist[:, 0] / 3600.0, s_hist[:, 1], color="#1f77b4")
    axes[0].set_xlabel("time (h)"); axes[0].set_ylabel("plate level S")
    axes[0].set_ylim(0, 1.02); axes[0].set_title("nutrient left in the plate")

    h = cx[:, 1] - y_floor
    order = np.argsort(h)
    axes[1].plot(monod[order], h[order], ".", ms=2, color="#1f77b4",
                 label="growth (monod)")
    axes[1].plot(eps_level(monod)[order], h[order], ".", ms=2, color=EPS_C,
                 label="EPS level (diagnostic)")
    axes[1].set_xlabel("fraction"); axes[1].set_ylabel("height above agar (um)")
    axes[1].set_title("layering at the end"); axes[1].legend(frameon=False)
    fig.tight_layout()
    _save(fig, "nutrient_layers")


def figure_history(a):
    cols = {k: a[:, i] for i, k in enumerate(HISTORY_KEYS)}
    fig, axes = plt.subplots(2, 2, figsize=(11, 8))
    axes[0, 0].plot(cols["t_h"], cols["rods"], color=ROD_C, label="rods")
    axes[0, 0].plot(cols["t_h"], cols["eps"], color=EPS_C, label="EPS")
    axes[0, 0].set_yscale("log"); axes[0, 0].set_ylabel("count")
    axes[0, 0].legend(frameon=False); axes[0, 0].set_title("population")

    axes[0, 1].plot(cols["t_h"], cols["eps_per_rod"], color=EPS_C)
    axes[0, 1].set_ylabel("EPS particles per rod")
    axes[0, 1].set_title("EPS per cell")

    axes[1, 0].plot(cols["t_h"], cols["cell_bonds"], label="cell-cell")
    axes[1, 0].plot(cols["t_h"], cols["substrate_bonds"], label="substrate")
    axes[1, 0].set_ylabel("bonds"); axes[1, 0].legend(frameon=False)
    axes[1, 0].set_title("bonds")

    axes[1, 1].plot(cols["t_h"], cols["height_max"], label="height max")
    axes[1, 1].plot(cols["t_h"], cols["radius_max"], label="radius max")
    axes[1, 1].set_ylabel("um"); axes[1, 1].legend(frameon=False)
    axes[1, 1].set_title("colony size")
    for ax in axes.ravel():
        ax.set_xlabel("time (h)")
    fig.tight_layout()
    _save(fig, "history")


# =============================================================================
# ANIMATION
# =============================================================================
def animate(frames):
    lim = colony_lim(frames[-1][1], frames[-1][2], frames[-1][3])
    fig, ax = plt.subplots(figsize=(7, 7))
    ax.set_xlim(-lim, lim); ax.set_ylim(-lim, lim); ax.set_aspect("equal")
    ax.set_xlabel("x (um)"); ax.set_ylabel("z (um)")
    ppu = _pt_per_um(lim, 7.0)
    lc = LineCollection([], colors=ROD_C, linewidths=2 * R_ROD * ppu,
                        alpha=ROD_ALPHA, capstyle="round")
    ax.add_collection(lc)
    dots = ax.scatter([], [], s=(EPS_DIAMETER * ppu) ** 2, c=EPS_C,
                      alpha=EPS_ALPHA, linewidths=0)
    title = ax.set_title("")

    def draw(i):
        t, p0, p1, ep, S = frames[i]
        lc.set_segments(_rod_segments(p0, p1))
        dots.set_offsets(ep[:, [0, 2]] if len(ep) else np.empty((0, 2)))
        title.set_text(f"t = {t/3600:.2f} h    {len(p0)} rods    "
                       f"{len(ep)} EPS    S = {S:.3f}")
        return lc, dots, title

    anim = manim.FuncAnimation(fig, draw, frames=len(frames), blit=False)
    out = ANIM / "colony_eps.mp4"
    try:
        anim.save(out, writer=manim.FFMpegWriter(fps=ANIM_FPS, bitrate=2400))
        print(f"  wrote {out}")
    except Exception as exc:                       # no ffmpeg: fall back to gif
        gif = out.with_suffix(".gif")
        anim.save(gif, writer=manim.PillowWriter(fps=ANIM_FPS))
        print(f"  ffmpeg unavailable ({exc}); wrote {gif}")
    plt.close(fig)


def main():
    print(f"passive EPS: diameter {EPS_DIAMETER:g} um, rate {EPS_RATE:g}/s, "
          f"threshold {EPS_THRESHOLD:g}, max {EPS_MAX_PER_CELL}/cell\n"
          f"threads={THREADS} hours={T_END/3600:g} -> {OUT}")
    check_stability()
    for d in (DATA, FIGS, ANIM):
        d.mkdir(parents=True, exist_ok=True)
    run_colony(T_END)


if __name__ == "__main__":
    main()
