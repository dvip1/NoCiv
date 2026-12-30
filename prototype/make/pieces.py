"""Boards, frames, keys, plates and rails as real pieces: built and lit in Blender, cut up so that they fit any size.
    make/blend.sh make/pieces.py -- 48                    frames, keys, plates, rails -> art/pieces/
    SHEETS=leather make/blend.sh make/pieces.py -- 24     the large surfaces, also SHEETS=enamel and WOOD_ONLY=1
Sizes are points on the screen, pictures have twice as many pixels. How each piece is stretched stands in ui/pieces.css."""
import os,subprocess
D=os.path.dirname(os.path.abspath(__file__));src=open(D+'/clock.py').read();head,light=src.split('# --- the case')[0],src[src.index('# --- light'):src.index('cam=bpy')]
exec(head);THREADS=int(os.environ.get('THREADS',10));OUT=D+'/../art/pieces/';os.makedirs(OUT,exist_ok=True)
W,H=1000,900
X=lambda x:x-W/2;Y=lambda y:H/2-y
def rr(x,y,w,h,r,n=8):
    """A box with round corners"""
    o=[]
    for cx,cy,a in((x+w-r,y+r,0),(x+w-r,y+h-r,1),(x+r,y+h-r,2),(x+r,y+r,3)): o+=[(X(cx+r*sin((a+i/n)*pi/2)),Y(cy-r*cos((a+i/n)*pi/2))) for i in range(n+1)]
    return o
R=lambda *a:rr(*a)[::-1]
def frame(x,y,w,h,r,t,m,z,th=3,b=.7): flat([rr(x,y,w,h,r),R(x+t,y+t,w-2*t,h-2*t,max(1,r-t))],m,z,th,b)
def screw(x,y,r=2.2,z=3.2):
    at=(X(x),Y(y));flat([circ(r,40)],steel,z,1.4,.5,at=at);flat([[(-r*.9,-.35),(r*.9,-.35),(r*.9,.35),(-r*.9,.35)]],ink,z+1.3,.16,.02,at=at,turn=x+y)
def hide(name,color,grainy=1.0):
    """Leather as it is: small uneven pebbles with creases between them, a few longer folds, lighter where it was touched"""
    m=bpy.data.materials.new(name);m.use_nodes=True;n=m.node_tree.nodes;l=m.node_tree.links;b=n['Principled BSDF'];co=n.new('ShaderNodeTexCoord').outputs['Object'];c=lin(color)
    def noise(scale,detail=4,rough=.55): t=n.new('ShaderNodeTexNoise');t.inputs['Scale'].default_value=scale;t.inputs['Detail'].default_value=detail;t.inputs['Roughness'].default_value=rough;l.new(co,t.inputs[0]);return t
    # the pebbles: cells whose places are pushed about a little
    wob=noise(3.2,2);mix=n.new('ShaderNodeVectorMath');mix.operation='MULTIPLY_ADD';mix.inputs[1].default_value=(.16,)*3;l.new(wob.outputs['Color'],mix.inputs[0]);l.new(co,mix.inputs[2])
    v=n.new('ShaderNodeTexVoronoi');v.feature='DISTANCE_TO_EDGE';v.inputs['Scale'].default_value=3.6;l.new(mix.outputs[0],v.inputs[0]);r=n.new('ShaderNodeMapRange');r.interpolation_type='SMOOTHSTEP';r.inputs[1].default_value=.0;r.inputs[2].default_value=.20;l.new(v.outputs[0],r.inputs[0])
    f=noise(.55,7,.62);fine=noise(14,3);h=n.new('ShaderNodeMath');h.operation='MULTIPLY_ADD';h.inputs[1].default_value=.22;l.new(fine.outputs[0],h.inputs[0]);l.new(r.outputs[0],h.inputs[2]);h2=n.new('ShaderNodeMath');h2.operation='MULTIPLY_ADD';h2.inputs[1].default_value=1.1;l.new(f.outputs[0],h2.inputs[0]);l.new(h.outputs[0],h2.inputs[2])
    g=n.new('ShaderNodeBump');g.inputs['Strength'].default_value=.62*grainy;g.inputs['Distance'].default_value=.055;l.new(h2.outputs[0],g.inputs['Height']);l.new(g.outputs[0],b.inputs['Normal'])
    # dye: gone from the tops where hands were, darker in the creases
    q=n.new('ShaderNodeMapRange');q.inputs[1].default_value=.38;q.inputs[2].default_value=.72;l.new(f.outputs[0],q.inputs[0]);x=n.new('ShaderNodeMix');x.data_type='RGBA';x.inputs[6].default_value=c;x.inputs[7].default_value=tuple(min(1,a*1.75+.004) for a in c[:3])+(1,);l.new(q.outputs[0],x.inputs[0])
    y=n.new('ShaderNodeMix');y.data_type='RGBA';y.inputs[6].default_value=tuple(a*.45 for a in c[:3])+(1,);l.new(r.outputs[0],y.inputs[0]);l.new(x.outputs[2],y.inputs[7]);l.new(y.outputs[2],b.inputs['Base Color']);b.inputs['Roughness'].default_value=.52;b.inputs['Specular IOR Level'].default_value=.42;return m
