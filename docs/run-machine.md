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
| CHECK, ASK_TEXTS | the user touched the screen after the start | PAUSED, as soon as COUNTDOWN or FIND 1 would begin | a finger from before the start, like the one on "Do it", doesn't count |
| ASK_TEXTS | all texts are there | COUNTDOWN or FIND 1 | |
| COUNTDOWN | one second later | COUNTDOWN or FIND 1 | |
| FIND i | button not there yet | FIND i | waits, scrolls, goes back up to three times, starts the app anew once, never goes back after that. Only if nothing but pages was opened in the app so far: a choice made there would be lost. Otherwise ASK i |
| FIND i | known pop-up | FIND i | presses the learned button. One that sends, calls or deletes is never learned, the user is asked every time |
| FIND i | button there and still | PRESS i | ring, then press |
| FIND i | already done | FIND i+1 | remembers it for the end. That the next page is open already only counts for a step that does nothing but open it |
| FIND i | another tab is open than in the show | FIND i | presses the tab from the show, once. No step, not counted, not learned |
| FIND i | another folder of chats is open than in the show, and the person isn't in it | FIND i | presses the folder from the show, once. No step, not counted, not learned |
| FIND i | about to send, and "Edit message" or the like with a cross stands right above the field, or about to send or save, and more fields are filled than in the show | YOUR_TURN i | ring |
| FIND i | about to write or send, and he sent the same words to this person today | ASK i | "Send it again?" The first button is "Don't send". Yesterday's words don't count |
| FIND i | this person isn't in the list | FIND first step of the next person | remembers it for the end |
| FIND i | the open chat belongs to somebody else | back to the row of this person, once. Then the next person, or FAILED | nothing is typed or sent, also not with a place that has no button |
| FIND i | not sure, or not found at all | ASK i | numbers, or "press the right one yourself" |
| FIND i | a day of a calendar | PRESS i | finds it by its date, whatever else stands there. "Always today" takes the date from the clock at the start of the run, never from the show |
| FIND i | the calendar shows another month, 1 to 12 pages away, and exactly one arrow says that it leads there | FIND i | presses that arrow, like a person. The next one only when the page shows the month this one leads to. No step, not counted, not learned |
| FIND i | after the arrow the page stays as it is, or shows another month than expected | ASK i | "press December 26 yourself". It never presses on |
| FIND i | another month and no arrow, two of them, a disabled one, a sign on a page from right to left, more than 12 pages, or a day that was more than five months ago | ASK i | "press December 26 yourself". Then the user turns the pages. An arrow isn't the answer: it looks again |
| FIND i | the right month, but not this day | ASK i | "press December 26 yourself" |
| FIND i | the page doesn't say which month it shows, or a free day is taken by now | ASK i | numbers, with that day |
| FIND i | the pop-up is just closing after our press | FIND i | waits up to 2.5 seconds. It isn't pressed twice |
| FIND i | a switch, a heart, "Follow" or anything else that is on or off, and its page has said the same for less than 1.6 seconds | FIND i | waits until it has, 4 seconds at most on a page that never rests. Apps often ask only afterwards what is on, and a press before that would turn it off |
| FIND i | a step back, and the keyboard is open | FIND i | closes it, at most twice, and then goes back all the same. If only the keyboard went, once more |
| FIND i | unknown pop-up | ASK i | "press what you'd normally press" |
| FIND i | money, password, code, lock, installing an app, system dialog | YOUR_TURN i | ring, waits up to two minutes |
| FIND i | a swipe, and on its way lies a button that must not be pressed | PRESS i | swipes beside it, if that moves the same page. Otherwise YOUR_TURN i |
| FIND i | a swipe or a place, and there is a slider that pays, orders, confirms, unlocks or calls | YOUR_TURN i | ring, waits up to two minutes or until the user says "Go on" |
| FIND i | a place, and today a button with a name or a small window lies there | ASK i | waits a moment, then "press the right one yourself" |
| FIND i | "OK", "Save", "Send" or the like, and something else is chosen on the page than in the show, like "PM" | YOUR_TURN i | ring. His press says yes to that choice from now on, but not for what goes out: that is his every time |
| FIND i | the step belongs to the user, whatever kind it is | YOUR_TURN i | ring, or none for a swipe. The app never does it itself |
| FIND i | emergency, medical device, bank | FAILED | stops at once |
| PRESS i | about to send, post, call or delete | PRESS i | writes down who is next, so that a dying phone sends nothing twice |
| PRESS i | pressed, or no answer in time | VERIFY i | looks at what changed |
| PRESS i | the app says no | FIND i | a finger does it. For something that sends, and for any button while a text stands in a field: VERIFY i, because a "no" isn't sure enough |
| PRESS i | the page is read once more after the ring. The button is gone, another row or another chat is there, or it isn't the same one for sure | FIND i | nothing is pressed |
| PRESS i | the user touched the screen | PAUSED | if the press was already out, it goes on with VERIFY i later |
| VERIFY i | the expected thing happened | FIND i+1, or DONE | |
| VERIFY i | only a little changed, but the button is gone or other words stand there | FIND i+1, or DONE | |
| VERIFY i | nothing changed for 2.5 s, nothing is loading, and a second press can do no harm: a tab, a row or a button that is called like the page it opens, or a row with a chat behind it | PRESS i the other way, once | the only case with a second press. Not while a text stands in a field: whatever the button is called, it could send it |
| VERIFY i | nothing changed yet, any other button | VERIFY i | waits 12 s, or 45 s while the page says that it is loading |
| VERIFY i | nothing changed at all | ASK i | "Did it work?" Never a second press |
| VERIFY i, last step | something went out to somebody | VERIFY i, then DONE | looks for a sign that it didn't go out, for 3 seconds, or up to 7 while the page says "Sending…". Who didn't get it is said at the end |
| VERIFY i, FIND i | that was the last one, and nobody of all the people was in the list | FAILED | never "Done" |
| VERIFY i | the page says that it failed | ASK i | "Did it work?" |
| ASK i | "Yes, it worked" | FIND i+1, or DONE | from now on nothing has to be seen after this step |
| PRESS i, the step carries something | what is held or what it goes to isn't there, is there twice, or the way would cross something forbidden | YOUR_TURN i | "Your turn: hold … and move it to …" with "Go on". The same for every pull that would otherwise be asked for with "Show me" |
| ASK i | "No" | YOUR_TURN i | the user does it, and from the next time on a finger does it |
| ASK i | a number was chosen, but another chat is open by now, or that row belongs to somebody else | FIND i | a number is only good for the page it was asked about |
| ASK i | a number was chosen | PRESS i, or YOUR_TURN i if the step belongs to the user | learns it |
| ASK i | none of them | ASK i | "Then press the right one yourself" |
| ASK i | the user pressed it | VERIFY i | learns it |
| ASK i | he took the first one of a list that is called by days or numbers, on the second day and each time another one | as above | from now on the step means "the first one in the list". Any other answer clears it |
| ASK i | the user pressed a tab, or something that only leads on, and the step is something else | FIND i | learns nothing and looks again. It doesn't go back while he is on his way. For "Did it work?" the question stays |
| ASK i | a finger pressed something, but nobody can say what | ASK i | "I missed that one. Did it work?" For a pop-up or a text field: "Press it again" |
| ASK i | "Yes, it worked", about the user's own press | FIND i+1, or DONE | counts as sent, costs nothing |
| ASK i | "No", about the user's own press | YOUR_TURN i | he does it and says when he is ready |
| ASK i | nobody answers, but the pop-up is gone | FIND i | goes on, because that is the answer |
| ASK i | nobody answers, but the step is done already, or our own press did it at last | FIND i+1, or DONE | |
| ASK i | nobody answers, but the next page is there | ASK i | "I missed that one. Did it work?" |
| ASK i | the missing button comes at last, and for five seconds nobody touches the screen | FIND i | does it itself. At most three times in a step |
| YOUR_TURN i | the user did it | FIND i+1, or DONE | nobody hears a swipe, or when he is done with typing: then he says "Go on", or the page goes on |
| YOUR_TURN i | the button is gone, and nobody heard his press on it | ASK i | "I missed that one. Did it work?" He may have pressed "Cancel" |
| YOUR_TURN i | two minutes without it | STOPPED | no error |
| any of them, the countdown too | the user touched the screen | PAUSED | nothing is pressed. The countdown goes on where it was |
| ASK i, YOUR_TURN i | the page shows that it is done, and after that the user touches the screen | PAUSED, as soon as the next step would begin | that finger is no answer any more |
| PAUSED | go on, and he pressed the button of this step himself meanwhile | ASK i | "Did it work?", unless the page shows it within two seconds |
| PAUSED | go on | where it was | looks again first |
| PAUSED | go on, the step sends something, and his finger was on the page since the text was typed (without a text: since that page came), also while an earlier step was at work, and the app didn't tell that it pressed something harmless (a button with a name that doesn't send, or a text field) | ASK i | "I missed that one. Did it work?" He may have sent it himself. The same if the page isn't what it was before the finger. A finger on our own bar doesn't count |
| any but IDLE | a finger lies on our own bar | stays | nothing is pressed and nothing goes on until the finger is gone. Next to "Stop": PAUSED |
| any | Stop, screen off, a call, service gone. Only a call that a button for calling began, less than 15 seconds ago, is our own | STOPPED | nothing is pressed any more |
| DONE, STOPPED, FAILED | | IDLE | all overlays are gone |

A step that sends, posts, calls or deletes is done at most once per person and run. The machine keeps a list of the ones
that were pressed and refuses to press them again, whatever else happens. Its name says which step that is, or what the
makers of the app called it (`thread_send_message`), or the show: the text left its field with this press.
