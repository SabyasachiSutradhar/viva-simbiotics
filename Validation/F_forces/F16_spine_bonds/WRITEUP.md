# F16: The rod spine (a spring between a rod's two end caps)

**Verdict: PASS in both modes** (base 15 of 15 checks, updated 15 of 15). The spine is a linear spring k·(d − L), with k = `INTERNAL_SPRING_CONSTANT` and L = the spine length:
- static lengths match to 10⁻⁸ in both modes;
- base: during free motion the force on a cap at every step matches −k·(d_n − L) to 2×10⁻¹¹;
- updated: a stretched spine relaxes by the factor 1 − 2k·dt/g_∥ per step, to 10⁻¹⁵, and never overshoots;
- it breaks above a stretch of 1.25 L and kills the cell;
- `physical_bonds` gives bit-identical results to `interactions` for rods;
- without either, a rod falls apart.

## Goal

A rod is two cap nodes held together only by the spine bond, which the `interactions` force (or `physical_bonds`) applies. Every rod model, Ridges included, depends on it. The test checks:
- the spring law and its constant;
- the breaking rule and that it kills the cell;
- that the force uses the current cap distance at every step (base), and that the overdamped relaxation is smooth (updated);
- that a rod falls apart when the bond force is missing from the force list.

## System

`code/composite.yaml` stands a rod (radius 0.4, spine L = 2.0, equal caps) upright on the floor of a 40 µm box, periodic in x and z and solid in y. The lower cap is held by a stiff substrate bond (k = 100, see F14). TIME_STEP is 0.01 s.

The rod's `cell_adhesion` no longer sets `max_surface_bonds_per_cap`. That option is a port extension and base mode refuses it. It is not needed here: only the lower cap is within bond range of the floor.

**base.** Gravity −G lifts both caps, each by m_n·G (m_n = 0.603). Friction is 2.

| Part | Set-up |
|---|---|
| (a) static | spine k ∈ {1, 5}; lift chosen to give pulls m_n·G = 0.15 … 1.2 (k 1) and 0.75 … 6 (k 5); 40 s |
| (b) breaking | spine k 1; lift 0.9 G* and 1.1 G*, where G* = 1.25·L·k/m_n = 4.145 |
| (c) free motion | spine k 1, lifted with G = 1 for 20 s; then gravity and friction set to 0 at run time (`World.set_force_constant`), so the upper cap feels the spine alone for 5 s; once with `interactions`, once with `physical_bonds` |
| (d) without the bond force | gravity 1 *downwards* for 40 s, with `interactions` (control) and with no bond force |

**updated.** No friction or gravity force. The `dynamics` block has viscosity η = 0.25 and temperature 0. The lift is a buoyant weight with a negative Δρ: an upward force c·V_node per node, with c = |Δρ|·g·10⁻⁶ pN/µm³ and V_node = (πr²d + (4/3)πr³)/2, where d is the *current* spine length. The values of c are far above biology; they are chosen to give pulls of order 1 pN. Stability: the stiffest spring is the hold bond (100), the smallest drag is g_∥ = 1.67 at birth, so dt must be below 0.017. The lower cap starts 0.04 µm into the floor, not 0.005: an overdamped cap rises at once (up to 0.03 µm in the first step at the largest lift), and the substrate bond forms only if the cap still touches the floor after that step.

| Part | Set-up |
|---|---|
| (a) static | k ∈ {1, 5}; c ∈ {0.25, 0.5, 1, 1.5} × k; 120 s |
| (b) breaking | k 1; c = 0.9 c* and 1.1 c*, c* = 1.976 (below); 120 s |
| (c) relaxation | a free rod at y = 0 along x, k 1. `constant_growth` at −30 µm³/s for one step, then rate 0. The rest length drops from 2 to L′ = 1.403 while the caps are still 2 apart, so the spine starts stretched by 0.597. 10 s, with `interactions` and with `physical_bonds`. The same protocol runs in base (friction 2 and 0.5) for the figure only |
| (d) without the bond force | weight down (c = 1), 120 s, with `interactions` and with no bond force |

## Prediction (`morphology.rs::internal_bond`, `interactions.rs::update_bonds`, `bond_force`)

The spine has k = INTERNAL_SPRING_CONSTANT (default 200), rest length L and no offset. It breaks when d − L > 1.25·L, and the cell is then killed.

**base**
- (a) The upper cap pulls with m_n·G, so d = L + m_n·G/k.
- (b) The cell survives for G < G* and is killed above it.
- (c) F_upper,n = m_n·(x_{n+1} − 2x_n + x_{n−1})/dt² = −k·(d_n − L)·u_n, with d_n and u_n taken from the positions at step n.
- (d) With the spine, the upper cap rests at d = L − m_n·g/k. Without it, the upper cap falls onto the floor beside the lower one, so d → 0.

**updated** (statics do not depend on drag, but the pull grows with d)
- (a) k(d − L) = c·(πr²d + (4/3)πr³)/2, so d = (L + c(4/3)πr³/(2k)) / (1 − cπr²/(2k)).
- (b) The cell survives if and only if that d is below 2.25 L, that is c < c* = 1.25·L·k/V_node(2.25 L) = 1.976 for k = 1.
- (c) Both caps move along the axis with the drag g_∥(d_n) of one end node (`valkit.rod_cap_drag`, from the current spine length). Explicit Euler of a spring between two equal drags gives e_{n+1} = e_n·(1 − 2k·dt/g_∥(d_n)), with e = d − L′. That is a geometric decay (factor 0.988 at the start) that never changes sign: no overshoot.
- (d) With the spine, k(L − d) = c·V_node(d), so d = (L − c(4/3)πr³/(2k)) / (1 + cπr²/(2k)). Without it, the upper cap sinks onto the lower one (d → 0).

