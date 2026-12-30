"""The pictures for the screens outside the game: saved games, options, Civilopedia, mods -> art/outside/
    WHAT=book make/blend.sh make/outside.py -- 32    the open book, built and lit in Blender (about a minute)
    WHAT=toggle make/blend.sh make/outside.py -- 48  the bat lever, off and on
    WHAT=small make/blend.sh make/outside.py -- 32   the shelf, the drawer and the dial
    python3 make/outside.py [game's folder]    views of saved games, pictures of the land, the flat map, flags, sounds, words in every language"""
import os,sys
D=os.path.dirname(os.path.abspath(__file__));OUT=D+'/../art/outside/';os.makedirs(OUT,exist_ok=True)
try: import bpy
except ImportError: bpy=None
if bpy:
    exec(open(D+'/pieces.py').read().split('# --- edge:')[0].replace('os.path.abspath(__file__)',repr(D+'/pieces.py')))
    src=open(D+'/pieces.py').read();exec(src[src.index('def shoot('):src.index('import tempfile')])
    OUT=D+'/../art/outside/';import subprocess;WHAT=os.environ.get('WHAT','small');X=lambda x:x;Y=lambda y:y     # points from the middle, up is up
    box=lambda x,y,w,h,r:rr(x-w/2,y-h/2,w,h,r)[::-1]
    def clear():
        for o in list(sc.collection.objects): bpy.data.objects.remove(o)
    # --- the open book: a leather cover with brass corners, a pile of sheets on each side, and two pages that rise out of the fold
    if WHAT=='book':
        K=.06;LW=735;LH=352
        paper=calm(mat('paper','d8ccb0',0,.8,vary=.05,bump=.1),.93,.12);under=mat('sheets','a99a78',0,.9);skin=calm(mat('cover','3a2216',0,.6,bump=.5,scale=1.6),.8)
        flat([box(0,0,1540,752,12)],skin,-14,8,2.5)
        for sx in(-1,1):
            for sy in(-1,1): q=lambda a,b:(sx*(771-a),sy*(377-b));p=[q(0,0),q(58,0),q(58,13),q(13,58),q(0,58)];flat([p if sx*sy<0 else p[::-1]],brassD,-7,3,.9)
            for i in range(5): flat([box(sx*(LW/2+7-i*1.4),-(4-i)*.9,LW+12-i*3,2*LH+12-i*2.4,2)],under if i%2 else paper,-6+i*1.6,1.5,.3)
            n,m=140,6;v=[];f=[]
            for i in range(n+1):
                t=i/n;x=t**1.6*LW;z=2+15*(1-2.718**(-x/42))-8*(x/LW)**2.2
                for j in range(m+1): v.append((sx*x*K,(-LH+2*LH*j/m)*K,z*K))
            for i in range(n):
                for j in range(m): a=i*(m+1)+j;b=a+m+1;f.append((a,b,b+1,a+1) if sx>0 else (a,a+1,b+1,b))
            me=bpy.data.meshes.new('page');me.from_pydata(v,[],f)
            for g in me.polygons:g.use_smooth=True
            link(bpy.data.objects.new('page',me),paper)
        shoot(OUT+'book.png',1556,767,1.5);
        subprocess.run(['python3','-c',f"from PIL import Image;import os;Image.open('{OUT}book.png').save('{OUT}book-raw.webp',quality=94);os.remove('{OUT}book.png')"]);raise SystemExit
    # --- a bat lever on a brass plate: up is on, and what is on is pale
    if WHAT=='toggle':
        K=.1;C={};dark=mat('field off','151d25',.1,.55,bump=.25);pale=calm(mat('field on','d9ceb6',0,.55,vary=.04,bump=.12))
        for i,on in enumerate((False,True)):
            c=(-60+i*120,0);at=lambda o,z=0:setattr(o,'location',(c[0]*K,c[1]*K,z*K))
            flat([box(c[0],0,76,116,9)],brass,-3,6,1.6);flat([box(c[0],0,62,102,5)],brassD,2.6,1.2,.4);flat([box(c[0],0,58,98,4)],pale if on else dark,3.2,1.4,.3)
            for y in(-41,41): flat([circ(3.4,40)],steel,4.4,1.6,.6,at=(c[0],y));flat([[(-3,-.5),(3,-.5),(3,.5),(-3,.5)]],ink,5.9,.2,.02,at=(c[0],y),turn=.6+y+i)
            at(lathe([(0,7),(17,7),(19,6),(19.6,4),(19.6,3)],steel,seg=6),0)                    # the nut
            at(lathe([(0,12.5),(9.5,12.5),(12,11.4),(13,9),(13,5)],brass,seg=160),0)            # the collar
            bat=lathe([(0,51),(4,50.4),(7.2,48.4),(9.2,45),(9.8,41),(9,34),(6.4,18),(5.4,8),(5.2,0)][::1],mat('bat %d'%i,'c9ccd0',1,.27,vary=.05),seg=160)
            at(bat,8);bat.rotation_euler=((-1 if on else 1)*rad(50),0,0)
            C['toggle-'+('on' if on else 'off')]=(c[0]-46,66,92,132)
        shoot(OUT+'all.png',260,150,4)
        subprocess.run(['python3','-c',f"""
from PIL import Image
import os
p=Image.open('{OUT}all.png')
for n,(x,y,w,h) in {C!r}.items(): p.crop((round((x+130)*4),round((75-y)*4),round((x+w+130)*4),round((75-y+h)*4))).resize((w*2,h*2),Image.LANCZOS).save('{OUT}'+n+'.webp',quality=93)
os.remove('{OUT}all.png')"""]);raise SystemExit
    # --- shelf, drawer and dial
    K=.1;C={};soft=mat('drawer','ffffff',0,.5,tex=D+'/tex/walnut',coat=.2)
    for n in soft.node_tree.nodes:
        if n.type=='MAPPING': n.inputs['Rotation'].default_value=(0,0,0);n.inputs['Scale'].default_value=(.04,)*3
    flat([box(0,200,1570,40,3)],soft,-6,12,2.4);flat([box(0,217,1570,3.4,1.6)],brass,4.5,3,1.1);flat([box(0,183,1570,2.4,1.1)],brassD,4.5,2,.8);C['shelf']=(-778,222,1556,44)
    flat([box(-560,60,360,112,5)],ink,-7,3,.3);flat([box(-560,60,350,102,4)],soft,-5,13,3);flat([box(-560,60,322,74,3),rr(-560-159,60-35,318,70,3)],brassD,7.4,1.6,.5)
    flat([box(-560,74,196,38,3)],brass,7.6,3,1);flat([box(-560,74,184,27,2)],bone,9.4,1.4,.3)
    for x in(-92,92): flat([circ(2.4,30)],steel,10.4,1.4,.5,at=(-560+x,74))
    flat([[(-560+34*cos(a*pi/24),41-19*sin(a*pi/24)) for a in range(25)]],brass,8,9,3.5);flat([box(-560,42,80,8,3)],brass,8,11,3);C['drawer']=(-742,118,364,116)
    c=(-200,40)
    flat([circ(92,200)],mat('plate dark','141c25',.3,.5,bump=.1),-3,3,.6,at=c);lathe([(92,-3),(92,3),(90.6,4.6),(88.6,4.8),(87,3.2),(87,-1)],brass).location=(c[0]*K,c[1]*K,0)
    for i in range(31):
        a=rad(-135+i*9);l=9 if i%5==0 else 5;p=[P(82-l,a-.007),P(82,a-.007),P(82,a+.007),P(82-l,a+.007)];flat([p[::-1]],bone if i%5==0 else brass,-.2,.8,.05,at=c)
    C['dial']=(c[0]-96,c[1]+96,192,192)
    c=(40,40);lathe([(0,22),(38,22),(43,20.6),(45,17),(46,8),(50,3),(50,0)],brass,seg=360).location=(c[0]*K,c[1]*K,0)
    for i in range(48): a=i*2*pi/48;flat([circ(1.5,14)],brassD,1,17,.6,at=(c[0]+47.4*sin(a),c[1]+47.4*cos(a)))
    lathe([(33,21.6),(33,23.4),(31.8,24),(30.8,23.2),(30.8,21.6)],brassD).location=(c[0]*K,c[1]*K,0);C['knob']=(c[0]-54,c[1]+54,108,108)
    shoot(OUT+'all.png',1600,500,1.5)
    subprocess.run(['python3','-c',f"""
from PIL import Image
p=Image.open('{OUT}all.png')
for n,(x,y,w,h) in {C!r}.items(): q=p.crop((round((x+800)*1.5),round((250-y)*1.5),round((x+w+800)*1.5),round((250-y+h)*1.5)));q.save('{OUT}'+n+'.webp',quality=92)
import os;os.remove('{OUT}all.png')"""]);raise SystemExit

