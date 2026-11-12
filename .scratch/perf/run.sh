#!/usr/bin/env bash
# Perf scenario runner (debug build, PICO emulator only).
#   .scratch/perf/run.sh <label> <scenario> [seconds]
# Reinstalls this worktree's debug APK, writes the scenario's launch script (perf-log on), cold
# starts the app, records OlympPerf/PlaceStage logcat for [seconds] and samples meminfo, into
# .scratch/perf/raw/<label>-<scenario>.log.
set -euo pipefail
PKG=com.ambientintent.olymp
DEVICE=emulator-5554
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
OUT="$ROOT/.scratch/perf/raw"
mkdir -p "$OUT"
label=$1; scenario=$2; secs=${3:-60}
common="perf-log
tour-off
weather-offline"
case $scenario in
  stress) body="wait 7000
explore
wait 6000
tab trail
wait 2000
rotate-map 90
wait 2000
zoom 1.4
wait 1500
zoom 1.4
wait 1500
zoom 1.5
wait 2500
rotate-map 120
wait 2500
zoom-reset
wait 2500
weather cloud
wait 2500
weather rain
wait 4000" ;;
  carousel) body="wait 7000
rotate 1
wait 2500
rotate 1
wait 2500
rotate 1
wait 2500
country china
wait 4000
country japan
wait 4000
country switzerland
wait 4000" ;;
  place) body="wait 7000
explore
wait 6000
place 1
wait 15000
hide-place
wait 4000" ;;
  story) body="wait 7000
explore
wait 7000
chapter 3
wait 6000
chapter 8
wait 6000
chapter 12
wait 6000
story-exit
wait 3000" ;;
  tour) body="wait 7000"
    for c in switzerland china japan; do
      body="$body
country $c
wait 3000"
      for i in 0 1 2 3 4; do body="$body
front $i
wait 1500
explore
wait 6000
back
wait 3000"; done
    done ;;
  idle) body="wait 1000" ;;
  *) echo "unknown scenario"; exit 1 ;;
esac
log="$OUT/$label-$scenario.log"
adb -s $DEVICE install -r -t "$ROOT/app/build/outputs/apk/debug/app-debug.apk" >/dev/null
adb -s $DEVICE shell am force-stop $PKG
printf '%s\n%s\n' "$common" "$body" | adb -s $DEVICE shell "run-as $PKG sh -c 'mkdir -p files && cat > files/debug_launch'"
sleep 2
adb -s $DEVICE logcat -c
start=$(date +%s)
adb -s $DEVICE shell am start -W -n $PKG/.platform.LaunchActivity > "$OUT/$label-$scenario.amstart" 2>&1 || true
( for t in $(seq 1 $((secs / 15))); do sleep 15; echo "=== meminfo t+$(( $(date +%s) - start ))s"; adb -s $DEVICE shell dumpsys meminfo $PKG | sed -n '/App Summary/,/TOTAL SWAP/p'; done ) > "$OUT/$label-$scenario.mem" &
mp=$!
sleep "$secs"
adb -s $DEVICE logcat -d -v time -s OlympPerf:I PlaceStage:I ActivityTaskManager:I > "$log"
wait $mp || true
adb -s $DEVICE shell dumpsys meminfo $PKG > "$OUT/$label-$scenario.meminfo-final"
adb -s $DEVICE shell am force-stop $PKG
echo "$log"
