#!/usr/bin/env python3
"""
Bacillus SiteBonds biofilm on agar: RUN the composite and SAVE its output
through process-bigraph emitters. No figures here; analyze_biofilm.py makes
them from the saved data.

Same model and parameters as playground/biofilm_bacillus_SiteBonds_vivarium.py
(that script is unchanged). This copy only changes how the output is kept.

COMPOSITE
---------
    simbiotics      SimbioticsProcess (Process, interval CONTROL_DT): the Rust
                    World - rods, collisions, site_adhesion bonds, substrate
                    bonds, growth and division.
    biology         PlateNutrientEPS (Step): well-mixed plate nutrient, Monod
                    growth rate and EPS level of each cell.
    series_emitter  one row every CONTROL_DT: time, rod count, plate level S,
                    bond counts, wall-clock seconds.
    frames_emitter  one row every FRAME_DT: every rod's end caps, id and EPS
                    level, plus S and the bond counts.

Both emitters write to the format chosen with --format:

    parquet   viva_emitters.ParquetEmitter  -> data/parquet/{series,frames}/
    sqlite    viva_emitters.SQLiteEmitter   -> data/history.db (JSON rows)
    xarray    viva_emitters.XArrayEmitter   -> data/{series,frames}.zarr

The rod count changes from frame to frame. Parquet and SQLite store the
ragged lists as they are. XArray (zarr) needs a fixed shape, so the rod arrays
are padded to XARRAY_CAP rods (zeros, id -1; not NaN, which the zarr delta
filter would smear into the next rows). n_rods gives the real count.

Each emitter class is wrapped by recorder() below, which
  * records only when the simulated time reaches the next multiple of its
    interval (so each time is written once),
  * packs the stores into flat typed columns (the same columns for every
    format), and
  * times its own writes, so run_info.json reports the time each format took.

OUTPUT (under playground/biofilm_emit/out_<format>/)
------
    data/...              the emitter files (above)
    data/run_info.json    parameters, stop reason, wall time, emitter write
                          time, size on disk, the tracked seed-cell ids
    data/final_bonds.npz  end points of the cell-cell site bonds at the end
                          (from the World; not a store, so not emitted)

RUN
---
    .venv/bin/python playground/biofilm_emit/run_biofilm.py --format parquet
    .venv/bin/python playground/biofilm_emit/run_biofilm.py --format sqlite --hours 2
    .venv/bin/python playground/biofilm_emit/analyze_biofilm.py --format parquet
"""

from __future__ import annotations

import argparse
import json
import pathlib
import shutil
import sys
import time

import numpy as np

HERE = pathlib.Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parent.parent))      # the repo root

FORMATS = ("parquet", "sqlite", "xarray")

# =============================================================================
# PARAMETERS (copied from biofilm_bacillus_SiteBonds_vivarium.py)
# =============================================================================
# --- cells -------------------------------------------------------------------
R_ROD = 0.4              # um, rod radius
L_BIRTH = 2.0            # um, spine length at birth (2.8 um end to end)
DT = 0.05                # s, engine timestep

# --- nutrient ----------------------------------------------------------------
N0 = 1.0                 # agar nutrient level at t = 0
DECAY = 1.0              # um, fall-off of nutrient with height above the
                         # bottom layer (layers are 2 R_ROD = 0.8 um apart)
KS = 0.15                # Monod half-saturation
MU_MAX = np.log(2) / 1200.0   # 1/s, 20 min doubling at saturation
N_PLATE = 1e5            # biomass the whole plate can feed

# --- growth-rate variability -------------------------------------------------
GROWTH_CV = 0.15         # each cell grows at MU * f, f ~ N(1, GROWTH_CV)
                         # (clipped to 0.5-1.5), drawn at birth
DIVISION_DROP = 0.7      # a cell whose mass falls below this fraction of
                         # its last value has divided: redraw its f

# --- EPS level ---------------------------------------------------------------
EPS_MIN_FRAC = 0.01      # level at saturating nutrient (monod -> 1)
EPS_HILL = 1.0

