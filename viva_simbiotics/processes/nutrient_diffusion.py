"""NutrientDiffusion - the nutrient field of a closed box (Vivarium process).

The Vivarium counterpart of spatio-flux's ``DiffusionAdvection`` field process,
specialised to a closed rectangular box (no-flux walls on every face). Each
interval it

    1. removes what the cells ate:  S <- max(S - uptake, 0)
    2. diffuses the field for one interval.

Two modes for step 2:

``bulk = "diffusive"``
    Uniform diffusivity D everywhere, backward Euler. With no-flux walls the
    discrete Laplacian is diagonalised by the type-II discrete cosine
    transform, so the step is exact for any interval and costs two FFTs.

``bulk = "well_mixed"`` (the classic biofilm model: Wanner & Gujer 1986;
iDynoMiCS; Stewart 2003)
    Only the colony is diffusion-limited. Voxels inside the colony envelope
    (below the local top of the colony, found from the cell positions) diffuse
    with ``diffusion_colony``; every other voxel is liquid, treated as well
    mixed because small nutrients cross the liquid far faster than cells grow
    (glucose, D ~ 600 um^2/s, crosses 200 um in about a minute). After each
    explicit sub-step the liquid voxels are set to their common mean. The
    colony surface therefore always sees the bulk concentration, and the
    nutrient is depleted inside the colony by consumption.

Total nutrient is conserved by step 2; it only leaves through uptake.

Ports
-----
inputs:  nutrient (field, concentration), nutrient_uptake (field, from MonodKinetics),
         agent_positions, agent_radii (only used by "well_mixed")
outputs: nutrient (overwrite), nutrient_total (amount in the box),
         colony_mask (overwrite; voxels inside the colony)
"""
from __future__ import annotations

import numpy as np
from process_bigraph import Process
from scipy.fft import dctn, idctn


def colony_top(positions, radii, bounds_min, h, shape, smooth=2):
    """Height map (nx, nz) of the colony's upper surface.

    The top of an (x, z) voxel column is the highest cell edge over that column
    and its neighbours within ``smooth`` columns (-inf where there are no cells)."""
    nx, _, nz = shape
    top = np.full((nx, nz), -np.inf)
    if len(positions) == 0:
        return top
    p = np.asarray(positions, dtype=float).reshape(-1, 3)
    r = np.asarray(radii, dtype=float)
    ix = np.clip(((p[:, 0] - bounds_min[0]) / h[0]).astype(int), 0, nx - 1)
    iz = np.clip(((p[:, 2] - bounds_min[2]) / h[2]).astype(int), 0, nz - 1)
    np.maximum.at(top, (ix, iz), p[:, 1] + r)
    if smooth:
        pad = np.pad(top, smooth, constant_values=-np.inf)
        top = np.max([pad[smooth + a:smooth + a + nx, smooth + b:smooth + b + nz]
                      for a in range(-smooth, smooth + 1) for b in range(-smooth, smooth + 1)], axis=0)
    return top


def depth_below_top(positions, top, bounds_min, h):
    """Distance of each cell centre below the colony surface above it."""
    p = np.asarray(positions, dtype=float).reshape(-1, 3)
    nx, nz = top.shape
    ix = np.clip(((p[:, 0] - bounds_min[0]) / h[0]).astype(int), 0, nx - 1)
    iz = np.clip(((p[:, 2] - bounds_min[2]) / h[2]).astype(int), 0, nz - 1)
    return top[ix, iz] - p[:, 1]


def colony_envelope(positions, radii, bounds_min, h, shape, smooth=2):
    """Boolean voxel mask of the colony: every voxel below the local colony top."""
    top = colony_top(positions, radii, bounds_min, h, shape, smooth)
    yc = bounds_min[1] + h[1] * (np.arange(shape[1]) + 0.5)
    return yc[None, :, None] < top[:, None, :]


def neumann_laplacian(s, h):
    """Discrete Laplacian with no-flux walls on every face."""
    out = np.zeros_like(s)
    for axis in range(3):
        d = np.diff(s, axis=axis) / h[axis] ** 2     # flux between neighbours
        lo = [slice(None)] * 3
        hi = [slice(None)] * 3
        lo[axis] = slice(0, -1)
        hi[axis] = slice(1, None)
        out[tuple(lo)] += d
        out[tuple(hi)] -= d
    return out


class NutrientDiffusion(Process):
    config_schema = {
        "bulk": {"_type": "string", "_default": "diffusive"},   # "diffusive" or "well_mixed"
        "diffusion": {"_type": "float", "_default": 1.0},       # um^2/s, "diffusive" mode
        "diffusion_colony": {"_type": "float", "_default": 0.1},  # um^2/s inside the colony, "well_mixed" mode
        "bounds_min": {"_type": "list[float]", "_default": [0.0, 0.0, 0.0]},
        "voxel": {"_type": "list[float]", "_default": [1.0, 1.0, 1.0]},
        "shape": {"_type": "list[integer]", "_default": [1, 1, 1]},
    }

    def initialize(self, config):
        self.h = [float(v) for v in config["voxel"]]
        self.shape = tuple(int(n) for n in config["shape"])
        self.bmin = [float(v) for v in config["bounds_min"]]
        self.voxel_volume = float(np.prod(self.h))
        self.mode = config["bulk"]
        if self.mode not in ("diffusive", "well_mixed"):
            raise ValueError(f"bulk must be 'diffusive' or 'well_mixed', not {self.mode!r}")
        lam = np.zeros(self.shape)
        for axis, (n, h) in enumerate(zip(self.shape, self.h)):
            ev = (2.0 * np.cos(np.pi * np.arange(n) / n) - 2.0) / h**2
            sh = [1, 1, 1]
            sh[axis] = n
            lam = lam + ev.reshape(sh)
        self.lam = lam
        self._dt = None

    def inputs(self):
        return {"nutrient": "node", "nutrient_uptake": "node",
                "agent_positions": "list", "agent_radii": "list"}

    def outputs(self):
        return {"nutrient": "overwrite[node]", "nutrient_total": "overwrite[float]",
                "colony_mask": "overwrite[node]"}

    def update(self, state, interval):
        s = np.asarray(state["nutrient"], dtype=float)
        u = state.get("nutrient_uptake")
        if u is not None and np.size(u) == s.size:
            s = np.maximum(s - np.asarray(u, dtype=float).reshape(s.shape), 0.0)

        if self.mode == "diffusive":
            if self._dt != interval:
                self._dt = interval
                self.factor = 1.0 / (1.0 - interval * self.config["diffusion"] * self.lam)
            s = np.maximum(idctn(dctn(s, type=2, norm="ortho") * self.factor, type=2, norm="ortho"), 0.0)
            mask = np.zeros(self.shape, dtype=bool)
        else:
            mask = colony_envelope(state.get("agent_positions") or [], state.get("agent_radii") or [],
                                   self.bmin, self.h, self.shape)
            liquid = ~mask
            d = self.config["diffusion_colony"]
            # explicit sub-steps, stable for d * dt / h^2 <= 1/6
            n_sub = max(1, int(np.ceil(interval * d / (min(self.h) ** 2 / 6.5))))
            dt = interval / n_sub
            for _ in range(n_sub):
                if liquid.any():
                    s[liquid] = s[liquid].mean()
                s = s + dt * d * neumann_laplacian(s, self.h)
            if liquid.any():
                s[liquid] = s[liquid].mean()
            s = np.maximum(s, 0.0)
        return {"nutrient": s, "nutrient_total": float(s.sum() * self.voxel_volume), "colony_mask": mask}
