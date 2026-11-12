#!/usr/bin/env bash
# qa_run.sh <outdir> <apk> <batch>... ; each batch is "<script-file>:<plan-file>"
# Takes the shared emulator lock, installs <apk>, runs each batch (relaunch + timed shots). A shot
# taken after the package was replaced or the process changed is discarded (BAD); before each batch
# the APK is reinstalled if someone replaced it, and a batch that lost shots is retried twice.
set -uo pipefail
PKG=com.ambientintent.olymp; DEV=emulator-5554
LOCK="/Users/rob/Library/Application Support/Claude/side-session-notes/local_4ed0149a-c277-43d8-811b-2cf87d13ab98/emu-lock.sh"
out=$1; apk=$2; shift 2; mkdir -p "$out"
"$LOCK" acquire polish-qa
trap '"$LOCK" release polish-qa' EXIT
upd() { adb -s $DEV shell dumpsys package $PKG | grep lastUpdateTime | head -1; }
install() { adb -s $DEV install -r "$apk" | tail -1; sleep 4; u0=$(upd); }
install
run_batch() {
  local script=$1 plan=$2 bad=0
  [ "$(upd)" != "$u0" ] && { echo "package replaced by someone else; reinstalling"; install; }
  touch "$(dirname "$LOCK")/emulator.lock"
  adb -s $DEV shell am force-stop $PKG
  adb -s $DEV shell "run-as $PKG sh -c 'mkdir -p files && cat > files/debug_launch'" < "$script"
  sleep 1; pico-cli app launch $PKG --device $DEV >/dev/null; local t0; t0=$(date +%s); local pid=""
  while read -r at name <&3; do
    [ -z "${at:-}" ] && continue
    d=$(( at - ($(date +%s) - t0) )); [ $d -gt 0 ] && sleep $d
    p=$(adb -s $DEV shell pidof $PKG | tr -d '\r'); [ -z "$pid" ] && pid=$p
    tmp=$(mktemp -d); adb -s $DEV emu screenrecord screenshot "$tmp" >/dev/null
    if [ -z "$p" ] || [ "$p" != "$pid" ] || [ "$(upd)" != "$u0" ]; then echo "BAD $name (pid $pid->$p or reinstalled)"; rm -rf "$tmp"; bad=1; continue; fi
    mv "$(ls -t "$tmp"/*.png | head -1)" "$out/$name.png"; rmdir "$tmp"; echo "$name @$(( $(date +%s) - t0 ))s"
  done 3< "$plan"
  return $bad
}
for batch in "$@"; do
  for attempt in 1 2 3; do
    run_batch "${batch%%:*}" "${batch##*:}" && break
    echo "retrying $(basename "${batch%%:*}") (attempt $((attempt + 1)))"
  done
done
