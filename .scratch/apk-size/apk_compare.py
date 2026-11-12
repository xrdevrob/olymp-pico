"""Before/after APK table: python3 apk_compare.py before.apk after.apk (sizes as stored in the zip)."""
import sys, zipfile, collections, os, importlib.util
spec = importlib.util.spec_from_file_location("b", os.path.join(os.path.dirname(__file__), "apk_breakdown.py"))
src = open(spec.origin).read().split("tot = collections")[0].replace("apk = sys.argv[1]\nz = zipfile.ZipFile(apk)\n", "")
ns = {}; exec(src, ns); cat = ns["cat"]
def sizes(p):
    t = collections.defaultdict(int)
    for i in zipfile.ZipFile(p).infolist(): t[cat(i.filename)] += i.compress_size
    return t
a, b = sizes(sys.argv[1]), sizes(sys.argv[2])
print(f"| Category | Before (MB) | After (MB) | Change |\n| --- | ---: | ---: | ---: |")
for k in sorted(set(a) | set(b), key=lambda k: -a.get(k, 0)):
    x, y = a.get(k, 0) / 1e6, b.get(k, 0) / 1e6
    if x < 0.005 and y < 0.005: continue
    print(f"| {k} | {x:.2f} | {y:.2f} | {y - x:+.2f} |")
fa, fb = os.path.getsize(sys.argv[1]) / 1e6, os.path.getsize(sys.argv[2]) / 1e6
print(f"| **APK file** | **{fa:.2f}** | **{fb:.2f}** | **{fb - fa:+.2f} ({(fb / fa - 1) * 100:+.0f}%)** |")
