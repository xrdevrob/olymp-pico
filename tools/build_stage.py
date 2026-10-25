"""Build the carousel stage meshes (a glass pedestal under each mountain and the hollow ring band)
and the hiker marker spheres (a glossy blue core, the halo it pulses with, and its soft shadow).

Canyon Crosser's floor reads from any viewing height because its pieces have thickness, so these
are thin lit solids rather than flat canvases. Both are 1 unit across; the app sizes them.

    uv run --project tools python tools/build_stage.py
"""

import json
import math
import struct
from pathlib import Path

import numpy as np

OUT = Path(__file__).resolve().parent.parent / "app/src/main/assets/models"
SEGMENTS = 96
# Keep in sync with MountainCarousel: band inner/outer radius and each piece's height/diameter.
RING_INNER_RATIO = 0.518
RING_HEIGHT = 0.006
PEDESTAL_HEIGHT = 0.035
GLASS_LINEAR = [1.0, 1.0, 1.0]
# Hiker: OlympColors.trailBlue (#2F7BFF) in linear RGB; spheres are 1 unit across.
HIKER_BLUE_LINEAR = [0.028, 0.198, 1.0]
# Summited pedestal: warm gold (sRGB ~#F2C46B) in linear RGB.
SUMMIT_GOLD_LINEAR = [0.888, 0.552, 0.147]
SPHERE_RINGS, SPHERE_SEGMENTS = 16, 32


def annulus(r_in: float, r_out: float, height: float) -> tuple[np.ndarray, np.ndarray, np.ndarray]:
    """A flat ring (r_in = 0 gives a disc) with top, bottom and walls; y up, base at y = 0."""
    pos, nrm, idx = [], [], []

    def quad_strip(ring_a, ring_b, normals):
        base = len(pos)
        for i in range(SEGMENTS + 1):
            pos.extend([ring_a[i], ring_b[i]])
            nrm.extend([normals[i], normals[i]])
        for i in range(SEGMENTS):
            a, b, c, d = base + 2 * i, base + 2 * i + 1, base + 2 * i + 2, base + 2 * i + 3
            idx.extend([a, c, b, b, c, d])

    ang = [2 * math.pi * i / SEGMENTS for i in range(SEGMENTS + 1)]
    circ = lambda r, y: [(r * math.sin(t), y, r * math.cos(t)) for t in ang]
    out_n = [(math.sin(t), 0.0, math.cos(t)) for t in ang]
    in_n = [(-x, 0.0, -z) for x, _, z in out_n]
    up = [(0.0, 1.0, 0.0)] * (SEGMENTS + 1)
    down = [(0.0, -1.0, 0.0)] * (SEGMENTS + 1)
    quad_strip(circ(r_out, height), circ(max(r_in, 1e-4), height), up)  # top
    quad_strip(circ(max(r_in, 1e-4), 0.0), circ(r_out, 0.0), down)  # bottom
    quad_strip(circ(r_out, 0.0), circ(r_out, height), out_n)  # outer wall
    if r_in > 0:
        quad_strip(circ(r_in, height), circ(r_in, 0.0), in_n)  # inner wall
    p = np.array(pos, np.float32)
    n = np.array(nrm, np.float32)
    i = np.array(idx, np.uint32)
    # Wind every triangle so its face normal agrees with the vertex normals (outward).
    tri = i.reshape(-1, 3)
    face = np.cross(p[tri[:, 1]] - p[tri[:, 0]], p[tri[:, 2]] - p[tri[:, 0]])
    flip = (face * n[tri[:, 0]]).sum(1) < 0
    tri[flip] = tri[flip][:, [0, 2, 1]]
    return p, n, tri.reshape(-1)


def sphere(radius: float = 0.5) -> tuple[np.ndarray, np.ndarray, np.ndarray]:
    """UV sphere centred on the origin."""
    th = np.linspace(0, math.pi, SPHERE_RINGS + 1)
    ph = np.linspace(0, 2 * math.pi, SPHERE_SEGMENTS + 1)
    t, f = np.meshgrid(th, ph, indexing="ij")
    n = np.stack([np.sin(t) * np.cos(f), np.cos(t), np.sin(t) * np.sin(f)], -1).reshape(-1, 3)
    cols = SPHERE_SEGMENTS + 1
    r, c = np.meshgrid(np.arange(SPHERE_RINGS), np.arange(SPHERE_SEGMENTS), indexing="ij")
    a = (r * cols + c).ravel()
    b, d = a + cols, a + 1
    e = b + 1
    tri = np.concatenate([np.stack([a, d, b], 1), np.stack([d, e, b], 1)])
    p = (n * radius).astype(np.float32)
    # Outward winding (counter-clockwise seen from outside).
    face = np.cross(p[tri[:, 1]] - p[tri[:, 0]], p[tri[:, 2]] - p[tri[:, 0]])
    flip = (face * p[tri[:, 0]]).sum(1) < 0
    tri[flip] = tri[flip][:, [0, 2, 1]]
    return p, n.astype(np.float32), tri.astype(np.uint32).reshape(-1)


