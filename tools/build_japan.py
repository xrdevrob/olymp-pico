"""Build the Japan hike data files (Olymp schema v3) from cached Copernicus DEM + OpenStreetMap data.

Run (after `tools/china_fetch.py fuji takao tateyama misen asahidake` has filled assets-src/raw/):
    uv run --project tools python tools/build_japan.py [--debug] [mountain ...]

The same pipeline as build_china.py (OSM routing through pinned waypoints, a square aeqd tile
resampled from GLO-30 to 257 x 257); only the mountains differ. OSM coordinates in Japan are WGS-84,
the same datum as Copernicus DEM.
"""

from __future__ import annotations

import argparse
import json

from build_china import Mountain, Waypoint, build
from hike_data import CHINA_DATA

MOUNTAINS = [
    Mountain(
        id="fuji", hike_id="fuji-yoshida-trail",
        name="Fuji · Yoshida Trail", region="Yamanashi, Japan",
        summary=("The most climbed route up Japan's highest mountain: from the Subaru Line Fifth Station "
                 "up the zigzags of the east face past the mountain huts of the 7th and 8th stations to "
                 "the crater rim, then round the crater to Kengamine, the highest point."),
        route_type="One way · volcanic scree",
        summit=(35.36068, 138.72735), summit_elevation=3776,
        waypoints=[
            Waypoint("start", "Fifth Station", ("node", 472549661), 2305, "published elevation"),
            Waypoint("place", "7th Station", ("node", 3028998900)),
            Waypoint("place", "Original 8th Station", ("node", 474994719), 3370, "published elevation"),
            Waypoint("place", "Crater rim", ("node", 873521580)),
            Waypoint("finish", "Kengamine", ("node", 873531353), 3776, "published summit elevation"),
        ],
        tile_size_m=9000,
        tile_center=(35.3606, 138.7274),   # the summit, so the whole cone shows with the trail on its flank
        published={"distanceKm": 7.5, "note": "Fifth Station to the Yoshida summit is usually given as ~6-7 km and 5-7 h; Kengamine adds ~1 km round the crater"},
    ),
    Mountain(
        id="takao", hike_id="takao-trail-1",
        name="Takao · Trail 1", region="Tokyo, Japan",
        summary=("Tokyo's own mountain by its paved pilgrims' path: from Takaosanguchi station up past "
                 "the Kompira viewpoint and the monkey park to Yakuōin temple, then up the last steps "
                 "to the summit and its view of Fuji."),
        route_type="One way · paved path and steps",
        summit=(35.62523, 139.24369), summit_elevation=599,
        waypoints=[
            Waypoint("start", "Takaosanguchi", ("node", 6003241794)),
            Waypoint("place", "Kompira viewpoint", ("node", 702326976)),
            Waypoint("place", "Yakuōin", ("node", 5450139680)),
            Waypoint("finish", "Takao summit", ("node", 675449030), 599, "published summit elevation"),
        ],
        tile_size_m=4200,
        published={"distanceKm": 3.8, "note": "Trail 1 from Kiyotaki to the summit is given as 3.8 km, ~100 min"},
    ),
    Mountain(
        id="tateyama", hike_id="tateyama-murodo-oyama",
        name="Tateyama · Murodō to Oyama", region="Toyama, Japan",
        summary=("From Murodō, the high plateau of the Tateyama Kurobe Alpine Route, past the Haraidō "
                 "purification shrine to the Ichinokoshi saddle, then up the rocky ridge to Oyama "
                 "shrine on the summit, one of Japan's three holy mountains."),
        route_type="One way · rocky path",
        summit=(36.57319, 137.61788), summit_elevation=3003,
        waypoints=[
            Waypoint("start", "Murodō", ("way", 197896678), 2450, "published elevation"),
            Waypoint("place", "Haraidō shrine", ("node", 3762197208)),
            Waypoint("place", "Ichinokoshi", ("way", 199357185), 2705, "published elevation"),
            Waypoint("finish", "Oyama shrine", ("way", 372669757), 3003, "published summit elevation"),
        ],
        tile_size_m=4200,
        published={"distanceKm": 3.0, "note": "Murodō to Oyama is usually given as ~3 km, 2.5-3 h up"},
    ),
    Mountain(
        id="misen", hike_id="misen-daishoin-route",
        name="Misen · Daishōin Route", region="Hiroshima, Japan",
        summary=("Miyajima's sacred mountain by its stone stairway: from Daishō-in temple above "
                 "Itsukushima shrine through the primeval forest to the Reikadō hall, whose fire has "
                 "burned for 1,200 years, and the granite summit over the Seto Inland Sea."),
        route_type="One way · stone steps",
        summit=(34.27959, 132.31961), summit_elevation=535,
        waypoints=[
            Waypoint("start", "Daishō-in", ("way", 111989802)),
            Waypoint("place", "Dainichidō", ("way", 142668906)),
            Waypoint("finish", "Misen summit", ("node", 1702632098), 535, "published summit elevation"),
        ],
        tile_size_m=3600,
        published={"distanceKm": 2.5, "note": "the Daishōin route is given as ~2.5 km, ~90 min up"},
    ),
    Mountain(
        id="asahidake", hike_id="asahidake-sugatami",
        name="Asahidake · from Sugatami", region="Hokkaido, Japan",
        summary=("Hokkaido's highest peak from the top of the Asahidake ropeway: past Sugatami pond "
                 "and the steaming fumaroles, then up the bare volcanic slope to the summit of "
                 "Daisetsuzan, the Ainu's 'playground of the gods'."),
        route_type="One way · volcanic scree",
        summit=(43.66359, 142.85411), summit_elevation=2291,
        waypoints=[
            Waypoint("start", "Sugatami station", ("way", 225885701), 1600, "published elevation"),
            Waypoint("place", "Sugatami pond", ("way", 225885700)),
            Waypoint("finish", "Asahidake summit", ("node", 811793558), 2291, "published summit elevation"),
        ],
        tile_size_m=4600,
        published={"distanceKm": 2.8, "note": "Sugatami station to the summit is given as ~2.8 km, ~2.5 h up"},
    ),
]


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--debug", action="store_true")
    parser.add_argument("mountains", nargs="*")
    args = parser.parse_args()
    CHINA_DATA.mkdir(parents=True, exist_ok=True)
    for m in MOUNTAINS:
        if args.mountains and m.id not in args.mountains:
            continue
        print(m.id)
        data = build(m, args.debug)
        out = CHINA_DATA / f"{m.hike_id}.json"
        out.write_text(json.dumps(data, ensure_ascii=False, separators=(",", ":")) + "\n")
        print(f"  wrote {out.relative_to(CHINA_DATA.parent.parent)} ({out.stat().st_size // 1024} KB)")


if __name__ == "__main__":
    main()
