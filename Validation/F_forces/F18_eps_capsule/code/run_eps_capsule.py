"""F18 - `eps_capsule`: the separation between two cells as a readout of EPS.

GOAL
    Cells secrete EPS, the matrix sits between them, and the distance they
    settle at is what the matrix thickness looks like from outside. This case
    checks that the separation really is that readout, quantitatively: not
    only that more EPS pushes cells further apart, but that a measured
    separation can be INVERTED back to the EPS surface density the cells
    carry, and over what range that inversion is trustworthy.

    The engine's claim (crates/simbiotics-core/src/capsule.rs) is

        A       = 2 pi r L + 4 pi r^2          the cell's own surface
        sigma   = E / A                        EPS per unit surface
        r_eps   = r_max sigma^h / (half^h + sigma^h)
        d       = R_eff_a + R_eff_b = 2 r + r_eps(sigma_a) + r_eps(sigma_b)

    where `d` is the centre distance of two spheres, or the axis-to-axis
    distance of two rods.

SYSTEM (composite.yaml, rewritten per case)
    40 um solid box; two spheres of radius 0.4 um (the Ridges rod radius)
    head-on along x, or two parallel rods of radius 0.4. Forces: the stiff
    body contact `collisions_complete` k = 100, the capsule (r_max = 0.3 um,
    half = 2.0, hill = 1, k_eps = 5 pN/um) and the rod spine spring. Some
    cases add `site_adhesion` so the pair is bonded as well as repelled.
    TIME_STEP 0.01 s, viscosity 1.0 pN s/um^2, so the stability bound
    dt < gamma/k = 7.54/100 = 0.0754 s holds with room to spare.
    MODE: updated only. `eps_capsule` is a port extension and base refuses it.

CHECKS
    1  separation vs EPS over three decades, and the INVERSION back to sigma
    2  production: both cells secrete at rate s from contact, d(t) against
       the quasi-static prediction, plus a deliberately fast case that shows
       where the quasi-static reading stops holding
    3  two-sided continuity: the same rest separation approached from overlap
       and from outside by a bond
    4  asymmetric pair: one capsuled cell and one bare one
    5  isolation: a thick shell must NOT change sedimentation speed or the
       diffusion coefficient (EPS is not cytoplasm; `body.radius()` feeds
       drag, mass and gravity and must stay untouched)
    6  growth dilution: the same EPS on a longer rod gives a thinner shell
    7  division: both daughters keep the mother's shell, up to the two fresh
       end caps
    8  thermal: with the bond stiffness set equal to k_eps the well is
       symmetric and harmonic, so var(d) = kT / k_eps
    9  rods: the same law on two parallel rods, with the barrel in the area

MEASUREMENT / PASS
    Each deterministic case is relaxed until the largest node speed falls
    below SETTLE_V um/s, then the separation is read. Predictions come from
    the closed form above, evaluated in numpy here; no engine quantity is
    used to predict an engine quantity. Tolerances are stated per check and
    are absolute in um unless marked otherwise.

Run:  PYTHONPATH=$PWD python Validation/F_forces/F18_eps_capsule/code/run_eps_capsule.py
"""
from __future__ import annotations

import pathlib
import sys

import numpy as np

HERE = pathlib.Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[2] / "common"))
import valkit as vk  # noqa: E402

MODES = ("updated",)

# -- the model ---------------------------------------------------------------
R = 0.4                     # um, cell radius (the Ridges rod radius)
R_MAX = 0.3                 # um, saturated shell thickness
HALF = 2.0                  # EPS surface density at half the maximum
HILL = 1.0
K_EPS = 5.0                 # pN/um, the soft shell spring
K_BODY = 100.0              # pN/um, the stiff body contact
ETA = 1.0                   # pN s / um^2
DT = 0.01                   # s
SPINE = 2.0                 # um, rod spine for the rod cases

DYNAMICS = {"viscosity": ETA, "temperature": 0.0}
GAMMA = vk.sphere_drag(ETA, R)          # 6 pi eta r
TAU = GAMMA / K_EPS                     # relaxation time of the shell spring

# -- measurement ---------------------------------------------------------------
SETTLE_V = 1e-7             # um/s, "stopped" for the deterministic cases
SETTLE_MAX = 200_000        # steps before giving up on settling
TOL = 2e-3                  # um, separation tolerance (0.7% of r_max)

CASE = HERE.parent
MODE = vk.current_mode(MODES)
DATA, FIGS = vk.out_dirs(CASE, MODE)

_results: list[tuple[str, str, bool]] = []


def check(name, ok, detail=""):
    _results.append((name, detail, bool(ok)))
    print(f"    {name:<58s} {detail}  {vk.verdict(ok)}")
    return bool(ok)


