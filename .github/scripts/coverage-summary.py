#!/usr/bin/env python3
"""
Coverage summary generator for GitHub Actions.

Reads the JaCoCo XML report produced by `mvn verify` and prints a Markdown
table. When the GITHUB_STEP_SUMMARY environment variable is set (it always is
inside a workflow), the table is also appended to the job summary page, so the
coverage numbers are visible without downloading an artifact.

Usage:
    python3 .github/scripts/coverage-summary.py target/site/jacoco/jacoco.xml

Exit code is 0 even when coverage is low: the *gate* is enforced by
`jacoco:check` inside the Maven build, not here. This script only reports.
"""

import os
import sys
import xml.etree.ElementTree as ET

# The minimums must stay in sync with <coverage.*.minimum> in pom.xml.
LINE_TARGET = 90.0
BRANCH_TARGET = 85.0


def percent(missed: int, covered: int) -> float:
    total = missed + covered
    return 0.0 if total == 0 else round(covered * 100.0 / total, 1)


def display(missed: int, covered: int) -> str:
    """'n/a' when a package has no branches at all - 0.0% would be misleading."""
    if missed + covered == 0:
        return "n/a"
    return f"{percent(missed, covered)}%"


def read_counter(element, counter_type):
    """JaCoCo stores counters as <counter type="LINE" missed="3" covered="97"/>."""
    for counter in element.findall("counter"):
        if counter.get("type") == counter_type:
            return int(counter.get("missed", 0)), int(counter.get("covered", 0))
    return 0, 0


def badge(value: float, target: float) -> str:
    """A crude but readable pass/fail marker for the Markdown table."""
    return "OK" if value >= target else "LOW"


def main() -> int:
    path = sys.argv[1] if len(sys.argv) > 1 else "target/site/jacoco/jacoco.xml"

    if not os.path.exists(path):
        print(f"::error::Coverage report not found at {path}")
        return 1

    root = ET.parse(path).getroot()

    line_missed, line_covered = read_counter(root, "LINE")
    branch_missed, branch_covered = read_counter(root, "BRANCH")
    method_missed, method_covered = read_counter(root, "METHOD")
    class_missed, class_covered = read_counter(root, "CLASS")

    line_pct = percent(line_missed, line_covered)
    branch_pct = percent(branch_missed, branch_covered)
    method_pct = percent(method_missed, method_covered)
    class_pct = percent(class_missed, class_covered)

    lines = []
    lines.append("## Code coverage (JaCoCo)\n")
    lines.append("| Metric | Covered | Total | Coverage | Gate |")
    lines.append("| --- | ---: | ---: | ---: | :---: |")
    lines.append(
        f"| Lines | {line_covered} | {line_covered + line_missed} | **{line_pct}%** "
        f"| {badge(line_pct, LINE_TARGET)} (min {LINE_TARGET:.0f}%) |"
    )
    lines.append(
        f"| Branches | {branch_covered} | {branch_covered + branch_missed} | **{branch_pct}%** "
        f"| {badge(branch_pct, BRANCH_TARGET)} (min {BRANCH_TARGET:.0f}%) |"
    )
    lines.append(f"| Methods | {method_covered} | {method_covered + method_missed} | {method_pct}% | - |")
    lines.append(f"| Classes | {class_covered} | {class_covered + class_missed} | {class_pct}% | - |")

    # Per-package breakdown: the fastest way to spot an untested class.
    lines.append("\n### Coverage per package\n")
    lines.append("| Package | Line coverage | Branch coverage |")
    lines.append("| --- | ---: | ---: |")
    for package in root.findall("package"):
        name = package.get("name", "").replace("/", ".")
        p_line_missed, p_line_covered = read_counter(package, "LINE")
        p_branch_missed, p_branch_covered = read_counter(package, "BRANCH")
        lines.append(
            f"| `{name}` | {display(p_line_missed, p_line_covered)} "
            f"| {display(p_branch_missed, p_branch_covered)} |"
        )

    report = "\n".join(lines)
    # Footnote so a reader is not surprised by the low number on the root package.
    report += (
        "\n> `TaskFlowApplication` (the `main()` bootstrap) is excluded from the gate "
        "in `pom.xml`; every other class is measured.\n"
    )
    print(report)

    summary_file = os.environ.get("GITHUB_STEP_SUMMARY")
    if summary_file:
        with open(summary_file, "a", encoding="utf-8") as handle:
            handle.write(report + "\n")

    # Also expose the two headline numbers as step outputs for later steps.
    github_output = os.environ.get("GITHUB_OUTPUT")
    if github_output:
        with open(github_output, "a", encoding="utf-8") as handle:
            handle.write(f"line_coverage={line_pct}\n")
            handle.write(f"branch_coverage={branch_pct}\n")

    return 0


if __name__ == "__main__":
    sys.exit(main())
