use super::{Check, Hit, Rule};
use crate::kotlin::Function;

pub const RULE: Rule = Rule {
    id: "mutable-state-param",
    suppress_name: "MutableStateParam",
    ktlint_id: "compose:mutable-state-param-check",
    summary: "Do not take `MutableState<T>` as a parameter: it splits ownership of the state between the composable and its caller. Take the value and a change lambda.",
    bad: "@Composable\nfun Counter(count: MutableState<Int>) {\n    Button(onClick = { count.value++ }) { Text(\"${count.value}\") }\n}",
    good: "@Composable\nfun Counter(count: Int, onCountChange: (Int) -> Unit) {\n    Button(onClick = { onCountChange(count + 1) }) { Text(\"$count\") }\n}",
    check: Check::Composable(check),
};

fn check(f: &Function, _source: &str) -> Vec<Hit> {
    if f.has_fixed_signature() {
        return Vec::new();
    }
    f.params
        .iter()
        .filter(|p| p.simple_type() == "MutableState")
        .map(|p| {
            Hit::at(
                p.node,
                format!(
                    "`{0}: {1}` lets `{2}` change its caller's state at will, so the caller no longer controls it.",
                    p.name, p.type_text, f.name
                ),
                format!(
                    "Replace it with the value and an event: `{0}: T, on{1}Change: (T) -> Unit`. The caller keeps the `MutableState`.",
                    p.name,
                    capitalized(&p.name)
                ),
            )
        })
        .collect()
}

fn capitalized(name: &str) -> String {
    let mut chars = name.chars();
    chars
        .next()
        .map(|first| first.to_uppercase().chain(chars).collect())
        .unwrap_or_default()
}
