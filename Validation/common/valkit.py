"""valkit - shared helpers for the Simbiotics validation suite.

Every validation in this folder follows the same four steps:

    1. build the smallest model that isolates ONE process
    2. generate data with Python and write it to CSV
    3. plot, and compare against an independent analytic prediction
    4. write up goal / method / result / conclusion

This module holds only what is common to all of them: a consistent plot
style, SVG output, CSV helpers, and the mean-squared-displacement machinery.
Nothing here knows about any particular validation.

Units convention for the whole suite: micrometres and SECONDS.
"""
from __future__ import annotations

import csv
import logging
import pathlib

import matplotlib
matplotlib.use("Agg")
import matplotlib.pyplot as plt
import numpy as np

# --------------------------------------------------------------------------
# plot style: editable SVG (text stays text, not outlines)
# --------------------------------------------------------------------------
# House style for the suite:
#   * every panel is BOXED (all four spines drawn)
#   * ticks point INWARD, on all four sides
#   * labels are Arial 12
#
# Arial is named first in the family list and `svg.fonttype: "none"` keeps text
# as text, so the SVG carries `font-family: 'Arial', ...` and renders in real
# Arial wherever Arial is installed (and stays editable). Liberation Sans is
# listed next as the fallback for machines without Arial: it is metrically
# identical to Arial, so the layout is the same either way.
FONT_STACK = ["Arial", "Liberation Sans", "Helvetica", "DejaVu Sans"]
LABEL_SIZE = 12

plt.rcParams.update({
    "svg.fonttype": "none",        # keep text editable in Illustrator/Inkscape
    "font.family": FONT_STACK,
    "font.size": LABEL_SIZE,
    "axes.titlesize": LABEL_SIZE,
    "figure.titlesize": LABEL_SIZE,
    "axes.labelsize": LABEL_SIZE,
    "xtick.labelsize": LABEL_SIZE,
    "ytick.labelsize": LABEL_SIZE,
    "legend.fontsize": LABEL_SIZE - 2,
    # math text ($\mu$m etc.) in the same family, so a label does not mix fonts
    "mathtext.fontset": "custom",
    "mathtext.rm": "Arial:regular",
    "mathtext.it": "Arial:italic",
    "mathtext.bf": "Arial:bold",
    "mathtext.sf": "Arial:regular",
    "mathtext.default": "regular",
    # boxed panels
    "axes.spines.top": True,
    "axes.spines.right": True,
    "axes.spines.bottom": True,
    "axes.spines.left": True,
    "axes.linewidth": 0.9,
    # ticks inward, on all four sides
    "xtick.direction": "in",
    "ytick.direction": "in",
    "xtick.top": True,
    "ytick.right": True,
    "xtick.major.size": 4.5,
    "ytick.major.size": 4.5,
    "xtick.minor.size": 2.5,
    "ytick.minor.size": 2.5,
    "xtick.major.width": 0.9,
    "ytick.major.width": 0.9,
    "xtick.minor.visible": True,
    "ytick.minor.visible": True,
    "xtick.minor.top": True,
    "ytick.minor.right": True,
    "axes.grid": False,
    "legend.frameon": False,
    "lines.linewidth": 1.4,
    "figure.dpi": 110,
})

# Arial is usually absent on Linux; the fallback is metrically identical, so
# the substitution warning is noise.
import warnings  # noqa: E402
warnings.filterwarnings("ignore", message=".*Font family 'Arial' not found.*")
logging.getLogger("matplotlib.font_manager").setLevel(logging.ERROR)

#: colour-blind-safe qualitative palette (Okabe-Ito)
COLORS = ["#0072B2", "#D55E00", "#009E73", "#CC79A7", "#E69F00", "#56B4E9", "#000000"]
MEASURED, PREDICTED = "#0072B2", "#D55E00"


_SVG_FAMILY = ", ".join(f"'{f}'" for f in FONT_STACK)


def _normalise_svg_fonts(svg_path):
    r"""Make every text element in the SVG name the Arial stack.

    Matplotlib writes the font family it actually RESOLVED. On a machine
    without Arial installed, math text ($\mu$m, superscripts) therefore comes
    out as the fallback's name, so a delivered SVG could mix 'Arial' and
    'Liberation Sans'. Rewriting the resolved fallbacks back to the full stack
    keeps the file consistent and lets it render in real Arial on any machine
    that has it. Purely cosmetic: it touches font-family declarations only."""
    text = svg_path.read_text()
    for fallback in FONT_STACK[1:]:
        text = text.replace(f"font-family: '{fallback}'", f"font-family: {_SVG_FAMILY}")
        text = text.replace(f'font-family="{fallback}"', f'font-family="{FONT_STACK[0]}"')
    svg_path.write_text(text)


