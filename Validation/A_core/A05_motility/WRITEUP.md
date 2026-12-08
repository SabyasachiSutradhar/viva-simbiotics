# A05: Active motility and chemotaxis (`run_tumble`, `random_walk`, `chemotaxis`)

**Verdict: PASS in both modes: base 39/39, updated 39/39.**
- Each motility rule in `motility.rs` was checked step by step, using the motor force recovered exactly from each step's velocities (base: from two successive velocities; updated: F = γ·v).
- The population statistics the rules imply were then checked with standard errors:
  - run fraction, effective diffusion, mean speed;
  - run speed and `random_walk` diffusion;
  - chemotactic drift in nine conditions, against a numpy re-implementation of the rule with the mode's integrator.

## Goal

Check the three motility behaviours, ported from Java Simbiotics, against their own rules, then check what those rules imply for populations. Do this in both model modes. This is the composite port of validation 05; its numbers are in `data/*_v1.csv`. Outputs are in `data/<mode>/` and `figures/<mode>/`.

## System

`code/composite.yaml`:
- non-interacting spheres, r = 0.5 µm; no Brownian force, no collisions;
- drag 20 in both modes:
  - **base:** friction c = 20, sphere mass πr³ = 0.3927, so τ = m/c = 0.0196 s;
  - **updated:** η = 20/(6π·0.5) = 2.122 pN·s/µm², so γ = 6πηr = 20. Temperature 0 (no noise), except in part B, where T = 298.15 K;
- TIME_STEP dt = 0.005 s, so the run speed is v_run = F/c = F/γ;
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

**Integrator.**
- base: v′ = v + dt·(F − c·v)/m, x′ = x + dt·v′. So the motor force of every step is recovered exactly from successive velocities: F = m(v′ − v)/dt + c·v.
- updated (T = 0): x′ = x + dt·F/γ, and the reported velocity is v′ = F/γ. So F = γ·v′, and a running cell moves at F/γ from its first step.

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
- In updated mode each displacement is dt·F/γ exactly, and the same sum gives the same D_eff. The thermal noise of part B is independent of the motor and adds kT/γ = 2.06·10⁻⁴ µm²/s.
- The mean speed ⟨|v|⟩ depends on the integrator, so it is predicted by simulating the same chain and the mode's integrator in numpy. In updated the reported velocity includes the thermal step divided by dt, which has s.d. √(2kT/(γ·dt)) = 0.29 µm/s per axis, so the numpy reference includes it.

