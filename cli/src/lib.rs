//! ComposeGuard for coding agents: Jetpack Compose rules over a tree-sitter
//! Kotlin parse, reporting each violation with the exact fix to apply.

pub mod hook;
pub mod kotlin;
pub mod report;
pub mod rules;

use std::path::{Path, PathBuf};
use tree_sitter::Node;

pub struct Finding {
    pub file: String,
    pub line: usize,
    pub column: usize,
    pub rule: &'static str,
    pub message: String,
    pub fix: String,
    /// Lines (inclusive) of the declaration that contains the finding.
    pub scope: (usize, usize),
}

pub fn check_source(file: &str, source: &str) -> Vec<Finding> {
    let tree = kotlin::parse(source);
    let composables = kotlin::composables(&tree, source);
    let mut findings = Vec::new();
    for rule in rules::ALL {
        let hits: Vec<(Node, rules::Hit)> = match rule.check {
            rules::Check::Composable(check) => composables
                .iter()
                .flat_map(|f| check(f, source).into_iter().map(|hit| (f.node, hit)))
                .collect(),
            rules::Check::File(check) => check(tree.root_node(), source),
        };
        for (declaration, hit) in hits {
            if rule.is_suppressed_by(&kotlin::suppressed(declaration, source)) {
                continue;
            }
            findings.push(Finding {
                file: file.to_string(),
                line: hit.line,
                column: hit.column,
                rule: rule.id,
                message: hit.message,
                fix: hit.fix,
                scope: (
                    kotlin::line(declaration),
                    declaration.end_position().row + 1,
                ),
            });
        }
    }
    findings.sort_by_key(|f| (f.line, f.column));
    findings
}

pub fn check_file(path: &Path) -> std::io::Result<Vec<Finding>> {
    let source = std::fs::read_to_string(path)?;
    Ok(check_source(&path.display().to_string(), &source))
}

const SKIPPED_DIRS: &[&str] = &["build", "node_modules", "target"];

/// Every `.kt` file under `path` (or `path` itself), skipping build output and
/// hidden directories (`.gradle`, `.git`, `.claude/worktrees` copies, ...).
pub fn kotlin_files(path: &Path) -> std::io::Result<Vec<PathBuf>> {
    if path.is_file() {
        return Ok(vec![path.to_path_buf()]);
    }
    let mut files = Vec::new();
    for entry in std::fs::read_dir(path)? {
        let entry = entry?.path();
        let name = entry
            .file_name()
            .and_then(|n| n.to_str())
            .unwrap_or_default();
        if entry.is_dir() && !name.starts_with('.') && !SKIPPED_DIRS.contains(&name) {
            files.extend(kotlin_files(&entry)?);
        } else if entry.extension().is_some_and(|e| e == "kt") {
            files.push(entry);
        }
    }
    files.sort();
    Ok(files)
}
