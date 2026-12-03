# F16: The rod spine (a spring between a rod's two end caps)

**Verdict: PASS.** The spine is a linear spring k·(d − L), with k = `INTERNAL_SPRING_CONSTANT` and L = the spine length:
- static lengths match to 10⁻⁸;
- during free motion the force on a cap at every step matches −k·(d_n − L) to 2×10⁻¹¹;
- it breaks above a stretch of 1.25 L and kills the cell;
- `physical_bonds` gives bit-identical results to `interactions` for rods;
- without either, a rod falls apart.

## Goal

A rod is two cap nodes held together only by the spine bond, which the `interactions` force (or `physical_bonds`) applies. Every rod model, Ridges included, depends on it. The test checks:
- the spring law and its constant;
- the breaking rule and that it kills the cell;
- that the force uses the current cap distance at every step;
- that a rod falls apart when the bond force is missing from the force list.

## System

`code/composite.yaml` stands a rod (radius 0.4, spine L = 2.0, equal caps) upright on the floor of a 40 µm box, periodic in x and z and solid in y. The lower cap is held by a stiff substrate bond (k = 100, see F14). Gravity −G lifts both caps, each by m_n·G (m_n = 0.603). Friction is 2 and TIME_STEP is 0.01 s.

| Part | Set-up |
|---|---|
| (a) static | spine k ∈ {1, 5}; lift chosen to give pulls m_n·G = 0.15 … 1.2 (k 1) and 0.75 … 6 (k 5); 40 s |
| (b) breaking | spine k 1; lift 0.9 G* and 1.1 G*, where G* = 1.25·L·k/m_n = 4.145 |
| (c) free motion | spine k 1, lifted with G = 1 for 20 s; then gravity and friction set to 0 at run time (`World.set_force_constant`), so the upper cap feels the spine alone for 5 s; once with `interactions`, once with `physical_bonds` |
| (d) without the bond force | gravity 1 *downwards* for 40 s, with `interactions` (control) and with no bond force |

## Prediction (`morphology.rs::internal_bond`, `interactions.rs::update_bonds`, `bond_force`)

- The spine has k = INTERNAL_SPRING_CONSTANT (default 200), rest length L and no offset. It breaks when d − L > 1.25·L, and the cell is then killed.
- (a) The upper cap pulls with m_n·G, so d = L + m_n·G/k.
- (b) The cell survives for G < G* and is killed above it.
- (c) F_upper,n = m_n·(x_{n+1} − 2x_n + x_{n−1})/dt² = −k·(d_n − L)·u_n, with d_n and u_n taken from the positions at step n.
- (d) With the spine, the upper cap rests at d = L − m_n·g/k. Without it, the upper cap falls onto the floor beside the lower one, so d → 0.

## Results

| Part | Result | Prediction |
|---|---|---|
| (a) k 1 and k 5, four pulls each | 2.15079645, 2.30159289, 2.60318579, 3.20637158 (same for k 5 with pulls 5× larger) | equal to 8 decimals |
| (b) 0.9 G* | alive; spine 4.250 (break at 4.5) | alive at 2 + 0.9·2.5 |
| (b) 1.1 G* | cell killed | killed |
| (c) `interactions` | force error 1.8e-11 (/ max \|F\| 0.61) over 499 steps; spine 1.39 … 2.61 µm | exact |
| (c) `physical_bonds` | identical: largest difference in spine length 0 | identical |
| (d) control | spine 1.396814 | 1.396814 |
| (d) no bond force | caps 0 µm apart: the rod collapsed | collapse |

`figures/spine_bonds.svg`: left, spine length against pull for k 1 and 5, engine against L + F/k; right, the force on the free upper cap during 5 s of motion, engine against −k·(d_n − L). Data: `data/spine_bonds.csv` and `data/spine_free_motion.csv`.

## Conclusion

The spine is exactly a linear spring between the caps, evaluated from the current positions at every step and applied by either `interactions` or `physical_bonds`, which are identical for rods because `physical_bonds`' extra angular term acts only on chains. Points to know:

1. **Every rod model must list `interactions` (or `physical_bonds`).** Without it the caps are independent spheres: under gravity a standing rod collapsed to a single point (d). This is the same force that applies substrate bonds (F14). The Ridges model lists it.
2. **At the default k = 200 the spine is stiff and effectively unbreakable.** Breaking needs a stretch of 1.25 L = 2.5 µm, a pull of 500 per cap. Nothing else in Ridges comes close: contacts are k_collision·overlap with k = 100. The spine stays within about 1 % of L under typical contact loads. Death by spine breaking does not happen there.
3. **Stability.** Two free caps of mass m_n on a spring k oscillate at ω = √(2k/m_n). With the default k = 200 and m_n ≈ 0.6 (birth-length Ridges rods), ω·dt = 0.26 at dt = 0.01. The explicit integrator stays stable up to ω·dt = 2, so dt could rise to about 0.07 before the spine itself became unstable. Smaller caps or a larger k reduce that margin as √(k/m_n).
