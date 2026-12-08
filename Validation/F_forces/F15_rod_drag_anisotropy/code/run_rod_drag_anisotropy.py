"""F15 - `rod_drag_anisotropy` is retired: both modes refuse it.

GOAL
    `rod_drag_anisotropy` was a port extension (Ridges: factor 2; the
    user's model: factor 1.3) that gave a rod friction gamma along its axis
    and factor * gamma across it, on top of Java's Newtonian update. It is
    now refused in BOTH modes:
      base:    it is a port extension, not in Java Simbiotics;
      updated: the overdamped dynamics gives every rod end node slender-body
               drag (g_par along the axis, g_perp across it) computed from
               the viscosity and the rod's size, with thermal noise that
               matches it, so a hand-set factor is no longer needed.
    This case checks the refusal in each mode and, in updated, the drag
    ratio that replaces the old factor for the user's rod.

SYSTEM (composite.yaml)
    400 um periodic box; one rod, radius 0.4 um, spine 2.0 um (length
    L = 2.8 um, aspect ratio p = L / 2r = 3.5), lying along x. The
    composite lists friction, rod_drag_anisotropy (factor 2), gravity and
    interactions. TIME_STEP 0.01 s.
      base:    the composite as is.
      updated: vk.set_mode(doc, "updated", dynamics) strips the refused
               forces, so rod_drag_anisotropy is put back explicitly.
               Dynamics: viscosity 1 pN s/um^2 (the drag ratio does not depend
               on it; water, 1e-3, would make the 200 pN/um spine spring
               unstable at dt 0.01), temperature 0.
    Updated also runs one step of a rod at 45 deg in the x-y plane pulled by
    its buoyant weight (delta_rho 1e5 kg/m^3, temperature 0, no anisotropy
    force) to see the built-in anisotropy in the engine's motion.

PREDICTION
    1. Loading fails in each mode with an error that names
       'rod_drag_anisotropy'.
    2. Slender-body drag of one rod end node (Tirado and Garcia de la
       Torre, half of the rod's drag; vk.rod_cap_drag):
         g_par  = (1/2) 2 pi eta L / (ln p + nu_par),
         g_perp = (1/2) 4 pi eta L / (ln p + nu_perp),
         nu_par  = -0.207 + 0.980/p - 0.133/p^2,
         nu_perp =  0.839 + 0.185/p + 0.233/p^2.
       At p = 3.5 the ratio g_perp/g_par = 1.2155 (independent of eta),
       against the old factor 1.3 (7 % more anisotropic than the physics)
       and Ridges' 2.
    3. A rod at 45 deg pulled straight down by W moves dx = dt M W with
       M = uu/g_par + (I - uu)/g_perp; the step's component along the axis
       over the component across it is g_perp/g_par.

MEASUREMENT / PASS
    1. The build raises, and the message contains 'rod_drag_anisotropy'.
    2. |g_perp/g_par - 1.2155| < 1e-4.
    3. (updated) the measured ratio equals g_perp/g_par within 1e-9.
    The dynamic test (rod diffusion along and across its axis at T > 0) is
    in Validation/U_updated/U02_rod_diffusion.

Run:  PYTHONPATH=$PWD python Validation/F_forces/F15_rod_drag_anisotropy/code/run_rod_drag_anisotropy.py --mode base|updated
"""
from __future__ import annotations

import pathlib
import sys

import numpy as np

HERE = pathlib.Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[2] / "common"))
import valkit as vk  # noqa: E402

MODES = ("base", "updated")
DT = 0.01
R, SPINE = 0.4, 2.0
ETA = 1.0                                    # pN s / um^2 (keeps the spine spring stable at dt 0.01)
RATIO_EXPECTED = 1.2155
OLD_FACTOR = 1.3
RIDGES_FACTOR = 2.0
FORCE = {"type": "rod_drag_anisotropy", "perpendicular_factor": 2.0}


def load_error(mode):
    """Try to build the composite with rod_drag_anisotropy in `mode`; the
    error message, or None if it loaded."""
    doc = vk.load_composite_doc(HERE / "composite.yaml")
    if mode == "updated":
        vk.set_mode(doc, "updated", dynamics={"viscosity": ETA, "temperature": 0.0})
        vk.sim_config(doc)["spec"]["forces"].insert(0, dict(FORCE))
    else:
        vk.set_mode(doc, "base")
    try:
        vk.build(doc)
    except Exception as e:                   # the loader raises ValueError
        return f"{type(e).__name__}: {e}"
    return None


