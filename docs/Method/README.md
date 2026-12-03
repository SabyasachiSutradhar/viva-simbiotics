# Methods note

`viva_simbiotics_methods.tex` / `.pdf`: algorithm, physics, numerical stability and validation of the Rust port of Simbiotics and its Vivarium coupling.

| Folder | Contents |
|---|---|
| `figures/schematic_*.svg` | Schematics as Inkscape SVG (layers, editable text); `.pdf` / `.png` are exports |
| `figures/validation_*.pdf` | Validation figures, drawn from `data/` |
| `figures/fig*_*.png` | Paper-figure reproductions (from `workspace/studies`; the Figure 8f script was archived) |
| `data/*.csv` | Output of the validation program |
| `scripts/` | `make_schematics.py`, `plot_validation.py` |

## Check the validation yourself

`scripts/run_validation.py` runs all 11 validation cases through the Python API (`viva_simbiotics`), compares each with its analytic prediction and prints PASS/FAIL (about 20 s):

```bash
source .venv/bin/activate
python docs/Method/scripts/run_validation.py            # CSVs -> docs/Method/data_python
python docs/Method/scripts/plot_validation.py --data docs/Method/data_python --out docs/Method/figures_python
```

The same cases are in Rust, `crates/simbiotics-core/examples/validation.rs` (writes `data/`, used for the paper's figures). Both give the same numbers to round-off. `data_python/` holds a reference run of the Python suite.

Rebuild everything (from the repository root):

```bash
python docs/Method/scripts/run_validation.py
cargo run -p simbiotics-core --release --example validation -- docs/Method/data
python docs/Method/scripts/plot_validation.py
python docs/Method/scripts/make_schematics.py      # needs cairosvg for the PDF exports
cd docs/Method && latexmk -pdf viva_simbiotics_methods.tex
```

After editing a schematic in Inkscape: `inkscape figures/schematic_X.svg --export-type=pdf`, then rerun latexmk.
