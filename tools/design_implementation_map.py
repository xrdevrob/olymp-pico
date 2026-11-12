"""Writes .scratch/design_implementation_map.json, the receipt PICO's design-fidelity gate checks.

Run:  python3 tools/design_implementation_map.py

Source paths are relative to the app module, the target tools/validate.sh gives PICO's validator.

The receipt pins design-spec.json by SHA-256, so rerun this after every spec revision, and
re-check the code against the spec first (tools/design_spec_v4.py revised it for V4): the implementation projection is the checker's own
projection of the spec, and it is only true while the code still matches it. Each source
mapping names the file, symbols and literal source tokens that implement a design entity;
the checker fails if any token disappears from its file.
"""
import hashlib, importlib.util, json, sys
from pathlib import Path

ROOT = Path(sys.argv[1]).resolve() if len(sys.argv) > 1 else Path(__file__).resolve().parent.parent
spec_path = ROOT / ".scratch/design-spec.json"
chk = ROOT / ".claude/skills/spatial-design-to-app/scripts/check_design_fidelity.py"
m = importlib.util.spec_from_file_location("cdf", chk); cdf = importlib.util.module_from_spec(m); m.loader.exec_module(cdf)
spec = json.loads(spec_path.read_text())
contract = cdf.build_contract(spec)

MODULE = "app"
K = MODULE + "/src/main/java/com/ambientintent/olymp/"
UI = K + "ui/explore/"
C = UI + "components/"
M = []
def add(file, symbols, evidence, refs): M.append({"file": file, "symbols": symbols, "evidence": evidence, "design_refs": refs})

add(K + "Main.kt", ["mainApp", "DefaultWindowContainer"],
    ["DefaultWindowContainer {", "minWidth = 800.dp", "maxWidth = 1440.dp", "maxDepth = 1440.dp"], ["surface:hike-volume"])
add(UI + "ExploreUiState.kt", ["ExploreUiState", "ExploreMode"],
    ["val mode: ExploreMode = ExploreMode.Carousel", "data object Carousel : ExploreMode"], ["state-model:initial"])

ES = UI + "ExploreScreen.kt"
add(ES, ["ExploreContent"], ["BoxWithConstraints(modifier.fillMaxSize())", "AnimatedContent("], ["node:hike-volume"])
add(ES, ["COMPACT_MAX_WIDTH_DP", "ExploreContent"],
    ["COMPACT_MAX_WIDTH_DP = 880", "maxWidth.value <= COMPACT_MAX_WIDTH_DP"], ["responsive-rule:compact-volume"])
add(ES, ["CarouselState"], ["private fun CarouselState(", "Box(Modifier.fillMaxSize()) {"], ["state:carousel", "node:carousel-root"])
add(ES, ["LandscapeLayer", "LandscapeState"], ["is ExploreMode.Hike -> LandscapeState(", "TrailLandscape("], ["state:landscape", "node:landscape-root"])
add(ES, ["ExploreContent", "LandscapeUnavailable"],
    ["is ExploreMode.Unavailable ->", "LandscapeUnavailable(mountain, onBack = { onEvent(ExploreEvent.BackToCarousel) })"],
    ["state:landscape-unavailable", "transition:t-unavailable-back"])
add(ES, ["ExploreContent"],
    ["state.error != null -> Column(", "Modifier.align(Alignment.Center).padding(32.dp)", "R.string.carousel_load_failed",
     "textAlign = TextAlign.Center", "Button(colors = OlympButtons.colors(), onClick = { onEvent(ExploreEvent.Retry) })", "R.string.carousel_retry"],
    ["state:catalogue-unavailable", "node:catalogue-unavailable-root", "node:catalogue-failed-title", "node:retry-button",
     "data-case:error"])
