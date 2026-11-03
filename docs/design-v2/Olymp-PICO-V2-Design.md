# Olymp for PICO: V2 Design Document

**Platform:** PICO Spatial SDK 6.1.9 (Kotlin, SpatialUI with PicoTheme), PICO OS 6. Not Unity.
**Package:** `olymp-pico-v2.apk` (release build, 135 MB), `olymp-pico-v2-demo.mp4` (38 s), this document.

## 1. The idea

Pick a famous mountain from a 3D carousel on your table, then explore its classic hike on a
real-terrain landscape. Each mountain also tells its history on the map. When you arrive, you can
step into the place at life size.

Olymp is a hiking app made for PICO, built natively with the PICO Spatial SDK for PICO OS 6.
V1 locked the concept: carousel, terrain and hike playback.
V2 adds what makes each mountain worth visiting: its history, its sounds and its places.

![The carousel: five real-terrain dioramas on glass pedestals; collected summits stand on gold](img/01-carousel.jpg)

## 2. Who it is for

- **Armchair travellers and curious hikers** who sit or stand at a desk, sofa or bed. The app
  lives beside them in Shared Space, about an arm's length to 1.5 m away, next to other apps.
- **Hikers planning a real trip** who want to understand a route before they go: how steep it
  is, where it climbs, and whether they will finish before sunset.
- **Bilingual audiences.** All text is in English and Simplified Chinese, and the app follows the
  system language. There are five Swiss classics (Matterhorn, Eiger, Rigi, Pilatus, Säntis), five
  Chinese mountains (Huangshan, Taishan, Huashan, Emeishan, Yulong Xueshan) and five Japanese ones
  (Fuji, Takao, Tateyama, Misen, Asahidake), added after PICO's review asked for more regions.

## 3. Experience flow

1. **Choose.** Five mountain dioramas made from real elevation data stand on a ring. Drag to spin
   it, tap a mountain to bring it to the front, and switch between Switzerland, China and Japan.
   The countries stay loaded, so the switch is a fade, not a reload.
2. **Explore.** The dioramas sink into the base plate and the ring closes. Then the chosen hike's
   terrain rises out of the plate, with its trail and waypoints.
3. **History first.** Every mountain opens on its **timeline**, with 10 to 14 dated events.
   Examples are the Matterhorn's first ascent and fall in 1865, the Säntis weather station of 1882
   and Qin Shi Huang's rite on Taishan in 219 BCE. Each event is a small pin on the map with its
   year. The event being told has a card above its pin with a picture. The climbing routes,
   railways and cableways of that event appear on the terrain.
4. **Then and now.** Tapping the picture grows the card in place, still on its pin, so the picture
   stays beside the place it shows. Then / Now shows the same view today, from Doré's 1865
   lithographs to Joseph Rock's 1920s photographs. The card stays large while you step on, and
   shrinks back with a tap.
5. **Walk the hike.** "Play the hike" walks a hiker along the trail while the map follows. The
   elevation profile is coloured by steepness and doubles as the scrubber. The plan sheet (ⓘ in the
   bar) lists the waypoints, ticks off the ones passed, and plans the start time against sunset.
6. **Arrive.** At the finish the card celebrates ("You made it", with distance, climb and time)
   and stamps that summit in the **passport**. After a 4 s countdown it opens the place. Any
   input cancels the countdown, so the immersive scene never opens by surprise.
7. **Step into the place.** The room dissolves into the place's sky and ground. Then the place,
   made from a photo near the hike's finish, settles in at life size around you, at your own eye
   height, where the photo was taken, facing what the photo is about (on Taishan, the South Gate
   to Heaven).
   "Back to map" runs it in reverse.

![Matterhorn timeline: the event card on its pin, grown to show its picture (Then / Now)](img/02-matterhorn-pictures.jpg)

## 4. Spatial structure

| Surface | Type | Holds | Why this form |
| --- | --- | --- | --- |
| Hike volume | Volumetric WindowContainer, Shared Space | Carousel ⇄ terrain (swapped in place), map pins, cards, hiker | The subject is 3D terrain you look at in the round. One volume keeps choosing and exploring in the same place. |
| Glass bar | Augment, hanging below the volume's front edge | Carousel: country, name, stats, Explore. Hike: back, profile, play, timeline scrubber | Controls stay outside the terrain, so they never hide it and stay reachable however the map is turned |
| Event card | Spatial popup on the event's pin | The event; grows to show its picture large, with Then / Now | The picture stays beside the place it shows, and goes away with the event |
| Place Stage | Immersive Stage | The destination scene at life size, plus its sky and ground | Being somewhere is the one thing that needs full surround. The viewer chooses when to enter it. |
| Sheets | SpatialUI sheets over the volume | Plan (waypoints, start time vs sunset, field guide), passport, credits | Reading on demand; one at a time, closed with one tap |

