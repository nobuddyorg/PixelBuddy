#!/usr/bin/env bash
# The monkey test (#295): random taps, swipes and keys on PixelBuddy's debug build as the home app, on the connected
# emulator, to find crashes, ANRs and hangs the written tests don't think of. Two passes with the same seed:
#   seeded  settings with nearly everything on (MonkeySeed in app/src/androidTest: gestures incl. swipe left to an app,
#           the rail's letters only while touched, favorites, a group, the pet, a cartridge in its slot);
#   fresh   a fresh install, which starts in the setup (the monkey may stay there).
# The monkey only acts in PixelBuddy (-p): Android doesn't let it start another app's activities. Each pass fails on
# a crash or an ANR of PixelBuddy, or a monkey that doesn't finish, with the seed (scripts/check-monkey.py). The
# monkey's output, the logcat and, after a failure, a bug report land in the output directory.
#
# Usage: scripts/monkey.sh [-s seed] [-n events] [-p seeded|fresh|both] [-o output directory]
#   -s  the seed (default: a new one, printed); the same seed gives the same events on the same screen and apps
#   -n  events of the seeded pass (default 5000); the fresh pass gets a third of them
#   -p  which pass (default both)
#   -o  where the outputs go (default build/monkey)
# Reproduce CI's failure locally: start an emulator like CI's (API 33, Pixel 6 profile, animations off), build
#   ./gradlew :app:assembleGithubDebug :app:assembleGithubDebugAndroidTest
# and run the failed pass with the seed and events from the job's log, e.g.
#   scripts/monkey.sh -s 1234 -n 5000 -p seeded
# Another screen size gives other events for the same seed, and other apps or another Android version another
# outcome; the same events can also land at other moments, so a failure that depends on timing may need a few runs.
set -uo pipefail

seed=""
events=5000
passes=both
out=build/monkey
while getopts "s:n:p:o:h" option; do
    case "$option" in
    s) seed=$OPTARG ;;
    n) events=$OPTARG ;;
    p) passes=$OPTARG ;;
    o) out=$OPTARG ;;
    *)
        sed -n '2,/^set /p' "$0" | sed '$d; s/^# \{0,1\}//'
        exit 2
        ;;
    esac
done
seed=${seed:-$(date +%s)}
for number in "$seed" "$events"; do
    if [[ ! $number =~ ^[0-9]+$ ]] || ((${#number} > 12)); then
        echo "::error::seed and events must be whole numbers, got '$number'" >&2
        exit 2
    fi
done
case "$passes" in
seeded | fresh) ;;
both) passes="seeded fresh" ;;
*)
    echo "::error::-p must be seeded, fresh or both, got '$passes'" >&2
    exit 2
    ;;
esac

here=$(cd "$(dirname "$0")" && pwd)
root=$(dirname "$here")
pkg=io.github.nobuddyorg.pixelbuddy.debug
test_pkg=$pkg.test
apk=$root/app/build/outputs/apk/github/debug/app-github-debug.apk
test_apk=$root/app/build/outputs/apk/androidTest/github/debug/app-github-debug-androidTest.apk
for file in "$apk" "$test_apk"; do
    if [ ! -f "$file" ]; then
        echo "::error::No $file: ./gradlew :app:assembleGithubDebug :app:assembleGithubDebugAndroidTest first" >&2
        exit 2
    fi
done
mkdir -p "$out"

# Throttle: the pause after each event, so the UI keeps up and a gesture lands on what the last one showed.
throttle=75
# The mix for a launcher: mostly taps and swipes; a few Back, Home and volume keys (--pct-syskeys), d-pad keys
# for the search's keyboard navigation, rotations and app switches (to PixelBuddy's own entries). No other keys
# (--pct-anyevent 0), no trackball or keyboard flips. Sums to 100.
mix=(--pct-touch 47 --pct-motion 30 --pct-pinchzoom 2 --pct-rotation 2 --pct-nav 5 --pct-majornav 6
    --pct-syskeys 5 --pct-appswitch 3 --pct-trackball 0 --pct-flip 0 --pct-anyevent 0)

