"""Voice narration for the hike histories: one clip per timeline event, in English and Chinese.

Scripts live in narration_scripts.py (one entry per catalogue chapter, matched by its English title).
Clips are written as mono Ogg Opus to app/src/main/assets/narration/<lang>/<story id>/<NN>.ogg, where
NN is the chapter index; the app plays the clip for the chapter shown, in the language the app shows.

    uv run python narration.py --list-voices               # ElevenLabs voices to pick from
    uv run python narration.py --voice-en <id> --voice-zh <id>
    uv run python narration.py --placeholder               # short local clips (macOS `say`), no key
    uv run python narration.py --only fuji-history --lang zh --force

ElevenLabs runs read the key from ELEVENLABS_API_KEY (never from a file) and send it only in the
`xi-api-key` header. Voices may also come from ELEVENLABS_VOICE_EN / ELEVENLABS_VOICE_ZH.

narration_manifest.json records what each clip was made from (script, voice, model, bitrate); a clip
whose inputs have not changed is skipped, and placeholder clips are always replaced by a real run.
"""

from __future__ import annotations

import argparse
import hashlib
import json
import os
import subprocess
import sys
import tempfile
import time
import urllib.error
import urllib.request
from pathlib import Path

from narration_scripts import SCRIPTS

ROOT = Path(__file__).resolve().parent.parent
CATALOGUE = ROOT / "app/src/main/assets/catalogue.json"
OUT = ROOT / "app/src/main/assets/narration"
MANIFEST = Path(__file__).resolve().parent / "narration_manifest.json"

LANGS = ("en", "zh")
API = "https://api.elevenlabs.io/v1"
# Multilingual v2 reads Mandarin well and keeps one voice's character across languages.
DEFAULT_MODEL = "eleven_multilingual_v2"
# Calm, steady documentary read: a little more stable than the default, no exaggerated style.
VOICE_SETTINGS = {"stability": 0.55, "similarity_boost": 0.75, "style": 0.15, "use_speaker_boost": True}
# Speech at 16 kbit/s mono Opus stays clear on headset speakers: 2 KB per second, ~12 MB for all clips.
DEFAULT_BITRATE = "16k"
# Placeholder voices built into macOS.
SAY_VOICES = {"en": "Daniel", "zh": "Flo (Chinese (China mainland))"}


def catalogue_stories() -> dict[str, list[dict]]:
    """Story id -> chapter titles ({"en", "zh"}), in order, for every hike with a story."""
    data = json.loads(CATALOGUE.read_text())
    stories = {}
    for country in data["countries"]:
        for mountain in country["mountains"]:
            story = (mountain.get("hike") or {}).get("story")
            if story:
                stories[story["id"]] = [{"en": c["titleEn"], "zh": c["titleZh"]} for c in story["chapters"]]
    return stories


def check_scripts(stories: dict[str, list[dict]]) -> list[str]:
    """Problems between the scripts and the catalogue (missing stories, counts, titles, empty texts)."""
    problems = []
    for sid, titles in stories.items():
        script = SCRIPTS.get(sid)
        if script is None:
            problems.append(f"{sid}: no script")
            continue
        if len(script) != len(titles):
            problems.append(f"{sid}: {len(script)} scripts for {len(titles)} chapters")
        for i, (entry, title) in enumerate(zip(script, titles)):
            if entry["title"] != title["en"]:
                problems.append(f"{sid}[{i}]: script for {entry['title']!r}, chapter is {title['en']!r}")
            for lang in LANGS:
                if not entry.get(lang, "").strip():
                    problems.append(f"{sid}[{i}]: no {lang} text")
    for sid in SCRIPTS.keys() - stories.keys():
        problems.append(f"{sid}: script for a story not in the catalogue")
    return problems


def clip_path(lang: str, sid: str, index: int) -> Path:
    return OUT / lang / sid / f"{index:02d}.ogg"


def fingerprint(**inputs) -> str:
    return hashlib.sha256(json.dumps(inputs, sort_keys=True, ensure_ascii=False).encode()).hexdigest()[:16]


