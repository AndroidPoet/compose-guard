use super::emits_ui;
use super::{Check, Hit, Rule};
use crate::kotlin::{Function, is_event_name};

pub const RULE: Rule = Rule {
    id: "lambda-param-event-trailing",
    suppress_name: "LambdaParameterEventTrailing",
    ktlint_id: "compose:lambda-param-event-trailing",
    summary: "An event lambda (`onClick`) must not be the last parameter of a UI composable: at the call site a trailing lambda reads as content. Put required event lambdas before `modifier`.",
    bad: "@Composable\nfun PrimaryButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {\n    Button(onClick, modifier) { Text(text) }\n}",
    good: "@Composable\nfun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {\n    Button(onClick, modifier) { Text(text) }\n}",
    check: Check::Composable(check),
};

fn check(f: &Function, source: &str) -> Vec<Hit> {
    if f.has_fixed_signature() || !emits_ui(f, source) {
        return Vec::new();
    }
    f.params
        .last()
        .filter(|p| p.is_lambda() && !p.is_composable_slot && is_event_name(&p.name))
        .map(|p| {
            Hit::at(
                p.node,
                format!(
                    "`{0}` is the last parameter of `{1}`, so `{1}(..) {{ .. }}` passes an event handler where readers expect content.",
                    p.name, f.name
                ),
                format!(
                    "Move `{}` before `modifier`, with the other required parameters.",
                    p.name
                ),
            )
        })
        .into_iter()
        .collect()
}
