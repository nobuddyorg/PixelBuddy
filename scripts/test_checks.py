"""Tests for the CI check scripts (benchmarks, store listing): python3 -m unittest discover -s scripts"""
import importlib.util
import json
import pathlib
import tempfile
import unittest

HERE = pathlib.Path(__file__).resolve().parent


def script(name):
    spec = importlib.util.spec_from_file_location(name.replace("-", "_"), HERE / f"{name}.py")
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


check_startup = script("check-startup")
check_frames = script("check-frames")
check_memory = script("check-memory")
check_listing = script("check-listing")


class Results:
    """A results directory with benchmark entries and a reference file."""

    def __init__(self, entries, reference=(800, 790, 810)):
        self.dir = tempfile.TemporaryDirectory()
        root = pathlib.Path(self.dir.name)
        (root / "out").mkdir()
        (root / "out" / "x-benchmarkData.json").write_text(json.dumps({"benchmarks": entries}))
        (root / "reference.txt").write_text("\n".join(map(str, reference)))
        self.results = root / "out"
        self.reference = root / "reference.txt"


def startup(median, name="coldStartup", full=None):
    metrics = {"timeToInitialDisplayMs": {"median": median, "minimum": median - 20, "maximum": median + 40}}
    if full is not None:
        metrics["timeToFullDisplayMs"] = {"median": full, "minimum": full - 20, "maximum": full + 40}
    return {"name": name, "metrics": metrics}


def frames(name, cpu_p90, overrun_p90=-4.0):
    return {
        "name": name,
        "sampledMetrics": {
            "frameDurationCpuMs": {"P50": cpu_p90 / 2, "P90": cpu_p90, "P95": cpu_p90, "P99": cpu_p90 * 2},
            "frameOverrunMs": {"P50": -8.0, "P90": overrun_p90, "P95": 0.0, "P99": 3.0},
        },
    }


class CheckTest(unittest.TestCase):
    def results(self, entries, reference=(800, 790, 810)):
        r = Results(entries, reference)
        self.addCleanup(r.dir.cleanup)
        return r


class StartupTest(CheckTest):
    def test_within_the_ratio_passes(self):
        r = self.results([startup(336), startup(400, "coldStartupWorld")])
        ok, lines = check_startup.check(r.results, r.reference, 0.53)
        self.assertTrue(ok)
        self.assertIn("ratio 0.42 of a 0.53 budget", lines[-1])

    def test_a_slow_runner_slows_both_and_still_passes(self):
        r = self.results([startup(600), startup(400, "coldStartupWorld")], reference=(1400, 1500, 1450))
        self.assertTrue(check_startup.check(r.results, r.reference, 0.53)[0])

    def test_over_the_ratio_fails(self):
        r = self.results([startup(500)])
        ok, lines = check_startup.check(r.results, r.reference, 0.53)
        self.assertFalse(ok)
        self.assertTrue(lines[-1].startswith("::error::"))

    def test_missing_result_fails(self):
        r = self.results([])
        self.assertFalse(check_startup.check(r.results, r.reference, 0.53)[0])

    def test_the_start_with_a_world_within_the_ratio_passes(self):
        r = self.results([startup(336), startup(400, "coldStartupWorld")])
        ok, lines = check_startup.check(r.results, r.reference, 0.53)
        self.assertTrue(ok)
        self.assertIn("PixelBuddy cold startup with a world: median 400 ms, ratio 0.50", lines)
        self.assertIn("ratio 0.42 of a 0.53 budget", lines[-1])

    def test_the_start_with_a_world_over_the_ratio_fails(self):
        r = self.results([startup(336), startup(800, "coldStartupWorld")])
        ok, lines = check_startup.check(r.results, r.reference, 0.53)
        self.assertFalse(ok)
        self.assertTrue(lines[-1].startswith("::error::PixelBuddy with a world starts 1.00×"))

    def test_without_a_result_for_the_start_with_a_world_it_fails(self):
        r = self.results([startup(336)])
        ok, lines = check_startup.check(r.results, r.reference, 0.53)
        self.assertFalse(ok)
        self.assertTrue(any(line.startswith("::error::No coldStartupWorld result") for line in lines))

    def test_the_start_without_a_profile_is_only_reported(self):
        r = self.results([startup(336), startup(900, "coldStartupNoProfile"), startup(400, "coldStartupWorld")])
        ok, lines = check_startup.check(r.results, r.reference, 0.53)
        self.assertTrue(ok)
        self.assertIn("PixelBuddy cold startup without a profile: median 900 ms, ratio 1.12 (reported only)", lines)
        self.assertIn("ratio 0.42 of a 0.53 budget", lines[-1])

    def test_the_time_to_full_display_is_only_reported(self):
        r = self.results([
            startup(336, full=700),
            startup(900, "coldStartupNoProfile", full=1500),
            startup(400, "coldStartupWorld"),
        ])
        ok, lines = check_startup.check(r.results, r.reference, 0.53)
        self.assertTrue(ok)
        self.assertIn(
            "PixelBuddy home with its apps (full display): median 700 ms, without a profile 1500 ms (reported only)",
            lines,
        )
        self.assertIn("ratio 0.42 of a 0.53 budget", lines[-1])


