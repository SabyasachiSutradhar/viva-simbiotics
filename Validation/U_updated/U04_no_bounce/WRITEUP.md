# U04: No bounce, overdamped springs relax without overshoot

**Verdict (updated mode): PASS, 9 of 9 checks.**
- In updated mode a stretched spine, an overlapping contact and a site_adhesion bond all relax geometrically. Each matches its predicted per-step factor to within 10⁻⁹, and none overshoots.
- The same spine in base mode, with the user's parameters, rings. Its damping ratio is ζ = 0.163, and its extension changes sign 21 times in 40 steps.

## Goal

Show that the updated (overdamped) dynamics relax a displaced spring step by step, without overshoot or rebound, for all three kinds of spring in the model. Then show that the Newtonian base update makes the same spine ring with the user's parameters. That ringing is the "bounce" the updated mode removes.

## System

`code/composite.yaml`, edited per system. A 400 µm periodic box with one or two cells. Updated: η = 0.75 pN s/µm² (a rod cap's axial drag is then 5.0, matching the base friction), T = 0 (no noise), TIME_STEP 0.005 s.
- **(a) Spine.** A rod with r = 0.4 µm is spawned with its caps 2.2 µm apart. In the first step a negative `constant_growth` removes the mass of 0.2 µm of spine. The rest length follows the mass, so it becomes 2.0 µm and the spine is left stretched by e₀ = 0.2 µm. INTERNAL_SPRING_CONSTANT k = 200. Force: `interactions`.
- **(b) Contact.** Two spheres with r = 0.5 µm and centres 0.8 µm apart (overlap 0.2 µm). Force: `collisions`, COLLISION_SPRING_CONSTANT k_c = 75.
- **(c) Bond.** Two spheres with r = 0.5 µm and a gap of 0.3 µm. One `site_adhesion` bond: strength s = 50, range 1, eps_level 1, rate 10⁶ (it forms in the first step), k0 = 0 (it never detaches).
- **Base.** The spine system (a) in mode `base`, with friction 5 per node, k = 200 and TIME_STEP 0.05 s. These are the user's parameters (r = 0.4, spine 2.0).

## Prediction

Updated mode moves each node by x′ = x + dt·F/γ, with no noise at T = 0.
- **(a)** Both caps have the same axial drag g_par, computed from the current cap distance d_n each step. They feel k·e_n towards each other, so e_{n+1} = e_n·(1 − 2k·dt/g_par(d_n)). The factor is 0.613 at the start and 0.601 at rest. The decay is geometric and never changes sign.
- **(b)** `collision_force` in `forces.rs` pushes each sphere with F = k_c·δ along the line of centres, raised to a minimum of r·dt. While k_c·δ > r·dt, each sphere moves k_c·δ·dt/g away (g = 6πηr), so δ_{n+1} = δ_n·(1 − 2k_c·dt/g) = 0.8939·δ_n. Below that, δ drops by 2r·dt²/g per step until the spheres separate. Then the force is zero and they stay put: no rebound.
- **(c)** The bond pulls with F = s·e·max(gap, 0), so gap_{n+1} = gap_n·(1 − 2s·e·dt/g) = 0.9293·gap_n, from the step after the bond forms. The gap stays positive.
- **Base.** The node mass is m_n = πr²(r + L)/2 = 0.6032 (Java rod volume, density 1). The update is x′ = x + dt·v + dt²·F/m with v′ = (x′ − x)/dt. With v₀ = 0, the extension follows e_{n+1} = e_n + q(e_n − e_{n−1}) − (2k·dt²/m_n)·e_n, where q = 1 − c·dt/m_n = 0.5855 and 2k·dt²/m_n = 1.658.
  - The roots of λ² − (1 + q − 2k·dt²/m_n)λ + q = 0 are complex, with |λ| = 0.7652 and angle 92.7° per step.
  - The equivalent damping ratio is ζ = −ln|λ|/√(ln²|λ| + θ²) = 0.1632.
  - The extension flips sign about every two steps.

## Method

- Each system's displacement (spine extension, overlap or gap) is recorded at every step.
- Per-step ratios are compared with the predicted factors over the range where they apply. For the spine, the ratios are used while e > 10⁻⁷ µm. For the contact, they are used while k_c·δ > r·dt.
- Base: the engine trajectory is compared with the recurrence. ζ is also fitted directly from the engine trajectory, by a least-squares two-term linear recurrence and its roots.
- Pass: updated factors to 10⁻⁶ and no sign change, rebound or overshoot. Base: the trajectory equals the recurrence to 10⁻⁹ of e₀, the extension changes sign, and the fitted ζ equals the predicted ζ.

## Results

| System | Predicted per-step factor | Max factor error | No overshoot |
|---|---|---|---|
| (a) spine, updated | 0.6133 → 0.6014 | 8.3·10⁻¹⁰ | min e = 4·10⁻¹⁶ µm (never negative) |
| (b) contact, updated | 0.893897 (76 linear steps) | 1.9·10⁻¹² | distance never decreases; at rest with gap 1.0·10⁻⁷ µm |
| (c) bond, updated | 0.929264 | 1.9·10⁻¹² | gap never negative or growing (4.9·10⁻⁵ µm after 120 steps) |

Base spine (user's parameters):
- The trajectory equals the recurrence to 2.3·10⁻¹⁵ of e₀.
- It shows 21 sign changes in 40 steps, and the first swing reaches −0.132 µm (−66 % of e₀).
- The fitted ζ is 0.163174, against a predicted 0.163174.

Run time about 2 s.

Figure `figures/updated/no_bounce.svg`: (a) spine extension against time, base (rings) against updated (smooth); (b) updated displacement / initial on a log axis against step, with the predicted geometric lines. The contact curve leaves its line at the end, where the minimum push r·dt takes over and the spheres separate. Data: `data/updated/no_bounce_trajectories.csv` and `no_bounce_summary.csv`.

## Conclusion

The updated dynamics are first order. A displaced spring decays by the factor 1 − 2k·dt/γ per step and never overshoots, as long as dt < γ/k, which the engine enforces at load. This holds for spines, contacts and site bonds. The base Newtonian update with the user's parameters (friction 5, dt 0.05) is an underdamped oscillator with ζ ≈ 0.16. That is the documented ringing, and it is a property of the base model.
