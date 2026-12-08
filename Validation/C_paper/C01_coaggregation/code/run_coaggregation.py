"""C01 - Bacterial coaggregation in a fluid (Naylor et al. 2017, ACS Synth Biol
6:1194, Fig 5a, 5d/e), BASE mode, rebuilt on the authors' Java sweep scripts.

GOAL
    Run, in the Rust port's base mode, exactly the single-species aggregation
    sweep the authors wrote in Java
      simbiotics-1.1/src/simbiotics/library/models/casestudies/coaggregation/
        tests/sweep/COAGGREGATION_nk{10,20,30}_r{3p5,4}.java        (10 000 cells)
        tests/density_sweep/COAGGREGATION_nk{..}_r{..}_d{0p5,4}.java (5 000, 40 000)
    read the optical density the way those scripts did (OD600Exporter), and
    compare the trends with what the paper states for Fig 5a and Fig 5d/e.

SYSTEM (composite.yaml = nk20_r4 at full scale; edited per run)
    Exactly as in the scripts (all 18 differ only in K, range and count):
      world 182 x 182 x 182 um; CyclicalBoundary on x and z, y left at Java's
      default (SolidBoundary on both faces); TIME_STEP 0.01 s,
      COLLISION_SPRING_CONSTANT 80, SPAWN_BOUNDARY_MARGIN 0;
      StandardPhysics(Collisions, Gravity(0.1), Interactions, Brownian(2.0),
      Friction(2)); interaction a-b SpringMechanism(60, 20) (inert here: one
      species, adhesin_a only); species "strep" = Sphere(1.0) with behaviours
      NonSpecific(p_adhesion 100, range_factor R, strep_strep_k K) and
      CellAdhesion(adhesin_a). NonSpecific.spring_constant is never set in the
      scripts (Java default 0); the behaviour overwrites it with strep_strep_k
      for strep-strep pairs, so every pair uses K.
      Sphere(1.0): `Sphere(double birth_diameter, Color)` -> diameter 1.0,
      r = 0.5 um. Its mass is first set to SPHERE_DEFAULT_MASS = 1, then
      setDiameter(1.0) recomputes it as (4/3 -> 1, integer) pi r^3 = 0.393,
      which is the engine's base mass. Gravity is -m g = -0.0393 along y.
      K in {10, 20, 30}, R in {3.5, 4.0} (interaction range R r = 1.75 or
      2.0 um centre to centre), density 0.5x / 1x / 4x = 5 000 / 10 000 /
      40 000 cells per 182^3 (1x = 1.659e-3 cells/um^3).
    Controls (not in the Java scripts): K = 0 (sedimentation only) and
      K 30, R 4 with gravity 0 (aggregation only), both at 1x.

    Scales
      FULL (--full; NOT run here, the user runs it): the scripts exactly,
        182^3 box, 36 000 s (Java's prestep exits at t > 36000), samples every
        60 s; one run at a time, all cores as engine threads.
      QUICK (default): same height (182 um, so sedimentation time is kept),
        same density, a 24 x 182 x 24 um column periodic in x and z
        (0.5x/1x/4x = 87/174/696 cells), 7200 s, samples every 120 s;
        5 worker processes x 1 engine thread. Scale effects: the OD is
        projected through 24 um instead of 182 um of liquid, so absolute ODs
        are about 7.6x smaller (the relative drop is compared), and only 2 of
        the 10 Java hours are simulated.

MEASUREMENT
    PRIMARY: optical density from the engine's port of Java's OD600Exporter /
      Spectrophotometer.automate(): a ray grid of 0.2 um on the x-y face
      (light along z); a ray is blocked if it passes inside a cell's disc;
      OD = ln(1 / mean over y-rows of the transmitted fraction)
      (World.optical_density(0.2, 0.2)). Reported as the relative drop
      dOD(t) = 1 - OD(t)/OD(0); "falls faster" = larger time-averaged drop
      <dOD> over the run.
    SECONDARY: single-cell fraction S (cells not in a cluster of >= 2;
      cluster = centres closer than 1.1 (r_i + r_j), periodic x, z),
      mean cluster size, fraction sedimented (centre within 5 um of the
      floor), and the mean sinking speed of cells in clusters vs single cells
      (y displacement over one sample interval for cells that START more than
      40 um above the floor, so they cannot reach it within the interval:
      drift 2.4 um + 5 s.d. of Brownian spread sqrt(2 D 120 s) = 6.3 um; a cut
      on the end height as well would bias the diffusing singles upwards;
      clustered cells = in a cluster at both ends in the aggregating runs; single cells = all cells of the K = 0 control,
      which never aggregate, so their speed has no selection bias).

PREDICTION
    Paper claims that these runs can test:
      P1 (Fig 5a text) OD falls faster with larger K_E: <dOD> K10 < K20 < K30
         at 1x for both ranges.
      P2 (Fig 5d/e text) aggregation rate increases with density:
         <dOD> 0.5x < 1x < 4x for every (K, R).
      P3 (density text) "large clusters tend to sink faster ... leading to a
         decrease in OD600": clustered cells sink faster than single cells
         (ratio > 1.2).
    Not a paper claim, checked because it is the other axis of the scripts:
      P4 larger range speeds aggregation: <dOD> R 4 > R 3.5 at each K, 1x.
    Not testable with these scripts: "no aggregation at K_E <= 30", "irregular
      at 35" and "saturates above 50" (Fig 5a was K_E 25-50 at range 3.0;
      the scripts only use K <= 30 at range 3.5 / 4), and every specific /
      mixed-population claim (the scripts are single-species). The onset of
      aggregation is REPORTED (S at the end for K = 10).
    Engine expectations from the base update rule (independent of the run):
      - Brownian(2.0) is uniform in [-2, 2]/sqrt(dt) per component, so with
        friction 2 a cell diffuses with D = K_R^2/(6 K_F^2) = 0.167 um^2/s and
        kT_eff = K_F D = 0.333. The NonSpecific well depth is
        U = K [(1/1.01 - 1/(R r)) - (R r - 1.01)/(R r)^2] = 0.177 K (R 3.5) or
        0.243 K (R 4): U/kT_eff = 5.3 (K 10, R 3.5) to 22 (K 30, R 4), so all
        six (K, R) should aggregate, faster for larger K and R.
      - Each cell carries its own friction and gravity, so a rigid cluster of
        n cells feels n m g and n K_F v: its drift is m g / K_F = 0.0196 um/s,
        the same as a single cell (no hydrodynamic interaction in the model).
        Expected ratio of sinking speeds = 1, i.e. P3 should NOT hold. A cell
        falls the 182 um box in about 9 300 s, so sedimentation alone lowers
        the OD (cells pile up on the floor and shadow each other).

PASS
    One PASS/FAIL per claim P1-P4; OVERALL: PASS only if all hold. A failure
    is a finding (P3 is expected to fail, see above).

Run:  PYTHONPATH=$PWD python Validation/C_paper/C01_coaggregation/code/run_coaggregation.py
      [--full] [--workers N] [--threads N]
"""
from __future__ import annotations

