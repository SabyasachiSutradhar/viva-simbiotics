"""VALIDATION 2 - BOUNDARY CONDITIONS
===========================================================================

GOAL
----
Show that each of the seven boundary conditions in the Rust port does what
its name claims, and quantify the effect of each with a measurement that has
an independent analytic prediction wherever one exists.

WHAT IS BEING ISOLATED
----------------------
Non-interacting spherical cells diffusing in a cube. Cell-cell collisions are
switched OFF, so the cells are statistically independent random walkers and
N cells in one box are equivalent to N separate runs. Only `brownian` and
`friction` act; the only other thing in the model is the boundary.

THE SEVEN CONDITIONS (boundary.rs)
----------------------------------
  solid              position clamped to wall +/- r, velocity reflected * elasticity
  friction           reflects, but the cell may sink up to 3 um into the wall
  periodic           leaves through one face, re-enters at the opposite one
  cyclical_counting  periodic, and counts the crossings
  inactive (open)    nothing happens; cells simply leave
  bactostat          open, and counts the cells that leave
  no_return          a cell touching a face is removed from the simulation

HOW EACH IS QUANTIFIED, AND THE PREDICTION
------------------------------------------
Write L = box - 2r for the length accessible to a cell CENTRE (a cell is
stopped, or absorbed, when its surface meets the wall), and D = B^2/(6c^2)
for the free diffusion coefficient established in validation 1.

  1. Accessible range. min/max centre coordinate reached over the whole run.
       solid, periodic, counting -> within +/- L/2
       friction                  -> up to 3 um beyond that
       inactive, bactostat       -> unbounded

  2. Steady-state density profile p(x). A reflecting boundary does not bias
     where a diffusing particle sits, so
       solid, friction           -> UNIFORM over the accessible range
       periodic                  -> UNIFORM over the whole box
       open                      -> spreading Gaussian, never stationary
       no_return                 -> the slowest absorbing eigenmode,
                                    p(x) ~ cos(pi x / L)

  3. Mean squared displacement.
       solid, friction           -> saturates. For a uniform distribution on a
                                    segment of length L the plateau per axis is
                                        MSD_inf = L^2 / 6
                                    (3D: L^2/2).
       periodic                  -> the WRAPPED MSD saturates in the same way,
                                    but the UNWRAPPED MSD is free: 2 D t per
                                    axis. Unwrapping is what proves the
                                    boundary is transparent rather than
                                    reflecting.
       open                      -> free, 2 D t per axis, forever.

  4. Survival. Only `no_return` removes cells. For diffusion in a cube with
     absorbing faces the survival probability is a product of three 1D
     solutions,
         S(t) = [ (8/pi^2) * sum_{n odd} n^-2 exp(-n^2 pi^2 D t / L^2) ]^3
     whose long-time limit is a pure exponential with rate
         k = 3 pi^2 D / L^2.
     Both the full series and the asymptotic rate are compared with the data.

  5. Crossing counts. `cyclical_counting` and `bactostat` are compared with
     wrap/exit events reconstructed independently from the trajectories.

METHOD
------
N_CELLS non-interacting cells start uniformly inside the box; positions are
recorded to CSV; the four quantifications above are computed and plotted
against their predictions.

OUTPUTS
-------
  data/positions_<kind>.csv      sampled positions for every cell
  data/population_<kind>.csv     population vs time
  data/summary.csv               one row per boundary with the key numbers
  figures/fig1_density_profiles.svg
  figures/fig2_msd_by_boundary.svg
  figures/fig3_survival_no_return.svg
  figures/fig4_range_and_counts.svg

Run:  python Validation/02_boundary_conditions/code/run_boundaries.py
"""
from __future__ import annotations

import pathlib
import sys

import numpy as np

HERE = pathlib.Path(__file__).resolve().parent
ROOT = HERE.parents[2]
sys.path.insert(0, str(ROOT))
sys.path.insert(0, str(ROOT / "Validation" / "common"))

