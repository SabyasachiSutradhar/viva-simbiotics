//! `behaviour.sbml.SBMLModule`: intracellular reaction networks read from
//! SBML (Level 2/3 core) files.
//!
//! Java hands the document to libSBML + libsbmlsim; this port reads the
//! parts of SBML core that reaction models use - compartments, species,
//! global and local parameters, reactions with stoichiometry and a MathML
//! `kineticLaw` - and integrates
//! `d[S]/dt = sum_r stoich(S, r) * rate_r / V(compartment)` with RK4
//! (`sbml_time_step` sub-steps, every `time_step` s, as `SBMLModule.run`).
//! Not supported: rules, events, function definitions, delays (an error
//! names the construct).
//!
//! Coupling to the cell (`SBMLModule.setAgent/updateSBML/updateFromSBML`):
//! the compartment volume is the cell volume / `volume_conversion_factor`
//! (default 1e15, i.e. um^3 -> L), and the cell is resized at birth to the
//! SBML compartment volume. Species concentrations come from the cell's
//! intracellular quantities (or the extracellular field with
//! `use_extracellular_chemicals`) and go back after each update. Every SBML
//! species becomes a world chemical (not diffusable) if not already one.

use crate::expr::Expr;
use crate::json::Json;
use crate::world::{Ctx, Scratch, World};

// ------------------------------------------------------------------- XML

#[derive(Clone, Debug, Default)]
pub struct Element {
    pub name: String,
    pub attrs: Vec<(String, String)>,
    pub children: Vec<Element>,
    pub text: String,
}

impl Element {
    pub fn attr(&self, k: &str) -> Option<&str> {
        self.attrs.iter().find(|a| a.0 == k).map(|a| a.1.as_str())
    }
    pub fn child(&self, name: &str) -> Option<&Element> {
        self.children.iter().find(|c| c.name == name)
    }
    pub fn all<'a>(&'a self, name: &'a str) -> impl Iterator<Item = &'a Element> + 'a {
        self.children.iter().filter(move |c| c.name == name)
    }
    /// Children of `<listOfX>`.
    pub fn list<'a>(&'a self, list: &str, item: &'a str) -> Vec<&'a Element> {
        self.child(list)
            .map(|l| l.all(item).collect())
            .unwrap_or_default()
    }
}

fn local(name: &str) -> String {
    name.rsplit(':').next().unwrap_or(name).to_string()
}

/// A small, non-validating XML reader (elements, attributes, text;
/// comments, declarations and CDATA are skipped/kept as text).
pub fn parse_xml(src: &str) -> Result<Element, String> {
    let b = src.as_bytes();
    let mut i = 0;
    let mut stack: Vec<Element> = vec![Element {
        name: "#root".into(),
        ..Default::default()
    }];
    while i < b.len() {
        if b[i] == b'<' {
            if src[i..].starts_with("<!--") {
                i = src[i..]
                    .find("-->")
                    .map(|k| i + k + 3)
                    .ok_or("unterminated comment")?;
                continue;
            }
            if src[i..].starts_with("<![CDATA[") {
                let end = src[i..]
                    .find("]]>")
                    .map(|k| i + k)
                    .ok_or("unterminated CDATA")?;
                stack.last_mut().unwrap().text.push_str(&src[i + 9..end]);
                i = end + 3;
                continue;
            }
            if src[i..].starts_with("<?") || src[i..].starts_with("<!") {
                i = src[i..]
                    .find('>')
                    .map(|k| i + k + 1)
                    .ok_or("unterminated declaration")?;
                continue;
            }
            let end = src[i..]
                .find('>')
                .map(|k| i + k)
                .ok_or("unterminated tag")?;
            let tag = &src[i + 1..end];
            i = end + 1;
            if let Some(name) = tag.strip_prefix('/') {
                let el = stack.pop().ok_or("unbalanced tags")?;
                if el.name != local(name.trim()) {
                    return Err(format!("mismatched </{}> for <{}>", name.trim(), el.name));
                }
                stack.last_mut().ok_or("unbalanced tags")?.children.push(el);
                continue;
            }
            let self_closing = tag.ends_with('/');
            let tag = tag.trim_end_matches('/');
            let mut parts = tag.splitn(2, |c: char| c.is_whitespace());
            let name = local(parts.next().unwrap_or(""));
            let mut el = Element {
                name,
                ..Default::default()
            };
            let rest = parts.next().unwrap_or("");
            let rb = rest.as_bytes();
            let mut k = 0;
            while k < rb.len() {
                while k < rb.len() && rb[k].is_ascii_whitespace() {
                    k += 1;
                }
                let ks = k;
                while k < rb.len() && rb[k] != b'=' && !rb[k].is_ascii_whitespace() {
                    k += 1;
                }
                if ks == k {
                    break;
                }
                let key = local(&rest[ks..k]);
                while k < rb.len() && (rb[k] == b'=' || rb[k].is_ascii_whitespace()) {
                    k += 1;
                }
                if k >= rb.len() {
                    break;
                }
                let q = rb[k];
                k += 1;
                let vs = k;
                while k < rb.len() && rb[k] != q {
                    k += 1;
                }
                el.attrs.push((key, unescape(&rest[vs..k.min(rest.len())])));
                k += 1;
            }
            if self_closing {
                stack.last_mut().unwrap().children.push(el);
            } else {
                stack.push(el);
            }
        } else {
            let end = src[i..].find('<').map(|k| i + k).unwrap_or(b.len());
            let t = src[i..end].trim();
            if !t.is_empty() {
                let el = stack.last_mut().unwrap();
                if !el.text.is_empty() {
                    el.text.push(' ');
                }
                el.text.push_str(&unescape(t));
            }
            i = end;
        }
    }
    let mut root = stack.pop().ok_or("empty document")?;
    if !stack.is_empty() {
        return Err(format!("unclosed <{}>", root.name));
    }
    root.children.pop().ok_or_else(|| "no root element".into())
}

