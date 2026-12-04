# A04: Growth and division, alone and driven by Monod kinetics

**Verdict: PASS (70/70)** for everything the code specifies:
- `constant_growth` adds mass exactly;
- `mitosis` divides on the predicted step with the documented random split and conserves mass;
- in the Monod composite every hand-off (Monod rate, per-cell rate, uptake, reservoir, per-cell growth) is exact to 10⁻¹².

**One modelling problem is reported.**
- With absolute growth rates, the Monod composite makes 5.6 % more biomass than the nutrient it consumes (Finding 1).
- Option (a), the new specific-rate mode (Part D), reduces this to **3.1 %**. That is below the 5 % threshold, so option (c) was not added.

## Goal

1. Check growth and division on their own.
2. Check that the three library processes, coupled, pass every quantity along exactly:
   - `SimbioticsProcess` (cells);
   - `MonodKinetics` (μ = μ_max·S/(K_s + S) per cell);
   - `NutrientDiffusion` (on one voxel, a well-mixed reservoir).
3. Compare the population with the classical Monod batch solution.

This is the composite port of validation 04. v1 drove the rates from a Python loop; its numbers are in `data/*_v1.csv`.

## System

`code/composite.yaml`, three processes, each with a 64 s interval:
- spheres r = 0.5 µm (mass = volume, density 1), friction only, no contacts, TIME_STEP 0.25 s;
- μ_max = ln2/1800 s⁻¹ (30 min doubling), K_s = 1, Y = 1;
- one 1 µm³ voxel, so concentration = amount, in units of biomass volume.

| Part | Set-up |
|---|---|
| A | Simbiotics alone. One cell at g = 2·10⁻⁴, 5·10⁻⁴, 10⁻³ µm³/s until it divides; 400 cells at g = 10⁻³ for the division split; 400 cells at g = 10⁻³ with deviation 0.5 for 25 s |
| B | buffered: the composite without the reservoir, S held at 0.1, 0.25, 0.5, 1, 2, 5, 20; 8 cells; 2 h |
| C | batch: the full composite; S0 = 30; 8 cells; 6 h |
| D | batch as C with the specific-rate mode (option a): `MonodKinetics` `growth_output: specific` sends μ to the `SimbioticsProcess` input `cell_specific_growth_rates` |

## Prediction

**`constant_growth`.** m ← m + g·dt each step. With a deviation d, the increment is uniform on [g(1 − d), g(1 + d)]·dt.

**`mitosis`.** The readiness test sees the mass *before* the step's growth is applied. A cell therefore divides on the step after its mass first reaches 2·m_birth, at step ⌈m_b/(g·dt)⌉ + 1, after that step's growth. The mother keeps a fraction U[0.4, 0.6] (0.5 ± `DIVISION_OFFSET`). Mass is conserved.

**The composite chain.** process-bigraph runs the three processes on the same state, so each reads what the others wrote one interval earlier. For interval k:
- μᵢ(k) = μ_max·S(k−1)/(K_s + S(k−1)), scaled down if the voxel's demand exceeds 0.9·S;
- rateᵢ(k) = μᵢ(k)·Vᵢ(k−1);
- uptake(k) = Σ rateᵢ·64 s/Y;
- S(k) = max(S(k−1) − uptake(k−1), 0);
- a non-dividing cell's mass grows by rateᵢ(k−1)·64 s.

The first growth therefore starts at t = 128 s.

**Daughters.** A daughter inherits a copy of its mother's `constant_growth` rate (µm³/s, Java's `getCopy()`), and the mother keeps hers. In its birth interval the pair therefore adds between 0 and rate·64 s more biomass than Monod asked for.

**Specific-rate mode (D).**
- `constant_growth` in specific mode adds dt·μ·m each step. Over an interval a cell's lineage therefore grows by (1 + μ·dt)²⁵⁶, through divisions too: daughters inherit μ, and division conserves mass.
- `MonodKinetics` charges the compounded growth, uptake = Σ Vᵢ(e^{μT} − 1)/Y. Its cap scales e^{μT} − 1.
- The same one-interval hand-off applies: Monod's μ from record k − 1 is grown with in interval k.
- A cell born in the interval before Monod's record is not in its map. It keeps the μ it inherited, which is one interval older.

