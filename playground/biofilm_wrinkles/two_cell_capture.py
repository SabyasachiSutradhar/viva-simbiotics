"""Two rods attracting each other: site bonds (default) or the harmonic field.

A minimal check of the rod-rod adhesion forces, with no growth and no
division. Two rods lie flat on the agar, their surfaces GAP0 apart (inside
the range), in one of the CASES orientations. Two models (--model):

  site   (default) engine force `site_adhesion` (sitebonds.rs). Each rod has
         SITES binding sites along its spine (ends and middle), each with up
         to SLOTS bonds and at most one bond to a given partner. Free pairs
         of sites of different rods whose surface gap is under SITE_RANGE
         attach at rate BOND_RATE * e (checked every BOND_CHECK_DT). A bond
         pulls with K e max(d - 2R, 0), detaches at the Bell rate
         K0 exp(F / F0) (strained bonds turn over faster) and breaks beyond
         SITE_RANGE. A case is captured only if a pair of SITES is in range.
  field  engine force `rod_harmonic_adhesion` (rodfield.rs): three point
         pairs along the rods' overlap pull with (K e / 3) max(d - 2R, 0)
         while their gap is under FIELD_RANGE. No bonds.

In both, tension only: at the rest length (2R axis to axis, the rods
touching) the pull stops and collisions handle overlap. The rods are rigid:
two end caps held by the spine spring (applied by `interactions`).
Drag: DRAG along a rod, ROD_DRAG_FACTOR * DRAG across it
(`rod_drag_anisotropy`).

OUTPUT (under two_cell/)
    site_bonds/animations/two_cell_capture_<case>.mp4   (site)
    site_bonds/figures/two_cell_capture_cases.png
    field/animations/two_cell_capture_<case>.mp4        (field)
    field/figures/two_cell_capture_cases.png

RUN (from the repo root)
    .venv/bin/python playground/biofilm_wrinkles/two_cell_capture.py                 # site bonds, all cases
    .venv/bin/python playground/biofilm_wrinkles/two_cell_capture.py --model field   # harmonic field
    .venv/bin/python playground/biofilm_wrinkles/two_cell_capture.py T_middle        # some cases
    .venv/bin/python playground/biofilm_wrinkles/two_cell_capture.py oblique --range 0.6   # other range
    .venv/bin/python playground/biofilm_wrinkles/two_cell_capture.py oblique --t-end 300   # longer run
    .venv/bin/python playground/biofilm_wrinkles/two_cell_capture.py oblique --f0 10       # other F0
"""

from __future__ import annotations

import argparse
import pathlib
import sys

import numpy as np

HERE = pathlib.Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parent.parent))     # the repo root

import matplotlib                                        # noqa: E402
matplotlib.use("Agg")                 # headless: render to files, no window
import matplotlib.pyplot as plt                          # noqa: E402
from matplotlib import animation                         # noqa: E402
from matplotlib.patches import Polygon                   # noqa: E402

from viva_simbiotics.schema import load_world            # noqa: E402


# =============================================================================
# PARAMETERS
# =============================================================================
R_ROD = 0.4              # um, rod radius
L_ROD = 2.0              # um, spine length (2.8 um end to end)
DT = 0.05                # s, engine timestep

EPS = 1.0                # both cells' EPS level (0..1)
SPRING_K = 1.0           # spring constant at e = 1 (k = K * e; the field
                         # shares it between its three point pairs)
REST_LENGTH = 2 * R_ROD  # um, axis to axis: rest with the rods touching

# --- site bonds (--model site) -------------------------------------------------
SITES = 3                # binding sites along a spine (ends + middle)
SLOTS = 4                # bonds per site
SITE_RANGE = 0.45        # um, surface gap: attach below it, break beyond it
BOND_RATE = 0.5          # 1/s per free pair of sites at e = 1
BOND_CHECK_DT = 0.2      # s between attachment checks
K0 = 0.01                # 1/s, detachment rate of an unloaded bond (~100 s)
F0 = 0.1                 # characteristic force: detachment e-folds per F0
SITE_GAP0 = 0.4          # um, initial surface gap (< SITE_RANGE)

