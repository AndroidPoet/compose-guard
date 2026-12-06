use super::{Check, Hit, Rule};
use crate::kotlin::Function;

pub const RULE: Rule = Rule {
    id: "content-trailing-lambda",
    suppress_name: "ContentTrailingLambda",
    ktlint_id: "compose:content-trailing-lambda",
    summary: "The main content slot (`content: @Composable () -> Unit`) is the last parameter, so callers write it as a trailing lambda.",
    bad: "@Composable\nfun Panel(content: @Composable () -> Unit, title: String, modifier: Modifier = Modifier) {\n    Column(modifier) { Text(title); content() }\n}",
    good: "@Composable\nfun Panel(title: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {\n    Column(modifier) { Text(title); content() }\n}",
    check: Check::Composable(check),
};

fn check(f: &Function, _source: &str) -> Vec<Hit> {
    if f.has_fixed_signature() {
        return Vec::new();
    }
    let last = f.params.len().saturating_sub(1);
    f.params
        .iter()
        .enumerate()
        .filter(|(i, p)| *i != last && p.name == "content" && p.is_composable_slot)
        .map(|(_, p)| {
            Hit::at(
                p.node,
                format!(
                    "`content` is not the last parameter of `{0}`, so callers cannot write `{0}(..) {{ .. }}`.",
                    f.name
                ),
                "Move `content` to the end of the parameter list.".to_string(),
            )
        })
        .collect()
}