# Explore: tap the front mountain in the ring; the mountains sink, then the hike view opens.
add(ES, ["CarouselState", "MountainCarousel"],
    ["val startExplore: () -> Unit = { onEvent(ExploreEvent.RequestExplore) }", "explore.tweenOnTimer(1f, EXPLORE_MORPH_MS)",
     "onEvent(ExploreEvent.ExploreFront)", "if (it == frontIndex) startExplore()"],
    ["action:explore", "transition:t-explore-front"])
add(ES, ["ExploreContent", "CreditsSheet"], ["overlay { creditsOpen = true }", "onDismiss = { creditsOpen = false }"], ["action:close-credits"])
add(ES, ["ExploreContent", "VolumeBar", "HikeStrip"], ["VolumeBar {", "HikeTab.Trail -> HikeStrip(state, mode, compact, onEvent)"], ["node:control-strip"])
add(ES, ["ExploreContent", "WeatherStripHost"], ["HikeTab.Weather -> WeatherStripHost(state, mode, compact, onEvent)"], ["node:weather-strip"])
add(ES, ["ExploreContent", "StoryStrip"], ["HikeTab.History -> StoryStrip(state, mode, compact, onEvent)"], ["node:history-strip"])
add(ES, ["HikeTabs"], ["private fun HikeTabs(", "Triple(HikeTab.Trail, R.drawable.ic_route, R.string.tab_trail)"], ["node:hike-tabs", "node:tab-trail"])
add(ES, ["HikeTabs"], ["Triple(HikeTab.Weather, R.drawable.ic_weather_clouds, R.string.tab_weather)"], ["node:tab-weather", "asset:icon-tab-weather"])
add(ES, ["HikeTabs"], ["hike.story?.let { Triple(HikeTab.History, R.drawable.ic_clock, R.string.tab_history) }"], ["node:tab-history"])
add(ES, ["HikeTabs"], ["onClick = { onEvent(ExploreEvent.SelectTab(tab)) }"], ["action:select-tab"])
add(ES, ["MapStyleTabs"], ["private fun MapStyleTabs(", "right = true,"], ["node:map-style-rail"])
add(ES, ["MapStyleTabs"], ["Triple(MapStyleId.Terrain, R.drawable.ic_map_terrain, R.string.style_terrain)"], ["node:style-terrain-tab", "asset:icon-map-terrain"])
add(ES, ["MapStyleTabs"], ["Triple(MapStyleId.Aerial, R.drawable.ic_map_satellite, R.string.style_aerial)"], ["node:style-satellite-tab", "asset:icon-map-satellite"])
add(ES, ["LandscapeLayer"],
    ["onBack = { onEvent(ExploreEvent.BackToCarousel) }", "if (failed && visible) onEvent(ExploreEvent.LandscapeFailed)"],
    ["transition:t-back", "transition:t-landscape-failed"])

