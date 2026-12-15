# Agar colony, 8 h: effect of the bond limit (runs of 2026-12-08)

Four runs, two per model mode. Within a mode, the only difference between the two runs is the bond limit: same script, same seed, same parameters.

| Run | Script and option | Output folder |
|---|---|---|
| base, 4 bonds/cell | `biofilm_bacillus_EndBonds_vivarium.py --max-cell-bonds 4 --hours 8` | `playground/Simbiotics_maxbonds4/` |
| base, 8 bonds/cell | `... --max-cell-bonds 8 --hours 8` | `playground/Simbiotics_maxbonds8/` |
| updated, 3 sites x 1 slot | `biofilm_bacillus_SiteBonds_vivarium.py --sites 3 --slots 1 --hours 8` | `playground/sitebonds_ridges_vivarium_3x1/` |
| updated, 3 sites x 3 slots | `... --sites 3 --slots 3 --hours 8` | `playground/sitebonds_ridges_vivarium_3x3/` |

- In base, MAX_SURFACE_BONDS = 2. As in Java, substrate bonds count inside the per-cell limit, so a cell has 2 or 6 bonds left for other cells.
- The updated runs use the engine after the capsule-volume fix (rod volume πr²(L + 4r/3)).
- Comparing a base run with an updated run is not like for like. The dynamics (Newtonian against overdamped), the time step (0.05 against 0.02 s), the bond rules and the division rule all differ.

Figure: `compare_bond_runs.svg` (`.png`). Numbers: `summary.csv`. Script: `compare_bond_runs.py`.

## Results at 8 h

| Run | Rods | Footprint (µm²) | Mean top height (µm) | Cell-cell bonds per rod | Substrate bonds per rod | Rods per µm² of footprint |
|---|---|---|---|---|---|---|
| base, 4 | 10 545 | 6 111 | 5.21 | 1.55 | 0.58 | 1.73 |
| base, 8 | 9 236 | 5 452 | 5.25 | 2.82 | 0.59 | 1.69 |
| updated, 3x1 | 14 865 | 7 857 | 6.09 | 1.47 | 0.29 | 1.89 |
| updated, 3x3 | 9 446 | 4 691 | 6.50 | 4.41 | 0.23 | 2.01 |

(The rows are the last history sample, t = 7.97 h.)

## What the runs show

1. **More bonds make a smaller, denser, taller colony, and a smaller colony has fewer cells.**
   - Updated: going from 1 slot to 3 slots per site triples the cell-cell bonds per rod (1.47 to 4.41). The footprint shrinks by 40 % (7857 to 4691 µm²), the colony is taller (mean top 6.1 to 6.5 µm) and denser (1.89 to 2.01 rods/µm²). It has 36 % fewer rods (14 865 to 9 446).
   - Base: raising the cap from 4 to 8 nearly doubles the bonds per rod (1.55 to 2.82). The footprint shrinks by 11 % and the colony has 12 % fewer rods. Height barely changes.
   - The rod count follows the footprint because nutrient falls off with height above the agar (DECAY = 0.5 µm). Only cells near the base layer grow at full speed, so a colony that spreads less grows less.
2. **The bond limit is reached in updated but not in base.**
   - Updated, 3x1: bonds per rod level off at about 1.5 by 2 h. Updated, 3x3: about 4.4 by 3 h, about half the 9 slots.
   - Base, 8: bonds per rod are still rising at 8 h (2.8, against at most 6 cell bonds). Base bonds form only between end caps, so they build up slowly.
3. **Substrate bonds per rod fall as the colony thickens,** because only rods touching the agar can hold them. They fall faster in updated, where colonies lift off the floor earlier: the mean top height starts rising at about 1.3 to 1.6 h, against about 1.8 h in base.
4. **Early growth is faster in updated (3x1)**: 117 rods at 2 h against 83 in base. Updated divides by half mass, while base resets both daughters to the birth size (Java's rule). Updated therefore has shorter cycles after the first generation (Validation B01).

## Caveats

- One seed per setting. The differences in rod count (12 % in base, 36 % in updated) come from the bond limit through the footprint, but their exact size has seed-to-seed spread that these runs do not measure.
- "Footprint", "height" and the other measures are as defined in each script's `history` output.
- GRAVITY 0.1 + 6.9e-4 is an effective downward push (the "liquid film" option), applied equally in both modes, not physical buoyancy.
