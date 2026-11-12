# Wind (V4)

PICO's review of V3 said the wind "could be polished as it doesn't look as beautiful as other weather
animations". In V3 it was 36 straight, hard-edged dashes sliding in parallel a little above the
terrain, the same speed everywhere, with a band of grey cloud drifting slowly overhead. They floated
over the Matterhorn's faces and Fuji's cone alike, so nothing tied them to the mountain.

## What changed

- **Ribbons that follow the air over the mountain.** Wind is now drawn as 14 soft, tapered ribbons.
  Each one traces the path a parcel of air would take from upwind of the summit: it turns away from
  ground rising across its way, so it parts round a peak instead of running into it, climbs over what
  it cannot get round, and sinks back slowly past a crest, so it arcs over ridges. On Fuji the ribbons
  wrap round the cone; on the Matterhorn they slip past the needle on either side. A ribbon is a chain
  of four short segments sliding along its traced path, each soft at its edges and fading at its ends
  (`tools/build_weather.py`), and the chain is fine at both ends and fullest towards its head, so it
  reads as one smooth stroke from any side.
- **Gusts in waves.** The wind's strength rises and falls in waves that sweep downwind every 4.5 s.
  In a gust the ribbons speed up and thicken; between gusts they ease off. The motion pulses instead of
  sliding evenly.
- **Spindrift off the summit and the crests.** Plumes of blown snow stream off the summit (most of
  them) and up to four other crests within 70% of its height, dense where they leave the rock and fraying into strands
  downwind, rising a little and fading. The crests are found from the terrain as shown, so a zoomed map
  blows snow off what is in view.
- **Torn cloud that races and shreds.** The cloud bank moves two and a half times faster than before,
  each billow is drawn out sideways into a streamer, and heaps are strung out along the wind and thin
  away as they cross the map.
- **Still the live wind.** Ribbons, plumes and cloud all blow from the hike's live wind direction
  (`windFromDeg`), from the west when offline, as before.

Before and after captures of the Matterhorn and Fuji in wind are in `.scratch/evidence/wind-*` (not
committed).

## Performance

Measured on the PICO emulator on 12 November with `perf-log`. Each run opens the Matterhorn in clear
weather, then switches to wind and lets it run for about a minute. The figures are the map loop's tick,
mean and worst per 2 s window. The emulator was shared with other sessions and runs at 17-26 fps. When
the host is busy, every window slows, in clear weather too, so the ranges below are from its quiet
stretches; the busy spells are described after the table.

| Map loop tick | V3 wind | V4 wind |
|---|---|---|
| Clear, before the switch | 1.5-1.7 ms mean | 1.2-1.6 ms mean |
| First window of wind | 5.7 ms mean, worst 60 ms | 7.3 ms mean, worst 49 ms; 4.5 ms mean, worst 24 ms (two runs) |
| Steady wind | 2.5-4.5 ms mean, worst mostly 7-18 ms | 2.3-3.5 ms mean, worst mostly 4-15 ms |

The weather layer's own share in steady wind is 1.0-2.0 ms a tick: ribbons about 0.8 ms, plumes
0.3 ms, cloud 0.5 ms. In both V4 runs there was a spell of 10-20 s in which the whole emulator slowed
(fps down to 9-17, the cloud's tick tripling with everything else), and one in clear weather before
the switch (a 411 ms window); V3's run had a 92 ms window in steady wind.

A first V4 cut was slower than V3: steady wind 5-8 ms a tick and a stall of 100-310 ms when wind began.
Four changes brought it under V3:

- **Copies share their template's materials.** Every billow, ribbon segment, plume, raindrop and
  snowflake is now a copy that shares the materials of the model it is copied from
  (`Entity.CloneOptions(recursive = true, shouldShareMaterialInstance = true)`). Before, each copy got
  its own materials, which then had depth writing turned off and the daylight tint applied, three
  native calls a copy and the cause of the worst stalls (one material change took 260 ms). Depth
  writing is now turned off once on each template, and the daylight tints the templates, which it
  already did. A copy still fades on its own through its own opacity component. Making a copy now
  takes about 0.2 ms on the emulator, against 1-6 ms.
- **One copy per call.** Cloud heaps are built one billow per call (six before), as ribbons are one
  segment per call, so the 3 ms creation budget a frame really holds.
- **The last condition is destroyed over frames.** On a switch, the old condition's models (they hang
  under one group) are hidden with a single call and destroyed over the next frames, at most 1.5 ms a
  frame, instead of 100-200 destroyed in the frame of the switch.
- **Less to send every frame.** 14 ribbons of four segments and 20 plumes (76 models; V3's wind had
  36). A segment's position is sent every frame; its turn and size every third frame, a third of the
  segments each frame, and only when they have changed visibly. Plumes drift slowly and are sent every
  other frame, half of them each frame, and sample the ground under them every sixth frame. A billow is
  shown or hidden only when that changes, not set every frame.

The ribbons and plumes look the same in the captures before and after these changes.

- **Paths are traced once.** A ribbon traces its path (about 30 steps, five terrain samples a step)
  only when it starts. Each frame its segments just slide along it.
- **Zooming.** While the terrain shown changes, three paths a frame are retraced, so ribbons keep to
  the new ground; the crests are found again once the view has rested for 0.3 s.
- **Within the diorama.** Paths stop at the disc's edge, nothing rises above the volume's ceiling, and
  the fade between conditions and the daylight tint apply to the ribbons and plumes as to the cloud.

## Crash fix: daylight tint on a closed material

While V3 was being measured for this, it crashed on the emulator: `IllegalStateException: You can't
setBaseColor on a closed PhysicallyBasedMaterial`, from the daylight tint. The tint keeps a list of the
materials it colours, and destroying an entity closes its materials. Whatever is destroyed must be
taken off the list first, and one path did not: changing the map style destroyed the old terrain
model without that, so the next repaint of the light reached its closed materials. Shortly after that
crash the emulator powered itself off.

- The map-style change now takes the old model off the list before destroying it (one line in
  `TrailLandscape.kt`).
- The tint now skips and drops any material that has been closed (`Resource.valid`), and a paint that
  throws because the material closed under it, rather than crashing. That covers any other path that
  misses the step. Unit tests cover both (`TintTargetsTest`).
- Weather copies no longer have materials of their own, so switching weather no longer adds or removes
  anything on the tint's list.

Checked on the emulator: wind, then rain, then a jump of the shown time to dusk (which repaints every
tinted material), then wind again, then back to day. Nothing crashed, the wind came back whole and the
cloud's colour was right afterwards.

Not verified, for want of a headset: how the ribbons read in stereo at arm's length, and the frame
time on PICO 4 Ultra hardware.
