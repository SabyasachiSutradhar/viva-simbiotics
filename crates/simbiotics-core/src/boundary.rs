//! Port of `simbiotics.core.boundaries.BoundaryCondition`, the library
//! boundaries (`library.boundaries.*`) and `World.collideWithBoundary`.
//!
//! The world is an axis-aligned box. Each axis has a MIN and a MAX face, and
//! each face has its own boundary condition and an optional surface property
//! (binding-site "structures" for cell-surface adhesion).

use crate::agent::BoundaryContact;
use crate::geometry::Sphere;

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum BoundaryKind {
    /// `SolidBoundary`: position clamped to `wall -/+ radius`, the velocity
    /// component reversed and scaled by `COLLISION_ELASTICITY`.
    Solid,
    /// `CyclicalBoundary`: a node leaving through MAX re-enters at MIN.
    Cyclical,
    /// `InactiveBoundary`: nothing happens; nodes may leave the box.
    Inactive,
    /// `FrictionBoundary`: velocity reversed on contact, but the node may sink
    /// up to 3 um into the wall before its position is clamped.
    Friction,
    /// `NoReturnBoundary`: a node touching the face is removed.
    NoReturn,
    /// `CyclicalCountingBoundary`: cyclical + counts crossings.
    CyclicalCounting,
    /// `BactostatTestBoundary`: open, counts nodes that leave.
    Bactostat,
}

impl BoundaryKind {
    pub fn parse(s: &str) -> Option<Self> {
        match s.to_ascii_lowercase().as_str() {
            "solid" | "solid_boundary" => Some(Self::Solid),
            "cyclical" | "cyclic" | "periodic" | "cyclical_boundary" => Some(Self::Cyclical),
            "inactive" | "open" | "inactive_boundary" => Some(Self::Inactive),
            "friction" | "friction_boundary" => Some(Self::Friction),
            "no_return" | "noreturn" | "no_return_boundary" => Some(Self::NoReturn),
            "cyclical_counting" | "cyclical_counting_boundary" => Some(Self::CyclicalCounting),
            "bactostat" | "bactostat_test" => Some(Self::Bactostat),
            _ => None,
        }
    }
    pub fn name(&self) -> &'static str {
        match self {
            Self::Solid => "solid",
            Self::Cyclical => "cyclical",
            Self::Inactive => "inactive",
            Self::Friction => "friction",
            Self::NoReturn => "no_return",
            Self::CyclicalCounting => "cyclical_counting",
            Self::Bactostat => "bactostat",
        }
    }
    fn wraps(&self) -> bool {
        matches!(self, Self::Cyclical | Self::CyclicalCounting)
    }
}

/// What happened to a node at the walls this step.
#[derive(Clone, Debug, Default, PartialEq)]
pub struct CollideResult {
    pub contact: Option<BoundaryContact>,
    /// Touched a `NoReturn` face: the agent must be removed.
    pub escaped: bool,
    /// Counting faces crossed: bit `2 * axis + face`.
    pub crossed: u8,
}

#[derive(Clone, Debug)]
pub struct Bounds {
    pub min: [f64; 3],
    pub max: [f64; 3],
    /// `kinds[axis][0]` = MIN face, `kinds[axis][1]` = MAX face.
    pub kinds: [[BoundaryKind; 2]; 3],
    /// Crossings per face (counting / bactostat boundaries).
    pub escapees: [[u64; 2]; 3],
}

impl Bounds {
    /// `Model.defineWorldSize(x, y, z)`: a box centred on the origin, with
    /// the default solid walls (`World.loadDefaultBoundaryConditions`).
    pub fn centred(size: [f64; 3]) -> Self {
        Bounds {
            min: [-size[0] / 2.0, -size[1] / 2.0, -size[2] / 2.0],
            max: [size[0] / 2.0, size[1] / 2.0, size[2] / 2.0],
            kinds: [[BoundaryKind::Solid; 2]; 3],
            escapees: [[0; 2]; 3],
        }
    }

    pub fn size(&self) -> [f64; 3] {
        [
            self.max[0] - self.min[0],
            self.max[1] - self.min[1],
            self.max[2] - self.min[2],
        ]
    }

    /// Volume of the box in um^3.
    pub fn volume(&self) -> f64 {
        let s = self.size();
        s[0] * s[1] * s[2]
    }

    /// Any face that produces events (escapes / crossing counts)?
    pub fn has_event_faces(&self) -> bool {
        self.kinds.iter().flatten().any(|k| {
            matches!(
                k,
                BoundaryKind::NoReturn | BoundaryKind::CyclicalCounting | BoundaryKind::Bactostat
            )
        })
    }

