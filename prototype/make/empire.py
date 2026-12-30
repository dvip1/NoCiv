"""Pictures for the pages of your empire and for the spies -> art/empire/
    make/blend.sh make/empire.py -- all [samples]        every wonder and both cities (some at a time: … -- 0:6, 6:12, …)
    make/blend.sh make/empire.py -- "Colossus" [samples] one of them (several with + between them)
    make/blend.sh make/empire.py -- letter 48            a small sealed letter, cut out
    make/blend.sh make/empire.py -- desk 48              the same letter, large, on a dark desk
    make/blend.sh make/empire.py -- weights 48           a brass and an iron weight for the balance
    python3 make/empire.py paper                         a sheet of old paper, without Blender
The wonders and the cities ("Washington", "New York") are the game's own 3D models (renderer-3d/resources/models3d, ours), low evening sun from the left.
Ground and sky are paintings and textures of 0 A.D. (Wildfire Games, CC BY-SA 3.0), the same as in make/moments.py."""
import sys,os,math,random
if sys.argv[1:]==['paper']:   # fibres, stains, a darker worn edge
    import numpy as np;from PIL import Image,ImageFilter
    w,h=760,900;rng=np.random.default_rng(3);soft=lambda r,s=1:np.asarray(Image.fromarray(rng.normal(128,60,(h//s+1,w//s+1)).clip(0,255).astype('uint8')).resize((w,h),Image.BICUBIC).filter(ImageFilter.GaussianBlur(r)),float)
    n=lambda a:(a-a.mean())/a.std();t=n(soft(60,40))*.030+n(soft(9,12))*.012+n(soft(.8))*.013
    y,x=np.mgrid[0:h,0:w];edge=np.minimum.reduce([x,y,w-1-x,h-1-y])+n(soft(7,10))*2.2+n(soft(1.5,3))*.7
    k=1+t-.42*np.exp(-np.maximum(edge,0)/9)-.16*np.exp(-np.maximum(edge,0)/60);c=np.array([222,205,166])*k[:,:,None]
    a=np.clip((edge-3.5)/1.6,0,1)*255;Image.fromarray(np.dstack([c.clip(0,255),a]).astype('uint8')).save(os.path.dirname(os.path.abspath(__file__))+'/../art/empire/paper.webp',quality=90);sys.exit()
import bpy
import numpy as np
from math import radians as rad,tan,sin,cos,pi
from mathutils import Vector,Matrix,noise
D=os.path.dirname(os.path.abspath(__file__));GAME=os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))+'/renderer-3d/resources/';OUT=D+'/../art/empire/'
OAD=os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))+'/assets_staging/0ad_repo/binaries/data/mods/public/art/textures/'
A=sys.argv[sys.argv.index('--')+1:];WHICH=A[0] if A else 'all';SAMPLES=int(A[1]) if len(A)>1 else 40;THREADS=int(os.environ.get('THREADS',8))
os.makedirs(OUT,exist_ok=True)

# ---------------------------------------------------------------- a letter, a desk, weights: materials and tools of make/clock.py and make/diplomacy.py
if WHICH in('letter','desk','weights'):
    keep=sys.argv;sys.argv=['x'];__file__=D+'/diplomacy.py';os.environ['SAMPLES']=str(SAMPLES);src0=open(D+'/diplomacy.py').read().replace("if __name__=='__main__' and A:","if False:");exec(src0);sys.argv=keep;OUT=D+'/../art/empire/'
    def rr(x0,y0,w,h,r,n=8): return [(cx+r*sin((a+i/n)*pi/2),cy+r*cos((a+i/n)*pi/2)) for cx,cy,a in((x0+w-r,y0+h-r,0),(x0+w-r,y0+r,1),(x0+r,y0+r,2),(x0+r,y0+h-r,3)) for i in range(n+1)]
