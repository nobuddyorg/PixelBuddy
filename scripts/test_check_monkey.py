"""Tests for the monkey test's checks (#295): python3 -m unittest discover -s scripts"""
import importlib.util
import pathlib
import subprocess
import unittest

HERE = pathlib.Path(__file__).resolve().parent
spec = importlib.util.spec_from_file_location("check_monkey", HERE / "check-monkey.py")
check_monkey = importlib.util.module_from_spec(spec)
spec.loader.exec_module(check_monkey)

PKG = "io.github.nobuddyorg.pixelbuddy.debug"
ACTIVITY = "io.github.nobuddyorg.pixelbuddy.MainActivity"

FINISHED = """:Monkey: seed=42 count=6000
:AllowPackage: io.github.nobuddyorg.pixelbuddy.debug
Events injected: 6000
:Sending rotation degree=0, persist=false
// Monkey finished
"""

CRASHED = """:Monkey: seed=42 count=6000
// CRASH: io.github.nobuddyorg.pixelbuddy.debug (pid 4321)
// Short Msg: java.lang.IllegalStateException
// Long Msg: java.lang.IllegalStateException: no rail
// Build Label: google/sdk_gphone64_x86_64/emu64xa:13/TE1A/1:userdebug/dev-keys
// Build Changelist: 1
// Build Time: 1
// java.lang.IllegalStateException: no rail
// \tat io.github.nobuddyorg.pixelbuddy.feature.home.Rail.drag(Rail.kt:12)
** Monkey aborted due to error.
Events injected: 1234
"""

APP_CRASH = """--------- beginning of crash
12-11 10:00:00.100  4321  4321 E AndroidRuntime: FATAL EXCEPTION: main
12-11 10:00:00.100  4321  4321 E AndroidRuntime: Process: io.github.nobuddyorg.pixelbuddy.debug, PID: 4321
12-11 10:00:00.100  4321  4321 E AndroidRuntime: java.lang.IllegalStateException: no rail
12-11 10:00:00.100  4321  4321 E AndroidRuntime: \tat io.github.nobuddyorg.pixelbuddy.feature.home.Rail.drag(Rail.kt:12)
12-11 10:00:00.101   512   530 I ActivityManager: Process io.github.nobuddyorg.pixelbuddy.debug (pid 4321) has died
"""

OTHER_CRASH = """12-11 10:00:00.100  999  999 E AndroidRuntime: FATAL EXCEPTION: main
12-11 10:00:00.100  999  999 E AndroidRuntime: Process: io.github.nobuddyorg.pixelbuddy.debug.test, PID: 999
12-11 10:00:00.100  999  999 E AndroidRuntime: java.lang.RuntimeException: not ours
12-11 10:00:00.200  998  998 E AndroidRuntime: FATAL EXCEPTION: main
12-11 10:00:00.200  998  998 E AndroidRuntime: Process: com.android.settings, PID: 998
12-11 10:00:00.200  998  998 E AndroidRuntime: java.lang.RuntimeException: not ours either
"""

ANR = f"""12-11 10:00:05.000   512   530 E ActivityManager: ANR in {PKG} ({PKG}/{ACTIVITY})
12-11 10:00:05.000   512   530 E ActivityManager: PID: 4321
12-11 10:00:05.000   512   530 E ActivityManager: Reason: Input dispatching timed out
12-11 10:00:05.001   512   531 I ActivityManager: something else
"""

NATIVE = f"""12-11 10:00:00.300  5000  5000 F DEBUG   : pid: 4321, tid: 4400, name: RenderThread  >>> {PKG} <<<
12-11 10:00:00.300  5000  5000 F DEBUG   : signal 11 (SIGSEGV), code 1 (SEGV_MAPERR), fault addr 0x0
"""

HEAP_DUMP = "12-11 10:00:00.300  4321  4400 D LeakCanary: Dumping heap to /data/user/0/x/files/leakcanary/1.hprof\n"


def leak_canary(*messages):
    return "".join(f"12-11 10:00:01.000  4321  4400 D LeakCanary: {m}\n" for m in messages)


# As in the first monkey run (#295): the wallpaper manager kept the settings after they closed.
APP_LEAK = leak_canary(
    "HEAP ANALYSIS RESULT",
    "====================================",
    "1 APPLICATION LEAKS",
    "",
    "References underlined with \"~~~\" are likely causes.",
    "773239 bytes retained by leaking objects",
    "┬───",
    "│ GC Root: Global variable in native code",
    "├─ android.app.WallpaperManager$WallpaperSetCompletion instance",
    "│    Leaking: UNKNOWN",
    "│    ↓ WallpaperManager$WallpaperSetCompletion.this$0",
    "├─ android.app.WallpaperManager instance",
    "│    ↓ WallpaperManager.mContext",
    "╰→ io.github.nobuddyorg.pixelbuddy.SettingsActivity instance",
    "\u200b     Leaking: YES (ObjectWatcher was watching this because SettingsActivity received onDestroy)",
    "====================================",
    "1 LIBRARY LEAKS",
    "├─ android.animation.AnimationHandler instance",
)