# ---------------------------------------------------------------------------
# the closed form the engine is checked against
# ---------------------------------------------------------------------------
def area(r=R, spine=0.0):
    """Surface of a capped cylinder; a sphere when spine = 0."""
    return 2 * np.pi * r * spine + 4 * np.pi * r * r


def thickness(sigma):
    """r_eps from the EPS surface density."""
    s = np.maximum(np.asarray(sigma, float), 0.0)
    return R_MAX * s**HILL / (HALF**HILL + s**HILL)


def predicted_separation(e_a, e_b, r=R, spine=0.0):
    a = area(r, spine)
    return 2 * r + thickness(np.asarray(e_a) / a) + thickness(np.asarray(e_b) / a)


def inferred_sigma(d, r=R):
    """Invert the measured separation of an identical pair back to sigma.

    r_eps = (d - 2r)/2, then the Hill inverse. Returns inf once the shell
    has saturated, where the inversion carries no information.
    """
    r_eps = (np.asarray(d, float) - 2 * r) / 2.0
    frac = np.clip(r_eps / R_MAX, 0.0, 1.0 - 1e-15)
    return HALF * (frac / (1.0 - frac)) ** (1.0 / HILL)


# ---------------------------------------------------------------------------
# building and relaxing a pair
# ---------------------------------------------------------------------------
def make(cells, *, bonds=False, temperature=0.0, delta_rho=None,
         capsule=True, species=None, seed=11):
    """A world with `cells` placed, built from composite.yaml."""
    doc = vk.load_composite_doc(HERE / "composite.yaml")
    spec = vk.sim_config(doc)["spec"]
    spec["cells"] = cells
    spec["seed"] = seed
    if species is not None:
        spec["species"] = species
    forces = [{"type": "collisions_complete", "k": K_BODY}, {"type": "interactions"}]
    if capsule:
        forces.append({"type": "eps_capsule", "r_max": R_MAX, "half": HALF,
                       "hill": HILL, "stiffness": K_EPS})
    if bonds:
        # k0 = 0 and a huge f0: the bond never detaches, so the rest length
        # is what is under test rather than the Bell kinetics (that is F13).
        forces.append({"type": "site_adhesion", "range": 0.6,
                       "strength": bonds if bonds is not True else 20.0,
                       "rate": 1e9, "sites": 1, "slots": 6,
                       "k0": 0.0, "f0": 1e9})
    spec["forces"] = forces
    dyn = dict(DYNAMICS, temperature=temperature)
    if delta_rho is not None:
        dyn["delta_rho"] = delta_rho
    vk.set_mode(doc, MODE, dynamics=dyn)
    return vk.world_of(vk.build(doc))


def two_balls(sep):
    return [{"species": "ball", "position": [-sep / 2, 0.0, 0.0]},
            {"species": "ball", "position": [sep / 2, 0.0, 0.0]}]


def two_rods(sep, spine=SPINE):
    sp = [{"name": "ball", "diameter": 2 * R, "sites": 1},
          {"name": "rod", "sites": 1,
           "morphology": {"type": "bacillus", "length": spine, "radius": R}}]
    cells = [{"species": "rod", "position": [0.0, -sep / 2, 0.0],
              "orientation": [1.0, 0.0, 0.0]},
             {"species": "rod", "position": [0.0, sep / 2, 0.0],
              "orientation": [1.0, 0.0, 0.0]}]
    return cells, sp


def set_eps(w, amounts):
    ids = list(w.cell_ids())
    assert len(ids) == len(amounts), (ids, amounts)
    assert w.set_cell_eps_amounts(ids, [float(a) for a in amounts]) == len(ids)
    return ids


def settle(w, max_steps=SETTLE_MAX):
    """Step until the fastest node is slower than SETTLE_V. Returns steps."""
    prev = np.array(w.positions(), float)
    for n in range(1, max_steps + 1):
        w.step()
        cur = np.array(w.positions(), float)
        if n % 50 == 0:
            v = np.abs(cur - prev).max() / (50 * DT)
            if v < SETTLE_V:
                return n
            prev = cur
        elif n % 50 == 1:
            prev = cur
    return max_steps


def centre_sep(w):
    p = np.array(w.positions(), float)
    return float(np.linalg.norm(p[1] - p[0]))


def axis_sep(w):
    """Axis-to-axis distance of two parallel rods lying along x."""
    e = np.array(w.cell_end_positions(), float).reshape(-1, 2, 3)
    c = e.mean(axis=1)
    return float(np.linalg.norm(c[1] - c[0]))