def letter():
    # a letter: heavy paper, folded, with a red seal
    paper=mat('paper','d8c8a2',0,.85,bump=.3);fold=mat('paper, folded','cfbe96',0,.85,bump=.3);wax=mat('wax','8c1c18',0,.28,bump=.12,coat=.4)
    flat([rr(-150,-96,300,192,3)],paper,0,2,.5)
    for q in([(-150,-96),(150,-96),(0,8)],[(-150,-95),(-150,95),(-22,0)],[(150,95),(150,-95),(22,0)]): flat([q[::-1]],fold,2,.9,.3)
    flat([[(-150,96),(0,-22),(150,96)][::-1]],paper,3.1,1.3,.5)
    random.seed(7);k=[random.uniform(-1,1) for _ in range(12)];blob=lambda r,m:[((r+m*k[int(i/8)]*sin((i%8)/8*pi))*sin(i*2*pi/96),(r+m*k[int(i/8)]*sin((i%8)/8*pi))*cos(i*2*pi/96)-14) for i in range(96)]
    flat([blob(33,5)],wax,4,5,2.4);flat([circ(25,80,(0,-14)),circ(22.5,80,(0,-14))[::-1]],wax,8.2,2,.8)
    star=[((15 if i%2==0 else 6.2)*sin(i*pi/5),(15 if i%2==0 else 6.2)*cos(i*pi/5)-14) for i in range(10)];flat([star],wax,8.4,2.4,1)
if WHICH=='letter': letter();shoot(OUT+'letter.webp',312,204);sys.exit()
if WHICH=='weights':   # like the ones of a shop: turned, with a knob. The page writes the number on them
    iron=mat('iron','5b5f66',1,.45,vary=.1,bump=.3)
    for n_,m_ in(('brass',brass),('iron',iron)):
        clear();up([(0,0),(43,0),(47,2),(48,6),(46.5,10),(45,13),(45,60),(46.5,63),(48,67),(47,71),(41,75),(20,78.5),(9,80.5),(7.5,86),(9,90),(13,95),(14.5,101),(12,108),(6,112),(0,113)],m_,seg=160,round_=True);tilt(list(sc.collection.objects),24);shoot(OUT+f'weight-{n_}.webp',130,150,at=(0,150/2-26),light=BRIGHT)
    sys.exit()
if WHICH=='desk':   # the desk of whoever will write to the spies: a letter, a seal, a stick of wax
    table=mat('table','ffffff',0,.5,tex=D+'/tex/walnut',coat=.15);q=table.node_tree.nodes;[setattr(x.inputs['Scale'],'default_value',(.011,.011,.011)) for x in q if x.type=='MAPPING'];[setattr(x.inputs['Value'],'default_value',.55) for x in q if x.type=='HUE_SAT']
    bpy.ops.mesh.primitive_plane_add(size=900,location=(0,0,-.6));bpy.context.object.data.materials.append(table)
    pad=mat('leather','1d2a24',0,.62,bump=.9,vary=.05);flat([rr(-520,-330,1040,660,16)],pad,-5,4,1.2);flat([rr(-508,-318,1016,636,10),rr(-504,-314,1008,628,8)[::-1]],brassD,-1,.5,.1)
    was=set(sc.objects);letter();e=bpy.data.objects.new('letter',None);sc.collection.objects.link(e)
    for o in set(sc.objects)-was-{e}: o.parent=e
    e.location=(-150*K,-12*K,0);e.rotation_euler=(0,0,rad(9));e.scale=(1.4,1.4,1.4)
    wax=mat('stick','8c1c18',0,.3,bump=.15,coat=.4);o=tube([(-60,0,7),(60,0,7)],wax,7);o.location=(225*K,215*K,0);o.rotation_euler=(0,0,rad(-24))
    for p,m_ in(([(0,0),(25,0),(27,3),(26,9),(17,14),(11,20),(10,28),(13,31),(13,35),(0,35)],brass),([(0,35),(10,35),(13,44),(18,62),(20,82),(17,99),(9,108),(0,110)],mat('handle','ffffff',0,.35,tex=D+'/tex/walnut',coat=.5))): o=lathe(p,m_,seg=128);o.location=(150*K,130*K,0)
    def light(at,size,e_,c): x=bpy.data.lights.new('l','AREA');x.size=size*K;x.energy=e_;x.color=c;o=bpy.data.objects.new('l',x);sc.collection.objects.link(o);o.location=[v*K for v in at];o.rotation_euler=(Vector((-150*K,0,0))-o.location).to_track_quat('-Z','Y').to_euler()
    light((-620,420,420),130,68000,(1,.68,.40));light((500,700,700),500,16000,(.5,.62,1))
    w=bpy.data.worlds.new('w');sc.world=w;w.use_nodes=True;w.node_tree.nodes['Background'].inputs[0].default_value=(.05,.06,.09,1);w.node_tree.nodes['Background'].inputs[1].default_value=.35
    cam=bpy.data.cameras.new('c');cam.lens=50;o=bpy.data.objects.new('c',cam);sc.collection.objects.link(o);o.location=(20*K,-900*K,760*K);o.rotation_euler=(Vector((20*K,-5*K,0))-o.location).to_track_quat('-Z','Y').to_euler();sc.camera=o;cam.dof.use_dof=True;cam.dof.focus_distance=118;cam.dof.aperture_fstop=.9
    r=sc.render;r.engine='CYCLES';sc.cycles.device='CPU';sc.cycles.samples=SAMPLES;sc.cycles.use_denoising=True;r.resolution_x,r.resolution_y=1556,767;r.threads_mode='FIXED';r.threads=THREADS;sc.view_settings.view_transform='AgX';sc.view_settings.look='AgX - Medium High Contrast';r.image_settings.file_format='WEBP';r.image_settings.quality=90;r.filepath=OUT+'desk.webp';bpy.ops.render.render(write_still=True);sys.exit()

