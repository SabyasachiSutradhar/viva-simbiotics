"""C01 (secondary) - Table 3 parameter sweep. Bacterial coaggregation in a fluid (Naylor et al. 2017, ACS Synth Biol
6:1194, Figures 5 and 6, Table 3), BASE mode (Java Simbiotics).

GOAL
    Reproduce, with the Rust port in base mode, the qualitative results the
    paper states for its coaggregation case study:
      1. single-species (non-specific only) aggregation does not happen at
         K_E <= 30;
      2. it happens, irregularly, at about K_E = 35;
      3. its rate increases with K_E and saturates above K_E = 50;
      4. adding non-specific interactions speeds up coaggregation of the mixed
         population compared with specific interactions only;
      5. the aggregation rate increases with initial density (0.5x, 2x, 4x).

SYSTEM (composite.yaml, edited per condition)
    Spheres r = 0.5 um: "strep" (S. gordonii, carries adhesin_a) and "actino"
    (A. oris, carries adhesin_b), placed uniformly at random. Box periodic in
    x and z, solid in y (as the Java case study). TIME_STEP 0.01 s,
    COLLISION_SPRING_CONSTANT 80, forces collisions + interactions + gravity
    + brownian + friction.

    Parameter mapping (paper Table 3 -> engine). Ground truth: the Java case
    study simbiotics-1.1/.../casestudies/coaggregation/COAGGREGATION_mixed.java
    (the GUI example examples/models/coaggregation.json is a different, a-a /
    b-b / a-b toy model without non-specific interactions, so it is not used).
      radius 0.5 um          -> species diameter 1.0
      K_R 2.2 (Brownian)     -> brownian constant 2.2 (Java scripts used 2.0)
      K_F 2.0 (friction)     -> friction constant 2.0
      K_G 0.0002 (gravity)   -> gravity constant 0.0002 (Java scripts used 0.1)
      K_E (non-specific)     -> behaviour `non_specific` spring_constant and
                                strep_strep_k = actino_actino_k = actino_strep_k
                                = K_E (all pairs). p_adhesion 100 /s (Java case
                                study; p dt = 1, applied every step).
      r_E 3.0 (range)        -> range_factor 3.0: acts for centre distance d in
                                (1.01 (r_i + r_j), 3 r) = (1.01, 1.5) um with
                                |F| = K_E / d^2 - K_E / (3 r)^2, attractive.
      K_S (specific)         -> a-b spring mechanism spring_constant. Table 3
                                gives 6-7 but the Java case study uses 60. In the
                                engine K_S = 6-7 forms bonds that Brownian motion
                                breaks at once (no aggregation, see SPEC_LITERAL),
                                so K_S = 60 (Java) is the main value; Table 3's
                                unit for K_S is likely 10x the code's.
      P_S (probability)      -> mechanism rate (1/s): a touching a-b pair bonds
                                with probability P_S dt per step. Table 3: 0.1-10;
                                Java case study: 20 (used).
      extension, offset      -> Java defaults 0.5 and 0.1.
    Mass: Java's `new Sphere(1.0, colour)` first sets mass 1, then
    setDiameter(1.0) recomputes it as (4/3 -> 1) pi r^3 = 0.393, which is
    exactly the engine's base mass. So 1.0 is a diameter (r = 0.5 um).

    Density. The paper ran 20 000 - 160 000 cells in a 368 um cube = 0.5x to
    4x, so 1x = 40 000 cells / 368^3 um^3 = 8.03e-4 cells/um^3 (assumption: the
    count includes both species in the mixed runs).
      QUICK (default): 100 um cube, 1x = 803 cells, 3600 s, samples every
        60 s; all conditions in parallel worker processes (1 engine thread
        each). Single-species K_E sweep with 2 seeds.
      FULL (--full, not run here): 368 um cube, 1x = 40 000 cells, 18 000 s
        (5 h), samples every 300 s, 1 seed; one condition at a time with all
        cores as engine threads (--workers / --threads to change).

    Conditions
      MONO_K<k>_s<seed>: strep only, non-specific K_E in {0, 10, 20, 25, 30, 35,
        40, 50, 60, 70}, 1x.
      MIX_SPEC:          mixed 50/50, specific only (K_S 60, P_S 20), 1x.
      MIX_SPEC_LITERAL:  mixed, specific only with Table 3 values K_S 7, P_S 10.
      MIX_BOTH_<d>x:     mixed, specific (60, 20) + non-specific K_E 35, at
        density 0.5x, 1x, 2x, 4x.

MEASUREMENT (the optical-density proxy)
    The paper reads OD600 from a virtual spectrophotometer (cells projected on
    a face of the box; OD = ln 1 / mean transmitted fraction). It does not say
    how that maps onto aggregation, and in a small box with negligible gravity
    it barely moves. The PRIMARY proxy here is therefore the SINGLE-CELL
    FRACTION S(t): the fraction of cells not in a cluster of 2 or more, where
    clusters are connected groups of cells whose centres are closer than
    1.1 (r_i + r_j) (contact, 10% tolerance; periodic in x, z) or that share a
    cell-cell bond. S falls as cells aggregate, like OD. Also recorded: mean
    cluster size N / (number of clusters, singles included), largest cluster,
    CV of the sizes of clusters >= 2 (irregularity), fraction in suspension
    (centre above the lowest 10% of the box) and the engine's port of the Java
    spectrophotometer, World.optical_density(0.2, 0.2).
    Aggregation rate r = -ln S(t_e) / t_e, t_e = 300 s (first-order initial
    rate of loss of single cells).

PREDICTION (paper statements turned into thresholds)
    1. K_E = 25 and 30: S at the end >= 0.90 (no aggregation).
    2. K_E = 35: S at the end < 0.90, and the cluster-size CV at the end is
       larger than at K_E = 50 (irregular vs regular aggregates).
    3. r(K_E) non-decreasing from 25 to 50 (5% tolerance), r(50) > 1.10 r(25),
       and r(60), r(70) within 10% of r(50) (saturation).
    4. r(MIX_BOTH_1x) > r(MIX_SPEC).
    5. r(0.5x) < r(1x) < r(2x) < r(4x) for MIX_BOTH.
    Engine expectation (INFO, from the base update rule, not a pass check):
    the Java Brownian force is uniform in [-K_R, K_R]/sqrt(dt) per component,
    so a Newtonian body with friction K_F diffuses with D = K_R^2 / (6 K_F^2)
    and an effective thermal energy kT_eff = K_F D = K_R^2 / (6 K_F) = 0.403.
    The non-specific well depth is U = K_E [(1/1.01 - 1/1.5) - 0.49/2.25]
    = 0.1057 K_E, so U / kT_eff = 0.262 K_E: about 8 at K_E = 30. Pairs that
    deep should stay bound, i.e. the engine is expected to aggregate already
    at K_E ~ 10-20, below the paper's threshold of 30-35.

PASS
    One PASS/FAIL line per criterion; OVERALL: PASS only if all five hold.
    A failure is reported as a finding with the numbers.

NOT run by run_all.py (not named run_*.py): the main C01 case is run_coaggregation.py
(the authors' Java sweep scripts). Outputs go to data/base/table3, figures/base/table3.
Run:  PYTHONPATH=$PWD python Validation/C_paper/C01_coaggregation/code/table3_sweep.py
      [--full] [--workers N] [--threads N]
"""
from __future__ import annotations

