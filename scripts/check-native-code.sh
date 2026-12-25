#!/usr/bin/env bash
# Fails when an APK or App Bundle has native code, or when its code uses the native library it leaves out
# (libandroidx.graphics.path.so, see app/build.gradle.kts): that would crash before Android 14.
# Usage: scripts/check-native-code.sh path/to/app.apk path/to/mapping.txt
set -euo pipefail

app="$1"
mapping="$2"

libraries="$(unzip -Z1 "$app" | grep '\.so$' || true)"
if [ -n "$libraries" ]; then
  echo "::error file=$app::Native code in the app; Google Play wants its debug symbols:"
  echo "$libraries"
  exit 1
fi

# R8 keeps the bare native methods either way; their class is only made, by PathIterator, when something uses it.
[ -s "$mapping" ] || { echo "::error::No R8 mapping at $mapping"; exit 1; }
used="$(awk '
  /^[^ #]/ { class = $1; if (class == "androidx.graphics.path.PathIterator" && $3 !~ /REMOVED/) print }
  /<init>/ && class ~ /^androidx\.graphics\.path\.(PathIteratorPreApi34Impl|ConicConverter)$/ { print class, $0 }
' "$mapping")"
if [ -n "$used" ]; then
  echo "::error file=app/build.gradle.kts::androidx.graphics.path is used now: package libandroidx.graphics.path.so again"
  echo "$used"
  exit 1
fi
echo "No native code in $app, and nothing uses the library left out"
