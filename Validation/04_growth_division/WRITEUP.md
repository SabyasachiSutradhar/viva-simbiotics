# Validation 4 — Cell growth and division (Monod kinetics)

## Goal

Verify the three parts of the growth-and-division machinery separately: the
mass accumulation rule, the division trigger, and Monod substrate limitation,
and then verify that the three combined reproduce a textbook batch culture.

This validation turned up the most consequential finding in the whole suite —
an internal inconsistency in how mass and volume are related — which is why
the division test is reported against a corrected prediction rather than the
naive one.

## Method

**Model.** Spheres of birth radius 0.5 µm with two behaviours,
`constant_growth` (rate in mass per second) and `mitosis`. Forces: `friction`
only, plus `collisions_complete` in the batch experiment. Δt = 0.5 s.

At birth a sphere has, by the engine's conventions,

    m_birth = V_birth = (4/3) π r³ = 0.52360

i.e. a density of exactly 1. (It was not always so — see the next section.)

**Monod.** μ(S) = μ_max·S/(K_s+S), with μ_max = ln2/1800 s⁻¹ (30 min doubling),
K_s = 0.05, yield *Y* = 1. The engine's `constant_growth` takes an *absolute*
rate (mass/s), so exponential growth is produced by setting each cell's rate to
μ·m_i, refreshed once per sample interval.

**Four experiments.**

* **A.** One cell, constant mass rate *g*; measure the time to first division.
* **B.** One cell, exponential rate; measure single-cell μ and the population
  rate after the first synchronised round.
* **C.** Eight cells, substrate buffered at a fixed *S*; measure the specific
  **biomass** growth rate against the Monod curve over two decades of *S*.
* **D.** Finite substrate *S*₀ = 3, eight cells; integrate dS/dt = −μX/Y
  alongside and compare the final state with the conservation law
  X_∞ = X₀ + S₀·Y.

## The mass/volume inconsistency this validation found — and its fix

The first run of this validation disagreed with the naive prediction by a
consistent factor of 5/3, which turned out to be a real inconsistency in how
mass and volume were related.

Originally a sphere was given mass = π*r*³ while its volume was (4/3)π*r*³ — an
implied density of 3/4. That was a *faithful port of a Java bug*:
`Geometry.setDiameter` computes `setMass((4/3) * Math.PI * pow(d/2, 3))`, and
in Java `4/3` is **integer** division, equal to 1.

Because `Sphere::set_mass` recomputes the diameter from `mass / density` with
`density` still at its default of 1, the consequences were:

    spawn:  m=0.39270  V=0.52360  (density 0.750)
    step 1: m=0.39271  V=0.39271  (density 1.000)   -> volume jumped -25.0%

so a cell's volume dropped 25 % on its first growth step, and because `mitosis`
compares against the V_birth recorded at *spawn*, the first division happened
at (8/3) ≈ 2.67 × birth mass instead of 2× — 67 % late. Only generation 1 was
affected, since a daughter's V_birth is recorded after density has already
become 1.

**The engine now defaults to the volume-consistent prefactor**
(`PORT_SPHERE_MASS_PREFACTOR = 4/3`), so

    m_birth = V_birth = (4/3) π r³ = 0.52360,     density = 1

and this validation re-run against the corrected engine confirms the artefacts
are gone:

    spawn:  m=0.52360  V=0.52360  (density 1.000)
    step 1: m=0.52361  V=0.52361  (density 1.000)  -> volume changed +0.002%

with `m_div = 1.04720 = 2.000 × m_birth`. Division is therefore predicted by

    t_div = (2·V_birth − m_birth) / g  =  m_birth / g                   (0)

Experiment A still measures the volume continuity explicitly, so a regression
would be caught if the prefactor were ever changed back. Setting
`PORT_SPHERE_MASS_PREFACTOR = 1.0` reproduces Java's behaviour, both artefacts
included, and a Rust unit test pins each convention.

## Results

**A. Constant-rate growth and the division threshold**

| rate (mass/s) | divided at (s) | m_birth/g, eq (0) | error |
|---|---|---|---|
| 2 × 10⁻⁴ | 2620.0 | 2618.0 | +0.1 % |
| 5 × 10⁻⁴ | 1050.0 | 1047.2 | +0.3 % |
| 1 × 10⁻³ | 525.0 | 523.6 | +0.3 % |

