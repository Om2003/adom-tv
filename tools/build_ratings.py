"""Builds the compact ratings table from IMDb's public non-commercial datasets.
usage: build_ratings.py <folder with title.*.tsv.gz> <output.bin>
row (20 bytes, big-endian, sorted by hash): hash u64, genres u32, votes u32, year u16, rating*10 u8, kind u8 (0 movie, 1 series)"""
import gzip,struct,sys,hashlib,re,unicodedata
D,OUT=sys.argv[1:3];MIN=50
G=['Action','Adventure','Animation','Biography','Comedy','Crime','Documentary','Drama','Family','Fantasy','Game-Show','History','Horror','Music','Musical','Mystery','News','Reality-TV','Romance','Sci-Fi','Sport','Talk-Show','Thriller','War','Western']
KIND={'movie':0,'tvMovie':0,'video':0,'tvSeries':1,'tvMiniSeries':1,'tvSpecial':0}
def norm(t):
    t=unicodedata.normalize('NFKD',t).lower().replace('&',' and ')
    t=''.join(c for c in t if not unicodedata.combining(c))
    t=re.sub(r"['’`.]",'',t);t=re.sub(r'[^\w]+',' ',t).replace('_',' ').strip()
    return re.sub(r'^(the|a|an) ','',t)
def h(t,k):return int.from_bytes(hashlib.sha1((str(k)+norm(t)).encode()).digest()[:8],'big')
if __name__=='__main__':
    R={}
    with gzip.open(D+'/title.ratings.tsv.gz','rt',encoding='utf-8') as f:
        next(f)
        for l in f:
            i,r,v=l.rstrip('\n').split('\t')
            if int(v)>=MIN:R[i]=(round(float(r)*10),int(v))
    rows=set()
    with gzip.open(D+'/title.basics.tsv.gz','rt',encoding='utf-8') as f:
        next(f)
        for l in f:
            i=l[:l.index('\t')]
            if i not in R:continue
            c=l.rstrip('\n').split('\t');k=KIND.get(c[1])
            if k is None or c[4]=='1' or c[5]=='\\N':continue
            g=sum(1<<G.index(x) for x in c[8].split(',') if x in G);r,v=R[i]
            for t in {c[2],c[3]}:
                if norm(t):rows.add((h(t,k),g,v,int(c[5]),r,k))
    rows=sorted(rows);b=b''.join(struct.pack('>QIIHBB',*x) for x in rows);open(OUT,'wb').write(b)
    print('rows',len(rows),'MB',round(len(b)/1e6,2))