fn unescape(s: &str) -> String {
    s.replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&apos;", "'")
        .replace("&amp;", "&")
}

// --------------------------------------------------------------- MathML

/// MathML content markup -> infix expression text for `Expr`.
fn mathml(e: &Element) -> Result<String, String> {
    match e.name.as_str() {
        "math" | "semantics" => e.children.first().map(mathml).unwrap_or(Ok("0".into())),
        "cn" => {
            let t = e.text.trim();
            if e.attr("type") == Some("e-notation") || e.attr("type") == Some("rational") {
                // <cn type="e-notation"> m <sep/> e </cn> - text holds "m e" pieces
                let parts: Vec<&str> = t.split_whitespace().collect();
                if parts.len() == 2 {
                    let sep = if e.attr("type") == Some("rational") {
                        "/"
                    } else {
                        "e"
                    };
                    return Ok(format!("({}{}{})", parts[0], sep, parts[1]));
                }
            }
            Ok(format!("({t})"))
        }
        "ci" => Ok(e.text.trim().to_string()),
        "csymbol" => Ok("time".into()),
        "pi" => Ok("pi".into()),
        "exponentiale" => Ok("e".into()),
        "true" => Ok("1".into()),
        "false" => Ok("0".into()),
        "apply" => {
            let op = e.children.first().ok_or("empty <apply>")?;
            let args: Vec<String> = e.children[1..]
                .iter()
                .map(mathml)
                .collect::<Result<_, _>>()?;
            let join = |s: &str| format!("({})", args.join(s));
            Ok(match op.name.as_str() {
                "plus" => join(" + "),
                "times" => join(" * "),
                "minus" if args.len() == 1 => format!("(-{})", args[0]),
                "minus" => join(" - "),
                "divide" => join(" / "),
                "power" => format!("({} ^ {})", args[0], args[1]),
                "exp" => format!("exp({})", args[0]),
                "ln" => format!("log({})", args[0]),
                "log" => {
                    // <log/> [<logbase>b</logbase>] x
                    match op.child("logbase") {
                        Some(_) => format!("(log({}) / log({}))", args.last().unwrap(), args[0]),
                        None => format!("log10({})", args.last().unwrap()),
                    }
                }
                "root" => {
                    if args.len() == 2 {
                        format!("({} ^ (1/{}))", args[1], args[0])
                    } else {
                        format!("sqrt({})", args[0])
                    }
                }
                "abs" => format!("abs({})", args[0]),
                "floor" => format!("floor({})", args[0]),
                "ceiling" => format!("ceil({})", args[0]),
                "sin" | "cos" | "tan" | "sinh" | "cosh" | "tanh" => {
                    format!("{}({})", op.name, args[0])
                }
                "arcsin" | "arccos" | "arctan" => format!("a{}({})", &op.name[3..], args[0]),
                "csymbol" => {
                    return Err(format!(
                        "function '{}' in kinetic law is not supported",
                        op.text.trim()
                    ))
                }
                other => return Err(format!("MathML operator <{other}> is not supported")),
            })
        }
        "logbase" | "degree" => e.children.first().map(mathml).unwrap_or(Ok("10".into())),
        other => Err(format!("MathML element <{other}> is not supported")),
    }
}

