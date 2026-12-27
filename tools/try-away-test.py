"""Does tools/away-test.py notice when it hasn't tested what it claims? Without a phone: this one and its clock are made up.

    python3 tools/try-away-test.py [folder with away-test.py and killed-test.py]

Says nothing about the app and nothing about a real phone. It only shows which story the script calls right, and which not.
"""
import importlib.util
import json
import re
import sys
import tempfile
from pathlib import Path

TOOLS = Path(sys.argv[1]).resolve() if len(sys.argv) > 1 else Path(__file__).resolve().parent
RIGHT = "right"


class Clock:
    """Stands in place of the module "time". Waiting takes no time."""

    def __init__(self):
        self.t = 1_800_000_010.0

    def time(self):
        return self.t

    def time_ns(self):
        return int(self.t * 1e9)

    def sleep(self, seconds):
        self.t += seconds


def load():
    spec = importlib.util.spec_from_file_location("away_test", TOOLS / "away-test.py")
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    module.time = module.killed.time = Clock()
    module.OUT = module.killed.OUT = Path(tempfile.mkdtemp())
    return module


away = load()
APP = away.APP


class MadeUp(away.Phone):
    """Answers the commands like a phone with our app on it.

    @param down so many seconds after "reboot" it stops answering
    @param up from then on it answers again
    @param done its start is over
    @param late what the app does when it is there again long after the time: "asks", "runs" or "silent"
    @param show what becomes of a show that is cut off: "kept", "broke", "silent", or "after": told once it is on again
    @param deaf the command that switches the service off does nothing
    """

    def __init__(self, down=3, up=20, done=40, locks=True, late="asks", show="kept", deaf=False, quick=False):
        self.serial, self.patience, self.api, self.has_pin, self.first = "made-up", 1, 30, False, None
        self.times, self.locks, self.late, self.show, self.deaf, self.quick = (down, up, done), locks, late, show, deaf, quick
        self.follower = None
        self.off_at = None
        self.starts = 1
        self.is_locked = False
        self.at = None
        self.is_on, self.process, self.doing = True, 100, "NOTHING"
        self.window = False
        self.log, self.messages, self.tasks, self.owes = [], [], [], []

    # ---- The app -----------------------------------------------------------------------------------------------------

    def says(self, *texts):
        for text in texts:
            self.messages.append({"id": len(self.messages) + 1, "who": "APP", "body": {"type": "said", "words": {"text": text, "args": []}}})

    def presses(self, what):
        self.log.append(json.dumps({"e": "press", "id": what}))

    def lives(self):
        """Whatever has happened by itself until now."""
        now = away.time.time()
        if self.off_at is not None:
            if now < self.off_at + self.times[2]:
                return
            self.off_at = None
            self.process += 1
        if self.at is None or now < self.at or self.is_locked:
            return
        if now <= self.at + 60 or self.late == "runs":
            self.presses("target")
        elif self.late == "asks":
            self.window = True
        self.at = None

    def cut_off(self):
        """The service is gone."""
        if self.doing == "WATCHING":
            if self.show == "kept":
                self.tasks.append({"id": "t950", "steps": [{"kind": "OPEN_APP"}, {"kind": "PRESS"}]})
                self.says("GOT_IT", "CUT_OFF")
            if self.show == "broke":
                self.says("SHOW_BROKE")
            if self.show == "after":
                self.owes = ["SHOW_BROKE"]
        if self.doing == "WORKING":
            self.says("FINISHED" if self.quick else "CUT_SHORT")
        self.is_on, self.doing, self.window = False, "NOTHING", False
        self.says("SWITCHED_OFF")

    # ---- The hands of the script, where a real phone would need a page -------------------------------------------------

    def open(self, screen, changes="", seed=1):
        self.listen()

    def press(self, what):
        self.presses(what)

    def picture(self, name):
        pass

    def follow(self):
        pass

    # ---- The commands --------------------------------------------------------------------------------------------------

    def run(self, *words, seconds=120, raw=False):
        away.time.sleep(0.2)
        command = words[-1]
        now = away.time.time()
        if command == "reboot":
            self.off_at, self.starts, self.log, self.is_locked = now, self.starts + 1, [], self.locks or self.has_pin
            self.window = False
            return ""
        self.lives()
        gone = None if self.off_at is None else now - self.off_at
        if gone is not None and self.times[0] <= gone < self.times[1]:
            return "error: device offline"
        if "boot_id" in command:
            old = gone is not None and gone < self.times[0]
            return f"{self.starts - old:08x}-0000-0000-0000-000000000000"
        if "boot_completed" in command:
            return "" if gone is not None else "1"
        return self.answer(command, now)

    def answer(self, command, now):
        for text, does in {
            "date +%s": lambda: f"{int(now)}",
            "dumpsys trust": lambda: f"User (current): deviceLocked={int(self.is_locked)}",
            "dumpsys alarm": lambda: f"Alarm{{a type 0 origWhen {int(self.at * 1000)} {APP}}}" if self.at else "",
            "dumpsys window": lambda: f"\n  Window #1 Window{{1 u0 Show}}:\n package={APP} ty=2032 " if self.window else "",
            "logcat -d -v raw": lambda: "\n".join(self.log),
            "pidof": lambda: f"{self.process}" if self.process else "",
            "say.json": lambda: json.dumps(self.state()),
            "planned.txt": lambda: "Test saved=true",
        }.items():
            if text in command and "rm -f" not in command:
                return does()
        return self.obeys(command)

    def state(self):
        return {"on": self.is_on, "opening": "FINE", "tasks": self.tasks[:], "messages": self.messages[:], "doing": self.doing, "pid": self.process}

    def obeys(self, command):
        if command.startswith("log -p i"):
            self.log.append(command.split()[-1])
        elif "set-pin" in command:
            self.has_pin = True
            return "Pin set to '2580'"
        elif "KEYCODE_SLEEP" in command:
            self.is_locked = True
        elif "KEYCODE_ENTER" in command or "dismiss-keyguard" in command and not self.has_pin:
            self.is_locked = False
        elif "settings delete" in command and not self.deaf:
            if self.is_on:
                self.cut_off()
        elif "force-stop" in command and not self.deaf:
            self.cut_off()
            self.process = 0
        elif "settings put secure" in command or "MainActivity" in command:
            self.process = self.process or 200
            if "settings put secure" in command:
                self.is_on = True
                self.says(*self.owes)
                self.owes = []
        elif "am broadcast" in command:
            self.door_opens(command)
        return ""

    def door_opens(self, command):
        action = re.search(r" -a (\w+)", command)[1]
        what = (re.search(r"--es what '(\w+)'", command) or [None, None])[1]
        if action == "keep":
            self.tasks.append({"id": re.search(r"--es id '(\w+)'", command)[1], "steps": [{"kind": "PRESS"}]})
        if action == "plan":
            self.at = (int(away.time.time()) // 60 + int(re.search(r"--ei minutes (\d+)", command)[1])) * 60
        if what == "show":
            self.doing, self.window = "WATCHING", True
        if what == "run":
            self.doing, self.window = "WORKING", True
            self.presses("tabs.week")
        if what == "stop":
            self.doing, self.window = "NOTHING", False


NOT_OFF, OPEN = "the phone wasn't off at", "could still run on time"
# (what, way, moment, the phone, "right" or a part of what the script has to say)
CASES = [
    ("off at its time, then it asks", "restart-late", "-", {}, RIGHT),
    ("the same with a PIN", "restart-late-pin", "-", {}, RIGHT),
    ("back before the time", "restart-late", "-", {"up": 5, "done": 9}, NOT_OFF),
    ("back before the time, with a PIN", "restart-late-pin", "-", {"up": 5, "done": 9}, NOT_OFF),
    ("goes off only after the time", "restart-late", "-", {"down": 30, "up": 45, "done": 70}, NOT_OFF),
    ("back within the minute and open", "restart-late", "-", {"locks": False}, OPEN),
    ("long over, and it runs without asking", "restart-late", "-", {"late": "runs"}, "it ran without asking"),
    ("long over, and nobody asks", "restart-late-pin", "-", {"late": "silent"}, "nobody asks"),
    ("restarts long before", "restart-early", "-", {"locks": False}, RIGHT),
    ("locked at its time", "pin", "-", {}, RIGHT),
    ("the show is kept", "switch", "show", {}, RIGHT),
    ("the show is lost, and it says so", "force-stop", "show", {"show": "broke"}, RIGHT),
    ("the show is lost without a word", "switch", "show", {"show": "silent"}, "nobody says it"),
    ("the same after a forced stop", "force-stop", "show", {"show": "silent"}, "nobody says it"),
    ("it says so only when it is on again", "force-stop", "show", {"show": "after"}, "only after it was switched on again"),
    ("the switch does nothing", "switch", "quiet", {"deaf": True}, "the service is still there"),
    ("the forced stop does nothing", "force-stop", "quiet", {"deaf": True}, "went on as if nothing had happened"),
    ("the run is cut off", "switch", "run", {}, RIGHT),
    ("the run was finished before that", "switch", "run", {"quick": True}, "finished before it could be cut off"),
]


def tries(way, moment, phone):
    """@return the line of the script for this try, as main() makes it."""
    one = away.Away(phone, way, moment, 1, 6)
    try:
        return one.play()
    except away.NotHere as e:
        return one.facts | {"faults": one.faults, "notHere": str(e)}
    except away.Trouble as e:
        return one.facts | {"faults": one.faults, "trouble": str(e)}


def main():
    wrong, lines = 0, []
    for what, way, moment, phone, wanted in CASES:
        line = tries(way, moment, MadeUp(**phone))
        lines.append(line)
        complaints = line["faults"] + [line[k] for k in ("trouble", "notHere") if k in line]
        fits = not complaints if wanted == RIGHT else any(wanted in c for c in complaints)
        wrong += not fits
        print(f"{'ok   ' if fits else 'WRONG'} {way:<17}{moment:<6} {what}: {'; '.join(complaints) or RIGHT}")
    print("\n" + away.table(lines))
    print(f"\n{len(CASES) - wrong} of {len(CASES)} as they should be")
    sys.exit(1 if wrong else 0)


if __name__ == "__main__":
    main()
