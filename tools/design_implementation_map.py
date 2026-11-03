"""Writes .scratch/design_implementation_map.json, the receipt PICO's design-fidelity gate checks.

Run:  python3 tools/design_implementation_map.py

Source paths are relative to the app module, the target tools/validate.sh gives PICO's validator.

The receipt pins design-spec.json by SHA-256, so rerun this after every spec revision, and
re-check the code against the spec first: the implementation projection is the checker's own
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
add(UI + "ExploreScreen.kt", ["ExploreContent"],
    ["BoxWithConstraints(modifier.fillMaxSize())", "AnimatedContent("], ["node:hike-volume"])
add(UI + "ExploreScreen.kt", ["COMPACT_MAX_WIDTH_DP", "ExploreContent"],
    ["COMPACT_MAX_WIDTH_DP = 880", "maxWidth.value <= COMPACT_MAX_WIDTH_DP"], ["responsive-rule:compact-volume"])
add(UI + "ExploreScreen.kt", ["CarouselState"],
    ["private fun CarouselState(", "Box(Modifier.fillMaxSize()) {"], ["state:carousel", "node:carousel-root"])
add(UI + "ExploreScreen.kt", ["LandscapeState"],
    ["is ExploreMode.Hike -> LandscapeState(", "TrailLandscape("], ["state:landscape", "node:landscape-root"])
add(UI + "ExploreScreen.kt", ["ExploreContent", "LandscapeUnavailable"],
    ["is ExploreMode.Unavailable ->", "LandscapeUnavailable(mountain, onBack = { onEvent(ExploreEvent.BackToCarousel) })"],
    ["state:landscape-unavailable", "transition:t-unavailable-back"])
add(UI + "ExploreScreen.kt", ["ExploreContent"],
    ["state.error != null -> Column(", "Modifier.align(Alignment.Center).padding(32.dp)", "R.string.carousel_load_failed",
     "textAlign = TextAlign.Center", "Button(colors = OlympButtons.colors(), onClick = { onEvent(ExploreEvent.Retry) })", "R.string.carousel_retry"],
    ["state:catalogue-unavailable", "node:catalogue-unavailable-root", "node:catalogue-failed-title", "node:retry-button",
     "data-case:error"])
add(UI + "ExploreScreen.kt", ["CarouselState", "MountainCarousel"],
    ["ExploreEvent.RequestExplore", "explore.tweenOnTimer(1f, EXPLORE_MORPH_MS)", "onEvent(ExploreEvent.ExploreFront)",
     "onExplore = { onEvent(ExploreEvent.RequestExplore) }", "if (it == frontIndex) startExplore()"],
    ["action:explore", "transition:t-explore", "transition:t-explore-front"])
add(UI + "ExploreScreen.kt", ["CarouselState", "CreditsSheet"],
    ["onOpenCredits = { creditsOpen = true }", "onDismiss = { creditsOpen = false }"], ["action:open-credits", "action:close-credits"])
add(UI + "ExploreScreen.kt", ["LandscapeState", "VolumeBar", "ControlStrip"],
    ["VolumeBar {", "ControlStrip("], ["node:control-strip"])
# The plan sheet, over the volume (the app is one window): opened from either bar, closed with its close button.
add(UI + "ExploreScreen.kt", ["ExploreContent"],
    ["onOpenPlan = { onEvent(ExploreEvent.ShowPlan(true)) }", "if (state.planOpen) PlanSheet(state = state, onEvent = onEvent)"],
    ["action:open-plan"])
add(C + "PlanSheet.kt", ["PlanSheet"], ["val close = { onEvent(ExploreEvent.ShowPlan(false)) }", "trailingAction = { SheetCloseButton(onClose = close) }"],
    ["action:close-plan"])
add(UI + "ExploreScreen.kt", ["LandscapeState"],
    ["onBack = { onEvent(ExploreEvent.BackToCarousel) }", "if (failed && visible) onEvent(ExploreEvent.LandscapeFailed)"],
    ["transition:t-back", "transition:t-landscape-failed"])

VM = UI + "ExploreViewModel.kt"
add(VM, ["ExploreViewModel", "onEvent"], ["is ExploreEvent.SelectCountry -> _state.update", "rotation = 0,"], ["action:set-country"])
add(VM, ["ExploreViewModel", "onEvent"], ["is ExploreEvent.BringToFront -> _state.update", "CarouselLayoutUseCase.rotationToFront"], ["action:rotate-to-item"])
add(VM, ["ExploreViewModel", "onEvent"], ["ExploreEvent.ExploreFront -> {", "progress = hikeProgress(hike, 0f)", "mapRotationDeg = playback.openingRotationDeg(hike.route, hike.northX, hike.northZ),"], ["action:enter-landscape"])
add(VM, ["ExploreViewModel", "onEvent"], ["ExploreEvent.BackToCarousel -> _state.update", "mode = ExploreMode.Carousel, progress = null, selectedWaypoint = null, planOpen = false"], ["action:back"])
add(VM, ["ExploreViewModel", "onEvent"], ["ExploreEvent.LandscapeFailed -> _state.update", "ExploreMode.Unavailable(mode.mountainId)"], ["action:landscape-failed"])
add(VM, ["ExploreViewModel", "load"], [".onFailure { e -> _state.update { it.copy(loading = false, error ="], ["action:catalogue-failed", "transition:t-catalogue-failed"])
add(VM, ["ExploreViewModel", "load"], ["ExploreEvent.Retry -> load()", ".onSuccess { catalogues ->"], ["action:retry-catalogue", "transition:t-retry"])
add(VM, ["ExploreViewModel", "onEvent"], ["is ExploreEvent.SetProgress -> _state.update", "hikeProgress(hike, event.fraction)"], ["action:set-progress"])
add(VM, ["ExploreViewModel", "onEvent"], ["is ExploreEvent.SelectMapStyle -> _state.update { it.copy(mapStyle = event.style) }"], ["action:set-map-style"])
add(VM, ["ExploreViewModel", "onEvent"], ["is ExploreEvent.SelectWaypoint -> _state.update", "it.copy(selectedWaypoint = event.index.takeIf { i -> i != it.selectedWaypoint })"], ["action:select-waypoint"])
add(VM, ["ExploreViewModel", "onEvent"], ["ExploreEvent.DismissWaypoint -> _state.update { it.copy(selectedWaypoint = null) }"], ["action:dismiss-waypoint"])
add(VM, ["ExploreViewModel", "onEvent"], ["is ExploreEvent.RotateMap -> _state.update { it.copy(mapRotationDeg = it.mapRotationDeg + event.deltaDeg) }"], ["action:rotate-map"])
add(VM, ["ExploreViewModel", "onEvent"], ["ExploreEvent.ResetMapNorth -> _state.update", "((it.mapRotationDeg % 360f) + 540f) % 360f - 180f"], ["action:reset-map-north"])
add(VM, ["ExploreViewModel", "startPlayback", "stopPlayback"], ["ExploreEvent.TogglePlay -> if (_state.value.playing) stopPlayback() else startPlayback()", "FOLLOW_EASE = 0.035f", "FRAME_MS = 16L", "arrival = stamp.copy(secondsLeft = ARRIVAL_COUNTDOWN_S.takeIf { hasScene })"], ["action:toggle-play"])
add(VM, ["ExploreViewModel", "onEvent"], ["is ExploreEvent.StepDeparture -> _state.update", "HikePlanUseCase.DEPARTURE_STEP_MIN", "coerceIn(HikePlanUseCase.DEPARTURE_RANGE_MIN)"], ["action:step-departure"])
add(VM, ["ExploreViewModel", "onEvent"], ["is ExploreEvent.ShowPlace -> _state.update", "it.copy(revealedPlace = event.index, selectedWaypoint = null)"], ["action:show-place"])
add(VM, ["ExploreViewModel", "onEvent"], ["ExploreEvent.HidePlace -> _state.update { it.copy(revealedPlace = null) }"], ["action:hide-place"])

add(C + "VolumeBar.kt", ["VolumeBar"],
    ["NormalizedPoint3D.BottomFront", "AugmentContentAlignment.TopCenter", "followViewpoints = ViewPoint.All", "cornerRadius = 32.dp", "enableMaterialBackground = true"],
    ["node:carousel-bar"])

CC = C + "CarouselChrome.kt"
add(CC, ["CarouselBar"], ["modifier.width(960.dp).padding(start = 12.dp, end = 24.dp, top = 16.dp, bottom = 16.dp)", "horizontalArrangement = Arrangement.spacedBy(20.dp)"], ["node:bar-content"])
add(CC, ["CarouselBar"], ["IconButton(colors = OlympButtons.iconColors(), onClick = onOpenCredits", "R.drawable.ic_info_circle"], ["node:credits-button", "asset:icon-info"])
add(CC, ["CountryToggle"], ["SegmentControl(modifier = modifier)", "R.string.country_switzerland", "R.string.country_china", "R.string.country_japan", "Modifier.width(300.dp)"], ["node:country-toggle"])
add(CC, ["CarouselBar"], ["Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp))"], ["node:bar-mountain"])
add(CC, ["CarouselBar"], ["text = mountain.name.text()", "PicoTheme.typography.headlineSmall"], ["node:mountain-name"])
add(CC, ["CarouselBar"], ["R.string.carousel_mountain_meta"], ["node:mountain-meta"])
add(CC, ["CarouselBar"], ["horizontalArrangement = Arrangement.spacedBy(14.dp)", "if (hike != null)"], ["node:hike-row"])
add(CC, ["CarouselBar"], ["text = hike.name.text()", "PicoTheme.typography.titleSmall"], ["node:hike-name"])
add(CC, ["CarouselBar", "Stat"], ["Stat(R.drawable.ic_route, km(hike.distanceKm), R.string.strip_stat_distance_caption)", "modifier = Modifier.size(STAT_ICON_DP.dp)"],
    ["node:hike-distance", "node:hike-distance-icon", "node:hike-distance-value", "asset:icon-distance"])
add(CC, ["CarouselBar", "Stat"], ["Stat(R.drawable.ic_arrow_long_up, meters(hike.ascentM), R.string.strip_stat_ascent_caption)"],
    ["node:hike-ascent", "node:hike-ascent-icon", "node:hike-ascent-value", "asset:icon-ascent"])
add(CC, ["CarouselBar", "Stat"], ["Stat(R.drawable.ic_arrow_long_down, meters(hike.descentM), R.string.strip_stat_descent_caption)"],
    ["node:hike-descent", "node:hike-descent-icon", "node:hike-descent-value", "asset:icon-descent"])
add(CC, ["CarouselBar"], ["Text(it.difficulty, style = PicoTheme.typography.labelLarge"], ["node:hike-grade"])
add(CC, ["CarouselBar"], ["R.string.carousel_terrain_pending", "PicoTheme.colorScheme.labelTertiary"], ["node:terrain-note-text"])
add(CC, ["CarouselBar"], ["verticalArrangement = Arrangement.spacedBy(10.dp)"], ["node:bar-actions"])
add(CC, ["CarouselBar"], ["Button(colors = OlympButtons.colors(), onClick = onExplore, enabled = mountain.hike != null)", "R.string.carousel_explore_hike"], ["node:explore-button"])
add(CC, ["CarouselBar"], ["PageControl(currentIndex = index, onClickAction = onSelectIndex, totalDots = count)"], ["node:carousel-pager"])

CS = C + "CreditsSheet.kt"
add(CS, ["CreditsSheet"], ["Sheet(", "leadingAction = null", "onDismissRequest = onDismiss", "R.string.credits_title"], ["node:credits-sheet"])
add(CS, ["CreditsSheet"], ["Modifier.width(560.dp).heightIn(max = 640.dp).verticalScroll(rememberScrollState())", "verticalArrangement = Arrangement.spacedBy(16.dp)"], ["node:credits-body"])
add(CS, ["CreditsSheet", "Credit"], ["Credit(R.string.credits_swiss_heading, R.string.credits_swiss_body)", "Column(verticalArrangement = Arrangement.spacedBy(4.dp))"],
    ["node:credits-swiss", "node:credits-swiss-heading", "node:credits-swiss-body"])
add(CS, ["CreditsSheet", "Credit"], ["Credit(R.string.credits_copernicus_heading, R.string.credits_copernicus_body)"],
    ["node:credits-copernicus", "node:credits-copernicus-heading", "node:credits-copernicus-body"])
add(CS, ["CreditsSheet", "Credit"], ["Credit(R.string.credits_osm_heading, R.string.credits_osm_body)"],
    ["node:credits-osm", "node:credits-osm-heading", "node:credits-osm-body"])
add(CS, ["CreditsSheet"], ["R.string.credits_version, versionName", "PicoTheme.typography.labelSmall"], ["node:credits-version"])

MC = C + "MountainCarousel.kt"
add(MC, ["MountainCarousel"], ["SpatialView(", "Vector3(slot.x * scene.radius, base, slot.z * scene.radius)", "currentOnTap(index)"], ["node:mountain-carousel"])
add(MC, ["MountainCarousel"], ["onDragEnd = {", "currentOnRotate(target - currentRotation)"], ["action:drag-carousel"])
add(MC, ["PlaceholderPuck"], ["private fun PlaceholderPuck(mountain: Mountain, modifier: Modifier)", "R.string.carousel_placeholder_puck"], ["data-case:fallback"])

TL = C + "TrailLandscape.kt"
PL = UI.replace("ui/explore/", "ui/place/") + "PlaceStage.kt"
add(TL, ["TrailLandscape"], ["SpatialView(", "onLoadFailed()", "onRotateMap(-drag.dragAmount.x.toDp().value * MAP_DRAG_DEG_PER_DP)",
    "buildHiker(hiker, scene)", "WaypointMarker(badge = badge, label = pinLabel, hasScene = milestone.splat != null, onClick = { onSelectWaypoint(index) })"], ["node:trail-landscape"])
add(PL, ["PlaceStageScreen"], ["GaussianSplattingResource.load(args.asset, LoadType.FROM_ASSETS)", "GaussianSplattingComponent().apply { gaussianSplattingResource = res",
    "AttachmentPanel(id = PANEL_ID)"], ["node:place-view"])
add(PL, ["PlacePanel"], ["Modifier.padding(horizontal = 24.dp, vertical = 16.dp)", "horizontalArrangement = Arrangement.spacedBy(16.dp)"], ["node:place-credit", "node:place-credit-text"])
add(PL, ["PlacePanel"], ["Text(args.name, style = PicoTheme.typography.titleMedium"], ["node:place-name"])
add(PL, ["PlacePanel"], ["R.string.place_credit, args.creditAuthor, args.creditLicense"], ["node:place-photo-credit"])
add(PL, ["PlacePanel"], ["Button(colors = OlympButtons.colors(), onClick = onBack, enabled = enabled) { Text(stringResource(R.string.place_back_to_map)) }"], ["node:place-back-button"])
add(TL, ["WaypointPopover"], ["SpatialPopup(", "VerticalPlacement.above(offset = (-8).dp)", "defaultMinWidth = 220.dp"], ["node:waypoint-popover"])
add(TL, ["WaypointPopover"], ["Modifier.width(POPOVER_WIDTH).padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 16.dp)"], ["node:popover-body"])
add(TL, ["WaypointPopover"], ["style = if (arrivalSummary != null) PicoTheme.typography.titleSmall else PicoTheme.typography.labelSmall"], ["node:popover-kind"])
add(TL, ["WaypointPopover"], ["Text(name, style = PicoTheme.typography.titleMedium"], ["node:popover-name"])
add(TL, ["WaypointPopover"], ["R.string.waypoint_elevation, meters(it)"], ["node:popover-elevation"])
add(TL, ["WaypointPopover"], ["R.string.waypoint_distance, km(distanceKm)"], ["node:popover-distance"])
add(TL, ["WaypointPopover"], ["Text(if (countdown != null) stringResource(R.string.arrival_stand_here, countdown) else stringResource(R.string.place_view))"], ["node:place-view-button"])

CSt = C + "ControlStrip.kt"
add(CSt, ["ControlStrip"], ["modifier.width(if (compact) 760.dp else 880.dp).padding(start = 8.dp, end = 24.dp, top = 12.dp, bottom = 12.dp)",
    "verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp)"], ["node:strip-content"])
add(CSt, ["ControlStrip"], ["IconButton(colors = OlympButtons.iconColors(), onClick = onBack", "R.drawable.ic_arrow_left"], ["node:back-button", "asset:icon-back"])
add(CSt, ["ControlStrip"], ["Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp))"], ["node:strip-title"])
add(CSt, ["ControlStrip"], ["R.string.strip_hike_name, mountain.name.text(), hike.name.text()"], ["node:strip-hike-name"])
add(CSt, ["ControlStrip"], ["R.string.strip_region_attribution, mountain.region.text(), style.attribution"], ["node:strip-subtitle"])
add(CSt, ["ControlStrip"], ["IconButton(colors = OlympButtons.iconColors(), onClick = onOpenPlan"], ["node:plan-button"])
add(CSt, ["ControlStrip"], ["Row(horizontalArrangement = Arrangement.spacedBy(if (compact) 12.dp else 20.dp))"], ["node:strip-stats", "node:strip-top-row"])
add(CSt, ["ControlStrip", "StripStat"], ["StripStat(R.drawable.ic_route, km(hike.distanceKm), R.string.strip_stat_distance_caption, compact)", "if (!compact) {"],
    ["node:stat-distance", "node:stat-distance-line", "node:stat-distance-icon", "node:stat-distance-value", "node:stat-distance-caption"])
add(CSt, ["ControlStrip", "StripStat"], ["StripStat(R.drawable.ic_clock, duration(progress.totalMinutes), R.string.strip_stat_time_caption, compact)"],
    ["node:stat-time", "node:stat-time-line", "node:stat-time-icon", "node:stat-time-value", "node:stat-time-caption", "asset:icon-time"])
add(CSt, ["ControlStrip", "StripStat"], ["StripStat(R.drawable.ic_arrow_long_up, meters(hike.ascentM), R.string.strip_stat_ascent_caption, compact)"],
    ["node:stat-ascent", "node:stat-ascent-line", "node:stat-ascent-icon", "node:stat-ascent-value", "node:stat-ascent-caption"])
add(CSt, ["ControlStrip", "StripStat"], ["StripStat(R.drawable.ic_arrow_long_down, meters(hike.descentM), R.string.strip_stat_descent_caption, compact)",
    "modifier = Modifier.size(STAT_ICON_DP.dp)"],
    ["node:stat-descent", "node:stat-descent-line", "node:stat-descent-icon", "node:stat-descent-value", "node:stat-descent-caption"])
add(CSt, ["ControlStrip"], ["Compass(rotationDeg = mapRotationDeg, onRotate = onRotateMap, onResetNorth = onResetNorth)"], ["node:strip-bottom-row"])
add(CSt, ["ControlStrip"], ["IconButton(colors = OlympButtons.iconColors(), onClick = onTogglePlay", "R.drawable.ic_player_play", "R.drawable.ic_player_pause"],
    ["node:play-button", "node:pause-button", "asset:icon-play", "asset:icon-pause"])
add(CSt, ["ControlStrip"], ["ElevationProfile(hike = hike, fraction = progress.fraction, onScrub = onProgress, modifier = Modifier.weight(1f))"], ["node:strip-track"])
add(CSt, ["ControlStrip"], ["R.string.strip_position, km(progress.distanceKm), meters(progress.elevationM)"], ["node:position-readout"])
add(CSt, ["StyleToggle"], ["if (hike.styles.size > 1)", "SegmentControl(modifier = Modifier.width(200.dp))", "MapStyleId.Terrain to R.string.style_terrain"], ["node:style-toggle"])

add(C + "Compass.kt", ["Compass"], ["IconButton(", "Canvas(Modifier.size(26.dp))", "DEG_PER_DP = 0.75f", "onClick = onResetNorth"], ["node:map-compass"])
add(CSt, ["ControlStrip"], ["ZoomButtons(zoom = mapZoom, onZoomBy = onZoomBy)"], ["node:zoom-buttons"])
add(C + "ZoomButtons.kt", ["ZoomButtons"], ["onClick = { onZoomBy(1f / MAP_ZOOM_STEP) }, enabled = zoom > 1f", "R.drawable.ic_minus", "R.string.zoom_out"],
    ["node:zoom-out-button", "asset:icon-zoom-out"])
add(C + "ZoomButtons.kt", ["ZoomButtons"], ["onClick = { onZoomBy(MAP_ZOOM_STEP) }, enabled = zoom < MAP_ZOOM_MAX", "R.drawable.ic_plus", "R.string.zoom_in"],
    ["node:zoom-in-button", "asset:icon-zoom-in"])
add(UI + "ExploreViewModel.kt", ["ExploreViewModel"], ["it.copy(mapZoom = (it.mapZoom * event.factor).coerceIn(1f, MAP_ZOOM_MAX))"], ["action:zoom-map"])
add(UI + "ExploreViewModel.kt", ["ExploreViewModel"], ["ExploreEvent.ResetMapZoom -> _state.update { it.copy(mapZoom = 1f) }"], ["action:reset-map-zoom"])
add(C + "ElevationProfile.kt", ["ElevationProfile"], [".height(56.dp)", "detectTapGestures { onScrub((it.x / size.width).coerceIn(0f, 1f)) }"], ["node:elevation-profile"])

PS = C + "PlanDetails.kt"
PC = UI.replace("explore/", "planner/") + "components/PlannerContent.kt"
add(C + "PlanSheet.kt", ["PlanSheet", "PlannerContent"], ["R.string.plan_title, mountain.name.text(), hike.name.text()", "PlannerContent("], ["node:plan-sheet"])
add(PS, ["PlanDetails"], ["Column(modifier, verticalArrangement = Arrangement.spacedBy(14.dp))"], ["node:plan-body"])
add(PS, ["PlanDetails", "Fact"], ["R.string.plan_grade", "R.string.plan_grade_value_estimated", "R.string.plan_grade_value,", "modifier = Modifier.width(140.dp)"],
    ["node:plan-grade-row", "node:plan-grade-label", "node:plan-grade-value", "node:plan-grade-value-estimated"])
add(PS, ["PlanDetails", "Fact"], ["Fact(stringResource(R.string.plan_season), months(facts.bestMonths))"], ["node:plan-season-row", "node:plan-season-label", "node:plan-season-value"])
add(PS, ["PlanDetails", "Warning"], ["if (!plan.inSeason) Warning(stringResource(R.string.plan_out_of_season))", "R.drawable.ic_exclamation_mark_fill", "modifier = Modifier.size(20.dp)"],
    ["node:plan-season-warning", "node:plan-season-icon", "node:plan-season-text", "asset:icon-alert"])
add(PS, ["PlanDetails", "Fact"], ["Fact(stringResource(R.string.plan_access), facts.access.text())"], ["node:plan-access-row", "node:plan-access-label", "node:plan-access-value"])
add(PS, ["PlanDetails", "Fact"], ["facts.lift?.let { Fact(stringResource(R.string.plan_lift), it.text()) }"], ["node:plan-lift-row", "node:plan-lift-label", "node:plan-lift-value"])
add(PS, ["PlanDetails", "Fact"], ["facts.stops?.let { Fact(stringResource(R.string.plan_stops), it.text()) }"], ["node:plan-stops-row", "node:plan-stops-label", "node:plan-stops-value"])
add(PS, ["PlanDetails", "Warning"], ["facts.note?.let { Warning(it.text()) }"], ["node:plan-note-warning", "node:plan-note-icon", "node:plan-note-text"])
add(PS, ["PlanDetails"], ["HorizontalDivider()"], ["node:plan-divider"])
add(PS, ["PlanDetails"], ["Text(stringResource(R.string.plan_start)", "value = clock(plan.departure),"],
    ["node:plan-start-row", "node:plan-start-label", "node:departure-stepper"])
add(PS, ["PlanDetails", "Fact"], ["R.string.plan_arrive_value, clock(plan.arrival), duration(plan.walkingMinutes)"], ["node:plan-arrive-row", "node:plan-arrive-label", "node:plan-arrive-value"])
add(PS, ["PlanDetails", "Fact"], ["plan.sunset?.let { Fact(stringResource(R.string.plan_sunset), clock(it)) }"], ["node:plan-sunset-row", "node:plan-sunset-label", "node:plan-sunset-value"])
add(PS, ["PlanDetails"], ["R.string.plan_daylight_ok, duration(margin)) to PicoTheme.colorScheme.passable"], ["node:plan-daylight-ok"])
add(PS, ["PlanDetails"], ["R.string.plan_daylight_tight, duration(margin)) to PicoTheme.colorScheme.alert"], ["node:plan-daylight-tight"])
add(PS, ["PlanDetails"], ["R.string.plan_daylight_dark, duration(abs(margin))) to PicoTheme.colorScheme.error"], ["node:plan-daylight-dark"])
add(PS, ["PlanDetails"], ["R.string.plan_sunset_note"], ["node:plan-sunset-note"])

LU = C + "LandscapeUnavailable.kt"
add(LU, ["LandscapeUnavailable"], ["modifier.widthIn(max = 560.dp).padding(32.dp)", "verticalArrangement = Arrangement.spacedBy(16.dp)"], ["node:unavailable-root"])
add(LU, ["LandscapeUnavailable"], ["modifier = Modifier.size(40.dp)", "tint = PicoTheme.colorScheme.alert"], ["node:unavailable-icon"])
add(LU, ["LandscapeUnavailable"], ["R.string.unavailable_title"], ["node:unavailable-title"])
add(LU, ["LandscapeUnavailable"], ["R.string.unavailable_body", "maxLines = 2"], ["node:unavailable-body"])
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