# The nightly monkey's failures of December 2026: Compose's cached differ keeps a closed popup.
COMPOSE_DIFFER_TRACE = (
    "┬───",
    "│ GC Root: System class",
    "├─ androidx.compose.ui.node.NodeChain instance",
    "│    ↓ NodeChain.cachedDiffer",
    "├─ androidx.compose.ui.node.NodeChain$Differ instance",
    "│    ↓ NodeChain$Differ.before",
    "│                       ~~~~~~",
    "╰→ androidx.compose.ui.window.PopupLayout instance",
    "\u200b     Leaking: YES (ObjectWatcher was watching this because PopupLayout received onDetachedFromWindow())",
)
OUR_TRACE = (
    "┬───",
    "│ GC Root: System class",
    *(f"├─ android.view.Outer{i} instance" for i in range(20)),
    "├─ io.github.nobuddyorg.pixelbuddy.Keeper instance",
    "│    ↓ Keeper.activity",
    "╰→ io.github.nobuddyorg.pixelbuddy.MainActivity instance",
    "\u200b     Leaking: YES (ObjectWatcher was watching this because MainActivity received onDestroy)",
)
END = "===================================="

LIBRARY_LEAK_ONLY = leak_canary(
    "HEAP ANALYSIS RESULT",
    "====================================",
    "0 APPLICATION LEAKS",
    "====================================",
    "1 LIBRARY LEAKS",
    "├─ android.animation.AnimationHandler instance",
)


def check(monkey=FINISHED, logcat="", exit_code=0):
    return check_monkey.check(monkey, logcat, exit_code, PKG, "42", "seeded", "5000")


