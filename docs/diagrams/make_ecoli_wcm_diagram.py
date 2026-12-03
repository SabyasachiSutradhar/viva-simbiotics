"""Generate the two-panel WCM / Simbiotics diagram. All text 24 px (subscripts 16 px)."""
import math, sys

FS = 24          # every label
LH = 30          # line height
SUB = 16         # subscript size

# Helvetica AFM widths (per 1000 em)
AFM = {' ':278,'!':278,'(':333,')':333,',':278,'-':333,'.':278,'/':278,':':278,';':278,'_':556,
       '{':334,'}':334,'→':1000,'–':556,'₂':400,'·':278,'×':584}
for c in '0123456789': AFM[c] = 556
AFM.update(dict(zip('ABCDEFGHIJKLMNOPQRSTUVWXYZ',
  [667,667,722,722,667,611,778,722,278,500,667,556,833,722,778,667,778,722,667,611,722,667,944,667,667,611])))
AFM.update(dict(zip('abcdefghijklmnopqrstuvwxyz',
  [556,556,500,556,556,278,556,556,222,222,500,222,833,556,556,556,556,333,500,278,556,500,722,500,500,500])))
def tw(s, bold=False):
    return sum(AFM.get(c, 556) for c in s) * FS / 1000 * (1.07 if bold else 1.0)

def esc(s): return s.replace('&', '&amp;').replace('<', '&lt;')
def sub(s): return f'<tspan baseline-shift="sub" font-size="{SUB}">{s}</tspan>'

W, H = 1900, 1490
out = []
o = out.append

# ---------------------------------------------------------------- layout: WCM rows
PAD, GAP, GROUP_GAP = 30, 24, 80
core_p = ['Replication', 'Transcription', 'Translation', 'Degradation', 'Metabolism']
new_p  = ['Curli regulation', 'Curli Assembly', 'Cellulose Synthesis']
core_w = [tw(s) + PAD for s in core_p]
new_w  = [tw(s) + PAD for s in new_p]
total = sum(core_w) + GAP * 4 + GROUP_GAP + sum(new_w) + GAP * 2
x = (W - total) / 2
pc = {}
for s, w in zip(core_p, core_w):
    pc[s] = (x, w); x += w + GAP
x += GROUP_GAP - GAP
for s, w in zip(new_p, new_w):
    pc[s] = (x, w); x += w + GAP
cx = {s: pc[s][0] + pc[s][1] / 2 for s in pc}

BUB_X0, BUB_X1, BUB_Y0, BUB_Y1 = 60, W - 60, 40, 600
STORE_Y, PROC_Y, PROC_H = 300, 368, 56
BND_Y, BND_RY = 524, 46

stores = {  # name: (cx, new?)
    'Chromosome':     ((cx['Replication'] + cx['Transcription']) / 2, False),
    'mRNAs':          ((cx['Transcription'] + cx['Translation']) / 2, False),
    'Proteins':       ((cx['Translation'] + cx['Degradation']) / 2, False),
    'Metabolites':    (cx['Metabolism'], False),
    'c-di-GMP / CsgD':(cx['Curli regulation'], True),
    'Curli (CsgA)':   (cx['Curli Assembly'], True),
    'pEtN-cellulose': (cx['Cellulose Synthesis'], True),
}
srx = {s: tw(s) / 2 + 24 for s in stores}

edges = [('Replication','Chromosome'),('Transcription','Chromosome'),('Transcription','mRNAs'),
         ('Translation','mRNAs'),('Translation','Proteins'),('Degradation','mRNAs'),
         ('Degradation','Proteins'),('Metabolism','Proteins'),('Metabolism','Metabolites'),
         ('Curli regulation','Metabolites'),('Curli regulation','c-di-GMP / CsgD'),
         ('Curli Assembly','c-di-GMP / CsgD'),('Curli Assembly','Curli (CsgA)'),
         ('Cellulose Synthesis','c-di-GMP / CsgD'),('Cellulose Synthesis','pEtN-cellulose')]

new_x0 = pc['Curli regulation'][0] - 36
new_x1 = pc['Cellulose Synthesis'][0] + pc['Cellulose Synthesis'][1] + 36
core_cx = (pc['Replication'][0] + pc['Metabolism'][0] + pc['Metabolism'][1]) / 2

