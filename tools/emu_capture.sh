#!/usr/bin/env bash
# Capture an app state in the PICO Emulator (debug builds only).
#
#   tools/emu_capture.sh <name> ["<script line>" ...]
#
# Writes the script lines to the app's files/debug_launch (see
# ExploreViewModelFactory.DEBUG_SCRIPT), relaunches the app and saves the
# emulator's composited view to .scratch/evidence/<name>.png. With no script
# lines the app starts in its default state.
set -euo pipefail

PKG=com.ambientintent.olymp
DEVICE=${DEVICE:-emulator-5554}
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
OUT="$ROOT/.scratch/evidence"
name=$1
shift
mkdir -p "$OUT"

script=$(printf '%s\n' "$@")
adb -s "$DEVICE" shell am force-stop "$PKG"
if [[ $# -gt 0 ]]; then
  adb -s "$DEVICE" shell "run-as $PKG sh -c 'mkdir -p files && cat > files/debug_launch'" <<<"$script"
else
  adb -s "$DEVICE" shell "run-as $PKG rm -f files/debug_launch"
fi
sleep 2
pico-cli app launch "$PKG" --device "$DEVICE" >/dev/null
sleep "${SETTLE_SECONDS:-12}"

tmp=$(mktemp -d)
adb -s "$DEVICE" emu screenrecord screenshot "$tmp" >/dev/null
mv "$(ls -t "$tmp"/*.png | head -1)" "$OUT/$name.png"
rmdir "$tmp"
echo "$OUT/$name.png"
