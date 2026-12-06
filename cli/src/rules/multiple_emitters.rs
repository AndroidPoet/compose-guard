use super::{Check, Hit, Rule};
use super::{emits_layout, is_overlay};
use crate::kotlin::{Function, callee_name, child_of_kind, children, trailing_lambda};
use tree_sitter::Node;

pub const RULE: Rule = Rule {
    id: "multiple-emitters",
    suppress_name: "MultipleEmitters",
    ktlint_id: "compose:multiple-emitters-check",
    summary: "A composable emits one root layout node. Several top-level nodes are arranged by whichever parent happens to call it: stacked in a `Column`, side by side in a `Row`, on top of each other in a `Box`.",
    bad: "@Composable\nfun Profile(user: User) {\n    Text(user.name)\n    Text(user.bio)\n}",
    good: "@Composable\nfun Profile(user: User, modifier: Modifier = Modifier) {\n    Column(modifier) {\n        Text(user.name)\n        Text(user.bio)\n    }\n}",
    check: Check::Composable(check),
};

/// Wrappers that add no layout node, so what is inside them is still top level.
const TRANSPARENT: &[&str] = &["CompositionLocalProvider", "key"];

fn check(f: &Function, source: &str) -> Vec<Hit> {
    // `fun ColumnScope.Items()` states which parent arranges its content.
    let scoped = f.receiver.as_deref().is_some_and(|r| r.ends_with("Scope"));
    if scoped || f.has_fixed_signature() || !f.returns_unit() {
        return Vec::new();
    }
    // An expression body is a single expression, so it emits at most one node.
    let Some(block) = f.body.and_then(|b| child_of_kind(b, "block")) else {
        return Vec::new();
    };
    let count = emissions_in(block, source);
    if count < 2 {
        return Vec::new();
    }
    vec![Hit::at(
        f.name_node(),
        format!(
            "`{}` emits {count} UI nodes at its top level, so how they are arranged depends on whichever parent calls it.",
            f.name
        ),
        "Wrap them in one layout that states the arrangement, e.g. `Column(modifier) { .. }`."
            .to_string(),
    )]
}

fn emissions_in(block: Node, source: &str) -> usize {
    children(block).map(|s| emissions_of(s, source)).sum()
}

fn emissions_of(statement: Node, source: &str) -> usize {
    // Only one branch of a conditional runs, so it counts as its heaviest branch.
    let heaviest = |branches: Vec<Node>| {
        branches
            .into_iter()
            .map(|b| match b.kind() {
                "block" => emissions_in(b, source),
                _ => emissions_of(b, source),
            })
            .max()
            .unwrap_or(0)
    };
    match statement.kind() {
        "call_expression" => match callee_name(statement, source) {
            Some(name) if TRANSPARENT.contains(&name) => {
                trailing_lambda(statement).map_or(0, |l| emissions_in(l, source))
            }
            Some(name) if emits_layout(name) && !is_overlay(name) => 1,
            _ => 0,
        },
        "if_expression" => heaviest(children(statement).skip(1).collect()),
        "when_expression" => heaviest(
            children(statement)
                .filter(|e| e.kind() == "when_entry")
                .filter_map(|e| children(e).last())
                .collect(),
        ),
        _ => 0,
    }
}
