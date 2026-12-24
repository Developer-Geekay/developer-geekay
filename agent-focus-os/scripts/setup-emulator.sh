#!/usr/bin/env bash
# Creates the Android 17 AOSP ("default", test-keys) virtual device and starts it with a writable system.
# Keep this terminal open; run install-system-app.sh in another.
set -euo pipefail
cd "$(dirname "$0")/.."
. scripts/common.sh
: "${ANDROID_HOME:?set ANDROID_HOME to your Android SDK folder}"
ABI=x86_64
case "$(uname -m)" in arm64 | aarch64) ABI=arm64-v8a ;; esac
IMAGE="system-images;android-37.0;default;$ABI"
AVD=hexaos
BIN="$ANDROID_HOME/cmdline-tools/latest/bin"

[ -z "$WINDOWS" ] || export ANDROID_AVD_HOME="${ANDROID_AVD_HOME:-$(cygpath -m "$PWD/.avd")}" # C: is often short of space

missing=()
for pkg in "$IMAGE" platform-tools emulator; do
    [ -d "$ANDROID_HOME/${pkg//;//}" ] || missing+=("$pkg")
done
if [ ${#missing[@]} -gt 0 ]; then
    if [ -n "$WINDOWS" ]; then # sdkmanager.bat breaks package names at the semicolons
        "$BIN/android.exe" --no-metrics --sdk="$(cygpath -m "$ANDROID_HOME")" sdk install "${missing[@]//;//}"
    else
        "$BIN/sdkmanager" "${missing[@]}"
    fi
fi
if ! "$ANDROID_HOME/emulator/emulator$EXE" -list-avds | tr -d '\r' | grep -qx "$AVD"; then
    [ -z "${ANDROID_AVD_HOME:-}" ] || mkdir -p "$ANDROID_AVD_HOME"
    echo no | "$BIN/avdmanager$BAT" create avd -n "$AVD" -k "$IMAGE" -d pixel_7
    cfg="${ANDROID_AVD_HOME:-$HOME/.android/avd}/$AVD.avd/config.ini"
    sed -i.bak -e '/^hw.ramSize/d' -e '/^disk.dataPartition.size/d' -e '/^hw.audioInput/d' "$cfg"
    printf 'hw.ramSize=8192\ndisk.dataPartition.size=16G\nhw.audioInput=yes\n' >> "$cfg"
fi
exec "$ANDROID_HOME/emulator/emulator$EXE" -avd "$AVD" -writable-system -no-snapshot -allow-host-audio
