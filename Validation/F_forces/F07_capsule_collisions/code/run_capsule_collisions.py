"""F07 - `capsule_collisions` ("collisions_extended"; Java CollisionsCapsular).

MODES
    base and updated (the probe of F06 for each mode is reused).

GOAL
    Check the rod-only contact force. It shares the engine's rod pass with
    `collisions_complete` (F06) but (i) its strength is fixed at 100 (Java's
    `E = 100`; the `max_range` parameter is stored but not used) and (ii) it
    ignores spheres entirely.

SYSTEM
    The ten geometries of F06 (imported from F06's run script, so the two
    tests use the same configurations and the same independent closest-point
    prediction), in one 400 um periodic box; force capsule_collisions plus
    interactions. Rods radius 0.4, spine 2.0, equal caps; spheres r = 0.5.

PREDICTION
    Rod-rod geometries: exactly F06's prediction with k = 100.
    Any geometry with a sphere: no force at all.

    updated: "dynamics" viscosity eta = 1, temperature 0 (as F06).

MEASUREMENT / PASS
    One step from rest; base F = m_node dx / dt^2, updated the inverted
    mobility F = [g_par (dx.u) u + g_perp (dx - (dx.u) u)] / dt for a rod end
    node and 6 pi eta r dx / dt for a sphere (F06's `measure`). Non-degenerate rod-rod caps match
    to 1e-9 (relative); sphere geometries have |F| < 1e-12; sums are zero.

Run:  PYTHONPATH=$PWD python Validation/F_forces/F07_capsule_collisions/code/run_capsule_collisions.py
"""
from __future__ import annotations

import importlib.util
import pathlib
import sys

import numpy as np

HERE = pathlib.Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[2] / "common"))
import valkit as vk  # noqa: E402

_F06 = HERE.parents[1] / "F06_collisions_complete" / "code" / "run_collisions_complete.py"
_spec = importlib.util.spec_from_file_location("f06", _F06)
f06 = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(f06)

MODES = ("base", "updated")
DATA = FIGS = None              # data/<mode>, figures/<mode>; set in main
DT = f06.DT
TOL = 1e-9


def main():
    global DATA, FIGS
    mode = vk.current_mode(MODES)
    DATA, FIGS = vk.out_dirs(HERE.parent, mode)
    print(vk.banner(f"F07 capsule_collisions (mode {mode})"))
    f06.K = 100.0                      # capsule_collisions' fixed strength
    geos = f06.geometries()
    doc = vk.load_composite_doc(HERE / "composite.yaml")
    spec = vk.sim_config(doc)["spec"]
    vk.set_mode(doc, mode, f06.DYNAMICS if mode == "updated" else None)
    cells, owner = f06.build_cells(spec, geos)
    c = vk.build(doc)
    rec = vk.record(c, DT, DT, ["agent_positions", "agent_masses", "agent_ends"])

    def nodes(k):
        return [np.array(e) if e is not None else np.array([p])
                for e, p in zip(rec["agent_ends"][k], rec["agent_positions"][k])]
    n0, n1 = nodes(0), nodes(1)
    masses = rec["agent_masses"][0]
    rows, all_ok, plot = [], True, []
    for gi, (name, deg, bodies) in enumerate(geos):
        idx = [i for i, (g, _b) in enumerate(owner) if g == gi]
        measured = [f06.measure(n0[i], n1[i], mode, masses[i]) for i in idx]
        has_sphere = any(kind == "ball" for kind, _c, _a in bodies)
        if has_sphere:
            pred = [np.zeros_like(m) for m in measured]
            mag = max(np.abs(m).max() for m in measured)
            ok = mag < 1e-12
            err, status = mag, vk.verdict(ok)
        else:
            pred = f06.predict(bodies)
            scale = np.abs(np.concatenate(pred)).max()
            err = max(np.abs(m - p).max() for m, p in zip(measured, pred)) / scale
            total = np.abs(sum(m.sum(axis=0) for m in measured)).max() / scale
            ok = total < TOL and (deg or err < TOL)
            status = "reported (degenerate)" if deg else vk.verdict(ok)
        all_ok &= ok
        caps = [np.round(np.linalg.norm(m, axis=1), 4).tolist() for m in measured]
        print(f"{name:<16} {'sphere: expect 0' if has_sphere else 'rod-rod'}  "
              f"error {err:.1e}  caps |F| {caps}  {status}")
        plot.append((name, has_sphere, sum(np.linalg.norm(m, axis=1).sum() for m in measured),
                     sum(np.linalg.norm(p, axis=1).sum() for p in pred)))
        for bi, (m, p) in enumerate(zip(measured, pred)):
            for ni in range(len(m)):
                rows.append((name, deg, bi, ni, *m[ni], *p[ni]))
    vk.write_csv(DATA / "capsule_collisions_caps.csv",
                 ["geometry", "degenerate", "body", "node", "Fx", "Fy", "Fz",
                  "Fx_pred", "Fy_pred", "Fz_pred"], rows)

    plt = vk.plt
    fig, ax = plt.subplots(figsize=(8.5, 3.8))
    x = np.arange(len(plot))
    ax.bar(x - 0.2, [p[3] for p in plot], 0.4, color="0.75", edgecolor="0.4", label="predicted")
    ax.bar(x + 0.2, [p[2] for p in plot], 0.4, color=vk.COLORS[0], label="engine")
    ax.set_xticks(x)
    ax.set_xticklabels([p[0].replace(" ", "\n", 1) for p in plot], fontsize=8)
    ax.set_ylabel("total |force| on all nodes")
    ax.set_title(f"{mode}: capsule_collisions, rod-rod at strength 100, spheres ignored")
    ax.legend(frameon=False, fontsize=10)
    fig.tight_layout()
    vk.save(fig, FIGS / "capsule_collisions.svg")
    print(f"\nOVERALL: {vk.verdict(all_ok)}")
    return 0 if all_ok else 1


if __name__ == "__main__":
    raise SystemExit(main())
