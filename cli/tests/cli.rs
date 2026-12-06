//! The installed binary's contract: exit codes agents and CI rely on.

use std::process::Command;

fn composeguard(args: &[&std::ffi::OsStr]) -> std::process::Output {
    Command::new(env!("CARGO_BIN_EXE_composeguard"))
        .args(args)
        .output()
        .unwrap()
}

fn fixture(name: &str) -> String {
    format!("{}/tests/fixtures/{name}", env!("CARGO_MANIFEST_DIR"))
}

#[test]
fn test_check_with_violations_exits_one() {
    let path = fixture("remember-missing.kt");

    let output = composeguard(&["check".as_ref(), path.as_ref()]);

    assert_eq!(output.status.code(), Some(1));
}

#[test]
fn test_check_missing_path_exits_two() {
    let output = composeguard(&["check".as_ref(), "/nonexistent/X.kt".as_ref()]);

    assert_eq!(output.status.code(), Some(2));
}

#[cfg(unix)]
#[test]
fn test_check_non_utf8_path_reports_error_instead_of_panicking() {
    use std::os::unix::ffi::OsStrExt;
    let path = std::ffi::OsStr::from_bytes(b"/nonexistent/\xff.kt");

    let output = composeguard(&["check".as_ref(), path]);

    assert_eq!(output.status.code(), Some(2));
}
