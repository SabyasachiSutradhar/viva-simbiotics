# Code review note

`viva_simbiotics_code_review.tex` / `.pdf`: a code review of the Rust engine, the pyo3
bindings and the Vivarium processes, read against `docs/Overview/viva_simbiotics_overview.pdf`.

The review has two axes, reported separately:

* **spec** — does the code do what the overview says it does?
* **standards** — is the code well made?

Findings are labelled **Critical** / **Required** / **Consider** / **Nit**. The overview note
is the reference document; section numbers of the form "§7.1" in the review refer to it, not
to the review itself.

Reviewed at commit `8322c85` on branch `validation-v2`, 11 December 2026.

## Claims that were checked by running something

| Claim | Command | Result |
|---|---|---|
| 182 Rust tests | `cargo test -p simbiotics-core --release` | 182 passed, exit 0 |
| 46 Python tests | `.venv/bin/python -m pytest -q tests/` | 46 passed in 58 s |
| 16.1k lines of Rust | `cat crates/simbiotics-core/src/*.rs \| wc -l` | 16 089 |
| 17 `F_forces` cases | `ls -d Validation/F_forces/*/` | 17 |
| the loader's key strictness | five deliberately broken specs through `schema.load_world` | §2.1 |
| the stability guard's coverage | four updated-mode specs at `TIME_STEP = 1.0` | §2.2 |
| `PORT_ROD_DIVISION_JAVA` in updated mode | one spec through `schema.load_world` | §2.3 |
| `pytest -q` from the repository root | `pytest -q` | collection error, §2.4 |
| duplicate `site_adhesion` forces | one spec, then `World.forces()` | §3.2 |

## Rebuild

From this folder:

```bash
latexmk -pdf viva_simbiotics_code_review.tex
```

No figures. The LaTeX build artefacts (`*.aux`, `*.log`, `*.toc`, …) are gitignored; the
`.tex` and the `.pdf` are kept.
