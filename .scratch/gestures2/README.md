# Gesture pass: emulator evidence

Mouse input comes from a small CGEvent tool (scratchpad `mouse.swift`): `mouse drag x0 y0 x1 y1 steps stepMs`,
`mouse click x y`. The runtime turns it into gaze-pinch input (logcat `teatracker_event_action ...
"interaction_event":"drag"|"tap"`). The emulator window's content starts at screen point (0, 67) and is 957 pt
wide for a 2160 px capture. The scroll wheel moves the emulator camera; it does not pinch.

## Observed on 14 Nov, 19:10–19:33 (branch build; temporary GESTDBG logging, since removed)

- **Drag on the terrain turns the map** (story view, Matterhorn): one mouse drag across the terrain turned it
  clearly: the peak and route moved.
- **Drag starting on pin B turns the map**: logcat `start hit=Own`, then `move sideways=76.0 turn=76.0`,
  `move sideways=221.5 turn=221.5`, `end rate=-1394` (clamped to a 540°/s glide). The pin's panel counts as
  the map. The emulator sends very coarse moves (30 mouse steps arrive as 2 events), so turns and flicks look
  much larger than a headset's 60–90 Hz stream would make them.
- **Taps reach the app**: a click on the weather button opened the weather tab, so the click mapping is right.
- **A click on pin A lands on the map's hit box, not on the pin**: logcat `map tap allowed=true` and no
  `pin click`. **`main` (the 12 Nov V4 build) does the same**: the pin does not open. Cause: since "Zoom
  inside the diorama" the hit box is at least 0.33 m tall (ZOOMED_HIT_HEIGHT_M), so every pin sits inside it
  and the emulator's ray reaches the box's face first. This predates this branch; it is a follow-up.
- A click whose cursor jumps from far away is sometimes classified by the runtime as a "drag" with a big
  positional jump, which turns the map. Not reproduced with the cursor already in place.

The screenshots of these runs were deleted by mistake (a bad cleanup command) before they were committed.
The emulator then powered itself off three times (21:08–21:17, guest-initiated close), and the emulator was
then taken out of use, so they were not retaken.

## Still needs an emulator or headset check

- Pinch-to-zoom through the new tracker (the emulator cannot pinch).
- A pinch joining a turn with a second hand, and the turn picking up after it.
- How the 6 dp drag slop and 3% pinch slop feel with real hands (whether taps on pins stay taps).
- Whether the PICO runtime reports mixed targets within one gesture (the change makes it harmless either way).
- The carousel ring turning by drag on this build (its code path matches the map's but was not run).
- Pin taps: they do not open on the emulator on main or on this branch (the hit box encloses the pins);
  check on a headset whether they open there.
