use super::{Check, Hit, Rule};
use crate::kotlin::Function;

pub const RULE: Rule = Rule {
    id: "state-param",
    suppress_name: "StateParam",
    ktlint_id: "compose:state-param-check",
    summary: "Do not take `State<T>` as a parameter: pass the value itself, so the composable can be called, previewed and tested with plain data.",
    bad: "@Composable\nfun Counter(count: State<Int>) {\n    Text(\"${count.value}\")\n}",
    good: "@Composable\nfun Counter(count: Int) {\n    Text(\"$count\")\n}",
    check: Check::Composable(check),
};

fn check(f: &Function, _source: &str) -> Vec<Hit> {
    if f.has_fixed_signature() {
        return Vec::new();
    }
    f.params
        .iter()
        // Compose's `State` is always generic; a bare `State` is the app's own UI state class.
        .filter(|p| p.simple_type() == "State" && p.type_text.contains('<'))
        .map(|p| {
            Hit::at(
                p.node,
                format!(
                    "`{}: {}` passes a state holder down instead of a value.",
                    p.name, p.type_text
                ),
                format!(
                    "Take the value (`{0}: T`) and read the state at the call site: `{1}({0} = {0}State.value)`.",
                    p.name, f.name
                ),
            )
        })
        .collect()
}
