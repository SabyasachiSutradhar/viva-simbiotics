# Session context, 2026-12-07 (branch `validation-v2`)

A record of what was built, found and decided in this working session, so the
next session can pick up without re-deriving it. Nothing below is committed
unless stated.

## 1. Standing instructions from the user

- Commit or push only when asked; no secrets; leave `.idea/.name` untracked.
- Do not touch the user's playground edits or `docs/diagrams/ecoli_wcm_simbiotics_composite.svg`.
- Engine changes only when asked, one at a time. The **overdamped integrator is
  not to be implemented until the user says so.**
- The user runs long simulations themselves.
- Figures are editable SVG (Validation/CLAUDE.md).

## 2. Files created this session (all untracked)

| File | What it is |
|---|---|
| `playground/biofilm_emit/run_biofilm.py` | SiteBonds colony run that writes output through viva_emitters (`--format parquet|sqlite|xarray`, `--hours`) |
| `playground/biofilm_emit/analyze_biofilm.py` | Loads any of the three formats, makes the figures and animations (`--format`, `--run-dir`, `--no-anim`). Frames agree across formats (xarray differs by 8e-6 from float32 time) |
| `playground/make_sitebonds_setup_diagram.py` | Setup schematic → `playground/sitebonds_ridges_vivarium/figures/schematic_0_simulation_setup.svg/.png` |
| `playground/biofilm_bacillus_EndBonds_vivarium.py` | Copy of the SiteBonds script using only the Java core: end-only cell–cell bonds (`cell_adhesion`, MAX_CELL_BONDS 10, MAX_SURFACE_BONDS 2, CELL_BOND_EXTENSION 0.5), no sites/slots/Bell kinetics. Output to `playground/Simbiotics/` |
| `docs/diagrams/make_port_changes_diagram.py` | One schematic of the port's new modules and corrections → `docs/diagrams/simbiotics_port_changes.svg/.png` |

Emitter notes: XArray needs fixed shapes (pad with zeros and id −1, not NaN:
the zarr delta filter smears NaN); composite emit schema types must be `"node"`.

## 3. Current SiteBonds parameters (user's values)

R_ROD 0.4 µm, L_BIRTH 2.0 µm, DT 0.05 s, DECAY 0.5 µm, N_PLATE 1e6, SITES 3,
SLOTS 3, SITE_RANGE 1.0 µm, CELL_SPRING_K 2.0, BOND_RATE 1.0, SUB_SPRING 10,
COLLISION_K 100, spine k 200 (default), DRAG 5, ROD_DRAG_FACTOR 1.3,
BROWNIAN 0.2, GRAVITY 0.1 + 6.9e-4 (effective push, not real gravity),
T_END 10 h.

Gravity: engine force is mass × constant, mass = volume (density 1); a rod
(1.27 µm³) at 6.9e-4 gets ≈ 8.8e-4 pN, comparable to real buoyant weight, but
with DRAG 5 (~400× water per node) it settles far too slowly; hence the
effective value.

## 4. What the port adds to and corrects in Java Simbiotics

Schematic: `docs/diagrams/simbiotics_port_changes.svg`.

**New modules (port extensions):** site_adhesion, rod_harmonic_adhesion,
eps_adhesion, chemical_adhesion, species_pairs, wall_repulsion,
max_surface_bonds_per_cap, EPS_BONDS_TO_CELLS / eps_bonding,
rod_drag_anisotropy, specific growth, random_death, per-cell run-time rates
(growth, death, secretion, EPS rate, eps_level), divide_cell; Vivarium
processes SimbioticsProcess, MonodKinetics, NutrientDiffusion,
PlateNutrientEPS, MixingController, WholeCellBridge; load-time stability
checks; JSON trigger lists.

