# A04: Growth and division, alone and driven by Monod kinetics

**Verdict: PASS in both modes.**
- **base** (Java rules, absolute growth rates): 66/66.
- **updated** (specific growth rates): 58/58.

What passes in both modes:
- `constant_growth` adds mass exactly;
- `mitosis` divides on the predicted step with the documented random split and conserves mass;
- in the Monod composite every hand-off (Monod rate, per-cell rate, uptake, reservoir, per-cell growth) is exact to 10⁻¹².

**Mass balance is reported for both modes.** In a batch culture the composite makes biomass that the nutrient did not pay for: **5.6 %** of the gain with base's absolute rates, **3.1 %** with updated's specific rates.

## Goal

1. Check growth and division on their own.
2. Check that the three library processes, coupled, pass every quantity along exactly:
   - `SimbioticsProcess` (cells);
   - `MonodKinetics` (μ = μ_max·S/(K_s + S) per cell);
   - `NutrientDiffusion` (on one voxel, a well-mixed reservoir).
3. Compare the population with the classical Monod batch solution, and measure the mass balance.

Do this in both model modes. This is the composite port of validation 04; v1's numbers are in `data/*_v1.csv`. Outputs are in `data/<mode>/` and `figures/<mode>/`.

## System

`code/composite.yaml`, three processes, each with a 64 s interval:
- spheres r = 0.5 µm, no contacts, TIME_STEP 0.25 s;
- μ_max = ln2/1800 s⁻¹ (30 min doubling), K_s = 1, Y = 1;
- one 1 µm³ voxel, so concentration = amount, in units of biomass volume.

