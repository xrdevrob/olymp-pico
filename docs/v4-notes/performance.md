# Olymp for PICO: V4 performance pass

Without a headset, everything here was measured in PICO Emulator 6.1, which four working sessions
shared, so times are noisy and slower than a PICO 4 Ultra. The debug launch script `perf-log` now
also logs named moments (the catalogue loaded, each step of a carousel or hike scene, Explore, the
rise, a place Stage), how busy the main thread is (an async heartbeat every 5 ms, with stack samples
while it is late) and recompositions, to logcat and to the app's `files/perf.log`. The scenarios and
raw numbers are in `.scratch/perf/` (`before.md`, `after.md`).

| Emulator, same scripts, final build | Before | After |
| --- | --- | --- |
| First carousel frame after launch | 13.3 s | 6.8 s |
| Explore until the terrain starts to rise | 17.7 s | 4.4 s |
| Switching country | 1.5 s | 0.9 s |
| Carousel loops at rest (three, also under the hike view) | 0.3 ms a step each, every frame | 0.05 ms, nothing written |
| Main thread busy on the carousel | 16.5%, worst gap 450 ms | 12.8%, worst gap 285 ms |
| Story chapters | main thread 12.9% busy, map 2.5 ms a step | 7.1%, 0.75 ms |
| Rain on the map | map 12.1 ms a step, worst 460 ms | 7.1 ms, worst 94 ms |
| Catalogue (640 KB) at launch | 150-410 ms on the main thread | off the main thread |

Unchanged: turning and zooming the map (about 8 ms a step in both, the zoomed relief's own work)
and opening a place Stage (4.9-8.7 s in both builds, the splat's load, which varied with the
emulator's load).

What changed:

- **Shared models.** Each hike's scene loaded its own weather, sun and moon, hiker and story-dot
  models, about 30, one after another, every time the carousel settled on a mountain, queued behind
  the carousel's own loads (each takes 0.3-1 s in the emulator). They are now loaded once and cloned
  (`SharedModels`), and a carousel's ring, pedestals and pucks load side by side.
- **The terrain rises first.** The weather and the sky show only once the terrain has risen, so they
  are added after it, not before. The 200 dots of a timeline's routes are made a few a frame; made
  at once, they held the main thread up to 650 ms as the map rose.
- **First things first at launch.** The shown country's carousel loads before the other two and
  before the front mountain's hike is staged under it.
- **Loops that write nothing at rest.** The map loop wrote every pin's and dot's transform every
  frame; the three carousels did the same, hidden or not. Each now writes only what changed.
- **No whole-screen recomposition while a story plays.** A chapter's travel updated the screen's
  state 60 times a second for the party's place, which only the 3D map reads, on its own frames.
- **Memory.** The zoomed terrain's 23 meshes are released when a hike's scene goes, and the
  per-hike model templates that were never destroyed are gone. Visiting all 15 hikes in turn, each
  rising and building its zoomed terrain, PSS went up and down between 197 and 240 MB and ended at
  223 MB, with no steady rise; the old build reached the zoomed terrain on only 2 of the 15 visits in
  the same time, so the tour does not show its leak.

**Turning and pinching.** The SDK's gesture code (`foundation` 6.1.9, decompiled) shows the tap
detector's consumed down does not drop a drag: the drag detector takes a consumed down, nothing
consumes a move before a drag starts, and the pinch detector sees each event first. The hit box
covers the zoomed relief for every hike (at most 0.315 m, the box 0.33 m). One path can still drop a
turn: until the system declares a drag, every event must hit the map; if the runtime reports
another entity, or none, for one of them, that pinch turns nothing. Whether it does cannot be seen
in the SDK or the emulator, so nothing was changed for it.

Not verified, for want of a headset: frame rates and load times on PICO 4 Ultra; how turning and
pinching feel; whether the runtime keeps the pinched entity in the events before a drag begins.