# ---------------------------------------------------------------- the wonders
# name in the game: model, ground, how far it is turned, height of the eye in degrees, how deep the model sinks into the ground (its own plate disappears), and larger than it fits
W={
 'Temple of Artemis':('artemis','grass',32,4,.012),'Stonehenge':('stonehenge','grass',20,5,.030),'The Pyramids':('pyramids','sand',35,4,.09,1.3),
 'Mausoleum of Halicarnassus':('mausoleum','grass',32,3,.01),'Statue of Zeus':('zeus','stone',18,4,.01),'The Great Lighthouse':('lighthouse','water',30,4,.03),'Hanging Gardens':('hanging_gardens','sand',32,5,.08),
 'Terracotta Army':('terracotta_army','sand',25,13,.10,1.12),'The Oracle':('oracle','grass',30,5,.02),'Petra':('petra','sand',10,3,0),'Great Wall':('great_wall','grass',35,6,.02),'Colossus':('colossus','water',20,3,.01),
 'Hagia Sophia':('hagia_sophia','stone',32,5,.09),'Great Mosque of Djenne':('djenne','sand',28,5,.12),'Chichen Itza':('chichen_itza','grass',32,5,.092),'Machu Picchu':('machu_picchu','grass',30,9,.06),'Angkor Wat':('angkor_wat','grass',30,7,.098),
 'Alhambra':('alhambra','grass',30,5,.168),'Notre Dame':('notre_dame','stone',30,4,.07),'Sistine Chapel':('sistine_chapel','stone',38,9,.095,.92),'Forbidden Palace':('forbidden_palace','stone',28,5,.03),'Leaning Tower of Pisa':('leaning_tower','grass',20,3,.060),
 'Himeji Castle':('himeji','grass',32,4,.03),'Taj Mahal':('taj_mahal','grass',25,5,.085),'Porcelain Tower':('porcelain_tower','grass',25,3,.01),'Kremlin':('kremlin','stone',30,5,.08),'The Louvre':('louvre','stone',25,8,.085),
 'Big Ben':('big_ben','stone',30,3,.07),'Brandenburg Gate':('brandenburg_gate','stone',25,3,.08),'Eiffel Tower':('eiffel','grass',30,3,.068),'Statue of Liberty':('liberty','water',20,3,.127),'Neuschwanstein':('neuschwanstein','grass',30,4,.05),
 'Cristo Redentor':('cristo','grass',15,3,.05),'Pentagon':('pentagon','grass',20,15,.029),'Sydney Opera House':('sydney_opera','water',30,5,.05),'CN Tower':('cn_tower','stone',30,3,.04),'United Nations':('united_nations','stone',30,4,.08)}
