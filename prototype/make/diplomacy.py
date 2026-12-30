"""The banner of an empire or a city-state: a hanging cloth with its sign, a woven border, fringe, cords and a brass pole.
    make/blend.sh make/diplomacy.py -- banner Egypt 8a7a1f f0f2f4            one banner -> art/diplomacy/banner-egypt.webp
    make/blend.sh make/diplomacy.py -- scales                               the pair of scales in three parts, so that the page can let it swing
    make/blend.sh make/diplomacy.py -- goods [purse tusks …]                what lies on the scales, all or only those named
    make/blend.sh make/diplomacy.py -- banner Geneva 2c313c 86a6f0 citystate/Religious   a city-state: the sign of its kind (art/flat/citystate), a plain cloth with two tails
    SAMPLES=24 in front for a quick look. Colours: the cloth, then the sign.
The cloth is first drawn flat (colour, height of the threads), then hung up and left to fall into folds by itself, then lit as in pieces.py.
Sizes are points on the screen, pictures have twice as many pixels."""
import os,sys,math
D=os.path.dirname(os.path.abspath(__file__));A=sys.argv[sys.argv.index('--')+1:] if '--' in sys.argv else sys.argv[1:]
CW,CH=252,478                      # the cloth, with the longest tip
STATE=lambda sign:sign=='CityState' or sign.startswith('citystate/')
def bottom(x,state):
    """Where the cloth ends at x: three lappets, or two tails for a city-state"""
    s=abs(x-CW/2)
    if state: return 398+70*(s/(CW/2))**1.15
    if s<54: q=s/54;return 398+30*math.sqrt(1-q*q)+44*(1-q)**1.6
    q=(s-54)/(CW/2-54);return 398+42*math.sin(q*math.pi/2)**.75
# ---------------------------------------------------------------- the cloth, drawn flat
def draw(sign,cloth,ink,out):
    import numpy as np
    from PIL import Image
    sys.path.insert(0,D);from relief import edt,blur
    S=4;w,h=CW*S,CH*S;yy,xx=np.mgrid[:h,:w]/S;rnd=np.random.default_rng(7);state=STATE(sign)
    col=lambda c:(np.array([int(c[i:i+2],16) for i in(0,2,4)])/255.)**2.2
    noise=lambda s:(lambda a:(a-a.mean())/a.std())(np.array(Image.fromarray((rnd.random((max(3,int(h/S/s)),max(3,int(w/S/s))))*255).astype('uint8')).resize((w,h),Image.BICUBIC),float))
    edge=np.array([bottom((i+.5)/S,state) for i in range(w)]);inside=yy<edge[None,:];pad=np.pad(inside,40)[:, :];d=edt(pad,120)[40:-40,40:-40]/S   # how far from the edge of the cloth
    # ground: velvet with a woven lattice, tone on tone
    base=col(cloth);c=np.ones((h,w,3))*base;z=np.zeros((h,w))
    a=(xx-CW/2)/17;b=(yy-190)/25;u=np.abs(((a+b)%2)-1);v=np.abs(((a-b)%2)-1);line=np.exp(-((np.minimum(u,v))/.075)**2);dot=np.exp(-(((np.abs(((a+1)%2)-1))**2+(np.abs(((b+0)%2)-1))**2)/.035))+np.exp(-(((np.abs((a%2)-1))**2+(np.abs(((b+1)%2)-1))**2)/.035))
    pat=np.clip(line*.8+dot,0,1);c*=(1+.17*pat)[...,None];z+=.25*pat
    # the sign: satin stitch in thread, padded, with a cord laid round it
    own=f'{D}/../art/start/sign/{sign}.webp';m=Image.open(own if os.path.exists(own) else f'{D}/../art/flat/{sign if "/" in sign else "nation/"+sign}.webp').convert('RGBA').split()[-1];m=m.crop(m.getbbox());k=min(164/m.width,176/m.height)*S;m=m.resize((round(m.width*k),round(m.height*k)),Image.LANCZOS);g=Image.new('L',(w,h));g.paste(m,(round(w/2-m.width/2),round((188 if not state else 180)*S-m.height/2)));g=blur(np.array(g)/255.,1.6);g=np.clip((g-.5)*3+.5,0,1)
    ds=edt(g>.5,40)/S;do=edt(g<=.5,24)/S;stitch=.5+.5*np.sin((xx*.94+yy*.34)*2*np.pi/1.35+noise(9)*.5);long=noise(1.2)
    t=col(ink)*(.80+.16*stitch+.05*long)[...,None];cord=np.clip(1-np.abs(do-1.3)/1.2,0,1)*(g<.5);tw=.5+.5*np.sin((xx+yy*.7)*2*np.pi/2.6)
    c=c*(1-g[...,None])+t*g[...,None];c=c*(1-(cord>.15)[...,None])+(base*.30)[None,None]*(cord>.15)[...,None]*(.7+.6*tw)[...,None]
    z+=g*(1.5*np.sqrt(np.clip(ds/5,0,1))+.22*stitch)+.7*cord*(.6+.4*tw);c*=(1-.35*np.clip(1-do/5,0,1)*(g<.5))[...,None]
    # the border: a braid of old gold thread, and a thin cord inside it
    br=np.clip((d-3)*3,0,1)*np.clip((17-d)*3,0,1);p=(xx+yy)*2*np.pi/7.2;q=(xx-yy)*2*np.pi/7.2;over=np.sin(p)*np.sin(q);thread=.5+.5*np.sin(np.where(over>0,xx+yy,xx-yy)*2*np.pi/1.5)
    gold=col('bd9c58');rim=np.exp(-((d-4)/.9)**2)+np.exp(-((d-16)/.9)**2);tb=gold*(.52+.34*np.abs(over)+.2*thread+.3*rim)[...,None];tb=tb*(1-.55*np.exp(-((d-10)/2.1)**2)*(over>0))[...,None]+base*.55*np.exp(-((d-10)/2.1)**2)[...,None]*(over>0)[...,None]
    c=c*(1-br[...,None])+tb*br[...,None];z+=br*(.9+.35*np.abs(over)+.18*thread+.4*rim);thin=np.clip(1-np.abs(d-22.5)/1.1,0,1);c=c*(1-(thin>.1)[...,None])+gold*(.6+.4*tw)[...,None]*(thin>.1)[...,None];z+=.5*thin*(.6+.4*tw)
    # age: paler where it was touched and lit, darker at the foot, a few stains
    wear=noise(34)*.5+noise(11)*.3+noise(3)*.12;c=c*(1+.07*np.clip(wear,-1.6,1.6))[...,None];grey=c.mean(2,keepdims=True);f=np.clip(.15+.04*wear,0,.35)[...,None];c=c*(1-f)+(grey*1.15+.008)*f
    c*=(1.04-.20*np.clip((yy-250)/230,0,1)**1.5)[...,None];st=np.clip(noise(60)*.6+noise(20)*.4-1.5,0,1);c*=(1-.28*st)[...,None];z+=.10*np.sin(xx*2*np.pi/.9)*np.sin(yy*2*np.pi/.9)
    rgb=(np.clip(c,0,1)**(1/2.2)*255).astype('uint8');Image.fromarray(np.dstack([rgb,(np.clip((d-.2)*4,0,1)*255).astype('uint8')])).save(out+'-colour.png');Image.fromarray((np.clip(z/3.2,0,1)*65535).astype('uint16')).save(out+'-height.png')
