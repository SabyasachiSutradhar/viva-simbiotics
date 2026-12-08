"""F13 - `site_adhesion`: site-to-site spring bonds between cells.

GOAL
    Check every rule of the port extension `site_adhesion`, the cell-cell
    bonds of the biofilm Ridges model (sitebonds.rs header):
      A. the bond force: tension-only spring strength*e*(d - r_a - r_b)
         between the two SITES, e = mean eps level (each clipped to 0..1),
         split onto a rod's caps by the site's fraction; no bond beyond range;
      B. attachment kinetics: P(attach per attempt) = 1 - exp(-rate e T),
         attempts every form_interval T;
      C. limits: at most `slots` bonds per site and one bond per partner
         cell at a site;
      D. site placement: `sites` evenly spaced along the spine, ends
         included (1 = the middle);
      E. Bell detachment: survival exp(-k0 exp(F/f0) t) under a constant
         load F;
      F. hand-over at division: each bond moves to the nearest site of the
         two new cells, ties going to the site nearer the partner.

SYSTEM (composite.yaml; parts edit the force and place cells 20 um apart)
    400 um periodic box; spheres r = 0.5, rods radius 0.4, spine 2.0, equal caps.
    Forces: site_adhesion and interactions (rod spine). TIME_STEP 0.01 s.
      A. strength 4, range 1, rate 1e6 (every pair in range attaches at the
         first attempt), sites 3, slots 4, k0 0. Sphere pairs at surface gaps
         -0.1 .. 1.1, levels (1,1); at gap 0.5 levels (1,0.5), (0.4,0.4),
         (2,2); a sphere 0.3 above a rod's middle; two parallel rods 1.2
         apart (axis to axis).
      B. 300 sphere pairs at gap 0.3, strength 0 (no motion), k0 0:
         (rate 2, e 1, T = dt), (rate 2, e 0.5, T = dt), (rate 2, e 1, T = 0.25 s).
      C. range 0.5: a hub sphere with 6 partners at gap 0.3 (+-x, +-y, +-z),
         slots 1, 2, 4, 6; two spheres (one bond at most); two parallel rods.
      D. range 0.03, slots 4, sites 1, 2, 3, 5: spheres 0.01 above each
         expected site and, around a second rod, decoys 0.01 above the
         midpoints between sites (out of range of every site); probes cycle
         through +y, +z, -y, -z so no two probes are within range.
      E. spheres held in place by a huge viscosity (ETA_HOLD = 1e9 pN s/um^2,
         so a loaded bond keeps its stretch: dx = dt F / gamma ~ 1e-12 um
         per step), strength 2, k0 0.2, f0 0.5, 300 pairs each: slack
         (gap -0.1, F = 0), gap 0.5 with e 0.5 (F = 0.5) and e 1 (F = 1).
      F. range 0.3: a rod with spheres bonded 0.1 off site 0 (x = -1, +y),
         near the middle site (x = +0.2 or -0.2, +z) and off site 2 (x = +1,
         -y); after one step the rod is divided in half (divide_cell).
    MODE: updated only (site_adhesion and per-cell eps levels are port
    extensions; base refuses them). Dynamics: viscosity ETA = 1 pN s/um^2
    (ETA_HOLD in E), temperature 0. No part relies on random motion: B, C,
    D, F use strength 0 (nothing moves) and E holds the cells with drag.

PREDICTION / PASS
    A. Bonds are read with World.site_bond_points(); forces predicted from
       them, and read back from the second step of the overdamped update
       (dx = dt M F, T = 0): a sphere F = gamma dx/dt, gamma = 6 pi ETA r; a
       rod end node F = [g_par uu + g_perp (I - uu)] dx/dt with u the axis at
       the start of the step (vk.rod_cap_drag); within 1e-9 x strength;
       bond count as expected (one per sphere pair in range).
    B. Bonded fraction after N steps = 1 - exp(-rate e T * attempts),
       attempts = floor((N-1)/every) + 1; max |z| < 4 (binomial s.e.).
    C. Hub bonds = min(slots, 6); a sphere pair has 1 bond; rod pairs form a
       matching (no site bonded twice to the same partner).
    D. Each on-site sphere bonded to the expected site (to 1e-12), decoys never.
    E. Surviving fraction after N steps = exp(-k0 e^(F/f0) dt (N-1)); max |z| < 4.
    F. Each bond lands on the site the nearest-site rule picks.

Run:  PYTHONPATH=$PWD python Validation/F_forces/F13_site_adhesion/code/run_site_adhesion.py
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
ETA_HOLD = 1.0e9                            # part E: cells effectively fixed
DT = 0.01
R_BALL, R_ROD, SPINE = 0.5, 0.4, 2.0
SLOT = 20.0
TOL = 1e-9
X = np.array([1.0, 0.0, 0.0])


# ---------------------------------------------------------------- helpers
def origin(k):
    return np.array([-190.0 + SLOT * (k % 19), -190.0 + SLOT * ((k // 19) % 19),
                     -190.0 + SLOT * (k // 361)])


def node_force(x0, x1, r):
    """Updated mode, T = 0: the force on each node of one cell from one
    step, inverting dx = dt M F (sphere or rod end node)."""
    x0, x1 = np.asarray(x0, float), np.asarray(x1, float)
    dx = x1 - x0
    if len(x0) == 1:
        return vk.sphere_drag(ETA, r) * dx / DT
    axis = x0[1] - x0[0]
    spine = np.linalg.norm(axis)
    u = axis / spine
    g_par, g_perp = vk.rod_cap_drag(ETA, r, spine)
    d_par = (dx @ u)[:, None] * u
    return (g_par * d_par + g_perp * (dx - d_par)) / DT


def make(groups, force, constants=None, eta=ETA):
    """groups: list of lists of (kind, centre, level) with kind 'ball' or
    ('rod', axis). Returns (composite, world, flat body list)."""
    doc = vk.load_composite_doc(HERE / "composite.yaml")
    cfg = vk.sim_config(doc)
    spec = cfg["spec"]
    spec["forces"][0].update(force)
    spec["constants"].update(constants or {})
    cells, levels, bodies = [], [], []
    for gi, g in enumerate(groups):
        o = origin(gi)
        for kind, c, lev in g:
            p = o + np.asarray(c, float)
            if kind == "ball":
                cells.append({"species": "ball", "position": p.tolist()})
            else:
                cells.append({"species": "rod", "position": p.tolist(),
                              "orientation": list(map(float, kind[1]))})
            levels.append(lev)
            bodies.append((gi, kind, p, lev))
    spec["cells"] = cells
    cfg["initial_eps_levels"] = levels
    vk.set_mode(doc, "updated", dynamics={"viscosity": eta, "temperature": 0.0})
    comp = vk.build(doc)
    return comp, vk.world_of(comp), bodies


def step_to(comp, w, n):
    """Advance the engine to step n (guards against the clock skip)."""
    while w.step_count() < n:
        comp.run(DT)


def sites_of(kind, p, ends, n_sites):
    if kind == "ball":
        return [np.asarray(p)]
    a, b = np.asarray(ends[0]), np.asarray(ends[1])
    fr = [0.5] if n_sites == 1 else [j / (n_sites - 1) for j in range(n_sites)]
    return [a + f * (b - a) for f in fr]


def locate(point, site_table):
    """(cell index, site index, fraction) of the site at `point`."""
    for ci, sites in enumerate(site_table):
        for sj, s in enumerate(sites):
            if np.linalg.norm(s - point) < 1e-9:
                return ci, sj
    raise AssertionError(f"bond end {point} is not at any site")


def binom_z(meas, p, n):
    se = np.sqrt(np.maximum(p * (1 - p), 1e-12) / n)
    return (meas - p) / se


# ---------------------------------------------------------------- part A
def part_a(rows):
    strength, rng = 4.0, 1.0
    gaps = [-0.1, 0.1, 0.3, 0.6, 0.9, 1.1]
    groups, labels = [], []
    for g in gaps:
        groups.append([("ball", [0, 0, 0], 1.0), ("ball", [2 * R_BALL + g, 0, 0], 1.0)])
        labels.append((f"spheres gap {g}", 1.0 if g < rng else 0.0))
    for la, lb in [(1.0, 0.5), (0.4, 0.4), (2.0, 2.0)]:
        groups.append([("ball", [0, 0, 0], la), ("ball", [2 * R_BALL + 0.5, 0, 0], lb)])
        labels.append((f"spheres levels ({la}, {lb})", 1.0))
    groups.append([(("rod", X), [0, 0, 0], 1.0), ("ball", [0, R_ROD + R_BALL + 0.3, 0], 1.0)])
    labels.append(("rod + sphere above middle", 1.0))
    groups.append([(("rod", X), [0, 0, 0], 1.0), (("rod", X), [0, 1.2, 0], 1.0)])
    labels.append(("parallel rods 1.2 apart", None))
    force = {"strength": strength, "range": rng, "rate": 1e6, "sites": 3, "slots": 4, "k0": 0.0}
    comp, w, bodies = make(groups, force)
    rec1 = vk.record(comp, DT, DT, ["agent_positions", "agent_ends"])
    pts = [(np.array(a), np.array(b)) for a, b in w.site_bond_points()]
    rec2 = vk.record(comp, 2 * DT, DT, ["agent_positions", "agent_ends"])
    ends1, ends2 = rec1["agent_ends"][-1], rec2["agent_ends"][-1]
    pos1, pos2 = rec1["agent_positions"][-1], rec2["agent_positions"][-1]
    still = max(np.abs(np.array(rec1["agent_positions"][-1]) - np.array(rec1["agent_positions"][0])).max(), 0)
    radii = list(w.radii())

    def nodes(ends, pos):
        return [np.array(e) if e is not None else np.array([p]) for e, p in zip(ends, pos)]
    n1, n2 = nodes(ends1, pos1), nodes(ends2, pos2)
    f_eng = [node_force(a, b, r) for a, b, r in zip(n1, n2, radii)]
    table = [sites_of(k if k == "ball" else "rod", p, e, 3)
             for (_g, k, p, _l), e in zip(bodies, ends1)]
    table = [sites_of("ball" if b[1] == "ball" else "rod", n1[i][0], n1[i] if b[1] != "ball" else None, 3)
             for i, b in enumerate(bodies)]
    f_pred = [np.zeros_like(a) for a in n1]
    per_group = {}
    for pa, pb in pts:
        ca, sa = locate(pa, table)
        cb, sb = locate(pb, table)
        per_group[bodies[ca][0]] = per_group.get(bodies[ca][0], 0) + 1
        ra = R_BALL if bodies[ca][1] == "ball" else R_ROD
        rb = R_BALL if bodies[cb][1] == "ball" else R_ROD
        clip = lambda e: min(max(e, 0.0), 1.0)   # noqa: E731
        e = 0.5 * (clip(bodies[ca][3]) + clip(bodies[cb][3]))
        line = pb - pa
        d = np.linalg.norm(line)
        if d <= ra + rb:
            continue
        f = strength * e * (d - ra - rb) * line / d
        for ci, sj, sign in ((ca, sa, 1.0), (cb, sb, -1.0)):
            if bodies[ci][1] == "ball":
                f_pred[ci][0] += sign * f
            else:
                s = sj / 2
                f_pred[ci][0] += sign * (1 - s) * f
                f_pred[ci][1] += sign * s * f
    ok_all = still == 0.0
    print(f"A. bonds formed at step 1 exert nothing then (max displacement {still:.1e})")
    for gi, (label, n_exp) in enumerate(labels):
        idx = [i for i, b in enumerate(bodies) if b[0] == gi]
        fe = np.vstack([f_eng[i] for i in idx])
        fp = np.vstack([f_pred[i] for i in idx])
        err = np.abs(fe - fp).max() / strength
        net = np.abs(fe.sum(axis=0)).max() / strength
        nb = per_group.get(gi, 0)
        ok = err < TOL and net < TOL and (n_exp is None or nb == n_exp)
        ok_all &= ok
        mag = np.linalg.norm(fe[-1]) if bodies[idx[-1]][1] == "ball" else np.linalg.norm(fe[-2:].sum(axis=0))
        print(f"A. {label:<30} bonds {nb}, |F| on 2nd cell {mag:.6f}, max error {err:.1e}, "
              f"net {net:.1e}  {vk.verdict(ok)}")
        rows.append(("A", label, nb, mag, err, vk.verdict(ok)))
    return ok_all


# ---------------------------------------------------------------- part B
def part_b(rows):
    n_pairs, t_end = 300, 1.5
    conds = [("rate 2, e 1, T = dt", 2.0, 1.0, 0.0),
             ("rate 2, e 0.5, T = dt", 2.0, 0.5, 0.0),
             ("rate 2, e 1, T = 0.25 s", 2.0, 1.0, 0.25)]
    curves, ok_all = [], True
    for label, rate, e, T in conds:
        groups = [[("ball", [0, 0, 0], e), ("ball", [2 * R_BALL + 0.3, 0, 0], e)]
                  for _ in range(n_pairs)]
        force = {"strength": 0.0, "range": 1.0, "rate": rate, "k0": 0.0, "form_interval": T}
        comp, w, _b = make(groups, force)
        every = max(int(round(T / DT)), 1)
        steps, frac = [], []
        n_total = int(round(t_end / DT))
        for n in range(1, n_total + 1):
            step_to(comp, w, n)
            steps.append(n)
            frac.append(w.site_bond_count() / n_pairs)
        steps, frac = np.array(steps), np.array(frac)
        attempts = (steps - 1) // every + 1
        pred = 1 - np.exp(-rate * e * every * DT * attempts)
        z = binom_z(frac, pred, n_pairs)
        ok = np.abs(z).max() < 4 and w.site_bond_count() <= n_pairs
        ok_all &= ok
        print(f"B. {label:<24} bonded at t = {t_end}: {frac[-1]:.3f} (predicted {pred[-1]:.3f}); "
              f"max |z| over time {np.abs(z).max():.2f}  {vk.verdict(ok)}")
        curves.append((label, steps * DT, frac, pred))
        for t, f, p in zip(steps * DT, frac, pred):
            rows.append(("B", label, round(t, 4), f, p, ""))
    return ok_all, curves


# ---------------------------------------------------------------- part C
def part_c(rows):
    ok_all = True
    d = 2 * R_BALL + 0.3
    hub = [("ball", [0, 0, 0], 1.0)] + [("ball", list(d * v), 1.0) for v in
                                        np.vstack([np.eye(3), -np.eye(3)])]
    for slots in (1, 2, 4, 6):
        comp, w, _b = make([hub], {"range": 0.5, "slots": slots, "strength": 0.0})
        step_to(comp, w, 1)
        counts = w.cell_site_bond_counts()
        ok = counts[0] == min(slots, 6) and w.site_bond_count() == min(slots, 6)
        ok_all &= ok
        print(f"C. hub with 6 partners, slots {slots}: hub bonds {counts[0]}, "
              f"total {w.site_bond_count()} (expected {min(slots, 6)})  {vk.verdict(ok)}")
        rows.append(("C", f"hub slots {slots}", counts[0], min(slots, 6), "", vk.verdict(ok)))
    # one bond per partner: spheres; rods (a matching), over 20 seeds' worth of pairs
    groups = [[("ball", [0, 0, 0], 1.0), ("ball", [d, 0, 0], 1.0)]] + \
             [[(("rod", X), [0, 0, 0], 1.0), (("rod", X), [0, 1.2, 0], 1.0)] for _ in range(40)]
    comp, w, bodies = make(groups, {"range": 1.0, "slots": 4, "strength": 0.0})
    step_to(comp, w, 1)
    ends = w.rod_ends()
    table = [sites_of("ball" if b[1] == "ball" else "rod", b[2], ends[i], 3) for i, b in enumerate(bodies)]
    pairs_per_group = {}
    for pa, pb in w.site_bond_points():
        ca, sa = locate(np.array(pa), table)
        cb, sb = locate(np.array(pb), table)
        pairs_per_group.setdefault(bodies[ca][0], []).append(((ca, sa), (cb, sb)))
    sphere_ok = len(pairs_per_group.get(0, [])) == 1
    hist, matching = {}, True
    for gi in range(1, len(groups)):
        ps = pairs_per_group.get(gi, [])
        hist[len(ps)] = hist.get(len(ps), 0) + 1
        ends_a = [p[0] for p in ps]
        ends_b = [p[1] for p in ps]
        matching &= len(set(ends_a)) == len(ends_a) and len(set(ends_b)) == len(ends_b)
        for (ca, sa), (cb, sb) in ps:
            matching &= abs(sa - sb) <= 1   # diagonal a0-b2 is out of range
    ok = sphere_ok and matching and set(hist) <= {2, 3}
    ok_all &= ok
    print(f"C. two spheres: {len(pairs_per_group.get(0, []))} bond; 40 parallel rod pairs: "
          f"bonds per pair {dict(sorted(hist.items()))}, every pair a matching: {matching}  "
          f"{vk.verdict(ok)}")
    rows.append(("C", "rod pairs: bonds per pair histogram", str(hist), "2 or 3", "", vk.verdict(ok)))
    return ok_all, hist


# ---------------------------------------------------------------- part D
def part_d(rows):
    ok_all = True
    placements = {}
    for n in (1, 2, 3, 5):
        fr = [0.5] if n == 1 else [j / (n - 1) for j in range(n)]
        mids = [0.0, 1.0] if n == 1 else [0.5 * (fr[j] + fr[j + 1]) for j in range(n - 1)]
        h = R_ROD + R_BALL + 0.01
        # probes cycle through 4 directions around the axis, so neighbours
        # are >= 1.38 um apart (no sphere-sphere bonds); decoys on a 2nd rod
        dirs = [np.array(v) for v in ([0, 1, 0], [0, 0, 1], [0, -1, 0], [0, 0, -1])]
        on = [(("rod", X), [0, 0, 0], 1.0)] + \
            [("ball", (np.array([-1 + 2 * f, 0, 0]) + h * dirs[j % 4]).tolist(), 1.0)
             for j, f in enumerate(fr)]
        dec = [(("rod", X), [0, 0, 0], 1.0)] + \
            [("ball", (np.array([-1 + 2 * f, 0, 0]) + h * dirs[j % 4]).tolist(), 1.0)
             for j, f in enumerate(mids)]
        comp, w, bodies = make([on, dec], {"range": 0.03, "sites": n, "slots": 4, "strength": 0.0})
        step_to(comp, w, 1)
        ends = w.rod_ends()
        a, b = np.array(ends[0][0]), np.array(ends[0][1])
        counts = w.cell_site_bond_counts()
        counts = counts[:1 + len(fr)] + counts[2 + len(fr):]   # drop the 2nd rod's own count
        found = []
        for pa, pb in w.site_bond_points():
            if np.linalg.norm(np.array(pa) - b) > 5 and np.linalg.norm(np.array(pb) - b) > 5:
                continue   # a decoy bonded on the 2nd rod: counted below
            def on_axis(q):
                q = np.array(q)
                f = (q - a) @ (b - a) / ((b - a) @ (b - a))
                return np.linalg.norm(q - (a + f * (b - a))) < 1e-9, f
            (ia, fa), (ib, fb) = on_axis(pa), on_axis(pb)
            assert ia != ib, "every bond must join the rod to a sphere"
            found.append(fa if ia else fb)
        found = sorted(found)
        on_ok = all(c == 1 for c in counts[1:1 + len(fr)])
        decoy_ok = all(c == 0 for c in counts[1 + len(fr):])
        pos_ok = len(found) == len(fr) and np.allclose(found, fr, atol=1e-12, rtol=0)
        ok = on_ok and decoy_ok and pos_ok
        ok_all &= ok
        placements[n] = found
        print(f"D. sites {n}: bonded site fractions {np.round(found, 12).tolist()}, "
              f"decoys bonded {sum(counts[1 + len(fr):])}  {vk.verdict(ok)}")
        rows.append(("D", f"sites {n}", str(np.round(found, 6).tolist()), str(fr), "", vk.verdict(ok)))
    return ok_all, placements


# ---------------------------------------------------------------- part E
def part_e(rows):
    n_pairs, t_end = 300, 6.0
    k0, f0, strength = 0.2, 0.5, 2.0
    conds = [("slack, F = 0", -0.1, 1.0), ("F = 0.5", 0.5, 0.5), ("F = 1.0", 0.5, 1.0)]
    groups, tags = [], []
    for ci, (_l, g, e) in enumerate(conds):
        for _ in range(n_pairs):
            groups.append([("ball", [0, 0, 0], e), ("ball", [2 * R_BALL + g, 0, 0], e)])
            tags.append(ci)
    comp, w, _b = make(groups, {"strength": strength, "range": 1.0, "rate": 1e6, "k0": k0,
                                "f0": f0, "form_interval": 1000.0}, eta=ETA_HOLD)
    tags = np.array(tags)
    n_total = int(round(t_end / DT))
    surv = []
    pos0 = np.array(w.positions())
    for n in range(1, n_total + 1):
        step_to(comp, w, n)
        c = np.array(w.cell_site_bond_counts())[0::2]
        surv.append([np.mean(c[tags == k]) for k in range(len(conds))])
    drift = np.abs(np.array(w.positions()) - pos0).max()
    surv = np.array(surv)
    assert len(w.site_bond_points()) <= 3 * n_pairs
    steps = np.arange(1, n_total + 1)
    curves, ok_all = [], True
    for k, (label, g, e) in enumerate(conds):
        F = 0.0 if g <= 0 else strength * e * g
        rate = k0 * np.exp(F / f0)
        pred = np.exp(-rate * DT * (steps - 1))
        z = binom_z(surv[:, k], pred, n_pairs)
        ok = np.abs(z).max() < 4 and surv[0, k] == 1.0
        ok_all &= ok
        # rate fit: -ln S vs t
        good = surv[:, k] > 0.05
        fit = -np.polyfit((steps[good] - 1) * DT, np.log(surv[good, k]), 1)[0] if good.sum() > 5 else np.nan
        print(f"E. {label:<14} Bell rate k0 e^(F/f0) = {rate:.4f}/s, fitted {fit:.4f}/s; "
              f"max |z| {np.abs(z).max():.2f}  {vk.verdict(ok)}")
        curves.append((label, (steps - 1) * DT, surv[:, k], pred, rate, fit))
        rows.append(("E", label, F, rate, fit, vk.verdict(ok)))
    print(f"   (the spheres, held by viscosity {ETA_HOLD:g}, moved at most {drift:.1e} um, "
          f"so each load stayed fixed)")
    return ok_all and drift < 1e-6, curves


# ---------------------------------------------------------------- part F
def part_f(rows):
    ok_all, shown = True, None
    h = R_ROD + R_BALL + 0.1
    for xm in (0.2, -0.2):
        # spheres at +y, +z, -y around the rod: >= 1.6 um apart, no sphere-sphere bonds
        cells = [(("rod", X), [0, 0, 0], 1.0), ("ball", [-1.0, h, 0], 1.0),
                 ("ball", [xm, 0, h], 1.0), ("ball", [1.0, -h, 0], 1.0)]
        comp, w, _b = make([cells], {"range": 0.3, "sites": 3, "slots": 4, "strength": 0.0})
        step_to(comp, w, 1)
        ends0 = w.rod_ends()[0]
        a0, a1 = np.array(ends0[0]), np.array(ends0[1])
        old_sites = [a0, 0.5 * (a0 + a1), a1]
        # partner sphere -> old rod site
        bonds_before = []
        for pa, pb in w.site_bond_points():
            pa, pb = np.array(pa), np.array(pb)
            rod_pt, sph = (pa, pb) if any(np.linalg.norm(pa - s) < 1e-9 for s in old_sites) else (pb, pa)
            bonds_before.append((sph, rod_pt))
        ids = w.cell_ids()
        w.divide_cell(int(ids[0]), 0.5)
        ends = w.rod_ends()
        rods = [i for i, e in enumerate(ends) if e is not None]
        cand = []
        for i in rods:
            p, q = np.array(ends[i][0]), np.array(ends[i][1])
            cand += [(i, j, p + f * (q - p)) for j, f in enumerate((0.0, 0.5, 1.0))]
        after = {}
        for pa, pb in w.site_bond_points():
            pa, pb = np.array(pa), np.array(pb)
            if any(np.linalg.norm(pa - c[2]) < 1e-9 for c in cand):
                after[tuple(np.round(pb, 9))] = pa
            else:
                after[tuple(np.round(pa, 9))] = pb
        for sph, old in bonds_before:
            dist = np.array([np.linalg.norm(c[2] - old) for c in cand])
            to_p = np.array([np.linalg.norm(c[2] - sph) for c in cand])
            # nearest site; ties within 1e-6 um go to the site nearer the partner
            best = min(range(len(cand)), key=lambda k: dist[k])
            tied = [k for k in range(len(cand)) if dist[k] - dist[best] <= 1e-6]
            pick = min(tied, key=lambda k: (to_p[k], k))
            got = after.get(tuple(np.round(sph, 9)))
            ok = got is not None and np.linalg.norm(got - cand[pick][2]) < 1e-9
            ok_all &= ok
            label = (f"sphere at x = {sph[0] - origin(0)[0]:+.1f}: old site x = {old[0] - origin(0)[0]:+.2f} -> "
                     f"new cell {rods.index(cand[pick][0])} site {cand[pick][1]} "
                     f"(x = {cand[pick][2][0] - origin(0)[0]:+.3f}; {len(tied)} tied)")
            print(f"F. middle sphere at {xm:+.1f}: {label}  {vk.verdict(ok)}")
            rows.append(("F", f"middle sphere at {xm:+.1f}", label, "", "", vk.verdict(ok)))
        if shown is None:
            shown = (old_sites, [(np.array(ends[i][0]), np.array(ends[i][1])) for i in rods],
                     bonds_before, after)
    return ok_all, shown


def main():
    mode = vk.current_mode(MODES)
    DATA, FIGS = vk.out_dirs(HERE.parent, mode)
    print(vk.banner(f"F13 site_adhesion (mode {mode})"))
    rows_a, rows_b, rows_c, rows_d, rows_e, rows_f = [], [], [], [], [], []
    ok_a = part_a(rows_a)
    ok_b, kin = part_b(rows_b)
    ok_c, hist = part_c(rows_c)
    ok_d, _pl = part_d(rows_d)
    ok_e, bell = part_e(rows_e)
    ok_f, shown = part_f(rows_f)
    all_ok = ok_a and ok_b and ok_c and ok_d and ok_e and ok_f
    vk.write_csv(DATA / "A_force.csv", ["part", "case", "bonds", "F_on_second_cell", "max_err_rel",
                                        "verdict"], rows_a)
    vk.write_csv(DATA / "B_attachment.csv", ["part", "condition", "time", "fraction_bonded",
                                             "predicted", "_"], rows_b)
    vk.write_csv(DATA / "C_limits.csv", ["part", "case", "measured", "expected", "_", "verdict"], rows_c)
    vk.write_csv(DATA / "D_sites.csv", ["part", "sites", "bonded_fractions", "expected", "_",
                                        "verdict"], rows_d)
    vk.write_csv(DATA / "E_bell.csv", ["part", "condition", "F", "rate_predicted", "rate_fitted",
                                       "verdict"], rows_e)
    vk.write_csv(DATA / "E_bell_survival.csv", ["condition", "time", "surviving", "predicted"],
                 [(lab, round(t, 4), s, p) for lab, ts, ss, ps, _r, _f in bell
                  for t, s, p in zip(ts, ss, ps)])
    vk.write_csv(DATA / "F_division.csv", ["part", "case", "result", "_", "__", "verdict"], rows_f)

    plt = vk.plt
    fig, axs = plt.subplots(1, 3, figsize=(14, 3.9))
    a, b, c = axs
    for k, (label, t, frac, pred) in enumerate(kin):
        a.plot(t, frac, "-", color=vk.COLORS[k], lw=1.2, label=label)
        a.plot(t, pred, "--", color="k", lw=0.8)
    a.set_xlabel("time (s)")
    a.set_ylabel("fraction of pairs bonded")
    a.set_title("B. attachment (dashed: 1 - exp(-rate e T n))")
    a.legend(frameon=False, fontsize=8)
    for k, (label, t, s, p, rate, _fit) in enumerate(bell):
        b.semilogy(t, np.where(s > 0, s, np.nan), "-", color=vk.COLORS[k], lw=1.2,
                   label=f"{label}: k = {rate:.3f}/s")
        b.semilogy(t, p, "--", color="k", lw=0.8)
    b.set_xlabel("time since attachment (s)")
    b.set_ylabel("fraction of bonds surviving")
    b.set_title("E. Bell detachment (dashed: exp(-k0 e$^{F/f_0}$ t))")
    b.legend(frameon=False, fontsize=8)
    old_sites, new_rods, bonds_before, after = shown
    ox = origin(0)
    for p, q in new_rods:
        c.plot([p[0] - ox[0], q[0] - ox[0]], [p[1] - ox[1] - 0.6, q[1] - ox[1] - 0.6], "-",
               lw=8, color="0.8", solid_capstyle="round")
        for f in (0, 0.5, 1):
            s = p + f * (q - p)
            c.plot(s[0] - ox[0], s[1] - ox[1] - 0.6, "k.", ms=5)
    c.plot([old_sites[0][0] - ox[0], old_sites[2][0] - ox[0]], [0.6, 0.6], "-", lw=8,
           color="0.8", solid_capstyle="round")
    for s in old_sites:
        c.plot(s[0] - ox[0], 0.6, "k.", ms=5)
    for k, (sph, old) in enumerate(bonds_before):
        new = after.get(tuple(np.round(sph, 9)))
        col = vk.COLORS[k]
        c.annotate("", xy=(new[0] - ox[0], -0.55), xytext=(old[0] - ox[0], 0.55),
                   arrowprops=dict(arrowstyle="->", color=col, lw=1.2))
        c.plot(sph[0] - ox[0], 1.4, "o", color=col, ms=9, mfc="none")
    c.text(-3.7, 0.6, "before", va="center", fontsize=9)
    c.text(-3.7, -0.6, "after", va="center", fontsize=9)
    c.set_xlim(-3.8, 2.8)
    c.set_ylim(-1.2, 1.9)
    c.set_yticks([])
    c.set_xlabel("x (um)")
    c.set_title("F. hand-over at division (o partner spheres)")
    fig.tight_layout()
    vk.save(fig, FIGS / "site_adhesion.svg")
    print(f"\nOVERALL: {vk.verdict(all_ok)}")
    return 0 if all_ok else 1


if __name__ == "__main__":
    raise SystemExit(main())
