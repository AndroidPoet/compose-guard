use crate::Finding;
use std::fmt::Write;

/// Human- and agent-readable: location, rule, why, and the fix.
pub fn text(findings: &[Finding]) -> String {
    let mut out = String::new();
    for f in findings {
        let _ = writeln!(
            out,
            "{}:{}:{}  compose:{}",
            f.file, f.line, f.column, f.rule
        );
        let _ = writeln!(out, "  {}", f.message);
        let _ = writeln!(out, "  Fix: {}", f.fix);
        out.push('\n');
    }
    out
}

pub fn json(findings: &[Finding]) -> String {
    let items: Vec<_> = findings
        .iter()
        .map(|f| {
            serde_json::json!({
                "file": f.file, "line": f.line, "column": f.column,
                "rule": f.rule, "message": f.message, "fix": f.fix,
            })
        })
        .collect();
    serde_json::to_string_pretty(&items).expect("findings serialize to JSON")
}
