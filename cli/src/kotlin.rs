//! Thin, syntax-only helpers over the tree-sitter Kotlin tree.
//!
//! Nothing here resolves types: every check works from names and shapes,
//! the same way the upstream compose-rules heuristics do.

use tree_sitter::{Node, Parser, Tree};

pub fn parse(source: &str) -> Tree {
    let mut parser = Parser::new();
    parser
        .set_language(&tree_sitter_kotlin_ng::LANGUAGE.into())
        .expect("bundled Kotlin grammar is ABI-compatible with tree-sitter");
    parser
        .parse(source, None)
        .expect("parse without timeout or cancellation")
}

pub fn text<'s>(node: Node, source: &'s str) -> &'s str {
    &source[node.byte_range()]
}

/// 1-based line, the way editors and agents count.
pub fn line(node: Node) -> usize {
    node.start_position().row + 1
}

pub fn children(node: Node) -> impl Iterator<Item = Node> {
    (0..node.named_child_count()).filter_map(move |i| node.named_child(i))
}

pub fn child_of_kind<'t>(node: Node<'t>, kind: &str) -> Option<Node<'t>> {
    children(node).find(|c| c.kind() == kind)
}

/// Every descendant, depth-first, without crossing into nested declarations
/// (local functions and classes are analysed on their own).
pub fn descendants(node: Node) -> Vec<Node> {
    let mut out = Vec::new();
    let mut stack: Vec<Node> = children(node).collect();
    stack.reverse();
    while let Some(n) = stack.pop() {
        if matches!(
            n.kind(),
            "function_declaration" | "class_declaration" | "object_declaration"
        ) {
            continue;
        }
        out.push(n);
        let mut kids: Vec<Node> = children(n).collect();
        kids.reverse();
        stack.extend(kids);
    }
    out
}

/// A `fun` declaration annotated `@Composable`.
pub struct Function<'t> {
    pub node: Node<'t>,
    pub name: String,
    pub annotations: Vec<String>,
    /// Non-annotation modifiers: `private`, `override`, `inline`, ...
    pub keywords: Vec<String>,
    pub params: Vec<Param<'t>>,
    /// Extension receiver: `ColumnScope` in `fun ColumnScope.Item()`.
    pub receiver: Option<String>,
    pub return_type: Option<String>,
    pub body: Option<Node<'t>>,
    /// Declared in an `interface` (a default implementation).
    pub in_interface: bool,
}

pub struct Param<'t> {
    pub node: Node<'t>,
    pub name: String,
    pub type_text: String,
    /// A content slot such as `content: @Composable () -> Unit`.
    pub is_composable_slot: bool,
    /// The default value expression, if the parameter is optional.
    pub default: Option<Node<'t>>,
}

impl Param<'_> {
    /// A function type: `() -> Unit`, `(() -> Unit)?`, `@Composable () -> Unit`.
    /// An arrow inside type arguments (`Map<String, () -> Unit>`) does not count.
    pub fn is_lambda(&self) -> bool {
        let mut depth = 0usize;
        let mut previous = ' ';
        for c in self.type_text.chars() {
            match c {
                '<' => depth += 1,
                '>' if previous == '-' && depth == 0 => return true,
                '>' if previous != '-' => depth = depth.saturating_sub(1),
                _ => {}
            }
            previous = c;
        }
        false
    }

    /// `androidx.compose.ui.Modifier?` -> `Modifier`, `ScreenViewModel<UiState>` -> `ScreenViewModel`.
    pub fn simple_type(&self) -> &str {
        let bare = self
            .type_text
            .split('<')
            .next()
            .unwrap_or_default()
            .trim_end_matches('?')
            .trim_matches(|c| c == '(' || c == ')');
        bare.rsplit('.').next().unwrap_or(bare)
    }
}

impl<'t> Function<'t> {
    pub fn is_annotated(&self, simple_name: &str) -> bool {
        self.annotations.iter().any(|a| a == simple_name)
    }

    pub fn has_keyword(&self, keyword: &str) -> bool {
        self.keywords.iter().any(|k| k == keyword)
    }

    /// Public by Kotlin's default, i.e. no `private`/`internal`/`protected`.
    pub fn is_public(&self) -> bool {
        !["private", "internal", "protected"]
            .iter()
            .any(|k| self.has_keyword(k))
    }

