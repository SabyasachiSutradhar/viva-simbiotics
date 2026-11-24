# Learning Vivarium by wiring EPS into a Simbiotics biofilm

A hands-on tutorial. By the end you will have built a four-process Vivarium
composite in which cells grow on a diffusing nutrient, slow down as it runs
out, respond by secreting matrix, and cross a sharp threshold where a loose
clump becomes a biofilm that survives a wash. Then you swap the toy EPS model
for the whole-cell *E. coli* model.

**The step files are scaffolds — you write the code.** Each
`playground/tutorial/stepN_*.py` contains no executable statements, only a
long annotated brief: the biology, the equations derived from first
principles, the exact ports and API names, the traps, and the output to expect
so you can check yourself. Working versions live in
`playground/tutorial/solutions/` if you get stuck; delete that folder if you
would rather not be tempted.

Run your own code (or a solution) with `PYTHONPATH=. python
playground/tutorial/stepN_*.py` from the project root. Rebuild the engine
first — this tutorial added bindings:

```bash
maturin develop --release
```

---

## First: a correction about EPS in the whole-cell model

You said Viva-E. coli has EPS as an output somewhere. I checked the vEcoli
reconstruction, and it is worth being precise, because the whole design
depends on it.

**The genes are there.** `reconstruction/ecoli/flat/genes.tsv` contains the
full biofilm-matrix machinery, and the whole-cell model transcribes and
translates all of it:

| Molecule id | Protein | Matrix |
|---|---|---|
| `G6531-MONOMER` | PgaA, the PGA export porin | poly-GlcNAc |
| `G6530-MONOMER` | PgaB | poly-GlcNAc |
| `G6529-MONOMER` | PgaC, the PGA synthase catalytic subunit | poly-GlcNAc |
| `G6528-MONOMER` | PgaD | poly-GlcNAc |
| `EG11489-MONOMER` | CsgA, curlin | curli |
| `G6547-MONOMER` | CsgB, curlin minor subunit | curli |
| `EG12260-MONOMER` | BcsA, cellulose synthase catalytic subunit | cellulose |
| `EG11790-MONOMER` | WcaI, colanic acid fucosyltransferase | colanic acid |

`pgaA` is the same gene whose expression you reproduced from Naylor Figure 8f
earlier in this project, so there is a nice continuity.

**The polymer is not an output.** There is no EPS flux. Colanic acid appears
in `metabolites.tsv` (`CPD-21504`, `CPD-21522`, `Colanic-Acid-PP-Und`) but
**no reaction in the metabolic network produces it**, and the biomass
objective (`biomass.tsv`) contains only `CPD0-939[c]` (LPS) and `C6[p]`
(murein) as polysaccharide-like components. Nothing makes PGA, curli or
cellulose, and nothing secretes them.

**So the EPS rate is yours to define.** What the model gives you is the
machinery and the precursor pool:

```
eps_rate  =  f( PgaC count, UDP-N-ACETYL-D-GLUCOSAMINE, growth rate )
```

That is not a gap in the tutorial, it is the tutorial. The interesting
modelling work is exactly this function, and Vivarium's job is to let you
write it in one place, swap it, and keep everything else fixed. Step 6 shows
where it plugs in.

---

## The mental model

Three ideas and you have Vivarium.

**1. A Process is a box with typed holes.** It declares `inputs()` and
`outputs()` and implements `update(state, interval)`. It never imports,
calls, or knows about another process.

**2. Stores are the only channel.** A `Composite` holds a tree of stores. Each
process's wiring maps a *port name* to a *path* in that tree. Two processes
that happen to name the same path are connected; that is the entire coupling
mechanism.

**3. `interval` is simulated time.** Each process declares how often it runs.
The composite calls `update` with the inputs read from the stores and applies
the returned dict to the output stores.

```
        ┌──────────────┐  growth_rates   ┌──────────────┐
        │ Simbiotics   │ ──────────────► │ EpsProducer  │
        │  Process     │ ◄────────────── │              │
        └──────────────┘   eps_rates     └──────────────┘
                  ▲  neither one imports the other  ▲
                  └──── they share two store paths ─┘
```

The payoff is that you can replace `EpsProducer` with a 55-process whole-cell
model and the other side does not change.

