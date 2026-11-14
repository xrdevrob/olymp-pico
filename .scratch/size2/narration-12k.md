# Narration at 12 kbit/s: left at 16 kbit/s

Source masters (ElevenLabs MP3) are not kept (narration.py encodes from a temp file), so this compares
the shipped 16 kbit/s clips with the same clips re-encoded at 12 kbit/s (same ffmpeg/libopus settings
as tools/narration.py: mono 48 kHz, VBR, application voip). Energy per band relative to the total:

| clip | bitrate | bytes | loudness | 0-4 kHz | 4-8 kHz | 8-10 kHz | 10-12 kHz | 12-20 kHz |
| --- | --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| en/asahidake-history/01 | 16k | 29,695 | -18.7 dBFS | 0.0 | -22.3 | -29.4 | -29.3 | -31.5 |
| en/asahidake-history/01 | 12k | 21,272 | -19.0 dBFS | 0.0 | -22.4 | -43.5 | -75.7 | -86.8 |
| zh/asahidake-history/01 | 16k | 42,932 | -19.6 dBFS | -0.1 | -16.5 | -27.8 | -34.7 | -38.1 |
| zh/asahidake-history/01 | 12k | 30,330 | -19.9 dBFS | -0.1 | -16.6 | -38.1 | -69.8 | -85.8 |

12 kbit/s would save ~28% (~3.8 MB of 13.5 MB).

At 12 kbit/s libopus switches speech to wideband: nothing above ~8 kHz survives (-14 to -45 dB in the
8-12 kHz band, where the s, sh, f and the Mandarin x/q/c sounds live). That is an audible loss, so the
narration stays at 16 kbit/s.
