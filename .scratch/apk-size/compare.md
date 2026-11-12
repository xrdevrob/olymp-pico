| Category | Before (MB) | After (MB) | Change |
| --- | ---: | ---: | ---: |
| assets: history images | 44.92 | 30.58 | -14.33 |
| assets: Gaussian splats (.spz, stored) | 34.14 | 34.14 | +0.00 |
| assets: panorama place scenes (-pano.glb) | 23.69 | 23.69 | +0.00 |
| assets: terrain-style maps (landscape/puck-terrain.glb) | 13.54 | 9.86 | -3.68 |
| assets: satellite maps (landscape/puck.glb) | 7.39 | 5.15 | -2.24 |
| dex | 5.75 | 5.74 | -0.02 |
| assets: terrain heights (.bin) | 1.81 | 1.81 | +0.00 |
| resources (res/, resources.arsc) | 0.82 | 0.82 | +0.00 |
| assets: weather models (wind session) | 0.35 | 0.35 | +0.00 |
| assets: splat surround domes (-dome.glb) | 0.25 | 0.25 | +0.00 |
| assets: other (box.usdz) | 0.17 | 0.00 | -0.17 |
| assets: other (catalogue.json) | 0.14 | 0.14 | +0.00 |
| assets: other models (stage, sky, hiker, story) | 0.11 | 0.10 | -0.00 |
| META-INF (signatures) | 0.02 | 0.02 | -0.00 |
| other | 0.01 | 0.01 | -0.00 |
| native libs | 0.01 | 0.01 | +0.00 |
| assets: other (dexopt/baseline.prof) | 0.01 | 0.01 | -0.00 |
| **APK file** | **133.23** | **112.79** | **-20.44 (-15%)** |

## 3x zoom recheck on the final build (12 Nov, 22:10)

Recaptured `matterhorn-terrain-zoom3` and `rigi-aerial-zoom3` into `after-final/` (PNGs ignored)
with `zoom_recheck.sh`, inside the shared emulator lock, after a cold emulator restart. Build:
the staging APK of 5df9074 (the launch script needs a debuggable app; its 40 map GLBs match the
committed files byte for byte), and the installed APK's md5 was checked after each shot.
`zoom3-final-detail.jpg` shows the map area before (left) and after (right): terrain, relief shading,
strata walls, aerial texture, route and pins are the same. The only visible difference is the glass
UI's tint (panels and the selected rail button), which comes from the emulator's glass compositing and
not from any asset changed here.
