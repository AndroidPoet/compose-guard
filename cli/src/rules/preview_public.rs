use super::{Check, Hit, Rule};
use crate::kotlin::Function;

pub const RULE: Rule = Rule {
    id: "preview-public",
    suppress_name: "PreviewPublic",
    ktlint_id: "compose:preview-public-check",
    summary: "`@Preview` composables are `private`: they exist for the IDE, and a public one can be called from production code by mistake.",
    bad: "@Preview\n@Composable\nfun ProfileCardPreview() {\n    ProfileCard(sampleUser)\n}",
    good: "@Preview\n@Composable\nprivate fun ProfileCardPreview() {\n    ProfileCard(sampleUser)\n}",
    check: Check::Composable(check),
};

fn check(f: &Function, _source: &str) -> Vec<Hit> {
    // `@Preview`, `@PreviewLightDark`, and project multipreviews such as `@ThemePreviews`.
    let is_preview = f.annotations.iter().any(|a| a.contains("Preview"));
    if !is_preview || !f.is_public() {
        return Vec::new();
    }
    vec![Hit::at(
        f.name_node(),
        format!("Preview `{}` is public.", f.name),
        format!("Make it private: `private fun {}(..)`.", f.name),
    )]
}