import argparse
import os
import pathlib
import sys
import time
from concurrent.futures import ProcessPoolExecutor, as_completed

import numpy as np
from scipy.sparse import coo_matrix
from scipy.sparse.csgraph import connected_components
from scipy.spatial import cKDTree

HERE = pathlib.Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[2] / "common"))
import valkit as vk  # noqa: E402

MODES = ("base",)

R_CELL = 0.5
JAVA_BOX = 182.0
JAVA_COUNTS = {0.5: 5000, 1.0: 10000, 4.0: 40000}
KS = [10, 20, 30]
RANGES = [3.5, 4.0]
DENSITIES = [0.5, 1.0, 4.0]
GRAVITY, BROWNIAN, FRICTION = 0.1, 2.0, 2.0
CONTACT = 1.1
FLOOR_SED = 5.0          # sedimented: centre within this of the floor
FLOOR_EXCL = 40.0        # sinking speed: start height above the floor (> 2.4 + 5 x 6.3 um)
SCALES = {
    "quick": dict(box=(24.0, JAVA_BOX, 24.0), T=7200.0, every=120.0, workers=5, threads=1),
    "full": dict(box=(JAVA_BOX, JAVA_BOX, JAVA_BOX), T=36000.0, every=60.0, workers=1,
                 threads=None),
}
SNAP_RUNS = ("K30_R4_d1", "K10_R3.5_d1", "K0_R4_d1_ctrl", "K30_R4_d1_g0")
CHECKS = []


