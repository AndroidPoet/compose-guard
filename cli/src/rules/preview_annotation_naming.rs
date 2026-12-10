use super::{Check, Hit, Rule};
use crate::kotlin::{annotation_classes, text};
use tree_sitter::Node;

pub const RULE: Rule = Rule {
    id: "preview-annotation-naming",
    suppress_name: "PreviewAnnotationNaming",
    ktlint_id: "compose:preview-annotation-naming",
    summary: "A multipreview annotation (an annotation class that carries `@Preview`s) has `Preview` in its name, so `@ThemePreviews` on a function is recognisable as a preview.",
    bad: "@Preview(name = \"light\")\n@Preview(name = \"dark\", uiMode = UI_MODE_NIGHT_YES)\nannotation class Themes",
    good: "@Preview(name = \"light\")\n@Preview(name = \"dark\", uiMode = UI_MODE_NIGHT_YES)\nannotation class ThemePreviews",
    check: Check::File(check),
};

fn check<'t>(root: Node<'t>, source: &str) -> Vec<(Node<'t>, Hit)> {
    annotation_classes(root, source)
        .into_iter()
        .filter(|class| class.annotations.iter().any(|a| a == "Preview"))
        .filter_map(|class| {
            let name = text(class.name, source);
            (!name.contains("Preview")).then(|| {
                (
                    class.declaration,
                    Hit::at(
                        class.name,
                        format!("Multipreview annotation `{name}` does not say it is a preview."),
                        format!("Rename it to `{name}Previews` (or `Previews{name}`)."),
                    ),
                )
            })
        })
        .collect()
}