# --- harmonic field (--model field) --------------------------------------------
FIELD_RANGE = 5.0        # um, surface gap under which point pairs attract
FIELD_GAP0 = 3.0         # um, initial surface gap

COLLISION_K = 100.0
DRAG = 5.0               # friction along a rod (and on spheres)
ROD_DRAG_FACTOR = 2.0    # rods: drag across the axis = this * DRAG (10)
GRAVITY = 0.45           # holds the rods on the agar (no substrate bonds)


# Orientations. Rod a lies along x at the origin. For each case:
#   (angle of rod b to rod a, direction from a's centre to b's centre), deg,
# both in the x-z plane; b is then slid along that direction until the
# surface gap is exactly GAP0.
CASES = {
    "parallel":   (0.0, 90.0),    # side by side
    "staggered":  (0.0, 45.0),    # parallel, shifted along the axis
    "end_to_end": (0.0, 0.0),     # collinear, tip to tip
    "T_middle":   (90.0, 90.0),   # b's tip points at a's middle
    "T_end":      (90.0, 0.0),    # b's side faces a's tip
    "oblique":    (60.0, 90.0),   # b at 60 deg above a
}
T_END = 40.0             # s
FRAME_DT = 0.2           # s of simulated time per frame
FPS = 20
SEED = 4

BOX = 30.0               # um, box width (x, z); the floor is at y = -BOX/4


# set by configure() from --model
MODEL, ADH_RANGE, GAP0, OUT, FIGS, DESCRIPTION = "site", SITE_RANGE, SITE_GAP0, None, None, ""
TAG = ""                 # file-name suffix when --range overrides the default


def configure(model_name, range_override=None):
    global MODEL, ADH_RANGE, GAP0, OUT, FIGS, DESCRIPTION, TAG
    global SITE_RANGE, FIELD_RANGE
    MODEL = model_name
    if range_override is not None:
        if MODEL == "site":
            SITE_RANGE = range_override
        else:
            FIELD_RANGE = range_override
        TAG = f"_range{range_override:g}"
    if MODEL == "site":
        ADH_RANGE, GAP0, folder = SITE_RANGE, SITE_GAP0, "site_bonds"
        DESCRIPTION = (f"site bonds: {SITES} sites x {SLOTS} slots, K = {SPRING_K:g}, e = {EPS:g}, "
                       f"range = {SITE_RANGE:g} µm, rate = {BOND_RATE:g}/s, "
                       f"k0 = {K0:g}/s, F0 = {F0:g}")
    else:
        ADH_RANGE, GAP0, folder = FIELD_RANGE, FIELD_GAP0, "field"
        DESCRIPTION = (f"harmonic field: K = {SPRING_K:g}, e = {EPS:g}, "
                       f"range = {FIELD_RANGE:g} µm, rest length = {REST_LENGTH:g} µm")
    OUT = HERE / "two_cell" / folder / "animations"
    FIGS = HERE / "two_cell" / folder / "figures"


def adhesion_force():
    if MODEL == "site":
        return {"type": "site_adhesion", "range": SITE_RANGE, "strength": SPRING_K,
                "rate": BOND_RATE, "sites": SITES, "slots": SLOTS,
                "k0": K0, "f0": F0, "form_interval": BOND_CHECK_DT}
    return {"type": "rod_harmonic_adhesion", "range": FIELD_RANGE,
            "strength": SPRING_K, "rest_length": REST_LENGTH}


