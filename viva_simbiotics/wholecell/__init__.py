"""Whole-cell models inside Simbiotics cells (see base.py for the interface)."""
from viva_simbiotics.wholecell.base import CellPool, StepResult
from viva_simbiotics.wholecell.coarse_ecoli import CoarseEcoliPool

__all__ = ["CellPool", "StepResult", "CoarseEcoliPool", "make_pool"]


def make_pool(model: str, config: dict | None = None, seed: int = 0) -> CellPool:
    """A pool by name: "coarse_ecoli", "v2ecoli", or "package.module:Class"."""
    config = dict(config or {})
    if model == "coarse_ecoli":
        return CoarseEcoliPool(seed=seed, **config)
    if model == "v2ecoli":
        from viva_simbiotics.wholecell.v2ecoli_pool import V2EcoliPool
        return V2EcoliPool(seed=seed, **config)
    if ":" in model:
        import importlib
        mod, cls = model.split(":")
        return getattr(importlib.import_module(mod), cls)(seed=seed, **config)
    raise ValueError(f"unknown whole-cell model {model!r}")
