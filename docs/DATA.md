# Olymp for PICO — terrain and trail data

How the bundled hike models (`app/src/main/assets/models/*.glb`) and `catalogue.json` are made:
where the data comes from, what it may be used for, and how to rebuild it.

## Contents

| Country | Hikes | Map styles | Elevation | Trail |
|---|---|---|---|---|
| Switzerland | Matterhorn · Hörnliweg, Eiger Trail, Pilatus · Tomlishorn, Rigi · Kulm–Kaltbad, Säntis · via Tierwis | `aerial` (default), `terrain` | swisstopo DTM2 (via Olymp; Matterhorn re-sampled on a larger tile, below) | Olymp (swissTLM3D network) |
| China | Huangshan · Front Mountain Trail, Taishan · Red Gate Stairway, Huashan · North to West Peak, Emeishan · Golden Summit, Yulong Xueshan · Spruce Meadow | `terrain` only | Copernicus DEM GLO-30 | OpenStreetMap |

Each hike has, per style, a landscape model (`<id>-landscape[-terrain].glb`, 0.5 m on the long side)
and a carousel puck (`<id>-puck[-terrain].glb`, 0.16 m disc, 1.5× vertical exaggeration). Aerial
files have no suffix. Both styles of one hike use **identical geometry**, so marker positions
(`milestones[].model`, `routeModel`) and the manifest `frame` hold for every style.

## Sources, licences and attribution

| Data | Source | Licence / terms | Attribution string (shown in the app per style) |
|---|---|---|---|
| Swiss elevation, trail, SWISSIMAGE aerial | swisstopo, via Olymp's bundled `Olymp/Data/*.json` and `*-swissimage.jpg` (read-only at `~/Developer/olymp`) | swisstopo open government data (free, incl. commercial use, with attribution) | aerial: `© swisstopo`; terrain: `© swisstopo` |
| Matterhorn tile (elevation + aerial) | swisstopo, fetched directly with Olymp's services: DTM2 via `https://api3.geo.admin.ch/rest/services/profile.json`, SWISSIMAGE via `https://wms.geo.admin.ch/` (layer `ch.swisstopo.swissimage`, EPSG:2056); route from Olymp | same | same (`© swisstopo`) |
| Hike facts (`hike.facts`) | tourism, operator and news pages listed per hike in `tools/hike_facts.py` (`sources`), researched 2026-10-20 | facts only, rewritten in our own words | — |
| China elevation | Copernicus DEM GLO-30, public COGs `https://copernicus-dem-30m.s3.amazonaws.com/Copernicus_DSM_COG_10_N{lat}_00_E{lon}_00_DEM/…_DEM.tif` | Copernicus DEM licence: free, worldwide, incl. commercial use, with attribution | `Copernicus DEM GLO-30 © DLR/Airbus, provided under COPERNICUS by the EU and ESA; trails © OpenStreetMap contributors` |
| China trails and waypoints | OpenStreetMap via the Overpass API (`overpass-api.de`) | ODbL 1.0: attribution, and the derived database (our route lines) stays ODbL | (same string as above) |

The GLB `asset.copyright` field carries the same text (Swiss aerial: `Terrain and imagery © swisstopo`).
Strings live in `tools/build_china.py` (`DEM_ATTRIBUTION`) and the Olymp source files.

**Datum.** OSM coordinates in mainland China are WGS-84, the same datum as Copernicus DEM, so no
GCJ-02 ("Mars coordinates") offset is applied or needed. Do not mix in coordinates from Chinese
map providers (Amap/Baidu/Tencent): those are GCJ-02/BD-09 and would be offset by several hundred metres.

## Pipeline

```
tools/china_fetch.py      download + cache raw inputs         -> assets-src/raw/{dem,osm}/   (gitignored)
tools/build_swiss_tile.py re-tile a Swiss hike (Matterhorn)   -> assets-src/terrain/<hike>.json + -swissimage.jpg/.json (raw cache: assets-src/raw/swiss/)
tools/build_china.py      route + tile + resample (China)     -> assets-src/terrain/<hike>.json (Olymp schema v3)
tools/build_models.py     GLBs for every hike and style       -> assets-src/models/ + copy to app/src/main/assets/models/
tools/build_catalogue.py  carousel/hike catalogue             -> app/src/main/assets/catalogue.json
tools/render_previews.py  software-rendered previews + mesh checks -> assets-src/previews/
tools/validate_glb.mjs    Khronos glTF validator
tools/hike_data.py        shared: schema loading, bilinear sampling, profile smoothing, climb, tile -> WGS-84
tools/hike_facts.py       researched practical facts per hike (catalogue `facts`)
```