if __name__=='__main__' and A and A[0]=='draw': draw(*A[1:]);sys.exit()
# ---------------------------------------------------------------- Blender from here on
import bpy,subprocess,tempfile,random
SAMPLES=int(os.environ.get('SAMPLES',32));src=open(D+'/clock.py').read();keep=sys.argv;sys.argv=['x'];L0=src.split('# --- the case')[0].replace("os.path.dirname(os.path.abspath(__file__))",repr(D));ARGS=A;exec(L0);A=ARGS;sys.argv=keep;SAMPLES=int(os.environ.get('SAMPLES',32))
LIGHT=src[src.index('# --- light'):src.index('cam=bpy')].replace('26,1500','90,21000').replace('(-7,9,30)','(-18,30,60)').replace('(-13,17,17),9,2700','(-85,52,44),30,128000').replace("(17,-5,12),7,420","(60,-20,40),30,9000").replace("(-2,-20,9),16,330","(-2,-80,30),60,6000")
OUT=D+'/../art/diplomacy/';T=tempfile.mkdtemp()
BRIGHT=LIGHT+'\nk=lamp((0,70,-90),130,90000,(1,.96,.88),60);k=lamp((-10,30,95),60,22000,(1,.97,.92),40)\n'   # brass mirrors what is behind and above it
def shoot(out,w,h,scale=2,light=LIGHT,at=(0,0)):
    exec(light,globals());cam=bpy.data.cameras.new('c');cam.type='ORTHO';cam.ortho_scale=max(w,h)*K;o=bpy.data.objects.new('c',cam);sc.collection.objects.link(o);o.location=(at[0]*K,at[1]*K,90);sc.camera=o
    r=sc.render;r.engine='CYCLES';sc.cycles.samples=SAMPLES;sc.cycles.use_denoising=True;r.film_transparent=True;r.resolution_x=int(w*scale);r.resolution_y=int(h*scale);sc.view_settings.view_transform='AgX';sc.view_settings.look='AgX - Medium High Contrast'
    sc.cycles.device='CPU';r.threads_mode='FIXED';r.threads=int(os.environ.get('THREADS',8));r.filepath=T+'/x.png';bpy.ops.render.render(write_still=True)
    subprocess.run(['python3','-c',f"from PIL import Image;Image.open('{T}/x.png').save('{out}',quality=92,method=6)"],check=True)
def tube(points,m,r,name='t',taper=None):
    c=bpy.data.curves.new(name,'CURVE');c.dimensions='3D';c.bevel_depth=r*K;c.bevel_resolution=2;s=c.splines.new('POLY');s.points.add(len(points)-1)
    for i,(p,q) in enumerate(zip(s.points,points)):
        p.co=(q[0]*K,q[1]*K,q[2]*K,1)
        if taper: p.radius=taper(i/(len(points)-1))
    c.use_fill_caps=True;return link(bpy.data.objects.new(name,c),m)
def spin(prof,m,at,axis='y'):
    """A turned piece: (radius, along). axis x: along the pole, y: hanging down"""
    o=lathe(prof,m,seg=96);o.location=[v*K for v in at];o.rotation_euler=(0,rad(90),0) if axis=='x' else (rad(-90),0,0) if axis=='y' else (0,0,0);return o
def thread(name,colour,twist=0):
    """Matt thread, with the turns of a twisted cord"""
    m=mat(name,colour,0,.75,vary=.05,bump=.4);b=m.node_tree.nodes['Principled BSDF'];b.inputs['Sheen Weight'].default_value=.35;return m
