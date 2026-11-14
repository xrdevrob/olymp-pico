# V4 UI polish: findings and fixes

Branch `claude/ui-polish-bc1fd4`, code in d7c8e85 plus the follow-up commit. Walked on the PICO
emulator (emulator-5554) from the V4 build (`ac4b748`): carousel, Settings, credits, all six tour
steps, Trail / Weather / History (narration playing), Weather nine hours ahead, wind on the
Matterhorn, offline, `landscape-failed`, `compact` carousel and hike, and a place Stage. Raw captures
are in `before/` (2160 px, not committed); crops in `sheets/`. The tools (`tools/cap.sh`,
`tools/batch.sh`, `tools/sheet.py`, spec files) take the shared emulator lock per shot.

**No after-captures exist.** The emulator went down at 19:35 during the Chinese before-run; when it
came back the user asked that it not be used again, so the run was stopped before any after-shot (or
any Chinese before-shot) was taken. Every fix below is verified by compile, the design-style
verifier (0 errors), `testDebugUnitTest` (101 tests, 0 failures) and `assembleRelease`, not on screen.
`tools/after.txt` is ready to capture them all, English and Chinese, when the emulator may be used.

## Fixes

| # | Fix | Files | Before | After |
|---|-----|-------|--------|-------|
| 1 | **Weather line clipped.** The bottom line (wind · moon · what the weather means · source) was cut with an ellipsis in English at every hour ("…take wat…", "…waymarks are…"). The trail note now has its own line; wind, moon and source share the second. | `WeatherMenu.kt` | `sheets/before-weather-line.png` | none |
| 2 | **Offline showed a cloud.** With no reading the sky icon fell back to clouds, next to "Offline", so it read as cloudy weather. No icon when there is no reading. | `WeatherMenu.kt` | `sheets/before-offline-icon.png` | none |
| 3 | **Weather header shifted while scrubbing.** "Now · Day" vs "Sat 18:00 · Twilight" changed the right column's width, pushing the icon and temperature sideways. The column keeps a 128 dp minimum. | `WeatherMenu.kt` | `sheets/before-weather-line.png` (top vs bottom) | none |
| 4 | **Timeline scrubber under the hit-size floor and without hover or haptics.** It was a 32 dp canvas with its own tap and drag detectors; now 56 dp tall on the shared `scrubSurface` (hover highlight, press feedback, controller pulse), and the touch maps onto the drawn line, which is inset 12 dp (it used the full width, so the end events were off by the inset). | `TimelineBar.kt` | `sheets/before-timeline-bar.png` | none |
| 5 | **History bar insets and header.** The timeline bar still had the old 8/24/12/16 dp insets and its own widths (the other bars were evened out in the last pass): now 16/12 dp and `BAR_DP` / `BAR_COMPACT_DP`, with the scrubber's line 36 dp in from both bar edges. The mountain · story header was `labelSmall`, hard to read at distance; now `labelMedium`. Same widths and insets for the (currently unused) `StoryBar`. | `TimelineBar.kt`, `StoryBar.kt` | `sheets/before-timeline-bar.png` | none |
| 6 | **Bar content cut between views.** Opening or leaving a hike and switching tabs swapped the bar's content in one frame. It now fades out (90 ms) then in (160 ms); the bar takes its new size at once, so the system window resizes once. A leaving bar keeps the state it was last shown with, so it fades whole. | `ExploreScreen.kt` | (a transition; no still) | none |
| 7 | **Carousel details cut as the ring turned.** Name, hike line and stats crossfade (150 ms) to the new front mountain. | `CarouselChrome.kt` | `sheets/before-carousel-bar.png` | none |
| 8 | **Tour steps cut.** Next / Back crossfade the step count, title and body (100 ms out, 200 ms in); the buttons stay put. | `TourCard.kt` | `sheets/before-tour.png` | none |
| 9 | **Timeline events cut, and the play button jumped.** The event's date and title crossfade (140 ms); the narration button grows in and out (fade + expand) instead of pushing the title across in one frame when an event has or lacks a clip. | `TimelineBar.kt` | `sheets/before-timeline-bar.png` | none |
| 10 | **No loading feedback.** At launch the bar is up while the ring is still empty (`sheets/before-loading.png`, 20 s after launch on the emulator), and entering a hike the terrain takes seconds to rise with nothing shown. A glass note with a SpatialUI `CircularProgressIndicator` ("Loading the mountains…" / "Loading the landscape…", 正在加载山峰… / 正在加载地形…) sits just above the base plate until the models are ready. It waits 700 ms first, so a staged landscape (the usual case) never flashes it. `TrailLandscape` gained an optional `onReady` callback for this. | `LandscapeLoading.kt` (new), `ExploreScreen.kt`, `TrailLandscape.kt`, strings | `sheets/before-loading.png` | none |
| 11 | **Hover and haptics on every custom control.** New `Modifier.pressable`: `spatialHoverEffect`, then `clickable` with the theme indication, then `controllerHapticFeedback` on the same interaction source (the skill's order; clip comes before it). Applied to the timeline pin pills (keeping their no-press-overlay look), the event thumbnails (had hover, no haptics), the large picture (had neither) and the waypoint badges (had hover, no haptics). | `Pressable.kt` (new), `TimelinePins.kt`, `TrailLandscape.kt` | (interaction; no still) | none |

## Checked, no change

- Settings sheet, credits, carousel bar, tour card layout, unavailable screen, place Stage pill: even
  insets, nothing clipped in English at capture resolution. Settings and credits are SpatialUI
  `Sheet`s, which bring their own enter and exit.
- `before/wind-matterhorn.png` (`sheets/before-wind-matterhorn.png`): the wind ribbons show over
  the Matterhorn. The bar says "Clear" there because `weather wind` is a debug-only override of the
  map's weather; no UI sets it, so live readings and the map never disagree in use.
- Built-in SpatialUI buttons (`IconButton`, `Button`, `SegmentControl`) keep their own hover and
  sizes; the sheet close button uses the SDK's `Small` icon button.

## Left as is

- Timeline pin pills are about 32 dp tall, under the 56 dp floor. Making them taller crowds the map
  where a dozen pins share a summit; a larger invisible hit area would need its own hover shape. Worth
  a look on hardware.
- `StoryBar` chapter dots are 32 dp; every story in the catalogue is a timeline, so that bar is not
  shown. Fixing it properly means a different layout (14 dots at 56 dp do not fit beside the credit).
- Not captured at all: Chinese before-states, the new wind on Fuji, every after-state.