### China data (`build_china.py`)

1. **Waypoints** are pinned to OSM element ids (node or way centre) in the `MOUNTAINS` table, so the
   build is reproducible. A `via` waypoint steers the route but is not shown.
2. **Routing.** All `highway=*` ways from the extract become a graph; the cost is length × a class
   factor (steps/footway/path/pedestrian 1.0, track 1.4, service/residential 2.0, tertiary 3.0,
   secondary 4.0, primary 5.0), so stairways win over the parallel bus roads. Ways tagged
   `access/foot=no|private`, `disused=yes`, or named "…关闭/封闭/closed" are excluded, plus explicit
   `avoid_ways`. OSM mapping gaps < 25 m between otherwise disconnected parts are bridged at their
   closest nodes (cost × 1.5; used once, 19 m at the Golden Summit plaza on Emeishan). Each waypoint
   snaps to the nearest walkable node (snap distances are recorded in the JSON); consecutive
   waypoints are joined by Dijkstra shortest paths and stitched into one line. No external routing
   service was needed.
3. **Tile.** Square, `tile_size_m` per mountain (5–8 km), centred on the bounding box of route +
   main summit, in a local azimuthal equidistant projection (`+proj=aeqd` centred on the tile),
   x = east, z = north (origin = south-west corner, `localNorth` = (0, 1)). The DEM (pixel-centre
   registered, 1 arc-second) is bilinearly resampled to the same 257 × 257 grid as the Swiss files.
4. **Output** is `assets-src/terrain/<hike-id>.json` in Olymp schema v3 (`source`, `tile`, `route`,
   plus `summit` and extra diagnostics in `source`: OSM way ids, highway metres by class, raw
   ascent, steepest 30 m grade, the published reference figures). `build_models.py` and
   `build_catalogue.py` then handle China and Switzerland with the same code.

### Matterhorn tile (`build_swiss_tile.py`)

Olymp frames every Swiss tile tightly around its route (route bounding box + 260 m, 4.8 km for the
Hörnliweg), so the Matterhorn summit sat on the tile edge and the round map showed a 2,100 m tall cut
face. `build_swiss_tile.py` keeps everything from Olymp's file that the app relies on (route points,
milestones, published distance 4.32 km / +788 / −114 m, milestone elevations, `xAxis`/`zAxis`, so
`localNorth` and the app's `northXZ` are unchanged) and only moves and enlarges the square:

- **Tile**: 6,500 m side (25.4 m grid, 257 × 257), centre LV95 2618306.4 / 1092227.3, i.e. 2,900 m
  from Schwarzsee along Olymp's route axis (+30 m across). Schwarzsee is 338 m inside the disc rim,
  the Hörnlihütte 200 m from the centre, the summit 1,374 m from the centre (1,876 m inside the rim).
  Highest point on the rim is now 3,494 m (Olymp tile: 4,244 m, the summit ridge itself).
- **Summit**: swissNAMES3D "Matterhorn" point LV95 **2617049 / 1091673** (DTM2 4,477 m at that point;
  the 25 m grid gives 4,465 m). The approximate 2617465 / 1091650 in the task brief is ~420 m east
  of the summit, on the east face at ~3,870 m. Stored as `summit` in the hike JSON.
- **Elevation**: `profile.json` (DTM2 for all 66,049 samples), one 257-point profile per grid row,
  exactly as Olymp's `generate_hiking_data.py sample_grid` (row → local z, column → local x).
- **Aerial**: one 4096 × 4096 WMS GetMap of the tile's axis-aligned LV95 bounds
  (`BBOX=2614404,1088221,2622576,1096393`, 2.0 m/px), rotated into the tile frame with an exact
  affine resample (corners verified against the georeference, as Olymp's
  `generate_terrain_imagery.swift` does) and stored at 3.0 m/px (2,167 px, JPEG q92). The south-east
  corner shows the seam between Swiss and Italian imagery in SWISSIMAGE; it is near the rim.
- Route points and milestones are converted to LV95 with Olymp's georeference and back to the new
  tile's normalized x/z; the polyline length is unchanged (4.316 km), milestone elevations stay
  Olymp's (the new grid gives Schwarzsee 2,586 vs 2,587 m, Hörnlihütte 3,263 vs 3,263 m; recorded as
  `tileElevationMeters`).
