"""Regenerate the step 1 bigraph diagram.

Draws the composite from playground/tutorial/step1_first_process.py using the
bigraph-viz conventions: processes are boxes with ports, stores are circles,
the place graph (store contains store) is a solid line, and a wire (a port
bound to a store path) is dashed.

Needs graphviz (the `dot` binary) and Pillow:
    brew install graphviz        # macOS
    pip install pillow

    python playground/tutorial/figures/make_step1_diagram.py

Writes step1_bigraph.png and step1_bigraph.svg next to this file. Edit the DOT
below and re-run to change the figure.
"""
import pathlib
import re
import subprocess

HERE = pathlib.Path(__file__).resolve().parent
KEY_SCALE = 0.80

DOT = {
    "s1": r"""
digraph step1 {
  graph [fontname="Helvetica", bgcolor="white", rankdir=LR, nodesep=0.5, ranksep=1.1, splines=spline];
  node  [fontname="Helvetica", fontsize=11];
  edge  [fontname="Helvetica", fontsize=10];

  subgraph cluster_root {
    label=<<B>Composite</B>   <FONT POINT-SIZE="11" COLOR="#666666">pb.Composite({"state": state}, core=core)</FONT>>;
    labeljust=l; fontsize=14; style="dashed,rounded"; color="#9aa5b1"; margin=20;

    // ---------------- stores (circles) ----------------
    stores [shape=circle, width=0.9, fixedsize=true, style=filled, fillcolor="#f7f9fb",
            color="#333333", penwidth=1.3, label=<<FONT POINT-SIZE="10.5">stores</FONT>>];

    gr [shape=ellipse, style=filled, fillcolor="#ffffff", color="#333333", penwidth=1.3,
        label=<<B>growth_rates</B><BR/><FONT POINT-SIZE="9" COLOR="#555555">{"1": 3.33e-4, "2": 8.33e-5, "3": 0.0}<BR/>1/s &#8212; base unit</FONT>>];

    er [shape=ellipse, style=filled, fillcolor="#ffffff", color="#333333", penwidth=1.3,
        label=<<B>eps_rates</B><BR/><FONT POINT-SIZE="9" COLOR="#555555">{ }  &#8594;  filled by eps</FONT>>];

    // ---------------- process (box with ports) ----------------
    eps [shape=plaintext, label=<
      <TABLE BORDER="0" CELLBORDER="1" CELLSPACING="0" CELLPADDING="6" COLOR="#2a5d9f">
        <TR><TD BGCOLOR="#2a5d9f"><FONT COLOR="white" POINT-SIZE="12"><B>eps</B></FONT></TD></TR>
        <TR><TD BGCOLOR="#cfe0f3"><FONT POINT-SIZE="10">address  <B>local:EpsProducer</B></FONT></TD></TR>
        <TR><TD BGCOLOR="#e8f0fa"><FONT POINT-SIZE="9" COLOR="#333333">config &#160;eps_max 6e-5 um&#179;/s<BR/>k_slow_per_hour 0.3 &#8594; 8.33e-5 /s<BR/>interval &#160;10.0 s</FONT></TD></TR>
        <TR><TD PORT="pin" BGCOLOR="#ffffff" ALIGN="LEFT"><FONT POINT-SIZE="9.5" COLOR="#2a5d9f">&#9654; INPUT PORT</FONT><BR ALIGN="LEFT"/><FONT POINT-SIZE="10"><B>growth_rates</B> : map[float]</FONT><BR ALIGN="LEFT"/></TD></TR>
        <TR><TD PORT="pout" BGCOLOR="#ffffff" ALIGN="LEFT"><FONT POINT-SIZE="9.5" COLOR="#b4631a">OUTPUT PORT &#9654;</FONT><BR ALIGN="LEFT"/><FONT POINT-SIZE="10"><B>eps_rates</B> : overwrite[map[float]]</FONT><BR ALIGN="LEFT"/></TD></TR>
      </TABLE>>];

    // place graph: hierarchy, solid, no arrowhead
    stores -> gr [arrowhead=none, color="#555555", penwidth=1.2];
    stores -> er [arrowhead=none, color="#555555", penwidth=1.2];

    // wires: dashed, port <-> store path
    gr -> eps:pin [style=dashed, color="#2a5d9f", penwidth=1.5, arrowsize=0.8,
                   label=<<FONT COLOR="#2a5d9f"> reads<BR/> ["stores","growth_rates"]</FONT>>];
    eps:pout -> er [style=dashed, color="#b4631a", penwidth=1.5, arrowsize=0.8,
                    label=<<FONT COLOR="#b4631a"> writes<BR/> ["stores","eps_rates"]</FONT>>];
  }
}
""",
    "s1b": r"""
digraph cycle {
  graph [fontname="Helvetica", bgcolor="white", rankdir=LR, nodesep=0.35, ranksep=0.55];
  node  [fontname="Helvetica", fontsize=10, shape=box, style="rounded,filled", penwidth=1.2];
  edge  [fontname="Helvetica", fontsize=9, color="#666666", penwidth=1.2, arrowsize=0.75];

  subgraph cluster_c {
    label=<<B>One update</B>  <FONT POINT-SIZE="10" COLOR="#666666">sim.run(10.0) &#8212; 10 simulated SECONDS; the composite does all four steps, you write step 2</FONT>>;
    labeljust=l; fontsize=13; style="rounded"; color="#c8ced4"; margin=16;

    a [fillcolor="#ffffff", color="#333333", label=<
        <TABLE BORDER="0" CELLBORDER="0" CELLSPACING="0" CELLPADDING="2">
        <TR><TD ALIGN="LEFT"><FONT POINT-SIZE="9" COLOR="#2a5d9f"><B>1 &#160;GATHER</B></FONT></TD></TR>
        <TR><TD ALIGN="LEFT"><FONT POINT-SIZE="9">follow each input wire,<BR ALIGN="LEFT"/>read the store</FONT></TD></TR>
        <TR><TD ALIGN="LEFT"><FONT FACE="Courier" POINT-SIZE="8.5">state = {"growth_rates":<BR ALIGN="LEFT"/>&#160;{"1":3.33e-4, ...}}  # 1/s</FONT></TD></TR>
        </TABLE>>];

    b [fillcolor="#cfe0f3", color="#2a5d9f", label=<
        <TABLE BORDER="0" CELLBORDER="0" CELLSPACING="0" CELLPADDING="2">
        <TR><TD ALIGN="LEFT"><FONT POINT-SIZE="9" COLOR="#2a5d9f"><B>2 &#160;YOUR CODE</B></FONT></TD></TR>
        <TR><TD ALIGN="LEFT"><FONT FACE="Courier" POINT-SIZE="8.5">update(state, interval=10.0)</FONT></TD></TR>
        <TR><TD ALIGN="LEFT"><FONT POINT-SIZE="9">for each cell:</FONT></TD></TR>
        <TR><TD ALIGN="LEFT"><FONT POINT-SIZE="10">R = eps_max &#183; k_slow / (k_slow + &#956;)</FONT></TD></TR><TR><TD ALIGN="LEFT"><FONT POINT-SIZE="8.5" COLOR="#555555">k_slow and &#956; both 1/s &#8594; ratio dimensionless</FONT></TD></TR>
        </TABLE>>];

    c [fillcolor="#ffffff", color="#b4631a", label=<
        <TABLE BORDER="0" CELLBORDER="0" CELLSPACING="0" CELLPADDING="2">
        <TR><TD ALIGN="LEFT"><FONT POINT-SIZE="9" COLOR="#b4631a"><B>3 &#160;RETURN</B></FONT></TD></TR>
        <TR><TD ALIGN="LEFT"><FONT FACE="Courier" POINT-SIZE="8.5">{"eps_rates": {<BR ALIGN="LEFT"/>&#160;"1": 1.2e-05,<BR ALIGN="LEFT"/>&#160;"2": 3.0e-05,<BR ALIGN="LEFT"/>&#160;"3": 6.0e-05}}</FONT></TD></TR>
        </TABLE>>];

    d [fillcolor="#ffffff", color="#333333", label=<
        <TABLE BORDER="0" CELLBORDER="0" CELLSPACING="0" CELLPADDING="2">
        <TR><TD ALIGN="LEFT"><FONT POINT-SIZE="9" COLOR="#b4631a"><B>4 &#160;APPLY</B></FONT></TD></TR>
        <TR><TD ALIGN="LEFT"><FONT POINT-SIZE="9">follow each output wire,<BR ALIGN="LEFT"/><B>overwrite[ ]</B> replaces<BR ALIGN="LEFT"/>the store value</FONT></TD></TR>
        <TR><TD ALIGN="LEFT"><FONT POINT-SIZE="9" COLOR="#555555">clock advances 10 s</FONT></TD></TR>
        </TABLE>>];

    a -> b [label=" state "];
    b -> c [label=" dict "];
    c -> d;
    d -> a [constraint=false, style=dashed, color="#999999", label=<<FONT COLOR="#777777"> next interval </FONT>>];
  }
}
""",
    "key": r"""
digraph key {
  graph [fontname="Helvetica", bgcolor="transparent", margin=0];
  node [fontname="Helvetica"];
  subgraph cluster_key {
    label=<<B>key</B>>; labeljust=l; fontsize=12; style="rounded"; color="#c8ced4"; margin=10; bgcolor="#fcfdfe";
    k [shape=plaintext, label=<
      <TABLE BORDER="0" CELLBORDER="0" CELLSPACING="4" CELLPADDING="3">
        <TR><TD><TABLE BORDER="0" CELLBORDER="1" CELLSPACING="0" CELLPADDING="3" BGCOLOR="#cfe0f3" COLOR="#2a5d9f"><TR><TD><FONT POINT-SIZE="9">box</FONT></TD></TR></TABLE></TD>
            <TD ALIGN="LEFT"><FONT POINT-SIZE="9.5"><B>process</B> &#8212; has ports, runs every interval</FONT></TD></TR>
        <TR><TD><FONT POINT-SIZE="15">&#9711;</FONT></TD>
            <TD ALIGN="LEFT"><FONT POINT-SIZE="9.5"><B>store</B> &#8212; holds state, has no behaviour</FONT></TD></TR>
        <TR><TD><FONT POINT-SIZE="11">&#9472;&#9472;&#9472;</FONT></TD>
            <TD ALIGN="LEFT"><FONT POINT-SIZE="9.5"><B>place graph</B> &#8212; store contains store</FONT></TD></TR>
        <TR><TD><FONT POINT-SIZE="11">&#9476;&#9476;&#9476;</FONT></TD>
            <TD ALIGN="LEFT"><FONT POINT-SIZE="9.5"><B>wire</B> &#8212; a port bound to a store path</FONT></TD></TR>
      </TABLE>>];
  }
}
""",
}


