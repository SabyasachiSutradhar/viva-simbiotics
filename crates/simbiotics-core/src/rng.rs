//! Random numbers.
//!
//! Java Simbiotics uses `java.util.Random` / `Math.random()` (one global,
//! unseeded stream shared by every thread). That makes Java runs
//! non-reproducible. Here every random draw comes from a seeded
//! xoshiro256++ generator, and per-cell-per-step streams are derived with
//! SplitMix64 hashing so results are identical regardless of how many threads
//! run the step.

/// SplitMix64: a tiny, well-mixed hash used to seed and to derive streams.
#[inline]
pub fn splitmix64(mut x: u64) -> u64 {
    x = x.wrapping_add(0x9E37_79B9_7F4A_7C15);
    let mut z = x;
    z = (z ^ (z >> 30)).wrapping_mul(0xBF58_476D_1CE4_E5B9);
    z = (z ^ (z >> 27)).wrapping_mul(0x94D0_49BB_1331_11EB);
    z ^ (z >> 31)
}

/// xoshiro256++ generator (Blackman & Vigna).
#[derive(Clone, Debug)]
pub struct Rng {
    s: [u64; 4],
}

impl Rng {
    pub fn new(seed: u64) -> Self {
        let mut x = seed;
        let mut s = [0u64; 4];
        for v in s.iter_mut() {
            x = splitmix64(x);
            *v = x;
        }
        Rng { s }
    }

    /// An independent stream for (seed, a, b), e.g. (seed, step, cell_id).
    /// Deterministic and thread-count independent.
    #[inline]
    pub fn stream(seed: u64, a: u64, b: u64) -> Self {
        Rng::new(splitmix64(
            seed ^ splitmix64(a ^ splitmix64(b.wrapping_add(0xA5A5))),
        ))
    }

    #[inline]
    pub fn next_u64(&mut self) -> u64 {
        let result = (self.s[0].wrapping_add(self.s[3]))
            .rotate_left(23)
            .wrapping_add(self.s[0]);
        let t = self.s[1] << 17;
        self.s[2] ^= self.s[0];
        self.s[3] ^= self.s[1];
        self.s[1] ^= self.s[2];
        self.s[0] ^= self.s[3];
        self.s[2] ^= t;
        self.s[3] = self.s[3].rotate_left(45);
        result
    }

    /// Uniform in [0, 1) - the `java.util.Random.nextDouble()` equivalent.
    #[inline]
    pub fn next_f64(&mut self) -> f64 {
        (self.next_u64() >> 11) as f64 * (1.0 / (1u64 << 53) as f64)
    }

    /// Uniform in [lo, hi).
    #[inline]
    pub fn range(&mut self, lo: f64, hi: f64) -> f64 {
        lo + (hi - lo) * self.next_f64()
    }

    /// Port of `cx3dp.utilities.Matrix.randomNoise(k, 3)`: each component
    /// uniform in [-k, k]. NOTE: uniform, not Gaussian - this is what Java
    /// Simbiotics' Brownian force actually uses.
    #[inline]
    pub fn random_noise3(&mut self, k: f64) -> [f64; 3] {
        [
            -k + 2.0 * k * self.next_f64(),
            -k + 2.0 * k * self.next_f64(),
            -k + 2.0 * k * self.next_f64(),
        ]
    }

    /// Port of `Maths.randomUnitVector()` (uniform on the sphere via z, theta).
    pub fn random_unit_vector(&mut self) -> [f64; 3] {
        let theta = self.next_f64() * std::f64::consts::TAU;
        let z = -1.0 + self.next_f64() * 2.0;
        let r = (1.0 - z * z).max(0.0).sqrt();
        [r * theta.cos(), r * theta.sin(), z]
    }

    /// Standard normal via Box-Muller (used by growth-rate variation etc.).
    pub fn normal(&mut self) -> f64 {
        let u1 = self.next_f64().max(f64::MIN_POSITIVE);
        let u2 = self.next_f64();
        (-2.0 * u1.ln()).sqrt() * (std::f64::consts::TAU * u2).cos()
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn uniform_in_unit_interval_and_mean_half() {
        let mut r = Rng::new(1);
        let n = 100_000;
        let mut sum = 0.0;
        for _ in 0..n {
            let x = r.next_f64();
            assert!((0.0..1.0).contains(&x));
            sum += x;
        }
        assert!((sum / n as f64 - 0.5).abs() < 0.01);
    }

    #[test]
    fn streams_are_deterministic_and_distinct() {
        let a1 = Rng::stream(7, 3, 9).next_u64();
        let a2 = Rng::stream(7, 3, 9).next_u64();
        let b = Rng::stream(7, 3, 10).next_u64();
        assert_eq!(a1, a2);
        assert_ne!(a1, b);
    }

    #[test]
    fn unit_vectors_have_unit_length() {
        let mut r = Rng::new(5);
        for _ in 0..1000 {
            let v = r.random_unit_vector();
            let n = (v[0] * v[0] + v[1] * v[1] + v[2] * v[2]).sqrt();
            assert!((n - 1.0).abs() < 1e-12);
        }
    }
}
