#!/usr/bin/env python3
"""Checks a regenerated gradle/verification-metadata.xml before it is committed to a Dependabot branch (#169).

The file is written by a Gradle run of the updated dependencies, whose build code could rewrite it. Only new
checksums may come in:
- the <configuration> block stays as it was (verify-metadata, verify-signatures, trusted artifacts and keys);
- no line of the old file is removed or changed;
- no added line trusts anything (<trust>, also-trust);
- there is one <configuration> and one <components>, and each artifact is listed once with one sha256: Gradle reads
  every block it finds, and a second checksum of an artifact is one more it accepts, as if by also-trust.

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


def structure(text):
    """What in [text] Gradle reads as more than one checksum per artifact or as another configuration."""
    found = []
    root = ET.fromstring(text)
    blocks = [child.tag.removeprefix(NS) for child in root]
    if blocks != ["configuration", "components"]:
        found.append(f"unexpected blocks: {', '.join(blocks)}")
    listed = set()
    # Gradle's reader ignores namespaces, so an element of another one counts as much as its own.
    for component in root.iterfind(f"{NS}components/*"):
        if component.tag != f"{NS}component":
            found.append(f"unexpected element: {component.tag}")
            continue
        coordinates = ":".join(component.get(key, "") for key in ("group", "name", "version"))
        for artifact in component:
            name = f"{coordinates} {artifact.get('name')}"
            if artifact.tag != f"{NS}artifact" or [e.tag for e in artifact.iter()][1:] != [f"{NS}sha256"]:
                found.append(f"not one sha256 checksum: {name}")
            if name in listed:
                found.append(f"listed twice: {name}")
            listed.add(name)
    return found


def problems(old, new):
    """Why [new] may not replace [old]; empty if it only adds checksums."""
    found = []
    try:
        if configuration(old) != configuration(new):
            found.append("the <configuration> block changed")
        found += structure(new)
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
