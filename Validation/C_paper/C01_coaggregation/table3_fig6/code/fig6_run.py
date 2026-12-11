"""Figure 6(a,b) analogue: SINGLE species, nonspecific aggregation only.

Table 3 throughout (KR 2.2, KF 2.0, KG 0.0002, rE 3.0), 4.0x density, and
KE = 50: the caption gives no per-panel KE, but the text ties 6(b)'s uniform
aggregates to high KE and says the behaviour saturates above 50, so 50 is the
top of Table 3's 25-50 range. Run length is the caption's 4 simulated hours.
"""
import sys, json, time, pathlib
import numpy as np
from scipy.spatial import cKDTree
from scipy.sparse import coo_matrix
from scipy.sparse.csgraph import connected_components
S = "/private/tmp/claude-501/-Users-sabyasachisutradhar-Projects-AgmonLab-viva-simbiotics/2741ba17-86c7-4cce-941b-0a2226b8eb97/scratchpad"
sys.path.insert(0, S); sys.path.insert(0, "/Users/sabyasachisutradhar/Projects/AgmonLab/viva-simbiotics")
import table3_spec as T
from viva_simbiotics.simbiotics_core import World

T.KE = 50.0
T.T_END = 14400.0                     # 4 h, the Figure 6 caption
CONTACT = 1.15
w = World.from_json(json.dumps(T.spec("gordonii")))

def snap():
    p = np.array(w.positions(), dtype=float)
    q = (p - p.min(axis=0)) % T.BOX
    pr = cKDTree(q, boxsize=T.BOX).query_pairs(CONTACT, output_type="ndarray")
    n = len(q)
    if len(pr) == 0:
        return p, np.ones(n, int), 1, 0.0
    g = coo_matrix((np.ones(len(pr)), (pr[:, 0], pr[:, 1])), shape=(n, n))
    nc, lab = connected_components(g, directed=False)
    sizes = np.bincount(lab)
    return p, sizes[lab], int(sizes.max()), float(sizes[sizes >= 3].sum()) / n

od0 = w.optical_density(0.2, 0.2); t0 = time.time()
p0, cs0, mx0, f0 = snap()
out = pathlib.Path(S) / "fig6_series.csv"
with open(out, "w") as f:
    f.write("t_min,od,od_norm,max_cluster,frac_in_3plus\n")
    f.write(f"0,{od0:.6f},1.0,{mx0},{f0:.4f}\n"); f.flush()
    while w.time() < T.T_END:
        w.run_steps(int(1200.0 / T.DT))        # sample every 20 simulated min
        od = w.optical_density(0.2, 0.2)
        p1, cs1, mx1, f1 = snap()
        f.write(f"{w.time()/60:.1f},{od:.6f},{od/od0:.4f},{mx1},{f1:.4f}\n"); f.flush()
np.savez_compressed(pathlib.Path(S) / "fig6_snap.npz", pos0=p0, csize0=cs0,
                    pos1=p1, csize1=cs1, od0=od0, od1=od, box=T.BOX, ke=T.KE)
print(f"KE={T.KE} single species, {len(p0)} cells, 4 h: od {od0:.4f} -> {od:.4f} "
      f"| largest cluster {mx0} -> {mx1} | in 3+ {f0:.1%} -> {f1:.1%} "
      f"| {(time.time()-t0)/60:.1f} min")
