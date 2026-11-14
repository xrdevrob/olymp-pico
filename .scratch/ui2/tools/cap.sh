#!/usr/bin/env bash
# cap.sh <outdir> <name> [script lines...]: relaunch with a debug launch script, settle, screenshot.
set -euo pipefail
PKG=com.ambientintent.olymp; DEVICE=emulator-5554
OUT=$1; name=$2; shift 2; mkdir -p "$OUT"
script=$(printf '%s\n' "$@")
adb -s $DEVICE shell am force-stop $PKG </dev/null
adb -s $DEVICE shell "run-as $PKG sh -c 'mkdir -p files && cat > files/debug_launch'" <<<"$script"
sleep 2
pico-cli app launch $PKG --device $DEVICE >/dev/null </dev/null
sleep "${SETTLE_SECONDS:-14}"
tmp=$(mktemp -d)
adb -s $DEVICE emu screenrecord screenshot "$tmp" >/dev/null </dev/null
mv "$(ls -t "$tmp"/*.png | head -1)" "$OUT/$name.png"; rmdir "$tmp"; echo "$OUT/$name.png"
