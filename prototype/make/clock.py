"""The big round button as a real object, built and lit in Blender: blender -b -P clock.py -- [samples] [size]
Sizes are points on the screen (the button is 192 wide), angles run clockwise from the top. Our own design: a pocket watch
with a walnut dial, a window onto its wheels, a gold inlay for the golden age, and engine-turned blue enamel under glass."""
import bpy,sys,os,math
import numpy as np
from math import sin,cos,pi,radians as rad
from mathutils import Vector
L=os.path.dirname(os.path.abspath(__file__));A=sys.argv[sys.argv.index('--')+1:] if '--' in sys.argv else []
SAMPLES=int(A[0]) if A else 200;SIZE=int(A[1]) if len(A)>1 else 768;GOLDEN='GOLDEN' in os.environ;PART=.7 if GOLDEN else .2   # in a golden age the gold shows the turns left
bpy.ops.wm.read_factory_settings(use_empty=True);sc=bpy.context.scene;K=.1
P=lambda r,t:(r*sin(t),r*cos(t))
def lin(h): return tuple(((int(h[i:i+2],16)/255)**2.2) for i in(0,2,4))+(1,)
def mat(name,color,metal=0,rough=.4,bump=0,scale=1,vary=0,tex=None,coat=0,turned=0):
    m=bpy.data.materials.new(name);m.use_nodes=True;n=m.node_tree.nodes;l=m.node_tree.links;b=n['Principled BSDF']
    b.inputs['Base Color'].default_value=lin(color);b.inputs['Metallic'].default_value=metal;b.inputs['Roughness'].default_value=rough;b.inputs['Coat Weight'].default_value=coat;b.inputs['Coat Roughness'].default_value=.12
    co=n.new('ShaderNodeTexCoord');mp=n.new('ShaderNodeMapping');l.new(co.outputs['Object'],mp.inputs[0]);mp.inputs['Scale'].default_value=(scale,)*3
    if tex:
        t=n.new('ShaderNodeTexImage');t.image=bpy.data.images.load(tex+'_Color.jpg');mp.inputs['Scale'].default_value=(.055,.055,.055);mp.inputs['Rotation'].default_value=(0,0,rad(35));l.new(mp.outputs[0],t.inputs[0])
        h=n.new('ShaderNodeHueSaturation');h.inputs['Value'].default_value=WOOD_V;h.inputs['Saturation'].default_value=1.05;l.new(t.outputs[0],h.inputs['Color']);l.new(h.outputs[0],b.inputs['Base Color'])
        g=n.new('ShaderNodeBump');g.inputs['Strength'].default_value=.35;g.inputs['Distance'].default_value=.03;l.new(t.outputs[0],g.inputs['Height']);l.new(g.outputs[0],b.inputs['Normal']);return m
    if vary: # worn and touched: rougher and darker in patches
        t=n.new('ShaderNodeTexNoise');t.inputs['Scale'].default_value=1.1;t.inputs['Detail'].default_value=7;l.new(mp.outputs[0],t.inputs[0])
        r=n.new('ShaderNodeMapRange');r.inputs[1].default_value=.3;r.inputs[2].default_value=.7;r.inputs[3].default_value=rough-vary;r.inputs[4].default_value=rough+vary;l.new(t.outputs[0],r.inputs[0]);l.new(r.outputs[0],b.inputs['Roughness'])
        x=n.new('ShaderNodeMix');x.data_type='RGBA';c=lin(color);x.inputs[6].default_value=c;x.inputs[7].default_value=tuple(v*.62 for v in c[:3])+(1,);q=n.new('ShaderNodeMapRange');q.inputs[1].default_value=.45;q.inputs[2].default_value=.75;l.new(t.outputs[0],q.inputs[0]);l.new(q.outputs[0],x.inputs[0]);l.new(x.outputs[2],b.inputs['Base Color'])
        ao=n.new('ShaderNodeAmbientOcclusion');ao.inputs['Distance'].default_value=.35;ao.samples=8;y=n.new('ShaderNodeMix');y.data_type='RGBA';y.inputs[6].default_value=tuple(v*.16 for v in c[:3])+(1,);l.new(x.outputs[2],y.inputs[7]);pw=n.new('ShaderNodeMath');pw.operation='POWER';pw.inputs[1].default_value=1.5;l.new(ao.outputs['AO'],pw.inputs[0]);l.new(pw.outputs[0],y.inputs[0]);l.new(y.outputs[2],b.inputs['Base Color'])
    if turned or bump:
        if turned: # marks of the lathe: fine circles round the middle
            t=n.new('ShaderNodeTexNoise');s=n.new('ShaderNodeSeparateXYZ');l.new(co.outputs['Object'],s.inputs[0]);k=n.new('ShaderNodeCombineXYZ');v=n.new('ShaderNodeVectorMath');v.operation='LENGTH';l.new(co.outputs['Object'],v.inputs[0]);l.new(v.outputs['Value'],k.inputs[0]);l.new(k.outputs[0],t.inputs[0]);t.inputs['Scale'].default_value=9;t.inputs['Detail'].default_value=3
        else: t=n.new('ShaderNodeTexNoise');t.inputs['Scale'].default_value=6;t.inputs['Detail'].default_value=6;l.new(mp.outputs[0],t.inputs[0])
        g=n.new('ShaderNodeBump');g.inputs['Strength'].default_value=turned or bump;g.inputs['Distance'].default_value=.03;l.new(t.outputs[0],g.inputs['Height']);l.new(g.outputs[0],b.inputs['Normal'])
    return m
