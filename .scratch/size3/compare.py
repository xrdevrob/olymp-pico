import sys,zipfile,collections
def cat(n):
    p=n.split('/')
    if p[0]=='assets' and len(p)>2:
        k='assets/'+p[1]
        if p[1]=='models': k+= ' (panoramas)' if n.endswith('-pano.glb') else (' (maps)' if ('-landscape' in n or '-puck' in n) else ' (other)')
        return k
    return p[0] if len(p)>1 else n
def load(f):
    d=collections.Counter()
    for i in zipfile.ZipFile(f).infolist(): d[cat(i.filename)]+=i.compress_size
    return d
import os
a,b=load(sys.argv[1]),load(sys.argv[2])
print('| Folder | Before (MB) | After (MB) | Change |\n| --- | ---: | ---: | ---: |')
for k in sorted(set(a)|set(b), key=lambda k:-a[k]):
    if a[k]<20000 and b[k]<20000: continue
    print(f'| {k} | {a[k]/1e6:.2f} | {b[k]/1e6:.2f} | {(b[k]-a[k])/1e6:+.2f} |')
sa,sb=os.path.getsize(sys.argv[1]),os.path.getsize(sys.argv[2])
print(f'| **APK file** | **{sa/1e6:.2f}** | **{sb/1e6:.2f}** | **{(sb-sa)/1e6:+.2f}** |')
