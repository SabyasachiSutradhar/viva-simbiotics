//! Neighbour search - replaces `cx3dp.spacialOrganisation` (a distributed
//! Delaunay triangulation plus partition managers, ~21k lines of Java).
//!
//! Simbiotics only ever asks "which cells could be touching this one?".
//! With spheres, two cells can only touch if their centres are closer than
//! `r_i + r_j <= 2 * r_max`. A uniform grid with bin edge >= 2 * r_max
//! answers that exactly: every possible contact partner of a cell lies in its
//! own bin or one of the 26 surrounding bins.
//!
//! Domains in the stress tests are up to 10 000 um per side with 1 um cells,
//! i.e. 10^12 potential bins, almost all empty. So we never allocate a dense
//! array. Instead each step we:
//!   1. compute a packed 63-bit bin key per cell,
//!   2. sort cell indices by key (cells in one bin become contiguous),
//!   3. index the occupied bins in an open-addressing hash table
//!      `key -> (start, end)` into the sorted array.
//! Build cost is O(N log N); each query is 27 O(1) lookups.

use crate::boundary::Bounds;

const BITS: u32 = 21;
const OFFSET: i64 = 1 << (BITS - 1);
const MASK: u64 = (1 << BITS) - 1;

#[inline]
fn pack(ix: i64, iy: i64, iz: i64) -> u64 {
    (((ix + OFFSET) as u64 & MASK) << (2 * BITS))
        | (((iy + OFFSET) as u64 & MASK) << BITS)
        | ((iz + OFFSET) as u64 & MASK)
}

/// Fibonacci hashing. The *high* bits of the product depend on every bit of
/// the key; the low bits only on the key's low bits (= the z bin), so taking
/// low bits would pile whole z-layers of cells into one probe chain.
#[inline]
fn hash(key: u64, shift: u32) -> usize {
    (key.wrapping_mul(0x9E37_79B9_7F4A_7C15) >> shift) as usize
}

#[derive(Default)]
pub struct SpatialGrid {
    bin: [f64; 3],
    nbins: [i64; 3],
    periodic: [bool; 3],
    min: [f64; 3],
    /// Cell indices sorted by bin key.
    pub order: Vec<u32>,
    sorted_keys: Vec<u64>,
    /// Open-addressing table: (key, start, end); key == u64::MAX means empty.
    table: Vec<(u64, u32, u32)>,
    table_mask: usize,
    table_shift: u32,
}

impl SpatialGrid {
    pub fn new() -> Self {
        Self::default()
    }

    #[inline]
    fn coords(&self, p: [f64; 3]) -> [i64; 3] {
        let mut c = [0i64; 3];
        for a in 0..3 {
            let mut i = ((p[a] - self.min[a]) / self.bin[a]).floor() as i64;
            if self.periodic[a] {
                i = i.rem_euclid(self.nbins[a]);
            }
            c[a] = i;
        }
        c
    }

    /// Rebuild for the given positions. `cutoff` must be >= the largest
    /// possible contact distance (2 * max radius).
    pub fn rebuild(&mut self, positions: &[[f64; 3]], bounds: &Bounds, cutoff: f64) {
        let cutoff = cutoff.max(1e-9);
        let size = bounds.size();
        self.min = bounds.min;
        for a in 0..3 {
            self.periodic[a] = bounds.is_periodic(a);
            // Bins tile periodic axes exactly so wrapped indices line up.
            let n = ((size[a] / cutoff).floor() as i64).max(1);
            self.nbins[a] = n;
            self.bin[a] = if self.periodic[a] {
                size[a] / n as f64
            } else {
                cutoff
            };
        }

        let n = positions.len();
        let mut keyed: Vec<(u64, u32)> = positions
            .iter()
            .enumerate()
            .map(|(i, &p)| {
                let c = self.coords(p);
                (pack(c[0], c[1], c[2]), i as u32)
            })
            .collect();
        keyed.sort_unstable();
        self.order.clear();
        self.sorted_keys.clear();
        self.order.extend(keyed.iter().map(|k| k.1));
        self.sorted_keys.extend(keyed.iter().map(|k| k.0));

        let cap = (2 * n.max(1)).next_power_of_two();
        self.table.clear();
        self.table.resize(cap, (u64::MAX, 0, 0));
        self.table_mask = cap - 1;
        self.table_shift = 64 - cap.trailing_zeros();
        let mut s = 0usize;
        while s < n {
            let key = self.sorted_keys[s];
            let mut e = s + 1;
            while e < n && self.sorted_keys[e] == key {
                e += 1;
            }
            let mut h = hash(key, self.table_shift) & self.table_mask;
            while self.table[h].0 != u64::MAX {
                h = (h + 1) & self.table_mask;
            }
            self.table[h] = (key, s as u32, e as u32);
            s = e;
        }
    }