def model():
    return {
        "domain": {"size": [BOX, BOX / 2, BOX]},
        "boundaries": {"x": "solid", "y": "solid", "z": "solid"},
        "constants": {"TIME_STEP": DT},
        "forces": [
            {"type": "collisions_complete", "k": COLLISION_K},
            adhesion_force(),
            {"type": "friction", "constant": DRAG},
            {"type": "rod_drag_anisotropy", "perpendicular_factor": ROD_DRAG_FACTOR},
            {"type": "gravity", "constant": GRAVITY},
            # applies each rod's spine (the spring joining its two caps);
            # without it the caps move independently
            {"type": "interactions"},
        ],
        # no growth / mitosis behaviours: the rods keep their size
        "species": [{"name": "cell",
                     "morphology": {"type": "bacillus", "length": L_ROD,
                                    "radius": R_ROD}}],
        "populations": [], "seed": SEED,
    }


# =============================================================================
# GEOMETRY
# =============================================================================
def closest_fractions(p1, q1, p2, q2):
    """Fractions (s, t) of the closest points of segments p1-q1, p2-q2
    (Ericson 5.1.9)."""
    d1, d2, r = q1 - p1, q2 - p2, p1 - p2
    a, e, f = d1 @ d1, d2 @ d2, d2 @ r
    c, b = d1 @ r, d1 @ d2
    denom = a * e - b * b
    s = np.clip((b * f - c * e) / denom, 0, 1) if denom > 1e-12 else 0.0
    t = (b * s + f) / e
    if t < 0:
        t, s = 0.0, np.clip(-c / a, 0, 1)
    elif t > 1:
        t, s = 1.0, np.clip((b - c) / a, 0, 1)
    return s, t


def surface_gap(ends):
    p1, q1, p2, q2 = ends[0, 0], ends[0, 1], ends[1, 0], ends[1, 1]
    s, t = closest_fractions(p1, q1, p2, q2)
    return np.linalg.norm((p2 + t * (q2 - p2)) - (p1 + s * (q1 - p1))) - 2 * R_ROD


def field_pairs(ends):
    """The field's three point pairs (as in rodfield.rs `samples`) that are
    currently pulling: (k, 2, 3) array of (point on a, point on b)."""
    a0, da = ends[0, 0], ends[0, 1] - ends[0, 0]
    b0, db = ends[1, 0], ends[1, 1] - ends[1, 0]
    la2 = da @ da
    sb0, sb1 = (b0 - a0) @ da / la2, (b0 + db - a0) @ da / la2
    lo, hi, span = max(min(sb0, sb1), 0.0), min(max(sb0, sb1), 1.0), sb1 - sb0
    if lo <= hi and abs(span) > 1e-9:
        st = [(s, np.clip((s - sb0) / span, 0, 1)) for s in (lo, 0.5 * (lo + hi), hi)]
    elif lo <= hi:
        s = np.clip(sb0, 0, 1)
        st = [(s, 0.0), (s, 0.5), (s, 1.0)]
    else:
        st = [closest_fractions(a0, a0 + da, b0, b0 + db)] * 3
    out = []
    for s, t in st:
        pa, pb = a0 + s * da, b0 + t * db
        d = np.linalg.norm(pb - pa)
        if d - 2 * R_ROD < ADH_RANGE and d > REST_LENGTH:
            out.append((pa, pb))
    return np.array(out, dtype=float).reshape(-1, 2, 3)


def capsule(p0, p1, r, n=24):
    """Outline of a capsule (top view, x-z) around segment p0-p1."""
    a, b = p0[[0, 2]], p1[[0, 2]]
    th = np.arctan2(*(b - a)[::-1])
    arc1 = th + np.linspace(np.pi / 2, 3 * np.pi / 2, n)    # cap at a
    arc2 = th + np.linspace(-np.pi / 2, np.pi / 2, n)       # cap at b
    return np.vstack([a + r * np.c_[np.cos(arc1), np.sin(arc1)],
                      b + r * np.c_[np.cos(arc2), np.sin(arc2)]])


