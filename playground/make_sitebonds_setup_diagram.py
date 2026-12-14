#!/usr/bin/env python3
"""Diagram of the simulation setting of biofilm_bacillus_SiteBonds_vivarium.py.

Writes schematic_0_simulation_setup.svg (editable text) and .png to
playground/sitebonds_ridges_vivarium/figures/.

    (a) side view: rods in layers on the agar, the nutrient falling off with
        height, EPS colour, cell-cell site bonds, substrate bonds, forces
    (b) nutrient, growth rate and EPS level against height (the formulas of
        the PlateNutrientEPS step, at plate level S = 1)
    (c) one cell-cell site bond: attachment, force and detachment
    (d) one control interval of the composite

All parameter values are read from biofilm_bacillus_SiteBonds_vivarium.py,
so the diagram follows that script.

    .venv/bin/python playground/make_sitebonds_setup_diagram.py
"""
from __future__ import annotations

import pathlib
import sys

import numpy as np

HERE = pathlib.Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import biofilm_bacillus_SiteBonds_vivarium as M          # noqa: E402  (sets Agg)

import matplotlib                                        # noqa: E402
import matplotlib.pyplot as plt                          # noqa: E402
from matplotlib import cm, colors                        # noqa: E402
from matplotlib.patches import (FancyArrowPatch, FancyBboxPatch,  # noqa: E402
                                Polygon, Rectangle)

OUT = HERE / "sitebonds_ridges_vivarium" / "figures"
R = M.R_ROD
L = M.L_BIRTH
EPS_CMAP = matplotlib.colormaps["YlOrBr"]
EPS_NORM = colors.Normalize(0.0, 1.0)
C_SITE_BOND = "#C0392B"
C_SUB_BOND = "#1E7B4A"
C_NUT = "#2F7FD1"
C_GROW = "#4C72B0"
C_EPS = "#C44E52"


# -----------------------------------------------------------------------------
# the biology (same formulas as PlateNutrientEPS), S = 1
# -----------------------------------------------------------------------------
def nutrient(h, S=1.0):
    """n / S at rod-centre height h above the agar."""
    return S * np.exp(-np.maximum(h - R, 0.0) / M.DECAY)


def monod(h, S=1.0):
    n = nutrient(h, S)
    return n / (M.KS + n)


def eps(h, S=1.0):
    return M.EPS_MIN_FRAC + (1 - M.EPS_MIN_FRAC) * (1 - monod(h, S)) ** M.EPS_HILL


# -----------------------------------------------------------------------------
# drawing helpers
# -----------------------------------------------------------------------------
def capsule(ax, p0, p1, r, **kw):
    """A rod: spine p0-p1 (2D), radius r, as one polygon."""
    p0, p1 = np.asarray(p0, float), np.asarray(p1, float)
    a = np.arctan2(*(p1 - p0)[::-1])
    th1 = np.linspace(a - np.pi / 2, a + np.pi / 2, 24)
    th0 = np.linspace(a + np.pi / 2, a + 3 * np.pi / 2, 24)
    pts = np.r_[p1 + r * np.c_[np.cos(th1), np.sin(th1)],
                p0 + r * np.c_[np.cos(th0), np.sin(th0)]]
    ax.add_patch(Polygon(pts, closed=True, **kw))


def spring(ax, a, b, n=6, amp=0.07, **kw):
    """Zig-zag spring from a to b."""
    a, b = np.asarray(a, float), np.asarray(b, float)
    d = b - a
    ln = np.hypot(*d)
    if ln == 0:
        return
    u, v = d / ln, np.array([-d[1], d[0]]) / ln
    s = np.linspace(0, 1, 2 * n + 1)
    off = np.zeros_like(s)
    off[1:-1] = amp * np.where(np.arange(1, 2 * n) % 2, 1, -1)
    k = 0.15                                   # straight lead-in/out
    s = k + (1 - 2 * k) * s
    pts = np.r_[[a], a + np.outer(s * ln, u) + np.outer(off, v), [b]]
    ax.plot(pts[:, 0], pts[:, 1], **kw)


