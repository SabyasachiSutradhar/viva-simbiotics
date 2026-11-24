"""The interface a whole-cell model implements to live inside a Simbiotics colony.

Simbiotics owns space (positions, contact mechanics, adhesion) and the cell
bodies; the whole-cell model owns everything inside the membrane (metabolism,
gene expression, the cell cycle). They meet at a narrow boundary, the same one
vEcoli/v2ecoli use for their colony runs:

    colony -> cell   external concentrations at the cell's location  (vEcoli: boundary.external, mM)
    cell -> colony   molecules taken up or secreted this interval    (vEcoli: environment.exchange, counts)
                     dry mass, so the body can grow                  (vEcoli: listeners.mass.dry_mass, fg)
                     "divide now"                                    (vEcoli: the divide flag)

A ``CellPool`` holds the internal state of every cell, keyed by cell id, and
advances them together (so a cheap model can be vectorised and an expensive one
can loop or farm out). Units at this interface: time s, mass fg, nutrient
concentration g/L (= fg/um^3), uptake fg of nutrient (positive = taken up).
"""
from __future__ import annotations

from dataclasses import dataclass, field

import numpy as np


@dataclass
class StepResult:
    """What a pool reports after advancing its cells by one interval.

    All arrays are aligned with the ``ids`` passed to ``CellPool.step``."""

    dry_mass: np.ndarray                  # fg, at the end of the interval
    uptake: dict[str, np.ndarray]         # nutrient -> fg taken up (negative = secreted)
    divide: np.ndarray                    # bool: this cell divides now
    readouts: dict[str, np.ndarray] = field(default_factory=dict)  # anything to plot


class CellPool:
    """Base class: the internal states of a population of whole cells."""

    #: nutrients the cells exchange with the colony field
    nutrients: tuple[str, ...] = ("glucose",)

    def ids(self) -> list[str]:
        raise NotImplementedError

    def create(self, cell_id: str, rng: np.random.Generator) -> None:
        """A new cell (at t = 0), at a random point of its cycle."""
        raise NotImplementedError

    def step(self, ids: list[str], external: dict[str, np.ndarray], dt: float,
             uptake_cap: dict[str, np.ndarray] | None = None) -> StepResult:
        """Advance these cells by dt seconds in their local environment.

        ``uptake_cap`` (fg per cell) is the most nutrient the cell can find in
        its voxel this interval; a model that can honour it should."""
        raise NotImplementedError

    def divide(self, mother: str, daughter: str) -> float:
        """Split the mother's state between mother and daughter (a new key).

        Returns the fraction of the mother's mass she keeps."""
        raise NotImplementedError

    def rename(self, old: str, new: str) -> None:
        raise NotImplementedError

    def remove(self, cell_id: str) -> None:
        raise NotImplementedError
