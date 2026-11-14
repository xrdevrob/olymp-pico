# sheet.py out x0 y0 x1 y1 scale img... : crop each capture to the box, scale, stack vertically.
import sys
from PIL import Image
a=sys.argv; out=a[1]; box=tuple(int(v) for v in a[2:6]); s=float(a[6]); ims=[Image.open(p).crop(box) for p in a[7:]]
ims=[i.resize((int(i.width*s),int(i.height*s)),Image.LANCZOS) for i in ims]
W=max(i.width for i in ims); H=sum(i.height for i in ims)+4*(len(ims)-1)
sh=Image.new('RGB',(W,H),'black'); y=0
for i in ims: sh.paste(i,(0,y)); y+=i.height+4
sh.save(out)