// ------------------------------------------------------------ the model

#[derive(Clone, Debug, PartialEq)]
pub struct SbmlSpecies {
    pub id: String,
    pub compartment: usize,
    pub initial_amount: f64,
    pub only_substance: bool,
    /// `boundaryCondition` / `constant`: not changed by reactions.
    pub fixed: bool,
    /// World chemical index.
    pub chem: usize,
}

#[derive(Clone, Debug, PartialEq)]
pub struct SbmlReaction {
    pub id: String,
    pub stoich: Vec<(usize, f64)>,
    pub rate: Expr,
}

/// Values the kinetic laws see: [species..., compartments..., params...].
#[derive(Clone, Debug, PartialEq)]
pub struct Sbml {
    pub file: String,
    pub compartments: Vec<(String, f64)>,
    pub species: Vec<SbmlSpecies>,
    pub params: Vec<(String, f64)>,
    pub reactions: Vec<SbmlReaction>,
    pub time_step: f64,
    pub sbml_time_step: f64,
    pub volume_conversion_factor: f64,
    pub use_extracellular_chemicals: bool,
    pub last_update: f64,
    /// Local (kinetic-law) parameter values, per reaction.
    pub locals: Vec<Vec<f64>>,
    /// Initial amounts and cell size applied (first run).
    pub initialised: bool,
}

/// Read the SBML document (species ids only), to register world chemicals
/// before behaviours are built.
pub fn species_ids(path: &str) -> Result<Vec<String>, String> {
    let text = std::fs::read_to_string(path).map_err(|e| format!("{path}: {e}"))?;
    let doc = parse_xml(&text)?;
    let model = doc.child("model").ok_or("SBML has no <model>")?;
    Ok(model
        .list("listOfSpecies", "species")
        .iter()
        .filter_map(|s| s.attr("id").map(String::from))
        .collect())
}

