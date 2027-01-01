# What data there is

If a feature needs new data: first change this table and the texts in `privacy.*.md`, then write the code.

| Data | Where | Why | How long | Who can see it |
|---|---|---|---|---|
| Tasks: app, names of pressed buttons, typed texts, times | on the phone, encrypted | to repeat the task | until the user deletes it | the user |
| Words on and around a button, where it stood and how big it was, print of the screen, what else was chosen on it (like "PM"), what stood in its text fields from the start (never passwords, and nothing with four or more digits), for a message also the names beside "To", the account that is signed in, the mail address in the row that was chosen, and the lines on that page that the user had written himself or that came with his press or right after it (like "Message sent"), and whether the button only leads back (yes or no) | on the phone, only as salted hashes, and encrypted with the task | to find the button again | with the task | nobody can simply read them. Whoever can open the task (or has the saved file and its password) also has the salt, can try out words and find some |
| Whether the row or the page of somebody was the one of a group or of a business (one of two words, no name and no number), and whether the list has to be looked through before the row is pressed | on the phone, encrypted with the task | so that nothing goes to a group or to somebody else with the same name | with the task | the user |
| What a page says about paying or deleting next to a button (like "price"), a sentence that stands at a button now and didn't in the show, a new line of the app itself in the chat of a friend together with whose chat it is, whether its app seems to take money at all (only yes or no, with one or more buttons of the task), that a button was looked at during the show, that the app couldn't be sure that it does no harm, and whether the user said that the button does neither | on the phone, only as salted hashes, and encrypted with the task | to ask about it only once | with the task. It doesn't come along when a task from a file is taken in | nobody can simply read it. Whoever can open the task also has the salt and can try out words |
| Whether an app hides its presses | on the phone, encrypted | to lay the clear layer over it while watching | until everything is deleted | nobody |
| Names of all apps that can be opened | in memory only, while the page "Apps I never touch" is open | so that the user can choose | until the page is closed. Only the chosen apps are saved, with the settings | the user |
| Which app is open and whether somebody types, when a planned task is due | in memory only | so that nobody is interrupted | a moment | nobody |
| Screen content while watching or working | in memory only | to find the button | seconds, gone when the show or the run ends | nobody |
| Results of runs: when, how long, how many steps and tokens, how it ended and why | on the phone, encrypted | to show what happened | 90 days | the user |
| How far the task has come that runs right now, and which of its messages went out (only numbers of steps and people, no names, no texts) | on the phone, encrypted | so that nobody gets a message twice when the phone dies in the middle | until the run ends | nobody, the chat only tells what it means |
| Chat, what the chat remembers besides its lines (the open question, what was agreed to), settings, planned times, tokens | on the phone, encrypted | to work | lines of the chat 30 days, the rest until deleted | the user |
| A file with the tasks and their times (no runs, no chat, no settings), only when the user saves one | wherever the user puts it, encrypted with the password of the user | to keep the tasks or to take them to another phone | until the user deletes it. The app can't: it doesn't remember where it is | whoever has the file and the password |
| Which plan Google Play said last (Plus or Forever), and when. Nothing for somebody who never bought anything | on the phone, encrypted | to give the plan: Plus for up to 14 days without an answer from Google Play, Forever until Google Play says otherwise | until the next answer, or until the data is deleted | the user |
| Orders in the Play Console | at Google | contract, refunds, tax | as long as tax law says | the developer |
| Crash and install numbers | at Google | to fix problems | as Google keeps them | the developer, without names |
| E-mails to the developer | the app's mailbox | to answer | at most 12 months after the last message | the developer |

Collect nothing else.

"Encrypted" means everything except what is needed to sort and to delete in time: random ids, how many steps, people and learned buttons a task has and in which order, when a run started and whether it came to its end, when a line of a chat was written, and which chat it stands in (an id that says nothing).
