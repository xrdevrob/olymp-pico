import struct, math, random, sys
b=open(sys.argv[1],'rb').read()
assert b[:4]==b'OLHT'
grid,ymax,diam,zs=struct.unpack('<ifff',b[4:20])
H=[v/65535*ymax for v in struct.unpack('<%dH'%(grid*grid),b[20:20+2*grid*grid])]
def at(x,z):
    u=min(max(x/diam+.5,0),1)*(grid-1); v=min(max(z/zs/diam+.5,0),1)*(grid-1)
    c=min(int(u),grid-2); r=min(int(v),grid-2); fu=u-c; fv=v-r; i=r*grid+c
    t=H[i]*(1-fu)+H[i+1]*fu; bo=H[i+grid]*(1-fu)+H[i+grid+1]*fu
    return t*(1-fv)+bo*fv
radius=diam/2; disc=radius*0.94
peak=max(at(radius*ring/8*math.cos(s*2*math.pi/24),radius*ring/8*math.sin(s*2*math.pi/24)) for ring in range(9) for s in range(24))
ceiling=10
def sim(level,depthk,clusters,billows,size,spread,seed):
    rnd=random.Random(seed); tot=0; changed=0
    base=peak*level; depth=peak*depthk
    for c in range(clusters):
        a=rnd.random()*2*math.pi; d=disc*.9*math.sqrt(rnd.random()); hx,hz=d*math.cos(a),d*math.sin(a)
        for k in range(billows):
            out=math.sqrt(rnd.random()); a=rnd.random()*2*math.pi; up=rnd.random()*(1-.6*out)
            bs=size*radius*(1.15-.45*out-.3*up)*(.85+.3*rnd.random()); ph=rnd.random()*6.28
            x=hx+out*spread*radius*math.cos(a)*1.3; z=hz+out*spread*radius*math.sin(a)
            g=max([at(x,z)]+[at(x+bs*.4*math.cos(t*math.pi/4),z+bs*.4*math.sin(t*math.pi/4)) for t in range(8)])
            nominal=base+up*depth
            ys=[]
            for f in range(2):
                s=bs*(1+.05*math.sin(f*0.0125*.35+ph))
                need=g+s*.32
                ys.append(max(nominal,min(need,nominal+depth)))
            tot+=1; changed+= ys[0]!=ys[1]
    return tot,changed
for spec in [(0.62,0.3,12,10,0.46,0.19),(0.4,0.1,5,5,0.34,0.18),(0.55,0.22,9,9,.38,.16),(0.3,.08,6,5,.3,.2),(0.64,.28,11,10,.46,.19),(0.85,.12,6,6,.42,.19)]:
    r=[sim(*spec,seed=s) for s in range(20)]
    print(spec, sum(a for a,_ in r)/20, sum(c for _,c in r)/20)
