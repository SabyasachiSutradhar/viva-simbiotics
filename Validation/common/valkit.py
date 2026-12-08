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


# --------------------------------------------------------------------------
# composites: every validation runs the engine as a process-bigraph composite
# --------------------------------------------------------------------------
# Each validation folder holds `code/composite.yaml`: one SimbioticsProcess
# whose `spec` is the exact initial system (cells placed explicitly), wired
# to a `stores` dict. A run script loads it, optionally edits the spec for
# one condition of a sweep (`load_composite_doc` + plain dict edits), builds
# the Composite and steps it with `record`, which snapshots chosen stores
# after every interval. Nothing else touches the Rust World.

import copy as _copy

import yaml as _yaml


def load_composite_doc(path):
    """The composite YAML as a dict (edit it, then pass it to `build`)."""
    return _yaml.safe_load(pathlib.Path(path).read_text())


def sim_config(doc, name="simbiotics"):
    """The SimbioticsProcess config inside a composite doc (for edits)."""
    return doc["state"][name]["config"]


def build(doc):
    """A process-bigraph Composite from a composite doc (deep-copied)."""
    import process_bigraph as pb
    from viva_simbiotics.core import build_core
    return pb.Composite({"state": _copy.deepcopy(doc["state"])}, core=build_core())


def record(composite, t_end, every, keys, name="simbiotics"):
    """Run until the World reaches `t_end`, in composite chunks of `every` s
    (= the process interval); snapshot `keys` of the stores at t = 0 and
    after each chunk that advanced the World.

    process-bigraph keeps its own float clock and now and then skips one
    process update at a chunk boundary (e.g. at t = 0.1 with interval 0.01),
    so the chunk index is NOT a step index. Each snapshot therefore carries
    the World's own `step` count and `time`; analyses use those.

    Returns {"time": array, "step": int array, key: list of snapshots}."""
    proc = composite.state[name]["instance"]
    w = proc.world
    first = proc._readout()                      # stores fill on the first update
    out = {"time": [float(w.time())], "step": [int(w.step_count())]}
    out.update({k: [_copy.deepcopy(first[k])] for k in keys})
    stores = composite.state["stores"]
    dt = w.dt()
    while w.time() + 0.5 * dt < t_end:
        before = w.step_count()
        composite.run(every)
        if w.step_count() == before:
            continue
        out["time"].append(float(w.time()))
        out["step"].append(int(w.step_count()))
        for k in keys:
            out[k].append(_copy.deepcopy(stores[k]))
    out["time"] = np.array(out["time"])
    out["step"] = np.array(out["step"])
    return out


def world_of(composite, name="simbiotics"):
    """The SimbioticsProcess's World, read-only use (e.g. dt, masses)."""
    return composite.state[name]["instance"].world


def probe_force(x0, x1, mass, dt):
    """Force on a node from its first step out of rest.

    The engine's update is x1 = x0 + dt*v0 + dt^2 F/m and v1 = (x1 - x0)/dt.
    With v0 = 0 every velocity-dependent force (friction, drag) is zero on
    that step, so F = m (x1 - x0) / dt^2 isolates the position-dependent
    force exactly."""
    return mass * (np.asarray(x1, float) - np.asarray(x0, float)) / dt**2


def reference_trajectory(x0, v0, mass, force, dt, n):
    """The engine's integrator in numpy, for one body:
    x <- x + dt v + dt^2 F(x, v)/m,  v <- (x_new - x)/dt.
    `force(x, v)` returns the total force. Returns (x, v) arrays (n+1, 3)."""
    x = np.zeros((n + 1, 3))
    v = np.zeros((n + 1, 3))
    x[0], v[0] = x0, v0
    for i in range(n):
        x[i + 1] = x[i] + dt * v[i] + dt * dt * np.asarray(force(x[i], v[i])) / mass
        v[i + 1] = (x[i + 1] - x[i]) / dt
    return x, v


def verdict(ok):
    return "PASS" if ok else "FAIL"


# --------------------------------------------------------------------------
# model modes: "base" (Java Simbiotics) and "updated" (overdamped dynamics)
# --------------------------------------------------------------------------
# Every case runs in one or both modes. A run script declares the modes it
# supports in a module-level line `MODES = ("base", "updated")` (run_all.py
# reads it), takes the mode from `--mode` or the VALIDATION_MODE environment
# variable (default "base"), and writes to data/<mode>/ and figures/<mode>/.
#
# base:    Newtonian x' = x + dt v + dt^2 F/m (Java), sphere mass pi r^3
#          (Java's integer 4/3 = 1), Java rod division, no port extensions.
# updated: overdamped x' = x + dt M F + thermal noise, M = 1/gamma for a
#          sphere (gamma = 6 pi eta r) and uu/g_par + (I-uu)/g_perp for a rod
#          end node (slender-body drag, half per node); noise variance
#          2 kT dt / gamma; buoyant weight delta_rho V g 1e-6 pN along -y;
#          the forces brownian, friction, stokes_law, random_walk, gravity and
#          rod_drag_anisotropy are refused (the "dynamics" block replaces them).

