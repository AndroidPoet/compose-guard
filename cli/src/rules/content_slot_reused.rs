use super::{Check, Hit, Rule};
use crate::kotlin::{Execution, Function, children, execution, text};
use tree_sitter::Node;

pub const RULE: Rule = Rule {
    id: "content-slot-reused",
    suppress_name: "ContentSlotReused",
    ktlint_id: "compose:content-slot-reused",
    summary: "Do not invoke the same content slot in more than one place. When the branch that runs changes, the slot's content is disposed and created again, and everything it remembered is lost.",
    bad: "@Composable\nfun Pane(wide: Boolean, content: @Composable () -> Unit) {\n    if (wide) {\n        Row { content() }\n    } else {\n        Column { content() }\n    }\n}",
    good: "@Composable\nfun Pane(wide: Boolean, content: @Composable () -> Unit) {\n    val movableContent = remember { movableContentOf { content() } }\n    if (wide) {\n        Row { movableContent() }\n    } else {\n        Column { movableContent() }\n    }\n}",
    check: Check::Composable(check),
};

fn check(f: &Function, source: &str) -> Vec<Hit> {
    f.params
        .iter()
        // `val content = remember { movableContentOf { content() } }` shadows the slot.
        .filter(|p| p.is_composable_slot && !f.declares_local(&p.name, source))
        .flat_map(|slot| {
            f.calls()
                .into_iter()
                .filter(|c| invokes(*c, &slot.name, source))
                .filter(|c| execution(*c, f.node, source) == Execution::Composition)
                .skip(1)
                .map(|c| {
                    Hit::at(
                        c,
                        format!(
                            "Slot `{0}` is invoked a second time here. When the other invocation takes over, the content of `{0}` is recreated and loses its state.",
                            slot.name
                        ),
                        format!(
                            "Make it movable once, then invoke that everywhere: `val movableContent = remember {{ movableContentOf {{ {}() }} }}`.",
                            slot.name
                        ),
                    )
                })
                .collect::<Vec<_>>()
        })
        .collect()
}

/// `content()`, `content.invoke()` or `content?.invoke()`.
fn invokes(call: Node, slot: &str, source: &str) -> bool {
    let Some(callee) = call.named_child(0) else {
        return false;
    };
    match callee.kind() {
        "identifier" => text(callee, source) == slot,
        "navigation_expression" => {
            let parts: Vec<&str> = children(callee).map(|n| text(n, source)).collect();
            parts == [slot, "invoke"]
        }
        _ => false,
    }
}
