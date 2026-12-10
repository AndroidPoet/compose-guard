use super::{Check, Hit, Rule};
use crate::kotlin::{all, callee_name, child_of_kind, children, text};
use tree_sitter::Node;

pub const RULE: Rule = Rule {
    id: "compositionlocal-naming",
    suppress_name: "CompositionLocalNaming",
    ktlint_id: "compose:compositionlocal-naming",
    summary: "Name every `CompositionLocal` with the `Local` prefix (`LocalSpacing`), so a reader of `X.current` can tell it is an implicit, ambient dependency.",
    bad: "val Spacing = staticCompositionLocalOf { Spacing() }",
    good: "val LocalSpacing = staticCompositionLocalOf { Spacing() }",
    check: Check::File(check),
};

const FACTORIES: &[&str] = &[
    "compositionLocalOf",
    "staticCompositionLocalOf",
    "compositionLocalWithComputedDefaultOf",
];

fn check<'t>(root: Node<'t>, source: &str) -> Vec<(Node<'t>, Hit)> {
    all(root)
        .into_iter()
        .filter(|n| n.kind() == "property_declaration")
        .filter_map(|property| {
            let declaration = child_of_kind(property, "variable_declaration")?;
            let name = child_of_kind(declaration, "identifier")?;
            let by_factory = children(property)
                .filter(|c| c.kind() == "call_expression")
                .any(|c| callee_name(c, source).is_some_and(|n| FACTORIES.contains(&n)));
            let by_type = child_of_kind(declaration, "user_type").is_some_and(|t| {
                let declared = text(t, source);
                declared
                    .split('<')
                    .next()
                    .unwrap_or(declared)
                    .ends_with("CompositionLocal")
            });
            let current = text(name, source);
            if !(by_factory || by_type) || current.starts_with("Local") {
                return None;
            }
            let mut chars = current.chars();
            let pascal: String = chars
                .next()
                .map(|first| first.to_uppercase().chain(chars).collect())
                .unwrap_or_default();
            Some((
                property,
                Hit::at(
                    name,
                    format!("CompositionLocal `{current}` does not start with `Local`."),
                    format!("Rename it to `Local{pascal}`."),
                ),
            ))
        })
        .collect()
}
