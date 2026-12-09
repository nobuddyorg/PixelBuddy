#!/usr/bin/env bash
# Installs the release APK as shipped on the running emulator, makes it the home app, presses Home and opens the
# settings, then fails on a crash (#246): the R8 output and the release-only packaging excludes run nowhere else before
# users get them. The unsigned APK is signed with a throwaway key first, as nothing installs unsigned.
# Usage: scripts/release-smoke.sh <unsigned release APK>
set -euo pipefail

apk=${1:?usage: scripts/release-smoke.sh <unsigned release APK>}
pkg=io.github.nobuddyorg.pixelbuddy
bt="$ANDROID_HOME/build-tools/${BUILD_TOOLS:-36.0.0}"
work=$(mktemp -d "${RUNNER_TEMP:-/tmp}/release-smoke.XXXXXX")
trap 'rm -rf "$work"' EXIT

keytool -genkeypair -noprompt -keystore "$work/smoke.p12" -storetype PKCS12 -storepass smoke-only -keypass smoke-only \
  -alias smoke -keyalg RSA -keysize 2048 -validity 1 -dname CN=release-smoke > /dev/null
"$bt/apksigner" sign --ks "$work/smoke.p12" --ks-pass pass:smoke-only --out "$work/smoke.apk" "$apk"

# The benchmark build has the same package and another key.
adb uninstall "$pkg" > /dev/null 2>&1 || true
adb install "$work/smoke.apk"
adb logcat -c

running() { adb shell pidof "$pkg" > /dev/null 2>&1; }

# Home as Android starts it: the role, then the Home button (as HomeOnDevice does in the instrumented tests).
adb shell cmd role add-role-holder --user 0 android.app.role.HOME "$pkg"
adb shell input keyevent KEYCODE_HOME
for _ in $(seq 30); do running && break; sleep 1; done
sleep 5
# While PixelBuddy is home, the launcher entry opens its settings (SettingsActivity itself isn't exported).
adb shell am start -W -n "$pkg/.EntryActivity"
sleep 5

crash=$(adb logcat -d -b main,crash | grep -A1 "FATAL EXCEPTION" | grep -F "Process: $pkg," || true)
if [ -n "$crash" ]; then
  adb logcat -d -b main,crash | grep -A40 "FATAL EXCEPTION" || true
  echo "::error::The release APK crashed"
  exit 1
fi
if ! running; then
  echo "::error::The release APK isn't running after Home and the settings"
  exit 1
fi
echo "The release APK started as home and opened its settings without a crash."