# --- cell-cell bonds (site_adhesion) -----------------------------------------
SITES = 3                # binding sites along a spine (ends + middle)
SLOTS = 3                # bonds per site
SITE_RANGE = 0.50        # um
CELL_SPRING_K = 1.0      # spring constant of each bond at e = 1 (k = K * e)
BOND_RATE = 1.0          # 1/s per free pair of sites at e = 1
BOND_CHECK_DT = 1.0      # s between searches for new bonds
K0 = 0.0001              # 1/s, detachment rate of an unloaded bond
F0 = 100.0               # characteristic detachment force

# --- substrate bonds ---------------------------------------------------------
SUB_SPRING = 1.0
SUB_RATE = 1.0           # 1/s
SUB_EXTENSION = 0.5
MAX_SUB_BONDS_PER_CAP = 1

# --- other mechanics ---------------------------------------------------------
COLLISION_K = 100.0
DRAG = 5.0               # friction along a rod (and on spheres)
ROD_DRAG_FACTOR = 1.3    # rods: drag across the axis = this * DRAG
BROWNIAN = 0.358
GRAVITY = 6.9e-4

# --- run ---------------------------------------------------------------------
BOX_XZ = 350.0           # um, box width (x and z)
BOX_Y = 50.0             # um, box height
SEED_N = 5               # rods at t = 0 ...
SEED_RADIUS = 10.0       # ... in a disc of this radius (um)
SEED = 1
T_END = 9 * 3600.0       # s
MAX_RODS = 80000
MAX_WALL_S = 6 * 3600    # s of wall-clock time
CONTROL_DT = 20.0        # s between nutrient / growth / EPS updates
REPORT_DT = 120.0        # s between log lines

# --- what the emitters keep --------------------------------------------------
FRAME_DT = 180.0         # s of simulated time between saved frames
XARRAY_CAP = int(MAX_RODS * 1.1)   # rods per padded xarray frame (the run
                         # stops at MAX_RODS, checked once per CONTROL_DT, so
                         # the last frame can hold a few more)

# --- analysis / figures (read by analyze_biofilm.py) -------------------------
BIN = 1                  # um, bin of the density figure
ANIM_FPS = 12
ROD_ALPHA = 0.8          # rod opacity
GREY_ALPHA = 0.5         # opacity of the grey rods in bacillus_top_eps.mp4
TRACK_COLORS = ["#E6194B", "#3CB44B", "#4363D8", "#F58231", "#911EB4"]
HMAP_BIN = 1.0           # um, bin of the top-surface height map
RADIAL_BIN = 2.0         # um, ring width for the azimuthal mean height
RIDGE_SMOOTH = 1         # um, Gaussian width that hides single-rod speckle
RING_FRACS = (0.5, 0.75) # rings (fraction of colony radius) for the spectra
RING_BAND = 4.0          # um, radial width averaged along each ring

Y_FLOOR = -BOX_Y / 2


def out_dir(fmt):
    return HERE / f"out_{fmt}"