For comparison, in base the stretch obeys m_n·e″ = −2k·e − γ·e′, with damping ratio ζ = γ/(2√(2k·m_n)). That is 0.91 at friction 2 (barely rings) and 0.23 at friction 0.5 (overshoots below L′ by about e₀·exp(−πζ/√(1 − ζ²)) = 0.48·e₀ in the continuous limit).

## Results (base)

| Part | Result | Prediction |
|---|---|---|
| (a) k 1 and k 5, four pulls each | 2.15079645, 2.30159289, 2.60318579, 3.20637158 (same for k 5 with pulls 5× larger) | equal to 8 decimals |
| (b) 0.9 G* | alive; spine 4.250 (break at 4.5) | alive at 2 + 0.9·2.5 |
| (b) 1.1 G* | cell killed | killed |
| (c) `interactions` | force error 1.7e-11 (/ max \|F\| 0.63) over 499 steps; spine 1.38 … 2.63 µm | exact |
| (c) `physical_bonds` | identical: largest difference in spine length 0 | identical |
| (d) control | spine 1.396814 | 1.396814 |
| (d) no bond force | caps 0 µm apart: the rod collapsed | collapse |

## Results (updated)

| Part | Result | Prediction |
|---|---|---|
| (a) k 1, c = 0.25, 0.5, 1, 1.5 | 2.16984575, 2.36410253, 2.85043332, 3.53295434 | equal to 8 decimals |
| (a) k 5, c = 1.25, 2.5, 5, 7.5 | the same four lengths | equal to 8 decimals |
| (b) 0.9 c* | alive; spine 4.047904 (break at 4.5) | 4.047904 |
| (b) 1.1 c* | cell killed | killed |
| (c) `interactions` | stretch 0.597 → 1.1·10⁻⁶ in 10 s; max \|e − e_pred\|/e₀ = 1.1e-15; e > 0 and falling at every step | geometric, no overshoot |
| (c) `physical_bonds` | identical: largest difference in spine length 0 | identical |
| (c) base, same jump (not graded) | friction 2: no undershoot (min 3.8·10⁻⁷ above L′); friction 0.5: undershoot 0.253 µm = 0.42·e₀ | rings at low friction |
| (d) control | spine 1.491183 | 1.491183 |
| (d) no bond force | caps 0 µm apart: the rod collapsed | collapse |

Figures:
- `figures/base/spine_bonds.svg`: left, spine length against pull for k 1 and 5, engine against L + F/k; right, the force on the free upper cap during 5 s of motion, engine against −k·(d_n − L).
- `figures/updated/spine_bonds.svg`: left, spine length against the buoyant lift c, engine against the prediction; right, the stretch d − L′ after the rest length drops: updated engine and the iterated prediction, next to base at friction 2 and 0.5.

Data: `data/<mode>/spine_bonds.csv`; `data/base/spine_free_motion.csv`; `data/updated/spine_relaxation.csv`.

## Conclusion

In both modes the spine is exactly a linear spring between the caps, evaluated from the current positions at every step and applied by either `interactions` or `physical_bonds`, which are identical for rods because `physical_bonds`' extra angular term acts only on chains. Points to know:

1. **Every rod model must list `interactions` (or `physical_bonds`).** Without it the caps are independent spheres: under gravity a standing rod collapsed to a single point (d). This is the same force that applies substrate bonds (F14). The Ridges model lists it.
2. **At the default k = 200 the spine is stiff and effectively unbreakable.** Breaking needs a stretch of 1.25 L = 2.5 µm, a pull of 500 per cap. Nothing else in Ridges comes close: contacts are k_collision·overlap with k = 100. The spine stays within about 1 % of L under typical contact loads. Death by spine breaking does not happen there.
3. **Stability (base).** Two free caps of mass m_n on a spring k oscillate at ω = √(2k/m_n). With the default k = 200 and m_n ≈ 0.6 (birth-length Ridges rods), ω·dt = 0.26 at dt = 0.01. The explicit integrator stays stable up to ω·dt = 2, so dt could rise to about 0.07 before the spine itself became unstable. Smaller caps or a larger k reduce that margin as √(k/m_n).
4. **Updated mode does not ring.** With no mass, a stretched spine relaxes geometrically by 1 − 2k·dt/g_∥ per step and never passes its rest length. Stability is now a first-order rule: dt < g_∥/(2k) for the spine alone, and the engine refuses any model with dt ≥ γ_min/k_max. With the default k = 200 in water (g_∥ ≈ 6.7·10⁻³ for a birth-length rod) that would need dt < 3·10⁻⁵ s, so updated models in water need a softer spine or a smaller step.
5. **Buoyant lift grows with the stretch.** The weight of an end node is half the rod's *current* volume, so a stretched rod is pulled harder. The equilibrium length is d = (L + c(4/3)πr³/(2k)) / (1 − cπr²/(2k)), not L + F/k, and it has no solution once cπr²/(2k) ≥ 1.