    /// The name, to anchor findings about the function as a whole.
    pub fn name_node(&self) -> Node<'t> {
        child_of_kind(self.node, "identifier").unwrap_or(self.node)
    }

    /// The signature is dictated elsewhere (a supertype or an `expect`), so
    /// rules about parameters and naming have nothing the author can change.
    pub fn has_fixed_signature(&self) -> bool {
        self.has_keyword("override") || self.has_keyword("actual")
    }

    /// Local `val`/`var` names declared in the body, which shadow parameters.
    pub fn declares_local(&self, name: &str, source: &str) -> bool {
        self.body.is_some_and(|b| {
            descendants(b).iter().any(|n| {
                n.kind() == "variable_declaration"
                    && child_of_kind(*n, "identifier").is_some_and(|i| text(i, source) == name)
            })
        })
    }

    /// Declared `Unit`, or undeclared on a block body. An undeclared expression
    /// body (`fun color() = Color(..)`) infers its type, so fall back to Compose
    /// naming: Unit composables are PascalCase, value-returning ones camelCase.
    pub fn returns_unit(&self) -> bool {
        match self.return_type.as_deref() {
            Some(declared) => declared == "Unit",
            None => {
                let block_body = self
                    .body
                    .and_then(|b| b.named_child(0))
                    .is_some_and(|b| b.kind() == "block");
                block_body || looks_like_composable_call(&self.name)
            }
        }
    }

    /// Calls made by this function, excluding nested declarations.
    pub fn calls(&self) -> Vec<Node<'t>> {
        self.body
            .map(|b| {
                descendants(b)
                    .into_iter()
                    .filter(|n| is_whole_call(*n))
                    .collect()
            })
            .unwrap_or_default()
    }

    /// Calls in the body and in parameter default values.
    pub fn calls_including_defaults(&self) -> Vec<Node<'t>> {
        descendants(self.node)
            .into_iter()
            .filter(|n| is_whole_call(*n))
            .collect()
    }
}

/// `Gate(x) { }` parses as a call wrapping the call `Gate(x)`; only the outer
/// node is the whole call (`callee_name` and `argument_values` see through it).
pub fn is_whole_call(node: Node) -> bool {
    node.kind() == "call_expression" && node.parent().is_none_or(|p| p.kind() != "call_expression")
}

pub fn composables<'t>(tree: &'t Tree, source: &str) -> Vec<Function<'t>> {
    functions(tree.root_node(), source)
        .into_iter()
        .filter(|f| f.is_annotated("Composable"))
        .collect()
}

/// Every `fun` declaration under `root`, composable or not, in source order.
pub fn functions<'t>(root: Node<'t>, source: &str) -> Vec<Function<'t>> {
    let mut out: Vec<Function> = all(root)
        .into_iter()
        .filter(|n| n.kind() == "function_declaration")
        .filter_map(|n| function(n, source))
        .collect();
    out.sort_by_key(|f| f.node.start_byte());
    out
}

/// Every node under `root`, crossing into nested declarations (unlike `descendants`).
pub fn all(root: Node) -> Vec<Node> {
    let mut out = Vec::new();
    let mut stack = vec![root];
    while let Some(n) = stack.pop() {
        out.push(n);
        stack.extend(children(n));
    }
    out
}

fn function<'t>(node: Node<'t>, source: &str) -> Option<Function<'t>> {
    let name = text(child_of_kind(node, "identifier")?, source).to_string();
    let (annotations, keywords) = match child_of_kind(node, "modifiers") {
        Some(m) => split_modifiers(m, source),
        None => (Vec::new(), Vec::new()),
    };
    let params = child_of_kind(node, "function_value_parameters")
        .map(|p| params(p, source))
        .unwrap_or_default();
    let receiver = children(node)
        .take_while(|c| c.kind() != "identifier")
        .find(|c| is_type(c.kind()))
        .map(|t| text(t, source).to_string());
    let return_type = children(node)
        .skip_while(|c| c.kind() != "function_value_parameters")
        .skip(1)
        .find(|c| is_type(c.kind()))
        .map(|t| text(t, source).to_string());
    let body = child_of_kind(node, "function_body");
    let in_interface = node
        .parent()
        .filter(|p| p.kind() == "class_body")
        .and_then(|b| b.parent())
        .is_some_and(|class| {
            (0..class.child_count())
                .any(|i| class.child(i).is_some_and(|c| c.kind() == "interface"))
        });
    Some(Function {
        node,
        name,
        annotations,
        keywords,
        params,
        receiver,
        return_type,
        body,
        in_interface,
    })
}

/// A default value is not nested in its `parameter` node: it follows it as a sibling.
fn params<'t>(list: Node<'t>, source: &str) -> Vec<Param<'t>> {
    let mut out: Vec<Param> = Vec::new();
    for child in children(list) {
        match child.kind() {
            "parameter" => out.extend(param(child, source)),
            "parameter_modifiers" | "line_comment" | "block_comment" => {}
            _ => {
                if let Some(last) = out.last_mut() {
                    last.default = Some(child);
                }
            }
        }
    }
    out
}