**One window.** Everything lives in the mountain volume: no second window to place, resize or
close. At most one card or sheet is open at a time; everything else is the map. (A trip-planner
window beside the volume was tried during V2 and removed: it repeated what the map shows and
stayed open when it had nothing to say.)

**Scale ladder.** The app moves through three scales, from table to window to world:
a miniature to choose, a terrain to understand, and a life-size place to stand in. Each step is
the viewer's choice. Nothing goes immersive on its own.

## 5. Why spatial beats flat

| Task | Spatial design | Flat counterpart, and what it loses |
| --- | --- | --- |
| Choose a mountain | Real-relief dioramas on a ring; the others stay in peripheral view | A grid of photos. You compare marketing shots, not terrain, and nothing shows how steep each mountain is. |
| Understand the route | The trail lies on true terrain that you turn or walk around | A flat map plus an elevation chart, which the user must fuse in their head |
| Follow history | Each event is pinned where it happened, and its routes are drawn on the relief | A text timeline with a separate map, which loses where the event happened and how high |
| Then and now | The picture opens on its pin, beside the terrain it shows | An image gallery without the place |
| Arrive | A life-size scene at the photo's viewpoint, with ambient sound | A photo |

## 6. Key design decisions

- **The map stays the view.** An early timeline used a large panel. It covered the terrain, so it
  became small pins with years ("1865 · 1871"), one compact card for the event being told, and a
  one-line bar with a year scrubber. Looking at a pin names its event; clicking it moves the
  timeline there.
- **Zoom inside the diorama, not out of it.** A first version opened the map in full space, 2 m
  across in the room. It was a second copy of the map with its own placement and controls, so it
  became a zoom inside the diorama: the disc keeps its size and place, and the terrain enlarges
  within it (1× to 4×), cut at its rim, centred on the hiker or the place being told.
- **Timelines open turned toward the story. Each map opens with its summit at the back and the
  lower ground, with its stations and huts, facing the viewer.
- **Panorama by default, splat only where depth shows.** A splat made from one photo only shows
  depth for things close by: leaning 30 cm moves something 100 m away by about 0.2°. The two places
  with the most near ground (Taishan, the Eiger) are splats. The other eight are panorama spheres:
  compared side by side, the splats of the borderline places broke into visible blobs and showed
  the photo's outline, while the panoramas are sharp, edgeless and a fraction of the size.
- **Spatial audio has two modes.** On the map, sounds are objects placed on the terrain (cowbells
  on pastures, temple bells at Taishan) that turn with the map. In a place, the sound surrounds
  the viewer.
- **No surprise immersion.** The arrival countdown is cancelled by any input, and "Stay on map" is
  always offered.
- **Continuity over reloads.** Carousel items are keyed by mountain, the countries stay loaded,
  and the next hike's terrain is prepared hidden in advance. Every transition is a motion
  (sink, rise, fade), never a blank frame.
- **A goal to come back for.** The passport collects summits stamped by walking a hike or
  following its story to the end. Collected summits stand on gold pedestals, and the long goal is
  all fifteen.

![Timeline pins with their years; the event being told has a card above its pin](img/03-timeline-pins.jpg)

## 7. Visual and interaction language

- **System UI only.** All 2D UI is SpatialUI inside PicoTheme: buttons, segment controls, sheets,
  popovers and augments. There is no Material and no app-painted backplates; the system glass
  carries the panels.
- **Olymp's colours** appear only where they carry meaning: trail blue `#2F7DF6` for the hiker
  and progress, peach `#F6C4A0` for waypoint badges, amber for historic routes, red for the 1865
  fall, and green/yellow/red for gentle, moderate and steep in the elevation profile.
- **Dioramas look like a museum relief.** The terrain has sandstone strata on its sides with a
  survey grid. It has two styles: stylized terrain (the default) and satellite.