import matplotlib.pyplot as plt                                # noqa: E402
import valkit as vk                                            # noqa: E402
from viva_simbiotics.schema import load_world                  # noqa: E402

DATA = HERE.parent / "data"
FIGS = HERE.parent / "figures"

# ---- model parameters --------------------------------------------------------
BOX = 40.0            # um cube
RADIUS = 1.0          # um
B = 3.0               # brownian constant  -> D = B^2/(6c^2)
C = 2.0               # friction constant
DT = 0.05             # s
N_CELLS = 500         # non-interacting, so this is 500 independent walkers
T_END = 1500.0        # s  (>> L^2/(2 pi^2 D) ~ 195 s, so the plateau is reached)
SAMPLE_EVERY = 5.0    # s
SEED = 1

KINDS = ["solid", "friction", "periodic", "cyclical_counting",
         "inactive", "bactostat", "no_return"]
REFLECTING = {"solid", "friction"}
PERIODIC = {"periodic", "cyclical_counting"}
OPEN = {"inactive", "bactostat"}

D_FREE = vk.predicted_D(B, C)
L_ACC = BOX - 2 * RADIUS                     # length available to a cell centre


def build(kind):
    return {
        "domain": {"size": [BOX, BOX, BOX]},
        "boundaries": {"x": kind, "y": kind, "z": kind},
        "constants": {"TIME_STEP": DT},
        # NOTE: no collision force -> the cells never see each other
        "forces": [{"type": "brownian", "constant": B},
                   {"type": "friction", "constant": C}],
        "species": [{"name": "cell",
                     "morphology": {"type": "sphere", "diameter": 2 * RADIUS},
                     "behaviours": []}],
        "populations": [],
        "seed": SEED,
    }


# ---- step 2: generate data ---------------------------------------------------
def run(kind):
    """-> times, positions (n_t, n_cells, 3) with NaN for absorbed cells, pop."""
    w = load_world(build(kind))
    g = np.random.default_rng(7)
    half = BOX / 2 - RADIUS - 0.5
    for _ in range(N_CELLS):
        w.spawn_at("cell", tuple(float(v) for v in g.uniform(-half, half, 3)))
    ids0 = list(w.cell_ids())
    index = {cid: i for i, cid in enumerate(ids0)}

    n = int(round(T_END / SAMPLE_EVERY))
    ts = np.empty(n + 1)
    pos = np.full((n + 1, N_CELLS, 3), np.nan)
    pop = np.empty(n + 1, dtype=int)

    def snap(k):
        ts[k] = w.time()
        pop[k] = w.population()
        if w.population():
            for cid, p in zip(w.cell_ids(), w.positions()):
                j = index.get(cid)
                if j is not None:
                    pos[k, j] = p

    snap(0)
    for k in range(1, n + 1):
        w.run_until(w.time() + SAMPLE_EVERY)
        snap(k)
    return ts, pos, pop


def unwrap(pos, period):
    """Undo periodic wrapping: a jump larger than half the box is a wrap."""
    out = pos.copy()
    d = np.diff(pos, axis=0)
    shift = -period * np.round(d / period)
    out[1:] += np.cumsum(shift, axis=0)
    return out


def count_wraps(pos, period):
    d = np.diff(pos, axis=0)
    return int(np.nansum(np.abs(d) > period / 2))


# ---- step 3: analyse ---------------------------------------------------------
def msd_from_origin(pos, min_cells=25):
    """Ensemble MSD about each cell's own start; NaNs (absorbed) are dropped.

    Returned as NaN once fewer than `min_cells` cells remain: with a handful of
    survivors the estimate is noise, and for an absorbing boundary it is also
    biased, because the survivors are precisely the cells that stayed near the
    middle."""
    d = pos - pos[0][None, :, :]
    sq = (d ** 2).sum(axis=2)
    n_alive = np.isfinite(sq).sum(axis=1)
    with np.errstate(invalid="ignore"):
        out = np.where(n_alive >= min_cells, np.nanmean(np.where(np.isfinite(sq), sq, np.nan),
                                                        axis=1), np.nan)
    return out