def arrow(ax, a, b, color="0.15", lw=1.6, style="-|>", ms=12, **kw):
    ax.add_patch(FancyArrowPatch(a, b, arrowstyle=style, mutation_scale=ms,
                                 color=color, lw=lw, **kw))


def sites(p0, p1, n=M.SITES):
    p0, p1 = np.asarray(p0, float), np.asarray(p1, float)
    f = np.array([0.5]) if n == 1 else np.linspace(0, 1, n)
    return [p0 + t * (p1 - p0) for t in f]


# -----------------------------------------------------------------------------
# (a) side view
# -----------------------------------------------------------------------------
def panel_side(ax):
    ytop = 5.0
    xl, xr = -8.4, 7.6
    # nutrient shading above the agar
    hh = np.linspace(0, 3.4, 300)
    ax.imshow(nutrient(hh)[:, None], extent=(xl, xr, 0, 3.4), origin="lower",
              cmap=colors.LinearSegmentedColormap.from_list(
                  "nut", ["#ffffff", "#cfe3f8"]),
              vmin=0, vmax=1, aspect="auto", zorder=0)
    # agar
    ax.add_patch(Rectangle((xl, -1.1), xr - xl, 1.1, color="#d9ead3",
                           ec="#6aa84f", lw=1.2, zorder=1))
    ax.text(xl + 0.25, -0.55,
            "agar plate: one well-mixed nutrient pool, level S(t)\n"
            f"S = N0 (1 - biomass made / N_PLATE),  N0 = {M.N0:g}, "
            f"N_PLATE = {M.N_PLATE:g}",
            va="center", fontsize=10.5, color="#274e13", zorder=5)
    ax.text(xr - 0.2, -0.55, "agar surface:\ny = y_floor  (h = 0)",
            ha="right", va="center", fontsize=9.5, color="#274e13", zorder=5)

    # rods: (p0, p1) in (x, h), spine length L
    step = L + 2 * R + 0.12
    layer1 = [((x, R), (x + L, R)) for x in np.arange(-6.9, 5.2, step)]
    layer2 = [((-4.6, 3 * R), (-4.6 + L, 3 * R)),
              ((-1.75, 3 * R), (-1.75 + L, 3 * R)),
              ((1.3, 3 * R + 0.05), (1.3 + L * 0.97, 3 * R + 0.35))]
    layer3 = [((-3.2, 5 * R), (-3.2 + L, 5 * R))]
    rods = layer1 + layer2 + layer3
    for p0, p1 in rods:
        h = 0.5 * (p0[1] + p1[1])
        capsule(ax, p0, p1, R, fc=EPS_CMAP(EPS_NORM(eps(h))), ec="0.25",
                lw=1.0, zorder=3)
        for s in sites(p0, p1):
            ax.plot(*s, "o", ms=3.5, color="0.15", zorder=6)

    # substrate bonds: one per end cap of the bottom layer
    for p0, p1 in layer1:
        for c in (p0, p1):
            spring(ax, (c[0], c[1]), (c[0], -0.02), n=3, amp=0.06,
                   color=C_SUB_BOND, lw=1.4, zorder=4)

    # cell-cell site bonds between touching neighbours
    pairs = [
        (sites(*layer1[0])[2], sites(*layer1[1])[0]),
        (sites(*layer1[1])[2], sites(*layer1[2])[0]),
        (sites(*layer1[2])[2], sites(*layer1[3])[0]),
        (sites(*layer1[1])[1], sites(*layer2[0])[2]),
        (sites(*layer1[2])[1], sites(*layer2[1])[1]),
        (sites(*layer1[2])[2], sites(*layer2[1])[2]),
        (sites(*layer1[3])[1], sites(*layer2[2])[0]),
        (sites(*layer2[0])[2], sites(*layer3[0])[0]),
        (sites(*layer2[1])[0], sites(*layer3[0])[2]),
    ]
    for a, b in pairs:
        spring(ax, a, b, n=3, amp=0.05, color=C_SITE_BOND, lw=1.5, zorder=7)

    # forces
    g = (0.6, 4.8)
    arrow(ax, g, (0.6, 4.1), color="0.1", lw=2)
    ax.text(0.8, 4.45,
            f"buoyant weight Δρ·V·g = {M.GRAVITY:.4g} pN/µm³\n"
            f"× cell volume, downward (Δρ = {M.DELTA_RHO:.4g} kg/m³)",
            fontsize=9.5, va="center")
    bx, by = 0.6, 3.75
    t = np.linspace(0, 1, 60)
    ax.plot(bx - 0.25 + 0.5 * t, by + 0.1 * np.sin(18 * t) - 0.2 + 0.4 * t,
            color="0.25", lw=1.2)
    ax.text(bx + 0.4, by,
            f'"mode": "updated": overdamped, noise at {M.TEMPERATURE:g} K',
            fontsize=9.5, va="center")
    ax.text(bx + 0.4, by - 0.45,
            f"drag from rod size at viscosity {M.VISCOSITY:g} pN·s/µm²\n"
            "(slender body: along the axis, and more across it)",
            fontsize=9.5, va="center")

    # height axis (layers)
    for k in range(4):
        hk = (2 * k + 1) * R
        ax.plot([xl, xl + 0.2], [hk, hk], color="0.4", lw=1, zorder=5)
        ax.text(xl + 0.28, hk, f"layer {k + 1}", fontsize=8.5, va="center",
                color="0.35", zorder=5)

    # legend for the bond and site glyphs
    lx, ly = -7.9, 4.7
    spring(ax, (lx, ly), (lx + 0.8, ly), n=3, amp=0.05, color=C_SITE_BOND, lw=1.5)
    ax.text(lx + 0.95, ly, f"cell-cell site bond (≤ {M.SLOTS} per site)",
            fontsize=9.5, va="center")
    spring(ax, (lx + 0.4, ly - 0.15), (lx + 0.4, ly - 0.55), n=2, amp=0.05,
           color=C_SUB_BOND, lw=1.4)
    ax.text(lx + 0.95, ly - 0.35,
            f"substrate bond to agar (≤ {M.MAX_SUB_BONDS_PER_CAP} per end cap)",
            fontsize=9.5, va="center")
    ax.plot(lx + 0.4, ly - 0.75, "o", ms=3.5, color="0.15")
    ax.text(lx + 0.95, ly - 0.75, f"binding site ({M.SITES} per spine)",
            fontsize=9.5, va="center")

    ax.text(0.0, 2.95,
            "blue shade: nutrient  n = S · exp(-(h - R) / DECAY)  for h > R"
            f"  (DECAY = {M.DECAY:g} µm)",
            ha="center", va="center", fontsize=10.5, color=C_NUT)
    ax.set_xlim(xl, xr); ax.set_ylim(-1.1, ytop)
    ax.set_aspect("equal")
    ax.set_xlabel(r"$x$ ($\mu$m)  (rods lie in the $x$-$z$ plane)")
    ax.set_ylabel(r"height above agar $h$ ($\mu$m)")
    ax.set_yticks([0, 1, 2, 3, 4, 5])
    ax.set_title(f"(a) side view: rods R = {R:g} µm, spine {L:g} µm at birth, "
                 "colour = EPS level", loc="left", fontsize=12)
    sm = cm.ScalarMappable(norm=EPS_NORM, cmap=EPS_CMAP)
    cb = plt.colorbar(sm, ax=ax, fraction=0.025, pad=0.01)
    cb.set_label("EPS level e")