fn param<'t>(node: Node<'t>, source: &str) -> Option<Param<'t>> {
    let name = text(child_of_kind(node, "identifier")?, source).to_string();
    let type_text = children(node)
        .find(|c| is_type(c.kind()))
        .map(|t| text(t, source))
        .unwrap_or("");
    let whole = text(node, source);
    Some(Param {
        node,
        name,
        type_text: type_text.to_string(),
        is_composable_slot: whole.contains("@Composable") && whole.contains("->"),
        default: None,
    })
}

fn is_type(kind: &str) -> bool {
    matches!(
        kind,
        "user_type" | "nullable_type" | "function_type" | "parenthesized_type"
    )
}

/// Simple name of an annotation: `@androidx.compose.runtime.Composable` -> `Composable`,
/// `@Suppress("X")` -> `Suppress`.
pub fn annotation_name(annotation: Node, source: &str) -> String {
    let user_type = child_of_kind(annotation, "user_type").or_else(|| {
        child_of_kind(annotation, "constructor_invocation")
            .and_then(|c| child_of_kind(c, "user_type"))
    });
    user_type
        .and_then(|t| children(t).filter(|c| c.kind() == "identifier").last())
        .map(|i| text(i, source).to_string())
        .unwrap_or_default()
}

/// Splits a `modifiers` node into annotation names and keywords.
fn split_modifiers(modifiers: Node, source: &str) -> (Vec<String>, Vec<String>) {
    let (annotations, keywords): (Vec<Node>, Vec<Node>) =
        children(modifiers).partition(|m| m.kind() == "annotation");
    (
        annotations
            .into_iter()
            .map(|a| annotation_name(a, source))
            .collect(),
        keywords
            .into_iter()
            .map(|k| text(k, source).to_string())
            .collect(),
    )
}

/// Names listed in `@Suppress("A", "B")` on this declaration or any declaration
/// enclosing it, the way Kotlin scopes suppression.
pub fn suppressed(declaration: Node, source: &str) -> Vec<String> {
    let is_suppress =
        |a: &Node| a.kind() == "annotation" && annotation_name(*a, source) == "Suppress";
    let strings = |holder: Node| -> Vec<String> {
        descendants(holder)
            .into_iter()
            .filter(|n| n.kind() == "string_content")
            .map(|s| text(s, source).to_string())
            .collect()
    };
    let mut names = Vec::new();
    let mut current = Some(declaration);
    while let Some(node) = current {
        if let Some(modifiers) = child_of_kind(node, "modifiers") {
            names.extend(children(modifiers).filter(is_suppress).flat_map(strings));
        }
        // After a property (`val a = f()`), the grammar reads `@Suppress("X")` on
        // the next property as a separate expression, `@Suppress ("X")`.
        if let Some(detached) = node
            .prev_named_sibling()
            .filter(|s| s.kind() == "annotated_expression" && children(*s).any(|a| is_suppress(&a)))
        {
            names.extend(strings(detached));
        }
        current = node.parent();
    }
    names
}

/// Annotation names and keywords on any declaration (`class`, `object`, `val`).
pub fn modifiers_of(declaration: Node, source: &str) -> (Vec<String>, Vec<String>) {
    child_of_kind(declaration, "modifiers")
        .map(|m| split_modifiers(m, source))
        .unwrap_or_default()
}

/// 2 public, 1 internal or protected, 0 private.
pub fn visibility_rank(keywords: &[String]) -> u8 {
    if keywords.iter().any(|k| k == "private") {
        0
    } else if keywords.iter().any(|k| k == "internal" || k == "protected") {
        1
    } else {
        2
    }
}

/// An `annotation class` with the annotations placed on it.
pub struct AnnotationClass<'t> {
    pub declaration: Node<'t>,
    pub name: Node<'t>,
    pub annotations: Vec<String>,
}

pub fn annotation_classes<'t>(root: Node<'t>, source: &str) -> Vec<AnnotationClass<'t>> {
    let mut out: Vec<AnnotationClass> = all(root)
        .into_iter()
        .filter_map(|n| match n.kind() {
            "class_declaration" => {
                let (annotations, keywords) = modifiers_of(n, source);
                let name = child_of_kind(n, "identifier")?;
                keywords
                    .iter()
                    .any(|k| k == "annotation")
                    .then_some(AnnotationClass {
                        declaration: n,
                        name,
                        annotations,
                    })
            }
            "annotated_expression"
                if n.parent()
                    .is_none_or(|p| p.kind() != "annotated_expression") =>
            {
                misparsed_annotation_class(n, source)
            }
            _ => None,
        })
        .collect();
    out.sort_by_key(|class| class.declaration.start_byte());
    out
}