def survival_theory(t, D, L, n_terms=40):
    odd = np.arange(1, 2 * n_terms, 2)
    s1 = np.zeros_like(t, dtype=float)
    for n in odd:
        s1 += (8.0 / (np.pi ** 2)) / n ** 2 * np.exp(-(n ** 2) * np.pi ** 2 * D * t / L ** 2)
    return s1 ** 3


def analyse(kind, ts, pos, pop):
    alive = ~np.isnan(pos[:, :, 0])
    last = pos[-1][alive[-1]] if alive[-1].any() else np.zeros((0, 3))
    finite = pos[np.isfinite(pos)]
    res = dict(kind=kind, ts=ts, pop=pop,
               pmin=float(np.nanmin(pos)) if finite.size else np.nan,
               pmax=float(np.nanmax(pos)) if finite.size else np.nan,
               last=last)

    if kind in PERIODIC:
        uw = unwrap(pos, BOX)
        res["msd"] = msd_from_origin(uw)
        res["msd_wrapped"] = msd_from_origin(pos)
        res["wraps"] = count_wraps(pos, BOX)
    else:
        res["msd"] = msd_from_origin(pos)

    # steady-state density along x, from the last third of the run
    tail = pos[int(len(ts) * 2 / 3):, :, 0]
    res["xs"] = tail[np.isfinite(tail)]
    res["surv"] = pop / pop[0]
    return res


# ---- step 4: figures ---------------------------------------------------------
def fig_density(R):
    fig, axes = plt.subplots(2, 4, figsize=(12.4, 5.4), sharey=False)
    for ax, kind in zip(axes.ravel(), KINDS):
        r = R[kind]
        xs = r["xs"]
        if xs.size:
            lo, hi = (-BOX, BOX) if kind in OPEN else (-BOX / 2 - 1, BOX / 2 + 1)
            ax.hist(xs, bins=60, range=(lo, hi), density=True,
                    color=vk.MEASURED, alpha=0.75, edgecolor="none")
        if kind in REFLECTING:
            ax.axhline(1.0 / L_ACC, color=vk.PREDICTED, ls="--",
                       label="uniform $1/L$")
            for s in (-1, 1):
                ax.axvline(s * L_ACC / 2, color="0.4", ls=":", lw=0.9)
        elif kind in PERIODIC:
            ax.axhline(1.0 / BOX, color=vk.PREDICTED, ls="--", label="uniform $1/L_{box}$")
        elif kind == "no_return":
            x = np.linspace(-L_ACC / 2, L_ACC / 2, 200)
            ax.plot(x, np.cos(np.pi * x / L_ACC) * np.pi / (2 * L_ACC),
                    color=vk.PREDICTED, ls="--", label=r"$\cos(\pi x/L)$ mode")
        ax.set_title(kind)
        ax.set_xlabel(r"x ($\mu$m)")
        if ax is axes.ravel()[0] or ax is axes.ravel()[4]:
            ax.set_ylabel("density")
        if ax.get_legend_handles_labels()[0]:
            # headroom so a 12 pt legend clears the prediction line below it
            lo, hi = ax.get_ylim()
            ax.set_ylim(lo, hi * 1.35)
            ax.legend(loc="upper center")
    axes.ravel()[-1].axis("off")
    fig.suptitle("Figure 1  Steady-state density along $x$ (last third of the run)\n"
                 "Reflecting and periodic boundaries leave it uniform; "
                 "absorbing selects the slowest cosine mode; open never settles.",
                 y=1.03)
    fig.tight_layout()
    return vk.save(fig, FIGS / "fig1_density_profiles")