import json,re,shutil
from PIL import Image,ImageEnhance
G=sys.argv[1] if len(sys.argv)>1 else os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))));DOC=G+'/docs/';T=G+'/android/Images.Tilesets/TileSets/HexaRealm/Tiles/'
for d in('views','land','flat','flags','sounds'): os.makedirs(OUT+d,exist_ok=True)
A=os.path.join(D,'../art/')
opened={}
def cut(f,x,y,w,h):
    if f not in opened:
        opened[f]=Image.open(f).convert('RGB')
        if f.endswith('maps/map.jpg'):   # the sandbox wrote a name over the city: grass from beside it
            from PIL import ImageFilter;M=Image.new('L',(104,40),0);M.paste(255,(10,8,94,36));opened[f].paste(opened[f].crop((800,56,904,96)),(910,56),M.filter(ImageFilter.GaussianBlur(4)))
    return opened[f].crop((x,y,x+w,y+h))
# the book: warmer paper, and the shadow in the fold
if os.path.exists(OUT+'book-raw.webp'):
    import numpy as np
    a=np.asarray(Image.open(OUT+'book-raw.webp').convert('RGBA'),float).copy();x=np.abs(np.linspace(-778,778,a.shape[1]));page=np.clip((a[...,:3].mean(-1)-105)/30,0,1)[...,None]
    from PIL import ImageFilter;soft=np.asarray(Image.fromarray(a.astype('uint8')).convert('RGB').filter(ImageFilter.GaussianBlur(22)),float);inner=np.zeros(a.shape[:2]);inner[70:-70,85:-85]=1;inner=np.asarray(Image.fromarray((inner*255).astype('uint8')).filter(ImageFilter.GaussianBlur(9)),float)[...,None]/255
    g=np.random.default_rng(3);h,w=a.shape[:2];up=lambda n,k:np.asarray(Image.fromarray(g.normal(0,1,(h//k+1,w//k+1)).astype('float32')).resize((w,h),Image.BICUBIC));grain=(up(1,1)*1.5+up(1,3)*2.2+up(1,60)*2.4)[...,None];a[...,:3]=a[...,:3]*(1-inner)+soft*inner+grain*page   # even paper with a fine grain
    fold=(1-.42*np.exp(-x/20)-.13*np.exp(-x/85))[None,:,None];a[...,:3]*=(1-page)*1.15+page*np.array([1.15,1.10,1.0])*fold;Image.fromarray(a.clip(0,255).astype('uint8')).save(OUT+'book.webp',quality=90)
# views of saved games: pictures of the game's own 3D map (docs/ of the repository, art/maps)
c,s,w,m=DOC+'polish/cities.jpg',DOC+'images/city-styles.jpg',DOC+'images/wonders-4.jpg',A+'maps/map.jpg'
V=dict(america=(m,330,45,1200,675),america28=(m,420,45,1140,641),america27=(m,520,200,1060,596),america26=(m,330,300,1200,675),america25=(m,700,90,1000,562),america24=(m,250,60,960,540),
  egypt=(c,24,422,528,297),japan=(s,14,484,528,297),greece=(c,650,780,533,300),france=(c,64,770,533,300),modern=(c,1258,775,542,305),river=(DOC+'polish/regions.jpg',90,30,440,247),north=(DOC+'polish/regions.jpg',90,420,560,315),desert=(s,574,92,533,300),huts=(s,1694,484,533,300),soldiers=(DOC+'images/unique-units.jpg',440,44,424,238))
for n,(f,*r) in V.items(): i=cut(f,*r);k=960 if f==m else 760;i=i.resize((k,round(k*9/16)),Image.LANCZOS);i.save(OUT+f'views/{n}.jpg',quality=88)
# pictures of the land: the 3D map where it has one, otherwise the tile of the flat map on dark ground
r=DOC+'polish/regions.jpg';q=DOC+'images/resources.jpg'
L={'Ocean':(r,0,40,130,130),'Coast':(r,110,235,150,150),'Grassland':(r,310,600,70,70),'Plains':(r,330,60,90,60),'Tundra':(r,530,560,120,75),'Desert':(r,190,1020,130,130),'Lakes':(q,180,890,150,170),'Mountain':(r,415,392,170,170),'Snow':(r,240,440,130,110),
  'Hill':(r,390,20,130,75),'Forest':(r,75,575,170,170),'Jungle':(r,230,70,200,200),'Fallout':(DOC+'images/fallout.jpg',430,210,230,190),'River':(r,60,800,220,200),'Krakatoa':(r,430,870,150,150)}
r2=json.load(open(D+'/../data/rules.json'))
for t in r2['terrains']:
    n=t['name']
    if n in L:
        f,x,y,a,b=L[n];k=min(a,b);i=cut(f,x+(a-k)//2,y+(b-k)//2,k,k).resize((256,256),Image.LANCZOS)
    else:
        i=Image.new('RGB',(256,256),(22,27,30));base={'Marsh':'Grassland','Oasis':'Desert','Flood plains':'Desert','Ice':'Ocean','Atoll':'Coast'}.get(n)
        for p in filter(None,(base,n)): h=Image.open(T+p+'.png').convert('RGBA');h=h.resize((h.width*7//2,h.height*7//2),Image.LANCZOS);i.paste(h,((256-h.width)//2,(256-h.height)//2+(6 if h.height<200 else 0)),h)
    i.save(OUT+f'land/{n}.webp',quality=90)
for n in('Grassland','Plains','ForestG','City center-Ancient era','Horses'): h=Image.open(T+n+'.png').convert('RGBA');h.resize((h.width*3,h.height*3),Image.BICUBIC).save(OUT+f'flat/{n}.webp')
for n in('Grassland','Plains','GrasslandForest'):   # the second set of tiles
    f=T.replace('HexaRealm','FantasyHex')+n+'.png'
    if os.path.exists(f): h=Image.open(f).convert('RGBA');h.resize((h.width*6,h.height*6),Image.BICUBIC).save(OUT+f'flat/Fantasy {n}.webp')
# languages: the name in its own writing, how much is translated, and a few words of the game
code=open(G+'/core/src/com/unciv/models/metadata/LocaleCode.kt').read();own=dict((a,b) for a,b in re.findall(r'^\s+(\w+)\("[^"]*",\s*"([^"]*)"',code,re.M));P=G+'/android/assets/jsons/translations/'
done=dict(re.findall(r'^(.+?) = ([\d.]+)$',open(P+'completionPercentages.properties').read(),re.M));W=['Next turn','Pick construction','Washington','Worker','Grassland','Forest','Options','Research']
langs=[]
for n,p in done.items():
    t=dict(l.rstrip('\n').split(' = ',1) for l in open(P+n+'.properties') if ' = ' in l and l[0]!='#');f=G+'/android/Images.Flags/';hit=[os.path.join(a,n+'.png') for a,_,b in os.walk(f) if n+'.png' in b]
    if hit: i=Image.open(hit[0]).convert('RGBA');i.thumbnail((96,96),Image.LANCZOS);i.save(OUT+f'flags/{n}.webp')
    langs.append(dict(name=n.replace('_',' '),file=n,own=own.get(re.sub(r'[ _()-]','',n)),done=100 if n=='English' else float(p),words=[t.get(k) or k for k in W]))
json.dump(langs,open(OUT+'languages.json','w'),ensure_ascii=False,indent=0);print([l['name'] for l in langs if not l['own']],len(langs))
for f in('click.mp3','cityAncient.ogg','moveMarch1.ogg'): shutil.copy(G+'/android/assets/sounds/'+f,OUT+'sounds/')