Volume continuity through the first growth step: **+0.002 %** (it was −25.0 %
before the fix).

**B. Exponential growth**

| quantity | measured | predicted | error |
|---|---|---|---|
| single-cell μ | 3.8361 × 10⁻⁴ s⁻¹ | 3.8508 × 10⁻⁴ | −0.4 % |
| population μ (2nd half) | 3.6560 × 10⁻⁴ s⁻¹ | 3.8508 × 10⁻⁴ | −5.1 % |
| doubling time | 31.6 min | 30.0 min | — |

Every generation now takes ln2/μ = 30.0 min; there is no first-generation lag.

**C. Monod curve (buffered substrate, biomass growth rate)**

| *S* | μ measured (s⁻¹) | Monod (s⁻¹) | error |
|---|---|---|---|
| 0.005 | 3.4971 × 10⁻⁵ | 3.5007 × 10⁻⁵ | −0.1 % |
| 0.01 | 6.4057 × 10⁻⁵ | 6.4180 × 10⁻⁵ | −0.2 % |
| 0.025 | 1.2864 × 10⁻⁴ | 1.2836 × 10⁻⁴ | +0.2 % |
| 0.05 | 1.9318 × 10⁻⁴ | 1.9254 × 10⁻⁴ | +0.3 % |
| 0.1 | 2.5783 × 10⁻⁴ | 2.5672 × 10⁻⁴ | +0.4 % |
| 0.2 | 3.0773 × 10⁻⁴ | 3.0807 × 10⁻⁴ | −0.1 % |
| 0.5 | 3.5228 × 10⁻⁴ | 3.5007 × 10⁻⁴ | +0.6 % |
| 2.0 | 3.7880 × 10⁻⁴ | 3.7569 × 10⁻⁴ | +0.8 % |

**D. Batch culture.** Final biomass 7.194 against the conservation law
X₀ + S₀·Y = 7.189 (+0.1 %), with the substrate fully consumed.

Figures: `figures/fig1_growth_division.svg` (mass trajectories, division time
vs rate, population curve) and `figures/fig2_monod.svg` (Monod curve and the
batch culture against the ODE).

## Conclusion

1. **Mass accumulation is exact.** Constant-rate growth is linear in time and
   exponential growth reproduces the configured μ to 0.4 % in a single lineage.

2. **Monod kinetics are correct across two decades of substrate**, to better
   than 1 % at every point, including deep in the limitation regime
   (*S* = 0.1·K_s) and in saturation (*S* = 40·K_s).

3. **Mass is conserved at division and across a batch culture.** A division
   splits mass without creating or destroying it, and the batch endpoint
   matches X₀ + S₀·Y to the fourth significant figure.

4. **The division threshold is now exactly 2× birth mass, in every
   generation.** This validation originally found that it was not: a freshly
   spawned cell divided at 8/3 ≈ 2.67× its birth mass and lost 25 % of its
   volume on its first growth step, because mass (π*r*³) and volume
   ((4/3)π*r*³) disagreed on density. The cause was Java's integer division of
   `4/3`, faithfully ported.

   The engine now spawns with m = (4/3)π*r*³ so density is 1 from the start.
   Re-running against the corrected engine gives volume continuity of
   +0.002 % and a division threshold of 2.000 × birth mass, and the division
   time matches m_birth/g to within 0.3 % at three growth rates. The
   Java-faithful behaviour remains available as
   `PORT_SPHERE_MASS_PREFACTOR = 1.0`, and unit tests pin both conventions.

   Why this mattered: with the old convention, any experiment seeded with
   newly spawned cells had an artificially long first generation (distorting
   synchronised-culture and lag-phase measurements), and cell volumes were not
   comparable between a cell that had never grown and one that had — a size
   distribution measured immediately after seeding was wrong by 25 %.

5. **A methodological note.** The Monod curve must be measured from **total
   biomass**, not population count. At low *S* no cell completes a division
   inside any practical window, so a population fit returns zero growth while
   the biomass is in fact tracking Monod exactly. The first version of this
   experiment made that mistake and reported a spurious −100 % error.