**Corrections:** (1) rod stability check includes friction; (2) boundary
crossing counters (A02); (3) max_cell_bonds counted as bonds form (A03);
(4) mass-conserving rod division, `PORT_ROD_DIVISION_JAVA=1` restores Java
(B01); (5) specific growth for Monod, unpaid biomass 5.6 → 3.1 % (A04);
(6) Brownian noise × √f across a rod (F15); (7) eps_adhesion max_bonds
mutual-nearest, Newton's 3rd law (F11); (8) per-cap substrate bonds within
surface_range (F14); (9) sphere birth mass (4/3)πr³, Java's 1 via
`PORT_SPHERE_MASS_PREFACTOR=1`; (10) rod volume is the true capsule
πr²(L + 4r/3) (same factor; base keeps Java's πr²(L + r), updated refuses it).

**Java behaviours kept:** linear "Hertzian" contacts, minimum contact force,
triggers read voxel quantity, pair bonds at rate not 2·rate, strict contact,
max_secretions = n sheds n+1, secretor ±25 % noise.

## 5. Simbiotics cell–cell adhesion and EPS

- Java options: `cell_adhesion` (specific, adhesin–receptor springs between
  touching nodes, rate·dt, break at extension), `collisions_adhesive`,
  `collisions_sticky`, `collisions_nonspecific`, `dlvo`, `physical_bonds`,
  EPS particles (`eps_secretion`, forms_bonds).
- The paper (Naylor 2017) models EPS as (i) implicit springs between
  neighbouring cells within R_EPS(ri+rj), or (ii) iDynoMiCS-style particles
  (capsule volume → sphere at a threshold, "passively motile spheres").
  **It never models EPS as a diffusing small molecule** and gives no physical
  justification for EPS mobility. The diffusing-field EPS is the port's
  `chemical_adhesion`.
- B. subtilis / E. coli matrix is amyloid fibre networks (TasA; curli) plus
  polysaccharide: effectively immobile and cell-anchored. A per-cell EPS
  level acting through neighbour bonds (the SiteBonds design) is the closest
  representation; a diffusing field is unphysical unless D ≈ 0.

## 6. Diffusion and size: why D does not depend on radius

- `brownian`: uniform noise per axis on ±B/√Δt (σ² = B²/(3Δt)), the same B for
  every node, temperature unused (`forces.rs:330`).
- `friction`: constant c per node; `stokes_law`: 6πηr.
- D = Δt σ²/(2c²) = **B²/(6c²)** (A01), independent of mass, Δt and, under
  friction, radius. Under Stokes, D ∝ r⁻² (not Stokes–Einstein r⁻¹), because
  noise is not tied to drag (no fluctuation–dissipation).
- Correct physics: ⟨F²⟩ = 2kTγ/Δt, D = kT/γ.

## 7. Plan (not implemented) for size-dependent physics

Phase 1 (no integrator change):
- per-node drag γᵢ computed each step: sphere 6πηr; rod slender-body
  (Tirado–García de la Torre), γ∥ = 2πηL/(ln p + ν∥), γ⊥ = 4πηL/(ln p + ν⊥),
  half per cap. For the user's rod (L 2.8 µm, p 3.5): γ∥ ≈ 13.4η,
  γ⊥ ≈ 16.3η, ratio ≈ 1.22 (close to ROD_DRAG_FACTOR 1.3);
- new `thermal` force: Gaussian noise variance 2kTγᵢ/Δt
  (kT = 1.380649e-5 pN·µm/K × T), drag −γᵢv, split ∥/⊥ for rods;
- buoyant gravity Δρ·V·g; load-time checks (Δt < 2m/γ, warn if m/γ > Δt);
- Java `brownian`/`friction` unchanged.

Phase 2 (user decision pending): overdamped integrator
x += (F/γ)Δt + √(2kTΔt/γ)ξ, opt-in (`PHYSICS_INTEGRATOR = overdamped`).

Validation to add: D vs r (r⁻¹), rod D∥/D⊥ and rotational diffusion,
equipartition (inertial only), sedimentation equilibrium exp(−z/ℓ),
ℓ = kT/(Δm g), D of a growing cell.

Open decisions: integrator; water vs effective viscosity; slender-body
replacing rod_drag_anisotropy; Gaussian noise.

## 8. Newtonian vs overdamped, and the time step

- Simbiotics (Java and port) integrates m dv/dt = F (explicit). Engine mass is
  ~10⁹× a real cell's in pN·s²/µm units.
- With the user's parameters (cap mass ≈ 0.60, γ = 5): m/γ = 0.12 s
  (overdamped above ~1 s), but stiff springs are **underdamped**: spine
  (k 200) ζ ≈ 0.16, rod–rod contacts (k 100) ζ ≈ 0.23 → restitution ≈ 0.48;
  site bonds (k 2) ζ ≈ 1.6 and substrate (k 10) ζ ≈ 0.7 are fine.
- Overdamped stability: Δt < γ_cap/k_max.

| Viscosity | γ per cap | Max stable Δt | Practical Δt | Steps for 10 h |
|---|---|---|---|---|
| water 1e-3 pN·s/µm² | 0.0067 | 3.3e-5 s | ~1e-5 s | ~4e9 |
| effective 0.75 pN·s/µm² (= DRAG 5) | 5 | 0.025 s | 0.01–0.02 s | 2–4e6 |
| same, spine k 100 | 5 | 0.05 s | 0.025 s | 1.4e6 |

Current run: 7.2e5 steps. With η_eff, D∥ ≈ 4e-4 µm²/s (now ≈ 2.7e-4), real
buoyant settling ≈ 0.5 µm/h.

## 9. iDynoMiCS mechanics and performance

- iDynoMiCS 1 (Lardon 2011): geometric shoving, no forces.
- iDynoMiCS 2.0 (Cockx et al. 2024, PLoS Comput Biol, doi
  10.1371/journal.pcbi.1011303): overdamped, v = ΣF/(6πr μ) (Eq 2), forward
  Euler or Heun, relaxation to force balance; no Brownian noise; Hertz
  contacts; octree; pseudo-steady-state solutes.
- Performance: iDynoMiCS 2.0 >10⁷ agents, 175 simulated days in 11.34 days on
  one processor. Simbiotics biofilm: 3,000 → 750,000 cells, 12 h in 20 h on
  5 cores; coaggregation 5 h in 4–38 h; stress tests 3.3–7.7e5 cell-steps/s
  (2 cores). Rust port: 1.0–2.1e7 cell-steps/s, 6–61× Java.
- Not like-for-like: iDynoMiCS takes long growth steps and relaxes;
  Simbiotics resolves motion every 0.01–0.1 s. For colony shape over hours an
  iDynoMiCS-style "grow then relax" mode would be far faster, but bond
  kinetics would need reformulating.

## 10. Multiscale goal and recommendation

Goal: whole-cell, colony-level modelling of EPS matrix formation and
drug-class-specific antibiotic tolerance in E. coli biofilms, millions of
cells, EPS as coarse-grained cell–cell interaction.

Candidate colony codes: iDynoMiCS 2.0 (Java, overdamped, 10⁷), NUFEB
(LAMMPS/MPI, 10⁷+, EPS shell + particles), CellModeller (GPU, ~10⁵, per-cell
ODE/SBML), BioDynaMo (general, very large), vivarium-ecoli colonies (Skalnik
et al. 2023, whole-cell side, small colonies, tetracycline/ampicillin), and
this port (Rust, 10⁶ tested, WholeCellBridge / CellPool / MixedPool exist).

Recommendation: extend this port rather than port another code; borrow
iDynoMiCS 2.0's overdamped + relaxation design; NUFEB only if multi-node MPI
is needed. A full WCM in every one of 10⁶ cells is infeasible: use full WCMs
in a sample of cells across the gradients, surrogates elsewhere (MixedPool),
recalibrated from the sample. EPS: WCM-driven curli/cellulose/PGA → per-cell
EPS level → bonds; plus a coarse matrix-density field affecting antibiotic
transport (aminoglycoside binding, β-lactamase retention) so tolerance splits
into transport-limited and cell-state-limited by drug class.

## 11. Open items

- SPEC.md broken link and a stray inkscape backup SVG.
- Push commits 8593741 and ef93979; PR and merge (merge commit recommended).
- EndBonds: keep the nutrient/EPS step or switch to Simbiotics growth.
- Decisions in §7 and whether to implement the overdamped integrator.

## Update 2026-12-08

- **Capsule volume (engine).** Rods now carry an end-cap factor c from `PORT_SPHERE_MASS_PREFACTOR`: volume πr²(L + c·r). Updated uses c = 4/3 (true capsule) everywhere: mass, length from mass, division, drag, buoyant weight. Base keeps Java's c = 1. Updated refuses any other value. Commit 4527a14.
- **Validation suite, both modes, after the fix.** Every case passes in every mode it supports: 18 base cases, 26 updated cases (A, B, F, U groups). B01, F16 and U04 predictions now use `valkit.rod_volume` / `rod_length_from_mass`. Summary table in `Validation/README.md`. Commit 1efbd77.
- **C01 coaggregation (base, Java sweep scripts).** The OD trends match: OD falls faster with K, density and range. "Clusters sink faster" fails, in Java's model as in the port, because there is no fluid coupling. Most of the OD drop comes from cells shadowing each other in clusters, not from sedimentation. Commit 47a21b1.
- **Agar colony bond comparison (8 h, 4 runs).** More bonds give a smaller, denser, taller colony with fewer cells, because nutrient falls off with height. Updated 3x1 against 3x3: 14 865 against 9 446 rods. Base 4 against 8 bonds: 10 545 against 9 236. See `playground/bond_comparison/README.md`.
- **Build note.** The Python extension is built from the repo root (`maturin develop --release`; module `viva_simbiotics.simbiotics_core`). Building in `crates/simbiotics-py` installs a separate `simbiotics_core` package that nothing imports.
