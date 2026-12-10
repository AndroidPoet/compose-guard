use super::{Check, Hit, Rule};
use crate::kotlin::{Function, is_event_name};

pub const RULE: Rule = Rule {
    id: "parameter-naming",
    suppress_name: "ParameterNaming",
    ktlint_id: "compose:parameter-naming",
    summary: "Name event lambdas `on` + a present-tense verb: `onClick`, `onValueChange`, not `onClicked` or `onValueChanged`.",
    bad: "@Composable\nfun Avatar(onShown: () -> Unit, onChanged: (String) -> Unit) { }",
    good: "@Composable\nfun Avatar(onShow: () -> Unit, onChange: (String) -> Unit) { }",
    check: Check::Composable(check),
};

/// Nouns and present-tense verbs that only look like a past participle.
const NOT_PAST_TENSE: &[&str] = &["Embed", "Shed", "Bed", "Sled", "Red"];

/// Irregular participles that do not end in `ed`. `Done` is left out: `onDone`
/// is Compose's own name for the IME action.
const IRREGULAR_PARTICIPLES: &[&str] = &["Shown", "Hidden", "Chosen", "Taken", "Given"];

fn check(f: &Function, _source: &str) -> Vec<Hit> {
    if f.has_fixed_signature() {
        return Vec::new();
    }
    f.params
        .iter()
        .filter(|p| p.is_lambda() && !p.is_composable_slot && is_past_tense(&p.name))
        .map(|p| {
            Hit::at(
                p.node,
                format!("Event parameter `{}` is in the past tense.", p.name),
                "Rename it to the present tense, the way Compose does: `onClick`, `onValueChange`, `onDismissRequest`.".to_string(),
            )
        })
        .collect()
}

fn is_past_tense(name: &str) -> bool {
    if !is_event_name(name) {
        return false;
    }
    let regular = name.ends_with("ed")
        // `onFeed`, `onSpeed`, `onProceed`.
        && !name.ends_with("eed")
        && !NOT_PAST_TENSE.iter().any(|word| name.ends_with(word));
    regular
        || IRREGULAR_PARTICIPLES
            .iter()
            .any(|word| name.ends_with(word))
}