class CheckMonkeyTest(unittest.TestCase):
    def test_a_finished_run_without_crashes_passes(self):
        ok, lines = check()
        self.assertTrue(ok, lines)
        self.assertEqual(["Monkey pass seeded, seed 42: 6000 events injected, 0 problem(s)"], lines)

    def test_a_crash_in_the_logcat_fails_with_the_seed_and_the_stack(self):
        ok, lines = check(monkey=CRASHED, logcat=APP_CRASH, exit_code=233)
        self.assertFalse(ok)
        errors = [line for line in lines if line.startswith("::error::")]
        # One error per crash: the logcat's, not the monkey's report of the same crash too.
        self.assertEqual(1, len(errors), lines)
        self.assertIn("seed 42", errors[0])
        self.assertIn(f"{PKG} crashed: java.lang.IllegalStateException: no rail", errors[0])
        self.assertIn("    \tat io.github.nobuddyorg.pixelbuddy.feature.home.Rail.drag(Rail.kt:12)", lines)
        self.assertNotIn("has died", "\n".join(lines))
        self.assertIn("scripts/monkey.sh -s 42 -n 5000 -p seeded", lines[-1])

    def test_without_the_logcat_the_monkeys_report_stands_in(self):
        ok, lines = check(monkey=CRASHED, exit_code=233)
        self.assertFalse(ok)
        self.assertIn(f"the monkey reported a crash of {PKG}: CRASH: {PKG} (pid 4321)", lines[1])
        self.assertIn("    java.lang.IllegalStateException: no rail", lines)
        self.assertFalse(any("Build Label" in line for line in lines))

    def test_other_packages_crashes_are_not_ours(self):
        ok, lines = check(logcat=OTHER_CRASH)
        self.assertTrue(ok, lines)

    def test_an_anr_fails(self):
        ok, lines = check(logcat=ANR)
        self.assertFalse(ok)
        self.assertIn("isn't responding (ANR): ANR in", lines[1])
        self.assertIn("    Reason: Input dispatching timed out", lines)
        self.assertNotIn("    something else", lines)

    def test_a_native_crash_fails(self):
        ok, lines = check(logcat=NATIVE)
        self.assertFalse(ok)
        self.assertIn("crashed in native code", lines[1])
        self.assertIn("    signal 11 (SIGSEGV), code 1 (SEGV_MAPERR), fault addr 0x0", lines)

    def test_a_crash_at_the_first_event_that_exits_0_still_fails(self):
        ok, lines = check(monkey=CRASHED, exit_code=0)
        self.assertFalse(ok)

    def test_a_monkey_that_did_not_finish_fails(self):
        for monkey, code, what in [
            (FINISHED, 124, "didn't finish in time"),
            (":Monkey: seed=42\n** Error: no activities\n", 1, "exit code 1"),
            (":Monkey: seed=42\nEvents injected: 12\n", 0, "the monkey didn't finish"),
        ]:
            ok, lines = check(monkey=monkey, exit_code=code)
            self.assertFalse(ok, monkey)
            self.assertIn(what, lines[1])

    def test_a_heap_dump_is_reported_but_does_not_fail(self):
        ok, lines = check(logcat=HEAP_DUMP)
        self.assertTrue(ok)
        self.assertIn("LeakCanary dumped the heap", lines[-1])

    def test_an_application_leak_fails_with_its_trace(self):
        ok, lines = check(logcat=APP_LEAK)
        self.assertFalse(ok)
        self.assertIn("LeakCanary found 1 application leak(s)", lines[1])
        self.assertIn("SettingsActivity instance", lines[1])
        trace = "\n".join(lines)
        self.assertIn("WallpaperSetCompletion", trace)
        self.assertIn("WallpaperManager.mContext", trace)
        self.assertIn("SettingsActivity instance", trace)
        self.assertIn("Leaking: YES", trace)
        # The library leak after it is not part of the trace.
        self.assertNotIn("AnimationHandler", trace)

    def test_a_popup_kept_by_composes_differ_is_only_reported(self):
        ok, lines = check(logcat=leak_canary("HEAP ANALYSIS RESULT", "1 APPLICATION LEAKS", *COMPOSE_DIFFER_TRACE, END))
        self.assertTrue(ok, lines)
        self.assertIn("LeakCanary dumped the heap", lines[-1])

    def test_lines_of_other_processes_inside_the_report_do_not_cut_a_trace(self):
        report = leak_canary("1 APPLICATION LEAKS", *COMPOSE_DIFFER_TRACE, END).splitlines(keepends=True)
        for i in range(1, len(report)):
            touch = "12-11 10:00:01.000  2500  2500 I Monkey  : :Sending Touch (ACTION_DOWN): 0:(200.0,2022.0)\n"
            ok, lines = check(logcat="".join([*report[:i], touch, *report[i:]]))
            self.assertTrue(ok, lines)

    def test_our_leak_next_to_a_known_one_fails_and_shows_its_end(self):
        ok, lines = check(logcat=leak_canary("2 APPLICATION LEAKS", *COMPOSE_DIFFER_TRACE, *OUR_TRACE, END))
        self.assertFalse(ok)
        self.assertIn("1 application leak(s): ╰→ io.github.nobuddyorg.pixelbuddy.MainActivity instance", lines[1])
        self.assertIn("    ↓ Keeper.activity", lines)
        self.assertNotIn("PopupLayout", "\n".join(lines))

    def test_a_leak_without_its_trace_fails(self):
        self.assertFalse(check(logcat=leak_canary("1 APPLICATION LEAKS"))[0])

    def test_a_known_leak_does_not_hide_one_whose_trace_the_logcat_lost(self):
        ok, lines = check(logcat=leak_canary("2 APPLICATION LEAKS", *COMPOSE_DIFFER_TRACE, END))
        self.assertFalse(ok)
        self.assertIn("LeakCanary found 1 application leak(s) (the logcat lost 1 of 2 traces)", lines[1])

    def test_each_of_several_leaks_is_shown(self):
        other = [line.replace("MainActivity", "SettingsActivity") for line in OUR_TRACE]
        _, lines = check(logcat=leak_canary("2 APPLICATION LEAKS", *OUR_TRACE, *other, END))
        self.assertIn("2 application leak(s): ╰→ io.github.nobuddyorg.pixelbuddy.MainActivity instance", lines[1])
        self.assertIn("    ╰→ io.github.nobuddyorg.pixelbuddy.SettingsActivity instance", lines)

    def test_library_leaks_alone_are_only_reported(self):
        ok, lines = check(logcat=LIBRARY_LEAK_ONLY)
        self.assertTrue(ok)
        self.assertIn("LeakCanary dumped the heap", lines[-1])


class MonkeyScriptTest(unittest.TestCase):
    def run_script(self, *args):
        return subprocess.run([str(HERE / "monkey.sh"), *args], capture_output=True, text=True)

    def test_a_seed_or_count_that_is_no_number_is_refused(self):
        for args in [("-s", "1; reboot"), ("-n", "-5"), ("-s", "1234567890123")]:
            result = self.run_script(*args)
            self.assertEqual(2, result.returncode, args)
            self.assertIn("whole numbers", result.stderr)

    def test_an_unknown_pass_is_refused(self):
        result = self.run_script("-s", "1", "-p", "all")
        self.assertEqual(2, result.returncode)
        self.assertIn("seeded, fresh or both", result.stderr)

    def test_help_shows_the_usage(self):
        result = self.run_script("-h")
        self.assertEqual(2, result.returncode)
        self.assertIn("Usage: scripts/monkey.sh", result.stdout)


if __name__ == "__main__":
    unittest.main()
