"""Interface sound effects, synthesised here (no recordings, so nothing to credit).

Short, quiet sounds for what happens in the volume: the carousel stepping, the terrain rising out of
the plate and sinking back, a pin or card opening, a story turning a page, arriving at a summit,
the passport stamp, and a place scene opening around the viewer. They sit under the soundscapes:
peaks around -14 dBFS, soft attacks, no sharp highs.

    uv run --project tools python tools/ui_sounds.py

Writes app/src/main/assets/audio/ui-<name>.ogg (mono Ogg Opus, 48 kHz, 64 kbit/s). Requires ffmpeg.
"""

from __future__ import annotations

import subprocess
import tempfile
import wave
from pathlib import Path

import numpy as np
from scipy.signal import butter, sosfilt, sosfilt_zi

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "app/src/main/assets/audio"
RATE = 48_000
PEAK_DBFS = -14.0
RNG = np.random.default_rng(7)  # fixed seed: rebuilding gives the same files


def t(seconds: float) -> np.ndarray:
    return np.arange(int(seconds * RATE)) / RATE


def decay(seconds: float, tau: float, attack: float = 0.004) -> np.ndarray:
    x = t(seconds)
    return np.minimum(x / attack, 1.0) * np.exp(-x / tau)


def partials(seconds: float, f0: float, ratios: list[tuple[float, float, float]], attack: float = 0.004) -> np.ndarray:
    """Sum of (frequency ratio, amplitude, decay time) sine partials over f0."""
    x = t(seconds)
    return sum(a * np.sin(2 * np.pi * f0 * r * x) * decay(seconds, tau, attack) for r, a, tau in ratios)


def swept_noise(seconds: float, lo: float, hi: float, shape: np.ndarray, band: bool = False) -> np.ndarray:
    """Noise through a filter whose cutoff follows lo..hi along `shape` (0..1), in 10 ms blocks."""
    n = int(seconds * RATE)
    noise = RNG.standard_normal(n)
    block = RATE // 100
    out = np.zeros(n)
    zi = None
    for i in range(0, n, block):
        k = shape[min(i, len(shape) - 1)]
        fc = lo * (hi / lo) ** k
        sos = butter(2, [fc * 0.6, fc * 1.6] if band else fc, btype="bandpass" if band else "lowpass", fs=RATE, output="sos")
        if zi is None:
            zi = sosfilt_zi(sos) * 0
        out[i:i + block], zi = sosfilt(sos, noise[i:i + block], zi=zi)
    return out


def envelope(seconds: float, rise: float, fall: float) -> np.ndarray:
    """Smooth swell: raised-cosine in over `rise`, out over `fall` (fractions of the length)."""
    x = t(seconds) / seconds
    up = np.where(x < rise, 0.5 - 0.5 * np.cos(np.pi * np.clip(x / rise, 0, 1)), 1.0)
    down = np.where(x > 1 - fall, 0.5 + 0.5 * np.cos(np.pi * np.clip((x - 1 + fall) / fall, 0, 1)), 1.0)
    return up * down


def tick() -> np.ndarray:
    """The carousel settling on the next mountain: a small wooden knock."""
    body = partials(0.14, 760, [(1.0, 1.0, 0.035), (2.76, 0.35, 0.018), (5.4, 0.12, 0.008)], attack=0.0015)
    click = swept_noise(0.14, 2500, 2500, np.zeros(1), band=True) * decay(0.14, 0.004, 0.0005) * 0.3
    return body + click


def page() -> np.ndarray:
    """A story moving to its next event: a softer, lower knock."""
    return partials(0.16, 520, [(1.0, 1.0, 0.045), (2.76, 0.25, 0.02)], attack=0.003)


def pop() -> np.ndarray:
    """A pin's card or a sheet opening: a soft pluck that lifts a little."""
    x = t(0.2)
    glide = 620 * (1 + 0.12 * (1 - np.exp(-x / 0.03)))
    phase = 2 * np.pi * np.cumsum(glide) / RATE
    return (np.sin(phase) + 0.3 * np.sin(2 * phase)) * decay(0.2, 0.05, 0.003)


