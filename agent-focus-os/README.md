# Agent Focus OS

Voice-first Android agent with an on-device model. Plan: [`../docs/agent-focus-os/PLAN.md`](../docs/agent-focus-os/PLAN.md).
Current results: [`../docs/agent-focus-os/PHASE0.md`](../docs/agent-focus-os/PHASE0.md).

| Folder | Contents |
|---|---|
| `app/` | Android test bench (phase 0) |
| `eval/` | Commands and tool definitions shared by host and device tests |
| `spikes/` | Host measurements (Python) |
| `scripts/` | Dependencies, emulator, system-app install, test runs |
| `system/` | Privileged permission allowlist |

## Run on your computer (macOS or Linux; on Windows use WSL2 or Git Bash, untested)

Needs: Android Studio (or the SDK command-line tools), JDK 17 or newer, Python 3, OpenSSL, and roughly
30 GB of free disk. Everything used here is free of charge.

```bash
export ANDROID_HOME="$HOME/Android/Sdk"   # macOS: $HOME/Library/Android/sdk
scripts/fetch-deps.sh                     # about 2.6 GB
./gradlew assembleDebug
scripts/setup-emulator.sh                 # leave running
```

In a second terminal, with `ANDROID_HOME` set again:

```bash
scripts/install-system-app.sh
scripts/run-spike.sh perms
scripts/run-spike.sh push-models
scripts/run-spike.sh speech    # also makes the recordings for "audio"
scripts/run-spike.sh llm
scripts/run-spike.sh audio
scripts/run-spike.sh mic       # speak after "speak now"
```

Logs land in `results/`. For `mic`, turn on **Extended controls > Microphone > Virtual microphone uses host audio input**.

## Host measurements

```bash
python3 -m venv .venv && . .venv/bin/activate && pip install -r spikes/requirements.txt
python spikes/tool_eval.py models/gemma-4-E2B-it.litertlm
```
