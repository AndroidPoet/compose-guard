use super::emits_layout;
use super::{Check, Hit, Rule};
use crate::kotlin::{
    Execution, Function, LambdaSite, callee_name, children, enclosing_lambda, execution,
    is_statement, lambda_site,
};
use tree_sitter::Node;

pub const RULE: Rule = Rule {
    id: "content-emitter-returning-values",
    suppress_name: "ContentEmitterReturningValues",
    ktlint_id: "compose:content-emitter-returning-values-check",
    summary: "A composable either emits UI or returns a value, never both. A caller cannot tell from a value-returning function that it also adds a node to the layout.",
    bad: "@Composable\nfun Header(title: String): Dp {\n    Text(title)\n    return 56.dp\n}",
    good: "@Composable\nfun Header(title: String, modifier: Modifier = Modifier) {\n    Text(title, modifier.height(HeaderHeight))\n}\n\nval HeaderHeight = 56.dp",
    check: Check::Composable(check),
};

fn check(f: &Function, source: &str) -> Vec<Hit> {
    let Some(returned) = f
        .return_type
        .as_deref()
        .filter(|declared| *declared != "Unit" && !f.has_fixed_signature())
    else {
        return Vec::new();
    };
    let Some(emitted) = f
        .calls()
        .into_iter()
        .filter(|c| is_statement(*c) && !is_value(*c))
        .filter(|c| execution(*c, f.node, source) == Execution::Composition)
        .filter(|c| !inside_stored_content(*c, f, source))
        .find_map(|c| callee_name(c, source).filter(|n| emits_layout(n)))
    else {
        return Vec::new();
    };
    vec![Hit::at(
        f.name_node(),
        format!(
            "`{}` returns `{returned}` and also emits UI (`{emitted}`).",
            f.name
        ),
        "Split it in two: a composable that emits the UI and returns nothing, and a plain value (a parameter, a constant or a `remember..` function) for what callers need back.".to_string(),
    )]
}

/// The call is what an `if`/`when` evaluates to, and that result is used:
/// `return if (locked) DrawerState(Closed) else state` constructs a value.
fn is_value(call: Node) -> bool {
    let mut node = call;
    while let Some(parent) = node.parent() {
        match parent.kind() {
            "if_expression" | "when_expression" | "when_entry" => {}
            // Only the last expression of a block is the block's value.
            "block" | "statements" | "control_structure_body" => {
                let last = children(parent)
                    .filter(|c| !c.kind().ends_with("comment"))
                    .last();
                if last.is_none_or(|l| l.id() != node.id()) {
                    return false;
                }
            }
            "function_body" => return node.kind() != "block",
            "lambda_literal" => return false,
            _ => return true,
        }
        node = parent;
    }
    false
}

/// The call sits in a content lambda handed to something that is kept as a
/// value (`val tab = TabContent(..) { Section() }`), so this function does not
/// emit it.
fn inside_stored_content(call: Node, f: &Function, source: &str) -> bool {
    let mut from = call;
    while let Some(lambda) = enclosing_lambda(from, f.node) {
        if let LambdaSite::Trailing(owner) | LambdaSite::Argument { call: owner, .. } =
            lambda_site(lambda, source)
            && callee_name(owner, source).is_some_and(emits_layout)
            && !is_statement(owner)
        {
            return true;
        }
        from = lambda;
    }
    false
}