# -----------------------------------------------------------------------------
# (b) profiles against height
# -----------------------------------------------------------------------------
def panel_profiles(ax):
    h = np.linspace(0, 5.0, 400)
    ax.plot(nutrient(h), h, color=C_NUT, lw=2, label="nutrient  n / S")
    ax.plot(monod(h), h, color=C_GROW, lw=2, ls="--",
            label=r"growth  $\mu/\mu_{max}$ = n/(K$_S$+n)")
    ax.plot(eps(h), h, color=C_EPS, lw=2, ls="-.",
            label="EPS level  e")
    for k in range(6):
        hk = (2 * k + 1) * R
        ax.axhline(hk, color="0.85", lw=0.9, zorder=0)
        ax.plot([monod(hk), eps(hk)], [hk, hk], "o", ms=4,
                color="0.3", zorder=5)
        ax.text(1.02, hk, f"L{k + 1}: μ {monod(hk):.2f}, e {eps(hk):.2f}",
                fontsize=8.5, va="center", transform=ax.get_yaxis_transform())
    ax.set_xlim(-0.02, 1.02); ax.set_ylim(-1.1, 5.0)
    ax.axhspan(-1.1, 0, color="#d9ead3", zorder=0)
    ax.set_yticks([0, 1, 2, 3, 4, 5])
    ax.set_xlabel("fraction of maximum (plate level S = 1)")
    ax.set_ylabel(r"height of rod centre above agar $h$ ($\mu$m)")
    ax.set_title("(b) nutrient, growth and EPS vs height", loc="left",
                 fontsize=12)
    ax.legend(loc="center right", fontsize=9, framealpha=0.95,
              bbox_to_anchor=(0.99, 0.62))
    ax.text(0.03, -0.55,
            f"DECAY = {M.DECAY:g} µm, KS = {M.KS:g},\n"
            f"EPS_MIN_FRAC = {M.EPS_MIN_FRAC:g}, EPS_HILL = {M.EPS_HILL:g}",
            fontsize=9, va="center", color="#274e13")


