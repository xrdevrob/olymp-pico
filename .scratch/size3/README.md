# Size pass 3 (V4)

Release APK **118.49 → 112.17 MB (−6.32 MB, −5.3%)** on `claude/size-loop-856644`, in three
commits, nothing lost: every change is lossless or provably equivalent. Unit tests
(`./gradlew testDebugUnitTest`) pass after each round; `assembleRelease` builds. No emulator or device
was used.

| Folder | Before (MB) | After (MB) | Change |
| --- | ---: | ---: | ---: |
| assets/splats | 34.14 | 33.21 | −0.93 |
| assets/images | 30.58 | 30.58 | 0 |
| assets/models (panoramas) | 15.13 | 15.13 | 0 |
| assets/models (maps) | 15.02 | 11.69 | −3.33 |
| assets/narration | 14.12 | 14.12 | 0 |
| classes.dex | 5.81 | 3.79 | −2.01 |
| assets/models (other: heights, dome, weather, stage) | 2.52 | 2.52 | 0 |
| res | 0.47 | 0.47 | 0 |
| resources.arsc | 0.35 | 0.31 | −0.04 |
| **APK file** | **118.49** | **112.17** | **−6.32** |

Sizes are compressed bytes in the APK (`compare.py before.apk r3.apk`; `folders.py`, `glbinfo.py`
are the other helpers here). APKs and listings: `before.apk`, `r1.apk`…`r3.apk`, `before-lv.txt`.

## Round 1: map GLB geometry as EXT_meshopt_compression (−3.33 MB), commit 79ec7bd

`tools/glb_meshopt.mjs`, run at the end of `tools/build_models.py`, rewrites the 40 map GLBs
(landscape and puck, both styles): per primitive it renumbers the vertices after a vertex-cache
optimisation (meshoptimizer `reorderMesh`), then meshopt-encodes every vertex and index bufferView
(ATTRIBUTES / TRIANGLES, no filters) into buffer 0, with the bufferViews on an empty fallback buffer.
Images are untouched. Positions stay float32.

- Lossless: each vertex keeps its exact bytes, each triangle its three vertices and winding. The tool
  decodes what it wrote and compares (vertex streams byte for byte, triangles as sets, since the
  index codec may rotate a triangle's vertices) before writing.
- Rebuild check: `build_models.py` reproduced all 40 shipped GLBs byte for byte before the change.
- Loader support: EXT_meshopt_compression is in the Spatial SDK 6.1 table of supported glTF
  extensions (`spatial-sdk_resource-management_model.md`), and the PICO OS image
  (`emulator/system-images/system.img`, read as a file) contains Filament gltfio, cgltf and the
  meshoptimizer decoder (`meshopt_decodeVertexBuffer`, `meshopt_decodeIndexSequence`,
  `meshopt_decodeFilterOct`…). The streams use the original codec versions (vertex 0xA0, index
  0xE1), which every meshopt decoder reads. meshoptimizer is pinned at 0.22.0 (`tools/package.json`).
- Khronos validator: 81 of 81 GLBs, 0 errors (it only notes it can't validate the extension).
- The app loads every GLB through `Entity.loadSuspend("asset://…")` and never parses GLB bytes;
  collision boxes are explicit sizes, not from the mesh.

## Round 2: R8 no longer keeps the whole Kotlin stdlib (−2.01 MB), commit 177d655

`com.pico.spatial.core:core` and `com.pico.spatial.foundation:foundation` 6.1.9 ship
`-keep class kotlin.** { *; }` in their consumer rules (the recipe for publishing a Kotlin library).
`app/build.gradle.kts` now ignores those two AARs' rules (`optimization.keepRules.ignoreFrom`, AGP
8.13) and reads `app/pico-sdk-rules.pro`: both files verbatim minus that line (comments say where they
came from; recopy when the SDK version changes).

- R8's merged configuration (`r8-config.txt` before, `r8-config-2.txt` after, from
  `-printconfiguration`) differs by exactly that one line.
