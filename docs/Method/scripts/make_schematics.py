"""Write the paper's schematics as Inkscape SVG files (figures/schematic_*.svg).

Each file is plain SVG with Inkscape layers (`inkscape:groupmode="layer"`) and
real <text>, so it opens and edits in Inkscape. PDFs for LaTeX are exported
from the SVGs:

    inkscape figures/schematic_X.svg --export-type=pdf      # with Inkscape
    python scripts/make_schematics.py                        # writes SVG, and PDF/PNG via cairosvg
"""
import pathlib

OUT = pathlib.Path(__file__).resolve().parents[1] / "figures"
OUT.mkdir(exist_ok=True)

INK, INK2, EDGE = "#0b0b0b", "#52514e", "#8a8984"
BLUE, BLUE_T = "#2a78d6", "#e3eefb"      # Rust engine
ORANGE, ORANGE_T = "#eb6834", "#fdebe3"  # Python / Vivarium
AQUA, AQUA_T = "#1baf7a", "#ddf4ec"      # physics accents
GREY_T = "#f2f1ee"
FONT = "DejaVu Sans, Arial, sans-serif"


class Svg:
    def __init__(self, w, h, title):
        self.w, self.h, self.title = w, h, title
        self.layers = {}

    def add(self, layer, s):
        self.layers.setdefault(layer, []).append(s)

    def text(self, layer, x, y, s, size=11, weight="normal", anchor="start", fill=INK, style=""):
        s = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
        self.add(layer, f'<text x="{x}" y="{y}" font-family="{FONT}" font-size="{size}" '
                        f'font-weight="{weight}" text-anchor="{anchor}" fill="{fill}" {style}>{s}</text>')

    def box(self, layer, x, y, w, h, fill="none", stroke=EDGE, sw=1.2, rx=6, dash=None):
        d = f' stroke-dasharray="{dash}"' if dash else ""
        self.add(layer, f'<rect x="{x}" y="{y}" width="{w}" height="{h}" rx="{rx}" fill="{fill}" '
                        f'stroke="{stroke}" stroke-width="{sw}"{d}/>')

    def line(self, layer, x1, y1, x2, y2, stroke=EDGE, sw=1.2, arrow=True, dash=None, both=False):
        d = f' stroke-dasharray="{dash}"' if dash else ""
        m = ' marker-end="url(#arrow)"' if arrow else ""
        m += ' marker-start="url(#arrow)"' if both else ""
        self.add(layer, f'<line x1="{x1}" y1="{y1}" x2="{x2}" y2="{y2}" stroke="{stroke}" stroke-width="{sw}"{d}{m}/>')

    def path(self, layer, d, stroke=EDGE, sw=1.2, fill="none", arrow=False, dash=None):
        a = ' marker-end="url(#arrow)"' if arrow else ""
        ds = f' stroke-dasharray="{dash}"' if dash else ""
        self.add(layer, f'<path d="{d}" stroke="{stroke}" stroke-width="{sw}" fill="{fill}"{a}{ds}/>')

    def circle(self, layer, cx, cy, r, fill="none", stroke=INK, sw=1.2, dash=None, opacity=1):
        d = f' stroke-dasharray="{dash}"' if dash else ""
        self.add(layer, f'<circle cx="{cx}" cy="{cy}" r="{r}" fill="{fill}" stroke="{stroke}" '
                        f'stroke-width="{sw}" fill-opacity="{opacity}"{d}/>')

    def save(self, name):
        parts = [
            '<?xml version="1.0" encoding="UTF-8" standalone="no"?>',
            f'<svg xmlns="http://www.w3.org/2000/svg" xmlns:svg="http://www.w3.org/2000/svg" '
            f'xmlns:inkscape="http://www.inkscape.org/namespaces/inkscape" '
            f'xmlns:sodipodi="http://sodipodi.sourceforge.net/DTD/sodipodi-0.dtd" '
            f'width="{self.w}" height="{self.h}" viewBox="0 0 {self.w} {self.h}" version="1.1">',
            f"<title>{self.title}</title>",
            f'<sodipodi:namedview pagecolor="#ffffff" inkscape:document-units="px"/>',
            '<defs><marker id="arrow" viewBox="0 0 10 10" refX="9" refY="5" markerWidth="7" markerHeight="7" '
            f'orient="auto-start-reverse"><path d="M0 0L10 5L0 10z" fill="{EDGE}"/></marker></defs>',
            f'<rect width="{self.w}" height="{self.h}" fill="#ffffff"/>',
        ]
        order = sorted(self.layers.items(), key=lambda kv: kv[0] == "text")
        for i, (label, items) in enumerate(order):
            parts.append(f'<g inkscape:groupmode="layer" id="layer{i}" inkscape:label="{label}">')
            parts += items
            parts.append("</g>")
        parts.append("</svg>")
        p = OUT / f"{name}.svg"
        p.write_text("\n".join(parts))
        try:
            import cairosvg
            cairosvg.svg2pdf(url=str(p), write_to=str(OUT / f"{name}.pdf"))
            cairosvg.svg2png(url=str(p), write_to=str(OUT / f"{name}.png"), scale=2)
        except ImportError:
            print("cairosvg not installed: export the PDF from Inkscape")
        print("wrote", p)


