"""Soundscape per hike (tools/audio.py makes the loops).

bed      a quiet loop over the whole map, and around the viewer in its place scenes
accents  sounds anchored to a waypoint on the map ("start", "finish" or a milestone index), heard
         from that direction; in that waypoint's place scene they play around the viewer
"""

SOUNDSCAPES = {
    # Swiss: wind on the heights, choughs at summits and huts, cowbells on the pastures.
    "matterhorn-hoernliweg": {"bed": "alpine-wind", "accents": [{"sound": "choughs", "milestone": "finish"}]},
    "eiger-trail": {"bed": "alpine-wind", "accents": [{"sound": "cowbells", "milestone": "finish"}]},
    "pilatus-tomlishorn": {"bed": "alpine-wind", "accents": [{"sound": "choughs", "milestone": "finish"}]},
    "rigi-kulm-kaltbad": {"bed": "alpine-wind", "accents": [{"sound": "cowbells", "milestone": 2}]},
    "saentis-tierwis": {"bed": "alpine-wind", "accents": [{"sound": "cowbells", "milestone": "start"},
                                                          {"sound": "choughs", "milestone": "finish"}]},
    # China: wind in the pines, temple bells at the temples.
    "huangshan-front-mountain": {"bed": "pine-wind", "accents": [{"sound": "temple-bell", "milestone": "start"}]},
    "taishan-red-gate": {"bed": "pine-wind", "accents": [{"sound": "temple-bell", "milestone": "finish"}]},
    "huashan-north-to-west-peak": {"bed": "pine-wind", "accents": [{"sound": "temple-bell", "milestone": "finish"}]},
    "emeishan-golden-summit": {"bed": "pine-wind", "accents": [{"sound": "temple-bell", "milestone": "finish"}]},
    "yulong-xueshan-spruce-meadow": {"bed": "alpine-wind", "accents": []},
    # Japan: wind on the volcanoes and the alpine ridge, forest wind and bells at the Buddhist temples
    # (Yakuōin, Daishō-in); none at Oyama, a Shinto shrine.
    "fuji-yoshida-trail": {"bed": "alpine-wind", "accents": []},
    "takao-trail-1": {"bed": "pine-wind", "accents": [{"sound": "temple-bell", "milestone": 2}]},
    "tateyama-murodo-oyama": {"bed": "alpine-wind", "accents": []},
    "misen-daishoin-route": {"bed": "pine-wind", "accents": [{"sound": "temple-bell", "milestone": "start"}]},
    "asahidake-sugatami": {"bed": "alpine-wind", "accents": []},
}
