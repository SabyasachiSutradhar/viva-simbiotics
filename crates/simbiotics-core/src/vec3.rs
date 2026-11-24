//! 3-vector helpers - the subset of `cx3dp.utilities.Matrix` Simbiotics uses
//! (`add`, `subtract`, `scalarMult`, `norm`, `normalize`). Plain `[f64; 3]`
//! keeps the data layout cache-friendly and Copy.

pub type V3 = [f64; 3];

pub const ZERO: V3 = [0.0, 0.0, 0.0];

#[inline]
pub fn add(a: V3, b: V3) -> V3 {
    [a[0] + b[0], a[1] + b[1], a[2] + b[2]]
}
#[inline]
pub fn sub(a: V3, b: V3) -> V3 {
    [a[0] - b[0], a[1] - b[1], a[2] - b[2]]
}
#[inline]
pub fn scale(k: f64, a: V3) -> V3 {
    [k * a[0], k * a[1], k * a[2]]
}
#[inline]
pub fn dot(a: V3, b: V3) -> f64 {
    a[0] * b[0] + a[1] * b[1] + a[2] * b[2]
}
#[inline]
pub fn norm(a: V3) -> f64 {
    dot(a, a).sqrt()
}
/// `Matrix.normalize`: a zero vector stays zero (Java would produce NaN; we
/// guard it because exactly-coincident cells are possible after division).
#[inline]
pub fn normalize(a: V3) -> V3 {
    let n = norm(a);
    if n == 0.0 {
        ZERO
    } else {
        scale(1.0 / n, a)
    }
}
#[inline]
pub fn neg(a: V3) -> V3 {
    [-a[0], -a[1], -a[2]]
}
