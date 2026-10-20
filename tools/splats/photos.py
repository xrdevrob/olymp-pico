"""One Wikimedia Commons photo per hike destination (the hike's finish milestone).

Chosen by hand from `commons.py search` candidates: sharp, the place and its mountain context
visible, no close-up people, no watermark, >= 2000 px wide, licence allowing commercial use and
derivatives (CC0 / public domain / CC BY / CC BY-SA). Author and licence are re-read from the
Commons API by `splats.py fetch` and written to assets-src/raw/splats/photos/<hike>.json.

`focal35` overrides the EXIF 35 mm-equivalent focal length when the file has none (SHARP needs a
focal length to place depth; it falls back to 30 mm).
"""

PHOTOS: dict[str, dict] = {
    "matterhorn-hoernliweg": {
        "place": "Hörnlihütte",
        "title": "File:Hörnli Hut - Matterhorn.jpg",
        # camera looks up ~16 deg (vanishing point of the flag pole / hut edges)
        "process": {"pitchDeg": 16},
    },
    "eiger-trail": {
        "place": "Alpiglen",
        "title": "File:141008Jungfrau, Bern, Switzerland31.jpg",  # Berghaus Alpiglen below the Eiger north face
    },
    "pilatus-tomlishorn": {
        "place": "Tomlishorn",
        "title": "File:Pilatus Tomlishorn.jpg",
        # close cliff on the right, hazy ranges behind: flatten the relief harder. (Also tried
        # "File:Tomlishorn.jpg" by FkMohr: rock 2-3 m from the camera, much worse off-axis.)
        "process": {"depthPower": 0.3, "farMaxFactor": 3.0},
    },
    "rigi-kulm-kaltbad": {
        "place": "Rigi Kaltbad",
        "title": "File:Rigi Kaltbad-03ASD.jpg",  # Mineralbad square, view to the Alps
    },
    "saentis-tierwis": {
        "place": "Säntis summit",
        "title": "File:Der Gipfel des Säntis vom Lisengrat.jpg",
    },
    "huangshan-front-mountain": {
        "place": "Bright Summit (Guangmingding)",
        "title": "File:光明顶风光 - panoramio.jpg",
    },
    "taishan-red-gate": {
        "place": "Jade Emperor Peak",
        "title": "File:泰山玉皇顶 - Jade Emperor Peak - 2012.07 - panoramio.jpg",
    },
    "huashan-north-to-west-peak": {
        "place": "West Peak",
        # first try "File:陕西 华山-西峰 - panoramio.jpg": bare branches 2 m from the camera smeared badly
        "title": "File:West Peak seen from South Peak, Mount Hua.jpg",
    },
    "emeishan-golden-summit": {
        "place": "Golden Summit",
        "title": "File:Golden Summit (Jinding) (17264931860).jpg",
    },
    # yulong-xueshan-spruce-meadow: skipped - no Commons photo that verifiably shows Spruce Meadow
    # (Yunshanping) was found (searched "Spruce Meadow", "云杉坪", "Yunshanping", Category:Jade Dragon
    # Snow Mountain); generic Jade Dragon views would misrepresent the destination.
}
