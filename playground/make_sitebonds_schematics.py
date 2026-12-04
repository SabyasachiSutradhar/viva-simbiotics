#!/usr/bin/env python3
"""Schematics of biofilm_bacillus_SiteBonds_vivarium.py (the process-bigraph composite).

Writes six editable SVGs (and PNGs, if rsvg-convert is installed) to
playground/sitebonds_ridges_vivarium/figures/:

    schematic_1_composite_wiring     processes, ports, stores and wires
    schematic_2_one_interval         what happens in one 20 s Composite.run
    schematic_3_simbiotics_update    inside SimbioticsProcess.update
    schematic_4_biology_step         inside PlateNutrientEPS.update
    schematic_5_update_semantics     what each port's update does to its store
    schematic_6_analysis_pipeline    stores -> frames -> height maps -> movies

Every figure is plain SVG: named <g id=...> groups, real text, and one
<style> block per file for colours and fonts.

    .venv/bin/python playground/make_sitebonds_schematics.py
"""
from __future__ import annotations

import pathlib
import shutil
import subprocess

OUT = pathlib.Path(__file__).resolve().parent / "sitebonds_ridges_vivarium" / "figures"

FS = 20        # body text
FS_S = 17      # small text
FS_T = 28      # figure title
FS_H = 22      # box headings

# --------------------------------------------------------------------------
# text width (Helvetica AFM, per 1000 em), for sizing boxes
# --------------------------------------------------------------------------
AFM = {' ': 278, '!': 278, '(': 333, ')': 333, ',': 278, '-': 333, '.': 278, '/': 278,
       ':': 278, ';': 278, '_': 556, '[': 278, ']': 278, '{': 334, '}': 334, '=': 584,
       '+': 584, '<': 584, '>': 584, '*': 389, "'": 191, '"': 355, '|': 260,
       '→': 1000, '←': 1000, '–': 556, '−': 584, '·': 278, '×': 584, '≥': 549, '≤': 549,
       'Σ': 600, 'μ': 556, 'Δ': 612, 'µ': 556, '≈': 549}
for c in '0123456789':
    AFM[c] = 556
AFM.update(dict(zip('ABCDEFGHIJKLMNOPQRSTUVWXYZ',
    [667, 667, 722, 722, 667, 611, 778, 722, 278, 500, 667, 556, 833, 722, 778, 667, 778,
     722, 667, 611, 722, 667, 944, 667, 667, 611])))
AFM.update(dict(zip('abcdefghijklmnopqrstuvwxyz',
    [556, 556, 500, 556, 556, 278, 556, 556, 222, 222, 500, 222, 833, 556, 556, 556, 556,
     333, 500, 278, 556, 500, 722, 500, 500, 500])))


def tw(s, size=FS, bold=False, mono=False):
    if mono:
        return len(s) * 0.6 * size
    return sum(AFM.get(c, 556) for c in s) * size / 1000 * (1.07 if bold else 1.0)


def esc(s):
    return s.replace('&', '&amp;').replace('<', '&lt;').replace('>', '&gt;')


STYLE = f"""
      text        {{ font-family: Helvetica, Arial, sans-serif; font-size: {FS}px; fill: #1a1a1a; }}
      .t          {{ font-size: {FS_T}px; font-weight: 700; }}
      .h          {{ font-size: {FS_H}px; font-weight: 700; }}
      .b          {{ font-weight: 700; }}
      .i          {{ font-style: italic; }}
      .s          {{ font-size: {FS_S}px; }}
      .m          {{ font-family: Menlo, Consolas, monospace; }}
      .mid        {{ text-anchor: middle; }}
      .end        {{ text-anchor: end; }}
      .muted      {{ fill: #555; }}
      .blue       {{ fill: #1f5fa8; }}
      .orange     {{ fill: #b9561a; }}
      .green      {{ fill: #2e7d4f; }}
      .proc       {{ fill: #ffffff; stroke: #333; stroke-width: 2; }}
      .step       {{ fill: #ffffff; stroke: #333; stroke-width: 2; stroke-dasharray: 9 5; }}
      .store      {{ fill: #fffdf3; stroke: #8a7a3a; stroke-width: 1.6; }}
      .box        {{ fill: #f4f6f9; stroke: #9aa7b8; stroke-width: 1.4; }}
      .box-blue   {{ fill: #eaf2fc; stroke: #2f7fd1; stroke-width: 1.6; }}
      .box-orange {{ fill: #fdf1e6; stroke: #e07b28; stroke-width: 1.6; }}
      .box-green  {{ fill: #ecf6ef; stroke: #3f9a63; stroke-width: 1.6; }}
      .box-grey   {{ fill: #f2f2f2; stroke: #aaa; stroke-width: 1.4; }}
      .note       {{ fill: #fffbe6; stroke: #d8c66a; stroke-width: 1.2; }}
      .lane       {{ fill: #fafafa; stroke: #ddd; stroke-width: 1; }}
      .edge       {{ fill: none; stroke: #444; stroke-width: 1.8; }}
      .place      {{ fill: none; stroke: #666; stroke-width: 1.6; }}
      .wire-in    {{ fill: none; stroke: #e07b28; stroke-width: 2.4; stroke-dasharray: 8 4; }}
      .wire-out   {{ fill: none; stroke: #2f7fd1; stroke-width: 2.4; stroke-dasharray: 8 4; }}
      .wire-read  {{ fill: none; stroke: #888; stroke-width: 1.8; stroke-dasharray: 3 4; }}
      .port       {{ stroke: #fff; stroke-width: 2; }}
      .port-in    {{ fill: #e07b28; }}
      .port-out   {{ fill: #2f7fd1; }}
"""

