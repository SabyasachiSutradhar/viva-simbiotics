"""A04 - Growth and division, alone and driven by Monod kinetics.

GOAL
    Check that `constant_growth` adds mass at exactly its rate, that
    `mitosis` divides a cell at twice its birth volume with the documented
    random split, and that the Monod composite (SimbioticsProcess +
    MonodKinetics + a well-mixed NutrientDiffusion reservoir) passes every
    quantity along exactly - Monod rate, per-cell growth rate, uptake,
    reservoir - and conserves mass. Then compare the population with the
    classical continuous Monod batch solution. Composite port of validation 04
    (its numbers in data/*_v1.csv).

MODES
    base:    Java mass rule: a sphere is born with mass pi r^3 (0.3927 for
             r = 0.5) but volume (4/3) pi r^3 (0.5236). The first growth step
             recomputes the diameter from mass/density (density 1), so from
             then on volume = mass, while mitosis still compares the volume
             with 2 x the birth VOLUME: the first division comes at mass
             2 V_b = (8/3) m_b. Growth rates are absolute (volume/s);
             specific rates are refused, so part D does not run.
    updated: mass = volume = (4/3) pi r^3 from birth; overdamped dynamics
             (eta = 1e-3, T = 298.15 K; motion plays no role here). Monod
             hands out SPECIFIC rates (growth_output "specific"): parts A, B
             (specific) and D run; part C (absolute batch) does not.

SYSTEM (composite.yaml; see its header)
    Spheres r = 0.5 um, no contacts (base: friction only). TIME_STEP 0.25 s.
    mu_max = ln2/1800 1/s, Ks = 1, Y = 1.
      A. constant_growth + mitosis only (no Monod): one cell at g = 2e-4,
         5e-4, 1e-3 volume/s until it divides; 400 cells at g = 1e-3 for the
         division split; 400 cells at g = 1e-3 with deviation 0.5, 25 s.
      B. buffered Monod: the composite without the reservoir (S held at
         0.1, 0.25, 0.5, 1, 2, 5, 20), 8 cells, 2 h (base absolute rates,
         updated specific rates).
      C. base: batch, the full composite, S0 = 30, 8 cells, 6 h.
      D. updated: batch as C with the specific-rate mode (option a of Finding 1):
         MonodKinetics growth_output "specific" sends mu to the
         SimbioticsProcess input cell_specific_growth_rates.
    All processes update every 64 s.

PREDICTION
    constant_growth: m += g dt each step (deviation d: dm uniform on
    [g(1-d), g(1+d)] dt). mitosis (morphology.rs, world.rs::divide): checked
    BEFORE this step's growth is applied, so a cell divides on the step after
    its volume (= mass once it has grown) first reaches 2 V_b, i.e. at step
    ceil((2 V_b - m_b)/(g dt)) + 1 (updated m_b = V_b: ceil(m_b/(g dt)) + 1;
    base m_b = (3/4) V_b), after that step's growth; the mother keeps a
    fraction U[0.4, 0.6]
    (0.5 +- DIVISION_OFFSET) of the mass; total mass is conserved.
    Composite chain (process-bigraph runs the three processes on the same
    state, so each reads what the others wrote one interval earlier):
      mu_i(k)   = mu_max S(k-1)/(Ks + S(k-1)) [x cap]   (MonodKinetics)
      rate_i(k) = mu_i(k) V_i(k-1),  uptake(k) = sum rate_i(k) dt / Y
      S(k)      = max(S(k-1) - uptake(k-1), 0)          (reservoir)
      V_i(k)    = V_i(k-1) + rate_i(k-1) * 64 s for a cell that did not divide
    A dividing cell's daughter inherits the mother's rate (volume/s) until
    the next Monod update, so each division adds rate * t_remaining of
    biomass the nutrient did not pay for: 0 <= excess <= rate * 64 s.

    Specific mode (D): each step a cell gains dt mu m, so over an interval
    m(k) = m(k-1) (1 + mu dt)^256, through divisions too (daughters inherit
    mu, division conserves mass); every cell of the one voxel has the same
    mu. Uptake(k) = sum V_i(k-1) (e^{mu T} - 1) / Y, with mu capped so that
    e^{mu T} - 1 scales by the cap factor. Remaining unpaid biomass: the mu
    sent at record k is charged on V(k-1) but grows V(k) during the next
    interval (undercharge ~ mu T per interval); a cell born the interval
    before Monod saw it keeps an inherited, one-interval-older mu; plus the
    stale-S clamp.

PASS
    A: mass linear to 1e-12; division at the predicted step; mass conserved
       at division to 1e-12; density 1 after growth (both modes); split
       fraction uniform on [0.4, 0.6] (KS
       p > 0.001); deviation: mean gain within 3 s.e. of g t and its spread
       within 10 % of the predicted s.d.
    B (base), C: every interval, every cell: mu, rate, uptake and reservoir exact
       to 1e-12 (relative); every non-dividing cell's mass gain exact to 1e-12;
       the number of cells that broke that rule equals the number of
       divisions; the division excess of every interval within its bounds.
    B (updated), D: X(k) = X(k-1) (1 + mu dt)^256 to 1e-9 every interval;
       mu = Monod(S) with the cap, exact to 1e-12; every cell grows with
       Monod's mu of the record before (daughters inherit); uptake = sum V
       expm1(mu T)/Y and (D) the reservoir exact to 1e-12.
    Reported: population growth rate against mu (B), the batch culture
    against the continuous Monod ODE (C or D), and its unpaid biomass.

Run:  PYTHONPATH=$PWD python Validation/A_core/A04_growth_monod/code/run_growth_monod.py
"""
from __future__ import annotations