def architecture():
    s = Svg(740, 360, "Software architecture")
    L = "containers"
    s.text("text", 20, 26, "Vivarium (Python, process-bigraph)", 13, "bold", fill=ORANGE)
    s.box(L, 15, 38, 250, 300, ORANGE_T, ORANGE, 1.5, 10)
    s.text("text", 300, 26, "pyo3 bindings", 13, "bold", fill=INK2)
    s.box(L, 290, 38, 120, 300, GREY_T, EDGE, 1.2, 10)
    s.text("text", 440, 26, "simbiotics-core (Rust)", 13, "bold", fill=BLUE)
    s.box(L, 435, 38, 290, 300, BLUE_T, BLUE, 1.5, 10)

    B = "boxes"
    s.box(B, 30, 55, 220, 50, "#ffffff", ORANGE)
    s.text("text", 140, 76, "Composite (YAML or dict)", 11, "bold", "middle")
    s.text("text", 140, 93, "state tree: processes + stores", 9.5, anchor="middle", fill=INK2)
    s.box(B, 30, 130, 100, 70, "#ffffff", ORANGE)
    s.text("text", 80, 152, "your process", 10, "bold", "middle")
    s.text("text", 80, 168, "controller,", 9, anchor="middle", fill=INK2)
    s.text("text", 80, 181, "nutrients, GRN...", 9, anchor="middle", fill=INK2)
    s.box(B, 150, 130, 100, 70, "#ffffff", ORANGE, 2)
    s.text("text", 200, 152, "Simbiotics", 10, "bold", "middle")
    s.text("text", 200, 166, "Process", 10, "bold", "middle")
    s.text("text", 200, 183, "update(state, dt)", 8.5, anchor="middle", fill=INK2)
    s.box(B, 30, 230, 220, 92, "#ffffff", ORANGE)
    s.text("text", 140, 250, "Stores (shared state)", 11, "bold", "middle")
    for i, t in enumerate(["inputs: force_parameters, constants,", "growth_rates, death_rates",
                           "outputs: time, population, bonds,", "chemicals, agent positions ..."]):
        s.text("text", 140, 268 + 14 * i, t, 9, anchor="middle", fill=INK2)
    A = "arrows"
    s.line(A, 80, 200, 80, 228, both=True)
    s.line(A, 200, 200, 200, 228, both=True)
    s.text("text", 92, 218, "ports", 8.5, fill=INK2)

    s.box(B, 300, 120, 100, 92, "#ffffff", EDGE)
    s.text("text", 350, 142, "World", 11, "bold", "middle")
    for i, t in enumerate(["from_json", "run_until(t)", "positions()", "set_growth_rate"]):
        s.text("text", 350, 160 + 13 * i, t, 8.5, anchor="middle", fill=INK2, style='font-style="italic"')
    s.line(A, 250, 160, 298, 160)
    s.line(A, 298, 182, 252, 182)
    s.text("text", 274, 152, "call", 8, anchor="middle", fill=INK2)
    s.text("text", 274, 196, "read", 8, anchor="middle", fill=INK2)
    s.line(A, 400, 166, 446, 166, both=True)

    items = [
        ("Agents", "cells: species, behaviours,", "states, links, chemistry"),
        ("Nodes", "spheres: x, v, m, r", "(a rod = 2 nodes)"),
        ("Bonds", "springs: spine, cell-cell,", "cell-surface, EPS"),
        ("Forces", "single-body + pair list", "(Brownian ... species_pairs)"),
        ("Field", "chemicals on a voxel grid", "(explicit diffusion)"),
        ("Devices / exporters", "measurements, CSV output", "schedules, triggers"),
    ]
    for k, (h, a, b) in enumerate(items):
        col, row = k % 2, k // 2
        x, y = 448 + col * 138, 55 + row * 92
        s.box(B, x, y, 128, 78, "#ffffff", BLUE)
        s.text("text", x + 64, y + 22, h, 11, "bold", "middle")
        s.text("text", x + 64, y + 42, a, 8.5, anchor="middle", fill=INK2)
        s.text("text", x + 64, y + 56, b, 8.5, anchor="middle", fill=INK2)
    s.save("schematic_architecture")


