#!/usr/bin/env bash
# Writes gradle/verification-metadata.xml for everything the checks resolve (#251): CONTRIBUTING.md and the Dependabot
# workflow both run this, so their task lists can't drift apart. Not a dry run: Pitest and lint resolve their
# classpaths while they run. Extra arguments go to Gradle, e.g. --continue.
set -euo pipefail
cd "$(dirname "$0")/.."
exec ./gradlew --no-configuration-cache --write-verification-metadata sha256 \
  spotlessCheck build :app:lintPlayDebug :app:bundlePlayRelease :koverVerifyUnit \
  :core:pixel-engine:pitest :core:search:pitest "$@"
