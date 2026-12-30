"""Pictures for what happens on the map -> art/moments/
    make/blend.sh make/moments.py -- units                                            the game's own figures on a tile, from its model scripts
    make/blend.sh make/moments.py -- library                                          the Great Library, built from models of 0 A.D.
    python3 make/moments.py                                                           the paintings, put together from layers and renders
The figures come from renderer-3d/assets-src (only read). Paintings and models of 0 A.D.: Wildfire Games, CC BY-SA 3.0.
The ancient city: John Martin, Ruins of an Ancient City, Cleveland Museum of Art 1981.13, CC0 (make/tex/martin.jpg)."""
import sys,os
from math import *
D=os.path.dirname(os.path.abspath(__file__));OUT=D+'/../art/moments/';os.makedirs(OUT,exist_ok=True)
OAD=os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))+'/assets_staging/0ad_repo/binaries/data/mods/public/art/'
A=sys.argv[sys.argv.index('--')+1:] if '--' in sys.argv else [];TH=int(os.environ.get('THREADS',8))
def render(sc,file,w,h,samples):
    sc.render.engine='CYCLES';c=sc.cycles;c.samples=samples;c.use_denoising=True;c.device='CPU';r=sc.render;r.threads_mode='FIXED';r.threads=TH;r.resolution_x=w;r.resolution_y=h;r.resolution_percentage=100;r.filepath=OUT+file
    import bpy;bpy.ops.render.render(write_still=True)
def camp():
    import make_structures as m;b=m.barbarians();print('camp',[(min(v[i] for v in b.verts),max(v[i] for v in b.verts)) for i in range(3)]);return b
# --- a unit: the same camera, light and size as art/units
def unit(name,n,scale,gap,team,out):
    G=os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))+'/renderer-3d/assets-src';sys.path.insert(0,G);sys.dont_write_bytecode=True;sys.argv=sys.argv[:1]
    s=open(G+'/edit_unit.py').read();g=dict(__file__=G+'/edit_unit.py',__name__='units');exec(s[:s.index('def to_blender')],g)
    import bpy,random;from mathutils import Vector
    n=int(n);gap=float(gap);lin=lambda h:tuple(.75*(int(h[i:i+2],16)/255)**2.2 for i in(0,2,4));b=camp() if name=='camp' else g['MAKERS'][name](name);k=float(scale) if name=='camp' else g['meters'](name)*float(scale)
    bpy.ops.wm.read_factory_settings(use_empty=True);sc=bpy.context.scene;mesh=bpy.data.meshes.new(name);v=[];f=[];u=[];c=[];mi=[];nn=[];o=0
    for face in b.faces:
        a=len(v);f.append(tuple(range(a,a+len(face))))
        for i,p in enumerate(face): v.append(tuple(x*k for x in b.verts[p]));u.append(b.uvs[o+i]);c.append((*b.colors[o+i][:3],1));nn.append(tuple(b.normals[o+i]))
        mi.append(g['split'](b.colors[o][3])[1]);o+=len(face)
    mesh.from_pydata(v,[],f);C=team.split(',')
    for m in(g['material'](g['PLAIN'],(1,1,1)),g['material'](g['NATION'],lin(C[0])),g['material'](g['NATION_2'],lin(C[1]))): mesh.materials.append(m)
    mesh.polygons.foreach_set('material_index',mi);l=mesh.uv_layers.new(name=g['UV_MAP']);q=mesh.color_attributes.new(g['COLORS'],'FLOAT_COLOR','CORNER')
    for i in range(len(u)): l.data[i].uv=u[i];q.data[i].color=c[i]
    mesh.normals_split_custom_set(nn);cols=1 if n==1 else 2 if n<=4 else 3;rows=ceil(n/cols);rnd=random.Random(4)
    for i in range(n):
        r=i//cols;w=min(cols,n-r*cols);t=rnd.random();o=bpy.data.objects.new(name,mesh);sc.collection.objects.link(o)
        o.location=((i%cols-(w-1)/2)*gap+(t-.5)*gap*.18+(gap*.12 if r==1 and cols==3 else 0),-((r-(rows-1)/2)*gap*1.05+(t*7%1-.5)*gap*.2),0);o.rotation_euler=(0,0,.42+(t-.5)*.25)
    bpy.ops.mesh.primitive_plane_add(size=8);bpy.context.object.is_shadow_catcher=True
    w=bpy.data.worlds.new('w');sc.world=w;w.use_nodes=True;z=w.node_tree.nodes['Background'];z.inputs[0].default_value=(.62,.74,.95,1);z.inputs[1].default_value=.75
    d=bpy.data.lights.new('s','SUN');d.energy=4.2;d.color=(1,.94,.84);d.angle=.02;o=bpy.data.objects.new('s',d);sc.collection.objects.link(o);o.rotation_euler=Vector((.75,-.42,-1)).to_track_quat('-Z','Y').to_euler()
    cam=bpy.data.cameras.new('c');cam.type='ORTHO';cam.ortho_scale=1.8;o=bpy.data.objects.new('c',cam);sc.collection.objects.link(o);t=radians(58);o.location=(0,-10*cos(t),10*sin(t));o.rotation_euler=(pi/2-t,0,0);sc.camera=o
    sc.render.film_transparent=True;sc.view_settings.view_transform='Standard';render(sc,out+'.png',540,540,40)
