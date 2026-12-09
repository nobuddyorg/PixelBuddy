#!/usr/bin/env bash
# Fails if a screenshot test found a picture that differs from its golden, or one without a golden (#247).
#
# CI runs the screenshot tests in Roborazzi's compare mode (-Proborazzi.test.compare=true), which doesn't fail a test:
# it writes <name>_compare.png (and <name>_actual.png) for every capture that changed or has no golden yet, so one run
# reports all of them. This step then fails the build if there is any. Usage: scripts/check-screenshots.sh [root]
set -euo pipefail

root="${1:-.}"
mapfile -t changed < <(find "$root" -path '*/build/outputs/roborazzi/*' -name '*_compare.png' | sort)

if ((${#changed[@]} == 0)); then
    echo "Screenshots: every capture matches its golden."
    exit 0
fi

echo "Screenshots: ${#changed[@]} capture(s) differ from their golden or have none:" >&2
for file in "${changed[@]}"; do
    echo "  ${file#"$root"/}" >&2
done
echo "The reports artifact holds each *_compare.png. Re-record on Linux with ./gradlew recordRoborazziDebug." >&2
exit 1
