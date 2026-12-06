//! Each fixture in `tests/fixtures/<rule-id>.kt` marks every line the rule
//! must flag with `// expect`. The rule must flag exactly those lines, once:
//! a miss, a false positive and a duplicate all fail.

use composeguard::{check_source, rules};

fn assert_fixture(rule_id: &str) {
    let path = format!("{}/tests/fixtures/{rule_id}.kt", env!("CARGO_MANIFEST_DIR"));
    let source = std::fs::read_to_string(&path).expect("fixture exists");
    let expected: Vec<usize> = source
        .lines()
        .enumerate()
        .filter(|(_, l)| l.contains("// expect"))
        .map(|(i, _)| i + 1)
        .collect();

    // A list, not a set: reporting one violation twice is a failure too.
    let flagged: Vec<usize> = check_source(&path, &source)
        .into_iter()
        .filter(|f| f.rule == rule_id)
        .map(|f| f.line)
        .collect();

    assert_eq!(
        flagged, expected,
        "{rule_id}: flagged lines (left) != `// expect` lines (right)"
    );
}

#[test]
fn test_modifier_missing_fixture_flags_exactly_expected_lines() {
    assert_fixture("modifier-missing");
}

#[test]
fn test_remember_missing_fixture_flags_exactly_expected_lines() {
    assert_fixture("remember-missing");
}

#[test]
fn test_viewmodel_forwarding_fixture_flags_exactly_expected_lines() {
    assert_fixture("viewmodel-forwarding");
}

#[test]
fn test_every_rule_flags_exactly_the_expected_lines_of_its_fixture() {
    for rule in rules::ALL {
        assert_fixture(rule.id);
    }
}

#[test]
fn test_every_rule_has_a_fixture() {
    for rule in rules::ALL {
        let path = format!(
            "{}/tests/fixtures/{}.kt",
            env!("CARGO_MANIFEST_DIR"),
            rule.id
        );

        let exists = std::path::Path::new(&path).exists();

        assert!(exists, "rule `{}` has no fixture at {path}", rule.id);
    }
}

#[test]
fn test_fix_message_names_the_actual_root_layout() {
    let source = "@Composable\nfun Card() {\n    Surface { Text(\"x\") }\n}\n";

    let findings = check_source("Card.kt", source);

    assert_eq!(findings.len(), 1);
    assert!(
        findings[0].fix.contains("`Surface(modifier = modifier)"),
        "fix was: {}",
        findings[0].fix
    );
}
