---
name: compose-guidelines
description: Use when writing or reviewing Jetpack Compose / Compose Multiplatform UI code (@Composable functions). Gives the Compose guidelines ComposeGuard enforces and the `composeguard` commands to check code before finishing.
---

# Compose guidelines

ComposeGuard checks every `.kt` file you edit. Write code that passes the first time. Each rule below is a `composeguard` rule id; run `composeguard explain <id>` for the reasoning and an avoid/prefer example.

## Signature

Order parameters like this, and the signature rules pass together:

```kotlin
@Composable
fun Avatar(
    imageUrl: String,                 // required parameters
    onClick: () -> Unit,              // required event lambdas, before modifier
    modifier: Modifier = Modifier,    // first optional parameter
    enabled: Boolean = true,          // other optional parameters
    content: @Composable () -> Unit,  // content slot last
)
```

- **param-order**: required parameters, then `modifier`, then other optional ones, then an optional trailing lambda.
- **modifier-missing**: a public composable that emits UI takes `modifier: Modifier = Modifier`.
- **modifier-without-default**: a `Modifier` parameter defaults to `Modifier`.
- **modifier-naming**: it is named `modifier`; extra ones end in `Modifier` (`headerModifier`).
- **content-trailing-lambda**: the `content` slot is the last parameter.
- **lambda-param-event-trailing**: an event lambda (`onClick`) is never the last parameter of a UI composable.
- **parameter-naming**: event lambdas are present tense: `onClick`, `onValueChange`, not `onClicked`.
- **mutable-state-param**, **state-param**: take the value (and an `onXChange` lambda), never `MutableState<T>` or `State<T>`.
- **mutable-params**: no `MutableList`, `ArrayList`, `HashMap` and the like as parameters.
- **composable-naming**: a composable returning `Unit` is PascalCase; one returning a value is camelCase.

## State and effects

- **remember-missing**: never create state bare in a composable. Use `remember { mutableStateOf(..) }`, or `rememberSaveable` for state that must survive configuration changes.
- **mutable-state-autoboxing**: use `mutableIntStateOf`, `mutableLongStateOf`, `mutableFloatStateOf`, `mutableDoubleStateOf` for numbers.
- **viewmodel-forwarding**: only the screen-level composable touches the ViewModel. Pass children plain state and event lambdas (`onClick = vm::onClick`).
- **viewmodel-injection**: a ViewModel is a defaulted parameter (`viewModel: MyViewModel = viewModel()`), not a `val` in the body.
- **lambda-param-in-effect**: a lambda parameter used in `LaunchedEffect` / `DisposableEffect` / `produceState` is either a key of the effect or read through `rememberUpdatedState`.

## Emitting UI

- **multiple-emitters**: emit one root layout node. Wrap siblings in a `Column`, `Row` or `Box`.
- **content-emitter-returning-values**: a composable emits UI or returns a value, never both.
- **content-slot-reused**: do not invoke one content slot in two places. Wrap it in `remember { movableContentOf { content() } }` first.
- **remember-content-missing**: `movableContentOf` always sits inside `remember`.

## Modifiers

- **modifier-not-used-at-root**: apply `modifier` to the outermost layout.
- **modifier-reused**: apply `modifier` to exactly one node. Children start from a fresh `Modifier`.
- **modifier-clickable-order**: `.clip(..)` comes before `.clickable(..)`.
- **modifier-composed**: write custom modifiers as a `Modifier.Node`, not with `composed { }`.

## Other declarations

- **preview-public**: `@Preview` composables are `private`.
- **compositionlocal-naming**: a `CompositionLocal` is named `LocalSomething`.
- **defaults-visibility**: `XDefaults` is as visible as the composable `X`.
- **preview-annotation-naming**: a multipreview annotation class has `Preview` in its name.
- **composable-annotation-naming**: a `@ComposableTargetMarker` annotation ends in `Composable`.

## Commands

- `composeguard check <path>...`: lint files or directories (exit 1 when violations are found). Run it on the files you changed before you say the work is done.
- `composeguard check --format json <path>`: machine-readable findings.
- `composeguard explain`: list every rule. `composeguard explain <rule-id>`: one rule with an avoid/prefer example.

## When a finding is reported

Apply the fix it gives. Only add `@Suppress("<RuleName>")` when the exception is deliberate, and say why in a comment. Do not fix pre-existing violations in code you were not asked to touch.
