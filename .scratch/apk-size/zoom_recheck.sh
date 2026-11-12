#!/usr/bin/env bash
# Re-captures only the two 3x zoom views on the final staging build (debuggable, needed for the launch script; its 40 map GLBs match the commit byte for byte) (run inside the emulator lock).
set -euo pipefail
cd "$(dirname "$0")/../.."
export ANDROID_SERIAL=emulator-5554
DEVICE=emulator-5554; PKG=com.ambientintent.olymp; APK=app/build/outputs/apk/staging/app-staging.apk
out=.scratch/apk-size/after-final; mkdir -p "$out"
adb -s $DEVICE install -r "$APK" >/dev/null
want=$(md5 -q "$APK")
base=(tour-off weather-offline "language english" "wait 3000")
CH="sun-time 2026-11-12T10:00:00Z"
shot() {
  local name=$1; shift
  SETTLE_SECONDS=50 tools/emu_capture.sh "apksize-final-$name" "${base[@]}" "$@" >/dev/null
  mv ".scratch/evidence/apksize-final-$name.png" "$out/$name.png"
  p=$(adb -s $DEVICE shell pm path $PKG | sed 's/package://' | tr -d '\r')
  have=$(adb -s $DEVICE shell md5sum "$p" | cut -d' ' -f1)
  [ "$have" = "$want" ] && echo "$name ok (apk md5 matches)" || echo "$name INVALID: installed apk changed"
}
shot matterhorn-terrain-zoom3 "$CH" "front 0" explore "wait 8000" "tab trail" "style terrain" "wait 2000" "zoom 3"
shot rigi-aerial-zoom3 "$CH" "front 3" explore "wait 8000" "tab trail" "style aerial" "wait 2000" "zoom 3"
adb -s $DEVICE shell am force-stop $PKG
