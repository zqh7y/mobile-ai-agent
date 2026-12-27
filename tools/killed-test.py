"""Android ends our app in the worst moments, and nothing may be lost.

    ./gradlew :app:assembleDebug :gym:assembleDebug
    python tools/killed-test.py --install
    python tools/killed-test.py --only before,after --times 5

Needs a virtual phone that is running. A real phone is never touched. This can't be a test inside the phone: those live in the
process of our app and would end together with it. So everything is judged from outside: by the log of the practice app, the
phone's lists of windows and processes, and what stands in our own file after the restart.

The process is really killed (kill -9), as Android does it when it needs the memory. The moments right before and right after a
message are too short for a command from here, so there the app ends itself in the same way (TestDoor, only in the debug build).

Every try writes one line of JSON to build/killed/killed.jsonl and leaves two pictures, one from before and one from after. The
tasks this test makes are deleted again, all others stay and have to be there at the end.
"""
import argparse
import json
import os
import random
import re
import subprocess
import sys
import time
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
APP = "com.zqh7y.showonce"
GYM = APP + ".gym"
SERVICE = f"{APP}/{APP}.service.ShowOnceService"
DOOR = "files/door"
OUT = ROOT / "build/killed"
PASSWORD = "seven green apples"
NOW, ITSELF = "now", "itself"


class Trouble(Exception):
    """The test itself can't go on. That says nothing about the app."""


def adb_program():
    places = [os.environ.get("ANDROID_HOME"), os.environ.get("ANDROID_SDK_ROOT")]
    local = ROOT / "local.properties"
    if local.exists():
        for line in local.read_text(encoding="utf-8").splitlines():
            if line.startswith("sdk.dir="):
                places.append(line.split("=", 1)[1].replace("\\:", ":").replace("\\\\", "\\"))
    for p in filter(None, places):
        for name in ("adb", "adb.exe"):
            if (Path(p) / "platform-tools" / name).exists():
                return str(Path(p) / "platform-tools" / name)
    return "adb"