# ===========================================================================
# 1. separation vs EPS, and the inversion
# ===========================================================================
def check_1_separation_vs_eps():
    print("\n1. separation vs EPS amount, and the inversion back to sigma")
    a = area()
    sigma = np.logspace(np.log10(0.05), np.log10(200.0), 18)
    amounts = sigma * a
    rows, meas = [], []
    for e in amounts:
        w = make(two_balls(2 * R))         # start touching, the shell pushes out
        set_eps(w, [e, e])
        settle(w)
        d = centre_sep(w)
        meas.append(d)
        rows.append((f"{e:.6g}", f"{e / a:.6g}", f"{d:.9g}",
                     f"{predicted_separation(e, e):.9g}"))
    meas = np.array(meas)
    pred = predicted_separation(amounts, amounts)
    err = np.abs(meas - pred)
    check("1a separation follows 2r + 2 r_eps(E/A)", err.max() < TOL,
          f"max |measured - predicted| = {err.max():.2e} um over "
          f"sigma {sigma[0]:.3g}..{sigma[-1]:.3g}")
    gap = 2 * (R + R_MAX) - meas[-1]
    gap_pred = 2 * (R_MAX - thickness(sigma[-1]))
    check("1b the shell approaches r_max, with the Hill tail the law predicts",
          abs(gap - gap_pred) < TOL and gap < 0.02 * R_MAX,
          f"d(sigma = {sigma[-1]:.0f}) = {meas[-1]:.5f} um, short of the "
          f"2(r + r_max) = {2 * (R + R_MAX):.3f} asymptote by {gap:.2e} "
          f"(predicted {gap_pred:.2e})")
    check("1c separation is strictly increasing in EPS", np.all(np.diff(meas) > 0),
          f"{(np.diff(meas) > 0).sum()}/{len(meas) - 1} steps up")
    # the inversion, and where it stops being conditioned
    sig_inf = inferred_sigma(meas)
    rel = np.abs(sig_inf - sigma) / sigma
    usable = rel < 0.05
    check("1d sigma recovered from the separation, below saturation",
          bool(usable[sigma <= HALF].all()),
          f"max relative error {rel[sigma <= HALF].max():.2%} for sigma <= half")
    check("1e the inversion holds across the whole sweep at engine precision",
          bool(usable.all()),
          f"max relative error {rel.max():.2e} over sigma "
          f"{sigma[0]:.3g}..{sigma[-1]:.3g} (d resolved to "
          f"{np.abs(meas - pred).max():.0e} um)")
    # The inversion is nonetheless ILL-CONDITIONED near saturation, which the
    # numbers above hide because the engine resolves d to ~1e-7 um. What
    # matters to anyone reading a separation as an EPS proxy is the error
    # AMPLIFICATION: sigma = half r_eps/(r_max - r_eps), so
    # d(sigma)/d(r_eps) = half r_max / (r_max - r_eps)^2, which diverges as
    # the shell saturates. Quote it against a realistic 10 nm resolution.
    d_res = 0.01
    r_eps = thickness(sigma)
    amp = HALF * R_MAX / (R_MAX - r_eps) ** 2        # d sigma / d r_eps
    rel_res = amp * (d_res / 2.0) / sigma            # relative sigma error
    ok_res = rel_res < 0.10
    print(f"    INFO with a realistic {d_res * 1e3:.0f} nm separation resolution the "
          f"recovered sigma is within 10% only for sigma <= "
          f"{sigma[ok_res].max():.3g} (r_eps/r_max = "
          f"{thickness(sigma[ok_res].max()) / R_MAX:.2f}); at sigma = "
          f"{sigma[-1]:.0f} the error would be {rel_res[-1]:.0%}")
    vk.write_csv(DATA / "inversion.csv",
                 ["sigma", "r_eps_um", "rel_err_engine", "rel_err_at_10nm"],
                 [(f"{a:.6g}", f"{b:.6g}", f"{c:.6g}", f"{d:.6g}")
                  for a, b, c, d in zip(sigma, r_eps, rel, rel_res)])
    vk.write_csv(DATA / "separation_vs_eps.csv",
                 ["eps_amount", "sigma", "separation_um", "predicted_um"], rows)
    return sigma, meas, pred


# ===========================================================================
# 2. production: cells secreting, separation over time
# ===========================================================================
def production(rate, t_end, sample_every):
    """Two touching cells secreting at `rate`; (t, d) sampled on the way."""
    w = make(two_balls(2 * R))
    ids = list(w.cell_ids())
    w.set_cell_eps_synthesis_rates(ids, [rate, rate])
    n = int(round(t_end / DT))
    ts, ds = [], []
    for i in range(n + 1):
        if i % sample_every == 0:
            ts.append(i * DT)
            ds.append(centre_sep(w))
        w.step()
    return np.array(ts), np.array(ds)


