//! A small arithmetic expression compiler, standing in for `exp4j` (used by
//! `DifferentialGRNexp4j` equations).
//!
//! Grammar (exp4j-compatible for what Simbiotics models use):
//! `+ - * / % ^`, unary `-`/`+`, parentheses, numbers (`1`, `0.5`, `2e-3`),
//! identifiers (variables), constants `pi`, `e`, and the functions `abs acos
//! asin atan cbrt ceil cos cosh exp expm1 floor log log10 log2 log1p signum
//! sin sinh sqrt tan tanh` (one argument) and `pow(a, b)`, `min`, `max`.
//! `^` is right-associative and binds tighter than unary minus
//! (`-2^2 = -4`), as in exp4j.
//!
//! Identifiers are resolved once, at compile time, to slots in a value
//! array, so evaluation does no string work.

#[derive(Clone, Debug)]
enum Node {
    Num(f64),
    Var(usize),
    Neg(Box<Node>),
    Bin(char, Box<Node>, Box<Node>),
    Fun1(fn(f64) -> f64, Box<Node>),
    Fun2(fn(f64, f64) -> f64, Box<Node>, Box<Node>),
}

/// A compiled expression; `eval(vars)` reads variable `i` from `vars[i]`.
#[derive(Clone, Debug)]
pub struct Expr {
    root: Node,
    pub source: String,
}

impl PartialEq for Expr {
    fn eq(&self, o: &Self) -> bool {
        self.source == o.source
    }
}

impl Expr {
    /// Compile `src`. `resolve(name)` maps an identifier to a slot.
    pub fn compile(
        src: &str,
        mut resolve: impl FnMut(&str) -> Option<usize>,
    ) -> Result<Expr, String> {
        let tokens = tokenize(src)?;
        let mut p = Parser {
            t: &tokens,
            i: 0,
            resolve: &mut resolve,
        };
        let root = p.expr()?;
        if p.i != tokens.len() {
            return Err(format!("unexpected '{}' in '{src}'", tokens[p.i].text()));
        }
        Ok(Expr {
            root,
            source: src.to_string(),
        })
    }

    /// Identifiers used in `src` (excluding function names and constants).
    pub fn variables(src: &str) -> Result<Vec<String>, String> {
        let tokens = tokenize(src)?;
        let mut v = Vec::new();
        for (k, t) in tokens.iter().enumerate() {
            if let Tok::Id(name) = t {
                let is_call = matches!(tokens.get(k + 1), Some(Tok::Sym('(')));
                if !is_call && name != "pi" && name != "e" && !v.contains(name) {
                    v.push(name.clone());
                }
            }
        }
        Ok(v)
    }

    #[inline]
    pub fn eval(&self, vars: &[f64]) -> f64 {
        eval(&self.root, vars)
    }
}

fn eval(n: &Node, v: &[f64]) -> f64 {
    match n {
        Node::Num(x) => *x,
        Node::Var(i) => v[*i],
        Node::Neg(a) => -eval(a, v),
        Node::Bin(op, a, b) => {
            let (x, y) = (eval(a, v), eval(b, v));
            match op {
                '+' => x + y,
                '-' => x - y,
                '*' => x * y,
                '/' => x / y,
                '%' => x % y,
                _ => x.powf(y),
            }
        }
        Node::Fun1(f, a) => f(eval(a, v)),
        Node::Fun2(f, a, b) => f(eval(a, v), eval(b, v)),
    }
}

#[derive(Clone, Debug, PartialEq)]
enum Tok {
    Num(f64),
    Id(String),
    Sym(char),
}

impl Tok {
    fn text(&self) -> String {
        match self {
            Tok::Num(x) => x.to_string(),
            Tok::Id(s) => s.clone(),
            Tok::Sym(c) => c.to_string(),
        }
    }
}

fn tokenize(src: &str) -> Result<Vec<Tok>, String> {
    let c: Vec<char> = src.chars().collect();
    let mut i = 0;
    let mut out = Vec::new();
    while i < c.len() {
        let ch = c[i];
        if ch.is_whitespace() {
            i += 1;
        } else if ch.is_ascii_digit() || (ch == '.' && i + 1 < c.len() && c[i + 1].is_ascii_digit())
        {
            let start = i;
            while i < c.len() && (c[i].is_ascii_digit() || c[i] == '.') {
                i += 1;
            }
            if i < c.len() && (c[i] == 'e' || c[i] == 'E') {
                let mut j = i + 1;
                if j < c.len() && (c[j] == '+' || c[j] == '-') {
                    j += 1;
                }
                if j < c.len() && c[j].is_ascii_digit() {
                    i = j;
                    while i < c.len() && c[i].is_ascii_digit() {
                        i += 1;
                    }
                }
            }
            let s: String = c[start..i].iter().collect();
            out.push(Tok::Num(
                s.parse().map_err(|_| format!("bad number '{s}'"))?,
            ));
        } else if ch.is_alphabetic() || ch == '_' {
            let start = i;
            while i < c.len() && (c[i].is_alphanumeric() || c[i] == '_' || c[i] == '.') {
                i += 1;
            }
            out.push(Tok::Id(c[start..i].iter().collect()));
        } else if "+-*/%^(),".contains(ch) {
            out.push(Tok::Sym(ch));
            i += 1;
        } else {
            return Err(format!("unexpected character '{ch}' in '{src}'"));
        }
    }
    Ok(out)
}

struct Parser<'a, F: FnMut(&str) -> Option<usize>> {
    t: &'a [Tok],
    i: usize,
    resolve: &'a mut F,
}

