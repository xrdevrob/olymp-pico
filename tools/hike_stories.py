"""Story mode: a historic event played out on a hike's landscape (catalogue `hike.story`).

Each story follows one route over the tile, built by build_catalogue.py from `legs`:
  * "hike"     the hike's own trail (forward or reversed),
  * "ridge"    a crest traced on the elevation grid between two tile points (see trace_ridge),
  * stations   named points on that route, picked by elevation on a leg (`station_at`).
Chapters sit at stations; pins mark places on the map from a chapter on; `lines` are extra paths
(e.g. a fall) revealed from a chapter on. Copy is in our own words; facts are from `sources`,
researched 2026-10-23.
"""

from __future__ import annotations

STORIES = {
    "matterhorn-hoernliweg": {
        "id": "matterhorn-1865",
        "titleEn": "First ascent, 1865",
        "creditEn": "Retold from Whymper, Scrambles Amongst the Alps (1871)",
        "creditZh": "据温珀《阿尔卑斯攀登记》（1871）改写",
        "titleZh": "1865 年首次登顶",
        # Route stations, in route order: (name, leg, elevation m). Legs: "approach" (the hike,
        # Schwarzsee → Hörnlihütte), "up" (hut → summit on the Hörnli ridge), "down" (summit → hut
        # on the same ridge), "out" (the hike reversed, hut → Schwarzsee).
        "stations": [
            ("schwarzsee", "approach", "start"),
            ("camp", "up", 3380),
            ("ridge", "up", 4300),
            ("summit", "up", "end"),
            ("fall", "down", 4300),
            ("evening", "down", 3900),
            ("home", "out", "end"),
        ],
        "chapters": [
            {
                "at": "schwarzsee",
                "timeEn": "13 July 1865 · 5:30", "timeZh": "1865 年 7 月 13 日 · 5:30",
                "titleEn": "Out of Zermatt", "titleZh": "离开采尔马特",
                "bodyEn": "Edward Whymper had failed again and again on the Matterhorn from Italy. Now he tries "
                          "the Swiss ridge, with guide Michel Croz, Charles Hudson, the young Douglas Hadow, "
                          "Lord Francis Douglas and the Taugwalders of Zermatt. An Italian party under "
                          "Jean-Antoine Carrel is already on the mountain.",
                "bodyZh": "爱德华·温珀曾多次从意大利一侧冲击马特洪峰，均以失败告终。这一次，他改走瑞士一侧的山脊，"
                          "同行的有向导米歇尔·克罗、查尔斯·哈德森、年轻的道格拉斯·哈多、弗朗西斯·道格拉斯勋爵，"
                          "以及采尔马特的陶格瓦尔德父子。让-安托万·卡雷尔率领的意大利队伍已经在山上。",
            },
            {
                "at": "camp",
                "timeEn": "13 July · before noon", "timeZh": "7 月 13 日 · 正午前",
                "titleEn": "Camp at 3,380 m", "titleZh": "海拔 3,380 米宿营",
                "bodyEn": "Past the Schwarzsee chapel and up the foot of the ridge, they pitch a tent on the "
                          "east face. Croz and young Peter Taugwalder scout ahead and come back delighted: "
                          "the ridge that looks so fierce from Zermatt is easy going.",
                "bodyZh": "经过黑湖小教堂，登上山脊脚下，他们在东壁上搭起帐篷。克罗和小彼得·陶格瓦尔德先去探路，"
                          "兴奋地回来报告：从采尔马特看起来险峻的山脊，其实并不难走。",
            },
            {
                "at": "ridge",
                "timeEn": "14 July · 10:00", "timeZh": "7 月 14 日 · 10:00",
                "titleEn": "Up the ridge", "titleZh": "沿山脊而上",
                "bodyEn": "They leave at dawn. By 6:20 they are at 3,900 m; by ten, at 4,300 m. Above, the "
                          "ridge steepens, and they cross onto the north face for the last, hardest part.",
                "bodyZh": "他们黎明出发。6:20 到达海拔 3,900 米，十点前后到达 4,300 米。再往上山脊变陡，"
                          "他们转到北壁，攀登最后也是最难的一段。",
            },
            {
                "at": "summit",
                "timeEn": "14 July · 1:40 pm", "timeZh": "7 月 14 日 · 13:40",
                "titleEn": "The summit", "titleZh": "登顶",
                "bodyEn": "Croz and Whymper reach the top first. About 200 m below on the Italian ridge they "
                          "see Carrel's party, shout and throw stones to be seen. The Italians turn back. "
                          "Whymper's party stays an hour.",
                "bodyZh": "克罗和温珀最先登顶。他们看到卡雷尔的队伍正在下方约 200 米的意大利山脊上，"
                          "便大声呼喊、扔石头示意。意大利人随即折返。温珀一行在峰顶停留了一个小时。",
            },
            {
                "at": "fall",
                "timeEn": "14 July · afternoon", "timeZh": "7 月 14 日 · 下午",
                "titleEn": "The fall", "titleZh": "坠落",
                "bodyEn": "Roped together on the steep section, Hadow slips and knocks Croz off his feet. "
                          "Hudson and Douglas are pulled after them. The rope between Douglas and old Peter "
                          "Taugwalder, the weakest they had, breaks. Four men fall about 1,200 m to the "
                          "Matterhorn Glacier.",
                "bodyZh": "在陡峭路段上，绳队中的哈多失足，撞倒了克罗，哈德森和道格拉斯也被拖下。"
                          "道格拉斯与老彼得·陶格瓦尔德之间的绳子——他们最弱的一根——断了。"
                          "四人坠落约 1,200 米，落到马特洪冰川上。",
            },
            {
                "at": "evening",
                "timeEn": "14 July · 6 pm", "timeZh": "7 月 14 日 · 18:00",
                "titleEn": "Three on the ridge", "titleZh": "山脊上的三个人",
                "bodyEn": "Whymper and the two Taugwalders climb down in shock. Near six they see a fog-bow in "
                          "the sky, an arch with two crosses. Night stops them at 9:30 and they wait for "
                          "daylight on the ridge.",
                "bodyZh": "温珀和陶格瓦尔德父子惊魂未定地往下撤。六点前后，他们看到天空中出现一道雾虹，"
                          "带着两个十字。晚上 9:30 天色已黑，他们只能在山脊上等待天亮。",
            },
            {
                "at": "home",
                "timeEn": "15 July and after", "timeZh": "7 月 15 日及之后",
                "titleEn": "Afterwards", "titleZh": "此后",
                "bodyEn": "The three reach Zermatt that morning. Croz, Hadow and Hudson are recovered from the "
                          "glacier and buried in Zermatt; Douglas is never found. An inquiry finds no sign the "
                          "rope was cut. Carrel reaches the summit from Italy three days after Whymper.",
                "bodyZh": "当天上午三人回到采尔马特。克罗、哈多和哈德森的遗体从冰川上找回，安葬在采尔马特；"
                          "道格拉斯的遗体始终没有找到。调查没有发现绳子被割断的迹象。"
                          "温珀登顶三天后，卡雷尔从意大利一侧登上了峰顶。",
            },
        ],
        # Pins: (station or "glacier", from chapter index, kind "place" | "loss", en, zh).
        "pins": [
            ("summit", 0, "place", "Summit · 4,478 m", "峰顶 · 4,478 米"),
            ("camp", 1, "place", "Camp · 13 July", "营地 · 7 月 13 日"),
            ("fall", 4, "loss", "The fall", "坠落处"),
            ("glacier", 4, "loss", "Matterhorn Glacier", "马特洪冰川"),
        ],
        # The fall: from the "fall" station straight down the north face to this elevation.
        "fall": {"from": "fall", "toElevation": 3150, "fromChapter": 4},
        "sources": [
            "https://en.wikipedia.org/wiki/First_ascent_of_the_Matterhorn",
            "https://www.gutenberg.org/ebooks/41234",
        ],
    },
}