def save(fig, path, also_png=True):
    """Write an editable SVG (and a PNG for quick viewing)."""
    path = pathlib.Path(path)
    path.parent.mkdir(parents=True, exist_ok=True)
    svg = path.with_suffix(".svg")
    fig.savefig(svg, bbox_inches="tight")
    _normalise_svg_fonts(svg)
    if also_png:
        fig.savefig(path.with_suffix(".png"), bbox_inches="tight", dpi=150)
    plt.close(fig)
    return svg


def write_csv(path, header, rows):
    path = pathlib.Path(path)
    path.parent.mkdir(parents=True, exist_ok=True)
    with open(path, "w", newline="") as fh:
        w = csv.writer(fh)
        w.writerow(header)
        w.writerows(rows)
    return path


def read_csv(path):
    """-> (header, ndarray of floats)."""
    with open(path) as fh:
        r = csv.reader(fh)
        header = next(r)
        data = np.array([[float(v) for v in row] for row in r])
    return header, data


# --------------------------------------------------------------------------
# mean squared displacement
# --------------------------------------------------------------------------
def tamsd(positions, lags):
    """Time-averaged MSD of one trajectory, at the given integer lags.

    positions : (n_times, 3)
    Averaging over every available time origin is valid for a stationary,
    ergodic process and is far more precise than using t = 0 alone: a
    trajectory of n points supplies n - k origins for lag k.
    """
    p = np.asarray(positions, dtype=float)
    out = np.empty(len(lags))
    for i, k in enumerate(lags):
        d = p[k:] - p[:-k] if k else np.zeros_like(p)
        out[i] = (d ** 2).sum(axis=1).mean()
    return out


def tamsd_per_axis(positions, lags):
    """As `tamsd`, but returns (n_lags, 3) - one column per axis.

    Use it to test isotropy: the three columns must agree within noise."""
    p = np.asarray(positions, dtype=float)
    out = np.empty((len(lags), 3))
    for i, k in enumerate(lags):
        d = p[k:] - p[:-k] if k else np.zeros_like(p)
        out[i] = (d ** 2).mean(axis=0)
    return out


def fit_slope(x, y, through_origin=True):
    """Least-squares slope. MSD(t) = slope * t, so D = slope / (2 * n_dim)."""
    x, y = np.asarray(x, float), np.asarray(y, float)
    if through_origin:
        return float((x @ y) / (x @ x))
    return float(np.polyfit(x, y, 1)[0])


def diffusion_from_msd(lag_times, msd, n_dim=3, through_origin=True):
    """D from MSD = 2 * n_dim * D * t."""
    return fit_slope(lag_times, msd, through_origin) / (2 * n_dim)


# --------------------------------------------------------------------------
# the engine's own predictions, derived from how the port implements the forces
# --------------------------------------------------------------------------
def predicted_D(brownian_B, drag_c, dt=None):
    """Long-time self-diffusion of a free cell under `brownian` + `friction`.

    Derivation (see 01_diffusion/WRITEUP.md). The port integrates with
    semi-implicit Euler,

        v[n+1] = v[n] + (dt/m) * (F_B - c*v[n])
        x[n+1] = x[n] + dt * v[n+1]

    so v is an AR(1) process with coefficient a = 1 - c*dt/m. With a per-axis
    force variance s2, summing the velocity autocovariance gives

        D = dt * s2 / (2 c^2)

    and the port draws each force component uniformly on [-B/sqrt(dt),
    +B/sqrt(dt)], so s2 = B^2/(3 dt) and

        D = B^2 / (6 c^2)

    independent of dt, of the cell's mass and therefore of its radius.
    """
    return brownian_B ** 2 / (6.0 * drag_c ** 2)


def momentum_relaxation_time(mass, drag_c):
    """tau = m/c. Below this the walk is ballistic, above it diffusive.

    A sphere's mass is (4/3) pi r^3 (density 1), so tau grows as r^3 and the
    diffusive fit must start well beyond it."""
    return mass / drag_c


def sphere_mass(radius):
    """A sphere's mass, m = (4/3) pi r^3.

    This is the volume-consistent convention: the engine's default
    PORT_SPHERE_MASS_PREFACTOR is 4/3, so mass == volume and density == 1.
    (Java computes `(4/3) * PI * r^3` with integer `4/3`, i.e. 1, giving
    pi * r^3 and an implied density of 3/4; set the constant to 1.0 to
    reproduce that.)"""
    return 4.0 / 3.0 * np.pi * radius ** 3


def sphere_volume(radius):
    """V = (4/3) pi r^3."""
    return 4.0 / 3.0 * np.pi * radius ** 3


# --------------------------------------------------------------------------
# misc
# --------------------------------------------------------------------------
def rel_err(measured, predicted):
    return (measured - predicted) / predicted


def fmt_pct(x):
    return f"{100 * x:+.1f}%"


def banner(title, width=78):
    line = "=" * width
    return f"\n{line}\n{title}\n{line}"