bnd = {  # key: (cx, line1, line2, style, new?)
    'boundary': (cx['Transcription'], 'boundary.external', 'local glucose, O₂, density, stress', 'in', False),
    'listeners': ((cx['Degradation'] + cx['Metabolism']) / 2 + 40, 'listeners / exchange', 'dry mass, uptake, divide', None, False),
    'ecm': (cx['Curli Assembly'], 'ecm (secreted)', 'curli, pEtN-cellulose per cell', 'out', True),
}
brx = {k: max(tw(v[1], True), tw(v[2])) / 2 + 42 for k, v in bnd.items()}
bnd_edges = [('Translation','boundary'),('Metabolism','boundary'),('Metabolism','listeners'),
('Curli Assembly','ecm'),('Cellulose Synthesis','ecm')]

# ---------------------------------------------------------------- layout: colony
PB_Y0, PB_Y1 = 760, 1450
FX0, FX1, FY0, FY1 = 80, 1290, 822, 1362
IB_X0, IB_X1, IB_Y0, IB_Y1 = 1312, W - 80, 790, 1430
sx = (FX1 - FX0) / 1030; sy = (FY1 - FY0) / 385
def P(x, y): return (FX0 + (x - 80) * sx, FY0 + (y - 620) * sy)
rods = [  # original layout (x, y, angle, fill)
    (190,690,25,'#f6c99a'),(380,690,-20,'#f2b277'),(820,680,15,'#f2b277'),(1010,680,10,'#fbe0c4'),
    (170,810,-35,'#fbe0c4'),(350,820,15,'#ec9a55'),(520,830,-75,'#e07b28'),(770,830,70,'#e07b28'),
    (900,790,-10,'#ec9a55'),(1060,820,80,'#fbe0c4'),(200,935,-15,'#fbe0c4'),(380,955,-25,'#f2b277'),
    (630,940,10,'#ec9a55'),(820,945,-30,'#f2b277'),(1010,950,20,'#fdf0e2')]
zoom = (640, 715)
bonds = [((190,690),(380,690)),((190,690),(170,810)),((380,690),(350,820)),((170,810),(350,820)),
         ((350,820),(520,830)),((170,810),(200,935)),((350,820),(380,955)),((200,935),(380,955)),
         ((380,955),(630,940)),((520,830),(630,940)),((520,830),(640,715)),((380,690),(640,715)),
         ((640,715),(770,830)),((640,715),(820,680)),((820,680),(900,790)),((820,680),(1010,680)),
         ((1010,680),(1060,820)),((900,790),(1060,820)),((770,830),(900,790)),((770,830),(820,945)),
         ((630,940),(820,945)),((820,945),(1010,950)),((1060,820),(1010,950)),((900,790),(820,945))]
RL, RW = 180, 60

