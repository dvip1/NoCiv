"""Pictures of the victory screens.
    python3 make/victory.py                       art/victory/won.webp, lost.webp: 0 A.D.'s paintings as a night with stars, and as an evening after a defeat
    make/blend.sh make/victory.py -- 40 900       art/victory/wreath.png: a laurel wreath of bronze, our own model"""
import os,sys
D=os.path.dirname(os.path.abspath(__file__));O=D+'/../art/victory/'
try: import bpy
except ImportError: bpy=None
def wreath():
    import random
    src=open(D+'/clock.py').read();head,light=src.split('# --- the case')[0],src[src.index('# --- light'):src.index('cam=bpy')];g=globals();exec(head,g);random.seed(4)
    bronze=mat('bronze','d3a65c',1,.40,vary=.09,bump=.12);old=mat('bronze, dark','a07c44',1,.46,vary=.08,bump=.2);R=72
    def leaf(at,turn,lift,l,w,m):
        """A pointed leaf, arched along its length, with a groove in the middle"""
        v=[];f=[];n=14;k=6
        for i in range(n+1):
            t=i/n;b=w*(sin(pi*t**.82))**.85*(1-.12*t)
            for j in range(-k,k+1): u=j/k;v.append((u*b*K,t*l*K,(3.4*sin(pi*t*.9)-1.9*u*u+.9*min(1,abs(u)*5)-.9)*K))
        q=2*k+1
        for i in range(n):
            for j in range(q-1): a=i*q+j;f.append((a,a+1,a+q+1,a+q))
        me=bpy.data.meshes.new('leaf');me.from_pydata(v,[],f);me.update();o=link(bpy.data.objects.new('leaf',me),m);[setattr(p,'use_smooth',True) for p in me.polygons]
        s=o.modifiers.new('s','SOLIDIFY');s.thickness=.8*K;s=o.modifiers.new('b','SUBSURF');s.levels=s.render_levels=1;o.location=(at[0]*K,at[1]*K,at[2]*K);o.rotation_mode='ZXY';o.rotation_euler=(lift,random.uniform(-.25,.25),turn)
    for side in(-1,1):
        A=[(pi+side*(.05+t/40*2.72)) for t in range(41)];stem=[(R*sin(a),R*cos(a)) for a in A];c=bpy.data.curves.new('stem','CURVE');c.dimensions='3D';c.bevel_depth=1.5*K;s=c.splines.new('POLY');s.points.add(len(stem)-1)
        for i,(p,(x,y)) in enumerate(zip(s.points,stem)): p.co=(x*K,y*K,2*K,1);p.radius=1.25-.8*i/40
        link(bpy.data.objects.new('stem',c),old)
        for i in range(19):
            t=i/18;a=pi+side*(.16+t*2.60);x,y=R*sin(a),R*cos(a);along=math.atan2(-side*cos(a),-side*sin(a))   # the way the branch grows
            size=1.05-.34*t
            for out,z in((.62,1.5),(-.62,1.5),(0,3.6)): leaf((x,y,z),along+out*(1-.25*t)+random.uniform(-.09,.09),.10+random.uniform(-.05,.10)+(.10 if not out else 0),(27 if out else 25)*size,5.3*size,bronze)
            if i%3==1: # berries
                for q in(-1,1): u=bpy.data.meshes.new('b');o=lathe([(2.1*sin(pi*k/12),2.1*cos(pi*k/12)) for k in range(13)],bronze,seg=32);o.location=((x+q*5.4*sin(a)+random.uniform(-1,1))*K,(y+q*5.4*cos(a))*K,5.2*K)
    for i,h in enumerate((-3.2,0,3.2)): # the ribbon that ties both branches
        o=lathe([(4.6+.9*cos(k*2*pi/16),1.6*sin(k*2*pi/16)) for k in range(17)],old,seg=64);o.location=(h*K,-R*K,2*K);o.rotation_euler=(0,pi/2,0)
    exec(light,g);cam=bpy.data.cameras.new('c');cam.type='ORTHO';cam.ortho_scale=206*K;o=bpy.data.objects.new('c',cam);sc.collection.objects.link(o);o.location=(0,0,60);sc.camera=o
    r=sc.render;r.engine='CYCLES';sc.cycles.device='CPU';sc.cycles.samples=SAMPLES;sc.cycles.use_denoising=True;r.film_transparent=True;r.resolution_x=r.resolution_y=SIZE;sc.view_settings.view_transform='AgX';sc.view_settings.look='AgX - Medium High Contrast';sc.view_settings.exposure=.55;r.threads_mode='FIXED';r.threads=int(os.environ.get('THREADS',8));r.filepath=O+'wreath.png';bpy.ops.render.render(write_still=True)
