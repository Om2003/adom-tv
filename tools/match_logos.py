"""Chooses a logo for each channel, by name and country. Nothing is downloaded here.
usage: match_logos.py <channels.json from ADOM> <iptv-org channels.json> <iptv-org logos.json> <espn folder> <out.json>
out: {"HEAD|name": url}. A name shared by several countries is skipped unless the channel's own group settles it."""
import json,re,sys,unicodedata,collections,glob,os
PREF={'HINDI':['IN','US','UK'],'NEWS':['US','CA','UK'],'SPORTS':['US','CA','UK','IN'],'KIDS':['US','IN','CA','UK'],'SPANISH':['ES','MX','US','AR','CO','CL','PE','EC'],'FRENCH':['FR','CA','BE','CH'],'PORTUGUESE':['PT','BR'],'POLISH':['PL'],'URDU':['PK'],'BENGALI':['BD','IN'],'PUNJABI':['IN','CA','PK','UK','US'],'NEPALI':['NP'],'FILIPINO':['PH'],'CARIBBEAN':['TT','JM','HT','DO','GY','BB','PR'],'AFRICAN':['ZA','NG','KE','GH','UG','CM','SN','CI']}
WIKI='https://commons.wikimedia.org/wiki/Special:FilePath/%s?width=500'
NET={'CBS':'CBS_logo_(2020).svg','NBC':'NBC_logo.svg','ABC':'ABC-2021-LOGO.svg','FOX':'Fox_Broadcasting_Company_logo_(2019).svg','CW':'The_CW_2024.svg','TELEMUNDO':'Telemundo_logo_2018.svg','UNIVISION':'Logo_Univision_2019.svg'}
INDIAN='TAMIL TELUGU MALAYALAM KANNADA MARATHI GUJARATI ODIA ASSAM ASSAMESE BHOJPURI HINDU'.split()
def norm(s):
    s=unicodedata.normalize('NFKD',s);s=''.join(c for c in s if not unicodedata.combining(c)).lower().replace('&',' and ').replace('+',' plus ')
    s=re.sub(r'[\[(].*?[\])]',' ',s);s=re.sub(r'\b(4k|uhd|fhd|hd|sd|hevc|raw|50fps|60fps)\b',' ',s).strip();s=re.sub(r'(\s+(channel|tv))+$','',s);return re.sub(r'[^a-z0-9]','',s)
def head(g):return g.split('|')[0].strip().upper()
def prefer(g):
    h=head(g)
    if h=='ENGLISH':
        t=g.upper();return ['CA'] if 'CANADA' in t else ['UK','IE'] if 'UK' in t else ['AU','NZ'] if re.search('AUS|NEW Z',t) else ['US','CA','UK']
    return ['IN','US','UK'] if h in INDIAN else PREF.get(h,[])
def variants(t):
    last=t.split('|')[-1].strip();yield last
    yield re.sub(r'\s+(US|USA|UK|IN|CA|AU|EAST|WEST|PACIFIC|EUROPE|CANADA|INDIA)(\s+(IN|UK|US|CA))*\s*(4K|HD|FHD|UHD)?$','',last,flags=re.I)
    yield re.sub(r'^[A-Z]{2}\s+','',last)
def teams(folder):
    out={}
    for f in glob.glob(folder+'/*.json'):
        for t in json.load(open(f))['sports'][0]['leagues'][0]['teams']:
            t=t['team']
            if t.get('logos'):out[(os.path.basename(f)[:-5],norm(t['displayName']))]=t['logos'][0]['href']
    return out
if __name__=='__main__':
    ch=json.load(open(sys.argv[1]));pub={c['id']:c for c in json.load(open(sys.argv[2]))};best={}
    for l in json.load(open(sys.argv[3])):
        f=(l.get('format') or '').upper()
        if f=='SVG' or not l['url'].startswith('https://'):continue
        k=(bool(l.get('in_use',True)),f in('PNG','WEBP'),min(l.get('width') or 0,600))
        if l['channel'] not in best or k>best[l['channel']][0]:best[l['channel']]=(k,l['url'])
    names=collections.defaultdict(set)
    for i,c in pub.items():
        if i in best and not c.get('is_nsfw'):
            for x in [c['name']]+[a for a in c.get('alt_names') or [] if len(norm(a))>5]:names[norm(x)].add(i) # short alternate names are too ambiguous
    T=teams(sys.argv[4]);out={};stat=collections.Counter()
    for t,g in ch:
        t=re.sub(r'\s*-\s*(live|no events?|upcoming)\s*$','',t,flags=re.I);key=head(g)+'|'+norm(t.split('|')[-1])
        if key in out:stat['ok']+=1;continue
        url=None;full=norm(t)
        if head(g)=='SPORTS':
            for (lg,n),u in T.items():
                if n in full and (lg in t.lower() or lg in g.lower() or lg in('nfl','nba','nhl','mlb')):url=u;break
        if not url:
            for v in variants(t):
                n=norm(v);c=names.get(n,())
                if len(n)<2 or not c:continue
                for p in prefer(g):
                    m=sorted((i for i in c if pub[i]['country']==p),key=lambda i:(bool(pub[i].get('closed')),len(i),i))
                    if m:url=best[m[0]][1];break
                if not url and len(c)==1 and len(n)>=6:url=best[next(iter(c))][1]
                if url:break
        m=re.match(r'(?:THE )?(ABC|CBS|NBC|FOX|CW|PBS|TELEMUNDO|UNIVISION)\b(?! (NEWS|SPORTS|BUSINESS|DEPORTES|SOUL|WEATHER))',t.split('|')[-1].strip(),re.I) if g.upper().startswith('ENGLISH | USA') else None
        if m:url=WIKI%NET[m[1].upper()] if m[1].upper() in NET else None # affiliates show the network, never another station
        elif not url: # numbered event channels and local stations take the brand's logo
            m=re.match(r'(ESPN|TSN|DAZN|FLO ?SPORTS|SPORTSNET|SN|SKY SPORTS|PEACOCK|PARAMOUNT|WILLOW|STAR SPORTS|SONY SPORTS|BEIN SPORTS?|NBA|NFL|NHL|MLB)\b(.*)',t.split('|')[-1].strip(),re.I)
            if m and (re.search(r'\d',m[2]) or 'LOCAL' in g.upper()):
                b=m[1].upper().replace('FLOSPORTS','FLO SPORTS');b={'SN':'SPORTSNET'}.get(b,b);w=[b+' PLUS',b] if re.match(r'\s*(\+|PLUS)',m[2],re.I) else [b,b+' NETWORK',b+' TELEVISION NETWORK']
                for v in w:
                    c=[i for i in names.get(norm(v),()) if pub[i]['country'] in ('US','CA','UK','IN') and norm(pub[i]['name'])==norm(v) and norm(i.split('.')[0]) in (norm(v),norm(v)+'network',norm(b))]
                    if c:url=best[sorted(c,key=lambda i:(prefer(g).index(pub[i]['country']) if pub[i]['country'] in prefer(g) else 9,len(i)))[0]][1];break
        if url:out[key]=url;stat['ok']+=1
        else:stat['none']+=1
    json.dump(out,open(sys.argv[5],'w'));print(dict(stat),'keys',len(out),'pictures',len(set(out.values())))
    G=collections.Counter(head(g) for t,g in ch);H=collections.Counter(head(g) for t,g in ch if head(g)+'|'+norm(t.split('|')[-1]) in out)
    print({k:f'{H[k]}/{v}' for k,v in G.most_common(14)});print(collections.Counter(u.split('/')[2] for u in set(out.values())).most_common(6))
