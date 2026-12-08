# F03: gravity

**Verdict: PASS in both modes.**
- **base (5 checks):** free fall matches the exact discrete prediction to 10⁻¹¹ or better, and bodies settle on the floor exactly at y_min + r.
- **updated (6 checks):** the buoyant weight gives the predicted terminal velocity in the very first step (to 10⁻¹³), a rod falls 1.22 times faster along its axis than across it, and a tilted rod drifts sideways exactly as the slender-body mobility says.

Along the way the base run exposed a Java-inherited quirk in how rods are placed (see the finding below).

## Goal

**base** (Java `gravity` force, mass × constant). Check four things:
- `gravity` pulls each node down with m_node·g;
- a body falling against friction follows the integrator's exact path to the terminal velocity m_node·g/γ;
- it comes to rest on a solid floor at y_min + r;
- a rod's two end nodes each carry half its mass, so it falls level with its spine intact.

**updated** (buoyant weight from the `dynamics` block; the `gravity` force is refused). Check:
- each node is pushed down by Δρ·V·g·10⁻⁶ pN, with V its own volume (a sphere, or half of a rod);
- there is no mass, so the terminal velocity is reached in the first step;
- a rod's end nodes move with the slender-body mobility, faster along the axis than across it;
- bodies come to rest on the floor, and an upright rod squeezes its spine by the predicted amount.

## System

`code/composite.yaml`: a 20 µm box with y from −10 to 10, a solid floor and ceiling, and periodic x and z. Each body is released at rest at y = 8 (a rod: its centre), with TIME_STEP 0.01 s, recorded every 0.5 s until settled.

