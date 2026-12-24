#!/usr/bin/env bash
# Creates the Android 17 AOSP ("default", test-keys) virtual device and starts it with a writable system.
# Keep this terminal open; run install-system-app.sh in another.
set -euo pipefail
: "${ANDROID_HOME:?set ANDROID_HOME to your Android SDK folder}"
ABI=x86_64
case "$(uname -m)" in arm64 | aarch64) ABI=arm64-v8a ;; esac
IMAGE="system-images;android-37.0;default;$ABI"
AVD=focusos
BIN="$ANDROID_HOME/cmdline-tools/latest/bin"

"$BIN/sdkmanager" "$IMAGE" "platform-tools" "emulator"
if ! "$ANDROID_HOME/emulator/emulator" -list-avds | grep -qx "$AVD"; then
    echo no | "$BIN/avdmanager" create avd -n "$AVD" -k "$IMAGE" -d pixel_7
    cfg="${ANDROID_AVD_HOME:-$HOME/.android/avd}/$AVD.avd/config.ini"
    sed -i.bak -e '/^hw.ramSize/d' -e '/^disk.dataPartition.size/d' -e '/^hw.audioInput/d' "$cfg"
    printf 'hw.ramSize=8192\ndisk.dataPartition.size=16G\nhw.audioInput=yes\n' >> "$cfg"
fi
exec "$ANDROID_HOME/emulator/emulator" -avd "$AVD" -writable-system -no-snapshot -allow-host-audio
