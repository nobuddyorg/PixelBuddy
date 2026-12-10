#!/usr/bin/env python3
"""Reports home's memory (MemoryBenchmark) and fails above the limits in .github/memory-budget.json (#56).

The limits are per test and metric name, in kB (e.g. "homeMemory": {"memoryHeapSizeMaxKb": ...}). Every test needs an
entry there; a metric without a limit, or with null, is only reported, and a limit for a test or metric that wasn't
measured fails (#172): under a misspelt or renamed name it would never apply.
The limits are absolute, about 1.5× the highest CI measurement. The same code measured a heap of 9.2 MB on most runners
but 21.2 MB on one (anonymous RSS 67 vs 79 MB), steady within a run: the Java heap's size depends on the machine, not
only on the app, so the limits sit above both and still catch a real leak. homeMemoryManyApps (#261) measures a home
with 300 synthetic apps; its limits stay null until two CI runs have measured it.

Usage: scripts/check-memory.py <directory with *-benchmarkData.json>
"""
import json
import pathlib
import sys

import benchmarks

ROOT = pathlib.Path(__file__).resolve().parent.parent
TESTS = ["homeMemory", "homeMemoryManyApps"]


def check(results_dir, budgets):
    """Returns (ok, lines to print)."""
    results = benchmarks.load(results_dir)
    ok = True
    lines = []
    for name in sorted(set(budgets) - set(TESTS)):
        lines.append(f"::error::.github/memory-budget.json has limits for {name}, which is no test")
        ok = False
    for name in TESTS:
        if name not in budgets:
            lines.append(f"::error::.github/memory-budget.json has no entry for {name} (null limits to only report it)")
            ok = False
        test_ok, test_lines = check_test(results.get(name), name, budgets.get(name) or {}, results_dir)
        ok = ok and test_ok
        lines += test_lines
    return ok, lines


def check_test(benchmark, name, limits, results_dir):
    """Returns (ok, lines to print) for one test and its limits by metric."""
    if benchmark is None:
        return False, [f"::error::No {name} result in {results_dir}"]
    memory = {metric: m for metric, m in benchmark.get("metrics", {}).items() if metric.startswith("memory")}
    if not memory:
        return False, [f"::error::{name} has no memory metrics"]
    ok = True
    lines = []
    for metric in sorted(set(limits) - set(memory)):
        lines.append(f"::error::.github/memory-budget.json has a limit for {name} {metric}, which wasn't measured")
        ok = False
    for metric, values in sorted(memory.items()):
        median = values["median"]
        budget = limits.get(metric)
        limit = "no limit" if budget is None else f"limit {budget / 1024:.0f} MB"
        lines.append(f"{name} {metric}: median {median / 1024:.1f} MB, max {values['maximum'] / 1024:.1f} MB "
                     f"({limit})")
        if budget is not None and median > budget:
            lines.append(f"::error::{name} {metric} median {median / 1024:.1f} MB is over the limit of "
                         f"{budget / 1024:.0f} MB (.github/memory-budget.json)")
            ok = False
    return ok, lines


def main():
    budgets = json.loads((ROOT / ".github" / "memory-budget.json").read_text())
    ok, lines = check(sys.argv[1], budgets)
    print("\n".join(lines))
    benchmarks.summary("\n".join(line for line in lines if not line.startswith("::")))
    sys.exit(0 if ok else 1)


if __name__ == "__main__":
    main()
