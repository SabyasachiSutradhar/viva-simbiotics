import sys, json, time, pathlib
import numpy as np
from scipy.spatial import cKDTree
from scipy.sparse import coo_matrix
from scipy.sparse.csgraph import connected_components
S = "/private/tmp/claude-501/-Users-sabyasachisutradhar-Projects-AgmonLab-viva-simbiotics/2741ba17-86c7-4cce-941b-0a2226b8eb97/scratchpad"
sys.path.insert(0, S); sys.path.insert(0, "/Users/sabyasachisutradhar/Projects/AgmonLab/viva-simbiotics")
import table3_spec as T
from viva_simbiotics.simbiotics_core import World

CONTACT = 1.15          # um between centres: two 1.0 um spheres in contact
case, tag = sys.argv[1], sys.argv[2]
w = World.from_json(json.dumps(T.spec(case)))

def clusters():
    """Connected components of the contact graph, under periodic boundaries."""
    p = np.array(w.positions(), dtype=float)
    s = np.array(w.cell_species(), dtype=int)
    q = (p - p.min(axis=0)) % T.BOX
    pairs = cKDTree(q, boxsize=T.BOX).query_pairs(CONTACT, output_type="ndarray")
    n = len(q)
    if len(pairs) == 0:
        return n, np.ones(n), 1, 0.0, 0.0, p, s
    g = coo_matrix((np.ones(len(pairs)), (pairs[:, 0], pairs[:, 1])), shape=(n, n))
    ncomp, lab = connected_components(g, directed=False)
    sizes = np.bincount(lab)
    big = sizes >= 3
    frac3 = sizes[big].sum() / n                      # cells in clusters of 3+
    mixed_frac = 0.0
    if (s == 0).any() and (s == 1).any():
        has0 = np.bincount(lab, weights=(s == 0).astype(float), minlength=ncomp) > 0
        has1 = np.bincount(lab, weights=(s == 1).astype(float), minlength=ncomp) > 0
        both = has0 & has1 & big
        mixed_frac = sizes[both].sum() / n            # cells in two-species clusters
    return n, sizes, sizes.max(), frac3, mixed_frac, p, s

od0 = w.optical_density(0.2, 0.2); t0 = time.time()
n0, _, mx0, f30, mf0, p0, s0 = clusters()
out = pathlib.Path(S) / f"t3_{tag}.csv"
with open(out, "w") as f:
    f.write("t_min,od,od_norm,bonds,max_cluster,frac_in_3plus,frac_in_mixed\n")
    f.write(f"0,{od0:.6f},1.0,0,{mx0},{f30:.4f},{mf0:.4f}\n"); f.flush()
    while w.time() < T.T_END:
        w.run_steps(int(600.0 / T.DT))
        od = w.optical_density(0.2, 0.2)
        _, _, mx, f3, mf, p1, s1 = clusters()
        f.write(f"{w.time()/60:.1f},{od:.6f},{od/od0:.4f},{w.bond_count()},"
                f"{mx},{f3:.4f},{mf:.4f}\n"); f.flush()
np.savez_compressed(pathlib.Path(S) / f"t3snap_{tag}.npz", pos0=p0, spc0=s0,
                    pos1=p1, spc1=s1, od0=od0, od1=od, box=T.BOX)
print(f"{tag}: {n0} cells | od {od0:.4f} -> {od:.4f} (norm {od/od0:.4f}) | "
      f"largest cluster {mx0} -> {mx} | in 3+ {f30:.1%} -> {f3:.1%} | "
      f"in two-species {mf0:.1%} -> {mf:.1%} | bonds {w.bond_count()} | "
      f"{(time.time()-t0)/60:.1f} min")
