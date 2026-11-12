#!/usr/bin/env python3
"""Summarise .scratch/perf/raw/<label>-<scenario>.perf files (perf-log lines with uptime prefixes).

    python3 .scratch/perf/summarize.py before after
"""
import re
import sys
from pathlib import Path

RAW = Path(__file__).parent / "raw"


def load(label, scenario):
    f = RAW / f"{label}-{scenario}.perf"
    if not f.exists():
        return []
    out = []
    for line in f.read_text(errors="replace").splitlines():
        m = re.match(r"(\d+) (.*)", line)
        if m:
            out.append((int(m.group(1)), m.group(2)))
    return out


def mark(lines, pattern):
    for t, s in lines:
        if s.startswith("mark ") and re.search(pattern, s):
            m = re.search(r"\+(\d+)ms$", s)
            return int(m.group(1)) if m else None
    return None


def window(lines, start_pat, end_pat=None):
    """Lines between the first mark matching start_pat and the next matching end_pat."""
    on, out = False, []
    for t, s in lines:
        if not on and s.startswith("mark ") and re.search(start_pat, s):
            on = True
            continue
        if on and end_pat and s.startswith("mark ") and re.search(end_pat, s):
            break
        if on:
            out.append((t, s))
    return out


def main_stats(lines):
    late = [int(m.group(1)) for _, s in lines if (m := re.match(r"main late (\d+)%", s))]
    worst = [int(m.group(1)) for _, s in lines if (m := re.match(r"main late \d+% worst (\d+)ms", s))]
    stalls = [int(m.group(1)) for _, s in lines if (m := re.match(r"stall (\d+)ms", s))]
    return {
        "main busy % (mean of 2 s windows)": round(sum(late) / len(late), 1) if late else None,
        "main worst gap ms": max(worst) if worst else None,
        "stalls >= 50 ms": len(stalls),
        "stalls >= 200 ms": sum(1 for x in stalls if x >= 200),
    }


def loop_stats(lines, prefix):
    means, worsts, fps = [], [], []
    for _, s in lines:
        m = re.match(rf"{prefix}\S* fps=([\d.]+) tick mean ([\d.]+)ms worst ([\d.]+)ms", s)
        if m:
            fps.append(float(m.group(1)))
            means.append(float(m.group(2)))
            worsts.append(float(m.group(3)))
    if not means:
        return {}
    return {
        f"{prefix} steps/s": round(sum(fps) / len(fps), 1),
        f"{prefix} tick mean ms": round(sum(means) / len(means), 2),
        f"{prefix} tick worst ms": max(worsts),
    }


def recompositions(lines, name):
    n = 0
    for _, s in lines:
        m = re.search(rf"recomposed:.*\b{name}=(\d+)", s)
        if m:
            n += int(m.group(1))
    return n


def summarize(label):
    rows = {}
    c = load(label, "carousel")
    if c:
        rows["carousel"] = {
            "catalogue loaded (ms after process start)": mark(c, r"catalogue"),
            "first carousel frame shown (ms after start)": mark(c, r"carousel matterhorn first frame shown"),
            "carousel ready (ms after start)": mark(c, r"carousel matterhorn ready"),
            **main_stats(c),
            **loop_stats(c, "carousel"),
            "screen recompositions": recompositions(c, "screen"),
            "stage stalls (stall right after 'stage')": [int(m.group(1)) for _, s in c if (m := re.match(r"stall (\d+)ms after 'stage", s))],
            "country switch (SelectCountry to shown, ms)": (lambda a, b: b - a if a and b else None)(mark(c, r"SelectCountry\(country=China"), mark(c, r"country China shown")),
            "country switch stalls": main_stats(window(c, r"SelectCountry\(country=China", r"SelectCountry\(country=Japan")),
        }
    s = load(label, "stress")
    if s:
        explore = mark(s, r"script ExploreFront")
        rise = mark(s, r"rise start")
        rows["stress"] = {
            "explore to rise start (ms)": rise - explore if explore and rise else None,
            "explore to landscape ready (ms)": (lambda r: r - explore if r and explore else None)(mark(s, r"landscape \S+ ready")),
            **{f"whole run: {k}": v for k, v in main_stats(s).items()},
            **{f"turn+zoom: {k}": v for k, v in {**main_stats(window(s, r"RotateMap\(deltaDeg=90", r"ResetMapZoom")), **loop_stats(window(s, r"RotateMap\(deltaDeg=90", r"ResetMapZoom"), "map")}.items()},
            **{f"rain: {k}": v for k, v in {**main_stats(window(s, r"SelectWeather\(kind=Rain")), **loop_stats(window(s, r"SelectWeather\(kind=Rain"), "map")}.items()},
            "prepared meshes": [x for _, x in s if x.startswith("prepared")],
        }
    st = load(label, "story")
    if st:
        w = window(st, r"StoryGoTo\(chapter=3")
        rows["story"] = {
            **main_stats(w),
            **loop_stats(w, "map"),
            "screen recompositions during chapters": recompositions(w, "screen"),
            "map recompositions during chapters": recompositions(w, "map"),
        }
    p = load(label, "place")
    if p:
        rows["place"] = {
            "open place stage (ms)": (lambda a, b: b - a if a and b else None)(mark(p, r"open place stage"), mark(p, r"place scene loaded")),
            "place scene load": [x for _, x in p if "place scene loaded" in x and x.startswith("mark")],
            **main_stats(window(p, r"open place stage", r"HidePlace")),
        }
    return rows


if __name__ == "__main__":
    for label in sys.argv[1:]:
        print(f"## {label}")
        for scenario, row in summarize(label).items():
            print(f"### {scenario}")
            for k, v in row.items():
                print(f"- {k}: {v}")
        print()
