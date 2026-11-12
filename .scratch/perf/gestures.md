# Gesture review against the decompiled SDK (com.pico.spatial.ui:foundation 6.1.9)

Read with Android Studio's java-decompiler and `javap -c` (the drag detector's main lambda does not
decompile; its bytecode was read instead).

## Which handler sees an event first

The map's Box chains `pointerInput` drag, then tap, then scale. In Compose's Main pass the modifier
nearest the layout runs first, so each event goes scale -> tap -> drag; on the carousel, tap -> drag.

## What each detector requires and consumes

| Detector | First down | Consumes | Later events |
| --- | --- | --- | --- |
| `detectSpatialTapGesture` | `awaitFirstDownEvent(requireUnconsumed = true)` (mask 3 in `$default`), then the entity verifier | the down (`downChange.consume()`), and the up on a successful tap | `awaitAllUpOrCancelEvent` only reads `isConsumed` (Final pass); moves are not consumed |
| `detectSpatialDragGesture` | `awaitFirstDownEvent(requireUnconsumed = false)` (explicit `iconst_0`, mask 2) | each move once dragging (`change.consume()` in onDrag) | before the runtime reports the drag (`SpaceDragGestureInfo` BEGIN/DRAGGING), every event must be unconsumed **and pass the entity verifier**, or the gesture is dropped until all pointers are up |
| `detectSpatialScaleGesture` | `requireUnconsumed = true`; second down also `requireUnconsumed = true` | both pointers while scaling | — |

So the tap detector consuming the down does **not** drop drags: the drag detector takes a consumed
down. Nothing consumes a move before a drag starts except a running two-hand scale (intended). The
scale detector runs first in the Main pass, so its unconsumed-down requirement is met.

## Hit box

At 1x the box is the plate square, `max(size.y, 0.33 m)` high in the map's frame; the tallest 1x
terrain (Eiger) reaches 0.314 m. Zoomed relief is capped at `lowest + MAX_RELIEF_M` = 0.015 + 0.3 =
0.315 m for every hike (all 15 heights files have lowest 0.015 m), so the box covers the zoomed
terrain too. While staged (flat, hidden) the box is disabled on purpose.

## Remaining risk, not fixable without a headset

The one SDK path that drops a pinch is the pre-start check in `awaitForDragStart`: until the system
declares the drag, each event's `SpacePointerInfo.entityUUID` must resolve to a map entity. If the
runtime reports another entity, or none (-1), for any event between the pinch and the drag's BEGIN,
the turn is lost for that pinch. Whether the runtime keeps the pinched entity in those events or hit
tests each one cannot be seen in the SDK (it comes from `SpaceEventUtils`, native) or the emulator
(no hand input). No change was made for it: the evidence is a code path, not an observed drop.