## Results

| Part | Check | Result |
|---|---|---|
| A | mass linear, m0 + g·t | max error 1.6·10⁻¹³ |
| A | division step, g = 2·10⁻⁴ / 5·10⁻⁴ / 10⁻³ | 10473 / 4190 / 2096 = predicted (2618.25 / 1047.5 / 524 s; v1 measured 2620 / 1050 / 525 s at 5 s sampling) |
| A | mass at division | conserved to 10⁻¹² |
| A | mother's share | 400 divisions, 0.401 – 0.599, mean 0.493, uniform (KS p = 0.044) |
| A | deviation 0.5 | mean gain +2.0 s.e. from g·t; spread 0.97 × predicted |
| B, C | Monod μ, rate = μV, uptake, reservoir | exact (≤ 1.1·10⁻¹⁴) in every interval for every cell |
| B, C | non-dividing cells' growth | exact (≤ 2.8·10⁻¹⁴); the cells that broke the rule were exactly the dividing mothers |
| B, C | birth-interval excess | within [0, rate·64 s] in every interval |
| D | lineage growth Σ m(1 + μ·dt)²⁵⁶ | exact (2.9·10⁻¹⁴) in every interval, through 42 divisions |
| D | μ used = Monod's μ of the record before | every cell in Monod's map; 42 cell-intervals ran on an inherited, older μ (up to 31 % off, at exhaustion) |
| D | uptake = Σ V·expm1(μT)/Y; reservoir | exact (4.5·10⁻¹⁶; 1.1·10⁻¹⁴) |

**B. Buffered substrate.** Biomass growth rate over the second hour:

| S | μ(S) (10⁻⁴/s) | measured (10⁻⁴/s) | against μ | cells at 2 h |
|---|---|---|---|---|
| 0.1 | 0.3501 | 0.3489 | −0.33 % | 8 |
| 0.25 | 0.7702 | 0.7645 | −0.73 % | 8 |
| 0.5 | 1.2836 | 1.3201 | +2.84 % | 16 |
| 1 | 1.9254 | 1.9204 | −0.26 % | 24 |
| 2 | 2.5672 | 2.6040 | +1.43 % | 34 |
| 5 | 3.2090 | 3.2567 | +1.49 % | 57 |
| 20 | 3.6674 | 3.7223 | +1.50 % | 73 |

A Monod fit to the measured rates returns μ_max +1.6 % and K_s +1.3 %.

- **Without divisions** (S = 0.1, 0.25) the rate is set entirely by the one-interval lag. Each interval multiplies biomass by λ = (1 + √(1 + 4μΔ))/2, from V_k = V_{k−1} + μΔ·V_{k−2}. That predicts 0.34890 and 0.76454·10⁻⁴/s, exactly what was measured: about μΔ (relative) below μ.
- **With divisions**, the inherited daughter rates push the rate 1.5 – 2.8 % *above* μ.

**C. Batch culture** (`figures/batch_culture.svg`). Biomass and substrate follow the continuous Monod ODE, started at t = 128 s, closely until the substrate runs out: half the substrate is gone at 4352 s against 4288 s. But the culture ends with **35.97 µm³ of biomass against X0 + Y·S0 = 34.19** (53 cells).

## Findings

