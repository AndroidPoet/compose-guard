//! Claude Code `PostToolUse` hook: after the agent edits a `.kt` file, report
//! violations in the composables it just touched, and block (exit 2) so the
//! agent fixes them before moving on.
//!
//! Only touched composables are reported. Pre-existing violations elsewhere in
//! the file are not the agent's task, and flagging them would push it into
//! unrequested rewrites of legacy code.
//!
//! "Touched" comes from the edit's own diff: Claude Code sends
//! `tool_response.structuredPatch` (unified-diff hunks against the new file)
//! for `Edit`, `MultiEdit` and `Write` updates. A `Write` that creates the file
//! (`type: "create"`), or an event without a patch, is treated as touching the
//! whole file.

use crate::{Finding, check_source};
use serde_json::Value;

pub enum Verdict {
    /// Nothing to say: not a Kotlin edit, or the touched code is clean.
    Pass,
    /// Feedback for the agent (stderr, exit code 2).
    Block(String),
}

pub fn run(event: &str) -> Verdict {
    let Ok(event) = serde_json::from_str::<Value>(event) else {
        return Verdict::Pass;
    };
    let Some(path) = event["tool_input"]["file_path"]
        .as_str()
        .filter(|p| p.ends_with(".kt"))
    else {
        return Verdict::Pass;
    };
    let Ok(source) = std::fs::read_to_string(path) else {
        return Verdict::Pass;
    };

    let findings = check_source(path, &source);
    let findings: Vec<Finding> = match changes(&event["tool_response"]) {
        None => findings,
        Some(changes) => findings
            .into_iter()
            .filter(|f| changes.iter().any(|c| touches(f.scope, *c)))
            .collect(),
    };
    if findings.is_empty() {
        return Verdict::Pass;
    }
    let file = std::path::Path::new(path)
        .file_name()
        .and_then(|n| n.to_str())
        .unwrap_or(path);
    Verdict::Block(format!(
        "ComposeGuard: {} Compose guideline violation(s) in code you just wrote in {file}. Fix them before continuing.\n\n{}",
        findings.len(),
        crate::report::text(&findings).trim_end(),
    ))
}

/// A composable is touched when it contains the span, or when a deletion ends
/// right at its first line (removing a leading `@Suppress(..)` or annotation).
fn touches(scope: (usize, usize), span: (usize, usize)) -> bool {
    (scope.0 <= span.0 && span.1 <= scope.1) || (span.0 < span.1 && span.1 == scope.0)
}

/// Changed spots as inclusive line spans in the new file, or `None` when the
/// whole file counts as touched. A composable is touched when it contains a
/// span. An added line spans itself. A deletion leaves no line behind, so it
/// spans the two lines around the gap: deleting a parameter inside `Card`
/// touches `Card`, while deleting a whole function between two others touches
/// neither of them.
fn changes(response: &Value) -> Option<Vec<(usize, usize)>> {
    if response["type"] == "create" {
        return None;
    }
    let hunks = response["structuredPatch"].as_array()?;
    let mut spans = Vec::new();
    for hunk in hunks {
        let mut line = hunk["newStart"].as_u64().unwrap_or(1) as usize;
        for diff_line in hunk["lines"].as_array().into_iter().flatten() {
            match diff_line.as_str().and_then(|l| l.chars().next()) {
                Some('+') => {
                    spans.push((line, line));
                    line += 1;
                }
                Some('-') => spans.push((line.saturating_sub(1), line)),
                Some(' ') => line += 1,
                _ => {} // "\ No newline at end of file"
            }
        }
    }
    Some(spans)
}