def angle_between(ends):
    """In-plane angle between the two rods, 0..90 deg."""
    u = ends[:, 1, [0, 2]] - ends[:, 0, [0, 2]]
    c = abs(u[0] @ u[1]) / (np.linalg.norm(u[0]) * np.linalg.norm(u[1]))
    return np.degrees(np.arccos(np.clip(c, 0, 1)))


# =============================================================================
# RUN
# =============================================================================
def place_b(angle_b, direction):
    """Centre and axis of rod b: at angle_b to rod a, its centre along
    `direction` from a's centre, at the distance giving gap GAP0."""
    u = np.array([np.cos(np.radians(angle_b)), 0.0, np.sin(np.radians(angle_b))])
    v = np.array([np.cos(np.radians(direction)), 0.0, np.sin(np.radians(direction))])
    half_a = np.array([0.5 * L_ROD, 0.0, 0.0])
    gap = lambda dist: surface_gap(np.array([[-half_a, half_a],
                                             [dist * v - 0.5 * L_ROD * u,
                                              dist * v + 0.5 * L_ROD * u]]))
    lo, hi = 0.0, L_ROD + 2 * R_ROD + GAP0 + 1.0   # gap(lo) < GAP0 < gap(hi)
    for _ in range(60):                             # bisection
        mid = 0.5 * (lo + hi)
        lo, hi = (mid, hi) if gap(mid) < GAP0 else (lo, mid)
    return 0.5 * (lo + hi) * v, u


def run(case):
    w = load_world(model())
    y = -BOX / 4 + R_ROD                          # lying on the floor
    w.spawn_oriented("cell", (0.0, y, 0.0), (1.0, 0.0, 0.0))     # rod a
    centre, axis = place_b(*CASES[case])
    w.spawn_oriented("cell", (float(centre[0]), y, float(centre[2])),
                     tuple(float(c) for c in axis))               # rod b
    w.set_cell_eps_levels(list(w.cell_ids()), [EPS, EPS])
    ends = np.array(w.cell_end_positions(), dtype=float)
    print(f"[{case}] start gap {surface_gap(ends):.2f} um, "
          f"angle {angle_between(ends):.0f} deg")

    def pulls(ends):
        if MODEL == "site":
            return np.array(w.site_bond_points(), dtype=float).reshape(-1, 2, 3)
        return field_pairs(ends)

    frames, t_bond = [], None
    while True:
        ends = np.array(w.cell_end_positions(), dtype=float)
        frames.append((w.time(), ends, pulls(ends), surface_gap(ends)))
        if w.time() >= T_END - 1e-9:
            break
        w.run_until(w.time() + FRAME_DT)
        if MODEL == "site" and t_bond is None and w.site_bond_count():
            t_bond = w.time()
    ends = frames[-1][1]
    L = np.linalg.norm(ends[:, 1] - ends[:, 0], axis=1)
    extra = ""
    if MODEL == "site":
        formed, ended = w.site_bond_events()
        cap = f"first bond by t = {t_bond:.1f} s" if t_bond is not None else "never bonded"
        extra = f", {cap}, bonds {w.site_bond_count()} ({formed} formed, {ended} ended)"
    print(f"[{case}] end t = {w.time():.1f} s: gap {frames[-1][3]:.3f} um, "
          f"angle {angle_between(ends):.1f} deg, spine lengths {L.round(4)}{extra}")
    return frames