    /// An axis is periodic only when both of its faces wrap.
    pub fn is_periodic(&self, axis: usize) -> bool {
        self.kinds[axis][0].wraps() && self.kinds[axis][1].wraps()
    }

    /// `World.getShortestVectorBetween(a, b)` = a - b, wrapped by minimum
    /// image on periodic axes. (Java wraps on every axis regardless of the
    /// boundary type; with solid walls that branch can only fire for domains
    /// narrower than two cell diameters, so restricting it changes nothing
    /// in practice and is the physically meaningful choice.)
    #[inline]
    pub fn shortest_vector(&self, a: [f64; 3], b: [f64; 3]) -> [f64; 3] {
        let mut d = [a[0] - b[0], a[1] - b[1], a[2] - b[2]];
        for i in 0..3 {
            if self.is_periodic(i) {
                let l = self.max[i] - self.min[i];
                if d[i] > l / 2.0 {
                    d[i] -= l;
                } else if d[i] < -l / 2.0 {
                    d[i] += l;
                }
            }
        }
        d
    }

    /// `World.positionInBounds`.
    pub fn contains(&self, p: [f64; 3]) -> bool {
        (0..3).all(|i| p[i] >= self.min[i] && p[i] <= self.max[i])
    }

    /// `World.positionIntoBounds`: wrap a point back into the box along
    /// periodic axes (used when placing division daughters).
    pub fn into_bounds(&self, mut p: [f64; 3]) -> [f64; 3] {
        for i in 0..3 {
            if self.is_periodic(i) {
                let l = self.max[i] - self.min[i];
                p[i] = self.min[i] + (p[i] - self.min[i]).rem_euclid(l);
            }
        }
        p
    }

    /// `World.collideWithBoundary(geometry)`, for every face. Records the
    /// contact (Java `setBoundaryInformation` + "surface_contact_point" +
    /// "depth") whenever the node is within one radius of a face.
    pub fn collide(
        &self,
        s: &mut Sphere,
        elasticity: f64,
        wrapped: &mut [i32; 3],
    ) -> CollideResult {
        let r = s.radius();
        let margin = 0.01;
        let mut res = CollideResult::default();
        let mut point = s.position;
        let mut last: Option<(usize, usize, f64)> = None;
        for i in 0..3 {
            let x = s.position[i];
            if self.min[i] + r > x {
                point[i] = self.min[i] + margin;
                last = Some((i, 0, self.min[i] + r - x));
                match self.kinds[i][0] {
                    BoundaryKind::Solid => {
                        s.position[i] = self.min[i] + r;
                        s.velocity[i] = -s.velocity[i] * elasticity;
                    }
                    BoundaryKind::Friction => {
                        if self.min[i] - 3.0 + r > x {
                            s.position[i] = self.min[i] + r;
                        }
                        s.velocity[i] = -s.velocity[i] * elasticity;
                    }
                    BoundaryKind::Cyclical | BoundaryKind::CyclicalCounting => {
                        if self.min[i] > x {
                            // Java `-position - (position - x) - 0.01`, i.e.
                            // re-enter at MAX.
                            s.position[i] = self.max[i] - (self.min[i] - x) - 0.01;
                            wrapped[i] -= 1;
                            if self.kinds[i][0] == BoundaryKind::CyclicalCounting {
                                res.crossed |= 1 << (2 * i);
                            }
                        }
                    }
                    BoundaryKind::NoReturn => res.escaped = true,
                    BoundaryKind::Bactostat => {
                        if self.min[i] > x {
                            res.crossed |= 1 << (2 * i);
                        }
                    }
                    BoundaryKind::Inactive => {}
                }
            } else if self.max[i] - r < x {
                point[i] = self.max[i] - margin;
                last = Some((i, 1, self.max[i] - r + x));
                match self.kinds[i][1] {
                    BoundaryKind::Solid => {
                        s.position[i] = self.max[i] - r;
                        s.velocity[i] = -s.velocity[i] * elasticity;
                    }
                    BoundaryKind::Friction => {
                        if self.max[i] + 3.0 - r < x {
                            s.position[i] = self.max[i] - r;
                        }
                        s.velocity[i] = -s.velocity[i] * elasticity;
                    }
                    BoundaryKind::Cyclical | BoundaryKind::CyclicalCounting => {
                        if self.max[i] < x {
                            // MAX face: `-position + (x - position) + 0.01`.
                            s.position[i] = self.min[i] + (x - self.max[i]) + 0.01;
                            wrapped[i] += 1;
                            if self.kinds[i][1] == BoundaryKind::CyclicalCounting {
                                res.crossed |= 1 << (2 * i + 1);
                            }
                        }
                    }
                    BoundaryKind::NoReturn => res.escaped = true,
                    BoundaryKind::Bactostat => {
                        if self.max[i] < x {
                            res.crossed |= 1 << (2 * i + 1);
                        }
                    }
                    BoundaryKind::Inactive => {}
                }
            }
        }
        if let Some((axis, face, depth)) = last {
            res.contact = Some(BoundaryContact {
                axis: axis as u8,
                face: face as u8,
                point,
                depth,
            });
        }
        res
    }
}

