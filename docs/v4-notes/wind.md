# Wind (V4)

PICO's review of V3 said the wind "could be polished as it doesn't look as beautiful as other weather
animations". In V3 it was 36 straight, hard-edged dashes sliding in parallel a little above the
terrain, the same speed everywhere, with a band of grey cloud drifting slowly overhead. They floated
over the Matterhorn's faces and Fuji's cone alike, so nothing tied them to the mountain.

## What changed

- **Ribbons that follow the air over the mountain.** Wind is now drawn as 20 soft, tapered ribbons.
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
committed). The "after" captures are from an earlier build too: Fuji matches what was committed, but
the Matterhorn capture predates the change that keeps ribbons off its faces.

## Performance

Measured on the PICO emulator (about 23 fps, shared with other work), map loop tick per 2 s window,
with `perf-log`. **Not re-measured on the committed build (bf9c392).** The "after" numbers are from an
earlier cut that made a whole ribbon per call. The committed build makes one segment per call, which
should lower the spikes when wind starts, but the emulator was off when it was finished.

| Map loop tick | Before (V3 wind) | After (earlier cut, not bf9c392) |
|---|---|---|
| Clear | 1.6-1.9 ms mean | 1.3-1.5 ms mean |
| First seconds of wind | worst 59.8 ms | mean 10.8 ms, worst 73.6 ms; then 6-7 ms mean for about 10 s |
| Steady wind | 2.5-4 ms mean, worst 10-18 ms | 3.8-4.5 ms mean, occasional 56-128 ms spikes |

The emulator's frame times jump around on their own (V3 wind had a 91 ms spike too), so single worst
values say little; the steady wind costs about 1 ms more a tick than V3.

- **Made over frames.** One ribbon segment or one plume is made per call, inside the weather's 3 ms
  per-frame creation budget and after the cloud heaps, so the 136 new entities (100 segments, 36 plumes) arrive over
  about a second instead of in one frame.
- **Paths are traced once.** A ribbon traces its path (about 30 steps, five terrain samples a step)
  only when it starts. Each frame its segments just slide along it: a position, and a rotation and a
  scale only when they have visibly changed. Plumes are pointed once when they leave their crest.
- **Zooming.** While the terrain shown changes, three paths a frame are retraced, so ribbons keep to
  the new ground; the crests are found again once the view has rested for 0.3 s.
- **Within the diorama.** Paths stop at the disc's edge, nothing rises above the volume's ceiling, and
  the fade between conditions and the daylight tint apply to the ribbons and plumes as to the cloud.

Not verified, for want of a headset: how the ribbons read in stereo at arm's length, and the frame
time on PICO 4 Ultra hardware.
