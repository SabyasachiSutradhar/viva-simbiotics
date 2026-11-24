"""Vivarium tutorial, step 5: EPS as a local concentration, not particles. (SCAFFOLD.)

================================================================================
THE POINT OF THIS STEP
================================================================================

Step 4 tracked matrix as one number and used it to set one global cohesion
strength. Every cell got the same stickiness wherever it stood. That is the
crude version, and it cannot express the thing that actually matters about a
biofilm: matrix is somewhere in particular.

Here matrix becomes a FIELD - a concentration defined everywhere, steep around
each secreting cell - and adhesion is read from it locally, per pair of cells.
The headline result is that two patches of cells in the SAME world under the
SAME force behave differently, because one secretes and the other does not.
No global constant can do that.


================================================================================
PART A: THE HALO, AND WHAT MAKES IT STEEP
================================================================================

EPS is declared as a chemical with diffusivity D and first-order turnover k,
and cells put it there with the `secretor` behaviour. The field then obeys a
reaction-diffusion equation. At steady state, for a point source of strength S
at the origin:

        D * laplacian(C)  -  k*C  +  S*delta(r)  =  0

Solve it in spherical symmetry (this is worth doing once by hand). For r > 0
the source term vanishes and, with the Laplacian in spherical coordinates,

        D * (1/r^2) * d/dr ( r^2 * dC/dr )  =  k * C

Substitute u(r) = r*C(r). The messy operator collapses to

        D * u''  =  k * u        =>        u = A * exp(-r/lambda)

                        _________
        with  lambda = / D / k

and therefore

                  A * exp(-r / lambda)
        C(r)  =  ----------------------
                           r

So the halo is an exponential with a 1/r prefactor, and its width is set by
ONE combination of the two parameters:

        *** lambda = sqrt(D / k) ***

THAT IS THE KNOB FOR "STEEP". It is a physical length, not a cutoff you
impose by hand. Read it as: how far a molecule diffuses before it is removed.

    D = 1 um^2/s, k = 0.5 /s   ->  lambda = 1.41 um   (about one cell diameter)
    D = 1,        k = 2.0      ->  lambda = 0.71 um   (very tight)
    D = 0.3,      k = 0.5      ->  lambda = 0.77 um
    D = 5,        k = 0.5      ->  lambda = 3.16 um   (a diffuse cloud)

Want steeper? Raise the turnover k or lower the diffusivity D. For a real
polysaccharide D is genuinely small (it is a large polymer) and "turnover"
stands in for everything that removes matrix locally - degradation, sloughing,
dilution by growth.

TWO CHECKS YOU SHOULD ALWAYS RUN ON A FIELD

  1. Conservation. At steady state production balances decay over the whole
     box, so

            total field content  =  secretion rate / degradation rate

     With rate 1.0 and k 0.5 you must get 2.0. Print it. If this line is
     wrong, nothing downstream is worth looking at.

  2. Stability. The explicit diffusion scheme requires

            D * dt / h^2  <=  1/6            (1/6 because 3D: six neighbours)

     With depth 5 on a 20 um box, h = 20/32 = 0.625 um, and dt = 0.02:
     D = 1 gives 0.051 (fine); D = 5 gives 0.256 (NOT fine). The loader
     refuses unstable settings, so trust the error if you see one.

FIELD RESOLUTION. "diffusion": {"mode": "standard", "depth": 5} gives 2^5 = 32
voxels per axis. You need h comfortably smaller than lambda or the "gradient"
is two voxels wide and you are looking at grid artefacts, not biology. Here
h = 0.625 um against lambda = 1.41 um - about two voxels per decay length,
which is adequate. depth 6 is better and eight times the cost.


================================================================================
PART B: ADHESION THAT READS THE FIELD
================================================================================

A new force, `chemical_adhesion` (added to the engine for this step). For a
pair of cells whose surfaces are `gap` apart, it reads the EPS concentration C
MIDWAY BETWEEN THEIR CENTRES and applies

        s = strength * C^hill / (half^hill + C^hill)
        f = s * (1 - gap / range)          along the line of centres, attractive

The first line is the Hill function - the same saturating form you have now
met four times (step 1 repression, Monod growth, step 4 cohesion, and here).
`hill = 1` is the plain hyperbola; `hill = 2` or more sharpens it into a
switch. The second line is a soft linear falloff so the force goes smoothly to
zero at the edge of its range rather than snapping off.

Reading at the MIDPOINT is the modelling choice that makes this local: the
question being asked is "is there matrix BETWEEN these two cells?", not "is
either of them a secretor?". A non-secreting cell that wanders into a
matrix-rich region will stick, which is correct - that is how biofilms recruit
passers-by.

The concentration is read with Shepard interpolation (the voxel plus its six
face neighbours) rather than the raw voxel value, so the force does not jump
discontinuously as a cell crosses a voxel boundary. Discontinuous forces make
integrators misbehave. `World.extracellular_concentration_interpolated` gives
you the same value from Python.

DO NOT GUESS `half`. Derive it. The natural choice is the concentration one
cell diameter away from a lone secretor, because then the switch flips exactly
when a neighbour is close enough to touch:

        HALF = w.extracellular_concentration("eps", (1.0, 0.0, 0.0))

Measure it in Part A and feed it into Part B. Deriving thresholds from the
model beats tuning them until the picture looks nice.

`strength`: same stability ceiling as step 4 - keep it below about 9 at these
timesteps. 6.0 works.


================================================================================
WHAT TO WRITE
================================================================================

Set matplotlib to the "Agg" backend before importing pyplot (there is no
display here).

TODO 1 - parameters
    BOX = 20.0
    D_EPS = 1.0; K_EPS = 0.5          -> lambda = 1.41 um
    SECRETION = 1.0                   quantity/s per cell
    DEPTH = 5                         32^3 voxels, h = 0.625 um
    ADH_RANGE = 1.0; ADH_STRENGTH = 6.0; ADH_HILL = 2.0
    TIME_STEP = 0.02
    LAMBDA = np.sqrt(D_EPS / K_EPS)

    A NOTE ON UNITS. In steps 2-4 eps rates were um^3/s because EPS was
    particles with a volume. Here the field's units are arbitrary
    (quantity per voxel volume); nothing converts them to a physical
    concentration. What matters is the RATIO of C to `half`, and since you
    derive `half` from the same field, the arbitrariness cancels. Say this
    explicitly in any write-up rather than implying the numbers are molar.

TODO 2 - a base_spec(behaviours, forces, seed) helper
    Returns the spec dict. New pieces compared with earlier steps:

        "chemicals": [{"name": "eps", "diffusion": D_EPS, "degradation": K_EPS}]
        "diffusion": {"mode": "standard", "depth": DEPTH}

    The secreting behaviour is:
        {"type": "secretor", "chemical": "eps", "rate": SECRETION}

TODO 3 - an adhesion_forces(half, brownian) helper returning the force list:
        collisions_complete
        chemical_adhesion with chemical "eps", ADH_RANGE, ADH_STRENGTH,
                          the half you pass in, ADH_HILL
        brownian with the constant you pass in
        friction 2.0

TODO 4 - EXPERIMENT 1: the halo
    One secreting cell at the origin, no adhesion force, run 300 s.
      * print the conservation check (total vs SECRETION/K_EPS)
      * sample w.extracellular_concentration("eps", (r,0,0)) over r = 0..6 um
      * also sample extracellular_concentration_interpolated for comparison
      * set HALF = the value at r = 1.0 um and print it

TODO 5 - EXPERIMENT 2: does the force switch on only where there is matrix?
    Write a clump_test(secrete) that builds nine cells in a 3x3 patch, with
    adhesion_forces(HALF, brownian=2.0), runs 300 s, and returns Rg about the
    cluster centre of mass (as in step 4). Run it with and without the
    secretor behaviour.

TODO 6 - EXPERIMENT 3: the one that matters. Two patches, one world.
    Define TWO species in the same spec - "secretor" (with the secretor
    behaviour) and "silent" (no behaviours) - identical in every other way.
    Place a 3x3 patch of each, about 12 um apart so their halos do not
    overlap. One adhesion force applies to both. Run 300 s and compute Rg
    separately for each species using w.cell_species() and w.species_names().

TODO 7 - a two-panel figure
    (a) C/C0 against r on a log y-axis: the raw voxel staircase, the
        interpolated values the force actually reads, and the analytic
        exp(-r/lambda)/r for comparison.
    (b) the adhesion switch: s against C/half on a log x-axis.
    Save to playground/figures/eps_field.png.

TODO 8 - EXPERIMENT 4: drive secretion per cell from Vivarium
    SimbioticsProcess has an input port `cell_secretion_rates` ({cell_id:
    rate}), with the chemical named by the config entry `secreted_chemical`.
    Wire step 1's EpsProducer into it - unchanged again, only now its output
    means "quantity/s into a field" rather than "um^3/s of particles".

    *** ONE TRAP. Give the species a DEFAULT rate of SECRETION in the spec,
    not 0.0. A process reads its input stores BEFORE anything has written to
    them, so on the first update EpsProducer sees an empty map and sets
    nothing. With a zero default the cells spend that first interval bare,
    drift apart under Brownian motion, and never recover - and you get a
    puzzling Rg of 3.3 instead of 0.8. Give the spec a sane default and let
    the port take over from update one. ***


================================================================================
EXPECTED OUTPUT
================================================================================

1. the halo
   total EPS = 1.999 (secretion/degradation = 2.000)   <- conservation
   lambda = 1.41 um
   r = 0.00 um   C/C0 = 1.000
   r = 0.62 um   C/C0 = 0.243
   r = 1.25 um   C/C0 = 0.081
   r = 2.50 um   C/C0 = 0.016
   r = 5.00 um   C/C0 = 0.001
   -> half = C(1 um) = 0.09085

2. nine cells, shaken
   secreting EPS: False  Rg =  9.14 um  dispersed
   secreting EPS: True   Rg =  0.81 um  held together

3. two patches, one world, only the left one secretes
   secretor  Rg = 0.84 um  held together
   silent    Rg = 8.76 um  dispersed

4. total EPS in field = 18.02, Rg = 0.81 um

Experiment 3 is the result. Same world, same force law, opposite outcomes,
decided entirely by the local field.


================================================================================
WHY THIS IS THE BETTER REPRESENTATION
================================================================================

                    particles (step 4)        field (step 5)
    location        discrete 0.6 um spheres   concentration everywhere
    gradient        none                      exp(-r/lambda)/r, lambda=sqrt(D/k)
    adhesion        one global constant       read locally, per pair
    sterics         particles wedge cells     none
    cost            one agent per particle    one field

The field version is also the one a whole-cell model should drive, because
what that model gives you is a RATE, and a rate into a field needs no
assumption about particle size.


================================================================================
EXPERIMENTS WORTH RUNNING
================================================================================

  * Sweep k (0.1 to 5) and plot measured lambda against sqrt(D/k). It should
    be a straight line of slope 1 until h stops resolving the halo - which
    tells you the resolution limit of your grid, empirically.
  * Set hill = 1 and then 4 and compare how sharp the secretor/silent
    distinction is.
  * Move the two patches closer together until their halos overlap. At what
    separation does the silent patch start getting recruited? That distance is
    a prediction, and it is the kind of thing the P. aeruginosa / S. aureus
    question in docs/RESEARCH_TOPICS.md is made of.

Stuck? solutions/step5_eps_field.py.
"""