def rise() -> np.ndarray:
    """The terrain rising out of the plate: a low rumble and an opening, airy swell."""
    secs = 1.8
    x = t(secs) / secs
    air = swept_noise(secs, 180, 1800, x ** 0.8) * envelope(secs, 0.45, 0.4)
    f = 62 + 40 * x
    rumble = np.sin(2 * np.pi * np.cumsum(f) / RATE) * envelope(secs, 0.3, 0.5) * 0.6
    return air + rumble


def sink() -> np.ndarray:
    """The terrain sinking back: the rise, closing instead of opening."""
    secs = 1.4
    x = t(secs) / secs
    air = swept_noise(secs, 160, 1400, (1 - x) ** 1.2) * envelope(secs, 0.2, 0.55)
    f = 96 - 36 * x
    rumble = np.sin(2 * np.pi * np.cumsum(f) / RATE) * envelope(secs, 0.15, 0.6) * 0.6
    return air + rumble


def bell(f0: float, seconds: float) -> np.ndarray:
    # Tubular-bell-like partials, the higher ones dying faster.
    return partials(seconds, f0, [(1.0, 1.0, 0.9), (2.0, 0.35, 0.5), (3.0, 0.18, 0.3), (4.2, 0.08, 0.15)], attack=0.006)


def arrive() -> np.ndarray:
    """Reaching the finish: three bell notes rising (G5, B5, D6)."""
    secs = 2.2
    out = np.zeros(int(secs * RATE))
    for i, f in enumerate((784.0, 987.8, 1174.7)):
        start = int(i * 0.11 * RATE)
        b = bell(f, secs - i * 0.11) * (1.0 - 0.12 * i)
        out[start:start + len(b)] += b
    return out


def stamp() -> np.ndarray:
    """The passport stamp: a soft thud, then one bright note."""
    secs = 1.2
    out = np.zeros(int(secs * RATE))
    thud = partials(0.18, 120, [(1.0, 1.0, 0.05), (1.5, 0.4, 0.03)], attack=0.002)
    thud += swept_noise(0.18, 900, 900, np.zeros(1)) * decay(0.18, 0.012, 0.001) * 0.5
    out[:len(thud)] += thud
    ding = bell(1568.0, secs - 0.12) * 0.45
    s = int(0.12 * RATE)
    out[s:s + len(ding)] += ding
    return out


def whoosh() -> np.ndarray:
    """A place scene opening around the viewer: wind gathering and settling."""
    secs = 2.0
    x = t(secs) / secs
    shape = np.sin(np.pi * np.clip(x / 0.8, 0, 1)) ** 2
    return swept_noise(secs, 300, 2400, shape, band=True) * envelope(secs, 0.4, 0.45)


SOUNDS = {"tick": tick, "page": page, "pop": pop, "rise": rise, "sink": sink, "arrive": arrive, "stamp": stamp, "whoosh": whoosh}


def write(name: str, signal: np.ndarray) -> Path:
    signal = signal / max(np.abs(signal).max(), 1e-9) * 10 ** (PEAK_DBFS / 20)
    fade = min(len(signal), int(0.005 * RATE))
    signal[-fade:] *= np.linspace(1, 0, fade)  # no click at the end
    pcm = (signal * 32767).astype("<i2")
    out = OUT / f"ui-{name}.ogg"
    with tempfile.TemporaryDirectory() as tmp:
        wav = Path(tmp) / f"{name}.wav"
        with wave.open(str(wav), "wb") as w:
            w.setnchannels(1)
            w.setsampwidth(2)
            w.setframerate(RATE)
            w.writeframes(pcm.tobytes())
        subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", str(wav), "-c:a", "libopus", "-b:a", "64k",
                        "-map_metadata", "-1", str(out)], check=True)
    return out


def main() -> None:
    OUT.mkdir(parents=True, exist_ok=True)
    for name, make in SOUNDS.items():
        out = write(name, make())
        print(f"{out.relative_to(ROOT)}: {out.stat().st_size / 1024:.1f} KB")


if __name__ == "__main__":
    main()
