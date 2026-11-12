"""Revises .scratch/design-spec.json (revision 13, the V2 design) to the V4 UI, in place.

Run:  python3 tools/design_spec_v4.py && python3 tools/design_implementation_map.py

V3 and V4 changed the chrome without revising the spec, so PICO's design-fidelity gate kept asking
for parts that no longer exist (the plan sheet, zoom and play buttons, the Explore button and pager)
and knew nothing of the side tabs, the weather strip, Settings or the tour. This removes the former,
adds the latter, and moves the map-style toggle to its rail. It is idempotent: it rebuilds from the
revision-13 entities it finds, and running it on a revised spec changes nothing. The file keeps its
one-space JSON layout. preview.html was rendered from revision 13 and is not re-rendered here.
"""
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
PATH = ROOT / ".scratch/design-spec.json"
spec = json.loads(PATH.read_text(encoding="utf-8"))

REMOVED_NODES = {
    # Carousel bar: credits moved into Settings; tapping a mountain explores it, so no button or pager.
    "credits-button", "bar-actions", "explore-button", "carousel-pager", "hike-row", "hike-name",
    # Hike strip: no plan sheet, zoom or play buttons (pinch zooms; the narration plays stories).
    "plan-button", "zoom-buttons", "zoom-out-button", "zoom-in-button", "play-button", "pause-button",
    "style-toggle", "plan-sheet", "plan-body", "plan-divider", "departure-stepper",
    # The carousel previews a hike by its length, climb and grade; the hike strip has the descent.
    "hike-descent", "hike-descent-icon", "hike-descent-value",
}
REMOVED_NODES |= {n["id"] for n in spec["nodes"] if n["id"].startswith("plan-")}
REMOVED_ACTIONS = {"toggle-play", "open-plan", "close-plan", "step-departure"}
REMOVED_ASSETS = {"icon-info", "icon-play", "icon-pause", "icon-zoom-out", "icon-zoom-in"}
REMOVED_TRANSITIONS = {"t-explore"}

spec["nodes"] = [n for n in spec["nodes"] if n["id"] not in REMOVED_NODES]
spec["actions"] = [a for a in spec["actions"] if a["id"] not in REMOVED_ACTIONS]
spec["assets"] = [a for a in spec["assets"] if a["id"] not in REMOVED_ASSETS]
spec["transitions"] = [t for t in spec["transitions"] if t["id"] not in REMOVED_TRANSITIONS]
nodes = {n["id"]: n for n in spec["nodes"]}
actions = {a["id"]: a for a in spec["actions"]}
assets = {a["id"]: a for a in spec["assets"]}


def node(id, **fields):
    n = {"id": id, **fields}
    if id in nodes:
        nodes[id].clear()
        nodes[id].update(n)
    else:
        spec["nodes"].append(n)
        nodes[id] = n


def action(id, **fields):
    a = {"id": id, **fields}
    if id in actions:
        actions[id].clear()
        actions[id].update(a)
    else:
        spec["actions"].append(a)
        actions[id] = a


def asset(id, src, purpose, alt):
    a = {"id": id, "kind": "icon", "src": src, "purpose": purpose, "alt": alt}
    if id in assets:
        assets[id].clear()
        assets[id].update(a)
    else:
        spec["assets"].append(a)
        assets[id] = a


def text(id, content, zh, key, typography, color, max_lines=None, **extra):
    style = {"typography": typography, "color": color}
    if max_lines:
        style["maxLines"] = max_lines
    node(id, kind="text", content=content, textStyle=style, props={"stringKey": key, "l10n": {"zh-Hans": zh}}, **extra)


GLASS = {"corner-radius": 32, "enable-material-background": True, "followViewpoints": "all"}

# ---- The volume: the map-style rail and the tour hang on it in every view.
nodes["hike-volume"]["children"] = ["carousel-root", "landscape-root", "unavailable-root", "catalogue-unavailable-root",
                                    "map-style-rail", "tour-card"]
