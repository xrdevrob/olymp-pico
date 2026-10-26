"""Field guides: what to know about a mountain, shown in the planner window (catalogue `hike.guide`).

A guide is a few short sections, each with a body and a handful of facts. A section can name the
story chapter it belongs to (`chapter`, an index into the hike's story): the guide then follows the
story, and the section can show its place on the map. Copy is in our own words; facts are from
`sources`, researched 2026-10-23. Claims we could not confirm (exact dates of cliff inscriptions,
counts of imperial visits) are left out.
"""

from __future__ import annotations

GUIDES = {
    "taishan-red-gate": {
        "sections": [
            {
                "id": "glance",
                "titleEn": "At a glance", "titleZh": "概览",
                "chapter": 0,
                "bodyEn": "Taishan rises steeply out of the plain of Shandong, the eastern one of China's Five "
                          "Great Mountains. Emperors, sages and pilgrims have climbed it for over two thousand "
                          "years, and its stairway is still walked by millions.",
                "bodyZh": "泰山从山东平原上陡然拔起，是中国五岳中的东岳。两千多年来，帝王、圣贤和香客不断登临，"
                          "如今每年仍有数百万人沿着它的石阶而上。",
                "facts": [
                    ("Height", "海拔", "1,545 m, Jade Emperor Peak", "1,545 米，玉皇顶"),
                    ("Where", "位置", "Tai'an, Shandong", "山东泰安"),
                    ("Stairway", "石阶", "About 6,600 steps, Red Gate to South Gate", "红门至南天门约 6,600 级"),
                    ("World Heritage", "世界遗产", "Since 1987, cultural and natural", "1987 年列入，文化与自然双遗产"),
                ],
            },
            {
                "id": "history",
                "titleEn": "Emperors", "titleZh": "帝王",
                "chapter": 1,
                "bodyEn": "Feng and shan were the highest rites of the state: feng to Heaven on the summit, shan "
                          "to Earth at the foot. Only a ruler who had brought peace was thought worthy of "
                          "them, so few emperors dared.",
                "bodyZh": "封与禅是古代国家最隆重的祭典：在山顶祭天为“封”，在山下祭地为“禅”。人们认为只有"
                          "带来太平的君主才配举行，因此敢于封禅的帝王寥寥无几。",
                "facts": [
                    ("219 BCE", "公元前 219 年", "Qin Shi Huang, the first emperor", "秦始皇"),
                    ("110 BCE", "公元前 110 年", "Emperor Wu of Han", "汉武帝"),
                    ("666", "666 年", "Emperor Gaozong of Tang", "唐高宗"),
                    ("1008", "1008 年", "Emperor Zhenzong of Song", "宋真宗"),
                ],
            },
            {
                "id": "nature",
                "titleEn": "Trees", "titleZh": "古树",
                "chapter": 2,
                "bodyEn": "Pines and cypresses line the stairway. Some are named and cared for like monuments: "
                          "the Fifth Rank Pine was given its title by Qin Shi Huang, and cypresses said to have "
                          "been planted by Emperor Wu of Han stand at the Dai Temple below.",
                "bodyZh": "石阶两旁松柏成行，有些古树像文物一样被命名和保护：五大夫松的名号来自秦始皇，"
                          "山下岱庙里还有相传为汉武帝所植的汉柏。",
                "facts": [
                    ("Fifth Rank Pine", "五大夫松", "Replanted about 250 years ago", "约二百五十年前补种"),
                    ("Han cypresses", "汉柏", "At the Dai Temple, Tai'an", "泰安岱庙"),
                ],
            },
            {
                "id": "thinkers",
                "titleEn": "Sages and poets", "titleZh": "圣贤与诗人",
                "chapter": 6,
                "bodyEn": "Confucius came from Qufu, a day's walk to the south. Tradition says he climbed "
                          "Taishan and found the world small. Du Fu's poem on gazing at the mountain is still "
                          "learned by schoolchildren across China.",
                "bodyZh": "孔子出生于泰山以南的曲阜。相传他登泰山而小天下。杜甫的《望岳》至今仍是中国学生"
                          "必背的诗篇。",
                "facts": [
                    ("Confucius", "孔子", "551–479 BCE, born in Qufu", "公元前 551–前 479 年，生于曲阜"),
                    ("Du Fu", "杜甫", "712–770, Wang Yue (Gazing at the Mountain)", "712–770 年，《望岳》"),
                ],
            },
            {
                "id": "beliefs",
                "titleEn": "Beliefs", "titleZh": "信仰",
                "chapter": 7,
                "bodyEn": "The mountain itself was worshipped as a god. Daoist and Buddhist temples line the way "
                          "up, and on the summit Bixia Yuanjun, the goddess of Taishan, is asked for health, "
                          "children and a safe journey home.",
                "bodyZh": "泰山本身就被奉为神灵。登山路上道观佛寺林立，山顶的碧霞元君是泰山女神，人们向她祈求"
                          "健康、子嗣和平安。",
                "facts": [
                    ("Bixia Temple", "碧霞祠", "The goddess of the mountain", "泰山女神"),
                    ("Jade Emperor Temple", "玉皇庙", "On the summit, with the Wordless Stele", "峰顶，前有无字碑"),
                ],
            },
            {
                "id": "geology",
                "titleEn": "Rock", "titleZh": "岩石",
                "chapter": None,
                "bodyEn": "Taishan is a block of the Earth's crust tilted up along faults, which is why it rises "
                          "so abruptly from the plain and why the last stretch, the Eighteen Bends, is so steep. "
                          "Its rocks are among the oldest in China.",
                "bodyZh": "泰山是一块沿断层抬升、倾斜的地壳断块，所以它从平原上拔地而起，最后一段十八盘也格外"
                          "陡峭。这里的岩石是中国最古老的岩石之一。",
                "facts": [
                    ("Age of the rock", "岩石年龄", "About 2.5 billion years", "约 25 亿年"),
                    ("Eighteen Bends", "十八盘", "1,827 steps", "1,827 级"),
                ],
            },
        ],
        "sources": [
            "https://en.wikipedia.org/wiki/Mount_Tai",
            "https://en.wikipedia.org/wiki/Feng_Shan",
            "https://en.wikipedia.org/wiki/Confucius",
            "https://en.wikipedia.org/wiki/Du_Fu",
            "https://whc.unesco.org/en/list/437",
        ],
    },
}
