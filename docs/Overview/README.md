# Overview note

`viva_simbiotics_overview.tex` / `.pdf`: the goal of the project, the structure of the Rust
port, the base modules and the updated modules, and the biofilm on an agar plate.

It is the entry point. For the algorithm, the force laws and the stability limits, read
`docs/Method/viva_simbiotics_methods.pdf` instead.

## Figures

Every figure in `figures/` is generated from somewhere else in the repository. Nothing in
`figures/` is edited by hand.

| File | Generated from |
|---|---|
| `architecture.pdf` | copy of `docs/Method/figures/schematic_architecture.pdf` |
| `port_changes.pdf` | `docs/diagrams/make_port_changes_diagram.py` |
| `biofilm_setup.pdf` | `playground/Old_Stuff/make_sitebonds_setup_diagram.py` |
| `biofilm_wiring.pdf` | `playground/Old_Stuff/make_sitebonds_schematics.py` |
| `biofilm_nutrient_layers.pdf`, `biofilm_ridge_map.pdf` | a run of `playground/Old_Stuff/biofilm_bacillus_SiteBonds_vivarium.py` (these figures predate the EPS capsule; the current model is `playground/biofilm_bacillus_Capsule_EPS.py`) |

## Rebuild

From the repository root:

```bash
.venv/bin/python docs/diagrams/make_port_changes_diagram.py
.venv/bin/python playground/make_sitebonds_setup_diagram.py
.venv/bin/python playground/make_sitebonds_schematics.py

F=docs/Overview/figures
cp docs/Method/figures/schematic_architecture.pdf $F/architecture.pdf
rsvg-convert -f pdf -o $F/port_changes.pdf  docs/diagrams/simbiotics_port_changes.svg
R=playground/Old_Stuff/sitebonds_ridges_vivarium/figures
rsvg-convert -f pdf -o $F/biofilm_setup.pdf           $R/schematic_0_simulation_setup.svg
rsvg-convert -f pdf -o $F/biofilm_wiring.pdf          $R/schematic_1_composite_wiring.svg
rsvg-convert -f pdf -o $F/biofilm_nutrient_layers.pdf $R/nutrient_layers.svg
rsvg-convert -f pdf -o $F/biofilm_ridge_map.pdf       $R/ridge_map.svg

cd docs/Overview && latexmk -pdf viva_simbiotics_overview.tex
```

`rsvg-convert` comes from `librsvg` (`brew install librsvg`).

## Numbers quoted in the note

| Number | Where it comes from |
|---|---|
| 16.1k lines of Rust | `cat crates/simbiotics-core/src/*.rs \| wc -l` |
| 182 Rust tests | `cargo test -p simbiotics-core --release` |
| 46 Python tests | `pytest -q` |
| the agar-plate run in Table 5 | the last row of `playground/Old_Stuff/sitebonds_ridges_vivarium/data/history.csv` |
| the end-cap drag 6.69 and the step limit 0.0334 s | the loader's own message, printed when `TIME_STEP` is too large |
