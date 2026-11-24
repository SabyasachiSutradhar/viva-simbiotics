"""
NEMATIC ORDER AND TOPOLOGICAL DEFECTS IN A ROD MONOLAYER
========================================================

The hypothesis being tested is that ridge formation comes from the geometric
anisotropy of rod-shaped cells: a growing monolayer of rods develops NEMATIC
ORDER (neighbouring cells line up), that order is frustrated at +1/2
TOPOLOGICAL DEFECTS, and cells verticalise at those defects - which is what
seeds buckling. Spheres have no orientational order, so no defects, so no
preferred site for out-of-plane growth, which is why a sphere model gives a
smooth dome.

This module measures the two things that hypothesis needs to be true before
any colony-scale conclusion is drawn:

  S          the 2D nematic order parameter, S = |<exp(2i*theta)>|.
             S = 0 is isotropic (no alignment), S = 1 is perfectly aligned.
             Rods are apolar - a rod pointing at theta is the same as one
             pointing at theta+pi - which is exactly why the angle is doubled
             before averaging. Averaging theta itself would be meaningless.

  defects    points where the director winds by +-1/2 of a turn. Found by
             coarse-graining the rod orientations onto a grid, then summing
             the director rotation around each plaquette. The rotation is
             taken to the nearest half-turn at every step, because a director
             has no head or tail and the naive angle difference is ambiguous.

A +1/2 defect looks locally like a wedge; a -1/2 defect like a trefoil. In
rod-shaped biofilms it is the +1/2 defects that matter: the literature result
is that cells verticalise there, because the compressive stress concentrates
at the wedge.
"""

from __future__ import annotations

import numpy as np


def rod_orientations(p0, p1, horizontal=(0, 2)):
    """Rod axis angles in the plane, from the two end-cap positions.

    Returns (theta, centre) with theta in [0, pi) - apolar, so a rod and its
    reverse give the same angle. `horizontal` names the two in-plane axes
    (x and z here, because the engine's vertical is y)."""
    a, b = horizontal
    d = p1 - p0
    theta = np.mod(np.arctan2(d[:, b], d[:, a]), np.pi)
    centre = 0.5 * (p0 + p1)
    return theta, centre


def order_parameter(theta):
    """Global 2D nematic order parameter S = |<exp(2i theta)>|.

    The factor of 2 is what makes this a NEMATIC rather than a polar order
    parameter: it identifies theta with theta+pi, so head-to-tail flips do not
    cancel the average. A random set of angles gives S ~ 1/sqrt(N), not 0, so
    compare against that floor before calling a small S 'ordered'."""
    if len(theta) == 0:
        return 0.0
    return float(np.abs(np.mean(np.exp(2j * theta))))


def isotropic_floor(n):
    """What S a random (isotropic) sample of n rods would give by chance."""
    return 1.0 / np.sqrt(n) if n else 1.0


def director_field(theta, centre, bin_um, extent, horizontal=(0, 2),
                   min_per_bin=3):
    """Coarse-grain rod angles onto a grid, returning the local director.

    Averaging is done on the DOUBLED angle (the nematic order tensor), then
    halved back, so apolar symmetry is respected. Bins with too few rods are
    returned as NaN rather than as a noisy direction."""
    a, b = horizontal
    edges = np.arange(extent[0], extent[1] + bin_um, bin_um)
    nb = len(edges) - 1
    ia = np.clip(np.digitize(centre[:, a], edges) - 1, 0, nb - 1)
    ib = np.clip(np.digitize(centre[:, b], edges) - 1, 0, nb - 1)

    acc = np.zeros((nb, nb), dtype=complex)
    cnt = np.zeros((nb, nb))
    np.add.at(acc, (ib, ia), np.exp(2j * theta))
    np.add.at(cnt, (ib, ia), 1.0)

    with np.errstate(invalid="ignore", divide="ignore"):
        mean = acc / cnt
    director = 0.5 * np.angle(mean)          # back to [-pi/2, pi/2)
    local_S = np.abs(mean)
    director[cnt < min_per_bin] = np.nan
    local_S[cnt < min_per_bin] = np.nan
    return director, local_S, cnt, edges


def _half_turn_delta(d):
    """Director angle difference, wrapped to (-pi/2, pi/2].

    A director has no head or tail, so the step from one bin to the next is
    only defined up to a half turn. Taking the nearest half-turn is what makes
    the winding number well defined; using the raw difference would count
    spurious full turns wherever the director passes through +-pi/2."""
    return (d + np.pi / 2) % np.pi - np.pi / 2