TREE={'Great Wall':.6,'CN Tower':.35,'Eiffel Tower':.4,'Pentagon':.4,'Big Ben':.5,'Stonehenge':.9,'Taj Mahal':.6,'The Louvre':.6,'Hagia Sophia':.7}   # smaller trees make it look larger
# towns: [house, x, y, turned], one tile of the map is about 1 wide
TOWNS={'Washington':[('great_hall',0,.12,20),('house1',.0,-.27,15),('house0',-.3,.02,40),('house1',-.24,-.17,95),('house2',.24,-.2,10),('house0',.33,.0,70),('house1',.30,.22,120),('house2',-.33,.24,30),('house0',-.12,-.34,200),('house1',.13,-.38,150),('house2',-.46,-.08,80),('house0',.47,-.14,20),('house1',-.12,.42,0),('house2',.2,.44,60),('loggia',-.5,.3,100),('house1',.42,.34,80),('house0',-.5,.12,15),('timbered0',-.2,.38,20),('house2',.02,.55,90),('house0',.36,-.3,60),('house1',-.34,-.3,40)],
 'New York':[('long_hut',-.02,.05,25),('hut',.2,-.02,-50),('hut',-.19,-.07,60),('raised_store',.09,-.17,10),('palisade_part',-.33,.0,75),('palisade_part',-.30,.10,70),('palisade_part',.33,.07,100),('palisade_part',.35,-.02,95)]}
# houses round a wonder that would look bare alone
ROUND={'Sistine Chapel':[('house0',0.86,-0.24,330),('house2',0.97,0.27,0),('house2',0.77,0.7,300),('townhouse0',0.49,0.9,225),('house2',-0.03,1.06,270),('townhouse1',-0.5,0.91,120),('townhouse1',-0.73,0.68,75),('house2',-0.91,0.18,285),('townhouse3',-0.94,-0.28,0),('townhouse1',1.3,-0.31,75),('house2',1.31,0.04,90),('house0',1.34,0.5,75),('house1',1.07,0.93,180),('townhouse2',0.75,1.17,60),('townhouse2',0.37,1.36,285),('house0',-0.06,1.47,150),('townhouse0',-0.45,1.42,225),('house1',-0.83,1.18,330),('townhouse1',-1.16,0.93,0),('house1',-1.31,0.48,255),('house2',-1.36,0.05,0),('townhouse3',-1.32,-0.4,90),('townhouse0',1.72,-0.46,210),('townhouse2',1.79,-0.02,120),('house2',1.77,0.4,165),('house2',1.62,0.82,30),('townhouse1',1.39,1.24,60),('townhouse2',1.05,1.57,30),('townhouse2',0.7,1.75,30),('house1',0.19,1.91,225),('townhouse1',-0.2,1.83,285),('house0',-0.62,1.71,345),('house0',-1.09,1.51,300),('townhouse3',-1.45,1.28,300),('townhouse0',-1.61,0.81,90),('townhouse1',-1.72,0.4,60),('house1',-1.74,-0.08,75),('townhouse3',-1.71,-0.57,195)]}
W.update({'Washington':('Washington','grass',0,11,0),'New York':('New York','grass',0,8,0)})
names=list(W) if WHICH=='all' else list(W)[slice(*map(int,WHICH.split(':')))] if ':' in WHICH else WHICH.split('+')

bpy.ops.wm.read_factory_settings(use_empty=True);sc=bpy.context.scene
def load(file,want):
    was=set(sc.objects);bpy.ops.import_scene.gltf(filepath=GAME+'models3d/'+file)
    for o in list(sc.objects):
        if o not in was and o.name not in want: bpy.data.objects.remove(o)
