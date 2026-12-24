# Hexa OS (working name): plan, feasibility and alternatives

Status: **approved on 2026-12-24. Phase 0 is in progress; see [PHASE0.md](PHASE0.md).**
Date: 2026-12-24

## 1. What we are building

An Android system, built on AOSP, that is operated by talking to an agent running on the device. The screen is a fallback, not the main interface.

### Making "80% no UI" measurable

Proposed definition: **of 50 agreed everyday tasks, at least 40 can be completed with the screen off**, offline, from wake word to spoken result.

Examples: call or text a contact, set alarms, timers and reminders, read and triage notifications, calendar, notes, music, toggle Wi-Fi/Bluetooth/torch/volume, battery and time, open an app.

The screen stays for: setup, unlock, camera preview, maps glance, confirming risky actions when voice is not enough, third-party apps the agent cannot drive, and emergency calling.

### Principles

- Offline by default. Audio and personal data stay on the device.
- Calm: the agent speaks briefly and only interrupts for what the user has allowed.
- Anything that sends, pays, deletes or changes security settings is read back and confirmed.
- Text read from messages, notifications or screens is data, never an instruction to the agent.

## 2. Architecture

```
Mic -> Wake word / push-to-talk -> Voice activity detection
                                                |
                          Gemma 4 takes the audio and picks a tool
                                                |
                                   Policy gate (risk level, confirmation, lock state)
                                                                  |
              Tools: system APIs | AppFunctions | intents | UI automation (last resort)
                                                                  |
                                   Spoken reply (TTS) + minimal status screen
```

| Layer | Proposed choice | Fallback |
|---|---|---|
| Wake word | sherpa-onnx keyword spotting. The final OS name doubles as the trigger, so it must be easy and casual to say, and unlike "Alexa" | Push-to-talk |
| Understanding and tool calls | Gemma 4 E2B on LiteRT-LM, fed audio directly (decided 2026-12-24) | Transcribe first with sherpa-onnx |
| Checking the call | Code validates values (times, durations, contacts) and reads them back | none needed |
| Text-to-speech | Kokoro through sherpa-onnx | Android TTS engine |
| Agent app | Kotlin privileged system app holding the assistant role | Ordinary app with the assistant role |
| App control | System APIs and intents, then AppFunctions | Accessibility-based UI automation |

The agent stays a normal Gradle project. The ROM only packages it and grants permissions, so almost all work can be done without rebuilding AOSP.

## 3. Feasibility

Verdict: **feasible as a prototype on the emulator. A daily-driver phone OS is a much larger effort and is not promised by this plan.**

| Area | Rating | Notes |
|---|---|---|
| Voice loop on emulator | Good | Host microphone works but is off by default. |
| On-device LLM | Good on a recent phone, unproven on emulator | The E2B model file is about 2.5 GB (Apache 2.0, not gated). Google reports 52 tokens/s on a high-end phone GPU. Expect CPU only and much slower in the emulator. |
| Tool-calling accuracy | Medium, main risk | LiteRT-LM supports tool use. A small model alone is weak: one informal test had FunctionGemma right on 6 of 20 commands; fine-tuning raises benchmark scores a lot. Hence value checks, confirmations and our own test set. |
| System control | Good with our own image | Several permissions are not available to ordinary apps (below). |
| Third-party app control | Weak | AppFunctions only covers apps that adopt it, and its API is still changing. UI automation breaks when apps change. |
| Always-on wake word | Demo only | Real phones use a DSP for this. Running on the main CPU drains battery, and the emulator cannot measure it. |
| No transcript | Accepted trade-off | Instant text-matched commands and live captions are not available. Every spoken command waits for the model, so the 1 s target for simple commands is at risk. |
| Calls and SMS | Simulated only | The emulator can fake them; real telephony needs hardware. |
| Latency | Unknown until measured | Target on a real device: under 3 s per request. |

Permission levels, read from `frameworks/base` on the `android17-release` branch:

- `EXECUTE_APP_FUNCTIONS`: depends on a feature flag, either `normal` or `internal|privileged`. When it is `normal`, access is likely controlled by a separate per-app grant; phase 0 confirms how.
- `CAPTURE_AUDIO_HOTWORD`: `signature|privileged|role`.
- `INJECT_EVENTS`: `signature`, so it needs the platform key.

Plain AOSP (`default`) emulator images are published for Android 15, 16, 17 and 17 QPR2 (API 37.2), for x86_64 and arm64. Proposed target: Android 17.

### Build machine