# ---------------------------------------------------------------- SVG
o(f'''<?xml version="1.0" encoding="UTF-8"?>
<!--
  E. coli colony: a v2ecoli whole-cell model (WCM) in every cell, inside a Simbiotics colony composite.
  Process-bigraph vocabulary: Store = ellipse, Process = rectangle, Port = dot on the WCM boundary.
  All text is 24 px; colours and weights live in the <style> block. Each part is a named <g id="..."> layer.
-->
<svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{H}" viewBox="0 0 {W} {H}"
     font-family="Helvetica, Arial, sans-serif" font-size="{FS}">
  <defs>
    <style>
      text        {{ font-size: {FS}px; fill: #1a1a1a; }}
      .b          {{ font-weight: 700; }}
      .i          {{ font-style: italic; }}
      .mid        {{ text-anchor: middle; }}
      .end        {{ text-anchor: end; }}
      .muted      {{ fill: #555; }}
      .blue       {{ fill: #1f5fa8; }}
      .orange     {{ fill: #b9561a; }}
      .rodlbl     {{ fill: #6e5a48; fill-opacity: 0.8; text-anchor: middle; }}
      .store      {{ fill: #ffffff; stroke: #333; stroke-width: 1.5; }}
      .store-new  {{ fill: #cfcfcf; stroke: #555; stroke-width: 1.5; }}
      .proc       {{ fill: #ffffff; stroke: #333; stroke-width: 1.5; }}
      .proc-new   {{ fill: #cfcfcf; stroke: #555; stroke-width: 1.5; }}
      .edge       {{ fill: none; stroke: #555; stroke-width: 1.2; }}
      .bubble     {{ fill: #f5f5f5; stroke: #8a8a8a; stroke-width: 2.5; }}
      .newframe   {{ fill: #e9e9e9; stroke: #b5b5b5; stroke-width: 1.5; stroke-dasharray: 8 5; }}
      .panelB     {{ fill: #f1f4f8; stroke: #8db3e2; stroke-width: 2.5; }}
      .infobox    {{ fill: #e6e6e6; stroke: none; }}
      .rod        {{ stroke: #6b6b6b; stroke-width: 2; }}
      .bond       {{ stroke: #b03a2e; stroke-width: 3; stroke-linecap: round; }}
      .arrow-in   {{ fill: none; stroke: #2f7fd1; stroke-width: 9; }}
      .arrow-out  {{ fill: none; stroke: #e07b28; stroke-width: 9; }}
      .port-in    {{ fill: #2f7fd1; stroke: #fff; stroke-width: 2; }}
      .port-out   {{ fill: #e07b28; stroke: #fff; stroke-width: 2; }}
    </style>
    <radialGradient id="nutrientField" cx="0.5" cy="0.5" r="0.62">
      <stop offset="0" stop-color="#ffffff"/><stop offset="0.55" stop-color="#dfeaf7"/><stop offset="1" stop-color="#9fc3ea"/>
    </radialGradient>
    <linearGradient id="ecmBar" x1="0" x2="1" y1="0" y2="0">
      <stop offset="0" stop-color="#fdf0e2"/><stop offset="1" stop-color="#e07b28"/>
    </linearGradient>
    <marker id="headIn" viewBox="0 0 10 10" refX="5" refY="5" markerWidth="3.2" markerHeight="3.2" orient="auto">
      <path d="M0,0 L10,5 L0,10 z" fill="#2f7fd1"/></marker>
    <marker id="headOut" viewBox="0 0 10 10" refX="5" refY="5" markerWidth="3.2" markerHeight="3.2" orient="auto">
      <path d="M0,0 L10,5 L0,10 z" fill="#e07b28"/></marker>
  </defs>

  <rect id="background" width="{W}" height="{H}" fill="#ffffff"/>
''')

# ---- Panel A
o('  <!-- ===================== PANEL A: whole-cell model (v2ecoli) in each cell ===================== -->')
o('  <g id="panelA-wcm">')
o(f'    <rect class="bubble" x="{BUB_X0}" y="{BUB_Y0}" width="{BUB_X1-BUB_X0}" height="{BUB_Y1-BUB_Y0}" rx="110" ry="110"/>')
o(f'    <g id="wcm-header">')
o(f'      <text x="{core_cx:.0f}" y="152" class="b mid">Whole-Cell Model</text>')
o(f'      <text x="{core_cx:.0f}" y="186" class="mid muted">(v2ecoli, running inside each cell)</text>')
o('    </g>')
o('    <g id="new-components">')
o(f'      <rect class="newframe" x="{new_x0:.0f}" y="62" width="{new_x1-new_x0:.0f}" height="{PROC_Y+PROC_H+18-62}" rx="18"/>')
nl = ['CsgD regulon / c-di-GMP signalling', 'Curli: csgBAC, csgDEFG',
      'pEtN-cellulose: bcsRQABZC, bcsEFG', '(BcsG adds pEtN to cellulose)']
tx = new_x0 + 26
o(f'      <text x="{tx:.0f}" y="96" class="b">New Components:</text>')
for k, s in enumerate(nl):
    o(f'      <text x="{tx + 14:.0f}" y="{130 + k*LH}">{esc(s)}</text>')
o('    </g>')

o('    <g id="wcm-internal-wires">')
for p, s in edges:
    x1 = cx[p]; x2 = stores[s][0]; y1 = PROC_Y; y2 = STORE_Y + 26
    o(f'      <path class="edge" d="M{x1:.1f},{y1} C{x1:.1f},{y1-26} {x2:.1f},{y2+22} {x2:.1f},{y2}"/>')