pub fn from_sbml_text(text: &str, w: &World) -> Result<Sbml, String> {
    let doc = parse_xml(text)?;
    if doc.name != "sbml" {
        return Err(format!("not an SBML document (root <{}>)", doc.name));
    }
    let model = doc.child("model").ok_or("SBML has no <model>")?;
    for unsupported in [
        "listOfRules",
        "listOfEvents",
        "listOfFunctionDefinitions",
        "listOfConstraints",
    ] {
        if model
            .child(unsupported)
            .map(|l| !l.children.is_empty())
            .unwrap_or(false)
        {
            return Err(format!("SBML {unsupported} are not supported"));
        }
    }
    let num = |e: &Element, k: &str, d: f64| e.attr(k).and_then(|v| v.parse().ok()).unwrap_or(d);
    let compartments: Vec<(String, f64)> = model
        .list("listOfCompartments", "compartment")
        .iter()
        .map(|c| {
            (
                c.attr("id").unwrap_or("").to_string(),
                num(c, "size", num(c, "volume", 1.0)),
            )
        })
        .collect();
    let mut species = Vec::new();
    for s in model.list("listOfSpecies", "species") {
        let id = s.attr("id").ok_or("species without id")?.to_string();
        let comp = compartments
            .iter()
            .position(|c| Some(c.0.as_str()) == s.attr("compartment"))
            .unwrap_or(0);
        let vol = compartments.get(comp).map(|c| c.1).unwrap_or(1.0);
        let amount = match s.attr("initialAmount") {
            Some(a) => a.parse().unwrap_or(0.0),
            None => num(s, "initialConcentration", 0.0) * vol,
        };
        species.push(SbmlSpecies {
            chem: w
                .chemical_index(&id)
                .ok_or_else(|| format!("SBML species '{id}' is not a world chemical"))?,
            id,
            compartment: comp,
            initial_amount: amount,
            only_substance: s.attr("hasOnlySubstanceUnits") == Some("true"),
            fixed: s.attr("boundaryCondition") == Some("true")
                || s.attr("constant") == Some("true"),
        });
    }
    let params: Vec<(String, f64)> = model
        .list("listOfParameters", "parameter")
        .iter()
        .map(|p| (p.attr("id").unwrap_or("").to_string(), num(p, "value", 0.0)))
        .collect();
    let mut reactions = Vec::new();
    for r in model.list("listOfReactions", "reaction") {
        let rid = r.attr("id").unwrap_or("").to_string();
        let mut stoich: Vec<(usize, f64)> = Vec::new();
        for (list, sign) in [("listOfReactants", -1.0), ("listOfProducts", 1.0)] {
            for sr in r.list(list, "speciesReference") {
                let sid = sr.attr("species").unwrap_or("");
                let k = species
                    .iter()
                    .position(|s| s.id == sid)
                    .ok_or_else(|| format!("reaction {rid}: unknown species '{sid}'"))?;
                stoich.push((k, sign * num(sr, "stoichiometry", 1.0)));
            }
        }
        let kl = r
            .child("kineticLaw")
            .ok_or_else(|| format!("reaction {rid} has no kineticLaw"))?;
        let mut local: Vec<(String, f64)> = Vec::new();
        for l in ["listOfLocalParameters", "listOfParameters"] {
            for p in kl.list(
                l,
                if l == "listOfLocalParameters" {
                    "localParameter"
                } else {
                    "parameter"
                },
            ) {
                local.push((p.attr("id").unwrap_or("").to_string(), num(p, "value", 0.0)));
            }
        }
        let src = mathml(
            kl.child("math")
                .ok_or_else(|| format!("reaction {rid}: kineticLaw has no math"))?,
        )?;
        // local parameters are inlined as numbers
        let ns = species.len();
        let nc = compartments.len();
        let rate = Expr::compile(&src, |name| {
            if let Some(k) = species.iter().position(|s| s.id == name) {
                return Some(k);
            }
            if let Some(k) = compartments.iter().position(|c| c.0 == name) {
                return Some(ns + k);
            }
            if let Some(k) = local.iter().position(|p| p.0 == name) {
                return Some(ns + nc + params.len() + k);
            }
            if name == "time" {
                return Some(ns + nc + params.len() + local.len());
            }
            params.iter().position(|p| p.0 == name).map(|k| ns + nc + k)
        })
        .map_err(|e| format!("reaction {rid}: {e}"))?;
        // bake local values into a per-reaction suffix: store as params
        reactions.push((rid, stoich, rate, local));
    }
    // flatten: one shared value layout per reaction (species, comps, globals, locals, time)
    let reactions = reactions
        .into_iter()
        .map(|(id, stoich, rate, local)| (SbmlReaction { id, stoich, rate }, local))
        .collect::<Vec<_>>();
    let sb = Sbml {
        file: String::new(),
        compartments,
        species,
        params,
        reactions: reactions.iter().map(|r| r.0.clone()).collect(),
        time_step: w.dt() * 5.0,
        sbml_time_step: w.dt(),
        volume_conversion_factor: 1e15,
        use_extracellular_chemicals: false,
        last_update: 0.0,
        locals: reactions
            .into_iter()
            .map(|r| r.1.into_iter().map(|p| p.1).collect())
            .collect(),
        initialised: false,
    };
    Ok(sb)
}

impl Sbml {
    /// d(amount)/dt for every species at amounts `y` (compartment sizes `v`).
    fn derivs(&self, y: &[f64], v: &[f64], t: f64, vars: &mut Vec<f64>, dy: &mut [f64]) {
        dy.iter_mut().for_each(|x| *x = 0.0);
        for (r, locals) in self.reactions.iter().zip(&self.locals) {
            vars.clear();
            for (k, sp) in self.species.iter().enumerate() {
                vars.push(if sp.only_substance {
                    y[k]
                } else {
                    y[k] / v[sp.compartment].max(1e-300)
                });
            }
            vars.extend_from_slice(v);
            vars.extend(self.params.iter().map(|p| p.1));
            vars.extend_from_slice(locals);
            vars.push(t);
            let rate = r.rate.eval(vars);
            for &(k, n) in &r.stoich {
                if !self.species[k].fixed {
                    dy[k] += n * rate;
                }
            }
        }
    }

