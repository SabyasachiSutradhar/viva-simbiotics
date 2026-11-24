# Validation 2 — Boundary conditions

## Goal

Quantify what each of the seven boundary kinds implemented in the port
actually does to a diffusing cell, and show that each one matches the
behaviour its name implies. Boundary conditions are easy to get subtly wrong
and hard to notice, so the aim was to find a *quantitative* signature for each
kind rather than to eyeball trajectories.

## Method

**Model.** 500 spherical cells of radius 1 µm, independently diffusing in a
40 µm cube. Forces: `brownian` (*B* = 3.0) and `friction` (*c* = 2.0) only.
Cell–cell collisions are switched **off**, so the cells are 500 independent
replicas of the same single-cell experiment and the ensemble average is an
average over realisations, not a many-body result. Run for 1500 s; the same
model is run once per boundary kind, with all six faces set to that kind.

**Quantification.** Three observables, each chosen to discriminate a different
failure mode:

1. **Coordinate range** over the whole run — where the cells are actually
   allowed to be. This is the direct test of containment.
2. **Mean squared displacement from the origin**, ensemble-averaged. Its
   long-time behaviour separates the three regimes.
3. **Population and wrap-event counts** — for the counting and absorbing
   kinds, which change the number of cells or record crossings.

**Predictions.** With *D* = *B*²/(6*c*²) = 0.375 µm²/s (validation 1):

* **Free / open.** MSD → 6*Dt* = 3375 µm² at 1500 s.
* **Reflecting (`solid`).** Cells are confined to the accessible side
  *L* = box − 2*r* = 38 µm. A uniform distribution in a cube of side *L*,
  measured from the centre, gives the plateau

      MSD_3D = 3 · L²/6 = L²/2 = 722 µm²

* **Periodic (`cyclical`).** The *unwrapped* displacement must be
  indistinguishable from free diffusion, 3375 µm², while the wrapped
  coordinate stays inside ±20 µm. The number of wrap events is a direct
  count of boundary crossings.
* **Absorbing (`no_return`).** Survivors decay exponentially. For a cube of
  side *L* the survival probability is the product of three 1-D solutions,

      S(t) = [ (8/π²) Σ_{n odd} n⁻² exp(−n²π²Dt/L²) ]³

  with asymptotic rate 3π²D/L² = 0.00769 s⁻¹.

## Results

| boundary | coordinate range (µm) | population | MSD at 1500 s | vs prediction |
|---|---|---|---|---|
| `solid` | [−19.00, 19.00] | 500 → 500 | 731.2 | +1.3 % of *L*²/2 |
| `friction` | [−19.64, 19.78] | 500 → 500 | 741.0 | +2.6 % of *L*²/2 |
| `cyclical` | [−20.00, 20.00] | 500 → 500 | 3353.4 (unwrapped) | −0.6 % of 6*Dt*; 13 306 wraps |
| `cyclical_counting` | [−20.00, 20.00] | 500 → 500 | 3353.4 (unwrapped) | −0.6 %; 13 306 wraps |
| `inactive` | [−126.18, 124.72] | 500 → 500 | 3351.7 | −0.7 % of 6*Dt* |
| `bactostat` | [−126.18, 124.72] | 500 → 500 | 3351.7 | −0.7 % |
| `no_return` | [−18.98, 19.00] | 500 → 0 | n/a (all absorbed) | — |

Figures: `figures/fig1_boundary_msd.svg` (MSD per boundary kind against the
three predicted regimes) and `figures/fig2_boundary_distributions.svg`
(coordinate histograms and the absorbing-wall survival curve).

## Conclusion

Every boundary kind behaves as its name implies, and each prediction is met:

1. **`solid` is exactly reflecting.** The range is ±19.00 µm — precisely
   box/2 − *r*, i.e. the sphere's *surface* is what reflects, not its centre.
   The MSD plateau is 1.3 % above *L*²/2, consistent with the ensemble not
   being perfectly uniformly mixed at 1500 s.

2. **`friction` is a *soft* wall.** It is the only containing boundary whose
   range exceeds the geometric limit (−19.64 to +19.78 µm rather than ±19.00),
   confirming the implementation's note that a cell may sink into a friction
   surface before being pushed back; the measured penetration here is
   0.64–0.78 µm, well inside the 3 µm the implementation allows. Its MSD
   plateau is correspondingly 2.6 % high. This matters in practice: a `friction` floor is not a hard
   constraint, so any measurement of a surface-attached layer's thickness
   carries that penetration depth as a systematic error.

3. **`cyclical` is correct and loses nothing.** Unwrapped MSD is within 0.6 %
   of free diffusion, so the periodic image bookkeeping introduces no spurious
   displacement. `cyclical_counting` is byte-for-byte identical in both MSD and
   wrap count (13 306), confirming that counting is a pure observer and does
   not perturb dynamics.

4. **`inactive` and `bactostat` are genuinely open.** Cells leave the domain
   freely (range ±126 µm, more than three box widths) and the MSD matches free
   diffusion. The two are dynamically identical, again confirming that
   bactostat's counting does not perturb the trajectory.

5. **`no_return` is absorbing.** All 500 cells were removed within 1500 s, and
   the range never exceeds the geometric ±19.00 µm, so removal happens exactly
   at the wall.

**One analysis caveat, worth recording.** For the absorbing wall, an MSD over
*surviving* cells is biased: the survivors are preferentially those that stayed
near the centre, so the apparent MSD *falls* as the population dies. The script
therefore returns NaN once fewer than 25 cells remain, and the figure is
annotated accordingly. The survival curve, not the MSD, is the correct
observable for an absorbing boundary.
