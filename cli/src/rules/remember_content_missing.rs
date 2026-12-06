use super::snippet;
use super::{Check, Hit, Rule};
use crate::kotlin::{Execution, Function, callee_name, execution, text};

pub const RULE: Rule = Rule {
    id: "remember-content-missing",
    suppress_name: "RememberContentMissing",
    ktlint_id: "compose:remember-content-missing-check",
    summary: "`movableContentOf` and `movableContentWithReceiverOf` must be wrapped in `remember`; otherwise a new instance is created on every recomposition and the content's state is lost instead of moved.",
    bad: "@Composable\nfun Pane(content: @Composable () -> Unit) {\n    val movable = movableContentOf { content() }\n    movable()\n}",
    good: "@Composable\nfun Pane(content: @Composable () -> Unit) {\n    val movable = remember { movableContentOf { content() } }\n    movable()\n}",
    check: Check::Composable(check),
};

const BUILDERS: &[&str] = &["movableContentOf", "movableContentWithReceiverOf"];

fn check(f: &Function, source: &str) -> Vec<Hit> {
    f.calls()
        .into_iter()
        .filter(|c| callee_name(*c, source).is_some_and(|n| BUILDERS.contains(&n)))
        .filter(|c| execution(*c, f.node, source) == Execution::Composition)
        .map(|c| {
            let call = snippet(text(c, source));
            Hit::at(
                c,
                format!("`{call}` is not remembered, so every recomposition creates new movable content and its state is lost."),
                format!("Wrap it in remember: `remember {{ {call} }}`."),
            )
        })
        .collect()
}