asset("icon-settings", "icon70://7.0/ic_settings", "Open Settings from the carousel bar", "Settings")
asset("icon-map-terrain", "app/src/main/res/drawable/ic_map_terrain.xml", "Map-style rail: shaded terrain", "Terrain")
asset("icon-map-satellite", "app/src/main/res/drawable/ic_map_satellite.xml", "Map-style rail: satellite imagery", "Satellite")
asset("icon-tab-weather", "icon70://7.0/ic_weather_clouds", "Hike tab rail: the weather on the mountain", "Weather")
node("map-style-rail", kind="spatialui", component="sui-augment",
     purpose="Terrain or satellite, a two-tab rail at the volume's lower right in every view; the choice holds for every mountain",
     visibleInStates=["carousel", "landscape"],
     props={"anchor": "bottom-right-front", "alignment": "bottom-left", "offsetDp": [20, -24, 0], **GLASS, "corner-radius": 36},
     bindings={"hidden": "!anyMountainHasSatellite"}, layout={"mode": "column", "gapDp": 8, "paddingDp": 8},
     children=["style-terrain-tab", "style-satellite-tab"])
for id, icon, label, zh, key, value in [
    ("style-terrain-tab", "icon-map-terrain", "Terrain", "地形", "style_terrain", "terrain"),
    ("style-satellite-tab", "icon-map-satellite", "Satellite", "卫星", "style_aerial", "aerial"),
]:
    node(id, kind="spatialui", component="sui-icon-button", assetId=icon, accessibilityLabel=label,
         props={"size": "regular", "stringKey": key, "l10nAccessibility": {"zh-Hans": zh}, "value": value,
                "selectedFill": "fillPrimary", "unselectedFill": "fillSecondary"},
         bindings={"selected": f"ui.mapStyle == '{value}'"}, events={"click-action": "set-map-style"})
actions["set-map-style"]["payload"] = {"from": "node.props.value"}

# ---- First-run tour: six steps on glass hanging from the volume's top front edge.
node("tour-card", kind="spatialui", component="sui-augment",
     purpose="First-run tour: countries, the ring, turning and zooming the terrain, the tabs and Settings, one step at a time; shown once, replayed from Settings",
     props={"anchor": "top-front", "alignment": "top-center", "offsetDp": [0, 40, 0], **GLASS, "widthDp": 560,
            "steps": ["welcome", "countries", "carousel", "terrain", "tabs", "settings"]},
     bindings={"hidden": "ui.tourStep == null"}, layout={"mode": "column", "gapDp": 12, "paddingDp": 24},
     children=["tour-progress", "tour-title", "tour-body", "tour-actions"])
text("tour-progress", "{ui.tourNumber} of {ui.tourCount}", "第 {ui.tourNumber} 步，共 {ui.tourCount} 步", "tour_progress", "label", "labelTertiary", 1)
text("tour-title", "{tourStep.title}", "{tourStep.title}", "tour_{step}_title", "title", "labelPrimary")
text("tour-body", "{tourStep.body}", "{tourStep.body}", "tour_{step}_body", "body", "labelSecondary")
node("tour-actions", kind="layout", layout={"mode": "row", "gapDp": 12, "align": "center"},
     children=["tour-skip-button", "tour-back-button", "tour-next-button"])
for id, label, zh, key, act, hidden in [
    ("tour-skip-button", "Skip tour", "跳过导览", "tour_skip", "tour-skip", "ui.tourLast"),
    ("tour-back-button", "Back", "上一步", "tour_back", "tour-back", "ui.tourNumber == 1"),
    ("tour-next-button", "Next / Start exploring", "下一步 / 开始探索", "tour_next", "tour-next", None),
]:
    node(id, kind="spatialui", component="sui-button", props={"text": label, "l10n": {"zh-Hans": zh}, "stringKey": key, "size": "regular"},
         **({"bindings": {"hidden": hidden}} if hidden else {}), events={"click-action": act})
