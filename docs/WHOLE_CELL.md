# Whole-cell models inside Simbiotics cells

Simbiotics owns space: positions, contact mechanics, adhesion and the cell
bodies. A whole-cell model owns everything inside the membrane: metabolism,
gene expression and the cell cycle. They meet at a narrow boundary, the same
one vEcoli and v2ecoli (vivarium-collective) use for their colony runs:

| Direction | Quantity | vEcoli / v2ecoli store | Here |
|---|---|---|---|
| colony → cell | concentration at the cell's location | `boundary.external[mol]` (mM) | field voxel at the cell centre (g/L) |
| cell → colony | molecules taken up or secreted | `environment.exchange[mol]` (counts, negative = uptake) | `nutrient_uptake` field |
| cell → colony | dry mass | `listeners.mass.dry_mass` (fg) | body mass = `mass_per_fg` × dry mass |
| cell → colony | divide now | `divide` | `divide_cells` → `World.divide_cell` |

## The pieces

* `viva_simbiotics/wholecell/base.py`: `CellPool`, the interface. It holds the
  internal state of every cell keyed by cell id and offers `create`, `step`,
  `divide`, `rename` and `remove`.
* `viva_simbiotics/wholecell/coarse_ecoli.py`: `CoarseEcoliPool`, a fast
  coarse-grained E. coli. It combines proteome allocation (ribosomes,
  transporters and a precursor pool, with ppGpp-like regulation) with a
  Cooper–Helmstetter cell cycle. It reproduces the growth laws.
* `viva_simbiotics/wholecell/v2ecoli_pool.py`: `V2EcoliPool`, a template that
  puts the full v2ecoli model in each cell, and `MixedPool`, which puts a few
  whole-cell models among cheap surrogates. The v2ecoli template is
  **untested**: the store paths follow vEcoli's conventions and must be
  checked against your v2ecoli checkout.
* `viva_simbiotics/processes/whole_cell_bridge.py`: `WholeCellBridge`, the
  Vivarium process that runs the pool and talks to Simbiotics and the
  nutrient field through stores.
* `World.divide_cell` and the `SimbioticsProcess` ports `divide_cells` and
  `divisions`. Through these the whole-cell model, not Simbiotics' `mitosis`,
  decides when a cell divides.

## One interval of the composite

1. Daughters that Simbiotics made last update take over the internal state set
   aside for them (`pending:<mother>` → daughter id).
2. Each cell reads the glucose in its voxel.
3. The pool advances every cell by the interval.
4. What the cells ate leaves the field. No cell takes more than the voxel holds.
5. Each body's growth rate is set so its mass follows the whole-cell dry mass.
6. For cells whose model says "divide", the pool splits the internal state with
   ratio r, and Simbiotics is asked to split the body with the same r.

## Using v2ecoli

```python
WHOLE_CELL_MODEL = "v2ecoli"
WHOLE_CELL_CONFIG = {"cache_dir": "/path/to/parca_cache"}
```

Or mix one whole-cell model with surrogates, as v2ecoli's colony demo does:

```python
from viva_simbiotics.wholecell.v2ecoli_pool import MixedPool, V2EcoliPool
from viva_simbiotics.wholecell import CoarseEcoliPool
pool = MixedPool(V2EcoliPool(cache_dir=...), CoarseEcoliPool(), choose=lambda cid: cid == "0")
```

One v2ecoli cell runs roughly 10× faster than real time on one core, so a
colony made entirely of whole-cell models needs a cluster.

## Writing your own whole-cell model

Write a subclass of `CellPool` and point the bridge at it with
`"model": "mypackage.mymodule:MyPool"`. Each `step` must return the dry mass,
the uptake per nutrient and a divide flag per cell.

Example: `tests/test_wholecell.py` (the earlier `playground/wholecell_colony.py` demo was archived).