class FramesTest(CheckTest):
    def all_tests(self, cpu_p90):
        return [frames(name, cpu_p90) for name in check_frames.TESTS]

    def budgets(self, **chosen):
        """A budget entry for every test: null, unless [chosen]."""
        return {name: chosen.get(name) for name in check_frames.TESTS}

    def test_with_null_budgets_frames_are_only_reported(self):
        r = self.results(self.all_tests(40.0))
        ok, lines, table = check_frames.check(r.results, r.reference, self.budgets())
        self.assertTrue(ok)
        self.assertEqual(len(check_frames.TESTS), len(lines))
        self.assertEqual(2 + len(check_frames.TESTS), len(table))

    def test_cpu_time_is_scaled_by_the_runner_speed(self):
        # 8 ms per frame with Settings starting in 0.8 s: 10 per second of Settings start.
        r = self.results(self.all_tests(8.0))
        ok, lines, _ = check_frames.check(r.results, r.reference, self.budgets(dragRail=12.0))
        self.assertTrue(ok)
        self.assertIn("scaled 10.0 (budget 12.0)", lines[1])

    def test_over_the_budget_fails(self):
        r = self.results(self.all_tests(8.0))
        ok, lines, _ = check_frames.check(r.results, r.reference, self.budgets(scrollAllApps=9.0))
        self.assertFalse(ok)
        self.assertTrue(any(line.startswith("::error::scrollAllApps") for line in lines))

    def test_a_missing_test_fails(self):
        r = self.results([frames("dragRail", 8.0)])
        self.assertFalse(check_frames.check(r.results, r.reference, self.budgets())[0])

    def test_a_test_without_an_entry_fails(self):
        r = self.results(self.all_tests(8.0))
        budgets = self.budgets()
        del budgets["idleMovingSky"]
        ok, lines, _ = check_frames.check(r.results, r.reference, budgets)
        self.assertFalse(ok)
        expected = "::error::.github/frame-budget.json has no entry for idleMovingSky (null to only report it)"
        self.assertIn(expected, lines)

    def test_a_budget_for_no_test_fails(self):
        r = self.results(self.all_tests(8.0))
        ok, lines, _ = check_frames.check(r.results, r.reference, {**self.budgets(), "scrolAllApps": 300})
        self.assertFalse(ok)
        self.assertIn("::error::.github/frame-budget.json has a budget for scrolAllApps, which is no test", lines)

    def test_the_repository_has_a_budget_for_every_test(self):
        budgets = json.loads((HERE.parent / ".github" / "frame-budget.json").read_text())
        self.assertEqual(set(check_frames.TESTS), set(budgets))
        # The tests on 300 synthetic apps (#261) only report until two CI runs have measured them.
        measured = [name for name in check_frames.TESTS if not name.endswith("ManyApps")]
        self.assertTrue(all(isinstance(budgets[name], (int, float)) for name in measured))


def memory(heap_kb, name="homeMemory"):
    return {
        "name": name,
        "metrics": {
            "memoryHeapSizeMaxKb": {"median": heap_kb, "minimum": heap_kb, "maximum": heap_kb + 512},
            "memoryRssAnonMaxKb": {"median": heap_kb * 3, "minimum": heap_kb * 3, "maximum": heap_kb * 3},
        },
    }