import argparse
import copy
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

R = 0.5
DENSITY_1X = 40000 / 368.0 ** 3          # cells / um^3 (paper: 20k-160k = 0.5x-4x)
K_E_SWEEP = [0, 10, 20, 25, 30, 35, 40, 50, 60, 70]
K_E_MIX = 35.0
K_S_JAVA, P_S_JAVA = 60.0, 20.0
K_S_LIT, P_S_LIT = 7.0, 10.0
DENSITIES = [0.5, 1.0, 2.0, 4.0]
CONTACT = 1.1                            # cluster if d < CONTACT (r_i + r_j)
T_RATE = 300.0
NO_AGG_S = 0.90
SCALES = {
    "quick": dict(L=100.0, T=3600.0, every=60.0, seeds=(1, 2)),
    "full": dict(L=368.0, T=18000.0, every=300.0, seeds=(1,)),
}
SNAP_RUNS = ("MIX_BOTH_1x", "MONO_K35_s1", "MONO_K25_s1", "MIX_SPEC")
CHECKS = []


def check(name, ok, detail):
    CHECKS.append((name, detail, vk.verdict(ok)))
    print(f"{name:58s} {detail}  {vk.verdict(ok)}", flush=True)
    return ok


# ------------------------------------------------------------------ conditions
def conditions(scale):
    sc = SCALES[scale]
    out = []
    for k in K_E_SWEEP:
        for s in sc["seeds"]:
            out.append(dict(name=f"MONO_K{k}_s{s}", group="mono", K_E=float(k), K_S=None,
                            P_S=None, density=1.0, mixed=False, seed=s))
    out.append(dict(name="MIX_SPEC", group="mix", K_E=None, K_S=K_S_JAVA, P_S=P_S_JAVA,
                    density=1.0, mixed=True, seed=1))
    out.append(dict(name="MIX_SPEC_LITERAL", group="mix", K_E=None, K_S=K_S_LIT, P_S=P_S_LIT,
                    density=1.0, mixed=True, seed=1))
    for d in DENSITIES:
        out.append(dict(name=f"MIX_BOTH_{d:g}x", group="density", K_E=K_E_MIX, K_S=K_S_JAVA,
                        P_S=P_S_JAVA, density=d, mixed=True, seed=1))
    for c in out:
        c["N"] = int(round(c["density"] * DENSITY_1X * sc["L"] ** 3))
    return out


