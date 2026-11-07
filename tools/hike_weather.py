"""Weather per hike: what it is usually like up there, shown over the terrain.

typical  the condition the map opens with: "clear", "clouds", "rain", "snow" or "wind"
en, zh   one line on what that weather means for this trail, in the weather menu

The viewer can switch to any condition; the app adds a short note for each (strings.xml), with the
hike's season for snow.
"""

KINDS = ("clear", "clouds", "rain", "snow", "wind")

WEATHER = {
    # Switzerland
    "matterhorn-hoernliweg": {
        "typical": "wind",
        "en": "On the Hörnli ridge the wind is strongest; a banner cloud streaming from the summit shows it.",
        "zh": "霍恩利山脊上风最大；从峰顶飘出的旗云就是风的印记。",
    },
    "eiger-trail": {
        "typical": "clouds",
        "en": "Cloud often gathers on the North Face by midday; mornings give the clearest views of the wall.",
        "zh": "北壁常在中午前后被云笼罩；早晨看岩壁最清楚。",
    },
    "pilatus-tomlishorn": {
        "typical": "clouds",
        "en": "In autumn the summit often rises above a sea of fog over Lake Lucerne.",
        "zh": "秋天，山顶常常高出琉森湖上的雾海。",
    },
    "rigi-kulm-kaltbad": {
        "typical": "clouds",
        "en": "Rigi is known for its sea of fog: on many autumn and winter days the Kulm is in sun above it.",
        "zh": "瑞吉山以雾海闻名：秋冬许多日子里，山顶在雾海之上阳光明媚。",
    },
    "saentis-tierwis": {
        "typical": "wind",
        "en": "Säntis has had a weather station on its summit since 1882, and is one of Switzerland's windiest peaks.",
        "zh": "森蒂斯山顶自1882年起设有气象站，是瑞士风最大的山峰之一。",
    },
    # China
    "huangshan-front-mountain": {
        "typical": "clouds",
        "en": "Huangshan is famous for its sea of clouds, best seen from the peaks at dawn, after rain.",
        "zh": "黄山以云海闻名，雨后清晨在峰顶最为壮观。",
    },
    "taishan-red-gate": {
        "typical": "clear",
        "en": "On clear nights hikers climb in the dark to watch the sunrise from the summit.",
        "zh": "晴朗的夜晚，登山者摸黑上山，在山顶看日出。",
    },
    "huashan-north-to-west-peak": {
        "typical": "rain",
        "en": "Summer storms make the stone stairs and chains slippery; the exposed ridges can close in bad weather.",
        "zh": "夏季雷雨让石阶和铁链湿滑；天气不好时，险峻的山脊路段可能关闭。",
    },
    "emeishan-golden-summit": {
        "typical": "clouds",
        "en": "Mist wraps the Golden Summit on most days; on clear mornings a sea of clouds lies below the cliff.",
        "zh": "金顶大多数日子云雾缭绕；晴朗的早晨，舍身崖下是一片云海。",
    },
    "yulong-xueshan-spruce-meadow": {
        "typical": "snow",
        "en": "Snow lies on the peaks above the meadow all year; above 3,000 m the weather turns fast.",
        "zh": "草甸上方的山峰终年积雪；海拔3000米以上天气变化很快。",
    },
    # Japan
    "fuji-yoshida-trail": {
        "typical": "clouds",
        "en": "Cloud often rises from below by late morning; a cap cloud on the summit is a sign of bad weather.",
        "zh": "上午晚些时候云常从山下升起；山顶出现笠云，预示天气将变坏。",
    },
    "takao-trail-1": {
        "typical": "rain",
        "en": "In the rainy season (June and July), Trail 1, paved most of the way, is the surest path in the wet.",
        "zh": "梅雨季（6月和7月），大部分铺装的1号路是雨中最稳妥的路线。",
    },
    "tateyama-murodo-oyama": {
        "typical": "snow",
        "en": "Snow lingers around Murodō into July; in spring the road up runs between walls of snow.",
        "zh": "室堂一带的积雪可留到七月；春天，上山的公路从雪墙间穿过。",
    },
    "misen-daishoin-route": {
        "typical": "clear",
        "en": "On clear days the summit looks out over the islands of the Seto Inland Sea.",
        "zh": "晴天时，从山顶可以眺望濑户内海的群岛。",
    },
    "asahidake-sugatami": {
        "typical": "snow",
        "en": "Daisetsuzan sees Japan's first snow, often in September; snow stays by the Sugatami ponds into July.",
        "zh": "大雪山常在九月迎来日本的初雪；姿见池旁的积雪可留到七月。",
    },
}

assert all(w["typical"] in KINDS for w in WEATHER.values())
