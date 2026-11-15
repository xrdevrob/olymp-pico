import sys,json,struct,zlib
for f in sys.argv[1:]:
    b=open(f,'rb').read(); jl=struct.unpack('<I',b[12:16])[0]; j=json.loads(b[20:20+jl]); bin_=b[20+jl+8:]
    print(f.split('/')[-1], len(b), 'ext',j.get('extensionsUsed'))
    use={}
    for i,a in enumerate(j['accessors']):
        use.setdefault(a.get('bufferView'),[]).append((a['componentType'],a['type'],a['count']))
    for m in j['meshes']:
        for p in m['primitives']: print('  prim',p['attributes'],'idx',p.get('indices'),p.get('mode'))
    for i,v in enumerate(j['bufferViews']):
        d=bin_[v.get('byteOffset',0):v.get('byteOffset',0)+v['byteLength']]
        print(f"  view{i} {v['byteLength']:>9} defl {len(zlib.compress(d,9)):>9} {use.get(i)}")
    for im in j.get('images',[]): print('  img',im)
    print('  nodes',[ (n.get('name'),n.get('mesh'),n.get('scale'),n.get('translation')) for n in j['nodes']])
