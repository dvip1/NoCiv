"""Eyeballs and the round wire spectacles, in the frame of the head."""
import bpy, math, numpy as np
from scene import *; from head import EYE, ER
def make(parent=None):
    obs = []
    w = material('Eye', .25, spec=.5)
    for s, nm in ((-1, 'right'), (1, 'left')):
        bpy.ops.mesh.primitive_uv_sphere_add(segments=64, ring_count=48, radius=ER*.01)
        o = bpy.context.object; o.name = f'Eye {nm}'; o.location = (0, 0, 0)
        o.rotation_euler = (math.radians(90), 0, 0); bpy.ops.object.transform_apply()
        o.location = (s*EYE[0]*.01, EYE[1]*.01, EYE[2]*.01)
        a = o.data.color_attributes.new('Paint', 'FLOAT_COLOR', 'POINT')
        for v, d in zip(o.data.vertices, a.data):
            r = math.hypot(v.co.x + s*.0004, v.co.z - .0002)*100 if v.co.y < 0 else 9
            c = (.012, .008, .006) if r < .26 else (.095, .04, .017) if r < .56 else (.03, .015, .01) if r < .64 else (.62, .55, .48)
            hx, hz = v.co.x*100 + .2, v.co.z*100 - .25
            if v.co.y < 0 and math.hypot(hx, hz) < .11: c = (1, 1, 1)
            d.color = (*c, 1)
        o.data.shade_smooth(); o.data.materials.append(w); obs.append(o)
    wire = material('Wire', .38, attr=False, rgb=(.20, .13, .055), spec=.5)
    next(n for n in wire.node_tree.nodes if n.type == 'BSDF_PRINCIPLED').inputs['Metallic'].default_value = .7
    lens = material('Lens', .08, attr=False, rgb=(.9, .95, 1), spec=.5)
    next(n for n in lens.node_tree.nodes if n.type == 'BSDF_PRINCIPLED').inputs['Alpha'].default_value = .03
    R, cx, cy, cz = 2.35, 3.2, -9.75, -.3
    for s, nm in ((-1, 'right'), (1, 'left')):
        ring = [(s*(cx + R*math.cos(t)), cy + .05*(cx + R*math.cos(t))**2*.55, cz + R*math.sin(t)) for t in np.linspace(0, 2*math.pi, 64, endpoint=False)]
        obs.append(curve(f'Spectacles rim {nm}', ring, .13, wire, cyclic=True))
        me = bpy.data.meshes.new('Lens'); me.from_pydata([[c*.01 for c in p] for p in ring], [], [list(range(64))]); me.materials.append(lens)
        o = bpy.data.objects.new(f'Lens {nm}', me); bpy.context.scene.collection.objects.link(o); obs.append(o)
        ox = cx + R; oy = cy + .0275*ox*ox
        obs.append(curve(f'Spectacles temple {nm}', [(s*ox, oy, cz+.3), (s*(ox+.75), oy+.5, cz+.4), (s*7.5, -4.5, .55), (s*7.75, -1, .95), (s*7.7, 1.2, 1.3), (s*7.4, 2.8, .2), (s*7.1, 3.3, -1.4)], .11, wire))
    obs.append(curve('Spectacles bridge', [(-.82, cy+.02, cz+.55), (-.45, cy-.25, cz+1.2), (.45, cy-.25, cz+1.2), (.82, cy+.02, cz+.55)], .13, wire))
    if parent:
        for o in obs: o.parent = parent
    return obs
