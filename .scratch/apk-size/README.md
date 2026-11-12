# APK size pass (V4)

- `before.txt`, `after.txt`: release APK by category (`apk_breakdown.py <apk> -v`), before and after.
- `compare.md`: the two side by side (`apk_compare.py before.apk after.apk`).
- `compare-sheet.jpg`: emulator captures, each pair before | after (carousel; Matterhorn satellite,
  terrain and 3x zoom; Rigi satellite 3x zoom; Taishan terrain; Matterhorn, Rigi and Säntis
  panoramas; a historic picture; the Taishan splat, which the emulator drew in neither run).
- `detail-compare.jpg`, `aerial-detail.jpg`: full-resolution crops, before | after.
- `place-load-repeats.txt`: place-scene load times with the WebP panoramas that were tried and left
  out ("after" there is that trial, not the final build, whose panoramas are unchanged).
- `map-decode.txt`: JPEG against WebP decode time of the map textures.
- `capture_set.sh <phase> <apk>`: the capture script (PICO emulator, staging build).

The emulator was shared with other sessions; shots in `aerial-detail.jpg` and the Matterhorn and
Taishan terrain shots were verified to run this build and this launch script (APK md5 and
`files/debug_launch` checked after the shot).