# -----------------------------------------------------------------------------
# (c) one site bond
# -----------------------------------------------------------------------------
def panel_bond(ax):
    ga = 0.35                                   # drawn surface gap
    a0, a1 = (0.0, 0.0), (L, 0.0)
    b0, b1 = (0.2, 2 * R + ga), (0.2 + L, 2 * R + ga)
    for (p0, p1), e_ in (((a0, a1), 0.3), ((b0, b1), 0.75)):
        capsule(ax, p0, p1, R, fc=EPS_CMAP(EPS_NORM(e_)), ec="0.25", lw=1)
        for s in sites(p0, p1):
            ax.plot(*s, "o", ms=5, color="0.15", zorder=6)
    sa, sb = sites(a0, a1)[1], sites(b0, b1)[1]
    spring(ax, sa, sb, n=4, amp=0.07, color=C_SITE_BOND, lw=2, zorder=7)
    # gap marker
    xg = sb[0] + 0.45
    ax.annotate("", (xg, R), (xg, R + ga),
                arrowprops=dict(arrowstyle="<->", color="0.3", lw=1))
    ax.text(xg + 0.08, R + ga / 2, "surface gap\nd - 2R", fontsize=9,
            va="center")
    ax.text(-0.5, 2 * R + ga + R + 0.12, "cell j  (EPS e_j)", fontsize=9.5)
    ax.text(-0.5, -R - 0.32, "cell i  (EPS e_i)", fontsize=9.5)

    txt = (f"ē = (e_i + e_j) / 2\n\n"
           f"attach (every {M.BOND_CHECK_DT:g} s) if gap < SITE_RANGE = {M.SITE_RANGE:g} µm:\n"
           f"   p = 1 - exp(-BOND_RATE · ē · Δt),  BOND_RATE = {M.BOND_RATE:g}/s\n"
           f"force (tension only):\n"
           f"   F = K · ē · max(d - 2R, 0),  K = {M.CELL_SPRING_K:g}\n"
           f"detach (Bell slip bond):\n"
           f"   k = k0 · exp(|F| / F0),  k0 = {M.K0:g}/s,  F0 = {M.F0:g}\n"
           f"break at once if gap > SITE_RANGE\n"
           f"≤ {M.SLOTS} bonds per site, 1 per partner cell")
    ax.text(3.15, 0.65, txt, fontsize=9.3, va="center", family="DejaVu Sans")
    ax.set_xlim(-0.7, 8.6); ax.set_ylim(-1.0, 2.3)
    ax.set_aspect("equal"); ax.axis("off")
    ax.set_title("(c) a cell-cell site bond: EPS makes bonds form faster "
                 "and pull harder", loc="left", fontsize=12)