def step():
    s = Svg(740, 492, "One time step")
    B, T, A = "boxes", "text", "arrows"
    x, w = 150, 440
    steps = [
        ("0  Neighbour list", ["rebuild the hash-grid Verlet list only if a node moved more than skin/2"], GREY_T, EDGE),
        ("1  Biology  (run, then apply)", ["run: every behaviour of every cell reads the frozen world and appends effects",
                                            "   (grow, divide, die, bind, secrete, set state, ...) to a buffer",
                                            "apply: commit effects in order; update states; apply links"], ORANGE_T, ORANGE),
        ("2  Chemistry", ["degradation, then explicit finite-volume diffusion into a 'future' field"], AQUA_T, AQUA),
        ("3  Physics", ["update bonds (extension, orientation; break if overstretched)",
                        "force on every node: single-body forces + pair forces over the neighbour list",
                        "rod (capsule) contacts; integrate x' = x + dt v + dt^2 F/m, v' = (x' - x)/dt",
                        "boundaries: clamp / wrap / remove; surface events"], BLUE_T, BLUE),
        ("4  Commit", ["commit intracellular and extracellular chemistry; t <- t + dt"], GREY_T, EDGE),
        ("5  World step", ["scheduled actions, chemical sources and sinks, devices, exporters, schedules"], GREY_T, EDGE),
    ]
    y = 20
    for k, (title, lines, fill, stroke) in enumerate(steps):
        h = 34 + 15 * len(lines)
        s.box(B, x, y, w, h, fill, stroke, 1.4, 8)
        s.text(T, x + 14, y + 22, title, 12, "bold")
        for i, ln in enumerate(lines):
            s.text(T, x + 14, y + 40 + 15 * i, ln, 9.5, fill=INK2)
        if k < len(steps) - 1:
            s.line(A, x + w / 2, y + h, x + w / 2, y + h + 18)
        steps[k] = (y, h)
        y += h + 18
    # loop back arrow
    s.path(A, f"M {x} {steps[-1][0] + steps[-1][1] / 2} H {x - 40} V {steps[0][0] + 17} H {x - 2}", arrow=True)
    s.text(T, x - 48, (steps[0][0] + steps[-1][0]) / 2 + 20, "next step", 9.5, anchor="end", fill=INK2,
           style=f'transform="rotate(-90 {x - 48} {(steps[0][0] + steps[-1][0]) / 2 + 20})"')
    # side notes
    nx = x + w + 18
    notes = [(steps[1], ["deterministic: one RNG", "stream per (seed, step,", "cell id)"]),
             (steps[3], ["parallel over nodes;", "pair forces summed from", "both ends (antisymmetric)"])]
    for (yy, hh), lines in notes:
        for i, ln in enumerate(lines):
            s.text(T, nx, yy + 22 + 14 * i, ln, 9, fill=INK2)
    s.text(T, x - 135, 40, "run_until(t)", 10, "bold", fill=INK2)
    s.text(T, x - 135, 54, "repeats this", 9, fill=INK2)
    s.text(T, x - 135, 67, "until time >= t", 9, fill=INK2)
    s.save("schematic_step")