# =============================================================================
# THE ENGINE MODEL
# =============================================================================
def model():
    return {
        "domain": {"size": [BOX_XZ, BOX_Y, BOX_XZ]},
        "boundaries": {"x": "solid", "y": "solid", "z": "solid"},
        "constants": {"TIME_STEP": DT},
        "forces": [
            {"type": "collisions_complete", "k": COLLISION_K},
            {"type": "site_adhesion", "range": SITE_RANGE,
             "strength": CELL_SPRING_K, "rate": BOND_RATE,
             "sites": SITES, "slots": SLOTS, "k0": K0, "f0": F0,
             "form_interval": BOND_CHECK_DT},
            {"type": "friction", "constant": DRAG},
            {"type": "rod_drag_anisotropy", "perpendicular_factor": ROD_DRAG_FACTOR},
            {"type": "brownian", "constant": BROWNIAN},
            {"type": "gravity", "constant": GRAVITY},
            {"type": "interactions"},   # applies the spine and substrate bonds
        ],
        "interaction_mechanisms": [{
            "id": "substratum_bond", "spring_constant": SUB_SPRING,
            "extension_percentage": SUB_EXTENSION, "spring_offset": 0.0,
            "rate": SUB_RATE,
        }],
        "interactions": [{"id": "i_sub", "partner_a": "adhesin",
                          "partner_b": "agar", "mechanism": "substratum_bond"}],
        "surface_properties": [{"id": "substratum",
                                "surface_structures": "agar"}],
        "surfaces": {"y": {"min": "agar"}},
        "species": [{
            "name": "cell",
            "morphology": {"type": "bacillus", "length": L_BIRTH,
                           "radius": R_ROD},
            "behaviours": [
                {"type": "constant_growth", "rate": 0.0, "deviation": 0.1},
                {"type": "mitosis"},
                {"type": "cell_adhesion", "sites": [{"site_id": "adhesin"}],
                 "max_surface_bonds_per_cap": MAX_SUB_BONDS_PER_CAP,
                 "can_bond_to_self": False},
            ],
        }],
        "populations": [], "seed": SEED,
    }


def seed_cells(y_floor, rng):
    """SEED_N rods lying flat on the agar at random in-plane angles."""
    spacing = (L_BIRTH + 2 * R_ROD) * 1.25
    y = y_floor + R_ROD
    placed, cells = [], []
    tries = 0
    while len(placed) < SEED_N and tries < 20000:
        tries += 1
        r = SEED_RADIUS * np.sqrt(rng.random())
        a = rng.uniform(0, 2 * np.pi)
        c = np.array([r * np.cos(a), r * np.sin(a)])
        if placed and np.min(np.linalg.norm(np.array(placed) - c, axis=1)) < spacing:
            continue
        th = rng.uniform(0, np.pi)
        cells.append({"species": "cell", "position": [float(c[0]), y, float(c[1])],
                      "orientation": [float(np.cos(th)), 0.0, float(np.sin(th))]})
        placed.append(c)
    return cells


# =============================================================================
# RECORDS: what each emitter row holds (the same columns in every format)
# =============================================================================
SERIES_PORTS = ("time", "population", "plate_level", "bond_counts")
FRAME_PORTS = ("time", "agent_ids", "agent_ends", "cell_eps", "plate_level",
               "bond_counts")
SERIES_COLUMNS = ("population", "plate_level", "site_bonds", "surface_bonds",
                  "site_formed", "site_ended", "wall_s")
FRAME_SCALARS = ("n_rods", "plate_level", "site_bonds", "surface_bonds")
FRAME_ARRAYS = {"agent_ids": "<i8", "agent_ends": "<f4", "cell_eps": "<f4"}
FRAME_WIDTH = {"agent_ids": 1, "agent_ends": 6, "cell_eps": 1}

RUN_T0 = time.time()     # reset at the start of the run


def _bonds(st):
    bc = st["bond_counts"]
    return {"site_bonds": int(bc.get("site", 0)),
            "surface_bonds": int(bc.get("cell_surface", 0)),
            "site_formed": int(bc.get("site_formed", 0)),
            "site_ended": int(bc.get("site_ended", 0))}


def pack_series(st):
    b = _bonds(st)
    return {"time": float(st["time"]), "population": int(st["population"]),
            "plate_level": float(st["plate_level"]),
            "site_bonds": b["site_bonds"], "surface_bonds": b["surface_bonds"],
            "site_formed": b["site_formed"], "site_ended": b["site_ended"],
            "wall_s": time.time() - RUN_T0}


