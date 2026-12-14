# F18: the separation between two cells as a readout of EPS

**Mode:** updated only. `eps_capsule` is a port extension and base mode refuses it.
**Result:** 26/26 checks pass.

## Goal

Cells secrete EPS, the matrix sits between them, and the distance they settle
at is what that matrix looks like from outside. This case asks whether the
separation really is that readout, quantitatively. Not merely whether more EPS
pushes cells further apart, but whether a measured separation can be inverted
back to the EPS the cells carry, and over what range that inversion is worth
trusting.

The engine's claim (`crates/simbiotics-core/src/capsule.rs`) is

```
A      = 2 pi r L + 4 pi r^2          the cell's own surface
sigma  = E / A                        EPS per unit surface
r_eps  = r_max sigma^h / (half^h + sigma^h)
d      = R_eff_a + R_eff_b = 2 r + r_eps(sigma_a) + r_eps(sigma_b)
```

where `d` is the centre distance of two spheres or the axis-to-axis distance of
two parallel rods. Note what the claim does **not** say: it says nothing about
mass, drag or weight, and check 5 is there to hold it to that silence.

## Method

Two cells of radius 0.4 um, the radius the Ridges biofilm model uses, in a
40 um solid box. The capsule has `r_max` 0.3 um, half-density 2.0, hill 1 and a
soft spring `k_eps` 5 pN/um, sitting under the stiff body contact at k = 100.
Viscosity 1.0 pN s/um^2 gives a drag of 7.54 pN s/um, so the shell spring
relaxes in tau = 1.51 s and the stability bound dt < gamma/k = 0.0754 s leaves
the chosen TIME_STEP of 0.01 s with room to spare.

Each deterministic case is relaxed until the fastest node is slower than
1e-7 um/s, then the separation is read. Every prediction is evaluated in numpy
from the closed form above; no engine quantity is ever used to predict another
engine quantity.

## Results

### The law, and the inversion (checks 1, 9)

Across three decades of EPS surface density, from sigma 0.05 to 200, the
measured separation follows `2r + 2 r_eps(E/A)` to within 1e-7 um. The shell
approaches but does not reach `r_max`: at sigma = 200 the pair sits 5.94e-3 um
short of the 1.400 um asymptote, which is exactly the Hill tail
`2(r_max - r_eps(200))`. Two parallel rods of 2 um spine fall on the same
curve once the barrel is included in the area, so the law is a statement about
surface density and not about shape.

Inverting a measured separation back to sigma recovers it to 1.1e-5 relative
error over the whole sweep.

**This is better than it looks, and the write-up should not leave it there.**
The inversion is genuinely ill-conditioned as the shell saturates, because
`sigma = half r_eps / (r_max - r_eps)` has derivative
`half r_max / (r_max - r_eps)^2`, which diverges. That amplification is
invisible above only because the engine resolves `d` to about 1e-7 um. Against
a realistic 10 nm resolution on the separation, the recovered sigma is within
10 percent only up to sigma = 6.6, where the shell has reached 77 percent of
`r_max`; at sigma = 200 the same 10 nm would translate into a 170 percent error.

So the honest statement is: separation is a faithful readout of EPS while the
capsule is unsaturated, and carries almost no information once it is. That is a
property of the saturating law, not a defect of the implementation, and it is
the reason `r_eps` was made to saturate in the first place, since a bounded
shell is what keeps the neighbour search reach a known constant.

### Cells producing EPS (check 2)

Two cells placed in contact and given a synthesis rate push apart as the matrix
accumulates, following the quasi-static prediction `d(t) = 2r + 2 r_eps(s t/A)`
to within 1.5e-3 um over 600 s.

The pair is always chasing a moving rest length, so it trails that prediction by
about `tau d(d)/dt` however slowly the shell is laid down. With a synthesis
timescale of 300 s, which is 199 relaxation times, the measured deviation sits
inside that bound. Running the same case 100 times faster, so the shell
saturates in 2 relaxation times, makes the lag plain: the deviation grows to
7.8e-2 um, 54 times the quasi-static error. The quasi-static reading is
therefore a statement with a condition attached, and the condition is recorded
here rather than left to be rediscovered.

### The two-sided spring (check 3)

The same pair settles at 1.39406 um whether it is pushed out from overlap or
pulled in from outside by a bond, agreeing to 6.7e-8 um. This is the structural
claim that matters: the repulsion and the bond rest length are driven by one
effective radius, so the pair has a single well-defined standoff rather than a
dead zone or a limit cycle between two disagreeing laws.

The control makes the point: the same bonded pair with no capsule pulls all the
way in to body contact at 0.800 um. The capsule is what makes room for matrix.

### One capsuled cell and one bare one (check 4)

