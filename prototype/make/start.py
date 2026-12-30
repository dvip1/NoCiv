"""The pictures before the game starts, built and lit in Blender:
    make/blend.sh make/start.py -- desk [samples] [width]     the desk of the main menu (desk.jpg) and the same from close up (near.jpg)
    make/blend.sh make/start.py -- name [samples]             the name in cast brass (name.png)
    python3 make/start.py finish                              turns the renders in /tmp/start into the pictures of art/start, and art/flat/nation into large smooth signs (make/diplomacy.py sews them on the banners)
On the desk: a relief of hexagon tiles with the game's own trees, houses, soldiers and ship (renderer-3d, only read), the clock of the
interface (make/clock.py), the coin of Claudius and dividers. One tile is 1 wide from its middle to a corner."""
import sys,os
if sys.argv[1:]==['finish']:
    from PIL import Image,ImageFilter
    import numpy as np
    T='/tmp/start/';O=os.path.dirname(os.path.abspath(__file__))+'/../art/start/'
    for a,b in(('desk','desk'),('near','near')):
        if os.path.exists(T+a+'.png'): Image.open(T+a+'.png').convert('RGB').save(O+b+'.jpg',quality=90)
    if os.path.exists(T+'name.png'): Image.open(T+'name.png').save(O+'name.png')
    # the signs of the empires, large and smooth enough for a banner
    F=O+'../flat/nation/';os.makedirs(O+'sign',exist_ok=True)
    for f in os.listdir(F):
        if f[:-5] in('Barbarians','CityState','Spectator'): continue
        i=Image.open(F+f).getchannel('A').resize((800,800),Image.BICUBIC).filter(ImageFilter.GaussianBlur(5));a=((np.asarray(i,float)-128)*4.5+128).clip(0,255).astype('uint8');i=Image.fromarray(a).resize((400,400),Image.LANCZOS);o=Image.new('RGBA',i.size,(255,255,255,0));o.putalpha(i);o.save(O+'sign/'+f,quality=90)
    sys.exit()
import bpy,math,random
import numpy as np
from math import sin,cos,pi,radians as rad,sqrt
from mathutils import Vector,Matrix
sys.dont_write_bytecode=True
D=os.path.dirname(os.path.abspath(__file__));OUT=D+'/../art/start/';GAME=os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))+'/renderer-3d/'
A=sys.argv[sys.argv.index('--')+1:];MODE=A[0];SAMPLES=int(A[1]) if len(A)>1 else 24;WIDTH=int(A[2]) if len(A)>2 else 640
THREADS=int(os.environ.get('THREADS',8))
# --- the clock's file has our materials and helpers (mat, lathe, flat). It also builds the clock, in points of 1/10
os.environ['WOOD']='1.5';argv=sys.argv;sys.argv=argv[:1];src=open(D+'/clock.py').read();C={'__file__':D+'/clock.py'}
exec(src[:src.index('# --- light')] if MODE=='desk' else src[:src.index('# --- the case')],C);sys.argv=argv
sc=bpy.context.scene;mat,flat,lathe,lin,circ=C['mat'],C['flat'],C['lathe'],C['lin'],C['circ'];brass,brassD,steel=C['brass'],C['brassD'],C['steel']
def group(objects,at,scale,turn=0,tilt=0):
    e=bpy.data.objects.new('group',None);sc.collection.objects.link(e)
    for o in objects:o.parent=e
    e.location=at;e.scale=(scale,)*3;e.rotation_euler=(tilt,0,turn);return e
def since(before): return [o for o in sc.collection.objects if o not in before]
def pixels(path,linear=False):
    i=bpy.data.images.load(path,check_existing=True);w,h=i.size;a=np.empty(w*h*4,np.float32);i.pixels.foreach_get(a);return a.reshape(h,w,4)[...,:3]
def image(name,a,data=False):
    h,w=a.shape[:2];i=bpy.data.images.new(name,w,h,float_buffer=False,alpha=False);i.colorspace_settings.name='Non-Color' if data else 'sRGB'
    b=np.ones((h,w,4),np.float32);b[...,:3]=a if a.ndim==3 else a[...,None];i.pixels.foreach_set(b.ravel());i.pack();return i
