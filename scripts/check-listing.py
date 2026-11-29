#!/usr/bin/env python3
"""Checks the Google Play store listing texts (#75) against Play's limits.

The texts live in fastlane's layout, <dir>/<locale>/{title,short_description,full_description}.txt, which fastlane
supply, F-Droid and IzzyOnDroid read too. Each locale needs all three, not empty. Lengths are counted in characters
(code points) without surrounding whitespace: title 30, short description 80, full description 4000. Play's
metadata policy allows no emoji or symbols such as ☕ (Unicode category So) in the title and short description;
"•" and "→" are punctuation and maths, so they pass.

Usage: scripts/check-listing.py fastlane/metadata/android
"""
import pathlib
import sys
import unicodedata

LOCALES = ("en-US", "de-DE")

# File, Play's limit in characters, whether symbols are refused.
FILES = (
    ("title.txt", 30, True),
    ("short_description.txt", 80, True),
    ("full_description.txt", 4000, False),
)


def check(root):
    """Returns (ok, lines to print)."""
    root = pathlib.Path(root)
    problems = []
    lines = []
    for locale in LOCALES:
        folder = root / locale
        if not folder.is_dir():
            problems.append(f"::error::No listing for {locale} in {root}")
            continue
        sizes = []
        for name, limit, no_symbols in FILES:
            path = folder / name
            if not path.is_file():
                problems.append(f"::error file={path}::{locale}/{name} is missing")
                continue
            text = path.read_text(encoding="utf-8").strip()
            if not text:
                problems.append(f"::error file={path}::{locale}/{name} is empty")
                continue
            if len(text) > limit:
                problems.append(f"::error file={path}::{locale}/{name} has {len(text)} characters, over Play's {limit}")
            symbols = sorted({c for c in text if unicodedata.category(c) == "So"}) if no_symbols else []
            if symbols:
                problems.append(f"::error file={path}::{locale}/{name} has symbols Play doesn't allow there: "
                                + " ".join(symbols))
            sizes.append(f"{name.removesuffix('.txt')} {len(text)}/{limit}")
        lines.append(f"Store listing {locale}: " + ", ".join(sizes))
    return not problems, lines + problems


def main():
    ok, lines = check(sys.argv[1])
    print("\n".join(lines))
    sys.exit(0 if ok else 1)


if __name__ == "__main__":
    main()