load('world_wonders.glb',{W[n][0]+'_lod0' for n in names});TREES={'grass':['conifer0','conifer1','conifer1','rock1'],'sand':['palm0','palm0','rock0'],'stone':['conifer1','conifer0'],'water':['rock0','rock1','conifer1']}   # what grows round it
load('nature.glb',{t+'_lod0' for l in TREES.values() for t in l})
def houses(name,list_,size,large=1):
    """One mesh out of all these houses"""
    want={h[0]+'_lod0' for h in list_};got=[]
    for f in('city.glb','works.glb'): load(f,want)
    for house,x,y,turn in list_:
        g=sc.objects.get(house+'_lod0')
        if not g: print('no house',house);continue
        o=g.copy();o.data=g.data.copy();sc.collection.objects.link(o);bpy.context.view_layer.update();o.matrix_world=Matrix.Translation((x*size,y*size,0))@Matrix.Rotation(rad(turn),4,'Z')@Matrix.Scale(large,4)@g.matrix_world;got.append(o)
    bpy.ops.object.select_all(action='DESELECT')
    for o in got: o.select_set(True)
    bpy.context.view_layer.objects.active=got[0];bpy.ops.object.join();got[0].name=name+'_lod0'
    for w_ in want:
        if w_ in sc.objects: bpy.data.objects.remove(sc.objects[w_])
    return got[0]
for t in set(names)&set(TOWNS): houses(t,TOWNS[t],.72)
others={n:houses('round '+n,ROUND[n],1,2.6) for n in set(names)&set(ROUND)}

# --- the game's own material: its picture times the colour of the points
m=bpy.data.materials.new('model');m.use_nodes=True;n,l=m.node_tree.nodes,m.node_tree.links;b=n['Principled BSDF'];b.inputs['Roughness'].default_value=.8
t=n.new('ShaderNodeTexImage');t.image=bpy.data.images.load(GAME+'textures3d/props.png');v=n.new('ShaderNodeVertexColor');mx=n.new('ShaderNodeMix');mx.data_type='RGBA';mx.blend_type='MULTIPLY';mx.inputs[0].default_value=1;k=n.new('ShaderNodeMix');k.data_type='RGBA';k.blend_type='MULTIPLY';k.clamp_result=False;k.inputs[0].default_value=1;k.inputs[7].default_value=(2.2,2.2,2.2,1)
l.new(t.outputs[0],mx.inputs[6]);l.new(v.outputs[0],mx.inputs[7]);l.new(mx.outputs[2],k.inputs[6]);l.new(k.outputs[2],b.inputs['Base Color']);l.new(t.outputs[1],b.inputs['Alpha'])
isgreen=lambda o:any(o.name==t+'_lod0' for q in TREES.values() for t in q);models=[o for o in sc.objects if o.type=='MESH' and not isgreen(o)];green=[o for o in sc.objects if o.type=='MESH' and isgreen(o)]
for o in models+green: o.data.materials.clear();o.data.materials.append(m);o.hide_render=True;v.layer_name=o.data.color_attributes[0].name

# --- the ground: two textures in patches, a worn place round the building. Everything in sizes of the building
G={'grass':('aegean_anatolia/grass_dirt_02.png',.85,'aegean_anatolia/grass_02.png',.95,'aegean_anatolia/dirt_01.png'),'stone':('aegean_anatolia/grass_dirt_02.png',.85,'aegean_anatolia/dirt_01.png',.9,'medit_city_pavement.png'),
   'sand':('aegean_anatolia/sand_01.png',.95,'aegean_anatolia/sand_02.png',.85,'aegean_anatolia/dirt_01.png'),'water':('aegean_anatolia/rocks_grass_01_dry.png',.8,'aegean_anatolia/dirt_rocks_01.png',.9,'aegean_anatolia/dirt_01.png')}
HAZE=[]
def haze(m,most=.88):
    """Far away the ground takes the colour of the evening"""
    n=m.node_tree.nodes;l=m.node_tree.links;c=n.new('ShaderNodeCameraData');r=n.new('ShaderNodeMapRange');r.inputs[4].default_value=most;l.new(c.outputs['View Distance'],r.inputs[0]);e=n.new('ShaderNodeEmission');e.inputs[0].default_value=(.60,.36,.25,1);x=n.new('ShaderNodeMixShader');l.new(r.outputs[0],x.inputs[0]);l.new(n['Principled BSDF'].outputs[0],x.inputs[1]);l.new(e.outputs[0],x.inputs[2]);l.new(x.outputs[0],n['Material Output'].inputs[0]);HAZE.append(r)
