# A05: Active motility and chemotaxis (`run_tumble`, `random_walk`, `chemotaxis`)

**Verdict: PASS (39/39).**
- Each motility rule in `motility.rs` was checked step by step, using the motor force recovered exactly from each step's velocities.
- The population statistics the rules imply were then checked with standard errors:
  - run fraction, effective diffusion, mean speed;
  - run speed and `random_walk` diffusion;
  - chemotactic drift in nine conditions, against a numpy re-implementation of the rule.

## Goal

Check the three motility behaviours, ported from Java Simbiotics, against their own rules, then check what those rules imply for populations. This is the composite port of validation 05; its numbers are in `data/*_v1.csv`.

## System

`code/composite.yaml`:
- non-interacting spheres, r = 0.5 µm (m = 0.5236);
- friction c = 20; no Brownian force, no collisions;
- TIME_STEP dt = 0.005 s, so v_run = F/c and τ = m/c = 0.026 s;
- every cell starts at the origin, at rest, with direction +x;
- a static chemical A (diffusion 0) on a 64³ grid over the 200 µm box (h = 3.125 µm), filled with C(z) = 1 + slope·z before the run. The gradient is along z, across the initial direction.

| Part | Set-up |
|---|---|
| A | `run_tumble` step by step: p_end_run 0.25, p_end_tumble 0.35, F = 20; 200 cells, 100 s, every step |
| B | `run_tumble` long time: p_end_run 0.1, 0.25, 0.5, 1; 400 cells, 2000 s, every 1 s; 4000 µm box |
| C | run speed: F = 5, 10, 20, 40; 50 cells, 60 s |
| D | `random_walk` k = 0.5, 1, 2: 400 cells, 1000 s; plus 100 cells for 400 steps, every step |
| E | `chemotaxis` (p_asc 10, p_desc 85, F = 20, `interpolated`). The rule step by step: 300 cells, slope 0.005 /µm, 30 s. Drift over 150 s: 400 cells in 9 conditions. `memory_duration` 0.05, 5, 500 s |

## Prediction

**Integrator.** v′ = v + dt·(F − c·v)/m, x′ = x + dt·v′. So the motor force of every step is recovered exactly from successive velocities: F = m(v′ − v)/dt + c·v.

**`run_tumble`** is a two-state chain, updated once per step before the push.
- RUN → TUMBLE with probability q_r = p_end_run·dt; TUMBLE → RUN with q_t = p_end_tumble·dt.
- A running cell is pushed by F along a fixed direction.
- A tumbling cell is not pushed, and redraws its direction (uniform on the sphere) every step.
- Hence:
  - f_run = q_t/(q_r + q_t);
  - |F| ∈ {0, F};
  - successive runs are uncorrelated.
- The force autocorrelation is F²·f_run·(1 − q_r)ᵏ. A linear drag passes the zero-frequency part of the force at gain 1/c, so
  **D_eff = v_run²·f_run·dt·(2 − q_r)/(6·q_r) ≈ f_run·v_run²/(3·p_end_run)**, independent of inertia.
- The mean speed ⟨|v|⟩ depends on the inertia, so it is predicted by simulating the same chain and integrator in numpy.

**`random_walk`.** F is uniform on [−k/√dt, k/√dt] per axis, fresh every step, so D = k²/(6c²) (as the Brownian force in A01).

**`chemotaxis`**, each step:
1. Sense C at the current position: Shepard-interpolated (weights 3^(−d) over the voxel and its face neighbours) when `interpolated`, else the voxel value.
2. memory = (C_now, C_prev); ratio = C_now/C_prev.
3. Choose the tumble rate:
   - ratio < 1: rate = p_desc;
   - ratio ≥ 1: with probability a = p_pivot·dt/ratio, rate = a; otherwise rate = p_asc.
4. Tumble with probability rate·dt: set a new random direction, no push. Otherwise push F along the current direction.

So P(tumble | descending) = p_desc·dt and P(tumble | ascending) = a²·dt + (1 − a)·p_asc·dt.
- The pivot rate is already multiplied by dt and then multiplied by dt again. This is in Java and is kept.
- p_pivot defaults to p_asc + |p_desc − p_asc|/2.
- The drift has no closed form with inertia. It is predicted by a numpy re-implementation of these rules (same grid and Shepard weights, same integrator, 4000 independent cells).

## Results

**A. `run_tumble`, step by step** (`data/A_run_tumble_rule.csv`)

| Check | Result |
|---|---|
| \|F\| ∈ {0, 20} | max deviation 1.2·10⁻¹⁰ |
| q_r | 0.00129 ± 0.00002 against 0.00125 (z +1.7) |
| q_t | 0.00178 ± 0.00003 against 0.00175 (z +0.8) |
| f_run | 0.582 ± 0.009 against 0.583 |
| direction within a run | constant to 7·10⁻¹² |
| successive runs | ⟨cos⟩ = −0.011 ± 0.011 over 2858 pairs |
| run directions | uniform (KS p = 0.16 on u_z) |

**B. Long-time statistics** (`data/B_run_tumble_diffusion.csv`)

| p_end_run | D_eff measured | predicted | z | ⟨\|v\|⟩ measured | numpy reference | f_run·v_run |
|---|---|---|---|---|---|---|
| 0.1 | 2.616 ± 0.027 | 2.592 | +0.9 | 0.7793 | 0.7786 ± 0.0014 | 0.7778 |
| 0.25 | 0.778 ± 0.005 | 0.777 | +0.2 | 0.5849 | 0.5844 ± 0.0014 | 0.5833 |
| 0.5 | 0.2724 ± 0.0016 | 0.2742 | −1.1 | 0.4110 | 0.4122 ± 0.0012 | 0.4118 |
| 1 | 0.0869 ± 0.0004 | 0.0862 | +1.7 | 0.2602 | 0.2591 ± 0.0008 | 0.2593 |