# --- noise that is the same for the ground's shape and its colour
T=np.random.default_rng(7).random((256,256)).astype(np.float32)
def noise(x,y):
    i=np.floor(x).astype(int);j=np.floor(y).astype(int);u=x-i;v=y-j;u=u*u*(3-2*u);v=v*v*(3-2*v);t=lambda a,b:T[a&255,b&255]
    return (t(i,j)*(1-u)+t(i+1,j)*u)*(1-v)+(t(i,j+1)*(1-u)+t(i+1,j+1)*u)*v
def fbm(x,y,n=5,ridge=False):
    s=0;a=.5;k=1
    for o in range(n): q=noise(x*k+o*17.3,y*k+o*9.1);s=s+a*((1-np.abs(2*q-1))**1.6 if ridge else q);a*=.5;k*=2.03
    return s
step=lambda a,b,x:(lambda t:t*t*(3-2*t))(np.clip((x-a)/(b-a),0,1))
# --- the land, back row first: O ocean, C coast, G grass, P plains, D desert, H hills, M mountain, F forest, J conifers, * the city
LAND="""
CGJMMJMHPD
CFJHMMHGPD
CGFGHFMPDD
OCFG*GFPHD
OCPGGGFGPD
OOCPGHFGPD
OOOCCGGPFG
""".split()
COLS=len(LAND[0]);ROWS=len(LAND);S3=sqrt(3)
def centre(c,r): return 1.5*c,S3*(r+.5*(c%2))          # r counts from the front
tiles=[(c,ROWS-1-i,LAND[i][c]) for i in range(ROWS) for c in range(COLS)];CX=np.array([centre(c,r) for c,r,_ in tiles],np.float32);KIND=[k for *_,k in tiles]
city=CX[KIND.index('*')]
# how much of each kind of ground is at a place: softly from tile to tile
GX,GY,STEP=np.float32(-1.5),np.float32(-1.5),.05;gx,gy=np.meshgrid(np.arange(GX,1.5*COLS+1.5,STEP,np.float32),np.arange(GY,S3*(ROWS+1)+1,STEP,np.float32))
w=np.exp(-((gx[...,None]-CX[:,0])**2+(gy[...,None]-CX[:,1])**2)/.36);w/=w.sum(-1,keepdims=True)
def share(kinds): return w[...,[i for i,k in enumerate(KIND) if k in kinds]].sum(-1)
F={'land':share('GPDHMFJ*'),'plains':share('P'),'desert':share('D'),'hill':share('H'),'mountain':share('M'),'deep':share('O'),'wood':share('FJ'),'city':np.exp(-((gx-city[0])**2+(gy-city[1])**2)*1.6)}
def field(n,x,y):
    g=F[n];u=np.clip((x-GX)/STEP,0,g.shape[1]-1.01);v=np.clip((y-GY)/STEP,0,g.shape[0]-1.01);i=u.astype(int);j=v.astype(int);u=u-i;v=v-j
    return (g[j,i]*(1-u)+g[j,i+1]*u)*(1-v)+(g[j+1,i]*(1-u)+g[j+1,i+1]*u)*v
def ground(x,y):
    """Height, and how much of it is land"""
    wx=x+.34*(fbm(x*1.7,y*1.7,4)-.5);wy=y+.34*(fbm(x*1.7+40,y*1.7,4)-.5);l=field('land',wx,wy);m=field('mountain',wx,wy);h=field('hill',wx,wy)*(1-m);flatc=1-field('city',x,y)
    z=-.05+.09*step(.44,.60,l)+.05*step(.5,.9,l)*(fbm(x*2,y*2,4)-.4)*flatc
    z=z+.40*step(.42,.92,h)*(.45+fbm(x*1.5,y*1.5,4))+step(.12,.88,m)*(.2+1.75*fbm(x*.95+3,y*.95,6,True)**1.5)
    return z,l,m