def pulled_step(angle_deg=45.0, delta_rho=1.0e5):
    """Updated, T = 0: one step of a rod at `angle_deg` in the x-y plane
    pulled down by its buoyant weight. Returns (dx along axis, dx across)."""
    doc = vk.load_composite_doc(HERE / "composite.yaml")
    vk.set_mode(doc, "updated", dynamics={"viscosity": ETA, "temperature": 0.0,
                                          "delta_rho": delta_rho})
    t = np.radians(angle_deg)
    u = np.array([np.cos(t), np.sin(t), 0.0])
    vk.sim_config(doc)["spec"]["cells"] = [{"species": "rod", "position": [0.0, 0.0, 0.0],
                                            "orientation": u.tolist()}]
    comp = vk.build(doc)
    rec = vk.record(comp, DT, DT, ["agent_ends"])
    e0, e1 = np.array(rec["agent_ends"][0][0]), np.array(rec["agent_ends"][1][0])
    u0 = (e0[1] - e0[0]) / np.linalg.norm(e0[1] - e0[0])
    dx = (e1 - e0).mean(axis=0)
    along = abs(dx @ u0)
    across = np.linalg.norm(dx - (dx @ u0) * u0)
    return along, across


def main():
    mode = vk.current_mode(MODES)
    DATA, FIGS = vk.out_dirs(HERE.parent, mode)
    print(vk.banner(f"F15 rod_drag_anisotropy retired (mode {mode})"))
    rows, all_ok = [], True

    # 1. refusal
    msg = load_error(mode)
    ok = msg is not None and "rod_drag_anisotropy" in msg
    all_ok &= ok
    print(f"1. loading a model with rod_drag_anisotropy in mode {mode}: "
          f"{'refused' if msg else 'LOADED'}\n   message: {msg}\n   {vk.verdict(ok)}")
    rows.append(("refusal", mode, "refused" if msg else "loaded", msg or "", vk.verdict(ok)))

    # 2. built-in ratio (formula; same in both modes, but only used in updated)
    g_par, g_perp = vk.rod_cap_drag(ETA, R, SPINE)
    ratio = g_perp / g_par
    p = (SPINE + 2 * R) / (2 * R)
    ok = abs(ratio - RATIO_EXPECTED) < 1e-4
    all_ok &= ok
    print(f"2. slender-body drag of one end node (eta {ETA:g}, r {R}, spine {SPINE}, p = {p:.2f}): "
          f"g_par = {g_par:.4e}, g_perp = {g_perp:.4e} pN s/um; g_perp/g_par = {ratio:.4f} "
          f"(expected {RATIO_EXPECTED}; old factor {OLD_FACTOR}, Ridges {RIDGES_FACTOR:g})  "
          f"{vk.verdict(ok)}")
    rows.append(("ratio", mode, f"{ratio:.6f}", f"old {OLD_FACTOR}, Ridges {RIDGES_FACTOR}",
                 vk.verdict(ok)))

    # 3. the engine's motion shows the same ratio (updated only)
    if mode == "updated":
        along, across = pulled_step()
        meas = along / across
        ok = abs(meas - ratio) < 1e-9 * ratio
        all_ok &= ok
        print(f"3. rod at 45 deg pulled down, one step: dx along axis {along:.6e}, across "
              f"{across:.6e} um; ratio {meas:.10f} vs g_perp/g_par {ratio:.10f}  {vk.verdict(ok)}")
        rows.append(("one-step ratio", mode, f"{meas:.10f}", f"{ratio:.10f}", vk.verdict(ok)))

    vk.write_csv(DATA / "rod_drag_anisotropy.csv",
                 ["check", "mode", "result", "detail", "verdict"], rows)

    plt = vk.plt
    fig, ax = plt.subplots(figsize=(5.4, 3.9))
    ps = np.linspace(1.5, 12.0, 300)
    rr = []
    for q in ps:
        spine = 2 * R * q - 2 * R
        a, b = vk.rod_cap_drag(ETA, R, spine)
        rr.append(b / a)
    ax.plot(ps, rr, "-", color=vk.COLORS[0], lw=1.2, label="slender body g$_\\perp$/g$_\\parallel$")
    ax.plot([p], [ratio], "o", color=vk.COLORS[0], ms=6)
    ax.annotate(f"this rod, p = {p:.1f}: {ratio:.4f}", (p, ratio), xytext=(5.0, 1.08),
                fontsize=9, arrowprops=dict(arrowstyle="-", color="0.5", lw=0.8))
    ax.axhline(OLD_FACTOR, color=vk.COLORS[1], lw=1.0, ls="--", label=f"old factor {OLD_FACTOR}")
    ax.axhline(RIDGES_FACTOR, color=vk.COLORS[2], lw=1.0, ls=":", label=f"Ridges factor {RIDGES_FACTOR:g}")
    ax.set_xlabel("aspect ratio p = L / 2r")
    ax.set_ylabel("drag across / drag along the axis")
    ax.set_title(f"rod_drag_anisotropy retired (mode {mode})")
    ax.set_ylim(1.0, 2.1)
    ax.legend(frameon=False, fontsize=9, loc="upper left")
    fig.tight_layout()
    vk.save(fig, FIGS / "rod_drag_anisotropy.svg")
    print(f"\nOVERALL: {vk.verdict(all_ok)}")
    return 0 if all_ok else 1


if __name__ == "__main__":
    raise SystemExit(main())
