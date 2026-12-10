use super::{Check, Hit, Rule};
use crate::kotlin::{annotation_classes, text};
use tree_sitter::Node;

pub const RULE: Rule = Rule {
    id: "composable-annotation-naming",
    suppress_name: "ComposableAnnotationNaming",
    ktlint_id: "compose:composable-annotation-naming",
    summary: "An annotation marked with `@ComposableTargetMarker` ends in `Composable` (`@MosaicComposable`), like the applier-specific annotations in Compose itself.",
    bad: "@ComposableTargetMarker\nannotation class Mosaic",
    good: "@ComposableTargetMarker\nannotation class MosaicComposable",
    check: Check::File(check),
};

fn check<'t>(root: Node<'t>, source: &str) -> Vec<(Node<'t>, Hit)> {
    annotation_classes(root, source)
        .into_iter()
        .filter(|class| {
            class
                .annotations
                .iter()
                .any(|a| a == "ComposableTargetMarker")
        })
        .filter_map(|class| {
            let name = text(class.name, source);
            (!name.ends_with("Composable")).then(|| {
                (
                    class.declaration,
                    Hit::at(
                        class.name,
                        format!(
                            "Composable target annotation `{name}` does not end in `Composable`."
                        ),
                        format!("Rename it to `{name}Composable`."),
                    ),
                )
            })
        })
        .collect()
}
