# F03: gravity

**Verdict: PASS.** Free fall matches the exact discrete prediction to 10⁻¹¹ or better, and bodies settle on the floor exactly at y_min + r. Along the way this exposed a Java-inherited quirk in how rods are placed (see below).

## Goal

Check four things:
- `gravity` pulls each node down with m_node·g;
- a body falling against friction follows the integrator's exact path to the terminal velocity m_node·g/γ;
- it comes to rest on a solid floor at y_min + r;
- a rod's two end nodes each carry half its mass, so it falls level with its spine intact.

## System

`code/composite.yaml`: a 20 µm box with y from −10 to 10, a solid floor and ceiling, and periodic x and z. Forces are `gravity`, `friction` (γ = 2) and `interactions` (applies the spine bond). Each body is released at rest at y = 8, with TIME_STEP 0.01 s, recorded every 0.5 s until settled. The cases are:
- a sphere, r = 0.5 (m = 0.5236), with g ∈ {0.1, 1, 10};
- a rod (radius 0.4, spine 2.0, m = 1.2064) lying along x, with g = 1.

## Prediction

Per node of mass m_n: v′ = q·v − g·dt, with q = 1 − γdt/m_n. From rest this gives
- v_n = v_∞(1 − qⁿ), with v_∞ = −m_n·g/γ;
- y_n = y₀ + dt·v_∞[n − q(1 − qⁿ)/(1 − q)].

This holds until the node reaches y_min + r; the solid wall then clamps it there.

## Results

| Body | g | m_node | Predicted v_∞ (µm/s) | Measured before contact | Max fall error / drop | Rest error | Rod tilt |
|---|---|---|---|---|---|---|---|
| Sphere | 0.1 | 0.5236 | −0.02618 | −0.02618 | 1.3e-11 | 0 | — |
| Sphere | 1 | 0.5236 | −0.26180 | −0.26180 | 8.5e-13 | 0 | — |
| Sphere | 10 | 0.5236 | −2.61799 | −2.61799 | 3.6e-15 | 0 | — |
| Rod | 1 | 0.6032 (= m/2) | −0.30159 | −0.30159 | 8.3e-13 | 0 | 0 |

`figures/gravity_fall.svg` shows height against time, engine (symbols) against prediction (lines). Data: `data/gravity_summary.csv` and `data/gravity_trajectories.csv`.

## Conclusion

Gravity acts per node with that node's mass, and a rod's mass is split equally between its caps. So a rod falls slightly faster than a sphere of equal *total* mass at the same per-node friction (v_∞ = (m/2)·g/γ per node). Settling is exact, with no bounce and no sinking into the floor.

## Finding: rods placed through `cells` get unequal caps (inherited from Java)

In the first run the rod settled **tilted**: one cap at y = −9.600 and the other at −9.624. It wasn't moving; the second cap had radius **0.3759** instead of 0.4. `morphology.rs:208` gives a new rod's second cap a random diameter, d·(1 ± INITIAL_VOLUME_VARIATION/2), with the default variation 0.2. That copies Java ("Java varies only the child sphere's diameter (not its mass)"). Each cap then rests exactly at y_min + its own radius, so the floor is behaving correctly.

- **Kept as is**, as a Java quirk to revisit later. The rod validations set `INITIAL_VOLUME_VARIATION: 0`.
- **Every placement path does it**: the spec's `cells` list, `populations`, and `World.spawn_oriented` all leave the second cap varied (checked: 20 of 40 caps varied for 20 rods from `populations`).
- **Growth does not reset it, but division does.** Both daughters get caps at the nominal radius.
- **Effect on the biofilm model is brief.** In `biofilm_bacillus_SiteBonds_Ridges.py`, the five seed cells start with second caps of 0.360–0.434 µm. All of them are back to 0.4 after their first division: at 900 s, 10 cells, every cap at 0.4. After that the colony is uniform.
- **Who is affected:** any model with non-dividing rods, or the first generation of any rod model, has one cap up to 10% thinner or thicker. That changes contact distances, bond rest lengths at that cap, and how a rod sits on a surface.