def pack_frame(st, cap=0):
    """Rod arrays as flat typed vectors: ends (6 per rod: p0 xyz, p1 xyz),
    ids and EPS levels. With cap > 0 (xarray) they are padded to cap rods
    with zeros (NaN padding breaks the zarr delta filter)."""
    ids = np.asarray(st["agent_ids"], dtype=np.int64)
    ends = np.asarray(st["agent_ends"], dtype=np.float32).reshape(-1)
    eps = np.asarray(st["cell_eps"], dtype=np.float32)
    n = len(ids)
    if len(eps) != n or len(ends) != 6 * n:
        raise RuntimeError("PlateNutrientEPS did not run on the current rods")
    if cap:
        if n > cap:
            raise RuntimeError(f"{n} rods > XARRAY_CAP = {cap}; raise XARRAY_CAP")
        ids = np.concatenate([ids, np.full(cap - n, -1, np.int64)])
        ends = np.concatenate([ends, np.zeros(6 * (cap - n), np.float32)])
        eps = np.concatenate([eps, np.zeros(cap - n, np.float32)])
    b = _bonds(st)
    return {"time": float(st["time"]), "n_rods": n,
            "plate_level": float(st["plate_level"]),
            "site_bonds": b["site_bonds"], "surface_bonds": b["surface_bonds"],
            "agent_ids": ids, "agent_ends": ends, "cell_eps": eps}


def recorder(base):
    """`base` emitter class -> one that records every `every` s of simulated
    time, packs the stores into the record above, and times its writes."""

    class Recorder(base):
        config_schema = {
            **base.config_schema,
            "every": {"_type": "float", "_default": 0.0},
            "record": {"_type": "string", "_default": "series"},
            "cap": {"_type": "integer", "_default": 0},
        }

        def __init__(self, config, core):
            config = dict(config)
            if base.__name__ == "XArrayEmitter":
                config.update(xarray_config(config["record"],
                                            int(config.get("cap") or 0),
                                            config["out_uri"]))
            self._every = float(config["every"])
            self._record = config["record"]
            self._cap = int(config.get("cap") or 0)
            self._next = 0.0
            self.last_time = None
            self.rows = 0
            self.write_s = 0.0
            t = time.perf_counter()
            super().__init__(config, core)
            self.write_s += time.perf_counter() - t

        def record_now(self, state):
            row = (pack_series(state) if self._record == "series"
                   else pack_frame(state, self._cap))
            t = time.perf_counter()
            super().update(row)
            self.write_s += time.perf_counter() - t
            self.last_time = row["time"]
            self.rows += 1

        def update(self, state):
            t = float(state["time"])
            if t + 1e-6 < self._next or t == self.last_time:
                return {}
            while self._next <= t + 1e-6:
                self._next += self._every
            self.record_now(state)
            return {}

        def finish(self):
            t = time.perf_counter()
            try:
                self.close(success=True)       # Parquet, XArray
            except TypeError:
                self.close()                   # SQLite
            self.write_s += time.perf_counter() - t

    Recorder.__name__ = f"Recorder{base.__name__}"
    return Recorder


def xarray_config(record, cap, out_uri):
    """XArrayEmitter settings for a record: one variable per column; the rod
    arrays are fixed-length vectors of cap rods."""
    from viva_emitters.xarray_emitter.view import view_from_emit_paths
    if record == "series":
        ports, coords, dtypes = list(SERIES_COLUMNS), {}, {}
        dtypes = {k: "<i8" for k in ("population", "site_bonds", "surface_bonds",
                                     "site_formed", "site_ended")}
    else:
        ports = list(FRAME_SCALARS) + list(FRAME_ARRAYS)
        coords = {k: np.arange(FRAME_WIDTH[k] * cap) for k in FRAME_ARRAYS}
        dtypes = {"n_rods": "<i8", "site_bonds": "<i8", "surface_bonds": "<i8",
                  **FRAME_ARRAYS}
    view = view_from_emit_paths(ports, coords=coords or None)
    for k, dt in dtypes.items():
        view[0]["variables"][k][0]["dtype"] = dt
    return {
        "view": view,
        # 3 rows in memory for frames (each up to ~2 MB per array), 200 for
        # the small series; the recorder already picks the rows to keep
        "transducer": {"predicate": [[{"subsample": {"interval": 1}}]],
                       "buffer": {"size": 3 if record == "frames" else 200}},
        "writer": {"backend": "zarr", "store": out_uri, "buffers_per_chunk": 1,
                   "backend_config": {"format": 3}},
        "output_metadata": coords,
        "metadata": {"experiment_id": record, "variant": 0, "lineage_seed": 0},
    }