---

## Step 1 — your first Process

`playground/tutorial/step1_first_process.py`

An `EpsProducer` whose secretion rate falls as growth rises, because matrix
is largely a stress response:

```python
class EpsProducer(Process):
    config_schema = {
        "eps_max": {"_type": "float", "_default": 6e-5},   # um^3/s
        "k_slow":  {"_type": "float", "_default": 0.3},    # 1/h
    }
    def initialize(self, config):
        self.eps_max, self.k_slow = config["eps_max"], config["k_slow"]
    def inputs(self):
        return {"growth_rates": "map[float]"}
    def outputs(self):
        return {"eps_rates": "overwrite[map[float]]"}
    def update(self, state, interval):
        return {"eps_rates": {
            cid: self.eps_max * self.k_slow / (self.k_slow + max(lam, 0.0))
            for cid, lam in (state.get("growth_rates") or {}).items()}}
```

The script runs it twice: called directly as a plain object, then inside a
`Composite`. Same class, no changes. That is the thing to internalise.

**Where 6e-5 comes from.** Take a 0.5 µm³ cell doubling in T = 1800 s. There
are two different "biomass synthesis rates" you can mean, and they are not the
same number:

- *instantaneous, exponential*: `dV/dt = μV = V·ln2/T` = 0.5·0.693/1800 = **1.93e-4** µm³/s
- *cycle average* (one cell volume added per generation): `V/T` = 0.5/1800 = **2.78e-4** µm³/s

Take EPS as a fraction f ≈ 0.1–0.2 of that, and you get ~6e-5 µm³/s. `f` is the
honest unknown; flag it and fit it later.

(An earlier version of this line read "0.5·ln2/1800 = 2.8e-4", which states the
first formula and the second number. Both values are defensible — writing one
and computing the other is not. Pick one and say which.)

My first draft used 0.05 µm³/s — about a thousand times too fast — and filled
the box with matrix in ten simulated minutes. **Derive your rate constants; do
not pick round numbers.**

---

## Step 2 — wire it to Simbiotics

`playground/tutorial/step2_eps_to_simbiotics.py`

Two ports were added to `SimbioticsProcess` for this (already in your tree):

| Port | Direction | Meaning |
|---|---|---|
| `cell_eps_rates` | input | `{cell_id: µm³/s}` → `World.set_cell_eps_rates` |
| `agent_growth_rates` | output | `{cell_id: specific growth rate, 1/h}` |
| `eps_count` | output | number of matrix particles |

Note the unit conversion hiding in `agent_growth_rates`: the engine stores
growth as **mass per second**, but everyone else means **specific growth rate**
(1/h). The port divides by cell mass and scales. Putting the conversion at the
boundary, once, is much safer than doing it in every consumer.

The species needs the `eps_secretion` behaviour with `growth_rate: 0.0` — the
rate is supplied from outside every update:

```python
{"type": "eps_secretion", "growth_rate": 0.0, "deviation": 0.0,
 "volume_threshold": 0.113, "max_secretions": 1e9, "forms_bonds": 1}
```

`volume_threshold` is how much matrix accumulates before one particle is
released. Keep it equal to the particle volume (a 0.6 µm sphere is
0.113 µm³) or the matrix you see is not the matrix the cell paid for.

Output (12 cells, no growth, so everyone secretes at `eps_max`):

```
 t (h)  cells    EPS  bonds
  1.00     12     12      0
  2.00     12     36      0
  4.00     12     84      1
```

Twelve cells take about half an hour of simulated time to make one particle
each. **Matrix is slow.** Budget simulated hours.

---

## Step 3 — real feedback: nutrient → growth → EPS

`playground/tutorial/step3_nutrient_driven_eps.py`

Add the two processes you already have from the nutrient colony. Four
processes now share one store tree:

```
NutrientDiffusion --nutrient-----► MonodKinetics
MonodKinetics     --growth rates-► SimbioticsProcess   (cells grow and divide)
MonodKinetics     --uptake-------► NutrientDiffusion
SimbioticsProcess --growth rates-► EpsProducer         (step 1, UNCHANGED)
EpsProducer       --eps rates----► SimbioticsProcess   (matrix appears)
```

