# Performance loop 3 (branch claude/perf-loop-1a93d9)

Offline only: no emulator or device was used. Tests: 132 pass (126 before, 6 new). `assembleRelease`
passes after every commit (APK 118.5 MB).

## Cost of one scene write

From the V4 stress run (`.scratch/perf/raw/after-stress.perf`), the rise window costs about 1.5 ms a
frame more than rest, for about 360-400 scene writes (root, about 20 markers × 3, the story dots
being made × 2). That gives about **2-4 µs per scene write** on the emulator, an upper bound.
The SDK 6.1.9 bytecode shows why: each `TransformComponent` setter checks the thread, allocates three
lambdas and queues a batched native call (`Component.enqueueBatchSetCall`). `components[...]` is a
plain HashMap lookup, and component objects are stable, so caching them is safe.

## Rounds

| # | Commit | Change | Estimated main-thread saving | How estimated |
| --- | --- | --- | --- | --- |
| 1 | 11bc9f9 | `MarkerPlacement`: markers and dots write only what changed, only for what is shown; heights cached per slot; transforms looked up once | Trail view: zoom step 0.4-0.8 ms; turn step, or a zoom step crossing the rim, 1-1.9 ms | writes counted (227 → ≤20 moves; about 475 → about 20 facings) × 2-4 µs |
| 2 | e79cec4 | `Ground` fun interface replaces the boxed `(Float, Float) -> Float`; `ZoomView.heightAt` without a Vector3 | 0.05-0.15 ms a frame (wind, rain) | 600-800 lookups a frame (wind) × 3-4 allocations × 30-50 ns |
| 3 | d75dd9d | Cloud billows hang in their heap: drift moves the heap, a billow moves only when its place in the heap changes | 0.2-0.35 ms a frame while weather shows | `cloud_moves.py` (Matterhorn heights, 20 seeds): rain 145 → about 59 moves a frame |
| 4 | 5635f88 | Place Stage: the surround dome loads during the splat load | Eiger Stage opens sooner by up to the dome's load time | code path; whether the two native loaders overlap needs a device |
| 5 | e9760df | Map rotation and zoom left out of the composed state; the compass reads rotation in its draw | about 0.1-0.4 ms a frame on average while a hand is on the map, and no spike every 120 ms | 8 screen recompositions a second × 1-4 ms (assumed; not measurable offline) |

Rounds 1 and 3 together: a turn-and-zoom step in the trail view drops from the estimated 3.2-3.8 ms to
about 1.5-2.5 ms. With rain showing, add round 3's saving on every frame.

## Checked and left (each under about 0.3 ms, or only a device can judge it)

- **Rain drops**: 190 `setPosition` calls a frame (about 0.4-0.8 ms). Each drop really moves, and
  grouping drops would change how rain looks. Measure it on a device before changing anything.
- **Wind ribbons and spray**: written every frame; they move. Retracing (3 streams a frame) is pure
  maths and is now unboxed.
- **`ZoomView.of`, `shownPeak`, the sky's horizon**: about 216 + 216 + 48 height samples per view
  change, about 10 µs on the JVM.
- **ZoomedLandscape on the main thread**: about 0.01 ms (see `.scratch/perf/relief-off-main.md`).
- **Per-frame small objects**: `MapPose`, its `Pair`, the coroutine frame. A handful per frame.
- **Carousel loop**: 0.03-0.05 ms a tick in V4.
- **Launch and opening a hike**: catalogue, history images, heights and splats are already read off
  the main thread. The rest of the startup stalls are SDK and Compose work (SpatialView creation,
  vector icons, the attachment panels), visible in the stack samples.
- **Panorama Stages (most places)**: one `Entity.loadSuspend` of the panorama GLB, which took about
  7.9 s in the emulator for the Matterhorn (766 KB). The app has nothing to overlap with it. The
  "mostly the splat's load" in docs/V4.md holds only for the two splat scenes.

## For a device

1. A `stress` run: the map tick in the turn+zoom window, expected about 2 ms (V4: 3.2-3.8 ms estimated).
2. During a hand turn, `recomposed: screen=` should stay at 0.
3. Rain, snow and cloud should look exactly as before; the map tick with rain, expected about 0.2-0.35 ms lower.
4. Eiger Stage: `place scene loaded in … ms` before and after, to see whether the dome and the splat
   really load in parallel.
5. Markers: hidden pins and dots appear in the right place as the zoom brings them into the disc, and
   as story chapters reveal dots while zoomed.

## Possible merge overlap

- `TrailLandscape.kt`: `LandscapeScene` fields (`points`, `outside`, `showView`, `pin`, `place`) and
  `applyTransform`'s marker loops. Nothing in the gesture code or the hit box was touched.
- `Compass.kt` and `ControlStrip.kt`: `rotationDeg` and `mapRotationDeg` are now `() -> Float`.
- `WeatherLayer.kt`: `CloudBank` and the `ground` parameter types.