def write_glb(path: Path, name: str, mesh, alpha: float, roughness: float,
              color: list[float] = GLASS_LINEAR, emissive: list[float] | None = None, blend: bool = True) -> None:
    p, n, i = mesh
    blobs = [p.tobytes(), n.tobytes(), i.tobytes()]
    offsets, buf = [], b""
    for b in blobs:
        offsets.append(len(buf))
        buf += b + b"\0" * (-len(b) % 4)
    gltf = {
        "asset": {"version": "2.0", "generator": "olymp build_stage.py"},
        "scene": 0, "scenes": [{"nodes": [0]}], "nodes": [{"mesh": 0, "name": name}],
        "meshes": [{"name": name, "primitives": [{"attributes": {"POSITION": 0, "NORMAL": 1}, "indices": 2, "material": 0}]}],
        "materials": [{"name": f"{name}-material", "alphaMode": "BLEND" if blend else "OPAQUE", "pbrMetallicRoughness": {
            "baseColorFactor": color + [alpha], "metallicFactor": 0.0, "roughnessFactor": roughness},
            **({"emissiveFactor": emissive} if emissive else {})}],
        "buffers": [{"byteLength": len(buf)}],
        "bufferViews": [
            {"buffer": 0, "byteOffset": offsets[0], "byteLength": len(blobs[0]), "target": 34962},
            {"buffer": 0, "byteOffset": offsets[1], "byteLength": len(blobs[1]), "target": 34962},
            {"buffer": 0, "byteOffset": offsets[2], "byteLength": len(blobs[2]), "target": 34963},
        ],
        "accessors": [
            {"bufferView": 0, "componentType": 5126, "count": len(p), "type": "VEC3",
             "min": p.min(0).tolist(), "max": p.max(0).tolist()},
            {"bufferView": 1, "componentType": 5126, "count": len(n), "type": "VEC3"},
            {"bufferView": 2, "componentType": 5125, "count": len(i), "type": "SCALAR"},
        ],
    }
    js = json.dumps(gltf, separators=(",", ":")).encode()
    js += b" " * (-len(js) % 4)
    glb = struct.pack("<III", 0x46546C67, 2, 12 + 8 + len(js) + 8 + len(buf))
    glb += struct.pack("<II", len(js), 0x4E4F534A) + js + struct.pack("<II", len(buf), 0x004E4942) + buf
    path.write_bytes(glb)
    print(f"{path.name}: {len(glb) / 1024:.0f} KB")


def main() -> None:
    write_glb(OUT / "stage-pedestal.glb", "pedestal", annulus(0.0, 0.5, PEDESTAL_HEIGHT), alpha=0.55, roughness=0.3)
    # Summit passport: the pedestal of a mountain whose hike was walked to the finish, in warm gold.
    write_glb(OUT / "stage-pedestal-summited.glb", "pedestal-summited", annulus(0.0, 0.5, PEDESTAL_HEIGHT), alpha=0.8,
              roughness=0.25, color=SUMMIT_GOLD_LINEAR, emissive=[c * 0.18 for c in SUMMIT_GOLD_LINEAR])
    write_glb(OUT / "stage-ring.glb", "ring", annulus(0.5 * RING_INNER_RATIO, 0.5, RING_HEIGHT), alpha=0.42, roughness=0.5)
    blue = HIKER_BLUE_LINEAR
    write_glb(OUT / "hiker-core.glb", "hiker-core", sphere(), alpha=1.0, roughness=0.22, color=blue,
              emissive=[c * 0.25 for c in blue], blend=False)
    write_glb(OUT / "hiker-halo.glb", "hiker-halo", sphere(), alpha=0.6, roughness=0.6, color=blue,
              emissive=[c * 0.5 for c in blue])
    write_glb(OUT / "hiker-shadow.glb", "hiker-shadow", sphere(), alpha=0.32, roughness=1.0, color=[0.0, 0.0, 0.02])
    # Story mode: dots tracing the party's path (white) and the fall (red), lit so they read on snow and rock.
    white = [0.95, 0.93, 0.9]
    write_glb(OUT / "story-dot.glb", "story-dot", sphere(), alpha=1.0, roughness=0.5, color=white,
              emissive=[c * 0.35 for c in white], blend=False)
    red = [0.8, 0.07, 0.05]
    write_glb(OUT / "story-dot-loss.glb", "story-dot-loss", sphere(), alpha=1.0, roughness=0.5, color=red,
              emissive=[c * 0.35 for c in red], blend=False)
    # Timelines: climbing routes in amber, distinct from the white trail and the red fall on snow.
    amber = [0.95, 0.52, 0.12]
    write_glb(OUT / "story-dot-route.glb", "story-dot-route", sphere(), alpha=1.0, roughness=0.5, color=amber,
              emissive=[c * 0.45 for c in amber], blend=False)


if __name__ == "__main__":
    main()