`EpsProducer` is imported from step 1 and not edited. What fills its input
store went from a hand-typed dict to a four-process feedback loop, and it
cannot tell.

Things to try once it runs:

- Give `diffusion` an `interval` of 2.0 while the others stay at 10.0. Nothing
  breaks. Processes do not have to share a clock.
- Set `eps_max` to 0. The matrix vanishes and nothing else changes.
- Raise `S0`. Growth stays high for longer and EPS stays low for longer.

---

## Step 4 — make the matrix do something, and find the threshold

`playground/tutorial/step4_matrix_cohesion.py`

This is where a modelling decision has to be made in the open.

**What does not work, and why.** Simbiotics represents EPS as discrete 0.6 µm
particles. I tried to use them as glue — `forms_bonds` plus the new
`EPS_BONDS_TO_CELLS` constant, which lets matrix bond to touching cells — and
measured the result. At physiological rates the particles are far too sparse
to percolate, and worse, at high rates they **wedge between cells and push
them apart**, so more matrix gave *less* cohesion. Discrete hard spheres are a
poor stand-in for a hydrated gel. Both switches are in the engine and
documented in `docs/SPEC.md`; turn `show_particles` on in step 4 to watch it
happen once.

**What is done instead**, and what biofilm models normally do: track matrix as
an *amount* and let that amount set how strongly cells adhere.

```python
self.matrix_per_cell += c["eps_rate"] * interval
cohesion = c["k_cohesion"] * self.matrix_per_cell / (c["half_matrix"] + self.matrix_per_cell)
return {"cell_eps_rates": {i: rate for i in ids},            # particles, optional
        "force_parameters": {"species_pairs": cohesion},     # the actual glue
        "matrix_per_cell": self.matrix_per_cell}
```

One process writing to two stores, read by the same consumer in two different
ways: a per-cell map and a global force constant. `set_force_constant` now
accepts `species_pairs` and sets every pair to that strength.

Then the test: let a microcolony sit quietly for 3 h building matrix, then
crank Brownian motion to 3.0 for 300 s — a wash — and measure the radius of
gyration.

```
 x rate    EPS  matrix/cell  cohesion  Rg after wash  verdict
      0      0        0.000      0.00          13.45  washed away
      2      0        1.296      4.17          13.09  washed away
      6      0        3.888      6.49           1.20  holds together
     15      0        9.720      7.80           0.98  holds together
```

A threshold, not a trend. Below it the colony is scattered across the box
(Rg ≈ 13 µm); above it the colony is essentially untouched (Rg ≈ 1 µm). No
cell decided to be a biofilm.

**One trap worth internalising.** My first version had `k_cohesion = 12` and
the result was *non-monotonic*: cohesion 8.7 held, cohesion 10.6 fell apart. A
pair force that stiff over a 0.8 µm range is unstable at `TIME_STEP` 0.05 and
flings cells apart — which looks exactly like a biofilm failing. If a
parameter makes things worse when it should make them better, suspect the
integrator before the biology. (The engine has stability guards for rods and
diffusion; pair forces are not yet guarded.)

**Measurement.** `aggregate_sizes()` will not show you any of this — it counts
only cell–cell *bonds*, and here cohesion is a force. When a built-in metric
answers a different question from yours, compute your own from
`world.bonds()` and `world.positions()`. That is most of the work in practice.

---

## Step 5 — EPS as a local concentration, not particles

`playground/tutorial/step5_eps_field.py`

Step 4 tracked matrix as one number and used it to set one global cohesion
strength. Every cell got the same stickiness wherever it was. That is the
crude version. Here matrix becomes a **field**, and adhesion becomes local.

### The halo, and what makes it steep

EPS is declared as a chemical with slow diffusion `D` and turnover `k`, and
cells put it there with the `secretor` behaviour:

```python
"chemicals": [{"name": "eps", "diffusion": 1.0, "degradation": 0.5}],
"diffusion": {"mode": "standard", "depth": 5},   # 32^3 voxels -> h = 0.625 um
...
"behaviours": [{"type": "secretor", "chemical": "eps", "rate": 1.0}]
```

A cell secreting steadily into a diffusing, decaying field sits in a halo
whose steady state falls off as `exp(-r/lambda)/r`, with

