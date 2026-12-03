# F15: `rod_drag_anisotropy` (more drag across a rod than along it)

**Verdict: PASS.** In all five conditions, every cap velocity at every step matches the exact discrete-time prediction to 3×10⁻¹¹ of the terminal speed. Rods pulled at an angle drift sideways by the predicted angle without turning. The term scales with the *sum* of all `friction` constants and does nothing when there is no friction.

## Goal

`rod_drag_anisotropy` is a port extension; Ridges uses factor 2. It gives a rod friction γ along its axis and f·γ across it, a crude version of the 2:1 drag of a slender body in a viscous fluid. The test checks:
- the two drag coefficients;
- that γ is the sum of all `friction` entries;
- that spheres are unaffected;
- the consequence: a rod pulled at an angle to its axis moves partly sideways, but does not turn.

## System

`code/composite.yaml` sets up a 400 µm periodic box (no walls) containing rods of radius 0.4 and spine 2.0 with equal caps, at rest. Gravity 1.0 along −y pulls every node, and `interactions` holds the spine. In each run there are five rods at angles θ = 0, 30, 45, 60 and 90° between the axis and the pull (in the x–y plane), plus a sphere of r = 0.5, all 20 µm apart. TIME_STEP is 0.01 s and each run lasts 3 s.

| Condition | friction entries | factor |
|---|---|---|
| (a) | 5 | 1, 2, 4 |
| (b) | 2 + 3 (two entries) | 2 |
| (c) | none | 2 |

## Prediction (`world.rs::rod_drag_anisotropy`, integrator x′ = x + dt·v + dt²F/m)

Each cap (mass m_n = m/2) gets −(f − 1)·γ·v_⊥ added to the plain friction −γ·v, where v_⊥ is its velocity across the axis u. With the pull F = m_n·g, the two components relax independently and exactly:

- v_∥,n = (F_∥/γ)·(1 − q_∥ⁿ), where q_∥ = 1 − γ·dt/m_n;
- v_⊥,n = (F_⊥/(f·γ))·(1 − q_⊥ⁿ), where q_⊥ = 1 − f·γ·dt/m_n.

The terminal drift is at angle φ from the pull, with tan φ = sin θ cos θ (1 − 1/f) / (cos²θ + sin²θ/f). Both caps feel the same force, so there is no torque and the axis stays fixed. A sphere follows the plain-friction law.

## Measurement

Cap velocities are (x_{n+1} − x_n)/dt, taken from consecutive recorded steps. The recording can hold a double step because of the process-bigraph clock skip, and those gaps are left out.

## Results

| Condition | Max velocity error (/ terminal speed) | Axis change | Drift angle φ at θ = 30 / 45 / 60° |
|---|---|---|---|
| friction 5, factor 1 | 2.8e-13 | 6.7e-16 | 0 / 0 / 0 |
| friction 5, factor 2 | 2.8e-11 | 5.2e-15 | 13.90 / 18.43 / 19.11 |
| friction 5, factor 4 | 2.3e-11 | 8.7e-15 | 21.79 / 30.96 / 36.59 |
| friction 2 + 3, factor 2 | 2.8e-11 | 5.2e-15 | 13.90 / 18.43 / 19.11 (identical to friction 5) |
| no friction, factor 2 | 5.5e-13 | 1.0e-14 | 0 (free fall) |

The terminal speed along the axis is m_n·g/γ = 0.1206 µm/s. Across the axis it is 0.1206/f.

`figures/rod_drag_anisotropy.svg`: left, the drift angle against θ for each factor, engine (symbols) against formula (lines); right, the speed after 3 s against θ. Data: `data/rod_drag_anisotropy.csv`.

## Conclusion

The engine implements exactly the documented anisotropic drag. A rod in Ridges (factor 2) moves twice as easily along its axis as across it, so under a sideways push it slides lengthwise; the largest sideways deflection, 19.5°, comes near θ = 55°. Points to know:

1. **The anisotropy is tied to `friction`.** The cross-axis term is (f − 1) times the *sum* of the `friction` constants; two entries of 2 and 3 behave exactly like one entry of 5. With no `friction` force, the factor does nothing.
2. **It does not resist rotation separately.** Both caps move with the same velocity here, so this test exercises translation only. A rod spinning about its centre has cap velocities across its axis, so the same term damps rotation f times more strongly than plain friction alone. That follows from the formula but isn't measured here.
3. **Stability.** The cross-axis velocity relaxes with q_⊥ = 1 − f·γ·dt/m_n, which must stay above −1. For Ridges (γ = 5, f = 2, dt = 0.01, m_n ≈ 0.6) q_⊥ = 0.83, safe. Larger factors, larger friction, or the small masses of newly divided cells push q_⊥ towards 0 and below, where the explicit integrator overshoots: it oscillates once f·γ·dt/m_n > 1 and diverges once it passes 2.
