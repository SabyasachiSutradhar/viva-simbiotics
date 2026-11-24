#!/usr/bin/env python3
"""
EPS, s and f as a function of distance from a cell centre.

Standalone: needs only numpy and matplotlib. Change the parameters and rerun.

    EPS(r) = EPS_MAX * K^h / (K^h + r^h)      Hill-type decay, K = lambda / 2
    s(r)   = S_SCALE * EPS(r)                 proportional to EPS
    f(r)   = F_SCALE * EPS(r)                 proportional to EPS

EPS = EPS_MAX at the cell centre and EPS_MAX / 2 at r = lambda / 2.

Run:  python plot_adhesion_simple.py
"""

import numpy as np
import matplotlib.pyplot as plt

# ============================== PARAMETERS ==================================
LAMBDAS = [0.1, 1.0, 10.0]   # um, one curve per value (half-distance = lambda/2)
EPS_MAX = 0.80               # EPS concentration at the cell centre
HILL = 5.0                   # Hill coefficient (larger = sharper drop)

S_SCALE = 1.0                # s = S_SCALE * EPS
F_SCALE = 1.0                # f = F_SCALE * EPS

R_MAX = 20.0                 # um, x-axis extent
LOG_X = False                # True = logarithmic distance axis
# ============================================================================


def eps_profile(r, lam):
    """Hill-type EPS concentration, half-maximal at r = lam / 2."""
    k = lam / 2.0
    return EPS_MAX * k**HILL / (k**HILL + r**HILL)


def main():
    r = np.linspace(1e-3, R_MAX, 4000)
    fig, ax = plt.subplots(1, 3, figsize=(16, 4.8))

    for lam in LAMBDAS:
        eps = eps_profile(r, lam)
        s = S_SCALE * eps
        f = F_SCALE * eps

        label = rf"$\lambda$ = {lam:g} $\mu$m"
        ax[0].plot(r, eps, lw=1.8, label=label)
        ax[1].plot(r, s, lw=1.8, label=label)
        ax[2].plot(r, f, lw=1.8, label=label)

    ax[0].set_ylabel("EPS concentration")
    ax[0].set_title(r"EPS $= EPS_{max}\,K^h/(K^h + r^h)$,  $K=\lambda/2$")
    ax[1].set_ylabel("s")
    ax[1].set_title(r"$s \propto$ EPS")
    ax[2].set_ylabel("f")
    ax[2].set_title(r"$f \propto$ EPS")

    for a in ax:
        a.set_xlabel(r"distance from cell centre, $r$ ($\mu$m)")
        a.set_xlim(r[0] if LOG_X else 0, R_MAX)
        if LOG_X:
            a.set_xscale("log")
        a.set_ylim(bottom=0)
        a.tick_params(direction="in", top=True, right=True, which="both")
        a.legend()

    fig.tight_layout()
    fig.savefig("adhesion_simple.png", dpi=150, bbox_inches="tight")
    fig.savefig("adhesion_simple.svg", bbox_inches="tight")
    plt.show()


if __name__ == "__main__":
    main()