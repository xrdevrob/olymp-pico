# Size pass 2 (V4 polish)

Release APK **127.03 → 118.47 MB (−8.56 MB, −6.7%)**, all from the panoramas. Per-folder table and
per-panorama sizes: `apk-compare.md`. Unit tests (`./gradlew testDebugUnitTest`): pass.

## Panoramas: re-encoded, shipped

`tools/splats/panorama.py` now encodes each panorama with mozjpeg (baseline, `-tune-ssim`) at the
lowest quality whose SSIM **and** luma PSNR against the source are at least those of a standard JPEG
at q82 (the historic pictures' bar). `panorama.py rebuild` re-encodes all 11 from their sources; at the
old q86 each rebuilt byte for byte first, so nothing changed except the encoder. Resolution
(8192 × 4096) and baseline coding are unchanged.

- Rigi 8.78 → 5.00 MB in the APK (q55), Säntis 6.49 → 4.01 (q65); all 11: 23.69 → 15.13 MB.
- Against the source: Rigi SSIM 0.9711 → 0.9507 (bar 0.9445), Säntis 0.9850 → 0.9788 (bar 0.9772);
  each scene's numbers are in its sidecar (`assets-src/splats/*.json`, `panorama.jpeg`).
- 3× crops of the two most detailed regions (source | old | new): `pano/*.jpg`. I can't tell them
  apart. Rigi's new JPEG smooths some of the source photo's sensor grain, as a q82 JPEG would.
- Decode is faster (smaller files): Rigi 134 → 102 ms, Säntis 111 → 89 ms on this Mac (`pano-decode.txt`).

## Taishan splat: unchanged (target not reachable without visible loss)

All 2.49 M Gaussians in the pre-slim original are opaque (median α 0.98) and at least 1.2 headset px.
So near-zero-opacity and sub-pixel tests remove nothing. Candidates were rendered offline
(`splat_compare.py`, tools/splats/render.py, 4 views at 45°, ~17 px/°) and scored against the original
(SSIM / PSNR dB per view: gate, gate stepped 0.3 m, ground close, right):

| candidate | Gaussians | MB | gate | gate-step | ground | right |
| --- | ---: | ---: | --- | --- | --- | --- |
| shipped (slim 25%) | 1,869,405 | 27.6 | 0.991/43.1 | 0.989/42.0 | 0.935/36.0 | 0.973/40.2 |
| slim 35% | 1,620,151 | 24.1 | 0.981/39.5 | 0.977/38.5 | 0.885/32.8 | 0.947/36.7 |
| slim 45% | 1,370,897 | 20.6 | 0.962/35.6 | 0.957/35.0 | 0.823/30.1 | 0.912/33.8 |
| merge to 1.24 M (place_world.py) | 1,237,303 | 18.2 | 0.873/30.9 | 0.874/31.1 | 0.841/32.2 | 0.852/33.3 |
| merge to 0.98 M | 979,192 | 14.5 | 0.842/29.5 | 0.845/29.8 | 0.802/31.0 | 0.821/32.2 |
| visibility prune to 1.25 M | 1,250,000 | 18.5 | 0.639/19.8 | 0.655/20.1 | 0.725/18.2 | 0.834/27.5 |
| visibility prune to 1.0 M | 1,000,000 | 14.9 | 0.560/17.7 | 0.578/18.0 | 0.649/16.6 | 0.773/25.3 |

- Visibility prune: each Gaussian's largest share of the picture (ΣT·α) from 7 eye positions × 6
  cube faces. Only 7% of Gaussians are under 0.25 px, because the surfaces are a single tiled layer
  with nothing hidden behind it. Pruning to ~1 M leaves holes (`splat/taishan-candidates-sheet.jpg`).
  The tool was not kept.
- Merging (the step that made the 2.5 M variant, reproduced byte for byte) to ~1 M visibly blurs
  the gate's lettering and the crowd (`splat/taishan-gate-crops-3x.jpg`).
- Slim 35% (−3.5 MB) matches the shipped file on the gate at 3×, but at 2× the paving and wall
  texture close to the viewer is slightly smoother (`splat/taishan-ground-crops-2x.jpg`). At 45% it
  is clearly softer. 35% is a candidate if a headset shows no difference; it is not applied.
- Eiger (552 k, 6.5 MB): already slimmed 25% as a photo scene, every Gaussian ≥ 0.6 px from its
  viewpoint, so left alone.

## Narration: left at 16 kbit/s

At 12 kbit/s libopus drops speech to wideband: nothing above ~8 kHz (sibilants), −14 to −45 dB in
8–12 kHz, an audible loss. Loudness is unchanged. Details: `narration-12k.md`.

## Emulator

Before captures (staging build, `capture.sh`, place-eyes 1.6 m ahead): `before/*.jpg`. Stage open to
scene loaded: Taishan 7.5 s (load 4,405 ms), Rigi 3.8 s (2,918 ms), Säntis 3.8 s (2,835 ms), in
`before/*.log`. The emulator went down twice during this session and the user then asked that it not
be used, so there are no after captures or after timings on the device. Taishan's splat is unchanged
anyway.

Still needs an emulator or headset check:
- Rigi and Säntis (and the other 9) panoramas on the device: look, and Stage open time against the
  before logs above.
- Whether Taishan at slim 35% (24.1 MB) is indistinguishable on a headset, close to the viewer.