def check_2_production():
    print("\n2. production: both cells secreting from contact")
    a = area()
    # slow: half-saturation after ~300 s, i.e. 200 relaxation times
    slow = HALF * a / 300.0
    t_s, d_s = production(slow, 600.0, 200)
    pred_s = predicted_separation(slow * t_s, slow * t_s)
    err_s = np.abs(d_s - pred_s)
    # the pair chases a moving rest length, so it trails it by about
    # tau * d(d)/dt however slowly the shell is laid down; the test is that
    # the deviation is that lag and nothing more
    lag_bound = 2.0 * TAU * np.abs(np.gradient(pred_s, t_s)).max()
    check("2a quasi-static: d(t) follows the shell as it is laid down",
          err_s.max() < lag_bound,
          f"max |measured - predicted| = {err_s.max():.2e} um over 600 s, "
          f"within the 2 tau d(d)/dt = {lag_bound:.2e} relaxation lag "
          f"(synthesis timescale 300 s = {300 / TAU:.0f} tau)")
    check("2b secretion from contact pushes the pair apart monotonically",
          bool(np.all(np.diff(d_s) >= -1e-9)) and d_s[-1] > d_s[0] + 0.1,
          f"d: {d_s[0]:.4f} -> {d_s[-1]:.4f} um")
    # fast: half-saturation in 3 s, i.e. 2 relaxation times, so the pair lags
    fast = HALF * a / 3.0
    t_f, d_f = production(fast, 20.0, 20)
    pred_f = predicted_separation(fast * t_f, fast * t_f)
    lag = np.abs(d_f - pred_f).max()
    check("2c the quasi-static reading has a stated limit: fast synthesis lags",
          lag > 10 * err_s.max(),
          f"lag {lag:.2e} um at a 3 s synthesis timescale ({3 / TAU:.1f} tau), "
          f"{lag / max(err_s.max(), 1e-12):.0f}x the quasi-static error")
    rows = [(f"{t:.4g}", f"{d:.9g}", f"{p:.9g}")
            for t, d, p in zip(t_s, d_s, pred_s)]
    vk.write_csv(DATA / "production.csv", ["time_s", "separation_um", "predicted_um"], rows)
    return (t_s, d_s, pred_s), (t_f, d_f, pred_f)


# ===========================================================================
# 3. two-sided continuity
# ===========================================================================
def check_3_two_sided():
    print("\n3. the same rest separation from both sides of the spring")
    e = 200.0 * area()                      # saturated
    w1 = make(two_balls(2 * R))             # from overlap: pushed out
    set_eps(w1, [e, e])
    settle(w1)
    d_out = centre_sep(w1)
    rest = predicted_separation(e, e)
    w2 = make(two_balls(rest + 0.35), bonds=True)   # from outside: pulled in
    ids = set_eps(w2, [e, e])
    w2.set_cell_eps_levels(ids, [1.0, 1.0])         # site_adhesion attaches on eps_level
    settle(w2)
    d_in = centre_sep(w2)
    check("3a repulsion and bond rest length agree", abs(d_out - d_in) < TOL,
          f"pushed out {d_out:.5f} vs pulled in {d_in:.5f} um "
          f"(difference {abs(d_out - d_in):.2e})")
    check("3b and both sit at R_eff_a + R_eff_b",
          abs(d_out - rest) < TOL and abs(d_in - rest) < TOL,
          f"predicted {rest:.5f} um")
    # without a capsule the same bonded pair pulls all the way to contact
    w3 = make(two_balls(2 * R + 0.25), bonds=True, capsule=False)
    w3.set_cell_eps_levels(list(w3.cell_ids()), [1.0, 1.0])
    settle(w3)
    d_bare = centre_sep(w3)
    check("3c the capsule is what makes room: no shell, bonds pull to contact",
          abs(d_bare - 2 * R) < 5e-3 and d_in > d_bare + 0.4,
          f"bare {d_bare:.4f} um vs capsuled {d_in:.4f} um")
    return d_out, d_in, d_bare


# ===========================================================================
# 4. asymmetric pair
# ===========================================================================
def check_4_asymmetric():
    print("\n4. one capsuled cell and one bare one")
    a = area()
    rows, ok = [], True
    for sig in (0.5, 2.0, 8.0):
        w = make(two_balls(2 * R))
        set_eps(w, [sig * a, 0.0])
        settle(w)
        d = centre_sep(w)
        pred = predicted_separation(sig * a, 0.0)
        ok &= abs(d - pred) < TOL
        rows.append((f"{sig:.6g}", f"{d:.9g}", f"{pred:.9g}"))
        print(f"    sigma_a = {sig:<5g} d = {d:.5f}  predicted {pred:.5f} um")
    check("4a separation is the SUM of the two shells, not twice one", ok,
          "three asymmetric pairs, each within tolerance")
    vk.write_csv(DATA / "asymmetric.csv",
                 ["sigma_a", "separation_um", "predicted_um"], rows)