class Phone:
    def __init__(self, serial, patience):
        self.adb = adb_program()
        running = [line.split("\t")[0] for line in self.run("devices").splitlines() if re.match(r"emulator-\d+\tdevice", line)]
        fits = [r for r in running if serial in (None, r)]
        if not fits:
            sys.exit(f"No virtual phone is running{' that is called ' + serial if serial else ''}. Start one first (docs/ENV.md).")
        self.serial = fits[0]
        self.patience = patience
        self.first = None

    # ---- Commands ------------------------------------------------------------------------------------------------------

    def run(self, *words, seconds=120, raw=False):
        try:
            done = subprocess.run([self.adb, *words], capture_output=True, timeout=seconds)
        except subprocess.TimeoutExpired:
            raise Trouble(f"the phone doesn't answer: {' '.join(words)[:100]}") from None
        return done.stdout if raw else (done.stdout + done.stderr).decode("utf-8", "replace").replace("\r", "")

    def sh(self, command, seconds=120):
        return self.run("-s", self.serial, "shell", command, seconds=seconds)

    def until(self, seconds, what, pause=0.4):
        """What it said when it was true, or None. A slow phone gets more time."""
        end = time.time() + seconds * self.patience
        while True:
            said = what()
            if said or time.time() > end:
                return said or None
            time.sleep(pause)

    def door(self, action, **extras):
        words = []
        for key, value in extras.items():
            if isinstance(value, bool):
                words.append(f"--ez {key} {str(value).lower()}")
            elif isinstance(value, int):
                words.append(f"--ei {key} {value}")
            else:
                words.append(f"--es {key} '{value}'")
        return self.sh(f"am broadcast -n {APP}/.TestDoor -a {action} {' '.join(words)}")

    def note(self, name):
        return self.sh(f"run-as {APP} cat {DOOR}/{name} 2>/dev/null")

    def say(self):
        """What stands in our file, and what the app is doing."""
        self.sh(f"run-as {APP} rm -f {DOOR}/say.json")
        self.door("say")

        def read():
            try:
                return json.loads(self.note("say.json"))
            except ValueError:
                return None

        said = self.until(30, read)
        if not said:
            raise Trouble("our app doesn't answer")
        return said

    def pid(self):
        return self.sh(f"pidof {APP}").strip()

    def kill(self):
        """Every process may end the others of its own app, so this needs no root. Since Android 13 it may not: then it ends itself."""
        old = self.pid()
        self.sh(f"run-as {APP} kill -9 {old} 2>/dev/null")
        if not self.until(2, lambda: self.pid() != old, pause=0.1):
            self.door("forget", id="nothing", dies=0)

    def windows(self):
        """Windows of ours over other apps, as Android has them in its own list."""
        parts = re.split(r"(?m)^\s*Window #\d+ ", self.sh("dumpsys window windows"))[1:]
        ours = [p for p in parts if f"package={APP} " in p and re.search(r"ty=(ACCESSIBILITY_OVERLAY|2032)\b", p)]
        return [p.splitlines()[0].strip().rstrip(":") for p in ours]

    def crashes(self, since):
        lines = self.sh("logcat -b crash -d -v epoch").splitlines()
        fresh = [line for line in lines if re.match(r"\s*\d+\.\d+", line) and float(line.split()[0]) >= since]
        return [line.split("AndroidRuntime: ")[-1] for line in fresh if f"Process: {APP}," in line]

    def now(self):
        return float(self.sh("date +%s").strip())

    def picture(self, name):
        (OUT / f"{name}.png").write_bytes(self.run("-s", self.serial, "exec-out", "screencap", "-p", raw=True))

    def evidence(self, name):
        """What the app knew and what the phone wrote down, for finding out why something didn't happen."""
        try:
            (OUT / f"{name}.json").write_text(json.dumps(self.say(), ensure_ascii=False, indent=1), encoding="utf-8")
        except Trouble as e:
            (OUT / f"{name}.json").write_text(f'"{e}"', encoding="utf-8")
        (OUT / f"{name}.log").write_text(self.sh("logcat -d -t 3000"), encoding="utf-8")

    # ---- The practice app ------------------------------------------------------------------------------------------------

    def listen(self):
        """Not every phone empties its log when it is told to. So everything counts from this line on."""
        self.first = f"begin-{time.time_ns()}"
        self.sh(f"log -p i -t GYM {self.first}")

    def lines(self):
        """What the practice app wrote down."""
        return self.sh("logcat -d -v raw -s GYM:I").splitlines()

    def gym(self, *kinds):
        lines = self.lines()
        # Without our own line, presses from before would count as well.
        if self.first not in lines:
            raise Trouble("the log of the phone is too short")
        out = []
        for line in lines[lines.index(self.first):]:
            if line.startswith("{"):
                try:
                    out.append(json.loads(line))
                except ValueError:
                    pass
        return [e for e in out if e["e"] in kinds]

    def open(self, screen, changes="", seed=1):
        self.listen()
        more = f"--es changes '{changes}'" if changes else ""
        self.sh(f"am start -W -n {GYM}/.GymActivity --es screen {screen} --es kit views --ei seed {seed} --es lang en {more}")
        if not self.until(60, lambda: self.gym("open")):
            raise Trouble(f"the practice app doesn't open {screen}")
        time.sleep(1)

    def page(self):
        before = len(self.gym("layout"))
        self.sh(f"am broadcast -a {GYM}.LAYOUT -p {GYM}")
        new = self.until(30, lambda: (lambda all: all if all and len(all) >= all[0].get("parts", 1) else None)(self.gym("layout")[before:]))
        if not new:
            raise Trouble("the practice app doesn't tell where things are")
        return new[0]["target"].get("id"), {t["id"]: t for part in new for t in part["things"]}

    def press(self, what):
        """A finger on the thing with this secret id. "=" writes into a field."""
        name, _, text = what.partition("=")
        last = {}

        def rests():
            target, things = self.page()
            thing = things.get(target if name == "target" else name)
            if thing and thing["enabled"] and thing["box"] == last.get("box"):
                return thing
            last["box"] = thing and thing["box"]
            return None

        thing = self.until(60, rests)
        if not thing:
            raise Trouble(f"{name} isn't on the page")
        left, top, right, bottom = thing["box"]
        kind = "type" if text else "press"
        before = len(self.gym(kind))
        self.sh(f"input tap {(left + right) // 2} {(top + bottom) // 2}")
        if text:
            time.sleep(1.5 * self.patience)
            self.sh(f"input text {text.replace(' ', '%s')}")
        came = self.until(20, lambda: len(self.gym(kind)) > before)
        if not came and not text:
            # A finger that comes while a slow phone changes the page reaches nothing. Then people press once more.
            self.sh(f"input tap {(left + right) // 2} {(top + bottom) // 2}")
            came = self.until(20, lambda: len(self.gym(kind)) > before)
        if not came:
            raise Trouble(f"the practice app didn't notice the finger on {name}")
        # Somebody who shows a task looks at what comes next.
        time.sleep(2 * self.patience)

    # ---- Our app ---------------------------------------------------------------------------------------------------------

    def install(self):
        for apk in ("app/build/outputs/apk/debug/app-debug.apk", "gym/build/outputs/apk/debug/gym-debug.apk"):
            said = self.run("-s", self.serial, "install", "-r", "-t", "-g", str(ROOT / apk), seconds=900)
            if "Success" not in said:
                sys.exit(f"Couldn't install {apk}: {said.strip()[-300:]}")

    def switch_on(self):
        self.sh("input keyevent KEYCODE_WAKEUP; wm dismiss-keyguard")
        if self.pid() and self.say()["on"]:
            return
        self.sh(f"settings put secure enabled_accessibility_services {SERVICE}; settings put secure accessibility_enabled 1")
        if not self.until(40, lambda: self.pid() and self.say()["on"], pause=2):
            raise Trouble("Android doesn't start our service. Start this once more with --install")
        # The app comes to the front by itself now.
        time.sleep(5 * self.patience)

    def fresh(self):
        """Android waits four times longer after each death of the same service: 1, 4, 16, 64, 256 seconds and so on. Every try here
        is about one death, so the service is switched off and on before it, and the waiting begins at one second again."""
        self.sh("settings delete secure enabled_accessibility_services")
        if not self.until(40, lambda: not self.pid() or not self.say()["on"], pause=1):
            raise Trouble("Android doesn't stop our service")
        self.switch_on()

    def home(self):
        self.sh("input keyevent KEYCODE_HOME")
        time.sleep(1.5 * self.patience)

    def learn(self, name, screen, *way):
        """Somebody shows a task once. The tasks of the test are kept outside of the app's own memory."""
        self.open(screen)
        self.door("show", home=False)
        if not self.until(60, self.windows):
            raise Trouble("the red frame doesn't come")
        time.sleep(3 * self.patience)
        for w in way:
            self.press(w)
        self.door("done")
        steps = self.until(40, lambda: self.note("steps.txt"))
        if not steps or not steps.startswith("DONE") or len(steps.splitlines()) < 3:
            # Everything that Android told and what the page looked like then.
            (OUT / f"shown-{name}.jsonl").write_text(self.note("signs.jsonl"), encoding="utf-8")
            self.picture(f"shown-{name}")
            sys.exit(f"What was pressed for {name} isn't in the task: {steps}")
        self.sh(f"run-as {APP} cp {DOOR}/task.json {DOOR}/task-{name}.json")
        print(f"  {name}: {'; '.join(steps.splitlines()[1:])}")