def encode(source: Path, target: Path, bitrate: str) -> None:
    """Any audio -> mono Ogg Opus, loudness-normalised so clips play at one level, leading silence cut."""
    target.parent.mkdir(parents=True, exist_ok=True)
    subprocess.run(
        [
            "ffmpeg", "-hide_banner", "-loglevel", "error", "-y", "-i", str(source),
            "-af", "silenceremove=start_periods=1:start_threshold=-50dB,loudnorm=I=-18:TP=-2:LRA=11",
            "-ac", "1", "-ar", "48000", "-c:a", "libopus", "-b:a", bitrate, "-vbr", "on",
            "-application", "voip", "-map_metadata", "-1", str(target),
        ],
        check=True,
    )


def speak_placeholder(text: str, lang: str, wav: Path) -> None:
    subprocess.run(["say", "-v", SAY_VOICES[lang], "-o", str(wav), "--data-format=LEI16@22050", text], check=True)


def elevenlabs_request(path: str, key: str, body: dict | None = None) -> bytes:
    """A call to the ElevenLabs API; the key goes in a header only, and never into an error message."""
    request = urllib.request.Request(
        f"{API}{path}",
        data=json.dumps(body).encode() if body is not None else None,
        headers={"xi-api-key": key, "Content-Type": "application/json", "Accept": "*/*"},
        method="POST" if body is not None else "GET",
    )
    for attempt in range(4):
        try:
            with urllib.request.urlopen(request, timeout=120) as response:
                return response.read()
        except urllib.error.HTTPError as e:
            detail = e.read().decode(errors="replace")[:300]
            if e.code in (429, 500, 502, 503) and attempt < 3:
                time.sleep(2 ** attempt * 3)
                continue
            raise SystemExit(f"ElevenLabs {path.split('?')[0]}: HTTP {e.code} {detail}") from None
    raise AssertionError


def speak_elevenlabs(text: str, voice: str, model: str, key: str, mp3: Path, previous: str | None, following: str | None) -> None:
    body = {"text": text, "model_id": model, "voice_settings": VOICE_SETTINGS}
    # Neighbouring clips keep the intonation flowing from one event to the next.
    if previous:
        body["previous_text"] = previous
    if following:
        body["next_text"] = following
    mp3.write_bytes(elevenlabs_request(f"/text-to-speech/{voice}?output_format=mp3_44100_128", key, body))


def list_voices(key: str) -> None:
    voices = json.loads(elevenlabs_request("/voices", key))["voices"]
    for v in sorted(voices, key=lambda v: v["name"]):
        labels = ", ".join(f"{k}: {val}" for k, val in (v.get("labels") or {}).items())
        print(f"{v['voice_id']}  {v['name']:<24} {labels}")