VM = UI + "ExploreViewModel.kt"
add(VM, ["ExploreViewModel", "onEvent"], ["is ExploreEvent.SelectCountry ->"], ["action:set-country"])
add(VM, ["ExploreViewModel", "onEvent"], ["is ExploreEvent.BringToFront ->", "CarouselLayoutUseCase"], ["action:rotate-to-item"])
add(VM, ["ExploreViewModel", "onEvent"], ["ExploreEvent.ExploreFront ->"], ["action:enter-landscape"])
add(VM, ["ExploreViewModel", "onEvent"], ["ExploreEvent.BackToCarousel -> _state.update"], ["action:back"])
add(VM, ["ExploreViewModel", "onEvent"], ["ExploreEvent.LandscapeFailed -> _state.update", "ExploreMode.Unavailable(mode.mountainId)"], ["action:landscape-failed"])
add(VM, ["ExploreViewModel", "load"], ["ExploreEvent.Retry -> load()"], ["action:retry-catalogue", "transition:t-retry"])
add(VM, ["ExploreViewModel", "load"], ["error ="], ["action:catalogue-failed", "transition:t-catalogue-failed"])
add(VM, ["ExploreViewModel", "onEvent"], ["is ExploreEvent.SetProgress ->"], ["action:set-progress"])
add(VM, ["ExploreViewModel", "onEvent"], ["is ExploreEvent.SelectMapStyle ->"], ["action:set-map-style"])
add(VM, ["ExploreViewModel", "onEvent"], ["is ExploreEvent.SelectWaypoint ->"], ["action:select-waypoint"])
add(VM, ["ExploreViewModel", "onEvent"], ["ExploreEvent.DismissWaypoint ->"], ["action:dismiss-waypoint"])
add(VM, ["ExploreViewModel", "onEvent"], ["is ExploreEvent.RotateMap ->"], ["action:rotate-map"])
add(VM, ["ExploreViewModel", "onEvent"], ["ExploreEvent.ResetMapNorth ->"], ["action:reset-map-north"])
add(VM, ["ExploreViewModel", "onEvent"], ["is ExploreEvent.ZoomMap ->"], ["action:zoom-map"])
add(VM, ["ExploreViewModel", "onEvent"], ["ExploreEvent.ResetMapZoom ->"], ["action:reset-map-zoom"])
add(VM, ["ExploreViewModel", "onEvent"], ["is ExploreEvent.SetViewHours ->", "coerceIn(0, VIEW_HOURS_MAX)"], ["action:set-view-hours"])
add(VM, ["ExploreViewModel", "onEvent"], ["is ExploreEvent.ShowPlace ->"], ["action:show-place"])
add(VM, ["ExploreViewModel", "onEvent"], ["ExploreEvent.HidePlace ->"], ["action:hide-place"])

add(C + "VolumeBar.kt", ["VolumeBar"],
    ["NormalizedPoint3D.BottomFront", "AugmentContentAlignment.TopCenter", "followViewpoints = ViewPoint.All", "cornerRadius = 32.dp", "enableMaterialBackground = true"],
    ["node:carousel-bar"])

CC = C + "CarouselChrome.kt"
add(CC, ["CarouselBar", "CAROUSEL_BAR_DP"], ["modifier.width(if (compact) BAR_COMPACT_DP.dp else CAROUSEL_BAR_DP.dp).padding(horizontal = 16.dp, vertical = 12.dp)",
    "horizontalArrangement = Arrangement.spacedBy(16.dp)", "CAROUSEL_BAR_DP = 940f"], ["node:bar-content"])
add(CC, ["CarouselBar"], ["IconButton(colors = OlympButtons.iconColors(), onClick = onOpenSettings)", "R.drawable.ic_settings", "R.string.settings_open"],
    ["node:settings-button", "asset:icon-settings", "action:open-settings"])
add(CC, ["CountryToggle"], ["SegmentControl(modifier = modifier)", "R.string.country_switzerland", "R.string.country_china", "R.string.country_japan",
    "Modifier.width(if (compact) 240.dp else 270.dp)"], ["node:country-toggle"])
add(CC, ["CarouselBar"], ["Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp))"], ["node:bar-mountain"])
add(CC, ["CarouselBar"], ["text = mountain.name.text()", "PicoTheme.typography.titleMedium"], ["node:mountain-name"])
add(CC, ["CarouselBar"], ["R.string.carousel_hike_meta", "R.string.carousel_mountain_meta"], ["node:mountain-meta"])
add(CC, ["CarouselBar"], ["if (!compact) {", "Row(horizontalArrangement = Arrangement.spacedBy(16.dp))"], ["node:bar-stats"])
add(CC, ["CarouselBar", "StripStat"], ["StripStat(R.drawable.ic_route, km(hike.distanceKm), R.string.strip_stat_distance_caption"],
    ["node:hike-distance", "node:hike-distance-icon", "node:hike-distance-value"])
add(CC, ["CarouselBar", "StripStat"], ["StripStat(R.drawable.ic_arrow_long_up, meters(hike.ascentM), R.string.strip_stat_ascent_caption"],
    ["node:hike-ascent", "node:hike-ascent-icon", "node:hike-ascent-value"])
