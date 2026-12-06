use super::{Check, Hit, Rule};
use super::{emits_layout, is_overlay, modifier_uses};
use crate::kotlin::{Function, LambdaSite, callee_name, enclosing_lambda, lambda_site};
use tree_sitter::Node;

pub const RULE: Rule = Rule {
    id: "modifier-not-used-at-root",
    suppress_name: "ModifierNotUsedAtRoot",
    ktlint_id: "compose:modifier-not-used-at-root",
    summary: "Apply the `modifier` parameter to the outermost layout of the composable. Callers use it to size and place the whole component; on an inner node it changes something they cannot see.",
    bad: "@Composable\nfun Card(title: String, modifier: Modifier = Modifier) {\n    Surface {\n        Text(title, modifier)\n    }\n}",
    good: "@Composable\nfun Card(title: String, modifier: Modifier = Modifier) {\n    Surface(modifier) {\n        Text(title)\n    }\n}",
    check: Check::Composable(check),
};

fn check(f: &Function, source: &str) -> Vec<Hit> {
    let takes_modifier = f
        .params
        .iter()
        .any(|p| p.name == "modifier" && p.simple_type() == "Modifier");
    if !takes_modifier || f.declares_local("modifier", source) {
        return Vec::new();
    }
    modifier_uses(f, "modifier", source)
        .into_iter()
        .filter_map(|(call, argument)| {
            let parent = enclosing_layout(call, f, source)?;
            let child = callee_name(call, source).unwrap_or_default();
            Some(Hit::at(
                argument,
                format!(
                    "`modifier` is applied to `{child}`, which is nested inside `{parent}`, not to the root of `{}`.",
                    f.name
                ),
                format!("Pass `modifier` to `{parent}` and give `{child}` a fresh `Modifier`."),
            ))
        })
        .collect()
}

/// The nearest layout composable whose content lambda contains `call`. Scope
/// functions, themes, providers and dialogs add no layout node of their own.
fn enclosing_layout<'s>(call: Node, f: &Function, source: &'s str) -> Option<&'s str> {
    let mut from = call;
    while let Some(lambda) = enclosing_lambda(from, f.node) {
        let owner = match lambda_site(lambda, source) {
            LambdaSite::Trailing(owner) | LambdaSite::Argument { call: owner, .. } => {
                callee_name(owner, source)
            }
            LambdaSite::Other => None,
        };
        if let Some(name) = owner.filter(|n| emits_layout(n) && !is_overlay(n)) {
            return Some(name);
        }
        from = lambda;
    }
    None
}
