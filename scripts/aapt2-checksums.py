#!/usr/bin/env python3
"""The macOS and Windows aapt2 checksums Gradle leaves out (#168).

Gradle records only the aapt2 jar of the platform it runs on, so a verification-metadata.xml written on Linux (the
Dependabot workflow, CI) breaks builds on macOS and Windows. With --check, fails when an aapt2 version lacks one of
the three; without, adds the missing ones, hashed from Google Maven.

    scripts/aapt2-checksums.py [--check] gradle/verification-metadata.xml
"""
import hashlib
import re
import sys
import urllib.request

PLATFORMS = ("linux", "osx", "windows")
MAVEN = "https://dl.google.com/dl/android/maven2/com/android/tools/build/aapt2"
ORIGIN = "Downloaded from Google Maven for other build platforms"
COMPONENT = re.compile(
    r'(?P<indent>[ \t]*)<component group="com\.android\.tools\.build" name="aapt2" version="(?P<version>[^"]+)">'
    r"(?P<body>.*?)</component>",
    re.S,
)


def missing(text):
    """(version, platform) of every aapt2 jar the file has no checksum for."""
    gaps = []
    for component in COMPONENT.finditer(text):
        version = component["version"]
        for platform in PLATFORMS:
            if f'<artifact name="aapt2-{version}-{platform}.jar">' not in component["body"]:
                gaps.append((version, platform))
    return gaps


def download(version, platform):
    url = f"{MAVEN}/{version}/aapt2-{version}-{platform}.jar"
    with urllib.request.urlopen(url, timeout=60) as response:
        return response.read()


def add(text, fetch=download):
    """[text] with the missing jars' checksums added in their place: after the jars before them, before the pom."""

    def fill(component):
        indent = component["indent"]
        version = component["version"]
        body = component["body"]
        for platform in PLATFORMS:
            name = f"aapt2-{version}-{platform}.jar"
            if f'<artifact name="{name}">' in body:
                continue
            digest = hashlib.sha256(fetch(version, platform)).hexdigest()
            entry = (
                f'{indent}   <artifact name="{name}">\n'
                f'{indent}      <sha256 value="{digest}" origin="{ORIGIN}"/>\n'
                f"{indent}   </artifact>\n"
            )
            # Before the first artifact that sorts after it (Gradle sorts them by name), else at the end.
            later = [
                m.start()
                for m in re.finditer(rf'{indent}   <artifact name="([^"]+)">', body)
                if m.group(1) > name
            ]
            at = later[0] if later else len(body) - len(indent)
            body = body[:at] + entry + body[at:]
        return f'{indent}<component group="com.android.tools.build" name="aapt2" version="{version}">{body}</component>'

    return COMPONENT.sub(fill, text)


def main(args):
    check = "--check" in args
    paths = [a for a in args if a != "--check"]
    if len(paths) != 1:
        sys.exit(__doc__)
    path = paths[0]
    with open(path, encoding="utf-8") as f:
        text = f.read()
    gaps = missing(text)
    if check:
        for version, platform in gaps:
            print(f"::error::aapt2 {version} has no {platform} checksum; run scripts/aapt2-checksums.py {path}")
        return 1 if gaps else 0
    if gaps:
        with open(path, "w", encoding="utf-8") as f:
            f.write(add(text))
        for version, platform in gaps:
            print(f"added aapt2 {version} {platform}")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