def ground(kind):
    g=bpy.data.materials.new('ground '+kind);g.use_nodes=True;n=g.node_tree.nodes;l=g.node_tree.links;b=n['Principled BSDF'];b.inputs['Roughness'].default_value=.95;O=n.new('ShaderNodeTexCoord').outputs['Object']
    def tex(f,size,value):
        t=n.new('ShaderNodeTexImage');t.image=bpy.data.images.load(OAD+'terrain/types/'+f,check_existing=True);k=n.new('ShaderNodeMapping');k.inputs['Scale'].default_value=(1/size,)*3;l.new(O,k.inputs[0]);l.new(k.outputs[0],t.inputs[0]);h=n.new('ShaderNodeHueSaturation');h.inputs['Value'].default_value=value;h.inputs['Saturation'].default_value=.85;l.new(t.outputs[0],h.inputs['Color']);return h.outputs[0]
    def mix(f,a,b_): q=n.new('ShaderNodeMix');q.data_type='RGBA';l.new(f,q.inputs[0]);l.new(a,q.inputs[6]);l.new(b_,q.inputs[7]);return q.outputs[2]
    def rng(v,a,b_): c=n.new('ShaderNodeMapRange');c.inputs[1].default_value=a;c.inputs[2].default_value=b_;l.new(v,c.inputs[0]);return c.outputs[0]
    x=n.new('ShaderNodeTexNoise');x.inputs['Scale'].default_value=2.2;x.inputs['Detail'].default_value=8;l.new(O,x.inputs['Vector']);ln=n.new('ShaderNodeVectorMath');ln.operation='LENGTH';l.new(O,ln.inputs[0]);ad=n.new('ShaderNodeMath');ad.operation='MULTIPLY_ADD';l.new(x.outputs[0],ad.inputs[0]);ad.inputs[1].default_value=.8;l.new(ln.outputs['Value'],ad.inputs[2])
    a,va,c,vc,near=G[kind];o=mix(rng(ad.outputs[0],1.35 if kind=='stone' else 1.12,1.05 if kind=='stone' else .82),mix(rng(x.outputs[0],.42,.6),tex(a,.42,va),tex(c,.34,vc)),tex(near,.30 if kind!='stone' else .22,.95));l.new(o,b.inputs['Base Color'])
    u=n.new('ShaderNodeBump');u.inputs['Strength'].default_value=.5;u.inputs['Distance'].default_value=.012;l.new(o,u.inputs['Height']);l.new(u.outputs[0],b.inputs['Normal']);haze(g);return g
bpy.ops.mesh.primitive_plane_add(size=1);plane=bpy.context.object
for q in plane.data.vertices: q.co*=60
bpy.ops.mesh.primitive_grid_add(x_subdivisions=160,y_subdivisions=160,size=2.6);land=bpy.context.object   # an island, for what stands in the sea
for q in land.data.vertices:
    r=q.co.length;q.co.z=.03*(1-(r/.80)**3)+(noise.fractal(q.co*3.1,1,2,5)*.055*min(1,max(0,(r-.42)/.3)))
bpy.ops.object.shade_smooth()
sea=bpy.data.materials.new('sea');sea.use_nodes=True;n,l=sea.node_tree.nodes,sea.node_tree.links;b=n['Principled BSDF'];b.inputs['Base Color'].default_value=(.03,.095,.115,1);b.inputs['Roughness'].default_value=.12;x=n.new('ShaderNodeTexNoise');x.inputs['Scale'].default_value=26;x.inputs['Detail'].default_value=5;c=n.new('ShaderNodeTexCoord');y=n.new('ShaderNodeMapping');y.inputs['Scale'].default_value=(1,2.6,1);l.new(c.outputs['Object'],y.inputs[0]);l.new(y.outputs[0],x.inputs['Vector']);u=n.new('ShaderNodeBump');u.inputs['Strength'].default_value=.35;u.inputs['Distance'].default_value=.02;l.new(x.outputs[0],u.inputs['Height']);l.new(u.outputs[0],b.inputs['Normal'])
haze(sea,.4);grounds={k:ground(k) for k in {W[n][1] for n in names}}