import pathlib
import sys

import numpy as np
from scipy import integrate, optimize, stats

HERE = pathlib.Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[2] / "common"))
import valkit as vk  # noqa: E402

MODES = ("base", "updated")
MODE = vk.current_mode(MODES)
DATA, FIGS = vk.out_dirs(HERE.parent, MODE)
DYN = {"viscosity": 1.0e-3, "temperature": 298.15}
DT = 0.25
IV = 64.0
_CFG = vk.load_composite_doc(HERE / "composite.yaml")["state"]["monod"]["config"]
MU_MAX = _CFG["mu_max"]          # ln2/1800 to 14 digits, as written in the YAML
KS = _CFG["ks"]
Y = _CFG["yield"]
V_B = vk.sphere_volume(0.5)                 # birth volume
M_B = vk.sphere_mass_mode(0.5, MODE)        # birth mass (base pi r^3)
M_DIV = 2 * V_B                             # mass at which mitosis fires (volume = mass by then)
CHECKS = []


def check(part, name, ok, detail):
    CHECKS.append((part, name, detail, vk.verdict(ok)))
    print(f"{part} {name:50s} {detail}  {vk.verdict(ok)}")
    return ok


def monod(s):
    return MU_MAX * s / (KS + s)


def load_doc():
    doc = vk.load_composite_doc(HERE / "composite.yaml")
    vk.set_mode(doc, MODE, DYN if MODE == "updated" else None)
    return doc


def growth_only(cells, g, dev=0.0):
    """Simbiotics alone: drop the Monod and reservoir processes."""
    doc = load_doc()
    for k in ("monod", "nutrient"):
        doc["state"].pop(k)
    sim = doc["state"]["simbiotics"]
    sim["inputs"] = {}
    sim["interval"] = DT
    sp = sim["config"]["spec"]
    sp["species"][0]["behaviours"][0].update(rate=g, deviation=dev)
    sp["cells"] = [{"species": "cell", "position": list(p)} for p in cells]
    c = vk.build(doc)
    return c, vk.world_of(c)


def step_to(c, w, n):
    while w.step_count() < n:
        c.run(DT)


