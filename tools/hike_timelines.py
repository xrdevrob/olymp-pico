"""Timelines: a mountain's history as dated events on its map (catalogue `hike.story`, `timeline: true`).

A timeline is a story whose chapters are dated events, scrubbed through by year. Each event looks at a
place on the map (the party marker glides there), may add pins and draw routes (kept from then on),
and may show a picture: `image`, and `now` for a then/now pair. `place` names a milestone whose scene
shows how it looks today. Places and routes are built from the terrain by build_catalogue.py:
  * places: "summit", a milestone ("start" | "finish"), a WGS-84 point (lat, lon), or a point on a
    ridge at an elevation: ("ridge", name, metres);
  * routes: a ridge from the summit down to the elevation where it ends (traced along the line of
    least descent within a cone around its bearing), or a face line (straight down a bearing).
Copy is in our own words; facts are from `sources`, researched 2026-10-25. Claims we could not confirm
(how many attempts Whymper made, the Schmid brothers' journey) are left out.
"""

from __future__ import annotations

# Ridges and faces from the summit: bearing (degrees from north) and the elevation where they end.
MATTERHORN_RIDGES = {
    "hoernli": {"bearing": 60, "to": 3260},   # NE, to the Hörnli hut
    "lion": {"bearing": 245, "to": 3580},     # SW, to the Col du Lion
    "zmutt": {"bearing": 315, "to": 3300},    # NW
    "furggen": {"bearing": 110, "to": 3300},  # ESE, to the Furggjoch
}
MATTERHORN_FACES = {
    "north": {"bearing": 5, "from": 4400, "to": 2950},  # the north face, above the Matterhorn Glacier
}