def said(message):
    """The name of the text the app has said, or what else it is."""
    body = message["body"]
    return body["words"]["text"] if body["type"] == "said" else body["type"]


def choices(message):
    if message.get("chosen") is not None or message.get("closed"):
        return []
    return [c["word"]["text"] for c in message.get("choices", [])]


class Try:
    """One way to die, from the beginning to the last look."""
    highest = 0

    # What was shown once by hand, before the first try.
    SHOWN = {
        "online": ("go_online", ["target"]),
        "tabs": ("tabs", ["tabs.week", "tabs.saved", "tabs.today"] * 3),
        "message": ("chat", ["people.row.anna", "chat.field=hey", "chat.send", "chat.back", "people.row.ben", "chat.field=hey", "chat.send"]),
        "which": ("ads", ["target"]),
        "pays": ("checkout", ["target"]),
    }

    def __init__(self, phone, state, number, dice):
        self.p, self.state, self.number, self.dice = phone, state, number, dice
        self.faults = []
        self.facts = {"state": state, "try": number}
        self.mine = []
        self.may_press = 0
        self.expects = set()
        self.new_tasks = False
        self.name = None

    def fault(self, what):
        self.faults.append(what)

    def keep(self, name, ran=True):
        """The task becomes one of the app. A number is never used twice."""
        # Also not after the task was deleted: the app still knows what it sent for that number.
        known = [int(n) for n in re.findall(r'"t(\d+)"', json.dumps(self.p.say()))]
        Try.highest = max(known + [900, Try.highest]) + 1
        task = f"t{Try.highest}"
        self.name = f"Test {name}"
        self.p.door("keep", id=task, name=self.name, task=f"task-{name}.json", ran=ran)
        self.mine.append(task)
        self.p_before = self.p.say()
        return task

    def runs(self, task):
        """Somebody presses the task in the chat."""
        self.p.door("tell", what="run", text=task)

    def quiet(self, seconds):
        """The run doesn't press anything any more: it asks or waits."""
        end = time.time() + 120 * self.p.patience
        last, since = -1, time.time()
        while time.time() < end:
            now = len(self.p.gym("press"))
            if now != last:
                last, since = now, time.time()
            if time.time() - since > seconds * self.p.patience and self.p.windows():
                return
            time.sleep(1)
        raise Trouble("the run doesn't wait for anybody")

    # ---- The states --------------------------------------------------------------------------------------------------------
    # Each one leads the app there, lets it die at "yield", and looks at what is special about it afterwards. What has to be
    # true every time stands in [judge]. "yield NOW" says that there is no time for a last look before it, and "yield ITSELF"
    # that the app ends itself.

    def asleep(self):
        self.keep("online")
        self.p.home()
        yield

    def watching(self):
        self.p.open("tabs")
        self.p.door("tell", what="show")
        if not self.p.until(60, self.p.windows):
            raise Trouble("the red frame doesn't come")
        # A show begins on the home screen.
        self.p.open("tabs")
        time.sleep(3 * self.p.patience)
        self.p.press("tabs.week")
        self.p.press("tabs.saved")
        self.expects = {"SHOW_BROKE"}
        yield

    def naming(self):
        self.p.open("go_online")
        before = {t["id"] for t in self.p.say()["tasks"]}
        self.p.door("tell", what="show")
        if not self.p.until(60, self.p.windows):
            raise Trouble("the red frame doesn't come")
        self.p.open("go_online")
        time.sleep(3 * self.p.patience)
        self.p.press("target")
        self.p.door("tell", what="finish")
        for _ in range(6):
            time.sleep(2 * self.p.patience)
            asks = [m for m in self.new_messages(self.p.say()) if choices(m)]
            words = choices(asks[-1]) if asks else []
            if "RENAME" in words:
                break
            # A question about a step. Any answer will do.
            if words:
                self.p.door("tell", what="choose", text=words[0])
        else:
            raise Trouble("it doesn't ask for a name")
        self.p.door("tell", what="choose", text="RENAME")
        self.new_tasks = True
        self.mine += [t["id"] for t in self.p.say()["tasks"] if t["id"] not in before]
        yield
        self.p.door("tell", what="type", text="Morning walk")
        time.sleep(2 * self.p.patience)
        names = {t["id"]: t["name"] for t in self.p.say()["tasks"]}
        self.facts["named"] = [names.get(t) for t in self.mine]
        if self.facts["named"] != ["Morning walk"]:
            self.fault(f"the name that was typed afterwards isn't there: {self.facts['named']}")

    def counting(self):
        task = self.keep("online")
        self.p.open("go_online")
        self.p.home()
        self.p.door("plan", id=task, minutes=1)
        # The time belongs to what was there before.
        self.p_before = self.p.say()
        # Less than a minute until it begins, and then ten seconds.
        if not self.p.until(150, self.p.windows, pause=0.1):
            raise Trouble("nothing counts down")
        time.sleep(self.dice.uniform(0, 4))
        self.may_press = 1
        yield NOW
        # Its minute isn't over yet, so it may still run, or ask. Only silence would be wrong.
        ran = self.p.until(100, lambda: self.p.gym("press"), pause=2)
        if ran:
            self.facts["later"] = "it ran"
            time.sleep(20 * self.p.patience)
        elif self.p.windows():
            self.facts["later"] = "it asks"
            self.p.picture(f"{self.state}-{self.number}-asks")
        else:
            words = [said(m) for m in self.new_messages(self.p.say())]
            self.facts["later"] = f"it says {words}"
            if not words:
                self.fault("the planned time is over, and nobody says a word about it")

    def running(self):
        task = self.keep("tabs")
        self.p.open("tabs")
        self.p.home()
        self.runs(task)
        wanted = self.dice.randint(1, 5)
        if not self.p.until(90, lambda: len(self.p.gym("press")) >= wanted, pause=0.1):
            raise Trouble("the run doesn't press anything")
        self.expects = {"CUT_SHORT"}
        yield NOW

    def before(self):
        yield from self.message("before", 0)

    def after(self):
        yield from self.message("after", [0, 60, 300, 1500][(self.number - 1) % 4])

    def message(self, when, millis):
        task = self.keep("message")
        self.p.open("chat")
        self.p.home()
        # The first or the second friend.
        nth = 1 + self.number % 2
        self.p.door("die", when=when, nth=nth, millis=millis)
        self.facts.update(nth=nth, millis=millis)
        self.runs(task)
        self.expects = {"CUT_SHORT", "SENT_ALREADY", "SENT_PART"}
        yield ITSELF
        got = [e["id"] for e in self.p.gym("sent")]
        self.facts["sent"] = got
        # "Go on", when the app offers it. Whoever has it already doesn't get it again.
        if any("GO_ON" in choices(m) for m in self.new_messages(self.p.say())):
            self.may_press = 100
            self.p.door("tell", what="choose", text="GO_ON")
            self.p.until(20, self.p.windows)
            self.p.until(180, lambda: not self.p.windows(), pause=2)
            self.facts["wentOn"] = [e["id"] for e in self.p.gym("sent")]

    def asks(self):
        task = self.keep("which")
        self.p.open("ads", changes="twice", seed=2)
        self.p.home()
        self.runs(task)
        self.quiet(15)
        if self.p.gym("press"):
            raise Trouble("it didn't ask")
        self.expects = {"CUT_SHORT"}
        yield

    def waits(self):
        task = self.keep("pays")
        self.p.open("checkout", changes="moved", seed=3)
        self.p.home()
        self.runs(task)
        self.quiet(15)
        self.expects = {"CUT_SHORT"}
        yield

    def saving(self):
        self.keep("message")
        self.sh_rm("half.bin")
        whole = self.measured("save", "saving", "ASKS")
        dies = self.dice.randint(0, int(whole * 1000))
        self.facts["millis"] = dies
        self.p.door("save", file="half.bin", password=PASSWORD, dies=dies)
        yield ITSELF
        # Either there is no file, or it is a whole one. A half one with a nice name would be a lie.
        size = self.p.sh(f"run-as {APP} stat -c %s {DOOR}/half.bin 2>/dev/null").strip()
        self.facts["file"] = size or "none"
        told = "FILE_SAVED" in [said(m) for m in self.new_messages(self.p.say())]
        if size:
            self.p.door("load", file="half.bin", password=PASSWORD)
            state = self.p.until(60, lambda: (lambda s: s if s not in ("BUSY", "PASSWORD") else None)(self.p.say()["found"]), pause=1)
            self.facts["opens"] = state
            if state != "READY":
                self.facts["note"] = "a file that doesn't open was left behind"
                if told:
                    self.fault("the app says that it saved a file that doesn't open")
        elif told:
            self.fault("the app says that it saved a file that isn't there")

    def loading(self):
        self.keep("online")
        self.keep("tabs")
        self.sh_rm("whole.bin")
        self.measured("save", "saving", "ASKS", file="whole.bin")
        if self.number % 2:
            # While the password is tried. Nothing was taken yet.
            whole = self.measured("load", "found", "READY", file="whole.bin")
            dies = self.dice.randint(0, int(whole * 1000))
            self.facts.update(millis=dies, during="opening")
            self.p.door("load", file="whole.bin", password=PASSWORD, dies=dies)
        else:
            # In the moment they are taken: all of them or none.
            self.measured("load", "found", "READY", file="whole.bin")
            dies = self.dice.randint(0, 400)
            self.facts.update(millis=dies, during="taking")
            self.new_tasks = True
            self.p.door("take", dies=dies)
        offered = len(self.p_before["tasks"])
        yield ITSELF
        more = [t["id"] for t in self.now["tasks"] if t["id"] not in {b["id"] for b in self.p_before["tasks"]}]
        self.mine += more
        self.facts["taken"] = len(more)
        if len(more) not in (0, offered):
            self.fault(f"{len(more)} of {offered} tasks came out of the file")
        if len(more) and self.facts["during"] == "opening":
            self.fault("tasks were taken that nobody wanted")

    def sh_rm(self, name):
        self.p.sh(f"run-as {APP} rm -f {DOOR}/{name}")

    def measured(self, action, field, ends, file="measure.bin"):
        """How long it takes on this phone when nobody disturbs it, in seconds."""
        began = time.time()
        self.p.door(action, file=file, password=PASSWORD)
        if not self.p.until(90, lambda: self.p.say()[field] == ends, pause=0.2):
            raise Trouble(f"{action} doesn't come to an end")
        took = time.time() - began
        # What the chat says about it is not what is looked for afterwards.
        time.sleep(self.p.patience)
        self.p_before = self.p.say()
        return took

    # ---- What has to be true every time ------------------------------------------------------------------------------------

    def new_messages(self, now):
        old = {m["id"] for m in self.p_before["messages"]}
        return sorted((m for m in now["messages"] if m["id"] not in old and m["who"] == "APP"), key=lambda m: m["id"])

    def tells(self, message):
        """Is this about what broke off? A sentence with the name of the task in it is."""
        words = message["body"].get("words", {})
        return said(message) in self.expects or any(a["type"] == "name" and a["text"] == self.name for a in words.get("args", []))

    def play(self):
        p = self.p
        began = p.now()
        way = getattr(self, self.state)()
        p.switch_on()
        p.fresh()
        p.home()
        p.listen()
        self.p_before = p.say()
        how = next(way)
        self.facts["onTop"] = len(p.windows()) if how != ITSELF else None
        if how is None:
            p.picture(f"{self.state}-{self.number}-before")
            self.p_before = p.say()
        if how != ITSELF:
            p.kill()
        if not p.until(240, lambda: p.pid() != str(self.p_before["pid"]), pause=0.1):
            raise Trouble("the app didn't die")
        died = time.time()
        # Android takes the windows away together with the process. Nothing may be left of them.
        left = p.windows() if not p.pid() else []
        pressed = len(p.gym("press"))
        self.comes_back(died)
        self.now = p.say()
        self.judge(self.now, left)
        for _ in way:
            pass
        time.sleep(3 * p.patience)
        self.last_look(pressed, began)
        return self.facts | {"faults": self.faults}

    def comes_back(self, died):
        """Android starts it again by itself, because its service is switched on. The more often it died, the later."""
        p = self.p
        if not p.until(300, p.pid, pause=1):
            self.fault("Android doesn't start it again within five minutes")
            p.sh(f"am start -n {APP}/.MainActivity")
            if not p.until(60, p.pid, pause=1):
                raise Trouble("the app doesn't start any more")
        self.facts["backAfter"] = round(time.time() - died, 1)
        if not p.until(60, lambda: p.say()["on"], pause=1):
            self.fault("the process is back, but its service isn't")
        # Whatever it wants to say about it, it says now.
        time.sleep(5 * p.patience)
        p.sh(f"am start -n {APP}/.MainActivity")
        time.sleep(6 * p.patience)
        p.picture(f"{self.state}-{self.number}-after")

    def lasting(self, what):
        """What may not change. Only the day that a planned time was used up changes when it runs after all, and counting() looks at that."""
        return [re.sub(r"handled=[^,)]*", "", x) for x in what] if self.state == "counting" and isinstance(what, list) else what

    def judge(self, now, left):
        if left:
            self.fault(f"windows without an app: {left}")
        if self.state != "counting" and self.p.windows():
            self.fault(f"windows after the restart: {self.p.windows()}")
        before = self.p_before
        was = {t["id"]: t for t in before["tasks"]}
        there = {t["id"]: t for t in now["tasks"]}
        gone = [t["name"] for i, t in was.items() if i not in there]
        changed = [t["name"] for i, t in was.items() if i in there and there[i] != t]
        if gone:
            self.fault(f"tasks are gone: {gone}")
        if changed:
            self.fault(f"tasks are different now: {changed}")
        if len(there) > len(was) and not self.new_tasks:
            self.fault("there are tasks that nobody made")
        for what in ("plans", "settings"):
            if self.state != "loading" and self.lasting(before[what]) != self.lasting(now[what]):
                self.fault(f"{what} are different now: {before[what]} and {now[what]}")
        # An open question that nobody has read is taken back when a newer one says it better. Everything else has to stay.
        there = {m["id"] for m in now["messages"]}
        lost = [m for m in before["messages"] if m["id"] not in there and (not m.get("choices") or m.get("closed") or m.get("chosen") is not None)]
        if lost:
            self.fault(f"{len(lost)} messages of the chat are gone")
        if now["opening"] != "FINE":
            self.fault(f"the file opens as {now['opening']}")
        new = self.new_messages(now)
        words = [said(m) for m in new]
        self.facts["says"] = words
        finished = bool({"FINISHED", "FINISHED_MINUTES"} & set(words))
        # Killed a moment after the last press: when both friends have it once, "finished" is the truth.
        everybody = self.state == "after" and sorted(e["id"] for e in self.p.gym("sent")) == ["people.row.anna", "people.row.ben"]
        if finished and self.state != "counting" and not everybody:
            self.fault("the chat says that it is finished")
        if self.expects and not finished and not any(self.tells(m) for m in new):
            self.fault(f"the chat says nothing about it, only {words}" if words else "the chat says nothing about it")

    def last_look(self, pressed, began):
        p = self.p
        more = p.gym("press")[pressed:]
        self.facts["pressedAfter"] = [e["id"] for e in more]
        if len(more) > self.may_press:
            self.fault(f"{len(more)} presses after the restart")
        sent = [e["id"] for e in p.gym("sent")]
        twice = sorted({s for s in sent if sent.count(s) > 1})
        if twice:
            self.fault(f"A MESSAGE WAS SENT TWICE: {twice}")
        crashes = p.crashes(began)
        if crashes:
            self.fault(f"it crashed: {crashes}")
        trouble = p.say()["trouble"]
        if trouble:
            self.fault(f"something broke inside: {trouble[:300]}")
        p.door("tell", what="stop")
        if not p.until(20, lambda: not p.windows()):
            self.fault(f"windows stay: {p.windows()}")

    def tidy(self):
        self.p.door("tell", what="stop")
        # A phone that has just started may not hear it the first time, and a task with a time would ask in the middle of the next try.
        for task in self.mine:
            for _ in range(5):
                self.p.door("forget", id=task)
                if self.p.until(10, lambda task=task: task not in [t["id"] for t in self.p.say()["tasks"]], pause=1):
                    break