add(CC, ["CarouselBar", "StripStat"], ["StripStat(null, it.difficulty, R.string.plan_grade"], ["node:hike-grade"])
add(CC, ["CarouselBar"], ["R.string.carousel_placeholder_puck", "PicoTheme.colorScheme.labelTertiary"], ["node:terrain-note-text"])

CS = C + "CreditsSheet.kt"
add(CS, ["CreditsSheet"], ["Sheet(", "leadingAction = null", "onDismissRequest = onDismiss", "R.string.credits_title"], ["node:credits-sheet"])
add(CS, ["CreditsSheet"], ["verticalScroll(rememberScrollState())", "verticalArrangement = Arrangement.spacedBy(16.dp)"], ["node:credits-body"])
add(CS, ["CreditsSheet", "Credit"], ["Credit(R.string.credits_swiss_heading, R.string.credits_swiss_body)", "Column(verticalArrangement = Arrangement.spacedBy(4.dp))"],
    ["node:credits-swiss", "node:credits-swiss-heading", "node:credits-swiss-body"])
add(CS, ["CreditsSheet", "Credit"], ["Credit(R.string.credits_copernicus_heading, R.string.credits_copernicus_body)"],
    ["node:credits-copernicus", "node:credits-copernicus-heading", "node:credits-copernicus-body"])
add(CS, ["CreditsSheet", "Credit"], ["Credit(R.string.credits_osm_heading, R.string.credits_osm_body)"],
    ["node:credits-osm", "node:credits-osm-heading", "node:credits-osm-body"])
add(CS, ["CreditsSheet"], ["R.string.credits_version, versionName", "PicoTheme.typography.labelSmall"], ["node:credits-version"])

ST = K + "ui/settings/"
SS = ST + "components/SettingsSheet.kt"
add(SS, ["SettingsSheet"], ["Sheet(", "trailingAction = { SheetCloseButton(onClose = onDismiss) }", "R.string.settings_title"], ["node:settings-sheet"])
add(SS, ["SettingsSheet"], ["Column(Modifier.width(480.dp), verticalArrangement = Arrangement.spacedBy(24.dp))"], ["node:settings-body"])
add(SS, ["SettingsSheet", "Section"], ["Section(R.string.settings_language, R.string.settings_language_body)"],
    ["node:settings-language", "node:settings-language-heading", "node:settings-language-body"])
add(SS, ["SettingsSheet", "Section"], ["Section(R.string.settings_tour, R.string.settings_tour_body)"],
    ["node:settings-tour", "node:settings-tour-heading", "node:settings-tour-body"])
add(SS, ["SettingsSheet", "Section"], ["Section(R.string.credits_title, R.string.settings_credits_body)"],
    ["node:settings-credits", "node:settings-credits-heading", "node:settings-credits-body"])
