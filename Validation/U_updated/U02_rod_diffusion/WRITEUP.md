# U02: Rod diffusion, translation and rotation

**Verdict (updated mode): PASS, 12 of 12 checks.** D_par, D_perp and D_r match the two-node predictions within 2 standard errors at p = 2, 3.5 and 6. The two-node rotation is 4.7 times faster than a slender-body rod at p = 2, 1.7 times at p = 3.5, and equal at p = 6. This is a known limit of the two-node model, reported but not tested.

## Goal

Check that a free rod in the updated dynamics translates with the slender-body drags along and across its axis. Also check that its axis turns with the rotational diffusion coefficient that a rod made of two nodes implies. Report how far that is from the slender-body rotation of a continuous rod. Updated mode only.

## System

`code/composite.yaml`, edited per aspect ratio:
- 1000 independent rods, radius r = 0.4 µm, equal caps. Random positions in the central 120 µm of a 400 µm box with inactive walls. Random orientations, uniform on the sphere.
- Forces: `interactions` only (the spine). No collisions, so the rods are independent.
- Water η = 10⁻³ pN s/µm², T = 298.15 K, `rod_drag: slender_body`.
- Aspect ratio p = L/(2r) = 2, 3.5, 6, where L = spine + 2r. The spine (cap-to-cap) length l is 0.8, 2.0 and 4.0 µm.
- Spine stiffness k = kT/(0.015 l)², so the thermal spread of the spine length is 1.5 % of l. TIME_STEP = 0.1 g_par/k, so the axial relaxation factor is 0.8 (stable).
- Each run lasts 0.8/D_r, with 200 frames.

## Prediction

Per-node drags come from `vk.rod_cap_drag`: g_par and g_perp are each half of the rod's slender-body drag.

- **Translation.** Each step, each end node gets Gaussian noise of variance 2kT·dt/g_par along the axis u, and 2kT·dt/g_perp across it. The spine force is equal and opposite on the two nodes, which share the same mobility, so it cancels on the centre. The centre therefore moves by the mean of two independent noises:
  - D_par = kT/(2 g_par), D_perp = kT/(2 g_perp). The rod's total drags are 2 g_par and 2 g_perp.
- **Rotation of a two-node rod (derived here).** Across the axis, each node moves by an independent Gaussian of variance 2kT·dt/g_perp per perpendicular direction. The spine force acts only along u. The axis turns by dθ = (dx₁⊥ − dx₀⊥)/l, with variance 4kT·dt/(g_perp l²) per perpendicular direction. Rotational diffusion means ⟨dθ²⟩ = 2D_r·dt, so:
  - **D_r = 2kT/(g_perp l²) = kT/(2 g_perp (l/2)²).** This is two point drags g_perp on a lever arm l/2.
  - In 3D the axis correlation is ⟨u(t)·u(0)⟩ = exp(−2D_r t).
- **Slender body (reported only).** D_r,sb = 3kT(ln p + δ_r)/(πηL³), with δ_r = −0.662 + 0.917/p − 0.050/p². The two-node rod has no drag along its body between the caps, and its lever arm is l, not L. So it turns faster than a real rod, most at small p.

## Method

- The centre and axis of each rod come from its two cap positions at each frame.
- D_par and D_perp come from one-frame lags (D_r τ = 0.004). The centre displacement is projected on the mid-lag axis (u₀ + u₁, normalised). This removes the first-order mixing of D_par into D_perp as the rod turns. D_par = ⟨dc_par²⟩/(2τ) and D_perp = ⟨|dc_perp|²⟩/(4τ), averaged over time origins per rod. Mean and s.e. are taken over the 1000 rods.
- D_r: C(t) = ⟨u(t₀+t)·u(t₀)⟩ over rods and origins, for lags up to half the run. −ln C = 2D_r t is fitted through the origin. The s.e. is the spread of the same fit over 20 groups of 50 rods.
- Pass: each of D_par, D_perp and D_r within 3 s.e. at every p, and all spines intact.

## Results (updated)

| p | l (µm) | g_par, g_perp per node (pN s/µm) | D_par pred / meas ± s.e. | D_perp pred / meas ± s.e. | D_r pred / meas ± s.e. (1/s) | D_r,sb (1/s) | two-node / sb |
|---|---|---|---|---|---|---|---|
| 2 | 0.8 | 5.331e-3, 5.974e-3 | 0.3861 / 0.3869 ± 0.0012 (+0.6) | 0.3445 / 0.3449 ± 0.0008 (+0.4) | 2.153 / 2.197 ± 0.042 (+1.0) | 0.458 | 4.70 |
| 3.5 | 2.0 | 6.690e-3, 8.131e-3 | 0.3077 / 0.3090 ± 0.0010 (+1.4) | 0.2531 / 0.2532 ± 0.0006 (+0.2) | 0.2531 / 0.2541 ± 0.0050 (+0.2) | 0.152 | 1.67 |
| 6 | 4.0 | 8.645e-3, 1.130e-2 | 0.2381 / 0.2373 ± 0.0008 (−1.0) | 0.1821 / 0.1829 ± 0.0004 (+1.9) | 0.04552 / 0.04627 ± 0.00118 (+0.6) | 0.0455 | 1.00 |

z values are in brackets.
- Spine lengths: 0.8004 ± 0.0126, 2.0010 ± 0.0315 and 4.0017 ± 0.0629 µm (mean ± s.d.). The spread is the designed 1.5 %, and all spines stayed intact.
- Run time about 70 s.

Figure `figures/updated/rod_diffusion.svg`: (a) D_par and D_perp against the predictions; (b) the axis correlation against D_r t, with exp(−2D_r t) (solid) and the slender-body decay (dashed). Data: `data/updated/rod_diffusion_summary.csv` and `rod_axis_correlation.csv`.

## Conclusion

Rod translation in the updated dynamics follows the slender-body drags along and across the axis. The rotation is exactly that of two point drags at the caps. That rotation agrees with slender-body theory only for long rods (p ≈ 6). For short rods (p = 2) it is about 4.7 times too fast. Models where rod rotation matters at small aspect ratio should keep this limit of the two-node rod in mind. It is a property of the model, not an engine error.
