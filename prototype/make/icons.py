"""A picture for everything in the game, in two kinds, plus a list of them (data/pictures.json) which ui/pictures.js reads.
    python3 make/icons.py [game's repository]
  art/painted/<kind>/<name>.webp   painted pictures from 0 A.D. (Wildfire Games, CC BY-SA 3.0) where one fits: scripts/0ad_matches.json
  art/relief/<kind>/<name>.webp    the game's own flat icon as an enamel relief, for everything
  art/flat/<kind>/<name>.webp      the flat icon itself, for signs in one colour"""
import json,os,sys
from concurrent.futures import ProcessPoolExecutor
from PIL import Image
D=os.path.dirname(os.path.abspath(__file__));sys.path.insert(0,D);G=(sys.argv[1] if len(sys.argv)>1 else os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__)))));I=G+'/android/';A=D+'/../art/'
KINDS={'tech':('Images.Tech/TechIcons','blue'),'policy':('Images.PolicyIcons/PolicyIcons','violet'),'branch':('Images.PolicyIcons/PolicyBranchIcons','violet'),'building':('Images.ConstructionIcons/BuildingIcons','brown'),'unit':('Images.ConstructionIcons/UnitIcons','steel'),
 'promotion':('Images.UnitPromotionIcons/UnitPromotionIcons','red'),'resource':('Images.Icons/ResourceIcons','green'),'improvement':('Images.Icons/ImprovementIcons','green'),'religion':('Images.ReligionIcons/ReligionIcons','slate'),'citystate':('Images.Icons/CityStateIcons','teal'),'victory':('Images.NationIcons/VictoryTypeIcons','amber'),'nation':('Images.NationIcons/NationIcons',None),'other':('Images.Icons/OtherIcons','blue'),'specialist':('Images.Icons/OtherIcons',None)}
PAINTED={'technology':'tech','policy':'policy','belief':'belief','building':'building','wonder':'building','unit':'unit','resource':'resource','improvement':'improvement','religion':'religion','great person':'unit','city screen':'other','background':'background','leader':'leader','animal':'other'}
def calm(i):
    """The clothes of 0 A.D.'s units are neon green and pure blue: much less of that, skin and leather stay"""
    import numpy as np
    a=np.asarray(i.convert('HSV'),float);h,s,v=a[...,0],a[...,1],a[...,2];lim=np.where((h>60)&(h<190),118,165);s=np.where(s>lim,lim+(s-lim)*.22,s);v=np.where((h>60)&(h<190)&(s>70),v*.84,v)
    o=np.asarray(Image.fromarray(np.dstack([h,s,v]).clip(0,255).astype('uint8'),'HSV').convert('RGB'),float)*np.array([1.03,1.0,.94]);return Image.fromarray(o.clip(0,255).astype('uint8'))
def one(j):
    from relief import button
    k,n,f,tone=j
    try:
        a=Image.open(f).convert('RGBA').split()[-1]
        if a.getextrema()[0]==a.getextrema()[1]: a=Image.open(f).convert('L')
        a=a.resize((a.width*4,a.height*4),Image.LANCZOS) if a.width<120 else a
        w=Image.new('RGBA',a.size,(255,255,255,0));w.putalpha(a);w.thumbnail((200,200),Image.LANCZOS);os.makedirs(A+'flat/'+k,exist_ok=True);w.save(f'{A}flat/{k}/{n}.webp',quality=90)
        if tone: os.makedirs(A+'relief/'+k,exist_ok=True);button(a,tone,f'{A}relief/{k}/{n}.webp',size=192)
        return k,n
    except Exception as e: print('left out',k,n,repr(e)[:120]);return None
if __name__=='__main__':
    J=[]
    for k,(d,t) in KINDS.items():
        for r,_,fs in os.walk(I+d):
            J+=[(k,os.path.relpath(os.path.join(r,f),I+d)[:-4].replace('/',' - '),os.path.join(r,f),t) for f in sorted(fs) if f.endswith('.png')]
    with ProcessPoolExecutor(8) as p: ok=[x for x in p.map(one,J,chunksize=8) if x]
    L={};P=G+'/assets_staging/0ad_repo/binaries/data/mods/public/'
    for k,n in ok: L.setdefault('relief' if KINDS[k][1] else 'flat',{}).setdefault(k,[]).append(n)
    if os.path.exists(P):
        for x in json.load(open(G+'/scripts/0ad_matches.json')):
            k=PAINTED.get(x['kind']);f=x.get('picture') or ''
            if not k or not f.endswith('.png') or not os.path.exists(P+f): continue
            os.makedirs(A+'painted/'+k,exist_ok=True);i=Image.open(P+f).convert('RGB');i.thumbnail((256,256) if k!='background' else (1920,1200),Image.LANCZOS);i=calm(i) if k=='unit' else i;i.save(f"{A}painted/{k}/{x['name'].replace('/','-')}.webp",quality=90);L.setdefault('painted',{}).setdefault(k,[]).append(x['name'])
    json.dump(L,open(D+'/../data/pictures.json','w'),ensure_ascii=False,separators=(',',':'));print({a:{k:len(v) for k,v in b.items()} for a,b in L.items()})