echo "::notice title=Monkey seed::$seed (scripts/monkey.sh -s $seed -n $events)"
echo "Monkey seed $seed, $events events (fresh pass: $((events / 3))), throttle $throttle ms, passes: $passes"

# The emulator stays awake and unlocked: the end-call key (a system key) puts it to sleep by default, and a
# monkey can't press Power to wake it.
adb shell svc power stayon true
adb shell settings put system screen_off_timeout 1800000
adb shell settings put system end_button_behavior 0 || true
adb shell locksettings set-disabled true || true

failed=0
for pass in $passes; do
    count=$events
    [ "$pass" = fresh ] && count=$((events / 3))
    echo "::group::Monkey pass $pass: $count events"
    adb uninstall "$pkg" > /dev/null 2>&1 || true
    adb uninstall "$test_pkg" > /dev/null 2>&1 || true
    adb install -t "$apk" > /dev/null || exit 1
    if [ "$pass" = seeded ]; then
        adb install -t "$test_apk" > /dev/null || exit 1
        seeding=$(adb shell am instrument -w -e monkey seed -e class io.github.nobuddyorg.pixelbuddy.MonkeySeed \
            "$test_pkg/androidx.test.runner.AndroidJUnitRunner")
        echo "$seeding"
        if ! grep -q "OK (1 test)" <<< "$seeding"; then
            echo "::error::Seeding the settings for the monkey failed (MonkeySeed)"
            failed=1
            echo "::endgroup::"
            continue
        fi
        adb uninstall "$test_pkg" > /dev/null
    fi
    # Home as Android starts it (as HomeOnDevice does): the role, then Home; a Home key of the monkey comes back here.
    adb shell cmd role add-role-holder --user 0 android.app.role.HOME "$pkg"
    # LeakCanary's "Leaks" entry (debug builds only) is no part of PixelBuddy for the monkey's app switches.
    adb shell pm disable "$pkg/leakcanary.internal.activity.LeakLauncherActivity" > /dev/null 2>&1 || true
    adb shell input keyevent KEYCODE_WAKEUP
    adb shell input keyevent KEYCODE_HOME
    for _ in $(seq 30); do adb shell pidof "$pkg" > /dev/null 2>&1 && break; sleep 1; done
    sleep 3

    monkey_log=$out/monkey-$pass.txt
    logcat=$out/logcat-$pass.txt
    adb logcat -b all -c || true
    adb logcat -b main,system,crash -v threadtime > "$logcat" 2>&1 &
    logcat_pid=$!
    # A pass that takes over twice as long as its throttle and a minute is a hang; timeout exits 124 then.
    limit=$((count * throttle * 2 / 1000 + 60))
    timeout "$limit" adb shell monkey -p "$pkg" -s "$seed" --throttle "$throttle" "${mix[@]}" -v -v "$count" \
        > "$monkey_log" 2>&1
    code=$?
    if [ "$code" = 124 ]; then
        adb shell pkill -f com.android.commands.monkey || true
    fi
    sleep 2
    kill "$logcat_pid" 2> /dev/null || true
    wait "$logcat_pid" 2> /dev/null || true
    tail -n 5 "$monkey_log"
    echo "::endgroup::"

    if ! python3 "$here/check-monkey.py" --package "$pkg" --seed "$seed" --pass "$pass" --exit-code "$code" \
        --events "$events" "$monkey_log" "$logcat"; then
        failed=1
        # The ANR traces and the system's state, for an ANR or a hang.
        timeout 300 adb bugreport "$out/bugreport-$pass.zip" > /dev/null 2>&1 || true
    fi
    adb shell input keyevent KEYCODE_HOME || true
done
exit "$failed"
