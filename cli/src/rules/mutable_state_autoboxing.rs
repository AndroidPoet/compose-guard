use super::snippet;
use super::{Check, Hit, Rule};
use crate::kotlin::{
    all, argument_values, callee_name, enclosing_declaration, is_whole_call, text,
};
use tree_sitter::Node;

pub const RULE: Rule = Rule {
    id: "mutable-state-autoboxing",
    suppress_name: "MutableStateAutoboxing",
    ktlint_id: "compose:mutable-state-autoboxing",
    summary: "Use the primitive state variants (`mutableIntStateOf`, `mutableLongStateOf`, `mutableFloatStateOf`, `mutableDoubleStateOf`) for numbers. `mutableStateOf(0)` allocates a boxed `Integer` on every write.",
    bad: "var count by remember { mutableStateOf(0) }\nvar progress by remember { mutableStateOf(0f) }",
    good: "var count by remember { mutableIntStateOf(0) }\nvar progress by remember { mutableFloatStateOf(0f) }",
    check: Check::File(check),
};

fn check<'t>(root: Node<'t>, source: &str) -> Vec<(Node<'t>, Hit)> {
    all(root)
        .into_iter()
        .filter(|n| is_whole_call(*n) && callee_name(*n, source) == Some("mutableStateOf"))
        .filter_map(|call| {
            // A second argument is a mutation policy, which the variants do not take.
            let [value] = argument_values(call)[..] else {
                return None;
            };
            let variant = primitive_variant(value, source)?;
            Some((
                enclosing_declaration(call),
                Hit::at(
                    call,
                    format!(
                        "`{}` boxes its number on every write.",
                        snippet(text(call, source))
                    ),
                    format!(
                        "Use the primitive variant: `{variant}({})`.",
                        text(value, source)
                    ),
                ),
            ))
        })
        .collect()
}

/// Decided from the literal alone, since nothing here resolves types.
fn primitive_variant(value: Node, source: &str) -> Option<&'static str> {
    let literal = match value.kind() {
        "unary_expression" => value.named_child(0)?,
        _ => value,
    };
    let digits = text(literal, source);
    match literal.kind() {
        // Unsigned literals (`1u`) have no primitive state variant.
        "number_literal" if digits.ends_with(['u', 'U']) => None,
        "number_literal" if digits.ends_with('L') => Some("mutableLongStateOf"),
        "number_literal" => Some("mutableIntStateOf"),
        "float_literal" if digits.ends_with(['f', 'F']) => Some("mutableFloatStateOf"),
        "float_literal" => Some("mutableDoubleStateOf"),
        _ => None,
    }
}
