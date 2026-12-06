//! Events mirror real Claude Code `PostToolUse` payloads (captured 2026-11-13):
//! `tool_response.structuredPatch` holds unified-diff hunks against the new file.

use composeguard::hook::{Verdict, run};
use serde_json::{Value, json};

/// `Legacy` (lines 1-4) has a pre-existing violation and uses the same text the
/// agent writes into `Fresh` (lines 6-9), so text search cannot tell them apart.
const SOURCE: &str = "\
@Composable
fun Legacy() {
    Text(\"x\")
}

@Composable
fun Fresh() {
    Text(\"x\")
}
";

fn write_kotlin(name: &str, source: &str) -> String {
    let dir = std::env::temp_dir().join(format!("composeguard-hook-{}", std::process::id()));
    std::fs::create_dir_all(&dir).unwrap();
    let path = dir.join(name);
    std::fs::write(&path, source).unwrap();
    path.display().to_string()
}

fn event(tool: &str, path: &str, response: Value) -> String {
    json!({ "tool_name": tool, "tool_input": { "file_path": path }, "tool_response": response })
        .to_string()
}

fn hunk(new_start: usize, lines: &[&str]) -> Value {
    json!({ "newStart": new_start, "lines": lines })
}

fn feedback(verdict: Verdict) -> String {
    match verdict {
        Verdict::Block(text) => text,
        Verdict::Pass => panic!("expected the hook to block"),
    }
}

#[test]
fn test_hook_edit_reports_only_composable_the_patch_touched() {
    let path = write_kotlin("Edit.kt", SOURCE);
    let patch = hunk(
        7,
        &[
            " fun Fresh() {",
            "-    Label(\"x\")",
            "+    Text(\"x\")",
            " }",
        ],
    );

    let text = feedback(run(&event(
        "Edit",
        &path,
        json!({ "structuredPatch": [patch] }),
    )));

    assert!(text.contains("1 Compose guideline violation(s)"), "{text}");
    assert!(
        text.contains("`Fresh`") && !text.contains("`Legacy`"),
        "{text}"
    );
}

#[test]
fn test_hook_deletion_inside_composable_is_reported() {
    let source = "@Composable\nfun Card(\n    title: String,\n) {\n    Text(title)\n}\n";
    let path = write_kotlin("Delete.kt", source);
    let patch = hunk(
        2,
        &[
            " fun Card(",
            "     title: String,",
            "-    modifier: Modifier = Modifier,",
            " ) {",
        ],
    );

    let text = feedback(run(&event(
        "Edit",
        &path,
        json!({ "structuredPatch": [patch] }),
    )));

    assert!(text.contains("`Card`"), "{text}");
}

#[test]
fn test_hook_deleting_whole_function_between_legacy_ones_passes() {
    let path = write_kotlin("DeleteFn.kt", SOURCE);
    let patch = hunk(
        4,
        &[
            " }",
            "-",
            "-@Composable",
            "-fun Gone() { }",
            " ",
            " @Composable",
        ],
    );

    let verdict = run(&event("Edit", &path, json!({ "structuredPatch": [patch] })));

    assert!(matches!(verdict, Verdict::Pass));
}

#[test]
fn test_hook_edit_of_clean_code_passes() {
    let source =
        "@Composable\nfun Clean(modifier: Modifier = Modifier) {\n    Text(\"ok\", modifier)\n}\n";
    let path = write_kotlin("Clean.kt", source);
    let patch = hunk(3, &["+    Text(\"ok\", modifier)"]);

    let verdict = run(&event("Edit", &path, json!({ "structuredPatch": [patch] })));

    assert!(matches!(verdict, Verdict::Pass));
}

#[test]
fn test_hook_write_create_reports_whole_file() {
    let path = write_kotlin("Create.kt", SOURCE);

    let text = feedback(run(&event(
        "Write",
        &path,
        json!({ "type": "create", "structuredPatch": [] }),
    )));

    assert!(text.contains("2 Compose guideline violation(s)"), "{text}");
}

#[test]
fn test_hook_missing_patch_reports_whole_file() {
    let path = write_kotlin("NoPatch.kt", SOURCE);

    let text = feedback(run(&event("Edit", &path, json!({}))));

    assert!(text.contains("2 Compose guideline violation(s)"), "{text}");
}

#[test]
fn test_hook_non_kotlin_file_passes() {
    let verdict = run(&event(
        "Write",
        "/tmp/README.md",
        json!({ "type": "create" }),
    ));

    assert!(matches!(verdict, Verdict::Pass));
}

#[test]
fn test_hook_malformed_input_passes() {
    let verdict = run("not json");

    assert!(matches!(verdict, Verdict::Pass));
}

#[test]
fn test_hook_deleting_leading_suppress_exposes_violation() {
    let path = write_kotlin("Unsuppress.kt", "@Composable\nfun Card() { Text(\"x\") }\n");
    let patch = hunk(1, &["-@Suppress(\"ModifierMissing\")", " @Composable"]);

    let text = feedback(run(&event(
        "Edit",
        &path,
        json!({ "structuredPatch": [patch] }),
    )));

    assert!(text.contains("`Card`"), "{text}");
}
