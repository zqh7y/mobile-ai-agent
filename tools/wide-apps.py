"""Picks apps of many different kinds from F-Droid for the wide test: config/wide-apps.txt.

python tools/wide-apps.py [index-v2.json]

Every kind gives the same few apps, so that no kind counts more than others, and games are a third. Which app of a kind is taken is chance
with a fixed seed: nobody picks the ones that work. Set 1 is for finding and repairing, set 2 is only for measuring.
"""
import hashlib
import json
import pathlib
import sys
import time
import urllib.request

ROOT = pathlib.Path(__file__).resolve().parent.parent
LIST = ROOT / "config" / "wide-apps.txt"
INDEX = "https://f-droid.org/repo/index-v2.json"
YEAR = 365 * 24 * 3600 * 1000
MOST_BYTES = 60_000_000

GAMES = ["Puzzle Game", "Board Game", "Casual Game", "Action Game", "Card Game", "Strategy Game", "Word Game", "Educational Game", "Role-Playing Game",
         "Shooter Game", "Sport Game", "Platformer Game", "Party Game", "Dice"]
OTHERS = ["Note", "Task", "Finance Manager", "Timer", "Online Media Player", "Local Media Player", "Calendar & Agenda", "Health Manager",
          "Workout", "Music Practice Tool", "Translation & Dictionary", "News", "Camera", "Calculator", "Habit Tracker", "Ebook Reader",
          "File Transfer", "Market & Price", "Religion", "Time Tracker", "Download", "Weather", "Alarm Clock", "Clock", "Recorder", "Schedule",
          "Public Transport", "Network Analyzer", "Draw", "Diet", "Gallery", "Inventory", "Forum", "Digital Wellbeing", "Podcast", "Clipboard",
          "Radio", "Browser", "Bookmark", "Speech Recognizer", "Shopping List", "Text Editor", "Medication", "File Manager", "Meditation",
          "Mental Health", "Recipe Manager", "Unit Convertor", "Battery", "Stopwatch", "Code & Forge", "Volume", "Flashlight", "Ambient Sound",
          "Text to Speech", "Audiobook", "Lyrics", "Navigation", "Development", "Remote Controller", "Cast", "Contact", "Location Tracker & Sharer",
          "Science & Education"]
# The app never works in these, or they are no apps with pages of their own.
NEVER = {"Password & 2FA", "Wallet", "Keyboard & IME", "Launcher", "VPN & Proxy", "Firewall", "Icon Pack", "Wallpaper", "File Encryption & Vault",
         "Remote Access", "Emulator", "Game Helper", "Accessibility", "App Store & Updater"}


def newest(package):
    fits = []
    for v in package["versions"].values():
        m = v["manifest"]
        cpu = m.get("nativecode")
        if cpu and "x86_64" not in cpu or m.get("usesSdk", {}).get("minSdkVersion", 1) > 33 or v["file"]["size"] > MOST_BYTES:
            continue
        # Android 14 and later refuse apps that were made for very old phones.
        if m.get("usesSdk", {}).get("targetSdkVersion", 1) < 24 or v.get("releaseChannels") or v.get("antiFeatures", {}).get("KnownVuln"):
            continue
        fits.append(v)
    return max(fits, key=lambda v: v["manifest"]["versionCode"], default=None)


def main():
    if len(sys.argv) > 1:
        index = json.loads(pathlib.Path(sys.argv[1]).read_text(encoding="utf-8"))
    else:
        with urllib.request.urlopen(INDEX, timeout=300) as answer:
            index = json.load(answer)
    known = {line.split()[0] for line in (ROOT / "config" / "lab-apps.txt").read_text(encoding="utf-8").splitlines() if line and line[0] != "#"}
    taken, makers, lines = set(known), {}, []
    for part in (1, 2):
        for kind, most in [(k, 2) for k in GAMES] + [(k, 1) for k in OTHERS] + [("Game", 6)]:
            fits = []
            for name, p in index["packages"].items():
                kinds = set(p["metadata"].get("categories", []))
                right = kinds & set(GAMES) if kind == "Game" else kind in kinds
                if not right or kinds & NEVER or name in taken or p["metadata"]["lastUpdated"] < time.time() * 1000 - 3 * YEAR:
                    continue
                fits.append((hashlib.sha256(f"wide{part}{name}".encode()).hexdigest(), name))
            found = 0
            for _, name in sorted(fits):
                maker = ".".join(name.split(".")[:2])
                v = newest(index["packages"][name])
                # Apps of one maker look alike.
                if v is None or maker not in ("com.github", "io.github", "org.fossify") and makers.get(maker, 0) >= 2:
                    continue
                makers[maker] = makers.get(maker, 0) + 1
                taken.add(name)
                lines.append(f"{part} {name} {v['manifest']['versionCode']} {v['file']['sha256']} {kind}")
                found += 1
                if found == most:
                    break
    LIST.write_text("# Apps of all kinds for the wide test: set, package, version, checksum, kind. Written by tools/wide-apps.py.\n" + "\n".join(lines) + "\n",
                    encoding="utf-8", newline="\n")
    print(len(lines))


main()