MARKERS = """
    <marker id="arr" viewBox="0 0 10 10" refX="9" refY="5" markerWidth="8" markerHeight="8" orient="auto-start-reverse">
      <path d="M0,0 L10,5 L0,10 z" fill="#444"/></marker>
    <marker id="arrBlue" viewBox="0 0 10 10" refX="9" refY="5" markerWidth="7" markerHeight="7" orient="auto-start-reverse">
      <path d="M0,0 L10,5 L0,10 z" fill="#2f7fd1"/></marker>
    <marker id="arrOrange" viewBox="0 0 10 10" refX="9" refY="5" markerWidth="7" markerHeight="7" orient="auto-start-reverse">
      <path d="M0,0 L10,5 L0,10 z" fill="#e07b28"/></marker>
    <marker id="arrGrey" viewBox="0 0 10 10" refX="9" refY="5" markerWidth="7" markerHeight="7" orient="auto-start-reverse">
      <path d="M0,0 L10,5 L0,10 z" fill="#888"/></marker>
"""


class SVG:
    def __init__(self, w, h, title, subtitle=""):
        self.w, self.h = w, h
        self.parts = []
        self.add(f'<rect id="background" width="{w}" height="{h}" fill="#ffffff"/>')
        self.text(40, 52, title, "t")
        if subtitle:
            self.text(40, 84, subtitle, "i muted")

    def add(self, s):
        self.parts.append(s)

    def group(self, gid):
        self.add(f'<g id="{gid}">')

    def end(self):
        self.add('</g>')

    def text(self, x, y, s, cls="", raw=False):
        c = f' class="{cls}"' if cls else ""
        self.add(f'<text x="{x:.1f}" y="{y:.1f}"{c}>{s if raw else esc(s)}</text>')

    def lines(self, x, y, lines, cls="", lh=None, raw=False):
        lh = lh or (FS_S + 7 if "s" in cls.split() else FS + 8)
        for k, s in enumerate(lines):
            self.text(x, y + k * lh, s, cls, raw)
        return y + len(lines) * lh

    def rect(self, x, y, w, h, cls, rx=0):
        self.add(f'<rect x="{x:.1f}" y="{y:.1f}" width="{w:.1f}" height="{h:.1f}" rx="{rx}" class="{cls}"/>')

    def ellipse(self, cx, cy, rx, ry, cls="store"):
        self.add(f'<ellipse cx="{cx:.1f}" cy="{cy:.1f}" rx="{rx:.1f}" ry="{ry:.1f}" class="{cls}"/>')

    def circle(self, cx, cy, r, cls):
        self.add(f'<circle cx="{cx:.1f}" cy="{cy:.1f}" r="{r}" class="{cls}"/>')

    def line(self, x1, y1, x2, y2, cls="edge", marker="arr", start=False):
        m = f' marker-end="url(#{marker})"' if marker else ""
        if start and marker:
            m += f' marker-start="url(#{marker})"'
        self.add(f'<line x1="{x1:.1f}" y1="{y1:.1f}" x2="{x2:.1f}" y2="{y2:.1f}" class="{cls}"{m}/>')

    def path(self, d, cls="edge", marker="arr"):
        m = f' marker-end="url(#{marker})"' if marker else ""
        self.add(f'<path d="{d}" class="{cls}"{m}/>')

    def textbox(self, x, y, w, head, body, cls="box", head_cls="h", body_cls="", pad=16,
                rx=10, lh=None, raw=False):
        """A box with a heading and body lines; returns its height."""
        lh = lh or (FS_S + 7 if "s" in body_cls.split() else FS + 8)
        h = pad + (FS_H + 10 if head else 0) + len(body) * lh + pad - 6
        self.rect(x, y, w, h, cls, rx)
        yy = y + pad + FS_H - 4
        if head:
            self.text(x + pad, yy, head, head_cls)
            yy += FS_H + 10
        else:
            yy = y + pad + FS - 4
        self.lines(x + pad, yy, body, body_cls, lh, raw)
        return h

    def save(self, name):
        OUT.mkdir(parents=True, exist_ok=True)
        svg = (f'<?xml version="1.0" encoding="UTF-8"?>\n'
               f'<svg xmlns="http://www.w3.org/2000/svg" width="{self.w}" height="{self.h}" '
               f'viewBox="0 0 {self.w} {self.h}">\n  <defs>\n    <style>{STYLE}    </style>{MARKERS}  </defs>\n'
               + "\n".join("  " + p for p in self.parts) + "\n</svg>\n")
        f = OUT / f"{name}.svg"
        f.write_text(svg)
        if shutil.which("rsvg-convert"):
            subprocess.run(["rsvg-convert", "-w", str(self.w), str(f), "-o", str(f.with_suffix(".png"))],
                           check=True)
        print(f"figure -> {f}")