# ------------------------------------------------------------------ A
def part_a():
    out = {}
    for g in (2e-4, 5e-4, 1e-3):
        c, w = growth_only([(0.0, 0.0, 0.0)], g)
        n_cross = int(np.ceil((M_DIV - M_B) / (g * DT) - 1e-9))   # first step with m >= 2 V_b
        steps, mass = [0], [w.masses()[0]]
        while w.population() == 1:
            step_to(c, w, w.step_count() + 1)
            if w.population() == 1:
                steps.append(w.step_count())
                mass.append(w.masses()[0])
        steps, mass = np.array(steps), np.array(mass)
        lin = np.abs(mass - (M_B + g * DT * steps)).max()
        n_div = w.step_count()
        total = sum(w.masses())
        before = M_B + g * DT * (n_div - 1)
        check("A", f"g {g:g}: mass linear, m0 + g t", lin < 1e-12, f"max |dm| {lin:.1e}")
        check("A", f"g {g:g}: divides at step ceil((2V_b - m_b)/(g dt)) + 1", n_div == n_cross + 1,
              f"step {n_div} (t = {n_div * DT:g} s), predicted {n_cross + 1}")
        check("A", f"g {g:g}: mass conserved at division",
              abs(total - (before + g * DT)) < 1e-12,
              f"{total:.12f} vs {before + g * DT:.12f}")
        dens = np.abs(np.array(w.masses()) / np.array(w.volumes()) - 1).max()
        check("A", f"g {g:g}: density 1 (mass = volume)", dens < 1e-8, f"max |m/V - 1| {dens:.1e}")
        out[g] = (steps * DT, mass, n_div * DT)
    # division split
    grid = [(10.0 * i - 95, 10.0 * j - 95, 0.0) for i in range(20) for j in range(20)]
    c, w = growth_only(grid, 1e-3)
    n_div = int(np.ceil((M_DIV - M_B) / (1e-3 * DT) - 1e-9)) + 1
    step_to(c, w, n_div)
    ids = np.array(w.cell_ids())
    pos = np.array(w.positions())
    m = np.array(w.masses())
    mothers = ids < 400
    frac = []
    for k in np.flatnonzero(mothers):
        dd = np.linalg.norm(pos[~mothers] - pos[k], axis=1)
        j = np.flatnonzero(~mothers)[np.argmin(dd)]
        frac.append(m[k] / (m[k] + m[j]))
    frac = np.array(frac)
    p = stats.kstest(frac, stats.uniform(0.4, 0.2).cdf).pvalue
    check("A", "split: mother's share uniform on [0.4, 0.6]",
          p > 1e-3 and frac.min() >= 0.4 and frac.max() <= 0.6 and w.population() == 800,
          f"{w.population()} cells; share {frac.min():.3f}-{frac.max():.3f}, mean "
          f"{frac.mean():.4f}, KS p = {p:.3f}")
    # deviation
    c, w = growth_only(grid, 1e-3, dev=0.5)
    n = 100
    step_to(c, w, n)
    gain = np.array(w.masses()) - M_B
    sd_pred = np.sqrt(n) * (2 * 1e-3 * 0.5 * DT) / np.sqrt(12)
    z = (gain.mean() - 1e-3 * n * DT) / (sd_pred / np.sqrt(len(gain)))
    ratio = gain.std(ddof=1) / sd_pred
    check("A", "deviation 0.5: mean gain = g t", abs(z) < 3,
          f"{gain.mean():.6e} vs {1e-3 * n * DT:.6e} ({z:+.2f} s.e.)")
    check("A", "deviation 0.5: spread = sqrt(n) 2 g d dt/sqrt(12)", abs(ratio - 1) < 0.1,
          f"s.d. {gain.std(ddof=1):.3e} vs {sd_pred:.3e} (ratio {ratio:.3f})")
    vk.write_csv(DATA / "A_split_fractions.csv", ["mother_share"], [(f"{x:.6f}",) for x in frac])
    vk.write_csv(DATA / "A_constant_rate.csv", ["growth_rate", "time_s", "mass"],
                 [(g, f"{t:g}", f"{mm:.12f}") for g, (ts, ms, _) in out.items()
                  for t, mm in list(zip(ts, ms))[::40]])
    return out, frac


# ------------------------------------------------------------------ B, C
def specific_doc(doc):
    """MonodKinetics hands out mu; SimbioticsProcess grows dt mu m per step."""
    st = doc["state"]
    st["monod"]["config"]["growth_output"] = "specific"
    st["monod"]["outputs"]["cell_specific_growth_rates"] = ["stores", "cell_specific_growth_rates"]
    st["simbiotics"]["inputs"]["cell_specific_growth_rates"] = ["stores", "cell_specific_growth_rates"]
    st["stores"]["cell_specific_growth_rates"] = {}
    return doc


