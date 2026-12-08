# C01 - Bacterial coaggregation in a fluid (Naylor et al. 2017)

## Goal
Check that the Rust port, in base mode (Java Simbiotics), reproduces the
single-species aggregation sweep of Naylor et al. 2017 (ACS Synth Biol 6:1194).
The ground truth is the authors' own Java sweep scripts:

- `simbiotics-1.1/src/simbiotics/library/models/casestudies/coaggregation/tests/sweep/COAGGREGATION_nk{10,20,30}_r{3p5,4}.java`
- `.../tests/density_sweep/COAGGREGATION_nk{..}_r{..}_d{0p5,4}.java`

The runs read the optical density (OD) with the engine's port of the Java
OD600Exporter, which is what those scripts recorded. The results are compared
with the trends the paper states for Fig 5a and Fig 5d/e. Base mode only
(`MODES = ("base",)`).

## System: exactly what the scripts define
All 18 scripts are identical except for K, the range factor and the cell count.

| Java script | Engine |
|---|---|
| `defineWorldSize(182, 182, 182)` | `domain` 182^3 (FULL scale) |
| CyclicalBoundary on X and Z; Y not set | x, z `cyclical`; y `solid` on both faces (Java's default `SolidBoundary`) |
| TIME_STEP 0.01, COLLISION_SPRING_CONSTANT 80, SPAWN_BOUNDARY_MARGIN 0 | same constants |
| `StandardPhysics(Collisions, Gravity(0.1), Interactions, Brownian(2.0), Friction(2))` | forces `collisions`, `gravity` 0.1, `interactions`, `brownian` 2.0, `friction` 2.0 |
| `SpecificInteraction(a-b, SpringMechanism(60, 20))` | mechanism k 60, rate 20 (inert: one species, adhesin_a only) |
| `NonSpecific`: p_adhesion 100, range_factor 3.5 or 4, strep_strep_k = K | behaviour `non_specific`, same values; `spring_constant` 0 (never set in Java, overwritten per pair) |
| `CellSpecies("strep", ..., Sphere(1.0), "non_specific", "aggregate_a")` | species `strep`, diameter 1.0, behaviours non_specific then cell_adhesion |
| `definePopulation("strep", 10000)`; d0p5 5000; d4 40000 | populations 10,000 / 5,000 / 40,000 |
| runs until t > 36000 s | FULL: 36,000 s |

`Sphere(1.0)` is a diameter: `Sphere(double birth_diameter, Color)`. Its mass
is first set to 1 and then recomputed by `setDiameter` as (4/3 -> 1, integer
division) pi r^3 = 0.393. This is exactly the engine's base mass, so r = 0.5 um
and gravity pulls each cell with -m g = -0.039.

The interaction range is range_factor x r, which is 1.75 or 2.0 um centre to
centre. Table 3 uses 3.0, which is 1.5 um.

**Controls** (not in the scripts, both at 1x):
- K 0, which gives sedimentation only;
- K 30, R 4 with gravity 0, which gives aggregation only.

### Scales
- **FULL** (`--full`, not run here): the scripts exactly, 182^3 box, 36,000 s, samples every 60 s. Runs one condition at a time, using all cores as engine threads.
- **QUICK** (default, run here): a 24 x 182 x 24 um column, periodic in x and z. The height and density are Java's, so the sedimentation time is kept. That gives 87 / 174 / 696 cells for 0.5x / 1x / 4x. Runs 7200 s, samples every 120 s, 5 workers x 1 engine thread.

Two scale effects of QUICK:
- The light crosses 24 um of liquid instead of 182 um, so absolute ODs are about 7.6 times smaller. That is why the relative drop is compared.
- Only 2 of Java's 10 simulated hours are run.

## Method
**Primary measure: OD600.** This is `World.optical_density(0.2, 0.2)`, a port of `Spectrophotometer.automate()`:
- light rays every 0.2 um on the x-y face, travelling along z;
- a ray is blocked if it passes inside a cell's disc;
- OD = ln(1 / mean over y-rows of the transmitted fraction).

"Falls faster" means a larger time-averaged relative drop, <1 - OD(t)/OD(0)>.

**Secondary measures:**
- single-cell fraction (cluster = centres closer than 1.1 (r_i + r_j));
- mean cluster size;
- fraction of cells within 5 um of the floor;
- sinking speed of clustered cells against single cells.

Sinking speed is the y displacement over one sample interval, for cells that
start more than 40 um above the floor. A cell cannot reach the floor from there
in one interval (drift 2.4 um plus 5 x 6.3 um Brownian spread).
- Clustered cells are cells in a cluster at both ends of the interval, in the aggregating runs.
- Single cells are taken from the K 0 control, where no cell aggregates, so there is no selection bias.

A first version also cut on the end height. That biased the single cells,
which diffuse widely, towards slow sinking (0.0156 against 0.0196 um/s), and
made P3 pass by mistake. It was fixed and rerun.

### Claims tested
| Id | Paper claim | Test |
|---|---|---|
| P1 | Fig 5a text: "as K_E is increased the rate at which aggregates form increases" | <dOD> K10 < K20 < K30 at 1x, for both ranges |
| P2 | Fig 5d/e text: aggregation rate grows with population density | <dOD> 0.5x < 1x < 4x for each of the 6 (K, R) |
| P3 | "large clusters tend to sink faster ... leading to a decrease in the OD600 reading" | clustered cells sink more than 1.2 times faster than single cells |
| P4 | not a paper claim; the second axis of the scripts | <dOD> R 4 > R 3.5 at each K, 1x |

**Not testable with these scripts:**
- "no aggregation at K_E <= 30", "irregular at about 35" and "saturates above 50". Fig 5a used K_E 25-50 at range 3.0; the scripts only go to K 30, at range 3.5 or 4. The onset is reported instead.
- All specific and mixed-population claims (Fig 5b/c, the mixed curves of 5e). The scripts are single-species.

### Engine expectations (from the base update rule)
- **Noise.** Brownian(2.0) is uniform in [-2, 2]/sqrt(dt) on each component. With friction 2 this gives D = K_R^2/(6 K_F^2) = 0.167 um^2/s and kT_eff = 0.333.
- **Onset.** The NonSpecific well is 0.177 K deep at R 3.5 and 0.243 K deep at R 4. So U/kT_eff runs from 5.3 (K 10, R 3.5) to 21.8 (K 30, R 4). All six (K, R) should aggregate, faster at larger K and R.
- **Sinking.** Every cell carries its own friction and gravity, and the model has no hydrodynamics. A cluster of n cells therefore drifts at n m g / (n K_F) = 0.0196 um/s, the same as a single cell. P3 is expected to fail. A direct check gave 0.0198 +- 0.0019 um/s for 256 free single cells.
- **Sedimentation alone** brings a cell down the 182 um box in about 9300 s. The settled layer is D/v = 8.5 um thick.

## Results (base mode, QUICK)
The run took 8800 s wall (2 h 27 min), on a machine fully loaded by the
validation suite running at the same time (CPU time about 15,800 s). The
696-cell 4x runs took 4000-5000 s each and set the wall time. On an idle
machine the sweep should take roughly 30 to 40 min.

| Check | Verdict | Numbers |
|---|---|---|
| P1 OD falls faster with larger K (1x) | PASS | R 3.5: 0.487 < 0.512 < 0.550; R 4: 0.544 < 0.581 < 0.603 |
| P2 OD falls faster with density | PASS | all 6 (K, R) ordered 0.5x < 1x < 4x (table below) |
| P3 clusters sink faster than single cells | **FAIL** (as the update rule predicts) | clustered 0.0195 um/s (125,447 cell-intervals) vs single 0.0205 um/s (4,229), ratio 0.95; update rule 0.0196 for both |
| P4 larger range speeds aggregation (1x) | PASS | R 4 vs R 3.5: 0.544 vs 0.487, 0.581 vs 0.512, 0.603 vs 0.550 |

**OVERALL: FAIL** (3 pass, 1 fail). The failure is the paper's sinking
mechanism, which the model cannot produce. It is not a mismatch between the
port and Java.

Time-averaged OD drop <dOD> (OD(0) = 0.0154 / 0.0310 / 0.124 for 0.5x / 1x / 4x):

| K, R | 0.5x | 1x | 4x |
|---|---|---|---|
| 10, 3.5 | 0.380 | 0.487 | 0.626 |
| 10, 4 | 0.421 | 0.544 | 0.675 |
| 20, 3.5 | 0.428 | 0.512 | 0.704 |
| 20, 4 | 0.496 | 0.581 | 0.742 |
| 30, 3.5 | 0.449 | 0.550 | 0.746 |
| 30, 4 | 0.521 | 0.603 | 0.774 |

**Controls at 1x:**

| Run | <dOD> | Single fraction at 120 min |
|---|---|---|
| Gravity only (K 0) | 0.041 | 0.95 |
| Aggregation only (K 30, R 4, gravity 0) | 0.505 | 0 |
| Both (K 30, R 4) | 0.603 | 0 |

**Onset.** Every K aggregates. At K 10 the single fraction is 0.006 at 120 min for both ranges. Most single cells are gone within about 10 min at 1x (K 10, R 3.5 is slowest, at about 30 min). The K 0 control stays at 0.95.

Figures:
- `figures/base/coaggregation_od600.svg`: OD(t) per density (cf. Fig 5a, 5e), the single-cell fraction, <dOD> against K / density / range, and the fraction on the floor.
- `figures/base/coaggregation_snapshots.svg`: x-y projections (the OD light path) at 0 and 120 min.

Data: `data/base/timeseries.csv`, `summary.csv`, `snapshots.csv`, `checks.csv`.

## Conclusion
**The trends match.** The OD falls faster with larger K (P1), with higher density (P2), and with the larger range (P4), at every point of the script grid.

**Onset.** The engine aggregates at every K in the scripts, including K 10. That agrees with the update-rule estimate: the well is at least 5 kT_eff deep. The paper reports no aggregation at K_E <= 30, but at range 3.0, which these scripts do not use. The earlier Table 3 run (below) shows the same thing at range 3.0: onset near K_E 10-20.

**What drives the OD drop.**
- At 1x, aggregation alone (gravity 0) gives most of the drop: 0.505 against 0.603 with both. The drop comes from cells shadowing each other inside compact clusters.
- Sedimentation of single cells alone gives only 0.041.
- Gravity adds to the drop by gathering the clusters on the floor, where they overlap in projection.
- Clusters do not sink faster per cell than single cells (P3), as the update rule predicts. The paper's explanation, that large clusters sink faster, cannot hold in this model, because it has no hydrodynamic coupling. This applies equally to the Java code the port copies.

## Findings carried over from the Table 3 run (secondary)
`code/table3_sweep.py` (not run by run_all) with `composite_table3.yaml`. Its
outputs are in `data/base/table3/` and `figures/base/table3/`.

It ran Table 3's values in a 100 um cube at 1x = 803 cells (8.0e-4 /um^3), for 3600 s:
- Brownian 2.2, gravity 0.0002, range 3.0, K_E 0-70;
- a mixed population with specific bonds.

Results (3 of 5 paper claims passed):
- The single-cell fraction at 60 min was 0.090 at K_E 25 and 0.035 at K_E 30. The paper says there is no aggregation at K_E <= 30, so this FAILS.
- K_E 35 was not more irregular than K_E 50 (cluster-size CV 0.56 against 0.61). FAIL.
- The rate saturated above 50 (r60/r50 = 1.01).
- Non-specific forces sped up coaggregation (3.5e-3 against 1.3e-3 /s).
- The rate rose with density.

**Table 3 against the Java case study.** Table 3 gives K_S 6-7 and P_S 0.1-10.
The Java case study `COAGGREGATION_mixed.java` uses `SpringMechanism(60, 20)`.
With K_S 7 and P_S 10 the engine forms no lasting bonds (single fraction 1.00),
so Table 3's K_S unit is probably 10 times the code's.

**The mixed Java script has its non-specific force off.** `COAGGREGATION_mixed.java`
sets `spring_constant` 35 / 38, but never sets `actino_actino_k`,
`actino_strep_k` or `strep_strep_k`, which default to 0. NonSpecific's
"TEMPORARY" block overwrites `spring_constant` with those per-pair values for
species named "actino" and "strep". So in Java's mixed run every non-specific
force was 0, apart from the min(r) dt floor on a zero vector. The port departs
from Java here: it defaults the per-pair constants to `spring_constant`.
