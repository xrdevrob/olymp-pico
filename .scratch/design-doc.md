# Spatial App Design Doc — Olymp for PICO

Input mode `product_doc` (`docs/PRD.md`, authoritative). Generation mode `new_project`.
Executable facts live in `.scratch/design-spec.json` (schema 1.0, **revision 3**);
this document holds the reasoning and review evidence only.

## 1 · Frame

**Subject** — Famous mountain hikes, five in Switzerland (Olymp's surveyed swisstopo data) and five in China (placeholders in V1). Each one is shown as a real-terrain miniature. It is a port of the visionOS app Olymp, with a launch modelled on Apple's Canyon Crosser.

**Viewer & context** — A curious hiker or armchair traveller on PICO OS 6 in Shared Space. They sit or stand at a desk or coffee table. The volume sits like a tabletop diorama about 0.7–1.5 m away, alongside other apps.

**The single job** — Pick a famous mountain from a 3D carousel, then understand its featured hike on a real-terrain landscape: where it starts, where it ends, how far, how much climbing, and where a given point is.

**Spatial justification** (the form follows: **one Volumetric WindowContainer** in Shared Space)

| Core task | Affordance | Why spatial beats flat | 2D counterfactual |
| --- | --- | --- | --- |
| Choose a mountain | Simulation + depth | Real-relief pucks show each peak's character (the Eiger's wall, Rigi's gentle ridge) before reading any text. The ring keeps the other four in peripheral view as context. | A grid of photos and cards. You compare marketing photos, not terrain, and nothing communicates relative steepness. |
| Understand the route | Simulation + scale | The trail lies on the true terrain block. Climbs and exposure read from the relief itself, in the round, by leaning or walking around it. | A flat map plus an elevation chart. The user has to fuse two abstractions mentally (Olymp's panel already does this; the volume is the reason to port). |
| Locate a point on the route | Position + motion | The hiker marker moves over the surface as the slider moves, so position and elevation are tied to the place. | A cursor on a profile chart, which is disconnected from the map. |
| Switch country | (none: 2D control) | Not spatial. It stays a plain segmented control. | Same. |
| Read stats / attribution | (none) | Not spatial. A shallow Toolbar strip at the terrain base, like an ornament. | Same. |

**Assumptions**

| Assumption | Confidence | What changes if wrong |
| --- | --- | --- |
| A Volumetric WindowContainer can host the control strip as a bottom-front **Toolbar** attachment | Medium | Fall back to an in-volume strip (Box3D with a forward zOffset) at the bottom front. The node tree is unchanged. |
| The volume has a system background suitable for the vibrant label roles (or none, over passthrough) | Medium | Label legibility must be checked on device (see §6 open risk). The design does not add an app-owned backplate. |
| An explicit 960 × 960 × 960 dp default is honoured on hardware as in the emulator | Medium-high (emulator spike) | Re-tune `ring.radiusDp`, `item.sizeDp` and `block.footprintDp`. All of them scale with the surface. |
| Terrain-style landscape GLBs (`<id>-landscape-terrain.glb`) will be produced | Medium | Until then `styles` = `["aerial"]` and the Terrain/Aerial control is hidden (the fallback case already shows this). |
| Walking-time estimate = Tobler hiking function on a 100 m-resampled DEM profile (Matterhorn 1 h 35 vs Olymp's 1 h 40) | Medium | Replace it with Olymp's own segment model if it is ported. The values live in data, not in UI. |
| China summit heights (Huangshan 1864, Taishan 1545, Huashan 2155, Emeishan 3099, Yulong 5596 m) | Medium-high | Data change only. |

## 2 · Explore — alternatives

**Direction generation** — inline-isolated. Subagents are unavailable in this context, so each direction was developed on its own from the shared frame plus one divergence constraint, before any comparison.

### Direction A — Platter carousel (constraint: "Canyon Crosser volume, one surface, in-place swap")
One volume. Five real-terrain pucks orbit a slate platter near the bottom. The front item is opaque and the rest fade with depth. A country segment control sits at the top, with a front-aligned caption and **Explore hike** below. Explore grows the front puck into the 0.5 m landscape in the same volume, and a Toolbar strip attaches at the base. *Signature:* the depth-fading orbit of real terrains. *Risk:* label legibility over a volume; pucks seen edge-on (solved by a 24° tilt).

### Direction B — National relief table (constraint: "geography first, one map")
One volume holds a relief model of the whole country with five summit pins. Tap a pin to zoom into the hike tile. The toggle swaps the country relief. *Signature:* a whole-country diorama. *Risk:* needs national DEM models that do not exist. China spans about 2,000 km, so its pins collapse into specks and the relief becomes illegible at table scale. It also contradicts the user's explicit Canyon Crosser request.

### Direction C — Specimen shelf + detail volume (constraint: "comparison by scale, two surfaces")
A Planar window shows the five pucks in a row on a "shelf", at true relative summit height for comparison, with a list beside them. Explore opens a separate landscape volume. *Signature:* a side-by-side scale comparison. *Risk:* two surfaces break the orchestrator's single-volume constraint. A row of five is a gallery, not a spatial structure. Window juggling adds work in Shared Space.

**Decision matrix** (1–5)

| Direction | Task efficiency | Spatial value | PICO comfort | Domain fit | Risk (5 = low) | Distinctiveness |
| --- | --- | --- | --- | --- | --- | --- |
| A Platter carousel | 4 | 5 | 4 | 5 | 4 | 4 |
| B Relief table | 3 | 4 | 4 | 3 | 1 | 5 |
| C Specimen shelf | 4 | 3 | 3 | 3 | 2 | 3 |

**Chosen: A.** It is exactly what the user asked for (Canyon Crosser launch plus country toggle, top five each). It fits the SDK facts: SpatialModelViews in a Compose ring inside one Volumetric WindowContainer were already proven in the emulator spike. The swap happens in place, so there is no window management.
**Rejected:** B fails on data (no national relief models, China's extent makes pins unreadable) and ignores the explicit carousel request. C needs two surfaces, which the orchestrator ruled out. Its "shelf" adds no spatial benefit over a flat gallery, and it moves the landscape into a second window the user must place.

## 3 · Plan

**Executable spec** — `design-spec.json`, schema `1.0`, revision `3`, 66 nodes, 3 states, 5 transitions, 11 actions, 3 data cases, 1 responsive rule, 36 assets.

### Visual tokens

All 16 `ColorScheme` roles inherit the same-name SpatialUI Vibrant role. None is redefined.

| `ColorScheme` role | Required value | Used for |
| --- | --- | --- |
| `fillPrimary` | inherit Vibrant `fillPrimary` | waypoint label chips (part fill), sui-button container (library) |
| `fillSecondary` | inherit Vibrant `fillSecondary` | segment / slider internals (library) |
| `fillTertiary` | inherit Vibrant `fillTertiary` | segment container, slider track (library) |
| `fillLight` | inherit Vibrant `fillLight` | — |
| `labelPrimaryLight` | inherit Vibrant `labelPrimaryLight` | button/icon content (library) |
| `labelPrimary` | inherit Vibrant `labelPrimary` | names, titles, popover name, strip values |
| `labelSecondary` | inherit Vibrant `labelSecondary` | meta lines, stats, popover body, placeholder mark |
| `labelTertiary` | inherit Vibrant `labelTertiary` | "terrain in preparation" note, stat captions, popover kind |
| `labelQuaternary` | inherit Vibrant `labelQuaternary` | — |
| `lightenHover` | inherit Vibrant `lightenHover` | hover (library) |
| `lightenPressed` | inherit Vibrant `lightenPressed` | pressed (library) |
| `error` | inherit Vibrant `error` | — |
| `alert` | inherit Vibrant `alert` | landscape-unavailable icon tint |
| `passable` | inherit Vibrant `passable` | — |
| `interaction` | inherit Vibrant `interaction` | focus/selection (library) |
| `dividerLine` | inherit Vibrant `dividerLine` | — |

**Brand / decorative tokens outside `ColorScheme`** (Olymp's language)

| Token name | Exact hex | Used for |
| --- | --- | --- |
| `trailBlue` | `#2F7DF6` | hiker marker, slider progress; the trail colour baked into the textures |
| `trailOutline` | `#FFFFFF` | hiker ring, waypoint stems; the trail edge baked into the textures |
| `waypointPeach` | `#F6C4A0` | A / 1…n / B waypoint badges |
| `waypointInk` | `#3A2414` | badge glyphs |
| `platterSlate` | `#2F343A66` | carousel platter disc |
| `placeholderStone` | `#FFFFFF2E` | placeholder puck disc (no terrain yet) |

**Semantic status** — "Terrain in preparation" is a status. Its cues are a dashed-rim flat disc with no imagery (shape), a disabled Explore button, and an explicit text note. Colour is not used. Olymp's green→yellow→red grade colours were reviewed but **not used**: the PRD does not include a grade readout, and adding one would be scope creep.

**Type** — system sans (PICO system font; PingFang/Noto SC for zh). display 36/44/700 (mountain name), headline 24/30/700, title 20/26/600, body 16/22/500, label 14/18/600, caption 12/16/500. Nothing is below 12 dp. Medium-or-heavier weights are used for CJK.

**Depth** — The carousel ring is real depth (zOffset = 300·cos θ dp) and fades with it (opacity = 1 − (1 − cos θ)/2). A selected waypoint badge lifts 12 dp. The hiker marker sits 4 dp proud. Nothing is stepped by index.

**Window-background premise** — the system owns it. There is no root fill or material field.

### Signature element
**The platter carousel.** Five real-terrain pucks (the actual GLBs: 0.16 m, 1.5× relief, tilted 24° toward the viewer) orbit a slate platter at 52 % of the volume height. The front puck is fully present and the rest dissolve with depth. On Explore, the front puck grows into its landscape in the same place. Everything around it is quiet system UI: one segment control, a caption and one primary button.

### Surface sizing

| Window / surface | Type | Content | Default | Min | Max |
| --- | --- | --- | --- | --- | --- |
| `hike-volume` | WindowContainer · Volumetric (Shared Space) | carousel ↔ landscape (in-place swap); Toolbar strip attached bottom-front in landscape | 960 × 960 × 960 dp | 800 × 800 × 800 dp | 1440 × 1440 × 1440 dp |

**960 vs 1280 default conflict** — PICO OS 6.1 sources disagree on the *implicit* Volumetric default. The design does not rely on either. It sets an **explicit** default of 960³ dp. That value was rendered in the PICO Emulator spike (Spatial SDK 6.1.9; the OS reported 1920 px per side at density 320). Physical size on hardware is unverified. Any dp→metre conversion must use `PhysicalLengthConverter`.

### Layout

Single primary focus per state: the front puck (carousel) or the terrain block (landscape).

```
CAROUSEL (front elevation, 960 dp)            LANDSCAPE
+-----------------------------------------+   +-----------------------------------------+
|        [ Switzerland | China ]          |   |   (A Schwarzsee·0.0 km·2,587 m)  (B …)  |
|                                         |   |       A--1--2--●--3--B   (trail baked)  |
|      ◌ back puck        ◌ back puck     |   |    /‾‾‾‾‾‾‾ terrain block 800 dp ‾‾‾\   |
|  ▲ puck  .-----platter-----.  ▲ puck    |   |   |_________________________________|   |
|         (   ▲ FRONT PUCK   )            |   |                                         |
|          '-----------------'           |  +==== Toolbar (bottom-front, attached) ====+
|            Matterhorn                   |  | ‹  Matterhorn · Hörnliweg   ↝4.3 km ◷1 h 35 |
|   Valais, Switzerland · Summit 4,478 m  |  |    Valais · © swisstopo     ↑788 m ↓114 m   |
|   Hörnliweg   ↝ 4.3 km   ↑ 788 m        |  |  [====●------------]  1.9 km · 2,834 m [Terrain|Aerial]
|              ▬ • • • •                  |  +===========================================+
|            ( Explore hike )             |
+-----------------------------------------+
```
Density ceiling: the carousel shows one caption block (≤ 4 lines + pager + one button). The strip has 2 rows. Regions follow the task: choose (ring), confirm (caption + button), inspect (block), control (strip).

### State graph

| State | Primary task | Primary focus | Components | Data deps | Entry / exit |
| --- | --- | --- | --- | --- | --- |
| `carousel` (initial) | choose a mountain | front puck | country-toggle, mountain-carousel, caption texts, carousel-pager, explore-button | `mountains[country]`, puck status | entry: keeps country/item; exit: Explore or front-puck tap |
| `landscape` | understand the route | terrain block | trail-landscape (markers, hiker), waypoint-popover, control-strip (back, stats, slider, style toggle) | `selectedHike` milestones, profile, styles, attribution | entry action `enter-landscape` resets progress/style/waypoint; exit: Back |
| `landscape-unavailable` | recover from a load failure | message | icon, title, body, back button | `selectedHike.name` | exit: Back to mountains (selection kept) |

| Transition | From → To | Trigger | Explicit confirm? |
| --- | --- | --- | --- |
| `t-explore` | carousel → landscape | explore-button `click-action` (landscape loads) | No (non-destructive) |
| `t-explore-front` | carousel → landscape | mountain-carousel `front-item-tap` | No |
| `t-explore-failed` | carousel → landscape-unavailable | explore-button `click-action` (model `onError`) | No |
| `t-back` | landscape → carousel | back-button `click-action` | No |
| `t-unavailable-back` | landscape-unavailable → carousel | unavailable-back `click-action` | No |

Local actions: `set-country` (fade/scale swap 320 ms, index reset, platter stays), `rotate-to-item` (tap a non-front puck or pager, 450 ms ease), `drag-carousel` (continuous drag, snap to nearest), `set-progress`, `set-style`, `select-waypoint`, `dismiss-waypoint`. There are no destructive actions, so there are no confirmation dialogs.

### Components

- **mountain-carousel** (`domain_visual`, `mountain-carousel`). Task: choose. Data: `countryMountains`, `item.hike.puckModel`, `puckStatus`. Ring r 300 dp, item 220 dp, tilt X 24°, platter Ø 820 dp at y = 0.52 H, snap 450 ms, drag 200 dp/item. Placeholder puck (dashed disc plus localized name) for any item that is not `ready`.
- **trail-landscape** (`domain_visual`, `trail-landscape`). Task: understand. Data: `landscapeModels[activeStyle]`, milestones, `ui.progress`. 800 dp footprint, base at 0.8 H. A/B badges are always labelled (name · km · m); numbered badges show details via the popover. 56 dp hit targets. Hiker 20 dp. Model positions come from `assets-src/models/manifest.json` frames.
- **country-toggle** → `sui-segment-control`. **carousel-pager** → `sui-page-control` (non-gesture selection plus position cue). **explore-button** → `sui-button` max (disabled when there is no terrain).
- **waypoint-popover** → `sui-spatial-popup` anchored to the marker (name, elevation, distance from start).
- **control-strip** → `sui-toolbar` (bottom-front attachment). Inside: back `sui-icon-button`, hike title + region + **© swisstopo**, four stats (`sui-icon` + text + caption), `sui-slider` (progress), position readout, `sui-segment-control` Terrain | Aerial (hidden when fewer than 2 styles).
- **unavailable-root** → `sui-icon` (alert) + texts + `sui-button`.

Localization: every static string has `props.stringKey` + EN `content` + `props.l10n["zh-Hans"]`. Data names carry `{en, zh-Hans}`. Formats (`km`, `m`, `duration`) are localized in `hike-volume.props.formats`. Locale follows the system. There is no in-product language toggle.

### SpatialUI Web component map

| Planned element | SpatialUI tag | API checked in | Public event/state | Custom fallback reason |
| --- | --- | --- | --- | --- |
| Country toggle | `sui-segment-control` | `js/segment-control.js` | `select` {index}; `selected-index` | n/a |
| Terrain / Aerial | `sui-segment-control` (small) | `js/segment-control.js` | `select`; `hidden` binding | n/a |
| Explore hike | `sui-button` (max) | `js/button.js` | `click-action`; `disabled` | n/a |
| Back to mountains (error) | `sui-button` | `js/button.js` | `click-action` | n/a |
| Back (strip) | `sui-icon-button` + ic_arrow_left | `js/icon-button.js` | `click-action` | n/a |
| Carousel position | `sui-page-control` | `js/page-control.js` | `select` {index}; `index`, `count` | n/a |
| Progress | `sui-slider` | `js/slider.js` | `value-change` {value}; `value` | n/a |
| Waypoint detail | `sui-spatial-popup` | `js/spatial-popup.js`, `js/overlay.js` | `dismiss-request`; `hidden`, anchorElement | n/a |
| Control strip | `sui-toolbar` | `js/window-components.js` | attachment (bottom-front) | n/a |
| Stat / status icons | `sui-icon` + inline SVG | `js/icon.js` | — | n/a |
| Ring of models | — (`domain_visual`) | — | `item-tap`, `front-item-tap`, `drag-end` | 3D model ring; no SpatialUI equivalent |
| Terrain block + markers | — (`domain_visual`) | — | `waypoint-tap` | 3D terrain with billboarded markers; no SpatialUI equivalent |
| Map compass (rev 4) | — (`domain_visual` `map-compass`) | `COMPONENT_PARITY.md` (no compass/rotary control) | `rotate` {deltaDeg}, `reset`; `ui.mapRotationDeg` | Continuous 360° heading with a north needle; a slider or segment control would misrepresent direction |

**Icons** (source priority applied after the component map): `ic_arrow_left` (back), `ic_clock` (walking time), `ic_arrow_long_up` / `ic_arrow_long_down` (ascent / descent: elevation gained or lost, so vertical arrows are the exact meaning), `ic_exclamation_mark_fill` (the line `ic_exclamation_mark` in this catalog actually draws a question mark). **Custom:** `design-assets/icons/ic_route.svg`, an A-to-B route glyph (two endpoint dots joined by an S-path, 2 dp butt-cap stroke, 18 × 18 footprint). No catalog icon depicts a route distance. It was reviewed at 24 dp in the rendered preview.

## 4 · Critique (before build)

**Generic-default simulation** — A generic prompt would give a planar "Discover" window with a search bar, a grid of mountain photo cards, country tabs, and a "View 3D" button that opens a model viewer. Alternatively it would give a dark glass dashboard with a teal accent and stat tiles.
**Where the plan risked that default, and what changed** — (1) I first put the toggle *between* the platter and the caption. That separated the caption from its puck, so the toggle moved to the top of the volume, still above the label as the PRD requires. (2) I was tempted to add a grade readout and a search field from Olymp. Both were dropped as out of PRD scope. (3) I first considered an app-owned glass backplate behind the caption. It was dropped because the window background is system-owned. Legibility is recorded as a device check instead. (4) Stats in the carousel are limited to distance + ascent, exactly the PRD's label list, not a tile wall.

| Check | Pass? | Evidence |
| --- | --- | --- |
| ≥3 real alternatives with rejection reasons | Yes | §2 A/B/C differ in form (single volume / national relief / planar + second volume) |
| Every core task has a 2D counterfactual | Yes | §1 table |
| Form/scale follows the spatial justification | Yes | 3D subject inspected in the round → Volumetric |
| Every window/surface size was internally validated | Yes | 960³ explicit default, emulator-rendered; min 800 keeps the 56 dp targets and 12 dp text; max 1440 |
| Attachments justified vs None/in-place | Yes | Only the Toolbar strip, which is the PRD's "ornament-like panel attached to the terrain base". Popover is transient (PRD). Fallback is recorded. |
| Domain-swap test | Yes | Ring of real terrain pucks, trail badges A/1/B, swisstopo attribution and placeholder-terrain honesty are all domain-specific |
| Every core component has data source + task | Yes | §3 Components |
| All 16 `ColorScheme` roles defined (unchanged) | Yes | spec `theme.colorScheme` |
| Every standard control maps to SpatialUI Web | Yes | component map |
| `design-spec.json` valid, references resolve | Yes | check-jsonschema OK; build-time cross-reference check OK |
| Surface-discipline check passes | Yes | `[surface-discipline] PASS errors=0 warnings=0` |
| Repeated-item depth state/data-driven | Yes | ring depth = angle (interaction state), not index order |
| Single primary focus / clear decision | Yes | front puck → Explore |

## 5 · Build — coverage manifest

The renderer is generic. It reads the embedded spec; the only renderer-specific code is the two declared `domain_visual`s. Test hooks are URL-hash only (`case`, `lang`, `state`, `country`, `item`, `progress`, `waypoint`, `style`); there are no visible debug controls.

| # | Kind | JSON ID/path | Implemented in preview.html |
| --- | --- | --- | --- |
| 1 | surface | `hike-volume` 960³ / min 800 | `#surface-frame` (system glass, 32 dp radius), size clamps to min/default |
| 2 | state | `carousel` | `#n-carousel-root` |
| 3 | state | `landscape` | `#n-landscape-root` (+ entry action reset) |
| 4 | state | `landscape-unavailable` | `#n-unavailable-root` |
| 5 | transition | `t-explore` | `#n-explore-button` click → state landscape (verified) |
| 6 | transition | `t-explore-front` | tap front `.dv-item` → landscape |
| 7 | transition | `t-explore-failed` | error case Explore → unavailable (verified) |
| 8 | transition | `t-back` | `#n-back-button` → carousel, selection kept (verified) |
| 9 | transition | `t-unavailable-back` | `#n-unavailable-back` → carousel (verified) |
| 10 | action | `set-country` | `#n-country-toggle` `select` → items swap, explore disabled for China (verified) |
| 11 | action | `rotate-to-item` | `.dv-item[data-index]` tap / pager dot (verified 0→1, →4) |
| 12 | action | `drag-carousel` | pointer drag 280 px → index +1.4 → snap 2 (verified) |
| 13 | action | `set-progress` | `#n-progress-slider` `value-change` → hiker + readout "2.2 km · 2,870 m" (verified) |
| 14 | action | `set-style` | `#n-style-toggle` `select` → aerial poster (verified) |
| 15 | action | `select-waypoint` / `dismiss-waypoint` | marker click → `sui-spatial-popup` "Finish · B / Hörnlihütte / Elevation 3,263 m / 4.3 km from start"; Escape dismisses (verified) |
| 16 | action | `enter-landscape`, `explore`, `back`, `back-from-unavailable` | as above |
| 17 | nodes | 66 nodes | every node is rendered by id (`#n-<id>`) |
| 18 | bindings | normal / fallback / error | normal: 5 Swiss pucks + 5 China placeholders; fallback: only Matterhorn ready (aerial-only, toggle hidden), 4 Swiss placeholder pucks with stats + "terrain in preparation"; error: every landscape → unavailable |
| 19 | responsive | `compact-volume` (≤ 880 dp) | stat captions hidden, strip 760 dp, hike-row gap 12 (verified at 800) |
| 20 | assets | 6 icons, 15 models, 15 posters | icons inlined SVG; models are represented by posters through `previewPosterFor` |

## 6 · Critique again

**Independent coverage rebuild** — Rebuilt from the JSON. Every state is reachable by clicks. All five transitions fired in the headless-Chrome DevTools-protocol run. All six local actions changed visible state. Every `sui-*` tag is registered (`customElements.get` true). There are 0 native `<button>/<input>/<select>/<textarea>`. The embedded JSON equals `design-spec.json` (parsed comparison True). There are no external/file references. Body `background-color` is `rgb(218, 214, 211)` and `background-image` is `none`.

**Quality bar**

| Criterion | Met? | Evidence |
| --- | --- | --- |
| Job is a clear task outcome | Yes | choose → understand route |
| Form/scale follows the spatial justification | Yes | one Volumetric surface |
| Spatialization justified per affordance | Yes | §1 |
| ≥3 alternatives, rejects have reasons | Yes | §2 |
| Surface records default/min/max | Yes | §3 sizing |
| Survives domain-swap | Yes | §4 |
| Spec schema-valid, references resolve | Yes | check-jsonschema + cross-ref check |
| Embedded JSON = file; no HTML-only facts | Yes | parsed equality; copy, tokens, dimensions and states come from JSON. Renderer constants are limited to the preview camera (24° view elevation, 1800 dp perspective) used to *simulate* the real 3D projection |
| Bundle inline; tags registered and event-wired | Yes | verified |
| No native duplicates | Yes | 0 found |
| Root keeps system window glass | Yes | `#surface-frame` uses `--Background-MaterialRegular` |
| Structural regions transparent; no nested app surfaces | Yes | surface check PASS; fills only on domain-visual parts |
| Canonical data-design-surface path | Yes | all fills via `[data-design-surface]` + `--pico-design-surface-fill` |
| No app borders | Yes | the placeholder's dashed rim is SVG drawing inside the domain visual, not a node border |
| No debug UI | Yes | hash hooks only |
| Triggerable state machine, full coverage | Yes | §5 |
| Visual review at default and minimum | Yes (with open risk) | `design/review/*.png` at 960 and 800 dp, EN + zh-Hans |
| Signature present, surroundings quiet | Yes | carousel shots |

**Patch log** (max 3 rounds; 2 used)

| Round | Problem | JSON target / renderer defect | Expected improvement | Revision | Re-ran Build+critique? |
| --- | --- | --- | --- | --- | --- |
| 1 | Self-rendered puck posters looked like tall stumps and did not match the real GLBs | assets `poster-*-puck` now cut from `assets-src/previews/*-puck.png`; renderer reads the natural aspect | carousel shows the real models | 2 | Yes |
| 1 | Platter too dark and occluding; caption overlapped it | `platterSlate` #2F343A66, Ø 820, centre 0.52 H; renderer projection fix (generic domain visual) | platter quiet, caption clear | 2 | Yes |
| 1 | Terrain block hidden behind the Toolbar | `block.footprintDp` 800, `baseYFraction` 0.8 | block fully visible above the strip | 2 | Yes |
| 1 | Selected waypoint had a label *and* a popover (duplicate); popover min size too big | `markers.selectedRule`; popover `default-min-width` 220 / height 0 | one detail surface | 2 | Yes |
| 1 | Renderer defects: overlay layers swallowed pointer events; popup positioned as an overlay child and measured during the enter animation | generic renderer fixes | controls clickable; popover sits above its marker | 2 | Yes |
| 2 | Placeholder identity showed Chinese names for Swiss items in EN | `placeholderPuck.identity` = localized name | correct per locale | 3 | Yes |
| 2 | `ic_exclamation_mark` renders a question mark | `icon-alert` → `ic_exclamation_mark_fill` | correct alert glyph | 3 | Yes |

**Open risk (not a blocker under this skill, but unresolved):** On the fixed light preview environment, SpatialUI's vibrant white label roles (`labelSecondary/Tertiary`) have low contrast. This affects the caption meta line, the segment controls and the Toolbar text. These are native roles that must not be changed. Their real legibility depends on PICO's runtime vibrancy and on whether a Volumetric surface has any backplate. **This must be checked on device or in the emulator.** If it is poor, move the caption into a system attachment with material (for example an Augment at the bottom front) rather than adding app fills.

**Device validation** — `not_performed` (the Web preview validates logic and layout only). The emulator spike evidence quoted for the 960³ default and for SpatialModelView ring rendering comes from the orchestrator, not from this package.

**Verdict** — **pass**. The quality bar is met. There is no active blocking finding. One device-side legibility risk is recorded above.

## 7 · Revision 4 — round map and compass

**Why.** On device the trail is often hidden behind a ridge from one side of the
map (Hörnliweg behind the Hörnli shoulder, Taishan inside its valley). The
2D counterfactual is a flat top-down map with a north arrow; in a volume the
honest equivalent is letting the wearer turn the terrain itself. A square
block's corners swing outside the round base plate when it turns, so the
landscape becomes a disc. All ten routes fit inside the inscribed disc (largest
route radius 0.478 of 0.5, Eiger Trail), so no trail is cropped.

**What changed in `design-spec.json` (revision 3 → 4).**
- `trail-landscape.props.block`: disc, 98% of the volume's base plate, resting
  on it (2 mm clearance), level (tilt 0), north away from the wearer at start,
  rotatable about the vertical axis; enter 550 ms from 60% scale with fade,
  exit 320 ms, style crossfade 400 ms (values observed in the build).
- New `map-compass` `domain_visual` as the first child of `strip-bottom-row`:
  56 dp hit target, 40 dp dial, north half of the needle in the `error` role,
  south half `labelTertiary`, ring `labelSecondary` (no new brand colours).
  Horizontal drag turns the map at 0.75°/dp; a tap returns to north-up along
  the shorter way; motion follows a no-bounce, low-stiffness spring.
- `ui.mapRotationDeg` (degrees, clockwise seen from above, unbounded so the
  animation keeps the turning direction), reset by `enter-landscape`.
- Actions `rotate-map` (increment) and `reset-map-north` (custom: nearest
  multiple of 360°).
- Markers counter-rotate against the map's yaw so badges stay upright and
  facing the wearer.

**Critique.** The compass is the only custom control; it adds no surface
(parts only) and no app-owned colour. It sits in the strip, not on the plate,
so it never occludes the terrain and stays reachable in every orientation.
Risk: horizontal drag on a small dial with a controller ray may feel coarse;
if so, also allow dragging the map itself (same `rotate-map` action).

**Preview.** `preview.html` renders the compass from the spec (needle follows
`ui.mapRotationDeg`; drag, arrow keys and tap/Enter are wired to the two
actions). The landscape poster is a static 3/4 render, so the preview does not
spin the terrain — rotation is validated in the PICO Emulator build (north-up
and 90° checked against geography). Hook: `#state=landscape&rotation=60`.
Checks: schema valid, surface discipline PASS (0/67 surfaces), embedded spec ==
`design-spec.json`, no native form controls.


## 8 · Revision 5 — package matched to the built app

**Why.** The app moved on after revision 4. It went through device and emulator
iterations, and the design package had to describe the build again rather than
an earlier intent. The source of truth for every change below is the
implementation: `ExploreScreen`, `ExploreUiState`, `ExploreViewModel`, the
`components/*` composables, `OlympColors`, both `strings.xml` files and
`assets/catalogue.json`. The preview was rebuilt from the new spec. Its revision
4 landscape poster path was broken: it read `block.footprintDp`, which revision 4
had removed.

**What changed in `design-spec.json` (revision 4 → 5).**

1. **Carousel on the base plate (Canyon Crosser floor).** The plate is 98% of
   the volume width. Each puck is 30% of the plate and stands level on a glass
   pedestal 1.22 × the puck diameter. The pedestals sit on a hollow ring band
   whose width is 0.55 × the pedestal and which is centred on the ring radius
   (plate/2 − pedestal/2). Model and pedestal each lift 2 dp. Items scale from
   1.0 at the front to 0.72 at the back, and opacity drops from 1 to 0.35.
   Rotation is spring-driven (damping 0.82, low stiffness) and carries drag
   momentum (220 dp per item, fling 0.18 s). Explore runs a morph: over 480 ms
   the front puck glides to the centre and grows to plate size while the rest
   fade and the bar hides. The landscape then enters from 94% over 420 ms. Mode
   crossfade is 450 ms with a 150 ms delay on the incoming mode. A country
   switch fades out over 180 ms and back in over 320 ms (no scale). The
   brand-colour change from the coordinator's update is also applied:
   `platterSlate` is replaced by `ringGlass` #FFFFFF24 for the band,
   `pedestalGlass` #FFFFFF52 and `pedestalRim` #FFFFFF73.
2. **Glass bar.** A new `carousel-bar` and the reworked `control-strip` are both
   `sui-augment`. Each is anchored at the volume's bottom-front edge, aligned
   top-centre so it hangs below the volume, with `followViewpoints` all and
   corner radius 32. The bar is a 960 dp row:
   - credits icon button
   - country toggle (200 dp)
   - name, then region · summit, then the hike row (distance, ascent, descent,
     SAC grade)
   - Explore button above the page control

   The old top header and the caption below the platter are removed.
3. **Control strip.**
   - Top row: back, then the title, then a plan button (`ic_info_circle`), then
     the stats. Stats are centred and use the SAC walking time.
   - Bottom row: compass, then play/pause (`ic_player_play` / `ic_player_pause`,
     two nodes switched by `ui.playing`), then a track column holding the new
     `elevation-profile` `domain_visual` above the slider, then the readout,
     then the 200 dp style toggle.
   - Profile: 56 dp high, filled at 28%, 2.5 dp line, coloured by steepness
     (`gradeGentle` #34C759 below 10%, `gradeModerate` #FFCC00 below 20%,
     `gradeSteep` #FF3B30 above; climbs or descents, 0.15 km window).
     Waypoints are peach ticks, the current position is marked, and tap or
     drag scrubs (`set-progress`).
4. **Play the hike.** New `ui.playing` and `toggle-play` action.
   - Duration: walking minutes × 100 ms, clamped to 10–30 s.
   - Map follow: the map follows the hiker (ease 0.035 per 16 ms frame, centre
     dead zone 0.12) until the wearer turns the map.
   - What stops it: scrub, back, load failure and a country change stop
     playback.
   - Arrival: the finish's place view is revealed when it has a splat;
     otherwise its popover opens.
5. **Plan sheet** (`sui-sheet`, 620 dp).
   - Grade: SAC grade and name; China is marked "(estimated)" through
     `estimatedGradeCountries`.
   - Season: best months, with an out-of-season warning.
   - Logistics: access, lift and stops (each only when present).
   - Safety note.
   - Warnings: primary text with an alert-tinted `ic_exclamation_mark_fill`.
   - Departure: `sui-stepper`, 30-minute steps within 04:00–16:00, default
     08:00.
   - Timing: arrival, and today's sunset (NOAA at the trailhead, local zone).
   - Daylight verdict: passable at 60 min or more, alert at 0–59 min, error
     after dark.
   - Sunset note.
6. **Credits sheet** (`sui-sheet`, 560 dp). It credits swisstopo, Copernicus
   DEM and OpenStreetMap/ODbL, and shows "Olymp 1.0".
7. **Place view.**
   - Entry: the waypoint popover gains a "View in 3D" `sui-button` when the
     milestone has a splat.
   - The view: the new `place-view` `domain_visual` is a Gaussian splat 0.38 m
     tall, 0.08 m above the plate and 0.06 m forward. It is not turned with the
     map.
   - Motion and dimming: it reveals over 700 ms (rise 4 cm, grow from 85%,
     fade) and hides over 380 ms. The map dims to 30%.
   - Credit: a credit row shows the name, "Photo: author · licence" and
     "Back to map".
8. **China has real terrain-only hikes.** `dataCases.normal` is now generated
   from the shipped catalogue: 10 hikes with styles, facts, start lat/lon, time
   zone, north vector, 64-sample profile and route, and milestones
   (start / waypoint / finish, elevation nullable). The placeholder treatment
   (`hike: null`, `plannedHike`) survives only in `fallback`, for the five
   Chinese mountains. `error` now covers a first-attempt catalogue failure (new
   state `catalogue-unavailable`, "Try again") followed by landscape load
   failures. The transition `t-landscape-failed` now goes from `landscape`
   because loading fails after entry, as in the app.
9. **Walking time.** Swiss Alpine Club rule on the published totals:
   max(h, v) + min(h, v)/2, where h = km / 4 km/h and v = ascent / 400 m/h +
   descent / 800 m/h. `walkMinutes` is derived and no longer data. The
   duration format no longer rounds to 5 minutes, and zh-Hans units are "km" and
   "m", as in the strings files.

**Also corrected to match the build:**
- The map-style preference persists across hikes and also picks each puck's
  model (`ui.mapStyle`, which replaces `ui.styleIndex`).
- Swiss hikes default to Aerial.
- Markers have no always-on labels.
- The map itself can be dragged to turn it (0.35°/dp).
- Popover padding is 16.

New assets: `icon-info`, `icon-play`, `icon-pause` (ICON 7.0), plus models and
preview posters for all 10 hikes.

**Preview.** The renderer is still generic.

- Landscape: the posters are now top-down, north-up renders of the round
  landscape, cut from `assets-src/previews`. They are tilted by the fixed
  preview camera and turned by `ui.mapRotationDeg`, with markers and the hiker
  projected from model coordinates through the hike's north vector. Rotation,
  follow-the-hiker and the `rotation=` hook are therefore visible. Terrain
  relief is not.
- Pucks: 3/4 renders with transparent backgrounds.
- Place view: drawn as a neutral point-cloud stand-in at an assumed
  0.9 m-wide volume. The assumption is declared in the spec.
- Sheets: one generic CSS rule (`sui-sheet::part(surface){width:max-content}`)
  lets the Web sheet wrap its content as the Compose Sheet does.
- Hooks: `#state=landscape&progress=0.5&rotation=60`, `#country=china`,
  `#lang=zh`, plus `plan`, `credits`, `place`, `waypoint`, `style`, `play`,
  `date`, `case`.

**Checks.**
- check-jsonschema: OK.
- Surface discipline: PASS (0/137 app surfaces).
- Icon verify: OK (8 catalog icons and 1 custom, all present in
  `res/drawable`).
- The embedded spec equals the file.
- Body background is `rgb(218, 214, 211)`, no image.
- No native form controls; all `sui-*` tags are registered.
- Transitions and actions exercised over the DevTools protocol:
  - pager, country, credits, the Explore morph (bar hidden) and front-tap
    Explore
  - style, profile scrub, waypoint → View in 3D → Back to map
  - compass rotate and reset, plan stepper (late start → "after sunset")
  - play / follow / pause, arrival (place view on Hörnliweg, popover on
    Tomlishorn)
  - back, the error flow (retry → Explore → unavailable → back) and a carousel
    drag with fling
- Screenshots are in `design/review/r5-*.png`.

**Open points.**
- The catalogue ships no splats yet. One SAMPLE splat (marked `sample: true`)
  on the Hörnliweg finish exercises the place view.
- The carousel bar is a fixed 960 dp, wider than the 800 dp minimum volume
  (true to the build). Watch it on device.
- The place-credit row has no glass of its own. In the app it is an
  AttachmentPanel, so its legibility over the dimmed map needs a device check.
- The vibrant white-label contrast risk on the light preview environment (§6)
  remains.

## 9 · Revision 6 — glass is a mesh material, not a brand colour

**Why.** The ring band and pedestals are glTF meshes built by
`tools/build_stage.py`, with their own PBR materials. No Kotlin code uses
`ringGlass`, `pedestalGlass` or `pedestalRim`, so PICO's design-style check
(custom brand colours must exist in app code) failed on them. The tokens were
also stale: the meshes use different alphas and have no separate rim.

**What changed in `design-spec.json` (revision 5 → 6).**

1. `ringGlass`, `pedestalGlass` and `pedestalRim` are removed from
   `theme.brandColors`.
2. `mountain-carousel.props.meshMaterials` records the real materials, with
   `tools/build_stage.py` as their source:
   - ring band: white, alpha 0.42, BLEND, roughness 0.5
   - pedestal: white, alpha 0.55, BLEND, roughness 0.3
   - no separate rim mesh; the pedestal's lit wall reads as its rim
3. `parts.ringBand` and `parts.pedestal` point at those materials, and
   `parts.pedestalRim` is gone. `props.ringBand.thicknessFractionOfDiameter`
   (0.006) joins the pedestal's 0.035.
4. The preview now embeds the current spec. Before this revision its embedded
   copy still had pre-revision-5 carousel values. The renderer draws the band
   and pedestals from `meshMaterials`. It stands each item on band plus
   pedestal thickness in place of the removed `liftDp`, and draws a hairline
   in place of the rim stroke.

## Revision 7

Place view, as built and checked in the emulator:
- The splat stands clear of the map's highest point (landscape height + 2 cm, at least 8 cm above the plate), so the peaks never hide it.
- The SDK reads SPZ y-down/z-forward; the splat entity turns 180° about X to stand upright and face the wearer.
- The finish scene preloads into the hidden holder once the landscape is ready, so arrival reveals it at once; hiding fades it out and keeps it loaded.

## Revision 8

Place view reveal, as built and checked in the emulator: the SDK's splat component has no material
or shader, so the reveal blooms through 8 lighter shells around the scene's ground point (1.6 s,
inner first), then the full scene takes over in one frame; hiding runs the wave in reverse (0.75 s).

## Revision 9

The place view is immersive: "View in 3D" opens the place Stage, the hike volume steps aside, and
the photo's scene forms as a small diorama ahead of the viewer, then grows until they stand where
the photo was taken (life size). "Back to map" shrinks it back into the room and returns to the
hike. Arrival in Play the hike opens the finish popover; the scene opens only on request.

## Revision 10

Place view takes over the space: a surround dome (the photo continued into sky and ground) dissolves
the room away, then the scene, now about 3.5x denser with true depth and feathered edges, fades in at
life size. Leaving fades the scene, then the surround, back to the room.

## Revision 11

The progress slider is gone: the coloured elevation profile is the progress control (tap or drag).
Waypoint popovers have a close button, a fixed 260 dp width, and also close on a tap on the map or
on their marker.

## Revision 12

Zoom inside the diorama (PICO review). A full-space map Stage was built first and removed: it was a
second copy of the map. Now `zoom-buttons` (− / +, `ic_minus` / `ic_plus`) sit after the compass in
`strip-bottom-row`, and a two-handed pinch on `trail-landscape` does the same (`zoom-map`, 1x to 4x,
1.5x a step; `reset-map-zoom` on leaving the hike). The disc keeps its size; above 1x its surface and
strata wall are rebuilt from the hike's height grid for the enlarged window and cut at the rim, with
the model's own materials. Checked in the emulator at 2.25x and 4x: clean rim, strata follow the new
edge, markers stay on the terrain; at 4x the map texture softens (enlarged past its resolution).

## Revision 13

Japan joins the carousel as a third country (Fuji, Takao, Tateyama, Misen, Asahidake; terrain style,
Copernicus DEM and OpenStreetMap): `country-toggle` has three segments and is 300 dp wide. Passport
totals, credits and the plan's estimated-grade note follow the catalogue.