def monod_run(s0, buffered, hours, specific=False):
    doc = load_doc()
    doc["state"]["stores"]["nutrient"] = [[[float(s0)]]]
    if buffered:
        doc["state"].pop("nutrient")
    if specific:
        specific_doc(doc)
    c = vk.build(doc)
    w = vk.world_of(c)
    st = c.state["stores"]
    recs = []

    def snap():
        if specific:
            ids = list(w.cell_ids())
            m = np.array(w.masses())
            recs.append(dict(t=w.time(), step=w.step_count(), ids=ids, X=float(m.sum()),
                             mass=dict(zip(ids, m)), vol=np.array(w.volumes()),
                             mu_eng=dict(zip(ids, np.array(w.cell_growth_rates()) / m)),
                             S=float(np.ravel(st["nutrient"])[0]),
                             up=float(np.ravel(st["nutrient_uptake"])[0]),
                             mu={int(k): v for k, v in st["cell_mu"].items()}))
            return
        recs.append(dict(
            t=w.time(), step=w.step_count(),
            ids=list(w.cell_ids()), vol=dict(zip(w.cell_ids(), w.volumes())),
            mass=dict(zip(w.cell_ids(), w.masses())),
            eng=dict(zip(w.cell_ids(), w.cell_growth_rates())),
            S=float(np.asarray(st["nutrient"]).ravel()[0]),
            up=float(np.asarray(st["nutrient_uptake"]).ravel()[0]),
            mu={int(k): v for k, v in st["cell_mu"].items()},
            rate={int(k): v for k, v in st["cell_growth_rates"].items()}))
    snap()
    for _ in range(int(hours * 3600 / IV)):
        c.run(IV)
        snap()
    return recs


def coupling_checks(part, label, recs, buffered):
    worst = dict(mu=0.0, rate=0.0, up=0.0, S=0.0, grow=0.0)
    bad_count, excess, bounds_ok, steps_ok = 0, [], True, True
    for k in range(1, len(recs)):
        a, b = recs[k - 1], recs[k]
        steps_ok &= b["step"] - a["step"] == round(IV / DT)
        if b["mu"] and a["S"] > 0:
            s = a["S"]
            vol = np.array([a["vol"][i] for i in a["ids"]])
            mu0 = monod(max(s, 0.0))
            demand = (mu0 * vol).sum() * IV / Y
            scale = 1.0 if demand <= 0.9 * s else 0.9 * s / demand
            mu = np.array([b["mu"][i] for i in a["ids"]])
            rate = np.array([b["rate"][i] for i in a["ids"]])
            worst["mu"] = max(worst["mu"], np.abs(mu / (mu0 * scale) - 1).max())
            worst["rate"] = max(worst["rate"], np.abs(rate / (mu * vol) - 1).max())
            worst["up"] = max(worst["up"], abs(b["up"] / (rate.sum() * IV / Y) - 1))
        if not buffered and k >= 2:
            worst["S"] = max(worst["S"], abs(b["S"] - max(a["S"] - a["up"], 0.0)))
        # growth over interval k at the engine's rates, in MASS (what
        # constant_growth changes; volume = mass (1 + 1.5e-9), see WRITEUP)
        new = [i for i in b["ids"] if i not in a["mass"]]
        broke, applied = [], 0.0
        for i in a["ids"]:
            r = b["eng"][i] if i in b["eng"] else 0.0
            applied += r * IV
            d = abs(b["mass"][i] - a["mass"][i] - r * IV)
            if d > 1e-12:
                broke.append(r)
            else:
                worst["grow"] = max(worst["grow"], d)
        bad_count += len(broke) != len(new)
        e = sum(b["mass"].values()) - sum(a["mass"].values()) - applied
        excess.append((b["t"], e, sum(broke) * IV, len(new)))
        bounds_ok &= -1e-12 <= e <= sum(broke) * IV + 1e-12
    check(part, f"{label}: interval = 256 steps", steps_ok, "every interval")
    check(part, f"{label}: Monod mu exact", worst["mu"] < 1e-12, f"max rel err {worst['mu']:.1e}")
    check(part, f"{label}: rate = mu V exact", worst["rate"] < 1e-12,
          f"max rel err {worst['rate']:.1e}")
    check(part, f"{label}: uptake = sum rate dt / Y", worst["up"] < 1e-12,
          f"max rel err {worst['up']:.1e}")
    if not buffered:
        check(part, f"{label}: reservoir S - uptake", worst["S"] < 1e-12,
              f"max err {worst['S']:.1e}")
    check(part, f"{label}: non-dividing growth = rate * 64 s", worst["grow"] < 1e-12 and bad_count == 0,
          f"max err {worst['grow']:.1e}; cells off the rule = divisions in all intervals")
    check(part, f"{label}: division excess within [0, rate * 64 s]", bounds_ok,
          f"{sum(x[3] for x in excess)} divisions, excess {sum(x[1] for x in excess):.4f}")
    return np.array(excess)


