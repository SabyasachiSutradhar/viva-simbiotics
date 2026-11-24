"""Draw the validation figures of the methods paper from a folder of CSVs.

    cargo run -p simbiotics-core --release --example validation -- docs/Method/data
    python docs/Method/scripts/plot_validation.py                      # data/ -> figures/

    python docs/Method/scripts/run_validation.py                       # Python suite -> data_python/
    python docs/Method/scripts/plot_validation.py --data docs/Method/data_python --out docs/Method/figures_python
"""
import argparse
import pathlib

import matplotlib

matplotlib.use("Agg")
import matplotlib.pyplot as plt  # noqa: E402
import numpy as np  # noqa: E402
import pandas as pd  # noqa: E402

HERE = pathlib.Path(__file__).resolve().parents[1]
DATA, OUT = HERE / "data", HERE / "figures"
OUT.mkdir(exist_ok=True)

S1, S2, S3 = "#2a78d6", "#eb6834", "#1baf7a"     # categorical slots 1-3
THEORY, INK, INK2, GRID = "#0b0b0b", "#0b0b0b", "#52514e", "#e4e3df"
plt.rcParams.update({
    "font.size": 8.5, "axes.titlesize": 9, "axes.labelsize": 8.5, "legend.fontsize": 7.5,
    "axes.edgecolor": INK2, "axes.labelcolor": INK, "xtick.color": INK2, "ytick.color": INK2,
    "axes.spines.top": False, "axes.spines.right": False, "axes.grid": True,
    "grid.color": GRID, "grid.linewidth": 0.6, "axes.axisbelow": True,
    "lines.linewidth": 1.4, "legend.frameon": False, "pdf.fonttype": 42,
})


def panel(ax, letter, title):
    ax.set_title(f"({letter}) {title}", loc="left", fontweight="bold", color=INK)