/// The grammar reads `@Preview annotation class X` (an annotation directly
/// before the soft keyword `annotation`) as nested annotated expressions around
/// the infix expression `annotation class X`. Any modifier in between
/// (`@Preview public annotation class X`) parses as a class.
fn misparsed_annotation_class<'t>(outer: Node<'t>, source: &str) -> Option<AnnotationClass<'t>> {
    let mut annotations = Vec::new();
    let mut current = outer;
    loop {
        annotations.extend(
            children(current)
                .filter(|c| c.kind() == "annotation")
                .map(|a| annotation_name(a, source)),
        );
        let inner = children(current).find(|c| c.kind() != "annotation")?;
        match inner.kind() {
            "annotated_expression" => current = inner,
            "infix_expression" => {
                let words: Vec<Node> = children(inner).collect();
                let [annotation, class, name] = words[..] else {
                    return None;
                };
                let spelled =
                    text(annotation, source) == "annotation" && text(class, source) == "class";
                return spelled.then_some(AnnotationClass {
                    declaration: outer,
                    name,
                    annotations,
                });
            }
            _ => return None,
        }
    }
}

/// The declaration a finding belongs to: the nearest enclosing function, or
/// else the nearest property, class or object.
pub fn enclosing_declaration(node: Node) -> Node {
    let mut fallback = None;
    let mut current = Some(node);
    while let Some(n) = current {
        match n.kind() {
            "function_declaration" => return n,
            "property_declaration" | "class_declaration" | "object_declaration" => {
                fallback.get_or_insert(n);
            }
            _ => {}
        }
        current = n.parent();
    }
    fallback.unwrap_or(node)
}

/// A call used as a statement emits UI; a call whose value is used
/// (`val color = Color(..)`, an argument) is just a constructor or factory.
pub fn is_statement(call: Node) -> bool {
    call.parent().is_some_and(|p| {
        matches!(
            p.kind(),
            "block"
                | "statements"
                | "lambda_literal"
                | "function_body"
                | "control_structure_body"
                | "when_entry"
                | "if_expression"
        )
    })
}

/// Leftmost name of a chain: `modifier.padding(4.dp).clip(shape)` -> `modifier`.
pub fn chain_root(expression: Node) -> Option<Node> {
    let mut node = expression;
    loop {
        match node.kind() {
            "identifier" => return Some(node),
            "call_expression" | "navigation_expression" => node = node.named_child(0)?,
            _ => return None,
        }
    }
}

/// The trailing lambda of a call: `Column(modifier) { .. }` -> `{ .. }`.
pub fn trailing_lambda(call: Node) -> Option<Node> {
    child_of_kind(call, "annotated_lambda").and_then(|a| child_of_kind(a, "lambda_literal"))
}

/// Simple callee name: `Text(..)` -> `Text`, `remember(k) { }` -> `remember`,
/// `foo.Bar()` -> `Bar`.
pub fn callee_name<'s>(call: Node, source: &'s str) -> Option<&'s str> {
    let callee = call.named_child(0)?;
    match callee.kind() {
        "identifier" => Some(text(callee, source)),
        "call_expression" => callee_name(callee, source),
        "navigation_expression" => children(callee)
            .last()
            .filter(|n| n.kind() == "identifier")
            .map(|n| text(n, source)),
        _ => None,
    }
}

/// Compose naming convention: Unit-returning composables are PascalCase.
pub fn looks_like_composable_call(name: &str) -> bool {
    name.starts_with(|c: char| c.is_ascii_uppercase())
}

/// Value expression of each argument (`viewModel = vm` -> `vm`).
pub fn argument_values(call: Node) -> Vec<Node> {
    let mut out = Vec::new();
    let mut current = Some(call);
    while let Some(c) = current {
        if let Some(args) = child_of_kind(c, "value_arguments") {
            out.extend(children(args).filter_map(|a| children(a).last()));
        }
        current = c.named_child(0).filter(|n| n.kind() == "call_expression");
    }
    out
}

/// When a piece of code inside a composable runs.
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum Execution {
    /// During composition: the body, composable content, inline scope functions.
    Composition,
    /// Once, inside a `remember { }` / `rememberSaveable { }` initializer.
    Remembered,
    /// Later, outside composition: callbacks, effects, stored or anonymous functions.
    Deferred,
}

