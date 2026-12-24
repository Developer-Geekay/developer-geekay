#!/usr/bin/env bash
# Usage: scripts/run-spike.sh perms|speech|llm|audio|mic|push-models
set -euo pipefail
cd "$(dirname "$0")/.."
ADB="${ANDROID_HOME:?set ANDROID_HOME}/platform-tools/adb"
RUN="${1:?perms|speech|llm|audio|mic|push-models}"
FILES=/sdcard/Android/data/dev.focusos.agent/files

if [ "$RUN" = push-models ]; then
    "$ADB" shell am start -W -n dev.focusos.agent/.SpikeActivity >/dev/null # creates the app's folder
    "$ADB" shell mkdir -p "$FILES/models"
    "$ADB" push models/gemma-4-E2B-it.litertlm models/tts "$FILES/models/"
    exit
fi

"$ADB" logcat -c
"$ADB" shell am start -n dev.focusos.agent/.SpikeActivity --es run "$RUN" >/dev/null
mkdir -p results
# Follow the log until the app reports the run as finished (Ctrl-C if the app crashes).
sed "/--- done $RUN ---/q" < <("$ADB" logcat -v brief -s AgentSpike:I) | tee "results/$RUN.log"
if [ "$RUN" = mic ]; then echo "(if it heard nothing, check the emulator's microphone setting)"; fi
