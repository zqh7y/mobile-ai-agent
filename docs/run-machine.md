# The run machine

One pure state machine decides what happens during a run. The code is `core/brain/.../run/RunMachine.kt`,
the tests are `RunMachineTest` (every arrow), `StreakTest` and `ChaosTest` (whole runs in a made-up phone).
The service only carries out what the machine says and tells it what it sees.

| State | What happened | Next state | What the app does |
|---|---|---|---|
| IDLE | start | CHECK | asks the service: unlocked, no call, enough tokens, app there |
| CHECK | a problem | IDLE | says which one, no tokens |
| CHECK | fine, texts are asked each time | ASK_TEXTS | asks for all of them before the start |
| CHECK | fine, sends or calls something | COUNTDOWN | counts 3, 2, 1 |
| CHECK | fine | FIND 1 | looks |
| ASK_TEXTS | all texts are there | COUNTDOWN or FIND 1 | |
| COUNTDOWN | one second later | COUNTDOWN or FIND 1 | |
| FIND i | button not there yet | FIND i | waits, scrolls, goes back up to three times, starts the app anew once, never goes back after that |
| FIND i | known pop-up | FIND i | presses the learned button |
| FIND i | button there and still | PRESS i | ring, then press |
| FIND i | already done | FIND i+1 | remembers it for the end |
| FIND i | this person isn't in the list | FIND first step of the next person | remembers it for the end |
| FIND i | the open chat belongs to somebody else | back to the row of this person, once. Then the next person, or FAILED | nothing is typed or sent |
| FIND i | not sure, or not found at all | ASK i | numbers, or "press the right one yourself" |
| FIND i | unknown pop-up | ASK i | "press what you'd normally press" |
| FIND i | money, password, code, lock, system dialog | YOUR_TURN i | ring, waits up to two minutes |
| FIND i | emergency, medical device, bank | FAILED | stops at once |
| PRESS i | about to send, post, call or delete | PRESS i | writes down who is next, so that a dying phone sends nothing twice |
| PRESS i | pressed, or no answer in time | VERIFY i | looks at what changed |
| PRESS i | the app says no | FIND i | a finger does it. For something that sends: VERIFY i, because a "no" isn't sure enough |
| PRESS i | the button changed in the last moment | FIND i | |
| PRESS i | the user touched the screen | PAUSED | if the press was already out, it goes on with VERIFY i later |
| VERIFY i | the expected thing happened | FIND i+1, or DONE | |
| VERIFY i | only a little changed, but the button is gone or other words stand there | FIND i+1, or DONE | |
| VERIFY i | nothing changed for 2.5 s, and the button opens another page | PRESS i the other way, once | the only case with a second press |
| VERIFY i | nothing changed yet, any other button | VERIFY i | waits 8 s, or 45 s while the page says that it is loading |
| VERIFY i | nothing changed at all | ASK i | "Did it work?" Never a second press |
| VERIFY i | the page says that it failed | ASK i | "Did it work?" |
| ASK i | "Yes, it worked" | FIND i+1, or DONE | from now on nothing has to be seen after this step |
| ASK i | "No" | YOUR_TURN i | the user does it, and from the next time on a finger does it |
| ASK i | a number was chosen | PRESS i | learns it |
| ASK i | none of them | ASK i | "Then press the right one yourself" |
| ASK i | the user pressed it | VERIFY i | learns it |
| ASK i | a finger pressed something, but nobody can say what | ASK i | "I missed that one. Did it work?" For a pop-up or a text field: "Press it again" |
| ASK i | "Yes, it worked", about the user's own press | FIND i+1, or DONE | counts as sent, costs nothing |
| ASK i | "No", about the user's own press | YOUR_TURN i | he does it and says when he is ready |
| ASK i | nobody answers, but the pop-up is gone | FIND i | goes on, because that is the answer |
| ASK i | nobody answers, but the step is done already, or our own press did it at last | FIND i+1, or DONE | |
| ASK i | nobody answers, but the next page is there | ASK i | "I missed that one. Did it work?" |
| ASK i | the missing button comes at last, and for five seconds nobody touches the screen | FIND i | does it itself. At most three times in a step |
| YOUR_TURN i | the user did it | FIND i+1, or DONE | |
| YOUR_TURN i | two minutes without it | STOPPED | no error |
| any of them | the user touched the screen | PAUSED | nothing is pressed |
| PAUSED | go on | where it was | looks again first |
| PAUSED | go on, the step sends something, and the page isn't what it was before the finger | ASK i | "I missed that one. Did it work?" He may have sent it himself |
| any but IDLE | a finger lies on our own bar | stays | nothing is pressed and nothing goes on until the finger is gone. Next to "Stop": PAUSED |
| any | Stop, screen off, a call, service gone | STOPPED | nothing is pressed any more |
| DONE, STOPPED, FAILED | | IDLE | all overlays are gone |

A step that sends, posts, calls or deletes is done at most once per person and run. The machine keeps a list of the ones
that were pressed and refuses to press them again, whatever else happens.
