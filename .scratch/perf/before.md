# Performance baselines (before), PICO Emulator 6.1

Build: debug, commit 16bd734 (main at ed40cad plus perf-log instrumentation only). Shared emulator
(emulator-5554) with three other sessions installing and capturing; load average 24 at times, so
absolute times are noisy. Each run reinstalls the APK, cold-starts the app with a launch script
(`perf-log`, `tour-off`, `weather-offline`, then the scenario) and records perf-log lines. Runner:
`.scratch/perf/run.sh`; raw logs in `.scratch/perf/raw/` (older, partly broken runs under `old*/`).

## How things were measured

- **Marks**: `PerfMarks.mark` logs a named moment with the time since the process started (catalogue
  loaded, each carousel and hike scene step, Explore, rise, place stage).
- **Main thread**: an async heartbeat on the main looper every 5 ms; how late each beat runs is how
  long the thread was busy. Reported every 2 s as the busy share and worst gap; gaps of 50 ms or more
  are logged as stalls, and while a beat is overdue a sampler thread logs the main thread's stack.
  A first version used a plain Handler message, which waits behind a view traversal's sync barrier
  until the volume's next vsync (about one a second) and reported idle seconds as stalls; the stack
  samples showed the thread idle in `nativePollOnce`. Choreographer, likewise, ticks about once a
  second in a volume.
- **Motion loops**: the existing `PerfMeter` (steps a second, main-thread time a step).
- **Memory**: `dumpsys meminfo` every 15 s during each run.
- Perfetto: `pico-cli perf doctor check` passes and `/system/bin/perfetto` exists on the emulator, but
  traces were not recorded: with four sessions sharing one emulator, holds were limited to a few
  minutes and the logging above answered the questions asked.

## Startup and the carousel

| Measure (emulator) | Before |
| --- | --- |
| Catalogue read and parsed (640 KB JSON) | 150-410 ms, on the main thread |
| Carousels (three countries) ready | 8.7-8.9 s after process start |
| First carousel frame shown | 9.8-10.0 s after process start |
| Carousel loop, at rest | three loops, 0.3 ms a step each, every frame, also under the hike view |
| Model loads at launch | about 50, each 0.3-1 s in the emulator: 3 rings, 6 pedestals, 15 pucks, then the staged hike's model, 19 weather, 4 sky, 3 hiker and 3 story-dot models |

The loads queue: the staged hike's weather templates waited behind the pucks, and its scene was
not finished when the carousel settled on the next mountain (each staged hike's `weather` mark
appears only when the next one is staged, its loads cancelled).

## Explore (carousel to hike)

| Measure | Before |
| --- | --- |
| Explore to the terrain starting to rise | 19.6 s (Explore at 9.1 s, landscape ready 27.5 s, rise 28.7 s) |
| Explore to landscape ready, place run | 14.8 s (8.1 s to 22.9 s) |
| Story dots for Matterhorn | 206 cloned in one go on the main thread (stall 125-650 ms) |
| Zoomed-terrain meshes created | 23 in 28-980 ms, in the background |

## Switching mountain and country

| Measure | Before |
| --- | --- |
| Staging a mountain (carousel settles) | a new hike scene each time: model, heights, 26 shared models reloaded |
| Main thread while staging | stalls of 70-180 ms (async heartbeat) |
| Switching country | 300 ms stall, then the fade; all three carousels already composed |

## Turning, zooming, weather (map up)

With the map raised only after 28 s, the first stress runs zoomed before the terrain was up; the
second round waits 24 s after Explore (see `before-stress.perf` once captured).

| Measure | Before |
| --- | --- |
| Map loop at rest, story map | 1-2.8 ms a step, worst ~10 ms |
| Map loop in rain | 5-13 ms a step, worst 25-59 ms (weather, owned by the wind session) |

## Place Stage and story

| Measure | Before |
| --- | --- |
| Opening a place Stage (`place 1`, Matterhorn) | scene loaded in 3.9-4.9 s (splat from assets, off the main thread) |
| Story chapter travel | the view model updates 60 times a second; the whole screen recomposed with each update |

## Memory

| Measure | Before |
| --- | --- |
| PSS, carousel and one hike | 190-200 MB (Java 17-27 MB, native 53-61 MB) |
| Per hike scene, not released | 23 zoomed-terrain meshes never closed; 19 weather, 3 hiker and 3 story-dot templates loaded per hike and never destroyed |