WOOD_V=float(os.environ.get('WOOD','2.0'))
brass=mat('brass','b79c70',1,.33,vary=.09,turned=.25);brassD=mat('brass dark','927a54',1,.42,vary=.08,bump=.15);wheel=mat('wheel','c8a66c',1,.30,vary=.07,bump=.1)
gold=mat('gold','f0bd48',1,.26,vary=.05,turned=.12);steel=mat('steel','8d949c',1,.3,vary=.06,bump=.1);blued=mat('blued','3563b8',1,.28);dark=mat('well','0d1015',0,.7);ink=mat('ink','140f0a',0,.6);enamel=mat('channel','10161f',0,.35,coat=.5)
wood=mat('walnut','ffffff',0,.42,tex=L+'/tex/walnut',coat=.35);sign=mat('sign','ffffff',0,.38,bump=.05,coat=.3);shade=mat('sign, far side','a8c4dc',0,.42,bump=.05,coat=.2)
for q,e in((sign,.30),(shade,.05)): b=q.node_tree.nodes['Principled BSDF'];b.inputs['Emission Color'].default_value=(.86,.94,1,1);b.inputs['Emission Strength'].default_value=e
q=gold.node_tree.nodes['Principled BSDF'];q.inputs['Emission Color'].default_value=lin('f5b32e');q.inputs['Emission Strength'].default_value=.38
def link(o,m,smooth=True):
    sc.collection.objects.link(o);o.data.materials.append(m);return o
def lathe(prof,m,seg=360,h=None,rings=None):
    """Turn a list of (radius, height) round the middle"""
    if rings: q=np.linspace(0,1,rings);d=np.linspace(0,1,len(prof));prof=list(zip(np.interp(q,d,[p[0] for p in prof]),np.interp(q,d,[p[1] for p in prof])))
    v=[];f=[];n=len(prof)
    for j in range(seg):
        t=j*2*pi/seg
        for r,z in prof: x,y=P(r,t);v.append((x*K,y*K,(z+(h(r,t) if h else 0))*K))
    for j in range(seg):
        for i in range(n-1): a=j*n+i;b=((j+1)%seg)*n+i;f.append((a,a+1,b+1,b))
    me=bpy.data.meshes.new('l');me.from_pydata(v,[],f);me.update();o=link(bpy.data.objects.new('l',me),m)
    for p in me.polygons:p.use_smooth=True
    if not rings or rings<100:
        me.set_sharp_from_angle(angle=rad(38))
    return o
def flat(loops,m,z,thick,bevel=.5,hole=True,at=(0,0),turn=0):
    """A plate cut from sheet metal (or wood) with rounded edges; more loops are holes"""
    c=bpy.data.curves.new('f','CURVE');c.dimensions='2D';c.fill_mode='BOTH' if hole else 'NONE';c.extrude=max(thick/2-bevel,0.001)*K;c.bevel_depth=bevel*K;c.bevel_resolution=3;c.offset=-bevel*K
    for lp in loops:
        s=c.splines.new('POLY');s.points.add(len(lp)-1);s.use_cyclic_u=True
        for p,(x,y) in zip(s.points,lp): p.co=(x*K,y*K,0,1)
    o=link(bpy.data.objects.new('f',c),m);o.location=(at[0]*K,at[1]*K,(z+thick/2)*K);o.rotation_euler[2]=turn;return o
