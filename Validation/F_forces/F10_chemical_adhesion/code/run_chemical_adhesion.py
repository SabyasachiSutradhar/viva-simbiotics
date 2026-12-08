"""F10 - `chemical_adhesion`: adhesion only where matrix lies between cells.

GOAL
    Check the port extension `chemical_adhesion`: the Hill dependence on the
    local concentration, the linear fall-off with the surface gap, the
    cut-offs, and that the concentration is read MIDWAY between the two cells
    (not at either cell).

SYSTEM (composite.yaml, then edited per condition here)
    100 um periodic box; a static chemical field "eps" (no diffusion, no
    decay) on a 16^3 grid (6.25 um voxels); spheres r = 0.5 at rest; only
    chemical_adhesion acts, strength 2, half 1, range 1 um.
      (a) uniform field C in {0, 0.25, 1, 4}, hill in {1, 4}; 7 pairs at surface
          gaps -0.1 .. 1.1 um, 12 um apart;
      (b) a field rising along x, C = 0.1 + 0.05 * (voxel index), hill 1; pairs
          aligned along x at gap 0.4 um and placed at 12 positions, so the
          concentrations at the two cells and at the midpoint all differ.
    TIME_STEP 0.01 s.
    MODE: updated only (chemical_adhesion is a port extension; base refuses
    it). Dynamics: viscosity ETA = 1 pN s/um^2, temperature 0 (no noise).

PREDICTION (forces.rs, ChemicalAdhesion)
    For cells whose surface gap is 0 < g < range:
        C   = Shepard-interpolated concentration at the midpoint of the centres
        s   = strength * C^hill / (half^hill + C^hill)
        |F| = s (1 - g / range), attractive, along the line of centres.
    C for (b) is read with World.extracellular_concentration_interpolated
    (the same read the force uses); the test is that the force follows C at
    the midpoint and not C at either cell.

MEASUREMENT / PASS (updated)
    The overdamped update moves a sphere by dx = dt F / gamma in one step,
    gamma = 6 pi ETA r, so F = gamma dx / dt (T = 0: no noise). (a), (b): every force within 1e-9
    (relative to strength) of the prediction; pair forces sum to zero.
    (b) also reports how far the force would be off had it read C at a cell.

Run:  PYTHONPATH=$PWD python Validation/F_forces/F10_chemical_adhesion/code/run_chemical_adhesion.py
"""
from __future__ import annotations

import pathlib
import sys

import numpy as np

HERE = pathlib.Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[2] / "common"))
import valkit as vk  # noqa: E402

MODES = ("updated",)
ETA = 1.0                                   # pN s / um^2
DYNAMICS = {"viscosity": ETA, "temperature": 0.0}
DT = 0.01
R = 0.5
STRENGTH, HALF, RANGE = 2.0, 1.0, 1.0
N_VOX, BOX = 16, 100.0
TOL = 1e-9


def hill_s(c, hill):
    return STRENGTH * c**hill / (HALF**hill + c**hill) if c > 0 else 0.0


def run(pairs, hill, field):
    """pairs: list of (left centre, right centre). field: ('uniform', C) or
    ('gradient', fn(ix) -> C). Returns per-pair (F on left, F on right), world."""
    doc = vk.load_composite_doc(HERE / "composite.yaml")
    spec = vk.sim_config(doc)["spec"]
    spec["forces"][0]["hill"] = hill
    if field[0] == "uniform":
        spec["initial_chemicals"] = [{"chemical": "eps", "concentration": field[1]}]
    else:
        h = BOX / N_VOX
        centres = -BOX / 2 + h * (np.arange(N_VOX) + 0.5)
        spec["initial_chemicals"] = [
            {"chemical": "eps", "concentration": float(field[1](ix)),
             "position": [float(x), float(y), float(z)]}
            for ix, x in enumerate(centres) for y in centres for z in centres]
    spec["cells"] = [{"species": "ball", "position": list(map(float, p))}
                     for pair in pairs for p in pair]
    vk.set_mode(doc, "updated", dynamics=DYNAMICS)
    c = vk.build(doc)
    rec = vk.record(c, DT, DT, ["agent_positions"])
    x0, x1 = np.array(rec["agent_positions"][0]), np.array(rec["agent_positions"][1])
    gamma = vk.sphere_drag(ETA, np.array(vk.world_of(c).radii()))[:, None]
    f = vk.probe_force_overdamped(x0, x1, gamma, DT)
    return f[0::2], f[1::2], vk.world_of(c)


