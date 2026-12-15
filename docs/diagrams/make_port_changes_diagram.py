"""One-page schematic: what viva-simbiotics adds to Java Simbiotics, and what it corrects.

Goal:   summarise the port extensions (new modules) and the engine corrections
        made during validation-v2, in one editable figure.
Method: matplotlib boxes and text; sources are docs/SPEC.md (entries marked
        "port extension"), the Methods note (sec. Extensions) and
        Validation/README.md ("Engine changes made during this validation").
Output: docs/diagrams/simbiotics_port_changes.svg (editable text) and .png
"""
from pathlib import Path

import matplotlib.pyplot as plt
from matplotlib.patches import FancyBboxPatch

plt.rcParams["svg.fonttype"] = "none"
plt.rcParams["font.family"] = "DejaVu Sans"
HERE = Path(__file__).resolve().parent

NEW = [
    ("Model mode and dynamics", "#99000d", [
        ('"mode": "base"', "Java Simbiotics as it is, quirks included;\nport extensions are refused at load"),
        ('"mode": "updated"', "the physically consistent dynamics below;\nbrownian / friction / gravity are refused"),
        ("overdamped integrator", "x' = x + dt M F + noise, no mass,\nno velocity memory"),
        ("drag from size", "sphere 6 pi eta r; rod end node slender-body\ndrag along and across the axis"),
        ("thermal noise", "variance 2 kT dt / gamma per direction,\nso D = kT / gamma (Stokes-Einstein)"),
        ("buoyant gravity", "delta_rho V g, not mass x constant"),
    ]),
    ("Adhesion and contact forces", "#2b7bba", [
        ("site_adhesion", "binding sites along the rod spine, slots per site;\nEPS-scaled attach, Bell detach k0 exp(|F|/F0)"),
        ("rod_harmonic_adhesion", "bond-free attraction field between rods,\n3 point pairs along the overlap, cached pair list"),
        ("eps_capsule", "a soft shell of secreted matrix, thickness set by\nthe EPS per unit cell surface; R_eff = r + r_eps gives\nboth the standoff and the site_adhesion rest length"),
        ("eps_adhesion", "Hill attraction scaled by the two cells' EPS levels"),
        ("chemical_adhesion", "adhesion only where a matrix chemical field lies"),
        ("species_pairs", "attraction / repulsion by species pair"),
        ("wall_repulsion", "soft push away from non-periodic faces"),
        ("max_surface_bonds_per_cap", "substrate bonds counted per rod end cap"),
        ("EPS_BONDS_TO_CELLS", "EPS particles may bond to touching cells"),
    ]),
    ("Rod mechanics", "#6a51a3", [
        ("rod_drag_anisotropy", "drag f*gamma across the axis, gamma along it;\nBrownian noise scaled by sqrt(f)"),
    ]),
    ("Growth, death, EPS control", "#238b45", [
        ("specific growth", "rate mu (1/s), inherited by daughters"),
        ("random_death", "constant death rate r_d"),
        ("per-cell run-time rates", "growth, death, secretion, EPS rate, eps_level"),
        ("divide_cell", "division decided by an external model"),
    ]),
    ("Vivarium / process-bigraph processes", "#d94801", [
        ("SimbioticsProcess", "the Rust engine as a Process"),
        ("MonodKinetics, NutrientDiffusion", "nutrient field drives growth"),
        ("PlateNutrientEPS", "agar plate nutrient and EPS; matrix from uptake"),
        ("MixingController", "mixing control"),
        ("WholeCellBridge", "couples a whole-cell model"),
    ]),
]

SAFETY = [
    ("load-time stability checks", "diffusion and rod-spine time-step limits"),
    ("JSON trigger lists", "besides Java's \"a AND b\" strings"),
]

FIX = [
    ("Rod spine stability check", "now includes friction (rods failed at S = 2.00\nwith friction, 1.82 without)", "Methods"),
    ("Boundary crossing counters", "lost a node crossing two faces in one step;\nnow a per-face bitmask", "A02"),
    ("max_cell_bonds", "counted from start-of-step counts; now as bonds\nform within the step, as in Java", "A03"),
    ("Rod division conserves mass", "Java reset both daughters to birth mass (-7.7 %);\nnow half each. PORT_ROD_DIVISION_JAVA=1 restores", "B01"),
    ("Specific growth for Monod", "absolute rates were inherited (lineage grew 2x);\nunpaid biomass 5.6 % -> 3.1 %", "A04"),
    ("Rod Brownian noise", "anisotropic drag with isotropic noise gave D/f^2;\nnoise x sqrt(f) across the axis gives D/f", "F15"),
    ("eps_adhesion max_bonds", "broke Newton's 3rd law; now mutual-nearest rule", "F11"),
    ("Substrate bonds (per cap)", "bond while within surface_range of the face", "F14"),
    ("Sphere birth mass", "(4/3) pi r^3 by default; Java's integer 4/3 = 1\nvia PORT_SPHERE_MASS_PREFACTOR = 1", "A04"),
    ("Rod (capsule) volume", "Java's pi r^2 (L + r) is the same integer quirk;\nupdated uses pi r^2 (L + 4r/3) for mass, length\nfrom mass, division, drag and buoyant weight", "B01"),
    ("Rod contact search", "node-list candidates (sphere reach) dropped crossed rods\n> 2.3 um; now a grid over body centres", "capsule_reach"),
    ("Capsule vs bare partner", "the shell pass dropped shell-less bodies, so a capsuled\ncell met a bare one at contact; skip the pair, not the body", "F18"),
]

