use super::{Check, Hit, Rule};
use crate::kotlin::Function;

pub const RULE: Rule = Rule {
    id: "modifier-without-default",
    suppress_name: "ModifierWithoutDefault",
    ktlint_id: "compose:modifier-without-default-check",
    summary: "A `Modifier` parameter must default to `Modifier`, so callers that do not need one can leave it out.",
    bad: "@Composable\nfun Tag(text: String, modifier: Modifier) {\n    Text(text, modifier)\n}",
    good: "@Composable\nfun Tag(text: String, modifier: Modifier = Modifier) {\n    Text(text, modifier)\n}",
    check: Check::Composable(check),
};

fn check(f: &Function, _source: &str) -> Vec<Hit> {
    // Abstract and interface members cannot always carry defaults, and overrides never can.
    if f.has_fixed_signature() || f.has_keyword("abstract") || f.in_interface || f.body.is_none() {
        return Vec::new();
    }
    f.params
        .iter()
        .filter(|p| p.simple_type() == "Modifier" && p.default.is_none())
        .map(|p| {
            Hit::at(
                p.node,
                format!(
                    "`{}: {}` has no default value, so every caller must pass one.",
                    p.name, p.type_text
                ),
                format!("Give it the default: `{}: Modifier = Modifier`.", p.name),
            )
        })
        .collect()
}
