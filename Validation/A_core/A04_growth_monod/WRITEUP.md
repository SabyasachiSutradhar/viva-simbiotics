# A04: Growth and division, alone and driven by Monod kinetics

**Verdict: PASS (65/65)** for everything the code specifies:
- `constant_growth` adds mass exactly;
- `mitosis` divides on the predicted step with the documented random split and conserves mass;
- in the Monod composite every hand-off (Monod rate, per-cell rate, uptake, reservoir, per-cell growth) is exact to 10⁻¹².

**One modelling problem is reported and needs your decision.** The Monod composite makes 5.6 % more biomass than the nutrient it consumes (Finding 1).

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

   **Options (not implemented; your call):**
   - (a) Give `constant_growth` a *specific* rate mode (mass·μ·dt per step) and have `MonodKinetics` send μ instead of μV. Daughters then inherit μ, which is correct, and growth within an interval becomes exponential. Uptake must then be V(e^{μΔ} − 1)/Y.
   - (b) Split the rate at division by the volume ratio for cells whose rate was set from outside (`set_cell_growth_rates`).
   - (c) In either case, let `MonodKinetics` subtract its own pending uptake from S before capping.
2. **A one-interval lag between processes.** Each process reads the others' outputs from the previous update, so rates act on volumes one interval old. Without divisions this lowers the growth rate by about μΔ (0.2 – 2.4 % here), and the culture starts growing only at 2Δ = 128 s. A shorter coupling interval reduces both.
3. **6/π is written as 1.90985932 (Java).** A sphere's volume, computed from its diameter, is therefore 1.5·10⁻⁹ larger than its mass. Copied from Java; harmless. The growth checks use mass.
4. **Division timing and split are as in Java:** the step after reaching 2·m_birth, with the mother keeping U[0.4, 0.6]. Asymmetric daughters therefore desynchronise over generations, as the population steps in C show.

## Conclusion

Growth and division do exactly what the code says, and the three-process Monod composite passes every quantity along exactly. At the population level it reproduces Monod kinetics to within 3 % in rate. But the composite does not conserve mass: daughters inherit growth rates in absolute units, and Monod caps against stale S, so 5.6 % of the batch biomass is unpaid. How to fix that is a modelling choice, listed under Finding 1.
