#!/usr/bin/env python3
"""Writes config/libraries.txt: every library in the finished app with the licence its own POM names.

First run `./gradlew :app:listLibraries`. Then this script. Read the difference before you commit it.
"""
import glob
import os
import re
import sys
import xml.etree.ElementTree as ET

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
CACHE = os.path.join(os.environ.get("GRADLE_USER_HOME", os.path.expanduser("~/.gradle")), "caches/modules-2/files-2.1")
NAMES = [
    (r"apache.*2", "Apache-2.0"),
    (r"\bmit\b", "MIT"),
    (r"bsd[- ]?3|new bsd|revised bsd", "BSD-3-Clause"),
    (r"bsd[- ]?2|simplified bsd", "BSD-2-Clause"),
    (r"\bisc\b", "ISC"),
    (r"android software development kit", "Android-SDK"),
]


def pom(group, name, version):
    hits = glob.glob(f"{CACHE}/{group}/{name}/{version}/*/{name}-{version}.pom")
    return ET.parse(hits[0]).getroot() if hits else None


def text(e, tag):
    x = e.find("{*}" + tag)
    return (x.text or "").strip() if x is not None else ""


def licence(group, name, version, depth=0):
    root = pom(group, name, version)
    if root is None:
        return None
    for l in root.iterfind("{*}licenses/{*}license"):
        said = f"{text(l, 'name')} {text(l, 'url')}".lower()
        for pattern, short in NAMES:
            if re.search(pattern, said):
                return short
        return "UNKNOWN " + said
    parent = root.find("{*}parent")
    if parent is not None and depth < 5:
        return licence(text(parent, "groupId"), text(parent, "artifactId"), text(parent, "version"), depth + 1)
    return None


lines = []
for line in open(f"{ROOT}/app/build/checks/release-libraries.txt"):
    if not line.strip():
        continue
    g, n, v = line.strip().split(":")
    lines.append(f"{g}:{n} = {licence(g, n, v) or 'NOT FOUND'}")
with open(f"{ROOT}/config/libraries.txt", "w", encoding="utf-8", newline="\n") as out:
    out.write("# Every library in the finished app and its licence, read from the library's own POM by tools/licences.py.\n")
    out.write("# `./gradlew :app:checkLibraries` fails when something is missing, new, or has a licence we don't want.\n")
    out.write("\n".join(sorted(lines)) + "\n")
bad = [l for l in lines if "UNKNOWN" in l or "NOT FOUND" in l]
print(len(lines), "libraries.", len(bad), "without a clear licence")
print("\n".join(bad))
sys.exit(1 if bad else 0)
