# Hands loop 3: hand and controller interactions

Branch `claude/hands-loop-5e0ed0`, from `main` at 45f040d. Eight commits, one fix each. Every one passes
`./gradlew testDebugUnitTest` (126 → 149 tests, 0 failures) and `assembleRelease`; the design-style
verifier passes (0 errors). **Nothing was run on an emulator or a device** (both forbidden), so every
on-headset effect below is unverified.

## How the SDK picks a hit target (6.1.9)

- No public doc gives the hit order for nested colliders and panels. The SDK docs (`pico-dev-knowledge`,
  `agent-vault`) cover `CollisionComponent` / `InteractableComponent` / `HoverEffectComponent` and the
  *render* sort of 3D vs 2D (`SortAsUIElementComponent`, which affects drawing only). The emulator run
  (`.scratch/gestures2/README.md`) fits a nearest-hit ray cast: with one box ≥ 0.33 m tall around the
  map, the ray met the box's face before every pin inside it.
- `ShapeResource` (core 6.1.9 bytecode) has `createBox / Sphere / Capsule / ConvexMesh / StaticMesh`
  and `offsetByTranslation`, and `CollisionComponent` takes a list of shapes. So the hit volume can be a
  compound of offset boxes.
- `SpatialTapValue` gives `position`, `interactionKind` and `targetEntity`, but no ray. `SpatialDragValue`
  adds `InputDevicePose` (`rawPosition`, `rawRotation`). `InteractionKind` is `DirectPinch / Poke /
  GazePinch / RayBasedPinch / Pointer / Unknown`. Nothing gives the hit distance during a drag, so a
  distance-scaled slop could only be a guess (see below).
- `controllerHapticFeedback` (foundation bytecode) collects the controller from pointer downs it sees on
  its node and pulses on a `PressInteraction.Press` from its source. So a press emitted mid-gesture
  pulses the controller that went down on that node.
- Hover groups: `SpatialHoverEffectGroup.behavior(Trigger | Responder | …)`, documented in
  `spatial-sdk_…_spatial-hover.md`.

## Fixes

| # | Commit | What | Logic tested by |
|---|--------|------|-----------------|
| 1 | 1eb10e5 | **Pins win taps.** The map's hit box is now a grid of 14 × 14 columns (cells outside the disc skipped), each as tall as the terrain shown in its cell and cut to the ground within 3 cm of a shown pin. It is reshaped once a zoom has held still for 150 ms. Grabs anywhere on the terrain still land; a grab on a pin turns the map (its panel is part of the map). `HitColumns.kt`, `LandscapeScene.shapeHits`. | `HitColumnsTest`: rays from a viewer to pin badges: the old box blocks them, the columns don't, from all four sides; a pin behind the peak stays hidden; the terrain is covered; rim cells; floor height |
| 2 | 7145e9d | **Timeline pills: 56 dp target.** An invisible 56 dp area over each pill (`pressableArea`) takes the click and the pulse. A hover group lights the pill itself (`hoverShape`), so the highlight keeps the pill's shape. Stacked places step a whole target up (tier 44 → 56 dp), so neighbouring targets don't overlap. | `TimelinePinTargetTest` (target bands ≥ 56 dp, disjoint across tiers) |
| 3 | 3f9ef34 | **Frame-rate independent motion.** The hand-turn spring (1600) and pinch-zoom spring (900) used a semi-implicit Euler step, which overshoots once ω·dt passes ~1.2 (30 fps, or a hitch while a disc rebuilds). They are now solved exactly (`criticallyDamped`). The glide is integrated exactly (`glideStep`). The hand's speed is smoothed by time, not per event (τ 0.033 s map, 0.047 s ring: the old 0.4 / 0.3 weights at 60 Hz). | `MotionTest`: same landing at 20–120 Hz, no overshoot (the old step overshot at 20 Hz), the same glide however the time is cut, the same flick speed from 60/90/120 Hz hands |
| 4 | 9c9b33f | **No tap at the end of a turn.** Taps during a turn or pinch, or within 250 ms after release (or cancel), are dropped. This covers the map box (as before), waypoint badges, timeline pills and the carousel's pucks. | `GestureTrackerTest`: turn, pinch, cancel, tap, other surface |
| 5 | 8928a8f | **A pinch catches a glide** (`touching`), so you never zoom a spinning map. | `GestureTrackerTest` |
| 6 | 0eae696 | **Button role** on every custom target (`pressable`, `pressableArea`). | n/a (semantics only) |
| 7 | dc5e462 | **Controller pulse when a grab takes hold** of the map or the ring: one press as the gesture passes its slop, one release on let go, nothing for taps (`GrabEdge`, `GrabFeedback`). | `GestureTrackerTest`: a tap is silent; a turn gives one pulse even with a pinch joining and leaving; another surface's gesture is silent |
| 8 | 29df043 | **Map accessibility actions:** zoom in/out (1.5×) and turn left/right (45°), English and Chinese. Zoom otherwise needs two hands. | the view model's clamp is already in `ExploreViewModelTest` |