1. **The Monod composite makes biomass the nutrient did not pay for: +5.6 % of the gain in a batch culture** (`data/C_mass_balance.csv`).

   | Term | Biomass (µm³) |
   |---|---|
   | gain | 31.78 |
   | paid by nutrient consumed (S0 − S) | 30.00 |
   | granted on a stale S and clamped away | 0.27 |
   | inherited rates, in the birth interval | 0.53 |
   | inherited rates, in the following interval | 0.98 |

   Two causes:
   - **Daughters inherit a rate in µm³/s.** `MonodKinetics` sets rate = μ·V for the mother. At division the daughter gets a copy and the mother keeps the full rate, so the lineage grows at about twice μV.
     - This lasts for the rest of the birth interval.
     - Because of the one-interval lag it also lasts for the whole next interval: Monod's next rates were computed before the daughter existed.
     - The size scales with Δ/T_gen, and in colonies that grow all the time it never stops accumulating.
   - **Stale S at exhaustion.** Monod caps uptake against S(k−1), which still contains the uptake the reservoir has not yet subtracted. So in the last interval before exhaustion it can grant more than is left, and the reservoir then clamps S to 0.

   Options considered:
   - (a) a *specific* rate mode;
   - (b) splitting the rate at division;
   - (c) letting `MonodKinetics` subtract its own pending uptake from S before capping.

   (b) alone would remove only the birth-interval term, so (a) was implemented (Finding 2).

2. **Option (a), specific rates: 3.1 % unpaid** (Part D, `data/D_mass_balance_specific.csv`, `figures/specific_rate.svg`).
   - **Engine:** `constant_growth` has a `specific` flag (spec key `specific: true`). With it, `rate` is μ in 1/s and each step adds dt·μ·m. `World.set_cell_specific_growth_rates` sets μ and turns the flag on. `set_cell_growth_rates` and `set_growth_rate` turn it off again.
   - **Process:** `SimbioticsProcess` has a new input, `cell_specific_growth_rates`. `MonodKinetics` has `growth_output: specific`.
   - Both inherited-rate terms disappear. Two terms remain:

   | Term | Absolute (C) | Specific (D) |
   |---|---|---|
   | gain | 31.78 | 30.96 |
   | paid by nutrient consumed | 30.00 | 30.00 |
   | granted on a stale S and clamped away | 0.27 | 0.27 |
   | inherited rates (birth + following interval) | 1.51 | 0 |
   | one-interval lag: μ charged on V(k−1), grown on V(k); stale μ of unseen daughters | 0 | 0.69 |
   | **unpaid, % of gain** | **5.6 %** | **3.1 %** |

   - **The lag term** is about μT (2.5 %) of the growth in each interval. Monod charges uptake for the volume it saw, but the cells grow from the volume they have one interval later.
   - It is a property of the one-interval coupling, not of the growth law. It would vanish if Monod charged from the volumes at the start of the interval in which its μ is applied, or with a shorter coupling interval.
   - Option (c) would remove the 0.27 clamp term, i.e. 0.9 % of the gain. That would leave about 2.2 %.
   - Per the instruction (run (a)+(c) only if (a) leaves more than 5 %), (c) was not implemented.
3. **A one-interval lag between processes.** Each process reads the others' outputs from the previous update, so rates act on volumes one interval old. Without divisions this lowers the growth rate by about μΔ (0.2 – 2.4 % here), and the culture starts growing only at 2Δ = 128 s. A shorter coupling interval reduces both.
4. **6/π is written as 1.90985932 (Java).** A sphere's volume, computed from its diameter, is therefore 1.5·10⁻⁹ larger than its mass. Copied from Java; harmless. The growth checks use mass.
5. **Division timing and split are as in Java:** the step after reaching 2·m_birth, with the mother keeping U[0.4, 0.6]. Asymmetric daughters therefore desynchronise over generations, as the population steps in C show.

## Conclusion

Growth and division do exactly what the code says, and the three-process Monod composite passes every quantity along exactly. At the population level it reproduces Monod kinetics to within 3 % in rate. But the composite does not conserve mass exactly.
- With absolute rates, 5.6 % of the batch biomass is unpaid: daughters inherit absolute rates, and Monod caps against stale S.
- With the new specific-rate mode (option a), daughters inherit μ and the error falls to 3.1 %.
- What remains is the one-interval coupling lag (2.2 %) and the stale-S clamp (0.9 %).

Use `growth_output: specific` for Monod-driven growth.