TIMELINES = {
    "matterhorn-hoernliweg": {
        "id": "matterhorn-history",
        "titleEn": "The Matterhorn's story",
        "titleZh": "马特洪峰的故事",
        "creditEn": "From the histories of the Matterhorn and Whymper's Scrambles (1871)",
        "creditZh": "据马特洪峰史料及温珀《阿尔卑斯攀登记》（1871）改写",
        "ridges": MATTERHORN_RIDGES,
        "faces": MATTERHORN_FACES,
        "places": {
            "hut": (45.98208, 7.67708),       # Hörnli hut, 3,260 m
            "solvay": (45.97875, 7.66292),    # Solvay hut, 4,003 m
            "camp": ("ridge", "hoernli", 3380),
            "fall": ("ridge", "hoernli", 4300),
            "coq": ("ridge", "lion", 4030),   # the Carrels' high point, 1861
        },
        "events": [
            {
                "year": 1858, "place": "coq",
                "dateEn": "1857–1863", "dateZh": "1857–1863 年",
                "titleEn": "The unclimbed mountain",
                "image": ("matterhorn-whymper-theodul", "The Matterhorn from the Theodul Pass, engraved by Whymper", "温珀版画：从特奥杜尔山口望马特洪峰"), "titleZh": "无人登顶的山",
                "bodyEn": "By the 1860s nearly every great Alpine peak had been climbed, but not this one. From "
                          "Breuil on the Italian side, Jean-Antoine Carrel and his uncle try the south-west "
                          "ridge again and again, reaching 3,800 m in 1858 and 4,032 m in 1861.",
                "bodyZh": "到 19 世纪 60 年代，阿尔卑斯的大山几乎都已被登顶，唯独这一座例外。意大利一侧布勒伊的"
                          "让-安托万·卡雷尔和叔叔一次次尝试西南山脊，1858 年到达 3,800 米，1861 年到达 4,032 米。",
                "pins": [("coq", "place", "Carrels' high point · 1861", "卡雷尔最高点 · 1861")],
            },
            {
                "year": 1865, "place": "camp",
                "dateEn": "13 July 1865", "dateZh": "1865 年 7 月 13 日",
                "titleEn": "Whymper tries the Swiss side", "titleZh": "温珀转向瑞士一侧",
                "bodyEn": "Edward Whymper hears that Carrel is about to set out with an Italian party. He crosses "
                          "to Zermatt and tries the Hörnli ridge instead, which looks impossibly steep from "
                          "below. With six companions he camps on the ridge at about 3,380 m.",
                "bodyZh": "爱德华·温珀听说卡雷尔即将带领意大利队伍出发，于是翻山来到采尔马特，转而尝试从下面"
                          "看似无法攀登的霍恩利山脊。他和六名同伴在山脊约 3,380 米处宿营。",
                "pins": [("camp", "place", "Camp · 13 July", "营地 · 7 月 13 日")],
            },
            {
                "year": 1865, "place": "summit",
                "dateEn": "14 July 1865", "dateZh": "1865 年 7 月 14 日",
                "titleEn": "First on top",
                "image": ("matterhorn-dore-summit", "Arrival on the summit, by Gustave Doré, 1865", "抵达峰顶，古斯塔夫·多雷绘，1865 年"), "titleZh": "首次登顶",
                "bodyEn": "The ridge is easier than it looked. At 1:40 pm Whymper and Michel Croz reach the "
                          "summit, followed by the others. Far below on the Italian ridge, Carrel's party sees "
                          "them, and turns back.",
                "bodyZh": "山脊比看上去容易。下午一点四十分，温珀和米歇尔·克罗登上峰顶，其他人随后到达。"
                          "远在下方意大利山脊上的卡雷尔一行看到了他们，随即折返。",
                "routes": ["hoernli"],
                "pins": [("summit", "place", "Summit · 4,478 m", "峰顶 · 4,478 米")],
            },
            {
                "year": 1865, "place": "fall",
                "dateEn": "14 July 1865", "dateZh": "1865 年 7 月 14 日",
                "titleEn": "The fall",
                "image": ("matterhorn-dore-fall", "The fall, by Gustave Doré, 1865", "坠落，古斯塔夫·多雷绘，1865 年"), "titleZh": "坠落",
                "bodyEn": "On the way down, Hadow slips and knocks Croz off his feet; Hudson and Douglas are "
                          "pulled after them. The rope breaks. Four men fall down the north face to the "
                          "glacier. Whymper and the two Taugwalders survive.",
                "bodyZh": "下山途中，哈多失足撞倒了克罗，哈德森和道格拉斯也被拖下。绳子断了，四人沿北壁坠落到"
                          "冰川上。温珀和陶格瓦尔德父子幸存。",
                "routes": ["fall"],
                "pins": [("fall", "loss", "The fall", "坠落处"), ("glacier", "loss", "Matterhorn Glacier", "马特洪冰川")],
            },
            {
                "year": 1865, "place": "summit",
                "dateEn": "17 July 1865", "dateZh": "1865 年 7 月 17 日",
                "titleEn": "From Italy, three days later",
                "image": ("matterhorn-italian-1886", "The Italian side, photographed in 1886", "1886 年拍摄的意大利一侧"),
                "now_image": ("matterhorn-breuil-now", "The Italian side from Breuil today", "今天从布勒伊望意大利一侧"), "titleZh": "三天后，从意大利一侧",
                "bodyEn": "Carrel sets out again from Breuil, to show the Italian side can be climbed. With "
                          "Jean-Baptiste Bich he reaches the summit up the south-west ridge, now called the "
                          "Lion ridge.",
                "bodyZh": "卡雷尔再次从布勒伊出发，要证明意大利一侧同样可以登顶。他和让-巴蒂斯特·比什沿西南山脊"
                          "登上峰顶，这条山脊如今被称为狮子山脊。",
                "routes": ["lion"],
            },
            {
                "year": 1871, "place": "summit",
                "dateEn": "22 August 1871", "dateZh": "1871 年 8 月 22 日",
                "titleEn": "The first woman on top", "titleZh": "第一位登顶的女性",
                "bodyEn": "Lucy Walker reaches the summit by the Hörnli ridge, climbing in a white print dress. "
                          "A few weeks later her rival Meta Brevoort follows her.",
                "bodyZh": "露西·沃克身穿白色印花连衣裙，沿霍恩利山脊登上峰顶。几周后，她的对手梅塔·布雷沃特"
                          "也登上了峰顶。",
            },
            {
                "year": 1879, "place": ("ridge", "zmutt", 3900),
                "dateEn": "3 September 1879", "dateZh": "1879 年 9 月 3 日",
                "titleEn": "The Zmutt ridge",
                "image": ("matterhorn-mummery", "Albert Mummery climbing", "攀登中的艾伯特·马默里"),
                "now_image": ("matterhorn-zmutt-now", "The Zmutt ridge today", "今天的兹穆特山脊"), "titleZh": "兹穆特山脊",
                "bodyEn": "Albert Mummery and his guides climb the long north-west ridge, the most broken of "
                          "the four. Many climbers still call it the classic way up the mountain.",
                "bodyZh": "艾伯特·马默里和向导们登上了漫长的西北山脊，这是四条山脊中最为破碎的一条。许多登山者"
                          "至今仍认为它是登顶的经典路线。",
                "routes": ["zmutt"],
            },
            {
                "year": 1880, "place": "hut",
                "dateEn": "1880", "dateZh": "1880 年",
                "titleEn": "A hut at the foot of the ridge",
                "image": ("matterhorn-hoernli-hut", "The Hörnli hut today, with the ridge above it", "今天的霍恩利小屋，上方就是山脊"), "titleZh": "山脊脚下的小屋",
                "bodyEn": "The Swiss Alpine Club builds the first Hörnli hut at 3,260 m, close to where Whymper "
                          "camped: 17 beds for climbers starting up the ridge before dawn.",
                "bodyZh": "瑞士阿尔卑斯俱乐部在海拔 3,260 米处建起第一座霍恩利小屋，就在温珀当年宿营的地方"
                          "附近：17 张床位，供黎明前出发的登山者使用。",
                "pins": [("hut", "place", "Hörnli hut · 3,260 m", "霍恩利小屋 · 3,260 米")],
            },
            {
                "year": 1911, "place": ("ridge", "furggen", 3900),
                "dateEn": "9 September 1911", "dateZh": "1911 年 9 月 9 日",
                "titleEn": "The last ridge",
                "image": ("matterhorn-furggen", "The east and south faces, with the Furggen ridge between them", "东壁与南壁，中间是富尔根山脊"), "titleZh": "最后一条山脊",
                "bodyEn": "Mario Piacenza and his guides climb the Furggen ridge, the last of the four. Near the "
                          "top they go round its overhangs rather than over them.",
                "bodyZh": "马里奥·皮亚琴察和向导们登上了四条山脊中的最后一条——富尔根山脊。接近顶部时，他们"
                          "绕过而不是翻越了那里的悬岩。",
                "routes": ["furggen"],
            },
            {
                "year": 1917, "place": "solvay",
                "dateEn": "1917", "dateZh": "1917 年",
                "titleEn": "A shelter at 4,003 m",
                "image": ("matterhorn-solvay-1964", "Climbers at the Solvay hut, 1964", "1964 年，索尔维小屋前的登山者"),
                "now_image": ("matterhorn-solvay-now", "The Solvay hut seen from the Hörnli hut", "从霍恩利小屋望索尔维小屋"), "titleZh": "4,003 米的避难屋",
                "bodyEn": "The Solvay hut is built on the Hörnli ridge, paid for by the Belgian chemist Ernest "
                          "Solvay. It is for emergencies only, and still the highest hut of the Swiss Alpine "
                          "Club.",
                "bodyZh": "索尔维小屋建在霍恩利山脊上，由比利时化学家欧内斯特·索尔维出资。它只供紧急避难使用，"
                          "至今仍是瑞士阿尔卑斯俱乐部最高的小屋。",
                "pins": [("solvay", "place", "Solvay hut · 4,003 m", "索尔维小屋 · 4,003 米")],
            },
            {
                "year": 1931, "place": ("face", "north", 3700),
                "dateEn": "31 July 1931", "dateZh": "1931 年 7 月 31 日",
                "titleEn": "The north face",
                "image": ("matterhorn-north-face", "The north face", "北壁"), "titleZh": "北壁",
                "bodyEn": "Franz and Toni Schmid climb the 1,200 m north face, one of the great unsolved walls "
                          "of the Alps, known for falling rock and storms. They reach the summit the next "
                          "day.",
                "bodyZh": "弗朗茨和托尼·施密德兄弟攀登了高 1,200 米的北壁，这是阿尔卑斯最著名的未解难题之一，"
                          "以落石和风暴闻名。第二天，他们登上了峰顶。",
                "routes": ["north"],
            },
            {
                "year": 2015, "place": "hut", "now": True,
                "dateEn": "14 July 2015", "dateZh": "2015 年 7 月 14 日",
                "titleEn": "150 years",
                "image": ("matterhorn-2015", "Jets salute the 150th anniversary, July 2015", "2015 年 7 月，飞行表演队庆祝首登 150 周年"), "titleZh": "一百五十年",
                "bodyEn": "On the 150th anniversary of the first ascent, the rebuilt Hörnli hut opens. Most "
                          "climbers still start from here, by headlamp, up the ridge Whymper took.",
                "bodyZh": "首次登顶 150 周年之际，重建的霍恩利小屋落成。大多数登山者至今仍从这里出发，"
                          "戴着头灯，沿温珀走过的山脊而上。",
            },
            {
                "year": 2026, "place": "start", "today": True,
                "dateEn": "Today", "dateZh": "今天",
                "titleEn": "Walk it yourself",
                "image": ("matterhorn-photochrom", "The Matterhorn above Zermatt, a photochrom print of about 1895", "约 1895 年的彩色照相印刷：采尔马特上方的马特洪峰"),
                "now_image": ("matterhorn-riffelberg-now", "The Matterhorn from the Gornergrat railway today", "今天从戈尔内格拉特铁路望马特洪峰"), "titleZh": "亲自走一走",
                "bodyEn": "You don't need to climb to stand at the foot of it all. The trail from Schwarzsee to "
                          "the Hörnli hut climbs about 700 m to where the ridge begins.",
                "bodyZh": "不必登顶，也能站在这一切的起点。从黑湖到霍恩利小屋的步道，爬升约 700 米，"
                          "直到山脊开始的地方。",
            },
        ],
        "sources": [
            "https://en.wikipedia.org/wiki/Matterhorn",
            "https://en.wikipedia.org/wiki/First_ascent_of_the_Matterhorn",
            "https://en.wikipedia.org/wiki/H%C3%B6rnli_Hut",
            "https://en.wikipedia.org/wiki/Solvay_Hut",
            "https://www.gutenberg.org/ebooks/41234",
        ],
    },
}