import os as _os
import sys as _sys

MODE_CHOICES = ("base", "updated")
BOLTZMANN = 1.380649e-5          # pN um / K
UPDATED_FORBIDDEN = ("brownian", "friction", "stokes_law", "stokes", "random_walk",
                     "gravity", "rod_drag_anisotropy")


def current_mode(supported=MODE_CHOICES):
    """The mode of this run: `--mode X` on the command line, else the
    VALIDATION_MODE environment variable, else "base". Exits (code 0, with a
    SKIP line) if the case does not support it."""
    mode = _os.environ.get("VALIDATION_MODE", "base")
    if "--mode" in _sys.argv:
        mode = _sys.argv[_sys.argv.index("--mode") + 1]
    if mode not in MODE_CHOICES:
        raise SystemExit(f"unknown mode {mode!r}; use one of {MODE_CHOICES}")
    if mode not in supported:
        print(f"SKIP: this case does not run in mode {mode!r} (supports {supported})")
        raise SystemExit(0)
    return mode


def out_dirs(case_dir, mode):
    """(data_dir, figures_dir) for a mode, created if needed."""
    case_dir = pathlib.Path(case_dir)
    d, f = case_dir / "data" / mode, case_dir / "figures" / mode
    d.mkdir(parents=True, exist_ok=True)
    f.mkdir(parents=True, exist_ok=True)
    return d, f


def set_mode(doc, mode, dynamics=None, name="simbiotics"):
    """Put the mode (and, for "updated", the dynamics block) into the
    composite's spec. In updated mode the Java drag/noise/gravity forces are
    removed from the force list (the dynamics block replaces them); pass
    `dynamics` = {"viscosity": ..., "temperature": ..., "delta_rho": ...}."""
    spec = sim_config(doc, name)["spec"]
    spec["mode"] = mode
    if mode == "updated":
        if dynamics is None:
            raise ValueError("updated mode needs a dynamics block")
        spec["dynamics"] = dict(dynamics)
        spec["forces"] = [f for f in spec.get("forces", [])
                          if f.get("type", f.get("id")) not in UPDATED_FORBIDDEN]
    else:
        spec.pop("dynamics", None)
    return doc


def kT(temperature=298.15):
    return BOLTZMANN * temperature


def sphere_mass_mode(radius, mode):
    """A sphere's engine mass in a mode: pi r^3 in base (Java), (4/3) pi r^3
    in updated."""
    return (1.0 if mode == "base" else 4.0 / 3.0) * np.pi * radius ** 3


def cap_factor(mode):
    """End-cap volume factor: 1 in base (Java's (4/3) is integer division),
    4/3 in updated (the true sphere and capsule)."""
    return 1.0 if mode == "base" else 4.0 / 3.0


def rod_volume(r, length, mode):
    """A rod's engine volume (= mass at density 1): pi r^2 (L + c r) with
    c = cap_factor(mode), i.e. pi r^2 (L + r) in base, pi r^2 (L + 4r/3) in
    updated."""
    return np.pi * r * r * (length + cap_factor(mode) * r)


def rod_length_from_mass(m, r, mode, rho=1.0):
    """Inverse of rod_volume (Rod::set_mass): L = m / (rho pi r^2) - c r."""
    return m / (rho * np.pi * r * r) - cap_factor(mode) * r


def sphere_drag(eta, r):
    """Stokes drag 6 pi eta r."""
    return 6.0 * np.pi * eta * r


def rod_cap_drag(eta, r, spine):
    """(gamma_par, gamma_perp) of ONE end node of a rod (slender body, Tirado
    & Garcia de la Torre; half of the rod's drag). Same formula as the engine
    (`crates/simbiotics-core/src/drag.rs`), written out independently."""
    L = max(spine, 0.0) + 2.0 * r
    p = L / (2.0 * r)
    if p < 1.5:
        v = np.pi * r * r * max(spine, 0.0) + 4.0 / 3.0 * np.pi * r ** 3
        g = sphere_drag(eta, (3.0 * v / (4.0 * np.pi)) ** (1.0 / 3.0)) / 2.0
        return g, g
    nu_par = -0.207 + 0.980 / p - 0.133 / p ** 2
    nu_perp = 0.839 + 0.185 / p + 0.233 / p ** 2
    g_par = 2.0 * np.pi * eta * L / (np.log(p) + nu_par)
    g_perp = 4.0 * np.pi * eta * L / (np.log(p) + nu_perp)
    return g_par / 2.0, g_perp / 2.0


def probe_force_overdamped(x0, x1, drag, dt):
    """Updated mode, temperature 0: F = gamma (x1 - x0) / dt (one step of
    x' = x + dt F / gamma) for an isotropic node."""
    return drag * (np.asarray(x1, float) - np.asarray(x0, float)) / dt