def check(name, ok, detail):
    CHECKS.append((name, detail, vk.verdict(ok)))
    print(f"{name:52s} {detail}  {vk.verdict(ok)}", flush=True)
    return ok


def well_depth(k, rf):
    rng = rf * R_CELL
    return k * ((1 / 1.01 - 1 / rng) - (rng - 1.01) / rng ** 2)


# ------------------------------------------------------------------ conditions
def conditions(sc):
    vol = sc["box"][0] * sc["box"][1] * sc["box"][2]
    out = []
    for d in DENSITIES:
        for k in KS:
            for rf in RANGES:
                out.append(dict(name=f"K{k}_R{rf:g}_d{d:g}", K=float(k), R=rf, density=d,
                                gravity=GRAVITY, control=False))
    out.append(dict(name="K0_R4_d1_ctrl", K=0.0, R=4.0, density=1.0, gravity=GRAVITY,
                    control=True))
    out.append(dict(name="K30_R4_d1_g0", K=30.0, R=4.0, density=1.0, gravity=0.0,
                    control=True))
    for c in out:
        c["N"] = int(round(JAVA_COUNTS[c["density"]] * vol / JAVA_BOX ** 3))
    return out


def make_doc(cond, sc, threads, seed=1):
    doc = vk.load_composite_doc(HERE / "composite.yaml")
    vk.set_mode(doc, "base")
    sp = vk.sim_config(doc)["spec"]
    sp["domain"] = {"size": list(sc["box"])}
    sp["seed"] = seed
    sp["threads"] = int(threads)
    for f in sp["forces"]:
        if f["type"] == "gravity":
            f["constant"] = cond["gravity"]
    ns = sp["species"][0]["behaviours"][0]
    ns.update(range_factor=cond["R"], strep_strep_k=cond["K"])
    sp["populations"] = [{"species": "strep", "count": cond["N"]}]
    doc["state"]["simbiotics"]["interval"] = sc["every"]
    return doc


# ------------------------------------------------------------------ measurement
def clusters(w, box):
    ids = np.array(w.cell_ids())
    p = np.array(w.positions(), float)
    n = len(ids)
    Lx, Ly, Lz = box
    q = p + np.array(box) / 2.0
    q[:, 0] %= Lx
    q[:, 2] %= Lz
    q[:, 1] = np.clip(q[:, 1], 0.0, Ly)
    tree = cKDTree(q, boxsize=[Lx, 10.0 * Ly, Lz])
    pairs = tree.query_pairs(CONTACT * 2.0 * R_CELL, output_type="ndarray")
    if len(pairs) == 0:
        lab = np.arange(n)
    else:
        g = coo_matrix((np.ones(len(pairs)), (pairs[:, 0], pairs[:, 1])), shape=(n, n))
        _, lab = connected_components(g, directed=False)
    sizes = np.bincount(lab)
    return ids, p, sizes[lab]


