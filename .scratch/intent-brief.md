# Intent Brief — Olymp for PICO

Input mode `intent_only`. Generation mode `new_project`. Target: this repository
(`com.ambientintent.olymp`, PICO Spatial SDK 6.1.9, Kotlin).

## The user's ask

Port the user's visionOS app **Olymp** (`~/Developer/olymp`) to PICO. Open with a
launch experience modelled on Apple's **Canyon Crosser** sample: a volumetric
carousel of mountain miniatures. A **Switzerland | China** toggle chooses the
country, and each country shows its **top 5 mountains**. Picking a mountain opens
its hike.

## Goal

Pick a famous mountain from a 3D carousel, then explore its featured hike as a
real-terrain landscape on the table.

## Core features (from the ask)

1. Volumetric carousel of five mountain miniatures on a ring, Canyon
   Crosser-style: the front item is largest and fully opaque, the others recede
   with depth. Drag left/right or tap an item to bring it to the front.
2. Country toggle `Switzerland | China` that swaps the five carousel items.
3. Content: the top five mountains per country.
   - Switzerland (Olymp's existing swisstopo data): Matterhorn, Eiger, Pilatus,
     Rigi, Säntis.
   - China: Huangshan, Taishan, Huashan, Emeishan, Yulong Xueshan.
4. Front-item label: mountain name, region, summit height, featured hike,
   distance and ascent; an **Explore hike** action.
5. Hike view ported from Olymp: shaded terrain around the route, the trail on
   the surface, start/finish/waypoint markers, and a control strip with back,
   hike facts and a progress slider that moves a hiker marker along the trail.

## Basic flow

Launch → carousel (Switzerland by default) → optionally toggle to China →
rotate to a mountain → Explore hike → hike landscape → Back → carousel.

## Assumptions (minimal, added to fill gaps)

- One Volumetric WindowContainer in Shared Space; the hike landscape replaces the
  carousel in the same volume. Confidence: medium. If wrong, the hike would move
  to a second volume.
- China has no aerial imagery, so its hikes use terrain shading only, from
  Copernicus GLO-30 elevation and OpenStreetMap trails, both attributed.
  Confidence: high.
- If a hike's landscape cannot load, the volume shows an unavailable state with
  a way back, rather than crashing. Confidence: high.

The expanded product brief is `docs/PRD.md`; the accepted design package is
`.scratch/design-doc.md`, `.scratch/design-spec.json` and `.scratch/preview.html`.