- Output `assets-src/terrain/matterhorn-hoernliweg.json` (+ `-swissimage.jpg/.json`) is picked up by
  `hike_data.hike_path()` in preference to Olymp's file, so both styles use it. Landscapes now show
  6.5 km instead of 4.8 km at the same 0.5 m size (scale 0.5/6500), so the trail looks shorter.

### Terrain style texture (`build_models.relief_image`)

Baked per hike from the elevation grid (bicubic upsampling), 1536 px for landscapes and 512 px for
pucks, JPEG quality 82:

- **Multi-directional hillshade**: key light from the NW (az 315°, alt 45°, 60 %) plus W and N fills
  (20 % each), computed on a lightly smoothed surface (σ ≈ 12 m) to suppress DSM canopy noise.
  Light directions are geographic and rotated into each tile's local frame, so NW is NW for the
  rotated Swiss tiles too. Shadows multiply towards a cool blue-grey; lit slopes lift slightly
  towards white (Swiss-style printed relief).
- **Hypsometric tint on absolute elevation**: valley greens → pale yellow → alpine tan → rock grey
  (from ~2,700 m) → white above ~3,300 m. Low mountains therefore never get snow. Stops are tuned
  for the Alps; `TINT_SHIFT_M` raises them where the vegetation/snow belts sit higher (Emeishan
  +500 m, Yulong Xueshan +1,600 m: its snow line is ~4,600 m, so the 3,200 m Spruce Meadow stays
  green). Slopes steeper than ~32° blend towards rock grey.
- **Contours** (landscapes only): faint 100 m lines, slightly stronger 500 m index lines,
  anti-aliased with constant pixel width, faded out where lines would merge on cliffs.
- **Trail overlay**: the same renderer as the aerial textures (#2F7BFF line with white outline,
  green start / red finish / white waypoint dots), scaled so it has the same size on the model.

The aerial style is unchanged (2048 px landscapes / 1024 px pucks from SWISSIMAGE).

### Catalogue (`build_catalogue.py`)

- Every mountain has a `hike`; hike `styles` = `[{id, puckAsset, landscapeAsset, attribution}]`
  (Swiss: aerial, terrain; China: terrain). The first style is the default.
- `profile` (64 × [km, m]) comes from the **smoothed** route profile: route sampled every 5 m on the
  tile grid, then a ~180 m distance-weighted moving average (`hike_data.smooth_profile`), then
  resampled to 64 points. Swiss published `distanceKm/ascentM/descentM` are unchanged; China
  ascent/descent are computed from the same smoothed profile.
- `startLatLon` = WGS-84 [lat, lon] (5 decimals) of the first route point (Swiss: LV95 → WGS-84 via
  pyproj; China: tile aeqd → WGS-84); `timeZone` = `Europe/Zurich` / `Asia/Shanghai`.
- `facts` = `{difficulty, bestMonths, accessEn/Zh, liftEn/Zh, stopsEn/Zh, noteEn/Zh, sources}` from
  `tools/hike_facts.py`; `build_catalogue.py` asserts the contract (grade T1–T6, months 1–12 sorted,
  access/lift/stops ≤ 80 chars, note ≤ 90, En/Zh both null or both set, https sources).
- `milestones[].model` and `routeModel` are normalised to the landscape bounding box (unchanged
  convention). China milestone `elevationM` is the published value where one is well known
  (summits, Zhongtianmen, South Gate, Leidongping, Jieyin Hall), otherwise the DEM; on Huashan
  intermediate waypoints have `elevationM: null` because GLO-30 is unreliable there (below).

## Rebuild

From the project root (Python deps via uv; validator via npm in `tools/`):

```sh
uv run --project tools python tools/china_fetch.py          # once; needs network (DEM ~45 MB/tile, Overpass)
uv run --project tools python tools/build_swiss_tile.py     # Matterhorn tile; network once (~260 profile calls + 1 WMS image), then cached
uv run --project tools python tools/build_china.py --debug  # offline from assets-src/raw/
uv run --project tools python tools/build_models.py         # all hikes, all styles; installs into the app
uv run --project tools python tools/build_catalogue.py
uv run --project tools python tools/render_previews.py [hike-id|terrain|aerial ...]
(cd tools && npm ci && node validate_glb.mjs ../app/src/main/assets/models)
```

