"""Decode time of the old (q86) and new panorama JPEGs: .scratch/size2/pano_decode.py <old-glb-dir>"""
import io, json, struct, sys, time
from pathlib import Path
from PIL import Image
def jpeg_of(path):
    b = Path(path).read_bytes(); jl = struct.unpack("<I", b[12:16])[0]
    g = json.loads(b[20:20 + jl]); bv = g["bufferViews"][g["images"][0]["bufferView"]]; o = 20 + jl + 8 + bv.get("byteOffset", 0)
    return b[o:o + bv["byteLength"]]
print("8192x4096 JPEG decode on this Mac (PIL / libjpeg-turbo), median of 7")
for s in ["rigi-kulm-kaltbad-finish", "saentis-tierwis-finish", "pilatus-tomlishorn-start"]:
    row = []
    for tag, p in (("old q86", f"{sys.argv[1]}/{s}-pano.glb"), ("new", f"app/src/main/assets/models/{s}-pano.glb")):
        b = jpeg_of(p); ts = []
        for _ in range(7):
            t = time.perf_counter(); Image.open(io.BytesIO(b)).load(); ts.append(time.perf_counter() - t)
        info = Image.open(io.BytesIO(b)).info
        row.append(f"{tag} {sorted(ts)[3] * 1000:.0f} ms ({len(b) / 1e6:.2f} MB, {'progressive' if info.get('progressive') or info.get('progression') else 'baseline'})")
    print(s + ":", " | ".join(row))
