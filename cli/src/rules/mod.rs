mod composable_annotation_naming;
mod composable_naming;
mod compositionlocal_naming;
mod content_emitter_returning_values;
mod content_slot_reused;
mod content_trailing_lambda;
mod defaults_visibility;
mod lambda_param_event_trailing;
mod lambda_param_in_effect;
mod modifier_clickable_order;
mod modifier_composed;
mod modifier_missing;
mod modifier_naming;
mod modifier_not_used_at_root;
mod modifier_reused;
mod modifier_without_default;
mod multiple_emitters;
mod mutable_params;
mod mutable_state_autoboxing;
mod mutable_state_param;
mod param_order;
mod parameter_naming;
mod preview_annotation_naming;
mod preview_public;
mod remember_content_missing;
mod remember_missing;
mod state_param;
mod viewmodel_forwarding;
mod viewmodel_injection;

use crate::kotlin::{
    Execution, Function, argument_values, callee_name, chain_root, execution, is_statement,
    looks_like_composable_call, text,
};
use tree_sitter::Node;

/// One Compose guideline, written for an agent: what's wrong, plus a
/// before/after it can pattern-match against.
pub struct Rule {
    /// Stable kebab-case id, e.g. `modifier-missing`.
    pub id: &'static str,
    /// Detekt-style name, accepted in `@Suppress(...)` like upstream compose-rules.
    pub suppress_name: &'static str,
    /// Upstream ktlint id, also accepted in `@Suppress(...)`.
    pub ktlint_id: &'static str,
    pub summary: &'static str,
    pub bad: &'static str,
    pub good: &'static str,
    pub check: Check,
}

pub enum Check {
    /// Runs once per `@Composable` function.
    Composable(fn(&Function, &str) -> Vec<Hit>),
    /// Runs once per file, for rules about other declarations. Each hit comes
    /// with the declaration it belongs to, which scopes it and its `@Suppress`.
    File(for<'t> fn(Node<'t>, &str) -> Vec<(Node<'t>, Hit)>),
}

/// A violation as a rule sees it; `crate::check_source` adds file and rule context.
pub struct Hit {
    pub line: usize,
    pub column: usize,
    pub message: String,
    pub fix: String,
}

impl Hit {
    pub fn at(node: tree_sitter::Node, message: String, fix: String) -> Self {
        let p = node.start_position();
        Hit {
            line: p.row + 1,
            column: p.column + 1,
            message,
            fix,
        }
    }
}

pub const ALL: &[Rule] = &[
    composable_annotation_naming::RULE,
    composable_naming::RULE,
    compositionlocal_naming::RULE,
    content_emitter_returning_values::RULE,
    content_slot_reused::RULE,
    content_trailing_lambda::RULE,
    defaults_visibility::RULE,
    lambda_param_event_trailing::RULE,
    lambda_param_in_effect::RULE,
    modifier_clickable_order::RULE,
    modifier_composed::RULE,
    modifier_missing::RULE,
    modifier_naming::RULE,
    modifier_not_used_at_root::RULE,
    modifier_reused::RULE,
    modifier_without_default::RULE,
    multiple_emitters::RULE,
    mutable_params::RULE,
    mutable_state_autoboxing::RULE,
    mutable_state_param::RULE,
    param_order::RULE,
    parameter_naming::RULE,
    preview_annotation_naming::RULE,
    preview_public::RULE,
    remember_content_missing::RULE,
    remember_missing::RULE,
    state_param::RULE,
    viewmodel_forwarding::RULE,
    viewmodel_injection::RULE,
];

pub fn find(id: &str) -> Option<&'static Rule> {
    ALL.iter().find(|r| r.id == id)
}

impl Rule {
    pub fn is_suppressed_by(&self, names: &[String]) -> bool {
        names
            .iter()
            .any(|n| n == self.suppress_name || n == self.ktlint_id)
    }
}

/// Composables that run code or pass values down without laying anything out.
const NON_EMITTING: &[&str] = &[
    "BackHandler",
    "PredictiveBackHandler",
    "ReportDrawn",
    "ReportDrawnWhen",
    "ReportDrawnAfter",
];

/// A composable that lays out UI, judged by Compose naming: PascalCase, and not
/// an effect (`LaunchedEffect`), theme (`MaterialTheme`) or provider.
pub(crate) fn emits_layout(name: &str) -> bool {
    looks_like_composable_call(name)
        && !["Effect", "Theme", "Provider"]
            .iter()
            .any(|suffix| name.ends_with(suffix))
        && !NON_EMITTING.contains(&name)
}

/// Composables that open their own window, so they add nothing to the layout
/// of the composable that calls them.
pub(crate) fn is_overlay(name: &str) -> bool {
    ["Dialog", "Popup", "BottomSheet", "DropdownMenu"]
        .iter()
        .any(|suffix| name.ends_with(suffix))
}

/// Composable calls handed the parameter `name`, directly or as the root of a
/// chain (`name.padding(4.dp)`), each paired with that argument.
pub(crate) fn modifier_uses<'t>(
    f: &Function<'t>,
    name: &str,
    source: &str,
) -> Vec<(Node<'t>, Node<'t>)> {
    f.calls()
        .into_iter()
        .filter(|call| callee_name(*call, source).is_some_and(looks_like_composable_call))
        .filter_map(|call| {
            argument_values(call)
                .into_iter()
                .find(|a| chain_root(*a).is_some_and(|root| text(root, source) == name))
                .map(|argument| (call, argument))
        })
        .collect()
}

/// The composable lays out UI of its own during composition.
pub(crate) fn emits_ui(f: &Function, source: &str) -> bool {
    f.returns_unit()
        && f.calls().into_iter().any(|call| {
            is_statement(call)
                && callee_name(call, source).is_some_and(emits_layout)
                && execution(call, f.node, source) == Execution::Composition
        })
}

/// Shortens a source snippet for a one-line message.
pub(crate) fn snippet(source: &str) -> String {
    let flat = source.split_whitespace().collect::<Vec<_>>().join(" ");
    if flat.chars().count() <= 48 {
        flat
    } else {
        format!("{}...", flat.chars().take(45).collect::<String>())
    }
}
