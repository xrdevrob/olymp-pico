## Polish: the bars, the copy and Chinese

Every state was walked through in PICO Emulator 6.1, in English and in Chinese: the carousel for each
country, each hike's Trail, Weather and History tabs, the waypoint popovers with the start and finish
facts and the arrival, Settings, the credits, the six tour steps, the unavailable screen and the
compact volume. Debug launch scripts gained the commands to reach the last few (`tour-step <n>`,
`credits`, `landscape-failed`, `compact`). The findings, before and after captures and contact sheets
are in `.scratch/qa/`.

What changed:

- **The carousel bar fits the volume.** It was 1000 dp wide in a volume that opens at 960 dp, which
  cuts anything wider, so its right end was lost: in Chinese, whose font sets digits wider, Eiger's and
  Huangshan's difficulty went missing. It is now 940 dp, previews a hike by its length, climb and grade
  (the hike strip keeps the descent), and in a compact volume narrows to 760 dp like the hike strips.
- **One set of insets.** The carousel, Trail and Weather bars had three different paddings. All now
  share 16 dp sides and 12 dp top and bottom, and two widths (880 dp, 760 dp compact).
- **The unavailable screen on glass.** When a landscape fails to load, its message stood in the middle
  of the volume as dark text on the room itself, unreadable against a light wall, with a button that
  had no visible shape. It now takes the bar's place, on the same glass below the volume.
- **A steadier tour card.** The card kept changing height between one- and two-line steps, so Back and
  Next jumped; it now keeps its height, and its step count ("2 of 6") is legible.
- **Text that wraps.** Paragraphs that wrap (the tour, Settings, the credits, the start and finish
  facts) now use SpatialUI's multi-line body styles, with line spacing made for wrapped text, which
  matters most in Chinese.
- **The elevation profile at the summit.** At the arrival, the hiker's dot fell to the baseline at the
  start's height; a rounding error read past the last profile point. It now sits on the summit.
- **Scrubbing the Weather tab.** The daylight curve kept the first callback it was given, so after
  moving ahead, dragging back to "now" did nothing. A touch now also lands on the hour drawn under it
  (the curve is inset), and the sun's glow is no longer cut at the ends.
- **Hover, press and haptics.** The profile and the daylight curve, the two controls drawn by hand,
  now highlight under the gaze or ray and give the press feedback and controller pulse of the
  SpatialUI buttons around them.
- **Accessibility.** The side tabs read as tabs with their selected state; the profile and the curve
  also say where they stand ("1.2 km of 4.3 km", "Sat 07:00").
- **Copy.** The Weather tab no longer says "now" while showing another hour; "Cloudy" and "Windy" sit
  with "Clear", "Rain" and "Snow"; offline reads "Offline"; "Walking time" replaces "Est. walking";
  Asahidake's hike is the "Sugatami Route" rather than "from Sugatami". The tour now names zooming
  out as well as in, says the tabs appear on a hike, and points to the gear.
- **Chinese, read for a native speaker.** Single characters 云 and 风 became 多云 and 大风; 暮光
  (evening only) became 晨昏; wind is in km/h like every other distance; the moon reads 月亮亮面 54%;
  the tour's tabs step uses the tab's own word, 步道. The weather notes, the out-of-season warning,
  the arrival, Settings and the tour were reworded to read naturally, and one Rigi place name is
  spelled the same everywhere.
- **Leftovers.** Strings from the V2 plan sheet are gone, and the daylight curve's sun and moon
  colours are named app tokens like the rest.
- **Validation.** PICO's design gate still checked the V2 design (the plan sheet, zoom and play
  buttons, the Explore button and pager). The design spec is revised to the V4 interface
  (`tools/design_spec_v4.py`) and the implementation map rebuilt for it: 240 of 240 entities map to
  the code.

Not verified, for want of a headset: how the new hover and controller pulse feel, and how the bars
read on PICO 4 Ultra optics. The emulator shows bar text 6–8 pixels tall, so clipping and layout were
checked there and the Chinese wording from the sources.