def paintings():
    import numpy as np
    from PIL import Image,ImageDraw,ImageFilter
    B=D+'/../art/painted/background/';W,H=1600,867;rng=np.random.default_rng(7);yy,xx=np.mgrid[:H,:W].astype(float);blur=lambda a,s:np.asarray(Image.fromarray(np.clip(a,0,255).astype('uint8')).filter(ImageFilter.GaussianBlur(s)),float)
    def cover(n,top=0):
        i=Image.open(B+n).convert('RGBA');k=W/i.width;i=i.resize((W,round(i.height*k)),Image.LANCZOS);h=i.height
        c=Image.new('RGBA',(W,H));c.paste(i,(0,H-h));return np.asarray(c,float) if h<H else np.asarray(i.crop((0,h-H,W,h)),float)
    def save(a,n): Image.fromarray(np.clip(a+rng.normal(0,1.6,a.shape),0,255).astype('uint8')).save(O+n,quality=90)
    lerp=lambda t,*stops:np.stack([np.interp(t,[s[0] for s in stops],[s[1][c] for s in stops]) for c in range(3)],-1)
    def clouds(seed,sx,sy):
        a=np.zeros((H,W));r=np.random.default_rng(seed)
        for o in range(5): k=2**o;n=r.random((max(2,int(H/sy*k)+2),max(2,int(W/sx*k)+2)))*255;a+=np.asarray(Image.fromarray(n.astype('uint8')).resize((W,H),Image.BICUBIC),float)/255/k
        a-=a.min();return a/a.max()
    # --- won: the mountains of the painting at night, without the temple. A ship leaves for the stars
    p=Image.open(B+'Greek hill with a temple.webp').convert('RGB');k=1.0;p=p.resize((W,800),Image.LANCZOS);g=np.zeros((H,W,3));g[H-800:]=np.asarray(p,float);g[:H-800]=g[H-800]
    light=g.mean(2);grey=light[...,None]
    sky=lerp(yy/H,(0,(6,10,24)),(.30,(14,26,54)),(.47,(44,62,96)),(.56,(150,112,96)),(.62,(206,140,86)))
    band=np.exp(-((yy-(120+.16*xx))/95)**2);mist=clouds(3,420,160);sky+=band[...,None]*(mist[...,None]**2)*np.array([46,50,70])
    st=np.zeros((H,W))
    for _ in range(1500):
        x,y=rng.integers(2,W-2),int(rng.random()**1.25*H*.55);b=rng.random()**9*225+30;st[y,x]=max(st[y,x],b)
        if b>150: st[y-1:y+2,x-1:x+2]=np.maximum(st[y-1:y+2,x-1:x+2],b*.42)
    sky+=(st+blur(st*2.2,1.6)*.9)[...,None]*np.array([.95,.98,1.05])*np.clip(1.15-yy/H*1.9,0,1)[...,None]
    fy,fx=np.meshgrid(np.fft.fftfreq(H),np.fft.rfftfreq(W),indexing='ij');soft=lambda a,s:np.fft.irfft2(np.fft.rfft2(a)*np.exp(-2*(np.pi*s)**2*(fx*fx+fy*fy)),(H,W)).clip(0)   # a soft light without steps
    # the ship: it has just left the ground, on a column of fire and smoke that the wind bends a little
    BX,BY,TX,TY=628,384,742,112;t=np.clip((BY-yy)/(BY-TY),0,1);mx=BX+(TX-BX)*t**1.7;puff=clouds(11,150,110);fine=clouds(12,46,40);inside=(yy<BY+30)&(yy>TY)
    wide=6+26*(1-t)**1.25+(puff-.5)*46*(1-t)**.9+(fine-.5)*16*(1-t)**.6;d=np.abs(xx-mx)/np.maximum(wide,2.5);smoke=np.clip(1.25-d,0,1)**.8*inside*(.55+.45*(1-t))
    lit=np.clip((mx-xx)/np.maximum(wide,3)*.5+.5,0,1);warm=np.exp(-(1-t)*2.6)+.55*np.exp(-t*5);c=np.array([62,66,88])*(.55+.75*fine[...,None])+np.array([210,140,78])*(warm*(.45+.55*puff))[...,None]+np.array([20,18,20])*lit[...,None]
    sky=sky*(1-(smoke*.92)[...,None])+c*(smoke*.92)[...,None]
    fire=np.exp(-(((xx-mx)/(3.2+3*(1-np.abs(t-.97)*7).clip(0,1)))**2))*np.clip((t-.70)/.28,0,1)*(yy>TY);sky+=fire[...,None]*np.array([330,250,150])
    core=np.zeros((H,W));core[TY-3:TY+5,TX-3:TX+4]=255;glow=soft(core,3)*2.4+soft(core,14)*10+soft(core,60)*60;sky+=glow[...,None]*np.array([1.0,.80,.54])
    foot=np.exp(-(((xx-BX)/230)**2+((yy-BY)/120)**2));sky+=foot[...,None]*np.array([120,74,36])
    ship=Image.new('L',(W*4,H*4));q=ImageDraw.Draw(ship);X=lambda l:[((TX+a)*4,(TY+b)*4) for a,b in l];q.polygon(X([(0,-40),(3.2,-32),(4.4,-22),(4.4,-2),(8.5,4),(8.5,8),(3,4),(-3,4),(-8.5,8),(-8.5,4),(-4.4,-2),(-4.4,-22),(-3.2,-32)]),fill=255)
    ship=np.asarray(ship.rotate(-10,Image.BICUBIC,center=(TX*4,TY*4)).resize((W,H),Image.LANCZOS),float)/255;side=np.clip((xx-TX+6)/12,0,1);sky=sky*(1-ship[...,None])+(np.array([226,222,214])*(1-.62*side[...,None])+np.array([60,34,14])*np.clip((yy-TY+22)/26,0,1)[...,None])*ship[...,None]
    # where the painting's sky ends: the mountains are darker and bluer than the sky
    line=[(0,320),(150,274),(210,263),(280,290),(330,290),(420,253),(470,280),(520,301),(600,316),(690,322),(752,322),(772,290),(790,244),(840,244),(900,262),(960,300),(1010,322),(1060,332),(1130,320),(1200,308),(1235,312),(1290,335),(1340,370),(1400,394),(1440,386),(1490,378),(1506,340),(1518,330),(1530,340),(1542,376),(1600,345)]
    ridge=np.interp(np.arange(W),*zip(*line))+67
    i=Image.new('L',(W*2,H*2));ImageDraw.Draw(i).polygon([(0,H*2)]+[(x*2,(y+67)*2) for x,y in line]+[(W*2,H*2)],fill=255);m=np.asarray(i.resize((W,H),Image.LANCZOS),float);near=np.exp(-((np.arange(W)-665)/110.)**4)[None,:];m=(blur(m,.7)*near+blur(m,3)*(1-near))/255
    ground=(g*.34+grey*np.array([.02,.05,.14]))*np.array([.62,.74,1.05]);far=np.clip((yy-ridge[None,:])/210,0,1);ground=ground*(.55+.45*far)[...,None]*.9
    rim=np.exp(-((yy-ridge[None,:]-6)/9)**2)*np.exp(-((xx-560)/300)**2);ground+=rim[...,None]*np.array([110,70,34])*.5
    lamp=np.zeros((H,W))   # the launch site: a tower beside the smoke, and lamps in the valley
    t=Image.new('L',(W*4,H*4));q=ImageDraw.Draw(t);x0,y0,h=BX+92,BY+14,84
    for u in(-7,7): q.line([(x0+u)*4,(y0-h)*4,(x0+u*1.5)*4,(y0+10)*4],fill=255,width=8)
    for k in range(9): a,b=y0-h+k*11.4,y0-h+(k+1)*11.4;q.line([(x0-7)*4,a*4,(x0+7)*4,b*4],fill=255,width=4);q.line([(x0+7)*4,a*4,(x0-7)*4,b*4],fill=255,width=4)
    q.line([(x0-46)*4,(y0-h+20)*4,x0*4,(y0-h+20)*4],fill=255,width=8);t=np.asarray(t.resize((W,H),Image.LANCZOS),float)/255*.94;sky=sky*(1-t[...,None])+np.array([20,16,20])*t[...,None]
    for x,y,b in((x0,y0-h-3,255),(505,470,150),(530,482,170),(566,476,130),(700,470,170),(738,482,140),(782,476,160),(850,492,110),(470,496,120)): lamp[y-1:y+1,x-1:x+1]=b
    ground+=(lamp+soft(lamp,2)*4+soft(lamp,9)*10)[...,None]*np.array([1,.74,.42]);sky+=(soft(lamp*(yy<y0-60),2)*5)[...,None]*np.array([1,.3,.2])
    glowing=np.exp(-(((xx-BX)/260)**2+((yy-ridge[None,:]-20)/70)**2));ground+=(grey*glowing[...,None])*np.array([.62,.40,.22])
    a=sky*(1-m[...,None])+ground*m[...,None]
    base=np.zeros((H,W))   # the clouds it leaves behind, over the top of the hill
    for x,y,rx,ry in((BX-64,BY+14,104,40),(BX+62,BY+16,112,42),(BX,BY+2,74,52),(BX-128,BY+26,70,24),(BX+138,BY+28,76,24)): base=np.maximum(base,np.clip(1.2-np.hypot((xx-x)/(rx*(.62+.7*puff)),(yy-y)/(ry*(.62+.75*fine))),0,1)**.75)
    k=(base*.97)[...,None];near=np.exp(-np.hypot((xx-BX)/95,(yy-BY)/60));a=a*(1-k)+(np.array([66,60,74])*(.42+.85*fine[...,None])+np.array([226,140,70])*(near*(.4+.75*puff))[...,None])*k
    a*=(1-.42*np.clip(np.hypot((xx-W/2)/W,(yy-H*.45)/H)*1.35-.45,0,1))[...,None];save(a,'won.webp')
    # --- lost: the walls after the siege, in the last light, with smoke
    Z=os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))+'/assets_staging/0ad_repo/binaries/data/mods/public/art/textures/ui/pregame/backgrounds/carthage1_'
    read=lambda n:np.asarray(Image.open(Z+n+'.png').convert('RGBA').resize((1734,867),Image.LANCZOS).crop((134,0,1734,867)),float)
    sky,wall=read('1')[...,:3],read('2');tone=sky.mean(2)/255;tone=np.clip((tone-.45)/.5,0,1)
    sky=lerp(yy/H,(0,(52,24,26)),(.25,(150,58,36)),(.45,(236,134,62)),(.60,(255,190,104)))*(.30+.80*tone)[...,None]
    sm=clouds(5,220,360)*np.exp(-((xx-900-.55*(470-yy))/(60+.35*np.clip(470-yy,0,900)))**2)*np.clip((480-yy)/120,0,1);sm=np.clip(sm*1.9-.25,0,1)*.86;sky=sky*(1-sm)[...,None]+np.array([30,20,20])*sm[...,None]
    al=wall[...,3:]/255;rgb=wall[...,:3];gy=rgb.mean(2,keepdims=True);ink=rgb*.55+gy*.45;ground=(ink/255)**1.5*255*np.array([.66,.40,.31])
    a=sky*(1-al)+ground*al;haze=(np.exp(-((yy-470)/90)**2)*np.exp(-((xx-520)/420)**2)*.30)[...,None];a=a*(1-haze)+np.array([240,140,70])*haze
    a*=(1-.60*np.clip(np.hypot((xx-W/2)/W,(yy-H*.45)/H)*1.4-.40,0,1))[...,None];save(a,'lost.webp')
wreath() if bpy else paintings()
