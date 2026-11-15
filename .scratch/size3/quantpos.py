import json,struct,sys,numpy as np
for f in sys.argv[1:]:
    b=open(f,'rb').read(); jl=struct.unpack('<I',b[12:16])[0]; j=json.loads(b[20:20+jl]); binb=bytearray(b[28+jl:])
    views=[]; out=bytearray()
    posacc={p['attributes']['POSITION'] for m in j['meshes'] for p in m['primitives']}
    posviews={j['accessors'][a]['bufferView']:a for a in posacc}
    for i,v in enumerate(j['bufferViews']):
        d=bytes(binb[v.get('byteOffset',0):v.get('byteOffset',0)+v['byteLength']])
        if i in posviews:
            a=j['accessors'][posviews[i]]; p=np.frombuffer(d,np.float32).reshape(-1,3)
            q=np.round(p*32767).astype(np.int16); q=np.hstack([q,np.zeros((len(q),1),np.int16)]); d=q.tobytes()
            v=dict(v,byteLength=len(d),byteStride=8)
            a.update(componentType=5122,normalized=True,min=(q[:,:3].min(0)/32767).tolist(),max=(q[:,:3].max(0)/32767).tolist())
        while len(out)%4: out.append(0)
        v['byteOffset']=len(out); out+=d; views.append(v)
    while len(out)%4: out.append(0)
    j['bufferViews']=views; j['buffers']=[{'byteLength':len(out)}]
    js=json.dumps(j,separators=(',',':'),ensure_ascii=False).encode(); js+=b' '*(-len(js)%4)
    open(f,'wb').write(struct.pack('<III',0x46546C67,2,12+8+len(js)+8+len(out))+struct.pack('<II',len(js),0x4E4F534A)+js+struct.pack('<II',len(out),0x004E4942)+bytes(out))