if MODE=='desk':
    # --- the picture painted on the relief
    PX=128;W,H=int((1.5*COLS+2)*PX),int((S3*(ROWS+1)+1)*PX);x,y=np.meshgrid(np.arange(W,dtype=np.float32)/PX-1.2,np.arange(H,dtype=np.float32)/PX-1.2);z,l,m=ground(x,y)
    wx=x+.5*(fbm(x*2.2,y*2.2,5)-.5);wy=y+.5*(fbm(x*2.2+9,y*2.2,5)-.5);g=lambda n:field(n,wx,wy)
    def tex(i,size=2.6):
        t=pixels(GAME+f'resources/textures3d/ground{i}_detail.jpg');n=t.shape[0];q=t[((y/size*n).astype(int)%n),((x/size*n).astype(int)%n)];return (q/q.mean((0,1)))
    rgb=lambda *c:np.array(c,np.float32)/255;big=(.84+.32*fbm(x*.8,y*.8,4))[...,None];mix=lambda a,b,t:a+(b-a)*t[...,None]
    c=rgb(92,106,54)*tex(0)*big;c=mix(c,rgb(140,124,78)*tex(1)*big,step(.3,.7,g('plains')));c=mix(c,rgb(168,142,98)*tex(2)*big,step(.3,.7,g('desert')))
    c=mix(c,rgb(74,86,44)*tex(6)*big,step(.35,.75,g('wood'))*.8);c=mix(c,rgb(132,124,74)*tex(1)*big,step(.3,.8,g('hill'))*.55);c=mix(c,rgb(150,128,92)*tex(7),step(.35,.7,field('city',x,y))*.8)
    gy_,gx_=np.gradient(z,1/PX);steep=np.hypot(gx_,gy_);c=mix(c,rgb(122,112,100)*tex(5),np.maximum(step(.7,1.3,steep),step(.45,.8,m)));c=mix(c,rgb(232,234,236)*(.5+.5*tex(4)),step(.80,1.02,z+.16*(fbm(x*5,y*5,3)-.5))*(1-.55*step(1.6,2.8,steep)))
    c=mix(c,rgb(190,172,130)*tex(2),(1-step(.52,.60,l))*(1-step(.02,.06,z)*0)*(steep<9));sea=mix(np.broadcast_to(rgb(66,98,98),c.shape),rgb(26,50,66)*np.ones(3,np.float32),step(.1,.75,g('deep')+.25*(.5-l)));c=mix(c,sea*(.92+.16*fbm(x*6,y*3,4))[...,None],1-step(.47,.515,l));foam=np.exp(-((l-.468)/.012)**2)*.35;c=mix(c,rgb(226,232,226)*np.ones_like(c),foam)
    img=image('relief',np.clip(c,0,1));wet=image('relief rough',np.clip(.52+.42*step(.48,.51,l),0,1),True)
    rel=bpy.data.materials.new('relief');rel.use_nodes=True;n=rel.node_tree.nodes;k=rel.node_tree.links;b=n['Principled BSDF'];b.inputs['Specular IOR Level'].default_value=.16;uv=n.new('ShaderNodeTexCoord');mp=n.new('ShaderNodeMapping');mp.vector_type='POINT'
    mp.inputs['Location'].default_value=(1.2*PX/W,1.2*PX/H,0);mp.inputs['Scale'].default_value=(PX/W,PX/H,1);k.new(uv.outputs['Object'],mp.inputs[0])
    for im,to in((img,'Base Color'),(wet,'Roughness')): t=n.new('ShaderNodeTexImage');t.image=im;k.new(mp.outputs[0],t.inputs[0]);k.new(t.outputs[0],b.inputs[to])
    nz=n.new('ShaderNodeTexNoise');nz.inputs['Scale'].default_value=22;nz.inputs['Detail'].default_value=5;k.new(uv.outputs['Object'],nz.inputs[0]);bu=n.new('ShaderNodeBump');bu.inputs['Strength'].default_value=.25;bu.inputs['Distance'].default_value=.02;k.new(nz.outputs[0],bu.inputs['Height']);k.new(bu.outputs[0],b.inputs['Normal'])
    # --- the tiles: each one a piece of its own, with a rounded edge and wooden sides
    N=40;corner=np.array([(cos(i*pi/3),sin(i*pi/3)) for i in range(6)],np.float32);v2=[];f=[]
    for s in range(6):
        for i in range(N):
            for j in range(N-i):
                p=[(i,j),(i+1,j),(i,j+1)];q=[(i+1,j),(i+1,j+1),(i,j+1)]
                for t in([p,q] if j<N-i-1 else [p]): f.append([len(v2)+a for a in range(3)]);v2+=[(corner[s]*a+corner[(s+1)%6]*b)/N for a,b in t]
    v2=np.array(v2,np.float32);key=np.round(v2*1e4).astype(int);_,first,inv=np.unique(key,axis=0,return_index=True,return_inverse=True);v2=v2[first];f=inv.ravel()[np.array(f)]
    ang=np.arctan2(v2[:,1],v2[:,0]);edge=np.hypot(*v2.T)*np.cos((ang%(pi/3))-pi/6)/(S3/2)     # 1 at the edge of the tile
    rim=np.where(edge>.999)[0];rim=rim[np.argsort(ang[rim])];side=mat('side','4a3220',0,.6,vary=.1);VZ=[]
    me=bpy.data.meshes.new('tiles');VV=[];FF=[];MM=[];base=0
    for x0,y0 in CX:
        px=x0+v2[:,0]*.984;py=y0+v2[:,1]*.984;g_=ground(px,py);pz=g_[0]-np.where(g_[1]>.5,.045,.012)*np.clip((edge-.955)/.045,0,1)**2;R=len(rim);a=np.stack([px,py,pz],1);low=a[rim].copy();low[:,2]=-.42;VV+=[a,a[rim],low]
        FF.append(f+base);MM.append(np.zeros(len(f),int));q=base+len(a);i=np.arange(R);j=(i+1)%R;FF+=[np.stack([q+i,q+R+i,q+R+j],1),np.stack([q+i,q+R+j,q+j],1)];MM.append(np.ones(2*R,int));base+=len(a)+2*R
    VV=np.concatenate(VV);FF=np.concatenate(FF);MM=np.concatenate(MM);me.vertices.add(len(VV));me.vertices.foreach_set('co',VV.ravel());me.loops.add(FF.size);me.loops.foreach_set('vertex_index',FF.ravel().astype(np.int32));me.polygons.add(len(FF));me.polygons.foreach_set('loop_start',np.arange(len(FF),dtype=np.int32)*3)
    me.materials.append(rel);me.materials.append(side);me.polygons.foreach_set('material_index',MM.astype(np.int32));me.update(calc_edges=True);me.validate();me.polygons.foreach_set('use_smooth',MM==0);tiles_o=bpy.data.objects.new('tiles',me);sc.collection.objects.link(tiles_o)
    # flip what looks down
    import bmesh;bm=bmesh.new();bm.from_mesh(me);[q.normal_flip() for q in bm.faces if q.material_index==0 and q.normal.z<0];bm.to_mesh(me);bm.free()
    height=lambda x,y:float(ground(np.array([x],np.float32),np.array([y],np.float32))[0][0])
    # --- things of the game: one picture for all, colours at the corners
    def props(name,attribute,tint=(1,1,1),glow=0):
        m=bpy.data.materials.new(name);m.use_nodes=True;n=m.node_tree.nodes;k=m.node_tree.links;b=n['Principled BSDF'];b.inputs['Roughness'].default_value=.8;t=n.new('ShaderNodeTexImage');t.image=bpy.data.images.load(GAME+'resources/textures3d/props.png',check_existing=True);c=n.new('ShaderNodeVertexColor');c.layer_name=attribute;last=t.outputs[0]
        for other in(c.outputs[0],tuple(2.2*q for q in tint)+(1,)):
            x=n.new('ShaderNodeMix');x.data_type='RGBA';x.blend_type='MULTIPLY';x.inputs[0].default_value=1;k.new(last,x.inputs[6]);last=x.outputs[2]
            if isinstance(other,tuple): x.inputs[7].default_value=other
            else: k.new(other,x.inputs[7])
        k.new(last,b.inputs['Base Color']);k.new(last,b.inputs['Emission Color']);b.inputs['Emission Strength'].default_value=glow;k.new(t.outputs['Alpha'],b.inputs['Alpha']);b.inputs['Specular IOR Level'].default_value=.2;return m
    lib={}
    def load(file):
        old=set(bpy.data.objects);bpy.ops.import_scene.gltf(filepath=GAME+f'resources/models3d/{file}.glb')
        for o in list(set(bpy.data.objects)-old):
            if o.type=='MESH' and o.name.endswith('_lod0'): lib[o.name[:-5]]=(o.data,o.matrix_world.copy())
            bpy.data.objects.remove(o)
    load('nature');load('city');paint={}
    for n_,(q,_) in lib.items():
        a=q.color_attributes[0].name if q.color_attributes else '';green={'broadleaf':(3.3,3.1,2.0),'bush':(3,3,2),'conifer':(1.9,2.1,1.6)}.get(n_[:-1]);key=(a,green)
        if key not in paint: paint[key]=props('props '+str(key),a,green or (1,1,1),.22 if green else 0)
        q.materials.clear();q.materials.append(paint[key])
        if 'INFO' in os.environ and n_ in('broadleaf0','conifer0','house0'): print('LOOK',n_,[x.name for x in q.color_attributes],[tuple(round(v,2) for v in q.color_attributes[0].data[i].color) for i in(0,50,200)] if q.color_attributes else '',[u.name for u in q.uv_layers],[tuple(round(v,2) for v in q.uv_layers[0].data[i].uv) for i in(0,50,200)])
    rnd=random.Random(5)
    def put(n,x,y,s=1,turn=None,z=None):
        me,mw=lib[n];o=bpy.data.objects.new(n,me);sc.collection.objects.link(o);o.matrix_world=Matrix.Translation((x,y,height(x,y) if z is None else z))@Matrix.Rotation(rnd.random()*6.28 if turn is None else turn,4,'Z')@Matrix.Scale(s,4)@mw;return o
    def inside(x,y,r): x,y=abs(x),abs(y);return y<S3/2*r and S3*x+y<S3*r
    for (x0,y0),kind in zip(CX,KIND):
        if kind in 'FJ':
            done=[]
            for _ in range(500):
                x,y=rnd.uniform(-1,1),rnd.uniform(-1,1)
                if inside(x,y,.95) and all((x-a)**2+(y-b)**2>.026 for a,b in done) and len(done)<46: done.append((x,y));put(rnd.choice(['conifer0','conifer1'] if kind=='J' or rnd.random()<.12 else ['broadleaf0','broadleaf1','broadleaf2']),x0+x,y0+y,rnd.uniform(.85,1.15))
        elif kind in 'GPHD':
            for _ in range({'G':4,'P':3,'H':5,'D':2}[kind]):
                x,y=rnd.uniform(-.9,.9),rnd.uniform(-.8,.8)
                if inside(x,y,.9): put(rnd.choice(['bush0','rock0','rock1'] if kind!='D' else ['rock0','rock1']),x0+x,y0+y,rnd.uniform(.7,1.3))
    # the city: a wall with towers and a gate to the front, streets of houses, a temple in the middle
    cx,cy=city;zc=height(cx,cy)
    n=32;R=.80
    for i in range(n):
        a=-pi/2+i*2*pi/n;put('wall_gate' if i==0 else 'wall_tower' if i%4==2 else 'wall_part',cx+R*cos(a),cy+R*sin(a),1.45,a+pi/2,zc-.01)
    put('temple',cx,cy+.05,1.5,0,zc)
    for R,n in((.31,11),(.47,20),(.64,28)):
        for i in range(n):
            a=i*2*pi/n+R;
            if R<.3 and 0<a%6.28<pi and False or abs((a+pi/2+pi)%(2*pi)-pi)<.12: continue
            put(rnd.choice(['house0','house1','house2','house1','loggia' if R>.6 else 'house0']),cx+R*cos(a),cy+R*sin(a)+(.03 if R<.3 else 0),1.12 if R>.32 else .95,a+pi/2,zc)
    # --- soldiers of the game, on small bases like tin soldiers
    U={'__file__':GAME+'assets-src/edit_unit.py','__name__':'units'};sys.path.insert(0,GAME+'assets-src');s=open(U['__file__']).read();argv=sys.argv;sys.argv=argv[:1];exec(s[:s.index('def to_blender')],U);sys.argv=argv
    def unit(name,outer,inner):
        b=U['MAKERS'][name](name);k=U['meters'](name);me=bpy.data.meshes.new(name);v=[];f=[];u=[];c=[];mi=[];nn=[];o=0
        for face in b.faces:
            a=len(v);f.append(tuple(range(a,a+len(face))));mi.append(U['split'](b.colors[o][3])[1])
            for i,p in enumerate(face): v.append(tuple(q*k for q in b.verts[p]));u.append(b.uvs[o+i]);c.append((*b.colors[o+i][:3],1));nn.append(tuple(b.normals[o+i]))
            o+=len(face)
        me.from_pydata(v,[],f)
        for m in(U['material'](U['PLAIN'],(1,1,1)),U['material'](U['NATION'],tuple(q*.8 for q in lin(outer)[:3])),U['material'](U['NATION_2'],tuple(q*.8 for q in lin(inner)[:3]))): me.materials.append(m)
        me.polygons.foreach_set('material_index',mi);l=me.uv_layers.new(name=U['UV_MAP']);q=me.color_attributes.new(U['COLORS'],'FLOAT_COLOR','CORNER')
        for i in range(len(u)): l.data[i].uv=u[i];q.data[i].color=c[i]
        me.normals_split_custom_set(nn);return me
    stand=mat('stand','2a2118',0,.5)
    def troop(name,c,r,outer,inner,places,turn=.4,s=1.25,base=.105):
        me=unit(name,outer,inner);x0,y0=centre(c,r)
        for dx,dy in places:
            z=height(x0+dx,y0+dy)
            if base: bpy.ops.mesh.primitive_cylinder_add(vertices=40,radius=base,depth=.03,location=(x0+dx,y0+dy,z+.012));bpy.context.object.data.materials.append(stand)
            o=bpy.data.objects.new(name,me);sc.collection.objects.link(o);o.location=(x0+dx,y0+dy,z+(.026 if base else 0));o.scale=(s,)*3;o.rotation_euler=(0,0,turn+rnd.uniform(-.12,.12))
    six=[(-.42,.18),(0,.2),(.42,.17),(-.4,-.24),(.02,-.22),(.43,-.25)]
    troop('spearman',3,2,'1c3377','ffffff',six);troop('horseman',5,2,'1c3377','ffffff',[(-.3,.15),(.3,.12),(0,-.32)],s=1.2,base=.17);troop('archer',7,3,'9c2a26','f0f0f0',six,turn=-1.2);troop('galley',1,1,'1c3377','ffffff',[(0,.1)],turn=.9,s=1.25,base=0)
    # --- the desk: walnut with a green leather top, a line of gold pressed into it, and the walnut plinth of the relief
    def plank(name,turn,size,value):
        m=mat(name,'ffffff',0,.66,tex=D+'/tex/walnut');m.node_tree.nodes['Principled BSDF'].inputs['Specular IOR Level'].default_value=.25
        for q in m.node_tree.nodes:
            if q.type=='MAPPING': q.inputs['Rotation'].default_value=(0,0,rad(turn));q.inputs['Scale'].default_value=(size,)*3
            if q.type=='HUE_SAT': q.inputs['Value'].default_value=value
        return m
    TOP=-.95
    def box(x0,y0,x1,y1,z0,z1,m,bevel=.05):
        bpy.ops.mesh.primitive_cube_add(size=1,location=((x0+x1)/2,(y0+y1)/2,(z0+z1)/2));o=bpy.context.object;o.scale=(x1-x0,y1-y0,z1-z0);bpy.ops.object.transform_apply(location=False,scale=True);o.data.materials.append(m)
        if bevel: q=o.modifiers.new('b','BEVEL');q.width=bevel;q.segments=4
        return o
    leather=mat('desk leather','1c3226',0,.78,bump=.6,scale=1.6);leather.node_tree.nodes['Principled BSDF'].inputs['Specular IOR Level'].default_value=.22;box(-60,-40,70,60,TOP-2,TOP,leather,0)
    X0,Y0,X1,Y1=-1.55,-1.45,1.5*(COLS-1)+1.55,S3*(ROWS-.5)+1.4
    box(X0,Y0,X1,Y1,TOP,-.41,plank('plinth',0,.10,1.35),.07)
    for a in((X0+.18,Y0+.16,X1-.18,Y0+.24),(X0+.18,Y1-.24,X1-.18,Y1-.16),(X0+.18,Y0+.16,X0+.26,Y1-.16),(X1-.26,Y0+.16,X1-.18,Y1-.16)): box(*a,-.45,-.385,brass,.02)
    # --- beside it: the clock, coins, dividers
    old=set(sc.collection.objects)
    clock=[o for o in sc.collection.objects if o.name.split('.')[0] in('l','f','w','b','s')]
    for o in C['alert']+C['glow']: o.hide_render=True
    CLOCK=(1.35,-3.95);group(clock,(*CLOCK,TOP+.18),.205,rad(-14))
    def coin(x,y,z,r,turn,tilt=(0,0)):
        o=C['lathe']([(0,0),(r*.93,0),(r*.97,.012),(r,.03),(r,.09),(r*.97,.115),(r*.9,.12),(r*.88,.1),(0,.1)],cm,seg=120);o.scale=(10,)*3;o.location=(x,y,z);o.rotation_euler=(tilt[0],tilt[1],turn);return o
    cm=bpy.data.materials.new('coin');cm.use_nodes=True;n=cm.node_tree.nodes;k=cm.node_tree.links;b=n['Principled BSDF'];b.inputs['Metallic'].default_value=1;b.inputs['Roughness'].default_value=.46;R=.62;t=n.new('ShaderNodeTexImage');t.image=bpy.data.images.load(os.path.expanduser('~/Pictures/nociv-wireframe/look/coin/claudius.png'));t.extension='EXTEND';tc=n.new('ShaderNodeTexCoord');mp=n.new('ShaderNodeMapping');k.new(tc.outputs['Object'],mp.inputs[0]);s=10/(2*R*10)/.98
    mp.inputs['Scale'].default_value=(s*10,)*3;mp.inputs['Location'].default_value=(.5,.5,0);k.new(mp.outputs[0],t.inputs[0]);x=n.new('ShaderNodeMix');x.data_type='RGBA';x.inputs[0].default_value=.5;x.inputs[6].default_value=lin('b98328');k.new(t.outputs[0],x.inputs[7]);k.new(x.outputs[2],b.inputs['Base Color']);bw=n.new('ShaderNodeRGBToBW');k.new(t.outputs[0],bw.inputs[0]);bu=n.new('ShaderNodeBump');bu.inputs['Strength'].default_value=.9;bu.inputs['Distance'].default_value=.05;k.new(bw.outputs[0],bu.inputs['Height']);k.new(bu.outputs[0],b.inputs['Normal'])
    for q in((4.15,-3.7,0,R,.5),(4.95,-2.85,0,R,2.2),(4.42,-3.42,.12,R,-.25,(.05,.10))): coin(q[0],q[1],TOP+q[2],q[3]/1,q[4],*(q[5:]))
    # dividers: two brass legs with steel points
    old=set(sc.collection.objects)
    def leg(a):
        q=[(-1.7,0),(1.7,0),(1.5,-34),(.8,-46),(-.8,-46),(-1.5,-34)];flat([q[::-1]],brass,0,2.4,.7,turn=a);flat([[(-.75,-45),(.75,-45),(.08,-66),(-.08,-66)][::-1]],steel,.5,1.3,.05,turn=a)
    leg(rad(19));leg(rad(-19));flat([circ(5.2,60)],brass,-.4,3.6,.9);flat([circ(2.2,40)],steel,3,1.2,.5);flat([[(-1.4,3),(1.4,3),(1.1,11),(-1.1,11)][::-1]],brass,0,2.6,.9);flat([circ(2.3,40)],brass,-.2,3.2,1,at=(0,12))
    group([o for o in sc.collection.objects if o not in old],(9.0,-2.35,TOP+.02),.50,rad(-72))
    # --- light: a low warm lamp far right, a little of the evening sky from the left, and a dark room
    wd=bpy.data.worlds.new('w');sc.world=wd;wd.use_nodes=True;wd.node_tree.nodes['Background'].inputs[0].default_value=(.40,.46,.56,1);wd.node_tree.nodes['Background'].inputs[1].default_value=.30
    def lamp(at,to,size,e,c,spread=180):
        a=bpy.data.lights.new('a','AREA');a.energy=e;a.color=c;a.size=size;a.spread=rad(spread);o=bpy.data.objects.new('a',a);sc.collection.objects.link(o);o.location=at;o.rotation_euler=(Vector(to)-Vector(at)).to_track_quat('-Z','Y').to_euler();return o
    lamp((25,16,15),(9,3.5,0),2.6,float(os.environ.get('KEY','6000')),(1,.82,.58),80);lamp((-14,20,16),(6,4,0),9,900,(.62,.76,1));lamp((4,-20,14),(6,-2,0),9,900,(1,.88,.74))
    cam=bpy.data.cameras.new('c');o=bpy.data.objects.new('c',cam);sc.collection.objects.link(o);sc.camera=o;cam.dof.use_dof=True;cam.dof.aperture_fstop=float(os.environ.get('F','.26'))
    r=sc.render;r.engine='CYCLES';sc.cycles.samples=SAMPLES;sc.cycles.use_denoising=True;sc.cycles.device='CPU';r.threads_mode='FIXED';r.threads=THREADS;r.resolution_x=WIDTH;r.resolution_y=WIDTH*9//16;sc.view_settings.view_transform='AgX';sc.view_settings.look='AgX - Medium High Contrast';sc.view_settings.exposure=float(os.environ.get('E','0'));r.use_persistent_data=True
    r.image_settings.file_format='PNG'
    for i,q in enumerate(os.environ.get('CAMS','-3.6,-13.4,9.8,1.6,.97,0,34.6').split(';')):   # where it stands, where it looks, how long its lens is
        q=[float(v) for v in q.split(',')];cam.lens=q[6];o.location=q[:3];o.rotation_euler=(Vector(q[3:6])-o.location).to_track_quat('-Z','Y').to_euler();cam.dof.focus_distance=(Vector((city[0]-1,city[1]-1.6,0))-o.location).length
        r.filepath=os.environ.get('TO','/tmp/start/desk')+f'-{i}.png';bpy.ops.render.render(write_still=True)