- **Input.** Standard SpatialUI pointer interactions (checked with the emulator's controller ray). The map turns by dragging it, or with the compass,
  which also resets to north. Pinching the map with both hands, or − / + in the bar, zooms into it. Hit targets are at least 56 dp, and text is at least 12 dp.
- **Accessibility.** Screen-reader labels on map pins, stats and icon buttons. The daylight verdict is
  given in words ("Tight: only 40 min before sunset"), not only in colour.

![The plan sheet over the volume: route, waypoints and the start-time plan](img/04-plan-sheet.jpg)

## 8. Content and data

| Content | Source |
| --- | --- |
| Terrain | swisstopo (Switzerland), Copernicus GLO-30 DEM (China, Japan) |
| Trails, railways, cableways | Olymp's surveyed routes, OpenStreetMap (© OpenStreetMap contributors, ODbL) |
| Timelines (15 mountains, 182 events) | Written for the app from published histories; one fictional event (Jin Yong's Huashan contest) is marked as fiction |
| Historic pictures | Wikimedia Commons, the Met, the Palace Museum, the Appenzell Ausserrhoden cantonal library, Stéphane Passet's 1913 autochromes and others, with every picture credited |
| Place scenes (13) | Commons photos and panoramas (in Japan, partial summit panoramas wrapped round the viewer), shown as panorama spheres or, at Taishan and the Eiger, turned into 3D Gaussian splats with Apple SHARP, with photographer and licence credited in the app |
| Soundscapes | Five Commons field recordings made into seamless loops |
| Walking time, sunset | Swiss Alpine Club rule; NOAA sunset at the trailhead in its local time zone |

![Arrival: "You made it", the summit is stamped, and the countdown to the place starts](img/05-arrival.jpg)

## 9. Architecture

- **Kotlin and Spatial SDK 6.1.9**, structured as data → domain → UI. Repositories hold the
  catalogue and passport. Use cases handle hike playback, story playback, the plan and sunset,
  profile grades, carousel layout and the passport. Compose screens are driven by one
  `ExploreViewModel`.
- **3D content** is glTF terrain and dioramas built offline from elevation data, plus panorama spheres and two SPZ splats.
  It is loaded as Spatial SDK entities in the volume and the Stage.
- **One window.** The volume, its glass bar, cards and sheets all read one `ExploreViewModel`;
  choosing a waypoint in the plan sheet closes it and moves the hiker there on the map. The place
  opens in its own Stage session.
- **Offline-first.** Everything ships in the APK; the app needs no network. Most of the size is
  the terrain models and the two splat scenes; the splats were trimmed by dropping their
  least-visible Gaussians and checked side by side.

![Summit passport: n of 10, by country](img/06-passport.jpg)

## 10. Quality and status

- **Validation.** All 9 gates of PICO's workflow validator pass, including install and launch.
  Unit tests cover the use cases and the catalogue.
- **Tested in the PICO Emulator** (PICO OS 6.1). **It has not been tested on a headset yet.** To
  check there: scene orientation and colour, frame rate with the two splat scenes, and label legibility over real passthrough.
- **Zoom** is checked in the emulator with the − / + buttons; pinch needs a headset to test.
- **Known limits.** Yulong's Spruce Meadow has no scene, because no photo verifiably shows it.
  SDK 6.1.9 has no splat shader, so scene transitions animate transform and opacity only.

![Step into the place: the South Gate to Heaven on Taishan, at life size](img/07-place-scene.jpg)

## 11. Since V1

| V1 (concept lock) | V2 |
| --- | --- |
| Carousel, terrain, Play the hike, plan vs sunset | All of V1, with every transition reworked into one continuous motion |
| Destination splats planned | 10 place scenes (9 hike finishes and one hike start; 8 panoramas and 2 splats), opening in an immersive Stage |
| One volume | Still one volume, with cards and sheets inside it, plus the immersive place Stage |
| None | Timelines for all fifteen mountains, with pictures and Then / Now |
| Switzerland and China | Japan as a third country: Fuji, Takao, Tateyama, Misen and Asahidake |
| None | Summit moment and summit passport |
| Spatial audio planned for V3 | Spatial audio per hike, brought forward into V2 |
| Icon and store listing planned | Olymp's 3D launcher icon, checked in the app library; PICO Store listing drafted |

## 12. Roadmap

- **V3:** test and tune on a headset (frame rate, scene orientation, legibility), place scenes for
  Tateyama and Takao (no wide enough summit panorama exists yet), scenes at more waypoints, and an accessibility pass with real screen-reader use.
- **V4:** PICO Store submission. The listing text and art are drafted; the specification, content
  rating and pricing are still to do.

![Timelines on the Chinese mountains: Huangshan, Huashan, Emeishan and Yulong Xueshan](img/08-china-timelines.jpg)