def banner(name,cloth='23262c',ink='ffffff',sign=None):
    """'Pole' is a pole without a cloth, for those you haven't met"""
    bare=name=='Pole';sign='CityState' if bare else sign or name;state=STATE(sign);random.seed(name);f=T+'/cloth';subprocess.run(['python3',D+'/diplomacy.py','draw',sign,cloth,ink,f],check=True)
    TOP=231;NX,NY=126,243;U=100.   # y of the cloth's upper edge; the fall is worked out in units of 100 points
    pins=[0,.25,.5,.75,1];v=[];fa=[]
    for j in range(NY+1):
        for i in range(NX+1): x=i/NX;y=j/NY;v.append(((x-.5)*CW/U,-y*CH/U,.004*math.sin(x*23+y*3)+.003*math.sin(x*51)))
    for j in range(NY):
        for i in range(NX): a=j*(NX+1)+i;fa.append((a,a+NX+1,a+NX+2,a+1))
    me=bpy.data.meshes.new('cloth');me.from_pydata(v,[],fa);uv=me.uv_layers.new()
    for l in me.loops: i=l.vertex_index;uv.data[l.index].uv=((i%(NX+1))/NX,1-(i//(NX+1))/NY)
    o=bpy.data.objects.new('cloth',me);sc.collection.objects.link(o);g=o.vertex_groups.new(name='pin');g.add([i for i in range(NX+1) if min(abs(i/NX-p) for p in pins)<.045],1,'REPLACE')
    sc.gravity=(0,-9.81,0);q=o.modifiers.new('c','CLOTH');s=q.settings;s.quality=8;s.mass=.35;s.tension_stiffness=s.compression_stiffness=22;s.shear_stiffness=9;s.bending_stiffness=.9;s.tension_damping=s.compression_damping=12;s.air_damping=2.5;s.vertex_group_mass='pin';s.shrink_min=-.045;q.collision_settings.use_collision=False
    wind=bpy.data.objects.new('w',None);sc.collection.objects.link(wind);sc.frame_end=70
    fall=D+'/tex/cloth-fall.npy'   # worked out once, then kept. Delete the file to do it again
    if not os.path.exists(fall):
        for n in range(1,61): sc.frame_set(n)
        ev=o.evaluated_get(bpy.context.evaluated_depsgraph_get());np.save(fall,np.array([tuple(p.co) for p in ev.data.vertices],'float32'))
    co=np.load(fall);o.modifiers.clear();flip=-1 if random.random()<.5 else 1;ph=[random.uniform(0,6.28) for _ in range(4)]
    for i,(p,q3) in enumerate(zip(me.vertices,co)):   # and long soft folds that open towards the foot, for every banner a little different
        x=(i%(NX+1))/NX;y=(i//(NX+1))/NY;a=y**.7;w1=math.sin(x*15.5+ph[0]+.9*math.sin(y*2.1+ph[1]));w2=math.sin(x*27+ph[2]-1.1*y);w3=math.sin(x*6.2+ph[3]+y*1.2);z=a*(4.9*w1+2.2*w2*(.4+.6*y)+3.2*w3)
        p.co=((q3[0]*U*(1-.022*y)+a*.9*math.cos(x*15.5+ph[0]))*K,(q3[1]*U+TOP-1.6*y*w1)*K,(q3[2]*U+z)*K)
    for p in me.polygons:p.use_smooth=True
    at=lambda x,y:(lambda i,j:tuple(c/K for c in me.vertices[min(NY,max(0,round(j)))*(NX+1)+min(NX,max(0,round(i)))].co))(x/CW*NX,y/CH*NY)
    # the cloth itself
    m=bpy.data.materials.new('velvet');m.use_nodes=True;n=m.node_tree.nodes;l=m.node_tree.links;b=n['Principled BSDF'];t=n.new('ShaderNodeTexImage');t.image=bpy.data.images.load(f+'-colour.png');l.new(t.outputs[0],b.inputs['Base Color']);l.new(t.outputs[1],b.inputs['Alpha']);h=n.new('ShaderNodeTexImage');h.image=bpy.data.images.load(f+'-height.png');h.image.colorspace_settings.name='Non-Color'
    bp=n.new('ShaderNodeBump');bp.inputs['Strength'].default_value=1;bp.inputs['Distance'].default_value=.20;l.new(h.outputs[0],bp.inputs['Height']);l.new(bp.outputs[0],b.inputs['Normal']);b.inputs['Roughness'].default_value=.72;b.inputs['Specular IOR Level'].default_value=.25;b.inputs['Sheen Weight'].default_value=.30;b.inputs['Sheen Roughness'].default_value=.45;b.inputs['Sheen Tint'].default_value=lin(cloth);o.data.materials.append(m)
    if bare: bpy.data.objects.remove(o)
    # the pole, its ends, the loops that hold the cloth and the cords
    old=thread('old gold','a08a5a');py=TOP+11;pr=4.6;half=CW/2+9
    spin([(0,-half),(pr,-half),(pr,half),(0,half)],brass,(0,py,2),'x')
    for sx in(-1,1):
        e=[(pr,0),(7.2,.6),(7.6,2),(7.2,3.4),(5,4.4),(4.2,6),(5.4,8),(8.6,11),(9.8,15),(8.6,19),(5.4,22),(3,23.6),(2.6,25),(3.2,26.4),(2.2,28.4),(0,29)];spin([(a,c*sx) for a,c in e][::sx],brass,(sx*half,py,2),'x')
        spin([(pr,-2),(6.6,-1.6),(6.9,0),(6.6,1.6),(pr,2)],brassD,(sx*(half-8),py,2),'x')
    lm=thread('loop',cloth)
    for p in pins if not bare else []:
        x=(p-.5)*(CW-22);c=[]
        for a in [i*math.pi/12 for i in range(-3,16)]: c.append((py+(pr+1.4)*math.sin(a),2+(pr+1.4)*math.cos(a)))
        c=[(TOP-3,at((x+CW/2),2)[2]+1.4)]+c+[(TOP-3,-1.5)];vv=[];ff=[]
        for y,z in c: vv+=[((x-9)*K,y*K,z*K),((x+9)*K,y*K,z*K)]
        for i in range(len(c)-1): ff.append((2*i,2*i+1,2*i+3,2*i+2))
        mm=bpy.data.meshes.new('l');mm.from_pydata(vv,[],ff);lo=link(bpy.data.objects.new('l',mm),lm);so=lo.modifiers.new('s','SOLIDIFY');so.thickness=.9*K
        for q4 in mm.polygons:q4.use_smooth=True
        for e in(-7.6,7.6): tube([(x+e,y,z+.5) for y,z in c],old,.8)
    def rope(p,r,turns=None):
        """Two strands laid round each other"""
        L=sum(math.dist(a,b) for a,b in zip(p,p[1:]));k=max(2,int(L/1.1));pts=[]
        cum=[0]
        for a,b in zip(p,p[1:]): cum.append(cum[-1]+math.dist(a,b))
        for i in range(k+1):
            s=L*i/k;j=min(len(p)-2,max(0,next((j for j in range(len(cum)-1) if cum[j+1]>=s),len(p)-2)));f2=(s-cum[j])/max(1e-6,cum[j+1]-cum[j]);pts.append(tuple(a+(b-a)*f2 for a,b in zip(p[j],p[j+1]))+(s,))
        for ph in(0,math.pi): tube([(x+r*.55*math.cos(s/r*.85+ph),y,zz+r*.55*math.sin(s/r*.85+ph)) for x,y,zz,s in pts],old,r*.62)
    for sx in(-1,1):   # up to the ceiling, and down with a tassel
        x=sx*(half-14);rope([(x,py+4,3),(x*.985,py+30,3),(x*.96,330,3)],1.5);x=sx*(half+5)
        ln=112 if not state else 60;sw=3*sx;p=[(x,py-3,6),(x+sw*.5,py-ln*.5,7),(x+sw*.6,py-ln,7)];rope(p,1.5);tx,ty=p[-1][:2]
        spin([(0,0),(3.4,1),(4.6,4),(4,7.4),(2.6,9),(3,10.4),(4.4,11.4)],old,(tx,ty,7),'y').rotation_euler=(rad(90),0,0)
        for i in range(46):
            a=i*2.4;r=math.sqrt((i+.5)/46)*4;tube([(tx+r*math.cos(a)*.8,ty-9.5,7+r*math.sin(a)*.8),(tx+r*math.cos(a)*1.25,ty-20,7+r*math.sin(a)*1.25),(tx+r*math.cos(a)*1.35+random.uniform(-.6,.6),ty-37+random.uniform(-1.4,1.4),7+r*math.sin(a)*1.3)],old,.62)
    # fringe along the lower edge, two rows of twisted threads
    x=1.
    while x<CW-1 and not bare:
        y=bottom(x,state);px,pyy,pz=at(x,y-2.5);ln=17+random.uniform(-1.1,1.1);sw=random.uniform(-.9,.9);dz=random.uniform(-.5,.9)
        tube([(px,pyy,pz+.6),(px+sw*.3,pyy-ln*.5,pz+dz*.6+.5),(px+sw,pyy-ln,pz+dz)],old,.78,taper=lambda t:1 if t<.9 else 1.15);x+=1.45*max(.32,1/math.sqrt(1+((bottom(min(CW,x+.5),state)-bottom(max(0,x-.5),state)))**2))
    shoot(OUT+f'{"" if bare else "banner-"}{name.lower().replace(" ","-")}.webp',340,600)
def tilt(objects,by=17,about=(0,0)):
    """Seen a little from above"""
    e=bpy.data.objects.new('tilt',None);sc.collection.objects.link(e);e.location=(about[0]*K,about[1]*K,0)
    for o in objects: o.parent=e;o.matrix_parent_inverse=Matrix.Translation(-e.location)
    e.rotation_euler[0]=rad(by)
def clear():
    for o in list(sc.collection.objects): bpy.data.objects.remove(o,do_unlink=True)
def up(prof,m,at=(0,0,0),seg=128,h=None,rings=None,round_=False):
    """Turned, and standing on the table: (radius, height)"""
    if round_: 
        q=[prof[0]]+[tuple(.75*a+.25*b for a,b in zip(prof[i],prof[i+1])) if j==0 else tuple(.25*a+.75*b for a,b in zip(prof[i],prof[i+1])) for i in range(len(prof)-1) for j in(0,1)]+[prof[-1]];prof=[q[0]]+[tuple((.75 if j==0 else .25)*a+(.25 if j==0 else .75)*b for a,b in zip(q[i],q[i+1])) for i in range(len(q)-1) for j in(0,1)]+[q[-1]]
    o=lathe(prof,m,seg=seg,h=h,rings=rings);o.rotation_euler=(rad(-90),0,0);o.location=[v*K for v in at];return o
def scales():
    """stand: 260 x 500, its pivot at 130,64. beam: 680 x 190, pivot at 340,40, its hooks 300 left and right. pan: 330 x 320, hangs from 165,14"""
    # the stand: a foot of walnut and brass, a turned column, an arc of bone for the needle
    up([(96,0),(100,3),(100,9),(96,13),(90,14)],brassD,(0,-404,0));up([(90,12),(92,14),(90,24),(80,29),(40,31),(0,31)],wood,(0,-404,0));up([(44,29),(45,33),(40,37),(27,40),(17,45),(12,54),(10,66),(12,72),(15,75),(12,79),(8.4,84),(7.6,130),(9,182),(13,190),(14,195),(12,200),(8,205),(6.6,250),(6,330),(7,360),(11,366),(12.5,371),(11,376),(7,380),(6.4,412),(9,417),(10,423),(8,429),(4,434),(3,440),(5,446),(5.6,451),(3.6,456),(0,458)],brass,(0,-404,0),seg=160,round_=True)
    arc=[(118*math.sin(a),-118*math.cos(a)) for a in np.linspace(-.42,.42,40)];inn=[(100*math.sin(a),-100*math.cos(a)) for a in np.linspace(.42,-.42,40)];b=mat('bone','d9ceb6',0,.55,vary=.04,bump=.12);flat([arc+inn],brass,9,3,1);flat([[(p[0]*.985,p[1]*.985) for p in arc[2:-2]]+[(p[0]*1.02,p[1]*1.02) for p in inn[2:-2]]],b,11.4,1.2,.3)
    for i in range(-6,7): a=i*.06;q=(104 if i else 101);flat([[(-.5,-115),(.5,-115),(.5,-q),(-.5,-q)]],ink,12.4,.3,.02,turn=a)
    tilt(list(sc.collection.objects));shoot(OUT+'scales-stand.webp',260,500,at=(0,-186),light=BRIGHT);clear()
    # the beam: two swan necks from a boss, and the needle
    top=[(0,17),(26,15),(60,9),(120,7),(190,9),(250,14),(285,13),(300,7)];low=[(303,-3),(292,-4),(280,3),(250,4),(190,-2),(120,-6),(60,-7),(26,-13),(0,-15)]
    def smooth(p):
        o=[]
        for i in range(len(p)-1):
            a,b0,c1,d=p[max(0,i-1)],p[i],p[i+1],p[min(len(p)-1,i+2)]
            for t in np.linspace(0,1,8)[:-1]: o.append(tuple(.5*(2*b0[k]+(c1[k]-a[k])*t+(2*a[k]-5*b0[k]+4*c1[k]-d[k])*t*t+(3*b0[k]-a[k]-3*c1[k]+d[k])*t**3) for k in(0,1)))
        return o+[p[-1]]
    r=smooth(top)+smooth(low);flat([r+[(-x,y) for x,y in r[::-1]][1:-1]],brass,14,7,2)
    for x,rr2 in((0,15),(300,6.4),(-300,6.4)): flat([circ(rr2,80)],brass,18,5,1.6,at=(x,0));flat([circ(rr2*.45,40)],steel,22,2.2,.8,at=(x,0))
    flat([[(-3.4,-12),(3.4,-12),(1.1,-96),(0,-112),(-1.1,-96)]],steel,15,2.4,.7);shoot(OUT+'scales-beam.webp',680,190,at=(0,-55),light=BRIGHT);clear()
    # a pan on three chains
    dish=[(0,0),(60,1.2),(104,6),(134,15),(147,25),(151,29),(153.6,31),(153,33.4),(149.6,33),(146,29.6),(132,19.6),(103,10.4),(60,5),(0,4)];up(dish,brass,(0,-292,0),seg=240,round_=True)
    def chain(a,b):
        n=round(math.dist(a,b)/5.6);v=Vector(b)-Vector(a)
        for i in range(n):
            c=bpy.data.curves.new('k','CURVE');c.dimensions='3D';c.bevel_depth=.72*K;c.bevel_resolution=1;s=c.splines.new('POLY');s.points.add(13);s.use_cyclic_u=True
            for j,p in enumerate(s.points): t=j*2*pi/14;p.co=(1.9*cos(t)*K,3.7*sin(t)*K,0,1)
            o=link(bpy.data.objects.new('k',c),brassD);o.location=(Vector(a)+v*(i+.5)/n)*K;q=v.to_track_quat('Y','Z');o.rotation_mode='QUATERNION';from mathutils import Quaternion;o.rotation_quaternion=q@Quaternion((0,1,0),rad(90*(i%2)+20))
    for a in(rad(97),rad(-97),rad(180)): x,zz=150*sin(a),150*cos(a);chain((x*.05,-24,zz*.05),(x,-260,zz));up([(0,0),(3,1),(3.4,4),(2,6),(0,6.4)],brass,(x,-263,zz),seg=32)
    up([(0,-22),(5,-21),(9,-17),(9.6,-14),(5,-10),(2.4,-7),(2.2,-3),(0,-3)],brass,(0,-6,0),seg=64);wire(circ(5,40,(0,-3)),steel,0,1.5);tilt(list(sc.collection.objects));shoot(OUT+'scales-pan.webp',330,320,at=(0,-146),light=BRIGHT)
# ---------------------------------------------------------------- what lies on the scales. Each stands on y=0 and is seen from the same height as the pans
def coin(x,y,z,lean=(0,0),turn=0,r=13):
    if 'coin face' not in bpy.data.materials:
        m=mat('coin face','d9a945',1,.36,vary=.05);n=m.node_tree.nodes;l=m.node_tree.links;t=n.new('ShaderNodeTexImage');t.image=bpy.data.images.load(D+'/../art/goods/gold.png');b=n['Principled BSDF'];l.new(t.outputs[0],b.inputs['Base Color']);b.inputs['Metallic'].default_value=.75;g=n.new('ShaderNodeBump');g.inputs['Strength'].default_value=.6;g.inputs['Distance'].default_value=.05;l.new(t.outputs[0],g.inputs['Height']);l.new(g.outputs[0],b.inputs['Normal']);mat('coin side','b98a34',1,.42,vary=.08,bump=.3)
    e=up([(r-.3,0),(r,.5),(r,2.3),(r-.6,2.8),(r-1.6,2.7)],bpy.data.materials['coin side'],(x,y,z),seg=48);v=[(0,0,2.6*K)]+[((r-1)*K*sin(i*2*pi/48),(r-1)*K*cos(i*2*pi/48),2.62*K) for i in range(48)];me=bpy.data.meshes.new('c');me.from_pydata(v,[],[(0,(i+1)%48+1,i+1) for i in range(48)]);u=me.uv_layers.new()
    for q in me.loops: c=v[q.vertex_index];u.data[q.index].uv=(.5+c[0]/K/r*.46,.5+c[1]/K/r*.46)
    f=link(bpy.data.objects.new('c',me),bpy.data.materials['coin face']);f.location=e.location;e.rotation_mode=f.rotation_mode='ZXY';e.rotation_euler=f.rotation_euler=(rad(-90)+lean[0],lean[1],turn)
def coins(stacks,loose,seed=3):
    random.seed(seed)
    for x,z,n in stacks:
        for i in range(n): coin(x+random.uniform(-.9,.9),i*2.75,z+random.uniform(-.9,.9),turn=random.uniform(0,6))
    for x,z in loose: coin(x,0,z,turn=random.uniform(0,6),lean=(random.uniform(-.05,.05),0))
def parchment(): return mat('parchment','c9b487',0,.8,vary=.07,bump=.5)
def G_coins1(): coins([(-16,-6,6),(14,-10,9)],[(2,18),(30,16),(-30,18)])
def G_coins2(): coins([(-34,-14,12),(-6,-20,17),(23,-14,10),(-20,10,7),(10,10,9),(38,8,4)],[(-44,20),(30,30),(-4,34)])
def G_coins3(): coins([(-52,-18,14),(-25,-26,21),(3,-28,26),(31,-24,19),(57,-14,11),(-39,6,12),(-11,2,17),(17,2,15),(44,8,8),(-24,28,5),(4,30,8)],[(32,34),(-50,32),(62,22)])
def G_purse():
    m=mat('purse','6b3f22',0,.6,bump=.8,vary=.08);b=[(0,0),(26,.5),(38,6),(43,18),(40,32),(30,46),(18,55),(11.5,60),(10.5,63),(13,68),(19,75),(23,80),(20,78),(10,68)]
    d=np.linspace(0,1,len(b));q=np.linspace(0,1,120);pr=list(zip(np.interp(q,d,[p[0] for p in b]),np.interp(q,d,[p[1] for p in b])));k=np.ones(9)/9;pr=[(max(.01,a),c) for a,c in zip(np.convolve(np.pad([p[0] for p in pr],4,'edge'),k,'valid'),np.convolve(np.pad([p[1] for p in pr],4,'edge'),k,'valid'))]
    v=[];f=[];n=len(pr);S=180
    for j in range(S):
        t=j*2*pi/S
        for r,z in pr: g=min(1,max(0,(z-22)/40));w=1+g*(.13*sin(11*t+1)+.06*sin(19*t))+.03*sin(3*t+z*.05);v.append((r*w*sin(t)*K,z*K,r*w*cos(t)*K))
    for j in range(S):
        for i in range(n-1): a=j*n+i;c=((j+1)%S)*n+i;f.append((a,c,c+1,a+1))
    me=bpy.data.meshes.new('p');me.from_pydata(v,[],f);link(bpy.data.objects.new('p',me),m)
    for p in me.polygons:p.use_smooth=True
    old=thread('cord','a08a5a')
    for i in range(3): tube([(12.4*sin(t),60.5+i*2.1,12.4*cos(t)) for t in np.linspace(0,2*pi,40)],old,1.2)
    tube([(3,61,13),(9,50,24),(14,34,41),(13,22,46)],old,1.1);tube([(-2,61,13),(-6,52,22),(-9,40,37)],old,1.1);coins([],[(48,20),(34,40),(-46,26)],5);coins([(58,2,3)],[],6)
def G_tusks():
    m=mat('ivory','e3d6b8',0,.34,vary=.06,bump=.08,coat=.3);core=mat('root','6d5a40',0,.8)
    for x0,y0,z0,s,h in((-62,8,8,1,78),(-46,8,-14,1,62),(60,8,24,-1,48)):
        p=[(x0+s*118*t,y0+h*t*t*.9,z0-10*sin(t*3)) for t in np.linspace(0,1,40)];tube(p,m,9.4,taper=lambda t:max(.04,(1-t)**.62));tube([p[0],(p[0][0]+s*.4,p[0][1],p[0][2])],core,7)
        for t in(3,5): q=p[t];tube([(q[0]+9.6*.9*cos(a)*0,q[1]+9.0*(1-t/39)**.62*cos(a),q[2]+9.0*(1-t/39)**.62*sin(a)) for a in np.linspace(0,2*pi,24)],core,.35)
def G_horseshoe(pair=True):
    iron=mat('iron','5b5f66',1,.5,vary=.12,bump=.5)
    def shoe(at,turn,lean):
        o=[];i=[]
        for a in np.linspace(-2.45,2.45,60): w=1+.10*cos(a);o.append((34*sin(a)*.93,38*cos(a)*w));i.append((21*sin(a)*.93,25*cos(a)*w))
        holes=[circ(1.7,12,(28*sin(a)*.93,32*cos(a)*(1+.1*cos(a)))) for a in(-1.7,-1.2,-.7,.7,1.2,1.7)];e=flat([o+i[::-1]]+holes,iron,0,6,1.6);e.rotation_euler=(rad(lean),0,rad(turn));e.location=[v*K for v in at]
    if pair: shoe((-30,9,-4),24,-78);shoe((30,16,8),-28,-66)
    else: shoe((0,10,0),18,-74)
def G_horseshoe1(): G_horseshoe(False)
def G_copper():
    """Small bars as they come out of the mould"""
    random.seed(4);m=mat('copper','b4683f',1,.40,vary=.16,bump=.45)
    def bar(x,y,z,turn):
        a,b,h=13,33,14;v=[(sx*(a-(3.4 if t else 0))*K,(h if t else 0)*K,sz*(b-(4.5 if t else 0))*K) for t in(0,1) for sx,sz in((-1,-1),(1,-1),(1,1),(-1,1))]
        me=bpy.data.meshes.new('b');me.from_pydata(v,[],[(0,1,2,3),(7,6,5,4),(4,5,1,0),(5,6,2,1),(6,7,3,2),(7,4,0,3)]);o=link(bpy.data.objects.new('b',me),m);q=o.modifiers.new('b','BEVEL');q.width=1.8*K;q.segments=4;o.location=(x*K,y*K,z*K);o.rotation_euler=(0,rad(turn),0)
        for g in me.polygons:g.use_smooth=True
    for x,y,z,t in((-34,0,0,3),(-3,0,2,-2),(29,0,-1,4),(-17,14.4,0,-3),(14,14.4,1,5),(-2,28.8,0,78)): bar(x,y,z,t)
def G_salt():
    """A wooden bowl with a heap of salt"""
    from mathutils import noise
    random.seed(8);up([(0,0),(24,0),(26,3),(38,10),(47,21),(50,31),(50.6,33),(48.6,34),(46,31),(36,18),(0,12)],wood,seg=160,round_=True);m=mat('salt','e4e0d6',0,.62,vary=.03,bump=.7);S,N=160,60;v=[];f=[]
    for j in range(S):
        t=j*2*pi/S
        for i in range(N): q=i/(N-1);x=46*q;h=27+32*(1-q)**1.15*(1-.25*(1-q)**3);n=noise.noise((x*sin(t)*.11,x*cos(t)*.11,3))*3.2*q+noise.noise((x*sin(t)*.5,x*cos(t)*.5,9))*1.0;v.append((x*sin(t)*K,(h+n)*K,x*cos(t)*K))
    for j in range(S):
        for i in range(N-1): a=j*N+i;c=((j+1)%S)*N+i;f.append((a,c,c+1,a+1))
    me=bpy.data.meshes.new('s');me.from_pydata(v,[],f);link(bpy.data.objects.new('s',me),m)
    for g in me.polygons:g.use_smooth=True
    for i in range(46):
        a=random.uniform(-1.9,1.9);far=i<30;q=random.uniform(.1,.95)*44 if far else random.uniform(52,66);w=random.uniform(1.6,3.4);y=27+32*(1-q/46)**1.15 if far else 1;bpy.ops.mesh.primitive_cube_add(size=w*K,location=(q*sin(a)*K,y*K,q*cos(a)*K),rotation=[random.uniform(0,3) for _ in range(3)]);o=bpy.context.object;o.data.materials.append(m)
def G_silk():
    """Three rolls of cloth"""
    random.seed(5);rod=wood
    for (x,y,z,turn),c in zip(((2,13,-15,2),(-4,13,17,-4),(0,35,1,7)),('7e2434','c9a86a','31507c')):
        m=mat('silk'+c,c,0,.34,vary=.05,bump=.12);b=m.node_tree.nodes['Principled BSDF'];b.inputs['Sheen Weight'].default_value=.6;dark=mat('edge'+c,''.join('%02x'%int(int(c[i:i+2],16)*.6) for i in(0,2,4)),0,.7);h=[];L=54
        pr=[(0,-L)]+[(q,-L-(.5 if i%2 else 0)) for i,q in enumerate(np.linspace(3,12.6,12))]+[(13+.35*sin(t*9)+.2*sin(t*23),-L+t*2*L) for t in np.linspace(0,1,60)]+[(q,L+(.5 if i%2 else 0)) for i,q in enumerate(np.linspace(12.6,3,12))]+[(0,L)]
        h.append(lathe(pr,m,seg=96));h.append(lathe([(0,-L-9),(3,-L-9),(3.4,-L-7),(3.4,L+7),(3,L+9),(0,L+9)],rod,seg=40))
        e=bpy.data.objects.new('e',None);sc.collection.objects.link(e)
        for o in h: o.rotation_euler=(0,rad(90),0);o.parent=e
        e.location=(x*K,y*K,z*K);e.rotation_euler=(rad(24),rad(turn),0);e.location=(x*K,(y*cos(rad(24))-z*sin(rad(24)))*K,(y*sin(rad(24))+z*cos(rad(24)))*K)
def scroll(at,L=104,r=11,turn=0,seal=True):
    p=parchment();o=spin([(0,-L/2),(r*.5,-L/2),(r*.55,-L/2+2),(r*.8,-L/2+1),(r,-L/2),(r+.6,-L/2+3),(r,-L/4),(r-.4,0),(r,L/4),(r+.6,L/2-3),(r,L/2),(r*.8,L/2-1),(r*.55,L/2-2),(0,L/2-2)],p,at,'x');o.rotation_euler=(0,rad(90),rad(turn));return o
def G_treaty():
    p=parchment();red=mat('ribbon','7d211d',0,.55,bump=.2);wax=mat('wax','9a241c',0,.32,vary=.06,bump=.5,coat=.4)
    v=[];f=[];N=60   # a sheet half unrolled: flat in front, rolled at both ends
    a=[(-58+11*cos(t),11+11*sin(t)) for t in np.linspace(5.2,-1.57,34)]+[(x,0+1.6*sin((x+58)/116*pi)) for x in np.linspace(-56,56,30)]+[(58-11*cos(t),11+11*sin(t)) for t in np.linspace(-1.57,5.2,34)]
    for x,y in a: v+=[(x*K,(y+.6)*K,-38*K),(x*K,(y+.6)*K,40*K)]
    for i in range(len(a)-1): f.append((2*i,2*i+1,2*i+3,2*i+2))
    me=bpy.data.meshes.new('s');me.from_pydata(v,[],f);o=link(bpy.data.objects.new('s',me),p);q=o.modifiers.new('s','SOLIDIFY');q.thickness=.9*K
    for g in me.polygons:g.use_smooth=True
    inkm=mat('writing','3a2a1a',0,.8);random.seed(2)
    for z in range(-28,16,6):
        x=-40
        while x<38: w=random.uniform(5,13);w=min(w,40-x);tube([(x,3.4,z),(x+w,3.4,z)],inkm,.5);x+=w+3
    up([(0,5.6),(5,5.6),(6.4,4.6),(7,5.4),(9.4,5),(10.6,3),(10,0)],wax,(20,1.6,28),seg=40);tube([(20,3,28),(26,3,40),(30,1,52)],red,2.2);tube([(20,3,28),(15,3,41),(12,1,51)],red,2.2)
def G_sword():
    blade=mat('blade','9aa1a8',1,.3,vary=.1,bump=.12);grip=mat('grip','4a2a18',0,.6,bump=.4)
    b=flat([[(-8,0),(8,0),(6.6,40),(7.6,78),(0,102),(-7.6,78),(-6.6,40)]],blade,-1.5,3,1.4);r=flat([[(-.8,2),(.8,2),(.5,84),(-.5,84)]],ink,1.6,.2,.02);h=[b,r]
    for pr,m in(([(0,0),(9,0),(17,2),(17.6,5),(12,7),(5,8),(0,8)],brass),([(4,8),(5.4,14),(4.4,20),(5.4,26),(4,32),(0,32)],grip),([(0,32),(4,32),(7,33.4),(9.2,36),(10,39.6),(9.6,43.4),(7.6,46.8),(4.4,49),(2.4,49.8),(0,50)],brass)): o=lathe([(a,-c) for a,c in pr],m,seg=64);o.rotation_euler=(rad(-90),0,0);h.append(o)
    e=bpy.data.objects.new('e',None);sc.collection.objects.link(e)
    for o in h: o.parent=e
    e.rotation_euler=(rad(-66),0,0);e2=bpy.data.objects.new('e2',None);sc.collection.objects.link(e2);e.parent=e2;e2.rotation_euler=(0,rad(-74),0);e2.location=(26*K,9*K,0)
def G_blade():
    """The sword, large, for the declaration of war: a Greek xiphos with a leaf-shaped blade, bronze guard and a bound grip"""
    from mathutils import noise;from math import exp
    L,N,M=318,360,48;v=[];f=[];sm=lambda a,b,x:(lambda t:t*t*(3-2*t))(min(1,max(0,(x-a)/(b-a))))
    def half(y): t=y/L;w=18.5-3.6*sm(0,.34,t)+7.2*sm(.32,.70,t);return w*max(0,1-max(0,(t-.70)/.30)**2.3)**.8   # wide, waist, belly, point
    for i in range(N+1):
        y=L*i/N;w=max(half(y),.02)
        for j in range(M+1):
            u=j/M*2-1;d=(1-abs(u))*w;x=u*w;e=.5*noise.noise((x*.02,y*.035,7))*(abs(u)>.96)   # a few nicks in the edge
            z=min(d*.62,1.9)+max(0,min(d-3.06,w))*.13+2.1*exp(-(x/2.6)**2)*(1-sm(.80,.97,y/L))-.55*exp(-((abs(x)-5.2)/1.7)**2)*(1-sm(.70,.9,y/L));v.append(((x+e*2)*K,y*K,z*K))
    for i in range(N):
        for j in range(M): p=i*(M+1)+j;f.append((p,p+1,p+M+2,p+M+1))
    me=bpy.data.meshes.new('b');me.from_pydata(v,[],f);me.update()
    for p in me.polygons: p.use_smooth=True
    st=mat('iron','a9afb5',1,.36,vary=.07);n=st.node_tree.nodes;l=st.node_tree.links;q=n['Principled BSDF'];co=n.new('ShaderNodeTexCoord');mp=n.new('ShaderNodeMapping');mp.inputs['Scale'].default_value=(5,.16,1);l.new(co.outputs['Object'],mp.inputs[0]);t=n.new('ShaderNodeTexNoise');t.inputs['Scale'].default_value=2.4;t.inputs['Detail'].default_value=9;l.new(mp.outputs[0],t.inputs[0]);g=n.new('ShaderNodeBump');g.inputs['Strength'].default_value=.16;g.inputs['Distance'].default_value=.03;l.new(t.outputs[0],g.inputs['Height']);l.new(g.outputs[0],q.inputs['Normal'])
    q.inputs['Anisotropic'].default_value=.4
    h=[link(bpy.data.objects.new('blade',me),st)]
    br=mat('old bronze','a8824c',1,.36,vary=.1,bump=.18);grip=mat('grip','3d2216',0,.62,bump=.5);wirem=mat('binding','b99a62',1,.34,vary=.06)
    arc=lambda x0,y0,x1,y1,k,n=24:[(x0+(x1-x0)*i/n,y0+(y1-y0)*i/n+k*sin(pi*i/n)) for i in range(n+1)]
    h.append(flat([arc(-46,-3,46,-3,-7)+arc(40,13,-40,13,6)],br,-2,13,4.4));h.append(flat([arc(-22,8,22,8,-3)+arc(17,24,-17,24,3)],br,1,9.5,3))
    def turned(pr,m,squash=.72,**k): o=lathe(pr,m,seg=160,**k);o.rotation_euler=(rad(90),0,0);o.scale=(1,squash,1);o.location=(0,0,5*K);h.append(o)
    grip_r=lambda t:9.2+3.2*sin(pi*min(1,max(0,t)))**1.4
    turned([(grip_r(i/60),8+i*1.28) for i in range(61)],grip)
    for i in range(15): c=12+i*5.05;r=grip_r((c-8)/76.8)+.5;turned([(r-1.2,c-1.05),(r+.55,c-.6),(r+.85,c),(r+.55,c+.6),(r-1.2,c+1.05)],wirem)
    turned([(9,83),(13.5,84),(15,87),(13,90),(10,92),(12,95),(19,99),(23,105),(23.6,111),(20,117),(13,121),(7,122.4),(6,125),(7.4,128),(5.6,131.6),(0,132.6)],br,.78)
    e2=bpy.data.objects.new('e2',None);sc.collection.objects.link(e2)
    for o in h: o.parent=e2
    e2.rotation_euler=(0,0,rad(-54));e2.scale=(.93,)*3;e2.location=(-78*K,-56*K,0)
SIZE_OF=dict(coins1=(110,80),coins2=(140,110),coins3=(180,140),purse=(160,120),tusks=(170,120),horseshoe=(150,90),horseshoe1=(90,90),copper=(130,100),salt=(140,110),silk=(150,90),treaty=(170,100),sword=(210,110),blade=(440,330))
def goods(names):
    for n in names or SIZE_OF:
        clear();globals()['G_'+n]();n!='blade' and tilt([o for o in sc.collection.objects if not o.parent],24);w,h=SIZE_OF[n];shoot(OUT+n+'.webp',w,h,at=(0,dict(sword=24,blade=0).get(n,h/2-26)),light=BRIGHT)
from mathutils import Matrix
if __name__=='__main__' and A: dict(banner=lambda:banner(*A[1:]),scales=scales,goods=lambda:goods(A[1:]))[A[0]]()