# -----------------------------------------------------------------------------
# (d) one control interval
# -----------------------------------------------------------------------------
def box(ax, xy, w, h, text, fc, ec, dashed=False, fs=9.2):
    ax.add_patch(FancyBboxPatch(xy, w, h, boxstyle="round,pad=0.02,rounding_size=0.08",
                                fc=fc, ec=ec, lw=1.6,
                                ls=(0, (5, 3)) if dashed else "-"))
    ax.text(xy[0] + w / 2, xy[1] + h / 2, text, ha="center", va="center",
            fontsize=fs)


def panel_loop(ax):
    box(ax, (0.0, 1.55), 4.2, 1.25,
        "SimbioticsProcess  (Rust World)\n"
        f"every CONTROL_DT = {M.CONTROL_DT:g} s:\n"
        f"{int(round(M.CONTROL_DT / M.DT))} steps of dt = {M.DT:g} s\n"
        "forces, bonds, growth, division",
        "#eaf2fc", "#2f7fd1")
    box(ax, (5.2, 1.55), 4.2, 1.25,
        "PlateNutrientEPS  (step)\n"
        "n_i from height and S\n"
        "μ_i = MU_MAX · monod_i · f_i,  e_i",
        "#fdf1e6", "#e07b28", dashed=True)
    arrow(ax, (4.3, 2.45), (5.1, 2.45))
    ax.text(4.7, 3.0, "rod ends, ids,\nmasses, time", ha="center",
            fontsize=8.8)
    arrow(ax, (5.1, 1.85), (4.3, 1.85))
    ax.text(4.7, 1.15, "growth rates μ_i m_i,\nEPS levels e_i", ha="center",
            fontsize=8.8)
    ax.text(0.0, 0.55,
            f"• MU_MAX = ln2 / {np.log(2) / M.MU_MAX:.0f} s; each cell grows at "
            f"its own factor f_i ~ N(1, {M.GROWTH_CV:g}),\n"
            "  redrawn at division; growth is exponential in mass (specific rate)\n"
            "• the step uses the rods at time t; the World uses its rates from t to "
            "t + CONTROL_DT\n"
            f"• seed: {M.SEED_N} rods flat on the agar in a {M.SEED_RADIUS:g} µm disc; "
            f"box {M.BOX_XZ:g} × {M.BOX_Y:g} × {M.BOX_XZ:g} µm",
            fontsize=9.2, va="center")
    ax.set_xlim(-0.1, 9.6); ax.set_ylim(-0.1, 3.4)
    ax.axis("off")
    ax.set_title("(d) one control interval of the composite", loc="left",
                 fontsize=12)


def main():
    fig = plt.figure(figsize=(18.0, 10.5))
    gs = fig.add_gridspec(2, 2, width_ratios=[2.6, 1.0],
                          height_ratios=[1.35, 0.8], hspace=0.15, wspace=0.18)
    panel_side(fig.add_subplot(gs[0, 0]))
    panel_profiles(fig.add_subplot(gs[0, 1]))
    bot = gs[1, :].subgridspec(1, 2, width_ratios=[1.0, 1.0], wspace=0.05)
    panel_bond(fig.add_subplot(bot[0]))
    panel_loop(fig.add_subplot(bot[1]))
    fig.suptitle("Simulation setting: Bacillus rods with EPS-dependent site bonds "
                 "on a nutrient agar plate (biofilm_bacillus_SiteBonds_vivarium.py)",
                 fontsize=14, y=0.96)
    OUT.mkdir(parents=True, exist_ok=True)
    for ext in ("svg", "png"):
        f = OUT / f"schematic_0_simulation_setup.{ext}"
        fig.savefig(f, bbox_inches="tight", dpi=150)
        print(f"figure -> {f}")
    plt.close(fig)


if __name__ == "__main__":
    main()