def sub(s):
    return f'<tspan baseline-shift="sub" font-size="{int(FS * 0.7)}">{s}</tspan>'


# ==========================================================================
# 1. composite wiring
# ==========================================================================
def fig_wiring():
    W, H = 1900, 1400
    g = SVG(W, H, "1. The composite: processes, ports, stores and wires",
            "biofilm_bacillus_SiteBonds_vivarium.py — the document built by colony_composite()")

    # --- bigraph tree (place edges) ---
    g.group("bigraph-tree")
    g.text(40, 140, "State tree (place edges)", "h")
    g.ellipse(250, 185, 60, 24); g.text(250, 192, "root", "b mid")
    nodes = [(90, 265, "simbiotics", "proc"), (250, 265, "stores", "store"), (410, 265, "biology", "step")]
    for x, y, name, cls in nodes:
        g.line(250, 209, x, y - 24, "place", None)
    for x, y, name, cls in nodes:
        if cls == "store":
            g.ellipse(x, y, 62, 24)
        else:
            g.rect(x - 68, y - 24, 136, 48, cls)
        g.text(x, y + 7, name, "mid")
    g.text(40, 330, "Processes and steps sit next to", "s muted")
    g.text(40, 354, "the store they are wired to.", "s muted")
    g.end()

    # --- legend ---
    g.group("legend")
    lx, ly = 1340, 120
    g.rect(lx, ly, 520, 250, "box-grey", 10)
    g.text(lx + 18, ly + 34, "Legend", "h")
    g.rect(lx + 20, ly + 52, 60, 30, "proc"); g.text(lx + 96, ly + 74, "Process (runs every interval)", "s")
    g.rect(lx + 20, ly + 92, 60, 30, "step"); g.text(lx + 96, ly + 114, "Step (runs after its inputs change)", "s")
    g.ellipse(lx + 50, ly + 150, 30, 15); g.text(lx + 96, ly + 156, "Store (a value in the state tree)", "s")
    g.circle(lx + 36, ly + 186, 7, "port port-out"); g.line(lx + 44, ly + 186, lx + 80, ly + 186, "wire-out", "arrBlue")
    g.text(lx + 96, ly + 192, "output port → store (writes)", "s")
    g.circle(lx + 36, ly + 222, 7, "port port-in"); g.line(lx + 80, ly + 222, lx + 44, ly + 222, "wire-in", "arrOrange")
    g.text(lx + 96, ly + 228, "store → input port (reads)", "s")
    g.end()

    # --- rows: one store per row, wires horizontal ---
    rows = [  # store, schema, simbiotics side ("in"/"out"/None), biology side
        ("cell_growth_rates", "overwrite[map[float]]", "in", "out"),
        ("cell_eps_levels", "overwrite[map[float]]", "in", "out"),
        ("time", "overwrite[float]", "out", "in"),
        ("agent_ids", "overwrite[list]", "out", "in"),
        ("agent_ends", "overwrite[list]", "out", "in"),
        ("agent_masses", "overwrite[list]", "out", "in"),
        ("population", "overwrite[float]", "out", None),
        ("bond_counts", "overwrite[map[float]]", "out", None),
        ("plate_level", "overwrite[float]", None, "out"),
        ("cell_eps", "overwrite[list]", None, "in-only-out"),
    ]
    y0, dy = 540, 72
    PX0, PX1 = 60, 470          # simbiotics box
    SX = 950                    # store centre
    BX0, BX1 = 1430, 1840       # biology box
    top, bot = y0 - 130, y0 + dy * (len(rows) - 1) + 50

    g.group("simbiotics-process")
    g.rect(PX0, top, PX1 - PX0, bot - top, "proc", 6)
    g.text(PX0 + 20, top + 36, "simbiotics", "h")
    g.text(PX0 + 20, top + 62, "SimbioticsProcess · Process · interval 20 s", "s muted")
    g.end()
    g.group("biology-step")
    g.rect(BX0, top, BX1 - BX0, bot - top, "step", 6)
    g.text(BX0 + 20, top + 36, "biology", "h")
    g.text(BX0 + 20, top + 62, "PlateNutrientEPS · Step", "s muted")
    g.end()

    g.group("stores")
    g.text(SX, top - 18, "stores/", "h mid")
    for k, (name, schema, sp, bp) in enumerate(rows):
        y = y0 + k * dy
        g.ellipse(SX, y, 200, 29)
        g.text(SX, y - 2, name, "b mid")
        g.text(SX, y + 19, schema, "s mid muted m")
    g.end()

    g.group("ports-and-wires")
    for k, (name, schema, sp, bp) in enumerate(rows):
        y = y0 + k * dy
        if sp:
            g.circle(PX1, y, 9, "port " + ("port-in" if sp == "in" else "port-out"))
            g.text(PX1 - 18, y + 7, name, "end")
            if sp == "out":
                g.line(PX1 + 10, y, SX - 204, y, "wire-out", "arrBlue")
            else:
                g.line(SX - 204, y, PX1 + 12, y, "wire-in", "arrOrange")
        if bp:
            out = bp.startswith("out") or bp == "in-only-out"
            g.circle(BX0, y, 9, "port " + ("port-out" if out else "port-in"))
            g.text(BX0 + 18, y + 7, name)
            if out:
                g.line(BX0 - 10, y, SX + 204, y, "wire-out", "arrBlue")
            else:
                g.line(SX + 204, y, BX0 - 12, y, "wire-in", "arrOrange")
    # section labels inside the process boxes
    g.text(PX1 - 18, y0 - 38, "inputs", "s i muted end")
    g.text(PX1 - 18, y0 + 2 * dy - 38, "outputs", "s i muted end")
    g.text(BX0 + 18, y0 - 38, "outputs", "s i muted")
    g.text(BX0 + 18, y0 + 2 * dy - 38, "inputs", "s i muted")
    g.text(BX0 + 18, y0 + 8 * dy - 38, "outputs", "s i muted")
    g.end()

    g.group("notes")
    ny = bot + 34
    g.textbox(60, ny, 860, "", [
        "Every simbiotics port is overwrite[...]: each update REPLACES the store",
        "with the World's current reading (see figure 5).",
        "Unwired SimbioticsProcess ports (growth_rates, divide_cells, ...) are unused.",
    ], "note", body_cls="s")
    g.textbox(980, ny, 860, "", [
        "The script never writes a store. It runs Composite.run(20 s) and reads",
        "agent_ends, cell_eps, plate_level, bond_counts, ... for the figures and",
        "movies (figure 6). World.site_bond_points() is read once, at the end.",
    ], "note", body_cls="s")
    g.end()
    g.save("schematic_1_composite_wiring")