/// Lowercase calls whose lambda runs immediately, i.e. during composition.
/// Name-based: `sequence.map { }` is lazy, but without types we assume the
/// common eager collection case.
const IMMEDIATE: &[&str] = &[
    "let",
    "run",
    "with",
    "apply",
    "also",
    "takeIf",
    "takeUnless",
    "repeat",
    "forEach",
    "forEachIndexed",
    "map",
    "mapIndexed",
    "mapNotNull",
    "flatMap",
    "filter",
    "filterNot",
    "associate",
    "associateBy",
    "associateWith",
    "groupBy",
    "sortedBy",
    "fold",
    "sumOf",
    "any",
    "all",
    "none",
    "count",
    "first",
    "firstOrNull",
    "find",
    "buildList",
    "buildMap",
    "buildSet",
    "buildString",
    "key",
    "item",
    "items",
    "itemsIndexed",
    "stickyHeader",
];

/// Walks out through the lambdas enclosing `node` up to `function`.
pub fn execution(node: Node, function: Node, source: &str) -> Execution {
    let mut from = node;
    while let Some(lambda) = enclosing_lambda(from, function) {
        if lambda.kind() == "anonymous_function" {
            return Execution::Deferred;
        }
        let (owner, argument_name, trailing) = match lambda_site(lambda, source) {
            LambdaSite::Trailing(call) => (call, None, true),
            LambdaSite::Argument { call, name } => (call, name, false),
            LambdaSite::Other => return Execution::Deferred,
        };
        let owner = callee_name(owner, source).unwrap_or_default();
        if owner == "remember" || owner == "rememberSaveable" {
            return Execution::Remembered;
        }
        let composes = !owner.ends_with("Effect")
            && match argument_name {
                // `topBar = { }` is a content slot; `onClick = { }` is a callback.
                Some(name) => !is_event_name(name),
                // `Column { }` / `items.forEach { }`; positionally only `run({ })`-style
                // scope functions, since `Button({ })` passes `onClick`.
                None => {
                    (trailing && looks_like_composable_call(owner)) || IMMEDIATE.contains(&owner)
                }
            };
        if !composes {
            return Execution::Deferred;
        }
        from = lambda;
    }
    Execution::Composition
}

/// `onClick`, `onValueChange`: callbacks by Compose naming convention.
pub fn is_event_name(name: &str) -> bool {
    name.strip_prefix("on")
        .is_some_and(|rest| rest.starts_with(|c: char| c.is_ascii_uppercase()))
}

/// Where a lambda literal is passed, which decides when its body runs.
pub enum LambdaSite<'t> {
    /// Trailing lambda of `call`: `Column { }`, `vm.let { }`.
    Trailing(Node<'t>),
    /// Inside the argument list, with its name if named: `Button(onClick = { })`.
    Argument {
        call: Node<'t>,
        name: Option<&'t str>,
    },
    /// Anything else, e.g. stored in a variable: `val f = { }`.
    Other,
}

pub fn lambda_site<'t>(lambda: Node<'t>, source: &'t str) -> LambdaSite<'t> {
    // `label@ { }`, `({ })` and annotated lambdas are passed like the bare lambda.
    let mut parent = lambda.parent();
    while let Some(p) = parent.filter(|p| {
        matches!(
            p.kind(),
            "labeled_expression" | "parenthesized_expression" | "annotated_expression"
        )
    }) {
        parent = p.parent();
    }
    let Some(parent) = parent else {
        return LambdaSite::Other;
    };
    match parent.kind() {
        "annotated_lambda" => match parent.parent() {
            Some(call) if call.kind() == "call_expression" => LambdaSite::Trailing(call),
            _ => LambdaSite::Other,
        },
        "value_argument" => match parent.parent().and_then(|args| args.parent()) {
            Some(call) if call.kind() == "call_expression" => {
                let name = (parent.named_child_count() > 1)
                    .then(|| parent.named_child(0))
                    .flatten()
                    .filter(|n| n.kind() == "identifier")
                    .map(|n| text(n, source));
                LambdaSite::Argument { call, name }
            }
            _ => LambdaSite::Other,
        },
        _ => LambdaSite::Other,
    }
}

/// Nearest enclosing lambda literal or anonymous function, stopping at `boundary`.
pub fn enclosing_lambda<'t>(node: Node<'t>, boundary: Node<'t>) -> Option<Node<'t>> {
    let mut current = node.parent();
    while let Some(n) = current.filter(|n| n.id() != boundary.id()) {
        if matches!(n.kind(), "lambda_literal" | "anonymous_function") {
            return Some(n);
        }
        current = n.parent();
    }
    None
}
