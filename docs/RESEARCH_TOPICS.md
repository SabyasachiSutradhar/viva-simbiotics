# Four two-species colony questions for Viva-Simbiotics

Background research, Nov 2026. Each topic is a two-species system with a live
open question, chosen so the answer is a **collective property** — a length
scale, a threshold, a phase boundary — that only appears when you simulate
individual cells in space. Every one maps onto behaviours the port already has.

What the engine gives us today:

| Need | Component |
|---|---|
| secreted signal / toxin / enzyme | `secretor`, `degrader` + the diffusing chemical field |
| killing above a concentration | `toxicity` (threshold kill) |
| uptake, cross-feeding | `membrane` flux, `MonodKinetics` (per-cell, nutrient-driven growth) |
| growth and division under local nutrient | `WholeCellBridge` or `MonodKinetics` + `divide_cell` |
| sticking to a surface or to each other | sticky `surfaces`, `cell_adhesion`, `species_pairs`, `eps_secretion` |
| swimming, taxis | `run_tumble`, `chemotaxis`, `random_walk` |
| readouts | `aggregate_sizes`, `biofilm_height`, `concentration_field`, `bonds`, per-cell growth rates |

---

## 1. What sets the cluster size in a *P. aeruginosa* / *S. aureus* infection — and is there a size that protects?

**Why it matters.** The pair co-infects cystic-fibrosis airways and chronic
wounds, and co-infection is worse for the patient than either alone.

**What is known.** In chronic murine wounds the two coexist at high density but
in **patchy clusters that fill only 5–25 % of the wound volume**, at both
millimetre and micrometre scales. The patchiness depends on *P. aeruginosa*
making the respiration inhibitor HQNO (pyocyanin has no effect), and it
**raises *S. aureus* tolerance to aminoglycosides but not to vancomycin**
(Ibberson et al. 2022, PNAS). Separately, *P. aeruginosa* breaks into single
cells and uses type IV pili to crawl into and disrupt *S. aureus* colonies;
small HQNO (0.26 kDa) diffuses into a colony while the 20 kDa staphylolysin
does not (Sánchez-Peña et al. 2024, mBio). That paper ends by asking whether
molecular size and diffusion govern which antimicrobials reach the interior,
and whether HQNO-driven fermentation really blunts antibiotic treatment.

**The open question.** *S. aureus* clusters have a characteristic size. Nobody
has shown what sets it, or whether there is a critical radius above which the
interior survives antibiotics. Two explanations are tangled together in the
data: **geometry** (the cluster is a diffusion shadow, so the interior sees
less drug) and **physiology** (HQNO pushes cells into fermentation, and slow
cells tolerate aminoglycosides). These make different predictions that a
simulation can separate but an experiment struggles to.

**The collective property.** A self-organised segregation length emerging from
killing, growth and motility — and a sharp survival threshold in cluster size.

**How to build it.**
- Two species. *P. aeruginosa* secretes two chemicals with realistic, different
  diffusivities: HQNO (small, fast, penetrates) and a protease (large, slow,
  surface-only). `secretor` × 2, with different `diffusion` on each chemical.
- *S. aureus* killing/slowing by HQNO: `toxicity` for killing, plus a growth-rate
  coupling (the whole-cell bridge or Monod) so HQNO slows cells instead of only
  killing them — that is the geometry/physiology switch.
- Antibiotic as a third field, applied as a pulse; killing rate made
  growth-rate-dependent for aminoglycosides and growth-rate-independent for
  vancomycin. That reproduces the paper's control directly.
- Run the two hypotheses separately: (a) HQNO kills but does not slow;
  (b) HQNO slows but does not kill.

**What you would measure.** Cluster-size distribution (`aggregate_sizes`) at
steady state vs HQNO secretion rate and *P. aeruginosa* motility; survival
fraction vs cluster radius for each antibiotic; the predicted 5–25 % volume
occupancy as a check against the paper.

**Gap to fill.** Simbiotics' motility is swimming (run-and-tumble). Type IV pili
twitching is surface-constrained crawling — a new motility variant, maybe 50
lines, or approximate it as run-and-tumble confined to the substratum.

---

## 2. The Goldilocks distance: why does *A. actinomycetemcomitans* sit at a fixed distance from *S. gordonii*?

**Why it matters.** Periodontitis and polymicrobial abscesses. It is also the
cleanest known case of a bacterium choosing a distance from another species.

**What is known.** *S. gordonii* (a commensal) produces hydrogen peroxide, which
needs oxygen, and L-lactate. *A. actinomycetemcomitans* (a pathogen) responds to
H₂O₂ with a **"fight"** response (catalase, KatA) and a **"flight"** response
(Dispersin B, which degrades its own biofilm matrix so it can disperse)
(Stacy et al. 2014, PNAS). At the same time it feeds on *S. gordonii*'s lactate
and respires oxygen that *S. gordonii* makes available — "cross-respiration",
which is required for the two to synergise in an abscess (Stacy et al. 2016,
mBio). That paper reports that *Aa* maintains **"a precise distance"** from
*Sg*, set by the dispersing enzyme, but gives no number.