# ==========================================================================
# 2. one control interval
# ==========================================================================
def fig_interval():
    W, H = 1900, 1150
    g = SVG(W, H, "2. One control interval: Composite.run(20 s), from t to t + 20 s",
            "the order process-bigraph runs things in; every interval of the 9 h run repeats it")
    lanes = [("script (driver)", "box-grey"), ("simbiotics (Process)", "box-blue"),
             ("stores/", "store"), ("biology (Step)", "box-orange")]
    LX, LW, LY, LH = 40, 1820, 120, 210
    g.group("lanes")
    for k, (name, _) in enumerate(lanes):
        y = LY + k * LH
        g.rect(LX, y, LW, LH - 10, "lane", 6)
        g.text(LX + 16, y + 30, name, "h")
    g.end()

    def step(n, lane, x, w, head, body, cls):
        y = LY + lane * LH + 46
        h = g.textbox(x, y, w, f"{n}  {head}", body, cls, body_cls="s", lh=23)
        return x, y, w, h

    g.group("steps")
    b1 = step("①", 2, 60, 330, "state at t", ["rods(t): ids, ends, masses", "rates(t), EPS(t), S(t)",
                                             "(written by step ⑤ of the", "previous interval)"], "store")
    b2 = step("②", 1, 420, 330, "update(state, 20 s)", ["set_cell_growth_rates(rates(t))",
                                                      "set_cell_eps_levels(EPS(t))"], "box-blue")
    b3 = step("③", 1, 780, 330, "World.run_until(t + 20)", ["400 engine steps of DT = 0.05 s",
                                                          "forces, bonds, growth, division", "(figure 3)"], "box-blue")
    b4 = step("④", 2, 780, 330, "outputs replace stores", ["time, population, agent_ids,",
                                                         "agent_ends, agent_masses,", "bond_counts  ← World(t + 20)"],
              "store")
    b5 = step("⑤", 3, 1140, 330, "update(state)", ["inputs changed → step runs",
                                                  "rates, EPS from rods(t + 20)", "plate −= Σ rate · 20 s",
                                                  "(figure 4)"], "box-orange")
    b6 = step("⑥", 2, 1140, 330, "outputs replace stores", ["cell_growth_rates, cell_eps_levels,",
                                                          "plate_level, cell_eps  (t + 20)"], "store")
    b7 = step("⑦", 0, 1500, 330, "read the stores", ["every 180 s: keep a frame", "every 120 s: log + history",
                                                     "stop: box wall, rod cap,", "wall clock, t_end"], "box-grey")
    b8 = step("⑧", 3, 1500, 330, "next run: called again", ["same time as in ⑤ →",
                                                           "returns the cached update,", "draws no nutrient"],
              "box-orange")
    g.end()

    def mid_right(b):
        return b[0] + b[2], b[1] + b[3] / 2

    def mid_left(b):
        return b[0], b[1] + b[3] / 2

    g.group("arrows")
    for a, b in ((b1, b2), (b2, b3), (b4, b5), (b6, b7)):
        x1, y1 = mid_right(a); x2, y2 = mid_left(b)
        xm = (x1 + x2) / 2
        g.path(f"M{x1:.0f},{y1:.0f} C{xm:.0f},{y1:.0f} {xm:.0f},{y2:.0f} {x2 - 4:.0f},{y2:.0f}")
    # 3 -> 4 (down), 5 -> 6 (up), 7 -> 8
    g.line(b3[0] + b3[2] / 2, b3[1] + b3[3], b4[0] + b4[2] / 2, b4[1] - 4)
    g.line(b5[0] + b5[2] / 2, b5[1], b6[0] + b6[2] / 2, b6[1] + b6[3] + 4)
    g.path(f"M{b7[0] + b7[2] / 2:.0f},{b7[1] + b7[3]:.0f} L{b7[0] + b7[2] / 2:.0f},{b8[1] - 4:.0f}",
           "wire-read", "arrGrey")
    g.text(b7[0] + b7[2] / 2 + 10, (b7[1] + b7[3] + b8[1]) / 2 + 60, "next Composite.run(20 s)", "s i muted")
    g.end()

    g.group("notes")
    g.textbox(60, LY + 4 * LH + 4, 1800, "", [
        "Why the step is never one interval behind: a Step runs right after the process whose outputs it reads, so the",
        "rates the engine uses from t on are computed from the rods at t — the same order as the original loop.",
        "Why ⑧ matters: process-bigraph runs a Step at the end of Composite.run and again at the start of the next call.",
        "PlateNutrientEPS remembers the engine time of its last update and repeats it unchanged: one draw per interval.",
    ], "note", body_cls="s", lh=26)
    g.end()
    g.save("schematic_2_one_interval")


