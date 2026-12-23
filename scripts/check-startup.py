#!/usr/bin/env python3
"""Fails when cold startup is too slow compared with the system Settings app on the same emulator.

The budget in .github/startup-budget-ratio is PixelBuddy's median cold start divided by Settings' median cold start.
Measuring both on the same emulator in the same job makes the check independent of how fast the CI runner is: the
same code measured 382 ms on one runner and 645 ms on another. The cold start with a world over the sky (#303),
coldStartupWorld, has the same budget: the world is built off the main thread, so it mustn't slow the start; without
its result the check fails, or a renamed benchmark would never be checked (#172). The cold start without any profile,
coldStartupNoProfile, as after installing an APK from GitHub Releases before Android's background dexopt, is reported
only: its budget comes after the first runs. So is each start's time to full display, until home shows its apps (the
first frame is only the theme's background while the settings are read).

Usage: scripts/check-startup.py <directory with *-benchmarkData.json> <file from scripts/reference-startup.sh>
"""
import pathlib
import sys

import benchmarks

ROOT = pathlib.Path(__file__).resolve().parent.parent


def check(results_dir, reference_file, budget):
    """Returns (ok, lines to print)."""
    results = benchmarks.load(results_dir)
    startup = results.get("coldStartup")
    if startup is None:
        return False, [f"::error::No coldStartup result in {results_dir}"]
    metric = startup["metrics"]["timeToInitialDisplayMs"]
    median = metric["median"]
    reference, fastest, slowest = benchmarks.reference_ms(reference_file)
    ratio = median / reference
    lines = [
        f"PixelBuddy cold startup: median {median:.0f} ms, min {metric['minimum']:.0f} ms, "
        f"max {metric['maximum']:.0f} ms",
        f"Settings cold startup: median {reference:.0f} ms, min {fastest} ms, max {slowest} ms",
        f"Cold startup on the emulator: PixelBuddy {median:.0f} ms, Settings {reference:.0f} ms, "
        f"ratio {ratio:.2f} of a {budget:.2f} budget",
    ]
    ok = True
    world = results.get("coldStartupWorld")
    if world is None:
        lines.append(f"::error::No coldStartupWorld result in {results_dir}")
        ok = False
    else:
        world_median = world["metrics"]["timeToInitialDisplayMs"]["median"]
        world_ratio = world_median / reference
        lines.insert(1, f"PixelBuddy cold startup with a world: median {world_median:.0f} ms, ratio {world_ratio:.2f}")
        if world_ratio > budget:
            lines.append(
                f"::error::PixelBuddy with a world starts {world_ratio:.2f}× as long as Settings, over the budget of "
                f"{budget:.2f} (.github/startup-budget-ratio)"
            )
            ok = False
    no_profile = results.get("coldStartupNoProfile")
    if no_profile is not None:
        no_profile_median = no_profile["metrics"]["timeToInitialDisplayMs"]["median"]
        lines.insert(
            1,
            f"PixelBuddy cold startup without a profile: median {no_profile_median:.0f} ms, "
            f"ratio {no_profile_median / reference:.2f} (reported only)",
        )
    full = [
        f"{label} {result['metrics']['timeToFullDisplayMs']['median']:.0f} ms"
        for label, result in (
            ("median", startup),
            ("without a profile", no_profile),
            ("with a world", world),
        )
        if result is not None and "timeToFullDisplayMs" in result["metrics"]
    ]
    if full:
        # After PixelBuddy's other lines, before Settings'.
        settings_line = next(i for i, line in enumerate(lines) if line.startswith("Settings cold startup"))
        lines.insert(settings_line, f"PixelBuddy home with its apps (full display): {', '.join(full)} (reported only)")
    if ratio > budget:
        lines.append(
            f"::error::PixelBuddy starts {ratio:.2f}× as long as Settings, over the budget of {budget:.2f} "
            f"(.github/startup-budget-ratio)"
        )
        ok = False
    return ok, lines


def main():
    budget = float((ROOT / ".github" / "startup-budget-ratio").read_text().strip())
    ok, lines = check(sys.argv[1], sys.argv[2], budget)
    print("\n".join(lines))
    benchmarks.summary(next((line for line in lines if line.startswith("Cold startup")), lines[-1]))
    sys.exit(0 if ok else 1)


if __name__ == "__main__":
    main()
