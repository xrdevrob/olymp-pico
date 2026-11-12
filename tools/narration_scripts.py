"""Narration scripts for the hike histories: one clip per timeline event, read by tools/narration.py.

One list per story (catalogue story id), one entry per chapter in catalogue order; "title" is the
chapter's English title, checked against the catalogue so a script can't drift onto the wrong event.
The scripts tell the same facts as the on-screen text without reading it out: written for the ear
(dates and units spelled for speech), about 10 to 25 seconds each, warm and documentary in tone.
Edit a script and run narration.py again: only clips whose script changed are made again.
"""

SCRIPTS = {
    # Matterhorn
    "matterhorn-history": [
        {
            "title": "The unclimbed mountain",
            "en": "By the 1860s, nearly every great peak in the Alps had been climbed. But not this one, the Matterhorn. On the Italian side, from the village of Breuil, Jean-Antoine Carrel and his uncle tried the south-west ridge again and again, reaching 3,800 metres in 1858, and 4,032 metres in 1861.",
            "zh": "到十九世纪六十年代，阿尔卑斯的大山几乎都已有人登顶，唯独眼前这座马特洪峰依然无人征服。在意大利一侧的布勒伊，让-安托万·卡雷尔和叔叔一次又一次尝试西南山脊。1858年，他们到达3800米；1861年，又推进到4032米。",
        },
        {
            "title": "Whymper tries the Swiss side",
            "en": "In July 1865, Edward Whymper heard that Carrel was about to set out with an Italian party. So he crossed over to Zermatt and tried the Hörnli ridge instead, a ridge that looks impossibly steep from below. On the thirteenth, he and six companions camped on it, at about 3,380 metres.",
            "zh": "1865年7月13日。爱德华·温珀得知，卡雷尔即将带领一支意大利队伍出发。他当即翻山来到采尔马特，改走霍恩利山脊。从山下望去，这条山脊陡得几乎无法攀登。当晚，他和六名同伴在约3380米处的山脊上宿营。",
        },
        {
            "title": "First on top",
            "en": "The next morning, the ridge turned out to be easier than it looked. At twenty to two in the afternoon, Whymper and Michel Croz stepped onto the summit, and the others followed. Far below, on the Italian ridge, Carrel's party saw them standing there, and turned back.",
            "zh": "第二天，山脊远比看上去好走。下午一点四十分，温珀和米歇尔·克罗率先踏上峰顶，其他人随后赶到。在远远的下方，意大利山脊上的卡雷尔一行抬头望见了峰顶上的身影，只好转身折返。",
        },
        {
            "title": "The fall",
            "en": "That same afternoon, on the way down, Hadow slipped and knocked Croz off his feet. Hudson and Douglas were pulled after them. Then the rope broke. Four men fell down the north face to the glacier below. Only Whymper and the two Taugwalders survived.",
            "zh": "就在同一天的下山途中，哈多失足滑倒，撞倒了克罗，哈德森和道格拉斯也被一同拖下。紧接着，绳子断了。四个人沿着北壁一路坠落到冰川上。最终，只有温珀和陶格瓦尔德父子活了下来。",
        },
        {
            "title": "From Italy, three days later",
            "en": "Three days later, on the seventeenth of July, Carrel set out again from Breuil, determined to show that the Italian side could be climbed too. With Jean-Baptiste Bich, he reached the summit by the south-west ridge, known today as the Lion ridge.",
            "zh": "三天后，7月17日，卡雷尔再次从布勒伊出发。他要证明，意大利一侧同样可以登顶。这一次，他和让-巴蒂斯特·比什沿西南山脊登上了峰顶。这条山脊，如今被称为狮子山脊。",
        },
        {
            "title": "The first woman on top",
            "en": "On the twenty-second of August 1871, Lucy Walker reached the top by the Hörnli ridge, the first woman to stand on the Matterhorn. She climbed it in a white print dress. Just a few weeks later, her rival Meta Brevoort followed her up.",
            "zh": "1871年8月22日，露西·沃克沿霍恩利山脊登上峰顶，成为第一位站上马特洪峰的女性。她攀登时穿着一条白色印花连衣裙。仅仅几周之后，她的对手梅塔·布雷沃特也追随她登上了山顶。",
        },
        {
            "title": "The Zmutt ridge",
            "en": "In September 1879, Albert Mummery and his guides climbed the long north-west ridge, the Zmutt ridge, the most broken of the mountain's four. Even today, many climbers call it the classic way up the Matterhorn.",
            "zh": "1879年9月3日，艾伯特·马默里和他的向导们登上了漫长的西北山脊，也就是兹穆特山脊。在马特洪峰的四条山脊中，它最为破碎崎岖。直到今天，许多登山者仍把它视为登顶的经典路线。",
        },
        {
            "title": "A hut at the foot of the ridge",
            "en": "In 1880, the Swiss Alpine Club built the first Hörnli hut, at 3,260 metres, close to where Whymper had camped. It had seventeen beds, for climbers setting off up the ridge in the dark, before dawn.",
            "zh": "1880年，瑞士阿尔卑斯俱乐部在海拔3260米处建起了第一座霍恩利小屋，离温珀当年宿营的地方不远。小屋里有17张床位，供那些在黎明前摸黑出发、登上山脊的登山者歇脚。",
        },
        {
            "title": "The last ridge",
            "en": "On the ninth of September 1911, Mario Piacenza and his guides climbed the Furggen ridge, the last of the four ridges to be climbed. Near the top, where the rock overhangs, they chose to go around it rather than over it.",
            "zh": "1911年9月9日，马里奥·皮亚琴察和向导们登上了富尔根山脊，这是马特洪峰四条山脊中最后被攀登的一条。接近顶部时，面对突出的悬岩，他们选择从旁边绕过，而不是正面翻越。",
        },
        {
            "title": "A shelter at 4,003 m",
            "en": "In 1917, a small shelter was built high on the Hörnli ridge, at 4,003 metres. The Solvay hut was paid for by the Belgian chemist Ernest Solvay. It is meant for emergencies only, and it is still the highest hut of the Swiss Alpine Club.",
            "zh": "1917年，霍恩利山脊高处海拔4003米的地方，建起了一座小小的避难屋。这就是索尔维小屋，由比利时化学家欧内斯特·索尔维出资修建。它只供紧急避难使用，至今仍是瑞士阿尔卑斯俱乐部海拔最高的小屋。",
        },
        {
            "title": "The north face",
            "en": "At the end of July 1931, the brothers Franz and Toni Schmid set out up the north face. It is 1,200 metres high, one of the great unsolved walls of the Alps, feared for its falling rock and its storms. They reached the summit the following day.",
            "zh": "1931年7月31日，弗朗茨和托尼·施密德兄弟开始攀登马特洪峰的北壁。这面岩壁高达1200米，以落石和风暴闻名，是阿尔卑斯山最著名的未解难题之一。第二天，兄弟俩终于登上了峰顶。",
        },
        {
            "title": "150 years",
            "en": "On the fourteenth of July 2015, exactly 150 years after the first ascent, the rebuilt Hörnli hut opened its doors. Most climbers still begin here, setting off by headlamp in the dark, up the same ridge Whymper took.",
            "zh": "2015年7月14日，正值首次登顶150周年，重建后的霍恩利小屋正式落成。直到今天，大多数登山者仍从这里出发，戴着头灯，在夜色中沿着温珀当年走过的山脊向上攀登。",
        },
        {
            "title": "Walk it yourself",
            "en": "You don't have to be a climber to stand where all of this began. Today, a trail leads from the Schwarzsee up to the Hörnli hut, climbing about 700 metres, right to the point where the ridge begins. Take your time.",
            "zh": "今天，你不必成为登山家，也能站在这一切开始的地方。从黑湖出发，有一条步道通往霍恩利小屋，一路爬升约700米，直到山脊起步之处。慢慢走，这段路值得细细品味。",
        },
    ],
    # Eiger
    "eiger-history": [
        {
            "title": "First on top",
            "en": "This is the Eiger, high above Grindelwald. On the eleventh of August 1858, the Irishman Charles Barrington and two Grindelwald guides, Christian Almer and Peter Bohren, climbed its west flank, keeping close to the edge of the north face. At the top, the guides let Barrington step onto the summit first.",
            "zh": "这就是艾格峰。1858年8月11日，爱尔兰人查尔斯·巴林顿与两位格林德瓦向导克里斯蒂安·阿尔默、彼得·博伦一起，沿着西坡向上攀登，一路紧贴北壁的边缘。到了最后，两位向导让巴林顿第一个踏上了峰顶。",
        },
        {
            "title": "A railway into the mountain",
            "en": "In 1898, the Jungfrau Railway opened as far as Eigergletscher, at the foot of the west flank. From there, the line tunnels straight into the Eiger itself. The work was dangerous: in 1899, six workers were killed in an explosion.",
            "zh": "1898年，少女峰铁路通车到艾格冰川站，就在西坡脚下。从这里开始，铁路径直钻进艾格峰的山体之中。这项工程充满危险，1899年，一次爆炸夺去了六名工人的生命。",
        },
        {
            "title": "Windows in the wall",
            "en": "On the twenty-eighth of June 1903, Eigerwand station opened, deep inside the north face, with windows cut right through the rock. The tunnel kept going, and in 1912 it reached the Jungfraujoch, sixteen years after work had begun.",
            "zh": "1903年6月28日，艾格墙站在北壁内部开通。人们在岩石上凿出观景窗，从山的肚子里向外眺望。隧道继续向前掘进，终于在1912年抵达少女峰山口，此时距开工已经过去了整整十六年。",
        },
        {
            "title": "The Mittellegi ridge",
            "en": "Until 1921, the long north-east ridge, the Mittellegi, had only ever been climbed down, with ropes. Then, on the tenth of September, the Japanese climber Yuko Maki, with the guides Fritz Amatter, Samuel Brawand and Fritz Steuri, climbed it upwards for the very first time.",
            "zh": "1921年9月10日以前，漫长的米特尔莱吉山脊，也就是东北山脊，只有人借助绳索向下降过。这一天，日本登山家槙有恒与向导弗里茨·阿马特、萨穆埃尔·布拉万德和弗里茨·施托伊里一起，首次从下往上登了上去。",
        },
        {
            "title": "Maki's hut",
            "en": "Three years later, in 1924, Maki paid for a hut on the ridge to mark the climb, perched at 3,355 metres. The Mittellegi hut is still there today, and it is still the highest hut in the canton of Bern.",
            "zh": "三年后的1924年，槙有恒出资在山脊上海拔3355米处修建了一座小屋，以纪念那次攀登。这座米特尔莱吉小屋一直留存到今天，至今仍是伯尔尼州海拔最高的小屋。",
        },
        {
            "title": "The murderous wall",
            "en": "In August 1935, Max Sedlmayr and Karl Mehringer tried the north face, and were caught by a storm high on the wall. Later, a pilot spotted one of them, frozen on a ledge now called Death Bivouac. Since then, more than sixty climbers have died on this face.",
            "zh": "1935年8月，马克斯·塞德尔迈尔和卡尔·梅林格尝试攀登北壁，却在高处遭遇了风暴。后来，一名飞行员发现其中一人冻死在一处岩台上，那里如今被称为“死亡营地”。从那以后，已有六十多名登山者丧生于这面北壁。",
        },
        {
            "title": "Toni Kurz",
            "en": "A year later, in July 1936, four young climbers were retreating down the face in a storm. Three were killed. Toni Kurz was left hanging on a rope through the night. Rescuers came out through the railway tunnel, but could not reach him, and he died within sight of them.",
            "zh": "1936年7月，四名年轻的登山者在风暴中沿北壁撤退，其中三人相继遇难。托尼·库尔茨悬在绳子上，独自熬过了漫长的一夜。救援者穿过铁路隧道来到岩壁上，却始终够不到他。最终，他在众人眼前死去。",
        },
        {
            "title": "The north face",
            "en": "On the twenty-fourth of July 1938, Anderl Heckmair, Ludwig Vörg, Heinrich Harrer and Fritz Kasparek reached the summit by the north face, the last great problem of the Alps. Harrer later told the story in his book, The White Spider.",
            "zh": "1938年7月24日，安德尔·赫克迈尔、路德维希·弗尔格、海因里希·哈勒和弗里茨·卡斯帕雷克沿北壁登上峰顶，攻克了阿尔卑斯最后的难题。这面令人望而生畏的岩壁，终于被人征服。后来，哈勒把这段经历写进了《白蜘蛛》一书。",
        },
        {
            "title": "The mountain moves",
            "en": "In July 2006, the mountain itself moved. About 700,000 cubic metres of rock broke away from the Eiger's east side and crashed down towards the glacier below. Even a mountain this solid is never quite finished changing.",
            "zh": "2006年7月，这座山自己动了起来。大约70万立方米的岩石从艾格峰东侧崩落，轰然坠向下方的冰川。看似亘古不变的大山，其实一直在悄悄改变着模样。",
        },
        {
            "title": "The Eiger Express",
            "en": "On the fifth of December 2020, the Eiger Express opened, a new gondola from Grindelwald up to Eigergletscher, the very place where the railway first stopped in 1898. The journey to the Jungfraujoch is now much shorter.",
            "zh": "2020年12月5日，艾格快线开通。这条新的缆车线路从格林德瓦直达艾格冰川站，正是1898年铁路最早停靠的终点。如今，从山下前往少女峰山口，路上的时间大大缩短了。",
        },
        {
            "title": "Walk under the wall",
            "en": "Today, the Eiger Trail runs from Eigergletscher to Alpiglen, right along the foot of the north face. As you walk it, look up. Everything in this story, the triumphs and the tragedies, happened on the wall above you.",
            "zh": "今天，艾格步道从艾格冰川站出发，沿着北壁脚下一路通往阿尔匹格伦。走在这条路上，不妨抬头看看。这个故事里的一切，那些荣耀与悲剧，都发生在你头顶的这面岩壁上。",
        },
    ],
    # Pilatus
    "pilatus-history": [
        {
            "title": "A forbidden mountain",
            "en": "Long before anyone climbed for pleasure, Pilatus was a feared mountain. Legend said Pontius Pilate's body lay in a small lake up here, and that disturbing it would bring storms down on Lucerne. So climbing was forbidden. In 1387, six clerics were jailed for trying.",
            "zh": "很久以前，皮拉图斯山是一座令人畏惧的山。传说本丢·彼拉多的遗体沉在山上的一个小湖里，谁惊扰了它，琉森就会迎来风暴。因此，登山被明令禁止。1387年，六名神职人员就因为试图上山而被投入了监狱。",
        },
        {
            "title": "The dragon stone",
            "en": "In the summer of 1420, a farmer near Rothenburg told of a fiery dragon flying towards Pilatus, and dropping a stone. That dragon stone was treasured as a healing stone, and today you can see it in Lucerne's natural history museum.",
            "zh": "1420年夏天，罗滕堡附近的一位农夫讲起一件奇事：他看见一条火龙飞向皮拉图斯山，还从空中掉下了一块石头。这块龙石后来被当作能治病的疗愈之石珍藏起来，如今就收藏在琉森自然博物馆里。",
        },
        {
            "title": "With the council's leave",
            "en": "By 1518, the rules had softened a little. The scholar Joachim Vadian and his companions made one of the first recorded ascents, with permission from Lucerne, and with an escort whose job was to keep them well away from the lake.",
            "zh": "到了1518年，禁令终于有所松动。学者约阿希姆·瓦迪安和同伴们完成了有记载的最早几次登山之一。他们事先得到了琉森的许可，还有专人一路护送，任务只有一个：让他们远离那个湖。",
        },
        {
            "title": "A naturalist on top",
            "en": "On the twentieth of August 1555, the Zurich naturalist Conrad Gessner reached the summit. He came down and wrote a book about the mountain, one of the very first books ever written simply for the pleasure of climbing.",
            "zh": "1555年8月20日，苏黎世博物学家康拉德·格斯纳登上了峰顶。下山之后，他为这座山写了一本书。这是最早一批纯粹为登山之乐而写的书之一，山不再只是令人恐惧的禁地。",
        },
        {
            "title": "Testing the legend",
            "en": "In 1585, Lucerne's town pastor and town clerk decided to test the legend. They led a party up to the lake, threw stones in, and waded right through it. No storm came. In 1594 the lake was partly drained, and today it is a bog.",
            "zh": "1585年，琉森的城市牧师和书记官决定亲自检验这个传说。他们带人来到湖边，往湖里扔石头，还蹚水搅动湖面。结果，风暴并没有来。1594年，湖水被部分排干，如今那里只剩一片沼泽。",
        },
        {
            "title": "The first hotel",
            "en": "In 1856, Kaspar Blättler built a hotel and a chapel on the Klimsen saddle, the first building on the mountain made for tourists. Six years later, in 1862, he laid a path up the Tomlishorn, with steps and railings.",
            "zh": "1856年，卡斯帕·布莱特勒在克利姆森鞍部建起一家酒店和一座礼拜堂，这是山上第一座专为游客而建的建筑。六年后的1862年，他又修通了一条通往通姆利斯峰的步道，沿途配有台阶和栏杆。",
        },
        {
            "title": "Queen Victoria",
            "en": "High up near the summit, the Hotel Bellevue had already been standing since 1860, welcoming travellers. According to the hotel's own history, in 1868 it welcomed a very distinguished guest: Queen Victoria, who stayed there with her entourage.",
            "zh": "贝尔维尤酒店自1860年起就矗立在峰顶附近。据酒店的记载，1868年，这里迎来了一位尊贵的客人：维多利亚女王。她带着随从在此下榻，为这座山留下了一段佳话。",
        },
        {
            "title": "The steepest railway",
            "en": "On the fourth of June 1889, the Pilatus railway opened from Alpnachstad. With gradients of up to 48 percent, it is the steepest rack railway in the world, gripping a toothed rack designed by Eduard Locher. Until 1937, it ran on steam.",
            "zh": "1889年6月4日，皮拉图斯铁路从阿尔卑纳赫施塔德开通。它最大坡度达到百分之四十八，是世界上最陡的齿轨铁路，靠的是爱德华·洛赫尔设计的齿轨。直到1937年，列车一直由蒸汽驱动。",
        },
        {
            "title": "Hotel Pilatus-Kulm",
            "en": "In 1890, just a year after the railway, the Hotel Pilatus-Kulm opened at the top station, set between two of the mountain's peaks, the Esel and the Oberhaupt. Guests could now ride up by train and stay the night at the top.",
            "zh": "1890年，铁路开通刚满一年，皮拉图斯峰顶酒店就在终点站开业了。它坐落在埃泽尔峰与奥伯豪普特峰之间。从此，游客可以乘火车上山，在峰顶住上一晚，看日落与日出。",
        },
        {
            "title": "From Kriens by cable",
            "en": "In 1956, a new way up opened from the other side. A cableway from Fräkmüntegg to the summit joined the gondola coming up from Kriens, on the edge of Lucerne. Now you could get from the city to Pilatus without the railway.",
            "zh": "1956年，山的另一侧有了新路线。一条从弗雷克明特格到峰顶的空中缆车，与从琉森近郊克林斯上山的吊厢缆车连在了一起。从此，人们不必坐铁路，也能从城里直达皮拉图斯山。",
        },
        {
            "title": "The Dragon Ride",
            "en": "In April 2015, a new cableway replaced the 1956 line between Fräkmüntegg and the summit. It was named the Dragon Ride, after the old legends of the mountain, a nod to the fiery dragon a farmer once saw flying here.",
            "zh": "2015年4月，一条新的空中缆车取代了1956年弗雷克明特格至峰顶的旧线路。它以山中流传的传说命名，叫作“飞龙”。几百年前那条火龙的故事，就这样载着游客飞上了山顶。",
        },
        {
            "title": "Walk to the Tomlishorn",
            "en": "Today, from the summit station, a path follows the ridge out to the Tomlishorn, the highest point of Pilatus. You are walking the very route Kaspar Blättler laid out back in 1862. Take it slowly, and enjoy the view along the way.",
            "zh": "今天，从峰顶站出发，有一条步道沿着山脊通往通姆利斯峰，那是皮拉图斯山的最高点。你脚下走的，正是布莱特勒在1862年修出的那条路线。慢慢走，沿途的风景值得细看。",
        },
    ],
    # Rigi
    "rigi-history": [
        {
            "title": "Queen of the Mountains",
            "en": "Here, between Lake Lucerne and Lake Zug, the Rigi stands on its own, with half of Switzerland spread out below. In 1479, the chronicler Albrecht von Bonstetten read its name as Regina montium, the queen of the mountains. It is a title the Rigi has carried ever since.",
            "zh": "瑞吉山独自矗立在琉森湖与楚格湖之间，站在这里，半个瑞士尽收眼底。1479年，编年史家阿尔布雷希特·冯·邦施泰滕把它的名字解读为拉丁语中的“群山之后”。从那以后，这个美称便一直伴随着它。",
        },
        {
            "title": "A healing spring",
            "en": "Lower on the slope, at Kaltbad, the cold bath, a spring was said to heal. It appears in the records as early as 1540. By 1585, a chapel and a hermitage stood beside the water, and the first visitors were making their way up to bathe.",
            "zh": "在山坡上的卡尔特巴德，这个名字的意思是“冷浴”，有一眼据说能治病的泉水，最早见于1540年的记载。到了1585年，泉边建起了礼拜堂和隐修所，第一批访客开始上山，来这里沐浴。",
        },
        {
            "title": "Pilgrims in the snow",
            "en": "In 1689, a pilgrimage chapel was consecrated at Rigi Klösterli, dedicated to Maria zum Schnee, Our Lady of the Snow. The mountain became a place of faith as well as scenery. Every year, some 15,000 pilgrims climb up to pray there.",
            "zh": "1689年，“雪中圣母”朝圣礼拜堂在瑞吉克洛斯特利落成。从那时起，这座山不只是风景，也成了信仰的去处。每年大约有一万五千名朝圣者，一步一步登山而来，在这里祈祷。",
        },
        {
            "title": "Goethe on the summit",
            "en": "In 1775, the young Goethe was making his first journey through Switzerland. Along the way he climbed the Rigi, and in his diary he tried to put into words the splendour of the world spread out all around him.",
            "zh": "1775年，年轻的歌德第一次游历瑞士，也登上了瑞吉山。站在山上，四面八方的世界在他眼前铺展开来。他在日记里写下了这份壮丽，那份惊叹，至今读来依然鲜活。",
        },
        {
            "title": "An inn on the summit",
            "en": "On the sixth of August, 1816, the first inn opened here on Rigi Kulm. Now travellers could spend the night at the top and wake in time for the sunrise. Watching dawn break from this summit soon became the thing to do on any Swiss tour.",
            "zh": "1816年8月6日，瑞吉峰顶迎来了第一家客栈。旅人终于可以在山顶住上一晚，天不亮就起身，等待日出。从此，在瑞吉峰顶看日出，成了瑞士之旅不可错过的一站。",
        },
        {
            "title": "Turner's Rigi",
            "en": "In 1842, the English painter J. M. W. Turner turned his eye to the Rigi. From the far side of Lake Lucerne he painted it in three watercolours: in the blue of morning, in the darkness before sunrise, and in the red of evening.",
            "zh": "1842年，英国画家透纳隔着琉森湖望向瑞吉山，一连画下三幅水彩。一幅是清晨的蓝，一幅是日出前的幽暗，还有一幅是黄昏的红。同一座山，在他笔下有了三种心情。",
        },
        {
            "title": "A queen at the Känzeli",
            "en": "In the late summer of 1868, Queen Victoria stayed in Lucerne and painted the Rigi from her window. It is said that she also rode up the mountain on horseback, as far as the Känzeli, a viewpoint looking out over the lake.",
            "zh": "1868年夏末，维多利亚女王在琉森小住，从窗口提笔画下了瑞吉山。据说，她还曾骑着马上山，一直走到坎策利观景台，从那里俯瞰山下的湖光山色，近距离看一看这座她亲手画过的山。",
        },
        {
            "title": "A railway up a mountain",
            "en": "On the twenty-first of May, 1871, a steam engine set off from Vitznau on the lakeshore and began to climb. This was the Rigi railway, the first mountain railway in Europe, gripping a toothed rack as it went. By 1873, the line reached the summit.",
            "zh": "1871年5月21日，一列蒸汽机车从湖畔的菲茨瑙出发，咬着齿轨向上爬升。这就是瑞吉铁路，欧洲第一条登山铁路。两年后的1873年，铁轨一直铺到了峰顶。",
        },
        {
            "title": "A second railway",
            "en": "Just four years later, on the fourth of June, 1875, a rival line opened from Arth, on the other side of the mountain. Three days after that, a grand hotel opened its doors on the summit. Rigi Kulm had become a little town of hotels.",
            "zh": "1875年6月4日，一条竞争线路从山另一侧的阿尔特开通。仅仅三天之后，峰顶又迎来了一家大酒店。短短几十年间，瑞吉峰顶从一家小客栈，变成了一座热闹的酒店小镇。",
        },
        {
            "title": "Mark Twain and the sunrise",
            "en": "In 1880, Mark Twain published A Tramp Abroad, and in it he climbs the Rigi for one reason: the famous Alpine sunrise, the whole object of the journey. In his telling, after all that effort, he sleeps right through it.",
            "zh": "1880年，马克·吐温在游记《浪迹海外》里写道，他登上瑞吉山，就是为了看一眼著名的阿尔卑斯日出，这是整趟旅程的目的。可按他自己的说法，他偏偏把日出睡过去了。",
        },
        {
            "title": "Electric",
            "en": "On the first of May, 1907, the line from Arth made history once more. It became the first standard-gauge rack railway anywhere in the world to run on electricity. On the Vitznau side, the steam engines worked on until 1937, when that line followed.",
            "zh": "1907年5月1日，阿尔特线换上了电力，成为世界上第一条电气化的标准轨距齿轨铁路，再一次写进了历史。山另一侧的菲茨瑙线，则要等到1937年，才跟上了它的脚步。",
        },
        {
            "title": "Back to the bath",
            "en": "In 2012, the story came full circle. In car-free Kaltbad, a mineral bath designed by the architect Mario Botta opened its doors, close to the very spring where the Rigi's first visitors came to bathe, centuries ago.",
            "zh": "2012年，故事又回到了起点。在没有汽车的卡尔特巴德，一座由建筑师马里奥·博塔设计的矿物温泉浴场开门迎客。它就在那眼古老的泉水附近，几百年前，瑞吉山最早的访客正是来这里沐浴。",
        },
        {
            "title": "Walk down from the summit",
            "en": "Today, you can walk down from Rigi Kulm yourself. The trail passes Staffel and the Känzeli on its way to Kaltbad, running beside the tracks laid in 1871, with the lakes and the Alps spread all around you, just as they were for every traveller before.",
            "zh": "今天，你可以从瑞吉峰顶一路走下去。步道经过施塔弗尔和坎策利，通往卡尔特巴德，一路与1871年铺下的铁轨相伴。抬头四望，湖泊与阿尔卑斯群山环绕着你。",
        },
    ],
    # Säntis
    "saentis-history": [
        {
            "title": "Up to see a comet",
            "en": "The story of the Säntis begins with the sky. On the fourteenth of December, 1680, two clergymen and a naturalist from Zurich climbed it in midwinter, led by a guide from Innerrhoden. They wanted to see a great comet from as high as they could.",
            "zh": "森蒂斯山的故事，是从天空开始的。1680年12月14日，正值隆冬，两位神职人员和一位苏黎世博物学家，在一名内阿彭策尔向导的带领下登上森蒂斯山。他们只想站得高一些，好好看一看天上的大彗星。",
        },
        {
            "title": "A cairn on the top",
            "en": "In 1802, friends of the mountain piled up a stone cairn on the summit, a small mark of their affection. Painters of the day liked to show the Säntis rising high above the Seealpsee, the lake in the valley below.",
            "zh": "1802年，一群热爱这座山的人在峰顶垒起了一座石堆。那时的画家也常把森蒂斯山画进画里：山谷中是平静的泽阿尔卑湖，山峰在湖的上方高高耸立。那份宁静与雄伟，至今依然动人。",
        },
        {
            "title": "Struck by lightning",
            "en": "On the fourth of July, 1832, the engineer Antoine-Joseph Buchwalder was on the summit with his assistant, surveying for the first national map. Lightning struck them both. The assistant was killed on the spot, a reminder of how harsh this summit can be.",
            "zh": "1832年7月4日，工程师安托万-约瑟夫·布赫瓦尔德和助手正在峰顶测量，为第一版全国地图收集数据。突然，一道闪电击中了他们，助手当场身亡。这座山，也显露出它严酷的一面。",
        },
        {
            "title": "An inn at the top",
            "en": "Since 1842, a wooden shack near the summit had been serving drinks to thirsty climbers. In 1846, it gave way to something more solid: a proper inn, built to stand up to the weather at the top of the Säntis.",
            "zh": "早在1842年，峰顶附近就有一间木板小屋，为登山的人卖些饮料解渴。到了1846年，一座坚固的客栈取代了它，给登顶的人一个歇脚的地方，在山顶的风雨中稳稳地站住了脚。",
        },
        {
            "title": "A weather station",
            "en": "On the first of September, 1882, the Säntis became a weather mountain. A station began work on the summit, staffed through every season of the year. In 1887, a solid observatory was opened right beside it.",
            "zh": "1882年9月1日，森蒂斯山真正成了一座气象之山。峰顶的气象站开始运行，一年四季都有人值守，记录这里的风雪阴晴。1887年，旁边又建起了一座坚固的观测台。",
        },
        {
            "title": "Minus 32",
            "en": "In January 1905, the thermometer at the station fell to minus 32 degrees Celsius, the coldest it has ever recorded up here. Wind and frost wrapped the buildings in a thick armour of ice. Inside, the observers kept up their readings through it all.",
            "zh": "1905年1月，气象站的温度计降到了零下32摄氏度，这是这里有记录以来最冷的一刻。狂风与寒霜交织，把山顶的建筑层层裹进了厚厚的冰壳里，而观测员们依然守在山顶，按时记录着天气。",
        },
        {
            "title": "The Säntis murder",
            "en": "On the twenty-first of February, 1922, the weather observer Heinrich Haas and his wife Magdalena were shot at the station. When the weather reports stopped coming, a search party climbed up, and four days later found them. In March, the suspect took his own life.",
            "zh": "1922年2月21日，气象员海因里希·哈斯和妻子马格达莱娜在气象站遭到枪杀。山下发现天气报告突然中断，便派搜救队上山，四天后才找到了他们。同年三月，嫌疑人自杀身亡。",
        },
        {
            "title": "The cable car",
            "en": "In 1935, after two years of building, a cable car opened from Schwägalp up to the summit. What had been a climb of several hours became a ride of just a few minutes, gliding up over the rock.",
            "zh": "1935年，经过两年的建设，从施韦格阿尔卑通往峰顶的空中缆车正式开通。过去要走上好几个小时的山路，如今坐上缆车，几分钟就能抵达山顶。这座气象之山，从此离人们近了许多。",
        },
        {
            "title": "Television on the top",
            "en": "In 1958, an 18 metre transmitter tower opened on the summit, carrying television and radio into the homes of eastern Switzerland. The weather mountain now sent out pictures and voices too. Later, between 1968 and 1976, the cable car itself was rebuilt.",
            "zh": "1958年，峰顶启用了一座18米高的发射塔，把电视和广播信号送进了瑞士东部的千家万户。森蒂斯山从此不只记录天气，也传送着声音与画面。后来，从1968年到1976年，空中缆车也被全部重建。",
        },
        {
            "title": "A 123 m tower",
            "en": "In 1998, the old mast came down, and a new tower rose in its place, 123 metres tall. It is the landmark you pick out on the Säntis from far away across the lowlands, a slender needle on the mountain's crown.",
            "zh": "1998年，旧天线塔被拆除，一座123米高的新塔拔地而起。今天，人们远在平原上望向森蒂斯山，最先认出的，就是峰顶这根细长的高塔。无论晴雨，它都立在那里，为远方的人指认这座山。",
        },
        {
            "title": "A year of records",
            "en": "Then came 1999, a year of records. In April, 8.16 metres of snow lay just below the summit, the deepest ever measured in Switzerland. And on the twenty-sixth of December, the storm Lothar tore across the mountain at 230 kilometres an hour.",
            "zh": "1999年，是破纪录的一年。四月，峰顶下方测得8.16米的积雪，创下瑞士有记录以来的最深纪录。到了12月26日，风暴“洛塔尔”席卷而来，风速达到每小时230公里。",
        },
        {
            "title": "Walk up from Schwägalp",
            "en": "Today, you can make the climb on foot. The trail starts at Schwägalp and passes Tierwis on its way to the summit, running beneath the cable car. On a clear day, six countries lie spread out before you at the top.",
            "zh": "今天，你也可以一步步走上去。步道从施韦格阿尔卑出发，经过蒂尔维斯，在缆车下方一路通向峰顶。如果天气晴朗，站在山顶，可以同时望见六个国家，那是对一路攀登最好的回报。",
        },
    ],
    # Huangshan
    "huangshan-history": [
        {
            "title": "The Yellow Mountain",
            "en": "Before it was Huangshan, this mountain was called Yishan. In the year 747, an imperial decree gave it a new name, the Yellow Mountain, in honour of the Yellow Emperor, who in Daoist legend made his elixirs here among the peaks.",
            "zh": "黄山，最早并不叫这个名字，而是叫黟山。唐玄宗崇信道教，天宝六年，也就是公元747年，他下诏将黟山改名为黄山，以纪念传说中曾在这里炼丹的黄帝。",
        },
        {
            "title": "The first on Lotus Peak",
            "en": "In 1268, three men, Wu Longhan, Bao Yunlong and Song Fuyi, made the first recorded climb of Lotus Peak. At 1,864 metres, it is the highest point of Huangshan, and they are the first known to have stood on top.",
            "zh": "1268年，吴龙翰、鲍云龙、宋复一三人登上了莲花峰，这是史书上第一次有记载的登顶。莲花峰海拔1864米，是整座黄山的最高峰，他们是已知最早站上峰顶的人。",
        },
        {
            "title": "A monk opens the mountain",
            "en": "In 1606, guided by a dream, the monk Pumen came to Huangshan. He built the temple at Ciguang, and others higher up the mountain, and opened four trails to reach them. In 1610, the emperor himself gave his temple its name.",
            "zh": "1606年，普门禅师因梦中的指引来到黄山。他修建了慈光寺和山上多座寺院，又开辟了四条登山道。四年后的1610年，皇帝亲自为他的寺院赐名“护国慈光寺”。",
        },
        {
            "title": "Xu Xiake",
            "en": "In 1616, and again in 1618, the great traveller Xu Xiake climbed Huangshan, and named Lotus Peak the first among its peaks. Tradition gives him a famous saying: once you have come back from Huangshan, you need see no other mountains.",
            "zh": "1616年和1618年，大旅行家徐霞客两次游览黄山，确定莲花峰为黄山三大主峰之首。“五岳归来不看山，黄山归来不看岳”，这句话流传至今，道尽了人们对黄山的赞叹。",
        },
        {
            "title": "The Huangshan school",
            "en": "Through the seventeenth century, painters such as Hongren, Mei Qing and Shitao returned to this mountain again and again, painting its pines and its peaks adrift in cloud. Shitao went furthest: he was the first to paint all 72 of them.",
            "zh": "整个17世纪，渐江、梅清、石涛等画家一次又一次描绘黄山，画它的奇松，也画云海中若隐若现的群峰。其中，石涛更是第一个把黄山72峰全部画进作品里的人。",
        },
        {
            "title": "The emperor's road",
            "en": "In 1767, a stone path was laid up the mountain from Yungu Temple. People still call it the Qianlong imperial road. Yet most of the steps you will climb today are younger than that, built in the 1930s.",
            "zh": "1767年，一条石板古道从云谷寺铺上山去，人们至今仍称它为“乾隆御道”。不过，今天我们脚下走的大部分台阶，其实要年轻得多，是在20世纪30年代才修建的。",
        },
        {
            "title": "A stairway to the Celestial Capital",
            "en": "In 1937, a stairway of 1,564 steps was cut into the Celestial Capital Peak, one of Huangshan's three main peaks. It rises right beside the Welcoming-Guest Pine, and the climb has tested visitors' legs ever since.",
            "zh": "1937年，人们在天都峰上开凿出1564级石阶。天都峰是黄山三大主峰之一，就耸立在迎客松旁。陡峭的石阶层层向上，仿佛一架通向天上的梯子，每一级都要用力迈上去。",
        },
        {
            "title": "A weather station",
            "en": "In 1955, a weather station was built on the Bright Summit. The site has a history of its own: this is where Pumen's Great Compassion Temple once stood. Where monks once prayed, instruments now keep watch over the clouds.",
            "zh": "1955年，黄山气象站在光明顶建成。这片山顶曾是普门禅师所建大悲院的旧址。昔日的晨钟暮鼓已经远去，如今在这里守望的，是日夜观测风云的仪器，记录着黄山的云海与风雨。",
        },
        {
            "title": "Opened to the world",
            "en": "In July 1979, Deng Xiaoping climbed Huangshan and called it a fine place to develop tourism. Those words helped open the mountain to the world. Through the 1980s, visitors arrived in their millions, and the old stone steps grew busy with footsteps.",
            "zh": "1979年7月，邓小平游览黄山，说这里是发展旅游的好地方。这句话，让黄山的大门向世界敞开。整个80年代，游客成百万地涌向这座山，山路上从此热闹起来。",
        },
        {
            "title": "World Heritage",
            "en": "In December 1990, Huangshan was inscribed as a World Heritage site, recognised for both its culture and its nature. Then, in 2004, it became one of the very first Global Geoparks. Long praised by painters and poets, the mountain now belonged to the whole world.",
            "zh": "1990年12月，黄山以文化与自然双重遗产的身份，列入世界遗产名录。2004年，它又入选首批世界地质公园。千百年来的画意与诗情，从此有了全世界的见证。",
        },
        {
            "title": "The front mountain trail",
            "en": "Today, the front mountain trail climbs from Ciguang Pavilion past the Welcoming-Guest Pine at Yuping Tower, then below Lotus Peak, all the way to the Bright Summit. Cableways now run up both sides, but the steps are still here for those who walk.",
            "zh": "今天，前山步道从慈光阁出发，经过玉屏楼前的迎客松，从莲花峰下穿过，一直走到光明顶。如今山的两侧都有索道上山，但那些石阶，依然在等着愿意一步步走上去的人。",
        },
    ],
    # Taishan
    "taishan-history": [
        {
            "title": "The Eastern Mountain",
            "en": "This is Taishan. Of China's Five Great Mountains, it is the eastern one, the mountain where the sun rises. Some two and a half thousand years ago, around 500 BC, Confucius is said to have climbed it, and from the top, tradition tells us, the whole world looked small.",
            "zh": "这里是泰山。在中国的五岳之中，泰山位居东方，是太阳升起的地方。大约公元前500年，相传孔子曾登上这座山，站在峰顶俯瞰四方，只觉天下都变小了。这便是“登泰山而小天下”的由来。",
        },
        {
            "title": "The first emperor",
            "en": "In 219 BC, Qin Shi Huang, the man who has just united China, makes his way to this summit. Here he performs the feng sacrifice to Heaven, and orders the unity of his empire proclaimed in stone. Of that inscription, only ten characters survive, kept today in the Dai Temple.",
            "zh": "公元前219年，刚刚统一中国的秦始皇登上泰山之巅，举行祭天的封礼，又命人刻石，昭告天下一统。两千多年过去，这块刻石如今只剩下十个字，静静地保存在山下的岱庙里。",
        },
        {
            "title": "The pine of the fifth rank",
            "en": "That same year, on his way back down, the emperor is caught in a storm. He shelters beneath a pine, and grants the tree an official rank, the fifth. The original pine is long gone; the trees standing in its place were replanted about 250 years ago.",
            "zh": "就在同一年，秦始皇下山途中忽遇风雨，便躲到一棵松树下避雨。雨过之后，他封这棵树为“五大夫”。当年那棵松树早已不在，如今立在原处的，是大约二百五十年前补种的松树。",
        },
        {
            "title": "Emperor Wu of Han",
            "en": "More than a century later, in 110 BC, Emperor Wu of Han comes to perform the same rites. Down in the town of Tai'an, at the foot of the mountain, the Dai Temple still shelters cypresses said to have been planted by his own hand.",
            "zh": "一百多年后的公元前110年，汉武帝也来到泰山，举行封禅大典。在山脚下的泰安城中，岱庙里至今仍挺立着古老的柏树，相传正是汉武帝亲手栽下的。两千多年的风雨，它们都默默经受了下来。",
        },
        {
            "title": "Envoys from many lands",
            "en": "In the year 666, the Tang court arrives in splendour. Emperor Gaozong climbs Taishan to perform the rites, and with him come envoys from many lands, a sign of how far the empire's reach extended, and how much this mountain mattered to those who ruled.",
            "zh": "公元666年，唐高宗登上泰山，举行封禅大典。随行的还有来自各国的使节，场面盛大，正是所谓“万国来朝”。这座山见证的，不只是一个王朝的威仪，也是大唐与四方往来的气象。",
        },
        {
            "title": "Words in the cliff",
            "en": "Sixty years on, in 726, Emperor Xuanzong of Tang leaves a more lasting mark. He has his own account of the rites carved into the rock near the summit, in characters that fill a cliff face 12.3 metres high. Look up, and his words are still there.",
            "zh": "726年，唐玄宗来泰山封禅，并把自己撰写的《纪泰山铭》刻在峰顶附近的崖壁上。整篇碑文高达12.3米，字迹布满石壁。一千多年后的今天，抬头望去，这些文字依然留在山崖之上。",
        },
        {
            "title": "The poet",
            "en": "Around 736, a young poet named Du Fu is travelling in Shandong. He looks up at Taishan and writes that one day he will stand on its highest peak and see every other mountain lie small beneath him. Generations of climbers have carried his words to the top.",
            "zh": "大约在736年，青年杜甫游历山东，来到泰山脚下。他仰望这座巍峨的大山，写下了千古名句：“会当凌绝顶，一览众山小。”从那以后，无数登山的人都把这两句诗带上了山顶。",
        },
        {
            "title": "The goddess of the mountain",
            "en": "In 1008, Emperor Zhenzong of Song performs the rites. Legend says he found a statue of Bixia Yuanjun, the goddess of the mountain, on the summit. Her temple was rebuilt in the Ming and Qing dynasties, and it remains the most visited shrine on Taishan.",
            "zh": "1008年，宋真宗来到泰山封禅。传说他在峰顶发现了一尊碧霞元君的神像。此后，这位泰山女神的祠庙在明清两代多次重修，香火绵延不断，至今仍是泰山上香火最旺的地方。",
        },
        {
            "title": "Qianlong's ten visits",
            "en": "Between 1748 and 1790, the Qianlong Emperor offers sacrifices at Taishan no fewer than ten times. On his first visit, his mother climbs all the way to the summit to worship the goddess. And his court painters set down the mountain's famous pine on silk and paper.",
            "zh": "从1748年到1790年，乾隆皇帝先后十次来泰山祭祀。第一次来时，他的母亲亲自登上峰顶，朝拜碧霞元君。宫廷画家们还把泰山那棵著名的松树画进了画卷，让它留在了纸上。",
        },
        {
            "title": "A scholar on the stairway",
            "en": "In June 1907, a French scholar, Édouard Chavannes, climbs this stairway with a camera. He photographs the temples and steles along the way, and in 1910 publishes the first Western study of the mountain's cult, carrying Taishan's beliefs to readers far away.",
            "zh": "1907年6月，法国学者沙畹沿着石阶登上泰山。他一路拍摄庙宇和碑刻，记录下山中的信仰与古迹。1910年，他的专著出版，这是西方第一部研究泰山信仰的著作，让远方的读者认识了泰山。",
        },
        {
            "title": "World Heritage",
            "en": "In 1987, Taishan is inscribed as a World Heritage site, recognised for both its culture and its nature. It is among the very first places in China to receive that honour, a mountain valued as much for its stones and pines as for its stories.",
            "zh": "1987年，泰山被列入世界遗产名录。它同时凭借文化价值和自然价值入选，是中国最早的一批世界遗产之一。千年的碑刻、古松与山石，从此为全世界所珍视。",
        },
        {
            "title": "Climb the stairway",
            "en": "Today, about 6,600 steps lead from the Red Gate to the South Gate to Heaven. A cableway now runs up from Zhongtianmen, but many people still choose to climb through the night, step by step, to stand on top when the sun rises over the eastern mountain.",
            "zh": "今天，从红门到南天门，约有六千六百级石阶。虽然从中天门已经有索道可以上山，但仍有许多人选择连夜攀登，一级一级走上山顶，只为在破晓时分，看一眼东岳的日出。",
        },
    ],
    # Huashan
    "huashan-history": [
        {
            "title": "A temple for the mountain",
            "en": "This is Huashan, the steepest of China's Five Great Mountains. In 134 BC, Emperor Wu of Han builds a temple at its foot for the god of the mountain. From the Han dynasty onward, Huashan is honoured as the Western Mountain, the western one of the five.",
            "zh": "这里是华山，五岳之中最险峻的一座。公元前134年，汉武帝在山脚下为华山之神修建了庙宇。从汉代开始，华山便被尊为五岳中的西岳，与东岳泰山遥遥相望。",
        },
        {
            "title": "A path up the gorge",
            "en": "Sometime in the third and fourth centuries, the first trail is cut up the Huashan gorge, and it is widened above all in the Tang. For centuries it remains the only way to the top, which gave rise to an old saying: since ancient times, one road up Huashan.",
            "zh": "大约在公元3到4世纪，人们沿着华山峪开凿出第一条登山路，后来主要在唐代得到拓宽。此后数百年间，这都是上山的唯一道路，于是便有了那句流传至今的话：“自古华山一条路。”",
        },
        {
            "title": "Revelations on the mountain",
            "en": "In the fifth century, a Daoist named Kou Qianzhi, founder of the Northern Celestial Masters, receives revelations here on Huashan. From then on, hermits and Daoist temples find a place among its cliffs and valleys, and the mountain becomes a home for those who seek the Way.",
            "zh": "公元5世纪，北天师道的创立者寇谦之在华山受道。从那时起，华山的峭壁与深谷间渐渐有了隐士的身影和道观的钟声，这座山也成为修道之人心中的栖居之所。",
        },
        {
            "title": "The Tang emperors' mountain",
            "en": "In the eighth century, Emperor Xuanzong of Tang names Huashan the sacred mountain of his family. And the poet Li Bai imagines how it came to be: a giant who split the mountains apart, sending the waves roaring out to the eastern sea.",
            "zh": "8世纪，唐玄宗将华山定为唐朝皇室的本命山。诗人李白也被它的气势折服，写下“巨灵咆哮擘两山，洪波喷流射东海”，想象巨神劈开山岭、洪水奔向东海的壮阔景象。",
        },
        {
            "title": "The sleeping hermit",
            "en": "Between 954 and 989, the Daoist Chen Tuan makes his home on Huashan, spending his last years as a hermit on the West Peak. He is remembered above all for his sleep: it is said he could sleep for months at a time.",
            "zh": "954年到989年间，道士陈抟隐居在华山之中，晚年就在西峰修行。关于他，最为人津津乐道的是他的睡功，据说他一睡便是好几个月，因此被后人称为“睡仙”。",
        },
        {
            "title": "The plank walk",
            "en": "In the thirteenth century, followers of the Daoist master He Zhizhen are believed to have built the plank walk: wooden boards pinned to a sheer cliff face on the South Peak. Then, in the 1230s, the Quanzhen school takes charge of every temple on the mountain.",
            "zh": "13世纪，据信是道士贺志真的弟子们修建了长空栈道，把一块块木板钉在南峰的绝壁之上，悬于万丈深渊之上。到了13世纪30年代，全真派接管了华山上所有的道观，华山道教从此由全真一脉主持。",
        },
        {
            "title": "The painters' Huashan",
            "en": "In 1573, the painter Lu Zhi copies a famous album of Huashan by Wang Lü, who painted it after climbing the mountain in 1383. Look closely at those pages, and the narrow ridges and ladders seem hardly changed from the ones you would climb today.",
            "zh": "1573年，画家陆治临摹了王履的《华山图册》。那套图册是王履在1383年登上华山之后画下的。翻开画页，那些狭窄的山脊和陡峭的天梯，和今天我们看到的几乎一模一样。",
        },
        {
            "title": "A contest of swords (fiction)",
            "en": "In 1957, Jin Yong's novel The Legend of the Condor Heroes begins to appear. Its sword contest on the summit of Huashan is pure invention, made up for the story, and yet it makes the mountain famous across the Chinese-speaking world.",
            "zh": "1957年，金庸的武侠小说《射雕英雄传》开始连载。书中的“华山论剑”完全是虚构的情节，却让华山的名字传遍了整个华语世界，成为无数读者心中的江湖圣地。",
        },
        {
            "title": "A national scenic area",
            "en": "In 1982, Huashan is named among China's very first national scenic areas. In the 1990s a cableway reaches the North Peak, and in 1998 a new path opens around Green Dragon Ridge, giving climbers another way up.",
            "zh": "1982年，华山入选第一批国家重点风景名胜区。20世纪90年代，索道修到了北峰；1998年，一条绕过苍龙岭的新路也正式开通，上山的路从此不止一条。",
        },
        {
            "title": "From the North Peak to the West",
            "en": "Today, the trail sets out from the North Peak and climbs along Green Dragon Ridge, through the Golden Lock Pass and over the South Peak, at 2,155 metres, before reaching the West Peak. Every stretch of the way is cut into steps in the rock.",
            "zh": "今天，步道从北峰出发，沿着苍龙岭一路向上，穿过金锁关，翻过海拔2,155米的南峰，最后抵达西峰。脚下的每一步，都是在山石上一级一级凿出的台阶。",
        },
    ],
    # Emeishan
    "emeishan-history": [
        {
            "title": "A first temple",
            "en": "Welcome to Mount Emei, in Sichuan. Tradition holds that in the first century, China's very first Buddhist temple was built here on these slopes. In time, Emei becomes one of the Four Sacred Mountains of Chinese Buddhism, and pilgrims have climbed it ever since.",
            "zh": "欢迎来到峨眉山。相传早在公元1世纪，中国的第一座佛教寺院就建在这座山上。后来，峨眉山成为中国佛教四大名山之一，千百年来，朝山礼佛的人沿着山道络绎不绝。",
        },
        {
            "title": "The temple of Puxian",
            "en": "Between 397 and 401, the monk Huichi founds a temple here, first named for Puxian, the bodhisattva of practice. From then on, Emei is known as Puxian's mountain. The temple still stands, known today as Wannian Temple.",
            "zh": "397年到401年间，慧持和尚入蜀，在峨眉山建寺，最初取名普贤寺。从此，峨眉山成为普贤菩萨的道场。这座寺院历经一千六百多年，一直延续至今，就是今天的万年寺。",
        },
        {
            "title": "The Giant Buddha",
            "en": "Below the mountain, where three rivers meet, the monk Hai Tong begins in 722 to carve a Buddha into the cliff, 71 metres tall. The work is vast, and it is his disciples who finally complete it, in 803.",
            "zh": "在峨眉山下，三江汇流之处，海通和尚从722年起开始在崖壁上开凿一尊大佛。这尊大佛高71米，工程浩大，直到803年才由他的弟子最终完成。这就是闻名天下的乐山大佛。",
        },
        {
            "title": "The Emei moon",
            "en": "In the eighth century, the young Li Bai stays at the temple. He writes of a half-moon hanging over Mount Emei in autumn, its light flowing down the river, one of the best-loved images in all of Chinese poetry.",
            "zh": "8世纪，青年李白曾在峨眉山的寺中留宿。他写下“峨眉山月半轮秋，影入平羌江水流”，秋夜半轮明月挂在山头，月影随江水缓缓流去，成为千古传诵的名句。",
        },
        {
            "title": "Puxian on his elephant",
            "en": "In 980, a bronze statue of Puxian riding a white elephant is cast for the temple. It stands 7.35 metres tall. More than a thousand years later, it is still there, the bodhisattva calm upon his elephant's back.",
            "zh": "980年，寺中铸造了一尊普贤菩萨骑白象的铜像，高7.35米。一千多年过去了，寺院几经变迁，这尊铜像依然稳稳地矗立在原地，静静地注视着来往的香客。",
        },
        {
            "title": "The Buddha's light",
            "en": "During the Song dynasty, the poet Fan Chengda describes the Buddha's light: a rainbow halo that rings your own shadow on the clouds below the summit. The clouds, he writes, always come first. Wait here long enough, and you may see it too.",
            "zh": "宋代诗人范成大记下了峨眉山顶的佛光：一圈彩色的光环，映在下方的云海上，环绕着观者自己的身影。他还写道：“凡佛光欲现，必先布云。”有缘的人，或许也能在这里见到。",
        },
        {
            "title": "A temple on the Golden Summit",
            "en": "In 1377, Huazang Temple is built on the Golden Summit, 3,077 metres up. Here at the very top of the mountain, open to wind and weather, it burns and is rebuilt again and again over the centuries that follow.",
            "zh": "1377年，华藏寺在海拔3,077米的金顶上建成。高山之巅，风急天寒，在此后的数百年间，这座寺庙多次毁于大火，又一次次被人们在原地重新建起，香火始终未断。",
        },
        {
            "title": "A hall without beams",
            "en": "In 1600, the Wanli Emperor marks his mother's birthday by building a brick hall at Wannian Temple, with no wooden beams at all. A year later, fire destroys the temple, but the brick hall, with nothing in it to burn, survives.",
            "zh": "1600年，万历皇帝为母亲祝寿，在万年寺修建了一座砖殿，殿中不用一根木梁。第二年，寺院遭遇大火，许多建筑化为灰烬，这座无梁砖殿却安然无恙，保存了下来。",
        },
        {
            "title": "Monks who fight",
            "en": "Across the sixteenth and seventeenth centuries, writers mention monks practising martial arts in the monasteries of Mount Emei. It becomes one of the traditions of Chinese boxing, a discipline of body and spirit carried on in the quiet of the mountain.",
            "zh": "16、17世纪的文献中，已经提到峨眉山寺院里的僧人习武。在山林古刹之间，晨钟暮鼓伴着拳脚之声，代代相传，峨眉武术也由此成为中国武术的重要传统之一。",
        },
        {
            "title": "Baoguo Temple",
            "en": "In 1703, the Kangxi Emperor gives the temple at the foot of the mountain its name: Baoguo Temple. For most pilgrims, this is where the journey up Mount Emei begins, at the temple gate, with the whole climb still ahead.",
            "zh": "1703年，康熙皇帝为山脚下的这座寺院赐名“报国寺”。今天，大多数朝山的人都从这里出发，踏上登山的路。站在报国寺前，整座峨眉山都还在前方等待。",
        },
        {
            "title": "Fire on the summit",
            "en": "On the 8th of April, 1972, a fire breaks out on the Golden Summit, caused by a power generator. The flames engulf the wooden temple at the top of the mountain, and the blaze burns on for two full days.",
            "zh": "1972年4月8日，金顶上的一台发电机引发了一场大火。火势迅速蔓延，吞没了山顶的木结构寺庙，大火整整燃烧了两天，昔日的殿宇在烈焰中几乎化为灰烬。",
        },
        {
            "title": "World Heritage",
            "en": "In 1996, Mount Emei and the Leshan Giant Buddha are inscribed together as a single World Heritage site, recognised for both their culture and their nature. The sacred mountain and the great Buddha below it are honoured as one.",
            "zh": "1996年，峨眉山与乐山大佛作为一个整体，共同被列入世界遗产名录。这片土地既有千年传承的佛教文化，也有秀美的自然风光，文化与自然价值兼而有之。",
        },
        {
            "title": "Puxian on the summit",
            "en": "On the 18th of June, 2006, the rebuilt temple on the Golden Summit opens. Above it rises a gilded statue of Puxian, 48 metres tall, facing in ten directions, shining over the sea of clouds on a clear day.",
            "zh": "2006年6月18日，金顶重建的寺院正式落成。一尊高48米的镀金普贤像矗立在峰顶，面向十方，在阳光与云海之间熠熠生辉，成为峨眉山最醒目的景象。",
        },
        {
            "title": "Up to the Golden Summit",
            "en": "Today, the trail climbs from Leidongping, past Jieyin Hall, to the Golden Summit, running beside the cableway. One word of advice: keep an eye on your bags. The macaques along the path are bold, and they will ask you for food.",
            "zh": "今天，步道从雷洞坪出发，经过接引殿，沿着索道一路登上金顶。友情提醒：一定要看好自己的背包。沿途的猴子胆子很大，常常会凑到游人身边，伸手讨要食物。",
        },
    ],
    # Yulong Xueshan
    "yulong-history": [
        {
            "title": "The Northern Peak",
            "en": "In the year 784, at the foot of this mountain, the Nanzhao king Yimouxun built the Beiyue Temple and named the mountain the Northern Peak. But for the Naxi people it has always been more than a peak. It is the living form of Sanduo, their protector god.",
            "zh": "公元784年，南诏王异牟寻在这座雪山脚下修建了北岳庙，并把玉龙雪山封为“北岳”。而对纳西人来说，它从来不只是一座山。在他们心中，这里就是守护神三朵的化身，静静守望着山下的家园。",
        },
        {
            "title": "Kublai Khan's title",
            "en": "In 1253, Kublai Khan marched south against the kingdom of Dali, and Lijiang chose to submit. The Mongol prince did not overlook the great white mountain above the valley. He honoured it with an imperial title all its own.",
            "zh": "1253年，忽必烈率军南征大理，丽江归附。这位蒙古王子没有忽略河谷上方那座洁白的雪山，他为玉龙雪山加封了一个响亮的封号：“大圣雪石北岳安邦景帝”。从此，这座神山又多了一份帝王的尊荣。",
        },
        {
            "title": "The Mu family",
            "en": "By 1382, under the Ming dynasty, the Mu family, chieftains of the Naxi, were building their residence in Lijiang. From there they governed the valley beneath the mountain, and their rule would last for centuries. Look down toward the town, and you are looking at the heart of their domain.",
            "zh": "1382年，明代的纳西族土司木氏在丽江修建了自己的府邸，也就是木府。此后的数百年间，木氏家族一直统治着雪山脚下的这片河谷，他们的故事，和这座雪山紧紧连在一起。",
        },
        {
            "title": "Joseph Rock arrives",
            "en": "In 1922 an unusual newcomer arrived: Joseph Rock, a plant hunter. He settled in Nguluko, a village at the very foot of the mountain, and made it his base for the next 27 years, climbing its slopes again and again in search of plants.",
            "zh": "1922年，一位特别的客人来到这里。植物猎人约瑟夫·洛克在雪山脚下的玉湖村住了下来。此后整整27年，玉湖村都是他的大本营，他一次次从这里出发，走上山坡，寻找和采集各种植物。",
        },
        {
            "title": "The Naxi in National Geographic",
            "en": "Two years later, in 1924, Rock's articles began appearing in National Geographic. Through them, readers around the world came to know the Naxi and their snow mountain. Meanwhile he kept shipping home plant specimens, thousands of them, gathered from these slopes and valleys.",
            "zh": "1924年，洛克开始在《国家地理》杂志上发表文章。通过他的文字和照片，全世界的读者认识了纳西人，也认识了这座雪山。与此同时，他还把数以千计的植物标本源源不断地寄了回去。",
        },
        {
            "title": "Turned back by the weather",
            "en": "In 1938, the Australian climber Marie Byles led an expedition toward Shanzidou, the highest peak of Jade Dragon. The mountain had other plans. Bad weather closed in, and the team was forced to turn back while the summit was still above them.",
            "zh": "1938年，澳大利亚登山家玛丽·拜尔斯带领一支队伍，向玉龙雪山的主峰扇子陡发起攀登。然而山上的天气说变就变，恶劣的天气迫使他们在峰顶下方折返，最终与顶峰擦肩而过。",
        },
        {
            "title": "Climbed once",
            "en": "On the 8th of May, 1987, two American climbers reported reaching the summit of Shanzidou, 5,596 metres high. It remains the only ascent ever made. Yet no photograph from the top exists, and to this day some people still doubt it.",
            "zh": "1987年5月8日，两名美国登山者报告说，他们登上了海拔5596米的扇子陡。这是这座山峰唯一的一次登顶记录。可是，他们没有留下峰顶的照片，所以直到今天，仍有人对此心存怀疑。",
        },
        {
            "title": "Earthquake and heritage",
            "en": "In February 1996, the ground shook beneath Lijiang. An earthquake killed as many as 322 people. The old town was carefully rebuilt, and in December 1997, less than two years later, it was inscribed as a World Heritage site.",
            "zh": "1996年2月，丽江发生强烈地震，多达322人遇难。地震过后，人们重建了这座古城。1997年12月，雪山脚下的丽江古城被列入世界遗产名录，在灾难之后迎来了新生。",
        },
        {
            "title": "Pictures for words",
            "en": "In 2003, another treasure of the Naxi gained world recognition. The manuscripts of the Dongba priests, written not in letters but in pictographs, were added to UNESCO's Memory of the World register. Here, every word is a little picture.",
            "zh": "2003年，纳西文化的又一件瑰宝走向世界。纳西族东巴祭司用象形文字书写的东巴古籍，被列入联合国教科文组织的《世界记忆名录》。在这些古籍里，每一个字都像一幅小小的画。",
        },
        {
            "title": "A stage below the snow",
            "en": "In 2006, the foot of the mountain became a stage. Zhang Yimou's Impression Lijiang opened in an open-air theatre here, with hundreds of local performers, and behind them the real snow peaks, a backdrop no set designer could ever build.",
            "zh": "2006年，雪山脚下多了一座舞台。张艺谋导演的《印象·丽江》在这里的露天剧场上演，数百名当地演员登台演出。他们身后没有布景，只有真实的雪峰，那就是最壮丽的天然背景。",
        },
        {
            "title": "Up to the glaciers",
            "en": "In 2007, a cableway began lifting visitors to 4,506 metres, just below the mountain's 19 glaciers. Together their ice covers 11.61 square kilometres. But as the climate warms, the glaciers have been shrinking, retreating a little further up the slopes.",
            "zh": "2007年，一条索道开始把游客送上海拔4506米的高处，来到玉龙雪山19条冰川的脚下。这些冰川的总面积为11.61平方公里。然而随着气候变暖，冰川正在一点点退缩。",
        },
        {
            "title": "Spruce Meadow",
            "en": "Today, a short ropeway carries you up to Spruce Meadow, at 3,240 metres. It is a clearing in the forest, right beneath the peaks. A boardwalk loops all the way around the meadow, so you can walk it slowly and take in the mountain above.",
            "zh": "今天，一条短索道就能把你带到海拔3240米的云杉坪。这是群峰之下、密林之间的一片草甸。木栈道环绕草甸一周，你可以慢慢走上一圈，抬头便是巍峨的玉龙雪山。",
        },
    ],
    # Fuji
    "fuji-history": [
        {
            "title": "The first ascent",
            "en": "Mount Fuji has been sacred for as long as people have looked up at it. Legend says the first to reach its summit, in the year 663, was En no Gyōja, a mountain ascetic said to fly up by night. Even then, Fuji was a god, worshipped from below.",
            "zh": "富士山自古就是一座圣山。传说在663年，第一个登上山顶的人是修验道之祖役行者，据说他在夜里飞上了山巅。那时候，富士山已经是一位神明，人们只在山脚下遥遥礼拜。",
        },
        {
            "title": "The Jōgan eruption",
            "en": "Between 864 and 866, Fuji erupted on its north-west flank in what is called the Jōgan eruption. Lava poured into a lake at the mountain's foot and split it in two. On that cooled lava, the Aokigahara forest would slowly grow.",
            "zh": "864年到866年间，富士山西北山腰发生了一次大喷发，史称贞观大喷发。滚滚熔岩流进山脚的湖泊，把它一分为二。后来，在冷却的熔岩上，慢慢长出了一片森林，那就是青木原树海。",
        },
        {
            "title": "A temple on the summit",
            "en": "In 1149, a monk named Matsudai Shōnin, who climbed Fuji again and again, built the Dainichi-ji temple right on the crater rim. Where he led, pilgrims followed, dressed in white, climbing all the way to worship at the top.",
            "zh": "1149年，末代上人一次又一次登上富士山，并在火山口边缘修建了大日寺。从此，身着白衣的朝圣者追随他的脚步，一路攀登，到山顶参拜。这座山，渐渐成了人们用双脚去朝拜的圣地。",
        },
        {
            "title": "The Hōei eruption",
            "en": "On the 16th of December, 1707, Fuji erupted for the last time so far. The Hōei eruption blasted a new crater into its south-east flank. For two weeks ash rained down on the villages below, and as far as Edo, 100 kilometres away.",
            "zh": "1707年12月16日，富士山迎来了迄今最近的一次喷发，史称宝永大喷发。这次喷发在东南山腰炸出了一个新的火山口。整整两周，火山灰落满山下的村庄，一直飘到百公里外的江户。",
        },
        {
            "title": "The pilgrims' societies",
            "en": "In 1733, the ascetic Jikigyō Miroku fasted to death at Eboshi-iwa, a rock on the Yoshida Trail. His teaching spread the Fuji-kō, pilgrim societies whose members saved up together, so that, in turn, they could send their own to the summit.",
            "zh": "1733年，修行者食行身禄在吉田口登山道的乌帽子岩绝食入定。他的教义让富士讲在民间盛行起来。讲社的成员们一起攒钱，轮流派人登上山顶，替大家完成朝拜的心愿。",
        },
        {
            "title": "Thirty-six Views",
            "en": "Around 1831, the artist Hokusai published his Thirty-six Views of Mount Fuji. Among them is the Red Fuji, glowing at dawn. These prints travelled the world, and helped make this mountain the emblem of Japan, the shape that so many people picture first.",
            "zh": "大约在1831年，葛饰北斋出版了《富岳三十六景》，其中就有那幅晨光中通体赤红的“赤富士”。这些版画后来漂洋过海，传遍世界，让富士山成为日本最鲜明、最为人熟知的象征。",
        },
        {
            "title": "A woman on the summit",
            "en": "In the autumn of 1832, women were still barred from the upper mountain. Takayama Tatsu found a way. Dressed as a man, she climbed with a Fuji-kō group, and became the first woman on record to stand at the top.",
            "zh": "1832年秋天，女性仍然被禁止登上富士山的上部。高山たつ却没有放弃，她女扮男装，跟随富士讲的队伍一路攀登，最终成为有记载的第一位登上山顶的女性。",
        },
        {
            "title": "The first foreigner",
            "en": "In September 1860, Sir Rutherford Alcock, Britain's first envoy to Japan, climbed Fuji, the first foreigner known to have done so. Seven years later, in 1867, Lady Fanny Parkes became the first foreign woman to reach the top.",
            "zh": "1860年9月，英国首任驻日公使阿礼国登上了富士山，他是已知第一位登顶的外国人。七年之后的1867年，帕克斯夫人也站上了山顶，成为第一位登顶富士山的外国女性。",
        },
        {
            "title": "Open to all",
            "en": "In 1872, a government decree ended the ban on women climbing sacred mountains. The pilgrims in white kept coming, with their staffs and bells. But now they shared the path with others too, ordinary walkers and scientists.",
            "zh": "1872年，政府颁布法令，废除了禁止女性攀登圣山的规定。身着白衣、手持金刚杖、摇着铃铛的朝圣者依旧络绎不绝，只是如今，山路上又多了普通登山者和科学家的身影。",
        },
        {
            "title": "Weather on the summit",
            "en": "In 1932, a weather station opened on Kengamine, Fuji's highest point. People staffed it all year round, through every winter, for 72 years. In 1964 a radar dome was added, able to spot typhoons 800 kilometres away.",
            "zh": "1932年，富士山最高点剑峰上建起了一座气象站，一年四季都有人值守，前后长达72年。1964年，这里又建起了雷达圆顶，能够观测到800公里外的台风。",
        },
        {
            "title": "A road to the Fifth Station",
            "en": "That same year, 1964, the Fuji Subaru Line opened, a toll road climbing to 2,305 metres. Where pilgrims once walked up from far below, most climbers now begin at the Fifth Station, halfway up the old pilgrims' trail.",
            "zh": "同样在1964年，富士斯巴鲁线开通，这条收费公路盘山而上，一直通到海拔2305米。从前的朝圣者要从山脚一步步走上来，如今，大多数登山者都从五合目出发，而那里，正是古老朝圣之路的中途。",
        },
        {
            "title": "World Heritage",
            "en": "In June 2013, Fujisan was listed as a World Heritage site, as a sacred place and source of artistic inspiration. The listing includes its shrines, trails and lakes, among them the Kitaguchi Hongū shrine, where the Yoshida Trail begins.",
            "zh": "2013年6月，富士山以“信仰的对象与艺术的源泉”之名列入世界遗产。列入的不只是山体本身，还有山麓的神社、登山道和湖泊，比如吉田口登山道的起点，北口本宫富士浅间神社。",
        },
        {
            "title": "The Yoshida Trail",
            "en": "Today, the Yoshida Trail climbs from the Fifth Station, past the huts of the seventh and eighth stations, to the crater rim. It is open from July to September. Climbers now book ahead and pay a fee before they set out.",
            "zh": "今天，吉田路线从五合目出发，经过七合目和八合目的一座座山屋，一路登上火山口边缘。步道每年7月到9月开放，登山者需要提前预约，并缴纳费用。脚下这条路，延续着数百年来的朝圣足迹。",
        },
    ],
    # Takao
    "takao-history": [
        {
            "title": "Gyōki founds Yakuōin",
            "en": "Mount Takao rises at the western edge of Tokyo, and it has been holy ground for well over a thousand years. Tradition says that in 744 the monk Gyōki founded a temple here on the emperor's order, to guard the eastern provinces. It was named for Yakushi, the Medicine Buddha.",
            "zh": "高尾山位于东京西郊，千百年来一直是一座灵山。相传在744年，僧人行基奉圣武天皇之命在这里创建寺院，护佑东国。寺中供奉药师如来，因此得名药王院。",
        },
        {
            "title": "The tengu's mountain",
            "en": "Around 1375, the monk Shungen revived the temple, centring it on Iizuna Daigongen, a deity served by tengu, the winged mountain spirits of Japanese folklore. From then on, Takao became a centre of tengu worship.",
            "zh": "大约1375年，僧人俊源奉饭绳大权现为本尊，让寺院重获新生。天狗是这位权现的眷属，从此，高尾山成为天狗信仰的圣地。今天走在山上，你仍会处处看到天狗的身影。",
        },
        {
            "title": "Hachiōji Castle falls",
            "en": "In the 16th century, Hōjō Ujiteru, lord of Hachiōji Castle, protected Takao and banned the cutting of its bamboo. But on the 23rd of June, 1590, Hideyoshi's army stormed his castle and took it in a single day.",
            "zh": "八王子城主北条氏照一直庇护着高尾山，还下令禁止砍伐山上的竹林。然而在1590年6月23日，丰臣秀吉的大军攻打八王子城，仅仅一天，这座城就陷落了。",
        },
        {
            "title": "Pilgrims' societies",
            "en": "In 1729, the Iizuna Gongen hall was built. Villages all across the Kantō region formed Takao-kō, pilgrim groups who made the journey here together, and the people of Hachiōji climbed the mountain to pray for protection against fire.",
            "zh": "1729年，饭绳权现堂落成。关东各地的村庄纷纷组成“高尾讲”，成群结伴，远道前来参拜。山下八王子的居民也常常登上这座山，在权现堂前祈求远离火灾，平安消灾。",
        },
        {
            "title": "The Great Main Hall",
            "en": "In 1901, the temple's present main hall, the Great Main Hall, was built. By then, prints of the day already showed Takao's maples as Tokyo's great sight of November, when the whole mountain turns red and gold.",
            "zh": "1901年，寺院现在的大本堂建成。在那个年代的版画里，高尾山的红叶已经被描绘成东京十一月最美的风景。每到深秋，满山枫叶层层染红，游人纷至沓来，至今依然如此。",
        },
        {
            "title": "The mountain shrinks",
            "en": "In 1925, surveyors measured the mountain again, after the great earthquake of 1923. They found the summit had dropped, from 601.6 metres to 600.3 metres. Today, the official height of Mount Takao is 599 metres.",
            "zh": "1923年关东大地震之后，人们在1925年重新测量了高尾山。结果发现，山顶从601.6米降到了600.3米，山真的变矮了。如今，高尾山的官方高度是599米。",
        },
        {
            "title": "The cable car opens",
            "en": "On the 21st of January, 1927, the cable car from Kiyotaki opened. In its first year it carried 351,000 people. Its steepest stretch climbs at 31 degrees, making it the steepest railway in all of Japan.",
            "zh": "1927年1月21日，从清泷出发的缆车正式开通，第一年就运送了约35万人次，热闹非凡。缆车最陡的一段坡度达到31度，是日本坡度最大的铁路，坐在车厢里，能明显感到山势的陡峭。",
        },
        {
            "title": "A railway and a park",
            "en": "1967 brought two changes. In October, the Keiō line reached Takaosanguchi, at the foot of the mountain, bringing the city right to the trailhead. Then in December, these forests became the Meiji no Mori Takao Quasi-National Park.",
            "zh": "1967年，高尾山迎来两件大事。10月，京王线通到了山脚下的高尾山口站，从东京市区乘电车就能直达登山口。12月，这片森林被指定为明治之森高尾国定公园，从此受到保护。",
        },
        {
            "title": "The Tōkai Nature Trail",
            "en": "In 1974, Japan's first long-distance trail was completed: the Tōkai Nature Trail, running 1,697 kilometres from Takao all the way to Minō, near Osaka. And the very first step of that long journey is right here, in this park.",
            "zh": "1974年，日本第一条长距离自然步道东海自然步道建成。它从高尾出发，一路延伸1697公里，直到大阪附近的箕面。而这条漫长步道的起点，就在这座公园里。",
        },
        {
            "title": "Three Michelin stars",
            "en": "In 2007, the Michelin Green Guide gave Mount Takao its highest rating, three stars, and the mountain has kept them ever since. Look out on a clear day, and you may see Fuji standing beyond the ridges.",
            "zh": "2007年，《米其林绿色指南》授予高尾山最高的三星评级，此后一直保持至今。天气晴朗的日子里，站在山顶远远望去，富士山就静静地立在层层山岭之后，轮廓清晰可见。",
        },
        {
            "title": "A road under the mountain",
            "en": "In March 2012, the Ken-ō Expressway opened, running through two tunnels bored beneath the mountain itself, near the foot of the trail. Above, the hikers climb on. Below, the traffic passes by, unseen and unheard.",
            "zh": "2012年3月，圈央道正式通车。这条高速公路从山体下方开凿的两条隧道中穿过，位置就在登山口附近。山上，人们照常沿着步道登山；山下，车流悄然穿行，彼此互不打扰。",
        },
        {
            "title": "Trail 1 today",
            "en": "Today, some 2.5 million people climb Takao every year. Trail 1, the main route, leads past the temple and an old cedar tree, and reaches the summit in about 90 minutes. It is a gentle walk, so close to the city.",
            "zh": "如今，每年约有250万人登上高尾山。主路线一号路经过寺院和古老的杉树，大约90分钟就能登顶。离城市这么近，却有这样一座灵山，这正是高尾山的魅力所在。",
        },
    ],
    # Tateyama
    "tateyama-history": [
        {
            "title": "The bear and the white hawk",
            "en": "Tateyama rises above the plains of Toyama, and its story begins with a legend. In the year 701, a young man named Saeki no Ariyori followed a white hawk and a wounded bear into a cave. There, the bear became Amida Buddha, and Ariyori opened Tateyama, one of Japan's three holy mountains.",
            "zh": "立山的故事，要从一个传说讲起。相传在701年，青年佐伯有赖追随一只白鹰和一头受伤的熊，走进了一个洞窟。就在洞中，那头熊竟化身为阿弥陀佛。佐伯有赖由此开辟了立山，这座山也成为日本三灵山之一。",
        },
        {
            "title": "A warlord crosses the range",
            "en": "In 1584, the story turns to war. The warlord Sassa Narimasa is said to have crossed these mountains to urge Tokugawa Ieyasu to take up arms against Hideyoshi once more. He failed. And the route he took over the range is still debated today.",
            "zh": "1584年，群山之间走过一位武将。据说佐佐成政翻越这片山脉，去劝说德川家康再次与丰臣秀吉开战。他的游说没有成功，而他究竟走了哪条路线翻越群山，直到今天仍然众说纷纭。",
        },
        {
            "title": "Mandalas carry the mountain",
            "en": "Through the Edo period, the mountain travelled far beyond its own slopes. Priests from the villages at its foot toured Japan carrying painted Tateyama mandalas, showing its hells, its paradise and the legend of its founding. About 50 of these paintings survive.",
            "zh": "江户时代，立山的名声随着画卷走遍了日本。山脚村落的僧人带着立山曼荼罗四处巡游，画中有地狱的苦难，有极乐的光景，也有开山的传说。这样的曼荼罗，如今约有50幅留存下来。",
        },
        {
            "title": "Japan's oldest mountain hut",
            "en": "Up at Murodō stands Japan's oldest mountain hut. Its north building dates from 1726, and the south building followed in 1771. Here, pilgrims bound for the shrine on the summit found a place to rest for the night before climbing on.",
            "zh": "在室堂，矗立着日本最古老的山屋。室堂小屋的北栋建于1726年，南栋则在1771年落成。前往山顶神社参拜的人们，都会在这里歇脚过夜，养足力气，再继续向上攀登。",
        },
        {
            "title": "A steam blast in hell",
            "en": "To the pilgrims, the steaming vents of Jigokudani were hell itself, made real on the mountain. Then, in 1836, the valley saw its first recorded steam blast. Even now, its gas sometimes forces the paths here to close.",
            "zh": "地狱谷里，喷气孔终年冒着白烟，朝圣者把这里看作真实的地狱。1836年，山谷中发生了有记载以来的第一次蒸汽爆发。直到今天，这里的有毒气体仍不时让步道暂时关闭。",
        },
        {
            "title": "Women may climb",
            "en": "Women were long barred from the mountain. Instead, dressed in white, they crossed a cloth-covered bridge at Ashikuraji, praying for paradise. The ban was finally lifted in 1872, and in 1996 the old bridge rite was revived.",
            "zh": "很长一段时间里，女性不能登上立山。她们只能身着白衣，在芦峅寺走过铺着布的桥，祈求往生极乐。1872年，这道禁令终于解除；到了1996年，布桥灌顶会又重新举行。",
        },
        {
            "title": "Foreign climbers",
            "en": "In 1878, a new kind of climber arrived. The British diplomat Ernest Satow made his way up Tateyama and wrote about it in his travel diary. Fifteen years later, in 1893, Walter Weston followed in his footsteps.",
            "zh": "1878年，立山迎来了来自远方的客人。英国外交官萨道义一路攀登，登上了这座灵山，并把沿途见闻写进了自己的旅行日记。十五年后的1893年，沃尔特·韦斯顿也追随而来。",
        },
        {
            "title": "A national park",
            "en": "On 4 December 1934, Tateyama became part of the newly created Chūbu-Sangaku National Park. By then, railway posters were already selling these peaks to travellers, tempting city people up into the high, cool air of the Northern Alps.",
            "zh": "1934年12月4日，立山被划入新设立的中部山岳国家公园。其实在那时，铁路公司的海报就已经在向旅行者推介这片群山，邀请人们乘着火车，走进高山的清凉与壮阔。",
        },
        {
            "title": "The Kurobe Dam",
            "en": "In June 1963, east of the range, the Kurobe Dam was finished after seven years of work, a wall of concrete standing 186 metres high. But the price was heavy. In all, 171 people lost their lives in the building of it.",
            "zh": "1963年6月，在山脉东侧，黑部水坝历经七年施工终于竣工。这道大坝高达186米，横亘在峡谷之间，气势惊人。然而代价同样沉重，这项工程前后共夺去了171人的生命。",
        },
        {
            "title": "The Alpine Route",
            "en": "On 1 June 1971, the Tateyama Kurobe Alpine Route opened. Over its 37 kilometres, buses and ropeways carry visitors all the way to Murodō, at 2,450 metres. And from mid-April, the road runs between walls of snow up to 20 metres high.",
            "zh": "1971年6月1日，立山黑部阿尔卑斯路线正式开通。这条路线全长37公里，巴士和索道把游客一路送到海拔2,450米的室堂。每年4月中旬起，道路两旁耸立着高达20米的雪墙。",
        },
        {
            "title": "A glacier is named",
            "en": "In 2012, scientists confirmed something remarkable. The ice beneath the Gozenzawa snowfield, high on the mountain, was not lying still. It was slowly moving, a true glacier, the first to be recognised anywhere in Japan in modern times.",
            "zh": "2012年，科学家得出了一个令人惊喜的结论：御前泽雪溪下面的冰体并不是静止的，而是在悄悄地、缓缓地流动。这是一条真正的冰川，也是近代以来日本首次确认的冰川。",
        },
        {
            "title": "The climb to Oyama",
            "en": "Today, the climb to Oyama begins at Murodō. The trail passes the Haraidō shrine and rises to the Ichinokoshi saddle. From there, it scrambles up a rocky ridge to Oyama itself, and to its shrine at 3,003 metres.",
            "zh": "今天，登顶雄山的旅程依然从室堂开始。步道先经过祓堂，再缓缓来到一之越鞍部。接下来，要沿着嶙峋的岩石山脊一路攀登，最终抵达海拔3,003米的雄山，以及守在山顶的神社。",
        },
    ],
    # Misen
    "misen-history": [
        {
            "title": "A shrine on the tide",
            "en": "Misen is the holy mountain of Itsukushima, an island in the Inland Sea. Tradition says the first shrine here was founded in 593. Because the whole island was held sacred, the shrine was built out over the water rather than on the land itself.",
            "zh": "弥山，是濑户内海严岛上的圣山。相传早在593年，岛上就建起了最早的神社。整座岛都被视为神圣之地，于是神社没有建在陆地上，而是建在了海面之上，任潮水来来去去。",
        },
        {
            "title": "Kūkai opens Misen",
            "en": "In 806, the monk Kūkai, founder of Shingon Buddhism, is said to have trained on Misen and founded the temple of Daishō-in. The fire he lit for his rite became a flame that has burned ever since.",
            "zh": "806年，相传真言宗开祖空海来到弥山潜心修行，并在这里创建了大圣院。他修法时点燃的火焰，从那以后便再也没有熄灭，一千多年来一直燃烧到今天，被人们称为不灭之火。",
        },
        {
            "title": "Kiyomori's sea palace",
            "en": "Around 1168, the powerful Taira no Kiyomori gave the shrine the form it has today, and made it the shrine of his clan. Ever since then, a gate has stood here in the water, greeting those who come by sea.",
            "zh": "大约在1168年，权倾一时的平清盛奠定了严岛神社今天的格局，并把它定为平氏一族的家族神社。从那时起，这里的海中便一直立着鸟居，静静迎接着从海上远道而来的人们。",
        },
        {
            "title": "The Battle of Itsukushima",
            "en": "In 1555, the island became a battlefield. Mōri Motonari lured Sue Harukata's far larger army onto Itsukushima, then landed behind it under cover of a storm. Afterwards, the blood-soaked soil was carried away, to cleanse the sacred island.",
            "zh": "1555年，宁静的圣岛变成了战场。毛利元就设计把陶晴贤的大军诱上严岛，又趁着暴风雨从背后登陆，发动奇袭。战事结束后，染血的泥土被一一运走，只为让这座神圣之岛重归洁净。",
        },
        {
            "title": "Today's great torii",
            "en": "The great torii you see in the bay today was raised in 1875. When the tide is high, it seems to float on the water. When the tide runs out, you can walk all the way out and stand right beneath it.",
            "zh": "今天矗立在海湾中的大鸟居，建成于1875年。涨潮时，它仿佛静静漂浮在海面上；退潮后，人们可以踏着湿润的滩涂，一步一步走到它的跟前，抬头仰望这座朱红色的巨大鸟居。",
        },
        {
            "title": "Itō's view from the top",
            "en": "Around 1905, Itō Hirobumi, Japan's first prime minister, made a famous remark: the true worth of this celebrated view, he said, lies at the summit. His gift paid to repair the trail climbing up from Daishō-in.",
            "zh": "大约在1905年，日本首任首相伊藤博文曾经这样说：这一名胜真正的价值，在于山顶的眺望。他慷慨捐款，修缮了从大圣院上山的登山道，让更多的人能够一路走上山顶，亲眼看看那片风景。",
        },
        {
            "title": "A protected forest",
            "en": "In 1929, the primeval forest on Misen's north slope was made a Natural Monument. It is an unusual mix: fir and hemlock, trees of cooler places, growing side by side with the evergreens of a warm climate.",
            "zh": "1929年，弥山北坡的原始林被指定为国家天然纪念物。这片森林十分独特：冷杉和铁杉在这里扎根生长，与温暖地带的常绿树比邻而生，共同组成了一片幽深而古老的林海。",
        },
        {
            "title": "The ropeway opens",
            "en": "The year 1959 brought an easier way up. The Miyajima Ropeway opened, climbing from Momijidani to Shishiiwa. Step out at its top station, and the summit of Misen is only about 30 minutes away on foot.",
            "zh": "1959年，上山多了一条轻松的路。宫岛缆车正式开通，从红叶谷一路攀升到狮子岩。走出山上站，沿着山路再步行大约30分钟，就能站上弥山的山顶，把四方的海景尽收眼底。",
        },
        {
            "title": "A flame for Hiroshima",
            "en": "On 1 August 1964, the old fire of this mountain found a new purpose. Fire carried from Misen's eternal flame helped to light the Flame of Peace in Hiroshima. It is meant to keep burning until every nuclear weapon is gone.",
            "zh": "1964年8月1日，弥山的古老火种有了新的使命。弥山不灭之火参与点燃了广岛的和平之火。这团火焰将一直燃烧下去，直到世界上所有的核武器都被彻底废除的那一天。",
        },
        {
            "title": "World Heritage",
            "en": "In 1996, Itsukushima Shrine joined the World Heritage list, and Misen's primeval forest was listed with it. The rest of the mountain became the buffer zone around them, so shrine, sea and forest are protected as one landscape.",
            "zh": "1996年，严岛神社被列入世界遗产名录，弥山的原始林也一同列入其中，山体的其余部分则成为缓冲区。从海上的神社到山上的森林，如今被当作一片完整的风景来共同守护。",
        },
        {
            "title": "A new observatory",
            "en": "In 2013, the observatory on the summit was rebuilt in timber. Climb onto its wooden decks, and the islands of the Inland Sea spread out below you, scattered across the shining water as far as the eye can see.",
            "zh": "2013年，弥山山顶的观景台用木材重新建成，温润的木结构与山石相映。站上观景平台，濑户内海的大小岛屿尽收眼底，星星点点地散落在波光粼粼的海面上，一直延伸到天边。",
        },
        {
            "title": "The Reikadō burns",
            "en": "On 20 May 2026, fire struck the Reikadō, the hall of the eternal flame near the summit. It burned down, as it had once before in 2005. But the monks carried the flame out safely, and the temple plans to rebuild the hall.",
            "zh": "2026年5月20日，山顶附近供奉不灭之火的灵火堂被烧毁，这已是继2005年之后又一次遭遇火灾。所幸僧人们将不灭之火安全移出，火种得以延续，寺方也已计划重建。",
        },
        {
            "title": "The Daishōin route",
            "en": "Today, the Daishōin route climbs stone steps from the temple, past the Dainichidō hall, to the granite summit. Allow between 90 and 120 minutes to reach the top. Along the way, deer wander among the great boulders.",
            "zh": "今天，大圣院路线从寺院出发，沿着石阶经过大日堂，一路登上花岗岩山顶。上山大约需要90到120分钟。沿途常能见到悠闲的鹿群，还有一块块巨大的岩石，静静守在路旁。",
        },
    ],
    # Asahidake
    "asahidake-history": [
        {
            "title": "The mountain blows open",
            "en": "Asahidake is the highest peak in Hokkaido, and an active volcano. About 2,800 years ago, a great steam explosion tore open its west flank. It left behind the horseshoe-shaped Jigokudani crater, which still steams above the trail today.",
            "zh": "旭岳是北海道最高峰，也是一座活火山。大约2,800年前，一次大规模的水蒸气爆发炸开了它的西侧山体，留下了马蹄形的地狱谷爆裂火口。直到今天，火口仍在登山道上方冒着蒸汽。",
        },
        {
            "title": "Playground of the gods",
            "en": "Long before the maps, the Ainu called these mountains Kamui Mintara, the playground of the gods. And the Ainu who lived along the upper Ishikari had their own names for the range, names drawn from the land they knew.",
            "zh": "很久以前，阿伊努人就把这片群山称为Kamui Mintara，意思是“众神的游乐场”。在他们眼中，这里是神灵嬉戏的地方。生活在上川一带的阿伊努人，还为这道山脉取了属于自己的名字。",
        },
        {
            "title": "The last eruption",
            "en": "About 250 years ago, the mountain erupted for the last time that we know of, a small, steam-driven eruption. No one wrote it down. Instead, the mountain kept its own record, in thin layers of ash in the soil.",
            "zh": "大约250年前，旭岳发生了一次小型水蒸气喷发，这是已知最近的一次喷发。当时没有人把它记录下来，但山体自己留下了证据，把这段历史封存在一层层火山灰和泥土之中。",
        },
        {
            "title": "Matsuura maps the interior",
            "en": "In 1858, the explorer Matsuura Takeshirō set out into the wild interior, heading inland towards Tokachi, with Ainu elders as his guides. In his journal, he wrote this peak down under a different name, Ishikaridake.",
            "zh": "1858年，探险家松浦武四郎在阿伊努长者的引导下，深入北海道的内陆，朝着十胜一路前行。他在《十胜日志》中详细记下了沿途的山川，而眼前这座高峰当时被他记为“石狩岳”。",
        },
        {
            "title": "The first snow on record",
            "en": "On 21 September 1888, observers noted the first snow of the season on the peak. It was the start of one of Japan's longest records of first snowfall. The earliest ever came on 6 September 1925, when summer had barely ended.",
            "zh": "1888年9月21日，观测者记下了山顶的第一场雪。从那天起，这里开始了日本历史最长的初冠雪记录之一。记录中最早的一次初雪，出现在1925年9月6日，那时夏天才刚刚过去。",
        },
        {
            "title": "Named Asahidake",
            "en": "For decades, the peak's name kept shifting. Then, in 1910, it was settled as Asahidake, the peak of the morning sun, and the name has stayed ever since. At 2,291 metres, it is the highest point in all of Hokkaido.",
            "zh": "几十年来，这座山的名字几经变化。直到1910年，它才最终定名为旭岳，意思是“旭日之峰”。旭岳海拔2,291米，是整个北海道的最高点，站在这里，可以俯瞰大雪山连绵的群峰。",
        },
        {
            "title": "A hot spring",
            "en": "In 1914, Akutsu Keikichi from Asahikawa found hot water at the foot of the mountain. The spa that grew up there, known as Asahidake Onsen since 1982, became the gateway for everyone heading to the peak.",
            "zh": "1914年，旭川人阿久津启吉在旭岳山脚下发现了涌出的温泉。这处温泉后来逐渐发展起来，自1982年起被命名为旭岳温泉。从此，它成了人们攀登旭岳的门户，许多登山者都从这里出发。",
        },
        {
            "title": "Ōmachi Keigetsu's traverse",
            "en": "In August 1921, the writer Ōmachi Keigetsu crossed the range on foot, all the way from Sōunkyō to Asahidake. He summed up the journey in a single line: climb Fuji to know height, climb Daisetsuzan to know vastness.",
            "zh": "1921年8月，作家大町桂月踏上了大雪山的群峰，从层云峡出发，一路纵走到旭岳。这段漫长而壮阔的山脊之旅让他深有感触，写下了这样一句话：登富士山方知山之高，登大雪山方知山之大。",
        },
        {
            "title": "The first winter ascent",
            "en": "In January 1922, in the depth of winter, five students from the ski club of Hokkaido Imperial University set out from the hot spring. They reached the summit, making the first winter ascent of Hokkaido's highest peak.",
            "zh": "1922年1月，正值隆冬，北海道帝国大学滑雪部的五名学生从温泉出发，踏着积雪向上攀登。他们顶着严寒，最终站上了山顶，完成了北海道最高峰的首次冬季登顶，写下了历史性的一页。",
        },
        {
            "title": "A national park",
            "en": "On 4 December 1934, Daisetsuzan became a national park, covering 2,268 square kilometres. In 1977, it was also made a Special Natural Monument for its alpine flora. And until 2024, it remained the largest national park in Japan.",
            "zh": "1934年12月4日，大雪山被定为国家公园，面积达2,268平方公里。直到2024年，它一直是日本面积最大的国家公园。1977年，这里又因珍贵的高山植物，被定为特别天然纪念物。",
        },
        {
            "title": "The ropeway opens",
            "en": "In 1967, a ropeway opened, lifting walkers from 1,100 metres to Sugatami station at 1,600 metres in about ten minutes, sparing them a long climb. In 2000, the line was renewed with new cabins, and it still carries hikers up today.",
            "zh": "1967年，索道正式开通。只需大约十分钟，就能把游客从海拔1,100米送到1,600米的姿见站，省去了漫长的攀登。2000年，索道更换了新的车厢，继续承载着登山的人们。",
        },
        {
            "title": "From Sugatami to the top",
            "en": "Today, the path from Sugatami leads past Sugatami pond and the steaming vents, where seismometers and cameras keep a constant watch over the volcano. Up on the scree, pikas whistle to one another. And each year, autumn arrives up here first.",
            "zh": "今天，登山道从姿见出发，经过姿见池和冒着蒸汽的喷气孔，地震仪和摄像机在一旁日夜监测着火山的动静。碎石坡上不时传来鼠兔清脆的鸣叫。每一年，秋天总是最早来到这里。",
        },
    ],
}