# ==========================================================================
# 3. inside SimbioticsProcess.update
# ==========================================================================
def fig_simbiotics():
    W, H = 1900, 1000
    g = SVG(W, H, "3. Inside simbiotics: SimbioticsProcess.update(state, 20 s)",
            "the Rust Simbiotics World; Python only passes values in and reads values out")
    g.group("flow")
    x, w = 60, 660
    y = 130
    h = g.textbox(x, y, w, "inputs (from stores)", [
        "cell_growth_rates  {id: mass/s}",
        "cell_eps_levels    {id: e}",
    ], "box-orange", body_cls="m s")
    y2 = y + h + 46
    g.line(x + w / 2, y + h, x + w / 2, y2 - 4)
    h2 = g.textbox(x, y2, w, "apply to the World", [
        "world.set_cell_growth_rates(ids, rates)",
        "world.set_cell_eps_levels(ids, levels)",
        "(a daughter born during the interval keeps",
        " its mother's values until the next update)",
    ], "box-blue", body_cls="s")
    y3 = y2 + h2 + 46
    g.line(x + w / 2, y2 + h2, x + w / 2, y3 - 4)
    h3 = g.textbox(x, y3, w, "world.run_until(t + 20 s)", [
        "repeat 400 times (TIME_STEP DT = 0.05 s):",
        "   sum the forces on every node  →",
        "   move the nodes (overdamped, with drag)",
        "   grow every rod, divide long ones",
        "   form / break site bonds and substrate bonds",
    ], "box-blue", body_cls="s")
    y4 = y3 + h3 + 46
    g.line(x + w / 2, y3 + h3, x + w / 2, y4 - 4)
    h4 = g.textbox(x, y4, w, "read out  (_readout)", [
        "time, population, agent_ids, agent_masses,",
        "agent_ends = both end caps of every rod,",
        "bond_counts = {spine, cell_surface, site, site_formed, site_ended}",
    ], "box-blue", body_cls="s")
    y5 = y4 + h4 + 46
    g.line(x + w / 2, y4 + h4, x + w / 2, y5 - 4)
    g.textbox(x, y5, w, "outputs → stores (replace)", [
        "returned as one dict; every port is overwrite[...]",
    ], "box-grey", body_cls="s")
    g.end()

    # engine step detail
    g.group("engine-step")
    ex, ew = 800, 1060
    g.path(f"M{x + w:.0f},{y3 + 60:.0f} C{x + w + 50:.0f},{y3 + 60:.0f} {ex - 50:.0f},{170:.0f} {ex - 4:.0f},{170:.0f}")
    g.text(ex, 140, "one engine step (DT = 0.05 s) — the model() spec", "h")
    yy = 165
    blocks = [
        ("collisions_complete", "box", ["rod-rod contact, segment to segment: spring k = 100 on overlap"]),
        ("site_adhesion  (cell–cell bonds)", "box-orange", [
            "3 sites per spine (ends + middle), ≤ 3 bonds per site, ≤ 1 bond per partner cell",
            "attach every 1 s, gap < 0.5 µm:  P = 1 − exp(−1/s · e · 1 s)",
            "spring  F = 10 · e · max(d − 2r, 0)   (tension only)",
            "detach at  k0 · exp(|F| / F0) = 1e−4/s · exp(|F| / 100);  break if gap > 0.5 µm",
            "e = mean EPS level of the two cells  ← cell_eps_levels",
        ]),
        ("friction + rod_drag_anisotropy", "box", ["drag 5 along a rod, 2 × 5 = 10 across it"]),
        ("brownian, gravity", "box", ["thermal jitter 0.1;  pull towards the agar 0.1"]),
        ("interactions  (substrate bonds + spines)", "box", [
            "each end cap binds the agar: ≤ 1 bond per cap, k = 1, rate 1/s, breaks past 50 % stretch",
            "spine spring holds each rod's two end nodes together"]),
        ("behaviours", "box-orange", [
            "constant_growth: mass += rate · DT   ← cell_growth_rates",
            "mitosis: a rod splits end to end when L ≥ 2 L_birth + 2 r",
            "  (each daughter half the mass; its bonds move to the nearest site)",
            "cell_adhesion: the 'adhesin' sites that make substrate bonds"]),
    ]
    for head, cls, body in blocks:
        h = g.textbox(ex, yy, ew, head, body, cls, head_cls="b", body_cls="s", pad=14, lh=24)
        yy += h + 14
    g.text(ex, yy + 22, "orange: where the biology step's values enter the physics", "s i orange")
    g.end()
    g.save("schematic_3_simbiotics_update")


