use composeguard::{hook, kotlin_files, report, rules};
use std::ffi::OsString;
use std::io::Read;
use std::path::Path;
use std::process::ExitCode;

const USAGE: &str = "\
composeguard - Jetpack Compose rules for coding agents

USAGE:
  composeguard check [--format text|json] <path>...   Lint .kt files or directories
  composeguard explain [rule-id]                      Show a rule with bad/good examples
  composeguard hook                                   Claude Code PostToolUse hook (reads stdin)

EXIT CODES:
  check: 0 clean, 1 violations, 2 usage or I/O error
  hook:  0 nothing to report, 2 violations (printed to stderr for the agent)";

fn main() -> ExitCode {
    // Paths need not be UTF-8, so keep arguments as OS strings; `env::args` panics on them.
    let args: Vec<OsString> = std::env::args_os().skip(1).collect();
    match args.first().and_then(|a| a.to_str()) {
        Some("check") => check(&args[1..]),
        Some("explain") => explain(args.get(1).map(|a| a.to_string_lossy()).as_deref()),
        Some("hook") => run_hook(),
        Some("--version" | "-V") => {
            println!("composeguard {}", env!("CARGO_PKG_VERSION"));
            ExitCode::SUCCESS
        }
        Some("--help" | "-h") => {
            println!("{USAGE}");
            ExitCode::SUCCESS
        }
        _ => usage_error("expected a command"),
    }
}

fn check(args: &[OsString]) -> ExitCode {
    let mut json = false;
    let mut paths = Vec::new();
    let mut args = args.iter();
    while let Some(arg) = args.next() {
        match arg.to_str() {
            Some("--format") => match args.next().and_then(|a| a.to_str()) {
                Some("json") => json = true,
                Some("text") => json = false,
                _ => return usage_error("--format takes `text` or `json`"),
            },
            _ => paths.push(Path::new(arg)),
        }
    }
    if paths.is_empty() {
        return usage_error("check needs at least one path");
    }

    let mut findings = Vec::new();
    for path in paths {
        let result = kotlin_files(path).and_then(|files| {
            files
                .iter()
                .try_for_each(|f| composeguard::check_file(f).map(|found| findings.extend(found)))
        });
        if let Err(e) = result {
            eprintln!("composeguard: {}: {e}", path.display());
            return ExitCode::from(2);
        }
    }

    if json {
        println!("{}", report::json(&findings));
    } else if findings.is_empty() {
        println!("No Compose guideline violations.");
    } else {
        print!("{}", report::text(&findings));
        println!(
            "{} violation(s). Run `composeguard explain <rule>` for examples.",
            findings.len()
        );
    }
    if findings.is_empty() {
        ExitCode::SUCCESS
    } else {
        ExitCode::from(1)
    }
}

fn explain(id: Option<&str>) -> ExitCode {
    let Some(id) = id else {
        for rule in rules::ALL {
            println!(
                "{:<33} {}",
                rule.id,
                rule.summary.split(". ").next().unwrap_or(rule.summary)
            );
        }
        return ExitCode::SUCCESS;
    };
    let Some(rule) = rules::find(id.trim_start_matches("compose:")) else {
        return usage_error(&format!(
            "unknown rule `{id}`; run `composeguard explain` to list rules"
        ));
    };
    println!(
        "compose:{}\n\n{}\n\nAvoid:\n{}\n\nPrefer:\n{}",
        rule.id,
        rule.summary,
        indent(rule.bad),
        indent(rule.good)
    );
    println!(
        "\nSuppress (only for a deliberate exception): @Suppress(\"{}\")",
        rule.suppress_name
    );
    ExitCode::SUCCESS
}

fn run_hook() -> ExitCode {
    let mut event = String::new();
    if std::io::stdin().read_to_string(&mut event).is_err() {
        return ExitCode::SUCCESS; // A broken hook must never block the agent.
    }
    match hook::run(&event) {
        hook::Verdict::Pass => ExitCode::SUCCESS,
        hook::Verdict::Block(feedback) => {
            eprintln!("{feedback}");
            ExitCode::from(2)
        }
    }
}

fn indent(code: &str) -> String {
    code.lines()
        .map(|l| format!("    {l}"))
        .collect::<Vec<_>>()
        .join("\n")
}

fn usage_error(problem: &str) -> ExitCode {
    eprintln!("composeguard: {problem}\n\n{USAGE}");
    ExitCode::from(2)
}
