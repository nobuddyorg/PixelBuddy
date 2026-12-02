#!/usr/bin/env bash
# Prints X.Y.Z for a release tag vX.Y.Z and fails for anything else. No leading zeros (#170): v1.02.3 would have the
# versionCode of v1.2.3 under another tag.
# Usage: scripts/version-from-tag.sh v1.2.3
set -euo pipefail

tag="$1"
if [[ ! "$tag" =~ ^v(0|[1-9][0-9]{0,3})\.(0|[1-9][0-9]{0,2})\.(0|[1-9][0-9]{0,2})$ ]]; then
  echo "Release tags must look like vX.Y.Z without leading zeros (X ≤ 2099, Y and Z < 1000), got '$tag'" >&2
  exit 1
fi
if [ "${BASH_REMATCH[1]}" -gt 2099 ]; then
  echo "Major version too large for an Android versionCode: ${BASH_REMATCH[1]}" >&2
  exit 1
fi
echo "${tag#v}"
