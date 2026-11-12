# V4 polish and QA: findings

Audit of the 2D chrome in PICO Emulator 6.1 (emulator-5554), in English and Chinese, plus a read of
every string, the catalogue text and the owned components. Captures: `.scratch/qa/before/` (build
`before.apk`, the branch point plus debug launch commands), `.scratch/qa/after/`, contact sheets in
`.scratch/qa/sheets/`. The emulator composites the volume at about 2160 px across, so bar text is
6–8 px tall: clipping and layout show clearly, fine Chinese strokes do not; copy was reviewed from
the sources.

Status: **fixed** (on this branch), **owner** (left for the session that owns the file), **note**
(no change needed or out of scope).

## Layout

1. **fixed** Carousel bar was 1000 dp wide in a volume that opens 960 dp wide, so the volume cut its
   right end: in every frame the difficulty column sat flush on the edge with no inset, in English
   the hike line ellipsized for Pilatus and Rigi ("Summit 1…"), and in some Chinese frames (wider
   digits in the CJK font) Eiger's and Huangshan's difficulty was cut off entirely. Now 940 dp; the descent left
   the carousel (the hike strip shows it) so the hike line keeps its room; even 16/12 dp insets and
   no stray spacer. (`CarouselChrome.kt`; before `sheets/zh-carbar.png`)
2. **fixed** The carousel bar ignored the compact volume (800–880 dp wide) and would be cut there
   too. It now narrows to 760 dp like the hike strips and drops its stats. (`CarouselChrome.kt`,
   one-line call-site change in `ExploreScreen.kt`)
3. **fixed** Bar insets differed: carousel 16 dp all round, Trail 8/24/12/12, Weather 8/24/12/14.
   All bars now use 16 dp sides and 12 dp top and bottom, with shared widths `BAR_DP` /
   `BAR_COMPACT_DP` in `VolumeBar.kt`.
4. **fixed** Elevation profile: at the finish (progress 1, the arrival) the position dot dropped to
   the baseline at the profile's start height instead of sitting on the summit. The Float distance
   ran a hair past the last sample and the lookup fell back to the first segment.
   (`ElevationProfile.kt`)
5. **fixed** Daylight curve: a touch mapped across the whole canvas, but the curve is drawn inset by
   its padding, so the hour picked was off by up to 20 minutes at the ends; the sun's glow (13 dp)
   was wider than the inset (10 dp). (`DaylightCurve.kt`)
6. **fixed** Unavailable screen capped its body at two lines; a long hike name would cut the
   explanation. (`LandscapeUnavailable.kt`)

7. **fixed** Unavailable screen: dark text and a glass-less button drawn straight onto the room in
    the middle of the volume, the body all but invisible against a light wall. It now takes the bar's
    place, on the same system glass below the volume (the bar is hidden in that state). A view-level
    `backgroundMaterial` was tried first and is rejected by the design-style verifier (R4b, R10). (`LandscapeUnavailable.kt`; before
    `sheets/en-unavail.png`)
8. **fixed** Tour card: its "1 of 6" was small tertiary text, barely visible on glass (now
    labelMedium, secondary), and the card changed height between one- and two-line steps, so its
    buttons jumped (the body now keeps two lines). (`TourCard.kt`; before `sheets/en-tour.png`)
9. **fixed** Paragraphs that wrap (tour body, Settings section text, credits, start and finish
    facts, the unavailable body) used the single-line body styles; they now use SpatialUI's
    `bodyMediumMultiline` / `bodyLargeMultiline`, whose line spacing suits wrapped text, Chinese most.
10. **fixed** Settings credits line wrapped a lone "from." in English; shortened.

## Behaviour

11. **fixed** Weather tab: the curve's drag handler kept the first callback it was given, which
   compared against the hour shown when the tab opened. After moving ahead, dragging back to that
   hour (usually "now") was dropped. Both scrub canvases now always call the latest callback.
12. **fixed** Hover and haptics: the elevation profile and the daylight curve (the only custom
   controls without a SpatialUI button underneath) had no hover highlight and no press feedback.
   They now share `Modifier.scrubSurface`: `spatialHoverEffect`, the theme's press indication and a
   controller pulse (`controllerHapticFeedback`) on the same interaction source.

## Accessibility

13. **fixed** Side tabs (Trail, Weather, History; Terrain, Satellite) were read as plain buttons;
   now as tabs with their selected state.
14. **fixed** The profile and the daylight curve said what they are but not where they stand; they
    now also report the position ("1.2 km of 4.3 km") and the hour shown ("Sat 07:00").
15. **fixed** `carousel_accessibility` said "Swipe or tap" (phone gestures); now "Drag to spin it,
    or select a mountain". Chinese to match.

## Copy, English

16. **fixed** Weather tab subtitle said "At the trailhead now" even when the slider shows another
    hour; now "Weather at the trailhead" (the hour is on the right).
17. **fixed** Condition names "Cloud" and "Wind" read as nouns next to "Clear", "Rain", "Snow" in
    the title spot; now "Cloudy" and "Windy".
18. **fixed** Offline: "No weather (offline)" and "The weather now is not available (no
    connection), so none is shown." are now "Offline" and "No connection, so no live weather".
19. **fixed** "Est. walking" caption: now "Walking time".
20. **fixed** Settings' credits section said "Credits" over a button "Credits and data sources";
    the button is now "Show credits".
21. **fixed** Unavailable body: "Your place in the carousel is kept." is now "You'll be back at this
    mountain in the ring." ("carousel" is our word, not the wearer's).