def measure(w, box, prev):
    ids, p, csize = clusters(w, box)
    h = p[:, 1] + box[1] / 2.0                    # height above the floor
    m = dict(time=float(w.time()), od=float(w.optical_density(0.2, 0.2)),
             single_fraction=float(np.mean(csize == 1)),
             mean_cluster=float(len(csize) / np.sum(1.0 / csize)),
             sedimented=float(np.mean(h < FLOOR_SED)))
    # sinking: y displacement over the last interval, same status at both ends
    sink = dict(dy_single=0.0, n_single=0, dy_cluster=0.0, n_cluster=0)
    if prev is not None:
        pid, py, pclu = prev
        idx = {c: i for i, c in enumerate(pid)}
        j = np.array([idx.get(c, -1) for c in ids])
        ok = (j >= 0)
        # start height only: a cut on the end height too would drop cells that
        # diffused downwards and bias the slow-diffusing singles upwards
        ok &= np.where(ok, py[np.maximum(j, 0)] + box[1] / 2 > FLOOR_EXCL, False)
        dy = p[:, 1] - np.where(ok, py[np.maximum(j, 0)], 0.0)
        was = np.where(ok, pclu[np.maximum(j, 0)], 0)
        sel_s = ok & (csize == 1) & (was == 1)
        sel_c = ok & (csize >= 2) & (was >= 2)
        sink = dict(dy_single=float(dy[sel_s].sum()), n_single=int(sel_s.sum()),
                    dy_cluster=float(dy[sel_c].sum()), n_cluster=int(sel_c.sum()))
    m.update(sink)
    return m, (ids, p[:, 1], csize)


def run_condition(cond, sc, threads):
    t0 = time.time()
    c = vk.build(make_doc(cond, sc, threads))
    w = vk.world_of(c)
    snaps = []
    keep = cond["name"] in SNAP_RUNS
    if keep:
        snaps.append((float(w.time()), np.array(w.positions(), float)))
    m, prev = measure(w, sc["box"], None)
    series = [m]
    while w.time() + 0.5 * w.dt() < sc["T"]:
        c.run(sc["every"])
        m, prev = measure(w, sc["box"], prev)
        series.append(m)
    if keep:
        snaps.append((float(w.time()), np.array(w.positions(), float)))
    return dict(cond=cond, series=series, snaps=snaps, wall=time.time() - t0)


# ------------------------------------------------------------------ analysis
def arr(r, key):
    return np.array([s[key] for s in r["series"]])


def od_drop(r):
    od = arr(r, "od")
    return 1.0 - od / od[0]


def mean_drop(r):
    return float(np.mean(od_drop(r)[1:]))


def sink_speed(runs, every):
    dys = sum(sum(s["dy_single"] for s in r["series"]) for r in runs)
    ns = sum(sum(s["n_single"] for s in r["series"]) for r in runs)
    dyc = sum(sum(s["dy_cluster"] for s in r["series"]) for r in runs)
    nc = sum(sum(s["n_cluster"] for s in r["series"]) for r in runs)
    vs = -dys / ns / every if ns else float("nan")
    vc = -dyc / nc / every if nc else float("nan")
    return vs, vc, ns, nc