# --- low sun from the left, a cool sky above, a warm one at the horizon
def sun(d,e,c,a):
    x=bpy.data.lights.new('l','SUN');x.energy=e;x.color=c;x.angle=a;o=bpy.data.objects.new('l',x);sc.collection.objects.link(o);o.rotation_euler=Vector(d).to_track_quat('-Z','Y').to_euler()
sun((.86,.50,-.40),5.4,(1,.76,.50),.03)
w=bpy.data.worlds.new('w');sc.world=w;w.use_nodes=True;n,l=w.node_tree.nodes,w.node_tree.links;c=n.new('ShaderNodeTexCoord');s=n.new('ShaderNodeSeparateXYZ');r=n.new('ShaderNodeValToRGB');l.new(c.outputs['Generated'],s.inputs[0]);l.new(s.outputs[2],r.inputs[0]);l.new(r.outputs[0],n['Background'].inputs[0]);n['Background'].inputs[1].default_value=.8
e=r.color_ramp.elements;e[0].position=0;e[0].color=(.86,.52,.34,1);e[1].position=.55;e[1].color=(.34,.44,.68,1);q=e.new(.18);q.color=(.62,.52,.56,1)
cam=bpy.data.cameras.new('c');cam.lens=50;co=bpy.data.objects.new('c',cam);sc.collection.objects.link(co);sc.camera=co
rn=sc.render;rn.engine='CYCLES';sc.cycles.device='CPU';sc.cycles.samples=SAMPLES;sc.cycles.use_denoising=True;sc.cycles.max_bounces=4;sc.cycles.transparent_max_bounces=40;rn.film_transparent=True;sc.view_settings.view_transform='AgX';sc.view_settings.look='AgX - Medium High Contrast';rn.threads_mode='FIXED';rn.threads=THREADS
def read(f):
    i=bpy.data.images.load(f,check_existing=False);w_,h_=i.size;a=np.array(i.pixels[:],dtype=np.float32).reshape(h_,w_,4)[::-1].copy();bpy.data.images.remove(i);return a
SKY=read(OAD+'ui/pregame/backgrounds/hellenes1-1.png')[:512,:,:3]
def paint(f,to,horizon,name):
    """The painted evening sky behind it, haze far away, fewer details, soft strokes, darker towards the edge"""
    a=read(f);h,w_=a.shape[:2];rn_=random.Random(name);hz=max(8,int(horizon*h));y=np.arange(h);sy=np.clip(y/hz*500,0,511).astype(int);span=rn_.uniform(560,690);x0=rn_.uniform(1180,1870-span);sx=np.clip(x0+np.arange(w_)*span/w_,0,2047).astype(int);s=SKY[sy][:,sx[::rn_.choice((1,-1))]]
    s=s*np.array([1.02,.86,.70])+np.array([.235,.10,0])*np.exp(-((y/h-horizon*1.02)/.20)**2)[:,None,None]
    for _ in range(3): s=(s+np.roll(s,1,0)+np.roll(s,1,1)+np.roll(s,-1,0)+np.roll(s,-1,1))/5
    a=s*(1-a[:,:,3:])+a[:,:,:3]*a[:,:,3:]
    r=3;sh=lambda q,x,y:np.roll(q,(y,x),(0,1));lum=a.mean(2);best=np.full((h,w_),9.);out=a.copy()          # Kuwahara: the calmest of four corners
    for i in(-1,1):
        for j in(-1,1):
            p_=[(x*i,y_*j) for x in range(r) for y_ in range(r)];mean=sum(sh(a,*p) for p in p_)/len(p_);l1=sum(sh(lum,*p) for p in p_)/len(p_);var=sum(sh(lum,*p)**2 for p in p_)/len(p_)-l1**2;q=var<best;best[q]=var[q];out[q]=mean[q]
    yy,xx=np.mgrid[-1:1:h*1j,-1:1:w_*1j];v=1-.34*np.clip((xx*xx*.8+yy*yy)-.45,0,1)[:,:,None];gr=np.random.default_rng(1).normal(0,.010,(h,w_,1));out=np.clip((out*.7+a*.3)*v*np.array([1.03,.99,.92])+gr,0,1)
    i=bpy.data.images.new('o',w_,h);i.pixels[:]=np.dstack([out,np.ones((h,w_))])[::-1].astype(np.float32).ravel();i.filepath_raw=to;i.file_format='WEBP';i.save(quality=90);bpy.data.images.remove(i)
