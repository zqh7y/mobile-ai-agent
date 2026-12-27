"""Makes a virtual phone into another one before the tests: smaller, with big letters, with buttons, in another language.

    python tools/dress-phone.py --size small --letters 2.0 --navigation buttons --language he-IL --animations off --airplane on

Only what is named is changed. Everything is looked at again afterwards, and it ends with an error when the phone didn't take it: a
test on a phone that only seems to be small would prove nothing. A real phone is never touched.
"""
import argparse
import os
import re
import subprocess
import sys
import time

# Pixels and density. 320 dp is the smallest screen that Android's own rules ask for, 800 dp is a tablet.
SIZES = {"small": ("720x1280", 360), "tablet": ("1600x2560", 320)}
NAVIGATION = {"buttons": "com.android.internal.systemui.navbar.threebutton", "gestures": "com.android.internal.systemui.navbar.gestural"}
SCALES = ("window_animation_scale", "transition_animation_scale", "animator_duration_scale")


def adb_program():
    home = os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT")
    return os.path.join(home, "platform-tools", "adb") if home else "adb"


class Phone:
    def __init__(self):
        self.adb = adb_program()
        lines = subprocess.run([self.adb, "devices"], capture_output=True, text=True, timeout=60).stdout.splitlines()
        running = [line.split("\t")[0] for line in lines if re.match(r"emulator-\d+\tdevice", line)]
        wanted = os.environ.get("ANDROID_SERIAL")
        fits = [r for r in running if wanted in (None, "", r)]
        if not fits:
            sys.exit("No virtual phone is running. Start one first (docs/ENV.md).")
        self.serial = fits[0]

    def run(self, *words):
        try:
            done = subprocess.run([self.adb, "-s", self.serial, *words], capture_output=True, timeout=120)
        except subprocess.TimeoutExpired:
            return ""
        return (done.stdout + done.stderr).decode("utf-8", "replace").replace("\r", "").strip()

    def sh(self, command):
        return self.run("shell", command)

    def until(self, seconds, what):
        end = time.time() + seconds
        while time.time() < end:
            if what():
                return True
            time.sleep(1)
        return False


def is_on(overlays, name):
    return any(line.strip() == f"[x] {name}" for line in overlays.splitlines())


def last_number(said):
    """`wm` tells what was built in first, and then what was set."""
    return said.strip().splitlines()[-1].split(":")[-1].strip() if said.strip() else ""


def dress(p, args):
    """@return what the phone didn't take."""
    wrong = []
    # First the language: it starts the whole phone anew.
    if args.language:
        p.run("root")
        p.until(60, lambda: "uid=0" in p.sh("id"))
        p.sh(f"setprop persist.sys.locale {args.language}; setprop ctl.restart zygote")
        # "1" is still there from before.
        time.sleep(15)
        ready = p.until(300, lambda: "package:" in p.sh("pm path android") and "mCurrentFocus" in p.sh("dumpsys window"))
        now = p.sh("am get-config")
        tag = args.language.replace("-", "-r")
        # Android still says "iw" for Hebrew here, as it always did.
        if not ready or not any(t in now for t in (tag, tag.replace("he-", "iw-"))):
            wrong.append(f"language: wanted {args.language}, the phone says {now.splitlines()[:1]}")
    if args.size:
        size, density = SIZES[args.size]
        p.sh(f"wm size {size}; wm density {density}")
        if last_number(p.sh("wm size")) != size or last_number(p.sh("wm density")) != str(density):
            wrong.append(f"size: wanted {size} with {density}, the phone says {p.sh('wm size; wm density')!r}")
    if args.letters:
        p.sh(f"settings put system font_scale {args.letters}")
        if p.sh("settings get system font_scale") != args.letters:
            wrong.append(f"letters: wanted {args.letters}, the phone says {p.sh('settings get system font_scale')!r}")
    if args.navigation:
        name = NAVIGATION[args.navigation]
        p.sh(f"cmd overlay enable-exclusive --category {name}")
        if not p.until(30, lambda: is_on(p.sh("cmd overlay list"), name)):
            wrong.append(f"navigation: this phone has no {args.navigation}. Swipes came with Android 10")
    if args.animations:
        number = "0" if args.animations == "off" else "1"
        for scale in SCALES:
            p.sh(f"settings put global {scale} {number}")
        if any(p.sh(f"settings get global {scale}") != number for scale in SCALES):
            wrong.append(f"animations: the phone doesn't switch them {args.animations}")
    if args.airplane:
        p.sh(f"cmd connectivity airplane-mode {'enable' if args.airplane == 'on' else 'disable'}")
        number = "1" if args.airplane == "on" else "0"
        # Nothing may get out any more, whatever the switch says.
        reached = "1 received" in p.sh("ping -c 1 -W 3 8.8.8.8")
        if p.sh("settings get global airplane_mode_on") != number or (args.airplane == "on" and reached):
            wrong.append(f"airplane: the phone doesn't switch it {args.airplane}")
    return wrong


def settled(p):
    """A new Android says that it has started, and then its heart stops and starts anew. Whatever is done meanwhile gets lost."""
    if int(re.sub(r"\D", "", p.sh("getprop ro.build.version.sdk")) or 0) < 37:
        return
    last, since, end = None, time.time(), time.time() + 240
    while time.time() < end:
        heart = p.sh("pidof system_server").strip()
        if heart != last or not heart:
            print(f"the heart of Android is {heart or 'not there'}", flush=True)
            last, since = heart, time.time()
        if heart and time.time() - since > 90 and "found" in p.sh("service check package").replace("not found", ""):
            return
        time.sleep(3)
    # Whoever reads this wants to know why, and nothing after this can work.
    print(p.sh("logcat -d -b all | grep -E ' F |FATAL|Watchdog|received signal|exited with|process .* exited|SYSTEM_SERVER' | cut -c1-220 | tail -80"))
    sys.exit("This phone never comes to rest")


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--size", choices=["", *SIZES], default="", help="small is 320 dp wide, tablet 800 dp")
    parser.add_argument("--letters", default="", help="1.3, 2.0 and so on")
    parser.add_argument("--navigation", choices=["", *NAVIGATION], default="")
    parser.add_argument("--language", default="", help="of the whole phone, like ru-RU. he-IL is written from right to left. Needs adb root")
    parser.add_argument("--animations", choices=["", "on", "off"], default="")
    parser.add_argument("--airplane", choices=["", "on", "off"], default="", help="since Android 11")
    args = parser.parse_args()
    if args.letters and not re.fullmatch(r"\d\.\d+", args.letters):
        parser.error("letters look like 2.0")
    if args.language and not re.fullmatch(r"[a-z]{2,3}-[A-Z]{2}", args.language):
        parser.error("a language looks like he-IL")
    p = Phone()
    settled(p)
    wrong = dress(p, args)
    print(f"API {p.sh('getprop ro.build.version.sdk')}, {p.sh('wm size; wm density')!r}, {p.sh('am get-config').splitlines()[:1]}, "
          f"memory {p.sh('head -1 /proc/meminfo')}")
    for w in wrong:
        print(f"The phone didn't take it. {w}", file=sys.stderr)
    sys.exit(1 if wrong else 0)


if __name__ == "__main__":
    main()