def bodies_and_forces():
    s = Svg(740, 470, "Bodies and forces")
    T, G, A = "text", "geometry", "arrows"

    def label(px, py, letter, title):
        s.text(T, px, py, f"({letter}) {title}", 11.5, "bold")

    # (a) sphere and rod
    label(15, 22, "a", "Bodies")
    s.circle(G, 50, 90, 26, BLUE_T, BLUE, 1.5)
    s.circle(G, 50, 90, 2.5, INK, INK)
    s.line(A, 50, 90, 76, 90, INK2, 1, arrow=False)
    s.text(T, 63, 85, "r", 10, anchor="middle")
    s.text(T, 50, 135, "sphere: 1 node", 9.5, anchor="middle", fill=INK2)
    s.text(T, 50, 148, "x, v, m, r", 9.5, anchor="middle", fill=INK2)
    cx0, cx1, cy, r = 140, 212, 90, 20
    s.path(G, f"M {cx0} {cy - r} H {cx1} A {r} {r} 0 0 1 {cx1} {cy + r} H {cx0} A {r} {r} 0 0 1 {cx0} {cy - r} Z",
           BLUE, 1.5, BLUE_T)
    s.circle(G, cx0, cy, r, "none", BLUE, 0.8, "3 2")
    s.circle(G, cx1, cy, r, "none", BLUE, 0.8, "3 2")
    s.circle(G, cx0, cy, 2.5, INK, INK)
    s.circle(G, cx1, cy, 2.5, INK, INK)
    s.path(G, f"M {cx0} {cy} l 6 -6 l 6 12 l 6 -12 l 6 12 l 6 -12 l 6 12 l 6 -12 l 6 12 l 6 -12 l 6 12 l 6 -6 H {cx1}", ORANGE, 1.3)
    s.text(T, (cx0 + cx1) / 2, 135, "rod: 2 end nodes", 9.5, anchor="middle", fill=INK2)
    s.text(T, (cx0 + cx1) / 2, 148, "+ spine spring (L, k_int)", 9.5, anchor="middle", fill=INK2)

    # (b) collision
    label(265, 22, "b", "Contact")
    s.circle(G, 320, 90, 28, BLUE_T, BLUE, 1.5, opacity=0.8)
    s.circle(G, 365, 90, 28, ORANGE_T, ORANGE, 1.5, opacity=0.8)
    s.line(A, 320, 90, 286, 90, INK, 1.4)
    s.line(A, 365, 90, 400, 90, INK, 1.4)
    s.path(G, "M 337 62 V 56 M 348 62 V 56 M 337 59 H 348", INK2, 1)
    s.text(T, 342.5, 51, "overlap d", 9, anchor="middle", fill=INK2)
    s.text(T, 342, 135, "F = k_c d along the line", 9.5, anchor="middle", fill=INK2)
    s.text(T, 342, 148, "of centres; |F| >= r_min dt", 9.5, anchor="middle", fill=INK2)

    # (c) bond spring
    label(500, 22, "c", "Bond (spring)")
    s.circle(G, 540, 90, 22, BLUE_T, BLUE, 1.5)
    s.circle(G, 660, 90, 22, BLUE_T, BLUE, 1.5)
    s.path(G, "M 562 90 l 8 0 l 6 -8 l 8 16 l 8 -16 l 8 16 l 8 -16 l 8 16 l 8 -8 H 638", ORANGE, 1.4)
    s.path(G, "M 540 122 V 128 M 660 122 V 128 M 540 125 H 660", INK2, 1)
    s.text(T, 600, 140, "distance l", 9, anchor="middle", fill=INK2)
    s.text(T, 600, 158, "F = k (l - l0(1+offset)); breaks", 9.5, anchor="middle", fill=INK2)
    s.text(T, 600, 171, "if stretched > extension x rest", 9.5, anchor="middle", fill=INK2)

    # (d) walls
    label(15, 215, "d", "Walls")
    s.add(G, f'<rect x="20" y="235" width="14" height="150" fill="{GREY_T}" stroke="{EDGE}"/>')
    s.add(G, f'<rect x="34" y="235" width="40" height="150" fill="{AQUA_T}" fill-opacity="0.8" stroke="none"/>')
    s.line(G, 74, 235, 74, 385, AQUA, 1, arrow=False, dash="4 3")
    s.text(T, 54, 400, "range", 9, anchor="middle", fill=INK2)
    s.circle(G, 98, 290, 16, BLUE_T, BLUE, 1.4)
    s.line(A, 98, 290, 140, 290, INK, 1.3)
    s.text(T, 150, 294, "soft push (wall_repulsion)", 9.5, fill=INK2)
    s.circle(G, 51, 345, 16, BLUE_T, BLUE, 1.4)
    s.path(A, "M 112 318 L 72 336", INK, 1.3, arrow=True)
    s.path(A, "M 72 354 L 112 372", INK, 1.3, arrow=True)
    s.text(T, 122, 340, "solid: clamp at the wall,", 9.5, fill=INK2)
    s.text(T, 122, 353, "v_normal -> -e v_normal", 9.5, fill=INK2)
    s.text(T, 122, 372, "(also periodic, open, remove)", 9, fill=INK2)

    # (e) species pairs
    label(265, 215, "e", "species_pairs (extension)")
    s.circle(G, 310, 280, 18, BLUE_T, BLUE, 1.4)
    s.circle(G, 375, 280, 18, BLUE_T, BLUE, 1.4)
    s.line(A, 328, 280, 342, 280, INK, 1.3)
    s.line(A, 357, 280, 344, 280, INK, 1.3)
    s.text(T, 342, 315, "same species: attract", 9.5, anchor="middle", fill=INK2)
    s.circle(G, 310, 350, 18, BLUE_T, BLUE, 1.4)
    s.circle(G, 375, 350, 18, ORANGE_T, ORANGE, 1.4)
    s.line(A, 316, 350, 300, 350, INK, 1.3)
    s.line(A, 369, 350, 385, 350, INK, 1.3)
    s.text(T, 342, 385, "different: repel", 9.5, anchor="middle", fill=INK2)
    s.text(T, 342, 404, "F = s (1 - gap/range), 0 < gap < range", 9.5, anchor="middle", fill=INK2)

    # (f) adhesion + cell cycle
    label(500, 215, "f", "Life cycle and binding")
    s.circle(G, 525, 270, 14, BLUE_T, BLUE, 1.4)
    s.line(A, 541, 270, 566, 270)
    s.circle(G, 588, 270, 19.8, BLUE_T, BLUE, 1.4)
    s.line(A, 610, 270, 632, 270)
    s.circle(G, 650, 262, 14, BLUE_T, BLUE, 1.4)
    s.circle(G, 668, 280, 14, BLUE_T, BLUE, 1.4)
    s.text(T, 525, 300, "birth V_b", 8.5, anchor="middle", fill=INK2)
    s.text(T, 585, 305, "grows: G dt", 8.5, anchor="middle", fill=INK2)
    s.text(T, 666, 310, "divides at 2 V_b", 8.5, anchor="middle", fill=INK2)
    s.circle(G, 700, 262, 10, "#ffffff", EDGE, 1, "3 2")
    s.text(T, 700, 247, "dies: r dt", 8.5, anchor="middle", fill=INK2)
    s.add(G, f'<rect x="505" y="372" width="200" height="10" fill="{AQUA_T}" stroke="{AQUA}"/>')
    s.circle(G, 560, 358, 14, BLUE_T, BLUE, 1.4)
    s.path(G, "M 560 372 V 382", ORANGE, 2)
    s.circle(G, 640, 340, 14, BLUE_T, BLUE, 1.4)
    s.path(A, "M 640 356 V 368", INK2, 1, arrow=True, dash="3 2")
    s.text(T, 605, 400, "touching a sticky face: binds with P dt", 9, anchor="middle", fill=INK2)
    s.save("schematic_bodies_forces")