- Why it's safe: no native methods anywhere in the app except androidx.graphics.path (the SDK talks to
  the system over Binder, so no JNI looks up Kotlin classes by name); no `Class.forName`,
  `simpleName`, `qualifiedName` in the app; the only Kotlin names reached reflectively are the
  stdlib's own optional lookups (`ReflectionFactoryImpl`, coroutine `DebugMetadata`), which fail
  soft and are covered by the stdlib's rules. ServiceLoader files keep the same shape as before.
- **This is the one change a launch would confirm**: R8 changes show at run time, not in unit tests.
  A one-minute smoke test on a headset (open a hike, a Stage, a timeline, narration) settles it; if
  anything breaks, revert 177d655 alone.

## Round 3: SPZ gzip streams re-deflated with zopfli (−0.93 MB), commit 04abcce

`tools/splats/splat_ops.save_spz` now rewrites each SPZ's gzip stream with zopfli (15 iterations)
and checks it inflates to the same bytes. Eiger 6.49 → 6.22 MB, Taishan 27.65 → 26.99 MB. The
inflated data is identical to what shipped (SHA-256 unchanged), so the SPZ reader sees the same
input. `slim.py` rebuilt both shipped splats byte for byte before the change. Needs `zopfli` on PATH
(or `ZOPFLI`).

## Tried, not shipped

| Candidate | Saves | Why not |
| --- | ---: | --- |
| Historic pictures as AVIF (4:2:0), each at the lowest quality matching the shipped WebP's SSIM, luma PSNR and chroma PSNR against the raw source | 30.41 → 30.93 MB overall; 0.74 MB keeping whichever is smaller per picture | Chroma PSNR is what binds (luma is far above the bar). Too little for a slower decoder and a format change. `avif-all-strict.txt` |
| Same, matching SSIM and luma PSNR only | ~15% on a 6-picture sample (~4.5 MB est.) | Chroma PSNR drops up to 1.6 dB (e.g. matterhorn-solvay-now 41.2 → 39.5 dB): probably invisible, but not provable offline. Headset call. |
| AVIF 4:4:4 at the strict bar | 30.41 → 31.13 MB (0.54 MB at best per picture) | Larger overall; AV1 4:4:4 also needs the High profile decoder. `avif-all-444.txt` |
| WebP from the source with a per-picture quality search (strict bar) | none | Chroma pins it at q85 already; the result was 10% larger. |
| Map positions as normalized int16 (KHR_mesh_quantization; positions are within ±0.32 m, so no node transform; 0.015 mm step) | 1.2 MB | The renderer's handling of quantized positions (bounds, culling, any CPU read assuming float) can't be checked offline; the previous pass avoided it for the same reason. Headset call. Prototype: `quantpos.py`. |
| Strata texture (68 KB JPEG in all 40 map GLBs) via mozjpeg at the q82 bar | 0.2 MB | Under 0.5 MB. Sharing it (and the identical landscape / landscape-terrain geometry) as external `uri` files would save ~2.6 + ~1 MB, but whether PICO resolves relative URIs from a GLB in assets needs a device. |
| `localeFilters` en + zh (library strings for ~90 locales) | 0.21 MB | Under 0.5 MB. |
| heights.bin as 2-D delta + byte-plane shuffle (lossless) | 0.74 MB | Needs the reader in `TrailLandscape.kt` changed: the performance / hands sessions own that file. Handed over. |
| Panorama JPEGs as progressive (jpegtran, lossless) | ~1 MB (est.) | Progressive decode of an 8192 × 4096 JPEG is slower and buffers all coefficients (~100 MB in stb_image); needs device timing. |
| zopfli on other deflated entries | — | The APK's own deflate is AGP's; not controllable without repacking. |
| Narration container | ~0.05 MB | Ogg overhead is tiny; the audio stays at 16 kbit/s. |
| `res/` PNGs | <0.3 MB | Under 0.5 MB. |

## Left for a headset

1. Smoke-test the R8 change (round 2) on a release build: hikes, Stage, timeline, narration.
2. A map and a puck render as before (round 1): the loader decodes meshopt; if a map were missing,
   revert 79ec7bd.
3. Historic pictures as AVIF at the luma-only bar (~4.5 MB): compare a few side by side.
4. Quantized map positions (1.2 MB) and shared external strata / geometry (~3.6 MB).
5. Taishan splat at slim 35% (from size pass 2, 3.5 MB).
