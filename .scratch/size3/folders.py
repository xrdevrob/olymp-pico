import sys,zipfile,collections
z=zipfile.ZipFile(sys.argv[1]); d=collections.defaultdict(lambda:[0,0,0])
for i in z.infolist():
    p=i.filename.split('/'); k='/'.join(p[:2]) if p[0]=='assets' and len(p)>2 else (p[0] if len(p)>1 else i.filename)
    if k.startswith('assets/models'): k+= ' pano' if 'pano' in i.filename else ''
    d[k][0]+=i.compress_size; d[k][1]+=i.file_size; d[k][2]+=1
tot=sum(v[0] for v in d.values())
for k,v in sorted(d.items(),key=lambda x:-x[1][0])[:25]: print(f"{k:35s} {v[0]/1e6:8.2f} MB  (raw {v[1]/1e6:7.2f}, {v[2]} files)")
print('total entries', tot/1e6)
