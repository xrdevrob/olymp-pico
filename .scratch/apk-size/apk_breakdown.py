"""APK size by category: python3 apk_breakdown.py <apk>. Sizes are bytes stored in the zip (what the download/install costs)."""
import sys, zipfile, collections, os, re
apk = sys.argv[1]
z = zipfile.ZipFile(apk)
cats = collections.OrderedDict()
def cat(n):
    if n.startswith("assets/models/"):
        b = n.split("/")[-1]
        if b.startswith("weather-"): return "assets: weather models (wind session)"
        if b.endswith("-heights.bin"): return "assets: terrain heights (.bin)"
        if b.endswith("-pano.glb"): return "assets: panorama place scenes (-pano.glb)"
        if b.endswith("-dome.glb"): return "assets: splat surround domes (-dome.glb)"
        if re.search(r"-(landscape|puck)-terrain\.glb$", b): return "assets: terrain-style maps (landscape/puck-terrain.glb)"
        if re.search(r"-(landscape|puck)\.glb$", b): return "assets: satellite maps (landscape/puck.glb)"
        return "assets: other models (stage, sky, hiker, story)"
    if n.startswith("assets/splats/"): return "assets: Gaussian splats (.spz, stored)"
    if n.startswith("assets/images/"): return "assets: history images"
    if n.startswith("assets/narration/"): return "assets: narration (narration session)"
    if n.startswith("assets/"): return "assets: other (" + n[7:] + ")"
    if n.endswith(".dex"): return "dex"
    if n.startswith("lib/"): return "native libs"
    if n.startswith("res/") or n == "resources.arsc": return "resources (res/, resources.arsc)"
    if n.startswith("META-INF/"): return "META-INF (signatures)"
    return "other"
tot = collections.defaultdict(lambda: [0, 0, 0])
for i in z.infolist():
    t = tot[cat(i.filename)]
    t[0] += i.compress_size; t[1] += i.file_size; t[2] += 1
apk_size = os.path.getsize(apk)
print(f"{os.path.basename(apk)}: {apk_size/1e6:.2f} MB ({apk_size} bytes)\n")
print(f"{'category':58s} {'in APK MB':>10s} {'raw MB':>8s} {'files':>6s}")
for k, (c, u, n) in sorted(tot.items(), key=lambda kv: -kv[1][0]):
    print(f"{k:58s} {c/1e6:10.2f} {u/1e6:8.2f} {n:6d}")
print(f"{'total entries':58s} {sum(v[0] for v in tot.values())/1e6:10.2f}")
if "-v" in sys.argv:
    print("\nlargest entries:")
    for i in sorted(z.infolist(), key=lambda i: -i.compress_size)[:40]:
        print(f"  {i.compress_size/1e6:7.2f} MB {'stored ' if i.compress_type==0 else 'deflate'} {i.filename}")
    print("\nnative libs:")
    for i in sorted([i for i in z.infolist() if i.filename.startswith('lib/')], key=lambda i: -i.compress_size):
        print(f"  {i.compress_size/1e6:7.2f} MB (raw {i.file_size/1e6:.2f}) {i.filename}")