def evaluate(res, sc):
    D = {n: mean_drop(r) for n, r in res.items()}
    print("\nrun              N     OD(0)     OD(end)   <dOD>   S(end)  mean cluster  sedimented")
    for n, r in res.items():
        od = arr(r, "od")
        print(f"{n:15s} {r['cond']['N']:5d}  {od[0]:.5f}  {od[-1]:.5f}  {D[n]:6.3f}  "
              f"{arr(r, 'single_fraction')[-1]:.3f}   {arr(r, 'mean_cluster')[-1]:7.2f}"
              f"      {arr(r, 'sedimented')[-1]:.3f}")
    print("\nengine expectation: U/kT_eff (kT_eff = 0.333): "
          + ", ".join(f"K{k} R{rf:g} {well_depth(k, rf) / 0.3333:.1f}"
                      for k in KS for rf in RANGES))
    print()
    ok1 = []
    for rf in RANGES:
        v = [D[f"K{k}_R{rf:g}_d1"] for k in KS]
        ok1.append(v[0] < v[1] < v[2])
    check("P1 OD falls faster with larger K (1x)", all(ok1),
          "; ".join(f"R {rf:g}: " + " < ".join(f"{D[f'K{k}_R{rf:g}_d1']:.3f}" for k in KS)
                    for rf in RANGES))
    bad, parts = [], []
    for k in KS:
        for rf in RANGES:
            v = [D[f"K{k}_R{rf:g}_d{d:g}"] for d in DENSITIES]
            parts.append(f"K{k}R{rf:g} " + "/".join(f"{x:.3f}" for x in v))
            if not (v[0] < v[1] < v[2]):
                bad.append(f"K{k}R{rf:g}")
    check("P2 OD falls faster with density (0.5x<1x<4x)", not bad,
          "; ".join(parts) + (f"; out of order: {', '.join(bad)}" if bad else ""))
    grav = [r for r in res.values() if r["cond"]["gravity"] > 0 and not r["cond"]["control"]]
    _, vc, _, nc = sink_speed(grav, sc["every"])
    vs, _, ns, _ = sink_speed([res["K0_R4_d1_ctrl"]], sc["every"])
    vs_pool, _, ns_pool, _ = sink_speed(grav, sc["every"])
    check("P3 clusters sink faster than single cells", vc > 1.2 * vs,
          f"sinking speed clustered {vc:.4f} ({nc} cell-intervals, aggregating runs) vs "
          f"single {vs:.4f} um/s ({ns}, K 0 control), ratio {vc / vs:.2f}; update rule: both "
          f"m g / K_F = {np.pi * R_CELL ** 3 * GRAVITY / FRICTION:.4f}")
    print(f"INFO singles in aggregating runs sink at {vs_pool:.4f} um/s ({ns_pool}); not used for "
          f"P3: selecting singles by cluster status at both ends biases the sample")
    v4 = [(D[f"K{k}_R4_d1"], D[f"K{k}_R3.5_d1"]) for k in KS]
    check("P4 larger range speeds aggregation (1x)", all(a > b for a, b in v4),
          "; ".join(f"K{k}: R4 {a:.3f} vs R3.5 {b:.3f}" for k, (a, b) in zip(KS, v4)))
    sed, agg, both = D["K0_R4_d1_ctrl"], D["K30_R4_d1_g0"], D["K30_R4_d1"]
    print(f"INFO sedimentation vs aggregation (1x, <dOD>): gravity only (K 0) {sed:.3f}; "
          f"aggregation only (K 30, R 4, g 0) {agg:.3f}; both {both:.3f}")
    print(f"INFO onset: S(end) at K 10 = {arr(res['K10_R3.5_d1'], 'single_fraction')[-1]:.3f} "
          f"(R 3.5), {arr(res['K10_R4_d1'], 'single_fraction')[-1]:.3f} (R 4); "
          f"K 0 control {arr(res['K0_R4_d1_ctrl'], 'single_fraction')[-1]:.3f}")
    print(f"OVERALL: {vk.verdict(all(c[2] == 'PASS' for c in CHECKS))}")
    return D, (vs, vc)


# ------------------------------------------------------------------ outputs
def write_data(res, data, D):
    keys = ["time", "od", "single_fraction", "mean_cluster", "sedimented", "dy_single",
            "n_single", "dy_cluster", "n_cluster"]
    rows = []
    for n, r in res.items():
        c = r["cond"]
        drop = od_drop(r)
        for s, dd in zip(r["series"], drop):
            rows.append([n, c["K"], c["R"], c["density"], c["gravity"], c["N"]]
                        + [f"{s[k]:.7g}" if isinstance(s[k], float) else s[k] for k in keys]
                        + [f"{dd:.6g}"])
    vk.write_csv(data / "timeseries.csv",
                 ["run", "K", "range_factor", "density_x", "gravity", "N"] + keys + ["od_drop"],
                 rows)
    rows = [[n, r["cond"]["K"], r["cond"]["R"], r["cond"]["density"], r["cond"]["gravity"],
             r["cond"]["N"], f"{arr(r, 'od')[0]:.6g}", f"{arr(r, 'od')[-1]:.6g}",
             f"{D[n]:.6g}", f"{arr(r, 'single_fraction')[-1]:.6g}",
             f"{arr(r, 'mean_cluster')[-1]:.6g}", f"{arr(r, 'sedimented')[-1]:.6g}",
             f"{r['wall']:.0f}"] for n, r in res.items()]
    vk.write_csv(data / "summary.csv",
                 ["run", "K", "range_factor", "density_x", "gravity", "N", "od_start", "od_end",
                  "mean_od_drop", "single_fraction_end", "mean_cluster_end", "sedimented_end",
                  "wall_s"], rows)
    rows = [[n, f"{t:.0f}", f"{x:.4f}", f"{y:.4f}", f"{z:.4f}"]
            for n, r in res.items() for t, p in r["snaps"] for x, y, z in p]
    vk.write_csv(data / "snapshots.csv", ["run", "time_s", "x", "y", "z"], rows)
    vk.write_csv(data / "checks.csv", ["check", "detail", "verdict"], CHECKS)


