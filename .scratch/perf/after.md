# Performance after the fixes, PICO Emulator 6.1

Same emulator, runner and launch scripts as `before.md`. Round 1 compares the baseline build
(16bd734 plus the async heartbeat) with commit 5b10d4e, run back to back (emulator time 14:01-14:05;
raw logs in `raw/old2/`). The later commits (models loaded side by side, story dots paced, perf
lines also written to `files/perf.log`) are not in round 1.

## Round 1: carousel and switching (`carousel` scenario)

| Measure (emulator) | Before | After (5b10d4e) |
| --- | --- | --- |
| Carousel loop, at rest | 3 loops x 0.31 ms a step, every frame | 0.05 ms a step (writes nothing at rest or hidden) |
| Main thread busy (mean of 2 s windows) | 17.5% | 9.1% |
| Worst main-thread gap | 453 ms | 217 ms |
| Main-thread gaps of 200 ms or more | 11 | 1 |
| Staging a mountain (gap just after) | 69-131 ms | 57-71 ms |
| Switching country, Switzerland to China | 1.6 s, worst gap 297 ms | 0.7 s, worst gap 120 ms |
| Catalogue | 150-410 ms on the main thread | 205-266 ms, off the main thread |
| First carousel frame | 9.8 s after start | 11.3 s (see below) |

The first carousel frame did not improve in round 1: the shown carousel still loaded its five pucks
one after another (about a second each in the busy emulator), and the off-main catalogue added a
frame clock tick before the first composition. The next commit loads all of a carousel's models at
once.

## Round 1: Explore (`stress` scenario)

| Measure | Before | After (5b10d4e) |
| --- | --- | --- |
| Explore to the terrain starting to rise | 19.6 s | 6.0 s |
| Explore to landscape ready | 18.4 s | 4.7 s |
| What the rise waited for | 19 weather, 4 sky and 3 hiker models, loaded one after another | the landscape model and 3 hiker models (the weather and sky now follow the rise) |

The 1.2 s between ready and the rise is the existing hand-over hold (`HANDOVER_HOLD_MS`).

## Round 2 (final build)

The baseline build again against HEAD (1163111: models loaded side by side, story dots a few a
frame), emulator restarted at 20:50; runs 20:55-22:40, each build alternately, each run in the shared
lock. Raw files `raw/{before,after}-*`, summary `raw/round2-summary.txt` (`summarize.py before after`).

| Measure (emulator) | Before | After |
| --- | --- | --- |
| First carousel frame (after process start) | 13.3 s | 6.8 s |
| Shown carousel ready | 12.3 s | 5.7 s |
| Carousel loop at rest | 0.28 ms a step, 24 steps/s | 0.05 ms, 42 steps/s |
| Main thread busy on the carousel | 16.5%, worst gap 450 ms, 11 gaps of 200 ms or more | 12.8%, 285 ms, 4 |
| Switching country | 1.5 s | 0.9 s |
| Explore to the terrain starting to rise | 17.7 s | 4.4 s |
| Explore to landscape ready | 16.5 s | 3.2 s |
| Story chapters: main thread busy | 12.9%, worst gap 348 ms, 5 gaps of 200 ms or more | 7.1%, 173 ms, none |
| Story chapters: map loop | 2.5 ms a step, worst 79 ms | 0.75 ms, worst 29 ms |
| Story chapters: screen recompositions | 19 | 4 |
| Rain: main thread busy | 25.7%, worst gap 459 ms | 15.6%, 124 ms |
| Rain: map loop | 12.1 ms a step, worst 460 ms | 7.1 ms, worst 94 ms |
| Turn and zoom: map loop | 8.1 ms a step, 21 steps/s | 8.3 ms, 20 steps/s |
| Opening a place Stage (scene loaded) | 5.0 s, 7.4 s (two runs) | 8.7 s, 4.9 s |

Turning and zooming did not change: the map loop's time is the zoomed relief's own work, the same in
both builds. The after build's worst stall in the stress run, 1.1 s just after the map's pins are
placed, was sampled in the runtime's `nativeBeginFrame`, as the weather's and story dots' entities are
first drawn, not in app code.

Opening a place Stage is the splat's load, off the main thread and not changed by this pass; two
runs of each build (`raw/{before,after}{,2}-place.*`) put it at 4.9-8.7 s either way, so the emulator's
load decides it. The main-thread stalls while it loads were sampled in window relayout and the
runtime's frame calls.

## Memory tour (`tour`: every hike of the three countries, 12 s each, then back)

| Measure | Before | After |
| --- | --- | --- |
| Hikes visited | 15 | 15 |
| Hikes whose terrain rose within the 12 s | 1 | 15 |
| Zoomed terrains built (23 meshes each) | 2 | 15 |
| PSS during the tour | 183 MB rising to a flat 211 MB | 197-240 MB, no steady rise |
| PSS at the end | 215 MB (native 72 MB, Java 14 MB) | 223 MB (native 68 MB, Java 17 MB) |

The after build did far more in the same time (every hike rose and built its zoomed terrain), and
its memory went up and down with each hike rather than climbing: 15 full hike scenes leave no steady
growth. The before build cannot show its leak in this tour, since only two of its hikes got as far as
the zoomed terrain whose meshes it never released.