def animate(case, frames):
    OUT.mkdir(parents=True, exist_ok=True)
    fig, (ax, ag) = plt.subplots(1, 2, figsize=(11, 5),
                                 gridspec_kw={"width_ratios": [1, 1.1]})

    allpts = np.concatenate([f[1].reshape(-1, 3) for f in frames])
    cx, cz = allpts[:, 0].mean(), allpts[:, 2].mean()
    half = max(np.ptp(allpts[:, 0]), np.ptp(allpts[:, 2])) / 2 + ADH_RANGE + 1
    ax.set_xlim(cx - half, cx + half); ax.set_ylim(cz - half, cz + half)
    ax.set_aspect("equal")
    ax.set_xlabel(r"$x$ ($\mu$m)"); ax.set_ylabel(r"$z$ ($\mu$m)")

    reach = Polygon(np.zeros((2, 2)), closed=True, fill=False, ls=":",
                    ec="0.5", lw=1, label=f"range of rod a ({ADH_RANGE:g} µm)")
    rod_a = Polygon(np.zeros((2, 2)), closed=True, fc="tab:blue", ec="k", alpha=0.85)
    rod_b = Polygon(np.zeros((2, 2)), closed=True, fc="tab:orange", ec="k", alpha=0.85)
    for p in (reach, rod_a, rod_b):
        ax.add_patch(p)
    label = "bonds (site to site)" if MODEL == "site" else "pulling point pairs"
    n_lines = 2 * SITES * SLOTS if MODEL == "site" else 3
    lines = [ax.plot([], [], "-", color="tab:red", lw=1.5, marker="o", ms=3,
                     label=label if k == 0 else None)[0]
             for k in range(n_lines)]
    sites_dots, = ax.plot([], [], "o", color="k", ms=2.5, zorder=5,
                          label="binding sites" if MODEL == "site" else None)
    ax.legend(loc="upper right", fontsize=8)
    title = ax.set_title("")

    t = np.array([f[0] for f in frames]); g = np.array([f[3] for f in frames])
    ag.plot(t, g, color="0.7", lw=1)
    trace, = ag.plot([], [], color="k", lw=2)
    ag.axhline(0, color="tab:green", ls="--", lw=1, label="contact (rest length)")
    ag.axhline(ADH_RANGE, color="0.5", ls=":", lw=1, label="range")
    ag.set_xlim(0, t[-1]); ag.set_ylim(-0.3, ADH_RANGE + 0.5)
    ag.set_xlabel("time (s)"); ag.set_ylabel(r"surface gap ($\mu$m)")
    ag.legend(loc="upper right", fontsize=8)
    fig.suptitle(f"{case}  |  {DESCRIPTION}", y=0.99)
    fig.tight_layout(rect=(0, 0, 1, 0.92))   # leave room for the suptitle

    def draw(i):
        ti, ends, pts, gi = frames[i]
        reach.set_xy(capsule(ends[0, 0], ends[0, 1], R_ROD + ADH_RANGE))
        rod_a.set_xy(capsule(ends[0, 0], ends[0, 1], R_ROD))
        rod_b.set_xy(capsule(ends[1, 0], ends[1, 1], R_ROD))
        for k, ln in enumerate(lines):
            if k < len(pts):
                ln.set_data(pts[k, :, 0], pts[k, :, 2])
            else:
                ln.set_data([], [])
        if MODEL == "site":
            fr = np.linspace(0, 1, SITES)
            sp = np.concatenate([e[0] + fr[:, None] * (e[1] - e[0]) for e in ends])
            sites_dots.set_data(sp[:, 0], sp[:, 2])
            if not len(pts):
                phase = "no bond yet"
            elif gi > 0.05:
                phase = f"{len(pts)} bond(s): pulling together"
            else:
                phase = f"{len(pts)} bond(s): in contact"
        elif len(pts):
            phase = "pulling together"
        else:
            phase = "in contact (no pull)"
        title.set_text(f"t = {ti:5.1f} s   gap = {gi:5.2f} µm   "
                       f"angle = {angle_between(ends):4.1f}°\n{phase}")
        trace.set_data(t[:i + 1], g[:i + 1])
        return (reach, rod_a, rod_b, title, trace, sites_dots, *lines)

    anim = animation.FuncAnimation(fig, draw, frames=len(frames), blit=False)
    out = OUT / f"two_cell_capture_{case}{TAG}.mp4"
    anim.save(out, writer=animation.FFMpegWriter(fps=FPS), dpi=110)
    plt.close(fig)
    print(f"wrote {out}")
    return out