# ==========================================================================
# 4. inside PlateNutrientEPS.update
# ==========================================================================
def fig_biology():
    W, H = 1900, 1180
    g = SVG(W, H, "4. Inside biology: PlateNutrientEPS.update(state)",
            "for every rod i, from the stores written by simbiotics at time t")
    g.group("flow")
    cx = 60
    h0 = g.textbox(cx, 130, 560, "inputs (from stores)", [
        "time", "agent_ids", "agent_ends   [[p0, p1], ...]", "agent_masses  m_i"], "box-blue", body_cls="m s")
    # idempotence check
    dx, dy = 700, 150
    g.add(f'<polygon points="{dx + 170},{dy} {dx + 340},{dy + 70} {dx + 170},{dy + 140} {dx},{dy + 70}" class="note"/>')
    g.text(dx + 170, dy + 64, "time == time of", "s mid")
    g.text(dx + 170, dy + 88, "last update?", "s mid")
    g.line(cx + 560, dy + 70, dx - 4, dy + 70)
    g.line(dx + 340, dy + 70, dx + 470, dy + 70)
    g.text(dx + 352, dy + 58, "yes", "s b")
    g.textbox(dx + 474, dy + 22, 520, "", ["return the cached update", "(no nutrient drawn)"], "box-grey",
              body_cls="s")
    g.line(dx + 170, dy + 140, dx + 170, dy + 196)
    g.text(dx + 182, dy + 176, "no", "s b")

    y = dy + 200
    CX, CW = 500, 1300
    chain = [
        ("centre height", f"y{sub('i')} = mean of the two end-cap heights"),
        ("nutrient", f"n{sub('i')} = S · exp( −max(y{sub('i')} − y{sub('floor')} − r, 0) / DECAY ),   "
                     f"DECAY = 0.5 µm,  r = 0.4 µm"),
        ("Monod", f"g{sub('i')} = n{sub('i')} / (K{sub('S')} + n{sub('i')}),   K{sub('S')} = 0.15"),
    ]
    for k, (head, body) in enumerate(chain):
        h = g.textbox(CX, y, CW, head, [body], "box", head_cls="b", pad=14, raw=True)
        if k < len(chain) - 1:
            g.line(dx + 170, y + h, dx + 170, y + h + 36)
        y += h + 40
    gy = y
    g.line(dx + 170, gy - 40, CX + 320, gy - 4)
    g.line(dx + 170, gy - 40, CX + 980, gy - 4)
    hg = g.textbox(CX, gy, 640, "growth", [
        f"μ{sub('i')} = μ{sub('max')} · g{sub('i')} · f{sub('i')},   μ{sub('max')} = ln 2 / 1200 s",
        f"rate{sub('i')} = μ{sub('i')} · m{sub('i')}   (mass/s)",
        f"f{sub('i')} ~ N(1, 0.15), clipped 0.5–1.5: drawn when",
        "a cell is first seen, redrawn when its mass",
        "drops below 0.7× its last value (it divided)",
    ], "box-orange", head_cls="b", raw=True)
    he = g.textbox(CX + 660, gy, 640, "EPS level", [
        f"e{sub('i')} = 0.01 + 0.99 · (1 − g{sub('i')})",
        "well fed (bottom layer) → low EPS, soft bonds;",
        "starved (upper layers) → high EPS, stiff bonds",
    ], "box-orange", head_cls="b", raw=True)
    py = gy + max(hg, he) + 40
    g.line(CX + 320, gy + hg, CX + 320, py - 4)
    g.text(CX + 332, py - 14, f"Σ{sub('i')} rate{sub('i')}", "s", raw=True)
    hp = g.textbox(CX, py, CW, "plate (internal state of the step)", [
        f"left ← left − Σ{sub('i')} rate{sub('i')} · 20 s,        "
        f"S = left / N{sub('plate')},   N{sub('plate')} = 10{sup('5')}",
        "one well-mixed pool: the same S under every cell; S = 1 at t = 0;  S feeds the next update's nutrient",
    ], "box-green", head_cls="b", raw=True)
    g.end()

    g.group("outputs")
    ox, oy, ow = 60, 470, 380
    ho = g.textbox(ox, oy, ow, "outputs (replace stores)", [
        "cell_growth_rates", "  {id: rate_i}", "cell_eps_levels", "  {id: e_i}",
        "plate_level", "  S before this draw", "cell_eps", "  [e_i] in agent_ids order"], "box-grey",
              body_cls="m s", lh=24)
    g.path(f"M{CX},{gy + 60} C{CX - 40},{gy + 60} {ox + ow + 40},{oy + ho / 2} {ox + ow + 4},{oy + ho / 2}")
    g.end()

    g.group("layers-table")
    tx, ty = 60, oy + ho + 50
    g.text(tx, ty, "with S = 1 (rod centres 0.8 µm apart):", "b s")
    rows = [("layer", "height", "n", "g", "e"),
            ("bottom", "0.4 µm", "1.00", "0.87", "0.14"),
            ("2nd", "1.2 µm", "0.20", "0.57", "0.43"),
            ("3rd", "2.0 µm", "0.04", "0.21", "0.79")]
    cols = [0, 90, 190, 260, 330]
    for r, row in enumerate(rows):
        for c, val in enumerate(row):
            g.text(tx + cols[c], ty + 32 + r * 27, val, "s" + (" b" if r == 0 else ""))
    g.end()
    g.save("schematic_4_biology_step")