def worn(name,color):
    """Enamel that was pressed ten thousand times: uneven in colour, dull in patches"""
    m=mat(name,color,.05,.5,bump=.22);n=m.node_tree.nodes;l=m.node_tree.links;b=n['Principled BSDF'];co=n.new('ShaderNodeTexCoord').outputs['Object'];c=lin(color)
    t=n.new('ShaderNodeTexNoise');t.inputs['Scale'].default_value=.42;t.inputs['Detail'].default_value=8;t.inputs['Roughness'].default_value=.66;l.new(co,t.inputs[0]);r=n.new('ShaderNodeValToRGB');e=r.color_ramp.elements;e[0].position=.30;e[0].color=tuple(a*.50 for a in c[:3])+(1,);e[1].position=.70;e[1].color=tuple(min(1,a*1.22+.006) for a in c[:3])+(1,);k=e.new(.5);k.color=tuple(a*.92 for a in c[:3])+(1,);l.new(t.outputs[0],r.inputs[0]);l.new(r.outputs[0],b.inputs['Base Color'])
    q=n.new('ShaderNodeMapRange');q.inputs[1].default_value=.35;q.inputs[2].default_value=.65;q.inputs[3].default_value=.42;q.inputs[4].default_value=.74;l.new(t.outputs[0],q.inputs[0]);l.new(q.outputs[0],b.inputs['Roughness']);return m
cut={}   # name: x,y,w,h
def piece(n,x,y,w,h,edge=0): cut[n]=(x-edge,y-edge,w+2*edge,h+2*edge)
def calm(m,to=.88,size=.35):
    """Fewer and weaker spots than on small worn parts"""
    for n in m.node_tree.nodes:
        if n.type=='TEX_NOISE' and n.inputs['Scale'].default_value<2: n.inputs['Scale'].default_value=size
        if n.type=='MIX' and n.inputs[7].default_value[0]<n.inputs[6].default_value[0]: n.inputs[7].default_value=tuple(v*to for v in n.inputs[6].default_value[:3])+(1,)
    return m
def grain(name,turn,size=.055,value=None):
    """Walnut with its grain in one direction: 0 across, 90 up"""
    m=mat(name,'ffffff',0,.42,tex=D+'/tex/walnut',coat=.3)
    for n in m.node_tree.nodes:
        if n.type=='MAPPING': n.inputs['Rotation'].default_value=(0,0,rad(turn));n.inputs['Scale'].default_value=(size,)*3
        if n.type=='HUE_SAT' and value: n.inputs['Value'].default_value=value
    return m