def neighbours():
    s = Svg(740, 360, "Neighbour search")
    T, G = "text", "geometry"
    ox, oy, c = 20, 20, 76
    for i in range(4):
        for j in range(4):
            fill = "#ffffff"
            if 0 <= i <= 2 and 0 <= j <= 2:
                fill = GREY_T
            s.add(G, f'<rect x="{ox + i * c}" y="{oy + j * c}" width="{c}" height="{c}" fill="{fill}" stroke="#d8d7d2"/>')
    cx, cy = ox + 1.5 * c, oy + 1.5 * c
    s.circle(G, cx, cy, 52, "none", BLUE, 1.5)
    s.circle(G, cx, cy, 52 + 22, "none", BLUE, 1.2, "5 3")
    s.circle(G, cx, cy, 6, BLUE, BLUE)
    pts = [(cx + 30, cy - 20, True), (cx - 35, cy + 25, True), (cx + 62, cy + 10, "skin"),
           (cx - 20, cy - 66, "skin"), (cx + 105, cy - 55, False), (cx - 95, cy + 100, False), (cx + 140, cy + 120, False)]
    for x, y, kind in pts:
        col = ORANGE if kind is True else (AQUA if kind == "skin" else "#bdbcb6")
        s.circle(G, x, y, 5, col, col)
    s.line(G, cx, cy, cx + 52, cy, INK2, 1, arrow=False)
    s.text(T, cx + 26, cy + 14, "cutoff", 9, anchor="middle", fill=INK2)
    tx = 345
    s.text(T, ox + 1.5 * c, oy + 4 * c + 20, "bin edge = cutoff + skin", 9, anchor="middle", fill=INK2)
    s.text(T, tx, 40, "Verlet list on a hash grid", 13, "bold")
    lines = [
        "Hash-grid cells are cutoff + skin wide; only the 27 cells",
        "around a node (grey, 9 shown in 2D) are searched.",
        "",
        "cutoff = largest reach of any pair force (contact,",
        "species_pairs range, rod length + diameter, ...)",
        "The list keeps every node within cutoff + skin (dashed):",
        "orange = in range now, aqua = in the skin, grey = ignored.",
        "",
        "Pair forces use the list for many steps; it is rebuilt only",
        "when some node has moved more than skin/2 since the last",
        "build, so no pair can come within cutoff unseen.",
        "Skin: 1 um, or adapted to the spacing of a suspension",
        "(PORT_NEIGHBOUR_SKIN, results do not depend on it).",
    ]
    for i, ln in enumerate(lines):
        s.text(T, tx, 66 + 16 * i, ln, 10, fill=INK2)
    s.save("schematic_neighbours")