add(SS, ["LanguageToggle"], ["SegmentControl(modifier = Modifier.fillMaxWidth())", "AppLanguage.Chinese to R.string.settings_language_chinese"], ["node:language-toggle"])
add(SS, ["SettingsSheet"], ["R.string.settings_tour_replay"], ["node:tour-replay-button"])
add(SS, ["SettingsSheet"], ["R.string.settings_credits_show"], ["node:credits-open-button"])
SV = ST + "SettingsViewModel.kt"
add(SV, ["SettingsViewModel", "onEvent"], ["SettingsEvent.CloseSettings -> _state.update { it.copy(settingsOpen = false) }"], ["action:close-settings"])
add(SV, ["SettingsViewModel", "onEvent"], ["is SettingsEvent.SelectLanguage -> {", "repository.language = event.language"], ["action:set-language"])
add(SV, ["SettingsViewModel", "onEvent"], ["SettingsEvent.ReplayTour -> _state.update { withTour(it.copy(settingsOpen = false), tour.first()) }"], ["action:replay-tour"])
add(SV, ["SettingsViewModel", "onEvent"], ["SettingsEvent.TourNext -> _state.update"], ["action:tour-next"])
add(SV, ["SettingsViewModel", "onEvent"], ["SettingsEvent.TourBack -> _state.update"], ["action:tour-back"])
add(SV, ["SettingsViewModel", "onEvent"], ["SettingsEvent.TourSkip -> {"], ["action:tour-skip"])
add(ST + "SettingsScreen.kt", ["SettingsLayer"], ["onEvent(SettingsEvent.CloseSettings)", "onOpenCredits()"], ["action:open-credits"])
TC = ST + "components/TourCard.kt"
add(TC, ["TourCard"], ["anchor = NormalizedPoint3D.TopFront", "AugmentContentAlignment.TopCenter", "enableMaterialBackground = true"], ["node:tour-card"])
add(TC, ["TourCard"], ["R.string.tour_progress, number, count"], ["node:tour-progress"])
add(TC, ["TourCard"], ["stringResource(step.title)"], ["node:tour-title"])
add(TC, ["TourCard"], ["stringResource(step.body)"], ["node:tour-body"])
add(TC, ["TourCard"], ["verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)"], ["node:tour-actions"])
add(TC, ["TourCard"], ["R.string.tour_skip"], ["node:tour-skip-button"])
add(TC, ["TourCard"], ["R.string.tour_back"], ["node:tour-back-button"])
add(TC, ["TourCard"], ["R.string.tour_next"], ["node:tour-next-button"])

MC = C + "MountainCarousel.kt"
add(MC, ["MountainCarousel"], ["SpatialView(", "Vector3(slot.x * scene.radius, base, slot.z * scene.radius)", "currentOnTap(index)"], ["node:mountain-carousel"])
add(MC, ["MountainCarousel"], ["onDragEnd = {", "currentOnRotate(target - currentRotation)"], ["action:drag-carousel"])
add(MC, ["PlaceholderPuck"], ["private fun PlaceholderPuck(mountain: Mountain, modifier: Modifier)", "R.string.carousel_placeholder_puck"], ["data-case:fallback"])

TL = C + "TrailLandscape.kt"
PL = UI.replace("ui/explore/", "ui/place/") + "PlaceStage.kt"
add(TL, ["TrailLandscape"], ["SpatialView(", "onLoadFailed()", "buildHiker(hiker, scene)", "WaypointMarker("], ["node:trail-landscape"])
add(PL, ["PlaceStageScreen"], ["GaussianSplattingResource.load(args.asset, LoadType.FROM_ASSETS)", "AttachmentPanel(id = PANEL_ID)"], ["node:place-view"])
add(PL, ["PlacePanel"], ["Modifier.padding(horizontal = 24.dp, vertical = 16.dp)"], ["node:place-credit", "node:place-credit-text"])
add(PL, ["PlacePanel"], ["Text(args.name, style = PicoTheme.typography.titleMedium"], ["node:place-name"])
add(PL, ["PlacePanel"], ["R.string.place_credit, args.creditAuthor, args.creditLicense"], ["node:place-photo-credit"])
add(PL, ["PlacePanel"], ["R.string.place_back_to_map"], ["node:place-back-button"])
add(TL, ["WaypointPopover"], ["SpatialPopup(", "VerticalPlacement.above(offset = (-8).dp)", "defaultMinWidth = 220.dp"], ["node:waypoint-popover"])
add(TL, ["WaypointPopover"], ["padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 16.dp)"], ["node:popover-body"])
add(TL, ["WaypointPopover"], ["style = if (arrivalSummary != null) PicoTheme.typography.titleSmall else PicoTheme.typography.labelSmall"], ["node:popover-kind"])
add(TL, ["WaypointPopover"], ["Text(name, style = PicoTheme.typography.titleMedium"], ["node:popover-name"])
add(TL, ["WaypointPopover"], ["R.string.waypoint_elevation, meters(it)"], ["node:popover-elevation"])
add(TL, ["WaypointPopover"], ["R.string.waypoint_distance, km(distanceKm)"], ["node:popover-distance"])
add(TL, ["WaypointPopover"], ["R.string.place_view"], ["node:place-view-button"])