class MemoryTest(CheckTest):
    def all_tests(self, heap_kb):
        return [memory(heap_kb, name) for name in check_memory.TESTS]

    def limits(self, **chosen):
        """An entry for every test: no limits, unless [chosen] (a test's limits by metric)."""
        return {name: chosen.get(name, {}) for name in check_memory.TESTS}

    def test_without_limits_memory_is_only_reported(self):
        r = self.results(self.all_tests(20 * 1024))
        ok, lines = check_memory.check(r.results, self.limits())
        self.assertTrue(ok)
        self.assertIn("homeMemory memoryHeapSizeMaxKb: median 20.0 MB, max 20.5 MB (no limit)", lines[0])
        self.assertIn("homeMemoryManyApps memoryHeapSizeMaxKb: median 20.0 MB", lines[2])

    def test_null_limits_only_report(self):
        r = self.results(self.all_tests(20 * 1024))
        nulls = {"memoryHeapSizeMaxKb": None, "memoryRssAnonMaxKb": None}
        self.assertTrue(check_memory.check(r.results, self.limits(homeMemoryManyApps=nulls))[0])

    def test_over_the_limit_fails(self):
        r = self.results(self.all_tests(40 * 1024))
        ok, lines = check_memory.check(r.results, self.limits(homeMemory={"memoryHeapSizeMaxKb": 32 * 1024}))
        self.assertFalse(ok)
        self.assertTrue(lines[1].startswith("::error::homeMemory memoryHeapSizeMaxKb"))

    def test_a_missing_result_fails(self):
        r = self.results([memory(20 * 1024)])
        ok, lines = check_memory.check(r.results, self.limits())
        self.assertFalse(ok)
        self.assertTrue(any("No homeMemoryManyApps result" in line for line in lines))

    def test_a_test_without_an_entry_fails(self):
        r = self.results(self.all_tests(20 * 1024))
        ok, lines = check_memory.check(r.results, {"homeMemory": {}})
        self.assertFalse(ok)
        expected = (
            "::error::.github/memory-budget.json has no entry for homeMemoryManyApps (null limits to only report it)"
        )
        self.assertIn(expected, lines)

    def test_limits_for_no_test_fail(self):
        r = self.results(self.all_tests(20 * 1024))
        ok, lines = check_memory.check(r.results, {**self.limits(), "homeMemry": {}})
        self.assertFalse(ok)
        self.assertIn("::error::.github/memory-budget.json has limits for homeMemry, which is no test", lines)

    def test_a_limit_for_a_metric_not_measured_fails(self):
        r = self.results(self.all_tests(20 * 1024))
        ok, lines = check_memory.check(r.results, self.limits(homeMemory={"memoryHeapSizeMaxKB": 32 * 1024}))
        self.assertFalse(ok)
        expected = ".github/memory-budget.json has a limit for homeMemory memoryHeapSizeMaxKB, which wasn't measured"
        self.assertIn(expected, lines[0])

    def test_the_repository_has_an_entry_for_every_test(self):
        budgets = json.loads((HERE.parent / ".github" / "memory-budget.json").read_text())
        self.assertEqual(set(check_memory.TESTS), set(budgets))
        self.assertTrue(all(isinstance(limit, int) for limit in budgets["homeMemory"].values()))


class ListingTest(unittest.TestCase):
    """The store listing (#75): both locales, three texts each, within Play's limits."""

    def setUp(self):
        folder = tempfile.TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        self.root = pathlib.Path(folder.name)
        for locale in check_listing.LOCALES:
            self.write(locale, "title.txt", "PixelBuddy: Retro Launcher\n")
            self.write(locale, "short_description.txt", "A calm pixel-art home screen • no ads → no tracking\n")
            self.write(locale, "full_description.txt", "PixelBuddy is a launcher.\n\n• Home\n• Search\n")

    def write(self, locale, name, text):
        (self.root / locale).mkdir(exist_ok=True)
        (self.root / locale / name).write_text(text, encoding="utf-8")

    def test_a_valid_listing_passes(self):
        ok, lines = check_listing.check(self.root)
        self.assertTrue(ok)
        self.assertIn("Store listing en-US: title 26/30", lines[0])

    def test_play_limits_count_characters_without_surrounding_whitespace(self):
        self.write("en-US", "title.txt", "x" * 30 + "\n\n")
        self.write("de-DE", "short_description.txt", "ä" * 80)
        self.write("de-DE", "full_description.txt", "\n" + "ü" * 4000 + "\n")
        self.assertTrue(check_listing.check(self.root)[0])

    def test_over_a_limit_fails(self):
        for name, length in (("title.txt", 31), ("short_description.txt", 81), ("full_description.txt", 4001)):
            with self.subTest(name):
                self.write("de-DE", name, "x" * length)
                ok, lines = check_listing.check(self.root)
                self.assertFalse(ok)
                self.assertIn(f"de-DE/{name} has {length} characters", lines[-1])
                self.write("de-DE", name, "x")

    def test_a_missing_locale_fails(self):
        for name in ("title.txt", "short_description.txt", "full_description.txt"):
            (self.root / "de-DE" / name).unlink()
        (self.root / "de-DE").rmdir()
        ok, lines = check_listing.check(self.root)
        self.assertFalse(ok)
        self.assertTrue(lines[-1].startswith("::error::No listing for de-DE"))

    def test_a_missing_or_empty_text_fails(self):
        (self.root / "en-US" / "full_description.txt").unlink()
        self.write("de-DE", "title.txt", "  \n")
        ok, lines = check_listing.check(self.root)
        self.assertFalse(ok)
        self.assertTrue(any("en-US/full_description.txt is missing" in line for line in lines))
        self.assertTrue(any("de-DE/title.txt is empty" in line for line in lines))

    def test_symbols_fail_in_the_title_and_short_description_only(self):
        self.write("en-US", "full_description.txt", "Buy me a coffee ☕\n")
        self.assertTrue(check_listing.check(self.root)[0])
        self.write("en-US", "title.txt", "PixelBuddy ☕")
        ok, lines = check_listing.check(self.root)
        self.assertFalse(ok)
        self.assertIn("en-US/title.txt has symbols Play doesn't allow there: ☕", lines[-1])


if __name__ == "__main__":
    unittest.main()
