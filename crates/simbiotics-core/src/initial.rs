//! Initial conditions (`library.initial_conditions.*`), given as a list
//! `"initial_conditions": [{"type": <key>, ...}]` with the Java field names
//! (`initial_condition_key` is accepted for `type`; `"on": false` skips).
//!
//! | key | effect |
//! |---|---|
//! | `initial_population` | `population` cells of `species_id` at random free positions |
//! | `initial_population_in_area` | the same within `pos_* +- area_*/2` |
//! | `initial_cell_position` | one cell at `position_*`, optionally named `cell_name` |
//! | `initial_grid_of_cells` | a lattice from `pos - area/2` to `pos + area/2` every `spacing_*` |
//! | `initial_chemical_concentration` / `_quantity` | set at `position` |
//! | `initial_chemical_concentration_everywhere` / `_quantity_everywhere` | set in every voxel |
//! | `initial_intracellular_chemical_quantity` | every cell of `species_id` gets `quantity` |
//! | `initial_cell_state_activity` | every cell of `species_id`: state `state_id` on/off |
//! | `initial_population_image` | cells from a Simbiotics geometry snapshot CSV (`GeometryImageExporter`; rods are paired by agent id) |
//! | `initial_population_microscopy_image` | cells from a `type,x,y,z` CSV in image pixels, scaled to the world (`MicroscopyLoader`) |
//!
//! Cell-creating conditions run before the ones that modify cells.
//! Java's `InitialPopulationInArea` draws in `+-(pos + area/2)` around the
//! origin (ignoring the centre); this port centres the area on `pos`.

use crate::agent::State;
use crate::json::Json;
use crate::vec3::{self, V3};
use crate::world::World;

/// `position` may be `[x, y, z]`, a string `"[x, y, z]"` (as the Java GUI
/// saves it), or `position_x/y/z` fields.
pub fn position(j: &Json, key: &str) -> V3 {
    match j.get(key) {
        Some(Json::Arr(_)) => j.v3(key, [0.0; 3]),
        Some(Json::Str(s)) => {
            let v: Vec<f64> = s
                .trim_matches(|c| c == '[' || c == ']')
                .split(',')
                .filter_map(|x| x.trim().parse().ok())
                .collect();
            [
                v.first().copied().unwrap_or(0.0),
                v.get(1).copied().unwrap_or(0.0),
                v.get(2).copied().unwrap_or(0.0),
            ]
        }
        _ => [
            j.f(&format!("{key}_x"), 0.0),
            j.f(&format!("{key}_y"), 0.0),
            j.f(&format!("{key}_z"), 0.0),
        ],
    }
}

fn species(w: &World, j: &Json) -> Result<usize, String> {
    let s = j.s("species_id", j.s("species", ""));
    w.species_index(s)
        .ok_or_else(|| format!("initial condition: unknown species '{s}'"))
}

fn creates_cells(t: &str) -> bool {
    matches!(
        t,
        "initial_population"
            | "initial_population_in_area"
            | "initial_cell_position"
            | "initial_grid_of_cells"
            | "initial_population_image"
            | "initial_population_microscopy_image"
    )
}

pub fn from_json(w: &mut World, j: &Json) -> Result<(), String> {
    let list: Vec<&Json> = j
        .arr("initial_conditions")
        .iter()
        .filter(|c| c.b("on", true))
        .collect();
    let key = |c: &Json| c.s("type", c.s("initial_condition_key", "")).to_string();
    for pass in 0..2 {
        for c in &list {
            let t = key(c);
            if creates_cells(&t) != (pass == 0) {
                continue;
            }
            apply(w, &t, c).map_err(|e| {
                format!(
                    "initial condition '{}': {e}",
                    c.s("initial_condition_id", &t)
                )
            })?;
        }
    }
    Ok(())
}

fn random_orientation(w: &mut World, j: &Json) -> Option<V3> {
    if j.b("random_orientation", false) {
        Some(w.random_orientation())
    } else {
        None
    }
}

