import bpy, math
from mathutils import Vector
def material(name, rough=.75, attr=True, rgb=None, bump=0, scale=400, spec=.25, weave=False):
    m = bpy.data.materials.new(name); m.use_nodes = True; nt = m.node_tree
    b = next(n for n in nt.nodes if n.type == 'BSDF_PRINCIPLED')
    b.inputs['Roughness'].default_value = rough; b.inputs['Specular IOR Level'].default_value = spec
    if attr:
        a = nt.nodes.new('ShaderNodeVertexColor'); a.layer_name = 'Paint'; a.location = (-300, 200)
        nt.links.new(a.outputs['Color'], b.inputs['Base Color'])
    else:
        b.inputs['Base Color'].default_value = (*rgb, 1); m.diffuse_color = (*rgb, 1)
    if bump:
        t = nt.nodes.new('ShaderNodeTexNoise'); t.inputs['Scale'].default_value = scale; t.location = (-600, -200)
        c = nt.nodes.new('ShaderNodeTexCoord'); c.location = (-800, -200)
        nt.links.new(c.outputs['Object'], t.inputs['Vector'])
        u = nt.nodes.new('ShaderNodeBump'); u.inputs['Strength'].default_value = bump
        u.inputs['Distance'].default_value = .001; u.location = (-300, -200)
        nt.links.new(t.outputs[0], u.inputs['Height']); nt.links.new(u.outputs[0], b.inputs['Normal'])
    return m
def curve(name, pts, r, mat, cyclic=False, radii=None, res=6):
    cu = bpy.data.curves.new(name, 'CURVE'); cu.dimensions = '3D'; cu.bevel_depth = r*.01; cu.bevel_resolution = 4
    cu.resolution_u = res; cu.use_fill_caps = True
    s = cu.splines.new('NURBS' if not cyclic else 'POLY'); s.points.add(len(pts)-1)
    for i, p in enumerate(pts):
        s.points[i].co = (*[v*.01 for v in p], 1); s.points[i].radius = radii[i] if radii else 1
    s.use_cyclic_u = cyclic
    if not cyclic: s.use_endpoint_u = True; s.order_u = min(4, len(pts))
    cu.materials.append(mat); o = bpy.data.objects.new(name, cu); bpy.context.scene.collection.objects.link(o)
    return o
def look(o, at): o.rotation_euler = (Vector(at) - o.location).to_track_quat('-Z', 'Y').to_euler()
def area(name, loc, at, size, watt, col=(1, 1, 1)):
    l = bpy.data.lights.new(name, 'AREA'); l.size = size; l.energy = watt; l.color = col
    o = bpy.data.objects.new(name, l); o.location = loc; look(o, at); bpy.context.scene.collection.objects.link(o); return o
def camera(name, loc, at, ortho=None, lens=85):
    c = bpy.data.cameras.new(name); c.lens = lens
    if ortho: c.type = 'ORTHO'; c.ortho_scale = ortho
    o = bpy.data.objects.new(name, c); o.location = loc; look(o, at); bpy.context.scene.collection.objects.link(o); return o
def setup(samples=48):
    s = bpy.context.scene; s.render.engine = 'CYCLES'; s.cycles.device = 'CPU'; s.cycles.samples = samples
    s.cycles.use_denoising = True
    w = bpy.data.worlds.new('Studio'); s.world = w; w.use_nodes = True
    bg = next(n for n in w.node_tree.nodes if n.type == 'BACKGROUND')
    bg.inputs[0].default_value = (.30, .33, .38, 1); bg.inputs[1].default_value = .55
    return s
def shot(cam, path, w, h):
    s = bpy.context.scene; s.camera = cam; s.render.resolution_x, s.render.resolution_y = w, h
    s.render.filepath = path; bpy.ops.render.render(write_still=True)
