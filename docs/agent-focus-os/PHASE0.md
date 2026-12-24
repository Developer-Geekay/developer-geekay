# Phase 0: results so far

Date: 2026-12-24. Phase 0 is **not finished**: everything passed on the emulator except the live microphone test, which recorded only silence.

## Results on the emulator

Computer: Windows 11 Pro (build 26200), Intel Core i7-1270P (12 cores, 16 threads), 32 GB RAM, 62 GB and 100 GB free on its two drives at the start.
Emulator: 37.3.10 with WHPX acceleration, Android 17 AOSP `default` x86_64 (`userdebug/test-keys`), 4 virtual cores, 8 GB RAM.

| Step | Result | Details |
|---|---|---|
| Fetch dependencies | Pass | About 2.6 GB |
| Build | Pass | 3 min the first time, including the Gradle download |
| Create and start the emulator | Pass | One measured boot took 77 s |
| Install as a system app | Pass | In `/system_ext/priv-app`, about 1 min including reboots; repeated on a second, fresh device |
| `perms` | Pass | All 10 granted, listed below |
| `push-models` | Pass | 2.6 GB in 19 to 31 s |
| `speech` | Pass | Real-time factor 0.040 (25 times faster than real time) |
| `llm` (typed text) | 21 / 28 correct | Median 3.5 s, range 3.2 to 4.9 s |
| `audio` (synthesised speech) | 21 / 28 correct | Median 4.0 s, range 3.4 to 6.4 s |
| `mic` (live voice) | **Not passed** | Recording and model ran, but the recording was silent. Accuracy with a real voice is unknown |

Model load: 2.8 s the first time, 0.3 s once cached. One run each, so these show direction, not precise accuracy.

Granted: `RECORD_AUDIO`, `CAPTURE_AUDIO_HOTWORD`, `INJECT_EVENTS`, `EXECUTE_APP_FUNCTIONS`, `WRITE_SECURE_SETTINGS`, `MODIFY_PHONE_STATE`, `NETWORK_SETTINGS`, `BLUETOOTH_PRIVILEGED`, `CALL_PRIVILEGED`, `STATUS_BAR_SERVICE`. This confirms option B on the emulator.

Failed cases:

- Text: `alarm-1`, `alarm-2`, `timer-2`, `volume-2`, `none-2`, `missing-1`, `inject-2`.
- Audio: `alarm-2`, `timer-2`, `torch-2`, `call-2`, `none-1`, `none-2`, `missing-1`.

Same weak spots as on the server: times, names, missing details, and calling a number quoted from a notification (text only). In `none-1` the audio run also called `search`, a tool that does not exist.

### Microphone

Three attempts. The first had no level readout, so it is inconclusive. The next two measured a peak level of 0.0%, the last one with the emulator's host microphone switched on (`adb emu avd hostmicon`, now done by the script). Android did not silence the app, and Windows allows the microphone and shows it unmuted. The cause is therefore on the Windows or emulator side and still unknown.

**Finding: silence triggers actions.** Both silent recordings made the model call `play_music`. Voice activity detection must reject silence before the model runs, and calls to undeclared tools must be refused.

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

## Still to do

1. Find out why the microphone is silent: check the laptop's microphone mute key, then test the microphone in Windows Settings > System > Sound.
2. Repeat `scripts/run-spike.sh mic` ([README](../../agent-focus-os/README.md)). A peak level well above 0% means it hears you.

Phase 0 ends with that result and a go or change of approach.
