//! Drag of a node from its size, for the overdamped dynamics of `"mode":
//! "updated"` (port extension, not in Java).
//!
//! Units: um, s, pN; viscosity in pN s / um^2 (water = 1e-3).
//! * Sphere: Stokes, `gamma = 6 pi eta r`.
//! * Rod (two end nodes): slender-body drag of a cylinder of length `L` (end to
//!   end) and diameter `d = 2r`, aspect ratio `p = L/d`, with the end
//!   corrections of Tirado & Garcia de la Torre (1979, 1980):
//!   `gamma_par  = 2 pi eta L / (ln p + nu_par)`,
//!   `gamma_perp = 4 pi eta L / (ln p + nu_perp)`,
//!   `nu_par = -0.207 + 0.980/p - 0.133/p^2`,
//!   `nu_perp = 0.839 + 0.185/p + 0.233/p^2`; each end node carries half.
//!   Below `p = 1.5` the formulas leave their range of validity; the rod is
//!   then treated as a sphere of the same volume.

use std::f64::consts::PI;

/// Boltzmann constant in pN um / K.
pub const BOLTZMANN: f64 = 1.380649e-5;

/// Thermal energy kT in pN um.
pub fn kt(temperature_k: f64) -> f64 {
    BOLTZMANN * temperature_k
}

/// Stokes drag of a sphere of radius `r`.
pub fn sphere_drag(eta: f64, r: f64) -> f64 {
    6.0 * PI * eta * r
}

/// (drag along the axis, drag across the axis) of ONE end node of a rod of
/// radius `r` whose end caps' centres are `spine` apart (end to end length
/// `spine + 2r`).
pub fn rod_cap_drag(eta: f64, r: f64, spine: f64) -> (f64, f64) {
    let l = spine.max(0.0) + 2.0 * r;
    let p = l / (2.0 * r);
    if !(p >= 1.5) {
        let volume = PI * r * r * spine.max(0.0) + 4.0 / 3.0 * PI * r.powi(3);
        let r_eq = (volume * 3.0 / (4.0 * PI)).cbrt();
        let g = sphere_drag(eta, r_eq) / 2.0;
        return (g, g);
    }
    let lp = p.ln();
    let nu_par = -0.207 + 0.980 / p - 0.133 / (p * p);
    let nu_perp = 0.839 + 0.185 / p + 0.233 / (p * p);
    let g_par = 2.0 * PI * eta * l / (lp + nu_par);
    let g_perp = 4.0 * PI * eta * l / (lp + nu_perp);
    (g_par / 2.0, g_perp / 2.0)
}

/// Isotropic variant: one drag for both directions
/// (`"rod_drag": "isotropic"`).
///
/// The orientation average of the MOBILITY is what is isotropic, not the
/// average of the drag: a freely tumbling rod has
/// `M_eff = (M_par + 2 M_perp) / 3`, so
/// `gamma_eff = 3 / (1/gamma_par + 2/gamma_perp)`, the harmonic mean. The
/// arithmetic mean `(gamma_par + 2 gamma_perp) / 3` over-damps; at the aspect
/// ratio of a dividing B. subtilis rod (p = 3.5) the two differ by 0.85 %.
pub fn rod_cap_drag_isotropic(eta: f64, r: f64, spine: f64) -> (f64, f64) {
    let (a, b) = rod_cap_drag(eta, r, spine);
    let g = 3.0 / (1.0 / a + 2.0 / b);
    (g, g)
}


// ---------------------------------------------------------------------------
// The `rod_drag_anisotropy` force pass (base mode).
// ---------------------------------------------------------------------------

use crate::forces::Force;
use crate::vec3::{self, V3};
use crate::world::World;

impl World {
    /// `rod_drag_anisotropy`: on each end node of a living rod, add
    /// `-(factor - 1) * gamma * v_perp` (`gamma` = summed friction
    /// constants, `v_perp` = the node's velocity across the rod axis).
    /// Extra drag `-(factor - 1) gamma v_perp` on rod end nodes and, with
    /// `scale_brownian`, `(sqrt(factor) - 1)` times the node's Brownian force
    /// across the axis, so the noise variance across the axis is `factor`
    /// times that along it, as the drag is (fluctuation-dissipation).
    pub(crate) fn rod_drag_anisotropy(&mut self, factor: f64, scale_brownian: bool) {
        let gamma: f64 = self
            .forces
            .iter()
            .map(|f| match *f {
                Force::Friction { constant } => constant,
                _ => 0.0,
            })
            .sum();
        let c = (factor - 1.0) * gamma;
        let noise = if scale_brownian { factor.sqrt() - 1.0 } else { 0.0 };
        if c == 0.0 && noise == 0.0 {
            return;
        }
        for a in 0..self.agents.len() {
            let Some((n0, n1)) = Self::rod_caps(&self.agents, a) else {
                continue;
            };
            let axis = self
                .bounds
                .shortest_vector(self.nodes[n1].body.position, self.nodes[n0].body.position);
            let l = vec3::norm(axis);
            if l <= 0.0 {
                continue;
            }
            let u = vec3::scale(1.0 / l, axis);
            let perp = |x: V3| vec3::sub(x, vec3::scale(vec3::dot(x, u), u));
            for n in [n0, n1] {
                let mut f = vec3::scale(-c, perp(self.nodes[n].body.velocity));
                if noise != 0.0 {
                    f = vec3::add(f, vec3::scale(noise, perp(self.scratch_brownian[n])));
                }
                self.scratch_force[n] = vec3::add(self.scratch_force[n], f);
            }
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn close(a: f64, b: f64, rel: f64) -> bool {
        ((a - b) / b).abs() < rel
    }

    #[test]
    fn sphere_in_water() {
        assert!(close(sphere_drag(1e-3, 0.5), 9.42477796e-3, 1e-8));
    }

    #[test]
    fn rod_slender_body_values() {
        // r = 0.4, spine 2.0 -> L = 2.8, p = 3.5
        let (par, perp) = rod_cap_drag(1e-3, 0.4, 2.0);
        assert!(close(par, 6.6898018e-3, 1e-6), "{par}");
        assert!(close(perp, 8.1311654e-3, 1e-6), "{perp}");
        assert!(perp > par);
    }

    #[test]
    fn degenerate_rod_is_a_sphere_of_equal_volume() {
        let (par, perp) = rod_cap_drag(1e-3, 0.5, 0.0);
        assert!(par.is_finite() && par > 0.0);
        assert_eq!(par, perp);
        assert!(close(par, sphere_drag(1e-3, 0.5) / 2.0, 1e-12));
    }

    #[test]
    fn thermal_energy_at_room_temperature() {
        assert!(close(kt(298.15), 4.1164049e-3, 1e-7));
    }
}