`china_fetch.py --force` re-downloads (OSM changes over time; waypoints are pinned by id, so a
deleted/merged OSM element will fail loudly). All later steps are offline and deterministic
(rebuilding produces byte-identical GLBs).

## Results (2026-10-20)

Size of everything in `app/src/main/assets/models`: **20.4 MB** (budget 22 MB; aerial ≈ 8.6 MB,
terrain ≈ 11.7 MB; updated after the Matterhorn re-tile). Every landscape 27,320 triangles, every puck 15,120.
Matterhorn (6.5 km tile): landscape 1.23 MB aerial / 0.81 MB terrain, puck 0.63 / 0.38 MB.
Khronos validator: 0 errors, 0 warnings on all 30 GLBs (info only: 1536 px texture is NPOT, fine on GLES 3).

| Hike | Route km (computed / published) | Ascent / descent (m) | Start → finish (shown; DEM) | Max 30 m grade |
|---|---|---|---|---|
| Huangshan · Front Mountain Trail | 4.75 / ~4.4 (map-app measurement, Ciguang–Bright Summit) | +1087 / −93 | Ciguang Pavilion 832 → Bright Summit 1860 (DEM 1826) | 47° |
| Taishan · Red Gate Stairway | 6.81 / ~9.5 quoted from Daizongfang (≈1 km below Red Gate) | +1279 / −14 | Red Gate 260 → Jade Emperor Peak 1545 (DEM 1525) | 39° |
| Huashan · North to West Peak | 3.01 / ~3 quoted North–South Peak (ours 2.36 to South Peak) | +576 / −174 | North Peak 1615 (DEM 1456) → West Peak 2083 (DEM 1859) | 40° |
| Emeishan · Golden Summit | 3.73 / 1.5 to Jieyin quoted (ours 0.83), totals vary 4–7.5 | +648 / −6 | Leidongping 2430 (DEM 2422) → Golden Summit 3079 (DEM 3064) | 33° |
| Yulong Xueshan · Spruce Meadow | 3.65 round trip / — | +115 / −115 | ropeway 3208 → 3208 (meadow 3216; often quoted 3,240) | 24° |

Trail placement was checked in the previews: Taishan runs up the main valley to the summit plateau,
Emeishan ends on the rim of the Golden Summit cliff, Huangshan climbs from Ciguang Pavilion past
Yuping to the summit plateau, Huashan follows the central ridge, Yulong's loop sits on the meadow
below the east face.

## Known limitations

- **GLO-30 underestimates sharp granite peaks.** Huashan is 150–270 m too low (DEM max 1,952 m vs
  2,155 m), Yulong summit 5,431 vs 5,596 m, Lotus Peak 1,770 vs 1,864 m. The models therefore look
  rounder than the real peaks and DEM-based ascent on Huashan is an underestimate. It is a
  surface model (DSM): forest canopy and buildings are included.
- Route lengths are OSM line lengths in 2D; Chinese guide figures are usually rough and often
  measured from a different start (Taishan) or include detours, so they disagree by up to ~30 %.
- Huangshan's Lotus Peak summit steps are tagged closed in OSM (rotational closure since Dec 2023),
  so the route passes Lotus Pavilion at its foot instead of the summit.
- Yak Meadow ropeway is tagged "temporarily closed" in OSM, so Yulong uses Spruce Meadow (start and
  finish at the top of the Spruce Meadow ropeway; the lower section is a private shuttle road).
- Smoothing the profile only changes the Swiss 64-point climbs slightly (Hörnliweg +697 → +687 m):
  the 64-point resampling already removed most DEM noise. If the app's walking time is still
  ~3 h for Hörnliweg, the cause is the time formula (a DIN 33466-style formula with 788 m of ascent
  gives ~3 h), not the profile; the ~2 h signposted time reflects Swiss signage norms.

## Open questions

1. **Mainland-China map review (for PICO DevRel).** Under PRC rules, maps and map-like content
   published to users in mainland China generally need approval (审图号) and must follow national
   rules on borders, sensitive features and datums (public maps usually GCJ-02). Our China content
   is local terrain tiles of five scenic areas with OSM-derived trail lines in WGS-84, no borders and
   no labels beyond waypoint names. Please confirm with PICO whether (a) this counts as "map
   content" needing review for the China store, (b) WGS-84 geometry is acceptable or must be
   offset, and (c) OSM/Copernicus-derived data is acceptable to ship at all in the China build.
