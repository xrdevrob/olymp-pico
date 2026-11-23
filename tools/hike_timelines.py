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
                "bodyZh": "弗朗茨和托尼·施密德兄弟攀登了高 1,200 米的北壁，这是当时阿尔卑斯尚未被攻克的大岩壁之一，"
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
    "eiger-trail": {
        "id": "eiger-history",
        "titleEn": "The Eiger's story",
        "titleZh": "艾格峰的故事",
        "creditEn": "From the histories of the Eiger and the Jungfrau Railway",
        "creditZh": "据艾格峰及少女峰铁路史料改写",
        "summit": (46.5776, 8.0053),
        "ridges": {
            "west": {"bearing": 265, "to": 2450},       # the west flank, the 1858 route
            "mittellegi": {"bearing": 60, "to": 3200},  # NE, the Mittellegi ridge, down past the hut (the tile ends soon after)
        },
        "faces": {
            "north": {"bearing": 330, "from": 3800, "to": 2200},  # the Nordwand
            "east": {"bearing": 110, "from": 3700, "to": 3000},
        },
        "places": {
            "hut": (46.58333, 8.0225),          # Mittellegi hut, 3,355 m
            "eigerwand": (46.58111, 8.00361),   # Eigerwand station, windows in the north face
            "bivouac": ("face", "north", 3300), # Death Bivouac, high on the face
            "kurz": ("face", "north", 2800),    # where the 1936 party was caught, above the railway's gallery
            "rockfall": ("face", "east", 3300),
        },
        "events": [
            {
                "year": 1858, "place": "summit",
                "dateEn": "11 August 1858", "dateZh": "1858 年 8 月 11 日",
                "titleEn": "First on top", "titleZh": "首次登顶",
                "image": ("eiger-wengernalp", "The Eiger and Mönch from the Wengernalp, about 1895", "约 1895 年从文根阿尔卑望艾格峰与僧侣峰"),
                "bodyEn": "The Irishman Charles Barrington and the Grindelwald guides Christian Almer and Peter "
                          "Bohren climb the west flank, close to the edge of the north face. The guides let "
                          "Barrington be first on the summit.",
                "bodyZh": "爱尔兰人查尔斯·巴林顿与格林德瓦向导克里斯蒂安·阿尔默和彼得·博伦沿西坡攀登，"
                          "一路紧贴北壁边缘。两位向导让巴林顿第一个登上峰顶。",
                "routes": ["west"],
            },
            {
                "year": 1898, "place": "start",
                "dateEn": "1898", "dateZh": "1898 年",
                "titleEn": "A railway into the mountain", "titleZh": "通往山体的铁路",
                "image": ("eiger-station-gletscher", "Eigergletscher station, about 1905", "约 1905 年的艾格冰川站"),
                "bodyEn": "The Jungfrau Railway opens as far as Eigergletscher, at the foot of the west flank. "
                          "From here it tunnels into the Eiger itself; in 1899 six workers are killed in an "
                          "explosion.",
                "bodyZh": "少女峰铁路通车至艾格冰川站，就在西坡脚下。铁路从这里开始钻入艾格峰山体；1899 年，"
                          "一次爆炸夺去了六名工人的生命。",
            },
            {
                "year": 1903, "place": "eigerwand",
                "dateEn": "28 June 1903", "dateZh": "1903 年 6 月 28 日",
                "titleEn": "Windows in the wall", "titleZh": "岩壁上的窗",
                "image": ("eiger-station-wand", "A gallery in the tunnel at Eigerwand station, about 1905", "约 1905 年艾格墙站的隧道通道"),
                "bodyEn": "Eigerwand station opens inside the north face, with windows cut through the rock. "
                          "The tunnel goes on to reach the Jungfraujoch in 1912, sixteen years after work "
                          "began.",
                "bodyZh": "艾格墙站在北壁内部开通，岩石上凿出了观景窗。隧道继续向前，于 1912 年抵达少女峰山口，"
                          "距开工已过去十六年。",
            },
            {
                "year": 1921, "place": ("ridge", "mittellegi", 3500),
                "dateEn": "10 September 1921", "dateZh": "1921 年 9 月 10 日",
                "titleEn": "The Mittellegi ridge", "titleZh": "米特尔莱吉山脊",
                "image": ("eiger-mittellegi-1921", "Brawand, Maki, Steuri and Amatter, 1921", "布拉万德、槙有恒、施托伊里与阿马特，1921 年"),
                "now_image": ("eiger-mittellegi-now", "The Mittellegi ridge today", "今天的米特尔莱吉山脊"),
                "bodyEn": "The long north-east ridge had only ever been climbed down, with ropes. The Japanese "
                          "climber Yuko Maki and the guides Fritz Amatter, Samuel Brawand and Fritz Steuri "
                          "make the first ascent.",
                "bodyZh": "这条漫长的东北山脊此前只被人借助绳索下降过。日本登山家槙有恒与向导弗里茨·阿马特、"
                          "萨穆埃尔·布拉万德和弗里茨·施托伊里首次从下往上登了上去。",
                "routes": ["mittellegi"],
            },
            {
                "year": 1924, "place": "hut",
                "dateEn": "1924", "dateZh": "1924 年",
                "titleEn": "Maki's hut", "titleZh": "槙有恒的小屋",
                "image": ("eiger-maki-1925", "Yuko Maki (Aritsune Maki) with Japanese climbers, 1925", "槙有恒与日本登山者，1925 年"),
                "bodyEn": "Maki pays for a hut on the ridge at 3,355 m to mark the climb. The Mittellegi hut is "
                          "still the highest hut in the canton of Bern.",
                "bodyZh": "槙有恒出资在山脊海拔 3,355 米处建了一座小屋，纪念这次攀登。米特尔莱吉小屋至今仍是"
                          "伯尔尼州海拔最高的小屋。",
            },
            {
                "year": 1935, "place": "bivouac",
                "dateEn": "August 1935", "dateZh": "1935 年 8 月",
                "titleEn": "The murderous wall", "titleZh": "杀人墙",
                "image": ("eiger-nordwand-1919", "The north face from the air, 1919", "1919 年从空中俯瞰北壁"),
                "bodyEn": "Max Sedlmayr and Karl Mehringer try the north face and are caught by a storm high on "
                          "the wall. A pilot later spots one of them frozen on a ledge now called Death "
                          "Bivouac. Since then more than sixty climbers have died on the face.",
                "bodyZh": "马克斯·塞德尔迈尔和卡尔·梅林格尝试攀登北壁，在高处遭遇风暴。后来一名飞行员发现其中"
                          "一人冻死在一处岩台上，那里如今被称为“死亡营地”。此后已有六十多名登山者丧生于北壁。",
            },
            {
                "year": 1936, "place": "kurz",
                "dateEn": "July 1936", "dateZh": "1936 年 7 月",
                "titleEn": "Toni Kurz", "titleZh": "托尼·库尔茨",
                "bodyEn": "Four young climbers retreat in a storm. Three are killed; Toni Kurz hangs on a rope "
                          "through the night. Rescuers reach the face through the railway tunnel but cannot "
                          "get to him, and he dies within sight of them.",
                "bodyZh": "四名年轻登山者在风暴中撤退，其中三人遇难；托尼·库尔茨悬在绳上熬过了一整夜。救援者从"
                          "铁路隧道到达岩壁，却无法够到他，他在众人眼前死去。",
            },
            {
                "year": 1938, "place": ("face", "north", 3600),
                "dateEn": "24 July 1938", "dateZh": "1938 年 7 月 24 日",
                "titleEn": "The north face", "titleZh": "北壁",
                "image": ("eiger-heckmair-route", "The 1938 route up the north face", "1938 年的北壁路线"),
                "bodyEn": "Anderl Heckmair, Ludwig Vörg, Heinrich Harrer and Fritz Kasparek reach the summit up "
                          "the north face, the last great problem of the Alps. Harrer later tells its story in "
                          "The White Spider.",
                "bodyZh": "安德尔·赫克迈尔、路德维希·弗尔格、海因里希·哈勒和弗里茨·卡斯帕雷克沿北壁登顶，"
                          "攻克了阿尔卑斯最后的难题。哈勒后来在《白蜘蛛》中讲述了这段经历。",
                "routes": ["north"],
            },
            {
                "year": 2006, "place": "rockfall",
                "dateEn": "July 2006", "dateZh": "2006 年 7 月",
                "titleEn": "The mountain moves", "titleZh": "山在移动",
                "image": ("eiger-rockfall-2006", "Rock falling from the east side, July 2006", "2006 年 7 月，东侧岩石崩落"),
                "bodyEn": "About 700,000 cubic metres of rock break away from the Eiger's east side and crash "
                          "down towards the glacier below.",
                "bodyZh": "约 70 万立方米的岩石从艾格峰东侧崩落，坠向下方的冰川。",
            },
            {
                "year": 2020, "place": "start",
                "dateEn": "5 December 2020", "dateZh": "2020 年 12 月 5 日",
                "titleEn": "The Eiger Express", "titleZh": "艾格快线",
                "image": ("eiger-express", "The Eiger Express beside the Eiger", "艾格峰旁的艾格快线"),
                "bodyEn": "A new gondola from Grindelwald reaches Eigergletscher, where the railway first stopped "
                          "in 1898. The trip to the Jungfraujoch is now much shorter.",
                "bodyZh": "一条新的缆车线路从格林德瓦直达艾格冰川站——正是 1898 年铁路最早的终点。如今前往"
                          "少女峰山口的时间大大缩短。",
            },
            {
                "year": 2026, "place": "finish", "today": True, "now": True,
                "dateEn": "Today", "dateZh": "今天",
                "titleEn": "Walk under the wall", "titleZh": "在岩壁下行走",
                "image": ("eiger-scheidegg-photochrom", "The Eiger and Mönch from Kleine Scheidegg, about 1895", "约 1895 年从小沙伊德格望艾格峰与僧侣峰"),
                "now_image": ("eiger-scheidegg-now", "The same view today", "今天的同一景色"),
                "bodyEn": "The Eiger Trail runs from Eigergletscher to Alpiglen along the foot of the north "
                          "face. Look up: everything in this story happened above you.",
                "bodyZh": "艾格步道从艾格冰川站沿北壁脚下通往阿尔皮格伦。抬头看：这个故事里的一切都发生在你的"
                          "头顶上方。",
            },
        ],
        "sources": [
            "https://en.wikipedia.org/wiki/Eiger",
            "https://en.wikipedia.org/wiki/North_face_of_the_Eiger",
            "https://en.wikipedia.org/wiki/Jungfrau_Railway",
            "https://en.wikipedia.org/wiki/Mittellegi_Hut",
            "https://en.wikipedia.org/wiki/Toni_Kurz",
            "https://en.wikipedia.org/wiki/Eiger_Express",
        ],
    },
    "rigi-kulm-kaltbad": {
        "id": "rigi-history",
        "titleEn": "The Rigi's story",
        "titleZh": "瑞吉山的故事",
        "creditEn": "From the histories of the Rigi, its railways and its hotels",
        "creditZh": "据瑞吉山及其铁路、酒店史料改写",
        "summit": (47.05671, 8.48531),
        "osm": "rigi-kulm-kaltbad",
        "places": {
            "kaltbad": (47.04449, 8.46690),
            "kloesterli": (47.04264, 8.48715),
            "kanzeli": (47.04574, 8.45563),
            "staffel": (47.0526, 8.4776),
            "lake": (47.0120, 8.4600),       # Lake Lucerne below Vitznau, off the map
            "vitznau": (47.0167, 8.4833),    # off the map: pinned at its edge
            "goldau": (47.0478, 8.5480),     # Arth-Goldau, off the map
        },
        "events": [
            {
                "year": 1479, "place": "summit",
                "dateEn": "1479", "dateZh": "1479 年",
                "titleEn": "Queen of the Mountains", "titleZh": "群山之后",
                "bodyEn": "The chronicler Albrecht von Bonstetten reads the mountain's name as Regina montium, "
                          "queen of the mountains. Standing alone between Lake Lucerne and Lake Zug, the Rigi "
                          "looks out over half of Switzerland.",
                "bodyZh": "编年史家阿尔布雷希特·冯·邦施泰滕将山名解读为 Regina montium——群山之后。瑞吉山独立"
                          "于琉森湖与楚格湖之间，可以眺望半个瑞士。",
            },
            {
                "year": 1585, "place": "kaltbad",
                "dateEn": "1585", "dateZh": "1585 年",
                "titleEn": "A healing spring", "titleZh": "疗愈之泉",
                "bodyEn": "A spring at Kaltbad, the cold bath, is said to heal; it is first mentioned in 1540. "
                          "In 1585 a chapel and a hermitage are built beside it, and the first visitors come "
                          "to bathe.",
                "bodyZh": "卡尔特巴德（意为“冷浴”）的泉水据说能治病，最早的记载见于 1540 年。1585 年，"
                          "泉边建起了礼拜堂和隐修所，第一批访客前来沐浴。",
                "image": ("rigi-felsenkapelle", "The rock chapel at Kaltbad today (built later, about 1779)", "今天卡尔特巴德的岩石礼拜堂（建于后来，约 1779 年）"),
            },
            {
                "year": 1689, "place": "kloesterli",
                "dateEn": "1689", "dateZh": "1689 年",
                "titleEn": "Pilgrims in the snow", "titleZh": "雪中朝圣",
                "bodyEn": "The pilgrimage chapel of Maria zum Schnee, Our Lady of the Snow, is consecrated at "
                          "Rigi Klösterli. Around 15,000 pilgrims a year climb to it.",
                "bodyZh": "“雪中圣母”朝圣礼拜堂在瑞吉克洛斯特利落成。每年约有一万五千名朝圣者登山前来。",
                "image": ("rigi-kloesterli-1818", "Maria zum Schnee, drawn by Hauser, 1818", "雪中圣母礼拜堂，豪泽绘，1818 年"),
                "now_image": ("rigi-kloesterli-now", "The chapel in winter today", "今天冬天的礼拜堂"),
            },
            {
                "year": 1775, "place": "summit",
                "dateEn": "1775", "dateZh": "1775 年",
                "titleEn": "Goethe on the summit", "titleZh": "歌德登顶",
                "bodyEn": "On his first journey through Switzerland, the young Goethe climbs the Rigi and writes "
                          "in his diary of the splendour of the world all around.",
                "bodyZh": "年轻的歌德第一次游历瑞士时登上瑞吉山，在日记中写下了四周世界的壮丽。",
            },
            {
                "year": 1816, "place": "summit",
                "dateEn": "6 August 1816", "dateZh": "1816 年 8 月 6 日",
                "titleEn": "An inn on the summit", "titleZh": "峰顶客栈",
                "bodyEn": "The first inn opens on Rigi Kulm, so that travellers can sleep at the top and be up "
                          "for the sunrise. Watching it from here becomes the thing to do on a Swiss tour.",
                "bodyZh": "瑞吉峰顶的第一家客栈开业，旅人可以在山顶过夜、早起看日出。在这里看日出从此成为"
                          "瑞士之旅的必备节目。",
                "image": ("rigi-staffel-1839", "Rigi Staffel, painted by J. H. Bleuler, 1839", "瑞吉施塔弗尔，J. H. 布洛伊勒绘，1839 年"),
            },
            {
                "year": 1842, "place": "lake",
                "dateEn": "1842", "dateZh": "1842 年",
                "titleEn": "Turner's Rigi", "titleZh": "透纳的瑞吉山",
                "bodyEn": "J. M. W. Turner paints the Rigi from across Lake Lucerne in three watercolours: in "
                          "the blue of morning, the dark before sunrise and the red of evening.",
                "bodyZh": "J. M. W. 透纳隔着琉森湖画下三幅瑞吉山水彩：清晨的蓝、日出前的暗与黄昏的红。",
                "image": ("rigi-turner-red", "The Red Rigi, J. M. W. Turner, 1842", "《红色瑞吉山》，J. M. W. 透纳，1842 年"),
                "now_image": ("rigi-turner-blue", "The Blue Rigi, J. M. W. Turner, 1842", "《蓝色瑞吉山》，J. M. W. 透纳，1842 年"),
            },
            {
                "year": 1868, "place": "kanzeli",
                "dateEn": "1868", "dateZh": "1868 年",
                "titleEn": "A queen at the Känzeli", "titleZh": "女王在坎策利",
                "bodyEn": "Queen Victoria spends the late summer in Lucerne and paints the Rigi from her "
                          "window. She is said to have ridden up on horseback to the Känzeli viewpoint.",
                "bodyZh": "维多利亚女王在琉森度过夏末，从窗口画下了瑞吉山。据说她曾骑马登上坎策利观景台。",
                "image": ("rigi-victoria-1868", "The Rigi from Lucerne, painted by Queen Victoria, 1868", "从琉森望瑞吉山，维多利亚女王绘，1868 年"),
            },
            {
                "year": 1871, "place": "vitznau",
                "dateEn": "21 May 1871", "dateZh": "1871 年 5 月 21 日",
                "titleEn": "A railway up a mountain", "titleZh": "登山铁路",
                "bodyEn": "The Rigi railway opens from Vitznau on the lake: the first mountain railway in "
                          "Europe, its steam engines climbing on a toothed rack. In 1873 it reaches the summit.",
                "bodyZh": "瑞吉铁路从湖畔的菲茨瑙开通，这是欧洲第一条登山铁路，蒸汽机车沿齿轨爬升。"
                          "1873 年，铁路通到了峰顶。",
                "routes": ["vitznau-rigi"],
                "image": ("rigi-vitznau-photochrom", "The railway at Vitznau, about 1895", "约 1895 年菲茨瑙的登山铁路"),
                "now_image": ("rigi-steam-now", "Steam locomotive 7 on the line today", "今天线路上的 7 号蒸汽机车"),
            },
            {
                "year": 1875, "place": "goldau",
                "dateEn": "4 June 1875", "dateZh": "1875 年 6 月 4 日",
                "titleEn": "A second railway", "titleZh": "第二条铁路",
                "bodyEn": "A rival line opens from Arth on the other side of the mountain, and three days later "
                          "a grand hotel on the summit. Rigi Kulm has become a small town of hotels.",
                "bodyZh": "一条竞争线路从山另一侧的阿尔特开通，三天后峰顶又开了一家大酒店。瑞吉峰顶俨然成了"
                          "一座酒店小镇。",
                "routes": ["arth-rigi"],
                "image": ("rigi-kulm-1880", "Rigi Kulm with both railways, oil sketch by J. H. Müller, about 1880", "两条铁路交汇的瑞吉峰顶，J. H. 米勒油画速写，约 1880 年"),
                "now_image": ("rigi-kulm-station-now", "Rigi Kulm station today, trains of both lines", "今天的瑞吉峰顶站，两条线路的列车"),
            },
            {
                "year": 1880, "place": "summit",
                "dateEn": "1880", "dateZh": "1880 年",
                "titleEn": "Mark Twain and the sunrise", "titleZh": "马克·吐温与日出",
                "bodyEn": "In A Tramp Abroad, Mark Twain climbs the Rigi to see the famous Alpine sunrise, the "
                          "object of the whole journey. In his telling, he sleeps through it.",
                "bodyZh": "在《浪迹海外》中，马克·吐温登上瑞吉山，专为一睹著名的阿尔卑斯日出。按他自己的说法，"
                          "他把日出睡过去了。",
                "image": ("rigi-kulm-photochrom", "The view of the Alps from Rigi Kulm, about 1895", "约 1895 年从瑞吉峰顶眺望阿尔卑斯"),
            },
            {
                "year": 1907, "place": "staffel",
                "dateEn": "1 May 1907", "dateZh": "1907 年 5 月 1 日",
                "titleEn": "Electric", "titleZh": "电气化",
                "bodyEn": "The Arth line becomes the first standard-gauge rack railway in the world to run on "
                          "electricity. The Vitznau line follows in 1937.",
                "bodyZh": "阿尔特线成为世界上第一条电气化的标准轨距齿轨铁路。菲茨瑙线于 1937 年跟进。",
                "image": ("rigi-electric", "An Arth–Rigi railcar near the summit", "峰顶附近的阿尔特—瑞吉电动车厢"),
            },
            {
                "year": 2012, "place": "kaltbad", "now": True,
                "dateEn": "2012", "dateZh": "2012 年",
                "titleEn": "Back to the bath", "titleZh": "重返浴场",
                "bodyEn": "Kaltbad, car-free, opens a mineral bath designed by Mario Botta, near the spring "
                          "where the Rigi's visitors first came to bathe.",
                "bodyZh": "无车的卡尔特巴德开设了由马里奥·博塔设计的矿物温泉浴场，就在瑞吉山最早的访客前来沐浴"
                          "的泉水附近。",
                "image": ("rigi-spa", "The mineral bath at Kaltbad in winter", "冬天的卡尔特巴德矿物温泉"),
            },
            {
                "year": 2026, "place": "start", "today": True,
                "dateEn": "Today", "dateZh": "今天",
                "titleEn": "Walk down from the summit", "titleZh": "从峰顶走下去",
                "bodyEn": "The trail runs from Rigi Kulm past Staffel and the Känzeli to Kaltbad, beside the "
                          "tracks of 1871, with the lakes and the Alps all around.",
                "bodyZh": "步道从瑞吉峰顶出发，经过施塔弗尔和坎策利，到达卡尔特巴德，一路与 1871 年的铁轨"
                          "相伴，四周是湖泊与阿尔卑斯群山。",
                "image": ("rigi-hotel-photochrom", "Hotel Rigi Kulm and the Alps, about 1895", "约 1895 年的瑞吉峰顶酒店与阿尔卑斯"),
                "now_image": ("rigi-hotel-now", "The hotel's restaurant on Rigi Kulm today", "今天瑞吉峰顶酒店的餐厅"),
            },
        ],
        "sources": [
            "https://en.wikipedia.org/wiki/Rigi",
            "https://de.wikipedia.org/wiki/Rigi",
            "https://en.wikipedia.org/wiki/Vitznau%E2%80%93Rigi_railway_line",
            "https://en.wikipedia.org/wiki/Arth%E2%80%93Rigi_railway_line",
            "https://en.wikipedia.org/wiki/Rigi_Kulm_Hotel",
            "https://en.wikisource.org/wiki/A_Tramp_Abroad/XXVIII",
        ],
    },
    "pilatus-tomlishorn": {
        "id": "pilatus-history",
        "titleEn": "Pilatus: dragons and railways",
        "titleZh": "皮拉图斯山：龙与铁路",
        "creditEn": "From the histories of Pilatus, its legends and its railway",
        "creditZh": "据皮拉图斯山及其传说、铁路史料改写",
        "summit": (46.97887, 8.25432),           # Pilatus Kulm, by the Esel
        "osm": "pilatus-tomlishorn",
        "places": {
            "lake": (46.97246, 8.20545),         # the Pilatussee on the Oberalp, off the map to the west
            "mittaggupfi": (46.9733, 8.2183),    # off the map, west
            "klimsen": (46.98325, 8.25012),      # Klimsenhorn saddle
            "tomlishorn": (46.97389, 8.24111),
            "alpnachstad": (46.95556, 8.27694),  # the railway's valley station, off the map
            "fraek": (46.98779, 8.24970),        # Fräkmüntegg, where the cableways change
        },
        "events": [
            {
                "year": 1387, "place": "lake",
                "dateEn": "1387", "dateZh": "1387 年",
                "titleEn": "A forbidden mountain", "titleZh": "禁山",
                "bodyEn": "Legend says Pontius Pilate's body lies in a small lake on the mountain, and that "
                          "disturbing it brings storms down on Lucerne. Climbing is forbidden: in 1387 six "
                          "clerics are jailed for trying.",
                "bodyZh": "传说本丢·彼拉多的遗体沉在山上的一个小湖里，惊扰它就会给琉森带来风暴。登山因此被禁止："
                          "1387 年，六名神职人员因试图登山而被投入监狱。",
                "image": ("pilatus-lake-1754", "The famous Pilate's lake and its surroundings, about 1754", "著名的彼拉多湖及其周边，约 1754 年"),
            },
            {
                "year": 1420, "place": "summit",
                "dateEn": "Summer 1420", "dateZh": "1420 年夏",
                "titleEn": "The dragon stone", "titleZh": "龙石",
                "bodyEn": "A farmer near Rothenburg tells of a fiery dragon flying to Pilatus and dropping a "
                          "stone. The dragon stone was kept as a healing stone; it is in Lucerne's natural "
                          "history museum today.",
                "bodyZh": "罗滕堡附近的一位农夫说，他看见一条火龙飞向皮拉图斯山，掉下了一块石头。这块龙石后来被"
                          "当作疗愈之石保存，如今收藏在琉森自然博物馆。",
                "image": ("pilatus-dragons-1661", "The dragons of Pilatus, drawn by J. L. Cysat, 1661", "皮拉图斯山的龙，J. L. 西扎特绘，1661 年"),
            },
            {
                "year": 1518, "place": "mittaggupfi",
                "dateEn": "1518", "dateZh": "1518 年",
                "titleEn": "With the council's leave", "titleZh": "获准登山",
                "bodyEn": "The scholar Joachim Vadian and his companions make one of the first recorded ascents, "
                          "with permission from Lucerne and an escort to keep them away from the lake.",
                "bodyZh": "学者约阿希姆·瓦迪安和同伴们完成了有记载的最早几次登山之一，事先获得琉森的许可，并有人"
                          "护送，以免他们靠近那个湖。",
                "image": ("pilatus-mittaggupfi", "The Mittaggüpfi above the Oberalp", "奥伯阿尔普上方的米塔格居普菲峰"),
            },
            {
                "year": 1555, "place": "summit",
                "dateEn": "20 August 1555", "dateZh": "1555 年 8 月 20 日",
                "titleEn": "A naturalist on top", "titleZh": "博物学家登顶",
                "bodyEn": "The Zurich naturalist Conrad Gessner reaches the summit and writes a book about the "
                          "mountain, one of the first written for the pleasure of climbing.",
                "bodyZh": "苏黎世博物学家康拉德·格斯纳登上峰顶，并为这座山写了一本书，这是最早为登山之乐而写的"
                          "书之一。",
                "image": ("pilatus-gessner", "Conrad Gessner, engraved by J. T. de Bry", "康拉德·格斯纳，J. T. 德布里版画"),
            },
            {
                "year": 1585, "place": "lake",
                "dateEn": "1585", "dateZh": "1585 年",
                "titleEn": "Testing the legend", "titleZh": "检验传说",
                "bodyEn": "Lucerne's town pastor and town clerk lead a party up to the lake. They throw stones "
                          "in and wade through it. No storm comes. In 1594 the lake is partly drained; it is a "
                          "bog today.",
                "bodyZh": "琉森的城市牧师和书记官带人上山来到湖边，往湖里扔石头、蹚水搅动。风暴并没有来。"
                          "1594 年，湖水被部分排干，如今那里是一片沼泽。",
                "image": ("pilatus-lake-1747", "Pilate's lake, 1747", "彼拉多湖，1747 年"),
                "now_image": ("pilatus-lake-now", "The site of the lake today", "今天的湖址"),
            },
            {
                "year": 1856, "place": "klimsen",
                "dateEn": "1856", "dateZh": "1856 年",
                "titleEn": "The first hotel", "titleZh": "第一家酒店",
                "bodyEn": "Kaspar Blättler builds a hotel and a chapel on the Klimsen saddle, the first building "
                          "for tourists on the mountain. In 1862 he lays the path up the Tomlishorn, with steps "
                          "and railings.",
                "bodyZh": "卡斯帕·布莱特勒在克利姆森鞍部建起一家酒店和一座礼拜堂，这是山上第一座为游客而建的"
                          "建筑。1862 年，他又修了通往通姆利斯峰的步道，配有台阶和栏杆。",
                "image": ("pilatus-klimsen-1966", "The Klimsen hotel in 1966, shortly before it was pulled down", "1966 年拆除前不久的克利姆森酒店"),
            },
            {
                "year": 1868, "place": "summit",
                "dateEn": "1868", "dateZh": "1868 年",
                "titleEn": "Queen Victoria", "titleZh": "维多利亚女王",
                "bodyEn": "The Hotel Bellevue has stood near the summit since 1860. According to its history, "
                          "Queen Victoria stays there with her entourage in 1868.",
                "bodyZh": "贝尔维尤酒店自 1860 年起就矗立在峰顶附近。据记载，维多利亚女王于 1868 年携随从在此"
                          "下榻。",
                "image": ("pilatus-bellevue-photochrom", "The summit and the old Hotel Bellevue, about 1895", "约 1895 年的峰顶与旧贝尔维尤酒店"),
            },
            {
                "year": 1889, "place": "alpnachstad",
                "dateEn": "4 June 1889", "dateZh": "1889 年 6 月 4 日",
                "titleEn": "The steepest railway", "titleZh": "最陡的铁路",
                "bodyEn": "The Pilatus railway opens from Alpnachstad: at up to 48 % the steepest rack railway "
                          "in the world, with a toothed rack of Eduard Locher's design. It runs on steam until "
                          "1937.",
                "bodyZh": "皮拉图斯铁路从阿尔卑纳赫施塔德开通，最大坡度达 48%，是世界上最陡的齿轨铁路，采用"
                          "爱德华·洛赫尔设计的齿轨。直到 1937 年，它一直由蒸汽驱动。",
                "routes": ["pilatus-railway"],
                "image": ("pilatus-steam-1889", "A steam railcar of the Pilatus railway, about 1889", "约 1889 年皮拉图斯铁路的蒸汽车厢"),
                "now_image": ("pilatus-railcar-now", "A new railcar on the line today", "今天线路上的新车厢"),
            },
            {
                "year": 1890, "place": "summit",
                "dateEn": "1890", "dateZh": "1890 年",
                "titleEn": "Hotel Pilatus-Kulm", "titleZh": "皮拉图斯峰顶酒店",
                "bodyEn": "A year after the railway, the Hotel Pilatus-Kulm opens at the top station, between the "
                          "Esel and the Oberhaupt.",
                "bodyZh": "铁路开通一年后，皮拉图斯峰顶酒店在终点站开业，位于埃泽尔峰与奥伯豪普特峰之间。",
                "image": ("pilatus-kulm-photochrom", "Pilatus Kulm and the Esel, about 1895", "约 1895 年的皮拉图斯峰顶与埃泽尔峰"),
                "now_image": ("pilatus-kulm-now", "The hotel and its terrace today", "今天的酒店与露台"),
            },
            {
                "year": 1956, "place": "fraek",
                "dateEn": "1956", "dateZh": "1956 年",
                "titleEn": "From Kriens by cable", "titleZh": "从克林斯乘缆车",
                "bodyEn": "A cableway from Fräkmüntegg to the summit joins the gondola up from Kriens, on the "
                          "edge of Lucerne. Pilatus can now be reached from the city without the railway.",
                "bodyZh": "一条从弗雷克明特格到峰顶的空中缆车，与从琉森近郊克林斯上山的吊厢缆车相连。从此，"
                          "不坐铁路也能从城里直达皮拉图斯山。",
                "routes": ["dragon-ride"],
                "image": ("pilatus-aerial-1964", "Pilatus Kulm and the Klimsenhorn from the air, 1964", "1964 年从空中俯瞰皮拉图斯峰顶与克利姆森峰"),
            },
            {
                "year": 2015, "place": "fraek",
                "dateEn": "April 2015", "dateZh": "2015 年 4 月",
                "titleEn": "The Dragon Ride", "titleZh": "飞龙缆车",
                "bodyEn": "A new cableway, named the Dragon Ride after the mountain's legends, replaces the one "
                          "from 1956 between Fräkmüntegg and the summit.",
                "bodyZh": "一条以山中传说命名为“飞龙”的新空中缆车，取代了 1956 年弗雷克明特格至峰顶的旧缆车。",
                "image": ("pilatus-dragon-ride", "The Dragon Ride arriving at the summit, 2015", "2015 年抵达峰顶的飞龙缆车"),
            },
            {
                "year": 2026, "place": "finish", "today": True, "now": True,
                "dateEn": "Today", "dateZh": "今天",
                "titleEn": "Walk to the Tomlishorn", "titleZh": "走向通姆利斯峰",
                "bodyEn": "From the summit station, the path runs along the ridge to the Tomlishorn, the "
                          "highest point of Pilatus, on the way Blättler laid out in 1862.",
                "bodyZh": "从峰顶站出发，步道沿山脊通往皮拉图斯山的最高点通姆利斯峰，走的正是布莱特勒 1862 年"
                          "修的路线。",
                "image": ("pilatus-tomlishorn-photochrom", "The Tomlishorn, about 1895", "约 1895 年的通姆利斯峰"),
                "now_image": ("pilatus-tomlishorn-now", "The Tomlishorn today", "今天的通姆利斯峰"),
            },
        ],
        "sources": [
            "https://de.wikipedia.org/wiki/Pilatus_(Bergmassiv)",
            "https://de.wikipedia.org/wiki/Pilatussee",
            "https://de.wikipedia.org/wiki/Luzerner_Drachenstein",
            "https://de.wikipedia.org/wiki/Tomlishorn",
            "https://de.wikipedia.org/wiki/Fr%C3%A4km%C3%BCntegg",
            "https://en.wikipedia.org/wiki/Pilatus_Railway",
        ],
    },
    "saentis-tierwis": {
        "id": "saentis-history",
        "titleEn": "Säntis: the weather mountain",
        "titleZh": "森蒂斯山：气象之山",
        "creditEn": "From the histories of the Säntis, its weather station and its cable car",
        "creditZh": "据森蒂斯山及其气象站、缆车史料改写",
        "summit": (47.2494, 9.3433),
        "osm": "saentis-tierwis",
        "places": {
            "valley": (47.2569, 9.3194),     # the cable car's valley station at Schwägalp
            "lisengrat": (47.2442, 9.3535),  # the ridge to the east, off the map
            "seealpsee": (47.2689, 9.4000),  # off the map, north-east
        },
        "events": [
            {
                "year": 1680, "place": "summit",
                "dateEn": "14 December 1680", "dateZh": "1680 年 12 月 14 日",
                "titleEn": "Up to see a comet", "titleZh": "登山看彗星",
                "bodyEn": "Two clergymen and a naturalist from Zurich climb the Säntis in midwinter with a guide "
                          "from Innerrhoden, to see a great comet from as high as they can.",
                "bodyZh": "两位神职人员和一位苏黎世博物学家在隆冬时节，由一名内阿彭策尔向导带领登上森蒂斯山，"
                          "只为在尽可能高的地方观看一颗大彗星。",
                "image": ("saentis-walser-1760", "The glacier on the High Säntis, after Gabriel Walser, 1760s", "高森蒂斯山上的冰川，仿加布里埃尔·瓦尔泽，18 世纪 60 年代"),
            },
            {
                "year": 1802, "place": "seealpsee",
                "dateEn": "1802", "dateZh": "1802 年",
                "titleEn": "A cairn on the top", "titleZh": "峰顶石堆",
                "bodyEn": "Friends of the mountain build a stone cairn on the summit. Painters of the time show "
                          "the Säntis rising above the Seealpsee in the valley below.",
                "bodyZh": "登山爱好者在峰顶垒起一座石堆。当时的画家描绘森蒂斯山耸立在山谷中的泽阿尔卑湖之上。",
                "image": ("saentis-seealpsee-1830", "The Seealpsee and the Säntis, about 1830", "约 1830 年的泽阿尔卑湖与森蒂斯山"),
            },
            {
                "year": 1832, "place": "summit",
                "dateEn": "4 July 1832", "dateZh": "1832 年 7 月 4 日",
                "titleEn": "Struck by lightning", "titleZh": "遭遇雷击",
                "bodyEn": "Surveying the summit for the first national map, the engineer Antoine-Joseph "
                          "Buchwalder and his assistant are struck by lightning. The assistant dies on the "
                          "spot.",
                "bodyZh": "为绘制第一版全国地图测量峰顶时，工程师安托万-约瑟夫·布赫瓦尔德和助手遭到雷击，"
                          "助手当场身亡。",
                "image": ("saentis-aerial-1919", "The summit and the Lisengrat from the air, 1919", "1919 年从空中俯瞰峰顶与利森格拉特"),
            },
            {
                "year": 1846, "place": "summit",
                "dateEn": "1846", "dateZh": "1846 年",
                "titleEn": "An inn at the top", "titleZh": "峰顶客栈",
                "bodyEn": "A wooden shack serving drinks has stood near the summit since 1842. In 1846 a solid "
                          "inn replaces it.",
                "bodyZh": "自 1842 年起，峰顶附近就有一间卖饮料的木板小屋。1846 年，一座坚固的客栈取而代之。",
                "image": ("saentis-inn-1895", "The inn and the weather station, 1895", "1895 年的客栈与气象站"),
            },
            {
                "year": 1882, "place": "summit",
                "dateEn": "1 September 1882", "dateZh": "1882 年 9 月 1 日",
                "titleEn": "A weather station", "titleZh": "气象站",
                "bodyEn": "A weather station starts work on the summit, staffed all year round. In 1887 a "
                          "solid observatory is opened next to it.",
                "bodyZh": "峰顶的气象站开始运行，全年有人值守。1887 年，旁边又建成了一座坚固的气象观测台。",
                "image": ("saentis-observatory-1895", "The observatory, 1895", "1895 年的气象观测台"),
            },
            {
                "year": 1905, "place": "summit",
                "dateEn": "January 1905", "dateZh": "1905 年 1 月",
                "titleEn": "Minus 32", "titleZh": "零下 32 度",
                "bodyEn": "The station measures −32 °C, the coldest it has ever recorded. Wind and frost coat "
                          "the buildings in thick ice.",
                "bodyZh": "气象站测得零下 32 摄氏度，是有记录以来的最低温度。风与霜在建筑上裹满了厚厚的冰。",
                "image": ("saentis-iced", "The inn and the iced-up weather station", "客栈与结满冰的气象站"),
            },
            {
                "year": 1922, "place": "summit",
                "dateEn": "21 February 1922", "dateZh": "1922 年 2 月 21 日",
                "titleEn": "The Säntis murder", "titleZh": "森蒂斯谋杀案",
                "bodyEn": "The weather observer Heinrich Haas and his wife Magdalena are shot at the station. "
                          "When the weather reports stop, a search party climbs up and finds them four days "
                          "later. The suspect takes his own life in March.",
                "bodyZh": "气象员海因里希·哈斯和妻子马格达莱娜在气象站遭枪杀。天气报告中断后，搜救队上山，四天后"
                          "发现了他们。嫌疑人于三月自杀。",
                "image": ("saentis-hotel-1925", "The inn and the weather station in the 1920s", "20 世纪 20 年代的客栈与气象站"),
            },
            {
                "year": 1935, "place": "valley",
                "dateEn": "1935", "dateZh": "1935 年",
                "titleEn": "The cable car", "titleZh": "空中缆车",
                "bodyEn": "A cable car from Schwägalp to the summit opens after two years of building. A climb "
                          "of hours becomes a ride of minutes.",
                "bodyZh": "历时两年修建，从施韦格阿尔卑到峰顶的空中缆车开通。原本数小时的攀登变成了几分钟的乘坐。",
                "routes": ["saentis-cable-car"],
                "image": ("saentis-cable-1935", "The cable car's top station, 1935", "1935 年的缆车山顶站"),
                "now_image": ("saentis-cable-now", "The cable car today", "今天的缆车"),
            },
            {
                "year": 1958, "place": "summit",
                "dateEn": "1958", "dateZh": "1958 年",
                "titleEn": "Television on the top", "titleZh": "峰顶电视塔",
                "bodyEn": "An 18 m transmitter tower is opened on the summit, bringing television and radio to "
                          "eastern Switzerland. Between 1968 and 1976 the cable car is rebuilt.",
                "bodyZh": "峰顶一座 18 米高的发射塔启用，为瑞士东部送去电视和广播信号。1968 至 1976 年间，"
                          "缆车被全部重建。",
                "image": ("saentis-tv-1958", "Television and radio antennas on the summit, 1958", "1958 年峰顶的电视和广播天线"),
            },
            {
                "year": 1998, "place": "summit",
                "dateEn": "1998", "dateZh": "1998 年",
                "titleEn": "A 123 m tower", "titleZh": "123 米高塔",
                "bodyEn": "The old mast comes down and a new tower, 123 m tall, takes its place. It is the "
                          "landmark you see on the Säntis from far across the lowlands.",
                "bodyZh": "旧天线塔被拆除，一座 123 米高的新塔取而代之。远在平原上望见的森蒂斯山地标，正是这座塔。",
                "image": ("saentis-tower", "The transmitter tower on the summit", "峰顶的发射塔"),
            },
            {
                "year": 1999, "place": "summit",
                "dateEn": "1999", "dateZh": "1999 年",
                "titleEn": "A year of records", "titleZh": "破纪录的一年",
                "bodyEn": "In April, 8.16 m of snow is measured below the summit, the deepest ever recorded in "
                          "Switzerland. On 26 December the storm Lothar blows at 230 km/h.",
                "bodyZh": "四月，峰顶下方测得 8.16 米积雪，为瑞士有记录以来最深。12 月 26 日，风暴“洛塔尔”"
                          "风速达到每小时 230 公里。",
                "image": ("saentis-old-station", "The old weather station under ice, 2013", "2013 年冰封的旧气象站"),
            },
            {
                "year": 2026, "place": "finish", "today": True, "now": True,
                "dateEn": "Today", "dateZh": "今天",
                "titleEn": "Walk up from Schwägalp", "titleZh": "从施韦格阿尔卑走上去",
                "bodyEn": "The trail climbs from Schwägalp past Tierwis to the summit, under the cable car. On a "
                          "clear day you can see six countries from the top.",
                "bodyZh": "步道从施韦格阿尔卑出发，经过蒂尔维斯，在缆车下方一路通往峰顶。天气晴朗时，从山顶"
                          "可以望见六个国家。",
                "image": ("saentis-lisengrat-1925", "The summit from the Lisengrat, 1920s", "20 世纪 20 年代从利森格拉特望峰顶"),
                "now_image": ("saentis-lisengrat-now", "The same view today", "今天的同一景色"),
            },
        ],
        "sources": [
            "https://de.wikipedia.org/wiki/S%C3%A4ntis",
            "https://de.wikipedia.org/wiki/Luftseilbahn_Schw%C3%A4galp%E2%80%93S%C3%A4ntis",
            "https://de.wikipedia.org/wiki/Sender_S%C3%A4ntis",
            "https://en.wikipedia.org/wiki/S%C3%A4ntis",
        ],
    },
    "taishan-red-gate": {
        "id": "taishan-history",
        "titleEn": "Taishan: the emperors' mountain",
        "titleZh": "泰山：帝王之山",
        "creditEn": "From the histories of Mount Tai and its feng and shan rites",
        "creditZh": "据泰山及封禅史料改写",
        "osm": "taishan-red-gate",
        "places": {
            "pine": ("trail", 1000),           # the Fifth Rank Pine, on the stairway
            "zhongtianmen": ("trail", 840),    # the Midway Gate to Heaven
            "southgate": (36.2554, 117.0983),  # the South Gate to Heaven
            "bixia": (36.2553, 117.1032),      # the Bixia Temple
            "moya": (36.2554, 117.1037),       # the Tang cliff inscription
            "daimiao": (36.195, 117.125),      # the Dai Temple in Tai'an, off the map to the south
        },
        "events": [
            {
                "year": -500, "place": "summit",
                "dateEn": "c. 500 BCE", "dateZh": "约公元前 500 年",
                "titleEn": "The Eastern Mountain", "titleZh": "东岳",
                "bodyEn": "Of China's Five Great Mountains, Taishan is the eastern one, where the sun rises. "
                          "Confucius, tradition says, climbed it and found the world small.",
                "bodyZh": "在中国五岳之中，泰山居东，是太阳升起的地方。相传孔子登泰山而小天下。",
                "image": ("taishan-massif-1913", "Taishan in colour, an autochrome by Stéphane Passet, 1913", "1913 年斯特凡·帕塞拍摄的泰山彩色照片"),
            },
            {
                "year": -219, "place": "summit",
                "dateEn": "219 BCE", "dateZh": "公元前 219 年",
                "titleEn": "The first emperor", "titleZh": "始皇帝",
                "bodyEn": "Qin Shi Huang, who has just united China, climbs to the summit to perform the feng "
                          "sacrifice to Heaven, and has the unity of his empire proclaimed in stone. Ten "
                          "characters of that stele survive in the Dai Temple.",
                "bodyZh": "刚刚统一中国的秦始皇登上泰山之巅举行封礼，并刻石昭告天下一统。这块刻石如今仅存十个字，"
                          "保存在岱庙。",
                "image": ("taishan-qin-stele", "The shelter of the Qin stele's fragments", "秦泰山刻石残石的碑亭"),
            },
            {
                "year": -219, "place": "pine",
                "dateEn": "219 BCE", "dateZh": "公元前 219 年",
                "titleEn": "The pine of the fifth rank", "titleZh": "五大夫松",
                "bodyEn": "On his way down, the emperor shelters from a storm under a pine and grants the tree "
                          "an official rank. Pines replanted about 250 years ago stand in its place.",
                "bodyZh": "下山途中，秦始皇在一棵松树下避雨，并封这棵树为五大夫。如今这里的松树是约二百五十年前"
                          "补种的。",
                "image": ("taishan-pine-1929", "The Fifth Rank Pine, 1929", "1929 年的五大夫松"),
                "now_image": ("taishan-pine-now", "The pines today", "今天的松树"),
            },
            {
                "year": -110, "place": "daimiao",
                "dateEn": "110 BCE", "dateZh": "公元前 110 年",
                "titleEn": "Emperor Wu of Han", "titleZh": "汉武帝",
                "bodyEn": "Emperor Wu of Han performs the rites in turn. Cypresses said to have been planted by "
                          "him still stand in the Dai Temple, at the foot of the mountain in Tai'an.",
                "bodyZh": "汉武帝也来到泰山封禅。相传他亲手栽下的柏树，至今仍挺立在山脚泰安城中的岱庙里。",
                "image": ("taishan-cypress-1929", "A Han cypress in the Dai Temple, 1929", "1929 年岱庙的汉柏"),
                "now_image": ("taishan-cypress-now", "The Han cypress courtyard today", "今天的汉柏院"),
            },
            {
                "year": 666, "place": "summit",
                "dateEn": "666", "dateZh": "666 年",
                "titleEn": "Envoys from many lands", "titleZh": "万国来朝",
                "bodyEn": "Emperor Gaozong of Tang climbs to perform the rites, accompanied by envoys from "
                          "many lands.",
                "bodyZh": "唐高宗登泰山封禅，各国使节随行。",
            },
            {
                "year": 726, "place": "moya",
                "dateEn": "726", "dateZh": "726 年",
                "titleEn": "Words in the cliff", "titleZh": "刻在崖壁上的文字",
                "bodyEn": "Emperor Xuanzong of Tang has his own account of the rites carved into the rock near "
                          "the summit, in characters filling a cliff 13.3 m high.",
                "bodyZh": "唐玄宗将自己撰写的《纪泰山铭》刻在峰顶附近的岩壁上，碑文高达 13.3 米。",
                "image": ("taishan-moya-1929", "Xuanzong's inscription, 1929", "1929 年的唐玄宗纪泰山铭"),
                "now_image": ("taishan-moya-now", "The inscription today", "今天的纪泰山铭"),
            },
            {
                "year": 736, "place": "zhongtianmen",
                "dateEn": "c. 736", "dateZh": "约 736 年",
                "titleEn": "The poet", "titleZh": "诗人",
                "bodyEn": "A young Du Fu, travelling in Shandong, looks up at the mountain and writes that one "
                          "day he will stand on top and see all other mountains below.",
                "bodyZh": "游历山东的青年杜甫仰望泰山，写下“会当凌绝顶，一览众山小”。",
            },
            {
                "year": 1008, "place": "bixia",
                "dateEn": "1008", "dateZh": "1008 年",
                "titleEn": "The goddess of the mountain", "titleZh": "泰山女神",
                "bodyEn": "Emperor Zhenzong of Song performs the rites. Legend says he found a statue of Bixia "
                          "Yuanjun on the summit; her temple, rebuilt in the Ming and Qing, is still the most "
                          "visited shrine on Taishan.",
                "bodyZh": "宋真宗来泰山封禅。传说他在峰顶发现了碧霞元君的神像；她的祠庙经明清多次重修，至今仍是"
                          "泰山香火最盛的地方。",
                "image": ("taishan-bixia-1913", "The Bixia Temple in colour, 1913", "1913 年的碧霞祠彩色照片"),
                "now_image": ("taishan-bixia-now", "The Bixia Temple today", "今天的碧霞祠"),
            },
            {
                "year": 1748, "place": "summit",
                "dateEn": "1748–1790", "dateZh": "1748–1790 年",
                "titleEn": "Qianlong's ten visits", "titleZh": "乾隆十度祭泰山",
                "bodyEn": "The Qianlong Emperor offers sacrifices at Taishan ten times. On the first visit his "
                          "mother climbs to the summit to worship the goddess. His court painters paint the "
                          "mountain's famous pine.",
                "bodyZh": "乾隆皇帝先后十次祭祀泰山。第一次时，他的母亲登上峰顶朝拜碧霞元君。宫廷画家还画下了"
                          "泰山著名的松树。",
                "image": ("taishan-pine-scroll", "The Fifth Rank Pine, by Zhang Ruoai of the Qianlong court", "《五大夫松图》，乾隆朝张若霭绘"),
            },
            {
                "year": 1907, "place": "southgate",
                "dateEn": "June 1907", "dateZh": "1907 年 6 月",
                "titleEn": "A scholar on the stairway", "titleZh": "石阶上的学者",
                "bodyEn": "The French scholar Édouard Chavannes climbs Taishan, photographing its temples and "
                          "steles for the first Western study of the mountain's cult, published in 1910.",
                "bodyZh": "法国学者沙畹登上泰山，拍摄庙宇与碑刻，写成西方第一部研究泰山信仰的专著，于 1910 年"
                          "出版。",
                "image": ("taishan-southgate-1929", "The South Gate to Heaven, 1929", "1929 年的南天门"),
                "now_image": ("taishan-southgate-now", "The South Gate to Heaven today", "今天的南天门"),
            },
            {
                "year": 1987, "place": "summit",
                "dateEn": "1987", "dateZh": "1987 年",
                "titleEn": "World Heritage", "titleZh": "世界遗产",
                "bodyEn": "Taishan is listed as a World Heritage site for both its culture and its nature, "
                          "among the first in China.",
                "bodyZh": "泰山因其文化与自然价值被列入世界遗产名录，是中国最早的世界遗产之一。",
                "image": ("taishan-summit-1929", "Jade Emperor Peak, 1929", "1929 年的玉皇顶"),
                "now_image": ("taishan-summit-now", "The summit rock in the Jade Emperor Temple today", "今天玉皇庙中的极顶石"),
            },
            {
                "year": 2026, "place": "start", "today": True, "now": True,
                "dateEn": "Today", "dateZh": "今天",
                "titleEn": "Climb the stairway", "titleZh": "登上石阶",
                "bodyEn": "About 6,600 steps lead from the Red Gate to the South Gate to Heaven. A cableway now "
                          "runs up from Zhongtianmen, but many still climb through the night for the sunrise.",
                "bodyZh": "从红门到南天门约有六千六百级石阶。如今从中天门有索道上山，但仍有许多人连夜登山看日出。",
                "routes": ["zhongtianmen-cableway"],
                "image": ("taishan-bends-1929", "The Eighteen Bends, 1929", "1929 年的十八盘"),
                "now_image": ("taishan-bends-now", "The Eighteen Bends today", "今天的十八盘"),
            },
        ],
        "sources": [
            "https://en.wikipedia.org/wiki/Mount_Tai",
            "https://en.wikipedia.org/wiki/Feng_Shan",
            "https://zh.wikipedia.org/wiki/%E5%B0%81%E7%A6%85",
            "https://zh.wikipedia.org/wiki/%E6%B3%B0%E5%B1%B1%E7%9F%B3%E5%88%BB",
            "https://zh.wikipedia.org/wiki/%E7%A7%A6%E6%B3%B0%E5%B1%B1%E5%88%BB%E7%9F%B3",
            "https://en.wikipedia.org/wiki/%C3%89douard_Chavannes",
            "https://en.wikipedia.org/wiki/Du_Fu",
        ],
    },
    "huashan-north-to-west-peak": {
        "id": "huashan-history",
        "titleEn": "Huashan: the steepest of the five",
        "titleZh": "华山：奇险天下第一山",
        "creditEn": "From the histories of Mount Hua, its temples and its Daoists",
        "creditZh": "据华山及其庙宇、道教史料改写",
        "osm": "huashan-north-to-west-peak",
        "places": {
            "temple": (34.5801, 110.1023),        # the Xiyue Temple at the foot, off the map to the north
            "ridge": ("milestone", "Green Dragon Ridge"),
            "southpeak": ("milestone", "South Peak"),
            "plankwalk": (34.47701, 110.07953),  # the Changkong plank walk on the South Peak's cliff
        },
        "events": [
            {
                "year": -134, "place": "temple",
                "dateEn": "134 BCE", "dateZh": "公元前 134 年",
                "titleEn": "A temple for the mountain", "titleZh": "为山而建的庙",
                "bodyEn": "Emperor Wu of Han builds a temple to the god of the mountain at its foot. From the "
                          "Han on, Huashan is honoured as the Western of China's Five Great Mountains.",
                "bodyZh": "汉武帝在山脚为华山之神建庙。自汉代起，华山被尊为五岳中的西岳。",
                "image": ("huashan-temple-1930", "The temple town at the foot of Huashan, 1930s", "20 世纪 30 年代华山脚下的庙镇"),
                "now_image": ("huashan-temple-now", "The Xiyue Temple today", "今天的西岳庙"),
            },
            {
                "year": 300, "place": "start",
                "dateEn": "3rd–4th century", "dateZh": "3 至 4 世纪",
                "titleEn": "A path up the gorge", "titleZh": "峪中开路",
                "bodyEn": "The first trail is cut up the Huashan gorge, and widened above all in the Tang. "
                          "For centuries it is the only way up: hence the old saying, 'Since ancient times, one "
                          "road up Huashan.'",
                "bodyZh": "最早的登山路沿华山峪开凿，此后主要在唐代拓宽。数百年间这是唯一的上山之路，于是有了"
                          "“自古华山一条路”的说法。",
            },
            {
                "year": 420, "place": "southpeak",
                "dateEn": "5th century", "dateZh": "5 世纪",
                "titleEn": "A Daoist hermit", "titleZh": "山中修道",
                "bodyEn": "Kou Qianzhi, later founder of the Northern Celestial Masters, trains as a hermit on "
                          "Huashan. The mountain becomes a home for hermits and Daoist temples.",
                "bodyZh": "后来创立北天师道的寇谦之曾在华山隐居修道。华山从此成为隐士与道观的栖居之所。",
            },
            {
                "year": 720, "place": "southpeak",
                "dateEn": "8th century", "dateZh": "8 世纪",
                "titleEn": "The Tang emperors' mountain", "titleZh": "唐室之山",
                "bodyEn": "Emperor Xuanzong of Tang names Huashan the sacred mountain of his family. Li Bai "
                          "writes of a giant who split the mountains apart and sent the waves roaring to the "
                          "eastern sea.",
                "bodyZh": "唐玄宗将华山定为唐朝皇室的本命山。李白写下“巨灵咆哮擘两山，洪波喷流射东海”。",
                "image": ("huashan-wanglu-1384", "Huashan, from Wang Lü's album, 1384", "王履《华山图册》，1384 年"),
            },
            {
                "year": 954, "place": "finish",
                "dateEn": "954–989", "dateZh": "954–989 年",
                "titleEn": "The sleeping hermit", "titleZh": "睡仙陈抟",
                "bodyEn": "The Daoist Chen Tuan lives on Huashan, spending his last years as a hermit on the West "
                          "Peak. He is remembered for sleeping for months at a time.",
                "bodyZh": "道士陈抟隐居华山，晚年在西峰修行。人们记得他一睡就是数月。",
                "image": ("huashan-chentuan", "Chen Tuan in a woodblock print, 1768", "1768 年木刻版画中的陈抟"),
                "now_image": ("huashan-westpeak", "The West Peak today", "今天的西峰"),
            },
            {
                "year": 1230, "place": "plankwalk",
                "dateEn": "13th century", "dateZh": "13 世纪",
                "titleEn": "The plank walk", "titleZh": "长空栈道",
                "bodyEn": "Followers of the Daoist master He Zhizhen are believed to have built the plank walk: "
                          "boards pinned to a sheer cliff on the South Peak. In the 1230s the Quanzhen school "
                          "takes over all the mountain's temples.",
                "bodyZh": "据信道士贺志真的弟子修建了长空栈道：钉在南峰绝壁上的木板路。13 世纪 30 年代，全真派"
                          "接管了山上所有的道观。",
                "image": ("huashan-plankwalk", "The plank walk, 2004", "2004 年的长空栈道"),
            },
            {
                "year": 1573, "place": "ridge",
                "dateEn": "1573", "dateZh": "1573 年",
                "titleEn": "The painters' Huashan", "titleZh": "画中华山",
                "bodyEn": "The painter Lu Zhi copies Wang Lü's famous album of Huashan, painted after Wang "
                          "climbed the mountain in 1383. Its narrow ridges and ladders look much as they do today.",
                "bodyZh": "画家陆治临摹王履的《华山图册》，那是王履 1383 年登华山后所作。画中的险脊与天梯，与今天"
                          "相差无几。",
                "image": ("huashan-luzhi-1573", "A leaf of Lu Zhi's Huashan album, 1573", "陆治《临王履华山图册》一页，1573 年"),
                "now_image": ("huashan-ridge-now", "Green Dragon Ridge today", "今天的苍龙岭"),
            },
            {
                "year": 1957, "place": "southpeak",
                "dateEn": "1957", "dateZh": "1957 年",
                "titleEn": "A contest of swords (fiction)", "titleZh": "华山论剑（小说）",
                "bodyEn": "Jin Yong's novel The Legend of the Condor Heroes begins appearing in 1957. Its sword "
                          "contest on the summit of Huashan, invented for the story, makes the mountain famous "
                          "across the Chinese-speaking world.",
                "bodyZh": "金庸的小说《射雕英雄传》于 1957 年开始连载。书中虚构的华山论剑，让华山名扬整个华语世界。",
            },
            {
                "year": 1982, "place": "start",
                "dateEn": "1982", "dateZh": "1982 年",
                "titleEn": "A national scenic area", "titleZh": "国家风景名胜区",
                "bodyEn": "Huashan is among the first national scenic areas of China. In the 1990s a cableway "
                          "reaches the North Peak, and in 1998 a new path opens around Green Dragon Ridge.",
                "bodyZh": "华山入选第一批国家重点风景名胜区。20 世纪 90 年代，索道通到北峰；1998 年，绕过苍龙岭的"
                          "新路开通。",
                "routes": ["north-cableway", "west-cableway"],
                "image": ("huashan-cableway", "The granite cliffs of Huashan", "华山的花岗岩峭壁"),
            },
            {
                "year": 2026, "place": "finish", "today": True, "now": True,
                "dateEn": "Today", "dateZh": "今天",
                "titleEn": "From the North Peak to the West", "titleZh": "从北峰到西峰",
                "bodyEn": "The trail climbs from the North Peak along Green Dragon Ridge, through the Golden "
                          "Lock Pass and over the South Peak, 2,155 m, to the West Peak, cut into steps all "
                          "the way.",
                "bodyZh": "步道从北峰出发，沿苍龙岭而上，穿过金锁关，越过海拔 2,155 米的南峰，到达西峰，一路都是"
                          "凿出的石阶。",
                "image": ("huashan-panorama", "Huashan from the North Peak", "从北峰望华山"),
            },
        ],
        "sources": [
            "https://en.wikipedia.org/wiki/Mount_Hua",
            "https://zh.wikipedia.org/wiki/%E5%8D%8E%E5%B1%B1",
            "https://zh.wikipedia.org/wiki/%E8%A5%BF%E5%B2%B3%E5%BA%99",
            "https://en.wikipedia.org/wiki/Chen_Tuan",
            "https://en.wikipedia.org/wiki/Chang_Kong_Cliff_Road",
            "https://en.wikipedia.org/wiki/The_Legend_of_the_Condor_Heroes",
        ],
    },
    "yulong-xueshan-spruce-meadow": {
        "id": "yulong-history",
        "titleEn": "Jade Dragon: the Naxi's sacred mountain",
        "titleZh": "玉龙雪山：纳西族的神山",
        "creditEn": "From the histories of Lijiang, the Naxi and the Jade Dragon Snow Mountain",
        "creditZh": "据丽江、纳西族及玉龙雪山史料改写",
        "osm": "yulong-xueshan-spruce-meadow",
        "places": {
            "baisha": (26.9572, 100.2150),     # Baisha, the old Naxi capital below the mountain, off the map
            "lijiang": (26.8667, 100.2333),    # Lijiang's old town, off the map to the south
            "shanzidou": (27.0983, 100.1750),  # the highest peak, 5,596 m
            "glacier": (27.1048, 100.1998),    # the glacier park, top of the cableway
        },
        "events": [
            {
                "year": 784, "place": "baisha",
                "dateEn": "784", "dateZh": "784 年",
                "titleEn": "The Northern Peak", "titleZh": "北岳",
                "bodyEn": "The Nanzhao king Yimouxun builds the Beiyue Temple below the mountain and names the "
                          "mountain the Northern Peak. To the Naxi it is the embodiment of their protector god, Sanduo.",
                "bodyZh": "南诏王异牟寻在山下修建北岳庙，将玉龙雪山封为“北岳”。在纳西人心中，这座山是守护神"
                          "三朵的化身。",
                "image": ("yulong-sanduo", "A statue of Sanduo at Black Dragon Pool", "黑龙潭的三朵神像"),
            },
            {
                "year": 1253, "place": "summit",
                "dateEn": "1253", "dateZh": "1253 年",
                "titleEn": "Kublai Khan's title", "titleZh": "忽必烈的封号",
                "bodyEn": "Lijiang submits to Kublai Khan as he marches on the Dali kingdom. He grants the "
                          "snow mountain an imperial title of its own.",
                "bodyZh": "忽必烈南征大理时，丽江归附。他为玉龙雪山加封了“大圣雪石北岳安邦景帝”的封号。",
                "image": ("yulong-peak-2006", "The Jade Dragon range above the plain", "平原上方的玉龙雪山"),
            },
            {
                "year": 1382, "place": "lijiang",
                "dateEn": "1382", "dateZh": "1382 年",
                "titleEn": "The Mu family", "titleZh": "木氏土司",
                "bodyEn": "The Mu family, Naxi chieftains under the Ming, build their residence in Lijiang. "
                          "For centuries they rule the valley below the mountain.",
                "bodyZh": "明代纳西族土司木氏在丽江修建木府。此后数百年，他们统治着雪山下的这片河谷。",
                "image": ("yulong-mu-zeng", "Mu Zeng, a Mu chieftain, as a monk, 17th century", "木氏土司木增的僧人像，17 世纪"),
            },
            {
                "year": 1922, "place": "baisha",
                "dateEn": "1922", "dateZh": "1922 年",
                "titleEn": "Joseph Rock arrives", "titleZh": "约瑟夫·洛克到来",
                "bodyEn": "The plant hunter Joseph Rock settles in the village of Nguluko at the foot of the "
                          "mountain. It is his base for the next 27 years, from which he collects plants on "
                          "its slopes.",
                "bodyZh": "植物猎人约瑟夫·洛克在雪山脚下的玉湖村定居。此后 27 年，这里一直是他的大本营，他从这里"
                          "上山采集植物。",
                "image": ("yulong-rock-primula", "One of Rock's plant photographs from Yunnan, 1922", "洛克在云南拍摄的植物照片之一，1922 年"),
                "now_image": ("yulong-rock-house", "Rock's former house today", "今天的洛克故居"),
            },
            {
                "year": 1924, "place": "baisha",
                "dateEn": "1924", "dateZh": "1924 年",
                "titleEn": "The Naxi in National Geographic", "titleZh": "纳西人登上《国家地理》",
                "bodyEn": "Rock's articles in National Geographic bring the Naxi and their mountain to readers "
                          "around the world. He sends back thousands of plant specimens.",
                "bodyZh": "洛克在《国家地理》上发表的文章，把纳西人和他们的雪山介绍给全世界的读者。他还寄回了"
                          "数以千计的植物标本。",
                "image": ("yulong-rock-specimen", "A saxifrage Rock collected on the snow range, 1922", "洛克在雪山采集的虎耳草标本，1922 年"),
            },
            {
                "year": 1938, "place": "shanzidou",
                "dateEn": "1938", "dateZh": "1938 年",
                "titleEn": "Turned back by the weather", "titleZh": "因天气折返",
                "bodyEn": "The Australian climber Marie Byles leads an expedition to the highest peak, "
                          "Shanzidou. Bad weather turns them back below the summit.",
                "bodyZh": "澳大利亚登山家玛丽·拜尔斯带队攀登主峰扇子陡，因天气恶劣在峰顶下方折返。",
                "image": ("yulong-range-2009", "The Jade Dragon range above Lijiang", "丽江城上方的玉龙雪山"),
            },
            {
                "year": 1987, "place": "shanzidou",
                "dateEn": "8 May 1987", "dateZh": "1987 年 5 月 8 日",
                "titleEn": "Climbed once", "titleZh": "仅有的一次登顶",
                "bodyEn": "Two American climbers report reaching the top of Shanzidou, 5,596 m, the only ascent "
                          "ever made. With no photo from the summit, some still doubt it.",
                "bodyZh": "两名美国登山者报告登上海拔 5,596 米的扇子陡，这是唯一的一次登顶。由于没有峰顶照片，"
                          "至今仍有人质疑。",
                "image": ("yulong-main-peak", "Shanzidou, the main peak", "主峰扇子陡"),
            },
            {
                "year": 1996, "place": "lijiang",
                "dateEn": "1996–1997", "dateZh": "1996–1997 年",
                "titleEn": "Earthquake and heritage", "titleZh": "地震与遗产",
                "bodyEn": "In February 1996 an earthquake strikes Lijiang and kills up to 322 people. The old town "
                          "is rebuilt, and in December 1997 it is listed as a World Heritage site.",
                "bodyZh": "1996 年 2 月，丽江发生地震，多达 322 人遇难。古城得以重建，并于 1997 年 12 月列入世界遗产"
                          "名录。",
                "image": ("yulong-old-town", "Lijiang's old town below the mountain", "雪山下的丽江古城"),
            },
            {
                "year": 2003, "place": "baisha",
                "dateEn": "2003", "dateZh": "2003 年",
                "titleEn": "Pictures for words", "titleZh": "以图为字",
                "bodyEn": "The manuscripts of the Naxi Dongba priests, written in pictographs, are added to "
                          "UNESCO's Memory of the World register.",
                "bodyZh": "纳西族东巴祭司以象形文字书写的东巴古籍，被列入联合国教科文组织《世界记忆名录》。",
                "image": ("yulong-dongba", "A Dongba scripture", "东巴经书"),
            },
            {
                "year": 2006, "place": "start",
                "dateEn": "2006", "dateZh": "2006 年",
                "titleEn": "A stage below the snow", "titleZh": "雪山下的舞台",
                "bodyEn": "Zhang Yimou's Impression Lijiang opens in an open-air theatre at the foot of the "
                          "mountain, with hundreds of local performers and the snow peaks as its backdrop.",
                "bodyZh": "张艺谋导演的《印象·丽江》在雪山脚下的露天剧场上演，数百名当地演员登台，雪峰就是天然的"
                          "背景。",
                "image": ("yulong-theatre", "The theatre below the mountain", "雪山下的剧场"),
            },
            {
                "year": 2007, "place": "glacier",
                "dateEn": "2007", "dateZh": "2007 年",
                "titleEn": "Up to the glaciers", "titleZh": "直上冰川",
                "bodyEn": "A cableway lifts visitors to 4,506 m, below the mountain's 19 glaciers. Their ice "
                          "covers 11.61 km² and has been shrinking as the climate warms.",
                "bodyZh": "索道把游客送上海拔 4,506 米，来到 19 条冰川脚下。冰川总面积 11.61 平方公里，随着气候"
                          "变暖正在退缩。",
                "routes": ["glacier-ropeway"],
                "image": ("yulong-glacier-2007", "The glacier park in November 2007", "2007 年 11 月的冰川公园"),
                "now_image": ("yulong-glacier-2023", "The glacier park in July 2023, in summer and without snow", "2023 年 7 月夏天无雪的冰川公园"),
            },
            {
                "year": 2026, "place": "start", "today": True,
                "dateEn": "Today", "dateZh": "今天",
                "titleEn": "Spruce Meadow", "titleZh": "云杉坪",
                "bodyEn": "A short ropeway rises to Spruce Meadow at 3,240 m, a clearing in the forest below the "
                          "peaks, where the boardwalk loops around the meadow.",
                "bodyZh": "一条短索道升至海拔 3,240 米的云杉坪，这是群峰之下林间的一片草甸，栈道环绕草甸一周。",
                "routes": ["spruce-meadow-ropeway"],
                "image": ("yulong-gondolas", "Gondolas on the mountain", "山上的缆车"),
            },
        ],
        "sources": [
            "https://en.wikipedia.org/wiki/Jade_Dragon_Snow_Mountain",
            "https://zh.wikipedia.org/wiki/%E7%8E%89%E9%BE%99%E9%9B%AA%E5%B1%B1",
            "https://zh.wikipedia.org/wiki/%E7%8E%89%E9%BE%99%E7%BA%B3%E8%A5%BF%E6%97%8F%E8%87%AA%E6%B2%BB%E5%8E%BF",
            "https://en.wikipedia.org/wiki/Joseph_Rock",
            "https://en.wikipedia.org/wiki/Lijiang",
            "https://en.wikipedia.org/wiki/1996_Lijiang_earthquake",
            "https://en.wikipedia.org/wiki/Old_Town_of_Lijiang",
        ],
    },
    "huangshan-front-mountain": {
        "id": "huangshan-history",
        "titleEn": "Huangshan: the painters' mountain",
        "titleZh": "黄山：画家之山",
        "creditEn": "From the histories of Huangshan, its temples, travellers and painters",
        "creditZh": "据黄山及其寺院、旅人与画家史料改写",
        "osm": "huangshan-front-mountain",
        "places": {
            "lotus": (30.141, 118.169),          # Lotus Peak, 1,864 m, the highest
            "yuping": ("milestone", "Yuping"),   # Yuping Tower, by the Welcoming-Guest Pine and Tiandu Peak
            "yungu": (30.1238, 118.1888),        # Yungu Temple, foot of the eastern steps
            "tangkou": (30.0811, 118.1859),      # Tangkou, the town at the foot, off the map
        },
        "events": [
            {
                "year": 747, "place": "summit",
                "dateEn": "747", "dateZh": "747 年",
                "titleEn": "The Yellow Mountain", "titleZh": "黄山得名",
                "bodyEn": "By imperial decree the mountain, until then called Yishan, is renamed Huangshan: "
                          "after the Yellow Emperor, who in Daoist legend made elixirs here.",
                "bodyZh": "唐玄宗崇信道教，于天宝六年下诏，将原名黟山的这座山改名为黄山，以纪念传说中在此炼丹的"
                          "黄帝。",
                "image": ("huangshan-peaks", "The granite peaks of Huangshan", "黄山的花岗岩群峰"),
            },
            {
                "year": 1268, "place": "lotus",
                "dateEn": "1268", "dateZh": "1268 年",
                "titleEn": "The first on Lotus Peak", "titleZh": "首登莲花峰",
                "bodyEn": "Three men, Wu Longhan, Bao Yunlong and Song Fuyi, make the first recorded climb of "
                          "Lotus Peak, at 1,864 m the highest point of Huangshan.",
                "bodyZh": "吴龙翰、鲍云龙、宋复一三人首次有记载地登上莲花峰，海拔 1,864 米，是黄山最高峰。",
                "image": ("huangshan-meiqing-lotus", "Lotus Peak, painted by Mei Qing, 17th century", "梅清《莲花峰图》，17 世纪"),
                "now_image": ("huangshan-lotus-now", "Lotus Peak today", "今天的莲花峰"),
            },
            {
                "year": 1606, "place": "start",
                "dateEn": "1606", "dateZh": "1606 年",
                "titleEn": "A monk opens the mountain", "titleZh": "普门开山",
                "bodyEn": "Led by a dream, the monk Pumen comes to Huangshan, builds the temple at Ciguang and "
                          "others higher up, and opens four trails. In 1610 the emperor names his temple.",
                "bodyZh": "普门禅师感梦入黄山，修建了慈光寺和山上多座寺院，并开辟了四条登山道。1610 年，皇帝为"
                          "他的寺院赐名“护国慈光寺”。",
                "image": ("huangshan-ciguang", "Ciguang Pavilion today", "今天的慈光阁"),
            },
            {
                "year": 1618, "place": "lotus",
                "dateEn": "1616 and 1618", "dateZh": "1616 年、1618 年",
                "titleEn": "Xu Xiake", "titleZh": "徐霞客",
                "bodyEn": "The great traveller Xu Xiake climbs Huangshan twice and names Lotus Peak the first "
                          "of its peaks. Tradition gives him the saying: back from Huangshan, you need see no "
                          "other mountains.",
                "bodyZh": "大旅行家徐霞客两游黄山，确定莲花峰为黄山三大主峰之首。“五岳归来不看山，黄山归来不看岳”"
                          "的说法流传至今。",
                "image": ("huangshan-xuxiake", "A statue of Xu Xiake on Huangshan", "黄山上的徐霞客雕像"),
            },
            {
                "year": 1660, "place": "yuping",
                "dateEn": "17th century", "dateZh": "17 世纪",
                "titleEn": "The Huangshan school", "titleZh": "黄山画派",
                "bodyEn": "Painters such as Hongren, Mei Qing and Shitao paint the mountain again and again, "
                          "its pines and its peaks in the clouds. Shitao is the first to paint all 72 of them.",
                "bodyZh": "渐江（弘仁）、梅清、石涛等画家一再描绘黄山的奇松与云中群峰。石涛更是第一次把黄山 72 峰"
                          "全部入画。",
                "image": ("huangshan-shitao", "Thirty-six Peaks of Mount Huang Recollected, Shitao, about 1705", "石涛《黄山三十六峰意图》，约 1705 年"),
                "now_image": ("huangshan-zheng-min", "Eight Views of the Yellow Mountains, Zheng Min, 1681", "郑旼《黄山八景》，1681 年"),
            },
            {
                "year": 1767, "place": "yungu",
                "dateEn": "1767", "dateZh": "1767 年",
                "titleEn": "The emperor's road", "titleZh": "乾隆御道",
                "bodyEn": "A stone path is laid up the mountain from Yungu Temple, still known as the Qianlong "
                          "imperial road. Most of the steps walked today were built in the 1930s.",
                "bodyZh": "从云谷寺上山的石板古道修成，俗称“乾隆御道”。今天走的大部分台阶建于 20 世纪 30 年代。",
                "image": ("huangshan-steps", "Steep steps on Huangshan", "黄山陡峭的台阶"),
            },
            {
                "year": 1937, "place": "yuping",
                "dateEn": "1937", "dateZh": "1937 年",
                "titleEn": "A stairway to the Celestial Capital", "titleZh": "天都峰天梯",
                "bodyEn": "A stairway of 1,564 steps is cut up the Celestial Capital Peak, one of the three main "
                          "peaks, rising beside the Welcoming-Guest Pine.",
                "bodyZh": "天都峰上开凿出 1,564 级石阶。天都峰是黄山三大主峰之一，就耸立在迎客松旁。",
                "image": ("huangshan-steps-heaven", "The steps up the Celestial Capital Peak", "天都峰的石阶"),
                "now_image": ("huangshan-pine", "The Welcoming-Guest Pine", "迎客松"),
            },
            {
                "year": 1955, "place": "finish",
                "dateEn": "1955", "dateZh": "1955 年",
                "titleEn": "A weather station", "titleZh": "气象站",
                "bodyEn": "A weather station is built on the Bright Summit, where Pumen's Great Compassion "
                          "Temple once stood.",
                "bodyZh": "黄山气象站在光明顶建成，那里曾是普门禅师所建大悲院的旧址。",
                "image": ("huangshan-weather", "The weather station on the Bright Summit", "光明顶上的气象站"),
            },
            {
                "year": 1979, "place": "tangkou",
                "dateEn": "July 1979", "dateZh": "1979 年 7 月",
                "titleEn": "Opened to the world", "titleZh": "向世界敞开",
                "bodyEn": "Deng Xiaoping climbs Huangshan and calls it a fine place to develop tourism. Through "
                          "the 1980s visitors come in their millions.",
                "bodyZh": "邓小平游览黄山，说“这里是发展旅游的好地方”。整个 80 年代，数以百万计的游客涌来。",
                "image": ("huangshan-pine-1935", "Strange Pine in the Yellow Mountain, Zhang Shanzi, 1935", "张善子《黄山奇松图》，1935 年"),
            },
            {
                "year": 1990, "place": "summit",
                "dateEn": "December 1990", "dateZh": "1990 年 12 月",
                "titleEn": "World Heritage", "titleZh": "世界遗产",
                "bodyEn": "Huangshan is listed as a World Heritage site for both its culture and its nature. "
                          "In 2004 it becomes one of the first Global Geoparks.",
                "bodyZh": "黄山作为文化与自然双重遗产列入世界遗产名录。2004 年，它入选首批世界地质公园。",
                "image": ("huangshan-clouds", "A sea of clouds below the peaks", "群峰下的云海"),
            },
            {
                "year": 2026, "place": "start", "today": True, "now": True,
                "dateEn": "Today", "dateZh": "今天",
                "titleEn": "The front mountain trail", "titleZh": "前山步道",
                "bodyEn": "The trail climbs from Ciguang Pavilion past the Welcoming-Guest Pine at Yuping Tower "
                          "and below Lotus Peak to the Bright Summit. Cableways now run up both sides.",
                "bodyZh": "步道从慈光阁出发，经过玉屏楼前的迎客松，从莲花峰下走到光明顶。如今两侧都有索道上山。",
                "routes": ["yuping-cableway", "yungu-cableway"],
                "image": ("huangshan-lotus-yuping", "Lotus Peak and Yuping Peak, 2018", "莲花峰与玉屏峰，2018 年"),
            },
        ],
        "sources": [
            "https://en.wikipedia.org/wiki/Huangshan",
            "https://zh.wikipedia.org/wiki/%E9%BB%84%E5%B1%B1",
            "https://zh.wikipedia.org/wiki/%E8%8E%B2%E8%8A%B1%E5%B3%B0",
            "https://zh.wikipedia.org/wiki/%E6%85%88%E5%85%89%E9%98%81",
            "https://zh.wikipedia.org/wiki/%E5%BE%90%E9%9C%9E%E5%AE%A2%E6%B8%B8%E8%AE%B0",
            "https://zh.wikipedia.org/wiki/%E5%A4%A9%E9%83%BD%E5%B3%B0",
        ],
    },
    "emeishan-golden-summit": {
        "id": "emeishan-history",
        "titleEn": "Emeishan: the mountain of Puxian",
        "titleZh": "峨眉山：普贤道场",
        "creditEn": "From the histories of Mount Emei and its temples",
        "creditZh": "据峨眉山及其寺院史料改写",
        "osm": "emeishan-golden-summit",
        "places": {
            "jinding": (29.52567, 103.336802),  # the Golden Summit, 3,077 m
            "wannian": (29.584386, 103.390953), # Wannian Temple, off the map below
            "baoguo": (29.574399, 103.449944),  # Baoguo Temple at the foot, off the map
            "leshan": (29.5447, 103.7733),      # the Leshan Giant Buddha, far to the east
        },
        "events": [
            {
                "year": 100, "place": "summit",
                "dateEn": "1st century", "dateZh": "1 世纪",
                "titleEn": "A first temple", "titleZh": "最早的寺院",
                "bodyEn": "Tradition holds that the first Buddhist temple in China was built on Mount Emei. It "
                          "becomes one of the Four Sacred Mountains of Chinese Buddhism.",
                "bodyZh": "相传中国第一座佛教寺院就建在峨眉山上。峨眉山后来成为中国佛教四大名山之一。",
                "image": ("emei-scenic", "A pavilion on Mount Emei", "峨眉山上的亭阁"),
            },
            {
                "year": 400, "place": "wannian",
                "dateEn": "397–401", "dateZh": "397–401 年",
                "titleEn": "The temple of Puxian", "titleZh": "普贤寺",
                "bodyEn": "The monk Huichi founds a temple first named for Puxian, the bodhisattva of practice. "
                          "Emei becomes his mountain; the temple is known today as Wannian.",
                "bodyZh": "慧持入蜀建寺，初名普贤寺。峨眉山从此成为普贤菩萨的道场；这座寺院今天名为万年寺。",
                "image": ("emei-wannian", "Wannian Temple today", "今天的万年寺"),
            },
            {
                "year": 713, "place": "leshan",
                "dateEn": "713–803", "dateZh": "713–803 年",
                "titleEn": "The Giant Buddha", "titleZh": "乐山大佛",
                "bodyEn": "Below the mountain, the monk Hai Tong begins carving a Buddha 71 m tall into the "
                          "cliff where three rivers meet. His disciples finish it in 803.",
                "bodyZh": "在山下三江汇流处，海通和尚开始在崖壁上开凿一尊高 71 米的大佛，他的弟子于 803 年完工。",
                "image": ("emei-leshan-1935", "The Giant Buddha's cliff, 1935", "1935 年的乐山大佛崖"),
                "now_image": ("emei-leshan-now", "The Giant Buddha today", "今天的乐山大佛"),
            },
            {
                "year": 725, "place": "wannian",
                "dateEn": "8th century", "dateZh": "8 世纪",
                "titleEn": "The Emei moon", "titleZh": "峨眉山月",
                "bodyEn": "The young Li Bai stays at the temple and writes of the half-moon over Mount Emei in "
                          "autumn, its light flowing down the river.",
                "bodyZh": "青年李白在寺中留宿，写下“峨眉山月半轮秋，影入平羌江水流”。",
                "image": ("emei-libai", "Li Bai Strolling, Liang Kai, 13th century", "梁楷《李白行吟图》，13 世纪"),
            },
            {
                "year": 980, "place": "wannian",
                "dateEn": "980", "dateZh": "980 年",
                "titleEn": "Puxian on his elephant", "titleZh": "白象上的普贤",
                "bodyEn": "A bronze Puxian on a white elephant, 7.35 m tall, is cast for the temple. It still "
                          "stands there, more than a thousand years later.",
                "bodyZh": "寺中铸造了一尊高 7.35 米、骑白象的普贤铜像。一千多年后，它仍矗立在那里。",
                "image": ("emei-puxian-980", "Bronze and iron statues in Wannian Temple today", "今天万年寺中的铜铁佛像"),
            },
            {
                "year": 1177, "place": "jinding",
                "dateEn": "Song dynasty", "dateZh": "宋代",
                "titleEn": "The Buddha's light", "titleZh": "佛光",
                "bodyEn": "The poet Fan Chengda describes the Buddha's light: a rainbow halo around your own "
                          "shadow on the clouds below the summit. Clouds, he writes, always come first.",
                "bodyZh": "诗人范成大记下了峰顶的佛光：映在下方云海上、环绕自己身影的彩色光环。他写道：“凡佛光欲现，"
                          "必先布云。”",
                "image": ("emei-sunrise", "Sunrise over the sea of clouds", "云海日出"),
            },
            {
                "year": 1377, "place": "jinding",
                "dateEn": "1377", "dateZh": "1377 年",
                "titleEn": "A temple on the Golden Summit", "titleZh": "金顶华藏寺",
                "bodyEn": "Huazang Temple is built on the Golden Summit, 3,077 m up. It burns and is rebuilt "
                          "many times over the centuries.",
                "bodyZh": "华藏寺建在海拔 3,077 米的金顶上。数百年间，它多次毁于火灾又多次重建。",
                "image": ("emei-jinding-1935", "The Golden Summit, 1935", "1935 年的金顶"),
                "now_image": ("emei-jinding-now", "The Golden Summit today", "今天的金顶"),
            },
            {
                "year": 1600, "place": "wannian",
                "dateEn": "1600", "dateZh": "1600 年",
                "titleEn": "A hall without beams", "titleZh": "无梁砖殿",
                "bodyEn": "The Wanli Emperor builds a brick hall without wooden beams at Wannian Temple, for his "
                          "mother's birthday. When fire destroys the temple a year later, the hall survives.",
                "bodyZh": "万历皇帝为母亲祝寿，在万年寺建起一座不用木梁的砖殿。次年寺院遭火灾，砖殿得以幸存。",
                "image": ("emei-brick-1935", "The Beamless Brick Hall, 1935", "1935 年的无梁砖殿"),
                "now_image": ("emei-brick-now", "The Beamless Brick Hall today", "今天的无梁砖殿"),
            },
            {
                "year": 1650, "place": "start",
                "dateEn": "16th–17th century", "dateZh": "16–17 世纪",
                "titleEn": "Monks who fight", "titleZh": "习武的僧人",
                "bodyEn": "Writings from the 16th and 17th centuries mention martial arts practised in the "
                          "monasteries of Mount Emei; Emei boxing becomes one of the traditions of Chinese martial arts.",
                "bodyZh": "16、17 世纪的文献提到峨眉山寺院中的僧人习武，这是中国武术的传统之一。",
                "image": ("emei-steps-1935", "The ninety-nine bends of stone steps, 1935", "1935 年的九十九道拐石阶"),
            },
            {
                "year": 1703, "place": "baoguo",
                "dateEn": "1703", "dateZh": "1703 年",
                "titleEn": "Baoguo Temple", "titleZh": "报国寺",
                "bodyEn": "The Kangxi Emperor names the temple at the foot of the mountain Baoguo Temple. It "
                          "is where most pilgrims begin the climb.",
                "bodyZh": "康熙皇帝为山脚下的寺院赐名报国寺。大多数朝山者从这里开始登山。",
                "image": ("emei-baoguo", "Baoguo Temple today", "今天的报国寺"),
            },
            {
                "year": 1972, "place": "jinding",
                "dateEn": "8 April 1972", "dateZh": "1972 年 4 月 8 日",
                "titleEn": "Fire on the summit", "titleZh": "金顶大火",
                "bodyEn": "A fire caused by a power generator engulfs the wooden temple on the Golden Summit "
                          "and burns for two days.",
                "bodyZh": "一台发电机引发的大火吞没了金顶上的木结构寺庙，燃烧了两天。",
                "image": ("emei-stele-1935", "The Golden Summit's bronze stele, 1935", "1935 年金顶的铜碑"),
            },
            {
                "year": 1996, "place": "summit",
                "dateEn": "1996", "dateZh": "1996 年",
                "titleEn": "World Heritage", "titleZh": "世界遗产",
                "bodyEn": "Mount Emei and the Leshan Giant Buddha are listed together as a World Heritage site, "
                          "for both their culture and their nature.",
                "bodyZh": "峨眉山与乐山大佛一同列入世界遗产名录，兼具文化与自然价值。",
                "image": ("emei-unesco", "The Leshan Giant Buddha, part of the same World Heritage site, 2005", "同属一项世界遗产的乐山大佛，2005 年"),
            },
            {
                "year": 2006, "place": "jinding",
                "dateEn": "18 June 2006", "dateZh": "2006 年 6 月 18 日",
                "titleEn": "Puxian on the summit", "titleZh": "金顶十方普贤",
                "bodyEn": "The rebuilt temple on the Golden Summit opens, with a gilded statue of Puxian 48 m "
                          "tall, facing in ten directions.",
                "bodyZh": "金顶重建的寺院落成，一尊高 48 米、面向十方的镀金普贤像矗立峰顶。",
                "image": ("emei-puxian-2006", "The Ten-directional Puxian, 2006", "十方普贤像，2006 年"),
            },
            {
                "year": 2026, "place": "start", "today": True, "now": True,
                "dateEn": "Today", "dateZh": "今天",
                "titleEn": "Up to the Golden Summit", "titleZh": "登上金顶",
                "bodyEn": "The trail climbs from Leidongping past Jieyin Hall to the Golden Summit, beside the "
                          "cableway. Watch your bags: macaques along the path ask for food.",
                "bodyZh": "步道从雷洞坪出发，经接引殿，沿着索道登上金顶。看好背包：沿途的猴群会向游人讨食。",
                "routes": ["golden-summit-cableway"],
                "image": ("emei-monkeys-1935", "Monkeys at Xixiang Pool, 1935", "1935 年洗象池的猴子"),
                "now_image": ("emei-macaque", "A macaque on Mount Emei today", "今天峨眉山上的猴子"),
            },
        ],
        "sources": [
            "https://en.wikipedia.org/wiki/Mount_Emei",
            "https://zh.wikipedia.org/wiki/%E5%B3%A8%E7%9C%89%E5%B1%B1",
            "https://zh.wikipedia.org/wiki/%E4%B8%87%E5%B9%B4%E5%AF%BA",
            "https://en.wikipedia.org/wiki/Wannian_Temple_(Mount_Emei)",
            "https://en.wikipedia.org/wiki/Leshan_Giant_Buddha",
            "https://en.wikipedia.org/wiki/Jinding",
            "https://en.wikipedia.org/wiki/Baoguo_Temple_(Mount_Emei)",
        ],
    },
    "fuji-yoshida-trail": {
        "id": "fuji-history",
        "titleEn": "Fuji: the sacred mountain",
        "titleZh": "富士山：圣山",
        "creditEn": "From the histories of Mount Fuji, its pilgrims, painters and observers",
        "creditZh": "据富士山及其朝圣者、画家与观测者史料改写",
        "osm": "fuji-yoshida-trail",
        "places": {
            "okumiya": (35.35966, 138.73121),    # Okumiya shrine on the crater rim, where Dainichi-ji stood
            "hoei": (35.34098, 138.74510),       # floor of the first Hōei crater, 1707
            "eboshi": (35.3715, 138.7399),       # Eboshi-iwa, about 3,200 m on the Yoshida Trail
            "station": (35.36051, 138.72729),    # the weather station on Kengamine
            "aokigahara": (35.47, 138.62),       # the Jōgan lava field, off the map to the north-west
            "kitaguchi": (35.4730, 138.8001),    # Kitaguchi Hongū Fuji Sengen shrine, the old start, off the map
        },
        "events": [
            {
                "year": 663, "place": "summit",
                "dateEn": "663 (legend)", "dateZh": "663 年（传说）",
                "titleEn": "The first ascent", "titleZh": "首次登顶",
                "bodyEn": "Legend gives the first ascent to En no Gyōja, a mountain ascetic said to fly up "
                          "the mountain by night. Fuji is already a god to be worshipped from below.",
                "bodyZh": "传说第一个登顶的是修验道之祖役行者，据说他夜里飞上山顶。那时富士山已是人们在山下"
                          "遥拜的神。",
            },
            {
                "year": 864, "place": "aokigahara",
                "dateEn": "864–866", "dateZh": "864–866 年",
                "titleEn": "The Jōgan eruption", "titleZh": "贞观大喷发",
                "bodyEn": "A great eruption on the north-west flank pours lava into a lake at the foot, "
                          "splitting it in two. On the lava grows the Aokigahara forest.",
                "bodyZh": "西北山腰的一次大喷发，熔岩流入山脚的湖泊，把它一分为二。熔岩上后来长出了青木原"
                          "树海。",
            },
            {
                "year": 1149, "place": "okumiya",
                "dateEn": "1149", "dateZh": "1149 年",
                "titleEn": "A temple on the summit", "titleZh": "山顶的寺院",
                "bodyEn": "The monk Matsudai Shōnin climbs Fuji again and again and builds the Dainichi-ji "
                          "temple on the crater rim. Pilgrims follow, in white, to worship at the top.",
                "bodyZh": "末代上人多次登上富士山，在火山口边缘修建了大日寺。此后，身着白衣的朝圣者纷纷登山"
                          "参拜。",
                "image": ("fuji-mandala", "Fuji pilgrimage mandala, attributed to Kanō Motonobu, 16th century", "富士参诣曼荼罗，传狩野元信绘，16 世纪"),
                "pins": [("okumiya", "place", "Okumiya shrine", "奥宫")],
            },
            {
                "year": 1707, "place": "hoei",
                "dateEn": "16 December 1707", "dateZh": "1707 年 12 月 16 日",
                "titleEn": "The Hōei eruption", "titleZh": "宝永大喷发",
                "bodyEn": "Fuji's last eruption blasts a new crater into its south-east flank. For two weeks "
                          "ash falls on the villages below and as far as Edo, 100 km away.",
                "bodyZh": "富士山最近一次喷发在东南山腰炸出一个新火山口。两周里，火山灰落满山下的村庄，远至"
                          "百公里外的江户。",
                "image": ("fuji-hoei-1707", "The Hōei eruption, painted at the time", "当时所绘的宝永大喷发"),
                "now_image": ("fuji-hoei-now", "The Hōei craters today", "今天的宝永火口"),
                "pins": [("hoei", "place", "Hōei crater · 1707", "宝永火口 · 1707")],
            },
            {
                "year": 1733, "place": "eboshi",
                "dateEn": "1733", "dateZh": "1733 年",
                "titleEn": "The pilgrims' societies", "titleZh": "富士讲",
                "bodyEn": "The ascetic Jikigyō Miroku fasts to death at Eboshi-iwa on the Yoshida Trail. His "
                          "teaching spreads the Fuji-kō, groups who save up to send their members to the top.",
                "bodyZh": "修行者食行身禄在吉田口登山道的乌帽子岩绝食入定。他的教义使富士讲盛行起来，讲社成员"
                          "集资轮流派人登顶。",
                "image": ("fuji-hokusai-pilgrims", "Pilgrims climbing Fuji, Hokusai, about 1830", "葛饰北斋《诸人登山》，约 1830 年"),
                "pins": [("eboshi", "place", "Eboshi-iwa", "乌帽子岩")],
            },
            {
                "year": 1831, "place": "summit",
                "dateEn": "About 1831", "dateZh": "约 1831 年",
                "titleEn": "Thirty-six Views", "titleZh": "富岳三十六景",
                "bodyEn": "Hokusai publishes his Thirty-six Views of Mount Fuji, among them the Red Fuji at "
                          "dawn. The prints travel the world and make the mountain Japan's emblem.",
                "bodyZh": "葛饰北斋出版《富岳三十六景》，其中包括晨光中的“赤富士”。这些版画传遍世界，使富士山"
                          "成为日本的象征。",
                "image": ("fuji-red-fuji", "Fine Wind, Clear Morning (Red Fuji), Hokusai", "葛饰北斋《凯风快晴》（赤富士）"),
                "now_image": ("fuji-kawaguchi-now", "Fuji from Lake Kawaguchi today", "今天从河口湖望富士山"),
            },
            {
                "year": 1832, "place": "summit",
                "dateEn": "Autumn 1832", "dateZh": "1832 年秋",
                "titleEn": "A woman on the summit", "titleZh": "女性登顶",
                "bodyEn": "Women are barred from the upper mountain. Takayama Tatsu, dressed as a man, climbs "
                          "with a Fuji-kō group and becomes the first woman on record at the top.",
                "bodyZh": "那时女性不得登上富士山的上半段。高山辰女扮男装，随富士讲登山，成为有记载的第一位登顶"
                          "女性。",
            },
            {
                "year": 1860, "place": "summit",
                "dateEn": "September 1860", "dateZh": "1860 年 9 月",
                "titleEn": "The first foreigner", "titleZh": "第一位外国人",
                "bodyEn": "Sir Rutherford Alcock, Britain's first envoy to Japan, climbs Fuji, the first "
                          "foreigner known to do so. Lady Fanny Parkes is the first foreign woman, in 1867.",
                "bodyZh": "英国首任驻日公使阿礼国登上富士山，是已知第一位登顶的外国人。1867 年，帕克斯夫人"
                          "成为第一位登顶的外国女性。",
                "image": ("fuji-omiya-1890", "Fuji from Ōmiya, Kusakabe Kimbei, about 1890", "日下部金兵卫摄：从大宫望富士山，约 1890 年"),
            },
            {
                "year": 1872, "place": "start",
                "dateEn": "1872", "dateZh": "1872 年",
                "titleEn": "Open to all", "titleZh": "向所有人开放",
                "bodyEn": "A government decree ends the ban on women on sacred mountains. Pilgrims in white "
                          "still climb with staffs and bells, now joined by walkers and scientists.",
                "bodyZh": "政府法令废除了禁止女性登圣山的规定。身着白衣、手持金刚杖和铃铛的朝圣者仍在登山，"
                          "如今又多了登山者和科学家。",
                "image": ("fuji-pilgrim-1890", "A pilgrim going up Fuji, Kusakabe Kimbei, about 1890", "日下部金兵卫摄：登富士山的朝圣者，约 1890 年"),
            },
            {
                "year": 1932, "place": "station",
                "dateEn": "1932", "dateZh": "1932 年",
                "titleEn": "Weather on the summit", "titleZh": "山顶气象站",
                "bodyEn": "A weather station opens on Kengamine, the highest point, and is staffed all year "
                          "for 72 years. In 1964 a radar dome is added that can see typhoons 800 km away.",
                "bodyZh": "气象站在最高点剑峰建成，常年有人值守长达 72 年。1964 年又建起雷达圆顶，可观测"
                          "800 公里外的台风。",
                "image": ("fuji-radar", "The radar dome, now in Fujiyoshida", "雷达圆顶，现移至富士吉田"),
                "pins": [("station", "place", "Weather station", "气象站")],
            },
            {
                "year": 1964, "place": "start",
                "dateEn": "1964", "dateZh": "1964 年",
                "titleEn": "A road to the Fifth Station", "titleZh": "通往五合目的公路",
                "bodyEn": "The Fuji Subaru Line opens, a toll road up to 2,305 m. Most climbers now start "
                          "at the Fifth Station, halfway up the old pilgrims' trail.",
                "bodyZh": "富士斯巴鲁线开通，这条收费公路通到海拔 2,305 米。如今大多数登山者从五合目出发，"
                          "那里正是古老朝圣道的中途。",
                "routes": ["subaru-line"],
                "image": ("fuji-fifth-station", "The Subaru Line Fifth Station", "斯巴鲁线五合目"),
            },
            {
                "year": 2013, "place": "kitaguchi",
                "dateEn": "June 2013", "dateZh": "2013 年 6 月",
                "titleEn": "World Heritage", "titleZh": "世界遗产",
                "bodyEn": "Mount Fuji is listed as a World Heritage site, 'Fujisan, sacred place and source of "
                          "artistic inspiration', with its shrines, trails and lakes, such as the Kitaguchi Hongū shrine "
                          "where the Yoshida Trail begins.",
                "bodyZh": "富士山以“信仰的对象与艺术的源泉”列入世界遗产，包括山麓的神社、登山道和湖泊，例如"
                          "吉田口登山道起点的北口本宫富士浅间神社。",
                "image": ("fuji-kitaguchi", "The torii of Kitaguchi Hongū Fuji Sengen shrine", "北口本宫富士浅间神社的鸟居"),
            },
            {
                "year": 2026, "place": "start", "today": True, "now": True,
                "dateEn": "Today", "dateZh": "今天",
                "titleEn": "The Yoshida Trail", "titleZh": "吉田路线",
                "bodyEn": "The trail climbs from the Fifth Station past the huts of the 7th and 8th stations "
                          "to the crater rim, open July to September. Climbers book ahead and pay a fee.",
                "bodyZh": "步道从五合目出发，经过七合目、八合目的山屋，登上火山口边缘，每年 7 月至 9 月开放。"
                          "登山者需提前预约并缴费。",
                "image": ("fuji-crater", "The crater and Kengamine", "火山口与剑峰"),
            },
        ],
        "sources": [
            "https://en.wikipedia.org/wiki/Mount_Fuji",
            "https://en.wikipedia.org/wiki/Mount_Fuji_Radar_System",
            "https://en.wikipedia.org/wiki/H%C5%8Dei_eruption",
            "https://www.worldhistory.org/Mount_Fuji/",
            "https://d-museum.kokugakuin.ac.jp/eos/detail/?id=9024",
            "https://whc.unesco.org/en/list/1418/",
        ],
    },
    "asahidake-sugatami": {
        "id": "asahidake-history",
        "titleEn": "Asahidake: the gods' playground",
        "titleZh": "旭岳：众神的游乐场",
        "creditEn": "From the histories of Asahidake, Daisetsuzan and its explorers",
        "creditZh": "据旭岳、大雪山及其探险者史料改写",
        "osm": "asahidake-sugatami",
        "places": {
            "jigokudani": (43.6628, 142.8434),   # the Jigokudani explosion crater above the trail
            "vents": (43.6630, 142.8460),        # the fumaroles below the summit
            "pond": (43.6614, 142.8333),         # Sugatami pond
            "onsen": (43.6487, 142.7867),        # Asahidake Onsen, off the map to the west
        },
        "events": [
            {
                "year": -800, "place": "jigokudani",
                "dateEn": "About 800 BCE", "dateZh": "约公元前 800 年",
                "titleEn": "The mountain blows open", "titleZh": "火山侧翼炸开",
                "bodyEn": "About 2,800 years ago a great steam explosion tears open the west flank. It leaves "
                          "the horseshoe-shaped Jigokudani crater, which still steams above the trail.",
                "bodyZh": "约 2,800 年前，一次大规模水蒸气爆发炸开了旭岳西侧山体，形成马蹄形的地狱谷爆裂火口，"
                          "如今仍在登山道上方冒着蒸汽。",
                "image": ("asahidake-jigokudani", "Jigokudani crater seen from Asahidake", "从旭岳俯瞰地狱谷火口"),
                "pins": [("jigokudani", "place", "Jigokudani", "地狱谷")],
            },
            {
                "year": 1500, "place": "summit",
                "dateEn": "Ainu times", "dateZh": "阿伊努时代",
                "titleEn": "Playground of the gods", "titleZh": "众神的游乐场",
                "bodyEn": "The Ainu call these mountains Kamui Mintara, the playground of the gods, and the "
                          "Ainu of the upper Ishikari have their own names for the range.",
                "bodyZh": "阿伊努人把这片群山称为 Kamui Mintara，意为“众神的游乐场”；上川一带的阿伊努人还为"
                          "山脉取了自己的名字。",
                "image": ("asahidake-daisetsuzan", "The Daisetsuzan peaks from Asahidake", "从旭岳眺望大雪山群峰"),
            },
            {
                "year": 1775, "place": "vents",
                "dateEn": "About 250 years ago", "dateZh": "约 250 年前",
                "titleEn": "The last eruption", "titleZh": "最近一次喷发",
                "bodyEn": "Ash layers record a small steam-driven eruption, the most recent known. No one "
                          "wrote it down; the mountain kept its own record in the soil.",
                "bodyZh": "火山灰层记录了一次小型水蒸气喷发，是已知最近的一次。没有人记下它，山体把这段历史"
                          "留在了土层里。",
                "image": ("asahidake-fumaroles", "Fumaroles below the summit, behind Sugatami pond", "姿见池后方山顶下的喷气孔"),
                "pins": [("vents", "place", "Fumaroles", "喷气孔")],
            },
            {
                "year": 1858, "place": "summit",
                "dateEn": "1858", "dateZh": "1858 年",
                "titleEn": "Matsuura maps the interior", "titleZh": "松浦武四郎深入内陆",
                "bodyEn": "Guided by Ainu elders, the explorer Matsuura Takeshirō travels inland towards "
                          "Tokachi. His journal records this peak as Ishikaridake.",
                "bodyZh": "探险家松浦武四郎在阿伊努长者引导下深入内陆前往十胜，他的《十胜日志》把这座山记为"
                          "“石狩岳”。",
            },
            {
                "year": 1888, "place": "summit",
                "dateEn": "21 September 1888", "dateZh": "1888 年 9 月 21 日",
                "titleEn": "The first snow on record", "titleZh": "初冠雪观测之始",
                "bodyEn": "Observers note the first snow on the peak, beginning one of Japan's longest records "
                          "of first snow. The earliest ever falls on 6 September 1925.",
                "bodyZh": "观测者记下山顶的初冠雪，由此开始了日本历史最长的初冠雪记录之一。最早的一次出现在"
                          "1925 年 9 月 6 日。",
            },
            {
                "year": 1910, "place": "summit",
                "dateEn": "1910", "dateZh": "1910 年",
                "titleEn": "Named Asahidake", "titleZh": "定名旭岳",
                "bodyEn": "After decades of shifting names, the peak is fixed as Asahidake, the morning-sun "
                          "peak, the highest point of Hokkaido at 2,291 m.",
                "bodyZh": "这座山几十年间名称多变，最终定名为旭岳，意为“旭日之峰”，是北海道最高点，"
                          "海拔 2,291 米。",
            },
            {
                "year": 1914, "place": "onsen",
                "dateEn": "1914", "dateZh": "1914 年",
                "titleEn": "A hot spring", "titleZh": "发现温泉",
                "bodyEn": "Akutsu Keikichi from Asahikawa finds hot water at the foot of the mountain. The spa, "
                          "Asahidake Onsen since 1982, becomes the gateway to the peak.",
                "bodyZh": "旭川人阿久津启吉在山脚发现温泉。这处温泉 1982 年起名为旭岳温泉，成为登山的门户。",
                "image": ("asahidake-onsen", "Asahidake Onsen at the foot of the mountain", "山脚下的旭岳温泉"),
            },
            {
                "year": 1921, "place": "summit",
                "dateEn": "August 1921", "dateZh": "1921 年 8 月",
                "titleEn": "Ōmachi Keigetsu's traverse", "titleZh": "大町桂月纵走",
                "bodyEn": "The writer Ōmachi Keigetsu crosses the range from Sōunkyō to Asahidake: climb Fuji to "
                          "know height, he writes, climb Daisetsuzan to know vastness.",
                "bodyZh": "作家大町桂月从层云峡纵走到旭岳。他写道：登富士山方知山之高，登大雪山方知山之大。",
                "image": ("asahidake-omachi", "The writer Ōmachi Keigetsu", "作家大町桂月"),
            },
            {
                "year": 1922, "place": "summit",
                "dateEn": "January 1922", "dateZh": "1922 年 1 月",
                "titleEn": "The first winter ascent", "titleZh": "首次冬季登顶",
                "bodyEn": "Five students of the Hokkaido Imperial University ski club climb from the hot spring "
                          "and make the first winter ascent of Hokkaido's highest peak.",
                "bodyZh": "北海道帝国大学滑雪部的五名学生从温泉出发，首次在冬季登上北海道最高峰。",
            },
            {
                "year": 1934, "place": "pond",
                "dateEn": "4 December 1934", "dateZh": "1934 年 12 月 4 日",
                "titleEn": "A national park", "titleZh": "国家公园",
                "bodyEn": "Daisetsuzan becomes a national park of 2,268 km², Japan's largest until 2024. In "
                          "1977 it is made a Special Natural Monument for its alpine flora.",
                "bodyZh": "大雪山被定为国家公园，面积 2,268 平方公里，直到 2024 年一直是日本最大的国家公园。"
                          "1977 年，它因高山植物被定为特别天然纪念物。",
                "image": ("asahidake-pond", "Sugatami pond and the steaming peak", "姿见池与冒着蒸汽的山峰"),
                "pins": [("pond", "place", "Sugatami pond", "姿见池")],
            },
            {
                "year": 1967, "place": "start",
                "dateEn": "1967", "dateZh": "1967 年",
                "titleEn": "The ropeway opens", "titleZh": "索道开通",
                "bodyEn": "A ropeway lifts walkers from 1,100 m to Sugatami at 1,600 m in about ten minutes. "
                          "It is renewed with new cabins in 2000.",
                "bodyZh": "索道开通，约十分钟就能把游客从海拔 1,100 米送到 1,600 米的姿见站。2000 年更换了"
                          "新车厢。",
                "routes": ["ropeway"],
                "image": ("asahidake-ropeway", "The Asahidake Ropeway", "旭岳索道"),
            },
            {
                "year": 2026, "place": "finish", "today": True, "now": True,
                "dateEn": "Today", "dateZh": "今天",
                "titleEn": "From Sugatami to the top", "titleZh": "从姿见到山顶",
                "bodyEn": "The path passes Sugatami pond and the steaming vents, watched by seismometers and "
                          "cameras. Pikas whistle on the scree; autumn comes here first.",
                "bodyZh": "登山道经过姿见池和冒着蒸汽的喷气孔，这里有地震仪和摄像机监测。鼠兔在碎石坡上鸣叫，"
                          "秋天总是最早来到这里。",
                "image": ("asahidake-pika", "An Ezo pika", "虾夷鼠兔"),
            },
        ],
        "sources": [
            "https://ja.wikipedia.org/wiki/%E6%97%AD%E5%B2%B3",
            "https://en.wikipedia.org/wiki/Asahidake",
            "https://ja.wikipedia.org/wiki/%E5%A4%A7%E9%9B%AA%E5%B1%B1",
            "https://ja.wikipedia.org/wiki/%E6%97%AD%E5%B2%B3%E6%B8%A9%E6%B3%89",
            "https://en.wikipedia.org/wiki/Daisetsuzan_National_Park",
            "https://www.env.go.jp/en/nature/nps/park/daisetsu/index.html",
            "https://www.data.jma.go.jp/stats/data/mdrr/fsn_cap/records/104.html",
            "https://www.mlit.go.jp/tagengo-db/en/R3-00252.html",
        ],
    },
    "misen-daishoin-route": {
        "id": "misen-history",
        "titleEn": "Misen: the island's holy mountain",
        "titleZh": "弥山：圣岛之山",
        "creditEn": "From the histories of Itsukushima, Daishō-in and Misen",
        "creditZh": "据严岛、大圣院与弥山史料改写",
        "osm": "misen-daishoin-route",
        "places": {
            "shrine": (34.2959, 132.3198),       # Itsukushima shrine, over the tide
            "torii": (34.2961, 132.3189),        # the great torii in the bay
            "miyao": (34.2985, 132.3235),        # Miyao Castle by the pier, 1555
            "forest": (34.2895, 132.3215),       # the primeval forest on the north slope
            "shishiiwa": (34.2791, 132.3251),    # Shishiiwa, the ropeway's top station
        },
        "events": [
            {
                "year": 593, "place": "shrine",
                "dateEn": "593 (tradition)", "dateZh": "593 年（相传）",
                "titleEn": "A shrine on the tide", "titleZh": "潮上神社",
                "bodyEn": "Tradition dates the first shrine on Itsukushima to 593. The whole island is held "
                          "sacred, so the shrine is built over the water.",
                "bodyZh": "相传严岛最早的神社建于 593 年。整座岛被视为神圣之地，因此神社建在海面之上。",
                "image": ("misen-hiroshige", "Itsukushima in Aki Province, Hiroshige", "歌川广重《安艺严岛》"),
                "pins": [("shrine", "place", "Itsukushima shrine", "严岛神社")],
            },
            {
                "year": 806, "place": "summit",
                "dateEn": "806", "dateZh": "806 年",
                "titleEn": "Kūkai opens Misen", "titleZh": "空海开山",
                "bodyEn": "Kūkai, founder of Shingon Buddhism, is said to train on Misen and found Daishō-in. "
                          "The fire of his rite becomes a flame that has burned ever since.",
                "bodyZh": "相传真言宗开祖空海在弥山修行，并创建大圣院。他修法的火焰从此一直燃烧至今。",
                "image": ("misen-kukai", "Kūkai, a 14th-century portrait", "空海像，14 世纪"),
            },
            {
                "year": 1168, "place": "shrine",
                "dateEn": "About 1168", "dateZh": "约 1168 年",
                "titleEn": "Kiyomori's sea palace", "titleZh": "平清盛的海上宫殿",
                "bodyEn": "Taira no Kiyomori gives the shrine its present form and makes it his clan's "
                          "shrine. A gate has stood in the water here ever since.",
                "bodyZh": "平清盛奠定了神社今天的格局，并将其作为平氏的家族神社。从那时起，这里的海中一直立着"
                          "鸟居。",
                "image": ("misen-kiyomori", "Taira no Kiyomori", "平清盛像"),
            },
            {
                "year": 1555, "place": "miyao",
                "dateEn": "1555", "dateZh": "1555 年",
                "titleEn": "The Battle of Itsukushima", "titleZh": "严岛之战",
                "bodyEn": "Mōri Motonari lures Sue Harukata's far larger army onto the island and lands behind "
                          "it in a storm. The blood-soaked soil is carried away to cleanse the island.",
                "bodyZh": "毛利元就把陶晴贤的大军诱上岛，趁暴风雨从背后登陆奇袭。战后，染血的泥土被运走，以洁净"
                          "这座神圣之岛。",
                "image": ("misen-battle", "The Battle of Itsukushima, Utagawa Sadahide, about 1850", "歌川贞秀《严岛之战》，约 1850 年"),
            },
            {
                "year": 1875, "place": "torii",
                "dateEn": "1875", "dateZh": "1875 年",
                "titleEn": "Today's great torii", "titleZh": "今日的大鸟居",
                "bodyEn": "The great torii that stands in the bay today is raised. At high tide it seems to "
                          "float; at low tide you can walk out to it.",
                "bodyZh": "如今矗立在海湾中的大鸟居建成。涨潮时它仿佛漂浮在海上，退潮时可以步行走到它跟前。",
                "image": ("misen-torii", "The great torii", "大鸟居"),
                "pins": [("torii", "place", "Great torii", "大鸟居")],
            },
            {
                "year": 1905, "place": "start",
                "dateEn": "About 1905", "dateZh": "约 1905 年",
                "titleEn": "Itō's view from the top", "titleZh": "伊藤博文赞山顶",
                "bodyEn": "Itō Hirobumi, Japan's first prime minister, says the true worth of Miyajima, one of "
                          "Japan's Three Views, lies in the view from its summit. His gift pays to repair the trail up from Daishō-in.",
                "bodyZh": "日本首任首相伊藤博文称，这一名胜的真正价值在于山顶的眺望。他的捐款修缮了从大圣院上山"
                          "的登山道。",
                "image": ("misen-daishoin", "Daishō-in temple", "大圣院"),
            },
            {
                "year": 1929, "place": "forest",
                "dateEn": "1929", "dateZh": "1929 年",
                "titleEn": "A protected forest", "titleZh": "原始林受保护",
                "bodyEn": "Misen's primeval forest on the north slope is made a Natural Monument. Fir and "
                          "hemlock grow here beside warm-climate evergreens.",
                "bodyZh": "弥山北坡的原始林被指定为国家天然纪念物。冷杉、铁杉在这里与暖地常绿树共生。",
                "pins": [("forest", "place", "Primeval forest", "原始林")],
            },
            {
                "year": 1959, "place": "shishiiwa",
                "dateEn": "1959", "dateZh": "1959 年",
                "titleEn": "The ropeway opens", "titleZh": "缆车开通",
                "bodyEn": "The Miyajima Ropeway climbs from Momijidani to Shishiiwa. From its top station the "
                          "summit is about 30 minutes on foot.",
                "bodyZh": "宫岛缆车开通，从红叶谷通到狮子岩。从山顶站步行约 30 分钟即可登顶。",
                "routes": ["ropeway", "ropeway-shishiiwa"],
                "image": ("misen-ropeway", "A ropeway car on the Shishiiwa line", "狮子岩线缆车"),
                "pins": [("shishiiwa", "place", "Shishiiwa station", "狮子岩站")],
            },
            {
                "year": 1964, "place": "finish",
                "dateEn": "1 August 1964", "dateZh": "1964 年 8 月 1 日",
                "titleEn": "A flame for Hiroshima", "titleZh": "点燃和平之火",
                "bodyEn": "Fire from Misen's eternal flame helps light the Flame of Peace in Hiroshima. It is to "
                          "burn until every nuclear weapon is gone.",
                "bodyZh": "弥山不灭之火参与点燃了广岛的和平之火。它将一直燃烧，直到所有核武器被废除。",
                "image": ("misen-peace-flame", "The Flame of Peace, Hiroshima", "广岛和平之火"),
            },
            {
                "year": 1996, "place": "shrine",
                "dateEn": "1996", "dateZh": "1996 年",
                "titleEn": "World Heritage", "titleZh": "世界遗产",
                "bodyEn": "Itsukushima Shrine is listed as a World Heritage site, with Misen's primeval forest; the "
                          "rest of the mountain is its buffer zone.",
                "bodyZh": "严岛神社列入世界遗产，范围包括弥山原始林，山体其余部分为缓冲区。",
            },
            {
                "year": 2013, "place": "finish",
                "dateEn": "2013", "dateZh": "2013 年",
                "titleEn": "A new observatory", "titleZh": "新观景台",
                "bodyEn": "The summit observatory is rebuilt in timber. Its decks look out over the islands of "
                          "the Inland Sea.",
                "bodyZh": "山顶观景台以木材重建，平台俯瞰濑户内海诸岛。",
                "image": ("misen-observatory", "The summit observatory", "山顶观景台"),
            },
            {
                "year": 2026, "place": "finish",
                "dateEn": "20 May 2026", "dateZh": "2026 年 5 月 20 日",
                "titleEn": "The Reikadō burns", "titleZh": "灵火堂焚毁",
                "bodyEn": "The hall of the eternal flame near the summit burns down, as it did in 2005. Monks "
                          "carry the flame out safely, and the temple plans to rebuild.",
                "bodyZh": "山顶附近供奉不灭之火的灵火堂被烧毁，2005 年也曾遭火灾。僧人将不灭之火安全移出，寺方"
                          "计划重建。",
                "image": ("misen-reikado", "The Reikadō in 2015, before the fire", "2015 年的灵火堂（焚毁前）"),
            },
            {
                "year": 2026, "place": "finish", "today": True, "now": True,
                "dateEn": "Today", "dateZh": "今天",
                "titleEn": "The Daishō-in route", "titleZh": "大圣院路线",
                "bodyEn": "The trail climbs stone steps from the temple past Dainichidō to the granite summit, "
                          "90 to 120 minutes up. Deer and boulders line the way.",
                "bodyZh": "步道从寺院出发，沿石阶经大日堂登上花岗岩山顶，上山约需 90 至 120 分钟。沿途可见"
                          "鹿群和巨石。",
                "image": ("misen-summit", "The summit of Misen", "弥山山顶"),
            },
        ],
        "sources": [
            "https://en.wikipedia.org/wiki/Mount_Misen",
            "https://ja.wikipedia.org/wiki/%E5%BC%A5%E5%B1%B1_(%E5%BA%83%E5%B3%B6%E7%9C%8C)",
            "https://en.wikipedia.org/wiki/Daish%C5%8D-in",
            "https://en.wikipedia.org/wiki/Itsukushima_Shrine",
            "https://en.wikipedia.org/wiki/Battle_of_Miyajima",
            "https://online.bunka.go.jp/heritages/detail/191682",
            "https://www.mlit.go.jp/tagengo-db/R1-00543.html",
            "https://gethiroshima.com/news/mt-misens-reikado-hall-destroyed-by-fire/",
        ],
    },
    "tateyama-murodo-oyama": {
        "id": "tateyama-history",
        "titleEn": "Tateyama: the holy mountain",
        "titleZh": "立山：灵山",
        "creditEn": "From the histories of Tateyama, its pilgrims and the Alpine Route",
        "creditZh": "据立山及其朝圣者与阿尔卑斯路线史料改写",
        "osm": "tateyama-murodo-oyama",
        "places": {
            "zara": (36.5479, 137.5998),         # the Zara pass, south of the map
            "ashikuraji": (36.5831, 137.3925),   # Ashikuraji village, at the foot, off the map
            "jigokudani": (36.5844, 137.5947),   # Jigokudani, the steaming 'hell valley'
            "kurobe": (36.5664, 137.6614),       # the Kurobe Dam, east of the range
        },
        "events": [
            {
                "year": 701, "place": "summit",
                "dateEn": "701 (legend)", "dateZh": "701 年（传说）",
                "titleEn": "The bear and the white hawk", "titleZh": "白鹰与熊",
                "bodyEn": "Young Saeki no Ariyori follows a white hawk and a wounded bear into a cave, where the "
                          "bear becomes Amida Buddha. He opens Tateyama, one of Japan's three holy mountains.",
                "bodyZh": "传说青年佐伯有赖追随一只白鹰和一头受伤的熊进入洞窟，熊竟化为阿弥陀佛。他由此开辟了"
                          "日本三灵山之一的立山。",
                "image": ("tateyama-shrine", "Oyama Shrine's summit hall", "雄山神社峰本社"),
            },
            {
                "year": 1584, "place": "zara",
                "dateEn": "1584", "dateZh": "1584 年",
                "titleEn": "A warlord crosses the range", "titleZh": "武将翻越群山",
                "bodyEn": "Sassa Narimasa is said to cross the mountains to urge Tokugawa Ieyasu to fight "
                          "Hideyoshi again. He fails, and his route is still debated.",
                "bodyZh": "据说武将佐佐成政翻越群山，劝德川家康再战丰臣秀吉，但未能成功。他走的路线至今仍有"
                          "争议。",
                "image": ("tateyama-sassa", "Sassa Narimasa crossing the mountains, Utagawa Yoshikata", "歌川芳形绘：佐佐成政翻越群山"),
            },
            {
                "year": 1700, "place": "ashikuraji",
                "dateEn": "Edo period", "dateZh": "江户时代",
                "titleEn": "Mandalas carry the mountain", "titleZh": "曼荼罗传遍各地",
                "bodyEn": "Priests from the villages at the foot tour Japan with painted Tateyama mandalas of "
                          "its hells, paradise and legend. About 50 survive.",
                "bodyZh": "山脚村落的僧人携带立山曼荼罗巡游日本，画中描绘地狱、极乐与开山传说。约 50 幅留存"
                          "至今。",
            },
            {
                "year": 1726, "place": "start",
                "dateEn": "1726", "dateZh": "1726 年",
                "titleEn": "Japan's oldest mountain hut", "titleZh": "日本最古老的山屋",
                "bodyEn": "The north building of the Murodō hut dates from 1726, the south from 1771. It lodges "
                          "pilgrims bound for the summit shrine.",
                "bodyZh": "室堂小屋北栋建于 1726 年，南栋建于 1771 年，供前往山顶神社的参拜者住宿。",
                "image": ("tateyama-hut-1909", "The Murodō hut in 1909", "1909 年的室堂小屋"),
                "now_image": ("tateyama-hut-now", "The Murodō hut today", "今天的室堂小屋"),
            },
            {
                "year": 1836, "place": "jigokudani",
                "dateEn": "1836", "dateZh": "1836 年",
                "titleEn": "A steam blast in hell", "titleZh": "地狱谷蒸汽爆发",
                "bodyEn": "Pilgrims fear Jigokudani's steaming vents as a real hell. In 1836 the valley has its "
                          "first recorded steam blast; its gas still closes the paths at times.",
                "bodyZh": "地狱谷的喷气孔曾被朝圣者视为真实的地狱。1836 年这里发生了有记载的第一次蒸汽爆发，"
                          "如今有毒气体仍不时导致步道关闭。",
                "image": ("tateyama-jigokudani", "Jigokudani seen from Oyama", "从雄山俯瞰地狱谷"),
                "pins": [("jigokudani", "place", "Jigokudani", "地狱谷")],
            },
            {
                "year": 1872, "place": "ashikuraji",
                "dateEn": "1872", "dateZh": "1872 年",
                "titleEn": "Women may climb", "titleZh": "女性得以登山",
                "bodyEn": "Barred from the mountain, women in white cross a cloth-covered bridge at Ashikuraji, "
                          "praying for paradise. The ban ends in 1872; the rite is revived in 1996.",
                "bodyZh": "过去女性被禁止登山，只能在芦峅寺身着白衣走过布桥，祈求往生极乐。1872 年禁令解除，"
                          "布桥灌顶会于 1996 年复兴。",
            },
            {
                "year": 1878, "place": "summit",
                "dateEn": "1878", "dateZh": "1878 年",
                "titleEn": "Foreign climbers", "titleZh": "外国登山者",
                "bodyEn": "The British diplomat Ernest Satow climbs Tateyama and writes it into his travel "
                          "diary. Walter Weston follows in 1893.",
                "bodyZh": "英国外交官萨道义登上立山，并写进旅行日记。1893 年，沃尔特·韦斯顿也来到这里。",
                "image": ("tateyama-satow", "Ernest Satow in 1895", "1895 年的萨道义"),
            },
            {
                "year": 1934, "place": "summit",
                "dateEn": "4 December 1934", "dateZh": "1934 年 12 月 4 日",
                "titleEn": "A national park", "titleZh": "国家公园",
                "bodyEn": "Tateyama becomes part of the new Chūbu-Sangaku National Park. Railway posters are "
                          "already selling the mountains to travellers.",
                "bodyZh": "立山被划入新设立的中部山岳国家公园。那时的铁路海报已在向旅行者推介这片群山。",
                "image": ("tateyama-poster", "A 1930s railway poster", "20 世纪 30 年代的铁路海报"),
            },
            {
                "year": 1963, "place": "kurobe",
                "dateEn": "June 1963", "dateZh": "1963 年 6 月",
                "titleEn": "The Kurobe Dam", "titleZh": "黑部水坝",
                "bodyEn": "East of the range, the 186 m Kurobe Dam is finished after seven years of work. The "
                          "project costs 171 lives.",
                "bodyZh": "山脉东侧高 186 米的黑部水坝经过七年施工竣工，这项工程共夺去 171 人的生命。",
                "image": ("tateyama-kurobe", "Water released from the Kurobe Dam", "黑部水坝泄洪"),
            },
            {
                "year": 1971, "place": "start",
                "dateEn": "1 June 1971", "dateZh": "1971 年 6 月 1 日",
                "titleEn": "The Alpine Route", "titleZh": "阿尔卑斯路线",
                "bodyEn": "The 37 km Tateyama Kurobe Alpine Route brings buses and ropeways to Murodō at "
                          "2,450 m. From mid-April, snow walls up to 20 m high line the road.",
                "bodyZh": "全长 37 公里的立山黑部阿尔卑斯路线开通，巴士和索道直达海拔 2,450 米的室堂。每年 4 月"
                          "中旬起，道路两旁的雪墙高达 20 米。",
                "routes": ["alpine-road"],
                "image": ("tateyama-snow-walls", "The road through the snow walls", "穿过雪墙的道路"),
            },
            {
                "year": 2012, "place": "summit",
                "dateEn": "2012", "dateZh": "2012 年",
                "titleEn": "A glacier is named", "titleZh": "冰川获得命名",
                "bodyEn": "Scientists confirm that the ice under the Gozenzawa snowfield is a moving glacier, "
                          "the first recognised in Japan in modern times.",
                "bodyZh": "科学家确认御前泽雪溪下的冰体是流动的冰川，这是近代以来日本首次确认冰川。",
            },
            {
                "year": 2026, "place": "finish", "today": True, "now": True,
                "dateEn": "Today", "dateZh": "今天",
                "titleEn": "The climb to Oyama", "titleZh": "登顶雄山",
                "bodyEn": "From Murodō the trail passes the Haraidō shrine to the Ichinokoshi saddle, then climbs "
                          "a rocky ridge to Oyama and its shrine at 3,003 m.",
                "bodyZh": "步道从室堂出发，经过祓堂到达一之越鞍部，再沿岩石山脊登上海拔 3,003 米的雄山及其神社。",
                "image": ("tateyama-summit", "The summit shrine on Oyama's crest", "雄山岩顶上的峰本社"),
            },
        ],
        "sources": [
            "https://ja.wikipedia.org/wiki/%E7%AB%8B%E5%B1%B1",
            "https://en.wikipedia.org/wiki/Mount_Tate",
            "https://ja.wikipedia.org/wiki/%E5%AE%A4%E5%A0%82%E5%B0%8F%E5%B1%8B",
            "https://ja.wikipedia.org/wiki/%E9%9B%84%E5%B1%B1%E7%A5%9E%E7%A4%BE",
            "https://www.mlit.go.jp/tagengo-db/en/R5-00487.html",
            "https://alpen-route.com/enjoy_navi/history_exploring/history.html",
            "https://en.wikipedia.org/wiki/Kurobe_Dam",
            "https://en.wikipedia.org/wiki/Tateyama_Kurobe_Alpine_Route",
        ],
    },
    "takao-trail-1": {
        "id": "takao-history",
        "titleEn": "Takao: Tokyo's holy mountain",
        "titleZh": "高尾山：东京的灵山",
        "creditEn": "From the histories of Mount Takao and Yakuōin temple",
        "creditZh": "据高尾山与药王院史料改写",
        "osm": "takao-trail-1",
        "places": {
            "yakuoin": ("milestone", "Yakuōin"),
            "hachioji": (35.6529, 139.2521),     # Hachiōji Castle, to the north
        },
        "events": [
            {
                "year": 744, "place": "yakuoin",
                "dateEn": "744", "dateZh": "744 年",
                "titleEn": "Gyōki founds Yakuōin", "titleZh": "行基开创药王院",
                "bodyEn": "Tradition says the monk Gyōki founds a temple here on the emperor's order, to guard "
                          "the eastern provinces. It is named after Yakushi, the Medicine Buddha.",
                "bodyZh": "相传僧人行基奉圣武天皇之命在此创建寺院，以护佑东国。寺院因供奉药师如来而得名"
                          "药王院。",
                "image": ("takao-yakuoin", "Yakuōin temple", "药王院"),
            },
            {
                "year": 1375, "place": "yakuoin",
                "dateEn": "About 1375", "dateZh": "约 1375 年",
                "titleEn": "The tengu's mountain", "titleZh": "天狗之山",
                "bodyEn": "The monk Shungen revives the temple around Iizuna Daigongen, a deity served by tengu. "
                          "Takao becomes a centre of tengu worship.",
                "bodyZh": "僧人俊源奉饭绳大权现为本尊，使寺院中兴。天狗是权现的眷属，高尾山由此成为天狗信仰的"
                          "圣地。",
                "image": ("takao-tengu", "Stone tengu at Yakuōin", "药王院的天狗石像"),
            },
            {
                "year": 1590, "place": "hachioji",
                "dateEn": "23 June 1590", "dateZh": "1590 年 6 月 23 日",
                "titleEn": "Hachiōji Castle falls", "titleZh": "八王子城陷落",
                "bodyEn": "Hōjō Ujiteru, lord of Hachiōji Castle, protects Takao and bans cutting its bamboo. "
                          "Hideyoshi's army takes his castle in a single day.",
                "bodyZh": "八王子城主北条氏照庇护高尾山，禁止砍伐竹林。丰臣秀吉的军队仅用一天便攻下了这座城。",
                "image": ("takao-hachioji", "The ruins of Hachiōji Castle", "八王子城遗址"),
            },
            {
                "year": 1729, "place": "yakuoin",
                "dateEn": "1729", "dateZh": "1729 年",
                "titleEn": "Pilgrims' societies", "titleZh": "高尾讲",
                "bodyEn": "The Iizuna Gongen hall is built. Villages across the Kantō form Takao-kō pilgrim "
                          "groups, and Hachiōji people climb to pray against fire.",
                "bodyZh": "饭绳权现堂落成。关东各地村庄组成“高尾讲”来此参拜，八王子居民登山祈求防火消灾。",
                "image": ("takao-gongen", "The Iizuna Gongen hall, built 1729", "1729 年建成的饭绳权现堂"),
            },
            {
                "year": 1901, "place": "yakuoin",
                "dateEn": "1901", "dateZh": "1901 年",
                "titleEn": "The Great Main Hall", "titleZh": "大本堂落成",
                "bodyEn": "The temple's present main hall is built. Prints of the time already show Takao's "
                          "maples as Tokyo's great November sight.",
                "bodyZh": "寺院现在的大本堂建成。当时的版画已把高尾山的红叶描绘为东京十一月的胜景。",
                "image": ("takao-maples-print", "November: maples on Mount Takao, Meiji-era print", "十一月高尾山红叶，明治时期版画"),
                "now_image": ("takao-hondo", "The main hall today", "今天的大本堂"),
            },
            {
                "year": 1925, "place": "summit",
                "dateEn": "1925", "dateZh": "1925 年",
                "titleEn": "The mountain shrinks", "titleZh": "山变矮了",
                "bodyEn": "Surveyed again after the 1923 earthquake, the summit has dropped from 601.6 m to "
                          "600.3 m. Today's official height is 599 m.",
                "bodyZh": "1923 年关东大地震后重新测量，山顶从 601.6 米降至 600.3 米。如今的官方高度为 599 米。",
            },
            {
                "year": 1927, "place": "start",
                "dateEn": "21 January 1927", "dateZh": "1927 年 1 月 21 日",
                "titleEn": "The cable car opens", "titleZh": "缆车开通",
                "bodyEn": "The cable car from Kiyotaki carries 351,000 people in its first year. Its steepest "
                          "stretch, 31 degrees, is the steepest railway in Japan.",
                "bodyZh": "从清泷出发的缆车首年运送约 35 万人次。其最陡路段达 31 度，是日本坡度最大的铁路。",
                "routes": ["cable-car"],
                "image": ("takao-cable-car", "The Takao cable car", "高尾山缆车"),
            },
            {
                "year": 1967, "place": "start",
                "dateEn": "1967", "dateZh": "1967 年",
                "titleEn": "A railway and a park", "titleZh": "铁路与国定公园",
                "bodyEn": "The Keiō line reaches Takaosanguchi in October. In December the forests become the "
                          "Meiji no Mori Takao Quasi-National Park.",
                "bodyZh": "10 月京王线通到高尾山口。12 月，这片森林被指定为明治之森高尾国定公园。",
                "routes": ["keio-line"],
                "image": ("takao-station", "Takaosanguchi station", "高尾山口站"),
            },
            {
                "year": 1974, "place": "start",
                "dateEn": "1974", "dateZh": "1974 年",
                "titleEn": "The Tōkai Nature Trail", "titleZh": "东海自然步道",
                "bodyEn": "Japan's first long-distance trail is finished: 1,697 km from Takao to Minō near Osaka, "
                          "beginning here in the park.",
                "bodyZh": "日本第一条长距离自然步道建成，从高尾延伸 1,697 公里到大阪附近的箕面，起点就在这座"
                          "公园。",
                "image": ("takao-tokai-trail", "The start of the Tōkai Nature Trail", "东海自然步道起点"),
            },
            {
                "year": 2007, "place": "summit",
                "dateEn": "2007", "dateZh": "2007 年",
                "titleEn": "Three Michelin stars", "titleZh": "米其林三星",
                "bodyEn": "The Michelin Green Guide gives Mount Takao its highest rating, three stars, and has "
                          "kept them since. On clear days Fuji stands beyond the ridges.",
                "bodyZh": "《米其林绿色指南》授予高尾山最高的三星评级，此后一直保持。晴天时，富士山就立在群山"
                          "之后。",
                "image": ("takao-fuji-view", "Mount Fuji from the summit", "从山顶眺望富士山"),
            },
            {
                "year": 2012, "place": "start",
                "dateEn": "March 2012", "dateZh": "2012 年 3 月",
                "titleEn": "A road under the mountain", "titleZh": "穿山而过的高速公路",
                "bodyEn": "The Ken-ō Expressway opens through two tunnels bored beneath the mountain, near the "
                          "foot of the trail.",
                "bodyZh": "圈央道通车，穿过在山体下方开凿的两条隧道，就在登山口附近。",
            },
            {
                "year": 2026, "place": "finish", "today": True, "now": True,
                "dateEn": "Today", "dateZh": "今天",
                "titleEn": "Trail 1 today", "titleZh": "今日一号路",
                "bodyEn": "Some 2.5 million people climb Takao each year. Trail 1, the main route, passes the "
                          "temple and an old cedar to the summit in about 90 minutes.",
                "bodyZh": "每年约有 250 万人登上高尾山。主路线一号路经过寺院和古老的杉树，约 90 分钟登顶。",
                "image": ("takao-trail", "Trail 1 on Mount Takao", "高尾山一号路"),
            },
        ],
        "sources": [
            "https://en.wikipedia.org/wiki/Mount_Takao",
            "https://ja.wikipedia.org/wiki/%E9%AB%98%E5%B0%BE%E5%B1%B1",
            "https://ja.wikipedia.org/wiki/%E9%AB%98%E5%B0%BE%E5%B1%B1%E8%96%AC%E7%8E%8B%E9%99%A2",
            "https://www.takaosan.or.jp/about/",
            "https://en.wikipedia.org/wiki/Takao_Tozan_Railway",
            "https://en.wikipedia.org/wiki/Hachi%C5%8Dji_Castle",
            "https://ja.wikipedia.org/wiki/%E6%9D%B1%E6%B5%B7%E8%87%AA%E7%84%B6%E6%AD%A9%E9%81%93",
            "https://japan-heritage-soto.jp/en/?p=3522",
        ],
    },
}