o('    </g>')
o('    <g id="wcm-boundary-wires">')
for p, k in bnd_edges:
    x1 = cx[p]; x2 = bnd[k][0]; y1 = PROC_Y + PROC_H; y2 = BND_Y - BND_RY
    o(f'      <path class="edge" d="M{x1:.1f},{y1} C{x1:.1f},{y1+34} {x2:.1f},{y2-30} {x2:.1f},{y2}"/>')
o('    </g>')

o('    <g id="wcm-stores">')
for s, (x0, new) in stores.items():
    o(f'      <ellipse class="{"store-new" if new else "store"}" cx="{x0:.1f}" cy="{STORE_Y}" rx="{srx[s]:.1f}" ry="26"/>'
      f'<text x="{x0:.1f}" y="{STORE_Y+8}" class="mid">{esc(s)}</text>')
o('    </g>')
o('    <g id="wcm-processes">')
for s, (x0, w) in pc.items():
    cls = 'proc-new' if s in new_p else 'proc'
    o(f'      <rect class="{cls}" x="{x0:.1f}" y="{PROC_Y}" width="{w:.1f}" height="{PROC_H}"/>'
      f'<text x="{cx[s]:.1f}" y="{PROC_Y+PROC_H/2+8:.0f}" class="mid">{esc(s)}</text>')
o('    </g>')

o('    <g id="wcm-boundary-stores">')
for k, (x0, l1, l2, st, new) in bnd.items():
    stroke = {'in': ' stroke="#2f7fd1" stroke-width="2.5"', 'out': ' stroke="#e07b28" stroke-width="2.5"', None: ''}[st]
    o(f'      <ellipse class="{"store-new" if new else "store"}" cx="{x0:.1f}" cy="{BND_Y}" rx="{brx[k]:.1f}" ry="{BND_RY}"{stroke}/>')
    o(f'      <text x="{x0:.1f}" y="{BND_Y-6}" class="b mid">{esc(l1)}</text>')
    o(f'      <text x="{x0:.1f}" y="{BND_Y+24}" class="mid">{esc(l2)}</text>')
o('    </g>')
xin, xout = bnd['boundary'][0], bnd['ecm'][0]
o('    <g id="wcm-ports">')
o(f'      <circle class="port-in" cx="{xin:.1f}" cy="{BUB_Y1}" r="10"/>')
o(f'      <circle class="port-out" cx="{xout:.1f}" cy="{BUB_Y1}" r="10"/>')
o('    </g>')
o('  </g>')

# ---- coupling arrows in the gap
o('  <!-- ===================== Coupling between the panels ===================== -->')
o('  <g id="coupling-arrows">')
o(f'    <path class="arrow-in" d="M{xin:.1f},{PB_Y0} L{xin:.1f},{BUB_Y1+18}" marker-end="url(#headIn)"/>')
o(f'    <text x="{xin+24:.0f}" y="648" class="i muted">input port: boundary</text>')
o(f'    <text x="{xin+24:.0f}" y="{648+LH}" class="b blue">colony → cell</text>')
o(f'    <text x="{xin+24:.0f}" y="{648+2*LH}" class="blue">field sampled at the cell → boundary.external</text>')
o(f'    <path class="arrow-out" d="M{xout:.1f},{BUB_Y1+12} L{xout:.1f},{PB_Y0-18}" marker-end="url(#headOut)"/>')
o(f'    <text x="{xout+24:.0f}" y="648" class="i muted">output port: ecm</text>')
o(f'    <text x="{xout+24:.0f}" y="{648+LH}" class="b orange">cell → colony</text>')
o(f'    <text x="{xout+24:.0f}" y="{648+2*LH}" class="orange">curli{sub("i")}, pEtN-cellulose{sub("i")} → cell_adhesion</text>')
blue_end = xin + 24 + tw('field sampled at the cell → boundary.external')
mid_x = (blue_end + xout) / 2
o(f'    <text x="{mid_x:.0f}" y="{648+LH}" class="i muted mid">To / from colony composite</text>')
o('  </g>')

