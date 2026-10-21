"""Practical hike facts for catalogue.json (`hike.facts`), researched on the web 2026-10-20.

Contract (parsed by the app):
  difficulty   SAC hiking scale "T1".."T6" (China: SAC-equivalent estimate, see docs/DATA.md)
  bestMonths   month numbers 1..12 when the route is normally snow-free / open
  accessEn/Zh  how to reach the start, <= 80 chars
  liftEn/Zh    lift / cable car / ropeway that shortens the hike or returns you, <= 80 chars, or None
  stopsEn/Zh   huts / restaurants / water on the way, <= 80 chars, or None
  noteEn/Zh    one short safety or practical note, <= 90 chars
  sources      pages used (official tourism / operator / park pages preferred)
Uncertainties and the reasoning behind estimated grades are in docs/DATA.md.
"""

FACT_KEYS = ("difficulty", "bestMonths", "accessEn", "accessZh", "liftEn", "liftZh",
             "stopsEn", "stopsZh", "noteEn", "noteZh", "sources")
FACT_LIMITS = {"accessEn": 80, "accessZh": 80, "liftEn": 80, "liftZh": 80,
               "stopsEn": 80, "stopsZh": 80, "noteEn": 90, "noteZh": 90}

FACTS = {
    "matterhorn-hoernliweg": {
        "difficulty": "T4",
        "bestMonths": [7, 8, 9],
        "accessEn": "Matterhorn Express gondola Zermatt → Furi → Schwarzsee",
        "accessZh": "从采尔马特乘马特洪峰快线缆车，经富里至黑湖站",
        "liftEn": "Gondola Schwarzsee → Furi → Zermatt for the return",
        "liftZh": "返程可从黑湖站乘缆车经富里回采尔马特",
        "stopsEn": "Restaurant at Schwarzsee; Hörnlihütte at the end (summer only)",
        "stopsZh": "起点黑湖有餐厅；终点霍恩利小屋（仅夏季营业）",
        "noteEn": "Exposed rock, chains and metal stairs; sure-footed hikers without vertigo only",
        "noteZh": "有暴露岩段、铁链和金属阶梯，需脚步稳健、不恐高",
        "sources": [
            "https://zermatt.swiss/en/p/hoernliweg-no-27-01tVj000005EwSkIAK",
            "https://zermatt.swiss/en/p/hike-to-the-hoernli-hut-01tVj000004sJoIIAU",
            "https://www.komoot.com/highlight/204780",
        ],
    },
    "eiger-trail": {
        "difficulty": "T2",
        "bestMonths": [7, 8, 9, 10],
        "accessEn": "Eiger Express from Grindelwald or Jungfrau Railway to Eigergletscher",
        "accessZh": "自格林德瓦乘艾格快线，或乘少女峰铁路至艾格冰川站",
        "liftEn": "Wengernalp Railway from Alpiglen to Grindelwald or Kleine Scheidegg",
        "liftZh": "在阿尔皮格伦乘齿轨铁路至格林德瓦或小沙伊德格",
        "stopsEn": "Restaurant at Eigergletscher; mountain inn at Alpiglen",
        "stopsZh": "艾格冰川站有餐厅；阿尔皮格伦有山间旅馆",
        "noteEn": "Scree and streams below the north face; snow patches possible early in the season",
        "noteZh": "北壁下方有碎石坡和溪流；初夏可能残留积雪",
        "sources": [
            "https://www.jungfrau.ch/en-gb/eiger-trail/",
            "https://www.myswitzerland.com/en-us/experiences/route/eiger-trail-the-swiss-alpine-experience-trail/",
            "https://www.interlaken.ch/en/experiences/tour/eiger-trail-eigergletscher-alpiglen",
        ],
    },
    "pilatus-tomlishorn": {
        "difficulty": "T2",
        "bestMonths": [6, 7, 8, 9, 10],
        "accessEn": "Cogwheel railway from Alpnachstad (May–Nov) or cable cars from Kriens",
        "accessZh": "5至11月可从阿尔卑纳赫施塔德乘齿轨铁路，或从克林斯乘缆车",
        "liftEn": None,
        "liftZh": None,
        "stopsEn": "Hotels and restaurants at Pilatus Kulm; nothing on the trail",
        "stopsZh": "起点皮拉图斯山顶有酒店和餐厅；途中无补给",
        "noteEn": "Cliff-side path with railings and short tunnels; alpine flowers are protected",
        "noteZh": "崖边步道设护栏，有短隧道；高山花卉受保护，请勿采摘",
        "sources": [
            "https://www.luzern.com/de/tour/vom-pilatus-kulm-ueber-den-blumenpfad-auf-das-tomlishorn",
            "https://wegwandern.ch/wanderung/pilatus-kulm-tomlishorn-pilatus-kulm-blumenpfad-wandern/",
            "https://www.myswitzerland.com/en-ch/experiences/mount-pilatus-cogwheel-railway-and-cable-car/",
        ],
    },
    "rigi-kulm-kaltbad": {
        "difficulty": "T1",
        "bestMonths": [5, 6, 7, 8, 9, 10],
        "accessEn": "Cogwheel railway from Vitznau or Arth-Goldau to Rigi Kulm (all year)",
        "accessZh": "全年可从菲茨瑙或阿尔特-戈尔道乘齿轨铁路至瑞吉山顶",
        "liftEn": "Railway stations along the way; cable car Rigi Kaltbad → Weggis",
        "liftZh": "沿途设有铁路车站；可从瑞吉卡尔特巴德乘缆车下至韦吉斯",
        "stopsEn": "Restaurants at Rigi Kulm, Staffel, Staffelhöhe and Kaltbad",
        "stopsZh": "瑞吉山顶、施塔菲尔、施塔菲尔赫厄和卡尔特巴德均有餐厅",
        "noteEn": "Easy downhill walk, partly on asphalt; also kept open as a winter trail",
        "noteZh": "平缓下坡，部分为柏油路；冬季也作为雪地步道开放",
        "sources": [
            "https://www.luzern.com/de/tour/rigi-lake-view-walk-1",
            "https://www.myswitzerland.com/en/experiences/mountain-railway-trips-up-mt-rigi",
            "https://www.myswitzerland.com/en/experiences/route/rigi-klassiker-winterwanderweg/",
        ],
    },
    "saentis-tierwis": {
        "difficulty": "T3",
        "bestMonths": [7, 8, 9, 10],
        "accessEn": "PostBus from Urnäsch or Nesslau to Schwägalp",
        "accessZh": "从乌尔奈施或内斯劳乘邮政巴士至施韦格阿尔普",
        "liftEn": "Säntis cable car down to Schwägalp (closed for rebuilding since May 2026)",
        "liftZh": "可乘森蒂斯缆车下至施韦格阿尔普（自2026年5月起改建停运）",
        "stopsEn": "Berggasthaus Tierwis (summer); Alter Säntis inn at the summit",
        "stopsZh": "蒂尔维斯山屋（夏季）；山顶有老森蒂斯客栈",
        "noteEn": "Steep rock below Tierwis; the Himmelsleiter is exposed, with fixed cables",
        "noteZh": "蒂尔维斯下方岩段陡峭；“天梯”段暴露，设有钢缆",
        "sources": [
            "https://www.appenzell.ch/en/alpstein/mountain-inns/mountain-inn-tierwis.html",
            "https://www.freizeit.ch/aktuell/25651/santis-schwebebahn-2026-nur-zu-fuss-auf-den-gipfel",
            "https://www.iamexpat.ch/lifestyle/lifestyle-news/santis-cable-car-close-6-months-may",
            "https://summitpost.org/saentis-by-the-tierwis-route/911537",
        ],
    },
    "huangshan-front-mountain": {
        "difficulty": "T2",
        "bestMonths": [3, 4, 5, 6, 7, 8, 9, 10, 11],
        "accessEn": "Scenic-area bus from the Tangkou transfer centre to Ciguang Pavilion",
        "accessZh": "从汤口换乘中心乘景区班车至慈光阁",
        "liftEn": "Yuping cableway: Ciguang Pavilion ↔ Yuping Tower",
        "liftZh": "玉屏索道：慈光阁↔玉屏楼",
        "stopsEn": "Shops and hotels at Yuping Tower and Bright Summit",
        "stopsZh": "玉屏楼和光明顶有商店和宾馆",
        "noteEn": "Lotus Peak summit closed since Dec 2023; long steep steps, icy in winter",
        "noteZh": "莲花峰自2023年12月起封闭轮休；台阶陡长，冬季易结冰",
        "sources": [
            "https://cn.chinadaily.com.cn/a/202411/27/WS67468376a310b59111da5b7d.html",
            "https://www.news.cn/photo/20250509/61fe9cafffae4a368e0520992afff166/c.html?page=1",
            "https://travel.sina.cn/2026-08-28/detail-inipvfec4898771.d.html",
        ],
    },
    "taishan-red-gate": {
        "difficulty": "T2",
        "bestMonths": [4, 5, 6, 7, 8, 9, 10, 11],
        "accessEn": "Red Gate is in Tai'an city: taxi or city bus from Tai'an station",
        "accessZh": "红门位于泰安市区，可从泰安站打车或乘公交前往",
        "liftEn": "Zhongtianmen cableway to South Gate; buses Zhongtianmen ↔ Tianwaicun",
        "liftZh": "中天门索道可达南天门；中天门至天外村有景区班车",
        "stopsEn": "Stalls along the steps; food at Zhongtianmen and on Tianjie street",
        "stopsZh": "沿途有摊点；中天门和天街有餐饮",
        "noteEn": "The Eighteen Bends are very steep; very crowded at night and on holidays",
        "noteZh": "十八盘极陡；夜间登山和节假日人流拥挤",
        "sources": [
            "https://m.gmw.cn/2023-10/02/content_1303530294.htm",
            "https://m.gmw.cn/2026-05/07/content_1304446762.htm",
            "https://travel.sina.cn/2026-08-18/detail-ininttrk8637517.d.html",
        ],
    },
    "huashan-north-to-west-peak": {
        "difficulty": "T3",
        "bestMonths": [4, 5, 6, 7, 8, 9, 10, 11],
        "accessEn": "Shuttle bus from the visitor centre, then North Peak cableway",
        "accessZh": "从游客中心乘接驳车，再乘北峰索道上山",
        "liftEn": "West Peak cableway down, then shuttle bus to the visitor centre",
        "liftZh": "可乘西峰索道下山，再乘接驳车回游客中心",
        "stopsEn": "Kiosks and inns near the peaks; water and food are expensive",
        "stopsZh": "各峰附近有小卖部和客栈；饮水和食物较贵",
        "noteEn": "Very steep cliff stairs with chains; avoid in rain, ice or strong wind",
        "noteZh": "崖壁台阶极陡，设有铁链；雨天、结冰或大风时勿行",
        "sources": [
            "https://gs.ctrip.com/html5/you/sight/Weinan908/142318.html",
            "https://sina.cn/detail/nikuwea8929178",
            "https://sspai.com/post/67768",
        ],
    },
    "emeishan-golden-summit": {
        "difficulty": "T2",
        "bestMonths": [5, 6, 7, 8, 9, 10],
        "accessEn": "Scenic-area bus from Baoguo Temple visitor centre to Leidongping",
        "accessZh": "从报国寺游客中心乘景区观光车至雷洞坪",
        "liftEn": "Jinding cableway: Jieyin Hall ↔ Golden Summit",
        "liftZh": "金顶索道：接引殿↔金顶",
        "stopsEn": "Food at Leidongping and Jieyin Hall; hotels at the Golden Summit",
        "stopsZh": "雷洞坪和接引殿有餐饮；金顶有宾馆",
        "noteEn": "Near 3,000 m: go slowly; steps are icy Dec–Apr (crampons for rent)",
        "noteZh": "海拔近3000米，宜慢行；12至4月台阶结冰，可租冰爪",
        "sources": [
            "https://you.ctrip.com/sight/emeishan24/4326.html",
            "https://you.ctrip.com/sight/emeishan24/1508924.html",
            "https://sina.cn/detail/nikquqc1211522",
        ],
    },
    "yulong-xueshan-spruce-meadow": {
        "difficulty": "T1",
        "bestMonths": [4, 5, 6, 7, 8, 9, 10, 11],
        "accessEn": "Scenic-area bus to the Spruce Meadow ropeway, then ride up; book ahead",
        "accessZh": "乘景区环保车至云杉坪索道，再乘索道上山；需提前预约",
        "liftEn": "Spruce Meadow ropeway, up and back down",
        "liftZh": "上下山均乘云杉坪索道",
        "stopsEn": None,
        "stopsZh": None,
        "noteEn": "About 3,200 m: walk slowly; Yak Meadow ropeway closed for rebuilding",
        "noteZh": "海拔约3200米，宜慢行；牦牛坪索道改建停运",
        "sources": [
            "https://m.gmw.cn/2025-03/19/content_1303995430.htm",
            "https://www.dahepiao.com/lvyounews1/20250312506393.html",
            "https://wap.stockstar.com/detail/IG2026081100001912",
        ],
    },
}
