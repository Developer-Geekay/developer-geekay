#!/usr/bin/env bash
# Usage: scripts/run-spike.sh perms|speech|llm|audio|mic|push-models
set -euo pipefail
cd "$(dirname "$0")/.."
: "${ANDROID_HOME:?set ANDROID_HOME}"
. scripts/common.sh
RUN="${1:?perms|speech|llm|audio|mic|push-models}"
FILES=/sdcard/Android/data/dev.hexaos.agent/files

if [ "$RUN" = push-models ]; then
    adb shell am start -W -n dev.hexaos.agent/.SpikeActivity >/dev/null # creates the app's folder
    adb shell mkdir -p "$FILES/models"
    adb push models/gemma-4-E2B-it.litertlm models/tts "$FILES/models/"
    exit
fi

[ "$RUN" != mic ] || adb emu avd hostmicon # otherwise the emulator can record pure silence
adb logcat -c
adb shell am start -n dev.hexaos.agent/.SpikeActivity --es run "$RUN" >/dev/null
mkdir -p results
# Follow the log until the app reports the run as finished (Ctrl-C if the app crashes).
sed -u "/--- done $RUN ---/q" < <(adb logcat -v brief -s AgentSpike:I) | tee "results/$RUN.log"
if [ "$RUN" = mic ]; then echo "(a peak level near 0% means silence: check the microphone, or its mute key)"; fi