def figures(res, figs, sc, sink):
    plt = vk.plt
    kc = {10: vk.COLORS[0], 20: vk.COLORS[1], 30: vk.COLORS[2]}

    def tmin(r):
        return arr(r, "time") / 60.0

    fig, axs = plt.subplots(2, 3, figsize=(15, 8))
    for j, d in enumerate(DENSITIES):
        a = axs[0, j]
        for k in KS:
            for rf, ls in ((3.5, "--"), (4.0, "-")):
                r = res[f"K{k}_R{rf:g}_d{d:g}"]
                a.plot(tmin(r), arr(r, "od"), ls, color=kc[k], label=f"K {k}, R {rf:g}")
        if d == 1.0:
            for n, col, lab in (("K0_R4_d1_ctrl", "0.5", "K 0 (gravity only)"),
                                ("K30_R4_d1_g0", "k", "K 30 R 4, gravity 0")):
                a.plot(tmin(res[n]), arr(res[n], "od"), ":", color=col, label=lab)
        a.set_title(f"({'abc'[j]}) OD600, {d:g}x ({JAVA_COUNTS[d]} cells in Java box)",
                    fontsize=10)
        a.set_xlabel("time (min)")
        a.set_ylabel("OD (engine OD600Exporter)")
        a.legend(frameon=False, fontsize=7)
    a = axs[1, 0]
    for k in KS:
        for rf, ls in ((3.5, "--"), (4.0, "-")):
            r = res[f"K{k}_R{rf:g}_d1"]
            a.plot(tmin(r), arr(r, "single_fraction"), ls, color=kc[k], label=f"K {k}, R {rf:g}")
    a.plot(tmin(res["K0_R4_d1_ctrl"]), arr(res["K0_R4_d1_ctrl"], "single_fraction"), ":",
           color="0.5", label="K 0")
    a.set_title("(d) single-cell fraction, 1x (secondary)", fontsize=10)
    a.set_xlabel("time (min)")
    a.set_ylabel("single-cell fraction")
    a.legend(frameon=False, fontsize=7)
    a = axs[1, 1]
    x = np.arange(len(KS))
    for j, d in enumerate(DENSITIES):
        for i, rf in enumerate(RANGES):
            v = [mean_drop(res[f"K{k}_R{rf:g}_d{d:g}"]) for k in KS]
            a.plot(x + 0.06 * (2 * j + i - 2.5), v, "o-" if rf == 4 else "s--",
                   color=vk.COLORS[j], label=f"{d:g}x, R {rf:g}", ms=4)
    a.axhline(mean_drop(res["K0_R4_d1_ctrl"]), color="0.5", ls=":", label="K 0, 1x (gravity only)")
    a.axhline(mean_drop(res["K30_R4_d1_g0"]), color="k", ls=":", label="K 30 R 4, g 0")
    a.set_xticks(x, [f"K {k}" for k in KS])
    a.set_ylabel("time-averaged OD drop <1 - OD/OD0>")
    a.set_title("(e) OD drop vs K, density and range", fontsize=10)
    a.legend(frameon=False, fontsize=6, ncol=2)
    a = axs[1, 2]
    for n, col in (("K30_R4_d1", vk.COLORS[2]), ("K10_R3.5_d1", vk.COLORS[0]),
                   ("K0_R4_d1_ctrl", "0.5"), ("K30_R4_d1_g0", "k")):
        a.plot(tmin(res[n]), arr(res[n], "sedimented"), color=col, label=n)
    vs, vc = sink
    a.set_title(f"(f) fraction on the floor; sinking clustered {vc:.4f}\n"
                f"vs single {vs:.4f} um/s (update rule 0.0196)", fontsize=9)
    a.set_xlabel("time (min)")
    a.set_ylabel(f"fraction within {FLOOR_SED:g} um of the floor")
    a.legend(frameon=False, fontsize=7)
    fig.tight_layout()
    vk.save(fig, figs / "coaggregation_od600.svg")
    plt.close(fig)

    names = [n for n in SNAP_RUNS if res[n]["snaps"]]
    fig, axs = plt.subplots(1, 2 * len(names), figsize=(2.0 * 2 * len(names), 7.5),
                            sharey=True)
    Lx, Ly, _ = sc["box"]
    for i, n in enumerate(names):
        for j, (t, p) in enumerate(res[n]["snaps"]):
            a = axs[2 * i + j]
            for x, y in p[:, :2]:
                a.add_patch(plt.Circle((x, y), R_CELL, color=vk.COLORS[0], lw=0, alpha=0.6))
            a.set_xlim(-Lx / 2, Lx / 2)
            a.set_ylim(-Ly / 2, Ly / 2)
            a.set_aspect("equal")
            a.set_title(f"{n}\nt = {t / 60:.0f} min", fontsize=7)
            a.set_xlabel("x (um)")
    axs[0].set_ylabel("y (um, gravity -y); projection along z = OD light path")
    fig.tight_layout()
    vk.save(fig, figs / "coaggregation_snapshots.svg")
    plt.close(fig)