placed=[]
for name in names:
    model,kind,turn,eye,sink,*more=W[name];near=more[0] if more else 1;town=name in TOWNS
    for o in models: o.hide_render=o.name!=model+'_lod0'
    o=next(o for o in models if not o.hide_render);bpy.context.view_layer.update();o.matrix_world=Matrix.Rotation(rad(turn),4,'Z')@o.matrix_world.copy();bpy.context.view_layer.update();P=[o.matrix_world@q.co for q in o.data.vertices]
    lo=Vector(min(p[i] for p in P) for i in range(3));hi=Vector(max(p[i] for p in P) for i in range(3));mid=(lo+hi)/2;size=max(hi.x-lo.x,hi.y-lo.y);floor=lo.z+sink*max(o.dimensions) if not town else 0;size=max(size,(hi.z-floor)*.75)
    rn.resolution_x,rn.resolution_y=(1240,640) if town else (800,600);ar=rn.resolution_y/rn.resolution_x;tx=18/50;ty=tx*ar
    # the eye: as near as it can be with the whole building in the frame
    R=Matrix.Rotation(rad(90-eye),3,'X');Q=[R.transposed()@(p-Vector((mid.x,mid.y,floor))) for p in P if p.z>floor-.001];X=np.array([q.x for q in Q]);Y=np.array([q.y for q in Q]);Z=np.array([q.z for q in Q]);d=size*3;cx=cy=0
    for _ in range(60):
        u=(X-cx)/(d-Z)/tx;v_=(Y-cy)/(d-Z)/ty;cx+=(u.max()+u.min())/2*tx*d*.7;cy+=((v_.max()+v_.min())/2+.02)*ty*d*.7;d*=max((u.max()-u.min())/2/(.90*near if not town else .97),(v_.max()-v_.min())/2/(.80*near))**.7
    co.rotation_euler=R.to_euler();co.location=Vector((mid.x,mid.y,floor))+R@Vector((cx,cy,d));cam.clip_end=size*80;cam.clip_start=size*.01
    for r in HAZE: r.inputs[1].default_value=d+size*1.5;r.inputs[2].default_value=d+size*26
    plane.location=(mid.x,mid.y,floor-(.012*size if kind=='water' else 0));plane.scale=(size,)*3;plane.data.materials.clear();plane.data.materials.append(sea if kind=='water' else grounds[kind])
    land.hide_render=kind!='water';land.location=(mid.x,mid.y,floor);land.scale=(size,)*3;land.data.materials.clear();land.data.materials.append(grounds[kind])
    for q in others: others[q].hide_render=q!=name
    if name in others: others[name].location=(mid.x,mid.y,floor);others[name].scale=(size*1.1,)*3
    for q in placed: bpy.data.objects.remove(q)
    placed.clear();random.seed(name)
    for i in range(34 if kind!='water' else 9):          # trees and stones beside and behind it, never in front
        g=random.choice([q for q in green if q.name.replace('_lod0','') in TREES[kind]]);far=random.random();side=random.choice((-1,1));q=g.copy();q.hide_render=False;sc.collection.objects.link(q);placed.append(q)
        if kind=='water': a_=random.uniform(.1,3.0);q.location=(mid.x+cos(a_)*size*.60,mid.y+sin(a_)*size*.56,floor-.004*size)
        else: q.location=(mid.x+side*size*(random.uniform(.60,1.1) if far<.55 else random.uniform(.1,3.4)),mid.y+size*(random.uniform(.0,1.0) if far<.55 else random.uniform(1.6,6)),floor)
        q.rotation_mode='XYZ';q.rotation_euler=(0,0,random.uniform(0,6));q.scale=(size*random.uniform(.5,.85)*TREE.get(name,1)*(.5 if kind=='water' else 1),)*3
    rn.filepath='/tmp/nociv-empire.png';bpy.ops.render.render(write_still=True);paint('/tmp/nociv-empire.png',OUT+name+'.webp',.5-tan(rad(eye))/ty/2,name);print('picture',name)
