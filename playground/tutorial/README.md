# Vivarium tutorial — scaffolds

Five steps that build up from one process to a nutrient-fed colony whose cells
secrete a diffusing EPS field and stick to each other where that field is
strong.

**The `stepN_*.py` files contain no code.** Each one is a long annotated brief:
what you are building, the biology behind it, every equation derived from
first principles with its parameters explained, the exact port names and API
calls you need, the traps, and the output to expect so you can check yourself.
You write the code.

| File | What you build |
|---|---|
| `step1_first_process.py` | One `Process`: growth rate → EPS secretion rate. Run it bare, then in a composite. |
| `step2_eps_to_simbiotics.py` | Wire it to the engine. Matrix particles appear; growth rates come back. |
| `step3_nutrient_driven_eps.py` | Four processes: nutrient → growth → EPS → matrix, with real feedback. |
| `step4_matrix_cohesion.py` | Make the matrix hold the colony together. Find the threshold. |
| `step5_eps_field.py` | EPS as a concentration field with a steep halo; adhesion read locally. |

Step 6 (swapping in the whole-cell *E. coli* model) is described in
`docs/TUTORIAL_VIVARIUM_EPS.md`.

## The picture

![step 1 as a bigraph](figures/step1_bigraph.png)

`figures/step1_bigraph.png` draws step 1 the way Vivarium draws a bigraph:
**processes are boxes** carrying their ports, **stores are circles**, a
**solid line** is the place graph (a store contains a store), and a **dashed
line** is a wire binding one port to one store path. The lower panel is what
happens during a single `sim.run(10.0)` — the composite gathers, calls your
`update`, and applies the result; you write only the middle box.

Regenerate after edits with `python playground/tutorial/figures/make_step1_diagram.py`
(needs the `dot` binary and Pillow).

## Running

From the project root, after `maturin develop --release`:

```bash
PYTHONPATH=. python playground/tutorial/step1_first_process.py
```

## Solutions

`solutions/` holds working versions of all five. They are there so you can
check yourself or get unstuck — try to get the equations and the ports right
before you open one. If you would rather not be tempted:

```bash
rm -rf playground/tutorial/solutions
```

The solutions import each other (`solutions.step1_first_process`), so they run
independently of whatever you write in the scaffolds.

## Units — one rule

**The base time unit is the second.** `sim.run(10.0)` means ten simulated
seconds; so does a process's `interval`, and so does the engine's `TIME_STEP`.
Every rate carried in a store is per second.

process-bigraph itself has no units — `run(10.0)` is a bare number. The second
is a **convention this package fixes**, and `SimbioticsProcess` is what fixes
it: its `update` calls `world.run_until(world.time() + interval)`, and the
engine's clock is in seconds.

Per-hour values are allowed in exactly two places:

1. a **config entry whose name says so** — `k_slow_per_hour` — converted once
   in `initialize()`;
2. **printed output and plot axes**, where `* 3600` goes.

Never in between. The reason is that the step 1 equation

```
R = eps_max · k_slow / (k_slow + μ)
```

is a *dimensionless ratio*: it is right whenever `k_slow` and `μ` share a unit,
and silently wrong by a factor of **3600** when they do not. Nothing warns you.

| Quantity | Unit | Where |
|---|---|---|
| `sim.run(t)`, `interval`, `TIME_STEP`, `T_END` | s | everywhere |
| `agent_growth_rates`, `cell_mu`, `mu_max` | 1/s | stores, Monod config |
| engine `constant_growth` rate | mass/s | inside Simbiotics |
| `eps_max`, `cell_eps_rates` | µm³/s | EPS as particles |
| `cell_secretion_rates` | quantity/s | EPS as a field |
| `D_EPS`, `K_EPS` → λ = √(D/k) | µm²/s, 1/s → µm | step 5 |
| `k_slow_per_hour` | 1/h | config name only |

## The equations, in one place

All four of these are the same saturating hyperbola, which is worth noticing —
it is the equilibrium-binding form, and it keeps reappearing because binding
is what is usually going on underneath.

| Step | Equation | The two parameters |
|---|---|---|
| 1 | `R = eps_max · k_slow/(k_slow + μ)` | max rate when starved; growth rate at which secretion halves |
| 3 | `μ = μ_max · S/(Ks + S)` (Monod) | max growth rate; substrate at half-max |
| 4 | `cohesion = k · m/(m_half + m)` | max adhesion; matrix per cell at half-max |
| 5 | `s = strength · Cʰ/(halfʰ + Cʰ)` (Hill) | max adhesion; local EPS at half-max; `h` sharpens it |

And the one that is not: the steady-state halo around a secreting cell,

```
C(r) ∝ exp(−r/λ) / r        with    λ = √(D/k)
```

which is derived in `step5_eps_field.py`. λ is the knob for how steep the
gradient around a cell is.