if MODE=='name':
    # a small piece seen from straight above, in the light of make/pieces.py, in points
    K=.1;import tempfile
    light=src[src.index('# --- light'):src.index('cam=bpy')].replace('26,1500','90,16000').replace('(-7,9,30)','(-18,30,60)').replace('(-13,17,17),9,2700','(-60,80,70),42,62000').replace('(17,-5,12),7,420','(60,-20,40),30,9000').replace('(-2,-20,9),16,330','(-2,-80,30),60,6000');exec(light,C)
    def shoot(out,w,h,scale=2):
        cam=bpy.data.cameras.new('c');cam.type='ORTHO';cam.ortho_scale=max(w,h)*K;o=bpy.data.objects.new('c',cam);sc.collection.objects.link(o);o.location=(0,0,90);sc.camera=o;r=sc.render;r.engine='CYCLES';sc.cycles.samples=SAMPLES;sc.cycles.use_denoising=True;r.film_transparent=True;r.resolution_x=int(w*scale);r.resolution_y=int(h*scale)
        sc.view_settings.view_transform='AgX';sc.view_settings.look='AgX - Medium High Contrast';sc.cycles.device='CPU';r.threads_mode='FIXED';r.threads=THREADS;r.filepath=out;bpy.ops.render.render(write_still=True)
    # letters cast in brass: rough, dark in the corners, their edges rubbed bright
    c=bpy.data.curves.new('name','FONT');c.body='NoCiv';c.font=bpy.data.fonts.load(D+'/../art/font/Jost.ttf');c.size=9.6;c.align_x='CENTER';c.align_y='CENTER';c.space_character=1.10;c.extrude=.30;c.bevel_depth=.11;c.bevel_resolution=3;c.offset=.10
    cast=mat('cast','cdab72',1,.42,vary=.08,bump=.30);o=bpy.data.objects.new('name',c);sc.collection.objects.link(o);c.materials.append(cast);o.location=(0,0,.30)
    bpy.ops.mesh.primitive_plane_add(size=200);bpy.context.object.is_shadow_catcher=True;shoot('/tmp/start/name.png',300,110,3)