Figure `figures/motility.svg`:
- (a) run-length survival. It lies below (1 − q_r)ⁿ because only runs that start and end inside the 100 s window are counted, which favours short runs. The unbiased test is the per-step q_r above.
- (b) MSD against prediction;
- (c) D_eff and `random_walk` D;
- (d) run speed and the `random_walk` force distribution.

**C. Run speed.** The maximum speed is F/c to 10 digits at F = 5, 10, 20, 40.

**D. `random_walk`.**
- D = (1.06, 4.23, 16.9)·10⁻⁴ against k²/(6c²) = (1.04, 4.17, 16.7)·10⁻⁴: z = +1.4 at all three k, because the seeds are the same. So the k² scaling is exact.
- The force components are uniform on ±k/√dt (KS p = 0.06) and fresh every step (lag-1 correlation +0.009).

**E. `chemotaxis`** (`data/E_tumble_rule.csv`, `E_drift.csv`, `figures/chemotaxis.svg`)

Numpy Shepard equals the engine's `extracellular_concentration_interpolated` to 4·10⁻¹⁶. |F| ∈ {0, 20} on every step. Tumbles per step:

| Steps | n | Tumbles | Rule | z |
|---|---|---|---|---|
| descending (ratio < 1) | 309 657 | 131 576 (0.4249 per step) | 131 604 ± 275 (0.425) | −0.1 |
| ascending (ratio ≥ 1) | 1 488 243 | 57 045 (0.0383 per step) | 57 159 ± 234 (0.0384) | −0.5 |
| ascending, if the pivot branch is ignored | | | 74 412 (0.05) | −65 |

Drift up the gradient, 20 – 150 s:

| Condition | Engine (µm/s) | numpy rule | z |
|---|---|---|---|
| uniform (control) | +0.0006 ± 0.0010 | +0.0002 | +0.4 |
| slope 0.0005 / 0.002 / 0.005 | +0.3593 ± 0.0007 (all three) | +0.3606 | −1.9 |
| slope 0.005, voxel sensing (`interpolated: false`) | +0.0022 ± 0.0012 | +0.0026 | −0.4 |
| p_asc 40 | +0.1606 ± 0.0005 | +0.1603 | +0.6 |
| p_asc = p_desc = 85 | +0.0704 ± 0.0003 | +0.0708 | −0.9 |
| p_asc = p_desc = 85, pivot 0 | +0.0002 ± 0.0003 | +0.0000 | +0.4 |
| p_asc 10, pivot 0 | +0.3224 ± 0.0006 | +0.3234 | −1.4 |

- Over a tenfold range of slopes the drift is the same to 4 decimals. 99.8 % of cells follow bit-identical paths in all three runs.
- `memory_duration` 0.05, 5 and 500 s give identical trajectories.

## Findings

1. **Every rule is implemented as documented,** step by step and in its population consequences. v1's ±4 % errors in D_eff were statistical (it gave no standard errors). Its p_end_run = 0.1 case was also affected by the box: in 2000 s the cells spread ~180 µm, more than the 100 µm to the wall of a 200 µm box. This suite uses a 4000 µm box for parts B – D.
2. **Chemotaxis responds only to the sign of the change.** Drift is independent of the gradient's steepness. Only the pivot-branch comparison p/ratio > u sees the size of the ratio, and that changes a handful of paths. This is a bang-bang rule, not Keller–Segel.
3. **`p_tumble_pivot` is a hidden third parameter that sets most of the bias.**
   - On ascending steps it suppresses tumbling with probability p_pivot·dt, so the effective ascending rate is 7.7 /s, not `p_tumble_if_ascending` = 10.
   - Equal ascending and descending rates still give +0.070 µm/s drift; only `p_tumble_pivot: 0` abolishes it.
   - The pivot rate is multiplied by dt twice, so the "rate" it returns contributes almost nothing itself.
   - **A non-chemotactic control must set `p_tumble_pivot: 0`.**
4. **Voxel sensing (`interpolated: false`) senses almost nothing.** A cell sees a change only when it crosses a voxel face, so drift falls to 0.002 µm/s, i.e. 0.6 % of the interpolated drift.
5. **`memory_duration` is never read** (Java refreshes the memory every step). Sensing is a one-step comparison.
6. **Inertia matters for chemotaxis.**
   - With τ = 0.026 s against a descending run of 1/85 s, velocity lags the new direction after a tumble, and the sensed trend lags the motion.
   - Without inertia the rates would give v/2·(λ_d − λ_a)/(λ_d + λ_a) = 0.42 µm/s.
   - The rule with inertia gives 0.36, which the engine reproduces.
7. **Initial direction.** Every cell starts with direction +x, and a run_tumble cell starts tumbling. A run that begins on the first step therefore goes along +x. Here the gradient is along z, so this does not bias the drift.

## Conclusion

`run_tumble`, `random_walk` and `chemotaxis` move cells exactly as their rules specify, and the statistics follow, within standard errors, from those rules. A modeller should know three things about chemotaxis:
- it is a sign-only response;
- its bias is set mostly by `p_tumble_pivot`;
- it needs `interpolated: true` to sense a gradient at all.
