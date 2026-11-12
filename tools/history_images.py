"""Historic pictures for the timelines: public-domain and freely licensed images from Wikimedia Commons.

Each picture is fetched as a Commons thumbnail (up to WIDTH px across, which also turns TIFF scans
into JPEG), fitted within the largest the app shows it (MAX_W x MAX_H px), and written to the app's
assets as WebP with its credit, which build_catalogue.py attaches to the timeline events
(hike_timelines.py names pictures by key).

    uv run --project tools python tools/history_images.py

Writes app/src/main/assets/images/history/<key>.webp and assets-src/images/history/credits.json.
"""

from __future__ import annotations

import io
import json
import re
import time
import urllib.error
import urllib.parse
import urllib.request
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "app/src/main/assets/images/history"
CREDITS = ROOT / "assets-src/images/history/credits.json"
CACHE = ROOT / "assets-src/raw/images"
API = "https://commons.wikimedia.org/w/api.php"
USER_AGENT = "OlympForPICO-asset-pipeline/0.1 (offline image build)"
# One of the standard thumbnail widths Commons asks clients to use (https://w.wiki/GHai).
WIDTH = 1920
# The largest the app draws a picture, in panel pixels: the large event card's picture box
# (TimelinePins.kt: LARGE_CARD_WIDTH 600 dp less 32 dp of padding, PICTURE_MAX_HEIGHT 400 dp) at
# PICO's 2 px per dp. More pixels than this are only scaled away when drawn.
MAX_W, MAX_H = 1136, 800
# The lowest WebP quality whose SSIM matched the JPEG q82 these replaced (docs/v4-notes/apk-size.md).
WEBP_QUALITY = 85