def sup(s):
    return f'<tspan baseline-shift="super" font-size="{int(FS * 0.7)}">{s}</tspan>'


# ==========================================================================
# 5. update semantics (deltas)
# ==========================================================================
def fig_semantics():
    W, H = 1900, 1190
    g = SVG(W, H, "5. What an update does to a store: deltas vs. overwrite",
            "a process returns an update dict; the store's schema decides how it is applied")

    g.group("rules")
    g.textbox(40, 120, 880, "additive delta  (schema: float, map[float], ...)", [
        "store ← store + update",
        "two writers compose:  +0.3 and −0.1  →  net +0.2",
        "use for amounts that several processes change",
    ], "box-green", body_cls="s")
    g.textbox(980, 120, 880, "overwrite[T]  (replace)", [
        "store ← update",
        "the last writer wins; nothing accumulates",
        "use for readings: the current time, positions, a setpoint",
    ], "box-blue", body_cls="s")
    g.end()

    # mini example
    g.group("example")
    ey = 300
    for k, (title, before, up, after, cls) in enumerate((
            ("float", "10.0", "+0.3, −0.1", "10.2", "box-green"),
            ("overwrite[float]", "10.0", "12.5", "12.5", "box-blue"))):
        x0 = 40 + k * 940
        g.text(x0, ey, f"example: {title}", "b s")
        g.ellipse(x0 + 110, ey + 50, 90, 26); g.text(x0 + 110, ey + 57, before, "mid m")
        g.line(x0 + 200, ey + 50, x0 + 330, ey + 50)
        g.text(x0 + 265, ey + 36, f"update {up}", "s mid")
        g.ellipse(x0 + 420, ey + 50, 90, 26); g.text(x0 + 420, ey + 57, after, "mid m")
    g.end()

    # table
    g.group("table")
    ty = 420
    g.text(40, ty, "This composite", "h")
    head = ("store", "written by", "returned update", "schema", "applied as")
    cols = [40, 330, 560, 1180, 1540]
    rows = [
        ("time", "simbiotics", "world.time()  (s)", "overwrite[float]", "replace"),
        ("population", "simbiotics", "world.population()", "overwrite[float]", "replace"),
        ("agent_ids", "simbiotics", "[id, ...]", "overwrite[list]", "replace"),
        ("agent_ends", "simbiotics", "[[p0, p1], ...]  (µm)", "overwrite[list]", "replace"),
        ("agent_masses", "simbiotics", "[m, ...]", "overwrite[list]", "replace"),
        ("bond_counts", "simbiotics", "{spine, cell_surface, site, ...}", "overwrite[map[float]]", "replace"),
        ("cell_growth_rates", "biology", "{id: μ_i m_i}  (mass/s)", "overwrite[map[float]]", "replace"),
        ("cell_eps_levels", "biology", "{id: e_i}", "overwrite[map[float]]", "replace"),
        ("plate_level", "biology", "S", "overwrite[float]", "replace"),
        ("cell_eps", "biology", "[e_i, ...]", "overwrite[list]", "replace"),
    ]
    y = ty + 44
    g.rect(30, y - 28, 1840, 38, "box-grey")
    for c, val in zip(cols, head):
        g.text(c, y, val, "b")
    for r, row in enumerate(rows):
        y += 40
        if r % 2:
            g.rect(30, y - 28, 1840, 40, "lane")
        for c, val in zip(cols, row):
            cls = "m s" if c in (cols[0], cols[2], cols[3]) else "s"
            if c == cols[1]:
                cls += " blue" if val == "simbiotics" else " orange"
            g.text(c, y, val, cls)
    g.end()

    g.group("deltas-note")
    ny = y + 40
    g.textbox(40, ny, 1820, "Where are the deltas?", [
        "None of these ports is additive: each store has exactly one writer and holds an absolute reading, "
        "so overwrite is the right rule.",
        "Two quantities do change by deltas, inside the processes rather than through stores:",
        "  • mass: the engine adds rate_i · DT to every cell each engine step (400 times per interval);",
        "  • plate nutrient: the step subtracts Σ rate_i · 20 s from its pool each interval (S = left / N_plate).",
        "To let another process also feed or drain the plate, the pool would become a float store and the step "
        "would return −Σ rate_i · 20 s as a delta.",
    ], "note", body_cls="s", lh=27)
    g.end()
    g.save("schematic_5_update_semantics")