# ===========================================================================
# 5. isolation: EPS must not change drag, mass or gravity
# ===========================================================================
def check_5_isolation():
    """EPS must change the standoff and nothing else.

    `body.radius()` feeds drag, node mass and volume, gravity through
    delta_rho * volume, and the division threshold. EPS is roughly water
    density and must not weigh or drag like cytoplasm, so a saturated shell
    must leave sedimentation and diffusion exactly where they were.

    A null result is only worth having if the measurement could have seen the
    effect. So each null is paired with a POSITIVE CONTROL: the same
    measurement on a bare cell whose BODY radius is r + r_max, the size the
    shell would have made it. If that control moves and the shell does not,
    the null means something.
    """
    print("\n5. isolation: a thick shell must not weigh or drag like cytoplasm")
    e = 200.0 * area()                      # saturated shell, r_eps -> r_max
    delta_rho = 0.1

    def one_ball(radius):
        return [{"name": "ball", "diameter": 2 * radius, "sites": 1},
                {"name": "rod", "sites": 1,
                 "morphology": {"type": "bacillus", "length": SPINE, "radius": R}}]

    def fall(with_eps, radius=R):
        w = make([{"species": "ball", "position": [0.0, 10.0, 0.0]}],
                 delta_rho=delta_rho, species=one_ball(radius))
        if with_eps:
            set_eps(w, [e])
        y0 = np.array(w.positions(), float)[0, 1]
        n = 20000
        for _ in range(n):
            w.step()
        y1 = np.array(w.positions(), float)[0, 1]
        return (y0 - y1) / (n * DT)

    v_bare, v_eps = fall(False), fall(True)
    v_big = fall(False, R + R_MAX)           # positive control
    swing = abs(v_big - v_bare) / v_bare
    check("5a positive control: the same measurement DOES see a body of "
          "radius r + r_max", swing > 0.5,
          f"v(r) = {v_bare:.4e} vs v(r + r_max) = {v_big:.4e} um/s "
          f"({swing:+.0%}, v ~ r^2)")
    check("5b a saturated shell does not change the sedimentation speed",
          abs(v_eps - v_bare) < 1e-14 * max(v_bare, 1e-30),
          f"{v_bare:.9e} vs {v_eps:.9e} um/s (relative "
          f"{abs(v_eps - v_bare) / max(v_bare, 1e-30):.1e})")

    def diffuse(with_eps, seed, radius=R):
        w = make([{"species": "ball", "position": [0.0, 0.0, 0.0]}],
                 temperature=298.15, seed=seed, species=one_ball(radius))
        if with_eps:
            set_eps(w, [e])
        pos = []
        for i in range(20000):
            w.step()
            if i % 10 == 0:
                pos.append(np.array(w.positions(), float)[0])
        return np.array(pos)

    lags = np.arange(1, 60)
    acc = {"bare": [], "eps": [], "big": []}
    for seed in range(6):
        for key, flag, rad in (("bare", False, R), ("eps", True, R),
                               ("big", False, R + R_MAX)):
            msd = vk.tamsd(diffuse(flag, 100 + seed, rad), lags)
            acc[key].append(vk.diffusion_from_msd(lags * 10 * DT, msd, n_dim=3))
    d_bare, d_eps, d_big = (float(np.mean(acc[k])) for k in ("bare", "eps", "big"))
    d_theory = vk.kT() / GAMMA
    swing_d = abs(d_big - d_bare) / d_bare
    check("5c positive control: diffusion DOES see a body of radius r + r_max",
          swing_d > 0.2,
          f"D(r) = {d_bare:.4e} vs D(r + r_max) = {d_big:.4e} um^2/s "
          f"({-swing_d:+.0%}, D ~ 1/r)")
    check("5d a saturated shell does not change the diffusion coefficient",
          abs(d_eps - d_bare) < 1e-14 * d_bare,
          f"D = {d_bare:.9e} vs {d_eps:.9e} um^2/s")
    check("5e and D is still kT/gamma for the BARE radius",
          vk.rel_err(d_bare, d_theory) < 0.05,
          f"measured {d_bare:.4e} vs kT/gamma = {d_theory:.4e} um^2/s "
          f"({vk.fmt_pct(vk.rel_err(d_bare, d_theory))})")
    vk.write_csv(DATA / "isolation.csv",
                 ["quantity", "bare_r", "saturated_shell", "bare_r_plus_rmax", "theory"],
                 [("sedimentation_um_per_s", f"{v_bare:.9g}", f"{v_eps:.9g}",
                   f"{v_big:.9g}", ""),
                  ("diffusion_um2_per_s", f"{d_bare:.9g}", f"{d_eps:.9g}",
                   f"{d_big:.9g}", f"{d_theory:.9g}")])
    return (v_bare, v_eps, v_big), (d_bare, d_eps, d_big, d_theory)