bone=calm(mat('bone','d9ceb6',0,.55,vary=.04,bump=.12));plate=calm(mat('plate','a98a58',1,.40,vary=.05,bump=.12),.82);across=grain('across',0);up=grain('up',90)
press={n:worn('p '+n,c) for n,c in dict(blue='1f5080',red='842720',green='32633a',violet='4f3084').items()};press['dark']=hide('p dark','18212a',.8);press['bone']=bone
rim=mat('worn rim','a88d62',1,.36,vary=.13,bump=.2);iron=mat('iron under it','15181b',.6,.7);copper=mat('copper under the enamel','4d3b2b',.5,.62)
walnut=mat('walnut fine','ffffff',0,.42,tex=D+'/tex/walnut',coat=.35)
def flatplate(x,y,w,h,r,m,t,b,z=0): flat([rr(x,y,w,h,r)],m,z,t,b)
# --- edge: the brass round a walnut board. The wood itself is a sheet, laid under it by the page
frame(20,20,160,160,6.4,2.7,brass,-2,5.6,1.2);piece('edge',20,20,160,160,2)
# --- inlay: the thin brass round what is let into a board
frame(210,20,120,120,4.5,1.7,brass,0,1.9,.65);piece('inlay',210,20,120,120,2)
# --- picture: a moulding round a painting: two brass steps and a dark groove
frame(350,20,180,180,3,4,brass,-1,6.4,1.6);frame(354,24,172,172,2,3,walnut,-1,3.2,.6);frame(356.8,26.8,166.4,166.4,2,2,brassD,-1,4,.8);piece('picture',350,20,180,180,2)
# --- screen: the edge of a large screen, a walnut moulding between brass lines, with plain brass corners screwed on

for q,m in(([(560,20),(860,20),(838,42),(582,42)],across),([(560,320),(582,298),(838,298),(860,320)],across),([(560,20),(582,42),(582,298),(560,320)],up),([(860,20),(860,320),(838,298),(838,42)],up)): flat([[(X(a),Y(b)) for a,b in q]],m,-3,7,.3)
frame(559,19,302,302,3.5,2.6,brass,-2,6.6,1.1);frame(580,40,260,260,2,2.4,brass,-2,5.4,.9)
for sx,sy,cx,cy in((1,1,560,20),(-1,1,860,20),(1,-1,560,320),(-1,-1,860,320)):
    q=lambda a,b:(X(cx+sx*a),Y(cy+sy*b));p=[q(.6,.6),q(44,.6),q(44,11),q(36,22),q(22,22),q(22,36),q(11,44),q(.6,44)]
    flat([p if sx*sy>0 else p[::-1]],brassD,2.4,3,.9)
    for a,b in((36,9.5),(9.5,36),(9.5,9.5)): screw(cx+sx*a,cy+sy*b,2.5,4.9)