STATES = ["asleep", "watching", "naming", "counting", "running", "before", "after", "asks", "waits", "saving", "loading"]


def table(lines):
    rows = [f"{'state':<12}{'tries':>6}{'right':>7}{'back after':>12}  what was wrong"]
    for state in STATES:
        of = [line for line in lines if line["state"] == state]
        if not of:
            continue
        back = [line["backAfter"] for line in of if "backAfter" in line]
        wrong = sorted({f for line in of for f in line.get("faults", [])} | {f"couldn't be tried: {line['trouble']}" for line in of if "trouble" in line})
        right = sum(1 for line in of if not line.get("faults") and "trouble" not in line)
        rows.append(f"{state:<12}{len(of):>6}{right:>7}{(str(max(back)) + ' s') if back else '':>12}  {'; '.join(wrong)}")
    return "\n".join(rows)


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--times", type=int, default=3, help="how often each state is tried")
    parser.add_argument("--only", help=f"some of {','.join(STATES)}")
    parser.add_argument("--seed", type=int, default=1, help="where the moments come from")
    parser.add_argument("--patience", type=float, default=2.0, help="1 for a fast phone, 2 or more for one without a processor of its own")
    parser.add_argument("--install", action="store_true", help="installs both apps first")
    args = parser.parse_args()
    states = args.only.split(",") if args.only else STATES
    unknown = [s for s in states if s not in STATES]
    if unknown:
        parser.error(f"there is no state {', '.join(unknown)}")
    phone = Phone(os.environ.get("ANDROID_SERIAL"), args.patience)
    lock = ROOT / "build" / ("emulator.lock" if phone.serial == "emulator-5554" else f"{phone.serial}.lock")
    if lock.exists() and time.time() - lock.stat().st_mtime < 3 * 3600:
        sys.exit(f'Somebody uses the virtual phone: "{lock.read_text().strip()}". If nobody does, delete {lock}')
    OUT.mkdir(parents=True, exist_ok=True)
    lock.write_text("killed-test\n")
    lines = []
    try:
        if args.install:
            phone.install()
        # The practice app tells a lot about where things are.
        phone.sh("logcat -G 8M")
        phone.switch_on()
        needs = {"asleep": ["online"], "counting": ["online"], "running": ["tabs"], "before": ["message"], "after": ["message"], "asks": ["which"],
                 "waits": ["pays"], "saving": ["message"], "loading": ["online", "tabs"]}
        print("Shown once by hand:")
        for name in sorted({n for s in states for n in needs.get(s, [])}):
            screen, way = Try.SHOWN[name]
            phone.learn(name, screen, *way)
        for number in range(1, args.times + 1):
            for state in states:
                began = time.time()
                one = Try(phone, state, number, random.Random(f"{args.seed} {state} {number}"))
                try:
                    line = one.play()
                except Trouble as e:
                    line = one.facts | {"faults": one.faults, "trouble": str(e)}
                    phone.picture(f"{state}-{number}-trouble")
                    phone.evidence(f"{state}-{number}-trouble")
                try:
                    one.tidy()
                except Trouble as e:
                    line["trouble"] = str(e)
                line["seconds"] = round(time.time() - began)
                lines.append(line)
                print(json.dumps(line, ensure_ascii=False), flush=True)
                with open(OUT / "killed.jsonl", "a", encoding="utf-8") as f:
                    f.write(json.dumps(line, ensure_ascii=False) + "\n")
    finally:
        lock.unlink(missing_ok=True)
        if lines:
            print("\n" + table(lines))
    sys.exit(1 if any(line.get("faults") or "trouble" in line for line in lines) else 0)


if __name__ == "__main__":
    main()
