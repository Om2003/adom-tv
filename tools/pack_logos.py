"""Shrinks downloaded logos to small WebP files for the app.
usage: pack_logos.py <picks.json> <raw folder> <out folder>   (writes out/N.webp and out/index.json)"""
import json,sys,os,hashlib,warnings
from concurrent.futures import ProcessPoolExecutor
from PIL import Image,ImageDraw,ImageChops
warnings.simplefilter('ignore');Image.MAX_IMAGE_PIXELS=60_000_000
def raw(u,d):return os.path.join(d,hashlib.sha1(u.encode()).hexdigest())
def make(a):
    src,dst=a
    try:
        m=Image.open(src);m.draft('RGB',(600,600));m=m.convert('RGBA')
        solid=m.getextrema()[3][0]>250
        if not solid:
            b=m.getchannel('A').point(lambda v:255*(v>24)).getbbox()
            if not b:return False
            m=m.crop(b)
        else:
            bg=Image.new('RGB',m.size,m.convert('RGB').getpixel((0,0)));b=ImageChops.difference(m.convert('RGB'),bg).point(lambda v:255*(v>18)).getbbox()
            if not b:return False
            m=m.crop(b) if m.convert('RGB').getpixel((0,0))==m.convert('RGB').getpixel((m.width-1,m.height-1)) else m
        W,H=(196,88);m.thumbnail((W,H),Image.LANCZOS)
        if m.width<12 or m.height<8:return False
        a=m.getchannel('A');px=[(r*.3+g*.59+b*.11) for (r,g,b,q) in m.getdata() if q>90]
        light=sum(v>205 for v in px)/max(1,len(px))
        if solid or light<.4: # everything but mostly white logos gets a light plate, so it reads on a coloured card
            edge=tuple(m.convert('RGB').getpixel((0,0))) if solid else (243,243,240);pw,ph=m.width+16,m.height+12
            p=Image.new('RGBA',(pw,ph),(0,0,0,0));ImageDraw.Draw(p).rounded_rectangle((0,0,pw-1,ph-1),9,fill=edge+(255,));p.alpha_composite(m,(8,6));m=p
        m.save(dst,'WEBP',quality=78,method=4);return True
    except Exception:return False
if __name__=='__main__':
    picks=json.load(open(sys.argv[1]));R,O=sys.argv[2:4];os.makedirs(O,exist_ok=True);urls=sorted(set(picks.values()))
    jobs=[(raw(u,R),f'{O}/{i}.webp') for i,u in enumerate(urls)]
    with ProcessPoolExecutor(4) as ex:ok=list(ex.map(make,jobs,chunksize=16))
    good={u:i for i,(u,k) in enumerate(zip(urls,ok)) if k};idx={k:good[u] for k,u in picks.items() if u in good}
    json.dump(idx,open(O+'/index.json','w'),separators=(',',':'));print('pictures',len(good),'of',len(urls),'names',len(idx),'KB',sum(os.path.getsize(f'{O}/{f}') for f in os.listdir(O))//1024)
