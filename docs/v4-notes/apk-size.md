## A smaller download

The release APK went from 133.2 MB to 112.8 MB (−20.4 MB, −15%) with nothing visibly lost. Every
change is made in the asset pipeline (`tools/`), so the shipped files are rebuilt, not hand-edited. No
Kotlin changed. Sizes below are what each part takes inside the release APK (`assembleRelease`, R8
and resource shrinking on, `arm64-v8a` only).

| In the release APK | Before | After | Change |
| --- | ---: | ---: | ---: |
| Historic pictures (198) | 44.9 MB | 30.6 MB | −14.3 MB |
| Gaussian splats (Eiger, Taishan; stored uncompressed for mmap) | 34.1 MB | 34.1 MB | — |
| Panorama place scenes (11) | 23.7 MB | 23.7 MB | — |
| Terrain-style maps (15 landscapes, 15 pucks) | 13.5 MB | 9.9 MB | −3.7 MB |
| Satellite maps (5 landscapes, 5 pucks) | 7.4 MB | 5.2 MB | −2.2 MB |
| Code (dex) | 5.7 MB | 5.7 MB | — |
| Terrain heights for zooming | 1.8 MB | 1.8 MB | — |
| Resources | 0.8 MB | 0.8 MB | — |
| Weather models (rebuilt by the wind work) | 0.35 MB | 0.35 MB | — |
| Unused scaffold model (`box.usdz`) | 0.17 MB | removed | −0.17 MB |
| Everything else (catalogue, stage, sky, splat dome) | 0.5 MB | 0.5 MB | — |
| **APK** | **133.2 MB** | **112.8 MB** | **−20.4 MB** |

What changed:

- **Historic pictures fit the card that shows them.** The largest the app ever draws a picture is
  the large event card's picture box, 568 × 400 dp, which is 1136 × 800 panel pixels at PICO's 2 px
  per dp. Pictures were stored 1280 px on their longer side, so tall ones carried up to 60% more
  pixels than any screen showed. They are now fitted within 1136 × 800 and stored as WebP
  (`tools/history_images.py`), from the same Commons originals. The quality is the lowest whose SSIM
  against the resized original matched that of the JPEGs they replace (WebP 85 against JPEG 82), so
  nothing the JPEG kept is lost; Android decodes WebP natively.
- **Map textures as WebP.** The landscape and puck maps now carry WebP images (`EXT_texture_webp`,
  which PICO's loader lists as supported). Qualities are chosen the same way: aerial photos WebP 80
  against JPEG 84–85, relief maps WebP 88 against JPEG 82 (their flat tints and fine contours need
  more). In the APK, where GLBs are deflated, a map image takes 25–30% less. The strata on the side
  walls stay JPEG: as WebP they needed more bytes for the same detail.
- **Lighter map geometry.** Normals are stored as 8-bit and texture coordinates as 16-bit values
  (`KHR_mesh_quantization`, also supported): a 127th of a unit normal and a 65,535th of the texture
  are finer than shading or sampling can show. The triangle list, which Delaunay produces in no
  useful order, is sorted by vertex, so the APK's compression finds far more repeats in it.
  Together these take about 4 MB off the 40 map models. Positions stay 32-bit floats: quantizing
  them needs a scaling transform on the model's node, which is the entity the app moves and scales.
  The zoomed terrain is unaffected: it is rebuilt from the height grid and only borrows the map's
  materials.
- **Removed what the app never reads.** The scaffold's `box.usdz`, and the copy of the model manifest
  in the app's assets (the catalogue build reads it from `assets-src/`). Compose's UI tooling is now a
  debug-only dependency.

The pipeline is shared in `tools/glb_compact.py`, and `tools/build_models.py` uses it. Rebuilding with
an unchanged pipeline reproduces the committed files byte for byte, so the result is reproducible.
Every rebuilt map passes the Khronos glTF validator with no errors.

### Checked in the emulator

Before and after captures, at the same sun time and in English: the carousel; the Matterhorn on its
satellite and terrain maps, and zoomed in 3×; the Rigi on its satellite map, zoomed 3×; Taishan's
terrain map; the Rigi, Säntis and Matterhorn panoramas and the Taishan splat; and a historic picture
opened large. Side by side at full resolution they cannot be told apart, including the lighting on the
terrain, which depends on the normals. The splat drew in neither run (the emulator's limitation; the
splats are unchanged). Both the release and the staging builds install and run. The size tables and
capture sheets are in `.scratch/apk-size/`.

Loading: the panoramas and splats are the same files as before, so place scenes load as before. A
WebP map decodes about three times slower than its JPEG did, but in absolute terms the cost is small:
on a Mac, a satellite landscape takes 76 ms instead of 24, a relief landscape 18 ms instead of 6, and a
puck 2–21 ms. This happens on the loader thread, and the carousel's front mountain is loaded before
Explore is tapped (`LandscapePreloader`), so the wait does not show. The historic pictures decode
faster than before, having fewer pixels.

### Tried and left out

- **WebP or compact geometry for the panoramas.** At equal SSIM, WebP saves only 5–10% on the
  detailed 360° photos (Rigi, Säntis) and decodes 4× slower (8192 × 4096: 555 ms against 133 ms on a
  Mac), a noticeable wait on a place scene's first frame (in the emulator, Rigi and Matterhorn took
  about half a second longer on average over three runs each). The softer panoramas, partly continued from a
  photo, save 30–40% on disk, but their JPEGs deflate well in the APK and WebP does not, which left
  0–15%, and two came out larger. The sphere's geometry, a regular grid, already compressed well, and
  quantizing it gained nothing. The panoramas are unchanged.
- **KTX2 / Basis Universal (not tried).** Supported (`KHR_texture_basisu`), and it saves GPU memory,
  not download size: its high-quality mode (UASTC) makes files several times larger than JPEG, and its
  small mode (ETC1S) is known for blocking on smooth gradients like the relief tints. Worth a look if
  memory ever becomes the limit.
- **Draco or meshopt geometry compression, for now.** The SDK documents both, but its glTF loader is
  Assimp-based (as its logs show), and which compressed forms that build decodes has to be proven in
  the emulator before every map depends on it; a model it cannot read simply does not appear. The maps'
  geometry is still about 7.8 MB of the APK, so meshopt could plausibly save another 3–4 MB. It needs a
  new encoder in the pipeline (an npm package) and a full round of checks, so it is left for later.
- **Smaller splats.** Both are already at spherical-harmonics degree 0 (colour only), recompressing
  their gzip saves under 0.5%, and they must stay stored uncompressed for PICO to mmap them. Pruning
  more Gaussians was ruled out earlier: Taishan's foliage close to the viewer went soft at 50%, and the
  difference between the 25% it ships with and anything in between can only be judged on a headset.
- **Shrinking the code.** R8 already removes all but three Compose tooling classes. The broadest keep
  rule, all of the Kotlin standard library (978 classes), comes from PICO's own Spatial SDK
  (`core-6.1.9` consumer rules), which an app cannot safely drop.
- **The terrain heights.** 16-bit grids that barely compress (1.8 MB); delta-coding them would mean
  changing the zoom code that reads them, which other V4 work owns.

Not counted: the narration audio and the rebuilt weather models from the other V4 work land
separately; the weather models take 0.35 MB today.
