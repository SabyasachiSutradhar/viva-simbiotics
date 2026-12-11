import sys, json, time, pathlib
S = "/private/tmp/claude-501/-Users-sabyasachisutradhar-Projects-AgmonLab-viva-simbiotics/2741ba17-86c7-4cce-941b-0a2226b8eb97/scratchpad"
sys.path.insert(0, S); sys.path.insert(0, "/Users/sabyasachisutradhar/Projects/AgmonLab/viva-simbiotics")
import fig5e_spec as F
from viva_simbiotics.simbiotics_core import World
case, tag = sys.argv[1], sys.argv[2]
F.K_STREP, F.K_ACTINO, F.K_CROSS = float(sys.argv[3]), float(sys.argv[4]), 0.0
F.SPECIFIC_K = float(sys.argv[5])
w = World.from_json(json.dumps(F.spec(case)))
od0 = w.optical_density(0.2, 0.2); t0 = time.time()
with open(pathlib.Path(S) / f"final_{tag}.csv", "w") as f:
    f.write("t_min,od,od_norm,bonds,wall_s\n"); f.write(f"0,{od0:.6f},1.0,0,0\n"); f.flush()
    while w.time() < F.T_END:
        w.run_steps(int(300.0 / F.DT))
        od = w.optical_density(0.2, 0.2)
        f.write(f"{w.time()/60:.1f},{od:.6f},{od/od0:.4f},{w.bond_count()},{time.time()-t0:.0f}\n")
        f.flush()
print(f"{tag} done {(time.time()-t0)/60:.1f} min")