TF = C + "TrailFacts.kt"
add(TF, ["StartFacts", "Fact", "Warning"], ["internal fun StartFacts(hike: Hike, estimatedGrade: Boolean)", "R.string.plan_out_of_season", "R.string.plan_access",
    "R.drawable.ic_exclamation_mark_fill"], ["node:start-facts", "asset:icon-alert"])
add(TF, ["FinishFacts", "Fact"], ["internal fun FinishFacts(hike: Hike)", "R.string.plan_lift", "R.string.plan_stops"], ["node:finish-facts"])

WM = C + "WeatherMenu.kt"
add(WM, ["WeatherStrip"], ["R.string.weather_degrees", "PicoTheme.typography.headlineSmall"], ["node:weather-now"])
add(WM, ["WeatherStrip"], ["R.string.weather_wind_line", "R.string.weather_moon"], ["node:weather-note"])
add(C + "DaylightCurve.kt", ["DaylightCurve"], ["internal fun DaylightCurve(", ".height(84.dp)", "OlympColors.daylightSun", "OlympColors.daylightMoon"], ["node:daylight-curve"])

CSt = C + "ControlStrip.kt"
add(CSt, ["ControlStrip"], ["modifier.width(if (compact) BAR_COMPACT_DP.dp else BAR_DP.dp).padding(horizontal = 16.dp, vertical = 12.dp)",
    "verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp)"], ["node:strip-content"])
add(CSt, ["ControlStrip"], ["IconButton(colors = OlympButtons.iconColors(), onClick = onBack)", "R.drawable.ic_arrow_left"], ["node:back-button", "asset:icon-back"])
add(CSt, ["ControlStrip"], ["Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp))"], ["node:strip-title"])
add(CSt, ["ControlStrip"], ["R.string.strip_hike_name, mountain.name.text(), hike.name.text()"], ["node:strip-hike-name"])
add(CSt, ["ControlStrip"], ["R.string.strip_region_attribution, mountain.region.text(), style.attribution"], ["node:strip-subtitle"])
add(CSt, ["ControlStrip"], ["Row(horizontalArrangement = Arrangement.spacedBy(if (compact) 12.dp else 20.dp))"], ["node:strip-stats", "node:strip-top-row"])
add(CSt, ["ControlStrip", "StripStat"], ["StripStat(R.drawable.ic_route, km(hike.distanceKm), R.string.strip_stat_distance_caption, compact)", "if (!compact) {"],
    ["node:stat-distance", "node:stat-distance-line", "node:stat-distance-icon", "node:stat-distance-value", "node:stat-distance-caption", "asset:icon-distance"])
add(CSt, ["ControlStrip", "StripStat"], ["StripStat(R.drawable.ic_clock, duration(progress.totalMinutes), R.string.strip_stat_time_caption, compact)"],
    ["node:stat-time", "node:stat-time-line", "node:stat-time-icon", "node:stat-time-value", "node:stat-time-caption", "asset:icon-time"])
add(CSt, ["ControlStrip", "StripStat"], ["StripStat(R.drawable.ic_arrow_long_up, meters(hike.ascentM), R.string.strip_stat_ascent_caption, compact)"],
    ["node:stat-ascent", "node:stat-ascent-line", "node:stat-ascent-icon", "node:stat-ascent-value", "node:stat-ascent-caption", "asset:icon-ascent"])
add(CSt, ["ControlStrip", "StripStat"], ["StripStat(R.drawable.ic_arrow_long_down, meters(hike.descentM), R.string.strip_stat_descent_caption, compact)",
    "modifier = Modifier.size(STAT_ICON_DP.dp)"],
    ["node:stat-descent", "node:stat-descent-line", "node:stat-descent-icon", "node:stat-descent-value", "node:stat-descent-caption", "asset:icon-descent"])
