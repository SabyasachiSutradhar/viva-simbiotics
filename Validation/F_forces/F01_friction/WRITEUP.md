# F01: friction force

**Verdict: PASS (base).** The engine matches the exact discrete prediction to 10⁻¹³ or better in all six conditions.

**Modes.** This case runs in **base** only. `friction` is a Java force. Updated mode refuses it, because its `dynamics` block sets the drag of every node from its size; validation U01 covers drag in updated mode. Outputs are in `data/base/` and `figures/base/`.

## Goal

Check that `friction` (force −γv on every node) slows a free body exactly as the engine's integrator predicts, and that this approaches the continuous law v₀e^{−γt/m} as the timestep shrinks.

## System

`code/composite.yaml` is one `SimbioticsProcess` with a 20 µm periodic box, one sphere (r = 0.5 µm; base mass m = π·r³ = 0.3927, because Java's integer 4/3 is 1), and only the friction force. The sphere starts at v₀ = (1, 0, 0) µm/s via `initial_velocities`, and the state is recorded every step. `run_friction.py` sweeps γ ∈ {0.5, 2, 5} and dt ∈ {0.01, 0.05} s, 5 s each.

## Prediction

The engine updates a node with x′ = x + dt·v + dt²F/m, then sets v′ = (x′ − x)/dt. With F = −γv:

- v_n = v₀·qⁿ, where q = 1 − γdt/m (exact);
- x_n = dt·v₀·q(1 − qⁿ)/(1 − q). Each step moves the body by dt times the *new* velocity.

As dt → 0 this tends to v₀e^{−γt/m}. The largest departure is about (γdt/m)/(2e), and the scheme is stable only while γdt/m < 2.

## Results (base)

The engine mass is 0.3926990817 = π·r³ (check PASS).

| γ | dt (s) | γdt/m | Max error vs discrete: v / v₀ | Max error vs discrete: x / x_end | Max departure from e^{−γt/m} | Predicted (γdt/m)/(2e) |
|---|---|---|---|---|---|---|
| 0.5 | 0.01 | 0.0127 | 3.5e-14 | 7.1e-14 | 2.35e-3 | 2.34e-3 |
| 2 | 0.01 | 0.0509 | 7.1e-15 | 1.7e-14 | 9.57e-3 | 9.37e-3 |
| 5 | 0.01 | 0.127 | 4.2e-15 | 1.5e-13 | 2.47e-2 | 2.34e-2 |
| 0.5 | 0.05 | 0.0637 | 4.0e-15 | 1.1e-14 | 1.20e-2 | 1.17e-2 |
| 2 | 0.05 | 0.255 | 6.9e-16 | 1.1e-15 | 5.25e-2 | 4.68e-2 |
| 5 | 0.05 | 0.637 | 6.2e-17 | 6.1e-16 | 1.66e-1 | 1.17e-1 (first order only) |

`figures/base/friction_decay.svg`: left, the engine (symbols) against e^{−γt/m} (lines); right, the finite-dt departure. Data: `data/base/friction_trajectories.csv`, `data/base/friction_summary.csv`.

## Conclusion

Friction is implemented exactly as documented: one factor (1 − γdt/m) per step. Two points for anyone using the engine:

1. **The timestep sets how accurate drag is.** With γdt/m ≈ 0.05, as in the biofilm model's settings, velocities depart from continuous damping by about 1%. That's harmless for overdamped motion, but don't read velocities to better than that.
2. **There's a floor on how small a velocity can be resolved.** Velocity is recomputed as Δx/dt, so once it falls below rounding in x (about 10⁻¹⁶·|x|/dt), it reads as rounding noise. This is the plateau near 10⁻¹⁴ in the figure; it has no physical effect.

## Note on the method

process-bigraph keeps its own floating-point clock and occasionally skips one process update at a chunk boundary (first seen at t = 0.1 with interval 0.01). That makes the number of chunks differ from the number of engine steps, so `valkit.record` labels every snapshot with the engine's own `step` count and time. This is a property of the composite driver, not of the engine.