# ===========================================================================
# 6. growth dilution
# ===========================================================================
def check_6_dilution():
    print("\n6. growth dilution: the same EPS on a longer cell is a thinner shell")
    e = HALF * area(R, SPINE)               # half-saturating on the short rod
    rows, meas, pred = [], [], []
    spines = [2.0, 3.0, 4.0, 4.8]
    for L in spines:
        cells, sp = two_rods(2 * R, spine=L)
        w = make(cells, species=sp)
        set_eps(w, [e, e])
        settle(w)
        d = axis_sep(w)
        p = predicted_separation(e, e, spine=L)
        meas.append(d)
        pred.append(p)
        rows.append((f"{L:.6g}", f"{e / area(R, L):.6g}", f"{d:.9g}", f"{p:.9g}"))
        print(f"    spine {L:<4g} sigma = {e / area(R, L):.4f}  d = {d:.5f}  "
              f"predicted {p:.5f} um")
    meas, pred = np.array(meas), np.array(pred)
    check("6a a longer cell dilutes its own shell", np.all(np.diff(meas) < 0),
          f"d falls {meas[0]:.4f} -> {meas[-1]:.4f} um as the spine grows "
          f"{spines[0]}->{spines[-1]} um")
    check("6b and by exactly the amount sigma = E/A predicts",
          np.abs(meas - pred).max() < TOL,
          f"max |measured - predicted| = {np.abs(meas - pred).max():.2e} um")
    vk.write_csv(DATA / "dilution.csv",
                 ["spine_um", "sigma", "separation_um", "predicted_um"], rows)
    return np.array(spines), meas, pred


# ===========================================================================
# 7. division
# ===========================================================================
def check_7_division():
    """Both daughters keep the mother's shell, up to the two fresh end caps.

    The prediction is evaluated from each daughter's OWN measured amount and
    geometry, so what is under test is the relation r_eps = f(E/A); how the
    engine splits a rod's length and mass at division is B01's business, not
    this case's.
    """
    print("\n7. division: both daughters keep the mother's shell")
    L = 4.8
    e = HALF * area(R, L)
    cells, sp = two_rods(6.0, spine=L)      # far apart: geometry only, no contact
    w = make(cells, species=sp)
    ids = set_eps(w, [e, e])
    w.step()
    mother_id = int(ids[0])
    before = dict(zip([int(i) for i in w.cell_ids()], w.cell_eps_radii()))[mother_id]

    daughter_id = w.divide_cell(mother_id, 0.5)
    assert daughter_id is not None, "the rod must divide"
    w.step()

    now = [int(i) for i in w.cell_ids()]
    radii = dict(zip(now, w.cell_eps_radii()))
    amounts = dict(zip(now, w.cell_eps_amounts()))
    ends = np.array(w.cell_end_positions(), float).reshape(-1, 2, 3)
    spine = dict(zip(now, np.linalg.norm(ends[:, 1] - ends[:, 0], axis=1)))

    pair = [mother_id, int(daughter_id)]
    got = [radii[i] for i in pair]
    pred = [thickness(amounts[i] / area(R, spine[i])) for i in pair]
    for name, i, g, pr in zip(("mother", "daughter"), pair, got, pred):
        print(f"    {name:<9s} E = {amounts[i]:.4f}  spine = {spine[i]:.4f}  "
              f"r_eps = {g:.6f}  predicted {pr:.6f} um")
    # the siblings are not bit-identical: division plus one step leaves their
    # spines a couple of thousandths of a um apart, which is the scale the
    # shells may differ on
    check("7a both daughters carry the same shell", abs(got[0] - got[1]) < 1e-3,
          f"{got[0]:.6f} and {got[1]:.6f} um (spines differ by "
          f"{abs(spine[pair[0]] - spine[pair[1]]):.1e} um)")
    # the engine derives the shell at the START of a step and this reads the
    # geometry at the end of it, so the comparison carries one step of motion
    err7 = max(abs(g - pr) for g, pr in zip(got, pred))
    check("7b each shell is what its own E/A predicts", err7 < 2e-4,
          f"max |measured - predicted| = {err7:.2e} um (one step of motion "
          f"separates the engine's derivation from this measurement)")
    dil = 1.0 - got[0] / before
    # two daughters carry four end caps where the mother had two, so the
    # total surface rises and the shell thins by a few percent
    check("7c the shell survives division, thinned only by the fresh end caps",
          0.0 < dil < 0.10,
          f"mother {before:.6f} -> daughter {got[0]:.6f} um, dilution {dil:.2%}")
    naive = thickness((e / 2) / area(R, L))
    check("7d and that is far better than splitting the amount alone",
          naive < 0.8 * got[0],
          f"E split against an unchanged area would give {naive:.6f} um, "
          f"{1 - naive / before:.0%} down from the mother")