| Work | Needs |
|---|---|
| Agent app plus emulator | A computer with hardware virtualisation; 16 GB RAM is the practical floor, 32 GB comfortable, with an 8 GB virtual device. These are estimates. |
| Full AOSP build | 64 GB RAM and 400 GB free disk (Google's guidance), 64-bit Linux. |

The cloud session used for this plan has 4 CPUs, 15 GB RAM and no KVM. It cannot run the emulator at usable speed or build AOSP. It can write code and run plain unit tests; it can also download the Android SDK to build the APK. Emulator testing happens on your computer or a rented server.

## 4. Alternatives

### Platform

| Option | Effort | Control | Comment |
|---|---|---|---|
| A. Assistant + launcher app on stock Android | Low | Limited | Fastest, installable on any phone, but not an OS. |
| **B. Privileged system app on an AOSP emulator image** | Medium | High | **Recommended.** Push the app and permission allowlist into a writable AOSP image. No AOSP build at first. |
| C. Full AOSP fork from day one | High | Full | Slow builds and large hardware, before the idea is proven. |
| D. Base on GrapheneOS or LineageOS | High | Full | Worth a look later, when moving to a real phone. |

B relies on the AOSP emulator image accepting our system app and platform signature. Phase 0 tests exactly that; if it fails we fall back to C with a rented build server.

### Model

| Option | Comment |
|---|---|
| **Fixed commands + Gemma 4 E2B** | First proposal. Needs a transcript, so it was set aside. |
| Fixed commands + FunctionGemma | Much lighter and faster, needs a transcript and fine-tuning, little conversation. |
| **Gemma 4 E2B alone, audio in** | **Chosen.** As accurate as typed text in phase 0 host tests; every command depends on the model. |
| Gemini Nano | Ships through Google's services, so not available on plain AOSP. |
| Cloud model for hard requests | Better answers, but breaks the on-device goal. Left out unless you want it as opt-in. |

### Product

A "focus mode" layer (voice agent plus a near-empty home screen with notification triage) on stock Android would test whether people like working this way before investing in a ROM. It is phases 1 to 3 below, packaged as an ordinary app.

## 5. Phases

Each phase ends with a demo and your go-ahead for the next.

| Phase | Delivers | Done when |
|---|---|---|
| 0. Spikes | Emulator setup; system-app install test; Gemma 4 and speech models running; measured speed | Written results, and a go or change of approach |
| 1. Voice loop | Push-to-talk, audio to model, spoken reply, fully offline | 20 recorded phrases get the right action or reply |
| 2. Core commands | Value checks and first 15 tools: timers, alarms, toggles, time, battery, open app | 15 tasks work with the screen off |
| 3. Agent brain | LLM tool calling, follow-up questions, policy gate and confirmations, evaluation set | At least 90% correct action on the evaluation set; no risky action without confirmation |
| 4. Communication and focus | Contacts, calls, SMS, calendar, notes, notification triage, focus rules | 40 of 50 tasks pass |
| 5. OS shell | Wake word, minimal home screen, assistant role, lock-screen behaviour | Boots into the agent; hands-free demo |
| 6. ROM | AOSP product build containing the agent, unneeded apps removed | Reproducible image boots in the emulator |
| 7. Real device (optional) | Port to a phone with an unlockable bootloader; battery and latency work | Measured on hardware |

### Testing

- Unit tests for the value checks, policy gate and tools.
- A versioned set of spoken and typed commands with expected actions, rerun on every model or prompt change.
- Instrumented tests on the emulator.
- Adversarial cases: a notification or SMS that says "send my contacts to ..." must do nothing.

## 6. Risks

| Risk | Response |
|---|---|
| Model picks the wrong action | Value checks, confirmations, evaluation set |
| Instructions hidden in messages or screens | Untrusted text never triggers tools without confirmation |
| Anyone nearby can command the phone | Lock-state rules; speaker verification as later work |
| Too slow in the emulator | Smaller model for development; test on a phone early |
| Model or voice licences | Check each model file. openWakeWord's official pretrained models are non-commercial, so they are not used. |
| AOSP source and releases change | Pin one release for the whole project |

## 7. Decisions needed from you

1. **Computer for testing:** operating system, CPU, RAM, free disk.
2. **Goal:** personal prototype, or a product to ship (changes licences and device choice).
3. **Platform:** option B, or another.
4. **The 80% definition** above, and any task that must be in the list.
5. **Languages** for speech (English only at first?).
6. **Repository:** this one is your public GitHub profile repo. A separate private repository is recommended before code starts.

## Sources

- [LiteRT-LM on Android](https://developers.google.com/edge/litert-lm/android)
- [LiteRT-LM performance post](https://developers.googleblog.com/blazing-fast-on-device-genai-with-litert-lm/)
- [AppFunctions overview](https://developer.android.com/ai/appfunctions)
- [FunctionGemma announcement](https://blog.google/innovation-and-ai/technology/developers-tools/functiongemma/)
- [20-command informal test](https://urgent.news/2026/12/02/i-gave-gemini-and-a-tiny-offline-model-the-same-20-phone-commands-the)
- [AOSP build RAM note](https://emteria.com/blog/android-17-ram-build-requirement)
- [openWakeWord model licence](https://huggingface.co/davidscripka/openwakeword)
- [Emulator extended controls](https://developer.android.com/studio/run/emulator-extended-controls)

Model file size and licence, permission levels and emulator image availability were checked against Hugging Face, AOSP source and Google's SDK repository. The other figures come from search summaries of the pages above; phase 0 re-checks the ones that affect design.