# key -> Commons file and an author to show when the file's own is missing or unhelpful.
PICTURES = {
    "matterhorn-whymper-theodul": {"title": "File:Page 117 - Scrambles amongst the Alps - Whymper.jpg", "author": "Edward Whymper"},
    "matterhorn-dore-summit": {"title": "File:Ascension du mont Cervin, 14 juillet 1865, arrivée au sommet - estampe - Gustave Doré pinx. ; Eugène Cicéri lith. - btv1b53100091n.jpg", "author": "Gustave Doré, Eugène Cicéri"},
    "matterhorn-dore-fall": {"title": "File:Ascension du mont Cervin, 14 juillet 1865, La chute - estampe - Gustave Doré pinx. ; Eugène Cicéri lith. - btv1b531000906.jpg", "author": "Gustave Doré, Eugène Cicéri"},
    "matterhorn-italian-1886": {"title": "File:Phot. du Mont-Cervin du côté italien, don E. Reclus en 1886 - btv1b8528926p.jpg", "author": "Unknown photographer"},
    "matterhorn-breuil-now": {"title": "File:Cervin Breuil.JPG"},
    "matterhorn-mummery": {"title": "File:MumeryOK.jpg", "author": "Maurice Paillon"},
    "matterhorn-zmutt-now": {"title": "File:The Matterhorn's Zmutt Ridge (27049392841).jpg"},
    "matterhorn-hoernli-hut": {"title": "File:Hörnli Hut 2019.jpg"},
    "matterhorn-furggen": {"title": "File:Matterhorn south and east face.jpg"},
    "matterhorn-solvay-1964": {"title": "File:CH-KBAR - Die Solvay-Schutzhütte am Hörnligrat des Matterhorns - KB-019453.tif", "author": "Herbert Maeder"},
    "matterhorn-solvay-now": {"title": "File:Solvayhütte von Hörnlihütte.jpg"},
    "matterhorn-north-face": {"title": "File:Matterhorn - North face (2).jpg"},
    "matterhorn-2015": {"title": "File:Cervino con le frecce tricolori per il 150° anniversario della prima ascesa.jpg"},
    "matterhorn-photochrom": {"title": "File:Gornergrat Railway and Matterhorn, Valais, Alps of, Switzerland-LCCN2001703299.jpg", "author": "Photoglob Co."},
    "matterhorn-riffelberg-now": {"title": "File:3818 - Riffelberg - Matterhorn viewed from Gornergratbahn.JPG"},
    "eiger-wengernalp": {"title": "File:Wengern Alp, Monch and Eiger, Bernese Oberland, Switzerland-LCCN2001701270.jpg", "author": "Photoglob Co."},
    "eiger-station-gletscher": {"title": "File:SBB Historic - F VARIA 00002 052 Jungfraubahn Station Eigergletscher.tiff", "author": "SBB Historic"},
    "eiger-station-wand": {"title": "File:SBB Historic - F VARIA 00002 061 Jungfraubahn Station Eigerwand.tiff", "author": "SBB Historic"},
    "eiger-mittellegi-1921": {"title": "File:Erstbesteiger Mittellegigrat Brawand Maki Steuri Amatter 1921.jpg", "author": "Unknown photographer"},
    "eiger-mittellegi-now": {"title": "File:Arête de Mittellegi - img 35668.jpg"},
    "eiger-maki-1925": {"title": "File:Aritsune Maki & other Jap(anese) alpinists LCCN2014718564.jpg", "author": "Bain News Service"},
    "eiger-nordwand-1919": {"title": "File:ETH-BIB-Eiger, Eiger Nordwand, Schreckhorn v. N. W. aus 3800 m-Inlandflüge-LBS MH01-000288.tif", "author": "Walter Mittelholzer"},
    "eiger-heckmair-route": {"title": "File:Heckmair-Route.jpg", "author": "Kauk0r, after Terra3"},
    "eiger-rockfall-2006": {"title": "File:Eiger Felsabbruch20060721.JPG", "author": "Hadi"},
    "eiger-express": {"title": "File:Eiger Express neben Eiger.jpg"},
    "eiger-scheidegg-photochrom": {"title": "File:Scheidegg, Mount Eiger and Mönch, Bernese Oberland, Switzerland-LCCN2001702407.jpg", "author": "Photoglob Co."},
    "eiger-scheidegg-now": {"title": "File:Eiger und Mönch IMG 9989.jpg"},

    "rigi-felsenkapelle": {"title": "File:Felsenkapelle Rigi Kaltbad 2016-09-26 13.38.14.jpg"},
    "rigi-kloesterli-1818": {"title": "File:Maria zum Schnee, Nach der Natur gez. v. Hauser, 1818.jpg", "author": "Hauser"},
    "rigi-kloesterli-now": {"title": "File:Rigi Kloesterli Chapel in Winter.JPG"},
    "rigi-staffel-1839": {"title": "File:CH-NB - Rigi, Staffel - Collection Gugelmann - GS-GUGE-BLEULER-1-28.tif", "author": "Johann Heinrich Bleuler"},
    "rigi-turner-red": {"title": "File:J. M. W. Turner - The Red Rigi - Google Art Project.jpg", "author": "J. M. W. Turner"},
    "rigi-turner-blue": {"title": "File:Blue Rigi painting.jpg", "author": "J. M. W. Turner"},
    "rigi-victoria-1868": {"title": "File:Queen Victoria, Rigi from Pension Wallis, Lucerne (1868).jpg", "author": "Queen Victoria"},
    "rigi-vitznau-photochrom": {"title": "File:Vitznau, railway, Rigi, Switzerland-LCCN2001703167.jpg", "author": "Photoglob Co."},
    "rigi-steam-now": {"title": "File:CH.LU.Viznau Freibergen Vitznau–Rigi-Railway 2021-05-23 Lok-7 02 16x9-R 15360x8640.jpg", "author": "Roy Egloff"},
    "rigi-kulm-1880": {"title": "File:Johann Heinrich Müller, 1825-1894 E02a Rigi Kulm.JPG", "author": "Johann Heinrich Müller"},
    "rigi-kulm-station-now": {"title": "File:Bahnhof Rigi-Kulm im Winter.jpg"},
    "rigi-kulm-photochrom": {"title": "File:Kulm, view of the Alps, Rigi, Switzerland-LCCN2001703158.jpg", "author": "Photoglob Co."},
    "rigi-electric": {"title": "File:Arth-Rigi-Bahn-bei-Rigi-Kulm.jpg"},
    "rigi-spa": {"title": "File:Spa at Rigi Kaltbad in winter.jpg"},
    "rigi-hotel-photochrom": {"title": "File:Hotel Rigi Kulm and the Alps, Rigi, Switzerland-LCCN2001703160.jpg", "author": "Photoglob Co."},
    "rigi-hotel-now": {"title": "File:Restaurant Rigi Kulm Hotel.jpg"},
    # The scan has a colour chart along the bottom: keep the print only.
    "pilatus-lake-1754": {"title": "File:Zentralbibliothek Zürich - Prospect in welchem der Berühmte Pilatus-See liget Vuë du fameux Lac de Pilate et des Environs - 991151654699705501.jpg",
                          "author": "Unknown artist", "crop": (0.0, 0.0, 1.0, 0.76)},
    "pilatus-dragons-1661": {"title": "File:Pilatus-Drachen 1661.jpg", "author": "Johann Leopold Cysat"},
    "pilatus-mittaggupfi": {"title": "File:Mittagguepfi.JPG"},
    "pilatus-gessner": {"title": "File:Conrad Gessner.jpg", "author": "Johann Theodor de Bry"},
    "pilatus-lake-1747": {"title": "File:Pilatussee 1747.tif", "author": "Unknown artist"},
    "pilatus-lake-now": {"title": "File:Pilatussee.jpg"},
    "pilatus-klimsen-1966": {"title": "File:Klimsenhorn 1966.jpg"},
    "pilatus-bellevue-photochrom": {"title": "File:Pilatus Photochrom.tiff", "author": "Photoglob Zürich"},
    "pilatus-steam-1889": {"title": "File:SBB Historic - F 111 00001 004 - Dampftriebwagen der Pilatusbahn.tiff", "author": "Giorgio Sommer"},
    "pilatus-railcar-now": {"title": "File:PB Bhe 2v2.jpg"},
    "pilatus-kulm-photochrom": {"title": "File:Kulm and Esel, Pilatus, Switzerland-LCCN2001703140.jpg", "author": "Photoglob Co."},
    "pilatus-kulm-now": {"title": "File:Hotel Pilatus-Kulm – facade and terrace.jpg"},
    "pilatus-aerial-1964": {"title": "File:ETH-BIB-Pilatus, Kulm, Klimsenhorn-LBS H1-025686.tif", "author": "Werner Friedli"},
    "pilatus-dragon-ride": {"title": "File:55-PB-Gondel.jpg"},
    "pilatus-tomlishorn-photochrom": {"title": "File:Tomlishorn, II., Pilatus, Switzerland-LCCN2001703144.jpg", "author": "Photoglob Co."},
    "pilatus-tomlishorn-now": {"title": "File:Pilatus Tomlishorn.jpg"},
    "saentis-walser-1760": {"title": "File:CH-KBAR - Der Gletscher auf dem Hohen-Säntis - KB-000170.tif", "author": "After Gabriel Walser"},
    "saentis-seealpsee-1830": {"title": "File:CH-NB - Grafiken Orts- und Landschaftsansichten - GS-GRAF-ANSI-AI-21.tif", "author": "Unknown artist",
                               "crop": (0.12, 0.07, 0.88, 0.82)},
    "saentis-aerial-1919": {"title": "File:ETH-BIB-Säntisgipfel, Lisengrat v. W. aus 3200 m-Inlandflüge-LBS MH01-001149.tif", "author": "Walter Mittelholzer"},
    "saentis-inn-1895": {"title": "File:CH-KBAR - Säntis - KB-030350.tif", "author": "Unknown photographer"},
    "saentis-observatory-1895": {"title": "File:CH-KBAR - Säntis - KB-030346.tif", "author": "Unknown photographer"},
    "saentis-iced": {"title": "File:CH-KBAR - Berggasthaus Säntis und vereiste Wetterwarte - KB-035718.tif", "author": "Unknown photographer"},
    "saentis-hotel-1925": {"title": "File:CH-KBAR - Säntis-Hotel mit Observatorium - KB-035940.tif", "author": "Unknown photographer"},
    "saentis-cable-1935": {"title": "File:CH-KBAR - Säntis-Schwebebahn, Bergstation - KB-033103.tif", "author": "Unknown photographer"},
    "saentis-cable-now": {"title": "File:Säntis Schwebebahn 2020.jpg"},
    "saentis-tv-1958": {"title": "File:CH-KBAR - Säntis Fernsehen UKW - KB-021162.tif", "author": "Herbert Maeder"},
    "saentis-tower": {"title": "File:Säntis Sendeturm.JPG"},
    "saentis-old-station": {"title": "File:Alte Wetterstation auf dem Säntis (2013).jpg"},
    "saentis-lisengrat-1925": {"title": "File:CH-KBAR - Säntisgipfel 2504 m vom Lisengrat aus - KB-035938.tif", "author": "Unknown photographer"},
    "saentis-lisengrat-now": {"title": "File:Der Gipfel des Säntis vom Lisengrat.jpg"},
    "taishan-massif-1913": {"title": "File:Vue du massif - A1354.jpg", "author": "Stéphane Passet, musée Albert-Kahn"},
    "taishan-qin-stele": {"title": "File:秦李斯小篆.jpg"},
    "taishan-pine-1929": {"title": "File:亜細亜大観 06 041 \"五大夫松 （泰山）\".jpg", "author": "亜細亜大観, 1929"},
    "taishan-pine-now": {"title": "File:五大夫松 - Five Senior Official Pines - 2012.06 - panoramio.jpg"},
    "taishan-cypress-1929": {"title": "File:亜細亜大観 06 062 \"漢柏 （泰安）\".jpg", "author": "亜細亜大観, 1929"},
    "taishan-cypress-now": {"title": "File:岱庙汉柏院.jpg"},
    "taishan-moya-1929": {"title": "File:亜細亜大観 06 055 \"唐玄宗泰山紀銘 （泰山）\".jpg", "author": "亜細亜大観, 1929"},
    "taishan-moya-now": {"title": "File:Tai Shan 2015.08.12 13-26-46.jpg"},
    "taishan-bixia-1913": {"title": "File:Bixiaci (\" temple des Nuages Colorés \") - A1366.jpg", "author": "Stéphane Passet, musée Albert-Kahn"},
    "taishan-bixia-now": {"title": "File:Tai Shan 2015.08.12 13-06-19.jpg"},
    "taishan-pine-scroll": {"title": "File:张若霭五大夫松图卷.png", "author": "Zhang Ruoai"},
    "taishan-southgate-1929": {"title": "File:亜細亜大観 06 043 \"南天門 （泰山）\".jpg", "author": "亜細亜大観, 1929"},
    "taishan-southgate-now": {"title": "File:Tai Shan 2015.08.12 12-45-32.jpg"},
    "taishan-summit-1929": {"title": "File:亜細亜大観 06 045 \"玉皇頂 （泰山）\".jpg", "author": "亜細亜大観, 1929"},
    "taishan-summit-now": {"title": "File:泰山玉皇顶.jpg"},
    "taishan-bends-1929": {"title": "File:亜細亜大観 06 040 \"十八盤の遙望 （泰山）\".jpg", "author": "亜細亜大観, 1929"},
    "taishan-bends-now": {"title": "File:Eighteen Twistings 2.jpg"},
    "huashan-temple-1930": {"title": "File:亜細亜大観 09 056 \"華陰廟遠望 （陝西省華州縣）\".jpg", "author": "亜細亜大観"},
    "huashan-temple-now": {"title": "File:Xi Yue Temple.JPG"},
    "huashan-wanglu-1384": {"title": "File:王履华山图册-上海博物馆-1.jpg", "author": "Wang Lü"},
    "huashan-westpeak": {"title": "File:West Peak, Mount Hua 1.jpg"},
    "huashan-chentuan": {"title": "File:陳摶（飛龍全傳）.jpg", "author": "Woodblock print, 1768"},
    "huashan-plankwalk": {"title": "File:Thousand feet.jpg"},
    "huashan-luzhi-1573": {"title": "File:明 陆治 临王履华山图册 1.jpg", "author": "Lu Zhi"},
    "huashan-ridge-now": {"title": "File:1 mount hua shan steps 2011.JPG"},
    "huashan-cableway": {"title": "File:North Peak Cable Car, Mount Hua 1.jpg"},
    "huashan-panorama": {"title": "File:1 mount hua shan china 2011.jpg"},
    "yulong-sanduo": {"title": "File:Lijiang Oct 2007 321.jpg"},
    "yulong-peak-2006": {"title": "File:Yulong mount.jpg"},
    "yulong-mu-zeng": {"title": "File:Mu Zeng as a Monk (木生白画像).jpg", "author": "Unknown artist"},
    "yulong-rock-primula": {"title": "File:Plant inventory; plant material introduced (1897) (14585139147).jpg", "author": "Joseph Rock"},
    "yulong-rock-house": {"title": "File:Former Residence of Joseph Francis Charles Rock in Lijiang 06 2017-09.jpg"},
    "yulong-rock-specimen": {"title": "File:Specimen of Saxifraga rufescens from Psi Shang.jpg", "author": "Joseph Rock"},
    "yulong-range-2009": {"title": "File:Yulong Xueshan 01.JPG"},
    "yulong-main-peak": {"title": "File:Main Peak of Jade Dragon Snow Mountain 20260221 185346.jpg"},
    "yulong-old-town": {"title": "File:1 lijiang old town yulong xueshan 2012.jpg"},
    "yulong-dongba": {"title": "File:Naxi Dongba scripture - Yunnan Provincial Museum - DSC02093.JPG"},
    "yulong-theatre": {"title": "File:Lijiang Yunnan China-Stage-of-Jade-Dragon-Mountain-Theatre-01.jpg"},
    "yulong-glacier-2007": {"title": "File:Glacier at the Jade Dragon Snow Mountain - panoramio.jpg"},
    "yulong-glacier-2023": {"title": "File:没有雪的玉龙雪山冰川公园 01.jpg"},
    "yulong-gondolas": {"title": "File:Gondolas, Jade Dragon Snow Mountain - panoramio.jpg"},
    "huangshan-peaks": {"title": "File:Huangshan pic 4.jpg"},
    "huangshan-meiqing-lotus": {"title": "File:梅清莲花峰图轴.jpg", "author": "Mei Qing"},
    "huangshan-lotus-now": {"title": "File:黄山最高点莲花峰 - panoramio.jpg"},
    "huangshan-ciguang": {"title": "File:IMG 慈光阁.jpg"},
    "huangshan-xuxiake": {"title": "File:Xu Xiake statue, Huangshan, 2021-10-18 01.jpg"},
    "huangshan-shitao": {"title": "File:清 石濤(朱若極) 黃山三十六峰意圖 軸-Thirty-six Peaks of Mount Huang Recollected MET DT375236.jpg", "author": "Shitao"},
    "huangshan-zheng-min": {"title": "File:鄭旼 黃山八景 水墨紙本 九開冊-Eight views of the Yellow Mountains MET DP332573.jpg", "author": "Zheng Min"},
    "huangshan-steps": {"title": "File:Steep steps downhill at Huangshan.jpg"},
    "huangshan-steps-heaven": {"title": "File:Huangshan - Steps to Heaven.jpg"},
    "huangshan-pine": {"title": "File:迎客松 - panoramio.jpg"},
    "huangshan-weather": {"title": "File:黄山风光-光明顶的华东气象站 - panoramio.jpg"},
    "huangshan-pine-1935": {"title": "File:近代 張善子 黃山奇松圖 扇頁-Strange Pine in the Yellow Mountain MET DP162584.jpg", "author": "Zhang Shanzi"},
    "huangshan-clouds": {"title": "File:Un mar de nubes se mantiene en calma a los pies del monte HuangShan (15112652634).jpg"},
    "huangshan-lotus-yuping": {"title": "File:Huangshan, September 2018 35 蓮花峰與玉屏峰.jpg"},
    "emei-scenic": {"title": "File:峨眉山风景区 Mount Emei Scenic Area 06.jpg"},
    "emei-wannian": {"title": "File:Wannian Temple, 2017-09-20 05.jpg"},
    "emei-leshan-1935": {"title": "File:嘉定大佛巖全景.jpg", "author": "峨眉山 guidebook, 1935"},
    "emei-leshan-now": {"title": "File:Leshan Giant Buddha 20260514-5.jpg"},
    "emei-libai": {"title": "File:Liang Kai - Li Bai Strolling.jpg", "author": "Liang Kai"},
    "emei-puxian-980": {"title": "File:Wannian Temple, 2017-09-20 02.jpg"},
    "emei-sunrise": {"title": "File:Sunrise over clouded sea on sumit of Eimei Shan.jpg"},
    "emei-jinding-1935": {"title": "File:峨眉山金頂.jpg", "author": "峨眉山 guidebook, 1935"},
    "emei-jinding-now": {"title": "File:GoldenSummit.JPG"},
    "emei-brick-1935": {"title": "File:萬年寺磚殿.jpg", "author": "峨眉山 guidebook, 1935"},
    "emei-brick-now": {"title": "File:Emeishan, Leshan, Sichuan, China - panoramio - jetsun (23).jpg"},
    "emei-steps-1935": {"title": "File:九十九倒拐道中.jpg", "author": "峨眉山 guidebook, 1935"},
    "emei-baoguo": {"title": "File:Baoguo Temple, Emei, 2017-09-19 01.jpg"},
    "emei-stele-1935": {"title": "File:金頂銅碑.jpg", "author": "峨眉山 guidebook, 1935"},
    "emei-unesco": {"title": "File:Mount Emei Scenic Area, including Leshan Giant Buddha Scenic Area-111498.jpg"},
    "emei-puxian-2006": {"title": "File:Emei summit puxian.JPG"},
    "emei-monkeys-1935": {"title": "File:洗象池月前臺之猿猴.jpg", "author": "峨眉山 guidebook, 1935"},
    "emei-macaque": {"title": "File:Mount Emei Macaque.jpg"},
    # Fuji
    "fuji-mandala": {"title": "File:Fuji Sankei Mandara from Fujisan Hongu Sengen Taisha.png", "author": "Attributed to Kanō Motonobu"},
    "fuji-hoei-1707": {"title": "File:富士山宝永噴火之図.jpg", "author": "Unknown artist, 1707"},
    "fuji-hoei-now": {"title": "File:Mount Hoei and Second Crater of Hoei.jpg"},
    "fuji-hokusai-pilgrims": {"title": "File:Shojin tozan LCCN2008661028.jpg", "author": "Katsushika Hokusai"},
    "fuji-red-fuji": {"title": "File:Katsushika Hokusai - Fine Wind, Clear Morning (Gaifū kaisei) - Google Art Project.jpg", "author": "Katsushika Hokusai"},
    "fuji-kawaguchi-now": {"title": "File:Mount Fuji from Lake Kawaguchi (2015-10-26).jpg"},
    "fuji-omiya-1890": {"title": "File:Mount Fuji from Omiya by Kusakabe Kimbei c1890.png", "author": "Kusakabe Kimbei"},
    "fuji-pilgrim-1890": {"title": "File:Kusakabe Kimbei - 1 Pilgrim going up Fujiyama.jpg", "author": "Kusakabe Kimbei"},
    "fuji-radar": {"title": "File:Fujisan radar dome.jpg", "author": "Jungle"},
    "fuji-fifth-station": {"title": "File:Fuji Subaru Line Fifth Station 01.JPG"},
    "fuji-kitaguchi": {"title": "File:Kitaguchi Hongu Fuji Sengen jinja Torii.jpg"},
    "fuji-crater": {"title": "File:Crater of Mount Fuji & Kengamine.jpg"},
    # Asahidake
    "asahidake-jigokudani": {"title": "File:旭岳からの地獄谷.jpg"},
    "asahidake-daisetsuzan": {"title": "File:Daisetsuzan National Park (44720157870).jpg"},
    "asahidake-fumaroles": {"title": "File:140724 Asahi-dake and Sugatami-no-ike Hokkaido Japan01bs3.jpg"},
    "asahidake-onsen": {"title": "File:Asahidake spa Higashikawa Hokkaido Japan.jpg"},
    "asahidake-omachi": {"title": "File:Omachi Keigetsu.jpg", "author": "Unknown photographer"},
    "asahidake-pond": {"title": "File:Mount Asahi panorama (46537568281).jpg"},
    "asahidake-ropeway": {"title": "File:140724 Asahidake Ropeway Hokkaido Japan02s5.jpg"},
    "asahidake-pika": {"title": "File:Ochotona Hyperborea yesoensis Shikaoi Hokkaido Japan2.jpg"},
    # Misen
    "misen-hiroshige": {"title": "File:Brooklyn Museum - Itsukushima in Aki Province - Utagawa Hiroshige (Ando).jpg", "author": "Utagawa Hiroshige"},
    "misen-kukai": {"title": "File:Portrait of Kobo Daishi (Kukai), 14th century Art Institute of Chicago.jpg", "author": "Unknown artist, 14th century"},
    "misen-kiyomori": {"title": "File:Taira no Kiyomori Portrait by Fujiwara Tamenobu and Takenobu.png", "author": "Fujiwara Tamenobu and Takenobu"},
    "misen-battle": {"title": "File:Battle Itsukushima.jpg", "author": "Utagawa Sadahide"},
    "misen-torii": {"title": "File:Torii of the Itsukushima Shrine (Unsplash).jpg"},
    "misen-daishoin": {"title": "File:MY - Daisho-in Temple on Miyajima, Japan, 2015.jpg"},
    "misen-ropeway": {"title": "File:Miyajima Ropeway Shishiiwa Line 2010.jpg"},
    "misen-peace-flame": {"title": "File:Peace Flame Hiroshima 20120128.JPG"},
    "misen-observatory": {"title": "File:Miyajima, Mount Misen, Japan (48949127661).jpg"},
    "misen-reikado": {"title": "File:Reikado Hall, Mount Misen, Miyajima, Hiroshima, Japan - September 2015.jpg"},
    "misen-summit": {"title": "File:MY - Summit of Mount Misen on Miyajima, Japan, 2015.jpg"},
    # Tateyama
    "tateyama-shrine": {"title": "File:Oyama-jinja (Mine-honsha Shaden).jpg"},
    "tateyama-sassa": {"title": "File:Sasaragoe.jpg", "author": "Utagawa Yoshikata"},
    "tateyama-hut-1909": {"title": "File:室堂小屋.jpg", "author": "Toyama Prefecture"},
    "tateyama-hut-now": {"title": "File:Tateyama Murodo-1.jpg"},
    "tateyama-jigokudani": {"title": "File:Jigokudani from Oyama.jpg"},
    "tateyama-satow": {"title": "File:Ernest Satow, 1895.jpg", "author": "Hakubunkan"},
    "tateyama-poster": {"title": "File:1930s Japan Travel Poster - 14.jpg", "author": "Japanese Government Railways"},
    "tateyama-kurobe": {"title": "File:Kurobe Dam 20141012 130913.jpg"},
    "tateyama-snow-walls": {"title": "File:Tateyama Toll Road and Yuki-no-otani.jpg"},
    "tateyama-summit": {"title": "File:Tateyama summit (51832003054).jpg"},
    # Takao
    "takao-yakuoin": {"title": "File:Tokaosan-Yakuouin 2010.JPG"},
    "takao-tengu": {"title": "File:Takaosan-Yakuouin Tengu.jpg"},
    "takao-hachioji": {"title": "File:Hachioji Castle Honmaru-ato.JPG"},
    "takao-gongen": {"title": "File:Takaosan Izuna Gongen-do 201703.jpg"},
    "takao-maples-print": {"title": "File:Monthly changes of Japanese street-scenes.12.jpg", "author": "Utagawa Yoshimune II"},
    "takao-hondo": {"title": "File:Takaosan Yakuouin hondo.JPG"},
    "takao-cable-car": {"title": "File:Takaotozan funicular 5.jpg"},
    "takao-station": {"title": "File:高尾山口駅駅舎20221009-P1004431.jpg"},
    "takao-tokai-trail": {"title": "File:Tokai Nature Trail in Mt.Takao 01.jpg"},
    "takao-fuji-view": {"title": "File:Gazing at Mount Fuji from Mount Takao, Minami-Asakawamachi, Hachiōji, Tokyo, Japan, 2024 May.jpg"},
    "takao-trail": {"title": "File:Mount Takao - Trail 1 (9406596253).jpg"},
}


