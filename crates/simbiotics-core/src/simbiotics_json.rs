//! Loader for the Simbiotics GUI/workbench JSON model format
//! (`examples/models/*.json`, `system/model_schema.json`), as read by
//! `library.loader.parsers.JSONModelParser` and assembled by
//! `core.model.SelfComposingModel`.
//!
//! That format is a tree of `{"id": ..., "data": ...}` nodes: a section is
//! `{"id": "behaviours", "data": [entry, ...]}`, an entry is `{"id":
//! "<name>", "data": [field, ...]}` and a field is `{"id": "<java field>",
//! "data": <value or nested list>}`. [`convert`] rewrites such a model into
//! the flat spec format of `spec.rs`, which then builds the `World`:
//!
//! * `world` (`3D_world` x/y/z, or `2D_world` height/width -> a 2D world
//!   one micron thick, physics confined to y = 0)
//! * `boundaries` (`solid`, `cyclical`, `no_return`... with `axis`,
//!   `axis_face`, `property_id`) and `surface_properties`
//! * `forces`, `chemicals` (+ diffusion depth = the run config's
//!   `node_depth`), `interactions`, `interaction_mechanisms`
//! * `states`, `conditions`, `actions`, `links`, `morphologies`,
//!   `behaviours`, `species` (`the_behaviours`/`the_states`/`the_links`)
//! * `initial_conditions`, `devices`, `exporters`, `schedules`, `constants`
//! * `drawers` (visualisation) and `systems` are ignored.

use std::collections::BTreeMap;

use crate::json::Json;

/// Is this text/tree a Simbiotics GUI model (rather than a spec)?
pub fn is_simbiotics_model(j: &Json) -> bool {
    matches!(j.get("data"), Some(Json::Arr(_))) && j.get("domain").is_none()
}

fn id_of(n: &Json) -> Option<&str> {
    n.get("id").and_then(Json::as_str)
}

/// Fields whose nested entries are a list of instances (not named keys).
const ARRAY_FIELDS: [&str; 15] = [
    "sites",
    "membrane_fluxes",
    "fluxes",
    "chemical_fluxes",
    "bacterial_fluxes",
    "environment_interfaces",
    "reactions",
    "equations",
    "nodes",
    "edges",
    "kinetic_factors",
    "samples",
    "the_behaviours",
    "the_states",
    "the_links",
];

/// Convert one entry's field list into an object; nested lists become
/// objects or arrays (see `ARRAY_FIELDS`).
fn fields(list: &[Json]) -> Json {
    let mut m = BTreeMap::new();
    for f in list {
        let Some(k) = id_of(f) else { continue };
        let v = f.get("data").cloned().unwrap_or(Json::Null);
        let v = match v {
            Json::Arr(items) if ARRAY_FIELDS.contains(&k) => {
                if k.starts_with("the_") {
                    // references by name: entries with empty data
                    Json::Arr(
                        items
                            .iter()
                            .filter_map(|e| id_of(e).map(|s| Json::Str(s.to_string())))
                            .collect(),
                    )
                } else if k == "samples" {
                    Json::Arr(
                        items
                            .iter()
                            .map(|e| {
                                let mut o = match e.get("data") {
                                    Some(Json::Arr(fl)) => fields(fl),
                                    _ => Json::Obj(BTreeMap::new()),
                                };
                                if let Json::Obj(ref mut mm) = o {
                                    mm.insert(
                                        "type".into(),
                                        Json::Str(id_of(e).unwrap_or("").to_string()),
                                    );
                                }
                                o
                            })
                            .collect(),
                    )
                } else {
                    Json::Arr(
                        items
                            .iter()
                            .map(|e| match e.get("data") {
                                Some(Json::Arr(fl)) => fields(fl),
                                _ => Json::Obj(BTreeMap::new()),
                            })
                            .collect(),
                    )
                }
            }
            Json::Arr(items)
                if items
                    .iter()
                    .all(|e| matches!(e, Json::Obj(_)) && id_of(e).is_some())
                    && !items.is_empty() =>
            {
                fields(&items)
            }
            other => other,
        };
        m.insert(k.to_string(), v);
    }
    Json::Obj(m)
}

/// Entries of a section: `(entry id, fields object)`.
fn entries(section: &Json) -> Vec<(String, Json)> {
    let mut out = Vec::new();
    for e in section.get("data").and_then(Json::as_arr).unwrap_or(&[]) {
        let Some(id) = id_of(e) else { continue };
        match e.get("data") {
            Some(Json::Arr(fl)) => out.push((id.to_string(), fields(fl))),
            Some(v) => out.push((id.to_string(), v.clone())),
            None => {}
        }
    }
    out
}

fn obj(pairs: Vec<(&str, Json)>) -> Json {
    Json::Obj(pairs.into_iter().map(|(k, v)| (k.to_string(), v)).collect())
}