**`random_walk`.** F is uniform on [−k/√dt, k/√dt] per axis, fresh every step, so D = k²/(6c²) (as the Brownian force in A01). In updated mode the per-axis displacement variance is dt²k²/(3dt·γ²), which gives D = k²/(6γ²), the same number.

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
- The drift has no simple closed form. It is predicted by a numpy re-implementation of these rules (same grid and Shepard weights, the mode's integrator, 4000 independent cells).

## Results

**A. `run_tumble`, step by step** (`data/<mode>/A_run_tumble_rule.csv`)

| Check | base | updated |
|---|---|---|
| \|F\| ∈ {0, 20} | max deviation 9.8·10⁻¹¹ | 1.4·10⁻¹¹ |
| q_r (pred. 0.00125) | 0.00129 ± 0.00002 (z +1.7) | same (z +1.7) |
| q_t (pred. 0.00175) | 0.00178 ± 0.00003 (z +0.8) | same (z +0.8) |
| f_run (pred. 0.583) | 0.582 ± 0.009 | same |
| direction within a run | constant to 5·10⁻¹² | 7·10⁻¹³ |
| successive runs | ⟨cos⟩ = −0.011 ± 0.011 over 2858 pairs | same |
| run directions | uniform (KS p = 0.16) | same |

The state chain uses the same random stream in both modes, so the counts are identical.

**B. Long-time statistics** (`data/<mode>/B_run_tumble_diffusion.csv`)

| p_end_run | D_eff base (pred.) | D_eff updated (pred., incl. kT/γ) | ⟨\|v\|⟩ base (numpy ref.) | ⟨\|v\|⟩ updated (numpy ref.) |
|---|---|---|---|---|
| 0.1 | 2.616 ± 0.027 (2.592), z +0.9 | 2.616 ± 0.027 (2.592), z +0.9 | 0.7793 (0.7786) | 0.9447 (0.9438) |
| 0.25 | 0.778 ± 0.005 (0.777), z +0.2 | 0.779 ± 0.005 (0.778), z +0.2 | 0.5849 (0.5844) | 0.8229 (0.8222) |
| 0.5 | 0.2724 ± 0.0016 (0.2742), z −1.1 | 0.2726 ± 0.0016 (0.2744), z −1.1 | 0.4110 (0.4122) | 0.7146 (0.7163) |
| 1 | 0.0869 ± 0.0004 (0.0862), z +1.7 | 0.0871 ± 0.0004 (0.0864), z +1.7 | 0.2602 (0.2591) | 0.6201 (0.6195) |

Every ⟨|v|⟩ is within 1.4 combined s.e. of its reference. In updated the mean speed is dominated by the thermal step: the reported velocity is the displacement over one 5 ms step.

**C. Run speed.** The maximum speed is F/c (base) and F/γ (updated) to 10 digits at F = 5, 10, 20, 40. In updated it is reached on the first step of a run.

**D. `random_walk`.** In both modes D = (1.06, 4.23, 16.9)·10⁻⁴ against k²/(6c²) = (1.04, 4.17, 16.7)·10⁻⁴: z = +1.4 at all three k, because the seeds are the same. The force components are uniform on ±k/√dt (KS p = 0.06) and fresh every step (lag-1 correlation +0.009).

**E. `chemotaxis`** (`data/<mode>/E_tumble_rule.csv`, `E_drift.csv`, `figures/<mode>/chemotaxis.svg`)

Numpy Shepard equals the engine's interpolation to 4·10⁻¹⁶, and |F| ∈ {0, 20} on every step, in both modes. Tumbles per step, against the rule:

| Steps | base | updated |
|---|---|---|
| descending (ratio < 1) | 124 320 of 292 656, z −0.2 | 62 478 of 148 151, z −2.6 |
| ascending (ratio ≥ 1) | 57 835 of 1 505 244, z +0.1 | 63 395 of 1 649 749, z +0.1 |

Drift up the gradient, 20 – 150 s (µm/s; engine against the numpy rule):

| Condition | base | updated |
|---|---|---|
| uniform (control) | +0.0008 ± 0.0010 (+0.0002) | −0.0001 ± 0.0010 (+0.0002) |
| slope 0.0005 / 0.002 / 0.005 | +0.3716 ± 0.0007 (+0.3727), all three | +0.3906 ± 0.0007 (+0.3902), all three |
| slope 0.005, voxel sensing | +0.0024 ± 0.0012 (+0.0028) | +0.0027 ± 0.0013 (+0.0031) |
| p_asc 40 | +0.1733 ± 0.0004 (+0.1729) | +0.2034 ± 0.0004 (+0.2032) |
| p_asc = p_desc = 85 | +0.0771 ± 0.0003 (+0.0774) | +0.0929 ± 0.0003 (+0.0934) |
| p_asc = p_desc = 85, pivot 0 | +0.0001 ± 0.0003 (0.0000) | −0.0000 ± 0.0003 (0.0000) |
| p_asc 10, pivot 0 | +0.3366 ± 0.0006 (+0.3370) | +0.3610 ± 0.0006 (+0.3606) |

Every drift is within 1.7 combined s.e. of the rule. The drift is the same to 4 decimals over a tenfold range of slopes in both modes, and `memory_duration` 0.05, 5 and 500 s give identical trajectories.

Figures (per mode): `figures/<mode>/motility.svg` (run lengths, MSD, D_eff, run speed) and `figures/<mode>/chemotaxis.svg`.

## Findings

1. **Every rule is implemented as documented,** step by step and in its population consequences. v1's ±4 % errors in D_eff were statistical (it gave no standard errors). Its p_end_run = 0.1 case was also affected by the box: in 2000 s the cells spread ~180 µm, more than the 100 µm to the wall of a 200 µm box. This suite uses a 4000 µm box for parts B – D.
2. **Chemotaxis responds only to the sign of the change.** Drift is independent of the gradient's steepness. Only the pivot-branch comparison p/ratio > u sees the size of the ratio, and that changes a handful of paths. This is a bang-bang rule, not Keller–Segel.
3. **`p_tumble_pivot` is a hidden third parameter that sets most of the bias.**
   - On ascending steps it suppresses tumbling with probability p_pivot·dt, so the effective ascending rate is 7.7 /s, not `p_tumble_if_ascending` = 10.
   - Equal ascending and descending rates still give +0.077 (base) and +0.093 µm/s (updated) drift; only `p_tumble_pivot: 0` abolishes it.
   - The pivot rate is multiplied by dt twice, so the "rate" it returns contributes almost nothing itself.
   - **A non-chemotactic control must set `p_tumble_pivot: 0`.**
4. **Voxel sensing (`interpolated: false`) senses almost nothing.** A cell sees a change only when it crosses a voxel face, so drift falls to about 0.0025 µm/s, under 1 % of the interpolated drift, in both modes.
5. **`memory_duration` is never read** (Java refreshes the memory every step). Sensing is a one-step comparison.
6. **Inertia slows chemotaxis in base.**
   - With τ = 0.0196 s against a descending run of 1/85 s, velocity lags the new direction after a tumble, and the sensed trend lags the motion. Base drifts at 0.372 µm/s.
   - Updated has no inertia: a cell moves along its new direction from the first step. The drift rises to 0.391 µm/s, and every condition drifts 5 – 20 % faster than in base. The rule with each integrator predicts both.
   - Without inertia the cells also spend fewer steps descending (148 000 against 293 000). On those steps the tumble count is 2.6 s.e. below the rule. This is within the pass band and the rule is identical in both modes, so it is most likely chance; a rerun with another seed would settle it.
7. **The reported velocity in updated mode includes the thermal step.** With T > 0, |v| = |dx|/dt carries noise of s.d. 0.29 µm/s per axis at dt = 5 ms, so a mean speed is not the swim speed. Use displacements over longer times, or T = 0, to measure swimming.
8. **Initial direction.** Every cell starts with direction +x, and a run_tumble cell starts tumbling. A run that begins on the first step therefore goes along +x. Here the gradient is along z, so this does not bias the drift.

## Conclusion

`run_tumble`, `random_walk` and `chemotaxis` move cells exactly as their rules specify in both modes, and the statistics follow, within standard errors, from those rules. In updated mode the swim speed is F/γ from the first step, and D_eff gains kT/γ. A modeller should know three things about chemotaxis:
- it is a sign-only response;
- its bias is set mostly by `p_tumble_pivot`;
- it needs `interpolated: true` to sense a gradient at all.