def find_defects(director, edges, min_charge=0.3):
    """Topological charge of every plaquette; returns +1/2 and -1/2 defects.

    The charge is the director's total rotation around a closed 2x2 loop,
    divided by 2*pi. With the half-turn convention above it comes out near
    +-0.5 at a defect and near 0 everywhere else, so anything above
    `min_charge` in magnitude is a defect."""
    nb = director.shape[0]
    centres = 0.5 * (edges[:-1] + edges[1:])
    plus, minus = [], []
    for j in range(nb - 1):
        for i in range(nb - 1):
            loop = [director[j, i], director[j, i + 1],
                    director[j + 1, i + 1], director[j + 1, i]]
            if any(np.isnan(v) for v in loop):
                continue
            total = 0.0
            for k in range(4):
                total += _half_turn_delta(loop[(k + 1) % 4] - loop[k])
            charge = total / (2 * np.pi)
            if charge > min_charge:
                plus.append((centres[i] + 0.5 * (edges[1] - edges[0]),
                             centres[j] + 0.5 * (edges[1] - edges[0])))
            elif charge < -min_charge:
                minus.append((centres[i] + 0.5 * (edges[1] - edges[0]),
                              centres[j] + 0.5 * (edges[1] - edges[0])))
    return np.array(plus).reshape(-1, 2), np.array(minus).reshape(-1, 2)


def verticality(p0, p1, vertical=1):
    """|sin| of each rod's angle to the plane: 0 lying flat, 1 standing up.

    This is the quantity the hypothesis predicts should be elevated near +1/2
    defects, so it is measured per rod and can be correlated with defect
    position."""
    d = p1 - p0
    n = np.linalg.norm(d, axis=1)
    n[n == 0] = 1.0
    return np.abs(d[:, vertical]) / n


def verticality_near_defects(centre, vert, defects, radius,
                             horizontal=(0, 2)):
    """Mean verticality inside `radius` of any defect, and elsewhere.

    This is the actual test of the mechanism, not just of the ordering: if
    cells verticalise AT defects, the first number should exceed the second.
    Returns (near, far, n_near, n_far)."""
    a, b = horizontal
    if len(defects) == 0:
        return np.nan, float(vert.mean()), 0, len(vert)
    xy = np.c_[centre[:, a], centre[:, b]]
    d2 = ((xy[:, None, :] - defects[None, :, :]) ** 2).sum(axis=2)
    near = d2.min(axis=1) < radius ** 2
    n_near, n_far = int(near.sum()), int((~near).sum())
    return (float(vert[near].mean()) if n_near else np.nan,
            float(vert[~near].mean()) if n_far else np.nan,
            n_near, n_far)


def local_order_vs_chance(theta, centre, bin_um, extent, n_shuffle=200,
                          horizontal=(0, 2), min_per_bin=3, seed=0):
    """Is the LOCAL nematic order real, or just few-rods-per-bin statistics?

    Global S is the wrong measure for a nematic that has defects: the domains
    point different ways and cancel, so S stays near the isotropic floor even
    when every neighbourhood is strongly aligned. Local S is the right measure
    - but it has its own chance floor, because averaging only 3-4 angles per
    bin gives |<exp(2i theta)>| ~ 0.5 even for random angles.

    The control is to SHUFFLE the orientations between rods while keeping the
    positions. That destroys any spatial order and keeps the per-bin sampling
    exactly as it is, so the difference is the order and nothing else.
    Returns (measured, chance_mean, chance_sd, z)."""
    rng = np.random.default_rng(seed)
    _, local_S, _, _ = director_field(theta, centre, bin_um, extent,
                                      horizontal, min_per_bin)
    measured = float(np.nanmean(local_S))
    vals = np.empty(n_shuffle)
    for i in range(n_shuffle):
        _, ls, _, _ = director_field(rng.permutation(theta), centre, bin_um,
                                     extent, horizontal, min_per_bin)
        vals[i] = np.nanmean(ls)
    sd = float(vals.std()) or 1e-12
    return measured, float(vals.mean()), sd, (measured - vals.mean()) / sd


def verticality_test(centre, vert, defects, radius, horizontal=(0, 2)):
    """Do cells stand up MORE near +1/2 defects than elsewhere?

    Reports a Mann-Whitney U p-value, not just the two means: with a few tens
    of rods near a defect, means that differ by a third can easily be noise,
    and the mean on its own would read as support when there is none."""
    a, b = horizontal
    if len(defects) == 0 or len(vert) == 0:
        return np.nan, float(np.mean(vert)) if len(vert) else np.nan, 0, len(vert), np.nan
    xy = np.c_[centre[:, a], centre[:, b]]
    d2 = ((xy[:, None, :] - defects[None, :, :]) ** 2).sum(axis=2).min(axis=1)
    near = d2 < radius ** 2
    if near.sum() == 0 or (~near).sum() == 0:
        return np.nan, np.nan, int(near.sum()), int((~near).sum()), np.nan
    try:
        from scipy import stats
        pval = float(stats.mannwhitneyu(vert[near], vert[~near],
                                        alternative="greater").pvalue)
    except Exception:
        pval = np.nan
    return (float(vert[near].mean()), float(vert[~near].mean()),
            int(near.sum()), int((~near).sum()), pval)