B_S = [0.1, 0.25, 0.5, 1.0, 2.0, 5.0, 20.0]


def part_b():
    rows, curves = [], {}
    for s in B_S:
        if MODE == "updated":
            recs = monod_run(s, True, 2.0, specific=True)
            specific_checks("B", f"S = {s:g}", recs, True)
            exc = np.zeros((len(recs) - 1, 4))          # no division excess with mu
        else:
            recs = monod_run(s, True, 2.0)
            exc = coupling_checks("B", f"S = {s:g}", recs, True)
        t = np.array([r["t"] for r in recs])
        X = np.array([sum(r["mass"].values()) for r in recs])
        n = np.array([len(r["ids"]) for r in recs])
        keep = t >= 3600
        mu_pop = np.polyfit(t[keep], np.log(X[keep]), 1)[0]
        mu = monod(s)
        mu_euler = np.log(1 + mu * IV) / IV
        no_exc = X - np.concatenate([[0], np.cumsum(exc[:, 1])])
        mu_noexc = np.polyfit(t[keep], np.log(no_exc[keep]), 1)[0]
        rows.append((s, mu, mu_euler, mu_noexc, mu_pop, n[-1], exc[:, 1].sum() / X[-1]))
        curves[s] = (t, X, n)
        print(f"B S={s:<5g} mu {mu:.4e}  ln(1+mu dt)/dt {mu_euler:.4e}  biomass rate without "
              f"division excess {mu_noexc:.4e} ({100 * (mu_noexc / mu_euler - 1):+.2f} %)  with "
              f"{mu_pop:.4e} ({100 * (mu_pop / mu - 1):+.2f} % vs mu)  cells {n[-1]}")
    rows = np.array(rows)
    fit = optimize.curve_fit(lambda s, a, b: a * s / (b + s), rows[:, 0], rows[:, 4],
                             p0=(MU_MAX, KS))[0]
    print(f"B Monod fit to the population rates: mu_max {fit[0]:.4e} ({100 * (fit[0] / MU_MAX - 1):+.2f} %), "
          f"Ks {fit[1]:.4f} ({100 * (fit[1] / KS - 1):+.2f} %)  [reported]")
    vk.write_csv(DATA / "B_buffered.csv",
                 ["S", "mu_monod", "mu_interval_euler", "mu_biomass_without_division_excess",
                  "mu_biomass", "cells_at_2h", "division_excess_fraction_of_biomass"],
                 [tuple(f"{v:.6e}" if i not in (0, 5) else f"{v:g}" for i, v in enumerate(r))
                  for r in rows])
    return rows, fit, curves


def ode(t_grid, x0, s0, t_start):
    def f(_, y):
        x, s = y
        m = monod(max(s, 0.0))
        return [m * x, -m * x / Y]
    sol = integrate.solve_ivp(f, (t_start, t_grid[-1]), [x0, s0], dense_output=True,
                              rtol=1e-10, atol=1e-12)
    out = np.array([sol.sol(max(t, t_start)) for t in t_grid])
    return out[:, 0], out[:, 1]


