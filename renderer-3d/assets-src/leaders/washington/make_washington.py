"""blender -b --python make_washington.py -- <existing outdir> [draft]
Builds washington.blend and washington-light.glb there. Pictures: render.py"""
import sys, os
here = os.path.dirname(os.path.abspath(__file__)); sys.path[:0] = [here, here + '/../common']
sys.dont_write_bytecode = True
import math, bpy
from sculpt import *; from scene import *
import sculpt, head as H, hair as Hr, uniform as U, figure as Fg, face, finish

args = sys.argv[sys.argv.index('--')+1:]; out = args[0]; draft = 'draft' in args
bpy.ops.wm.read_factory_settings(use_empty=True); s = setup(96)
k = 1.5 if draft else 1

sk = material('Skin', .62, bump=.10, scale=900)
hr = material('Hair', .78)
mats = dict(wool=material('Wool', .9, bump=.25, scale=900, spec=.12), linen=material('Linen', .85, bump=.15, scale=1200, spec=.15),
            wood=material('Wood', .5), leather=material('Leather', .5, spec=.35), skin=sk,
            earth=material('Earth', .95, bump=.4, scale=260, spec=.1))

faceobs = H.make(sk, hr, material('Teeth', .45, spec=.3), .16 if draft else .11)
hairobs = Hr.make(hr, .2 if draft else .14, 6000 if draft else 15000)
U.jobs(mats, k); Fg.jobs(mats, k); build_all()
U.details(); Fg.details()

face.add([o for o in faceobs if not o.name.startswith('Eye ')])

# everything is built around the eyes; stand the socle on the ground and turn the head a little
floor = (-Fg.GROUND + 12)*.01
def empty(name, loc, parent=None):
    o = bpy.data.objects.new(name, None); s.collection.objects.link(o); o.empty_display_size = .03
    o.location = loc; o.parent = parent; return o
root = empty('Washington', (0, 0, floor))
headroot = empty('Head turn', (0, .02, -.11), root)
headroot.scale = (1.1, 1.1, 1.1)
headroot.rotation_euler = (math.radians(-2), 0, math.radians(-9))
bpy.context.view_layer.update()
headnames = ('Head', 'Eyebrow', 'Teeth', 'Eye ', 'Hair', 'Ribbon')
for o in list(s.collection.objects):
    if o.type == 'EMPTY': continue
    if o.name.startswith(headnames):
        o.parent = headroot
        o.matrix_parent_inverse.identity(); o.matrix_parent_inverse.translation = (0, -.02, .11)
    else:
        o.parent = root

z = floor
area('Key light', (-1.9, -2.6, z + 1.4), (0, 0, z - .5), 1.3, 120, (1, .94, .85))
area('Fill light', (2.6, -2.0, z - .1), (0, 0, z - .7), 2.2, 32, (.80, .88, 1))
area('Rim light', (1.3, 2.2, z + .9), (0, 0, z - .4), 1.0, 90, (1, .93, .82))
aim = (0, -.02, z - .078)
def at(aim, deg, dist, up=.03): a = math.radians(deg); return (-math.sin(a)*dist, -math.cos(a)*dist, aim[2] + up)
camera('Camera portrait', at(aim, 20, 2.0), aim, ortho=.47)
camera('Camera face', at(aim, 12, 1.6, 0), (0, -.05, z - .035), ortho=.27)
bust = (0, 0, z - .22)
camera('Camera bust', at(bust, 20, 2.6), bust, ortho=.80)
mid = (0, 0, z - .84)
for name, deg in (('full', 20), ('front', 0), ('side', 90), ('three-quarter', 45), ('back', 155)):
    camera('Camera ' + name, at(mid, deg, 6.0, .5), mid, ortho=2.10)
s.camera = bpy.data.objects['Camera portrait']
finish.save(out, draft)
