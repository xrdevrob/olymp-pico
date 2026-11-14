#!/usr/bin/env bash
# batch.sh <outdir> <specfile> <apk>; spec lines: name|settle seconds|cmd1;cmd2;...
# Takes the shared emulator lock per capture and, inside it, reinstalls <apk> if the installed
# build differs (sessions share the emulator and install their own builds of the same package).
L="/Users/rob/Library/Application Support/Claude/side-session-notes/local_4ed0149a-c277-43d8-811b-2cf87d13ab98/emu-lock.sh"
T=$(dirname "$0"); OUT=$1; APK=$3; PKG=com.ambientintent.olymp; D=emulator-5554
export ANDROID_SERIAL=$D
want=$(md5 -q "$APK")
while IFS="|" read -r name settle cmds <&3; do
  [ -z "$name" ] && continue
  IFS=';' read -ra parts <<<"$cmds"
  "$L" acquire ui-polish >/dev/null
  p=$(adb -s $D shell pm path $PKG </dev/null | head -1 | tr -d '\r' | sed 's/^package://')
  have=$(adb -s $D shell md5sum "$p" </dev/null | cut -d' ' -f1)
  if [ "$have" != "$want" ]; then echo "reinstalling for $name"; adb -s $D install -r "$APK" </dev/null | tail -1; fi
  SETTLE_SECONDS=$settle "$T/cap.sh" "$OUT" "$name" "${parts[@]}" </dev/null || echo "FAIL $name"
  "$L" release ui-polish >/dev/null
done 3< "$2"
