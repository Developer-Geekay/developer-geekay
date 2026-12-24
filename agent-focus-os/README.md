# Hexa OS (working name)

Voice-first Android agent with an on-device model. Plan: [`../docs/agent-focus-os/PLAN.md`](../docs/agent-focus-os/PLAN.md).
Current results: [`../docs/agent-focus-os/PHASE0.md`](../docs/agent-focus-os/PHASE0.md).

| Folder | Contents |
|---|---|
| `app/` | Android test bench (phase 0) |
| `eval/` | Commands and tool definitions shared by host and device tests |
| `spikes/` | Host measurements (Python) |
| `scripts/` | Dependencies, emulator, system-app install, test runs |
| `system/` | Privileged permission allowlist |

## Run on your computer (macOS, Linux, or Windows with Git Bash)

Needs: Android Studio (or the SDK command-line tools), JDK 17 or newer, Python 3, OpenSSL, and roughly
30 GB of free disk. Everything used here is free of charge.

```bash
export ANDROID_HOME="$HOME/Android/Sdk"   # macOS: $HOME/Library/Android/sdk
                                          # Windows: $LOCALAPPDATA/Android/Sdk
scripts/fetch-deps.sh                     # about 2.6 GB
./gradlew assembleDebug
scripts/setup-emulator.sh                 # leave running
```

On Windows, run the emulator natively in Git Bash, not in WSL. If `java` is not found, set `JAVA_HOME` to
`C:/Program Files/Android/Android Studio/jbr`. The virtual device is stored in `.avd/`.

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

Logs land in `results/`. `mic` switches on the emulator's host microphone and prints the peak level; near 0% means it recorded silence.

## Host measurements

```bash
python3 -m venv .venv && . .venv/bin/activate && pip install -r spikes/requirements.txt
python spikes/tool_eval.py models/gemma-4-E2B-it.litertlm
```
