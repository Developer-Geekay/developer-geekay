#!/usr/bin/env bash
# Installs the built APK as a privileged system app on the running writable emulator.
set -euo pipefail
cd "$(dirname "$0")/.."
ADB="${ANDROID_HOME:?set ANDROID_HOME}/platform-tools/adb"
APK=app/build/outputs/apk/debug/app-debug.apk
[ -f "$APK" ] || { echo "build first: ./gradlew assembleDebug"; exit 1; }
[ -s keys/platform.p12 ] || { echo "run scripts/fetch-deps.sh, then rebuild"; exit 1; }

boot() {
    "$ADB" wait-for-device
    until [ "$("$ADB" shell getprop sys.boot_completed | tr -d '\r')" = 1 ]; do sleep 2; done
    "$ADB" root >/dev/null
    "$ADB" wait-for-device
}

boot
# The first remount disables verity and needs a reboot before the partitions become writable.
if ! "$ADB" remount 2>&1 | tee /dev/stderr | grep -q "Remount succeeded" \
    || ! "$ADB" shell 'touch /system_ext/.w && rm /system_ext/.w' 2>/dev/null; then
    "$ADB" reboot
    boot
    "$ADB" remount
fi

DIR=/system_ext/priv-app/FocusAgent
"$ADB" shell mkdir -p "$DIR"
"$ADB" push "$APK" "$DIR/FocusAgent.apk"
"$ADB" push system/privapp-permissions-dev.focusos.agent.xml /system_ext/etc/permissions/
"$ADB" reboot
boot
"$ADB" shell pm grant dev.focusos.agent android.permission.RECORD_AUDIO
"$ADB" shell pm path dev.focusos.agent
