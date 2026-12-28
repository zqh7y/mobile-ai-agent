"""Our app is gone for a while: the phone restarts, the app is updated, or something switches its service off.

    ./gradlew :app:assembleDebug :gym:assembleDebug
    python tools/away-test.py --install
    python tools/away-test.py --only restart-early,restart-late-pin
    python tools/away-test.py --only force-stop,crash --moments run

Needs a virtual phone that is running, with the settings and the lock screen of a real one (google_apis, not aosp_atd). A real
phone is never touched. Killing the app is another script: tools/killed-test.py.

Times. A task has a time, and until then the app goes away:
  restart-early       the phone restarts long before the time. The alarm is there again, and the task runs on time
  restart-late        the phone is off at that time. Afterwards the app asks. It goes off a few seconds before, and the script
                      measures from when to when. If the time isn't in between, nothing was tested, and that is red
  restart-early-pin   both once more on a phone with a PIN. Before it is typed nothing of ours is there
  restart-late-pin
  pin                 no restart: the phone is locked with a PIN at that time. The question comes when the PIN was typed
  update              the app is installed over itself. The alarm is there again, and the task runs on time

Ways to be switched off. Each of them at three moments: "quiet", in the middle of a "show" and of a "run":
  switch              the switch in the settings (by finger: SwitchOffTest)
  force-stop          "Force stop" in the settings
  crash               the app crashes
  over                the app is installed over itself
  saver               battery saver. The service has to stay on
  restricted          an app that came as a file, Android 13 and later: the app says why the switch stays grey (quiet only)
  protected           Advanced Protection, Android 16 and later: the app says so (quiet only)

Afterwards nothing of ours may be left on the screen, nothing more is pressed, and the service is back by itself or the app says
that it is off. A show that was cut off is kept as far as it came, and the app says so, or the app says that it has to be shown
again. That the app is off says nothing about the show. What this phone doesn't have is called "not tried", never right, and a
round in which nothing could be tried is red. The battery helpers of the makers (Xiaomi, Samsung
and others) can't be tried on any virtual phone.

Every try writes one line of JSON to build/away/away.jsonl and leaves pictures. The table goes to docs/bench and says for each
try what really happened. This script itself is tried without a phone: python tools/try-away-test.py
"""
import argparse
import importlib.util
import json
import os
import random
import re
import subprocess
import sys
import time
from datetime import date, datetime, timezone
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent


def killed_test():
    """The hands and eyes are the same as there. A name with a hyphen can't be imported the usual way."""
    spec = importlib.util.spec_from_file_location("killed_test", ROOT / "tools/killed-test.py")
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


killed = killed_test()
APP, GYM, Trouble = killed.APP, killed.GYM, killed.Trouble
OUT = killed.OUT = ROOT / "build/away"
PIN = "2580"
LATE_APK = "/data/local/tmp/showonce.apk"
TIMES = ["restart-early", "restart-late", "restart-early-pin", "restart-late-pin", "pin", "update"]
WAYS = ["switch", "force-stop", "crash", "over", "saver", "restricted", "protected"]
MOMENTS = ["quiet", "show", "run"]
QUIET_ONLY = ("restricted", "protected")


class NotHere(Exception):
    """This phone doesn't have it. That says nothing about the app."""


