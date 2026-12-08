# B01: Rod (bacillus) growth and division, and site-bond hand-over

**Verdict: PASS in both modes.**
- **base (11 of 11 checks), Java's division rule:** mass grows exactly by g·dt per step; the rod divides on the predicted step; both daughters are reset to the birth mass and length and sit exactly where `divide_rod` puts them; a colony doubles every C₁ steps and loses 12.5 % of the grown mass over five generations, exactly as predicted.
- **updated (14 of 14 checks), half-mass division and the true capsule volume:** the same growth law and division step; each daughter gets exactly half the mother's mass; a colony **conserves mass exactly**; site bonds are handed over at every division under real growth.

**Modes.**
- **base** sets `PORT_ROD_DIVISION_JAVA = 1` (Java's `CapsularBody.divide`). `site_adhesion` is a port extension and base refuses it, so part D does not run.
- **updated** uses half-mass division and runs part D. Rods move overdamped: no friction force, no mass in the motion.
- **Rod volume.** base keeps Java's πr²(L + r); updated uses the true capsule πr²(L + 4r/3) (engine change of 2026-12-07; see Finding 2). The predictions below use V = πr²(L + c·r) with c = 1 (base) or 4/3 (updated).
- No check reads a velocity or a Newtonian trajectory. Growth, the division step, masses and the placement (read on the division step, before any motion) follow the same rules in both modes; only the division rule and the cap factor c differ. So no Newtonian check needed replacing.

Outputs are in `data/<mode>/` and `figures/<mode>/`.

## Goal

Check rod growth and division as implemented in `agent.rs` (`Rod`) and `morphology.rs` (`divide_rod`), which copy Java's `CapsularBody`:
- the length-from-mass law;
- when a rod divides;
- where the daughters go, and with what mass (base: Java's reset; updated: half the mother's each);
- what this does to a growing colony;
- (updated) that `site_adhesion` bonds are handed over correctly when bonded rods divide under real growth (F13 tested the hand-over on a constructed rod).

## System

`code/composite.yaml`:
- rods with birth length L_b = 2 µm, radius r = 0.4 µm, density 1;
- `constant_growth` g = 0.002 µm³/s and `mitosis`;
- `collisions_complete` (k = 100), `interactions` (spine bonds, INTERNAL_SPRING_CONSTANT 50);
- TIME_STEP 1/64 s (binary-exact, so the composite clock never skips a step);
- nodes held in z = 0.

**base:** friction c = 10 (Newtonian update).
**updated:** `dynamics` with viscosity 1 pN·s/µm² and temperature 298.15 K (thermal motion on). Stability: the smallest drag is a birth rod's end node, g_∥ = 6.69, and the stiffest spring is 100, so dt = 0.0156 is below 0.067.

| Part | Set-up |
|---|---|
| A | one rod from birth to its first division, every step |
| B | a rod 200 steps before division, divided by `World.divide_cell(id, 0.3)` (the call `SimbioticsProcess` makes for its `divide_cells` input); positions read at once |
| C | one rod, 3600 s (5 generations), every 1 s, with the mode's division rule |
| D (updated) | two parallel rods with a 0.1 µm surface gap, both growing; `site_adhesion` (3 sites, 4 slots, range 0.5, rate 5, strength 20, k0 = 0), eps_level 0.7; two generations, every step |

## Prediction

**Volume and length.**
- Volume V = πr²(L + c·r): a cylinder plus two hemispherical caps.
  - updated: c = 4/3, the true capsule.
  - base: c = 1. Java writes (4/3)·r, but `4/3` is integer division (= 1).
- `set_mass` gives L = m/(ρπr²) − c·r, so L grows linearly at g/(ρπr²) in both modes.

**When a rod divides.**
- A rod is ready when L ≥ 2L_b + 2r, i.e. m ≥ m_thr = ρπr²(2L_b + 2r + c·r): 2.6138 (base), 2.6808 (updated).
- Growth and division are both effects of the same step. Readiness is tested on the mass at the start of the step.
- So a rod born at m_b = ρπr²(L_b + c·r) (1.2064 base, 1.2734 updated) divides at step C₁: the first n with m_b + (n − 1)·g·dt ≥ m_thr, summed step by step. m_thr − m_b = ρπr²(L_b + 2r) does not depend on c, so C₁ = 45 039 (703.7 s) in both modes.

**Daughter mass, base (Java rule).** Both daughters are reset to L_b and m_b. Every cycle is C₁ steps, and m_div − 2m_b ≥ ρπr³ is lost at every division (0.2011 µm³ here).

**Daughter mass, updated (half-mass rule).**
- Each daughter gets m_div/2, where m_div is the mother's mass after that step's growth. Halving is exact in floating point.
- `set_mass` then gives L_d = m_div/(2ρπr²) − (4/3)r = L/2 − (2/3)r. At the threshold that is L_b + r/3 = 2.133 µm, not L_b.
- Later generations therefore start from m_div/2 ≈ m_thr/2 = 1.3404, not from m_b, and their cycle is shorter: (m_thr/2)/g ≈ 670.2 s ≈ 42 894 steps.
- Mass is conserved: total = m₀ + g·dt·Σₖ Nₖ.

In both modes every cell of the colony is identical, so the whole sequence of divisions is predicted by iterating the per-step rule (grow, then divide if ready) on one scalar mass.

**Where the daughters go.** Let u = unit(p₁ − p₀), and centre c = p₁ − (L/2)·u, with L the rest (mass) length, not the node distance.
- Mother: c + r·u and c + (L_d + r)·u + jitter, each jitter component U[−0.01, 0.01].
- Daughter: c − r·u and c − (L_d + r)·u.
- Both halves are equal, whatever the ratio.
- updated: each daughter is L_d + 2r long, so the pair spans 2L_d + 4r = L + (8/3)r. The mother spanned L + 2r, so the pair is longer by (2/3)r = 0.267 µm. (With Java's c = 1 it would be r.)
- base: L_d = L_b, so the outer span is 2L_b + 2r = 4.8 µm (plus jitter), whatever the mother's length.

**Site bonds (updated).** Each bond of the dividing rod moves to the nearest site of the two new rods. It is dropped only if that site is full or already bonded to the same partner.

## Results (base)

| Part | Check | Result |
|---|---|---|
| A | m(n) = m₀ + Σ g·dt | exact (difference 0.0) |
| A | division step | 45 039 = C₁; mass at the start of that step 2.613809 ≥ m_thr = 2.613805 |
| A | daughters | each 1.206371579 = m_b, L = 2.000 = L_b; 0.201097 µm³ lost |
| B | node positions | error 0.0 for the mother's inner node and both daughter nodes; outer-end jitter (−0.0003, +0.0077, −0.0005) |
| B | masses | both 1.206372 = m_b with ratio 0.3; the mother had 2.607590 |
| B | inner ends | 0.800000000000 = 2r apart |
| B | outer span | 4.7873 → 4.8044 µm (predicted 4.8 + jitter) |
| C | divisions | 5 doublings at steps 45 039, 90 078, 135 117, 180 156, 225 195: every cycle C₁. N = 32; every cell's mass exactly as predicted |
| C | mass | total 43.81 against 50.04 without loss: **12.5 % low**, exactly N·m_cell as predicted |
| C | monolayer | \|z\| = 0 |

## Results (updated)

| Part | Check | Result |
|---|---|---|
| A | m(n) = m₀ + Σ g·dt | exact (difference 0.0) |
| A | division step | 45 039 = C₁; mass at the start of that step 2.680830 ≥ m_thr = 2.680826 |
| A | daughters | each 1.340430486 = m_div/2 exactly; L_d = 2.133 µm; nothing lost |
| B | node positions | error 0.0; same jitter as base (same seed) |
| B | masses | both 1.337305 = m/2 with ratio 0.3; the mother had 2.674611 |
| B | inner ends | 0.800000000000 = 2r apart |
| B | outer span | 4.8042 → 5.0568 µm: grows by 0.253 against (2/3)r = 0.267 (the old span is the thermally stretched node distance, 0.017 above the rest length; tolerance 0.02) |
| C | divisions | 5 doublings at steps 45 039, 87 933, 130 827, 173 721, 216 615. Cycles 45 039, then 42 894 four times. N = 32; every cell's mass exactly as predicted |
| C | mass | total = m₀ + g·dt·ΣN exactly (relative deviation 0.0): 56.6790 µm³ at 3600 s |
| C | monolayer | \|z\| = 0 |
| D | at each division step | no bond dropped or broken (ended counter unchanged) |
| D | after each division | every cell bonded (at least 2 bonds per cell); 4 bonds, then 10 |
| D | bookkeeping | live bonds = formed − ended at every step (23 formed, 0 ended); largest surface gap of a bond 0.400 µm (range 0.5) |

Before division the node distance follows L(m) closely in both modes (the spine spring, k = 50); in base the mother's node distance was 4.7873 µm 200 steps before division, in updated 4.8042 µm (rest length 4.7876). In updated the spine fluctuates thermally about its rest length with a standard deviation √(kT/k) = √(4.1·10⁻³/50) ≈ 0.009 µm, so a 0.017 µm offset at one instant is ordinary noise. It does not enter any check: the division centre uses the rest length, which is exact.

Figures `figures/<mode>/rod_growth_division.svg`:
- (a) length against L(m), up to the division;
- (b) the division geometry;
- (c) the colony: cells, total mass, the predicted N·m_cell and the no-loss mass m₀ + g·dt·ΣN. In updated the total lies on the no-loss curve; in base it falls below it;
- (d) updated: the site bonds after two generations; base: a note.

Data: `data/<mode>/A_growth.csv`, `B_division_geometry.csv`, `C_colony.csv`, `checks.csv`; updated also `D_site_bonds.csv`, `D_division_events.csv`.

## Findings

1. **Rod division conserves mass in updated mode (engine change); base keeps Java's loss.**
   - Java's `CapsularBody.divide` gives both daughters the birth mass ρπr²(r + L_b). The mother had at least m_thr = ρπr²(3r + 2L_b), so at least ρπr³ was lost per division: 0.2011 µm³ here, 7.7 % of the dividing rod.
   - After 5 generations a colony had 12.5 % less mass than the growth put in. Base mode keeps this rule (it sets `PORT_ROD_DIVISION_JAVA = 1`), and part C in base shows it.
   - `divide_rod` now gives each daughter half the mother's mass, and `set_mass` sets its length.
   - Consequences:
     - Daughters are born at L_b + r/3 + (overshoot)/2 (capsule volume), not L_b.
     - After the first generation the cycle is (m_thr/2)/g, 5 % shorter than (m_thr − m_b)/g. Colony counts therefore grow faster than under Java.
     - The division threshold 2L_b + 2r is unchanged, because birth_length stays the species'.
   - If half the mass would give a length ≤ 0 (a rod divided far too early), the division is refused.
   - Rust tests: `rod_grows_and_divides_along_its_axis_conserving_mass` and `rod_division_java_mode_resets_to_birth_length`.
2. **Rod volume: the true capsule in updated (engine change), Java's in base.**
   - Java's volume law πr²(L + r) undercounts the caps (its `(4/3)` is integer division): 5 % low for a birth rod here (1.2064 against 1.2734 µm³), and the length it gives for a mass is (1/3)r = 0.13 µm too long.
   - Updated now uses πr²(L + 4r/3) for the mass, the length from mass, division, the drag and the buoyant weight, so all agree. Base keeps Java's law (`PORT_SPHERE_MASS_PREFACTOR` = 1 sets the cap factor for spheres and rods alike); updated refuses any other value.
   - The division step C₁ is the same in both modes (m_thr − m_b does not depend on c); the masses, the daughter length and later cycles change.
   - **Two daughters are still longer than their mother.** Two rods have four caps against the mother's two, but the volume law counts only c·r of length per pair of caps. Splitting the mass therefore leaves the pair 2L_d + 4r = L + (4 − c)r long against L + 2r: (2/3)r longer in updated, r in base. `divide_rod` lays the daughters end to end from the old centre, inner caps touching; the outer ends move out and collisions absorb it.
3. **The division ratio is ignored for rods.** `divide_cell(id, 0.3)` gives two equal rods, as does `mitosis` (Java `CapsularBody.divide(ratio)` ignores it too). Asymmetric rod division needs new code.
4. **Constant absolute growth makes rod colonies perfectly synchronous.** Every rod is born with exactly the same mass and grows at the same rate, so all divide on the same step. Real colonies desynchronise through rate noise (`deviation`) or through rates set from outside (e.g. Monod).
5. **The division centre comes from the rest length, not the node positions.** c = p₁ − (L/2)·u uses the mass length L. When the spine is compressed or stretched, the daughters are placed around a point slightly off the geometric middle (1.7·10⁻⁴ µm in B). This is Java's `getMassLocation`.

## Conclusion

In both modes rods grow and divide exactly as the code says: the growth law and the division step are exact, and the daughters are placed exactly as predicted. Base reproduces Java, including its rod volume and the reset to birth size that loses ρπr³ or more at each division. Updated uses the true capsule volume and gives each daughter exactly half the mother's mass, so a colony conserves mass, and it hands site bonds over to the daughters at every division under real growth.