A pair where only one cell carries EPS stands off at `R_eff_a + r_b`, matching
prediction exactly at three densities. The separation is the sum of the two
shells, not twice the larger.

**This check found a real bug.** The repulsion pass originally dropped every
body whose own shell was zero, as an optimisation. That removed the bare cell
from the candidate list and left the capsuled cell with no partner and no force
at all, so the pair sat at body contact as if neither had any matrix. The skip
belongs on the pair, not the body: it is correct to skip a pair when both
shells are zero, since the stiff body contact already owns that range, but a
capsuled cell and a bare one still have matrix between them. Fixed, and pinned
by `tests/eps_capsule.rs::a_capsuled_cell_stands_off_from_a_bare_one`.

### Isolation (check 5)

EPS is roughly water density. It must change the standoff and nothing else,
because `body.radius()` feeds drag, node mass and volume, gravity through
`delta_rho * volume`, and the division threshold.

A saturated shell changes neither the sedimentation speed nor the diffusion
coefficient, to the last digit. A null result is only worth having if the
measurement could have seen the effect, so each null is paired with a positive
control: the same measurement on a bare cell whose **body** radius is
`r + r_max`, the size the shell would have made it.

| | bare, r | saturated shell | bare body of r + r_max |
|---|---|---|---|
| sedimentation (um/s) | 3.488e-8 | 3.488e-8 | 1.068e-7 (+206%) |
| diffusion (um^2/s) | 5.6476e-4 | 5.6476e-4 | 3.2272e-4 (-43%) |

The controls move by 206 and 43 percent, so the measurement would have detected
a radius change of exactly the size at issue. It did not, because there is
none. Diffusion remains kT/gamma for the bare radius to 3.4 percent, which is
finite-sampling scatter over six seeds.

### Growth dilution and division (checks 6, 7)

Holding the EPS amount fixed and lengthening the rod from 2.0 to 4.8 um thins
the shell and closes the separation from 1.0998 to 0.9999 um, matching the
`sigma = E/A` prediction to 2.5e-4 um. This is the mechanism that makes a
starved cell, which is barely growing and therefore barely diluting, build a
thick capsule.

At division both daughters carry the mother's shell, 0.1500 um thinning to
0.1467, a 2.2 percent dilution. The dilution is real and expected: two
daughters carry four end caps where the mother had two, so the total surface
rises. Splitting the amount against an unchanged area would instead have given
0.1000 um, a 33 percent collapse at every division, which is precisely why the
shell is derived from a density rather than from an amount.

### Thermal fluctuations (check 8)

With the bond stiffness set equal to `k_eps` the well is symmetric and
harmonic, so equipartition gives `var(d) = kT/k_eps` independently of the
dynamics. Measured over 4000 samples the variance is 8.32e-4 um^2 against a
predicted 8.23e-4, agreeing to 1.1 percent. This is the only check that
measures the shell stiffness numerically rather than just its rest length, and
it confirms that `k_eps` as parsed is `k_eps` as applied.

The mean sits 1.6e-3 um above the rest length, consistent with the radial
Jacobian of a three-dimensional pair distribution, which shifts the mode by
about `2kT/(k d0)` = 1.2e-3 um.

## Conclusion

The separation between two cells is a faithful, invertible readout of the EPS
they carry, over the whole unsaturated range of the capsule, for spheres and
for rods, whether the matrix belongs to both cells or only one. The shell
responds correctly to production in time, to dilution by growth, and to
division, and it leaves drag, mass and weight untouched, which was the hard
constraint the design placed on it.

Two things are worth carrying forward. The inversion loses its conditioning as
the capsule saturates, so separation stops being informative about EPS above
roughly three times the half-density at any realistic measurement resolution.
And the quasi-static reading of a producing pair holds only while synthesis is
slow against the shell relaxation time of 1.5 s, which is a condition any
future model coupling a whole-cell synthesis rate to the capsule will need to
respect.

This case also caught one implementation bug, the dropped bare partner in
check 4, that no unit test had covered.

## Files

```
code/run_eps_capsule.py              the model, the checks and the figures
code/composite.yaml                  the shared box, species and forces
data/updated/separation_vs_eps.csv   check 1, the sweep
data/updated/inversion.csv           check 1, recovered sigma and conditioning
data/updated/production.csv          check 2, d(t) against the prediction
data/updated/asymmetric.csv          check 4
data/updated/isolation.csv           check 5, with the positive controls
data/updated/dilution.csv            check 6
data/updated/rods.csv                check 9
data/updated/checks.csv              every check with its verdict
figures/updated/eps_capsule.svg      checks 1, 2, 8, 9
figures/updated/eps_capsule_isolation.svg   checks 5, 6
```