def alarms_in(dump):
    """When Android will wake our app, in seconds since 1970. The same alarm stands there more than once."""
    found = re.findall(rf"Alarm\{{\S+ type \d+ (?:origWhen|when) (\d{{12,14}})\b[^\n]*\b{re.escape(APP)}\}}", dump)
    return sorted({int(when) // 1000 for when in found})


def locked_in(dump):
    """Is the phone of the user in front locked? None when it doesn't say."""
    current = [line for line in dump.splitlines() if "(current)" in line and "deviceLocked=" in line]
    return "deviceLocked=1" in current[0] if current else None


def saves_in(dump):
    """Is the battery saver on? Android 8 writes it into one line, later ones have a part of their own for it."""
    return bool(re.search(r"mLowPowerModeEnabled=true|Battery saver state machine:\s*\n\s*Enabled=true", dump))


def clock(at):
    return datetime.fromtimestamp(at, timezone.utc).strftime("%H:%M:%S")


class Phone(killed.Phone):
    def __init__(self, serial, patience):
        super().__init__(serial, patience)
        self.api = int(self.sh("getprop ro.build.version.sdk").strip())
        self.has_pin = False
        self.follower = None

    def alarms(self):
        return alarms_in(self.sh("dumpsys alarm"))

    def locked(self):
        said = locked_in(self.sh("dumpsys trust"))
        if said is None:
            raise Trouble("this phone doesn't tell whether it is locked")
        return said

    def set_pin(self):
        said = self.sh(f"locksettings set-pin {PIN}")
        if "old credential" in said:
            # A try that broke off left its PIN behind.
            self.sh(f"locksettings clear --old {PIN}")
            said = self.sh(f"locksettings set-pin {PIN}")
        if "set to" not in said:
            raise Trouble(f"this phone takes no PIN: {said.strip()[:200]}")
        self.has_pin = True

    def clear_pin(self):
        if self.has_pin:
            self.sh(f"locksettings clear --old {PIN}")
            self.has_pin = False

    def wake(self):
        """Only the light. Whoever has a PIN still has to type it."""
        self.sh("input keyevent KEYCODE_WAKEUP")

    def unlock(self):
        self.wake()
        self.sh("wm dismiss-keyguard")
        if not self.has_pin:
            return
        time.sleep(3 * self.patience)
        self.sh(f"input text {PIN}; input keyevent KEYCODE_ENTER")
        if not self.until(30, lambda: not self.locked()):
            raise Trouble("the PIN doesn't open the phone")

    def restart(self):
        """@return the last moment it still answered, and the last one at which its start wasn't over yet. By its own clock."""
        before = self.sh("cat /proc/sys/kernel/random/boot_id").strip()
        ahead = self.now() - time.time()
        self.stop_following()
        self.sh("setprop persist.logd.size 8M")
        self.run("-s", self.serial, "reboot")
        there = unfinished = time.time()

        def is_new():
            nonlocal there, unfinished
            asked = time.time()
            try:
                now = self.run("-s", self.serial, "shell", "cat /proc/sys/kernel/random/boot_id", seconds=20).strip()
            except Trouble:
                now = ""
            if now == before:
                there = time.time()
            elif re.fullmatch(r"[0-9a-f-]{36}", now):
                return True
            unfinished = asked
            return False

        def is_ready():
            nonlocal unfinished
            asked = time.time()
            if self.sh("getprop sys.boot_completed").strip() == "1":
                return True
            unfinished = asked
            return False

        if not self.until(300, is_new, pause=1):
            raise Trouble("the phone doesn't come back after the restart")
        # The start of a phone writes so much that our line would be gone before it is over.
        self.sh("logcat -G 8M")
        self.listen()
        if not self.until(300, is_ready, pause=1):
            raise Trouble("the phone doesn't finish its start")
        self.sh("logcat -G 8M")
        self.listen_on()
        if abs(self.now() - time.time() - ahead) > 5:
            raise Trouble("the clock of the phone is another one after the restart, so nobody knows when it was off")
        # The phone only tells whole seconds, so it may be one later there.
        return there + ahead + 1, unfinished + ahead

    def listen_on(self):
        """Android 17 loses our line while it starts. As long as nothing was pressed before that, a new one is as good."""
        lines = super().lines()
        if self.first not in lines:
            if any(line.startswith("{") for line in lines):
                raise Trouble("the log lost our line, and the practice app wrote something before that")
            print("our line got lost while the phone started", flush=True)
            self.listen()
        # It may lose this one, too, as long as it isn't done with its start.
        for _ in range(5):
            self.follow()
            heard = self.lines()
            if self.first in heard:
                return
            if any(line.startswith("{") for line in heard):
                raise Trouble("the log lost our line, and the practice app wrote something before that")
            print("our line got lost once more", flush=True)
            self.listen()
        raise Trouble("the log of the phone keeps losing our line")

    def follow(self):
        """It also throws its log away a while after the start. So everything is written down here as it comes."""
        self.stop_following()
        self.heard = OUT / "heard.txt"
        with open(self.heard, "wb") as f:
            self.follower = subprocess.Popen([self.adb, "-s", self.serial, "shell", "logcat -v raw -s GYM:I"], stdout=f, stderr=subprocess.DEVNULL)

    def stop_following(self):
        if self.follower:
            self.follower.kill()
            self.follower.wait()
            self.follower = None

    def lines(self):
        if not self.follower:
            return super().lines()
        # Our own line needs a moment to get here.
        self.until(10, lambda: self.first in self.written() or self.follower.poll() is not None, pause=0.1)
        lines = self.written()
        if self.follower.poll() is not None:
            raise Trouble(f"the phone stopped telling its log after {len(lines)} lines")
        return lines

    def written(self):
        """The last line may be only half there."""
        return self.heard.read_text(encoding="utf-8", errors="replace").replace("\r", "").split("\n")[:-1]

    def install_over(self):
        said = self.run("-s", self.serial, "install", "-r", "-t", "-g", str(ROOT / "app/build/outputs/apk/debug/app-debug.apk"), seconds=900)
        if "Success" not in said:
            raise Trouble(f"the app can't be installed over itself: {said.strip()[-200:]}")

    def open_app(self):
        self.sh(f"am start -n {APP}/.MainActivity")
        if not self.until(60, self.pid, pause=1):
            raise Trouble("the app doesn't start any more")
        time.sleep(6 * self.patience)

    def switch_off(self):
        self.sh("settings delete secure enabled_accessibility_services")

    def on_again(self):
        """After a crash Android only starts it anew when the switch goes off and on."""
        self.unlock()
        if self.pid() and self.say()["on"]:
            return
        self.switch_off()
        time.sleep(2)
        self.switch_on()


class Away(killed.Try):
    """One way to be gone, from the beginning to the last look."""

    def __init__(self, phone, state, moment, number, minutes):
        super().__init__(phone, state, number, random.Random(number))
        self.moment, self.minutes = moment, minutes
        self.facts = {"state": state, "moment": moment, "try": number, "api": phone.api}

    def picture(self, what):
        self.p.picture(f"{self.state}-{self.moment}-{self.number}-{what}")

    def play(self):
        p = self.p
        p.on_again()
        p.home()
        began = p.now()
        if self.state in TIMES:
            self.timed()
        else:
            self.switched()
        crashes = p.crashes(began)
        if crashes and self.state != "crash":
            self.fault(f"it crashed: {crashes}")
        return self.facts | {"faults": self.faults}

    def ready(self, name):
        """A task that ran before, in an app that knows that its switch is on."""
        task = self.keep(name)
        self.p.open_app()
        screen, _ = self.SHOWN[name]
        self.p.open(screen)
        self.p.home()
        self.p_before = self.p.say()
        return task

    # ---- Times ---------------------------------------------------------------------------------------------------------------

    def plan(self, task, minutes):
        """@return when it is, in seconds since 1970."""
        p = self.p
        # Not at the end of a minute, or the app would count from the next one.
        while p.now() % 60 > 45:
            time.sleep(2)
        at = (int(p.now()) // 60 + minutes) * 60
        p.sh(f"run-as {APP} rm -f {killed.DOOR}/planned.txt")
        p.door("plan", id=task, minutes=minutes)
        said = p.until(30, lambda: p.note("planned.txt"))
        if not said or "saved=true" not in said:
            raise Trouble(f"the time can't be set: {said}")
        self.facts["planned"] = clock(at)
        # Only the next alarm is with Android. One that is left from the case before may come first.
        if not p.until(90, lambda: self.has_alarm(at)):
            raise Trouble(f"there is no alarm even before anything happened. Planned for {at}, Android has {p.alarms()}")
        return at

    def has_alarm(self, at):
        return any(abs(a - at) <= 90 for a in self.p.alarms())

    def wait_for(self, at):
        while self.p.now() < at:
            time.sleep(2)

    def alarm_is_back(self, at):
        began = time.time()
        if self.p.until(120, lambda: self.has_alarm(at), pause=2):
            self.facts["alarmAfter"] = round(time.time() - began, 1)
        else:
            self.fault(f"no alarm is planned any more: it should be at {at}, Android has {self.p.alarms()}")

    def nothing_yet(self, seconds):
        """Nothing of ours is seen or pressed as long as nobody typed the PIN."""
        p = self.p
        end = time.time() + seconds
        while time.time() < end:
            if not p.locked():
                raise Trouble("the phone is open, but nobody typed the PIN")
            if p.windows():
                return self.fault(f"windows of ours before the PIN was typed: {p.windows()}")
            if p.gym("press"):
                return self.fault("something was pressed before the PIN was typed")
            time.sleep(1)
        return None

    def runs_on_time(self, at):
        p = self.p
        # It counts down for ten seconds, and a slow phone needs a while for the way to the button.
        self.wait_for(at - 5)
        if p.gym("press"):
            return self.fault("it ran before its time")
        if not p.until(120, lambda: p.gym("press"), pause=1):
            self.picture("silent")
            return self.fault(f"its time came and it didn't run. Our windows: {p.windows()}, the chat: {self.words()}")
        self.facts["ranAfter"] = round(p.now() - at)
        time.sleep(15 * p.patience)
        pressed = [e["id"] for e in p.gym("press")]
        if len(pressed) != 1:
            self.fault(f"one press was right, it was {pressed}")
        return None

    def asks(self):
        """A window of ours that stays, and nothing is pressed: that is the question. A countdown would press after ten seconds."""
        p = self.p
        if p.gym("press"):
            return self.fault("its time was long over, and it ran without asking")
        if not p.until(120, p.windows, pause=1):
            self.picture("silent")
            return self.fault(f"nobody asks about the time that passed. The chat: {self.words()}")
        time.sleep(20)
        self.picture("asks")
        if p.gym("press"):
            self.fault("its time was long over, and it ran without asking")
        elif not p.windows():
            self.fault("the question went away by itself")
        else:
            self.facts["asks"] = True
        return None

    def off_and_on(self, at, late):
        """@return when the phone was there again."""
        gone, back = self.p.restart()
        self.facts["off"] = f"{clock(gone)} to {clock(back)}"
        if late and not gone < at < back:
            raise Trouble(f"the phone wasn't off at {clock(at)}, only from {self.facts['off']}, so this says nothing about a time that passes "
                          "while it is off. A slow phone needs more --patience")
        if not late and self.p.now() > at - 30:
            raise Trouble(f"the restart took too long for a time in {self.minutes} minutes. Take more with --minutes")
        return back

    def words(self):
        return [killed.said(m) for m in self.new_messages(self.p.say())]

    def timed(self):
        p = self.p
        with_pin = self.state.endswith("pin")
        late = "late" in self.state or self.state == "pin"
        task = self.ready("online")
        if with_pin:
            p.set_pin()
        at = self.plan(task, 2 if late else self.minutes)
        back = None
        if self.state == "update":
            p.listen()
            p.install_over()
            self.facts["updated"] = clock(p.now())
            if p.now() > at - 30:
                raise Trouble(f"the update took too long for a time in {self.minutes} minutes. Take more with --minutes")
        elif self.state == "pin":
            p.listen()
            p.sh("input keyevent KEYCODE_SLEEP")
            if not p.until(30, p.locked, pause=1):
                raise Trouble("the phone doesn't lock itself")
            self.facts["locked"] = clock(p.now())
            if p.now() >= at:
                raise Trouble("the phone was locked only after the time, so this says nothing about a locked phone")
        else:
            if late:
                # A phone can be back within half a minute. So it goes off right before the time and not when the time is set.
                self.wait_for(at - 15 * p.patience)
            back = self.off_and_on(at, late)
        if late:
            # Later than a minute is late, and then it has to ask.
            self.wait_for(at + 75)
            if back and not with_pin and back < at + 60 and p.gym("press"):
                raise Trouble(f"the phone was back {round(back - at)} s after the time and not locked, so the task could still run on time. "
                              "That says nothing about a time that is long over")
        if with_pin:
            p.wake()
            self.nothing_yet(15)
            self.picture("locked")
        p.unlock()
        p.home()
        if late:
            self.asks()
        else:
            self.alarm_is_back(at)
            self.runs_on_time(at)
        now = p.say()
        if not now["on"]:
            self.fault("our service isn't back")
        if now["opening"] != "FINE":
            self.fault(f"the file opens as {now['opening']}")
        self.facts["says"] = self.words()

    # ---- Switched off --------------------------------------------------------------------------------------------------------

    def switched(self):
        p = self.p
        self.can_be_tried()
        task = self.ready("tabs" if self.moment == "run" else "online")
        p.listen()
        if self.moment == "show":
            p.door("tell", what="show")
            if not p.until(60, p.windows):
                raise Trouble("the red frame doesn't come")
            p.open("tabs")
            time.sleep(3 * p.patience)
            p.press("tabs.week")
            if p.say()["doing"] != "WATCHING":
                raise Trouble("the show was over before anything was switched off")
        if self.moment == "run":
            self.runs(task)
            if not p.until(90, lambda: p.gym("press"), pause=0.1):
                raise Trouble("the run doesn't press anything")
        old = p.pid()
        {"switch": p.switch_off, "force-stop": lambda: p.sh(f"am force-stop {APP}"), "crash": self.crash, "over": p.install_over,
         "saver": self.saver, "restricted": self.restricted, "protected": self.protected}[self.state]()
        if self.state == "saver":
            return self.stays()
        if self.state in ("force-stop", "over") and not p.until(20, lambda: p.pid() != old, pause=0.2):
            raise Trouble("the app went on as if nothing had happened")
        gone = time.time()
        # The last press may have been on its way.
        time.sleep(1)
        pressed = len(p.gym("press"))
        if self.moment != "quiet":
            self.facts["pressed"] = pressed
        if self.state in QUIET_ONLY:
            return self.says_why()
        self.comes_back_or_says(gone, pressed)
        return None

    def can_be_tried(self):
        needs = {"restricted": 33, "protected": 36}.get(self.state, 0)
        if self.p.api < needs:
            raise NotHere(f"this came with API {needs}, the phone has {self.p.api}")

    def crash(self):
        self.p.sh("settings put global hide_error_dialogs 1")
        old = self.p.pid()
        self.p.sh(f"am crash {APP}")
        if not self.p.until(20, lambda: self.p.pid() != old, pause=0.2):
            raise NotHere("this phone doesn't let the app crash from outside")

    def comes_back_or_says(self, gone, pressed):
        p = self.p
        # Its process may be there again already, but this is over.
        if self.state in ("switch", "force-stop") and not p.until(15, lambda: not p.windows()):
            self.fault(f"windows are left: {p.windows()}")
        self.picture("gone")
        # Nobody asks the app before it is back by itself. That question alone would start it.
        if p.until(90 if self.state != "force-stop" else 10, p.pid, pause=1):
            self.facts["processAfter"] = round(time.time() - gone, 1)
        else:
            self.facts["processAfter"] = "never"
        time.sleep(10)
        if p.windows():
            self.fault(f"windows are left: {p.windows()}")
        p.open_app()
        self.picture("opened")
        now = p.say()
        words = [killed.said(m) for m in self.new_messages(now)]
        self.facts.update(on=now["on"], says=words)
        if not now["on"] and "SWITCHED_OFF" not in words:
            self.fault(f"it is off, and the app doesn't say it, only {words}")
        if self.state == "switch" and now["on"]:
            raise Trouble("the switch was taken away, but the service is still there")
        if self.moment == "run" and {"FINISHED", "FINISHED_MINUTES"} & set(words):
            raise Trouble("the run was finished before it could be cut off")
        if self.moment == "run" and not {"CUT_SHORT", "STOPPED"} & set(words) and not any(self.tells(m) for m in self.new_messages(now)):
            self.fault(f"the run broke off, and nobody says it, only {words}")
        more = p.gym("press")[pressed:]
        if more:
            self.fault(f"{len(more)} presses after it was switched off")
        # The last one, because the app may have to be switched on again for it.
        if self.moment == "show":
            self.what_became_of_the_show(now, words)

    def what_became_of_the_show(self, now, words):
        """That the app is switched off says nothing about what was shown until then."""
        said = self.of_the_show(now, words)
        if not said and not now["on"]:
            self.p.on_again()
            self.p.open_app()
            later = self.p.say()
            all_words = [killed.said(m) for m in self.new_messages(later)]
            if self.of_the_show(later, all_words):
                self.facts["show"] = "lost without a word until the app was on again"
                return self.fault(f"the show is lost, and the app says it only after it was switched on again. Before that only {words}")
            words = all_words
        self.facts["show"] = said or "lost without a word"
        if not said:
            self.fault(f"the show is lost, and nobody says it, only {words}")
        return None

    def of_the_show(self, now, words):
        """@return what became of it, or None when the app doesn't say it."""
        was = {t["id"] for t in self.p_before["tasks"]}
        new = [t for t in now["tasks"] if t["id"] not in was]
        self.mine += [t["id"] for t in new if t["id"] not in self.mine]
        steps = [s for t in new for s in t["steps"] if s["kind"] not in ("OPEN_APP", "HOME")]
        if steps and "CUT_OFF" in words:
            return f"kept with {len(steps)} pressed, and the app says so"
        return "lost, and the app says so" if not new and "SHOW_BROKE" in words else None

    def saver(self):
        p = self.p
        p.sh("dumpsys battery unplug; settings put global low_power 1")
        if not p.until(20, lambda: saves_in(p.sh("dumpsys power"))):
            raise NotHere("the battery saver of this phone can't be switched on from outside")

    def stays(self):
        p = self.p
        time.sleep(20)
        self.picture("saver")
        if not p.pid():
            self.fault("battery saver ended the app")
        elif not p.say()["on"]:
            self.fault("battery saver switched the service off")
        if self.moment == "show" and not p.windows():
            self.fault("battery saver ended the show")
        if self.moment == "run":
            if not p.until(120, lambda: len(p.gym("press")) >= 9, pause=2):
                self.fault(f"the run stopped after {len(p.gym('press'))} of 9 presses. The chat: {self.words()}")
        self.facts["on"] = bool(p.pid()) and p.say()["on"]

    def restricted(self):
        """Installed once more, as if it had come as a file from the internet."""
        p = self.p
        p.switch_off()
        said = p.run("-s", p.serial, "push", str(ROOT / "app/build/outputs/apk/debug/app-debug.apk"), LATE_APK, seconds=600)
        # 4 is PACKAGE_SOURCE_DOWNLOADED_FILE.
        said += p.sh(f"pm install -r -t -g --package-source 4 {LATE_APK}; rm -f {LATE_APK}", seconds=900)
        if "Success" not in said:
            raise NotHere(f"this phone can't install it as a file: {said.strip()[-200:]}")

    def protected(self):
        p = self.p
        p.switch_off()
        said = p.sh("cmd advanced_protection set-protection-enabled true")
        now = p.sh("cmd advanced_protection is-protection-enabled")
        if "true" not in now.lower():
            raise NotHere(f"Advanced Protection can't be switched on from outside: {said.strip()[:120]} {now.strip()[:120]}")

    def says_why(self):
        """He wants to turn it on, the phone doesn't let him, he comes back."""
        p = self.p
        p.open_app()
        if "SWITCHED_OFF" not in self.words():
            self.fault(f"it is off, and the app doesn't say it, only {self.words()}")
        p.door("tell", what="choose", text="TURN_ON")
        time.sleep(4 * p.patience)
        p.home()
        p.open_app()
        self.picture("why")
        words = self.words()
        self.facts.update(on=p.say()["on"], says=words)
        wanted = self.state.upper()
        if wanted not in words:
            self.fault(f"the app doesn't say why it can't be turned on, only {words}")

    # ---- Afterwards ----------------------------------------------------------------------------------------------------------

    def tidy(self):
        p = self.p
        try:
            p.unlock()
        finally:
            p.clear_pin()
        if self.state == "protected" and p.api >= 36:
            p.sh("cmd advanced_protection set-protection-enabled false")
        if self.state == "saver":
            p.sh("settings put global low_power 0; dumpsys battery reset")
        if self.state == "restricted" and p.api >= 33:
            p.install_over()
        p.on_again()
        super().tidy()


def is_right(line):
    return not line.get("faults") and "trouble" not in line and "notHere" not in line


def really(line):
    """What happened in this try, as far as it was measured."""
    names = {"planned": "its time {} UTC", "off": "phone off {}", "locked": "locked since {}", "updated": "updated until {}",
             "alarmAfter": "alarm there after {} s", "ranAfter": "ran {} s after its time",
             "show": "show {}", "pressed": "{} presses before"}
    said = [text.format(line[key]) for key, text in names.items() if key in line]
    if "processAfter" in line:
        said.append("its process didn't come back by itself" if line["processAfter"] == "never" else f"a process there after {line['processAfter']} s")
    return ", ".join(said + (["asked"] if line.get("asks") else [])) or "nothing"


def table(lines):
    rows = ["| what | moment | tries | right | not tried | service afterwards | what really happened | what was wrong |", "|---|---|---|---|---|---|---|---|"]
    for key in dict.fromkeys((line["state"], line["moment"]) for line in lines):
        of = [line for line in lines if (line["state"], line["moment"]) == key]
        skipped = [line for line in of if "notHere" in line]
        right = [line for line in of if is_right(line)]
        wrong = sorted({f for line in of for f in line.get("faults", [])} | {f"couldn't be tried: {line['trouble']}" for line in of if "trouble" in line}
                       | {f"not tried: {line['notHere']}" for line in skipped})
        on = "/".join(sorted({"on" if line["on"] else "off" for line in of if "on" in line}))
        said = "<br>".join(w.replace("|", "/").replace("\n", " ") for w in wrong)
        happened = "<br>".join(dict.fromkeys(really(line) for line in of))
        rows.append(f"| {key[0]} | {key[1]} | {len(of)} | {len(right)} | {len(skipped)} | {on} | {happened} | {said} |")
    return "\n".join(rows)


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--times", type=int, default=1, help="how often each one is tried")
    parser.add_argument("--only", help=f"some of {','.join(TIMES + WAYS)}, or times, or ways")
    parser.add_argument("--moments", default=",".join(MOMENTS), help="for the ways to be switched off")
    parser.add_argument("--minutes", type=int, default=6, help="how far away a time is that has to survive a restart")
    parser.add_argument("--patience", type=float, default=2.0, help="1 for a fast phone, 2 or more for one without a processor of its own")
    parser.add_argument("--install", action="store_true", help="installs both apps first")
    args = parser.parse_args()
    groups = {"times": TIMES, "ways": WAYS}
    wanted = [s for name in (args.only or "times,ways").split(",") for s in groups.get(name, [name])]
    moments = args.moments.split(",")
    unknown = [s for s in wanted if s not in TIMES + WAYS] + [m for m in moments if m not in MOMENTS]
    if unknown:
        parser.error(f"there is no {', '.join(unknown)}")
    plan = [(s, m) for s in wanted for m in (["-"] if s in TIMES else ["quiet"] if s in QUIET_ONLY else moments)]
    phone = Phone(os.environ.get("ANDROID_SERIAL"), args.patience)
    lock = ROOT / "build" / ("emulator.lock" if phone.serial == "emulator-5554" else f"{phone.serial}.lock")
    if lock.exists() and time.time() - lock.stat().st_mtime < 3 * 3600:
        sys.exit(f'Somebody uses the virtual phone: "{lock.read_text().strip()}". If nobody does, delete {lock}')
    OUT.mkdir(parents=True, exist_ok=True)
    lock.write_text("away-test\n")
    lines = []
    try:
        if args.install:
            phone.install()
        phone.sh("logcat -G 8M; settings put system screen_off_timeout 1800000")
        phone.on_again()
        print("Shown once by hand:")
        for name in ["online"] + (["tabs"] if any(m == "run" for _, m in plan) else []):
            screen, way = Away.SHOWN[name]
            phone.learn(name, screen, *way)
        for number in range(1, args.times + 1):
            for state, moment in plan:
                began = time.time()
                one = Away(phone, state, moment, number, args.minutes)
                try:
                    line = one.play()
                except NotHere as e:
                    line = one.facts | {"faults": one.faults, "notHere": str(e)}
                except Trouble as e:
                    line = one.facts | {"faults": one.faults, "trouble": str(e)}
                    one.picture("trouble")
                try:
                    one.tidy()
                except Trouble as e:
                    line["trouble"] = f"{line.get('trouble', '')} and afterwards: {e}".removeprefix(" and ")
                line["seconds"] = round(time.time() - began)
                lines.append(line)
                print(json.dumps(line, ensure_ascii=False), flush=True)
                with open(OUT / "away.jsonl", "a", encoding="utf-8") as f:
                    f.write(json.dumps(line, ensure_ascii=False) + "\n")
    finally:
        phone.stop_following()
        lock.unlink(missing_ok=True)
        if lines:
            print("\n" + table(lines))
            page = ROOT / "docs/bench" / f"{date.today()}-away-api{phone.api}.md"
            page.parent.mkdir(parents=True, exist_ok=True)
            page.write_text(f"# Our app was gone for a while   {date.today()}   API {phone.api}\n\n`tools/away-test.py` says what each line means.\n\n"
                            f"{table(lines)}\n", encoding="utf-8")
    if not any(map(is_right, lines)):
        sys.exit("Nothing was right, or nothing could be tried")
    sys.exit(1 if any(line.get("faults") or "trouble" in line for line in lines) else 0)


if __name__ == "__main__":
    main()
