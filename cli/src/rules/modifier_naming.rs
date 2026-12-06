use super::{Check, Hit, Rule};
use crate::kotlin::Function;

pub const RULE: Rule = Rule {
    id: "modifier-naming",
    suppress_name: "ModifierNaming",
    ktlint_id: "compose:modifier-naming",
    summary: "The modifier parameter is named `modifier`. When a composable takes several, the ones aimed at a subcomponent end in `Modifier`, e.g. `headerModifier`.",
    bad: "@Composable\nfun Tag(text: String, mod: Modifier = Modifier) {\n    Text(text, mod)\n}",
    good: "@Composable\nfun Tag(text: String, modifier: Modifier = Modifier) {\n    Text(text, modifier)\n}",
    check: Check::Composable(check),
};

fn check(f: &Function, _source: &str) -> Vec<Hit> {
    if f.has_fixed_signature() {
        return Vec::new();
    }
    let modifiers: Vec<_> = f
        .params
        .iter()
        .filter(|p| p.simple_type() == "Modifier")
        .collect();
    let single = modifiers.len() == 1;
    modifiers
        .into_iter()
        .filter(|p| p.name != "modifier" && (single || !p.name.ends_with("Modifier")))
        .map(|p| {
            let fix = if single {
                "Rename it to `modifier`.".to_string()
            } else {
                "Name the main one `modifier` and each of the others after its subcomponent, ending in `Modifier` (e.g. `headerModifier`).".to_string()
            };
            Hit::at(
                p.node,
                format!("Modifier parameter `{}` does not follow Compose naming.", p.name),
                fix,
            )
        })
        .collect()
}
