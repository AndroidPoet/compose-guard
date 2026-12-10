use super::{Check, Hit, Rule};
use crate::kotlin::{Function, Param};

pub const RULE: Rule = Rule {
    id: "param-order",
    suppress_name: "ComposableParamOrder",
    ktlint_id: "compose:param-order-check",
    summary: "Order parameters: required ones first, then `modifier` as the first optional one, then the other optional ones, with a trailing lambda (the content slot) allowed last.",
    bad: "@Composable\nfun Avatar(modifier: Modifier = Modifier, imageUrl: String, enabled: Boolean = true) {\n    Image(imageUrl, modifier)\n}",
    good: "@Composable\nfun Avatar(imageUrl: String, modifier: Modifier = Modifier, enabled: Boolean = true) {\n    Image(imageUrl, modifier)\n}",
    check: Check::Composable(check),
};

fn check(f: &Function, _source: &str) -> Vec<Hit> {
    if f.has_fixed_signature() {
        return Vec::new();
    }
    let trailing = f
        .params
        .last()
        .filter(|p| p.is_lambda() && p.default.is_none());
    let ordered = &f.params[..f.params.len() - usize::from(trailing.is_some())];
    let is_modifier = |p: &&Param| p.simple_type() == "Modifier" && p.default.is_some();
    let expected: Vec<&str> = ordered
        .iter()
        .filter(|p| p.default.is_none())
        .chain(ordered.iter().filter(is_modifier))
        .chain(
            ordered
                .iter()
                .filter(|p| p.default.is_some() && !is_modifier(p)),
        )
        .chain(trailing)
        .map(|p| p.name.as_str())
        .collect();
    if f.params
        .iter()
        .map(|p| p.name.as_str())
        .eq(expected.iter().copied())
    {
        return Vec::new();
    }
    vec![Hit::at(
        f.name_node(),
        format!(
            "Parameters of `{}` are out of order: required ones come first, then `modifier`, then the other optional ones.",
            f.name
        ),
        format!("Reorder them to: {}.", expected.join(", ")),
    )]
}
