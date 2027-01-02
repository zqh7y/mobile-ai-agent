"""The finished app, as people get it: installed on a virtual phone, started, turned on, one task shown and run on the next day.

    ./gradlew :app:assembleRelease :gym:assembleDebug
    python tools/finished-test.py

With the word "own" it takes the version that keeps the last runs on the phone (:app:assembleOwn), and looks at its page, too.

Everything else is tested on the debug build. This one is smaller and has no door for tests, so a mistake in making it small
shows only here. It is signed with the test key of this computer. Pictures and the log are put into build/finished.
"""
import base64
import json
import os
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "build/finished"
APP, GYM = "com.zqh7y.showonce", "com.zqh7y.showonce.gym"
SERVICE = f"{APP}/{APP}.service.ShowOnceService"
OWN = "own" in sys.argv[1:]
KIND = "own" if OWN else "release"
SDK = Path(os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT") or "")


def run(*words, seconds=300, raw=False):
    r = subprocess.run([str(w) for w in words], capture_output=True, timeout=seconds)
    return r.stdout if raw else (r.stdout + r.stderr).decode("utf-8", "replace").replace("\r", "")


def adb(*words, **more):
    return run(SDK / "platform-tools/adb", *words, **more)


def sh(command, **more):
    return adb("shell", command, **more)


def texts():
    """The words of the app, by their names."""
    found = {}
    for file in [*ROOT.glob("app/src/main/res/values/*.xml"), *ROOT.glob("app/src/own/res/values/*.xml"), *ROOT.glob("service/src/main/res/values/*.xml")]:
        for s in ET.parse(file).getroot().iter("string"):
            found[s.get("name")] = "".join(s.itertext()).replace("\\'", "'").replace("\\u00A0", "\u00a0")
    return found


def signed():
    tools = max((SDK / "build-tools").iterdir(), key=lambda p: [int(n) for n in re.findall(r"\d+", p.name)])
    apk = OUT / "app.apk"
    said = run(tools / "apksigner", "sign", "--ks", Path.home() / ".android/debug.keystore", "--ks-pass", "pass:android", "--out", apk,
               ROOT / f"app/build/outputs/apk/{KIND}/app-{KIND}-unsigned.apk")
    if not apk.exists():
        sys.exit(f"Couldn't sign the app: {said[-300:]}")
    return apk


def install(apk):
    said = adb("install", "-r", apk, seconds=900)
    if "Success" not in said:
        sys.exit(f"Couldn't install {apk}: {said[-300:]}")


def starts(when):
    print(f"{when}:\n{run(sys.executable, ROOT / 'tools/start-time.py', '6', seconds=900)}", flush=True)


def play(name, *orders):
    """Pictures are taken by the finger itself, between two orders."""
    packed = base64.b64encode(json.dumps(orders).encode()).decode()
    said = sh(f"am instrument -r -w -e orders {packed} {GYM}/.Fingers", seconds=1800)
    print(f"{name}:")
    for line in re.findall(r"INSTRUMENTATION_STATUS: did=(.*)", said):
        print(f"  {line}")
    if "INSTRUMENTATION_CODE: -1" not in said:
        sh("screencap -p /data/local/tmp/lost.png")
        sys.exit(f"{name}: it stopped there.\n{said[-1500:]}")


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    t = texts()
    install(signed())
    install(ROOT / "gym/build/outputs/apk/debug/gym-debug.apk")
    # A folder of its own: the pictures of the run before would be taken for new ones.
    sh("rm -rf /data/local/tmp/finished; mkdir -p /data/local/tmp/finished")
    starts("as it is installed")
    # A phone does this by itself after some days, while it is charging.
    sh(f"cmd package compile -m speed -f {APP}", seconds=600)
    starts("after the phone has prepared it")
    # The same phone with a page that has nothing but a few buttons, to know how slow this phone is.
    times = []
    for _ in range(6):
        said = sh(f"am force-stop {GYM}; sleep 2; am start -S -W -n {GYM}/.GymActivity --es screen tabs --es kit views")
        times += [int(n) for n in re.findall(r"TotalTime: (\d+)", said)]
    print(f"the practice app on this phone: {sorted(times)} ms")

    def picture(name):
        return ["shell", f"screencap -p /data/local/tmp/finished/{name}.png"]

    def gym():
        return ["shell", f"am start -W -n {GYM}/.GymActivity --es screen go_online --es kit views --ei seed 1 --es lang en"]

    ours = ["shell", f"am start -W -n {APP}/.MainActivity"]
    sees, presses = lambda n: ["sees", t[n]], lambda n: ["presses", t[n]]
    dot = lambda n: ["presses", t["page_dot"].replace("%1$d", str(n))]
    try:
        play(
            "first start", ours, sees("hello"), ["sees no", t["load_word"]], picture("1-hello"), presses("try_it"), sees("practice_ask"), dot(2), dot(3), dot(1),
            sees("practice_done"), presses("in_my_apps"), sees("disclosure_title"), picture("2-disclosure"), presses("agree"), ["wait", "5000"],
            ["shell", f"settings put secure enabled_accessibility_services {SERVICE}"], ["shell", "settings put secure accessibility_enabled 1"],
            sees("on_first"), picture("3-on"),
        )
        # The instrument lives inside of the practice app, so everything about one task is one play.
        sh("logcat -c")
        play(
            "one task", ours, presses("show_new"), ["sees", "0 steps"], gym(), ["sees", "1 step"], ["presses", "Go online"], ["sees", "2 steps"],
            picture("4-watching"), sees("choice_done"), presses("choice_done"), ["sees", "Got it. 2 steps"], picture("5-shown"), presses("ok"),
            sees("try_free"), picture("6-name"), ["shell", "log -t FINISHED begin"], gym(), ours, presses("choice_run"), sees("ok_q"),
            picture("7-tried"), presses("choice_yes"), sees("saved"), picture("8-saved"),
        )
        lines = sh("logcat -d -v raw -s GYM:I FINISHED:I").splitlines()
        after = lines[lines.index("begin"):] if "begin" in lines else []
        pressed = [e.get("id") for e in (json.loads(x) for x in after if x.startswith("{")) if e.get("e") == "press"]
        if pressed != ["shift.go"]:
            sys.exit(f"The wrong things were pressed: {pressed}")
        print("The finished app pressed the right button once, and nothing else.")
        if OWN:
            # What was kept can be looked at, and it can be saved as a file.
            play(
                "the last runs", ["shell", f"am start -W -n {APP}/.own.RunsActivity"], sees("own_title"), sees("own_what"),
                ["presses one with", "show done"], ["sees", "ends show DONE steps 2"], ["shell", "input keyevent BACK"], sees("own_what"),
                ["presses one with", "done Gym go online"], ["sees", "ends Done"], ["sees", "Go online"], ["sees", "does Open"],
                # What was pressed stands further down.
                ["shell", "input swipe 540 1700 540 800 900"], ["sees", "does Press"], presses("own_save"), ["wait", "3000"], picture("9-save"),
            )
        crash = sh("logcat -b crash -d")
        if APP + "," in crash:
            sys.exit(f"It crashed:\n{crash[-2000:]}")
    finally:
        adb("pull", "/data/local/tmp/finished/.", OUT)
        adb("pull", "/data/local/tmp/lost.png", OUT)
        (OUT / "log.txt").write_text(sh("logcat -d -t 5000"), encoding="utf-8")
        print(f"size: {(OUT / 'app.apk').stat().st_size / 1024 / 1024:.1f} MB")


if __name__ == "__main__":
    main()