fn set(o: &mut Json, k: &str, v: Json) {
    if let Json::Obj(m) = o {
        m.insert(k.to_string(), v);
    }
}

fn num(x: f64) -> Json {
    Json::Num(x)
}

/// Boundary type from an entry id (`solid`, `solid_3`, `no_return_1`, ...).
fn boundary_type(id: &str) -> String {
    let mut t = id.to_string();
    while let Some(k) = t.rfind('_') {
        if t[k + 1..].chars().all(|c| c.is_ascii_digit()) && k + 1 < t.len() {
            t.truncate(k);
        } else {
            break;
        }
    }
    t
}

/// Rewrite a Simbiotics GUI model into a spec (see module docs).
/// `node_depth` is the diffusion grid depth from the run config
/// (`SimbioticsConfig.node_depth`; the example configs use 0 or 3).
pub fn convert(model: &Json, node_depth: u32) -> Result<Json, String> {
    let mut sections: BTreeMap<String, &Json> = BTreeMap::new();
    for s in model
        .get("data")
        .and_then(Json::as_arr)
        .ok_or("model has no 'data' list")?
    {
        if let Some(id) = id_of(s) {
            sections.insert(id.to_string(), s);
        }
    }
    let sec = |name: &str| sections.get(name).map(|s| entries(s)).unwrap_or_default();
    let mut spec = obj(vec![]);

    // constants first (everything else reads them)
    let mut constants = BTreeMap::new();
    if let Some(c) = sections.get("constants") {
        for f in c.get("data").and_then(Json::as_arr).unwrap_or(&[]) {
            if let (Some(k), Some(v)) = (id_of(f), f.get("data")) {
                let x = match v {
                    Json::Num(x) => Some(*x),
                    Json::Str(s) => s.parse().ok(),
                    _ => None,
                };
                if let Some(x) = x {
                    constants.insert(k.to_string(), num(x));
                }
            }
        }
    }

    // world
    let mut size = [100.0, 100.0, 100.0];
    let mut two_d = false;
    for (id, f) in sec("world") {
        let vals: Vec<f64> = match &f {
            Json::Obj(m) => m
                .values()
                .filter_map(|v| {
                    v.as_f64()
                        .or_else(|| v.as_str().and_then(|s| s.parse().ok()))
                })
                .collect(),
            _ => vec![],
        };
        if id == "2D_world" {
            // `ModelData.setWorld(d[0], 1, d[1])` in field order (height, width)
            two_d = true;
            size = [
                f.f("height", vals.first().copied().unwrap_or(100.0)),
                1.0,
                f.f("width", vals.get(1).copied().unwrap_or(100.0)),
            ];
        } else {
            size = [
                f.f("world_x", 100.0),
                f.f("world_y", 100.0),
                f.f("world_z", 100.0),
            ];
        }
    }
    set(
        &mut spec,
        "domain",
        obj(vec![(
            "size",
            Json::Arr(size.iter().map(|&x| num(x)).collect()),
        )]),
    );
    if two_d {
        set(
            &mut spec,
            "physics",
            obj(vec![
                ("dimensions", num(2.0)),
                ("axis", Json::Str("y".into())),
                ("plane", num(0.0)),
            ]),
        );
    }

    // surface properties, boundaries, surfaces
    let mut props: BTreeMap<String, String> = BTreeMap::new();
    let mut prop_list = Vec::new();
    for (id, f) in sec("surface_properties") {
        let pid = f.s("property_id", &id).to_string();
        let st = f.s("surface_structures", "").to_string();
        props.insert(pid.clone(), st.clone());
        prop_list.push(obj(vec![
            ("id", Json::Str(pid)),
            ("surface_structures", Json::Str(st)),
        ]));
    }
    set(&mut spec, "surface_properties", Json::Arr(prop_list));
    let mut boundaries: BTreeMap<String, Json> = BTreeMap::new();
    let mut surfaces: BTreeMap<String, Json> = BTreeMap::new();
    for (id, f) in sec("boundaries") {
        let axis = f.s("axis", "X").to_ascii_lowercase();
        let face = f.s("axis_face", "MIN").to_ascii_lowercase();
        let entry = boundaries
            .entry(axis.clone())
            .or_insert_with(|| obj(vec![]));
        set(entry, &face, Json::Str(boundary_type(&id)));
        let pid = f.s("property_id", "");
        if !pid.is_empty() {
            let st = props.get(pid).cloned().unwrap_or_else(|| pid.to_string());
            let e = surfaces.entry(axis).or_insert_with(|| obj(vec![]));
            set(e, &face, Json::Str(st));
        }
    }
    set(&mut spec, "boundaries", Json::Obj(boundaries));
    set(&mut spec, "surfaces", Json::Obj(surfaces));

    // forces: the entry id names the force; fields are its parameters
    let mut forces = Vec::new();
    for (id, mut f) in sec("forces") {
        let inner = f.s("id", "").to_string();
        let t = if id == "collisions_extended" || inner.is_empty() {
            id.clone()
        } else {
            inner
        };
        set(&mut f, "type", Json::Str(boundary_type(&t)));
        forces.push(f);
    }
    set(&mut spec, "forces", Json::Arr(forces));

    // chemistry
    let chems: Vec<Json> = sec("chemicals").into_iter().map(|(_, f)| f).collect();
    if !chems.is_empty() {
        set(
            &mut spec,
            "diffusion",
            obj(vec![
                ("type", Json::Str("standard".into())),
                ("depth", num(node_depth as f64)),
            ]),
        );
    }
    set(&mut spec, "chemicals", Json::Arr(chems));

    // plain pass-through sections (entries become objects)
    for name in [
        "interactions",
        "interaction_mechanisms",
        "conditions",
        "actions",
        "links",
        "states",
        "devices",
        "schedules",
    ] {
        let list: Vec<Json> = sec(name)
            .into_iter()
            .map(|(id, mut f)| {
                if let Json::Obj(m) = &mut f {
                    if !m.contains_key("id") && name != "states" {
                        m.insert("id".into(), Json::Str(id.clone()));
                    }
                    if name == "states" && !m.contains_key("state_id") {
                        m.insert("state_id".into(), Json::Str(id));
                    }
                }
                f
            })
            .filter(|f| matches!(f, Json::Obj(_)))
            .collect();
        set(&mut spec, name, Json::Arr(list));
    }

    // morphologies by id
    let mut morph: BTreeMap<String, Json> = BTreeMap::new();
    for (id, f) in sec("morphologies") {
        let mut m = f.clone();
        set(
            &mut m,
            "type",
            Json::Str(f.s("morphology_type", "coccus").to_string()),
        );
        morph.insert(f.s("morphology_id", &id).to_string(), m);
    }

    // behaviour library
    let behaviours: Vec<Json> = sec("behaviours")
        .into_iter()
        .map(|(id, mut f)| {
            if f.s("behaviour_id", "").is_empty() {
                set(&mut f, "behaviour_id", Json::Str(id));
            }
            f
        })
        .collect();
    set(&mut spec, "behaviours", Json::Arr(behaviours));

    // species
    let mut species = Vec::new();
    for (id, f) in sec("species") {
        let name = f.s("species_id", &id).to_string();
        let mut s = obj(vec![("name", Json::Str(name))]);
        let mid = f.s("morphology_id", "");
        // `morphology_id: None` (6_ode_grn) would fail in Java; default coccus
        let m = morph.get(mid).cloned().unwrap_or_else(|| {
            obj(vec![
                ("type", Json::Str("coccus".into())),
                ("radius", num(0.5)),
            ])
        });
        set(&mut s, "morphology", m);
        for (from, to) in [
            ("the_behaviours", "behaviours"),
            ("the_states", "states"),
            ("the_links", "links"),
        ] {
            set(
                &mut s,
                to,
                f.get(from).cloned().unwrap_or(Json::Arr(vec![])),
            );
        }
        if let Some(c) = f.get("colour") {
            set(&mut s, "colour", c.clone());
        }
        for k in ["adherence", "forms_bonds", "density"] {
            if let Some(v) = f.get(k) {
                set(&mut s, k, v.clone());
            }
        }
        if f.s("species_type", "") == "eps" {
            set(&mut s, "kind", Json::Str("eps".into()));
        }
        species.push(s);
    }
    set(&mut spec, "species", Json::Arr(species));

    // initial conditions, exporters
    let ics: Vec<Json> = sec("initial_conditions")
        .into_iter()
        .map(|(id, mut f)| {
            if f.s("initial_condition_id", "").is_empty() {
                set(&mut f, "initial_condition_id", Json::Str(id));
            }
            f
        })
        .collect();
    set(&mut spec, "initial_conditions", Json::Arr(ics));
    let ex: Vec<Json> = sec("exporters")
        .into_iter()
        .map(|(id, mut f)| {
            if f.s("exporter_id", "").is_empty() {
                set(&mut f, "exporter_id", Json::Str(id));
            }
            // GUI exporters write under results/; leave paths to the caller
            set(&mut f, "file_path", Json::Str(String::new()));
            f
        })
        .collect();
    set(&mut spec, "exporters", Json::Arr(ex));
    set(&mut spec, "constants", Json::Obj(constants));
    Ok(spec)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn boundary_type_strips_counters() {
        assert_eq!(boundary_type("solid_3"), "solid");
        assert_eq!(boundary_type("no_return_1"), "no_return");
        assert_eq!(boundary_type("cyclical"), "cyclical");
        assert_eq!(boundary_type("collisions_extended"), "collisions_extended");
    }
}