def fetch(req: urllib.request.Request) -> bytes:
    """GET with backoff: Commons answers 429 when asked too often."""
    for attempt in range(8):
        try:
            return urllib.request.urlopen(req).read()
        except urllib.error.HTTPError as e:
            if e.code != 429 or attempt == 7:
                raise
            time.sleep(30 * (attempt + 1))
        except urllib.error.URLError:
            if attempt == 7:
                raise
            time.sleep(5 * (attempt + 1))
    raise RuntimeError("unreachable")


def info(title: str, key: str) -> dict:
    cached = CACHE / f"{key}.json"
    if cached.exists():
        return json.loads(cached.read_text())
    q = urllib.parse.urlencode({"action": "query", "format": "json", "titles": title, "prop": "imageinfo",
                                "iiprop": "url|user|extmetadata", "iiurlwidth": WIDTH,
                                "iiextmetadatafilter": "LicenseShortName|Artist"})
    req = urllib.request.Request(f"{API}?{q}", headers={"User-Agent": USER_AGENT})
    page = next(iter(json.loads(fetch(req))["query"]["pages"].values()))
    ii = page["imageinfo"][0]
    meta = ii["extmetadata"]
    artist = re.sub(r"<[^>]+>", "", meta.get("Artist", {}).get("value", "")).strip()
    artist = " ".join(artist.split())
    # Some files put notes in the author field; a name is short, so fall back to the uploader.
    if not artist or len(artist) > 80:
        artist = ii.get("user", "")
    out = {"thumb": ii.get("thumburl") or ii["url"], "page": ii["descriptionurl"],
           "license": meta["LicenseShortName"]["value"], "author": artist}
    CACHE.mkdir(parents=True, exist_ok=True)
    cached.write_text(json.dumps(out, ensure_ascii=False))
    return out


