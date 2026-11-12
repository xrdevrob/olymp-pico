import sys
from PIL import Image
# sheet.py out.png cols x0 y0 x1 y1 scale files...
out=sys.argv[1]; cols=int(sys.argv[2]); x0,y0,x1,y1=map(int,sys.argv[3:7]); sc=float(sys.argv[7]); fs=sys.argv[8:]
ims=[]
for f in fs:
    im=Image.open(f).convert('RGB').crop((x0,y0,x1,y1)); ims.append(im.resize((int(im.width*sc),int(im.height*sc)),Image.LANCZOS))
w,h=ims[0].size; rows=(len(ims)+cols-1)//cols; o=Image.new('RGB',(w*cols,h*rows),'white')
for i,im in enumerate(ims): o.paste(im,((i%cols)*w,(i//cols)*h))
o.save(out)