    /// After the caller has physically reordered its cells into `order`
    /// (cell `order[k]` moved to slot `k`), slot indices are the sorted
    /// positions themselves.
    pub fn set_identity_order(&mut self) {
        for (k, v) in self.order.iter_mut().enumerate() {
            *v = k as u32;
        }
    }

    #[inline]
    fn lookup(&self, key: u64) -> Option<(usize, usize)> {
        let mut h = hash(key, self.table_shift) & self.table_mask;
        loop {
            let (k, s, e) = self.table[h];
            if k == key {
                return Some((s as usize, e as usize));
            }
            if k == u64::MAX {
                return None;
            }
            h = (h + 1) & self.table_mask;
        }
    }

    /// Call `f(j)` for every cell index `j` in the 3x3x3 block of bins around
    /// `p` (including the cell at `p` itself, if any - callers skip self).
    #[inline]
    pub fn for_each_candidate(&self, p: [f64; 3], mut f: impl FnMut(usize)) {
        if self.table.is_empty() {
            return;
        }
        let c = self.coords(p);
        // Collect distinct neighbour bin keys (periodic axes with < 3 bins
        // would otherwise visit the same bin twice).
        let mut keys = [0u64; 27];
        let mut nk = 0;
        for dx in -1..=1i64 {
            for dy in -1..=1i64 {
                for dz in -1..=1i64 {
                    let mut q = [c[0] + dx, c[1] + dy, c[2] + dz];
                    for a in 0..3 {
                        if self.periodic[a] {
                            q[a] = q[a].rem_euclid(self.nbins[a]);
                        }
                    }
                    let k = pack(q[0], q[1], q[2]);
                    if !keys[..nk].contains(&k) {
                        keys[nk] = k;
                        nk += 1;
                    }
                }
            }
        }
        for &k in &keys[..nk] {
            if let Some((s, e)) = self.lookup(k) {
                for &j in &self.order[s..e] {
                    f(j as usize);
                }
            }
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::rng::Rng;

    #[test]
    fn grid_finds_every_pair_within_cutoff() {
        let b = Bounds::centred([30.0, 30.0, 30.0]);
        let mut r = Rng::new(9);
        let pts: Vec<[f64; 3]> = (0..2000)
            .map(|_| {
                [
                    r.range(-15.0, 15.0),
                    r.range(-15.0, 15.0),
                    r.range(-15.0, 15.0),
                ]
            })
            .collect();
        let mut g = SpatialGrid::new();
        let cutoff = 1.3;
        g.rebuild(&pts, &b, cutoff);
        for i in 0..pts.len() {
            let mut found = vec![];
            g.for_each_candidate(pts[i], |j| found.push(j));
            for j in 0..pts.len() {
                let d = b.shortest_vector(pts[i], pts[j]);
                if (d[0] * d[0] + d[1] * d[1] + d[2] * d[2]).sqrt() < cutoff {
                    assert!(found.contains(&j), "missed pair {i}-{j}");
                }
            }
        }
    }

    #[test]
    fn periodic_grid_finds_pairs_across_the_wrap() {
        let mut b = Bounds::centred([10.0, 10.0, 10.0]);
        for a in 0..3 {
            b.kinds[a] = [crate::boundary::BoundaryKind::Cyclical; 2];
        }
        let pts = vec![[4.9, 0.0, 0.0], [-4.9, 0.0, 0.0]];
        let mut g = SpatialGrid::new();
        g.rebuild(&pts, &b, 1.0);
        let mut found = vec![];
        g.for_each_candidate(pts[0], |j| found.push(j));
        assert!(found.contains(&1));
    }
}