def part_c():
    recs = monod_run(30.0, False, 6.0)
    exc = coupling_checks("C", "batch S0 = 30", recs, False)
    t = np.array([r["t"] for r in recs])
    X = np.array([sum(r["mass"].values()) for r in recs])
    S = np.array([r["S"] for r in recs])
    n = np.array([len(r["ids"]) for r in recs])
    up_pending = np.array([r["up"] for r in recs])
    consumed = 30.0 - S
    e_cum = np.concatenate([[0], np.cumsum(exc[:, 1])])
    # biomass made = nutrient consumed (Y = 1) - the uptake not yet grown + excess
    balance = X - X[0] - (consumed * Y - up_pending * 0 - 0)
    x_ode, s_ode = ode(t, X[0], 30.0, 2 * IV)
    tail = X[-1] - (X[0] + 30.0 * Y)
    check("C", "nutrient never negative", S.min() >= 0, f"min S {S.min():.3e}")
    # where the biomass came from (Y = 1)
    gain = X[-1] - X[0]
    paid = (30.0 - S[-1]) * Y
    phantom = sum(max(0.0, up_pending[k - 1] - S[k - 1]) for k in range(2, len(S))) * Y
    inherited = gain - paid - phantom
    print(f"C final: X {X[-1]:.4f}, X0 + Y S0 = {X[0] + 30 * Y:.4f}; cells {n[-1]}; "
          f"S left {S[-1]:.2e}")
    print(f"C biomass gain {gain:.4f} = paid by nutrient {paid:.4f} + granted on stale S and "
          f"clamped away {phantom:.4f} + inherited rates {inherited:.4f} (in the birth interval "
          f"{e_cum[-1]:.4f}, after it {inherited - e_cum[-1]:.4f}); unpaid "
          f"{100 * (gain - paid) / gain:.2f} % of the gain  [reported]")
    vk.write_csv(DATA / "C_mass_balance.csv", ["term", "biomass_um3"],
                 [("biomass gain", f"{gain:.6f}"), ("paid by nutrient consumed", f"{paid:.6f}"),
                  ("granted on stale S, clamped away", f"{phantom:.6f}"),
                  ("inherited rates, birth interval", f"{e_cum[-1]:.6f}"),
                  ("inherited rates, following interval", f"{inherited - e_cum[-1]:.6f}")])
    half = lambda arr, tt: tt[np.argmax(arr <= 15.0)]  # noqa: E731
    print(f"C time to S = 15: composite {half(S, t):.0f} s, continuous ODE from t = 128 s "
          f"{half(s_ode, t):.0f} s  [reported]")
    vk.write_csv(DATA / "C_batch.csv",
                 ["time_s", "cells", "biomass", "substrate", "pending_uptake",
                  "cumulative_division_excess", "ode_biomass", "ode_substrate"],
                 [(f"{a:g}", b, f"{c:.6f}", f"{d:.6f}", f"{e:.6f}", f"{f:.6f}", f"{g:.6f}",
                   f"{h:.6f}") for a, b, c, d, e, f, g, h in
                  zip(t, n, X, S, up_pending, e_cum, x_ode, s_ode)])
    return t, X, S, n, x_ode, s_ode, e_cum, balance


# ------------------------------------------------------------------ D
def specific_checks(part, label, recs, buffered):
    """Per-interval checks of the specific-rate chain (updated mode)."""
    nst = round(IV / DT)
    worst = dict(X=0.0, mu=0.0, up=0.0, S=0.0)
    steps_ok, stale_ok, n_stale, stale_spread = True, True, 0, 0.0
    for k in range(1, len(recs)):
        a, b = recs[k - 1], recs[k]
        steps_ok &= b["step"] - a["step"] == nst
        # mu is set at the start of the interval; a cell that existed then
        # keeps its id and its mu, and its daughters inherit that mu, so its
        # lineage grows by (1 + mu dt)^256 (division conserves mass)
        pred = sum(a["mass"][i] * (1 + b["mu_eng"][i] * DT) ** nst for i in a["ids"])
        worst["X"] = max(worst["X"], abs(b["X"] / pred - 1))
        # the mu grown with in interval k is Monod's output of record k-1
        # (one-interval hand-off, as in C). A cell born in the interval
        # before is not in that map: it keeps the mu it inherited, one
        # interval older
        if a["mu"]:
            stale = [i for i in a["ids"] if i not in a["mu"]]
            fresh = [i for i in a["ids"] if i in a["mu"]]
            stale_ok &= all(abs(b["mu_eng"][i] - a["mu"][i]) <= 1e-12 * a["mu"][i] for i in fresh)
            n_stale += len(stale)
            ref = a["mu"][fresh[0]]
            if stale and ref > 0:
                stale_spread = max(stale_spread, max(abs(b["mu_eng"][i] / ref - 1) for i in stale))
        if b["mu"]:
            mu = np.array([b["mu"][i] for i in a["ids"]])
            # Monod on the S it read (record k-1), with the specific-rate cap
            mu0 = monod(max(a["S"], 0.0))
            demand = (a["vol"] * np.expm1(mu0 * IV)).sum() / Y
            scale = 1.0 if demand <= 0.9 * a["S"] else 0.9 * a["S"] / demand
            mu_p = np.log1p(scale * np.expm1(mu0 * IV)) / IV
            if mu_p > 0:
                worst["mu"] = max(worst["mu"], np.abs(mu / mu_p - 1).max())
            up = (a["vol"] * np.expm1(mu * IV)).sum() / Y
            worst["up"] = max(worst["up"], abs(b["up"] - up) / max(up, 1e-300))
        if not buffered and k >= 2:
            worst["S"] = max(worst["S"], abs(b["S"] - max(a["S"] - a["up"], 0.0)))
    check(part, f"{label}: interval = 256 steps", steps_ok, "every interval")
    check(part, f"{label}: lineage X = sum m (1 + mu dt)^256", worst["X"] < 1e-9,
          f"max rel err {worst['X']:.1e} (through {len(recs[-1]['ids']) - 8} divisions)")
    check(part, f"{label}: mu = Monod(S), capped, exact", worst["mu"] < 1e-12,
          f"max rel err {worst['mu']:.1e}")
    check(part, f"{label}: grows with Monod's mu of the record before", stale_ok,
          f"every cell in the map; {n_stale} cell-intervals on an inherited, one-interval-older "
          f"mu (cells Monod had not seen), up to {100 * stale_spread:.0f} % off")
    check(part, f"{label}: uptake = sum V expm1(mu T) / Y", worst["up"] < 1e-12,
          f"max rel err {worst['up']:.1e}")
    if not buffered:
        check(part, f"{label}: reservoir S - uptake", worst["S"] < 1e-12,
              f"max err {worst['S']:.1e}")


