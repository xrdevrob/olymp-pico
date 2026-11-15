# Olymp for PICO: V4 Update Notes

**Platform:** PICO Spatial SDK 6.1.9 (Kotlin, SpatialUI with PicoTheme), PICO OS 6.<br>
**Package:** `olymp-pico-v4.apk` (release build, 112 MB), `olymp-pico-v4-demo.mp4` (2 min 11 s), these notes.<br>
**Code:** https://github.com/xrdevrob/olymp-pico

V4 answers PICO's review of V3, Yağız's screen recording and notes, and the asks made of every app in
the program: better wind, a turn that never misses the pinch, spoken narration, Chinese with a
language switch, and a first-run tour. Along the way the app got faster and its download smaller,
although it now carries almost two hours of narration.

![The first-run tour, on a glass card above the mountains](img/01-tour.jpg)

## On the V3 feedback

| Asked for | In V4 |
| --- | --- |
| Wind as good as the other weather | Wind now follows the mountain: soft ribbons that part round the summit and arc over ridges, gusts in waves, snow blown off the crests and torn cloud. It costs less per frame than V3's wind. |
| Turning the terrain sometimes misses the pinch | A turn or pinch now starts from anything on the map, follows the hand from whichever side of the volume you stand, and belongs to what it started on until the hand lets go. |
| Audio narration (ElevenLabs) | Every event of all 15 histories is spoken, in English and Mandarin: 364 clips, started from the History bar and carrying on along the timeline. |
| Chinese, with a settings panel to switch language | Full Simplified Chinese, read for a native speaker. Settings switches System, English or 中文 at once, in every window. |
| An onboarding tour, replayable from settings | A six-step tour on first launch; Settings replays it. |

## What's new

**Wind that follows the mountain.** In V3, wind was straight dashes sliding over the map. Now 14 soft
ribbons each trace the path air would take from upwind: they part round a peak, climb over what they
can't get round and sink back past a crest. Gusts sweep downwind in waves, plumes of snow stream off
the summit and the highest crests, and the cloud is torn into streamers. The direction is the hike's
real wind.

![Weather over Taishan: cloud heaped round the summit, the sun on its dome](img/06-weather.jpg)

**A turn that holds.** I found three reasons a turn could miss. Gestures starting on a pin or label
were dropped, because those hang in front of the map on their own panels. A viewer at the side of the
volume turned nothing. And a gesture could be lost halfway if the runtime reported another target for
one of its events. Now whatever a gesture starts on owns it until release, a second hand joining a turn
becomes a pinch without a jump, and pin taps still reach the pins. The springs are computed exactly, so
a flick reads the same at any frame rate. 16 tests replay these gesture sequences.

**A smoother zoom.** Zooming now moves the terrain on every frame, and the meshes rebuilt as it moves
are aimed at where the zoom will be when they appear. In the same scripted zoom on the emulator, the
terrain held still on 66 of about 500 frames, down from 249.

![The Matterhorn's history, on the timeline bar](img/03-history.jpg)

**Narration.** A play button in the History bar speaks the event shown, in the app's language. When a
clip ends, the timeline moves on to the next event and the map moves with the voice. Each event has
its own script, written for listening and keeping to the card's facts; the Chinese is written for a
Mandarin voice, not translated line by line. Voices are ElevenLabs multilingual v2 (George in English,
James Gao in Mandarin), 1 h 53 min in all, bundled so nothing is streamed. Narration stops on leaving
the tab or the hike, fades rather than cutting mid-word, and gives way to notifications and calls.

![Taishan in Chinese, with the narration playing](img/05-taishan-history.jpg)

**Chinese and Settings.** The gear at the left of the carousel bar opens Settings: the language
(System, English or 中文), the tour again, and the credits. The language changes at once, without a
restart: labels, mountain and region names, number formats and the narration. A native reading
reworded the weather notes, the tour and Settings.

**First-run tour.** On first launch a glass card hangs above the volume, set back from its front edge,
so the mountains stay in view and can be tried while it is read. In six steps it covers the countries,
the ring, turning and zooming, the tabs and Settings.

![The carousel, with the gear for Settings at the left of its bar](img/02-carousel.jpg)

## Faster and smaller

Measured in PICO Emulator 6.1 with the same scripts as V3:

| | V3 | V4 |
| --- | --- | --- |
| Launch to the first carousel frame | 13.3 s | 6.8 s |
| Explore until the terrain starts to rise | 17.7 s | 4.4 s |
| Worst frame while zooming | 450–870 ms | 20–47 ms |
| Rain on the map, per step | 12.1 ms | 7.1 ms |
| Release APK | 133.2 MB | 112.2 MB, with 13.5 MB of narration |

Models are loaded once and shared, the terrain rises before the weather is added, mesh work runs off
the main thread, and only the pins that change are moved. A memory leak is gone, and a crash in V3's
daylight tint after a map-style change is fixed. The download shrank through the asset pipeline:
pictures sized to their cards as WebP, map textures as WebP with compressed geometry, re-encoded
panoramas and less code. Before and after can't be told apart at full resolution.

![Standing at Taishan's South Gate to Heaven](img/07-place.jpg)

## The demo video

The video was recorded in the emulator from this build, close enough that the bars' text can be read.
The emulator doesn't record app audio, so in the Taishan section the two Chinese narration clips the
app played are laid in at the times its log gives; the rest of the video is silent. The place scene at
the end pans by itself to show the view around.

## Not yet checked on a headset

I don't have a PICO headset, so these are checked in the emulator only:

- How turning, the glide and pinch-to-zoom feel in the hand, and that pin taps win over the map.
- How smooth the zoom looks at the headset's frame rate.
- The tour card's depth and the wind ribbons in stereo.
- Frame rates and load times on PICO 4 Ultra.
