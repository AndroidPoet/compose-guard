use super::modifier_uses;
use super::{Check, Hit, Rule};
use crate::kotlin::{Function, callee_name};
use tree_sitter::Node;

pub const RULE: Rule = Rule {
    id: "modifier-reused",
    suppress_name: "ModifierReused",
    ktlint_id: "compose:modifier-reused-check",
    summary: "Apply the `modifier` parameter to exactly one layout node. If a child reuses it, the size, padding and click handling the caller meant for the whole component are applied a second time inside it.",
    bad: "@Composable\nfun Card(title: String, modifier: Modifier = Modifier) {\n    Column(modifier) {\n        Text(title, modifier.padding(8.dp))\n    }\n}",
    good: "@Composable\nfun Card(title: String, modifier: Modifier = Modifier) {\n    Column(modifier) {\n        Text(title, Modifier.padding(8.dp))\n    }\n}",
    check: Check::Composable(check),
};

fn check(f: &Function, source: &str) -> Vec<Hit> {
    let mut hits = Vec::new();
    for modifier in f
        .params
        .iter()
        .filter(|p| p.simple_type() == "Modifier" && !f.declares_local(&p.name, source))
    {
        let uses = modifier_uses(f, &modifier.name, source);
        for (i, (call, argument)) in uses.iter().enumerate() {
            // Only one branch of an `if`/`when` runs, so its branches may each use it.
            let Some((first, _)) = uses[..i]
                .iter()
                .find(|(earlier, _)| !mutually_exclusive(*earlier, *call, f.node))
            else {
                continue;
            };
            hits.push(Hit::at(
                *argument,
                format!(
                    "`{0}` is passed to `{1}` after it was already applied to `{2}`, so the caller's modifier takes effect twice.",
                    modifier.name,
                    callee_name(*call, source).unwrap_or_default(),
                    callee_name(*first, source).unwrap_or_default(),
                ),
                format!(
                    "Keep `{}` on the root layout only and start this one from a fresh `Modifier`.",
                    modifier.name
                ),
            ));
        }
    }
    hits
}

/// The two nodes sit in different branches of the same `if` or `when`.
fn mutually_exclusive(a: Node, b: Node, boundary: Node) -> bool {
    let contains =
        |outer: Node| outer.start_byte() <= b.start_byte() && b.end_byte() <= outer.end_byte();
    let mut branch = a;
    while let Some(parent) = branch.parent().filter(|_| branch.id() != boundary.id()) {
        if matches!(parent.kind(), "if_expression" | "when_expression") && contains(parent) {
            return !contains(branch);
        }
        branch = parent;
    }
    false
}