def part_d():
    """updated: batch culture with the specific-rate mode (option a)."""
    recs = monod_run(30.0, False, 6.0, specific=True)
    specific_checks("D", "specific batch S0 = 30", recs, False)
    t = np.array([r["t"] for r in recs])
    X = np.array([r["X"] for r in recs])
    S = np.array([r["S"] for r in recs])
    up = np.array([r["up"] for r in recs])
    n = np.array([len(r["ids"]) for r in recs])
    check("D", "nutrient never negative", S.min() >= 0, f"min S {S.min():.3e}")
    gain, paid = X[-1] - X[0], (30.0 - S[-1]) * Y
    clamp = sum(max(0.0, up[k - 1] - S[k - 1]) for k in range(2, len(S))) * Y
    lag = gain - paid - clamp
    print(f"D final: X {X[-1]:.4f}, X0 + Y S0 = {X[0] + 30 * Y:.4f}; cells {n[-1]}; S left "
          f"{S[-1]:.2e}")
    print(f"D biomass gain {gain:.4f} = paid {paid:.4f} + clamped away {clamp:.4f} + "
          f"one-interval lag (charged on V(k-1), inherited mu) {lag:.4f}; "
          f"unpaid {100 * (gain - paid) / gain:.2f} % of the gain  [reported]")
    x_ode, s_ode = ode(t, X[0], 30.0, IV)
    half = lambda arr, tt: tt[np.argmax(arr <= 15.0)]  # noqa: E731
    print(f"D time to S = 15: composite {half(S, t):.0f} s, continuous ODE from t = 64 s "
          f"{half(s_ode, t):.0f} s  [reported]")
    vk.write_csv(DATA / "D_mass_balance_specific.csv", ["term", "biomass_um3"],
                 [("biomass gain", f"{gain:.6f}"), ("paid by nutrient consumed", f"{paid:.6f}"),
                  ("granted on stale S, clamped away", f"{clamp:.6f}"),
                  ("one-interval lag: charged on V(k-1), inherited mu", f"{lag:.6f}"),
                  ("unpaid fraction of gain", f"{(gain - paid) / gain:.6f}")])
    vk.write_csv(DATA / "D_batch_specific.csv", ["time_s", "cells", "biomass", "substrate",
                                                 "pending_uptake", "ode_biomass", "ode_substrate"],
                 [(f"{a:g}", b, f"{c:.6f}", f"{d:.6f}", f"{e:.6f}", f"{f:.6f}", f"{g:.6f}")
                  for a, b, c, d, e, f, g in zip(t, n, X, S, up, x_ode, s_ode)])
    return t, X, S, n, x_ode, s_ode, (gain, paid, clamp, lag)


