#!/usr/bin/env bash
# Before/after captures for the size pass: [PLACES="taishan rigi saentis"] .scratch/size2/capture.sh <phase> <staging-apk> [repeats]
# Takes the shared emulator lock, installs the APK, opens the Taishan, Rigi and Säntis place Stages
# from a fixed head pose (place-eyes 1.6 m, ahead) and saves the composited view to
# .scratch/size2/<phase>/<place>-<n>.png, plus the perf-log marks (files/perf.log) to <place>-<n>.log.
set -uo pipefail
cd "$(dirname "$0")/../.."
phase=$1; apk=$2; reps=${3:-1}
DEV=emulator-5554; PKG=com.ambientintent.olymp
LOCK="/Users/rob/Library/Application Support/Claude/side-session-notes/local_4ed0149a-c277-43d8-811b-2cf87d13ab98/emu-lock.sh"
out=.scratch/size2/$phase; mkdir -p "$out"
"$LOCK" acquire size-pass
trap '"$LOCK" release size-pass' EXIT
adb -s $DEV install -r "$apk" | tail -1
md5=$(md5 -q "$apk")
base=(tour-off weather-offline "language english" perf-log "place-eyes 1.6 0" "wait 3000")
CH="sun-time 2026-11-12T10:00:00Z"; AS="sun-time 2026-11-12T03:00:00Z"
shot() {
  local name=$1 settle=$2; shift 2
  touch "$(dirname "$LOCK")/emulator.lock"
  adb -s $DEV shell am force-stop $PKG
  printf '%s\n' "${base[@]}" "$@" | adb -s $DEV shell "run-as $PKG sh -c 'mkdir -p files && cat > files/debug_launch'"
  sleep 2; pico-cli app launch $PKG --device $DEV >/dev/null; sleep "$settle"
  local tmp; tmp=$(mktemp -d); adb -s $DEV emu screenrecord screenshot "$tmp" >/dev/null
  mv "$(ls -t "$tmp"/*.png | head -1)" "$out/$name.png"; rmdir "$tmp"
  adb -s $DEV shell "run-as $PKG cat files/perf.log" > "$out/$name.log" 2>/dev/null
  # the shot counts only if this APK is still installed and our script still in place
  local inst; inst=$(adb -s $DEV shell pm path $PKG | tr -d '\r' | sed 's/package://')
  [ "$(adb -s $DEV shell md5sum "$inst" | cut -d' ' -f1)" = "$md5" ] || echo "WARNING $name: APK replaced"
  adb -s $DEV shell "run-as $PKG cat files/debug_launch" | grep -q "place-eyes" || echo "WARNING $name: debug_launch replaced"
  echo "$out/$name.png $(grep -E 'place scene loaded|place stage opened' "$out/$name.log" | tr '\n' ' ')"
}
want() { [[ " ${PLACES:-taishan rigi saentis} " == *" $1 "* ]]; }
for i in $(seq 1 "$reps"); do
  want taishan && shot taishan-$i 75 "$AS" "country china" "wait 2000" "front 1" "wait 2000" explore "wait 8000" "place 3"
  [ "$i" = 1 ] || continue
  want rigi && shot rigi-$i 50 "$CH" "front 3" explore "wait 8000" "place 4"
  want saentis && shot saentis-$i 50 "$CH" "front 4" explore "wait 8000" "place 2"
done
adb -s $DEV shell am force-stop $PKG