/// After the parallel integrate pass: remove nodes that escaped through
/// `NoReturn` faces and count crossings of counting faces.
pub fn apply_surface_effects(w: &mut crate::world::World) {
    let mut kill = Vec::new();
    for nd in w.nodes.iter_mut() {
        if nd.escaped {
            kill.push(nd.agent as usize);
            nd.escaped = false;
        }
        let mask = std::mem::take(&mut nd.crossed);
        for bit in 0..6 {
            if mask & (1 << bit) != 0 {
                w.bounds.escapees[bit / 2][bit % 2] += 1;
            }
        }
    }
    if !kill.is_empty() {
        kill.sort_unstable();
        kill.dedup();
        for a in kill {
            w.agents[a].alive = false;
            w.deaths += 1;
        }
        w.compact();
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn solid_wall_reflects_and_clamps() {
        let b = Bounds::centred([10.0, 10.0, 10.0]);
        let mut s = Sphere::new(1.0, 1.0);
        s.position = [4.8, 0.0, 0.0];
        s.velocity = [2.0, 1.0, 0.0];
        let r = b.collide(&mut s, 1.0, &mut [0; 3]);
        assert!(r.contact.is_some());
        assert_eq!(s.position[0], 4.5);
        assert_eq!(s.velocity, [-2.0, 1.0, 0.0]);
    }

    #[test]
    fn cyclical_wraps_to_other_side() {
        let mut b = Bounds::centred([10.0, 10.0, 10.0]);
        b.kinds[0] = [BoundaryKind::Cyclical; 2];
        let mut s = Sphere::new(1.0, 1.0);
        s.position = [5.2, 0.0, 0.0];
        let mut w = [0; 3];
        b.collide(&mut s, 1.0, &mut w);
        assert!((s.position[0] - (-4.79)).abs() < 1e-9);
        assert_eq!(w[0], 1);
        let d = b.shortest_vector([4.9, 0.0, 0.0], [-4.9, 0.0, 0.0]);
        assert!((d[0] - (-0.2)).abs() < 1e-9);
    }

    #[test]
    fn friction_wall_lets_cells_sink_in() {
        let mut b = Bounds::centred([10.0, 10.0, 10.0]);
        b.kinds[1][0] = BoundaryKind::Friction;
        let mut s = Sphere::new(1.0, 1.0);
        s.position = [0.0, -6.0, 0.0]; // 1 um past the wall: not clamped
        s.velocity = [0.0, -1.0, 0.0];
        b.collide(&mut s, 1.0, &mut [0; 3]);
        assert_eq!(s.position[1], -6.0);
        assert_eq!(s.velocity[1], 1.0);
        s.position = [0.0, -8.0, 0.0]; // deeper than 3 - r: clamped
        b.collide(&mut s, 1.0, &mut [0; 3]);
        assert_eq!(s.position[1], -4.5);
    }

    #[test]
    fn crossing_two_axes_in_one_step_counts_both() {
        // a corner crossing: x MAX and y MIN in the same step
        let mut b = Bounds::centred([10.0, 10.0, 10.0]);
        b.kinds = [[BoundaryKind::CyclicalCounting; 2]; 3];
        let mut s = Sphere::new(1.0, 1.0);
        s.position = [5.2, -5.1, 0.0];
        let r = b.collide(&mut s, 1.0, &mut [0; 3]);
        assert_eq!(r.crossed, (1 << 1) | (1 << 2));
        b.kinds = [[BoundaryKind::Bactostat; 2]; 3];
        s.position = [5.2, -5.1, 6.0];
        let r = b.collide(&mut s, 1.0, &mut [0; 3]);
        assert_eq!(r.crossed, (1 << 1) | (1 << 2) | (1 << 5));
    }

    #[test]
    fn no_return_flags_escape() {
        let mut b = Bounds::centred([10.0, 10.0, 10.0]);
        b.kinds[2][1] = BoundaryKind::NoReturn;
        let mut s = Sphere::new(1.0, 1.0);
        s.position = [0.0, 0.0, 4.7];
        assert!(b.collide(&mut s, 1.0, &mut [0; 3]).escaped);
    }
}
