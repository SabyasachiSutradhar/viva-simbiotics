import sys, json, time, pathlib
import numpy as np
S = "/private/tmp/claude-501/-Users-sabyasachisutradhar-Projects-AgmonLab-viva-simbiotics/2741ba17-86c7-4cce-941b-0a2226b8eb97/scratchpad"
sys.path.insert(0, S); sys.path.insert(0, "/Users/sabyasachisutradhar/Projects/AgmonLab/viva-simbiotics")
import fig5e_spec as F
from viva_simbiotics.simbiotics_core import World

case, tag = sys.argv[1], sys.argv[2]
F.K_STREP, F.K_ACTINO, F.K_CROSS = float(sys.argv[3]), float(sys.argv[4]), 0.0
F.SPECIFIC_K = float(sys.argv[5])
w = World.from_json(json.dumps(F.spec(case)))

def grab():
    return (np.array(w.positions(), dtype=float),
            np.array(w.cell_species(), dtype=int),
            float(w.optical_density(0.2, 0.2)), int(w.bond_count()))

p0, s0, od0, b0 = grab()
t0 = time.time()
w.run_until(F.T_END)
p1, s1, od1, b1 = grab()
np.savez_compressed(pathlib.Path(S) / f"snap_{tag}.npz",
                    pos0=p0, spc0=s0, od0=od0, bonds0=b0,
                    pos1=p1, spc1=s1, od1=od1, bonds1=b1,
                    box=[F.COLUMN_XZ, F.COLUMN_Y, F.COLUMN_XZ], t_end=F.T_END)
print(f"{tag}: {len(p0)} -> {len(p1)} cells, od {od0:.4f} -> {od1:.4f} "
      f"({(1-od1/od0)*100:.1f}% down), bonds {b1}, {(time.time()-t0)/60:.1f} min")
