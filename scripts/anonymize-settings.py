#!/usr/bin/env python3
"""Replaces the personal values in a settings export before it is committed to settings/released/ (#249).

The repository is public, and a phone's export names its apps and the weather's place. This keeps every key, every
other value and the file's layout, and changes only:
- each app (packageName, activityName) to com.example.appN and com.example.appN.Main, the same app to the same name
  wherever it is listed, so favorites, groups and limits still point at one another;
- the weather's place to Berlin.

Usage: scripts/anonymize-settings.py <exported pixelbuddy-settings.json> <out vX.Y.Z.json>
"""
import json
import sys

PLACE = {"name": "Berlin", "region": "Berlin", "country": "Deutschland", "latitude": 52.52437, "longitude": 13.41053}


def dump(settings):
    """The layout the app writes: no spaces, non-ASCII as is."""
    return json.dumps(settings, separators=(",", ":"), ensure_ascii=False)


def anonymize(text):
    """Returns the file with apps and place replaced; fails if the layout couldn't be kept."""
    settings = json.loads(text)
    if dump(settings) != text.rstrip("\n"):
        raise ValueError("not a file the app wrote: its layout would change")
    packages = {}
    activities = {}

    def app(key):
        package = packages.setdefault(key["packageName"], f"com.example.app{len(packages) + 1}")
        found = (key["packageName"], key["activityName"])
        if found not in activities:
            others = sum(1 for p, _ in activities if p == key["packageName"])
            activities[found] = f"{package}.Main" + (str(others + 1) if others else "")
        key["packageName"], key["activityName"] = package, activities[found]

    def walk(node):
        if isinstance(node, dict):
            if {"packageName", "activityName"} <= node.keys():
                app(node)
            if {"name", "latitude", "longitude"} <= node.keys():
                node.update(PLACE)
            for value in node.values():
                walk(value)
        elif isinstance(node, list):
            for value in node:
                walk(value)

    walk(settings)
    return dump(settings) + ("\n" if text.endswith("\n") else "")


def main(args):
    if len(args) != 2:
        print(__doc__.strip().splitlines()[-1], file=sys.stderr)
        return 2
    with open(args[0], encoding="utf-8") as source:
        text = anonymize(source.read())
    with open(args[1], "w", encoding="utf-8") as target:
        target.write(text)
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