22. **fixed** Asahidake's hike was named "from Sugatami" (lower case, a fragment), shown as
    "Asahidake · from Sugatami"; now "Sugatami Route" / 姿见路线. (`tools/build_catalogue.py`,
    catalogue regenerated)

## Tour against the real gestures

23. **fixed** Terrain step named zooming in but not out; now "pull them apart to zoom in, or
    together to zoom out".
24. **fixed** Tabs step spoke of "the tabs on the left" while the tour runs over the carousel, where
    there are none; now "On a hike, the tabs on the left…", and "the rail on the right" for the map
    style.
25. **fixed** Settings step said "the settings button in the bar below the mountains"; now "the
    gear at the left of the bar".

## Chinese

26. **fixed** One-character conditions 云 and 风 in the title spot read like fragments; now 多云 and
    大风 (晴, 雨, 雪 stay).
27. **fixed** Twilight was 暮光 (evening only) for morning and evening alike; now 晨昏.
28. **fixed** Units: distances were km and m but wind 公里/小时; now km/h throughout.
29. **fixed** Moon: 月亮 54% 被照亮 (passive, translated) is now 月亮亮面 54%.
30. **fixed** Tabs step titled 路线、天气与历史 while the tab itself is 步道; now 步道、天气与历史.
31. **fixed** Smoother wording (meaning unchanged): out-of-season warning (it also left a lone 况。
    on its own line), settings language and tour bodies, welcome and carousel steps, the cloud, rain,
    snow, wind and clear-night notes, "You made it" (已到达 → 成功抵达, so it no longer repeats the
    finish pin's 已到达 sense), offline line, "Walking time" (预计步行 → 预计用时).
32. **fixed** Rigi's facts spelled Staffel 施塔菲尔 while its waypoints say 施塔费尔; now 施塔费尔.
    The Swiss route types 点对点 (translationese, not shown in the UI) are now 单程.
    (`tools/hike_facts.py`, `tools/build_catalogue.py`)

## Leftovers

33. **fixed** Six `planner_*` strings left from the V2 plan sheet were unused; removed from both
    languages. `credits_open` is now unused too and removed.
34. **fixed** `DaylightCurve.kt` hard-coded the sun and moon colours; now app-owned tokens
    `OlympColors.daylightSun` / `daylightMoon`, from new design-spec brand colours.
35. **fixed** Validator: `.scratch/design_implementation_map.json` still mapped the V2 plan sheet,
    zoom and play buttons, Explore button and pager. The spec is revised to the V4 UI
    (`tools/design_spec_v4.py`, revision 14) and the map regenerated for it (240/240 entities).

## For the owners of other files

- **owner (perf: `TrailLandscape.kt`)** At the arrival, the finish popover drops the finish facts
  (lift back, food and lodging) exactly when they matter: `MilestoneKind.Finish -> if (arrived ==
  null) FinishFacts(hike) else null`.
- **owner (perf: `TrailLandscape.kt`)** After Back, the arrival popover still shows over the terrain
  while it sinks (`sheets/zh-china-0.png`, last frame).
- **owner (narration: `TimelinePins.kt` / `TimelineBar.kt`)** Leaving History for Trail, the open
  chapter card stays over the map for a moment (`sheets/zh-switzerland-0.png`, frame 4). The
  timeline bar's header line (mountain · story title) uses a very small type role and is hard to read
  at viewing distance; `timeline_year_bce` in Chinese is 前%1$d (公元前%1$d年 reads better if it fits).
- **owner (apk-size: Gradle)** `versionName` is still "1.0": the credits sheet shows "Olymp 1.0" in
  the V4 build.
- **owner (perf: emulator)** Entering a hike, the terrain takes 8–10 s to appear in the emulator
  while the bar is already up.

## Evidence

Captures are named `<lang>-<state>.png` under `before/` and `after/`; contact sheets in `sheets/`.
Scripted events drift on the loaded emulator, so a file's name is the step it was taken at; judge each
by what it shows.

| Fix | Before | After |
| --- | --- | --- |
| Carousel bar width and insets | `sheets/en-carbars.png`, `sheets/zh-carbars-all.png`, `sheets/zh-carbar.png` | `sheets/after2-carbars-en.png`, `sheets/after2-carbars-zh.png` (every mountain; "Switzerland" on one line, difficulty inset from the edge) |
| Weather subtitle, curve inset, sun glow | `sheets/zh-weather.png`, `before/en-*weather*` | `sheets/after-en-strips.png` (row 2), `sheets/after2-strips-zh.png` |
| Settings credits button and line | `sheets/after-en-settings.png` (right) | `sheets/after-en-settings.png` (left), `after/zh-settings.png` |
| Tour step count, card height | `sheets/en-tour.png`, `sheets/zh-tour.png` | `sheets/after2-tour.png` (all six steps, both languages) |
| Unavailable screen | `sheets/en-unavail.png` | `sheets/after2-unavail.png` (both languages, on glass) |
| Compact carousel bar | `before/zh-compact-carousel.png` | `after/{en,zh}-compact-*.png`, `sheets/after2-strips-zh.png` (row 6) |
| Profile dot at the finish | `sheets/zh-bars-1.png` (row 3) | `after/{en,zh}-arrival*.png` (scripted taps drifted; the frames show the History or Trail bar) |
| Chinese copy | `before/zh-*` | `after/zh-*` (104 captures, 21:00–21:28, `after.apk` = e8f0506) |

Taken at 21:00–21:28 on the restarted emulator, with no shot discarded. As before, scripted taps
drift on the loaded emulator, so several hike frames show a different tab from their name
(`zh-offline-weather.png` shows live weather, not the offline line). The offline line and the profile
dot at the summit remain checked from code, not from a capture.