```
lambda = sqrt(D / k)
```

**That is the knob for "steep".** It is a physical length, not a cutoff you
impose. With D = 1 µm²/s and k = 0.5 /s, λ = 1.41 µm and the measured profile is

```
 r (um)      C      C/C0
   0.00   0.3745   1.000
   0.62   0.0909   0.243
   1.25   0.0304   0.081
   2.50   0.0058   0.016
   5.00   0.0005   0.001
```

Down to 8 % within one cell diameter and three decades by 5 µm. Want it
steeper, raise `k` or lower `D`.

**Always check conservation.** At steady state production balances decay, so
total field content must equal `secretion / degradation`. The script prints
`total EPS = 1.999 (secretion/degradation = 2.000)`. If that line is wrong,
your diffusion settings are wrong — check `D·dt/h² ≤ 1/6`, which the loader
enforces.

### Adhesion that reads the field

The new force `chemical_adhesion` makes neighbours stick **only where there is
matrix between them**:

```python
{"type": "chemical_adhesion", "chemical": "eps", "range": 1.0,
 "strength": 6.0, "half": HALF, "hill": 2.0}
```

For a pair whose surfaces are `gap` apart it reads the EPS concentration `C`
midway between the two centres and applies

```
s = strength * C^hill / (half^hill + C^hill)
f = s * (1 - gap / range)            along the line of centres, attractive
```

`hill = 1` is Michaelis–Menten; larger values sharpen it into a switch. The
read uses Shepard interpolation, so the force does not jump at voxel edges —
`World.extracellular_concentration_interpolated` gives you the same value in
Python.

**Do not guess `half`.** The script sets it to the concentration one cell
diameter from a secretor, so the switch flips exactly at contact range:

```python
HALF = w.extracellular_concentration("eps", (1.0, 0.0, 0.0))
```

### The result that a global constant cannot produce

Nine cells, shaken hard (Brownian 2.0) for 300 s, measured by radius of
gyration about their own centre of mass:

| | Rg | |
|---|---|---|
| not secreting | 9.14 µm | dispersed |
| secreting | 0.81 µm | held together |

Then the real test — **two patches in one world, one force, only the left
patch secretes**:

| patch | Rg | |
|---|---|---|
| secretor | 0.84 µm | held together |
| silent | 8.76 µm | dispersed |

Same world, same force law, opposite outcomes, decided entirely by the local
field. Step 4's single global constant could never do this. No cell is told
whether it is in a biofilm.

The figure `playground/figures/eps_field.png` shows the halo (raw voxel values
and the interpolated values the force actually reads, against the analytic
`exp(-r/λ)/r`) and the adhesion switch.

### Driving secretion from Vivarium

`SimbioticsProcess` has a `cell_secretion_rates` input (`{cell_id: rate}`),
with the chemical named by the config entry `secreted_chemical`. Experiment 4
in the script wires step 1's `EpsProducer` straight into it — unchanged again,
only now its output is a secretion rate into a field rather than a particle
rate.

One trap worth the detour: give the species a sensible default rate in the
spec rather than `0.0`. A process reads its input stores *before* anything has
written to them, so on the first update `EpsProducer` sees an empty map and
sets nothing. With a zero default the cells spend that first interval bare and
drift apart before any matrix exists; the clump then never recovers.

### Why this is the better representation

| | particles (step 4) | field (step 5) |
|---|---|---|
| matrix location | discrete 0.6 µm spheres | concentration everywhere |
| gradient | none | `exp(-r/λ)/r`, λ = √(D/k) |
| adhesion | one global constant | read locally per pair |
| sterics | particles wedge cells apart | none |
| cost | one agent per particle | one field |

The field version is also the one a whole-cell model should drive, because
what the model gives you is a *rate*, and a rate into a field needs no
assumption about particle size.

---

## Step 6 — swap in the whole-cell model (your turn)

Everything above used `EpsProducer`. Replacing it with real *E. coli*
physiology means changing one process and nothing else.

You already have the machinery from the last session:

- `viva_simbiotics/wholecell/base.py` — the `CellPool` interface
- `viva_simbiotics/wholecell/coarse_ecoli.py` — the fast surrogate
- `viva_simbiotics/wholecell/v2ecoli_pool.py` — the v2ecoli template
- `viva_simbiotics/processes/whole_cell_bridge.py` — the Vivarium process