def remove_stale(stories: dict[str, list[dict]], manifest: dict) -> None:
    """Clips (and manifest entries) for chapters that no longer exist."""
    wanted = {str(clip_path(lang, sid, i).relative_to(OUT)) for sid, t in stories.items() for i in range(len(t)) for lang in LANGS}
    for path in OUT.rglob("*.ogg") if OUT.exists() else []:
        rel = str(path.relative_to(OUT))
        if rel not in wanted:
            print(f"remove {rel}")
            path.unlink()
            manifest.pop(rel, None)
    for d in sorted(OUT.rglob("*"), reverse=True) if OUT.exists() else []:
        if d.is_dir() and not any(d.iterdir()):
            d.rmdir()


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--placeholder", action="store_true", help="short local clips with macOS say (the event title), no API key")
    parser.add_argument("--placeholder-full", action="store_true", help="local clips of the whole script (for testing lengths; don't commit)")
    parser.add_argument("--voice-en", default=os.environ.get("ELEVENLABS_VOICE_EN"))
    parser.add_argument("--voice-zh", default=os.environ.get("ELEVENLABS_VOICE_ZH"))
    parser.add_argument("--model", default=DEFAULT_MODEL)
    parser.add_argument("--bitrate", default=DEFAULT_BITRATE)
    parser.add_argument("--only", action="append", help="story id (repeatable)")
    parser.add_argument("--lang", choices=LANGS, action="append")
    parser.add_argument("--force", action="store_true", help="regenerate even if unchanged")
    parser.add_argument("--dry-run", action="store_true", help="list what would be generated")
    parser.add_argument("--list-voices", action="store_true")
    args = parser.parse_args()

    local = args.placeholder or args.placeholder_full
    key = os.environ.get("ELEVENLABS_API_KEY", "").strip()
    if args.list_voices:
        if not key:
            raise SystemExit("Set ELEVENLABS_API_KEY in the environment.")
        list_voices(key)
        return

    stories = catalogue_stories()
    problems = check_scripts(stories)
    if problems:
        raise SystemExit("Scripts don't match the catalogue:\n  " + "\n  ".join(problems))

    voices = {"en": args.voice_en, "zh": args.voice_zh}
    langs = args.lang or list(LANGS)
    if not local and not args.dry_run:
        if not key:
            raise SystemExit("Set ELEVENLABS_API_KEY in the environment (or use --placeholder).")
        missing = [lang for lang in langs if not voices[lang]]
        if missing:
            raise SystemExit(f"Pick a voice for {', '.join(missing)}: --voice-en/--voice-zh or ELEVENLABS_VOICE_EN/ZH (see --list-voices).")

    manifest = json.loads(MANIFEST.read_text()) if MANIFEST.exists() else {}
    if not args.only:
        remove_stale(stories, manifest)

    made = skipped = 0
    with tempfile.TemporaryDirectory() as tmp:
        for sid in stories:
            if args.only and sid not in args.only:
                continue
            script = SCRIPTS[sid]
            for lang in langs:
                for i, entry in enumerate(script):
                    text = entry[lang].strip()
                    if args.placeholder:
                        spoken = stories[sid][i][lang]
                        inputs = {"source": "say", "text": spoken, "voice": SAY_VOICES[lang], "bitrate": args.bitrate}
                    elif args.placeholder_full:
                        spoken = text
                        inputs = {"source": "say-full", "text": spoken, "voice": SAY_VOICES[lang], "bitrate": args.bitrate}
                    else:
                        spoken = text
                        inputs = {"source": "elevenlabs", "text": spoken, "voice": voices[lang], "model": args.model,
                                  "settings": VOICE_SETTINGS, "bitrate": args.bitrate}
                    target = clip_path(lang, sid, i)
                    rel = str(target.relative_to(OUT))
                    stamp = fingerprint(**inputs)
                    if not args.force and target.exists() and manifest.get(rel, {}).get("hash") == stamp:
                        skipped += 1
                        continue
                    if args.dry_run:
                        print(f"would make {rel}")
                        made += 1
                        continue
                    raw = Path(tmp) / f"{sid}-{lang}-{i}.{'wav' if local else 'mp3'}"
                    if local:
                        speak_placeholder(spoken, lang, raw)
                    else:
                        previous = script[i - 1][lang] if i > 0 else None
                        following = script[i + 1][lang] if i + 1 < len(script) else None
                        speak_elevenlabs(spoken, voices[lang], args.model, key, raw, previous, following)
                    encode(raw, target, args.bitrate)
                    manifest[rel] = {"hash": stamp, "source": inputs["source"], "bytes": target.stat().st_size}
                    made += 1
                    print(f"made {rel} ({target.stat().st_size / 1024:.1f} KB)")
                    # Saved as we go, so an interrupted run resumes where it stopped.
                    MANIFEST.write_text(json.dumps(dict(sorted(manifest.items())), indent=1, ensure_ascii=False) + "\n")

    MANIFEST.write_text(json.dumps(dict(sorted(manifest.items())), indent=1, ensure_ascii=False) + "\n")
    sizes = {lang: sum(p.stat().st_size for p in (OUT / lang).rglob("*.ogg")) for lang in LANGS if (OUT / lang).exists()}
    counts = {lang: len(list((OUT / lang).rglob("*.ogg"))) for lang in sizes}
    for lang, size in sizes.items():
        print(f"{lang}: {counts[lang]} clips, {size / 1024 / 1024:.2f} MB")
    print(f"made {made}, unchanged {skipped}; narration assets total {sum(sizes.values()) / 1024 / 1024:.2f} MB")


if __name__ == "__main__":
    sys.exit(main())
