"""Writes config/lab-apps.txt anew: the newest version of every app that stands there, as F-Droid offers it today.

python tools/lab-apps.py

Only the list changes. The apps themselves are fetched and checked by `gradlew lab`.
"""
import io
import json
import pathlib
import urllib.request
import zipfile

LIST = pathlib.Path(__file__).resolve().parent.parent / "config" / "lab-apps.txt"
INDEX = "https://f-droid.org/repo/index-v1.jar"

with urllib.request.urlopen(INDEX, timeout=300) as answer:
    offered = json.loads(zipfile.ZipFile(io.BytesIO(answer.read())).read("index-v1.json"))["packages"]

lines = []
for line in LIST.read_text(encoding="utf-8").splitlines():
    if not line or line.startswith("#"):
        lines.append(line)
        continue
    package, version, checksum = line.split()
    # Some apps come in one file for each kind of processor. The lab only takes those that run everywhere.
    fits = [v for v in offered.get(package, []) if "x86" in v.get("nativecode", ["x86"]) and "x86_64" in v.get("nativecode", ["x86_64"])]
    if fits:
        newest = max(fits, key=lambda v: v["versionCode"])
        if newest["versionCode"] > int(version):
            print(f"{package}: {version} -> {newest['versionCode']}")
            version, checksum = newest["versionCode"], newest["hash"]
    else:
        print(f"{package}: F-Droid doesn't offer it any more, the old version stays in the list")
    lines.append(f"{package} {version} {checksum}")
LIST.write_text("\n".join(lines) + "\n", encoding="utf-8", newline="\n")
