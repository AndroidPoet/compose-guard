use super::{Check, Hit, Rule};
use crate::kotlin::Function;

pub const RULE: Rule = Rule {
    id: "composable-naming",
    suppress_name: "ComposableNaming",
    ktlint_id: "compose:naming-check",
    summary: "A composable that returns `Unit` is a UI element and is named in PascalCase, like a class. A composable that returns a value is named in camelCase, like a function.",
    bad: "@Composable\nfun profileCard(user: User) {\n    Text(user.name)\n}\n\n@Composable\nfun ScreenPadding(): Dp = LocalSpacing.current.screen",
    good: "@Composable\nfun ProfileCard(user: User) {\n    Text(user.name)\n}\n\n@Composable\nfun screenPadding(): Dp = LocalSpacing.current.screen",
    check: Check::Composable(check),
};

fn check(f: &Function, _source: &str) -> Vec<Hit> {
    if f.has_fixed_signature() || f.has_keyword("operator") {
        return Vec::new();
    }
    let Some(first) = f.name.chars().next().filter(|c| c.is_alphabetic()) else {
        return Vec::new();
    };
    let block_body = f
        .body
        .and_then(|b| b.named_child(0))
        .is_some_and(|b| b.kind() == "block");
    // An expression body without a declared type infers its return type, which
    // syntax alone cannot tell, so such functions are left alone.
    let returns_unit = match f.return_type.as_deref() {
        Some(declared) => declared == "Unit",
        None if block_body => true,
        None => return Vec::new(),
    };
    let (message, fix) = if returns_unit && first.is_lowercase() {
        (
            format!(
                "`{}` returns Unit, so it is a UI element and should be named in PascalCase.",
                f.name
            ),
            format!("Rename it to `{}`.", recased(&f.name, true)),
        )
    } else if !returns_unit && first.is_uppercase() {
        (
            format!(
                "`{}` returns a value, so it should be named in camelCase like a regular function.",
                f.name
            ),
            format!("Rename it to `{}`.", recased(&f.name, false)),
        )
    } else {
        return Vec::new();
    };
    vec![Hit::at(f.name_node(), message, fix)]
}

fn recased(name: &str, upper: bool) -> String {
    let mut chars = name.chars();
    match chars.next() {
        Some(first) if upper => first.to_uppercase().chain(chars).collect(),
        Some(first) => first.to_lowercase().chain(chars).collect(),
        None => String::new(),
    }
}
