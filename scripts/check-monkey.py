#!/usr/bin/env python3
"""Reads one pass of the monkey test (scripts/monkey.sh, #295) and fails on a crash, an ANR or a monkey that didn't
finish.

The monkey's own exit code isn't enough: it exits with the number of the event it stopped at, so an abort at the first
event (or at event 256) exits 0. So a pass is good only if the monkey exited 0, printed "// Monkey finished" and
reported no crash or ANR, and the logcat has no FATAL EXCEPTION, ANR or native crash in one of the package's
processes. Each finding is one ::error:: line naming the pass and the seed, followed by its first lines (the stack).
LeakCanary's analysis counts too: an application leak (one in PixelBuddy's own code) fails the pass with its leak
trace; library leaks (known bugs in Android or a library, by LeakCanary's list or KNOWN_LEAKS here) and the heap dumps
themselves are only reported. A dump freezes the debug app for seconds, which can show as an ANR.

Usage: scripts/check-monkey.py --package <package> --seed <seed> --pass <name> --exit-code <code>
       [--events <monkey.sh's -n>] <monkey output> <logcat>
"""
import argparse
import os
import pathlib
import re
import sys

# Lines of a stack or a report shown after each ::error:: line.
SHOWN_LINES = 15

# logcat -v threadtime: "12-11 10:00:00.123  1234  1250 E AndroidRuntime: FATAL EXCEPTION: main".
THREADTIME = re.compile(r"^\d\d-\d\d \d\d:\d\d:\d\d\.\d+\s+(\d+\s+\d+)\s+[VDIWEFA]\s+(.*?)\s*: ?(.*)$")
FATAL = re.compile(r"FATAL EXCEPTION: ")
JAVA_PROCESS = re.compile(r"^Process: ([^,\s]+), PID: (\d+)")
ANR = re.compile(r"^ANR in (\S+)")
# debuggerd's line of a native crash: "pid: 1234, tid: 1250, name: RenderThread  >>> io.github.x <<<".
NATIVE = re.compile(r">>> (\S+) <<<")
MONKEY_CRASH = re.compile(r"^// (CRASH|NOT RESPONDING): (\S+)")
# The build's lines in the monkey's crash report.
MONKEY_NOISE = re.compile(r"^// Build (Label|Changelist|Time)")
HEAP_DUMP = re.compile(r"Dumping heap|HEAP ANALYSIS RESULT|APPLICATION LEAKS")
# LeakCanary's analysis: "1 APPLICATION LEAKS", then the leak traces, up to the next "====" line.
APP_LEAKS = re.compile(r"^(\d+) APPLICATION LEAKS")
# Each leak trace starts at its GC root.
TRACE_START = re.compile(r"^┬")
# The lines of a leak trace worth showing: its objects, the reference followed and who leaks.
TRACE = re.compile(r"[├╰]|Leaking: YES|↓ ")
# References by which a library keeps something it let go of, until it is next used: bugs of theirs that LeakCanary
# doesn't know yet, like its library leaks. Compose UI 1.13.1 (BOM 2026.12.00) keeps the last modifiers it compared in
# NodeChain.cachedDiffer, and with a closed popup's modifier the popup. Remove it once the BOM has the version that
# clears them, as androidx-main does.
KNOWN_LEAKS = re.compile(r"↓ NodeChain\$Differ\.(before|after)$")


def parse_logcat(text):
    """The lines of [text] as (thread, tag, message), the thread as "pid tid"; lines in another format keep the thread
    and tag of the line before."""
    entries = []
    thread, tag = "", ""
    for line in text.splitlines():
        match = THREADTIME.match(line)
        if match:
            thread, tag, message = match.groups()
            thread = " ".join(thread.split())
        else:
            message = line
        entries.append((thread, tag, message))
    return entries


def ours(process, package):
    """Whether [process] is [package] or one of its processes ("package:name"); not the test APK's."""
    return process == package or process.startswith(package + ":")


def following(entries, start, tag, thread):
    """The messages from [start] on of [thread] with [tag], up to [SHOWN_LINES] of them: one report or stack."""
    lines = []
    for entry_thread, entry_tag, message in entries[start:]:
        if entry_tag != tag or entry_thread != thread:
            break
        lines.append(message)
        if len(lines) == SHOWN_LINES:
            break
    return lines


def logcat_findings(text, package):
    """Crashes, ANRs and native crashes of [package] in a logcat: (what, first lines) each."""
    entries = parse_logcat(text)
    findings = []
    for i, (thread, tag, message) in enumerate(entries):
        if FATAL.search(message):
            # "Process: <name>, PID: <pid>" on the next line, then the exception and its stack.
            process = JAVA_PROCESS.match(entries[i + 1][2]) if i + 1 < len(entries) else None
            if process and ours(process.group(1), package):
                findings.append((f"{process.group(1)} crashed", following(entries, i + 2, tag, thread)))
        elif (match := ANR.match(message)) and ours(match.group(1), package):
            findings.append((f"{match.group(1)} isn't responding (ANR)", following(entries, i, tag, thread)))
        elif (match := NATIVE.search(message)) and ours(match.group(1), package):
            findings.append((f"{match.group(1)} crashed in native code", following(entries, i, tag, thread)))
        elif tag == "LeakCanary" and (match := APP_LEAKS.match(message)) and int(match.group(1)) > 0:
            count = int(match.group(1))
            traces = leak_traces(entries, i, tag, thread)
            # A trace the logcat lost may be a leak of ours, whatever the ones it kept are.
            lost = max(0, count - len(traces))
            unknown = [trace for trace in traces if not known(trace)]
            if unknown or lost:
                note = f" (the logcat lost {lost} of {count} traces)" if lost else ""
                findings.append(
                    (f"LeakCanary found {len(unknown) + lost} application leak(s){note}", leak_details(unknown))
                )
    return findings