def emitter_step(fmt, record, ports, every, data):
    """The composite node of one recording emitter."""
    wires = {k: ["stores", k] for k in ports}
    config = {"emit": {k: "node" for k in ports}, "every": every,
              "record": record}
    if fmt == "parquet":
        config.update(out_dir=str(data / "parquet"),
                      batch_size=10 if record == "frames" else 200,
                      metadata={"experiment_id": record})
    elif fmt == "sqlite":
        config.update(file_path=str(data), db_file="history.db",
                      simulation_id=record, name=record,
                      batch_size=1 if record == "frames" else 50)
    else:
        config.update(out_uri=str(data / f"{record}.zarr"),
                      cap=XARRAY_CAP if record == "frames" else 0)
    return {"_type": "step", "address": f"local:Record{fmt.capitalize()}",
            "config": config, "inputs": wires}


def build_core_with_recorders():
    from viva_simbiotics.core import build_core
    from viva_emitters import ParquetEmitter, SQLiteEmitter, XArrayEmitter
    core = build_core()
    core.register_link("RecordParquet", recorder(ParquetEmitter))
    core.register_link("RecordSqlite", recorder(SQLiteEmitter))
    core.register_link("RecordXarray", recorder(XArrayEmitter))
    return core


# =============================================================================
# THE COMPOSITE
# =============================================================================
SIM_OUTPUTS = ("time", "population", "agent_ids", "agent_masses", "agent_ends",
               "bond_counts")
BIO_OUTPUTS = ("cell_growth_rates", "cell_eps_levels", "plate_level", "cell_eps")


def colony_composite(y_floor, fmt, data):
    spec = model()
    spec["cells"] = seed_cells(y_floor, np.random.default_rng(SEED))
    return {
        "simbiotics": {
            "_type": "process", "address": "local:SimbioticsProcess",
            "config": {"spec": spec, "emit_agents": True, "emit_detail": True},
            "interval": CONTROL_DT,
            "inputs": {"cell_growth_rates": ["stores", "cell_growth_rates"],
                       "cell_eps_levels": ["stores", "cell_eps_levels"]},
            "outputs": {k: ["stores", k] for k in SIM_OUTPUTS},
        },
        "biology": {
            "_type": "step", "address": "local:PlateNutrientEPS",
            "config": {"n0": N0, "n_plate": N_PLATE, "decay": DECAY, "ks": KS,
                       "mu_max": MU_MAX, "r_rod": R_ROD, "y_floor": y_floor,
                       "eps_min_frac": EPS_MIN_FRAC, "eps_hill": EPS_HILL,
                       "growth_cv": GROWTH_CV, "division_drop": DIVISION_DROP,
                       "control_dt": CONTROL_DT, "seed": SEED + 1},
            "inputs": {k: ["stores", k] for k in
                       ("time", "agent_ids", "agent_ends", "agent_masses")},
            "outputs": {k: ["stores", k] for k in BIO_OUTPUTS},
        },
        "series_emitter": emitter_step(fmt, "series", SERIES_PORTS,
                                       CONTROL_DT, data),
        "frames_emitter": emitter_step(fmt, "frames", FRAME_PORTS,
                                       FRAME_DT, data),
        "stores": {},
    }


def params():
    """The UPPER_CASE settings of this module, for run_info.json."""
    out = {}
    for k, v in globals().items():
        if k.isupper() and not k.startswith("_") and k != "HERE":
            if isinstance(v, (int, float, str, bool)) or v is None:
                out[k] = v
            elif isinstance(v, (list, tuple)):
                out[k] = list(v)
    return out


def dir_size(p):
    return sum(f.stat().st_size for f in pathlib.Path(p).rglob("*") if f.is_file())