def vivarium_loop():
    s = Svg(740, 230, "Coupling to Vivarium")
    T, B, A = "text", "boxes", "arrows"
    s.box(B, 20, 70, 170, 80, ORANGE_T, ORANGE, 1.5)
    s.text(T, 105, 98, "Controller process", 11, "bold", "middle")
    s.text(T, 105, 116, "reads mean_speed", 9.5, anchor="middle", fill=INK2)
    s.text(T, 105, 130, "writes force_parameters", 9.5, anchor="middle", fill=INK2)
    s.box(B, 285, 40, 170, 140, GREY_T, EDGE, 1.2)
    s.text(T, 370, 62, "Stores", 11, "bold", "middle")
    for i, t in enumerate(["force_parameters", "growth_rates", "death_rates", "mean_speed", "population, bonds ..."]):
        s.box(B, 300, 72 + 21 * i, 140, 17, "#ffffff", EDGE, 0.8, 3)
        s.text(T, 370, 84 + 21 * i, t, 9, anchor="middle", fill=INK2)
    s.box(B, 550, 70, 170, 80, BLUE_T, BLUE, 1.5)
    s.text(T, 635, 98, "SimbioticsProcess", 11, "bold", "middle")
    s.text(T, 635, 116, "applies inputs, then", 9.5, anchor="middle", fill=INK2)
    s.text(T, 635, 130, "World.run_until(t + dt_V)", 9.5, anchor="middle", fill=INK2)
    s.line(A, 190, 95, 298, 82)
    s.line(A, 298, 166, 190, 128)
    s.line(A, 442, 82, 548, 95)
    s.line(A, 548, 128, 442, 166)
    s.text(T, 244, 76, "write", 9, anchor="middle", fill=INK2)
    s.text(T, 244, 164, "read", 9, anchor="middle", fill=INK2)
    s.text(T, 496, 76, "read inputs", 9, anchor="middle", fill=INK2)
    s.text(T, 496, 164, "write outputs", 9, anchor="middle", fill=INK2)
    s.text(T, 370, 210, "Each process updates on its own interval dt_V (simulated seconds); inside one update the engine takes dt_V/dt steps.",
           9.5, anchor="middle", fill=INK2)
    s.save("schematic_vivarium")


if __name__ == "__main__":
    architecture()
    step()
    bodies_and_forces()
    neighbours()
    vivarium_loop()