action("tour-next", type="custom", binding="ui.tourStep", purpose="Next tour step; the last one ends the tour and marks it seen")
action("tour-back", type="custom", binding="ui.tourStep", purpose="Previous tour step")
action("tour-skip", type="dismiss", binding="ui.tourStep", value=None, purpose="End the tour and mark it seen")

# ---- Carousel bar: settings and country on the left, the front mountain, its stats.
nodes["carousel-bar"]["purpose"] = "Glass bar hanging just below the volume's bottom-front edge: settings, country, the front mountain and its hike's stats"
nodes["carousel-root"]["children"] = ["mountain-carousel", "carousel-bar", "settings-sheet", "credits-sheet"]
node("bar-content", kind="layout",
     layout={"mode": "row", "widthDp": 940, "gapDp": 16, "align": "center", "paddingDp": {"top": 12, "right": 16, "bottom": 12, "left": 16}},
     children=["settings-button", "country-toggle", "bar-mountain", "bar-stats"])
node("settings-button", kind="spatialui", component="sui-icon-button", assetId="icon-settings", accessibilityLabel="Settings",
     props={"size": "regular", "stringKey": "settings_open", "l10nAccessibility": {"zh-Hans": "设置"}}, events={"click-action": "open-settings"})
nodes["bar-mountain"]["children"] = ["mountain-name", "mountain-meta", "terrain-note-text"]
nodes["mountain-name"]["textStyle"]["typography"] = "title"
text("mountain-meta", "{selectedHike.name} · {selectedMountain.region} · Summit {selectedMountain.summitM|m}",
     "{selectedHike.name} · {selectedMountain.region} · 海拔 {selectedMountain.summitM|m}", "carousel_hike_meta", "label", "labelSecondary", 1)
node("bar-stats", kind="layout", layout={"mode": "row", "gapDp": 16, "align": "center"}, bindings={"hidden": "!hasTerrain"},
     children=["hike-distance", "hike-ascent", "hike-grade"])
text("terrain-note-text", "Terrain in preparation", "地形制作中", "carousel_placeholder_puck", "label", "labelTertiary", 1,
     bindings={"hidden": "hasTerrain"})
for id in ("hike-grade",):
    nodes[id]["props"]["captionKey"] = "plan_grade"

# ---- Settings: language, the tour again, the credits.
node("settings-sheet", kind="spatialui", component="sui-sheet", purpose="Settings: the app's language, the tour again, and the credits",
     props={"title": "Settings", "l10n": {"zh-Hans": "设置"}, "stringKey": "settings_title", "dismiss-on-click-outside": True,
            "dismiss-on-escape": True, "leadingAction": "none", "trailingAction": "close"},
     bindings={"hidden": "!ui.settingsOpen"}, events={"dismiss-request": "close-settings"}, children=["settings-body"])
node("settings-body", kind="layout", layout={"mode": "column", "widthDp": 480, "gapDp": 24},
     children=["settings-language", "settings-tour", "settings-credits"])
for section, key, zh, body_key, body_zh, control in [
    ("settings-language", "settings_language", "语言", "settings_language_body", "除非在此选择语言，Olymp 将跟随头显的系统语言。", "language-toggle"),
    ("settings-tour", "settings_tour", "导览", "settings_tour_body", "简要介绍山峰、手势和各个标签。", "tour-replay-button"),
    ("settings-credits", "credits_title", "致谢", "settings_credits_body", "地形、步道、天气、照片和场景的来源。", "credits-open-button"),
]:
    node(section, kind="layout", layout={"mode": "column", "gapDp": 8}, children=[section + "-heading", section + "-body", control])
    text(section + "-heading", key, zh, key, "title", "labelPrimary")
    text(section + "-body", body_key, body_zh, body_key, "body", "labelSecondary")