# =============================================================================
# THE RUN
# =============================================================================
def run(fmt, t_end):
    global RUN_T0
    import process_bigraph as pb

    out = out_dir(fmt)
    data = out / "data"
    if data.exists():
        shutil.rmtree(data)            # a fresh run replaces the old output
    data.mkdir(parents=True)

    RUN_T0 = time.time()
    sim = pb.Composite({"state": colony_composite(Y_FLOOR, fmt, data)},
                       core=build_core_with_recorders())
    world = sim.state["simbiotics"]["instance"].world     # read at the end
    emitters = [sim.state[k]["instance"] for k in ("series_emitter",
                                                   "frames_emitter")]
    st = sim.state["stores"]
    sim.run(0.0)                       # the step runs on the seeded rods
    tracked = [int(i) for i in st["agent_ids"]][:len(TRACK_COLORS)]
    print(f"format {fmt}: output -> {data}\nseeded {len(tracked)} rods; "
          f"frames every {FRAME_DT:g} s, series every {CONTROL_DT:g} s\n")

    next_report, stop = 0.0, ""
    while True:
        t = float(st["time"])
        if t >= t_end:
            break
        if st["population"] >= MAX_RODS:
            stop = f"rod cap {MAX_RODS}"; break
        if time.time() - RUN_T0 > MAX_WALL_S:
            stop = f"wall-clock budget {MAX_WALL_S:g} s"; break
        e = np.asarray(st["agent_ends"], dtype=float).reshape(-1, 2, 3)
        cx = e.mean(axis=1)
        rad = np.hypot(cx[:, 0], cx[:, 2])
        if rad.max() > 0.88 * BOX_XZ / 2:
            stop = "colony reached the box wall"; break
        if t >= next_report:
            b = _bonds(st)
            print(f"  t = {t/3600:5.2f} h   rods {len(cx):6d}"
                  f"   height {cx[:, 1].max() - Y_FLOOR:5.1f} um"
                  f"   radius {rad.max():5.1f} um"
                  f"   S {float(st['plate_level']):5.3f}"
                  f"   cell bonds {b['site_bonds']}"
                  f"   substrate bonds {b['surface_bonds']}"
                  f"   wall {time.time() - RUN_T0:7.0f} s", flush=True)
            next_report += REPORT_DT
        sim.run(CONTROL_DT)            # simbiotics, then the step, then emitters

    # the final state goes into both emitters too (if not just recorded)
    t = float(st["time"])
    for em in emitters:
        if em.last_time != t:
            em.record_now(st)
        em.finish()
    wall = time.time() - RUN_T0

    bonds = np.array(world.site_bond_points(), dtype=float).reshape(-1, 2, 3)
    np.savez_compressed(data / "final_bonds.npz", bond_points=bonds, t=t)
    emitted = {k: dict(rows=em.rows, write_s=round(em.write_s, 3))
               for k, em in zip(("series", "frames"), emitters)}
    size = dir_size(data)
    info = dict(format=fmt, stop=stop or "t_end", t_end_s=t,
                rods=int(st["population"]), wall_s=round(wall, 1),
                emitters=emitted, output_bytes=size,
                tracked=tracked, y_floor=Y_FLOOR, params=params())
    (data / "run_info.json").write_text(json.dumps(info, indent=2))

    print(f"\nstopped ({info['stop']}): {info['rods']} rods, "
          f"{t/3600:.2f} h in {wall:.0f} s wall")
    for k, v in emitted.items():
        print(f"  {k:6s} emitter: {v['rows']:5d} rows, {v['write_s']:8.2f} s writing")
    print(f"  output {size/1e6:.1f} MB in {data}")


def main():
    ap = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    ap.add_argument("--format", choices=FORMATS, required=True,
                    help="emitter backend for the output")
    ap.add_argument("--hours", type=float, default=T_END / 3600,
                    help=f"simulated hours (default {T_END/3600:g})")
    args = ap.parse_args()
    run(args.format, args.hours * 3600)


if __name__ == "__main__":
    main()
