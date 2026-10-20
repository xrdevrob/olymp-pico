"""World Labs Marble: generate a place world from a photo (or panorama) and download its splats.

Needs an API key from https://platform.worldlabs.ai/api-keys in the environment (never in files):
    export WLT_API_KEY=...

    uv run --project tools/splats python tools/splats/marble.py generate <hike> <image> [--pano] [--model marble-1.1|marble-1.1-plus] [--prompt "..."]
    uv run --project tools/splats python tools/splats/marble.py fetch <hike> [<world_id>]

`generate` uploads the image, starts the world, polls until done (about 5 minutes) and then
fetches. `fetch` downloads the 500k and full-resolution SPZ, the panorama and the world JSON
into assets-src/raw/worlds/<hike>/marble/. Convert with place_world.py --source marble.
"""

from __future__ import annotations

import argparse
import json
import mimetypes
import os
import sys
import time
import urllib.error
import urllib.request
from pathlib import Path

API = "https://api.worldlabs.ai/marble/v1"
ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "assets-src/raw/worlds"
POLL_S = 15


def key() -> str:
    k = os.environ.get("WLT_API_KEY")
    if not k:
        sys.exit("Set WLT_API_KEY (https://platform.worldlabs.ai/api-keys).")
    return k


def call(method: str, path: str, body: dict | None = None) -> dict:
    data = json.dumps(body).encode() if body is not None else None
    req = urllib.request.Request(API + path, data=data, method=method,
                                 headers={"WLT-Api-Key": key(), "Content-Type": "application/json"})
    try:
        with urllib.request.urlopen(req, timeout=120) as r:
            return json.load(r)
    except urllib.error.HTTPError as e:
        sys.exit(f"{method} {path}: HTTP {e.code} {e.read().decode(errors='replace')[:500]}")


def upload(image: Path) -> str:
    ext = image.suffix.lstrip(".").lower()
    prep = call("POST", "/media-assets:prepare_upload", {"file_name": image.name, "kind": "image", "extension": ext})
    info = prep["upload_info"]
    headers = dict(info.get("required_headers") or {})
    headers.setdefault("Content-Type", mimetypes.guess_type(image.name)[0] or "application/octet-stream")
    req = urllib.request.Request(info["upload_url"], data=image.read_bytes(), method=info.get("upload_method", "PUT"), headers=headers)
    with urllib.request.urlopen(req, timeout=300):
        pass
    return prep["media_asset"]["id"]


def download(url: str, dest: Path) -> None:
    dest.parent.mkdir(parents=True, exist_ok=True)
    with urllib.request.urlopen(urllib.request.Request(url), timeout=600) as r:
        dest.write_bytes(r.read())
    print(f"  {dest.relative_to(ROOT)} ({dest.stat().st_size / 1e6:.1f} MB)")


def fetch(hike: str, world_id: str | None) -> None:
    folder = OUT / hike / "marble"
    if world_id is None:
        world_id = json.loads((folder / "operation.json").read_text())["metadata"]["world_id"]
    world = call("GET", f"/worlds/{world_id}")
    world = world.get("world", world)
    folder.mkdir(parents=True, exist_ok=True)
    (folder / "world.json").write_text(json.dumps(world, indent=1))
    assets = world.get("assets") or {}
    for res, url in ((assets.get("splats") or {}).get("spz_urls") or {}).items():
        download(url, folder / f"splats-{res}.spz")
    pano = (assets.get("imagery") or {}).get("pano_url")
    if pano:
        download(pano, folder / ("pano" + (Path(pano.split("?")[0]).suffix or ".jpg")))
    print(f"world {world_id}: {world.get('world_marble_url')}")


def generate(args: argparse.Namespace) -> None:
    folder = OUT / args.hike / "marble"
    folder.mkdir(parents=True, exist_ok=True)
    asset_id = upload(args.image)
    prompt = {"type": "image", "image_prompt": {"source": "media_asset", "media_asset_id": asset_id}}
    if args.pano:
        prompt["is_pano"] = True
    if args.prompt:
        prompt["text_prompt"] = args.prompt
    op = call("POST", "/worlds:generate", {"display_name": f"olymp-{args.hike}", "model": args.model, "world_prompt": prompt})
    (folder / "operation.json").write_text(json.dumps(op, indent=1))
    op_id = op.get("operation_id") or op.get("id") or op.get("name")
    print(f"operation {op_id}; polling every {POLL_S}s")
    while not op.get("done"):
        time.sleep(POLL_S)
        op = call("GET", f"/operations/{op_id}")
        print("  ", ((op.get("metadata") or {}).get("progress") or {}).get("status"))
    (folder / "operation.json").write_text(json.dumps(op, indent=1))
    if op.get("error"):
        sys.exit(f"failed: {op['error']}")
    fetch(args.hike, (op.get("metadata") or {}).get("world_id") or (op.get("response") or {}).get("world_id"))


def main() -> None:
    ap = argparse.ArgumentParser()
    sub = ap.add_subparsers(dest="cmd", required=True)
    g = sub.add_parser("generate")
    g.add_argument("hike")
    g.add_argument("image", type=Path)
    g.add_argument("--pano", action="store_true", help="the image is a 2:1 equirectangular panorama")
    g.add_argument("--model", default="marble-1.1")
    g.add_argument("--prompt", default=None)
    f = sub.add_parser("fetch")
    f.add_argument("hike")
    f.add_argument("world_id", nargs="?")
    args = ap.parse_args()
    if args.cmd == "generate":
        generate(args)
    else:
        fetch(args.hike, args.world_id)


if __name__ == "__main__":
    main()