# ---- Panel B
o('  <!-- ===================== PANEL B: Simbiotics colony composite ===================== -->')
o('  <g id="panelB-colony">')
o(f'    <rect class="panelB" x="{BUB_X0}" y="{PB_Y0}" width="{BUB_X1-BUB_X0}" height="{PB_Y1-PB_Y0}"/>')
o(f'    <text x="{FX0+4}" y="{PB_Y0+44}" class="b">Colony Composite (Simbiotics)</text>')
o(f'    <rect id="nutrient-field" x="{FX0}" y="{FY0}" width="{FX1-FX0}" height="{FY1-FY0}" fill="url(#nutrientField)" stroke="#bcd0e8" stroke-width="1"/>')
o('    <g id="adhesion-bonds">')
for a, b in bonds:
    (x1, y1), (x2, y2) = P(*a), P(*b)
    o(f'      <line class="bond" x1="{x1:.1f}" y1="{y1:.1f}" x2="{x2:.1f}" y2="{y2:.1f}"/>')
o('    </g>')
o('    <g id="cells">')
for (x0, y0, ang, fill) in rods:
    X, Y = P(x0, y0)
    o(f'      <g transform="translate({X:.1f},{Y:.1f}) rotate({ang})"><rect class="rod" x="{-RL/2}" y="{-RW/2}" width="{RL}" height="{RW}" rx="{RW/2}" fill="{fill}"/><text class="rodlbl" y="8">WCM</text></g>')
X, Y = P(*zoom)
o(f'      <g id="zoomed-cell" transform="translate({X:.1f},{Y:.1f})"><rect x="{-RL/2}" y="{-RW/2}" width="{RL}" height="{RW}" rx="{RW/2}" fill="#ffffff" stroke="#111" stroke-width="2.5"/></g>')
o('    </g>')
o(f'    <text x="{FX0+4}" y="{FY1+36}" class="i muted">nutrient field c(x, t): replete at the colony edge, depleted in the core</text>')

# info box
o('    <g id="panelB-info">')
o(f'    <rect class="infobox" x="{IB_X0}" y="{IB_Y0}" width="{IB_X1-IB_X0}" height="{IB_Y1-IB_Y0}" rx="10"/>')
ix = IB_X0 + 22; y = IB_Y0 + 42
o(f'      <text x="{ix}" y="{y}" class="b">Processes and environment:</text>')
entries = [
    ('SimbioticsProcess', ['3D rigid-rod physics: growth, division,', 'contact exclusion, drag, thermal jitter'], None),
    ('Site-adhesion bonds', [f'strength k{sub("i")} and range r{sub("i")} per cell, set by',
                             f'curli{sub("i")} and pEtN-cellulose{sub("i")} from the WCM'], '(new input port: cell_adhesion)'),
    ('NutrientDiffusion', ['reaction–diffusion of glucose, O₂ on', 'the voxel grid; uptake is the sink'], None),
    ('WholeCellBridge (Step)', ['samples the field at each cell, returns', 'uptake, dry mass and divide to Simbiotics'], None),
]
y += 16
for head, lines, extra in entries:
    y += 42
    o(f'      <text x="{ix}" y="{y}" class="b">{esc(head)}</text>')
    for ln in lines:
        y += 29
        o(f'      <text x="{ix+14}" y="{y}">{ln}</text>')
    if extra:
        y += 29
        o(f'      <text x="{ix+14}" y="{y}" class="orange">{esc(extra)}</text>')
y += 48
o(f'      <rect x="{ix}" y="{y-20}" width="160" height="22" fill="url(#ecmBar)" stroke="#888" stroke-width="0.8"/>')
o(f'      <text x="{ix+176}" y="{y}">cell fill: ECM output</text>')
o(f'      <text x="{ix}" y="{y+28}" class="muted">low</text><text x="{ix+160}" y="{y+28}" class="muted end">high</text>')
y += 66
o(f'      <line class="bond" x1="{ix}" y1="{y-8}" x2="{ix+160}" y2="{y-8}"/>')
o(f'      <text x="{ix+176}" y="{y}">adhesion bond</text>')
o('    </g>')
o('  </g>')
o('</svg>')
print('info box last baseline', y, 'box bottom', IB_Y1, file=sys.stderr)
print('blue text end', blue_end, 'orange text end', xout + 24 + tw('curli, pEtN-cellulose → cell_adhesion'), file=sys.stderr)
print('rows span', pc['Replication'][0], pc['Cellulose Synthesis'][0] + pc['Cellulose Synthesis'][1], file=sys.stderr)
for k in bnd: print(k, bnd[k][0] - brx[k], bnd[k][0] + brx[k], file=sys.stderr)
open(sys.argv[1], 'w').write('\n'.join(out) + '\n')