KEPT = ("Java behaviours kept on purpose: linear 'Hertzian' contacts (integer exponents), "
        "minimum contact force min(r)*dt, triggers read voxel quantity,\n"
        "pair bonds at rate (not 2*rate), strict contact for bonding, max_secretions = n sheds n+1, "
        "secretor +/-25 % noise.")


def box(ax, x, y, w, h, fc, ec, lw=1.0, r=0.012):
    ax.add_patch(FancyBboxPatch((x, y), w, h, boxstyle=f"round,pad=0,rounding_size={r}",
                                fc=fc, ec=ec, lw=lw))


def main():
    fig = plt.figure(figsize=(16, 15.0))
    ax = fig.add_axes([0, 0, 1, 1])
    ax.set_xlim(0, 1)
    ax.set_ylim(0, 1)
    ax.axis("off")

    ax.text(0.5, 0.975, "viva-simbiotics: what the Rust port adds to Java Simbiotics, and what it corrects",
            ha="center", va="top", fontsize=17, weight="bold")

    # centre: Java core
    box(ax, 0.405, 0.44, 0.19, 0.17, "#f0f0f0", "black", lw=1.6)
    ax.text(0.5, 0.585, "Java Simbiotics core\n(ported to Rust)", ha="center", va="top", fontsize=12, weight="bold")
    ax.text(0.5, 0.535, "collisions, friction, gravity,\nBrownian, Stokes, spine bonds,\n"
            "cell_adhesion, EPS particles,\ngrowth/division, chemistry",
            ha="center", va="top", fontsize=9.5, linespacing=1.35)

    # left column: new modules
    ax.text(0.205, 0.925, "NEW MODULES (port extensions, not in Java)", ha="center", fontsize=13,
            weight="bold", color="#08306b")
    y = 0.905
    row_h = 0.0190
    for title, col, items in NEW:
        h = 0.026 + sum(row_h * (1 + d.count("\n") * 0.6) for _, d in items) + 0.004
        y0 = y - h
        box(ax, 0.015, y0, 0.375, h, col + "18", col, lw=1.3)
        ax.text(0.025, y - 0.007, title, va="top", fontsize=10.5, weight="bold", color=col)
        yy = y - 0.031
        for name, desc in items:
            ax.text(0.03, yy, name, va="top", fontsize=9.2, family="DejaVu Sans Mono", weight="bold")
            ax.text(0.185, yy, desc, va="top", fontsize=8.6, linespacing=1.15)
            yy -= row_h * (1 + desc.count("\n") * 0.6)
        y = y0 - 0.010
    ax.annotate("", xy=(0.405, 0.525), xytext=(0.39, 0.525),
                arrowprops=dict(arrowstyle="-|>", lw=2, color="#08306b"))

    # right column: corrections
    ax.text(0.795, 0.925, "CORRECTIONS TO THE ENGINE", ha="center", fontsize=13,
            weight="bold", color="#67000d")
    y = 0.905
    h = 0.0590
    for i, (name, desc, where) in enumerate(FIX, 1):
        box(ax, 0.61, y - h, 0.375, h - 0.008, "#fee0d2", "#a50f15", lw=1.1)
        ax.text(0.62, y - 0.009, f"{i}. {name}", va="top", fontsize=10, weight="bold", color="#67000d")
        ax.text(0.975, y - 0.009, where, va="top", ha="right", fontsize=9, color="#a50f15",
                bbox=dict(boxstyle="round,pad=0.2", fc="white", ec="#a50f15", lw=0.8))
        ax.text(0.635, y - 0.031, desc, va="top", fontsize=8.8, linespacing=1.2)
        y -= h
    ax.annotate("", xy=(0.595, 0.525), xytext=(0.61, 0.525),
                arrowprops=dict(arrowstyle="-|>", lw=2, color="#a50f15"))

    # new module group placed under the corrections (space)
    col = "#737373"
    top = y - 0.012
    box(ax, 0.61, top - 0.095, 0.375, 0.095, col + "18", col, lw=1.3)
    ax.text(0.62, top - 0.007, "New: safety and convenience", va="top", fontsize=10.5, weight="bold", color=col)
    yy = top - 0.035
    for name, desc in SAFETY:
        ax.text(0.625, yy, name, va="top", fontsize=9.2, family="DejaVu Sans Mono", weight="bold")
        ax.text(0.79, yy, desc, va="top", fontsize=8.6)
        yy -= row_h

    # footer
    box(ax, 0.015, 0.012, 0.97, 0.058, "#ffffe5", "#cc8800", lw=1.0)
    ax.text(0.025, 0.06, KEPT, va="top", fontsize=9.2, linespacing=1.4)
    ax.text(0.5, 0.43, "Tags: the validation case or Rust test that found it\n(Validation/README.md)", ha="center",
            va="top", fontsize=8.5, color="#555555", style="italic")

    for ext in ("svg", "png"):
        fig.savefig(HERE / f"simbiotics_port_changes.{ext}", dpi=150)
    print("wrote", HERE / "simbiotics_port_changes.svg")


if __name__ == "__main__":
    main()
