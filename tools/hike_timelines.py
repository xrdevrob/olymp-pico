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
                          "climb it up for the first time.",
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
                          "the wall. A pilot later spots one of them frozen at a ledge now called Death "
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
                "bodyZh": "艾格步道从艾格冰川站沿北壁脚下通往阿尔匹格伦。抬头看：这个故事里的一切都发生在你的"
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
}
