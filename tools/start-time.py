"""How long our app needs to start when nothing of it is there yet (goal: 900 ms).

    python tools/start-time.py [how often, 10 if nothing is said]

Needs a virtual phone that is running, with the app on it. The finished build is the one that counts, the debug build is
slower. Android ends the app before every start, so the service is switched off for that time and on again afterwards.
"""
import os
import re
import subprocess
import sys
import time

APP = "com.zqh7y.showonce"
SERVICE = f"{APP}/{APP}.service.ShowOnceService"
LIMIT = 900


def adb(*words):
    home = os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT")
    program = os.path.join(home, "platform-tools", "adb") if home else "adb"
    return subprocess.run([program, *words], capture_output=True, text=True, timeout=120).stdout.replace("\r", "")


def main():
    times = int(sys.argv[1]) if len(sys.argv) > 1 else 10
    wanted = os.environ.get("ANDROID_SERIAL")
    running = [line.split("\t")[0] for line in adb("devices").splitlines() if re.match(r"emulator-\d+\tdevice", line)]
    fits = [r for r in running if wanted in (None, r)]
    if not fits:
        sys.exit("No virtual phone is running. Start one first (docs/ENV.md).")

    def sh(command):
        return adb("-s", fits[0], "shell", command)

    was_on = SERVICE in sh("settings get secure enabled_accessibility_services")
    if was_on:
        sh("settings delete secure enabled_accessibility_services")
        time.sleep(3)
    took = []
    try:
        for i in range(times + 1):
            sh(f"input keyevent KEYCODE_HOME; am force-stop {APP}")
            time.sleep(3)
            said = sh(f"am start -S -W -n {APP}/.MainActivity")
            number = re.search(r"TotalTime: (\d+)", said)
            if not number:
                sys.exit(f"The app doesn't start: {said.strip()[-300:]}")
            # The first one after an installation also has to get its letters and pictures from the disk.
            if i > 0:
                took.append(int(number.group(1)))
                print(f"{i}: {took[-1]} ms")
    finally:
        if was_on:
            sh(f"settings put secure enabled_accessibility_services {SERVICE}; settings put secure accessibility_enabled 1")
    took.sort()
    middle = took[len(took) // 2]
    # Android's own number: until the first picture of the page is on the screen.
    print(f"cold start until the first picture: {middle} ms in the middle, {took[-1]} ms at worst, limit {LIMIT} ms, {'met' if middle <= LIMIT else 'MISSED'}")


if __name__ == "__main__":
    main()
