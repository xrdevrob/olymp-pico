#!/bin/bash
# Holds a key in the PICO Emulator window to move its camera (macOS key codes:
# 13 W forward, 1 S back, 0 A left, 2 D right, 12 Q down, 14 E up).
#   tools/dev/emukey.sh <keycode> <seconds>
osascript -e 'tell application "System Events" to tell process "qemu-system-aarch64" to set frontmost to true' -e 'delay 0.3' -e "tell application \"System Events\"" -e "key down $1" -e "delay $2" -e "key up $1" -e 'end tell'
