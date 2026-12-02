#!/usr/bin/env python3
"""Checks a regenerated gradle/verification-metadata.xml before it is committed to a Dependabot branch (#169).

The file is written by a Gradle run of the updated dependencies, whose build code could rewrite it. Only new
checksums may come in:
- the <configuration> block stays as it was (verify-metadata, verify-signatures, trusted artifacts and keys);
- no line of the old file is removed or changed;
- no added line trusts anything (<trust>, also-trust).

    scripts/check-verification-diff.py OLD NEW
"""
import difflib
import sys
import xml.etree.ElementTree as ET

NS = "{https://schema.gradle.org/dependency-verification}"


def configuration(text):
    root = ET.fromstring(text)
    if root.tag != f"{NS}verification-metadata":
        raise ValueError(f"unexpected root element {root.tag}")
    block = root.find(f"{NS}configuration")
    return None if block is None else ET.canonicalize(ET.tostring(block, encoding="unicode"), strip_text=True)


def problems(old, new):
    """Why [new] may not replace [old]; empty if it only adds checksums."""
    found = []
    try:
        if configuration(old) != configuration(new):
            found.append("the <configuration> block changed")
    except (ET.ParseError, ValueError) as e:
        return [f"not a verification metadata file: {e}"]
    for line in difflib.ndiff(old.splitlines(), new.splitlines()):
        if line.startswith("- "):
            found.append(f"line removed or changed: {line[2:].strip()}")
        elif line.startswith("+ ") and ("<trust" in line or "also-trust" in line):
            found.append(f"added trust: {line[2:].strip()}")
    return found


def main(args):
    if len(args) != 2:
        sys.exit(__doc__)
    with open(args[0], encoding="utf-8") as f:
        old = f.read()
    with open(args[1], encoding="utf-8") as f:
        new = f.read()
    found = problems(old, new)
    for problem in found:
        print(f"::error::{problem}")
    return 1 if found else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
