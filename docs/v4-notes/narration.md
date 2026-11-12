# Narration: the histories, told aloud

PICO's review of V3 suggested audio narration. Every hike's History tab can now be listened to: a
play button in its bar speaks the event shown, in the language the app shows, and then carries on
through the timeline, the map moving from event to event as the voice goes.

| | |
| --- | --- |
| Stories narrated | all 15 timelines, 182 events |
| Clips | 364: one per event, in English and in Chinese |
| Script length | 35–52 words in English, 70–110 characters in Chinese |
| Voices | ElevenLabs multilingual v2: George (English), James Gao (Mandarin) |
| Clip length | English 12–21 s (15.6 s on average), Chinese 18–29 s (21.6 s); 1 h 53 min in all |
| Audio | mono Ogg Opus, 16 kbit/s, loudness-normalised; played by the platform `MediaPlayer` (no new library) |
| Size in the APK | 13.5 MB: 5.7 MB English, 7.8 MB Chinese |

What changed:

- **Scripts written for the ear.** Each event has its own script (`tools/narration_scripts.py`), told
  in our own words for listening rather than read from the card: it says when the event happened as a
  narrator would, spells out dates and units, and keeps to the card's facts, names and figures. The
  Chinese is written for a Mandarin voice, not translated line by line. Each script is checked against
  the catalogue by the event's title, so a script can't drift onto the wrong event.
- **Generated, then bundled.** `tools/narration.py` sends each script to ElevenLabs text-to-speech (the
  multilingual v2 model; George for English and James Gao, a native Mandarin narrator, for Chinese;
  the neighbouring scripts passed along so the intonation flows from one event to the next) and encodes the result as mono Opus at 16 kbit/s, with
  the leading silence cut and the loudness evened out. The clips ship in the APK
  (`assets/narration/<lang>/<story>/<event>.ogg`); nothing is streamed, so the app stays offline. A
  manifest of what each clip was made from means only changed scripts are sent again. The key is read
  from the environment and sent only in a request header.
- **A play button in the History bar.** The timeline and story bars have a play/pause button at the
  end of their title row (the existing player icons), shown only for an event that has a clip.
- **It follows what is shown.** Picking another event, by the scrubber or a pin on the map, speaks
  that event instead. When a clip ends, the timeline moves on to the next narrated event and, once the
  party has set off, speaks it; it stops after the last. Switching the app's language mid-clip starts
  the event again in the other language.
- **It stops when it should.** Narration stops when the viewer leaves the History tab or the hike,
  opens a place in 3D, or puts the app in the background. Only one clip ever plays: starting a clip
  ends the one before, and stopping fades out over a quarter of a second rather than cutting off
  mid-word. It holds audio focus while it speaks: a notification ducks it, a call stops it.
- **Through the view model.** The play state lives in the explore state (`StoryUiState.narrating`,
  `narrated`), decided by `NarrationUseCase` (which clip, and which event comes next) over a
  `NarrationRepository` of the bundled clips, with the player behind a small `NarrationPlayer`
  interface. Unit tests cover playing, following the event picked, auto-advance over events without
  a clip, the language switch, and every way it stops.

Checked in PICO Emulator 6.1 with placeholder clips (macOS voices; the event titles, and four full
scripts for timing), with a debug launch script (`narrate`, `narrate-lang`, `narrate-auto`; tag
`OlympNarration`): a clip starts on play; picking another event replaces it at once; pause stops it
mid-clip with the fade; a clip's end moves on through events 10, 11 and 12 and stops after the last;
switching to Chinese plays the Chinese clip; leaving for the trail tab, opening the place in 3D, and
going back to the mountains each stop it mid-clip. No crashes. The ElevenLabs clips then replaced the placeholders
file for file (same paths, same player), and the unit tests pass with them.

Checked again in the emulator with the voiced clips: the Matterhorn's event 3 in English played
through (16.1 s) and moved on by itself to event 4, which pause stopped at 11.5 s; in Chinese, event 6
played, picking event 7 replaced it at once, and leaving for the trail tab stopped it at 8.4 s. The
History bar shows the pause button while a clip plays. No crashes.