def mechanics():
    fig, axs = plt.subplots(2, 2, figsize=(7.0, 5.2))
    f = pd.read_csv(DATA / "friction.csv")
    ax = axs[0, 0]
    for dt, c, mk in [(0.01, S1, "o"), (0.1, S2, "s")]:
        g = f[f.dt == dt]
        step = max(1, len(g) // 20)
        ax.plot(g.t[::step], g.v_sim[::step], mk, ms=4, color=c, mfc="none", label=f"simulation, dt = {dt} s")
        ax.plot(g.t, g.v_scheme, "-", color=c, lw=0.9, alpha=0.8)
    g = f[f.dt == 0.01]
    ax.plot(g.t, g.v_continuum, "--", color=THEORY, lw=1, label=r"continuum $e^{-\gamma t/m}$")
    ax.set(xlabel="time (s)", ylabel=r"$v/v_0$", yscale="log", ylim=(1e-5, 1.5))
    ax.legend(loc="lower left")
    panel(ax, "a", "Friction decay")
    ax.text(0.97, 0.95, "solid: discrete scheme\n" + r"$(1-\gamma\,dt/m)^n$" + "; |error| < 1e-14",
            transform=ax.transAxes, ha="right", va="top", fontsize=7, color=INK2)

    t = pd.read_csv(DATA / "terminal.csv")
    ax = axs[0, 1]
    ax.plot(t.t[::12], t.v_sim[::12], "o", ms=4, mfc="none", color=S1, label="simulation")
    ax.plot(t.t, t.v_continuum, "-", color=THEORY, lw=1, label=r"$\frac{mg}{\gamma}(1-e^{-\gamma t/m})$")
    ax.axhline(t.v_terminal.iloc[0], ls=":", color=INK2, lw=0.9)
    ax.text(3.0, t.v_terminal.iloc[0] * 1.03, r"terminal $mg/\gamma$", ha="right", va="bottom", fontsize=7, color=INK2)
    ax.set(xlabel="time (s)", ylabel=r"settling speed ($\mu$m/s)")
    ax.legend(loc="lower right")
    panel(ax, "b", "Gravity + friction")

    c = pd.read_csv(DATA / "collision.csv")
    ax = axs[1, 0]
    ax.plot(c.t, c.v1, color=S1, label="sphere 1")
    ax.plot(c.t, c.v2, color=S2, label="sphere 2")
    ax.plot(c.t, c.momentum, color=THEORY, lw=1, ls="--", label="total momentum")
    ax.set(xlabel="time (s)", ylabel=r"velocity ($\mu$m/s)")
    ax.legend(loc="upper left", bbox_to_anchor=(0.45, 0.9))
    panel(ax, "c", "Head-on collision, no friction")
    e0, e1 = c.kinetic_energy.iloc[0], c.kinetic_energy.iloc[-1]
    ax.text(0.40, 0.14, f"momentum drift 0\nkinetic energy {e0:.4f} -> {e1:.4f}\nmax overlap {-c.surface_gap.min():.3f} $\\mu$m",
            transform=ax.transAxes, fontsize=7, color=INK2)

    w = pd.read_csv(DATA / "wall.csv")
    ax = axs[1, 1]
    for e, col in [(1.0, S1), (0.5, S2)]:
        g = w[w.elasticity == e]
        ax.plot(g.t, g.vx, color=col, label=f"elasticity e = {e:g}")
    ax.axhline(-5.0, ls=":", color=INK2, lw=0.8)
    ax.axhline(-2.5, ls=":", color=INK2, lw=0.8)
    ax.set(xlabel="time (s)", ylabel=r"$v_x$ ($\mu$m/s)")
    ax.legend(loc="upper right")
    panel(ax, "d", "Solid wall rebound")
    ax.text(0.97, 0.06, r"$v_{out} = -e\,v_{in}$ to 1e-13", transform=ax.transAxes, ha="right", fontsize=7, color=INK2)
    fig.tight_layout()
    fig.savefig(OUT / "validation_mechanics.pdf")
    fig.savefig(OUT / "validation_mechanics.png", dpi=200)


def stochastic():
    fig, axs = plt.subplots(2, 2, figsize=(7.0, 5.2))
    b = pd.read_csv(DATA / "brownian_msd.csv")
    ax = axs[0, 0]
    ax.plot(b.t[::3], b.msd_sim[::3], "o", ms=4, mfc="none", color=S1, label="simulation (4000 cells)")
    ax.plot(b.t, b.msd_theory, "-", color=THEORY, lw=1, label=r"$(B/\gamma)^2 t$")
    late = b[b.t >= 50]
    ax.set(xlabel="time (s)", ylabel=r"MSD ($\mu$m$^2$)")
    ax.legend(loc="upper left")
    panel(ax, "a", "Brownian motion")
    ax.text(0.97, 0.06, f"ratio sim/theory (t >= 50 s):\nmean {np.mean(late.msd_sim / late.msd_theory):.3f}",
            transform=ax.transAxes, ha="right", fontsize=7, color=INK2)

    d = pd.read_csv(DATA / "diffusion.csv")
    ax = axs[0, 1]
    ax.plot(d.t, d.variance_x, "o", ms=4, mfc="none", color=S1, label="simulation (64 um box)")
    ax.plot(d.t, d.two_D_t, "-", color=THEORY, lw=1, label=r"free space $2Dt$")
    ax.axhline(64 ** 2 / 12, ls=":", color=INK2, lw=0.9)
    ax.text(1, 64 ** 2 / 12 * 0.95, "uniform limit $L^2/12$", va="top", fontsize=7, color=INK2)
    ax.set(xlabel="time (s)", ylabel=r"variance along x ($\mu$m$^2$)")
    ax.legend(loc="lower right")
    panel(ax, "b", "Diffusion of a point release")
    q = d.total_quantity
    ax.text(0.03, 0.62, f"mass conserved to {abs(q - q.iloc[0]).max() / q.iloc[0]:.0e}\nwalls are no-flux",
            transform=ax.transAxes, fontsize=7, color=INK2)

    s = pd.read_csv(DATA / "binding.csv")
    ax = axs[1, 0]
    for p, col in [(0.2, S1), (1.0, S2)]:
        g = s[s.rate == p]
        ax.plot(g.t, g.unbound_fraction, "o", ms=3.5, mfc="none", color=col, label=f"P = {p:g} /s")
        ax.plot(g.t, g.exp_minus_Pt, "-", color=col, lw=0.9)
    ax.set(xlabel="time (s)", ylabel="fraction not yet bound", yscale="log", ylim=(1e-3, 1.2))
    ax.legend(loc="lower left")
    panel(ax, "c", "Surface binding kinetics")
    ax.text(0.97, 0.95, r"lines: $e^{-Pt}$; 400 cells on the floor", transform=ax.transAxes,
            ha="right", va="top", fontsize=7, color=INK2)
    ax.text(6.2, 0.0025, "last single cell\n(binds at 8 s)", fontsize=6.5, color=INK2, va="bottom")

    dd = pd.read_csv(DATA / "death.csv")
    ax = axs[1, 1]
    ax.plot(dd.t, dd.survivors, "o", ms=4, mfc="none", color=S1, label="simulation")
    ax.plot(dd.t, dd.predicted, "-", color=THEORY, lw=1, label=r"$N_0 e^{-rt}$, r = 0.01/s")
    ax.set(xlabel="time (s)", ylabel="surviving cells", yscale="log")
    ax.legend(loc="lower left")
    panel(ax, "d", "Random death")
    fig.tight_layout()
    fig.savefig(OUT / "validation_stochastic.pdf")
    fig.savefig(OUT / "validation_stochastic.png", dpi=200)


def biology():
    fig, axs = plt.subplots(1, 3, figsize=(7.2, 2.6))
    g = pd.read_csv(DATA / "growth.csv")
    ax = axs[0]
    ax.step(g.t, g.predicted_cells, where="post", color=THEORY, lw=1, label="prediction")
    ax.plot(g.t[::6], g.cells[::6], "o", ms=3.5, mfc="none", color=S1, label="simulation")
    ax.set(xlabel="time (s)", ylabel="cells", yscale="log")
    ax.legend(loc="upper left")
    panel(ax, "a", "Growth and division")
    ax.text(0.97, 0.05, f"1st division {g.first_division_s.iloc[0]:.0f} s\ncycle {g.cycle_s.iloc[0]:.0f} s",
            transform=ax.transAxes, ha="right", fontsize=7, color=INK2)

    r = pd.read_csv(DATA / "rod_stability.csv")
    ax = axs[1]
    for dt, col in [(0.1, S1), (0.05, S2)]:
        h = r[r.dt == dt]
        ax.plot(h.stability_number, h.fraction_intact, "o-", ms=3.5, mfc="none", color=col, lw=0.9, label=f"{dt} s")
    ax.axvline(2.0, color=THEORY, ls="--", lw=1)
    ax.text(2.1, 0.86, "predicted\nlimit = 2", fontsize=7, color=INK2, va="center")
    ax.set(xlabel=r"$(k\,dt^2 + \gamma\,dt)/m_{1/2}$", ylabel="rods intact after 30 s")
    ax.legend(title="time step", loc="center left", bbox_to_anchor=(0.02, 0.5), fontsize=7,
              title_fontsize=7, handlelength=1.2)
    panel(ax, "b", "Rod spine stability")

    s = pd.read_csv(DATA / "sorting.csv")
    ax = axs[2]
    for strength, ls in [(0.0, ":"), (5.0, "-")]:
        h = s[s.strength == strength]
        lab = "no pair force" if strength == 0 else "like +5 / unlike -5"
        ax.plot(h.t, h.like_contacts, ls, color=S1, label=f"like, {lab}")
        ax.plot(h.t, h.unlike_contacts, ls, color=S2, label=f"unlike, {lab}")
    ax.set(xlabel="time (s)", ylabel="touching pairs")
    ax.legend(loc="upper left", fontsize=6.5)
    panel(ax, "c", "species_pairs sorting")
    fig.tight_layout()
    fig.savefig(OUT / "validation_biology.pdf")
    fig.savefig(OUT / "validation_biology.png", dpi=200)


if __name__ == "__main__":
    ap = argparse.ArgumentParser()
    ap.add_argument("--data", default=str(DATA))
    ap.add_argument("--out", default=str(OUT))
    a = ap.parse_args()
    DATA, OUT = pathlib.Path(a.data), pathlib.Path(a.out)
    OUT.mkdir(parents=True, exist_ok=True)
    mechanics()
    stochastic()
    biology()
    print("figures in", OUT)
