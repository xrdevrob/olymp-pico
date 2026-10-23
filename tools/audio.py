"""Ambient sounds for the hikes: field recordings from Wikimedia Commons, made into seamless loops.

Each sound is downloaded, cut to a stretch of [start, start + length) seconds, made loopable (the
last CROSSFADE seconds are mixed into the start, so the end runs straight into the beginning),
loudness-normalised to a common level, and written as mono Ogg Opus to the app's assets, with
its credit for the in-app credits (all sources allow reuse with attribution).

    uv run --project tools python tools/audio.py

Writes app/src/main/assets/audio/<name>.ogg (Opus in Ogg, 64 kbit/s) and assets-src/audio/credits.json.
Requires ffmpeg.
"""

from __future__ import annotations

import json
import re
import subprocess
import tempfile
import time
import urllib.error
import urllib.parse
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "app/src/main/assets/audio"
CREDITS = ROOT / "assets-src/audio/credits.json"
CACHE = ROOT / "assets-src/raw/audio"
API = "https://commons.wikimedia.org/w/api.php"
USER_AGENT = "OlympForPICO-asset-pipeline/0.1 (offline audio build)"
CROSSFADE = 3.0
LOUDNESS_LUFS = -20.0

# name -> Commons file, the stretch to use (seconds), and what it is.
SOUNDS = {
    "cowbells": {"title": "File:457569 florianreichelt peaceful-sound-of-a-herd-of-cows-in-the-swiss-alps.wav",
                 "start": 0, "length": 25, "what": "Cowbells, Swiss Alps"},
    "choughs": {"title": "File:Pyrrhocorax graculus - Alpine Chough XC482782.mp3",
                "start": 2, "length": 40, "what": "Alpine choughs"},
    "alpine-wind": {"title": "File:20221229 - Abisko Turiststation at night - Wind and snow.wav",
                    "start": 0, "length": 40, "what": "Mountain wind"},
    "pine-wind": {"title": "File:Wind in Swedish pine forest at 25 mps.ogg",
                  "start": 5, "length": 40, "what": "Wind in pines"},
    "temple-bell": {"title": "File:Bonsyou5599.ogg",
                    "start": 0, "length": 26, "what": "Temple bell"},
}


def fetch(req: urllib.request.Request) -> bytes:
    """GET with backoff: Commons answers 429 when asked too often."""
    for attempt in range(6):
        try:
            return urllib.request.urlopen(req).read()
        except urllib.error.HTTPError as e:
            if e.code != 429 or attempt == 5:
                raise
            time.sleep(10 * (attempt + 1))
    raise RuntimeError("unreachable")


def info(title: str, name: str) -> dict:
    cached = CACHE / f"{name}.json"
    if cached.exists():
        return json.loads(cached.read_text())
    q = urllib.parse.urlencode({"action": "query", "format": "json", "titles": title, "prop": "imageinfo",
                                "iiprop": "url|extmetadata", "iiextmetadatafilter": "LicenseShortName|Artist"})
    req = urllib.request.Request(f"{API}?{q}", headers={"User-Agent": USER_AGENT})
    page = next(iter(json.loads(fetch(req))["query"]["pages"].values()))
    ii = page["imageinfo"][0]
    meta = ii["extmetadata"]
    artist = re.sub(r"<[^>]+>", "", meta.get("Artist", {}).get("value", "")).strip()
    artist = re.sub(r"^\S{1,3}:", "", artist).strip()  # wiki-language prefixes such as "日:"
    out = {"url": ii["url"], "page": ii["descriptionurl"], "license": meta["LicenseShortName"]["value"], "author": artist}
    CACHE.mkdir(parents=True, exist_ok=True)
    cached.write_text(json.dumps(out, ensure_ascii=False))
    return out


def build(name: str, spec: dict) -> dict:
    meta = info(spec["title"], name)
    CACHE.mkdir(parents=True, exist_ok=True)
    raw = CACHE / (name + Path(urllib.parse.urlparse(meta["url"]).path).suffix)
    if not raw.exists():
        req = urllib.request.Request(meta["url"], headers={"User-Agent": USER_AGENT})
        raw.write_bytes(fetch(req))
    OUT.mkdir(parents=True, exist_ok=True)
    out = OUT / f"{name}.ogg"
    n, x = spec["length"], CROSSFADE
    with tempfile.TemporaryDirectory() as tmp:
        cut = Path(tmp) / "cut.wav"
        # Mono, 44.1 kHz, the stretch plus the crossfade tail.
        subprocess.run(["ffmpeg", "-loglevel", "error", "-y", "-ss", str(spec["start"]), "-t", str(n + x), "-i", str(raw),
                        "-ac", "1", "-ar", "44100", str(cut)], check=True)
        # Loop: body [x, n+x) with its start replaced by the tail faded into the head.
        graph = (f"[0]atrim=0:{x},asetpts=N/SR/TB,afade=t=in:d={x}[head];"
                 f"[0]atrim={n}:{n + x},asetpts=N/SR/TB,afade=t=out:d={x}[tail];"
                 f"[head][tail]amix=inputs=2:normalize=0[join];"
                 f"[0]atrim={x}:{n},asetpts=N/SR/TB[body];"
                 f"[join][body]concat=n=2:v=0:a=1,loudnorm=I={LOUDNESS_LUFS}:TP=-2[out]")
        subprocess.run(["ffmpeg", "-loglevel", "error", "-y", "-i", str(cut), "-filter_complex", graph, "-map", "[out]",
                        "-ar", "48000", "-c:a", "libopus", "-b:a", "64k", str(out)], check=True)
    print(f"{name}: {out.stat().st_size // 1024} KB  {meta['license']}, {meta['author']}")
    return {"title": spec["title"], "author": meta["author"], "license": meta["license"], "url": meta["page"], "what": spec["what"]}


def main() -> None:
    credits = {name: build(name, spec) for name, spec in SOUNDS.items()}
    CREDITS.parent.mkdir(parents=True, exist_ok=True)
    CREDITS.write_text(json.dumps(credits, indent=2, ensure_ascii=False) + "\n")


if __name__ == "__main__":
    main()