### 6a. Add EPS to the pool interface

`StepResult` already carries a free-form `readouts` dict. Put the EPS rate
there:

```python
# in CoarseEcoliPool.step(), alongside growth_rate and phi_R
eps_rate = self.p["k_eps"] * precursor_pool * self.p["k_slow"] / (self.p["k_slow"] + lam)
return StepResult(..., readouts={..., "eps_rate": eps_rate})
```

In the coarse model the natural precursor proxy is the amino-acid/precursor
pool `a`; in vEcoli it is the real UDP-GlcNAc count.

### 6b. Emit it from the bridge

Add one output port to `WholeCellBridge`:

```python
def outputs(self):
    return {..., "cell_secretion_rates": "overwrite[map[float]]"}
```

and in `update`, build it from `res.readouts["eps_rate"]` the same way
`cell_growth_rates` is built. Wire it to `cell_secretion_rates` (the field
route from step 5, recommended) or to `cell_eps_rates` (particles). Nothing on
the Simbiotics side changes either way.

### 6c. For real vEcoli

`V2EcoliPool.step` already reads `listeners.mass.dry_mass` from each cell's
composite. Read two more values next to it:

```python
PGA_SYNTHASE = "G6529-MONOMER[i]"            # PgaC, inner membrane
PRECURSOR    = "UDP-N-ACETYL-D-GLUCOSAMINE[c]"
```

Bulk molecules in vEcoli are indexed by name with a compartment tag — `[c]`
cytosol, `[i]` inner membrane, `[p]` periplasm. Confirm the exact tags against
your own checkout before trusting them; print the bulk ids once and grep. Then
your EPS function becomes, for example:

```python
eps_rate = k_cat * pgaC_count * udp_glcnac / (K_m + udp_glcnac)
```

which is an enzyme-kinetics statement about a real synthase with a real
substrate, rather than a fitted curve. That is the whole reason to attach a
whole-cell model: the EPS rate stops being a parameter and becomes a
consequence of gene expression and metabolism.

Note the honest caveat from the top of this document: because the
polymerisation reaction is not in the metabolic network, the UDP-GlcNAc you
consume is *not* debited from the model's own pools. You are reading the
model, not closing a loop with it. Fixing that properly means adding a PGA
synthesis reaction to the FBA network — a real and worthwhile project, and the
point at which this stops being a tutorial.

### Exercises

1. ~~Make cohesion local~~ — done in step 5 with `chemical_adhesion`. The
   open piece is making `strength` itself per cell (a cell that cannot bind
   its own matrix), which still needs a per-cell adhesion parameter.
2. ~~Represent matrix as a concentration field~~ — done in step 5. Build on
   it instead: make the matrix itself *degrade* faster under flow, or let a
   second species secrete a matrix-digesting enzyme and watch the biofilm
   come apart from the outside in.
3. Combine with the nutrient colony: does the starved interior of a colony
   become the matrix-producing core? Step 3 plus step 4 plus
   `playground/nutrient_colony.py` is most of the way there.

---

## Debugging Vivarium: errors you will hit

Collected from actually doing this.

| Symptom | Cause |
|---|---|
| `Exception: must provide a core` | Constructing a `Process` directly needs `core=`: `MyProc(config, core=pb.allocate_core())`. |
| Your process never runs | Its output port is not wired to any store path, or the address was never registered with `core.register_link`. |
| Keys come back as strings | `map[float]` keys are **always** strings. `str(cell_id)` on the way in, `int(k)` on the way out. |
| A numpy array will not pass through a port | Use the `node` type, not `list`, for arrays. |
| Store value is a merged mess | You wanted `overwrite[...]`. Without it the value is merged, not replaced. |
| Changes to a store vanish | Two processes write the same path in the same update. Last writer wins; give them separate paths. |
| Everything is zero on the first update | Processes read stores *before* producing; give sensible values in `initial_state()` and in the composite's initial `stores`. |
| Parameter makes the result worse the stronger it gets | Numerical instability, not biology. Lower `TIME_STEP` or the force constant. |

