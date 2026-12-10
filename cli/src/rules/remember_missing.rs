use super::{Check, Hit, Rule, snippet};
use crate::kotlin::{Execution, Function, callee_name, execution, text};

pub const RULE: Rule = Rule {
    id: "remember-missing",
    suppress_name: "RememberMissing",
    ktlint_id: "compose:remember-missing-check",
    summary: "State created inside a composable must be wrapped in `remember` (or `rememberSaveable`); \
              otherwise every recomposition creates a fresh instance and the state resets.",
    bad: "@Composable\nfun Counter() {\n    var count by mutableIntStateOf(0)\n    Button(onClick = { count++ }) { Text(\"$count\") }\n}",
    good: "@Composable\nfun Counter() {\n    var count by remember { mutableIntStateOf(0) }\n    Button(onClick = { count++ }) { Text(\"$count\") }\n}",
    check: Check::Composable(check),
};

const STATE_BUILDERS: &[&str] = &[
    "mutableStateOf",
    "mutableStateListOf",
    "mutableStateMapOf",
    "mutableIntStateOf",
    "mutableLongStateOf",
    "mutableFloatStateOf",
    "mutableDoubleStateOf",
    "derivedStateOf",
];

fn check(f: &Function, source: &str) -> Vec<Hit> {
    f.calls_including_defaults()
        .into_iter()
        .filter(|c| callee_name(*c, source).is_some_and(|n| STATE_BUILDERS.contains(&n)))
        .filter(|c| execution(*c, f.node, source) == Execution::Composition)
        .map(|c| {
            let call = snippet(text(c, source));
            Hit::at(
                c,
                format!("`{call}` is not remembered, so it is recreated on every recomposition and the state resets."),
                format!("Wrap it in remember: `remember {{ {call} }}` (or `rememberSaveable` to survive configuration changes)."),
            )
        })
        .collect()
}