Diff in `TrailLandscape.kt` (shared with the performance session): the hit box block and `shapeHits`, the
gesture callbacks, and three single-step swaps in the tick loop and `updateZoom` (spring and glide).
Placement (`place`, `showView`) is not touched. `TerrainZoom.kt` is not touched.

## Not done

- **Story chapter dots (32 dp):** `StoryBar` is never shown (every story is a timeline). 14 dots at 56 dp
  don't fit beside the credit, so this needs a layout change.
- **Rubber-banding at the zoom limits:** shown zoom above 4× would need discs built past `MAX_ZOOM`
  (TerrainZoom, the performance session's file), and below 1× has no view. Today the zoom stops hard at
  1× and 4×, and pinching back responds at once (nothing builds up past the limit).
- **Hover on the terrain itself:** the hit box has no mesh to highlight; pins, pills, pucks and the bars
  have hover.
- **Distance- or kind-scaled slop:** the SDK reports `InteractionKind` but no hit distance during a drag
  (see above).

## Assumptions only a headset can confirm

1. Nearest hit wins between a pin's panel and the hit columns (the whole of fix 1 rests on it).
2. Offset compound boxes (`createBox(..).offsetByTranslation(..)`, ~150 per map) are hit-testable, and
   rebuilding them after a zoom doesn't stutter.
3. The hover group lights the pill when the invisible area around it is hovered (Trigger → Responder).
4. A press emitted mid-gesture pulses the controller (fix 7); with bare hands it is a no-op.
5. Whether the runtime reports a tap on release after a drag at all (fix 4 is harmless if not).

## Constants to tune on a headset

| Feel | Constant | File | Now |
|------|----------|------|-----|
| Tap vs turn | `GestureTracker.DRAG_SLOP_DP` | GestureTracker.kt | 6 dp (consider a larger value for `RayBasedPinch`/`Pointer`, from `drag.interactionKind`) |
| Tap vs pinch | `GestureTracker.PINCH_SLOP` | GestureTracker.kt | 0.03 (abs ln scale) |
| Release counts as flick if moved within | `GestureTracker.REST_NS` | GestureTracker.kt | 80 ms |
| Flick speed smoothing | `GestureTracker.RATE_TAU_S`, `RING_RATE_TAU_S` | GestureTracker.kt, MountainCarousel.kt | 0.033 s, 0.047 s |
| Tap guard after a turn | `GestureTracker.TAP_GUARD_NS` | GestureTracker.kt | 250 ms |
| Turn per hand movement | `MAP_DRAG_DEG_PER_DP` | TrailLandscape.kt | 0.35 °/dp |
| Map under the hand / settling | `HAND_TURN_STIFFNESS`, `TURN_STIFFNESS` | TrailLandscape.kt | 1600, 200 |
| Glide | `GLIDE_DECAY_S`, `GLIDE_MIN_DEG_S`, `GLIDE_MAX_DEG_S`, `GLIDE_STOP_DEG_S` | TrailLandscape.kt | 0.35 s, 30, 540, 3 °/s |
| Pinch follow / scripted zoom | `PINCH_ZOOM_STIFFNESS`, `ZOOM_STIFFNESS`, `PINCH_ACTIVE_NS` | TrailLandscape.kt | 900, 30, 150 ms |
| Zoom range | `MAX_ZOOM` (and `MAP_ZOOM_MAX` in the view model) | TrailLandscape.kt | 4× (hard stop) |
| Hit volume detail / pin clearance | `HIT_CELLS`, `PIN_CLEAR_M`, `HIT_MIN_TOP_M`, `HIT_SETTLE_NS` | TrailLandscape.kt | 14, 0.03 m, 0.008 m, 150 ms |
| Timeline pill target / stacking | `PIN_HIT_DP`, `PIN_TIER_DP` | TimelinePins.kt | 56 dp, 56 dp |
| Ring | `DRAG_DP_PER_ITEM`, `FLING_SECONDS`, `SPRING_STIFFNESS`, `SPRING_DAMPING_RATIO` | MountainCarousel.kt | 220 dp, 0.18 s, 200, 0.82 |
| Accessibility steps | `ACTION_ZOOM_STEP`, `ACTION_TURN_DEG` | TrailLandscape.kt | 1.5×, 45° |
| Grab pulse strength | `controllerHapticFeedback(hapticType = …)` (default type now) | TrailLandscape.kt, MountainCarousel.kt | default |

## Headset checklist

Tap a pin on a low slope and on the summit, at 1× and at 4×, from the front and the side. Tap a timeline
pill at its edge and just above it, where a dozen places stack. Turn and pinch starting on a pin (the
map should turn and the pin should not open). Flick, then pinch mid-glide (the map should stop). Watch for
shake while turning during a zoom rebuild. Feel for one pulse when a turn takes hold, with a controller.
