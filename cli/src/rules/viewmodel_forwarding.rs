use super::{Check, Hit, Rule};
use crate::kotlin::{
    Function, LambdaSite, Param, argument_values, callee_name, child_of_kind, descendants,
    enclosing_lambda, lambda_site, looks_like_composable_call, text,
};
use tree_sitter::Node;

pub const RULE: Rule = Rule {
    id: "viewmodel-forwarding",
    suppress_name: "ViewModelForwarding",
    ktlint_id: "compose:vm-forwarding-check",
    summary: "Only the screen-level composable should touch a ViewModel (or Presenter). Pass children plain state \
              and event lambdas instead, so they stay previewable, testable and reusable.",
    bad: "@Composable\nfun ProfileScreen(vm: ProfileViewModel) {\n    ProfileHeader(vm)\n}",
    good: "@Composable\nfun ProfileScreen(vm: ProfileViewModel) {\n    val state by vm.state.collectAsStateWithLifecycle()\n    ProfileHeader(name = state.name, onEdit = vm::edit)\n}",
    check: Check::Composable(check),
};

/// State holders only screen-level composables should touch (upstream defaults).
const STATE_HOLDER_SUFFIXES: &[&str] = &["ViewModel", "Presenter"];

fn check(f: &Function, source: &str) -> Vec<Hit> {
    let holders: Vec<&Param> = f
        .params
        .iter()
        .filter(|p| {
            STATE_HOLDER_SUFFIXES
                .iter()
                .any(|s| p.simple_type().ends_with(s))
        })
        .collect();
    if holders.is_empty() {
        return Vec::new();
    }
    let mut hits = Vec::new();
    for call in f.calls() {
        // Effects take state holders as restart keys (`LaunchedEffect(vm)`), which is fine.
        let Some(callee) = callee_name(call, source)
            .filter(|n| looks_like_composable_call(n) && !n.ends_with("Effect"))
        else {
            continue;
        };
        for arg in argument_values(call) {
            let Some(holder) = forwarded_holder(arg, f, &holders, source) else {
                continue;
            };
            hits.push(Hit::at(
                arg,
                format!(
                    "`{}` forwards `{}` ({}) to `{callee}`, coupling `{callee}` to it.",
                    f.name, holder.name, holder.type_text
                ),
                format!(
                    "Pass `{callee}` only what it needs: state values (e.g. `{0}.state` collected here) and event lambdas (e.g. `onClick = {0}::onClick`).",
                    holder.name
                ),
            ));
        }
    }
    hits
}

/// The holder `arg` refers to: by name (`Child(vm)`), or through a scope
/// function in the nearest lambda (`vm.let { Child(it) }`, `with(vm) { Child(this) }`).
fn forwarded_holder<'p, 't>(
    arg: Node,
    f: &Function,
    holders: &[&'p Param<'t>],
    source: &str,
) -> Option<&'p Param<'t>> {
    let by_name = |name: &str| holders.iter().copied().find(|h| h.name == name);
    if arg.kind() == "identifier"
        && !is_shadowed(arg, f, source)
        && let Some(holder) = by_name(text(arg, source))
    {
        return Some(holder);
    }
    let lambda = enclosing_lambda(arg, f.node)?;
    let LambdaSite::Trailing(scope_call) = lambda_site(lambda, source) else {
        return None;
    };
    let scope = callee_name(scope_call, source)?;
    let receiver = match scope {
        "let" | "also" | "run" | "apply" => scope_call
            .named_child(0)
            .filter(|n| n.kind() == "navigation_expression")
            .and_then(|n| n.named_child(0))?,
        "with" => *argument_values(scope_call).first()?,
        _ => return None,
    };
    let binds_arg = match scope {
        "let" | "also" => {
            let parameter = child_of_kind(lambda, "lambda_parameters")
                .and_then(|p| p.named_child(0))
                .and_then(|v| child_of_kind(v, "identifier"))
                .map_or("it", |i| text(i, source));
            arg.kind() == "identifier" && text(arg, source) == parameter
        }
        _ => arg.kind() == "this_expression",
    };
    binds_arg.then(|| by_name(text(receiver, source))).flatten()
}

/// A lambda parameter with the same name hides the holder:
/// `items.forEach { vm -> Text(vm) }` passes a list element, not the ViewModel.
fn is_shadowed(arg: Node, f: &Function, source: &str) -> bool {
    let name = text(arg, source);
    let mut from = arg;
    while let Some(lambda) = enclosing_lambda(from, f.node) {
        let declares = child_of_kind(lambda, "lambda_parameters").is_some_and(|params| {
            descendants(params)
                .iter()
                .any(|n| n.kind() == "identifier" && text(*n, source) == name)
        });
        if declares {
            return true;
        }
        from = lambda;
    }
    false
}