# ==========================================================================
# 6. analysis pipeline
# ==========================================================================
def fig_analysis():
    W, H = 1900, 960
    g = SVG(W, H, "6. From stores to figures and movies",
            "done by the script after the run, from the frames it kept (nothing here feeds back)")
    g.group("pipeline")
    # column 1: stores -> frame
    h1 = g.textbox(40, 130, 420, "stores (read every 20 s)", [
        "time, agent_ids, agent_ends,", "cell_eps, plate_level,", "bond_counts, population"],
        "store", body_cls="s")
    g.line(250, 130 + h1, 250, 330)
    h2 = g.textbox(40, 334, 420, "frame (every FRAME_DT = 180 s)", [
        "(t, p0, p1, site bonds,", " EPS, S, ids)"], "box-grey", body_cls="s m")
    g.line(250, 334 + h2, 250, 520)
    h3 = g.textbox(40, 524, 420, "history (every 120 s)", [
        "height, radius, bonds, S, EPS", "→ data/history.npz, .csv"], "box-grey", body_cls="s")

    # top surface
    g.line(460, 380, 560, 380)
    ht = g.textbox(564, 300, 490, "top_surface", [
        "1 µm grid over the colony;",
        "7 points along every spine;",
        "h = highest rod surface above",
        "the agar (centre + r) per bin"], "box", body_cls="s")
    # left: smoothed height
    g.path("M1054,340 C1120,340 1110,200 1180,200")
    hl = g.textbox(1184, 140, 330, "smooth", ["Gaussian, RIDGE_SMOOTH = 1 µm,",
                                             "empty bins ignored"], "box-orange", body_cls="s")
    g.line(1514, 190, 1590, 190)
    g.textbox(1594, 130, 270, "", ["bacillus_ridges.mp4", "LEFT: smoothed", "height map"], "box-green",
              body_cls="s b")
    # right: dome removed
    g.path("M1054,420 C1120,420 1110,470 1180,470")
    hd = g.textbox(1184, 410, 330, "remove_dome", ["minus the mean height of its", "2 µm ring about the colony",
                                                  "centre → ridges > 0"], "box-orange", body_cls="s")
    g.line(1514, 470, 1590, 470)
    g.textbox(1594, 420, 270, "smooth (1 µm)", ["→ RIGHT panel of", "bacillus_ridges.mp4", "(unchanged)"],
              "box-green", body_cls="s")
    g.line(1729, 550, 1729, 606)
    g.textbox(1594, 610, 270, "", ["ring_spectra:", "power vs. wavelength", "at 0.5 R and 0.75 R"],
              "box-green", body_cls="s")
    g.path("M809,454 C809,600 1050,650 1180,650")
    g.textbox(1184, 610, 330, "", ["ridge_map (last frame):", "h, dome removed,", "smoothed"], "box-green",
              body_cls="s")
    # top-eps movie
    g.path("M460,400 C520,400 500,820 560,820")
    g.textbox(564, 770, 470, "top view", ["rods as translucent grey lines,", "5 seed cells in colour"],
              "box", body_cls="s")
    g.line(1034, 820, 1180, 820)
    g.textbox(1184, 780, 330, "", ["bacillus_top_eps.mp4"], "box-green", body_cls="s b")
    g.end()
    g.text(40, 920, "green: what you get in sitebonds_ridges_vivarium/  (animations/, figures/, data/)",
           "s i green")
    g.save("schematic_6_analysis_pipeline")


def main():
    fig_wiring()
    fig_interval()
    fig_simbiotics()
    fig_biology()
    fig_semantics()
    fig_analysis()


if __name__ == "__main__":
    main()