node("language-toggle", kind="spatialui", component="sui-segment-control", accessibilityLabel="Language",
     props={"options": ["System", "English", "中文"], "l10n": {"zh-Hans": ["跟随系统", "English", "中文"]},
            "stringKeys": ["settings_language_system", "settings_language_english", "settings_language_chinese"],
            "values": ["system", "english", "chinese"], "size": "regular"},
     bindings={"selected-index": "ui.languageIndex"}, events={"select": "set-language"}, layout={"mode": "row", "fill": True})
node("tour-replay-button", kind="spatialui", component="sui-button",
     props={"text": "Replay tour", "l10n": {"zh-Hans": "重新播放导览"}, "stringKey": "settings_tour_replay", "size": "regular"},
     events={"click-action": "replay-tour"})
node("credits-open-button", kind="spatialui", component="sui-button",
     props={"text": "Show credits", "l10n": {"zh-Hans": "查看致谢"}, "stringKey": "settings_credits_show", "size": "regular"},
     events={"click-action": "open-credits"})
action("open-settings", type="set", binding="ui.settingsOpen", value=True, purpose="Open the Settings sheet")
action("close-settings", type="dismiss", binding="ui.settingsOpen", value=False, purpose="Close the Settings sheet")
action("set-language", type="set", binding="ui.language", purpose="Show the app in the headset's language, English or Chinese, at once and in every window",
       payload={"from": "node.props.values[event.detail.index]"})
action("replay-tour", type="custom", binding="ui.tourStep", purpose="Close Settings and run the tour from its first step")
action("open-credits", type="custom", binding="ui.creditsOpen", value=True, purpose="Close Settings and open the credits sheet")

# ---- Hike view: tabs on the left choose what the bar shows.
nodes["landscape-root"]["children"] = ["trail-landscape", "place-view", "waypoint-popover", "hike-tabs", "control-strip",
                                       "weather-strip", "history-strip"]
node("hike-tabs", kind="spatialui", component="sui-augment",
     purpose="The hike's tabs, a rail at the volume's lower left: Trail, Weather and (for a hike with a story) History pick what the bar shows",
     props={"anchor": "bottom-left-front", "alignment": "bottom-right", "offsetDp": [-20, -24, 0], **GLASS, "corner-radius": 36},
     layout={"mode": "column", "gapDp": 8, "paddingDp": 8}, children=["tab-trail", "tab-weather", "tab-history"])
for id, icon, label, zh, key, value in [
    ("tab-trail", "icon-distance", "Trail", "步道", "tab_trail", "trail"),
    ("tab-weather", "icon-tab-weather", "Weather", "天气", "tab_weather", "weather"),
    ("tab-history", "icon-time", "History", "历史", "tab_history", "history"),
]:
    node(id, kind="spatialui", component="sui-icon-button", assetId=icon, accessibilityLabel=label,
         props={"size": "regular", "stringKey": key, "l10nAccessibility": {"zh-Hans": zh}, "value": value,
                "selectedFill": "fillPrimary", "unselectedFill": "fillSecondary"},
         bindings={"selected": f"ui.shownTab == '{value}'", **({"hidden": "!selectedHike.story"} if value == "history" else {})},
         events={"click-action": "select-tab"})
action("select-tab", type="set", binding="ui.shownTab", purpose="Show the trail, the weather or the history in the bar", payload={"from": "node.props.value"})
nodes["control-strip"]["bindings"] = {"hidden": "ui.shownTab != 'trail'"}
nodes["strip-top-row"]["children"] = ["back-button", "strip-title", "strip-stats"]
nodes["strip-bottom-row"]["children"] = ["map-compass", "strip-track", "position-readout"]
nodes["popover-body"]["children"] = ["popover-kind", "popover-name", "popover-elevation", "popover-distance", "start-facts",
                                     "finish-facts", "place-view-button"]
node("start-facts", kind="layout", purpose="Before setting out, in the start pin's popover: difficulty, best months (flagged out of season), getting there, any caution",
     layout={"mode": "column", "gapDp": 8}, bindings={"hidden": "!selectedWaypoint.isStart"},
     props={"stringKeys": ["plan_grade", "plan_season", "plan_out_of_season", "plan_access"]})
