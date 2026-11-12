# Wind (V4)

PICO's review of V3 said the wind "could be polished as it doesn't look as beautiful as other weather
animations". In V3 it was 36 straight, hard-edged dashes sliding in parallel a little above the
terrain, the same speed everywhere, with a band of grey cloud drifting slowly overhead. They floated
over the Matterhorn's faces and Fuji's cone alike, so nothing tied them to the mountain.

## What changed

- **Ribbons that follow the air over the mountain.** Wind is now drawn as 16 soft, tapered ribbons.
  Each one traces the path a parcel of air would take from upwind of the summit: it turns away from
  ground rising across its way, so it parts round a peak instead of running into it, climbs over what
  it cannot get round, and sinks back slowly past a crest, so it arcs over ridges. On Fuji the ribbons
  wrap round the cone; on the Matterhorn they slip past the needle on either side. A ribbon is a chain
  of five short segments sliding along its traced path, each soft at its edges and fading at its ends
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

Measured on the PICO emulator on 12 November, with `perf-log`. Each run opens the Matterhorn in clear
weather, then switches to wind and lets it run for about a minute. The figures are the map loop's tick,
mean and worst per 2 s window. The emulator was shared with other sessions and runs at 17-26 fps, so
single worst values jump around; the means are steadier.

| Map loop tick | V3 wind | V4 wind |
|---|---|---|
| Clear, before the switch | 1.5-1.7 ms mean | 1.4-1.6 ms mean (2-4 ms in a busier second run) |
| First 8-10 s of wind | one window of 5.7 ms mean, worst 60 ms | 10-34 ms mean, worst 100-310 ms |
| Steady wind | 2.5-4.5 ms mean, worst mostly 7-18 ms | 5-8 ms mean, worst 12-60 ms |

**V4 wind costs more than V3 on the emulator, and its first seconds stall.** In steady wind the
weather layer itself takes 2.5-5 ms a tick: ribbons 1-2 ms, plumes about 0.6 ms, cloud about 1 ms.
That is mostly the cost of setting each segment's position (and its turn and size when they change)
every frame. In the first seconds, creation runs over the 3 ms budget. That budget is checked only
between calls, and one call (a cloud heap of six billows, or a ribbon segment) can take 5-15 ms on the
emulator. One-off spikes landed in a different place in each run (a cloud heap at 98 ms, one material
change at 260 ms). V3 made 36 entities for wind; V4 makes 104 (80 segments, 24 plumes). After the
first measurement I cut it from 20 ribbons and 36 plumes to 16 and 24, and sent turns and sizes less
often, which took the ribbons from 2.1 to 1.8 ms a tick.

How much of this carries over to a PICO 4 Ultra has not been measured. The emulator runs everything
several times slower.

- **Made over frames.** One ribbon segment or one plume is made per call, after the cloud heaps, and
  calls stop once the weather's 3 ms per-frame creation budget is spent, so the 104 new entities
  arrive over several seconds rather than in one frame (but see above: single calls overrun it).
- **Paths are traced once.** A ribbon traces its path (about 30 steps, five terrain samples a step)
  only when it starts. Each frame its segments just slide along it: a position, and a rotation and a
  scale only when they have visibly changed. Plumes are pointed once when they leave their crest.
- **Zooming.** While the terrain shown changes, three paths a frame are retraced, so ribbons keep to
  the new ground; the crests are found again once the view has rested for 0.3 s.
- **Within the diorama.** Paths stop at the disc's edge, nothing rises above the volume's ceiling, and
  the fade between conditions and the daylight tint apply to the ribbons and plumes as to the cloud.

Not verified, for want of a headset: how the ribbons read in stereo at arm's length, and the frame
time on PICO 4 Ultra hardware.