# ------------------------------------------------------------------ main
def main():
    mode = vk.current_mode(MODES)
    ap = argparse.ArgumentParser()
    ap.add_argument("--full", action="store_true", help="the Java scripts exactly (182^3, 36000 s)")
    ap.add_argument("--workers", type=int, default=None)
    ap.add_argument("--threads", type=int, default=None)
    ap.add_argument("--mode", default=mode)
    args = ap.parse_args()
    scale = "full" if args.full else "quick"
    sc = dict(SCALES[scale])
    workers = args.workers or sc["workers"]
    threads = args.threads or sc["threads"] or (os.cpu_count() or 4)
    data, figs = vk.out_dirs(HERE.parent, mode)
    if scale == "full":
        data, figs = data / "full", figs / "full"
        data.mkdir(exist_ok=True)
        figs.mkdir(exist_ok=True)
    vk.banner(f"C01 coaggregation, Java sweep scripts - mode {mode}, {scale} scale")
    conds = conditions(sc)
    print(f"box {sc['box']}, {sc['T']:g} s, {len(conds)} runs, {workers} workers x "
          f"{threads} engine threads", flush=True)
    t0 = time.time()
    res = {}
    with ProcessPoolExecutor(max_workers=workers) as ex:
        futs = [ex.submit(run_condition, c, sc, threads)
                for c in sorted(conds, key=lambda c: -c["N"])]
        for f in as_completed(futs):
            r = f.result()
            res[r["cond"]["name"]] = r
            print(f"  done {r['cond']['name']:15s} N {r['cond']['N']:6d}  OD {arr(r, 'od')[0]:.4f}"
                  f" -> {arr(r, 'od')[-1]:.4f}  {r['wall']:6.0f} s", flush=True)
    print(f"all runs: {time.time() - t0:.0f} s wall")
    res = {c["name"]: res[c["name"]] for c in conds}
    D, sink = evaluate(res, sc)
    write_data(res, data, D)
    figures(res, figs, sc, sink)


if __name__ == "__main__":
    main()
