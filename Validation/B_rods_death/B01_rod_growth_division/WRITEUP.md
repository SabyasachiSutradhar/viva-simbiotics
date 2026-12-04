# B01: Rod (bacillus) growth and division, and site-bond hand-over

**Verdict: PASS (16/16)** for everything the code specifies:
- mass grows exactly by g·dt per step, and the spine length follows the mass;
- the rod divides on the predicted step;
- the daughters get exactly half the mass and sit exactly where `divide_rod` puts them;
- a colony doubles synchronously for five generations **and conserves mass exactly**;
- site bonds survive divisions under real growth.

**Engine change (Finding 1).** Java's `CapsularBody.divide` resets both daughters to the birth mass. That destroys ρπr³ (7.7 % of the dividing rod) at every division, and the first version of this validation reported it.
- Each daughter now gets **half the mother's mass**, and its length follows from that mass.
- Java's rule is still available with the constant `PORT_ROD_DIVISION_JAVA = 1`. Part C runs both rules side by side.

## Goal

Check rod growth and division as implemented in `agent.rs` (`Rod`) and `morphology.rs` (`divide_rod`), which copy Java's `CapsularBody`:
- the length-from-mass law;
- when a rod divides;
- where the daughters go, and with what mass (port rule: each half the mother's);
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
| C | one rod, 3600 s (5 generations), every 1 s; once with the port rule, once with `PORT_ROD_DIVISION_JAVA = 1` |
| D | two parallel rods with a 0.1 µm surface gap, both growing; `site_adhesion` (3 sites, 4 slots, range 0.5, rate 5, strength 20, k0 = 0), eps_level 0.7; two generations, every step |

## Prediction

**Volume and length.**
- Volume V = π r²(r + L). Java writes (4/3)·r, but `4/3` is integer division (= 1).
- `set_mass` gives L = m/(ρπr²) − r, so L grows linearly at g/(ρπr²).

**When a rod divides.**
- A rod is ready when L ≥ 2L_b + 2r, i.e. m ≥ m_thr = ρπr²(3r + 2L_b) = 2.6138.
- Growth and division are both effects of the same step. Readiness is tested on the mass at the start of the step.
- So a rod born at m_b = ρπr²(r + L_b) = 1.2064 divides at step C₁: the first n with m_b + (n − 1)·g·dt ≥ m_thr, summed step by step. Here C₁ = 45 039 (703.7 s).

**Daughter mass (port rule).**
- Each daughter gets m_div/2, where m_div is the mother's mass after that step's growth. Halving is exact in floating point.
- `set_mass` then gives L_d = m_div/(2ρπr²) − r = L/2 − r/2. At the threshold that is L_b + r/2 = 2.2 µm, not L_b.
- Later generations therefore start from m_div/2 ≈ m_thr/2 = 1.3069, not from m_b, and their cycle is shorter: (m_thr/2)/g ≈ 653.5 s ≈ 41 822 steps.
- Every cell of the colony is identical, so the whole sequence of divisions is predicted by iterating the per-step rule (grow, then halve if ready) on one scalar mass.
- Mass is conserved: total = m₀ + g·dt·Σₖ Nₖ.

**Java rule (`PORT_ROD_DIVISION_JAVA = 1`).** Both daughters are reset to L_b and m_b. Every cycle is C₁ steps, and m_div − 2m_b ≥ ρπr³ is lost at every division.

**Where the daughters go.** Let u = unit(p₁ − p₀), and centre c = p₁ − (L/2)·u, with L the rest (mass) length, not the node distance.
- Mother: c + r·u and c + (L_d + r)·u + jitter, each jitter component U[−0.01, 0.01].
- Daughter: c − r·u and c − (L_d + r)·u.
- Both halves are equal, whatever the ratio.
- Each daughter is L_d + 2r long, so the pair spans 2L_d + 4r = L + 3r. The mother spanned L + 2r, so the pair is longer by r.

**Site bonds.** Each bond of the dividing rod moves to the nearest site of the two new rods. It is dropped only if that site is full or already bonded to the same partner.

## Results

| Part | Check | Result |
|---|---|---|
| A | m(n) = m₀ + Σ g·dt | exact (difference 0.0) |
| A | division step | 45 039 = C₁; mass at the start of that step 2.613809 ≥ m_thr = 2.613805 |
| A | daughters | each 1.306920164 = m_div/2 exactly; L_d = 2.200 µm; sum = m_div (difference 0) |
| A | spine length | the node distance follows L(m) with a lag below 4·10⁻⁴ µm (the spine spring, k = 50) |
| B | node positions | error 0.0 for the mother's inner node and both daughter nodes; mother's outer-end jitter (−0.0003, +0.0077, −0.0005) |
| B | masses | both 1.303795 = m/2 with ratio 0.3; the mother had 2.607590 |
| B | inner ends | 0.800000000000 = 2r apart (the caps touch) |
| B | outer span | 4.787 → 5.192 µm: grows by r (0.4), as predicted |
| C | divisions, port rule | 5 doublings at steps 45 039, 86 861, 128 683, 170 504, 212 326. Cycles 45 039, then 41 822 / 41 822 / 41 821 / 41 822, all as the scalar prediction. N = 32; every cell's mass exactly as predicted |
| C | mass, port rule | total = m₀ + g·dt·ΣN exactly (relative deviation 0.0): 59.8957 µm³ at 3600 s |
| C | divisions, Java rule | every cycle 45 039 steps; total mass 43.81 against 50.04 without loss, **12.5 % low** |
| C | monolayer | \|z\| = 0 |
| D | at each division step | no bond dropped or broken (ended counter unchanged) |
| D | after each division | every cell bonded (at least 1, then 2 bonds per cell); 3 bonds, then 11 |
| D | bookkeeping | live bonds = formed − ended at every step (23 formed, 0 ended); largest surface gap of a bond 0.35 µm (range 0.5) |

Figure `figures/rod_growth_division.svg`:
- (a) length against L(m), up to the division;
- (b) the division geometry: each daughter is half the mass, and the pair is r longer than the mother;
- (c) the colony under both rules: cells, total mass, and the no-loss mass m₀ + g·dt·ΣN. The port rule lies on the no-loss curve; Java's falls below it;
- (d) the site bonds after two generations.

Data:
- `data/A_growth.csv`, `B_division_geometry.csv`, `C_colony.csv`, `C_colony_java.csv`, `D_site_bonds.csv`, `D_division_events.csv`;
- `checks.csv`: every check and its verdict.

## Findings

1. **Rod division now conserves mass (engine change).**
   - Java's `CapsularBody.divide` gives both daughters the birth mass ρπr²(r + L_b). The mother had at least m_thr = ρπr²(3r + 2L_b), so at least ρπr³ was lost per division: 0.2011 µm³ here, 7.7 % of the dividing rod.
   - After 5 generations a colony had 12.5 % less mass than the growth put in. Part C still shows this with `PORT_ROD_DIVISION_JAVA = 1`.
   - `divide_rod` now gives each daughter half the mother's mass, and `set_mass` sets its length.
   - Consequences:
     - Daughters are born at L_b + r/2 + (overshoot)/2, not L_b.
     - After the first generation the cycle is (m_thr/2)/g, 7 % shorter than Java's (m_thr − m_b)/g. Colony counts therefore grow faster than under Java.
     - The division threshold 2L_b + 2r is unchanged, because birth_length stays the species'.
   - If half the mass would give a length ≤ 0 (a rod divided far too early), the division is refused.
   - Rust tests: `rod_grows_and_divides_along_its_axis_conserving_mass` and `rod_division_java_mode_resets_to_birth_length`.
2. **Two daughters are r longer than their mother.** The volume law πr²(r + L) counts one r of length for the caps. Two rods have four caps, so splitting the mass leaves the pair 2L_d + 4r = L + 3r long against the mother's L + 2r.
   - `divide_rod` lays the daughters end to end from the old centre, inner caps touching. The outer ends therefore move out by r/2 each, and collisions absorb it.
   - The true capsule volume πr²(L + 4r/3) would reduce this but not remove it. Java has the same law (its 4/3 is integer division).
3. **The division ratio is ignored for rods.** `divide_cell(id, 0.3)` gives two equal rods, as does `mitosis` (Java `CapsularBody.divide(ratio)` ignores it too). Asymmetric rod division needs new code.
4. **Constant absolute growth makes rod colonies perfectly synchronous.** Every rod is born with exactly the same mass and grows at the same rate, so all divide on the same step. Real colonies desynchronise through rate noise (`deviation`) or through rates set from outside (e.g. Monod).
5. **The division centre comes from the rest length, not the node positions.** c = p₁ − (L/2)·u uses the mass length L. When the spine is compressed or stretched (here by up to 4·10⁻⁴ µm), the daughters are placed around a point slightly off the geometric middle (1.7·10⁻⁴ µm in B). This is Java's `getMassLocation`.

## Conclusion

Rods grow, divide and hand over their site bonds exactly as the code says.
- The growth law and the division step are exact.
- Each daughter gets exactly half the mother's mass and is placed exactly as predicted.
- Colony growth is synchronous, deterministic and, with the new division rule, conserves mass to the last bit.
- No site bond is lost at division.

Java's mass-losing rule remains available as `PORT_ROD_DIVISION_JAVA = 1`, for reproducing Java runs. With it the colony is 12.5 % light after five generations.