node("finish-facts", kind="layout", purpose="At the end, in the finish pin's popover: the lift back, food and lodging",
     layout={"mode": "column", "gapDp": 8}, bindings={"hidden": "!selectedWaypoint.isFinish"},
     props={"stringKeys": ["plan_lift", "plan_stops"]})
node("weather-strip", kind="layout", purpose="The Weather tab: the hour shown at the trailhead, the sun's curve over the next 48 hours to scrub, and what the weather means on the trail",
     layout={"mode": "column", "widthDp": 880, "gapDp": 6, "paddingDp": {"top": 12, "right": 16, "bottom": 12, "left": 16}},
     bindings={"hidden": "ui.shownTab != 'weather'"}, children=["weather-now", "daylight-curve", "weather-note"])
text("weather-now", "{reading.kind} · {reading.temperatureC}°", "{reading.kind} · {reading.temperatureC}°", "weather_degrees", "headline", "labelPrimary", 1)
node("daylight-curve", kind="domain_visual", rendererKey="daylight-curve",
     purpose="The sun's height at the trailhead from now to 48 hours ahead, with sunrise, sunset and the days marked; tap or drag to show another hour",
     accessibilityLabel="Time on the mountain, from now to 48 hours ahead",
     props={"stringKey": "time_slider", "heightDp": 84, "sunColor": "brandColors.daylightSun", "moonColor": "brandColors.daylightMoon"},
     events={"scrub": "set-view-hours"})
text("weather-note", "{wind} · {moon} · {note}", "{wind} · {moon} · {note}", "weather_wind_line", "body", "labelSecondary", 1)
action("set-view-hours", type="set", binding="ui.viewHours", purpose="Show the map at another hour (daylight and forecast), 0 to 48 hours ahead",
       payload={"from": "event.detail.hours", "rule": "clamp(value, 0, 48)"})
node("history-strip", kind="layout", purpose="The History tab: the mountain's story, chapter by chapter, on a timeline over the map",
     layout={"mode": "column", "widthDp": 880}, bindings={"hidden": "ui.shownTab != 'history'"})

actions["explore"]["payload"]["onDone"] = "t-explore-front"
actions["explore"]["payload"].pop("onDoneFromFrontTap", None)
actions["explore"]["purpose"] = "Open the front mountain's hike (tap it in the ring): play the carousel's exploreMorph (bar hidden), then enter the landscape. Only for a mountain with a hike"
actions["back"]["purpose"] = "Return to the carousel with the same country and front item; closes the popover and place view"

# Every bar has the same insets; in a compact volume the carousel bar narrows and drops its stats.
nodes["strip-content"]["layout"]["paddingDp"] = {"top": 12, "right": 16, "bottom": 12, "left": 16}
compact = next(r for r in spec["responsiveRules"] if r["id"] == "compact-volume")
compact["overrides"] = [o for o in compact["overrides"] if o["nodeId"] not in ("bar-content", "bar-stats", "weather-strip")]
for o in compact["overrides"]:
    if o["nodeId"] == "strip-content":
        o["layout"]["paddingDp"] = {"top": 12, "right": 16, "bottom": 12, "left": 16}
compact["overrides"] += [
    {"nodeId": "bar-content", "layout": {"mode": "row", "widthDp": 760, "gapDp": 16, "align": "center"}},
    {"nodeId": "bar-stats", "hidden": True},
    {"nodeId": "weather-strip", "layout": {"mode": "column", "widthDp": 760, "gapDp": 6}},
]

# ---- The tour and Settings are new state the actions above write.
spec["metadata"]["revision"] = max(spec["metadata"]["revision"], 14)
spec["theme"]["brandColors"].update({"daylightSun": "#FFD27A", "daylightMoon": "#E9ECF5"})

PATH.write_text(json.dumps(spec, indent=1, ensure_ascii=False) + "\n", encoding="utf-8")
print("revised", PATH, len(spec["nodes"]), "nodes", len(spec["actions"]), "actions")
