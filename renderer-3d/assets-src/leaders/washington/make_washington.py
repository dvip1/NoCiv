"""blender -b --python make_washington.py -- <existing outdir> [draft]
Builds washington.blend and washington-light.glb there. Pictures: render.py"""
import sys, os
here = os.path.dirname(os.path.abspath(__file__)); sys.path[:0] = [here, here + '/../common']
sys.dont_write_bytecode = True
import math, bpy
from sculpt import *; from scene import *
import sculpt, head as H, hair as Hr, uniform as U, face, finish

args = sys.argv[sys.argv.index('--')+1:]; out = args[0]; draft = 'draft' in args
bpy.ops.wm.read_factory_settings(use_empty=True); s = setup(96)
k = 1.5 if draft else 1

sk = material('Skin', .62, bump=.10, scale=900)
hr = material('Hair', .78)
mats = dict(wool=material('Wool', .9, bump=.25, scale=900, spec=.12), linen=material('Linen', .85, bump=.15, scale=1200, spec=.15),
            wood=material('Wood', .5))

faceobs = H.make(sk, hr, .16 if draft else .11)
hairobs = Hr.make(hr, .2 if draft else .14, 6000 if draft else 15000)
U.jobs(mats, k); build_all()
details = U.details()

face.add([o for o in faceobs if not o.name.startswith('Eye ')])

# everything is built around the eyes; stand the socle on the ground and turn the head a little
floor = (-U.BOTTOM + 12)*.01
def empty(name, loc, parent=None):
    o = bpy.data.objects.new(name, None); s.collection.objects.link(o); o.empty_display_size = .03
    o.location = loc; o.parent = parent; return o
root = empty('Washington', (0, 0, floor))
headroot = empty('Head turn', (0, .02, -.11), root)
headroot.rotation_euler = (math.radians(-2), 0, math.radians(-9))
bpy.context.view_layer.update()
headnames = ('Head', 'Eyebrow', 'Eye ', 'Hair', 'Ribbon')
for o in list(s.collection.objects):
    if o.type == 'EMPTY': continue
    if o.name.startswith(headnames):
        o.parent = headroot
        o.matrix_parent_inverse.identity(); o.matrix_parent_inverse.translation = (0, -.02, .11)
    else:
        o.parent = root

z = floor
area('Key light', (-1.1, -1.5, z + .75), (0, 0, z - .1), .7, 30, (1, .94, .85))
area('Fill light', (1.5, -1.2, z + .05), (0, 0, z - .1), 1.4, 8, (.80, .88, 1))
area('Rim light', (.8, 1.3, z + .6), (0, 0, z), .5, 28, (1, .93, .82))
aim = (0, -.02, z - .082)
def at(deg, dist, up=.03): a = math.radians(deg); return (-math.sin(a)*dist, -math.cos(a)*dist, aim[2] + up)
camera('Camera portrait', at(20, 2.0), aim, ortho=.445)
camera('Camera front', at(0, 2.0, 0), aim, ortho=.445)
camera('Camera side', at(90, 2.0, 0), aim, ortho=.50)
camera('Camera three-quarter', at(42, 2.0), aim, ortho=.50)
camera('Camera back', at(150, 2.0, .1), aim, ortho=.55)
camera('Camera face', at(12, 1.6, 0), (0, -.05, z - .035), ortho=.245)
camera('Camera full', at(24, 2.4, .25), (0, 0, z - .2), ortho=.72)
s.camera = bpy.data.objects['Camera portrait']
finish.save(out, draft)
