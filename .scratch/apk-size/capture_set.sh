#!/usr/bin/env bash
# Before/after capture set for the APK size pass: .scratch/apk-size/capture_set.sh <phase> <apk>
# Installs <apk> on the PICO emulator, then captures each state into .scratch/apk-size/<phase>/
# and saves place-scene load times (PlaceStage "place scene loaded in N ms") to <phase>/load.txt.
set -euo pipefail
cd "$(dirname "$0")/../.."
phase=$1; apk=$2
DEVICE=emulator-5554; PKG=com.ambientintent.olymp
out=.scratch/apk-size/$phase; mkdir -p "$out"
adb -s $DEVICE install -r "$apk" >/dev/null
base=(tour-off weather-offline "language english" "wait 3000")
CH="sun-time 2026-11-12T10:00:00Z"   # 11:00 in Switzerland
AS="sun-time 2026-11-12T03:00:00Z"   # 11:00 in China, 12:00 in Japan
shot() {
  local name=$1; shift
  adb -s $DEVICE logcat -c
  SETTLE_SECONDS=${SETTLE:-40} tools/emu_capture.sh "apksize-$phase-$name" "${base[@]}" "$@" >/dev/null
  mv ".scratch/evidence/apksize-$phase-$name.png" "$out/$name.png"
  adb -s $DEVICE logcat -d | grep -E "place scene loaded|surround failed|FATAL|AssimpLoader|landscape .* ready +" | sed "s/^/$name: /" >> "$out/load.txt" || true
  echo "$out/$name.png"
}
: > "$out/load.txt"
SETTLE=25 shot carousel "$CH"
shot matterhorn-aerial "$CH" "front 0" explore "wait 8000" "tab trail" "style aerial"
shot matterhorn-terrain "$CH" "front 0" explore "wait 8000" "tab trail" "style terrain"
shot matterhorn-terrain-zoom3 "$CH" "front 0" explore "wait 8000" "tab trail" "style terrain" "wait 2000" "zoom 3"
shot rigi-aerial-zoom3 "$CH" "front 3" explore "wait 8000" "tab trail" "style aerial" "wait 2000" "zoom 3"
shot taishan-terrain "$AS" "country china" "wait 2000" "front 1" "wait 2000" explore "wait 8000" "tab trail"
shot place-rigi-pano "$CH" "front 3" explore "wait 8000" "place 4"
shot place-saentis-pano "$CH" "front 4" explore "wait 8000" "place 2"
shot place-matterhorn-pano "$CH" "front 0" explore "wait 8000" "place 1"
shot place-taishan-splat "$AS" "country china" "wait 2000" "front 1" "wait 2000" explore "wait 8000" "place 3"
shot history-picture "$CH" "front 0" explore "wait 8000" story "wait 2000" "chapter 1" "wait 2000" picture
adb -s $DEVICE shell am force-stop $PKG