def make_doc(cond, sc, threads):
    doc = vk.load_composite_doc(HERE / "composite_table3.yaml")
    vk.set_mode(doc, "base")
    cfg = vk.sim_config(doc)
    sp = cfg["spec"]
    L = sc["L"]
    sp["domain"] = {"size": [L, L, L]}
    sp["seed"] = int(cond["seed"])
    sp["threads"] = int(threads)
    ke = cond["K_E"]
    for spec_sp in sp["species"]:
        beh = []
        for b in spec_sp["behaviours"]:
            if b["type"] == "cell_adhesion" and cond["K_S"] is not None:
                beh.append(b)
            if b["type"] == "non_specific" and ke is not None:
                b = dict(b, spring_constant=ke, strep_strep_k=ke, actino_actino_k=ke,
                         actino_strep_k=ke)
                beh.append(b)
        spec_sp["behaviours"] = beh
    if cond["K_S"] is None:
        sp.pop("interactions", None)
        sp.pop("interaction_mechanisms", None)
    else:
        sp["interaction_mechanisms"][0].update(spring_constant=cond["K_S"], rate=cond["P_S"])
    n = cond["N"]
    if cond["mixed"]:
        sp["populations"] = [{"species": "strep", "count": n - n // 2},
                             {"species": "actino", "count": n // 2}]
    else:
        sp["species"] = [s for s in sp["species"] if s["name"] == "strep"]
        sp["populations"] = [{"species": "strep", "count": n}]
    doc["state"]["simbiotics"]["interval"] = sc["every"]
    return doc


# ------------------------------------------------------------------ measurement
def cluster_sizes(w, L):
    """Sizes of the clusters (singles included): contact d < CONTACT (ri+rj),
    periodic in x and z, or a shared cell-cell bond."""
    ids = list(w.cell_ids())
    p = np.array(w.positions(), float)
    n = len(ids)
    q = p + L / 2.0
    q[:, 0] %= L
    q[:, 2] %= L
    q[:, 1] = np.clip(q[:, 1], 0.0, L)
    tree = cKDTree(q, boxsize=[L, 10.0 * L, L])
    pairs = tree.query_pairs(CONTACT * 2.0 * R, output_type="ndarray")
    index = {cid: i for i, cid in enumerate(ids)}
    bonded = [(index[a], index[b]) for a, b, k in w.bonds()
              if k == "cell_cell" and b is not None and a in index and b in index]
    if bonded:
        pairs = np.vstack([pairs.reshape(-1, 2), np.array(bonded, int)])
    nb = len(bonded)
    if len(pairs) == 0:
        return np.ones(n, int), p, nb
    g = coo_matrix((np.ones(len(pairs)), (pairs[:, 0], pairs[:, 1])), shape=(n, n))
    _, lab = connected_components(g, directed=False)
    return np.bincount(lab), p, nb


def metrics(w, L):
    sizes, p, nb = cluster_sizes(w, L)
    n = int(sizes.sum())
    multi = sizes[sizes >= 2]
    return dict(
        time=float(w.time()),
        single_fraction=float((sizes == 1).sum() / n),
        mean_cluster=float(n / len(sizes)),
        largest=int(sizes.max()),
        cv_clusters=float(multi.std() / multi.mean()) if len(multi) > 1 else 0.0,
        suspended=float(np.mean(p[:, 1] > -L / 2.0 + 0.1 * L)),
        od_projection=float(w.optical_density(0.2, 0.2)),
        cell_bonds=nb,
    )


def snapshot(w):
    return dict(pos=np.array(w.positions(), float), species=np.array(w.cell_species(), int),
                names=list(w.species_names()), time=float(w.time()))


def run_condition(cond, sc, threads):
    L = sc["L"]
    t0 = time.time()
    c = vk.build(make_doc(cond, sc, threads))
    w = vk.world_of(c)
    snaps = []
    keep = cond["name"] in SNAP_RUNS
    if keep:
        snaps.append(snapshot(w))
    series = [metrics(w, L)]
    while w.time() + 0.5 * w.dt() < sc["T"]:
        c.run(sc["every"])
        series.append(metrics(w, L))
    if keep:
        snaps.append(snapshot(w))
    return dict(cond=cond, series=series, snaps=snaps, wall=time.time() - t0)


# ------------------------------------------------------------------ analysis
def rate(series):
    t = np.array([s["time"] for s in series])
    S = np.array([s["single_fraction"] for s in series])
    s_e = float(np.interp(T_RATE, t, S))
    return -np.log(max(s_e, 1e-6)) / T_RATE


def end(series, key):
    return series[-1][key]


def mono_stat(res, k, fn):
    vals = [fn(r) for n, r in res.items() if r["cond"]["group"] == "mono"
            and r["cond"]["K_E"] == k]
    return float(np.mean(vals)), vals


def evaluate(res):
    r_of = lambda r: rate(r["series"])  # noqa: E731
    S_of = lambda r: end(r["series"], "single_fraction")  # noqa: E731
    cv_of = lambda r: end(r["series"], "cv_clusters")  # noqa: E731
    mono = {k: dict(r=mono_stat(res, k, r_of)[0], S=mono_stat(res, k, S_of)[0],
                    cv=mono_stat(res, k, cv_of)[0], S_all=mono_stat(res, k, S_of)[1])
            for k in K_E_SWEEP}
    print("\nsingle-species (strep only), 1x, mean over seeds:")
    print("  K_E   S(end)   r (1/s)    mean cluster  CV(>=2)  U/kT_eff")
    for k in K_E_SWEEP:
        mc = mono_stat(res, k, lambda r: end(r["series"], "mean_cluster"))[0]
        print(f"  {k:4g}  {mono[k]['S']:.3f}   {mono[k]['r']:.2e}   {mc:8.2f}     "
              f"{mono[k]['cv']:.3f}   {0.2621 * k:5.1f}")
    for name in ("MIX_SPEC", "MIX_SPEC_LITERAL") + tuple(f"MIX_BOTH_{d:g}x" for d in DENSITIES):
        r = res[name]
        print(f"  {name:18s} N {r['cond']['N']:6d}  S(end) {S_of(r):.3f}  r {r_of(r):.2e}  "
              f"bonds {end(r['series'], 'cell_bonds')}  mean cluster "
              f"{end(r['series'], 'mean_cluster'):.2f}")
    print()

    lo = [k for k in (25, 30)]
    check("1. no single-species aggregation at K_E <= 30",
          all(mono[k]["S"] >= NO_AGG_S for k in lo),
          "S(end) " + ", ".join(f"K_E {k}: {mono[k]['S']:.3f}" for k in lo)
          + f" (need >= {NO_AGG_S}); K_E 10: {mono[10]['S']:.3f}, 20: {mono[20]['S']:.3f}")
    check("2. aggregation at K_E = 35, irregular (CV > CV at 50)",
          mono[35]["S"] < NO_AGG_S and mono[35]["cv"] > mono[50]["cv"],
          f"S(end) {mono[35]['S']:.3f}; CV {mono[35]['cv']:.3f} vs {mono[50]['cv']:.3f} at K_E 50")
    ks = [25, 30, 35, 40, 50]
    rs = [mono[k]["r"] for k in ks]
    mono_ok = all(b >= 0.95 * a for a, b in zip(rs, rs[1:]))
    inc_ok = mono[50]["r"] > 1.10 * mono[25]["r"]
    sat_ok = all(abs(mono[k]["r"] / mono[50]["r"] - 1) < 0.10 for k in (60, 70))
    check("3. rate rises with K_E (25->50) and saturates above 50",
          mono_ok and inc_ok and sat_ok,
          "r(25,30,35,40,50) = " + ", ".join(f"{x:.2e}" for x in rs)
          + f"; r50/r25 {mono[50]['r'] / mono[25]['r']:.2f}; r60/r50 "
          f"{mono[60]['r'] / mono[50]['r']:.2f}, r70/r50 {mono[70]['r'] / mono[50]['r']:.2f}")
    rb, rsp = r_of(res["MIX_BOTH_1x"]), r_of(res["MIX_SPEC"])
    check("4. non-specific speeds up mixed coaggregation", rb > rsp,
          f"r specific+non-specific {rb:.2e} vs specific only {rsp:.2e} "
          f"(Table 3 K_S 7/P_S 10 only: {r_of(res['MIX_SPEC_LITERAL']):.2e})")
    rd = [r_of(res[f"MIX_BOTH_{d:g}x"]) for d in DENSITIES]
    check("5. rate rises with density (0.5x < 1x < 2x < 4x)",
          all(b > a for a, b in zip(rd, rd[1:])),
          ", ".join(f"{d:g}x {x:.2e}" for d, x in zip(DENSITIES, rd)))
    ok = all(c[2] == "PASS" for c in CHECKS)
    print(f"OVERALL: {vk.verdict(ok)}")
    return mono, rd


# ------------------------------------------------------------------ outputs
def write_data(res, data):
    keys = ["time", "single_fraction", "mean_cluster", "largest", "cv_clusters",
            "suspended", "od_projection", "cell_bonds"]
    rows = []
    for name, r in res.items():
        c = r["cond"]
        for s in r["series"]:
            rows.append([name, c["group"], c["K_E"] if c["K_E"] is not None else "",
                         c["K_S"] if c["K_S"] is not None else "",
                         c["P_S"] if c["P_S"] is not None else "", c["density"], c["N"],
                         c["seed"]] + [f"{s[k]:.6g}" if isinstance(s[k], float) else s[k]
                                       for k in keys])
    vk.write_csv(data / "timeseries.csv",
                 ["run", "group", "K_E", "K_S", "P_S", "density_x", "N", "seed"] + keys, rows)
    rows = []
    for name, r in res.items():
        c, s = r["cond"], r["series"]
        rows.append([name, c["K_E"] if c["K_E"] is not None else "",
                     c["K_S"] if c["K_S"] is not None else "",
                     c["P_S"] if c["P_S"] is not None else "", c["density"], c["N"], c["seed"],
                     f"{rate(s):.6g}", f"{s[-1]['single_fraction']:.6g}",
                     f"{s[-1]['mean_cluster']:.6g}", s[-1]["largest"],
                     f"{s[-1]['cv_clusters']:.6g}", f"{s[-1]['od_projection']:.6g}",
                     f"{r['wall']:.1f}"])
    vk.write_csv(data / "summary.csv",
                 ["run", "K_E", "K_S", "P_S", "density_x", "N", "seed", "rate_per_s",
                  "single_fraction_end", "mean_cluster_end", "largest_end", "cv_clusters_end",
                  "od_projection_end", "wall_s"], rows)
    rows = []
    for name, r in res.items():
        for sn in r["snaps"]:
            for (x, y, z), sp in zip(sn["pos"], sn["species"]):
                rows.append([name, f"{sn['time']:.1f}", sn["names"][sp], f"{x:.4f}", f"{y:.4f}",
                             f"{z:.4f}"])
    vk.write_csv(data / "snapshots.csv", ["run", "time_s", "species", "x", "y", "z"], rows)
    vk.write_csv(data / "checks.csv", ["check", "detail", "verdict"], CHECKS)


def figures(res, mono, rd, figs, L):
    plt = vk.plt
    cmap = plt.get_cmap("viridis")

    def series(name, key):
        s = res[name]["series"]
        return np.array([x["time"] for x in s]) / 60.0, np.array([x[key] for x in s])

    fig, axs = plt.subplots(2, 2, figsize=(11, 8))
    a = axs[0, 0]
    for i, k in enumerate(K_E_SWEEP):
        t, S = series(f"MONO_K{k}_s1", "single_fraction")
        a.plot(t, S, color=cmap(i / (len(K_E_SWEEP) - 1)), label=f"K_E {k}")
    a.axhline(NO_AGG_S, color="k", ls=":", lw=0.8)
    a.set_xlabel("time (min)")
    a.set_ylabel("single-cell fraction S (OD proxy)")
    a.set_title("(a) single species, non-specific only (cf. Fig 5a)", fontsize=10)
    a.legend(frameon=False, fontsize=7, ncol=2)
    a = axs[0, 1]
    for i, (name, lab) in enumerate([("MIX_SPEC", f"specific only (K_S {K_S_JAVA:g}, P_S {P_S_JAVA:g})"),
                                     ("MIX_SPEC_LITERAL", f"specific only (K_S {K_S_LIT:g}, P_S {P_S_LIT:g})"),
                                     ("MIX_BOTH_1x", f"specific + non-specific (K_E {K_E_MIX:g})")]):
        t, S = series(name, "single_fraction")
        a.plot(t, S, color=vk.COLORS[i], label=lab)
    a.set_xlabel("time (min)")
    a.set_ylabel("single-cell fraction S")
    a.set_ylim(0, 1.05)
    a.set_title("(b) mixed population, 1x (cf. Fig 5b, c)", fontsize=10)
    a.legend(frameon=False, fontsize=8)
    a = axs[1, 0]
    for i, d in enumerate(DENSITIES):
        t, S = series(f"MIX_BOTH_{d:g}x", "single_fraction")
        a.plot(t, S, color=vk.COLORS[i], label=f"{d:g}x (N = {res[f'MIX_BOTH_{d:g}x']['cond']['N']})")
    a.set_xlabel("time (min)")
    a.set_ylabel("single-cell fraction S")
    a.set_title("(c) mixed, specific + non-specific, by density (cf. Fig 5e)", fontsize=10)
    a.legend(frameon=False, fontsize=8)
    a = axs[1, 1]
    ks = np.array(K_E_SWEEP, float)
    for s_i, mk in ((1, "o"), (2, "s")):
        vals = [rate(res[f"MONO_K{k}_s{s_i}"]["series"]) for k in K_E_SWEEP
                if f"MONO_K{k}_s{s_i}" in res]
        if len(vals) == len(ks):
            a.plot(ks, vals, mk, color="0.6", ms=4, label=f"seed {s_i}")
    a.plot(ks, [mono[k]["r"] for k in K_E_SWEEP], "-", color=vk.COLORS[0], label="mean")
    a.axvspan(0, 30, color="0.9", zorder=0, label="paper: no aggregation")
    a.set_xlabel("K_E")
    a.set_ylabel(f"rate -ln S({T_RATE:g} s) / {T_RATE:g} s  (1/s)")
    a.set_title("(d) single-species aggregation rate vs K_E", fontsize=10)
    a.legend(frameon=False, fontsize=8)
    fig.tight_layout()
    vk.save(fig, figs / "coaggregation_od_proxy.svg")
    plt.close(fig)

    fig, axs = plt.subplots(1, 3, figsize=(13.5, 3.8))
    for key, a, lab in (("mean_cluster", axs[0], "mean cluster size (cells)"),
                        ("od_projection", axs[1], "projection OD (Java spectrophotometer)"),
                        ("suspended", axs[2], "fraction in suspension")):
        for i, k in enumerate(K_E_SWEEP):
            t, v = series(f"MONO_K{k}_s1", key)
            a.plot(t, v, color=cmap(i / (len(K_E_SWEEP) - 1)), lw=1, label=f"K_E {k}")
        for i, d in enumerate(DENSITIES):
            t, v = series(f"MIX_BOTH_{d:g}x", key)
            if key != "od_projection" or d == 1.0:
                a.plot(t, v, "--", color=vk.COLORS[i + 1], lw=1, label=f"mixed {d:g}x")
        a.set_xlabel("time (min)")
        a.set_ylabel(lab)
    axs[0].set_yscale("log")
    axs[0].legend(frameon=False, fontsize=6, ncol=2)
    axs[0].set_title("(a) mean cluster size", fontsize=10)
    axs[1].set_title("(b) engine OD600 (light along z)", fontsize=10)
    axs[2].set_title("(c) centre above lowest 10% of box", fontsize=10)
    fig.tight_layout()
    vk.save(fig, figs / "coaggregation_cluster_metrics.svg")
    plt.close(fig)

    panels = [("MIX_BOTH_1x", 0, "(a) mixed, t = 0"),
              ("MIX_BOTH_1x", -1, "(b) mixed, spec. + non-spec."),
              ("MONO_K25_s1", -1, "(c) single species, K_E 25"),
              ("MIX_SPEC", -1, "(d) mixed, specific only")]
    panels = [p for p in panels if res[p[0]]["snaps"]]
    fig = plt.figure(figsize=(3.4 * len(panels), 7))
    col = {"strep": "#2CA02C", "actino": "#D62728"}
    sub = 1 if len(res["MIX_BOTH_1x"]["snaps"][0]["pos"]) < 5000 else 8
    for j, (name, idx, title) in enumerate(panels):
        sn = res[name]["snaps"][idx]
        p, names = sn["pos"], [sn["names"][s] for s in sn["species"]]
        cs = np.array([col.get(n, "k") for n in names])
        ax = fig.add_subplot(2, len(panels), j + 1, projection="3d")
        ax.scatter(p[::sub, 0], p[::sub, 2], p[::sub, 1], s=1.5, c=cs[::sub], depthshade=False)
        ax.set_title(f"{title}\nt = {sn['time'] / 60:.0f} min", fontsize=9)
        ax.set_xticks([]); ax.set_yticks([]); ax.set_zticks([])
        ax2 = fig.add_subplot(2, len(panels), len(panels) + j + 1)
        sl = np.abs(p[:, 2]) < 5.0
        for x, y, cc in zip(p[sl, 0], p[sl, 1], cs[sl]):
            ax2.add_patch(plt.Circle((x, y), R, color=cc, lw=0))
        ax2.set_xlim(-L / 2, L / 2); ax2.set_ylim(-L / 2, L / 2)
        ax2.set_aspect("equal")
        ax2.set_title(f"slab |z| < 5 um ({chr(101 + j)})", fontsize=9)
        ax2.set_xlabel("x (um)"); ax2.set_ylabel("y (um)")
    fig.tight_layout()
    vk.save(fig, figs / "coaggregation_snapshots.svg")
    plt.close(fig)


# ------------------------------------------------------------------ main
def main():
    mode = vk.current_mode(MODES)
    ap = argparse.ArgumentParser()
    ap.add_argument("--full", action="store_true", help="paper scale (368 um, 5 h)")
    ap.add_argument("--workers", type=int, default=None)
    ap.add_argument("--threads", type=int, default=None)
    ap.add_argument("--mode", default=mode)
    args = ap.parse_args()
    scale = "full" if args.full else "quick"
    ncpu = os.cpu_count() or 4
    workers = args.workers or (ncpu if scale == "quick" else 1)
    threads = args.threads or (1 if scale == "quick" else ncpu)
    data, figs = vk.out_dirs(HERE.parent, mode)
    data, figs = data / "table3", figs / "table3"
    data.mkdir(exist_ok=True)
    figs.mkdir(exist_ok=True)
    if scale == "full":
        data, figs = data / "full", figs / "full"  # i.e. table3/full
        data.mkdir(exist_ok=True)
        figs.mkdir(exist_ok=True)
    vk.banner(f"C01 coaggregation (Naylor 2017) - mode {mode}, {scale} scale")
    conds = conditions(scale)
    sc = SCALES[scale]
    print(f"cube {sc['L']:g} um, 1x = {conds[0]['N']} cells, {sc['T']:g} s, "
          f"{len(conds)} runs, {workers} workers x {threads} engine threads", flush=True)
    conds.sort(key=lambda c: -c["N"] * (1.5 if c["K_E"] else 1.0))
    t0 = time.time()
    res = {}
    with ProcessPoolExecutor(max_workers=workers) as ex:
        futs = {ex.submit(run_condition, c, sc, threads): c["name"] for c in conds}
        for f in as_completed(futs):
            r = f.result()
            res[r["cond"]["name"]] = r
            print(f"  done {r['cond']['name']:18s} N {r['cond']['N']:6d}  "
                  f"S(end) {r['series'][-1]['single_fraction']:.3f}  {r['wall']:6.0f} s",
                  flush=True)
    print(f"all runs: {time.time() - t0:.0f} s wall")
    res = {c["name"]: res[c["name"]] for c in conditions(scale)}
    mono, rd = evaluate(res)
    write_data(res, data)
    figures(res, mono, rd, figs, sc["L"])


if __name__ == "__main__":
    main()
