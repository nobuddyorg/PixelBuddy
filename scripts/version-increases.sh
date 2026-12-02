#!/usr/bin/env bash
# Fails unless release tag NEW has a higher versionCode than LATEST, the latest release's tag (#170): an APK with a
# lower one can't update the installed app, and Google Play refuses its bundle. Without a LATEST (the first
# release) any version will do.
# Usage: scripts/version-increases.sh v1.2.3 [v1.2.2]
set -euo pipefail

here="$(dirname "$0")"

code() {
  local version
  version="$("$here/version-from-tag.sh" "$1")" || return 1
  IFS=. read -r major minor patch <<< "$version"
  echo $((major * 1000000 + minor * 1000 + patch))
}

new="$1"
latest="${2:-}"
new_code="$(code "$new")"
if [ -z "$latest" ]; then
  exit 0
fi
if ! latest_code="$(code "$latest" 2> /dev/null)"; then
  echo "The latest release's tag '$latest' isn't vX.Y.Z; can't compare" >&2
  exit 1
fi
if [ "$new_code" -le "$latest_code" ]; then
  echo "$new isn't higher than the latest release $latest: it couldn't update it" >&2
  exit 1
fi
