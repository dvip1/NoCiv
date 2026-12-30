"""The world map and the small map from the same made-up world: explored land in plain colours, nations in theirs, and old paper where nobody has been. Everything drawn here. python3 make/world.py
It still reads the hexagons of the map picture from the earlier prototype (nociv-wireframe/look/fog.py)."""
import os,json,math,numpy as np
from PIL import Image,ImageDraw,ImageFilter,ImageChops
L=os.path.expanduser('~/Pictures/nociv-wireframe/look');OUT=os.path.dirname(os.path.abspath(__file__))+'/../art/maps/';R=26;H3=R*3**.5;W,H=3040,1540;C,Q=77,33;rng=np.random.default_rng(11)
cen=lambda q,r:(q*1.5*R+R*1.3,(r+(q%2)*.5)*H3+H3*.72)
def noise(s,seed):
    g=np.random.default_rng(seed).random((60,90))
    def f(x,y): x/=s;y/=s;i,j=int(x),int(y);u,v=x-i,y-j;u=u*u*(3-2*u);v=v*v*(3-2*v);a=g[j%60,i%90]*(1-u)+g[j%60,(i+1)%90]*u;b=g[(j+1)%60,i%90]*(1-u)+g[(j+1)%60,(i+1)%90]*u;return a*(1-v)+b*v
    return f