def wire(lp,m,z,w):
    c=bpy.data.curves.new('w','CURVE');c.dimensions='3D';c.bevel_depth=w*K;c.bevel_resolution=4;s=c.splines.new('POLY');s.points.add(len(lp)-1);s.use_cyclic_u=True
    for p,(x,y) in zip(s.points,lp): p.co=(x*K,y*K,z*K,1)
    return link(bpy.data.objects.new('w',c),m)
circ=lambda r,n=96,at=(0,0):[(at[0]+r*sin(i*2*pi/n),at[1]+r*cos(i*2*pi/n)) for i in range(n)]
def sector(r0,r1,a,b,rd=0,n=120):
    """A piece of a ring with rounded corners"""
    if not rd: return [P(r1,a+(b-a)*i/n) for i in range(n+1)]+[P(r0,b-(b-a)*i/n) for i in range(n+1)]
    o=[];k=8
    for r,s,sa,q0 in((r1,-1,b,0),(r0,1,b,1),(r0,1,a,2),(r1,-1,a,3)):
        cr=r+s*rd;ca=sa+(-1 if sa==b else 1)*rd/cr;c=[]
        for i in range(k+1):
            u=(q0+i/k)*pi/2;dr=cos(u)*rd;dt=sin(u)*rd;c.append(P(cr+dr,ca+dt/cr))
        o+=c
        if q0==0: pass
        nxt={0:None,1:(r0,b-rd/r0,a+rd/r0),2:None,3:(r1,a+rd/r1,b-rd/r1)}[q0]
        if nxt: o+=[P(nxt[0],nxt[1]+(nxt[2]-nxt[1])*i/n) for i in range(1,n)]
    return o
def cog(r,teeth,spokes,m,at,z,turn=0,thick=2.2):
    p=pi*r*2/teeth;o=[];hh=p*.36
    for i in range(teeth):
        t=i*2*pi/teeth;w=2*pi/teeth
        for d,q in((-.29,-hh),(-.22,0),(-.12,hh),(.12,hh),(.22,0),(.29,-hh)): o.append(P(r+q,t+d*w))
    ls=[o];ri=r-hh-1.7;hub=max(2.6,r*.24)
    if spokes:
        for i in range(spokes):
            a=i*2*pi/spokes;b=a+2*pi/spokes;g=1.45;ls.append([P(ri,a+g/ri+(b-a-2*g/ri)*k/14) for k in range(15)]+[P(hub,b-g/hub-(b-a-2*g/hub)*k/8) for k in range(9)])
    flat(ls,m,z,thick,.32,at=at,turn=turn)
    flat([circ(hub*.95,32)],brass,z+thick-.1,1.0,.35,at=at);flat([circ(1.35,24)],steel,z+thick+.6,1.0,.4,at=at)
def screw(r,t,R=2.7,z=0):
    at=P(r,t);flat([circ(R+.75,40)],ink,z-.1,.25,.05,at=at);flat([circ(R,40)],steel,z,1.5,.55,at=at);flat([[(-R*.95,-.36),(R*.95,-.36),(R*.95,.36),(-R*.95,.36)]],ink,z+1.38,.18,.02,at=at,turn=t*3+.7)
# --- the case: a heavy brass rim with a coin edge
n=48;flat([[P(90.4+.7*sin(i*2*pi/10),i*2*pi/(n*10)) for i in range(n*10)],circ(84,200)],brassD,-3,7,.35)
lathe([(89.6,3.6),(89.6,5.2),(88.6,6.6),(87,7.2),(85.6,6.9),(84.9,6.1),(84.3,6.1),(83.6,6.5),(82.4,6.1),(81.4,4.8),(81,3),(81,-8)],brass)
# --- the dial of walnut, with a window onto the wheels
W0,W1=rad(240),rad(300);win=sector(65.6,79.6,W0,W1,3.2)
flat([circ(82,240),circ(60,200),win],wood,-.6,3.2,.45);lathe([(84,-9),(56,-9)],dark);wire(win,brass,2.75,.62)
# wheels that really mesh: each is placed one pitch from the last
rs=[(10.5,9,3),(14,12,4),(10.5,9,3)];t=rad(270-19.4);R=73.2;prev=None
for i,(r,te,sp) in enumerate(rs):
    if prev: d=prev[0]+r;t+=2*math.asin(d/2/R)
    at=P(R,t)
    if prev:
        ang=math.atan2(at[0]-prev[2][0],at[1]-prev[2][1]);ph=(ang-prev[1])/(2*pi/prev[3])%1;tw=ang+pi+(ph-.5)*2*pi/te   # a tooth meets a gap
    else: tw=.05
    cog(r,te,sp,wheel if i%2==0 else steel,at,-5.6,turn=-tw);prev=(r,tw,at,te)