def render():
    for name, src in DOT.items():
        (HERE / f"_{name}.dot").write_text(src)
        for fmt, extra in (("png", ["-Gdpi=150"]), ("svg", [])):
            subprocess.run(["dot", f"-T{fmt}", *extra, str(HERE / f"_{name}.dot"),
                            "-o", str(HERE / f"_{name}.{fmt}")], check=True)


def stitch_png():
    from PIL import Image
    a, b, k = (Image.open(HERE / f"_{n}.png").convert("RGBA") for n in ("s1", "s1b", "key"))
    k = k.resize((int(k.width * KEY_SCALE), int(k.height * KEY_SCALE)), Image.LANCZOS)
    pad = 26
    width = max(a.width, b.width) + 2 * pad
    out = Image.new("RGBA", (width, a.height + b.height + 3 * pad), "white")
    out.paste(a, (pad + (max(a.width, b.width) - a.width) // 2, pad), a)
    by = a.height + 2 * pad
    out.paste(b, (pad, by), b)
    out.paste(k, (pad + b.width + 40, by + (b.height - k.height) // 2), k)
    out.convert("RGB").save(HERE / "step1_bigraph.png")
    return out.size


def stitch_svg():
    """Nest the three panels in one parent <svg> at the same geometry."""
    def body(p):
        s = (HERE / p).read_text()
        return re.sub(r"(?s)^.*?<svg\b[^>]*>", "", s).rsplit("</svg>", 1)[0]

    def size(p):
        s = (HERE / p).read_text()
        return (float(re.search(r'width="([\d.]+)pt"', s).group(1)),
                float(re.search(r'height="([\d.]+)pt"', s).group(1)))

    (aw, ah), (bw, bh), (kw, kh) = (size(f"_{n}.svg") for n in ("s1", "s1b", "key"))
    pad = 13
    width, height = max(aw, bw) + 2 * pad, ah + bh + 3 * pad
    by = ah + 2 * pad
    svg = (
        '<?xml version="1.0" encoding="UTF-8"?>\n'
        f'<svg xmlns="http://www.w3.org/2000/svg" xmlns:xlink="http://www.w3.org/1999/xlink" '
        f'width="{width:.0f}pt" height="{height:.0f}pt" viewBox="0 0 {width:.0f} {height:.0f}">\n'
        '<rect width="100%" height="100%" fill="white"/>\n'
        f'<g transform="translate({pad + (max(aw, bw) - aw) / 2:.1f},{pad})">{body("_s1.svg")}</g>\n'
        f'<g transform="translate({pad},{by:.1f})">{body("_s1b.svg")}</g>\n'
        f'<g transform="translate({pad + bw + 20:.1f},{by + (bh - kh * KEY_SCALE) / 2:.1f}) '
        f'scale({KEY_SCALE})">{body("_key.svg")}</g>\n</svg>'
    )
    (HERE / "step1_bigraph.svg").write_text(svg)
    return width, height


if __name__ == "__main__":
    render()
    print("png", stitch_png())
    print("svg", stitch_svg())
    for f in HERE.glob("_*"):          # drop the per-panel intermediates
        f.unlink()
    print("wrote", HERE / "step1_bigraph.png", "and .svg")