def figures(A, frac, Bres, batch):
    plt = vk.plt
    fig, axs = plt.subplots(1, 3, figsize=(13.5, 3.9))
    a = axs[0]
    for k, (g, (t, m, tdiv)) in enumerate(A.items()):
        a.plot(t, m, color=vk.COLORS[k], lw=2, label=f"g = {g:g}")
        a.plot(t, M_B + g * t, "k:", lw=0.8)
        a.axvline(tdiv, color=vk.COLORS[k], ls="--", lw=0.8)
    a.axhline(M_DIV, color="0.5", lw=0.8)
    a.set_xlabel("time (s)")
    a.set_ylabel("mass (um$^3$)")
    a.set_title("(a) constant_growth; divides past 2 V$_b$ (dashed)", fontsize=10)
    a.legend(frameon=False, fontsize=9)
    a = axs[1]
    a.hist(frac, bins=20, range=(0.4, 0.6), density=True, color=vk.COLORS[0], alpha=0.7)
    a.plot([0.4, 0.4, 0.6, 0.6], [0, 5, 5, 0], "k--", lw=1, label="uniform [0.4, 0.6]")
    a.set_xlabel("mother's share of the mass")
    a.set_ylabel("density")
    a.set_title(f"(b) division split, {len(frac)} divisions", fontsize=10)
    a.legend(frameon=False, fontsize=9)
    a = axs[2]
    rows, fit, _ = Bres
    ss = np.logspace(-1.2, 1.5, 200)
    a.semilogx(ss, monod(ss) * 1e4, "k-", lw=1, label="Monod mu(S)")
    a.semilogx(rows[:, 0], rows[:, 4] * 1e4, "o", color=vk.COLORS[1], mfc="none",
               label="population biomass rate")
    a.semilogx(rows[:, 0], rows[:, 3] * 1e4, "s", color=vk.COLORS[2], ms=4,
               label="... without division excess")
    a.set_xlabel("S (buffered)")
    a.set_ylabel("growth rate (10$^{-4}$ s$^{-1}$)")
    a.set_title("(c) buffered substrate", fontsize=10)
    a.legend(frameon=False, fontsize=8)
    fig.tight_layout()
    vk.save(fig, FIGS / "growth_division.svg")

    t, X, S, n, x_ode, s_ode, e_cum, what = batch
    fig, (a, b) = plt.subplots(1, 2, figsize=(10.5, 3.9))
    h = t / 3600
    a.plot(h, X, color=vk.COLORS[0], lw=2, label="biomass (composite)")
    a.plot(h, x_ode, "k--", lw=1, label="continuous Monod ODE")
    a.plot(h, S, color=vk.COLORS[1], lw=2, label="substrate (composite)")
    a.plot(h, s_ode, "k:", lw=1, label="ODE substrate")
    a.axhline(X[0] + 30.0 * Y, color="0.6", lw=0.8, ls="-.", label="X0 + Y S0 (mass balance)")
    a.set_xlabel("time (h)")
    a.set_ylabel("biomass / substrate (um$^3$)")
    a.set_title(f"(a) batch culture, {what} rates, S0 = 30, Ks = 1", fontsize=10)
    a.legend(frameon=False, fontsize=8)
    b.step(h, n, where="post", color=vk.COLORS[2], label="cells")
    b2 = b.twinx()
    b2.plot(h, X - X[0] - (30.0 - S) * Y, color=vk.COLORS[3], lw=2,
            label="unpaid biomass: X - X0 - Y (S0 - S)")
    if e_cum is not None:
        b2.plot(h, e_cum, color=vk.COLORS[3], ls="--", lw=1,
                label="... of which inherited rate, birth interval")
    b.set_xlabel("time (h)")
    b.set_ylabel("cells", color=vk.COLORS[2])
    b2.set_ylabel("biomass not paid for (um$^3$)", color=vk.COLORS[3])
    b2.legend(frameon=False, fontsize=8, loc="center right")
    b.set_title("(b) population and unpaid biomass", fontsize=10)
    fig.tight_layout()
    vk.save(fig, FIGS / "batch_culture.svg")


def main():
    print(vk.banner(f"A04 growth, division and Monod kinetics, mode {MODE}"))
    A, frac = part_a()
    Bres = part_b()
    if MODE == "base":
        t, X, S, n, x_ode, s_ode, e_cum, _ = part_c()
        batch = (t, X, S, n, x_ode, s_ode, e_cum, "absolute")
    else:
        t, X, S, n, x_ode, s_ode, _ = part_d()
        batch = (t, X, S, n, x_ode, s_ode, None, "specific")
    vk.write_csv(DATA / "checks.csv", ["part", "check", "result", "verdict"], CHECKS)
    figures(A, frac, Bres, batch)
    ok = all(c[3] == "PASS" for c in CHECKS)
    print(f"\nOVERALL: {vk.verdict(ok)}  ({sum(c[3] == 'PASS' for c in CHECKS)}/{len(CHECKS)})")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
