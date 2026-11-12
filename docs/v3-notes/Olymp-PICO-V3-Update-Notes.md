# Olymp for PICO: V3 Update Notes

**Platform:** PICO Spatial SDK 6.1.9 (Kotlin, SpatialUI with PicoTheme), PICO OS 6.<br>
**Package:** `olymp-pico-v3.apk` (release build, 133 MB), `olymp-pico-v3-demo.mp4` (40 s), these notes.<br>
**Code:** https://github.com/xrdevrob/olymp-pico

V3 follows PICO's review of V2: Yağız's screen recording from the device, and his suggestion to show
weather over the terrain, tied to the trail information. My own aim for this round was calmer: less on
screen, and the map showing what is really there right now.

Since first sending V3, I have refreshed the APK and the demo video: turning and zooming the terrain
are smoother, the carousel bar is tidier, and terrain or satellite can now be chosen everywhere.

![The carousel bar: the country, then the front mountain and its hike](img/01-carousel.jpg)

## What's new

**Real conditions on the mountain.** The map shows the weather and the daylight at the hike's
trailhead. Nothing is made up. The weather comes live from Open-Meteo: clear, cloud, rain, snow or
wind, with the temperature, the wind and its direction. The daylight comes from the sun's real
position at that hour.

**Weather over the terrain.** Cloud is heaped in 3D from soft, top-lit billows, white crowns over grey
bases, drifting with the live wind and parting round the summit. Rain falls from under storm-grey
heaps until it meets the terrain; snow sways down; wind streams gusts over the slopes. The weather
turns with the map, follows the terrain when zoomed and stays inside the diorama.

![Heaped cumulus round the Matterhorn, with the sun on its dome](img/03-trail.jpg)

**Sun, moon and shadows.** A small sun stands on a dome over the diorama in its real compass direction
and height, with the day's path traced in dots. The moon appears as a crescent in its real phase.
The terrain is shaded from the sun's real direction, and ridges cast shadows that are long in the
morning and evening and short at midday. The light warms through the golden hour, turns rose at
sunset and dark blue at night.

**The next two days, on a curve.** The Weather tab shows the hour, the temperature and the weather.
Below it is the sun's height over the next 48 hours, drawn as a curve over the horizon with sunrise
and sunset marked, after the sunrise module of Apple's Weather app. Dragging along the curve moves
the light, the shadows and the forecast weather together.

![Late afternoon on the daylight curve: golden light and long shadows](img/04-weather.jpg)

**One feature at a time.** A small vertical tab rail beside the terrain switches the bar below between
**Trail** (stats, compass, elevation profile), **Weather** and **History** (the timeline). Each bar is
short, and the map stays the view.

**Terrain or satellite, everywhere.** The map style has its own small rail on the right of the volume,
in the carousel and in every hike tab, and the choice holds for every mountain.

**Less chrome.** I removed the playback controls, the zoom buttons, the plan sheet, the Explore button,
the page dots and the passport sheet:

- The hiker goes wherever you scrub the elevation profile or tap a pin.
- Zoom is the two-handed pinch.
- Trail facts (difficulty, season, getting there, the lift back, huts) moved into the start and finish pins.
- Tapping the front mountain explores it, and tapping another brings it to the front.

Reaching the finish is still the summit moment, and it stamps the summit.

![Rain from storm-grey cloud](img/05-rain.jpg)

**Sound removed.** The soundscapes and interface sounds were distracting in use, so Olymp is silent
again.

![Standing at the Hörnli hut, at life size](img/06-place.jpg)

## On the V2 feedback

| Feedback | In V3 |
| --- | --- |
| Weather animations over the terrain, tied to the trail information | Done, with live data: cloud, rain, snow and wind over the terrain, plus the daylight, sun, moon and shadows for any hour of the next two days. Each condition also says what it means on that trail. |
| Zooming in looks laggy as the terrain moves | Reworked since the first V3 build: the terrain now moves on every frame as the zoom changes, and its rebuilds no longer stall the app. Checked in the emulator only; how the pinch feels on a headset is still to be tested. |
| Pinch to rotate the terrain is sometimes hard | Improved: the map now follows the hand directly, and a flick glides and slows. The compass in the Trail bar still turns the map. The grab area is unchanged and will be larger in V4; this is not yet tested on a headset. |
| A narrator for the hike and the place | Not in V3. I removed sound in this round because it distracted from the map. A narrated tour that the user starts is a candidate for V4. |

## How it is built

- The weather is drawn in code, because the SDK plays particles only from Editor bundles, and an
  emitter would not follow this terrain or its zoom. Rain, snow and gusts are pooled models. Cloud
  billows face the viewer with `LookAtComponent` and don't write depth, so they blend without hard edges.
- The shading is the terrain's own vertex colour, ray-marched towards the sun over the height grid. The
  SDK's directional lights had no visible effect on the terrain in the emulator.
- Sun position follows NOAA; the moon follows Meeus, checked against PyEphem to within a degree.
- **Network.** The weather is Olymp's first network access (`INTERNET`). Only the trailhead's coordinates
  are sent, a forecast is kept for 15 minutes, and with no connection the bar says so and no weather is
  drawn. Open-Meteo is credited (CC BY 4.0).

## Status

- Unit tests pass, and every weather, time of day and tab was checked in the PICO Emulator (OS 6.1).
- **Not yet tested on a headset:** pinch zoom and turning by hand (the emulator takes no hand input), the frame rate with rain and
  cloud, and how the cloud reads at arm's length.
- **Before release:** Open-Meteo's free API is for non-commercial use, so a store release needs its paid
  plan or another provider.

## Next (V4, final)

Headset testing and tuning (zoom smoothness, rotation grab, frame rate), an accessibility pass, and the
PICO Store submission.
