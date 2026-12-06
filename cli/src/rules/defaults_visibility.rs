use super::{Check, Hit, Rule};
use crate::kotlin::{all, child_of_kind, functions, modifiers_of, text, visibility_rank};
use tree_sitter::Node;

pub const RULE: Rule = Rule {
    id: "defaults-visibility",
    suppress_name: "DefaultsVisibility",
    ktlint_id: "compose:defaults-visibility",
    summary: "A component's `Defaults` object has the same visibility as the component. Otherwise callers of `Tag` cannot read or build on `TagDefaults` and end up copying its values.",
    bad: "@Composable\nfun Tag(text: String, colors: TagColors = TagDefaults.colors()) { }\n\ninternal object TagDefaults {\n    fun colors() = TagColors()\n}",
    good: "@Composable\nfun Tag(text: String, colors: TagColors = TagDefaults.colors()) { }\n\nobject TagDefaults {\n    fun colors() = TagColors()\n}",
    check: Check::File(check),
};

fn check<'t>(root: Node<'t>, source: &str) -> Vec<(Node<'t>, Hit)> {
    let composables: Vec<_> = functions(root, source)
        .into_iter()
        .filter(|f| f.is_annotated("Composable"))
        .collect();
    all(root)
        .into_iter()
        .filter(|n| n.kind() == "object_declaration")
        .filter_map(|object| {
            let name = child_of_kind(object, "identifier")?;
            let component = text(name, source)
                .strip_suffix("Defaults")
                .filter(|c| !c.is_empty())?;
            let component_rank = composables
                .iter()
                .filter(|f| f.name == component)
                .map(|f| visibility_rank(&f.keywords))
                .max()?;
            let (_, keywords) = modifiers_of(object, source);
            (visibility_rank(&keywords) < component_rank).then(|| {
                (
                    object,
                    Hit::at(
                        name,
                        format!(
                            "`{component}Defaults` is less visible than `{component}`, so callers of `{component}` cannot use its defaults."
                        ),
                        format!("Give `{component}Defaults` the same visibility as `{component}`."),
                    ),
                )
            })
        })
        .collect()
}