fn apply(w: &mut World, t: &str, c: &Json) -> Result<(), String> {
    let chem = |w: &World| crate::spec::chem(w, c.s("chemical_id", c.s("chemical", "")));
    match t {
        "initial_population" => {
            let s = species(w, c)?;
            let n = c.f("population", c.f("count", 0.0)) as usize;
            if c.b("random_orientation", false) {
                w.define_constant("PORT_RANDOM_ORIENTATION", 1.0);
            }
            w.populate(s, n);
        }
        "initial_population_in_area" => {
            let s = species(w, c)?;
            let n = c.f("population", 0.0) as usize;
            let p = position(c, "position");
            let a = [c.f("area_x", 0.0), c.f("area_y", 0.0), c.f("area_z", 0.0)];
            let lo = [p[0] - a[0] / 2.0, p[1] - a[1] / 2.0, p[2] - a[2] / 2.0];
            let hi = [p[0] + a[0] / 2.0, p[1] + a[1] / 2.0, p[2] + a[2] / 2.0];
            w.populate_in(s, n, lo, hi);
        }
        "initial_cell_position" => {
            let s = species(w, c)?;
            let mut p = position(c, "position");
            if let Some((axis, plane)) = crate::morphology::plane_constraint(&w.constants) {
                p[axis] = plane;
            }
            let o = random_orientation(w, c);
            let a = w.spawn_agent_public(s, p, o);
            let name = c.s("cell_name", c.s("name", ""));
            if !name.is_empty() {
                let id = w.agents[a].id;
                w.named_cells.push((name.to_string(), id));
            }
        }
        "initial_grid_of_cells" => {
            let s = species(w, c)?;
            let p = [c.f("pos_x", 0.0), c.f("pos_y", 0.0), c.f("pos_z", 0.0)];
            let a = [c.f("area_x", 0.0), c.f("area_y", 0.0), c.f("area_z", 0.0)];
            let sp = [
                c.f("spacing_x", 1.0).max(1e-6),
                c.f("spacing_y", 1.0).max(1e-6),
                c.f("spacing_z", 1.0).max(1e-6),
            ];
            let mut x = p[0] - a[0] / 2.0;
            while x <= p[0] + a[0] / 2.0 + 1e-12 {
                let mut y = p[1] - a[1] / 2.0;
                while y <= p[1] + a[1] / 2.0 + 1e-12 {
                    let mut z = p[2] - a[2] / 2.0;
                    while z <= p[2] + a[2] / 2.0 + 1e-12 {
                        if w.bounds.contains([x, y, z]) {
                            w.spawn_agent_public(s, [x, y, z], None);
                        }
                        z += sp[2];
                    }
                    y += sp[1];
                }
                x += sp[0];
            }
        }
        "initial_chemical_concentration" => {
            let k = chem(w)?;
            let p = position(c, "position");
            w.set_extracellular_concentration(k, Some(p), c.f("concentration", 0.0));
        }
        "initial_chemical_quantity" => {
            let k = chem(w)?;
            let p = position(c, "position");
            w.set_extracellular_quantity(k, Some(p), c.f("quantity", 0.0));
        }
        "initial_chemical_concentration_everywhere" => {
            let k = chem(w)?;
            w.set_extracellular_concentration(k, None, c.f("concentration", 0.0));
        }
        "initial_chemical_quantity_everywhere" => {
            let k = chem(w)?;
            w.set_extracellular_quantity(k, None, c.f("quantity", 0.0));
        }
        "initial_intracellular_chemical_quantity" => {
            let s = species(w, c)?;
            let k = chem(w)?;
            let q = c.f("quantity", 0.0);
            for a in w.agents.iter_mut().filter(|a| a.species as usize == s) {
                a.chem[k] = q;
                a.chem_future[k] = q;
            }
            let chems = w.chemicals.clone();
            for a in w.agents.iter_mut().filter(|a| a.species as usize == s) {
                crate::links::sync_chemical_states(a, &chems);
            }
        }
        "initial_cell_state_activity" => {
            let s = species(w, c)?;
            let name = c.s("state_id", "").to_string();
            let v = c.b("value", true);
            for a in w.agents.iter_mut().filter(|a| a.species as usize == s) {
                if a.state(&name).is_none() {
                    a.states.push(State::flag(&name, v));
                }
                let st = a.state_mut(&name).unwrap();
                st.set_active(v);
                st.update();
            }
        }
        "initial_population_image" => {
            let s = species(w, c)?;
            let text = std::fs::read_to_string(c.s("image_file", ""))
                .map_err(|e| format!("{}: {e}", c.s("image_file", "")))?;
            load_geometry_snapshot(w, s, &text, c.b("rods", false))?;
        }
        "initial_population_microscopy_image" => {
            let text = std::fs::read_to_string(c.s("image_file", ""))
                .map_err(|e| format!("{}: {e}", c.s("image_file", "")))?;
            let image = [
                c.f("image_x", 1.0),
                c.f("image_y", 1.0),
                c.f("image_z", 1.0),
            ];
            let area = [c.f("area_x", 1.0), c.f("area_y", 1.0), c.f("area_z", 1.0)];
            load_microscopy(w, &text, image, area)?;
        }
        other => return Err(format!("unknown initial condition '{other}'")),
    }
    Ok(())
}