add(CSt, ["ControlStrip"], ["Compass(rotationDeg = mapRotationDeg, onRotate = onRotateMap, onResetNorth = onResetNorth)"], ["node:strip-bottom-row"])
add(CSt, ["ControlStrip"], ["ElevationProfile(hike = hike, fraction = progress.fraction, onScrub = onProgress, modifier = Modifier.weight(1f))"], ["node:strip-track"])
add(CSt, ["ControlStrip"], ["R.string.strip_position, km(progress.distanceKm), meters(progress.elevationM)"], ["node:position-readout"])

add(C + "Compass.kt", ["Compass"], ["IconButton(", "Canvas(Modifier.size(26.dp))", "DEG_PER_DP = 0.75f", "onClick = onResetNorth"], ["node:map-compass"])
add(C + "ElevationProfile.kt", ["ElevationProfile"], [".height(56.dp)", ".scrubSurface(hike.id) { x, width -> onScrub((x / width).coerceIn(0f, 1f)) }", ".spatialHoverEffect()"], ["node:elevation-profile"])

LU = C + "LandscapeUnavailable.kt"
add(LU, ["LandscapeUnavailable"], [".widthIn(max = 560.dp)", ".backgroundMaterial(style = Material.Regular)", ".padding(32.dp)", "verticalArrangement = Arrangement.spacedBy(16.dp)"], ["node:unavailable-root"])
add(LU, ["LandscapeUnavailable"], ["modifier = Modifier.size(40.dp)", "tint = PicoTheme.colorScheme.alert"], ["node:unavailable-icon"])
add(LU, ["LandscapeUnavailable"], ["R.string.unavailable_title"], ["node:unavailable-title"])
add(LU, ["LandscapeUnavailable"], ["R.string.unavailable_body"], ["node:unavailable-body"])
add(LU, ["LandscapeUnavailable"], ["Button(colors = OlympButtons.colors(), onClick = onBack) { Text(stringResource(R.string.back_to_mountains)) }"], ["node:unavailable-back", "action:back-from-unavailable"])

# Model assets: the shipped catalogue names every GLB the app loads.
cat = MODULE + "/src/main/assets/catalogue.json"
models = [a for a in spec["assets"] if a["kind"] == "model"]
add(cat, ["puckAsset", "landscapeAsset"], sorted({a["src"].removeprefix("app/src/main/assets/") for a in models}),
    [f"asset:{a['id']}" for a in models])
# Poster images are preview-only stand-ins for the models (spec `purpose`): the app ships the model
# each poster depicts, so a poster is anchored to that model's path in the catalogue.
posters = [a for a in spec["assets"] if a["id"].startswith("poster-")]
by_id = {a["id"]: a for a in models}
def depicted(poster_id):
    model_id = "model-" + poster_id.removeprefix("poster-").replace("-map-", "-landscape-")
    return by_id[model_id]["src"].removeprefix("app/src/main/assets/")
add(cat, ["puckAsset", "landscapeAsset"], sorted({depicted(a["id"]) for a in posters}), [f"asset:{a['id']}" for a in posters])
M[-1]["note"] = "preview-only posters; each token is the shipped model the poster depicts"

add(cat, ["schemaVersion", "countries"], ['"id": "switzerland"', '"id": "china"'], ["data-case:normal"])

# tools/validate.sh runs PICO's validator on the app module, so source paths are module-relative.
for mapping in M:
    mapping["file"] = str(Path(mapping["file"]).relative_to(MODULE))

receipt = {
    "schema_version": 1,
    "design_spec": {"path": "design-spec.json", "sha256": hashlib.sha256(spec_path.read_bytes()).hexdigest()},
    "source_mappings": M,
    "implementation": contract,
}
out = ROOT / ".scratch/design_implementation_map.json"
out.write_text(json.dumps(receipt, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
print("wrote", out, len(M), "mappings")