def leak_traces(entries, start, tag, thread):
    """The leak traces after LeakCanary's "N APPLICATION LEAKS" line at [start], each its objects and references; fewer
    than N if the logcat lost some."""
    traces = []
    for entry_thread, entry_tag, message in entries[start + 1:]:
        # LeakCanary logs a long report line by line, so other processes' lines, as the monkey's, can come in between.
        if entry_tag != tag or entry_thread != thread:
            continue
        if message.startswith("===="):
            break
        message = message.replace("\u200b", "").strip()
        if TRACE_START.match(message):
            traces.append([])
        message = message.lstrip("│").strip()
        if traces and TRACE.search(message):
            traces[-1].append(message)
    return traces


def known(trace):
    """Whether [trace] runs through one of [KNOWN_LEAKS]."""
    return any(KNOWN_LEAKS.search(line) for line in trace)


def leak_details(traces):
    """What to show of [traces]: of each what leaks first, then the end of the way to it, [SHOWN_LINES] in all. The end
    tells the cause; a trace starts with Android's own objects, often more than that."""
    lines = []
    for trace in traces:
        leaking = [line for line in trace if line.startswith("╰")]
        way = [line for line in trace if line not in leaking]
        lines += leaking + way[-max(1, SHOWN_LINES // len(traces) - 1):]
    return lines[:SHOWN_LINES]


def monkey_findings(text, exit_code):
    """What the monkey's own output and [exit_code] say went wrong: (what, first lines) each."""
    lines = text.splitlines()
    findings = []
    for i, line in enumerate(lines):
        match = MONKEY_CRASH.match(line)
        if match:
            kind = "a crash" if match.group(1) == "CRASH" else "an ANR"
            report = [entry.removeprefix("// ") for entry in lines[i:] if not MONKEY_NOISE.match(entry)]
            findings.append((f"the monkey reported {kind} of {match.group(2)}", report[:SHOWN_LINES]))
    if findings or (exit_code == 0 and "// Monkey finished" in text):
        return findings
    if exit_code == 124:
        what = "the monkey didn't finish in time (a hang?)"
    elif exit_code != 0:
        what = f"the monkey stopped with exit code {exit_code}"
    else:
        what = "the monkey didn't finish"
    aborts = [line for line in lines if line.startswith("**")]
    return [(what, aborts[:SHOWN_LINES] or lines[-SHOWN_LINES:])]


def events_injected(text):
    match = re.search(r"Events injected: (\d+)", text)
    return int(match.group(1)) if match else None


def check(monkey_text, logcat_text, exit_code, package, seed, name, events=None):
    """Returns (ok, lines to print) for one pass; [events] is monkey.sh's -n, for the line that reproduces it."""
    # The logcat's stacks are complete; the monkey's report only stands in when the logcat has none (it lost them).
    findings = logcat_findings(logcat_text, package) or monkey_findings(monkey_text, exit_code)
    injected = events_injected(monkey_text)
    lines = [f"Monkey pass {name}, seed {seed}: "
             f"{'no' if injected is None else injected} events injected, {len(findings)} problem(s)"]
    for what, details in findings:
        first = details[0] if details else ""
        lines.append(f"::error::Monkey pass {name} (seed {seed}): {what}: {first}")
        lines += ["    " + detail for detail in details[1:]]
    if findings:
        count = "" if events is None else f" -n {events}"
        lines.append(f"Reproduce on an emulator: scripts/monkey.sh -s {seed}{count} -p {name} (see the script's usage)")
    dumps = [m for _, tag, m in parse_logcat(logcat_text) if tag == "LeakCanary" and HEAP_DUMP.search(m)]
    if dumps:
        lines.append(f"LeakCanary dumped the heap during the pass (a leak?), which freezes the app: {dumps[0]}")
    return not findings, lines


def read(path):
    """The text of [path]; empty if there is none (the pass stopped before writing it)."""
    file = pathlib.Path(path)
    return file.read_text(errors="replace") if file.exists() else ""


def main():
    parser = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    parser.add_argument("--package", required=True)
    parser.add_argument("--seed", required=True)
    parser.add_argument("--pass", dest="name", required=True)
    parser.add_argument("--exit-code", type=int, required=True)
    parser.add_argument("--events", help="scripts/monkey.sh's -n")
    parser.add_argument("monkey")
    parser.add_argument("logcat")
    args = parser.parse_args()
    ok, lines = check(read(args.monkey), read(args.logcat), args.exit_code, args.package, args.seed, args.name,
                     args.events)
    print("\n".join(lines))
    summary = os.environ.get("GITHUB_STEP_SUMMARY")
    if summary:
        with open(summary, "a") as out:
            out.write(f"### Monkey: {args.name}, seed {args.seed}\n")
            out.write("".join(f"{line.removeprefix('::error::')}\n\n" for line in lines if not line.startswith(" ")))
    sys.exit(0 if ok else 1)


if __name__ == "__main__":
    main()