2. Should published elevations (summits) or DEM elevations be shown when they disagree strongly
   (Huashan)? Currently: published for summits, `null` for Huashan's intermediate waypoints.
3. Taishan could start at Daizongfang to match the commonly quoted ~9.5 km (adds ~1 km of town streets).
4. OSM-derived route lines are ODbL "derivative databases": keep them available on request
   (the JSON in `assets-src/terrain/` serves this) and keep the attribution visible in the hike view.

## In-app credit line

The app shows a short credit in the hike control strip ("© swisstopo" or "Copernicus DEM · © OpenStreetMap", see `short_attribution()` in tools/build_catalogue.py). The full attribution strings above must appear in the store listing and an in-app About/credits screen before submission.

## Hike facts (catalogue `facts`)

Researched 2026-10-20 (sources per hike in `tools/hike_facts.py`). Conservative choices; details that
change (lift seasons, closures) should be re-checked before release.

| Hike | Grade | Grade basis | Best months |
|---|---|---|---|
| Matterhorn · Hörnliweg | T4 | zermatt.swiss (trail no. 27, "demanding") | 7–9 (Hörnlihütte season ≈ July–mid Sept) |
| Eiger Trail | T2 | inferred: jungfrau.ch "moderate", no official T grade found | 7–10 (opens when snow-free, usually early July) |
| Pilatus · Tomlishorn | T2 | wegwandern.ch T2 (luzern.com "easy") | 6–10 |
| Rigi · Kulm–Kaltbad | T1 | inferred: easy, partly asphalt | 5–10 (also a winter trail) |
| Säntis · via Tierwis | T3 | SummitPost / common guide grade; no SchweizMobil grade found | 7–10 |
| Huangshan · Front Mountain | T2 (**estimated**) | engineered stone steps with railings, long and steep, no scrambling | 3–11 (open all year; Dec–Feb icy) |
| Taishan · Red Gate | T2 (**estimated**) | paved stairway with railings, strenuous, not technical | 4–11 (open all year; winter ice) |
| Huashan · North to West Peak | T3 (**estimated**) | very steep, exposed cliff stairs with chains (Green Dragon Ridge); Plank Walk not included | 4–11 |
| Emeishan · Golden Summit | T2 (**estimated**) | stone stairway near 3,000 m, not technical | 5–10 (snow/ice Dec–Apr) |
| Yulong Xueshan · Spruce Meadow | T1 (**estimated**) | boardwalk, little climbing, but ~3,200 m altitude | 4–11 (ropeway stops on snow days) |

All China grades are SAC-equivalent estimates by us; SAC grades are not used in China. The catalogue
field holds the bare grade ("T2"); the app should label China grades as estimates if it shows them.

Uncertainties and things to re-check:

- **Säntis cable car** closed for a rebuild from 1 May 2026; reports say a few trips may resume in late
  autumn 2026, official reopening spring 2027 (freizeit.ch, iamexpat.ch). The summit restaurant is
  closed during the works; whether Alter Säntis is open in 2026 was not verified. `liftEn` mentions
  the closure — update it when the new cable car runs.
- **Yak Meadow ropeway** (Yulong) closed since 4 March 2026 for rebuilding, new ropeway expected 2028 —
  source is a stock-market news report quoting the operator, not an official notice.
- **Huangshan Lotus Peak** closed since 1 Dec 2023 (3–5-year rotation); no reopening found up to Oct 2026.
- Hörnlihütte 2026 season dates and the fixed ropes/chains detail come from non-official sources
  (Komoot, guides); zermatt.swiss does not mention ropes.
- Published figures that differ from ours (we keep Olymp's numbers, as required): zermatt.swiss
  gives the Hörnliweg +693 m (we show +788 m), jungfrau.ch gives the Eiger Trail 6.1 km (we show
  5.73 km), luzern.com gives Rigi Kulm–Kaltbad ~4.0 km / −314 m (we show 4.49 km / −397 m), Komoot
  gives the Spruce Meadow walk ~2.45 km (we show 3.65 km including the meadow loop).
- China facts come mostly from Chinese news/travel sites (GMW, China Daily, Xinhua, Sina, Ctrip);
  park websites and WeChat mini-programs could not be checked. Shuttle/bus routings, Taishan cableway
  hours, and named inns/kiosks were not verified individually.