def build(key: str, spec: dict) -> dict:
    meta = info(spec["title"], key)
    raw = CACHE / f"{key}.img"
    if not raw.exists():
        raw.write_bytes(fetch(urllib.request.Request(meta["thumb"], headers={"User-Agent": USER_AGENT})))
        time.sleep(4)
    img = Image.open(io.BytesIO(raw.read_bytes())).convert("RGB")
    if "crop" in spec:
        # (left, top, right, bottom) as fractions of the picture.
        l, t, r, b = spec["crop"]
        img = img.crop((round(l * img.width), round(t * img.height), round(r * img.width), round(b * img.height)))
    img.thumbnail((MAX_W, MAX_H), Image.LANCZOS)
    OUT.mkdir(parents=True, exist_ok=True)
    (OUT / f"{key}.jpg").unlink(missing_ok=True)   # written as JPEG before V4
    out = OUT / f"{key}.webp"
    img.save(out, "WEBP", quality=WEBP_QUALITY, method=6)
    author = spec.get("author") or meta["author"] or "Unknown"
    print(f"{key}: {img.width}x{img.height}, {out.stat().st_size // 1024} KB  {meta['license']}, {author}")
    return {"asset": f"images/history/{out.name}", "author": author, "license": meta["license"], "url": meta["page"]}


def main() -> None:
    credits = {key: build(key, spec) for key, spec in PICTURES.items()}
    CREDITS.parent.mkdir(parents=True, exist_ok=True)
    CREDITS.write_text(json.dumps(credits, indent=2, ensure_ascii=False) + "\n")


if __name__ == "__main__":
    main()