    /// Integrate amounts over `duration` with RK4 steps of `h`.
    pub fn integrate(&self, y: &mut [f64], v: &[f64], t0: f64, duration: f64, h: f64) {
        let n = y.len();
        let steps = ((duration / h).round() as usize).max(1);
        let h = duration / steps as f64;
        let mut vars = Vec::new();
        let (mut k1, mut k2, mut k3, mut k4, mut tmp) = (
            vec![0.0; n],
            vec![0.0; n],
            vec![0.0; n],
            vec![0.0; n],
            vec![0.0; n],
        );
        let mut t = t0;
        for _ in 0..steps {
            self.derivs(y, v, t, &mut vars, &mut k1);
            for i in 0..n {
                tmp[i] = y[i] + 0.5 * h * k1[i];
            }
            self.derivs(&tmp, v, t + 0.5 * h, &mut vars, &mut k2);
            for i in 0..n {
                tmp[i] = y[i] + 0.5 * h * k2[i];
            }
            self.derivs(&tmp, v, t + 0.5 * h, &mut vars, &mut k3);
            for i in 0..n {
                tmp[i] = y[i] + h * k3[i];
            }
            self.derivs(&tmp, v, t + h, &mut vars, &mut k4);
            for i in 0..n {
                y[i] =
                    (y[i] + h * (k1[i] / 6.0 + k2[i] / 3.0 + k3[i] / 3.0 + k4[i] / 6.0)).max(0.0);
            }
            t += h;
        }
    }
}

/// The model's compartment volume (cell volume at birth = this x factor).
pub fn target_cell_volume(sb: &Sbml) -> f64 {
    sb.compartments.last().map(|c| c.1).unwrap_or(1.0) * sb.volume_conversion_factor
}

pub fn run_sbml(
    sb: &mut Sbml,
    me: usize,
    ctx: &Ctx,
    s: &mut Scratch,
    field: &mut Option<crate::chemistry::Field>,
) {
    if !sb.initialised {
        sb.initialised = true;
        s.fx.push(crate::world::Effect::ResizeToVolume {
            agent: me,
            volume: target_cell_volume(sb),
        });
        if !sb.use_extracellular_chemicals {
            for sp in &sb.species {
                s.chem_future[sp.chem] = sp.initial_amount;
            }
        }
        sb.last_update = ctx.time;
        return;
    }
    // update every `time_step` (with a tolerance for float time), covering
    // the time elapsed since the last update
    if ctx.time + 1e-9 < sb.last_update + sb.time_step {
        return;
    }
    let elapsed = ctx.time - sb.last_update;
    sb.last_update = ctx.time;
    let vol = ctx.volume_of(me) / sb.volume_conversion_factor;
    let v = vec![vol; sb.compartments.len().max(1)];
    let pos = ctx.position_of(me);
    let mut y: Vec<f64> = sb
        .species
        .iter()
        .map(|sp| {
            if sb.use_extracellular_chemicals {
                field
                    .as_ref()
                    .map(|f| f.concentration_at(sp.chem, pos) * vol)
                    .unwrap_or(0.0)
            } else {
                s.chem_future[sp.chem]
            }
        })
        .collect();
    let before = y.clone();
    sb.integrate(&mut y, &v, ctx.time, elapsed, sb.sbml_time_step);
    for (k, sp) in sb.species.iter().enumerate() {
        if sb.use_extracellular_chemicals {
            if let Some(f) = field.as_mut() {
                // set the voxel concentration to the SBML result
                let dq = (y[k] - before[k]) / vol * f.voxel_volume();
                f.add_quantity(sp.chem, pos, dq);
            }
        } else {
            s.chem_future[sp.chem] = y[k];
        }
    }
}

pub fn from_json(j: &Json, w: &World) -> Result<crate::behaviour::Kind, String> {
    let file = j.s("sbml_file", j.s("file", ""));
    let text = std::fs::read_to_string(file).map_err(|e| format!("sbml_file {file}: {e}"))?;
    let mut sb = from_sbml_text(&text, w)?;
    sb.file = file.to_string();
    sb.time_step = j.f("time_step", w.dt() * 5.0);
    sb.sbml_time_step = j.f("sbml_time_step", w.dt());
    sb.volume_conversion_factor = j.f("volume_conversion_factor", 1e15);
    sb.use_extracellular_chemicals = j.b("use_extracellular_chemicals", false);
    Ok(crate::behaviour::Kind::Sbml(Box::new(sb)))
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn xml_and_mathml() {
        let doc = parse_xml(
            r#"<?xml version="1.0"?><!-- c --><a x="1" y='two'><b/><m:math xmlns:m="u"><apply><times/><ci> k </ci><cn type="e-notation"> 2 <sep/> -1 </cn></apply></m:math></a>"#,
        )
        .unwrap();
        assert_eq!(doc.name, "a");
        assert_eq!(doc.attr("y"), Some("two"));
        assert_eq!(mathml(doc.child("math").unwrap()).unwrap(), "(k * (2e-1))");
    }
}
