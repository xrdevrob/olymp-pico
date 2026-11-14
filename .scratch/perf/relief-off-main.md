# Zoomed relief off the main thread

Measured offline only: no emulator or device was used for this pass.

## Where the 8 ms per step went

From round 2's stress runs (`raw/{before,after}-stress.perf`), during the turn+zoom window:

| Build | Steps | Tick mean | Mesh uploads | Uploads per step | Rest of the loop |
| --- | --- | --- | --- | --- | --- |
| before | 207 | 8.03 ms | 86 | 4.23 ms | 3.80 ms |
| after (V4) | 203 | 7.91 ms | 76 | 4.73 ms | 3.19 ms |

The relief's geometry was already built on `Dispatchers.Default` in V4 (`buildCoarse` and `build`
were timed there), so they were never part of the tick. The tick's relief cost was
`MeshResource.replaceWithMeshModel`, called on the main thread: about 10 ms each in the emulator
(the worst was 82 ms), and 18 calls per 2 s while zooming.

## What the SDK allows (6.1.9, public API)

- The `pico-dev-knowledge` docs say that entity and component calls (enabling, components,
  transforms, hierarchy) must run on the main thread. They give no rule for `MeshResource` beyond a
  "WARNING:" that is cut off in the API reference.
- The 6.1.9 bytecode shows that `replaceWithMeshModel`, `createWithMeshModel` and `close` each hand
  their work to the SDK's own single `ST-Schedule` executor (`runBlocking`, unless already on it). So
  they can be called from any thread, and they block the caller until the work is done. V4's
  `prepare()` already calls `createWithMeshModel` on `Dispatchers.IO`.

## The change

- `zoomedMeshes(...)` is the pure build, pulled out of `ZoomedLandscape` unchanged. A unit test
  compares it with a frozen copy of the old build for 3 views × sun/no sun × coarse/full.
- `rebuildOffMain(...)` builds on `Default`, then writes the hidden layer's meshes on `IO`, one after
  another.
- `MeshUploads` is a generation guard. The main thread invalidates it when the view moves on, and the
  uploader checks it before each mesh, so a dropped rebuild stops before its next mesh. Uploading one
  at a time stops a dropped full rebuild from queueing 19 calls on `ST-Schedule` ahead of the coarse
  layers. `close()` never blocks: it releases the meshes at once, or right after the call that is
  under way.
- A layer that a dropped rebuild is still writing (`busy`) is not chosen again until that write ends.
  This means two rebuilds never write the same meshes.
- The main thread still does: `ZoomView.of`, the layer swap after `SWAP_FRAMES` (enabling and
  disabling groups), `follow` (two transform setters a frame), and launching the coroutine.
- `PerfMeter.add` logs the off-main build and upload times on the main thread. (Before,
  `perf.time` mutated the meter's HashMap from `Default`.)

## JVM timing (`ZoomRebuildTest`, MacBook, Matterhorn heights)

- Off main: coarse build 0.67 ms, full build 7.75 ms (in the emulator: about 30 ms and 300-450 ms).
- On main: `ZoomView.of` + `ahead` + `toward`/`keptInside` + `differsFrom` take 0.01 ms.
- Transform setters, enabling layers and the uploads are native, so they cannot be timed on the JVM.

## Estimate per step (emulator scale)

- Relief's main-thread work: about 4.2-4.7 ms → about 0.1 ms (the view sample, two transform
  setters, an occasional swap and launch).
- Map tick while turning and zooming: about 8 ms → about 3.2-3.8 ms. What is left is the rest of the
  loop, chiefly `showView` re-placing every marker and pin on each view change, plus sky and weather.

## Needs a device or the emulator to confirm

- The tick mean in a `stress` run (expected about 3.5 ms in the turn+zoom window, with no `upload*`
  time inside the tick).
- Coarse-layer latency: calls from `IO` still queue on `ST-Schedule`. `cycleFrames` adapts the lead,
  but check that the zoom does not lag.
- That a replace from a background thread, into a disabled layer, while the main thread runs the
  scene update, shows no torn or half-updated sector. `SWAP_FRAMES` is kept for this.
- Full-layer settle time with uploads in sequence rather than 3 ms of uploads a frame.
- Memory tour: no rise in mesh count across hikes. Closing a hike in the middle of an upload
  releases the meshes after that call.