/// `CellLoader` + `GeometryTokensToCell`: a `GeometryImageExporter` CSV
/// (7 header lines, then `geometry_type, geometry_id, agent_type, agent_id,
/// cell_type, body_type, body_class, x, y, z, radius, r, g, b, a, pressure,
/// neighbours, mass, bonds`). With `rods`, the two spheres sharing an
/// agent id become one rod (centre and axis from their positions).
pub fn load_geometry_snapshot(
    w: &mut World,
    species: usize,
    text: &str,
    rods: bool,
) -> Result<usize, String> {
    let mut parts: Vec<(i64, V3, f64)> = Vec::new();
    for (ln, line) in text.lines().enumerate().skip(6) {
        let t: Vec<&str> = line.split(',').map(str::trim).collect();
        if t.len() < 11 {
            continue;
        }
        let num = |k: usize| {
            t[k].parse::<f64>()
                .map_err(|_| format!("line {}: bad number '{}'", ln + 1, t[k]))
        };
        parts.push((
            t[3].parse::<i64>().unwrap_or(-1),
            [num(7)?, num(8)?, num(9)?],
            num(10)?,
        ));
    }
    let mut n = 0;
    if rods {
        let mut pending: Vec<(i64, V3)> = Vec::new();
        for (id, p, _) in parts {
            if let Some(k) = pending.iter().position(|x| x.0 == id) {
                let (_, q) = pending.swap_remove(k);
                let centre = vec3::scale(0.5, vec3::add(p, q));
                let axis = vec3::normalize(vec3::sub(q, p));
                w.spawn_agent_public(species, centre, Some(axis));
                n += 1;
            } else {
                pending.push((id, p));
            }
        }
    } else {
        for (_, p, r) in parts {
            let a = w.spawn_agent_public(species, p, None);
            let node = w.agents[a].parent();
            if r > 0.0 {
                w.nodes[node].body.diameter = 2.0 * r;
            }
            n += 1;
        }
    }
    Ok(n)
}

/// `MicroscopyLoader` + `TokensToCell`: rows `cell_type, x, y, z` in image
/// coordinates, scaled by `2 * area / image` and shifted to the centre.
pub fn load_microscopy(w: &mut World, text: &str, image: V3, area: V3) -> Result<usize, String> {
    let scale = [
        area[0] * 2.0 / image[0],
        area[1] * 2.0 / image[1],
        area[2] * 2.0 / image[2],
    ];
    let mut n = 0;
    for line in text.lines() {
        let t: Vec<&str> = line.split(',').map(str::trim).collect();
        if t.len() < 4 {
            continue;
        }
        let Some(s) = w.species_index(t[0]) else {
            continue;
        };
        let (Ok(x), Ok(y), Ok(z)) = (
            t[1].parse::<f64>(),
            t[2].parse::<f64>(),
            t[3].parse::<f64>(),
        ) else {
            continue;
        };
        let p = [
            x * scale[0] - area[0],
            y * scale[1] - area[1],
            z * scale[2] - area[2],
        ];
        w.spawn_agent_public(s, w.bounds.into_bounds(p), None);
        n += 1;
    }
    Ok(n)
}
