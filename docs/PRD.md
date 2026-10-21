# Olymp for PICO — product brief

> The original brief (Oct 20). What shipped since is in [V2.md](V2.md); where they differ
> (carousel fading, the progress slider, map style names, the planner and place views, China), V2.md is current.

PICO VibeLab Launch Pad entry. Platform: **PICO Spatial SDK (Kotlin, PICO OS 6)**.
Port of Olymp (visionOS, `~/Developer/olymp`), with a new launch experience
modelled on Apple's Canyon Crosser sample.

## One line

Pick a famous mountain from a 3D carousel, then explore its hiking trail as a
real-terrain landscape on your table.

## Spatial structure

- **Main volume (launch).** A circular carousel of five mountain miniatures
  sitting on a round platter at the bottom of the volume, like Canyon Crosser.
  - Items are arranged radially on a horizontal ring. The front item is
    fully opaque and largest; items fade with depth (opacity = 1 − normalized
    depth), as in Canyon Crosser.
  - Swipe/drag left-right or tap an item to rotate it to the front. Rotation
    eases and snaps to the nearest item.
  - Each miniature is a round terrain "puck" of the summit area built from
    real elevation data (same renderer as the hike landscape, low resolution,
    vertically exaggerated ~1.5× for legibility at small scale).
  - Label below the platter, front-aligned: mountain name, region, summit
    height, featured hike name, distance, ascent.
  - **Country toggle** above the label: segmented control
    `Switzerland | China`. Switching swaps the five carousel items with a short
    fade/scale transition and keeps the platter.
  - Primary button: **Explore hike**.
- **Hike landscape (after selection).** Replaces the carousel in the same
  volume (or opens a second volume — let the designer choose based on SDK
  capabilities). Shaded terrain around the route, trail drawn on the surface,
  start/finish/waypoint markers with billboarded labels.
  - Bottom control strip (ornament-like panel attached to the terrain base):
    back to carousel, hike name + region, distance, estimated walking time,
    ascent, descent, a progress slider that moves a hiker marker along the
    trail, and a `Terrain | Aerial` toggle where imagery is available.
  - Tapping a waypoint marker shows a small detail popover (name, elevation,
    distance from start).

## Content

### Switzerland (data already exists in Olymp)

| Mountain | Featured hike | Olymp data id |
|---|---|---|
| Matterhorn | Hörnliweg | `matterhorn-hoernliweg` |
| Eiger | Eiger Trail | `eiger-trail` |
| Pilatus | Tomlishorn | `pilatus-tomlishorn` |
| Rigi | Kulm – Kaltbad | `rigi-kulm-kaltbad` |
| Säntis | Tierwis | `saentis-tierwis` |

Source: `~/Developer/olymp/Olymp/Data/*.json` (schema v3: `source`, `tile`,
`route`) plus `*-swissimage.jpg` aerial textures. Attribution `© swisstopo`
must be visible in the hike view.

### China (data to be produced)

| Mountain | Featured hike (proposal) |
|---|---|
| Huangshan 黄山 | Front-mountain route (Yungu → Bright Summit → Yuping) |
| Taishan 泰山 | Red Gate → South Gate to Heaven → Jade Emperor Peak |
| Huashan 华山 | North Peak → Green Dragon Ridge → South Peak |
| Emeishan 峨眉山 | Leidongping → Jinding (Golden Summit) |
| Yulong Xueshan 玉龙雪山 | Spruce Meadow / Yak Meadow trail (summit is not hikeable) |

Data plan: terrain from **Copernicus DEM GLO-30** (free, commercial use with
attribution); trail geometry from **OpenStreetMap** (ODbL, attribution
"© OpenStreetMap contributors"). Convert into the same schema as the Swiss
files with a script in `tools/`. No aerial imagery for China in v1 (terrain
shading only), so the `Aerial` toggle is hidden for these hikes.

Open question for PICO DevRel: map/terrain content shown to users in mainland
China may be subject to map-review rules — confirm before submission.

## Localization

English and Simplified Chinese from day one. All strings in Android string
resources; mountain and hike names carry both forms.

## Out of scope for the program

Search, GPX import, saved hikes, flat map, coverage slider, temperature/time
planning, immersive environment.

## Milestones

- **V1 (Wed Oct 21):** concept lock. Runs in the PICO Emulator: carousel with
  the five Swiss mountains (placeholder pucks acceptable), country toggle
  showing China placeholders, Explore opens one Swiss terrain (Matterhorn).
- **V2 (Wed Oct 28):** all five Swiss hikes with real terrain, trail, markers,
  control strip; real terrain pucks in the carousel.
- **V3 (Wed Nov 4):** five China hikes with Copernicus/OSM data; full EN/ZH.
- **V4 (Wed Nov 11):** polish, performance, comfort review, store assets.
- **Final (Fri Nov 13, 11:59 pm PT).**
