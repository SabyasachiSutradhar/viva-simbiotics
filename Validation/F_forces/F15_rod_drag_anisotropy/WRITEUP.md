# F15: `rod_drag_anisotropy` is retired

**Verdict: PASS (base and updated).** Both modes refuse a model that lists `rod_drag_anisotropy`, and the error names the force. In updated mode the drag ratio built into the dynamics for the user's rod is g_perp/g_par = 1.2155, against the old hand-set factor of 1.3.

## Goal

`rod_drag_anisotropy` was a port extension. It gave a rod friction γ along its axis and f·γ across it, on top of Java's Newtonian update. Ridges used f = 2; the user's model used f = 1.3. It is now refused in both modes:

- **base** is Java Simbiotics, and this force is not in Java.
- **updated** replaces it. The overdamped dynamics gives every rod end node slender-body drag, g_par along the axis and g_perp across it, computed from the viscosity and the rod's size. The thermal noise is matched to the same drag. A hand-set factor is no longer needed, and could contradict the physics.

This case checks the refusal in each mode. In updated mode it also checks the drag ratio that now takes the place of the factor.

## System

`code/composite.yaml`: a 400 µm periodic box with one rod (radius 0.4 µm, spine 2.0 µm, so length L = 2.8 µm and aspect ratio p = L/2r = 3.5), lying along x. The composite lists friction, `rod_drag_anisotropy` (factor 2), gravity and `interactions`. TIME_STEP 0.01 s.

- **base:** the composite as written.
- **updated:** `vk.set_mode` strips the refused forces, so the script puts `rod_drag_anisotropy` back on purpose. Dynamics: viscosity 1 pN s/µm², temperature 0. The ratio does not depend on the viscosity. Water (10⁻³) would make the 200 pN/µm spine spring unstable at dt = 0.01 s.
- **updated, one step:** a rod at 45° in the x–y plane, without the anisotropy force, pulled straight down by its buoyant weight (Δρ = 10⁵ kg/m³, temperature 0).

## Prediction

1. Loading fails in each mode with an error that names `rod_drag_anisotropy`.
2. The slender-body drag of one rod end node (Tirado and García de la Torre; each end node carries half the rod's drag; `vk.rod_cap_drag`):
   - g_par = ½ · 2πηL / (ln p + ν_par), with ν_par = −0.207 + 0.980/p − 0.133/p²;
   - g_perp = ½ · 4πηL / (ln p + ν_perp), with ν_perp = 0.839 + 0.185/p + 0.233/p².

   At p = 3.5 the ratio g_perp/g_par is 1.2155, whatever the viscosity.
3. One overdamped step of the 45° rod moves it by Δx = dt·M·W, with M = uu/g_par + (I − uu)/g_perp. The weight has equal parts along and across the axis, so the step along the axis divided by the step across it is g_perp/g_par.

## Results

| Check | base | updated |
|---|---|---|
| 1. load with `rod_drag_anisotropy` | refused: "mode base: force 'rod_drag_anisotropy' is a port extension, not in Java Simbiotics; use "mode": "updated"" | refused: "mode updated: force 'rod_drag_anisotropy' is replaced by the 'dynamics' block (drag from viscosity and cell size, thermal noise from temperature, buoyant gravity from delta_rho); remove it" |
| 2. g_perp/g_par at p = 3.5 | 1.2155 (formula only; base has no such drag) | 1.2155 (g_par = 6.690, g_perp = 8.131 pN s/µm at η = 1) |
| 3. one-step ratio of the 45° rod | not run | 1.2154568319, equal to g_perp/g_par to 10 digits |

`figures/<mode>/rod_drag_anisotropy.svg` shows g_perp/g_par against the aspect ratio, with this rod marked and the old factors 1.3 and 2 as lines. Data: `data/<mode>/rod_drag_anisotropy.csv`.

## Conclusion

The force is gone from both modes, and each refusal message says why. In updated mode the anisotropy now comes from the rod's shape. For the user's rod it is 1.2155, so the old factor 1.3 overstated the sideways drag by 7 %, and Ridges' factor 2 by 65 %. The ratio grows only slowly with length: 1.28 at p = 5, 1.31 at p = 6 and 1.39 at p = 10 (figure). It never comes near 2 for bacterial shapes.

This case checks the refusal and the drag ratio in one deterministic step. The dynamic test, where a rod diffuses at T > 0 along and across its axis at kT/g_par and kT/g_perp, is in `Validation/U_updated/U02_rod_diffusion`.