n1,n2,n3,n4=noise(7,3),noise(3.1,4),noise(6,8),noise(2.6,9)
def dist(a,b): f=lambda q,r:(q,r-(q-(q%2))//2);(q,r),(s,t)=f(*a),f(*b);return (abs(q-s)+abs(r-t)+abs(q+r-s-t))//2
home,york,thebes,athens=(31,15),(36,11),(47,20),(21,21)
def height(q,r):
    h=n1(q,r)*.7+n2(q,r)*.3;h+=.55*math.exp(-(((q-34)/11)**2+((r-16)/7.5)**2))+.3*math.exp(-(((q-48)/5)**2+((r-20)/5)**2))-.75*math.exp(-(((q-24.2)/2.0)**2+((r-11)/6.5)**2))+.35*math.exp(-(((q-20)/3)**2+((r-21)/4)**2));return h
land={(q,r):height(q,r)>.60 for q in range(C) for r in range(Q)}
for q,r in land:
    if dist((q,r),home)<=4 or dist((q,r),york)<=2:land[q,r]=True
nb=lambda q,r:[(q,r-1),(q,r+1)]+([(q-1,r),(q-1,r+1),(q+1,r),(q+1,r+1)] if q%2 else [(q-1,r-1),(q-1,r),(q+1,r-1),(q+1,r)])
def kind(p):
    q,r=p
    if not land[p]: return 'coast' if any(land.get(x) for x in nb(q,r)) or n4(q,r)>.8 else 'ocean'
    d=dist(p,home);t=n3(q,r)
    if d>3 and (q-home[0]>2) and r<home[1]+2 and n4(q,r)>.66: return 'mountain'
    if d<=2: return 'grass'
    if r<4: return 'snow'
    if r<7: return 'tundra'
    if r>home[1]+1 and t>.56: return 'desert'
    if r>home[1]+1+n4(q,r)*2 and q>home[0]-5 and q<home[0]+7: return 'plains'
    return 'plains' if r>home[1]+2 and t>.40 or t>.66 else 'grass'
def seen(p):
    b=n2(*p)*2.2
    if dist(p,home)<=6+b or dist(p,york)<=2.6+b: return True
    # a scout went east and south, a ship along the west coast
    return any(dist(p,s)<=1.6+b for s in[(38,16),(41,18),(44,19),(47,20),(50,22),(52,19),(27,19),(24,20),(21,21),(18,23),(33,24),(35,26)])
COL=dict(ocean=(44,68,100),coast=(72,112,134),grass=(104,134,66),plains=(166,150,84),desert=(204,178,118),tundra=(142,140,118),snow=(214,222,228),mountain=(98,92,88))
N=dict(America=((52,68,128),(214,218,232),[home,york]),Egypt=((150,132,48),(238,228,190),[thebes]),Greece=((92,136,178),(224,232,238),[athens]))
def owner(p):
    for n,(o,i,c) in N.items():
        for x in c:
            d=dist(p,x)
            if d<=1 or (d==2 and x!=york and (n=='America' or n4(*p)>.42)): return n
# the paper
def blob(s,a): i=Image.fromarray(rng.integers(0,255,(max(2,H//s),max(2,W//s))).astype('uint8')).resize((W,H),Image.BICUBIC);x=np.asarray(i).astype(float);return (x-x.mean())/x.std()*a
y,x=np.mgrid[:H,:W];t=blob(210,.030)+blob(70,.018)+blob(9,.012)+rng.normal(0,.022,(H,W));e=np.minimum(np.minimum(x,W-x),np.minimum(y,H-y));t-=.20*np.exp(-e/110);fib=np.asarray(Image.fromarray(rng.integers(0,255,(H,W//40)).astype('uint8')).resize((W,H),Image.BILINEAR)).astype(float);t+=(fib/255-.5)*.045
img=Image.fromarray((np.array([172,148,104])*(1+t)[...,None]).clip(0,255).astype('uint8'))
ink=Image.new('L',(W,H));d=ImageDraw.Draw(ink)
for i in range(1,8): d.line((W*i/8,40,W*i/8,H-40),fill=46,width=2)
for i in range(1,4): d.line((40,H*i/4,W-40,H*i/4),fill=46,width=2)
def rose(cx,cy,r):
    for k in range(32): a=k*math.pi/16;d.line((cx+r*1.0*math.cos(a),cy+r*math.sin(a),cx+4000*math.cos(a),cy+4000*math.sin(a)),fill=20,width=2) if k%2==0 else None
    for q,w in((1,4),(.93,2),(.60,2)): d.ellipse((cx-r*q,cy-r*q,cx+r*q,cy+r*q),outline=150,width=w)
    for k in range(64): a=k*math.pi/32;d.line((cx+r*.93*math.cos(a),cy+r*.93*math.sin(a),cx+r*math.cos(a),cy+r*math.sin(a)),fill=130,width=2)
    for o,l,w in((math.pi/4,.80,.17),(0,1.22,.20)):
        for k in range(4):
            a=o+k*math.pi/2;tip=(cx+r*l*math.cos(a),cy+r*l*math.sin(a))
            for s,f in((1,175),(-1,70)): b=a+s*math.pi/4;d.polygon([(cx,cy),tip,(cx+r*w*math.cos(b),cy+r*w*math.sin(b))],fill=f,outline=190)
rose(2560,1130,120)
for i in range(40,W-40,34): d.line((i,30,i+20,30),fill=150,width=4);d.line((i,H-30,i+20,H-30),fill=150,width=4)
for i in range(40,H-40,34): d.line((30,i,30,i+20),fill=150,width=4);d.line((W-30,i,W-30,i+20),fill=150,width=4)
img.paste((74,54,32),(0,0),ink.filter(ImageFilter.GaussianBlur(.8)))
# explored land
hexa=lambda q,r,k=1:[(cen(q,r)[0]+R*k*math.cos(a*math.pi/3),cen(q,r)[1]+R*k*math.sin(a*math.pi/3)) for a in range(6)]
S=[p for p in land if seen(p)];m=Image.new('L',(W,H));d=ImageDraw.Draw(m)
for p in S: d.polygon(hexa(*p,1.03),fill=255)
g=m.filter(ImageFilter.GaussianBlur(16));img.paste((52,36,20),(0,0),g.point(lambda v:int(v*.62)));g=m.filter(ImageFilter.MaxFilter(7));img.paste((58,42,26),(0,0),g)
d=ImageDraw.Draw(img)
for p in S:
    c=np.array(COL[kind(p)],float);o=owner(p)
    if o and (land[p]): c=np.array(N[o][0],float)*.84+np.array([150,130,92.])*.14
    c=c*(1+(rng.random()-.5)*.07);v=tuple(int(min(255,a)) for a in c);d.polygon(hexa(*p,1.01),fill=v,outline=tuple(int(a*.80) for a in v))
    if kind(p)=='mountain' and not o: a,b=cen(*p);d.polygon([(a-15,b+11),(a-1,b-14),(a+15,b+11)],fill=(150,146,142));d.polygon([(a-1,b-14),(a+15,b+11),(a+3,b+11)],fill=(74,70,70));d.polygon([(a-1,b-14),(a-6,b-5),(a,b-7),(a+5,b-4)],fill=(232,236,240))
# borders and cities
for p in S:
    o=owner(p)
    if not o or not land[p]: continue
    v=hexa(*p);a,b=cen(*p)
    for i in range(6):
        u,w=v[i],v[(i+1)%6];mx,my=(u[0]+w[0])/2*2-a,(u[1]+w[1])/2*2-b
        n=min(nb(*p),key=lambda z:(cen(*z)[0]-mx)**2+(cen(*z)[1]-my)**2)
        if n not in land or owner(n)!=o or not land[n]: k=.90;d.line([(a+(u[0]-a)*k,b+(u[1]-b)*k),(a+(w[0]-a)*k,b+(w[1]-b)*k)],fill=N[o][1],width=5)
for n,(o,i,cs) in N.items():
    for c in cs: a,b=cen(*c);d.ellipse((a-17,b-17,a+17,b+17),fill=(12,14,20));d.ellipse((a-14,b-14,a+14,b+14),fill=i);d.ellipse((a-6,b-6,a+6,b+6),fill=o)
a=np.asarray(img).astype(float);a*=(1+(blob(6,.012)+rng.normal(0,.012,(H,W))))[...,None];img=Image.fromarray(a.clip(0,255).astype('uint8'))
img.resize((W*3//4,H*3//4),Image.LANCZOS).save(OUT+'world.jpg',quality=90)
# the small map: only as far as you have explored
hx,hy=cen(*home);x0=cen(min(p[0] for p in S),0)[0]-60;x1=cen(max(p[0] for p in S),0)[0]+60;w=x1-x0;h=w*150/308;y0=cen(0,17)[1]-h/2;img.crop((int(x0),int(y0),int(x1),int(y0+h))).resize((616,300),Image.LANCZOS).save(OUT+'world-small.jpg',quality=93)
# what the two views show of it, and the tiles of the usual view, from the measured cameras in fog.py
src=open(L+'/fog.py').read().split('\n');ns=dict(np=np,R3=3**.5);exec('\n'.join(src[src.index(next(l for l in src if l.startswith('cen='))):src.index(next(l for l in src if l.startswith('def dist')))]),ns);ns['P']=lambda t:[((q,r,i),(x,y)) for q,r,i,x,y in t]
views=[]
for l in src:
    if l.startswith('M=fit'):
        exec(l,ns);V=np.linalg.inv(ns['M']);c=ns['cen'](0,-2);o=[]
        for a,b in((0,32),(1600,32),(1600,900),(0,900)): v=V@np.array([a,b,1]);v=v[:2]/v[2];o.append([cen(*home)[0]+(v[0]-c[0])*R,cen(*home)[1]+(v[1]-c[1])*R])
        views.append(o)
        if len(views)==1:
            pic=np.asarray(Image.open(L+'/map.jpg').convert('RGB')).astype(float);f=lambda a,b:dist((a[0]+40,a[1]+40),(b[0]+40,b[1]+40));tiles=[]
            for q in range(-6,7):
                for r in range(-6,6):
                    z=(q,r)
                    if not(f(z,(0,-2))<=3 or f(z,(-1,0))<=2 or f(z,(1,2))<=2) or z==(0,-2): continue
                    a,b=ns['pj'](ns['M'],ns['cen'](q,r))
                    if not(20<a<1580 and 110<b<880): continue
                    k=pic.shape[1]/1600;w_=pic[int((b-22)*k):int((b+22)*k),int((a-34)*k):int((a+34)*k)];m_=w_.mean((0,1));tiles.append([round(a),round(b),'plains' if z==(1,2) else 'grass' if z in((-1,0),(-1,-2),(-3,1),(2,-1)) else 'forest' if z in((-2,-1),(-3,-1),(-3,0),(3,-2),(3,-1)) else 'forest' if w_.mean(2).std()>24 else 'plains' if m_[0]>m_[1]-2 else 'grass',int(f(z,(0,-2))<=2),q,r])
a,b=(cen(*york)[k]-cen(*home)[k] for k in(0,1));views.append([[x+a,y+b] for x,y in views[1]])   # New York, seen like Washington
json.dump(dict(views=views,tiles=tiles,size=[W,H],crop=[x0,y0,w,h],cities={n:cen(*c) for n,c in(('Washington',home),('New York',york),('Thebes',thebes),('Athens',athens))},R=R),open(OUT+'../../data/world.json','w'))
