use super::{Check, Hit, Rule};
use crate::kotlin::{
    Execution, Function, callee_name, child_of_kind, execution, is_statement,
    looks_like_composable_call,
};

pub const RULE: Rule = Rule {
    id: "modifier-missing",
    suppress_name: "ModifierMissing",
    ktlint_id: "compose:modifier-missing-check",
    summary: "Public composables that emit UI must take a `modifier: Modifier = Modifier` parameter \
              and apply it to their root layout, so callers can size, pad and position them.",
    bad: "@Composable\nfun ProfileCard(user: User) {\n    Column { Text(user.name) }\n}",
    good: "@Composable\nfun ProfileCard(user: User, modifier: Modifier = Modifier) {\n    Column(modifier) { Text(user.name) }\n}",
    check: Check::Composable(check),
};

fn check(f: &Function, source: &str) -> Vec<Hit> {
    let exempt = !f.is_public()
        || f.has_keyword("override")
        || f.in_interface
        || !f.returns_unit()
        || is_provider_wrapper(f)
        || f.annotations.iter().any(|a| a.ends_with("Preview"));
    let has_modifier = f.params.iter().any(|p| p.simple_type() == "Modifier");
    if exempt || has_modifier {
        return Vec::new();
    }
    let Some(root) = f
        .calls()
        .into_iter()
        .filter(|c| is_statement(*c) && execution(*c, f.node, source) == Execution::Composition)
        .find_map(|c| {
            callee_name(c, source).filter(|n| looks_like_composable_call(n) && !is_non_layout(n))
        })
    else {
        return Vec::new();
    };
    let Some(name) = child_of_kind(f.node, "identifier") else {
        return Vec::new();
    };
    vec![Hit::at(
        name,
        format!(
            "`{}` emits UI but has no `modifier` parameter, so callers cannot size, pad or position it.",
            f.name
        ),
        format!(
            "Add `modifier: Modifier = Modifier` as the first optional parameter and pass it to the root layout: `{root}(modifier = modifier) {{ ... }}`."
        ),
    )]
}

/// Effects run code (`LaunchedEffect`, `SideEffect`); themes and providers pass
/// values down (`MaterialTheme`, `CompositionLocalProvider`). None lays out UI,
/// so a wrapper made only of these has nothing a modifier could apply to.
fn is_non_layout(name: &str) -> bool {
    ["Effect", "Theme", "Provider"]
        .iter()
        .any(|suffix| name.ends_with(suffix))
}

/// `AppTheme(content)` / `AccentProvider(content)`: named as a provider and
/// shaped like one (takes a composable content slot). Such wrappers may call
/// side-effect composables we cannot classify by name (e.g. `SyncSystemBars`).
fn is_provider_wrapper(f: &Function) -> bool {
    is_non_layout(&f.name) && f.params.iter().any(|p| p.is_composable_slot)
}
