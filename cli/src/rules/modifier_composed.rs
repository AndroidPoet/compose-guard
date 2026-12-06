use super::{Check, Hit, Rule};
use crate::kotlin::{callee_name, functions};
use tree_sitter::Node;

pub const RULE: Rule = Rule {
    id: "modifier-composed",
    suppress_name: "ModifierComposed",
    ktlint_id: "compose:modifier-composed-check",
    summary: "Do not build custom modifiers with `composed { }`: it is slow and no longer recommended. Implement a `Modifier.Node` instead.",
    bad: "fun Modifier.pressScale(): Modifier = composed {\n    val scale by animateFloatAsState(1f)\n    graphicsLayer { scaleX = scale; scaleY = scale }\n}",
    good: "fun Modifier.pressScale(): Modifier = this then PressScaleElement\n\nprivate data object PressScaleElement : ModifierNodeElement<PressScaleNode>() {\n    override fun create() = PressScaleNode()\n    override fun update(node: PressScaleNode) = Unit\n}",
    check: Check::File(check),
};

fn check<'t>(root: Node<'t>, source: &str) -> Vec<(Node<'t>, Hit)> {
    functions(root, source)
        .into_iter()
        .filter(|f| {
            f.receiver
                .as_deref()
                .is_some_and(|r| r.rsplit('.').next() == Some("Modifier"))
        })
        .flat_map(|f| {
            f.calls()
                .into_iter()
                .filter(|c| callee_name(*c, source) == Some("composed"))
                .map(|c| {
                    (
                        f.node,
                        Hit::at(
                            c,
                            format!(
                                "`Modifier.{}` is built with `composed {{ }}`, which is no longer recommended because of its performance cost.",
                                f.name
                            ),
                            "Implement it as a `Modifier.Node`: a `ModifierNodeElement` that creates and updates the node, returned with `this then MyElement(..)`.".to_string(),
                        ),
                    )
                })
                .collect::<Vec<_>>()
        })
        .collect()
}