# ===========================================================================
# 8. thermal: var(d) = kT / k_eps
# ===========================================================================
def check_8_thermal():
    print("\n8. thermal fluctuations measure the shell stiffness")
    e = 200.0 * area()
    rest = predicted_separation(e, e)
    # bond strength == k_eps makes the well symmetric: slope k_eps below the
    # rest length, k_eps above, so the relative coordinate is harmonic and
    # equipartition gives var = kT/k_eps independently of the dynamics.
    w = make(two_balls(rest), bonds=K_EPS, temperature=298.15, seed=29)
    ids = set_eps(w, [e, e])
    w.set_cell_eps_levels(ids, [1.0, 1.0])
    for _ in range(5000):                   # burn in past the bond forming
        w.step()
    sep = []
    for i in range(400_000):
        w.step()
        if i % 100 == 0:                    # ~1.3 correlation times apart
            sep.append(centre_sep(w))
    sep = np.array(sep)
    var, kt = sep.var(ddof=1), vk.kT()
    pred = kt / K_EPS
    # the 3D radial Jacobian shifts the mean by ~2kT/(k d0); report it
    shift = 2 * kt / (K_EPS * rest)
    check("8a var(d) = kT / k_eps", vk.rel_err(var, pred) < 0.15,
          f"measured {var:.4e} vs {pred:.4e} um^2 "
          f"({vk.fmt_pct(vk.rel_err(var, pred))}, n = {len(sep)})")
    check("8b the mean sits at the rest length, up to the radial Jacobian",
          abs(sep.mean() - rest) < 6 * shift,
          f"mean {sep.mean():.5f} vs rest {rest:.5f} um "
          f"(Jacobian shift ~ {shift:.2e})")
    return sep, rest, pred


# ===========================================================================
# 9. rods
# ===========================================================================
def check_9_rods():
    print("\n9. the same law on two parallel rods")
    a = area(R, SPINE)
    sigma = np.array([0.25, 1.0, 2.0, 8.0, 50.0])
    meas, rows = [], []
    for s in sigma:
        cells, sp = two_rods(2 * R, spine=SPINE)
        w = make(cells, species=sp)
        set_eps(w, [s * a, s * a])
        settle(w)
        d = axis_sep(w)
        meas.append(d)
        rows.append((f"{s:.6g}", f"{d:.9g}", f"{predicted_separation(s * a, s * a, spine=SPINE):.9g}"))
    meas = np.array(meas)
    pred = predicted_separation(sigma * a, sigma * a, spine=SPINE)
    check("9a parallel rods rest at 2r + 2 r_eps, axis to axis",
          np.abs(meas - pred).max() < TOL,
          f"max |measured - predicted| = {np.abs(meas - pred).max():.2e} um "
          f"over sigma {sigma[0]}..{sigma[-1]}")
    vk.write_csv(DATA / "rods.csv", ["sigma", "axis_separation_um", "predicted_um"], rows)
    return sigma, meas, pred


