#!/usr/bin/env bash
# Installs the built APK as a privileged system app on the running writable emulator.
set -euo pipefail
cd "$(dirname "$0")/.."
: "${ANDROID_HOME:?set ANDROID_HOME}"
. scripts/common.sh
APK=app/build/outputs/apk/debug/app-debug.apk
[ -f "$APK" ] || { echo "build first: ./gradlew assembleDebug"; exit 1; }
[ -s keys/platform.p12 ] || { echo "run scripts/fetch-deps.sh, then rebuild"; exit 1; }

boot() {
    adb wait-for-device
    until [ "$(adb shell getprop sys.boot_completed | tr -d '\r')" = 1 ]; do sleep 2; done
    adb root >/dev/null
    adb wait-for-device
}

boot
# The first remount disables verity and needs a reboot before the partitions become writable.
if ! adb remount 2>&1 | tee /dev/stderr | grep -q "Remount succeeded" \
    || ! adb shell 'touch /system_ext/.w && rm /system_ext/.w' 2>/dev/null; then
    adb reboot
    boot
    adb remount
fi

DIR=/system_ext/priv-app/HexaAgent
adb shell mkdir -p "$DIR"
adb push "$APK" "$DIR/HexaAgent.apk"
adb push system/privapp-permissions-dev.hexaos.agent.xml /system_ext/etc/permissions/
adb reboot
boot
adb shell pm grant dev.hexaos.agent android.permission.RECORD_AUDIO
adb shell pm path dev.hexaos.agent
