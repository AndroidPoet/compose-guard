use super::{Check, Hit, Rule};
use crate::kotlin::Function;

pub const RULE: Rule = Rule {
    id: "mutable-params",
    suppress_name: "MutableParams",
    ktlint_id: "compose:mutable-params-check",
    summary: "Do not take inherently mutable collections as parameters: mutating them does not trigger recomposition, so the UI goes stale. Pass a read-only value and model changes as event lambdas.",
    bad: "@Composable\nfun Tags(tags: MutableList<String>) {\n    Button(onClick = { tags.add(\"new\") }) { Text(\"${tags.size}\") }\n}",
    good: "@Composable\nfun Tags(tags: List<String>, onAddTag: (String) -> Unit) {\n    Button(onClick = { onAddTag(\"new\") }) { Text(\"${tags.size}\") }\n}",
    check: Check::Composable(check),
};

const MUTABLE_TYPES: &[&str] = &[
    "MutableList",
    "MutableSet",
    "MutableMap",
    "MutableCollection",
    "MutableIterable",
    "ArrayList",
    "HashMap",
    "HashSet",
    "LinkedHashMap",
    "LinkedHashSet",
];

fn check(f: &Function, _source: &str) -> Vec<Hit> {
    if f.has_fixed_signature() {
        return Vec::new();
    }
    f.params
        .iter()
        // `() -> MutableList<T>` returns one; only the outermost type is the parameter itself.
        .filter(|p| !p.is_lambda() && MUTABLE_TYPES.contains(&p.simple_type()))
        .map(|p| {
            Hit::at(
                p.node,
                format!(
                    "`{}: {}` is mutable, and Compose cannot observe changes to it, so the UI will not update.",
                    p.name, p.type_text
                ),
                format!(
                    "Take the read-only type (`List`, `Set`, `Map`) and add an event lambda for each change `{}` needs to make.",
                    f.name
                ),
            )
        })
        .collect()
}