**base:** forces `gravity`, `friction` (γ = 2) and `interactions` (the spine bond).
- a sphere, r = 0.5 (m = π·r³ = 0.3927; Java's integer 4/3 is 1), with g ∈ {0.1, 1, 10};
- a rod (radius 0.4, spine 2.0, m = π·r²·(r + L) = 1.2064) lying along x, with g = 1.

**updated:** forces `interactions` only; `dynamics` with viscosity η = 10⁻³ pN·s/µm² (water), temperature 0 (no noise), g = 9.81 m/s².
- a sphere, r = 0.5, with Δρ ∈ {100, 300, 1000} kg/m³;
- a rod (radius 0.4, spine 2.0), Δρ = 300, with its axis along x (across the fall), along y (along the fall) and at 45° in the x–y plane.
- INTERNAL_SPRING_CONSTANT is 0.1 for these rods. The updated stability rule needs dt < γ_min/k: in water the smallest end-node drag is 6.7·10⁻³, so k must be below 0.67 at dt = 0.01 (the Java default 200 would need dt < 3·10⁻⁵ s). A rod that falls uniformly does not load its spine, so k only matters for the upright rod at rest.

## Prediction

**base**, per node of mass m_n (sphere m_n = m, rod m_n = m/2): v′ = q·v − g·dt, with q = 1 − γdt/m_n. From rest this gives
- v_n = v_∞(1 − qⁿ), with v_∞ = −m_n·g/γ;
- y_n = y₀ + dt·v_∞[n − q(1 − qⁿ)/(1 − q)].

This holds until the node reaches y_min + r; the solid wall then clamps it there.

**updated**, x′ = x + dt·M·F with no memory:
- The weight of a node is F = −Δρ·V·g·10⁻⁶ ŷ pN. V = (4/3)πr³ for a sphere, and (πr²L + (4/3)πr³)/2 for each rod end node (half the rod).
- Terminal velocity, from the first step on: a sphere moves at F/(6πηr). A rod end node with axis u moves at (F·u)u/g_∥ + (F − (F·u)u)/g_⊥, with g_∥, g_⊥ of one end node from `valkit.rod_cap_drag` (here g_∥ = 6.690·10⁻³, g_⊥ = 8.131·10⁻³ pN·s/µm).
- So x_n = x₀ + n·dt·v until the first contact.
- At rest every node that touches the floor sits at y_min + r. The upright rod's upper cap presses the spine until k(L − d) = F(d), where F(d) = c(πr²d + (4/3)πr³)/2 and c = Δρ·g·10⁻⁶ (the node volume follows the current spine length). So d = (L − c(4/3)πr³/(2k)) / (1 + cπr²/(2k)).
- The 45° rod tips over and lies flat: both caps at y_min + r, spine d = L.

## Results (base)

| Body | g | m_node | Predicted v_∞ (µm/s) | Measured before contact | Max fall error / drop | Rest error | Rod tilt |
|---|---|---|---|---|---|---|---|
| Sphere | 0.1 | 0.3927 | −0.01963 | −0.01963 | 1.2e-11 | 0 | n/a |
| Sphere | 1 | 0.3927 | −0.19635 | −0.19635 | 1.0e-12 | 0 | n/a |
| Sphere | 10 | 0.3927 | −1.96350 | −1.96350 | 7.9e-14 | 0 | n/a |
| Rod | 1 | 0.6032 (= m/2) | −0.30159 | −0.30159 | 8.3e-13 | 0 | 0 |

The sphere's engine mass is 0.3926990817 = π·r³. `figures/base/gravity_fall.svg` shows height against time, engine (symbols) against prediction (lines). Data: `data/base/gravity_summary.csv` and `data/base/gravity_trajectories.csv`.

## Results (updated)

| Body | Δρ (kg/m³) | Node weight (pN) | Predicted v (µm/s) | First-step error (rel.) | Fall error / drop | At rest |
|---|---|---|---|---|---|---|
| Sphere | 100 | 5.137e-4 | (0, −0.05450) | 3.7e-13 | 2.5e-13 | on the floor, error 0 |
| Sphere | 300 | 1.541e-3 | (0, −0.16350) | 1.7e-13 | 7.3e-14 | error 0 |
| Sphere | 1000 | 5.137e-3 | (0, −0.54500) | 4.9e-14 | 2.0e-14 | error 0 |
| Rod across (axis x) | 300 | 1.874e-3 | (0, −0.23045) | 3.9e-14 | 2.9e-14 | both caps error 0; spine 2.00000000 |
| Rod along (axis y) | 300 | 1.874e-3 | (0, −0.28010) | 8.8e-14 | 5.1e-14 | lower cap error 0; spine 1.98139961 (predicted 1.98139961) |
| Rod at 45° | 300 | 1.874e-3 | (−0.02483, −0.25527) | 1.1e-13 | 4.4e-14 | lies flat, caps error 0; spine 2.00000000 |

`figures/updated/gravity_fall.svg`: left, the height of the lowest node against time, engine against x₀ + n·dt·M·F; right, the cap paths of the three rods, with start and rest positions. Data: `data/updated/gravity_summary.csv` and `data/updated/gravity_trajectories.csv`.

## Conclusion

**base.** Gravity acts per node with that node's mass, and a rod's mass is split equally between its caps. So a rod falls slightly faster than a sphere of equal *total* mass at the same per-node friction (v_∞ = (m/2)·g/γ per node). Settling is exact, with no bounce and no sinking into the floor.

**updated.** The buoyant weight is Δρ·V·g·10⁻⁶ pN per node, with a rod's volume split equally between its end nodes. With no mass, a body moves at its terminal velocity from the first step. Rods fall 1.22 times faster along their axis than across it (g_⊥/g_∥ for this short rod; the long-rod limit is 2). A tilted rod therefore drifts sideways while it sinks, here at about a tenth of its sinking speed, and then tips over and lies flat. Settling is exact, and an upright rod rests on a spine shortened by its own weight, exactly as predicted.

## Finding: rods placed through `cells` get unequal caps (inherited from Java)

In the first run the rod settled **tilted**: one cap at y = −9.600 and the other at −9.624. It wasn't moving; the second cap had radius **0.3759** instead of 0.4. `morphology.rs:208` gives a new rod's second cap a random diameter, d·(1 ± INITIAL_VOLUME_VARIATION/2), with the default variation 0.2. That copies Java ("Java varies only the child sphere's diameter (not its mass)"). Each cap then rests exactly at y_min + its own radius, so the floor is behaving correctly.

- **Kept as is**, as a Java quirk to revisit later. The rod validations set `INITIAL_VOLUME_VARIATION: 0`.
- **Every placement path does it**: the spec's `cells` list, `populations`, and `World.spawn_oriented` all leave the second cap varied (checked: 20 of 40 caps varied for 20 rods from `populations`).
- **Growth does not reset it, but division does.** Both daughters get caps at the nominal radius.
- **Effect on the biofilm model is brief.** In `biofilm_bacillus_SiteBonds_Ridges.py`, the five seed cells start with second caps of 0.360–0.434 µm. All of them are back to 0.4 after their first division: at 900 s, 10 cells, every cap at 0.4. After that the colony is uniform.
- **Who is affected:** any model with non-dividing rods, or the first generation of any rod model, has one cap up to 10% thinner or thicker. That changes contact distances, bond rest lengths at that cap, and how a rod sits on a surface.