# ===========================================================================
def figures(c1, c2, c5, c6, c8, c9):
    import matplotlib.pyplot as plt
    sigma, meas, pred = c1
    (t_s, d_s, p_s), (t_f, d_f, p_f) = c2
    spines, d_dil, p_dil = c6
    sep, rest, var_pred = c8
    sig_r, d_rod, p_rod = c9

    fig, axes = plt.subplots(2, 2, figsize=(10.5, 7.6))
    a, b, c, d = axes.ravel()

    ss = np.logspace(np.log10(sigma[0]), np.log10(sigma[-1]), 400)
    a.semilogx(ss, predicted_separation(ss * area(), ss * area()), "-",
               color=vk.COLORS[0], lw=1.2, label="2r + 2 r$_{eps}$(E/A)")
    a.semilogx(sigma, meas, "o", ms=5, mfc="none", color=vk.COLORS[0], label="engine")
    a.semilogx(sig_r, d_rod, "s", ms=5, mfc="none", color=vk.COLORS[1],
               label="parallel rods (spine 2 um)")
    a.axhline(2 * (R + R_MAX), color="0.6", lw=0.8, ls=":")
    a.axhline(2 * R, color="0.6", lw=0.8, ls=":")
    a.set_xlabel(r"EPS surface density $\sigma$ = E/A")
    a.set_ylabel("separation d (um)")
    a.set_title("1, 9: separation reads the EPS")
    a.legend(frameon=False, fontsize=8, loc="upper left")

    rel = np.abs(inferred_sigma(meas) - sigma) / sigma
    r_eps = thickness(sigma)
    rel_res = (HALF * R_MAX / (R_MAX - r_eps) ** 2) * (0.01 / 2.0) / sigma
    b.loglog(sigma, 100 * np.maximum(rel, 1e-9), "o-", ms=4, color=vk.COLORS[2],
             label="at engine precision")
    b.loglog(sigma, 100 * rel_res, "s--", ms=4, color=vk.COLORS[1],
             label="with 10 nm resolution on d")
    b.axhline(10.0, color="0.6", lw=0.8, ls=":")
    b.axvline(HALF, color="0.6", lw=0.8, ls="--")
    b.set_xlabel(r"true $\sigma$")
    b.set_ylabel(r"error recovering $\sigma$ from d (%)")
    b.set_title("1d/1e: the inversion, and its conditioning")
    b.legend(frameon=False, fontsize=8, loc="upper left")

    c.plot(t_s, p_s, "-", color=vk.COLORS[0], lw=1.2, label="quasi-static prediction")
    c.plot(t_s, d_s, "o", ms=3.5, mfc="none", color=vk.COLORS[0], label="engine, slow")
    c.plot(t_f * (t_s[-1] / t_f[-1]), p_f, "--", color=vk.COLORS[3], lw=1.0,
           label="prediction, fast (rescaled t)")
    c.plot(t_f * (t_s[-1] / t_f[-1]), d_f, ".", ms=3.5, color=vk.COLORS[3],
           label="engine, fast (lags)")
    c.set_xlabel("time (s), fast case rescaled")
    c.set_ylabel("separation d (um)")
    c.set_title("2: cells producing EPS from contact")
    c.legend(frameon=False, fontsize=7.5, loc="lower right")

    d.hist(sep, bins=60, density=True, color=vk.COLORS[4], alpha=0.65,
           label=f"engine, var = {sep.var(ddof=1):.2e}")
    xs = np.linspace(sep.min(), sep.max(), 300)
    d.plot(xs, np.exp(-(xs - rest) ** 2 / (2 * var_pred)) / np.sqrt(2 * np.pi * var_pred),
           "-", color="k", lw=1.2, label=f"kT/k$_{{eps}}$ = {var_pred:.2e}")
    d.axvline(rest, color="0.5", lw=0.8, ls=":")
    d.set_xlabel("separation d (um)")
    d.set_ylabel("density")
    d.set_title("8: thermal fluctuations measure k$_{eps}$")
    d.legend(frameon=False, fontsize=8)
    fig.tight_layout()
    vk.save(fig, FIGS / "eps_capsule.svg")

    fig2, (p, q) = plt.subplots(1, 2, figsize=(9.6, 3.9))
    p.plot(spines, d_dil, "o", ms=5, mfc="none", color=vk.COLORS[1], label="engine")
    LL = np.linspace(spines[0], spines[-1], 200)
    e_fixed = HALF * area(R, SPINE)
    p.plot(LL, predicted_separation(e_fixed, e_fixed, spine=LL), "-",
           color=vk.COLORS[1], lw=1.2, label="2r + 2 r$_{eps}$(E/A(L))")
    p.set_xlabel("spine length L (um), EPS amount held fixed")
    p.set_ylabel("axis separation (um)")
    p.set_title("6: growth dilutes the capsule")
    p.legend(frameon=False, fontsize=8)

    (v_bare, v_eps, v_big), (D_bare, D_eps, D_big, _) = c5
    lbl = ["sedimentation\n(um/s)", "diffusion\n(um$^2$/s)"]
    x = np.arange(2)
    q.bar(x - 0.26, [v_bare, D_bare], 0.26, color=vk.COLORS[0], label="bare, r")
    q.bar(x, [v_eps, D_eps], 0.26, color=vk.COLORS[3], label="saturated shell")
    q.bar(x + 0.26, [v_big, D_big], 0.26, color=vk.COLORS[2],
          label="bare body of r + r$_{max}$ (control)")
    q.set_xticks(x, lbl)
    q.set_yscale("log")
    q.set_title("5: EPS moves neither; a real radius change would")
    q.legend(frameon=False, fontsize=8)
    fig2.tight_layout()
    vk.save(fig2, FIGS / "eps_capsule_isolation.svg")


def main():
    vk.banner(f"F18 eps_capsule - separation as a readout of EPS  [mode {MODE}]")
    print(f"    r = {R} um, r_max = {R_MAX} um, half = {HALF}, hill = {HILL:g}, "
          f"k_eps = {K_EPS} pN/um")
    print(f"    gamma = {GAMMA:.4f} pN s/um, tau = gamma/k_eps = {TAU:.3f} s, "
          f"dt = {DT} s (stability bound dt < {GAMMA / K_BODY:.4f} s)")
    c1 = check_1_separation_vs_eps()
    c2 = check_2_production()
    check_3_two_sided()
    check_4_asymmetric()
    c5 = check_5_isolation()
    c6 = check_6_dilution()
    check_7_division()
    c8 = check_8_thermal()
    c9 = check_9_rods()
    figures(c1, c2, c5, c6, c8, c9)
    vk.write_csv(DATA / "checks.csv", ["check", "detail", "result"],
                 [(n, d, vk.verdict(ok)) for n, d, ok in _results])
    ok = all(r[2] for r in _results)
    print(f"\nOVERALL: {vk.verdict(ok)}  ({sum(r[2] for r in _results)}/{len(_results)})")
    return 0 if ok else 1


if __name__ == "__main__":
    raise SystemExit(main())