for a in(0,90,180): screw(73.2,rad(a),2.9,2.55)
# --- the scale: brass with 24 engraved marks, filled with ink
lathe([(64.6,-4),(64.6,4.2),(64,4.9),(59.4,4.9),(58.8,4.4),(58.5,3.2),(58.5,-2)],brass)
for i in range(24):
    b=i%2==0;w=.95 if b else .5;flat([[(-w,60.2),(w,60.2),(w,63.6 if b else 62.4),(-w,63.6 if b else 62.4)]],ink,4.84,.12,.01,turn=-i*pi/12)
# --- the channel and the gold in it
lathe([(59,.4),(50,.4)],enamel);aa=np.linspace(0,1,9)
def band(a,b,m,seg=160):
    v=[];f=[];pr=[(51.0,.3)]+[(54.4-3.4*cos(u*pi),1.3+1.9*sin(u*pi)**.6) for u in np.linspace(0,1,15)]+[(57.8,.3)];n=len(pr)
    for j in range(seg+1):
        for r,z in pr: x,y=P(r,a+(b-a)*j/seg);v.append((x*K,y*K,z*K))
    for j in range(seg):
        for i in range(n-1): q=j*n+i;f.append((q,q+1,q+n+1,q+n))
    f+= [tuple(range(n)),tuple(range(seg*n,seg*n+n))];me=bpy.data.meshes.new('b');me.from_pydata(v,[],f);link(bpy.data.objects.new('b',me),m)
    for p in me.polygons:p.use_smooth=len(p.vertices)==4
band(rad(1.2),PART*2*pi,gold)
for i in range(1,12):
    if i/12>PART: flat([circ(.95,24)],brass,.35,.7,.25,at=P(54.4,i*pi/6))
flat([[(-.8,51),(.8,51),(.8,58),(-.8,58)]],brass,.3,3.4,.3)
# --- the hand: pale, so it can be read at a glance
T=PART*2*pi
# --- the glass and what is under it
lathe([(50.6,-1),(50.6,4.6),(49.9,6.2),(48.6,6.9),(47.2,6.5),(46.2,5.2),(45.7,3.2),(45.7,-4)],brass)
guil=lambda r,t:.045*sin(48*t)*min(1,r/26)*(1 if r<37.4 else 0)-(.5*math.exp(-((r-38.4)/.55)**2))
em=mat('blue enamel','0f4580',.55,.36,coat=.6);lathe([(.02,-1.2),(46,-1.2)],em,seg=1080,h=guil,rings=230)
gl=bpy.data.materials.new('glass');gl.use_nodes=True;n=gl.node_tree.nodes;l=gl.node_tree.links;n.clear();o=n.new('ShaderNodeOutputMaterial');mx=n.new('ShaderNodeMixShader');tr=n.new('ShaderNodeBsdfTransparent');gs=n.new('ShaderNodeBsdfGlossy');gs.inputs['Roughness'].default_value=.2;fr=n.new('ShaderNodeFresnel');fr.inputs[0].default_value=1.5;l.new(fr.outputs[0],mx.inputs[0]);l.new(tr.outputs[0],mx.inputs[1]);l.new(gs.outputs[0],mx.inputs[2]);l.new(mx.outputs[0],o.inputs[0])
RS=74;lathe([(46*i/40,5.6+math.sqrt(RS**2-(46*i/40)**2)-math.sqrt(RS**2-46**2)) for i in range(41)],gl)
# --- the signs: cut like a compass needle, two faces meeting in a sharp ridge
def cutsign(half,ax,z0,k):
    """half: the outline of one side from tip to tail. Both sides slope down evenly from the middle, so each is one clean face"""
    fs=[]
    for d in(1,-1):
        q=(lambda a,b,z:(a*K,b*K,z*K)) if ax=='x' else (lambda a,b,z:(b*K,-a*K,z*K));n=len(half)
        v=[q(u,d*w,z0-k*w) for u,w in half]+[q(u,d*w,-1.1) for u,w in half];f=[tuple(range(n))]+[(i,i+1,n+i+1,n+i) for i in range(n-1)]
        me=bpy.data.meshes.new('s');me.from_pydata(v,[],f);me.update();fs.append(link(bpy.data.objects.new('s',me),sign if (d==1)==(ax=='x') else shade))
    return fs
