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

Pending: the emulator shut down at 17:19 before round 2 ran.