def fig_msd(R):
    fig, ax = plt.subplots(1, 2, figsize=(13.5, 4.6))
    t = R["solid"]["ts"]
    for i, kind in enumerate(KINDS):
        ax[0].plot(t, R[kind]["msd"], color=vk.COLORS[i % len(vk.COLORS)], label=kind)
    ax[0].axhline(L_ACC ** 2 / 2, color="0.3", ls="--",
                  label=r"confined plateau $L^2/2$")
    ax[0].plot(t, 6 * D_FREE * t, "k:", label=r"free $6Dt$")
    ax[0].set_xlabel("time (s)"); ax[0].set_ylabel(r"MSD ($\mu$m$^2$)")
    ax[0].set_ylim(0, 2.2 * L_ACC ** 2 / 2)
    ax[0].set_title("(a) all boundaries\n(no_return stops where <25 cells remain)")
    ax[0].legend(ncol=1, loc="upper left", bbox_to_anchor=(1.01, 1.0))

    k = "periodic"
    ax[1].plot(t, R[k]["msd"], color=vk.MEASURED, label="periodic, unwrapped")
    ax[1].plot(t, R[k]["msd_wrapped"], color=vk.COLORS[2], label="periodic, wrapped")
    ax[1].plot(t, R["solid"]["msd"], color=vk.COLORS[3], label="solid")
    ax[1].plot(t, 6 * D_FREE * t, "k:", label=r"free $6Dt$")
    ax[1].axhline(L_ACC ** 2 / 2, color="0.3", ls="--")
    ax[1].set_xlabel("time (s)"); ax[1].set_ylabel(r"MSD ($\mu$m$^2$)")
    ax[1].set_title("(b) periodic is transparent, not reflecting")
    ax[1].legend()
    fig.suptitle("Figure 2  Mean squared displacement by boundary condition", y=1.03)
    fig.tight_layout()
    return vk.save(fig, FIGS / "fig2_msd_by_boundary")


def fig_survival(R):
    r = R["no_return"]
    t, s = r["ts"], r["surv"]
    fig, ax = plt.subplots(1, 2, figsize=(11.2, 4.5))
    th = survival_theory(t, D_FREE, L_ACC)
    rate = 3 * np.pi ** 2 * D_FREE / L_ACC ** 2
    for a in ax:
        a.plot(t, s, color=vk.MEASURED, label="measured")
        a.plot(t, th, "--", color=vk.PREDICTED, label="absorbing-cube series")
        a.plot(t, (8 / np.pi ** 2) ** 3 * np.exp(-rate * t), ":", color="0.4",
               label=rf"asymptote, $k=3\pi^2D/L^2$={rate:.2e} s$^{{-1}}$")
        a.set_xlabel("time (s)")
    ax[0].set_ylabel("surviving fraction"); ax[0].set_title("(a) linear")
    ax[1].set_yscale("log"); ax[1].set_ylim(1e-3, 1.4)
    ax[1].set_title("(b) log: a single exponential at long times")
    ax[1].legend()
    fig.suptitle("Figure 3  `no_return`: survival against the absorbing-cube solution",
                 y=1.03)
    fig.tight_layout()
    return vk.save(fig, FIGS / "fig3_survival_no_return")


def fig_range(R):
    fig, ax = plt.subplots(1, 2, figsize=(11.7, 4.5))
    y = np.arange(len(KINDS))
    for i, kind in enumerate(KINDS):
        r = R[kind]
        ax[0].plot([r["pmin"], r["pmax"]], [i, i], lw=5, solid_capstyle="butt",
                   color=vk.COLORS[i % len(vk.COLORS)])
    for s in (-1, 1):
        ax[0].axvline(s * L_ACC / 2, color=vk.PREDICTED, ls="--", lw=1,
                      label="centre limit $\\pm L/2$" if s == 1 else None)
        ax[0].axvline(s * BOX / 2, color="0.4", ls=":", lw=1,
                      label="box wall" if s == 1 else None)
        ax[0].axvline(s * (L_ACC / 2 + 3), color="0.7", ls="-.", lw=1,
                      label="+3 um sink (friction)" if s == 1 else None)
    ax[0].set_yticks(y); ax[0].set_yticklabels(KINDS)
    ax[0].set_xlabel(r"range of centre positions reached ($\mu$m)")
    ax[0].set_title("(a) how far a cell can get")
    ax[0].legend(loc="lower right")

    for i, kind in enumerate(KINDS):
        ax[1].plot(R[kind]["ts"], R[kind]["pop"],
                   color=vk.COLORS[i % len(vk.COLORS)], label=kind)
    ax[1].set_xlabel("time (s)"); ax[1].set_ylabel("cells in the simulation")
    ax[1].set_title("(b) only `no_return` removes cells")
    ax[1].legend(ncol=2)
    fig.suptitle("Figure 4  Accessible range and population", y=1.03)
    fig.tight_layout()
    return vk.save(fig, FIGS / "fig4_range_and_counts")


