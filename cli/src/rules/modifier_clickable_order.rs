use super::{Check, Hit, Rule};
use crate::kotlin::{Function, children, descendants, text};
use tree_sitter::Node;

pub const RULE: Rule = Rule {
    id: "modifier-clickable-order",
    suppress_name: "ModifierClickableOrder",
    ktlint_id: "compose:modifier-clickable-order",
    summary: "Modifier order matters: put `.clip(..)` before `.clickable(..)`. Clicking first makes the whole unclipped rectangle clickable, so the ripple spills outside the shape.",
    bad: "Box(\n    modifier\n        .clickable(onClick = onClick)\n        .clip(RoundedCornerShape(8.dp))\n)",
    good: "Box(\n    modifier\n        .clip(RoundedCornerShape(8.dp))\n        .clickable(onClick = onClick)\n)",
    check: Check::Composable(check),
};

const CLICKS: &[&str] = &[
    "clickable",
    "combinedClickable",
    "selectable",
    "toggleable",
    "triStateToggleable",
];

fn check(f: &Function, source: &str) -> Vec<Hit> {
    descendants(f.node)
        .into_iter()
        .filter(|n| n.kind() == "call_expression")
        .filter_map(|call| {
            let callee = call
                .named_child(0)
                .filter(|c| c.kind() == "navigation_expression")?;
            let clip = children(callee)
                .last()
                .filter(|member| text(*member, source) == "clip")?;
            let click = click_in_receiver(callee.named_child(0)?, source)?;
            Some(Hit::at(
                clip,
                format!(
                    "`.{click}` comes before `.clip`, so the touch area and its ripple ignore the clipped shape."
                ),
                format!("Move `.clip(..)` (and any `.background(..)`) before `.{click}`."),
            ))
        })
        .collect()
}

/// Walks left through `a.b().c()` looking for a click modifier applied earlier.
fn click_in_receiver<'s>(receiver: Node, source: &'s str) -> Option<&'s str> {
    let mut node = receiver;
    loop {
        if node.kind() == "navigation_expression"
            && let Some(member) = children(node).last().map(|m| text(m, source))
            && CLICKS.contains(&member)
        {
            return Some(member);
        }
        node = match node.kind() {
            "call_expression" | "navigation_expression" => node.named_child(0)?,
            _ => return None,
        };
    }
}
