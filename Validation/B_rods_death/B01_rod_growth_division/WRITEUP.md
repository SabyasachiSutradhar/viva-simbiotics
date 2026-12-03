# B01: Rod (bacillus) growth and division, and site-bond hand-over

**Verdict: PASS (12/12)** for everything the code specifies:
- mass grows exactly by g·dt per step, and the spine length follows the mass;
- the rod divides on the predicted step;
- the daughters are placed exactly where `divide_rod` puts them;
- a colony doubles synchronously for five generations;
- site bonds survive divisions under real growth.

**One modelling issue is reported (Finding 1): rod division destroys biomass.** Both daughters are reset to the birth mass, so π r³ (7.7 % of the dividing rod) disappears at every division. Java does the same.

## Goal

Check rod growth and division as implemented in `agent.rs` (`Rod`) and `morphology.rs` (`divide_rod`), which copy Java's `CapsularBody`:
- the length-from-mass law;
- when a rod divides;
- where the daughters go, and with what mass;
- what this does to a growing colony;
- that `site_adhesion` bonds are handed over correctly when bonded rods divide under real growth (F13 tested the hand-over on a constructed rod).

## System

`code/composite.yaml`:
- rods with birth length L_b = 2 µm, radius r = 0.4 µm, density 1;
- `constant_growth` g = 0.002 µm³/s and `mitosis`;
- friction c = 10, `collisions_complete` (k = 100), `interactions` (spine bonds);
- TIME_STEP 1/64 s (binary-exact, so the composite clock never skips a step);
- nodes held in z = 0.

| Part | Set-up |
|---|---|
| A | one rod from birth to its first division, every step |
| B | a rod 200 steps before division, divided by `World.divide_cell(id, 0.3)` (the call `SimbioticsProcess` makes for its `divide_cells` input); positions read at once |
| C | one rod, 3600 s (5 generations), every 1 s |
| D | two parallel rods with a 0.1 µm surface gap, both growing; `site_adhesion` (3 sites, 4 slots, range 0.5, rate 5, strength 20, k0 = 0), eps_level 0.7; two generations, every step |

## Prediction

**Volume and length.**
- Volume V = π r²(r + L). Java writes (4/3)·r, but `4/3` is integer division (= 1).
- `set_mass` gives L = m/(ρπr²) − r, so L grows linearly at g/(ρπr²).

**When a rod divides.**
- A rod is ready when L ≥ 2L_b + 2r, i.e. m ≥ m_thr = ρπr²(3r + 2L_b) = 2.6138.
- Growth and division are both effects of the same step. Readiness is tested on the mass at the start of the step.
- So a rod born at m_b = ρπr²(r + L_b) = 1.2064 divides at step C: the first n with m_b + (n − 1)·g·dt ≥ m_thr, summed step by step. Here C = 45 039 (703.7 s).
- Every later generation divides exactly C steps after the previous one, so N = 2^k at step kC.

**Where the daughters go.** Let u = unit(p₁ − p₀), and centre c = p₁ − (L/2)·u, with L the rest (mass) length, not the node distance.
- Mother: c + r·u and c + (L_b + r)·u + jitter, each jitter component U[−0.01, 0.01].
- Daughter: c − r·u and c − (L_b + r)·u.
- Both get length L_b and mass m_b, whatever the ratio.

**Site bonds.** Each bond of the dividing rod moves to the nearest site of the two new rods. It is dropped only if that site is full or already bonded to the same partner.

## Results

| Part | Check | Result |
|---|---|---|
| A | m(n) = m₀ + Σ g·dt | exact (difference 0.0) |
| A | division step | 45 039 = C; mass at the start of that step 2.613809 ≥ m_thr = 2.613805 |
| A | spine length | the node distance follows L(m) with a lag below 4·10⁻⁴ µm (the spine spring, k = 50) |
| B | node positions | error 0.0 for the mother's inner node and both daughter nodes; mother's outer-end jitter (−0.0003, +0.0077, −0.0005) |
| B | masses | both 1.206372 = m_b with ratio 0.3; the mother had 2.607590 |
| B | inner ends | 0.800000000000 = 2r apart (the caps touch) |
| C | doublings | 5 (expected 5), all synchronous, N = 32 at 3600 s |
| C | total mass | = N·m(t) to 9·10⁻¹³; all cells have identical mass |
| C | monolayer | \|z\| = 0 |
| D | at each division step | no bond dropped or broken (ended counter unchanged at steps 45 039 and 90 078) |
| D | after each division | every cell bonded (at least 1, then 2 bonds per cell); 3 bonds, then 13 |
| D | bookkeeping | live bonds = formed − ended at every step (24 formed, 1 ended: a bond stretched past the 0.5 µm range as the rods grew and was broken, between divisions) |

Figure `figures/rod_growth_division.svg`:
- (a) length against L(m), up to the division;
- (b) the division geometry;
- (c) the colony: cells, total mass, and the mass it would have without the division loss;
- (d) the site bonds after two generations.

Data:
- `data/A_growth.csv`, `B_division_geometry.csv`, `C_colony.csv`, `D_site_bonds.csv`, `D_division_events.csv`;
- `checks.csv`: every check and its verdict.

## Findings

1. **Rod division destroys biomass (copied from Java).** Both daughters get the birth mass ρπr²(r + L_b), but the mother had at least m_thr = ρπr²(3r + 2L_b) (plus that step's growth). So at least ρπr³ is lost at every division: 0.2011 µm³ here, **7.7 % of the dividing rod**.
   - In the colony, after 5 generations the total mass is **12.5 % below** m_b + g∫N dt, the mass the colony would have without the loss.
   - Population growth is set by the cycle time (m_thr − m_b)/g, not by the mass, so colony *counts* are unaffected.
   - Biomass-based observables (yield, uptake balance, density) are biased.
   - A fix, if wanted, is to give each daughter half the mother's mass and let `set_mass` set the length (L = m/2/(ρπr²) − r = L_b + r/2 + overshoot). That changes Java behaviour and the birth length of every generation, so it is left as a decision.
2. **The division ratio is ignored for rods.** `divide_cell(id, 0.3)` gives two equal rods, as does `mitosis` (Java `CapsularBody.divide(ratio)` ignores it too). Asymmetric rod division needs new code.
3. **Constant absolute growth makes rod colonies perfectly synchronous.** Every rod is born at exactly m_b and grows at the same rate, so all divide on the same step. Real colonies desynchronise through rate noise (`deviation`) or through rates set from outside (e.g. Monod).
4. **The division centre comes from the rest length, not the node positions.** c = p₁ − (L/2)·u uses the mass length L. When the spine is compressed or stretched (here by up to 4·10⁻⁴ µm), the daughters are placed around a point slightly off the geometric middle (1.7·10⁻⁴ µm in B). This is Java's `getMassLocation`.
5. **Dividing early stretches the span.** A rod divided before L reaches 2L_b + 2r (B, 200 steps early) still lays out two birth-length rods end to end: span 4.804 against the 4.787 it had. F13 noted the extreme case, a rod divided at birth length doubling its span.

## Conclusion

Rods grow, divide and hand over their site bonds exactly as the code says.
- The growth law and the division step are exact.
- Daughter placement is exact to the bit.
- Colony growth is synchronous and deterministic.
- No site bond is lost at division.

The one consequential property is the biomass lost at each division (Finding 1), inherited from Java. It does not affect population counts, but any study that tracks rod biomass should know it, or change the division rule.
