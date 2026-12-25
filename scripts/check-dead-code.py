#!/usr/bin/env python3
"""Fails on Kotlin declarations nothing uses.

The compiler and lint find unused locals and resources, but not a function, property or class that isn't private and
that nothing calls any more. This looks for each declaration of the app's code whose name stands nowhere else: not in
the app's code, its XML or its tests. By name only, so it can miss some (two unused functions of one name), but what it
finds is unused. A name only Android or a library calls belongs in ALLOWED, with the reason.

Usage: scripts/check-dead-code.py [ROOT]
"""

import re
import sys
from collections import Counter
from pathlib import Path

ALLOWED: dict[str, str] = {}

COMMENTS = re.compile(r"/\*.*?\*/|//[^\n]*", re.DOTALL)
# A function's receiver, "Type<A, B>." before its name, isn't part of the name.
DECLARATION = re.compile(
    r"^[^\S\n]*(?P<before>(?:@?[\w.]+(?:\([^)\n]*\))?[^\S\n]+)*?)(?P<kind>fun|val|var|class|object|interface|typealias)"
    r"[^\S\n]+(?:<[^\n]*?>[^\S\n]+)?(?:[\w.]+(?:<[^(=\n]*?>)?\??\.)?`?(?P<name>\w+)`?",
    re.MULTILINE,
)
WORD = re.compile(r"\w+")
SKIPPED = {"build", ".gradle", ".git", ".kotlin"}


def blank_comments(text: str) -> str:
    """Without comments, each line still on its line."""
    return COMMENTS.sub(lambda comment: "\n" * comment.group().count("\n"), text)


def sources(root: Path):
    for path in sorted(root.rglob("*")):
        inside = path.relative_to(root).parts
        if path.suffix in (".kt", ".xml") and "src" in inside and not SKIPPED.intersection(inside):
            yield path, inside


def is_app_code(path: Path, inside: tuple[str, ...]) -> bool:
    source_set = inside[inside.index("src") + 1]
    return path.suffix == ".kt" and "test" not in source_set.lower() and "testing" not in inside


def dead_code(root: Path) -> list[str]:
    words: Counter[str] = Counter()
    code = {}
    for path, inside in sources(root):
        text = path.read_text(encoding="utf-8")
        if path.suffix == ".kt":
            text = blank_comments(text)
        words.update(WORD.findall(text))
        if is_app_code(path, inside) and inside[0] not in ("build-logic", "baseline-profile"):
            code[path] = text
    found = []
    for path, text in code.items():
        for declaration in DECLARATION.finditer(text):
            name = declaration["name"]
            # What overrides is called through what it overrides.
            if words[name] > 1 or name in ALLOWED or "override" in declaration["before"].split():
                continue
            line = text.count("\n", 0, declaration.start("name")) + 1
            found.append(f"{path.relative_to(root)}:{line}: nothing uses {declaration['kind']} {name}")
    return found


def main() -> None:
    root = Path(sys.argv[1]) if len(sys.argv) > 1 else Path(__file__).resolve().parent.parent
    found = dead_code(root)
    for line in found:
        path, number, _ = line.split(":", 2)
        print(f"::error file={path},line={number}::{line}")
    if found:
        sys.exit(f"{len(found)} unused: remove them, or allow a name with its reason in scripts/check-dead-code.py")
    print("No unused declarations")


if __name__ == "__main__":
    main()