def bez(a,b,c,n=16): return [((1-t)**2*a[0]+2*(1-t)*t*b[0]+t*t*c[0],(1-t)**2*a[1]+2*(1-t)*t*b[1]+t*t*c[1]) for t in np.linspace(0,1,n)]
arrow=cutsign(bez((35,0),(12,8.5),(-9,26))+bez((-9,26),(.5,12),(-1.5,4.2))[1:]+bez((-1.5,4.2),(-8,2.0),(-14,2.5))[1:]+bez((-14,2.5),(-16,2.8),(-18,5.6),8)[1:]+bez((-18,5.6),(-24,2.4),(-34,0))[1:],'x',12,.48)
alert=cutsign(bez((-31,0),(-29,5.4),(-24,7.4),10)+bez((-24,7.4),(-4,4.4),(13,0))[1:],'y',6,.62)+cutsign([(17.4,0),(24,5.9),(30.6,0)],'y',5,.62)
for o in cutsign([(69.5,0),(60.5,4.9),(49.2,0)],'x',9,.55): o.rotation_euler[2]=pi/2-T   # the hand: a plain kite, cut like the signs
# a warm light inside the rim of the glass, only in a golden age
lit=bpy.data.materials.new('lit');lit.use_nodes=True;b=lit.node_tree.nodes['Principled BSDF'];b.inputs['Base Color'].default_value=(0,0,0,1);b.inputs['Emission Color'].default_value=lin('ff9d2a');b.inputs['Emission Strength'].default_value=2.6
glow=[lathe([(44.5,.4),(45.2,1.2),(45.7,2.2)],lit)]
# --- light: a window up left, a weak warm one right, and a dim room
w=bpy.data.worlds.new('w');sc.world=w;w.use_nodes=True;w.node_tree.nodes['Background'].inputs[0].default_value=(.32,.38,.46,1);w.node_tree.nodes['Background'].inputs[1].default_value=.42
def lamp(at,size,e,c,sy=None):
    a=bpy.data.lights.new('a','AREA');a.energy=e;a.color=c;a.size=size;a.shape='RECTANGLE';a.size_y=sy or size;o=bpy.data.objects.new('a',a);sc.collection.objects.link(o);o.location=at;o.rotation_euler=(-Vector(at)).to_track_quat('-Z','Y').to_euler();return o
lamp((-13,17,17),9,2700,(1,.97,.92),9);k=lamp((17,-5,12),7,420,(1,.82,.6),12);k.visible_glossy=False;k=lamp((-2,-20,9),16,330,(.65,.8,1),5);k.visible_glossy=False
lamp((-7,9,30),26,1500,(1,.97,.93),16)   # a pale ceiling: flat metal mirrors what is above it
cam=bpy.data.cameras.new('c');cam.type='ORTHO';cam.ortho_scale=192*K;o=bpy.data.objects.new('c',cam);sc.collection.objects.link(o);o.location=(0,0,40);sc.camera=o
sc.render.engine='CYCLES';sc.cycles.samples=SAMPLES;sc.cycles.use_denoising=True;sc.render.film_transparent=True;sc.render.resolution_x=sc.render.resolution_y=SIZE;sc.view_settings.view_transform='AgX';sc.view_settings.look='AgX - Medium High Contrast'
sc.cycles.device='CPU';sc.render.threads_mode='FIXED';sc.render.threads=int(os.environ.get("THREADS",os.cpu_count()-4))   # looking for a graphics card crashes Blender here
for kind,on in(('alert',alert),('next',arrow)):
    for q in alert+arrow+glow:q.hide_render=q not in on+(glow if GOLDEN else [])
    sc.render.filepath=f'{L}/btn/clock-{"gold-" if GOLDEN else ""}{kind}.png';bpy.ops.render.render(write_still=True)
