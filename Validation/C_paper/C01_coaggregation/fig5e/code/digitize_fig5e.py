"""Digitize the magenta (4.0x) curves of Naylor et al. 2017 Figure 5(e).

The three curves share one colour and are told apart by vertical order, which
is safe here because they never cross: S. gordonii (circles) stays above
A. oris (squares), which stays above the coaggregating mix (triangles). Only
columns showing all three curves separately are measured; the rest, including
the first minutes where the curves sit on top of each other, are interpolated.
"""
import numpy as np, pathlib
from PIL import Image

S = pathlib.Path("/private/tmp/claude-501/-Users-sabyasachisutradhar-Projects-AgmonLab-viva-simbiotics/2741ba17-86c7-4cce-941b-0a2226b8eb97/scratchpad")
L, R, T, B = 1922, 3037, 1729, 2598
X0, X1, T0, T1 = 2.0, 1114.0, 0.0, 300.0
Y0, Y1, OD0, OD1 = 2.0, 867.0, 3.0, 0.0
NAMES = ["S. gordonii", "A. oris", "S. gordonii + A. oris"]

im = np.array(Image.open(S / "fig5/page9-09.png").convert("RGB")).astype(int)
inner = im[T:B + 1, L:R + 1]
r, g, b = inner[:, :, 0], inner[:, :, 1], inner[:, :, 2]
mag = (r > 110) & (r < 215) & (g < 90) & (b > 110) & (b < 215)

def to_t(x): return T0 + (x - X0) * (T1 - T0) / (X1 - X0)
def to_od(y): return OD0 + (y - Y0) * (OD1 - OD0) / (Y1 - Y0)

def clusters(ys, gap=10):
    out, cur = [], [ys[0]]
    for v in ys[1:]:
        if v - cur[-1] <= gap: cur.append(v)
        else: out.append(float(np.mean(cur))); cur = [v]
    out.append(float(np.mean(cur)))
    return out

BIN = 3
seen = []
for lo in range(0, mag.shape[1] - BIN, BIN):
    ys = np.where(mag[:, lo:lo + BIN].any(axis=1))[0]
    if len(ys) == 0: continue
    cs = clusters(ys)
    if len(cs) == 3:                       # all three resolved in this column
        seen.append((lo + BIN / 2.0, sorted(cs)))

print(f"columns with all three curves resolved: {len(seen)} "
      f"(t {to_t(seen[0][0]):.1f} to {to_t(seen[-1][0]):.1f} min)")

xs = np.array([s[0] for s in seen])
# Before the curves separate they sit on top of each other, so anchor t = 0 at
# their common value (the topmost magenta pixels at the left edge) and let the
# interpolation run from there instead of extrapolating flat.
left = np.where(mag[:, :12].any(axis=1))[0]
od_start = to_od(float(left.min()) + 6.0)      # +6: centre of a marker, not its rim
print(f"common start at t=0: OD {od_start:.3f}")
grid = np.linspace(0.0, 300.0, 151)            # every 2 min
curves = {}
for k, name in enumerate(NAMES):
    ys = np.array([s[1][k] for s in seen])
    t = np.concatenate(([0.0], to_t(xs)))
    od = np.concatenate(([od_start], to_od(ys)))
    curves[name] = np.interp(grid, t, od)

od_max = max(c.max() for c in curves.values())
with open(S / "fig5e_digitized.csv", "w") as f:
    f.write("curve,t_min,od600,od_norm\n")
    for name, od in curves.items():
        for t, v in zip(grid, od):
            f.write(f"{name},{t:.1f},{v:.4f},{v/od_max:.4f}\n")
for name, od in curves.items():
    print(f"{name:24s} OD {od[0]:.3f} -> {od[-1]:.3f}   normalised {od[0]/od_max:.3f} -> {od[-1]/od_max:.3f}")
print(f"\nmax OD = {od_max:.3f} -> 1.0; wrote {S/'fig5e_digitized.csv'}")