The modes:
- **base:** friction only. Sphere mass πr³ (Java's integer 4/3). `MonodKinetics` hands out **absolute** rates, μ·V in µm³/s. Specific rates are refused in base.
- **updated:** overdamped dynamics (η = 10⁻³, T = 298.15 K; motion plays no role here). Mass = volume = (4/3)πr³. `MonodKinetics` `growth_output: specific` hands out **μ** to the `SimbioticsProcess` input `cell_specific_growth_rates`.

| Part | Set-up | Modes |
|---|---|---|
| A | Simbiotics alone. One cell at g = 2·10⁻⁴, 5·10⁻⁴, 10⁻³ µm³/s until it divides; 400 cells at g = 10⁻³ for the division split; 400 cells at g = 10⁻³ with deviation 0.5 for 25 s | both |
| B | buffered: the composite without the reservoir, S held at 0.1, 0.25, 0.5, 1, 2, 5, 20; 8 cells; 2 h | both (absolute in base, specific in updated) |
| C | batch, absolute rates: the full composite; S0 = 30; 8 cells; 6 h | base |
| D | batch, specific rates: as C with `growth_output: specific` | updated |

## Prediction

**`constant_growth`.** m ← m + g·dt each step. With a deviation d, the increment is uniform on [g(1 − d), g(1 + d)]·dt. In specific mode, m ← m + dt·μ·m.

**`mitosis`.** The readiness test compares the cell's *volume* with twice its birth volume V_b, and sees the state before the step's growth.
- updated: mass = volume, m_b = V_b. The cell divides at step ⌈m_b/(g·dt)⌉ + 1.
- **base, re-derived:** the cell is born with mass m_b = πr³ = 0.3927 but volume V_b = 0.5236. On its first growth step the engine recomputes the diameter from mass/density with density 1, so from then on volume = mass. Mitosis still compares against 2·V_b. So the first division comes when the *mass* reaches 2·V_b = (8/3)·m_b, at step ⌈(2V_b − m_b)/(g·dt)⌉ + 1.
- In both modes the mother keeps a fraction U[0.4, 0.6], mass is conserved, and after growth m/V = 1 (to Java's 6/π rounding, 1.5·10⁻⁹).

**The composite chain.** process-bigraph runs the three processes on the same state, so each reads what the others wrote one interval earlier. For interval k:
- μᵢ(k) = μ_max·S(k−1)/(K_s + S(k−1)), scaled down if the voxel's demand exceeds 0.9·S;
- S(k) = max(S(k−1) − uptake(k−1), 0).

**Absolute rates (base, B and C).**
- rateᵢ(k) = μᵢ(k)·Vᵢ(k−1); uptake(k) = Σ rateᵢ·64 s/Y.
- A non-dividing cell's mass grows by rateᵢ(k−1)·64 s.
- A daughter inherits a copy of its mother's rate (µm³/s), so in its birth interval the pair adds between 0 and rate·64 s more biomass than Monod asked for.

**Specific rates (updated, B and D).**
- Over an interval a lineage grows by (1 + μ·dt)²⁵⁶, through divisions too: daughters inherit μ, and division conserves mass.
- Monod charges the compounded growth, uptake = Σ Vᵢ(e^{μT} − 1)/Y. Its cap scales e^{μT} − 1, so the capped μ is ln(1 + s·(e^{μT} − 1))/T.
- A cell born in the interval before Monod's record keeps the μ it inherited, which is one interval older.

## Results

**Part A** (both modes):

| Check | base | updated |
|---|---|---|
| mass linear, m0 + g·t | max error 1.6·10⁻¹³ | max error 1.6·10⁻¹³ |
| division step, g = 2·10⁻⁴ / 5·10⁻⁴ / 10⁻³ | 13091 / 5237 / 2619 = predicted (3272.75 / 1309.25 / 654.75 s) | 10473 / 4190 / 2096 = predicted (2618.25 / 1047.5 / 524 s) |
| mass conserved at division | to 10⁻¹² | to 10⁻¹² |
| m/V after growth | 1 + 1.5·10⁻⁹ | 1 + 1.5·10⁻⁹ |
| mother's share, 400 divisions | 0.401 – 0.600, mean 0.504, KS p = 0.45 | 0.401 – 0.599, mean 0.493, KS p = 0.044 |
| deviation 0.5: mean gain; spread | +2.0 s.e.; 0.97 × predicted | +2.0 s.e.; 0.97 × predicted |

**Parts B, C, D, exactness.** In every interval and for every cell:
- **base (B, C):** Monod μ, rate = μV, uptake and reservoir exact (≤ 1.1·10⁻¹⁴). Non-dividing growth exact (≤ 2.8·10⁻¹⁴). The cells that broke that rule were exactly the dividing mothers. Every birth-interval excess was within [0, rate·64 s].
- **updated (B, D):** lineage growth Σ m(1 + μ·dt)²⁵⁶ exact (≤ 2.9·10⁻¹⁴, through 67 divisions at S = 20). μ = capped Monod(S) exact (0 error). Uptake exact (4.5·10⁻¹⁶). Reservoir exact (1.1·10⁻¹⁴). In D, 42 cell-intervals ran on an inherited, one-interval-older μ (up to 31 % off, at exhaustion).

**B. Buffered substrate.** Biomass growth rate over the second hour, against μ(S):

| S | μ(S) (10⁻⁴/s) | base, absolute | updated, specific |
|---|---|---|---|
| 0.1 | 0.3501 | −0.33 % | −0.00 % |
| 0.25 | 0.7702 | −0.73 % | −0.00 % |
| 0.5 | 1.2836 | −1.21 % | −0.00 % |
| 1 | 1.9254 | +2.28 % | −0.00 % |
| 2 | 2.5672 | +1.11 % | −0.00 % |
| 5 | 3.2090 | +0.76 % | −0.00 % |
| 20 | 3.6674 | +1.50 % | −0.00 % |

A Monod fit to the measured rates returns μ_max +1.45 % and K_s +1.40 % in base, and both exact in updated.
- In base, without divisions (low S), the one-interval lag lowers the rate by about μΔ. With divisions, the daughters' inherited absolute rates push it above μ.
- In updated, with S fixed, every cell grows at the same μ in every interval, and daughters inherit μ. The lag then has no effect, and the population grows at exactly μ.

**C (base) and D (updated). Batch culture, S0 = 30** (`figures/<mode>/batch_culture.svg`):

| | base, absolute (C) | updated, specific (D) |
|---|---|---|
| X0 (8 cells) | 3.14 (mass πr³) | 4.19 |
| final X against X0 + Y·S0 | 34.92 against 33.14 | 35.15 against 34.19 |
| cells at 6 h | 50 | 50 |
| half the substrate gone: composite / ODE | 4928 / 4928 s | 4352 / 4224 s |
| biomass gain | 31.77 | 30.96 |
| paid by nutrient consumed | 30.00 | 30.00 |
| granted on a stale S, clamped away | 0.27 | 0.27 |
| inherited absolute rates (birth + next interval) | 0.59 + 0.91 | 0 |
| one-interval lag (μ charged on V(k−1), grown on V(k)) | 0 | 0.69 |
| **unpaid, % of the gain** | **5.6 %** | **3.1 %** |

The nutrient never went negative in either mode.

Data (per mode): `data/<mode>/A_constant_rate.csv`, `A_split_fractions.csv`, `B_buffered.csv`, `checks.csv`; base also `C_batch.csv`, `C_mass_balance.csv`; updated also `D_batch_specific.csv`, `D_mass_balance_specific.csv`.

## Findings

1. **Base: the first division comes at 8/3 of the birth mass.** Java's integer 4/3 gives a newborn sphere mass πr³ but volume (4/3)πr³. The first growth step sets volume = mass, while mitosis still compares against twice the birth volume. A base cell therefore divides 25 % later than a volume-consistent cell (654.75 s against 524 s at g = 10⁻³). Its daughters are born with volume = mass and behave normally. This is Java's behaviour, and the prediction now includes it.
2. **The Monod composite makes biomass the nutrient did not pay for.** Two causes are common to both modes:
   - **Stale S at exhaustion.** Monod caps uptake against S(k−1), which still contains uptake the reservoir has not yet subtracted. In the last interval it can grant more than is left, and the reservoir then clamps S to 0 (0.27 µm³ in both modes).
   - **The one-interval coupling lag.** Each process reads the others' outputs from the previous update.

   With absolute rates (base) daughters also inherit an absolute rate, so a dividing lineage grows at about twice μV for up to two intervals: 5.6 % unpaid. Specific rates (updated) remove that term, and 3.1 % remains: μ is charged on V(k−1) but grows V(k) (0.69), plus the stale-S clamp (0.27). A shorter coupling interval, or letting Monod subtract its pending uptake before capping, would reduce both.
3. **6/π is written as 1.90985932 (Java),** so a sphere's volume is 1.5·10⁻⁹ larger than its mass. Harmless; the growth checks use mass.

## Conclusion

Growth and division do exactly what the code says in both modes. The base prediction had to include Java's mass rule, which delays the first division to 8/3 of the birth mass. The three-process Monod composite passes every quantity along exactly with absolute rates (base) and with specific rates (updated).

At the population level, specific rates reproduce Monod's μ exactly in buffered culture, and absolute rates are within 2.3 %. Neither conserves mass exactly in a batch culture: 5.6 % of the biomass is unpaid with absolute rates, and 3.1 % with specific rates. Use specific rates (updated mode) for Monod-driven growth.