def main():
    mode = vk.current_mode(MODES)
    DATA, FIGS = vk.out_dirs(HERE.parent, mode)
    print(vk.banner(f"F10 chemical_adhesion (mode {mode})"))
    rows, all_ok = [], True
    gaps = np.array([-0.1, 0.1, 0.3, 0.5, 0.7, 0.9, 1.1])
    profiles = []
    for hill in (1.0, 4.0):
        for conc in (0.0, 0.25, 1.0, 4.0):
            pairs = [(np.array([-40.0 + 12 * i, 0, 0]), np.array([-40.0 + 12 * i + 2 * R + g, 0, 0]))
                     for i, g in enumerate(gaps)]
            fl, fr, _w = run(pairs, hill, ("uniform", conc))
            s = hill_s(conc, hill)
            pred = np.where((gaps > 0) & (gaps < RANGE), s * (1 - gaps / RANGE), 0.0)
            meas = fl[:, 0]                          # left cell pulled to +x
            err = max(np.abs(meas - pred).max(), np.abs(fl[:, 1:]).max(),
                      np.abs(fl + fr).max()) / STRENGTH
            ok = err < TOL
            all_ok &= ok
            print(f"(a) hill {hill:g} C {conc:<5} s = {s:.6f}: max error {err:.1e}  {vk.verdict(ok)}")
            profiles.append((hill, conc, s, gaps, meas))
            for g, m, p in zip(gaps, meas, pred):
                rows.append(("uniform", hill, conc, g, "", "", "", m, p))

    # (b) gradient along x
    grad = lambda ix: 0.1 + 0.05 * ix        # noqa: E731
    g = 0.4
    xs = np.linspace(-40.0, 40.0, 12)
    pairs = [(np.array([x, 0.0, 0.0]), np.array([x + 2 * R + g, 0.0, 0.0])) for x in xs]
    fl, fr, w = run(pairs, 1.0, ("gradient", grad))
    err_mid, err_left, err_right, grads = 0.0, 0.0, 0.0, []
    for (pl, pr), f in zip(pairs, fl[:, 0]):
        mid = 0.5 * (pl + pr)
        c_mid = w.extracellular_concentration_interpolated("eps", tuple(mid))
        c_l = w.extracellular_concentration_interpolated("eps", tuple(pl))
        c_r = w.extracellular_concentration_interpolated("eps", tuple(pr))
        p_mid = hill_s(c_mid, 1.0) * (1 - g / RANGE)
        p_l = hill_s(c_l, 1.0) * (1 - g / RANGE)
        p_r = hill_s(c_r, 1.0) * (1 - g / RANGE)
        err_mid = max(err_mid, abs(f - p_mid) / STRENGTH)
        err_left = max(err_left, abs(f - p_l) / max(p_mid, 1e-300))
        err_right = max(err_right, abs(f - p_r) / max(p_mid, 1e-300))
        grads.append((mid[0], c_l, c_mid, c_r, f, p_mid))
        rows.append(("gradient", 1.0, c_mid, g, c_l, c_r, mid[0], f, p_mid))
    newton = np.abs(fl + fr).max() / STRENGTH
    ok = err_mid < TOL and newton < TOL
    all_ok &= ok
    print(f"(b) gradient: force vs C at the midpoint, max error {err_mid:.1e}; "
          f"had it read C at the left cell it would be off by up to {err_left:.2%}, "
          f"at the right cell {err_right:.2%}  {vk.verdict(ok)}")

    vk.write_csv(DATA / "chemical_adhesion.csv",
                 ["field", "hill", "C_or_C_mid", "gap", "C_left", "C_right", "x_mid",
                  "F_engine", "F_predicted"], rows)

    plt = vk.plt
    fig, (a, b, c3) = plt.subplots(1, 3, figsize=(13, 3.8))
    cc = np.logspace(-2, 1.5, 100)
    for k, hill in enumerate((1.0, 4.0)):
        a.semilogx(cc, [hill_s(x, hill) for x in cc], "-", color=vk.COLORS[k], lw=1.1,
                   label=f"hill = {hill:g}")
        pts = [(conc, s_meas[3] / (1 - 0.5 / RANGE)) for h, conc, _s, _g, s_meas in profiles
               if h == hill and conc > 0]
        a.semilogx([p[0] for p in pts], [p[1] for p in pts], "o", mfc="none", color=vk.COLORS[k])
    a.set_xlabel("concentration C")
    a.set_ylabel("s = strength C$^h$/(half$^h$ + C$^h$)")
    a.set_title("Hill dependence (from gap 0.5)")
    a.legend(frameon=False, fontsize=10)
    gg = np.linspace(-0.15, 1.15, 200)
    for k, (hill, conc, s, gp, meas) in enumerate([p for p in profiles if p[0] == 1.0]):
        b.plot(gg, np.where((gg > 0) & (gg < RANGE), s * (1 - gg / RANGE), 0), "-",
               color=vk.COLORS[k], lw=1.1, label=f"C = {conc:g}")
        b.plot(gp, meas, "o", mfc="none", color=vk.COLORS[k])
    b.set_xlabel("surface gap (um)")
    b.set_ylabel("attraction")
    b.set_title("gap dependence (hill 1)")
    b.legend(frameon=False, fontsize=9)
    gr = np.array(grads)
    c3.plot(gr[:, 0], gr[:, 4], "o", mfc="none", color=vk.COLORS[0], label="engine")
    c3.plot(gr[:, 0], gr[:, 5], "-", color="k", lw=1, label="C at midpoint")
    c3.plot(gr[:, 0], [hill_s(x, 1) * (1 - g / RANGE) for x in gr[:, 1]], ":", color=vk.COLORS[1],
            label="C at left cell")
    c3.plot(gr[:, 0], [hill_s(x, 1) * (1 - g / RANGE) for x in gr[:, 3]], "--", color=vk.COLORS[2],
            label="C at right cell")
    c3.set_xlabel("x of the pair's midpoint (um)")
    c3.set_ylabel("attraction")
    c3.set_title("field rising along x")
    c3.legend(frameon=False, fontsize=9)
    fig.tight_layout()
    vk.save(fig, FIGS / "chemical_adhesion.svg")
    print(f"\nOVERALL: {vk.verdict(all_ok)}")
    return 0 if all_ok else 1


if __name__ == "__main__":
    raise SystemExit(main())