**The open question.** The distance is a trade-off: lactate and oxygen pull *Aa*
toward *Sg*, H₂O₂ pushes it away. **Is the observed distance the one that
maximises *Aa* growth, and does the trade-off between two competing gradients
alone produce it — or does the cell need to measure and move deliberately?**
No one has computed the optimum, and the measured distance has never been
compared against it.

This connects to a general result: in cross-feeding communities, cells interact
only with neighbours within a few cell lengths (Dal Co et al. 2020, *Nat Ecol
Evol*), so the interaction range itself is what governs community dynamics.

**The collective property.** A self-organised spacing — a band of pathogen at a
fixed radius around each commensal microcolony — arising with no cell knowing
the distance. The emergent object is the *pair correlation function* g(r)
between the two species, which is exactly what imaging studies measure.

**How to build it.**
- *S. gordonii*: `secretor` for H₂O₂ and for lactate; oxygen consumption via
  `membrane` flux (this is what makes the oxygen gradient that matters).
- *A. actinomycetemcomitans*: `membrane` uptake of lactate → growth through
  `MonodKinetics`; `degrader` on H₂O₂ for catalase (the "fight"); `toxicity`
  on H₂O₂ for damage; and the "flight" as a `trigger` on local H₂O₂ that breaks
  adhesion bonds and switches on motility.
- Three coupled fields with their real diffusivities (O₂ ≈ 2000, H₂O₂ ≈ 1400,
  lactate ≈ 1000 µm²/s), scaled consistently as we already do for the colony.

**What you would measure.** Steady-state g(r) between the two species; *Aa*
growth rate vs distance to the nearest *Sg* cell (the optimum); whether the
realised distance matches the optimum; and how the optimum shifts with oxygen
availability — testable against the paper's anoxic-vs-oxic abscess result.

**Why this one is attractive.** It needs no new engine features, the output is a
single striking curve, and it is a quantitative prediction about a published
qualitative claim.

---

## 3. When does β-lactamase protection make spatial structure — and when does it not?

**Why it matters.** Antibiotic treatment failure. Resistant cells detoxify the
drug around them and shield sensitive neighbours, so the sensitive population
survives doses that should clear it.

**What is known — and the puzzle.** The textbook expectation is that local
detoxification creates spatial structure: sensitive cells survive near
producers and die far away, so the two sort themselves out in space. A 2026
eLife reviewed preprint on *Enterococcus faecalis* (sensitive + a blaZ
β-lactamase plasmid strain, under ampicillin) found the population inversion
you would predict — below a threshold starting fraction, resistant cells gain
ground — **but found essentially no spatial structure at all**: the cross
correlation between resistant and sensitive cells was flat beyond ~1 µm, and a
well-mixed ODE model reproduced the data. The authors flag this as unexplained
and suggest it may be because *E. faecalis* keeps its β-lactamase
cell-associated, whereas *E. coli*'s is periplasmic and leaks out. They ask
explicitly whether the well-mixed result generalises.

**The open question.** **What dimensionless group decides whether protection is
local (structure, cheater clusters, a protection radius) or global (well
mixed)?** The candidate is a Damköhler-type number comparing enzymatic
degradation to diffusion over one cell spacing — the same quantity that decides
whether the interior of our colony starves. Below the threshold the field is
flat and the ODE wins; above it, a protection radius appears. Nobody has mapped
this boundary, and two published systems sit on opposite sides of it.

**The collective property.** A phase transition between a well-mixed regime and
a structured one; a protection radius; a critical producer fraction for
collective survival.

**How to build it.** This one needs **nothing new** — every piece exists:
- producer species: `degrader` on the antibiotic field (secreted enzyme), with a
  growth cost;
- sensitive species: `toxicity` on the antibiotic (threshold kill), no cost;
- the antibiotic as a field with an adjustable diffusivity; growth from
  `MonodKinetics` on nutrient as in `nutrient_colony.py`.
- Sweep: degradation rate, diffusivity, cell density, producer fraction, dose.
- Run the matching well-mixed ODE alongside and ask where it starts to fail.

**What you would measure.** The same cumulative radial correlation metric the
eLife paper used (so the results are directly comparable); survival of sensitive
cells vs distance to the nearest producer; the final-vs-initial resistant
fraction curve, to see whether the inversion survives in space; and the phase
boundary in the Damköhler number.

**Why this one is attractive.** It is a direct, falsifiable prediction that
resolves a stated contradiction in the literature, and it could be running this
week.

---

## 4. Ecology: does cheating on a marine particle slow down the ocean's carbon cycle?

