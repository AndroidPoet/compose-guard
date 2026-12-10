use super::{Check, Hit, Rule};
use crate::kotlin::{Function, argument_values, callee_name, descendants, text, trailing_lambda};
use tree_sitter::Node;

pub const RULE: Rule = Rule {
    id: "lambda-param-in-effect",
    suppress_name: "LambdaParameterInRestartableEffect",
    ktlint_id: "compose:lambda-param-in-effect",
    summary: "A lambda parameter used inside `LaunchedEffect`, `DisposableEffect` or `produceState` must be a key of that effect or be read through `rememberUpdatedState`. Otherwise the effect keeps calling the lambda from the composition that started it.",
    bad: "@Composable\nfun Timeout(onTimeout: () -> Unit) {\n    LaunchedEffect(Unit) {\n        delay(5.seconds)\n        onTimeout()\n    }\n}",
    good: "@Composable\nfun Timeout(onTimeout: () -> Unit) {\n    val currentOnTimeout by rememberUpdatedState(onTimeout)\n    LaunchedEffect(Unit) {\n        delay(5.seconds)\n        currentOnTimeout()\n    }\n}",
    check: Check::Composable(check),
};

const EFFECTS: &[&str] = &["LaunchedEffect", "DisposableEffect", "produceState"];

fn check(f: &Function, source: &str) -> Vec<Hit> {
    let lambdas: Vec<_> = f
        .params
        .iter()
        // `val onDone by rememberUpdatedState(onDone)` shadows the parameter.
        .filter(|p| p.is_lambda() && !p.is_composable_slot && !f.declares_local(&p.name, source))
        .collect();
    let mut hits = Vec::new();
    for call in f.calls() {
        let Some(effect) = callee_name(call, source).filter(|n| EFFECTS.contains(n)) else {
            continue;
        };
        let Some(block) = trailing_lambda(call) else {
            continue;
        };
        let keys: Vec<&str> = argument_values(call)
            .into_iter()
            .map(|key| text(key, source))
            .collect();
        for lambda in lambdas.iter().filter(|p| !keys.contains(&p.name.as_str())) {
            let Some(reference) = descendants(block)
                .into_iter()
                .find(|n| is_reference(*n, &lambda.name, source))
            else {
                continue;
            };
            hits.push(Hit::at(
                reference,
                format!(
                    "`{0}` is used inside `{effect}` but is not one of its keys, so after a recomposition the effect still calls the old `{0}`.",
                    lambda.name
                ),
                format!(
                    "Read the latest value without restarting the effect: `val current{1} by rememberUpdatedState({0})` and call `current{1}` inside. Or, if restarting is fine, add `{0}` as a key.",
                    lambda.name,
                    capitalized(&lambda.name)
                ),
            ));
        }
    }
    hits
}

/// A use of the variable `name`, as opposed to a member (`x.name`) or an
/// argument label (`name = ..`) that merely shares its spelling.
fn is_reference(node: Node, name: &str, source: &str) -> bool {
    if node.kind() != "identifier" || text(node, source) != name {
        return false;
    }
    let first_of_parent = |parent: Node| parent.named_child(0).is_some_and(|c| c.id() == node.id());
    match node.parent() {
        Some(p) if p.kind() == "navigation_expression" => first_of_parent(p),
        Some(p) if p.kind() == "value_argument" => {
            p.named_child_count() == 1 || !first_of_parent(p)
        }
        _ => true,
    }
}

fn capitalized(name: &str) -> String {
    let mut chars = name.chars();
    chars
        .next()
        .map(|first| first.to_uppercase().chain(chars).collect())
        .unwrap_or_default()
}
