#!/usr/bin/env python3
"""Line coverage of screen and component files, which the eligible total leaves out.

    scripts/limited.py gradle clean rawCoverageReport coverageVerification --no-build-cache
    scripts/screen_coverage.py

Counts the classes of the raw report that are not in the eligible report, lie in a view, components, compose or tabs
folder of the presentation layer, and are neither previews nor the compiler's ComposableSingletons. It reads the two XML
reports and runs nothing. Another folder holding them can be given as the only argument.
"""
import pathlib
import re
import sys
import xml.etree.ElementTree as ElementTree

DEFAULT_REPORTS = pathlib.Path.home() / ".cache/pihole-control-dev/workspace/app/build/reports/jacoco"
SCREEN_FOLDERS = re.compile(r"/presentation/(.*/)?(view|components|compose|tabs)/")
NOT_SCREENS = re.compile(r"Preview|ComposableSingletons")


def line_counts(report):
    """(covered, total) lines of every class in a JaCoCo XML report."""
    counts = {}
    for element in ElementTree.parse(report).getroot().iter("class"):
        for counter in element.findall("counter"):
            if counter.get("type") == "LINE":
                covered = int(counter.get("covered"))
                counts[element.get("name")] = (covered, covered + int(counter.get("missed")))
    return counts


def screen_coverage(raw_report, eligible_report):
    eligible = line_counts(eligible_report)
    screens = [
        lines
        for name, lines in line_counts(raw_report).items()
        if name not in eligible and SCREEN_FOLDERS.search(name) and not NOT_SCREENS.search(name)
    ]
    return sum(covered for covered, _ in screens), sum(total for _, total in screens)


def main(arguments):
    folder = pathlib.Path(arguments[0]) if arguments else DEFAULT_REPORTS
    reports = {path.name: path for path in folder.rglob("*.xml")}
    missing = [name for name in ("rawCoverageReport.xml", "coverageReport.xml") if name not in reports]
    if missing:
        sys.exit(f"Not found under {folder}: {', '.join(missing)}. Run the reports first.")
    covered, total = screen_coverage(reports["rawCoverageReport.xml"], reports["coverageReport.xml"])
    if not total:
        sys.exit("The reports hold no screen classes.")
    print(f"Screen and component files: {100 * covered / total:.1f}% of lines ({covered:,} of {total:,})")


if __name__ == "__main__":
    main(sys.argv[1:])