def summary(results):
    """Start (faint) and end (solid) positions of every case, and the
    surface gap against time for all of them."""
    FIGS.mkdir(parents=True, exist_ok=True)
    n = len(results)
    ncol = min(n, 3)
    nrow = -(-n // ncol)
    fig = plt.figure(figsize=(max(4 * ncol, 9), 4 * nrow + 3.5))  # room for the title
    gs = fig.add_gridspec(nrow + 1, ncol, height_ratios=[4] * nrow + [3.5])
    span = L_ROD + 2 * R_ROD + GAP0 + 1.0
    for k, (case, frames) in enumerate(results.items()):
        ax = fig.add_subplot(gs[k // ncol, k % ncol])
        (_, e0, _, g0), (_, e1, pts, g1) = frames[0], frames[-1]
        for ends, alpha, ls in ((e0, 0.25, "--"), (e1, 0.9, "-")):
            for r, col in ((0, "tab:blue"), (1, "tab:orange")):
                ax.add_patch(Polygon(capsule(ends[r, 0], ends[r, 1], R_ROD),
                                     closed=True, fc=col, ec="k", ls=ls, alpha=alpha))
        for p in pts:
            ax.plot(p[:, 0], p[:, 2], "-o", color="tab:red", lw=1.5, ms=3)
        c = np.concatenate([e0.reshape(-1, 3), e1.reshape(-1, 3)])
        cx, cz = c[:, 0].mean(), c[:, 2].mean()
        ax.set_xlim(cx - span, cx + span); ax.set_ylim(cz - span, cz + span)
        ax.set_aspect("equal")
        nb = f", {len(pts)} bonds" if MODEL == "site" else ""
        ax.set_title(f"{case}{nb}\nfinal gap {g1:.2f} µm, "
                     f"angle {angle_between(e0):.0f}° → {angle_between(e1):.0f}°",
                     fontsize=10)
        ax.tick_params(labelsize=8)
    ag = fig.add_subplot(gs[nrow, :])
    for case, frames in results.items():
        ag.plot([f[0] for f in frames], [f[3] for f in frames], lw=2, label=case)
    ag.axhline(0, color="k", ls="--", lw=1)
    ag.set_xlabel("time (s)"); ag.set_ylabel(r"surface gap ($\mu$m)")
    ag.legend(fontsize=8, ncol=3)
    what = "bonds at the end" if MODEL == "site" else "pulls still acting at the end"
    fig.suptitle(f"{DESCRIPTION}\nstart (dashed, faint) and end (solid); red = {what}")
    fig.tight_layout()
    out = FIGS / f"two_cell_capture_cases{TAG}.png"
    fig.savefig(out, dpi=120)
    plt.close(fig)
    print(f"wrote {out}")


if __name__ == "__main__":
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    ap.add_argument("cases", nargs="*", help=f"any of {list(CASES)} (default: all)")
    ap.add_argument("--model", choices=["site", "field"], default="site")
    ap.add_argument("--range", type=float, default=None,
                    help="override the model's range (um); outputs get a _range<r> suffix")
    ap.add_argument("--t-end", type=float, default=None,
                    help="override the run length T_END (s); outputs get a _t<T> suffix")
    ap.add_argument("--f0", type=float, default=None,
                    help="override F0 of the site bonds; outputs get a _F0<F> suffix")
    args = ap.parse_args()
    if args.f0 is not None:
        F0 = args.f0                    # read by configure() and adhesion_force()
    configure(args.model, args.range)
    if args.f0 is not None:
        TAG += f"_F0{args.f0:g}"
    if args.t_end is not None:
        T_END = args.t_end
        TAG += f"_t{args.t_end:g}"
    cases = args.cases or list(CASES)
    unknown = [c for c in cases if c not in CASES]
    if unknown:
        sys.exit(f"unknown case(s) {unknown}; choose from {list(CASES)}")
    results = {}
    for case in cases:
        results[case] = run(case)
        animate(case, results[case])
    summary(results)