# ---- main --------------------------------------------------------------------
def main():
    print(vk.banner("VALIDATION 2 - BOUNDARY CONDITIONS"))
    print(f"box {BOX} um, r {RADIUS} um, L_accessible = {L_ACC} um, "
          f"{N_CELLS} non-interacting cells, {T_END:g} s")
    print(f"free D = B^2/(6c^2) = {D_FREE:.5f} um^2/s")
    print(f"confined plateau (3D) = L^2/2 = {L_ACC**2/2:.1f} um^2")
    print(f"absorbing decay rate  = 3 pi^2 D/L^2 = "
          f"{3*np.pi**2*D_FREE/L_ACC**2:.5f} 1/s\n")

    R = {}
    rows = []
    for kind in KINDS:
        ts, pos, pop = run(kind)
        r = analyse(kind, ts, pos, pop)
        R[kind] = r
        vk.write_csv(DATA / f"population_{kind}.csv", ["time_s", "population"],
                     [[f"{a:.2f}", b] for a, b in zip(ts, pop)])
        # store a thinned slice of positions to keep the CSVs usable
        step = max(1, len(ts) // 60)
        rowsp = []
        for k in range(0, len(ts), step):
            for j in range(min(N_CELLS, 120)):
                p = pos[k, j]
                if np.isfinite(p).all():
                    rowsp.append([f"{ts[k]:.2f}", j, f"{p[0]:.4f}", f"{p[1]:.4f}", f"{p[2]:.4f}"])
        vk.write_csv(DATA / f"positions_{kind}.csv",
                     ["time_s", "cell", "x_um", "y_um", "z_um"], rowsp)

        plateau = L_ACC ** 2 / 2
        msd_end = r["msd"][-1]
        rows.append([kind, f"{r['pmin']:.3f}", f"{r['pmax']:.3f}",
                     f"{pop[0]}", f"{pop[-1]}", f"{msd_end:.2f}",
                     f"{plateau:.2f}" if kind in REFLECTING else "",
                     f"{6*D_FREE*ts[-1]:.2f}" if kind in (OPEN | PERIODIC) else "",
                     r.get("wraps", "")])
        if kind in REFLECTING:
            cmp = f"  vs plateau {plateau:7.1f} ({vk.fmt_pct(vk.rel_err(msd_end, plateau))})"
        elif kind in (OPEN | PERIODIC):
            free = 6 * D_FREE * ts[-1]
            cmp = f"  vs free    {free:7.1f} ({vk.fmt_pct(vk.rel_err(msd_end, free))})"
        else:
            cmp = ""
        print(f"  {kind:18} range [{r['pmin']:7.2f},{r['pmax']:7.2f}]  "
              f"pop {pop[0]}->{pop[-1]:4d}  MSD_end {msd_end:8.1f}{cmp}"
              + (f"  wraps {r['wraps']}" if "wraps" in r else ""))

    vk.write_csv(DATA / "summary.csv",
                 ["boundary", "min_x_um", "max_x_um", "pop_start", "pop_end",
                  "msd_end_um2", "predicted_plateau_um2", "predicted_free_msd_um2",
                  "wrap_events"], rows)

    print("\n  writing figures ...")
    fig_density(R); fig_msd(R); fig_survival(R); fig_range(R)
    print(f"  figures -> {FIGS}\n  data    -> {DATA}")


if __name__ == "__main__":
    main()
