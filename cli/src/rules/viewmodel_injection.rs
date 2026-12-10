use super::{Check, Hit, Rule};
use crate::kotlin::{
    Execution, Function, callee_name, child_of_kind, children, descendants, execution, text,
};
use tree_sitter::Node;

pub const RULE: Rule = Rule {
    id: "viewmodel-injection",
    suppress_name: "ViewModelInjection",
    ktlint_id: "compose:vm-injection-check",
    summary: "Do not acquire a ViewModel inside the body: declare it as a parameter with a default value, so the dependency is visible in the signature and tests and previews can pass their own.",
    bad: "@Composable\nfun ProfileScreen() {\n    val viewModel = hiltViewModel<ProfileViewModel>()\n    ProfileContent(viewModel.state)\n}",
    good: "@Composable\nfun ProfileScreen(viewModel: ProfileViewModel = hiltViewModel()) {\n    ProfileContent(viewModel.state)\n}",
    check: Check::Composable(check),
};

const FACTORIES: &[&str] = &[
    "viewModel",
    "hiltViewModel",
    "koinViewModel",
    "koinNavViewModel",
    "mavericksViewModel",
    "tangleViewModel",
    "weaverViewModel",
    "injectedViewModel",
];

fn check(f: &Function, source: &str) -> Vec<Hit> {
    let Some(body) = f.body.filter(|_| !f.has_fixed_signature()) else {
        return Vec::new();
    };
    descendants(body)
        .into_iter()
        .filter(|n| n.kind() == "property_declaration")
        .filter_map(|property| {
            let call = children(property).find(|c| c.kind() == "call_expression")?;
            let factory = callee_name(call, source).filter(|n| FACTORIES.contains(n))?;
            if execution(call, f.node, source) != Execution::Composition {
                return None;
            }
            let declaration = child_of_kind(property, "variable_declaration")?;
            let name = text(child_of_kind(declaration, "identifier")?, source);
            let view_model = declared_type(declaration, call, source).unwrap_or("MyViewModel");
            Some(Hit::at(
                call,
                format!(
                    "`{name}` is acquired inside `{}`, so the dependency is hidden from callers, tests and previews.",
                    f.name
                ),
                format!(
                    "Move it into the signature as a defaulted parameter: `{name}: {view_model} = {factory}()`."
                ),
            ))
        })
        .collect()
}

/// `val vm: ProfileViewModel = viewModel()` or `val vm = viewModel<ProfileViewModel>()`.
fn declared_type<'s>(declaration: Node, call: Node, source: &'s str) -> Option<&'s str> {
    child_of_kind(declaration, "user_type")
        .or_else(|| {
            descendants(call)
                .into_iter()
                .find(|n| n.kind() == "type_arguments")
                .and_then(|arguments| {
                    descendants(arguments)
                        .into_iter()
                        .find(|n| n.kind() == "user_type")
                })
        })
        .map(|t| text(t, source))
}