impl<F: FnMut(&str) -> Option<usize>> Parser<'_, F> {
    fn peek(&self) -> Option<&Tok> {
        self.t.get(self.i)
    }
    fn sym(&mut self, c: char) -> bool {
        if self.peek() == Some(&Tok::Sym(c)) {
            self.i += 1;
            true
        } else {
            false
        }
    }
    fn expr(&mut self) -> Result<Node, String> {
        let mut a = self.term()?;
        loop {
            if self.sym('+') {
                a = Node::Bin('+', Box::new(a), Box::new(self.term()?));
            } else if self.sym('-') {
                a = Node::Bin('-', Box::new(a), Box::new(self.term()?));
            } else {
                return Ok(a);
            }
        }
    }
    fn term(&mut self) -> Result<Node, String> {
        let mut a = self.unary()?;
        loop {
            let op = match self.peek() {
                Some(Tok::Sym(c)) if "*/%".contains(*c) => *c,
                _ => return Ok(a),
            };
            self.i += 1;
            a = Node::Bin(op, Box::new(a), Box::new(self.unary()?));
        }
    }
    fn unary(&mut self) -> Result<Node, String> {
        if self.sym('-') {
            return Ok(Node::Neg(Box::new(self.unary()?)));
        }
        if self.sym('+') {
            return self.unary();
        }
        self.power()
    }
    fn power(&mut self) -> Result<Node, String> {
        let base = self.atom()?;
        if self.sym('^') {
            // right-associative; the exponent may carry its own sign
            let exp = self.unary()?;
            return Ok(Node::Bin('^', Box::new(base), Box::new(exp)));
        }
        Ok(base)
    }
    fn atom(&mut self) -> Result<Node, String> {
        match self.peek().cloned() {
            Some(Tok::Num(x)) => {
                self.i += 1;
                Ok(Node::Num(x))
            }
            Some(Tok::Sym('(')) => {
                self.i += 1;
                let e = self.expr()?;
                if !self.sym(')') {
                    return Err("missing ')'".into());
                }
                Ok(e)
            }
            Some(Tok::Id(name)) => {
                self.i += 1;
                if self.sym('(') {
                    let a = self.expr()?;
                    let b = if self.sym(',') {
                        Some(self.expr()?)
                    } else {
                        None
                    };
                    if !self.sym(')') {
                        return Err(format!("missing ')' after {name}("));
                    }
                    return match (name.as_str(), b) {
                        ("pow", Some(b)) => Ok(Node::Fun2(f64::powf, Box::new(a), Box::new(b))),
                        ("min", Some(b)) => Ok(Node::Fun2(f64::min, Box::new(a), Box::new(b))),
                        ("max", Some(b)) => Ok(Node::Fun2(f64::max, Box::new(a), Box::new(b))),
                        (f, None) => {
                            let g: fn(f64) -> f64 = match f {
                                "abs" => f64::abs,
                                "acos" => f64::acos,
                                "asin" => f64::asin,
                                "atan" => f64::atan,
                                "cbrt" => f64::cbrt,
                                "ceil" => f64::ceil,
                                "cos" => f64::cos,
                                "cosh" => f64::cosh,
                                "exp" => f64::exp,
                                "expm1" => f64::exp_m1,
                                "floor" => f64::floor,
                                "log" => f64::ln,
                                "log10" => f64::log10,
                                "log2" => f64::log2,
                                "log1p" => f64::ln_1p,
                                "signum" => f64::signum,
                                "sin" => f64::sin,
                                "sinh" => f64::sinh,
                                "sqrt" => f64::sqrt,
                                "tan" => f64::tan,
                                "tanh" => f64::tanh,
                                other => return Err(format!("unknown function '{other}'")),
                            };
                            Ok(Node::Fun1(g, Box::new(a)))
                        }
                        (f, Some(_)) => Err(format!("function '{f}' takes one argument")),
                    };
                }
                match name.as_str() {
                    "pi" => Ok(Node::Num(std::f64::consts::PI)),
                    "e" => Ok(Node::Num(std::f64::consts::E)),
                    _ => (self.resolve)(&name)
                        .map(Node::Var)
                        .ok_or_else(|| format!("unknown variable '{name}'")),
                }
            }
            Some(t) => Err(format!("unexpected '{}'", t.text())),
            None => Err("unexpected end of expression".into()),
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn ev(s: &str, vars: &[(&str, f64)]) -> f64 {
        let names: Vec<&str> = vars.iter().map(|v| v.0).collect();
        let vals: Vec<f64> = vars.iter().map(|v| v.1).collect();
        Expr::compile(s, |n| names.iter().position(|x| *x == n))
            .unwrap()
            .eval(&vals)
    }

    #[test]
    fn arithmetic_and_precedence() {
        assert_eq!(ev("1 + 2 * 3", &[]), 7.0);
        assert_eq!(ev("(1 + 2) * 3", &[]), 9.0);
        assert_eq!(ev("2^3^2", &[]), 512.0);
        assert_eq!(ev("-2^2", &[]), -4.0);
        assert_eq!(ev("2^-1", &[]), 0.5);
        assert_eq!(ev("7 % 3", &[]), 1.0);
        assert_eq!(ev("1e-3 * 1000", &[]), 1.0);
    }

    #[test]
    fn variables_and_functions() {
        let v = [("k1", 0.5), ("S1", 4.0)];
        assert_eq!(ev("k1 * S1 - sqrt(S1)", &v), 0.0);
        assert!((ev("exp(log(S1))", &v) - 4.0).abs() < 1e-12);
        assert_eq!(ev("pow(S1, 0.5) + max(k1, 2)", &v), 4.0);
        assert_eq!(
            Expr::variables("k1*S1 + sin(S2) + pi").unwrap(),
            vec!["k1", "S1", "S2"]
        );
        assert!(Expr::compile("x + 1", |_| None).is_err());
        assert!(Expr::compile("(1 + 2", |_| None).is_err());
    }
}