piece('screen',560,20,300,300,2)
# --- keys: what can be pressed. A brass rim with enamel (or bone) in it
for i,(n,m) in enumerate(press.items()):
    x,y=20+(i%3)*180,220+(i//3)*70
    flat([rr(x+1.5,y+1.5,157,45,5)],m,-1.5,4.6 if n!='dark' else 2.6,1.1);frame(x,y,160,48,6,2.6,rim if n!='dark' else brassD,-1,4.6,1.1)
    if n not in('dark','bone'):   # chips along the rim, only near the corners: the middle is stretched
        import random;R0=random.Random(n)
        for _ in range(5):   # few and thin: every button shows them at the same places
            left=R0.random()<.5;top=R0.random()<.55;a=R0.uniform(3,13);on=R0.random()<.75;px=(a if on else R0.uniform(3,4.6));py=(R0.uniform(3,4.4) if on else a);px=x+px if left else x+160-px;py=y+py if top else y+48-py;rr0=R0.uniform(.35,.8);k=R0.randint(6,9)
            flat([[(rr0*R0.uniform(.55,1.15)*sin(i*2*pi/k)*(2.6 if on else .8),rr0*R0.uniform(.55,1.15)*cos(i*2*pi/k)*(.8 if on else 2.6)) for i in range(k)]],copper,2.9,.3,.05,at=(X(px),Y(py)))
    piece('key-'+n,x,y,160,48,2)
# --- a name plate of brass. Its two screws are put on by ui/board.js, so that they stay round
flatplate(20,370,240,46,4,plate,3.4,1.1);frame(23,373,234,40,3,.8,brassD,2.6,1.1,.3);piece('nameplate',20,370,240,46,2)
# --- a strip for headings: enamel between two brass wires
flat([rr(290,370,240,28,1)],mat('strip','14304a',.35,.5,coat=.2,bump=.12),-1,1.2,.2)
for y in(370,396.6): flat([rr(290,y,240,1.5,.6)],brass,0,2,.5)
piece('strip',290,370,240,28,1)
# --- rail and knob of a slider
frame(20,440,200,10,5,1.8,brass,0,3,.8);flat([rr(21,441,198,8,4)],enamel,-1,1.2,.2);piece('rail',20,440,200,10,2)
flat([rr(250,441.8,120,6.4,3)],mat('fill','3b86c4',.5,.35,coat=.5),0,2.6,1.2);piece('fill',250,441.8,120,6.4,0)
c=(410,452);lathe([(0,8),(6,8),(9.6,7.4),(11.6,5.6),(12.4,3),(12.4,0)],brass,seg=160).location=(X(c[0])*K,Y(c[1])*K,0);flat([circ(5.4,60)],press['blue'],7.6,1.4,.5,at=(X(c[0]),Y(c[1])));piece('knob',397,439,26,26,1)
# --- a lever: left is off, right is on, and what is on is pale
for i,on in enumerate((0,1)):
    x,y=450+i*90,436;flat([rr(x+1,y+1,66,32,16)],bone if on else press['dark'],-1.5,2,.4);frame(x,y,68,34,17,2.6,brass,-1,4.4,1.1)
    cx=x+(51 if on else 17);flat([rr(min(cx,x+34)-3,y+13.6,abs(cx-x-34)+6,6.8,3.2)],steel,1.4,3.4,1.5)
    lathe([(0,10),(5,9.8),(8.6,8.6),(10.8,6),(11.4,3),(10.6,.6),(8,0)],brass,seg=120).location=(X(cx)*K,Y(y+17)*K,.1);piece('lever-'+('on' if on else 'off'),x,y,68,34,2)
# --- the rail and the slide for long lists
frame(650,350,9,200,4.5,1.6,brass,0,2.8,.7);flat([rr(651,351,7,198,3.5)],enamel,-1,1.2,.2);piece('scroll',650,350,9,200,2)
flat([rr(690,350,9,90,4.2)],brass,0,5,2)
for i in(-6,0,6): flat([rr(691.4,394.6+i,6.2,1,.4)],ink,4.7,.4,.1)
piece('slide',690,350,9,90,2)
# --- rings: round pictures, and a ring with a dark channel that fills
c=(790,410);lathe([(52,-2),(52,3),(51,4.6),(49.4,5),(47.6,4.2),(46.8,2.4),(46.6,-2)],brass).location=(X(c[0])*K,Y(c[1])*K,0);lathe([(46.8,-1.6),(39,-1.6)],enamel).location=(X(c[0])*K,Y(c[1])*K,0);lathe([(39.4,-2),(39.4,2.4),(38.6,3.4),(37.4,3.2),(36.8,1.8),(36.8,-2)],brass).location=(X(c[0])*K,Y(c[1])*K,0);piece('ring',736,356,108,108)
c=(910,410);lathe([(44,-1),(44,2.4),(42.8,4),(41,4.2),(39.4,3),(38.8,1.2),(38.8,-1)],brass,seg=240).location=(X(c[0])*K,Y(c[1])*K,0);piece('rim',864,364,92,92)
c=(910,500);lathe([(40,-1),(40,4),(38.6,5.6),(36,5.2),(34.6,3.2),(33,3.2),(32,4.2),(30.6,4),(30,2),(30,-1)],mat('silver','b9bec4',1,.36,vary=.07,turned=.15),seg=240).location=(X(c[0])*K,Y(c[1])*K,0);piece('rim-pale',868,458,84,84)
# --- a seam: waxed thread, for the edge of larger pieces of leather. Its sides are repeated, never stretched
thread=mat('thread','a08a62',0,.7,bump=.3);hole=mat('hole','06080a',0,.9)
def stitch(x,y,along):
    q=[(-2.7,-.62),(2.7,-.62),(2.7,.62),(-2.7,.62)] if along else [(-.62,-2.7),(.62,-2.7),(.62,2.7),(-.62,2.7)]
    flat([[(a*1.25,b*1.5) for a,b in q]],hole,-.3,.3,.05,at=(X(x),Y(y)));flat([q],thread,0,.95,.42,at=(X(x),Y(y)),turn=.10 if along else -.10)
for i in range(12):
    for yy in(744.5,851.5): stitch(564+i*8+4,yy,True)
    for xx in(556.5,663.5): stitch(xx,752+i*8+4,False)
piece('seam',552,740,116,116)
# --- a single screw, a brass wire, a corner of brass for a chosen picture
screw(700,470,4,0);piece('screw',694,464,12,12);flat([rr(560,350,60,2,.8)],brass,0,2.2,.7);piece('wire',560,350,60,2,1)
# --- sheets: the large surfaces, cut out of the middle of big plates
Y0=560
LEATHER=(('leather',hide('leather','1c2731')),('leather-green',hide('leather green','1c3528')),('leather-violet',hide('leather violet','2f2148')),('leather-red',hide('leather red','471c1d')),('leather-brown',hide('leather brown','3d2a1d')))
ENAMEL=(('enamel-blue',worn('enamel blue','1b456b')),('enamel-violet',worn('enamel violet','3f2468')),('enamel-red',worn('enamel red','651d1a')),('enamel-green',worn('enamel green','264d2f')))
for i,(n,m) in enumerate((('bone',bone),)):
    x,y=10+(i%5)*196,Y0+(i//5)*160;flat([rr(x,y,194,158,.6)],m,-2,2,.1);cut['sheet-'+n]=(x+2,y+2,190,154)
def shoot(out,w,h,scale):
    global K
    exec(light.replace('26,1500','90,16000').replace('(-7,9,30)','(-18,30,60)').replace('(-13,17,17),9,2700','(-60,80,70),42,62000').replace("(17,-5,12),7,420","(60,-20,40),30,9000").replace("(-2,-20,9),16,330","(-2,-80,30),60,6000"),globals())
    cam=bpy.data.cameras.new('c');cam.type='ORTHO';cam.ortho_scale=max(w,h)*K;o=bpy.data.objects.new('c',cam);sc.collection.objects.link(o);o.location=(0,0,90);sc.camera=o
    r=sc.render;r.engine='CYCLES';sc.cycles.samples=SAMPLES;sc.cycles.use_denoising=True;r.film_transparent=True;r.resolution_x=int(w*scale);r.resolution_y=int(h*scale);sc.view_settings.view_transform='AgX';sc.view_settings.look='AgX - Medium High Contrast'
    sc.cycles.device='CPU';r.threads_mode='FIXED';r.threads=THREADS;r.filepath=out;bpy.ops.render.render(write_still=True)
import tempfile;T=tempfile.mkdtemp()
if 'SHEETS' in os.environ:   # SHEETS=leather or SHEETS=enamel: large pieces, 460 x 260 points each, without a seam when repeated: the edges are blended, not mirrored
    for o in list(sc.collection.objects): bpy.data.objects.remove(o)
    at={}
    for i,(n,m) in enumerate(LEATHER if os.environ['SHEETS']=='leather' else ENAMEL): x,y=2+(i%2)*500,2+(i//2)*300;flat([rr(x,y,496,296,.6)],m,-2,2,.1);at[n]=(x+3,y+3,490,290)
    shoot(T+'/hides.png',W,H,2)
    subprocess.run(['python3','-c',f"""
from PIL import Image,ImageFilter
import numpy as np
p=Image.open('{T}/hides.png').convert('RGB')
for n,(x,y,w,h) in {at!r}.items():
    q=p.crop((x*2,y*2,(x+w)*2,(y+h)*2));a=np.asarray(q,float);b=np.asarray(q.filter(ImageFilter.GaussianBlur(70)),float);e='enamel' in n;f=a/np.maximum(b,1);a=(1+(f-1)*(.7 if e else 1))*a.mean((0,1))*(.94 if e else .74);k=60
    for ax in(0,1):
        a=np.moveaxis(a,ax,0);t=np.linspace(0,1,k)[:,None,None];e=a[-k:]*(1-t)+a[:k]*t;a=np.concatenate([e,a[k:-k]]);a=np.moveaxis(a,0,ax)
    Image.fromarray(a.clip(0,255).astype('uint8')).save('{OUT}sheet-'+n+'.jpg',quality=90);print(n,a.shape)
"""]);raise SystemExit
if 'WOOD_ONLY' in os.environ:   # one large sheet of walnut, 1600 x 900 points, the same everywhere: a board shows a part of it
    for o in list(sc.collection.objects): bpy.data.objects.remove(o)
    m=grain('sheet',2,.026,2.0);b=m.node_tree.nodes['Principled BSDF'];b.inputs['Coat Weight'].default_value=0;b.inputs['Roughness'].default_value=.85;b.inputs['Specular IOR Level'].default_value=.2;n=m.node_tree.nodes;l=m.node_tree.links;t=[x for x in n if x.type=='TEX_IMAGE'][0];h=[x for x in n if x.type=='HUE_SAT'][0];mp=[x for x in n if x.type=='MAPPING'][0]
    # a second layer from another part of the plank, so that it doesn't repeat
    m2=n.new('ShaderNodeMapping');m2.inputs['Location'].default_value=(3.37,7.61,0);m2.inputs['Rotation'].default_value=(0,0,rad(182));m2.inputs['Scale'].default_value=(.021,)*3;l.new(mp.inputs[0].links[0].from_socket,m2.inputs[0]);t2=n.new('ShaderNodeTexImage');t2.image=t.image;l.new(m2.outputs[0],t2.inputs[0])
    q=n.new('ShaderNodeTexNoise');q.inputs['Scale'].default_value=.05;l.new(mp.inputs[0].links[0].from_socket,q.inputs[0]);r=n.new('ShaderNodeMapRange');r.inputs[1].default_value=.42;r.inputs[2].default_value=.58;l.new(q.outputs[0],r.inputs[0])
    x=n.new('ShaderNodeMix');x.data_type='RGBA';l.new(r.outputs[0],x.inputs[0]);l.new(t.outputs[0],x.inputs[6]);l.new(t2.outputs[0],x.inputs[7]);l.new(x.outputs[2],h.inputs['Color'])
    flat([[(-820,-470),(820,-470),(820,470),(-820,470)]],m,-3,3,.1);shoot(T+'/wood.png',1600,900,1.25)
    subprocess.run(['python3','-c',f"from PIL import Image,ImageEnhance as E;E.Brightness(E.Color(Image.open('{T}/wood.png').convert('RGB')).enhance(.82)).enhance(.93).save('{OUT}sheet-wood.jpg',quality=88)"]);raise SystemExit
shoot(T+'/all.png',W,H,2)
subprocess.run(['python3','-c',f"""
from PIL import Image,ImageFilter
import os,numpy as np
p=Image.open('{T}/all.png')
for n,(x,y,w,h) in {cut!r}.items():
    q=p.crop((round(x*2),round(y*2),round((x+w)*2),round((y+h)*2)))
    if n.startswith('sheet-'):   # even light, and mirrored so that it repeats without a seam
        q=q.convert('RGB');a=np.asarray(q,float);b=np.asarray(q.filter(ImageFilter.GaussianBlur(60)),float);m=a.mean((0,1));a=(a/np.maximum(b,1)*m*(1.38 if 'enamel' in n else 1)).clip(0,255).astype('uint8');a=np.concatenate([a,a[:,::-1]],1);a=np.concatenate([a,a[::-1]],0);Image.fromarray(a).save('{OUT}'+n+'.jpg',quality=88);continue
    if n in('key-blue','key-red','key-green','key-violet'): a=np.asarray(q,float).copy();a[...,:3]*=np.linspace(1,.74,a.shape[0])[:,None,None];q=Image.fromarray(a.clip(0,255).astype('uint8'))   # a little darker towards the bottom
    q.save('{OUT}'+n+'.png')
p.save(os.environ.get('SHEET','/dev/null'),format='PNG')
"""])
