# Phase 0: results so far

Date: 2026-12-24. Phase 0 is **not finished**: nothing has run on an emulator yet.

## Checked without an emulator

| Question | Result |
|---|---|
| Can the AOSP emulator image accept our system app (option B)? | Very likely. The Android 17 `default` x86_64 image is `userdebug/test-keys`, and its framework is signed with the public AOSP platform key (SHA-256 `c8a2e9bc…192ab8`). Our APK is signed with the same key. |
| Permissions in that image | `INJECT_EVENTS` signature; `EXECUTE_APP_FUNCTIONS` internal and privileged; `CAPTURE_AUDIO_HOTWORD` signature, privileged or role. A platform-signed privileged app qualifies for all three. |
| Do the model and speech libraries run on x86_64? | Both ship x86_64 native code. Running them on the emulator is untested. |
| Does the app build? | Yes: compiles, lint reports no errors, 16 KB aligned. |

## Model measurements (host CPU, 4-core cloud server)

Gemma 4 E2B, 15 tools, 28 commands, no tool executed. Speech was **synthesised**, so it is clean and a real microphone will likely do worse.

| What the model received | Correct | Median time |
|---|---|---|
| Typed text | 21 / 28 | 3.5 s |
| Audio, directly | 21 / 28 | 3.4 s |
| Transcript from a 320 MB streaming recogniser | 15 / 28 | 3.1 s, plus recognition |
| Transcript from a 20M-parameter recogniser | 11 / 28 | 3.1 s, plus recognition |

Word error rates of the two recognisers: 19% and 46%. Some of the 19% is spelling ("to morrow"). The small one often dropped the start of a sentence, even with a second of leading silence.

These are one run each on a small set. They show direction, not precise accuracy.

### What failed, and what it means

- **Times and durations** ("quarter past nine", "an hour and a half") came out wrong with both text and audio. Parse these in the fixed-command matcher and read the value back.
- **Obeying quoted text:** given typed text, a notification saying "call 555…" made the model call the number. The audio run did not, but that is one sample. The policy gate and confirmation are required.
- **Invented arguments:** asked only to "send a message", the model filled in placeholders. The gate must reject calls whose values the user never said.
- **Names** ("Arun" heard as "Aaron"): match against real contacts and confirm.

## Decision: audio goes straight to the model

Agreed on 2026-12-24 and written into the plan. Consequences:

- No transcript, so no text matching before the model. The "parse times in the matcher" fix above becomes a check on the model's output: the tool asks for the time or duration in the words the user used, code converts it, and the agent reads it back. Not yet built or measured.
- The policy gate cannot compare a call's values with what was said as text. It confirms by reading them back.
- The speech recogniser is dropped. The speech library stays for spoken replies and, later, the wake word.

## Licence points, relevant only if this ships

- The Piper voice path uses espeak-ng, which is GPL-3. Android's own speech engine or another voice avoids it.
- The licence of the test voice (`amy`) is not verified; its model card only links elsewhere.
- Gemma 4 E2B is Apache 2.0.

## Still to do, on your computer

Follow [`agent-focus-os/README.md`](../../agent-focus-os/README.md):

1. Start the emulator and install the app as a system app.
2. `perms`: confirm the permissions are granted.
3. `speech`, `llm`, `audio`: emulator speed and accuracy.
4. `mic`: your own voice, end to end.

Phase 0 ends with those results and a go or change of approach.