AMERICA,GREECE='26367c,f0f2f4','4577ad,f0f2f4'
UNITS=[('settler',4,1,.3,AMERICA,'settler'),('scout',4,1,.3,AMERICA,'scout'),('archer',6,1,.27,AMERICA,'archer'),('archer',6,1,.27,GREECE,'archer-greek'),('camp',1,2.3,0,AMERICA,'camp')]
if A and A[0]=='units':
    for u in UNITS:
        if len(A)<2 or u[5] in A[1:]: unit(*u)

# --- the Great Library: a colonnaded hall in the evening sun, trees and paving, the sky is put behind it later
GRASS,EARTH='aegean_anatolia/grass_dirt_02.png','aegean_anatolia/grass_02.png'
def library(w=1500,h=703,samples=40):
    import bpy,numpy as np,random;from mathutils import Vector,Matrix;import xml.etree.ElementTree as T
    bpy.ops.wm.read_factory_settings(use_empty=True);sc=bpy.context.scene;rad=radians;mats={}
    def material(tex,leaf,tint=1.0):
        key=(tex,leaf)
        if key in mats: return mats[key]
        m=bpy.data.materials.new('m');m.use_nodes=True;n=m.node_tree.nodes;l=m.node_tree.links;b=n['Principled BSDF'];b.inputs['Roughness'].default_value=.8;t=n.new('ShaderNodeTexImage');t.image=bpy.data.images.load(OAD+'textures/skins/'+tex)
        x=n.new('ShaderNodeHueSaturation');x.inputs['Saturation'].default_value=.95;x.inputs['Value'].default_value=tint;l.new(t.outputs[0],x.inputs['Color']);l.new(x.outputs[0],b.inputs['Base Color'])
        if leaf: y=n.new('ShaderNodeMath');y.operation='GREATER_THAN';y.inputs[1].default_value=.45;l.new(t.outputs[1],y.inputs[0]);l.new(y.outputs[0],b.inputs['Alpha'])
        mats[key]=m;return m
    def load(f,tex,leaf=False,at=(0,0,0),turn=0,size=1,tint=1.0,front=-1e9):
        """A model of 0 A.D. (Collada), its points in metres"""
        r=T.parse(OAD+'meshes/'+f).getroot();q=lambda p:r.tag[:r.tag.index('}')+1]+p;ids={e.get('id'):e for e in r.iter() if e.get('id')};where={}
        def walk(n,m):
            for c in n:
                v=[float(x) for x in c.text.split()] if c.text and c.tag in map(q,('matrix','translate','rotate','scale')) else None
                if c.tag==q('matrix'):m=m@Matrix([v[i:i+4] for i in(0,4,8,12)])
                elif c.tag==q('translate'):m=m@Matrix.Translation(v)
                elif c.tag==q('rotate'):m=m@Matrix.Rotation(rad(v[3]),4,v[:3])
                elif c.tag==q('scale'):m=m@Matrix.Diagonal(v+[1])
            for c in n.findall(q('instance_geometry'))+n.findall(q('instance_controller')):where[c.get('url')[1:]]=m
            for c in n.findall(q('node')):walk(c,m)
        for s in r.iter(q('visual_scene')):walk(s,Matrix())
        up=r.find('.//'+q('up_axis'));top=Matrix.Rotation(rad(90),4,'X') if up is not None and up.text.strip()=='Y_UP' else Matrix()
        put=Matrix.Translation(at)@Matrix.Rotation(rad(turn),4,'Z')@Matrix.Scale(size,4)@top
        arr=lambda i:np.array(ids[i].find(q('float_array')).text.split(),float).reshape(-1,int(ids[i].find('.//'+q('accessor')).get('stride')))
        for g in r.iter(q('geometry')):
            M=put@where.get(g.get('id'),Matrix())
            for p in [e for t in('triangles','polylist') for e in g.iter(q(t))]:
                I=p.findall(q('input'));k=max(int(i.get('offset')) for i in I)+1;vi=[i for i in I if i.get('semantic')=='VERTEX'][0];uv=sorted([i for i in I if i.get('semantic')=='TEXCOORD'],key=lambda i:int(i.get('set') or 0))
                pos=arr([i for i in ids[vi.get('source')[1:]].findall(q('input')) if i.get('semantic')=='POSITION'][0].get('source')[1:])
                a=np.array(p.find(q('p')).text.split(),int).reshape(-1,k);c=[3]*(len(a)//3) if p.tag==q('triangles') else [int(x) for x in p.find(q('vcount')).text.split()];ps=[x for x in np.split(a,np.cumsum(c)[:-1]) if len(set(x[:,int(vi.get('offset'))]))==len(x)>2 and (M@Vector(pos[x[0,int(vi.get('offset'))]][:3])).y>front]
                me=bpy.data.meshes.new('m');me.from_pydata([tuple(M@Vector(x[:3])) for x in pos],[],[[int(i) for i in x[:,int(vi.get('offset'))]] for x in ps])
                if uv: U=arr(uv[0].get('source')[1:]);me.uv_layers.new().data.foreach_set('uv',np.concatenate([U[x[:,int(uv[0].get('offset'))]][:,:2] for x in ps]).ravel())
                me.materials.append(material(tex,leaf,tint));o=bpy.data.objects.new('m',me);sc.collection.objects.link(o)
    S='structural/mace_library_'
    load(S+'struct.dae','structural/hele_struct.dds',tint=1.15);load(S+'struct_b.dae','structural/hele_struct_b.png',tint=1.1);load(S+'tile_b.dae','props/hele_tile_b.dds');load(S+'decor.dae','props/hele_decor.png',True);load(S+'nature_transp.dae','props/structs_nature.png',True);load(S+'trees.dae','gaia/tree_cypress_f.png',True);load(S+'props_a.dae','props/hele_props_a.dds',True,front=-10)   # without the vases that hang in the air
    for x,y,k in((-27,-6,1.15),(-31,4,.95),(-25,13,1.25),(24,2,1.2),(29,-9,.9),(27,13,1.35),(35,5,1.0),(-38,-14,1.0)):
        for f in('tree_cypress_tall','tree_cypress_tall_branches'): load('gaia/'+f+'.dae','gaia/tree_cypress'+('' if 'branches' in f else '_f')+'.png',True,(x,y,0),x*37,k)
    bpy.context.view_layer.update();P=np.array([o.matrix_world@v.co for o in sc.objects for v in o.data.vertices]);lo,hi=P.min(0),P.max(0);lo,hi=np.array((-12.5,-17,0)),np.array((12.5,17,15.4))
    # ground
    g=bpy.data.materials.new('g');g.use_nodes=True;n=g.node_tree.nodes;l=g.node_tree.links;b=n['Principled BSDF'];b.inputs['Roughness'].default_value=.95;y=n.new('ShaderNodeTexCoord');O=y.outputs['Object']
    def ground(tex,size,tint):
        t=n.new('ShaderNodeTexImage');t.image=bpy.data.images.load(OAD+'textures/terrain/types/'+tex);k=n.new('ShaderNodeMapping');k.inputs['Scale'].default_value=(1/size,)*3;l.new(O,k.inputs[0]);l.new(k.outputs[0],t.inputs[0]);h=n.new('ShaderNodeHueSaturation');h.inputs['Value'].default_value=tint;l.new(t.outputs[0],h.inputs['Color']);return h.outputs[0]
    x=n.new('ShaderNodeTexNoise');x.inputs['Scale'].default_value=.07;x.inputs['Detail'].default_value=8;l.new(O,x.inputs['Vector']);c=n.new('ShaderNodeMapRange');c.inputs[1].default_value=.44;c.inputs[2].default_value=.58;l.new(x.outputs[0],c.inputs[0]);q=n.new('ShaderNodeMix');q.data_type='RGBA';l.new(c.outputs[0],q.inputs[0]);l.new(ground(GRASS,9,.9),q.inputs[6]);l.new(ground(EARTH,7,1.05),q.inputs[7]);l.new(q.outputs[2],b.inputs['Base Color'])
    bpy.ops.mesh.primitive_plane_add(size=900,location=(0,0,.02));bpy.context.object.data.materials.append(g)
    g=bpy.data.materials.new('p');g.use_nodes=True;n=g.node_tree.nodes;l=g.node_tree.links;b=n['Principled BSDF'];b.inputs['Roughness'].default_value=.8;O=n.new('ShaderNodeTexCoord').outputs['Object'];l.new(ground('medit_city_pavement.png',6,1.1),b.inputs['Base Color'])
    bpy.ops.mesh.primitive_plane_add(size=1,location=(0,-21,.05));o=bpy.context.object;o.scale=(110,46,1);bpy.ops.object.transform_apply(scale=True);o.data.materials.append(g)
    c=(lo+hi)/2;s=max(hi[0]-lo[0],hi[1]-lo[1]);d=bpy.data.cameras.new('c');d.lens=44;o=bpy.data.objects.new('c',d);sc.collection.objects.link(o);t=rad(float(os.environ.get('TURN',-62)));r=s*float(os.environ.get('FAR',1.72));o.location=(c[0]+r*cos(t),c[1]+r*sin(t),s*float(os.environ.get('UP',.17)));look=Vector((c[0],c[1],hi[2]*.44));o.rotation_euler=(look-o.location).to_track_quat('-Z','Y').to_euler();sc.camera=o;d.clip_end=5000
    def sun(v,e,c,a): q=bpy.data.lights.new('l','SUN');q.energy=e;q.color=c;q.angle=a;x=bpy.data.objects.new('l',q);sc.collection.objects.link(x);x.rotation_euler=Vector(v).to_track_quat('-Z','Y').to_euler()
    a=t+rad(-62);sun((-cos(a),-sin(a),-.42),5.2,(1,.80,.55),.03)
    w_=bpy.data.worlds.new('w');sc.world=w_;w_.use_nodes=True;z=w_.node_tree.nodes['Background'];z.inputs[0].default_value=(.42,.52,.74,1);z.inputs[1].default_value=.75
    sc.render.film_transparent=True;sc.view_settings.view_transform='AgX';sc.view_settings.look='AgX - Medium High Contrast';render(sc,'library-raw.png',w,h,samples)
if A and A[0]=='library': library(*[int(x) for x in A[1:]])
# --- the paintings and the map of the first turn: plain Python, without Blender
if not A:
    import numpy as np
    from PIL import Image,ImageDraw,ImageFilter
    B=OAD+'textures/ui/pregame/backgrounds/';num=lambda i:np.array(i).astype(float);pic=lambda a:Image.fromarray(np.clip(a,0,255).astype(np.uint8));rng=np.random.default_rng(3)
    blur=lambda a,s:num(pic(a).filter(ImageFilter.GaussianBlur(s)))
    def layer(f,x=0,y=0,k=1,W=2048,H=1024):
        """A see-through layer of 0 A.D., k times as large, moved by x and y"""
        i=Image.open(f if '/' in f else B+f).convert('RGBA');i=i.resize((round(i.width*k),round(i.height*k)),Image.LANCZOS);c=Image.new('RGBA',(W,H));c.paste(i,(round(x),round(y)));return num(c)
    def over(a,l,tint=(1,1,1),add=0): m=l[...,3:]/255;return a*(1-m)+np.clip(l[...,:3]*np.array(tint)+add,0,255)*m
    def finish(a,name,box,size=(1280,600),warm=1.0):
        """Cut out, darker towards the edge, the same warm varnish and a trace of canvas on all of them"""
        i=pic(a).crop(box).resize(size,Image.LANCZOS);a=num(i);h,w=a.shape[:2];y,x=np.mgrid[:h,:w];v=1-.34*np.clip(((x/w-.5)/.62)**2+((y/h-.5)/.66)**2,0,1)**1.6
        a=a*v[...,None]*np.array([1.03,.985,.90])**warm;g=a.mean(2,keepdims=True);a=g+(a-g)*.92;a=255*np.clip(a/255,0,1)**1.06
        a*=(1+.022*np.sin(x*pi/1.7)*np.sin(y*pi/1.7)+rng.normal(0,.014,(h,w)))[...,None];pic(a).save(OUT+name+'.jpg',quality=90);print(name,size)
    # bronze: a warrior takes up his arms, the hills of Greece behind
    s=num(Image.open(B+'carthage1_1.png').convert('RGB'))*np.array([.80,.74,.70]);l=layer('hellenes1-1.png');m=np.clip((num(Image.fromarray(np.arange(1024).repeat(2048).reshape(1024,2048).astype(np.int32)).convert('F'))-330)/220,0,1);l=np.dstack([blur(l[...,:3],3),m*255]);a=over(s,l,(.92,.78,.66));a=over(a,layer('hellenes1-3.png',-330,-60,1.18));finish(a,'bronze',(90,60,1994,952))
    # an era: the temple on its hill
    a=num(Image.open(B+'hellenes1-1.png').convert('RGB'));y=np.mgrid[:1024,:2048][0]/1024.;a=a*(1+.10*np.exp(-((y-.42)/.2)**2))[...,None]*np.array([1.08,1.0,.88]);finish(a,'classical',(330,120,1610,720))
    # a captured city: the walls after the siege, smoke and fire over them
    s=num(Image.open(B+'carthage1_1.png').convert('RGB'));y,x=np.mgrid[:1024,:2048];n=sum(blur(rng.normal(128,120,(1024,2048,1)).repeat(3,2),r)[...,0]*k-128*k for r,k in((90,40),(44,18),(20,6)));n=(n-n.mean())/n.std();fire=np.exp(-((y-560)/210)**2)*np.clip(.62+.3*n,0,1);s=s*np.array([.42,.34,.33]);s=s+np.array([250,120,40.])*fire[...,None]*.62;s*=(1-np.clip(n*.22,0,.5))[...,None]
    a=over(s,layer('carthage1_2.png'),(.78,.62,.52));a=a*(1-.30*np.clip((y-560)/460,0,1))[...,None];finish(a,'captured',(150,130,2030,1011))
    # the land of somebody else: the city on the Nile
    s=num(Image.open(B+'kush1_1.png').convert('RGBA').resize((2048,1024)));s=over(np.zeros((1024,2048,3))+np.array([168,176,172.]),s);a=over(s,layer('kush1_2.png'));finish(a,'nile',(250,30,1850,780))
    # ruins: John Martin
    i=Image.open(D+'/tex/martin.jpg').convert('RGB');w,h=i.size;a=num(i)*1.22;finish(a,'ruins',(0,round(h*.20),w,round(h*.20+w*600/1280)),warm=.3)
    if os.path.exists(OUT+'library-raw.png'):
        r=Image.open(OUT+'library-raw.png').convert('RGBA');k=2048/r.width;H=round(r.height*k);s=num(Image.open(B+'hellenes1-1.png').convert('RGB').crop((0,0,2048,520)).resize((2048,600),Image.LANCZOS));s=np.pad(s,((0,H-600),(0,0),(0,0)),mode='edge');y=np.mgrid[:H,:2048][0]/H;s=blur(s,3)*np.array([1.02,.86,.70])+np.array([60,26,0.])*np.exp(-((y-.62)/.22)**2)[...,None];a=over(s,layer(OUT+'library-raw.png',0,0,k,2048,H))
        b=pic(a);b=b.filter(ImageFilter.MedianFilter(5));a=num(b)*.6+a*.4;finish(a,'library',(0,0,2048,H),(1280,round(1280*H/2048)))
    # orders for units, as round buttons like those in art/discs
    sys.path.insert(0,D);sys.dont_write_bytecode=True;from relief import button;I=os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))+'/android/Images.ConstructionIcons/UnitActionIcons/'
    for n,f,t in(('found','FoundCity','steel'),('fortify','Fortify','steel'),('explore','Explore','steel'),('promote','Promote','steel')):
        a=Image.open(I+f+'.png').convert('RGBA').split()[-1];a=a.resize((a.width*4,a.height*4),Image.LANCZOS) if a.width<120 else a;button(a,t,OUT+n+'-'+t+'.png',size=192)
    # the first turn: the place where Washington will be, only what a settler and a warrior see; the rest is empty paper
    W3=os.path.expanduser('~/Pictures/nociv-wireframe/look/')
    if os.path.exists(W3+'city-clean.png'):
        R3=3**.5;cen=lambda q,r:(q*1.5,(r+(abs(q)%2)*.5)*R3)
        def ver(q,r): x,y=cen(q,r);return [(x-.5,y-R3/2),(x+.5,y-R3/2),(x+1,y),(x+.5,y+R3/2),(x-.5,y+R3/2),(x-1,y)]
        P=[(0,0,4,524,803),(0,0,3,656,803),(1,-1,4,731,696),(1,-1,3,867,696),(-1,-1,4,333,693),(-1,-1,3,473,693),(2,-1,4,924,601),(2,-1,3,1053,601),(-2,-1,4,171,595),(-2,-1,3,296,599),(2,-1,2,1100,504),(0,-4,0,620,85),(0,-4,1,707,85)];Q=[]
        for q,r,i,u,v in P: x,y=ver(q,r)[i];Q+=[[x,y,1,0,0,0,-u*x,-u*y,-u],[0,0,0,x,y,1,-v*x,-v*y,-v]]
        M=np.linalg.svd(np.array(Q,float))[2][-1].reshape(3,3);M/=M[2,2];pj=lambda p:(lambda a:(a[0]/a[2],a[1]/a[2]))(M@np.array([p[0],p[1],1]))
        def dist(a,b): f=lambda q,r:(q,r-(q-(abs(q)%2))//2);(q,r),(s,t)=f(*a),f(*b);return (abs(q-s)+abs(r-t)+abs(q+r-s-t))//2
        i=Image.open(W3+'city-clean.png').convert('RGB');a,b=np.array(pj(cen(0,-2)))*1.2,np.array(pj(cen(0,-1)))*1.2;d=b-a;m=Image.new('L',i.size);ImageDraw.Draw(m).ellipse((a[0]-88,a[1]-86,a[0]+108,a[1]+88),fill=255)
        c=i.crop((round(a[0]-88),round(a[1]-70),round(a[0]+88),round(a[1]+86)));k=Image.new('L',c.size);ImageDraw.Draw(k).ellipse((9,14,c.width-9,c.height-9),fill=255);c.putalpha(k.filter(ImageFilter.GaussianBlur(4)));c.save(OUT+'city.png');print('the city is at',[round(v/1.2) for v in(a[0]-88,a[1]-70)],[round(v/1.2) for v in c.size])
        i.paste(i.transform(i.size,Image.AFFINE,(1,0,d[0],0,1,d[1]),Image.BILINEAR),(0,0),m.filter(ImageFilter.GaussianBlur(9)))
        def clone(box,to,turn=0,soft=9):
            c=i.crop(box).rotate(turn,Image.BICUBIC);k=Image.new('L',c.size);ImageDraw.Draw(k).rounded_rectangle((soft*2,soft*2,c.width-soft*2,c.height-soft*2),14,fill=255);i.paste(c,(round(to[0]-c.width/2),round(to[1]-c.height/2)),k.filter(ImageFilter.GaussianBlur(soft)))
        clone((478,408,672,504),(748,384),6,7);clone((1060,600,1140,680),(1182,590),0,6);clone((500,930,580,1010),(444,938),0,6)   # the river where the city stood, and the marks of the test picture
        a=num(i);m=Image.new('L',i.size);g=ImageDraw.Draw(m)
        for q in range(-12,13):
            for r in range(-10,8):
                if dist((q,r),(0,-2))<=2 or dist((q,r),(1,-2))<=3: g.polygon([(x*1.2,y*1.2) for x,y in map(pj,ver(q,r))],fill=255)
        m=num(m.filter(ImageFilter.MaxFilter(3)).filter(ImageFilter.GaussianBlur(6)))/255;o=sum(num(Image.fromarray(rng.normal(0,1,(108//n+2,192//n+2)).astype(np.float32)).resize((1920,1080),Image.BICUBIC))*k for n,k in((12,.6),(5,.35),(1,.18)));p=np.array([128,112,83.])*(1+o*.05+rng.normal(0,.02,(1080,1920)))[...,None]
        a=p*(1-m[...,None])+a*m[...,None];a*=(1-.42*np.clip(4*m*(1-m),0,1))[...,None];pic(a).save(OUT+'first.jpg',quality=92);print('first turn, tiles:',{f'{q},{r}':[round(v) for v in pj(cen(q,r))] for q in range(-3,4) for r in range(-4,1)});print('H',np.round(M,6).tolist())
        i=Image.new('RGB',(616,300),(128,112,83));g=ImageDraw.Draw(i);LAND={(-2,-2):'f',(-1,-4):'f',(2,-3):'f',(2,-2):'f',(3,-2):'f',(3,-1):'f',(-3,-1):'f',(-2,-1):'f',(3,-3):'m',(0,1):'p',(1,1):'p',(1,0):'p',(2,-0):'p',(2,-4):'g',(4,-3):'m'};K=dict(g=(98,124,62),f=(62,92,44),p=(168,146,92),m=(122,116,110));k=616/1641*26
        for q in range(-12,13):
            for r in range(-10,8):
                if dist((q,r),(0,-2))<=2 or dist((q,r),(1,-2))<=3:
                    x,y=cen(q,r);X,Y=(1242.8-597.8)*616/1641+x*k,(730.4-398.4)*300/799.2+(y+2*R3)*k;g.polygon([(X+k*cos(t*pi/3),Y+k*sin(t*pi/3)) for t in range(6)],fill=K[LAND.get((q,r),'g')],outline=(60,66,40))
        i.filter(ImageFilter.GaussianBlur(.6)).save(OUT+'first-small.jpg',quality=92)
    # signs of our own, drawn large: an arrow in a target, and what becomes of a captured city: on strings, under your flag, in flames
    S=1280;sign=lambda:(lambda i:(i,ImageDraw.Draw(i)))(Image.new('L',(S,S)))
    def town(d,x,y,k,v=255):
        p=lambda *l:[(x+a*k,y+b*k) for a,b in l];d.polygon(p((-300,0),(-300,-250),(-240,-250),(-240,-200),(-190,-200),(-190,-250),(-130,-250),(-130,-200),(-80,-200),(-80,-250),(-20,-250),(-20,0)),fill=v);d.polygon(p((20,0),(20,-190),(-5,-190),(150,-330),(305,-190),(280,-190),(280,0)),fill=v)
        d.rectangle(p((-195,-110),(-125,0)),fill=0);d.rectangle(p((115,-120),(185,0)),fill=0)
    i,d=sign();c=(600,680)
    for r,v in((430,255),(330,0),(245,255),(150,0),(70,255)): d.ellipse((c[0]-r,c[1]-r,c[0]+r,c[1]+r),fill=v)
    d.line((c[0]-10,c[1]+10,1130,150),fill=0,width=150);d.line((c[0],c[1],1090,190),fill=255,width=52)
    for t in(0,90,180): d.polygon([(960+t,320-t),(1075+t,310-t),(1165+t,220-t),(1050+t,230-t)],fill=255);d.polygon([(960+t,320-t),(970+t,205-t),(1060+t,115-t),(1050+t,230-t)],fill=255)
    d.polygon([(c[0]-50,c[1]+50),(c[0]+30,c[1]-120),(c[0]+120,c[1]-30)],fill=255);button(i,'red',OUT+'accuracy.png',size=192,rad=.66)
    i,d=sign();town(d,640,1130,1.25);d.rounded_rectangle((250,150,1030,225),30,fill=255);d.rounded_rectangle((600,70,680,300),30,fill=255)
    for a,b,y in((330,330,800),(950,900,790),(640,640,900)): d.line((a,200,b,y),fill=255,width=26)
    button(i,'blue',OUT+'puppet.png',size=192,rad=.66)
    i,d=sign();town(d,640,1130,1.25);d.rounded_rectangle((615,120,665,1130),20,fill=255);d.polygon([(665,140),(820,190),(960,130),(1110,180),(1110,470),(960,420),(820,480),(665,430)],fill=255);button(i,'blue',OUT+'annex.png',size=192,rad=.66)
    i,d=sign();town(d,640,900,1.6);button(i,'brown',OUT+'town.png',size=192,rad=.6)
    i,d=sign();from_=lambda x,y,w,h:[(x+w*a,y-h*b) for a,b in((-.5,.18),(-.52,.42),(-.36,.66),(-.30,.52),(-.18,.72),(-.10,1),(.14,.80),(.22,.58),(.32,.70),(.50,.44),(.50,.18),(.3,0),(-.3,0))]
    d.polygon(from_(640,900,800,820),fill=255);d.polygon(from_(660,900,420,440),fill=0);i=i.filter(ImageFilter.GaussianBlur(26)).point(lambda v:255*(v>118));a=Image.new('L',(S,S));town(ImageDraw.Draw(a),640,1160,1.3);g=a.filter(ImageFilter.MaxFilter(61));i.paste(0,(0,0),g);i.paste(255,(0,0),a);button(i,'red',OUT+'raze.png',size=192,rad=.66)