**Why it matters.** Sinking organic particles carry carbon into the deep ocean.
How fast attached bacteria break them up decides how much carbon stays down
there — the biological carbon pump.

**What is known.** On model marine particles, communities assemble in a fast,
repeatable succession: motile **primary degraders** that secrete hydrolytic
enzymes arrive first; later **secondary consumers** that cannot use the particle
itself arrive and live off the degraders' products, so community metabolism
moves off the particle. The authors suggest these successions may **limit how
fast particles are degraded** (Datta et al. 2016, *Nat Commun*).

**The open question.** That suggestion has not been tested mechanistically.
**Does exploitation actually slow degradation, and is there a critical particle
size?** The enzyme is a public good: its products diffuse away, so on a small
particle a degrader loses most of what it makes, while on a large one the
boundary layer keeps the products near the surface. There should be a particle
size below which degraders cannot hold their own products and are outcompeted,
and above which they persist — with degradation rate non-monotonic in particle
size.

**The collective property.** A spatial public-goods dilemma with a critical
length scale; succession as something that emerges from attachment, diffusion
and growth rather than being programmed in.

**How to build it.**
- The particle: a sticky sphere (sticky `surfaces` + `cell_adhesion` already
  work) carrying a surface pool of polymer.
- Degrader: `secretor` for the enzyme, attaches, grows on the released
  oligomer (Monod), and pays a cost for making enzyme.
- Cheater: no enzyme, no cost, grows on the same oligomer, attaches and detaches.
- Both: `run_tumble` in the surrounding water, so colonisation and escape are
  part of the dynamics rather than an assumption.
- Sweep particle radius, enzyme diffusivity, and detachment rate.

**What you would measure.** Degrader fraction over time (the succession);
total carbon released per particle vs particle radius; the critical radius; and
whether the cheater's arrival measurably slows hydrolysis.

**Gap to fill.** A surface-bound polymer pool that the enzyme converts into a
diffusible product — a small Vivarium process (hydrolysis at the particle
surface), perhaps 100 lines, alongside the existing diffusion process.

---

## Which to do first

| Topic | New code needed | Time to first result | Strength |
|---|---|---|---|
| 3. β-lactamase phase boundary | none | days | resolves a stated contradiction; sharpest prediction |
| 2. Goldilocks distance | none | 1–2 weeks | most beautiful emergent result; one striking curve |
| 1. *P. aeruginosa* / *S. aureus* | twitching motility | 2–4 weeks | highest clinical impact |
| 4. Marine particle | surface hydrolysis process | 2–4 weeks | best ecology; carbon-cycle relevance |

**Suggested path: 3 then 2.** They share the same machinery — a secreted
molecule, a competing gradient, a length scale — so topic 3 builds the
measurement tools (pair correlations, protection radius, the Damköhler sweep)
that topic 2 then reuses. Together they make one story: *when does a secreted
molecule create spatial structure in a two-species colony, and what length scale
does it pick?* Topics 1 and 4 are then the health and ecology applications of
the same principle.

---

## Sources

- Ibberson CB, Barraza JP, Holmes AL, Cao P, Whiteley M. Precise spatial structure impacts antimicrobial susceptibility of *S. aureus* in polymicrobial wound infections. *PNAS* 119(51):e2212340119, 2022.
- Sánchez-Peña A, Winans JB, Nadell CD, Limoli DH. *Pseudomonas aeruginosa* surface motility and invasion into competing communities enhance interspecies antagonism. *mBio* 15(9), 2024.
- Stacy A, Everett J, Jorth P, Trivedi U, Rumbaugh KP, Whiteley M. Bacterial fight-and-flight responses enhance virulence in a polymicrobial infection. *PNAS* 111(21):7819–7824, 2014.
- Stacy A, Fleming D, Lamont RJ, Rumbaugh KP, Whiteley M. A commensal bacterium promotes virulence of an opportunistic pathogen via cross-respiration. *mBio* 7(3):e00782-16, 2016.
- Dal Co A, van Vliet S, Kiviet DJ, Schlegel S, Ackermann M. Short-range interactions govern the dynamics and functions of microbial communities. *Nat Ecol Evol* 4:366–375, 2020.
- Martins GF, Guardiola-Flores KA, Zaman L, Horowitz JM, Hallinen KM, Wood K. Cooperative antibiotic response in coupled biofilm and planktonic *E. faecalis* communities. *eLife* reviewed preprint 111949, 2026.
- Datta MS, Sliwerska E, Gore J, Polz MF, Cordero OX. Microbial interactions lead to rapid micro-scale successions on model marine particles. *Nat Commun* 7:11965, 2016.
- McNally L, Bernardy E, Thomas J, Kalziqi A, Pentz J, Brown SP, Hammer BK, Yunker PJ, Ratcliff WC. Killing by Type VI secretion drives genetic phase separation and correlates with increased cooperation. *Nat Commun* 8:14371, 2017. (Background on killing-driven spatial segregation.)
