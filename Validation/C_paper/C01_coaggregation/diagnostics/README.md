# Diagnostics: why the port appeared to need K_E ~ 8.75x smaller than the scripts

These are the runs that resolved the discrepancy. Columns are
`t_min, od, od_norm, bonds` (the `fig5a_*` pair omits `bonds`).
`od_norm` is OD divided by its own t=0 value, so 1.0 is the start.

The conclusion: it was not a port bug. The engine is faithful; the model I fed
it was wrong, because I took constants from the Java case-study scripts instead
of from the paper's Table 3.

## What each file shows

| file | setup | result | what it rules in or out |
|---|---|---|---|
| `fig5a_conditions_KE35_rE3.5_1x.csv` | the paper's own Fig 5(a) conditions: 1.0x density, K_E 35, r_E 3.5 | falls to 0.094 by 180 min, where the figure shows roughly a 24% drop over 300 | the over-aggregation is NOT specific to my Fig 5(e) setup |
| `fig5a_conditions_KE35_rE3.5_ninth-density.csv` | same, at 1/9 the density | tested whether a 9x dilution reconciles K_E 35 with the figure | density alone does not explain it |
| `tab3grav_gordonii_KE35.csv` | Table 3 gravity 0.0002 (no sedimentation), scripts' K_E 35 | 0.346 by 80 min | gravity is NOT the explanation: still far too strong |
| `tab3grav_oris_KE38.csv` | same, K_E 38 | 0.326 by 70 min | as above |
| `tab3grav_gordonii_KE60.csv` | same, K_E 60 | 0.267 by 70 min | as above |
| `asWritten_KE0_mono_grav0.1.csv` | `COAGGREGATION_mixed.java` EXACTLY as written: all per-pair K = 0, gravity 0.1 | **0.682 at 300 min, against the digitized paper value 0.622** | the monoculture decay is pure sedimentation |
| `asWritten_KE0_mixed_grav0.1_KS60.csv` | same, plus the specific interaction at K_S 60 | 0.342 by 100 min, too strong | K_S 60 over-aggregates once the cells are also settling |

## The root cause

`COAGGREGATION_mixed.java` never assigns `strep_strep_k`, `actino_actino_k` or
`actino_strep_k`. They are declared in `NonSpecific.java` with no initializer, so
Java defaults them to 0.0, and `getForce` overwrites `spring_constant` with that
zero for every species pair. **The Fig 5(e) model therefore has no non-specific
attraction at all.** Its monoculture OD decay comes entirely from sedimentation
under the script's gravity of 0.1, which carries a cell 353 um in 300 min in a
182 um column.

Fitting K_E around 4 (see `../fig5e/`) was compensating for an attraction that
should not have been in the model. The sweep scripts that produced Fig 5(a) DO
set `strep_strep_k`, to 10, 20 or 30 - never to 35.

## Port paths verified faithful line-by-line against the Java source

`NonSpecific.getForce` (including `range = range_factor * radius`, the id guard,
`k/d^2 - k/range^2`, the `min(r)*dt` force floor and the `p_adhesion * dt` draw),
`Spectrophotometer.automate`, `Brownian.getForce`, `Matrix.randomNoise`,
`Gravity.getForce`, and `Matrix.normalize`'s zero-vector guard.

## Method note

An earlier probe appeared to rule gravity out by comparing 0.1 / 0.001 / 0.0002
over 10 simulated minutes, which all gave about 47%. That probe was too short:
sedimentation has a ~150 min timescale here, so 10 minutes cannot see it. Probe
windows must cover the timescale of the process being tested.