---

## Your other question: does the Rust port match the Simbiotics architecture diagram?

Mostly yes, with two real differences. Taking the figure panel by panel:

**Panel (a) — Library / Interface / Core.** Yes, and that split is sharper in
the port than in Java.

| Figure | Port |
|---|---|
| Library (submodels) | `crates/simbiotics-core/src/` — `behaviour.rs`, `forces.rs`, `adhesion.rs`, `motility.rs`, `transfer.rs`, `intracellular.rs` |
| Interface (I/O) | `crates/simbiotics-py` (PyO3), plus `SimbioticsProcess` for Vivarium |
| Core (integration, scheduling) | `world.rs` — the step loop, effect queue and scheduler |

**Panel (b) — the submodels.**

| Figure says | In the port | Honest status |
|---|---|---|
| **Physics**: Störmer-Verlet | `world.rs` | **Built, but it is not Störmer-Verlet.** The port reproduces what the Java code actually does: `x' = x + dt·v + dt²·F/m`, `v' = (x' − x)/dt`, with no ½ factor. That is position-Verlet-shaped but not the real thing, and it is a first-order scheme. I matched Java rather than the paper's label. Documented at the top of `world.rs`. |
| **Diffusion**: finite element, Fick's law | `chemistry.rs` | Built. It is an explicit **finite-volume** scheme on a voxel grid (`StandardDiffusion.solve`), not finite element — again matching the Java code. Stable for D·dt/h² ≤ 1/6, and there is a load-time guard that refuses unstable settings. |
| **Interaction**: Hertzian theory | `adhesion.rs`, `forces.rs` | Built. `hertzian`, plus `collisions_complete`, `non_specific`, DLVO, bonds/springs, and the port's own `species_pairs` and `wall_repulsion`. |
| **Metabolism**: Monod kinetic | — | **Not in the Rust core.** This is the significant gap. The core has `constant_growth` (a fixed mass rate), `membrane` flux, Gillespie, ODEs, boolean GRNs and SBML — but no Monod. Monod exists in this project as a **Vivarium process**, `viva_simbiotics/processes/monod_kinetics.py`, adapted from spatio-flux, driving per-cell rates through `set_cell_growth_rates`. |
| **Cocci / Bacillus** | `morphology.rs` | Built: spheres and capsule rods (two nodes plus a spine), with chained and branching bodies. |
| **Chemical fields** | `chemistry.rs` | Built: multi-chemical voxel fields, per-chemical diffusivity and degradation, intracellular pools, secretion, uptake and degradation. |
| **Cellular agents** | `agent.rs` | Built: cells, EPS particles and solute particles. |

So: everything in the diagram is built except Monod metabolism, which lives
one layer up in Vivarium. That turned out to be the right place for it — it is
exactly what let the nutrient colony and the whole-cell bridge reuse the same
engine without touching Rust.

Two labels in the figure describe the paper's intent rather than the Java
code, and the port follows the code: the integrator is not Störmer-Verlet, and
the diffusion solver is finite volume rather than finite element. Every port
extension beyond Java is marked as such in `docs/SPEC.md`.

---

## Reference: what this tutorial added to the engine

All marked as port extensions in `docs/SPEC.md`.

- `eps_secretion` gained `forms_bonds`; the constant `EPS_BONDS_TO_CELLS`
  lets matrix bond to cells as well as to matrix.
- `World.set_cell_eps_rates(ids, rates)`, `World.eps_count()`,
  `World.eps_positions()`, `World.cell_growth_rates()`.
- `SimbioticsProcess`: input `cell_eps_rates`; outputs `agent_growth_rates`
  (specific growth rate, 1/h, keyed by cell id) and `eps_count`.
- `set_force_constant("species_pairs", v)`.
- **EPS as a field** (step 5): the `chemical_adhesion` force; the
  `cell_secretion_rates` input and `secreted_chemical` config on
  `SimbioticsProcess`; `World.set_cell_secretion_rates(ids, rates, chem)` and
  `World.extracellular_concentration_interpolated(chem, pos)`;
  `set_force_constant("chemical_adhesion", v)`.
- Six tests in `tests/test_nutrient_processes.py`. 105 Rust and 41 Python
  tests pass.
