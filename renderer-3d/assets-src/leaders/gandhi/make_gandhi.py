"""blender -b --python make_gandhi.py -- <existing outdir> [draft]    Builds gandhi.blend and gandhi-light.glb there. Pictures: render.py"""
import sys, os; here = os.path.dirname(os.path.abspath(__file__)); sys.path[:0] = [here, here + '/../common']
from sculpt import *; from scene import *; import head as H, body as B
args = sys.argv[sys.argv.index('--')+1:]; out = args[0]; draft = 'draft' in args
bpy.ops.wm.read_factory_settings(use_empty=True); s = setup(12 if draft else 96)
sk = material('Skin', .62, bump=.12, scale=900); hr = material('Hair', .8); cl = material('Cotton', .92, bump=.22, scale=700, spec=.1)
le = material('Leather', .7); st = material('Earth', .95, bump=.4, scale=260, spec=.1); wd = material('Wood', .6)
k = 1.35 if draft else 1

import sculpt, tempfile
if draft: sculpt.CACHE = out + '/cache'; os.makedirs(sculpt.CACHE, exist_ok=True); sculpt.REDO = args[1:]
headobs = H.make(sk, hr, .15 if draft else .11, B.head_on_shoulders)
root = bpy.data.objects.new('Head root', None); s.collection.objects.link(root); root.empty_display_size = .05
for o in headobs: o.parent = root
root.location = [v*.01 for v in B.HC]; root.scale = (B.HS,)*3; root.rotation_euler = (math.radians(B.PITCH), 0, math.radians(B.YAW))
def neckcut(c):
    p = B.to_head((c[:, 0].astype(F), c[:, 1].astype(F), c[:, 2].astype(F))); return ((p[2] < -12.4) | ((np.hypot(p[0], p[1] - 3.7) > 7.5) & (p[2] < -8.8) & (p[1] > -3.2))) & B.bare(c)
C = lambda f: (lambda co, a, b: f(co, a, b))
later('Body', B.skin, (-36, -37, 78), (32, 13, 137), .3*k, B.paint_skin, sk, clip=neckcut)
later('Legs', B.skin, (-19, -28, 1), (19, 20, 79), .3*k, B.paint_skin, sk)
later('Sandals', B.sole, (-19, -30, -1), (19, 22, 4), .22*k, B.paint_leather, le)
later('Dhoti', B.dhoti, (-24, -26, 34), (25, 20, 99), .36*k, lambda *a: B.paint_cloth(*a, tint=.95), cl)
later('Shawl', B.shawl, (-26, -27, 62), (37, 22, 141), .36*k, B.paint_cloth, cl)
later('Ground', B.ground, (-43, -43, -5), (43, 43, 5), .6*k, B.paint_ground, st)
later('Plinth', B.plinth, (-46, -46, -12.5), (46, 46, -2.5), .7*k, B.paint_wood, wd)
build_all()

# staff of bamboo
bam = material('Bamboo', .6, attr=False, rgb=(.30, .175, .075)); (sx, sy), sr = B.STAFF
zs, rs = [], []
z = 0.
while z < 158:
    for dz, rr in ((0, 1.0), (.8, 1.0), (1.2, 1.16), (1.7, 1.16), (2.1, 1.0), (15, .95)):
        zs.append(z + dz); rs.append(rr*(1 - .0008*z))
    z += 19
cu = curve('Staff', [(sx + .25*math.sin(z*.05), sy + .2*math.cos(z*.043), z) for z in zs], sr, bam, radii=rs)
cu.data.splines[0].type = 'POLY'; cu.data.bevel_resolution = 8
# sandal straps
import numpy as np
strap = material('Strap', .7, attr=False, rgb=(.12, .055, .03))
for an, yaw, nm in ((B.L_AN, 8, 'left'), (B.R_AN, -12, 'right')):
    c, d = math.cos(math.radians(yaw)), math.sin(math.radians(yaw)); sg = 1 if an[0] < 0 else -1
    def w(p): return (an[0] + c*p[0] - d*p[1], an[1] + d*p[0] + c*p[1], p[2])
    for i, pts in enumerate(([(sg*1.8, -13.4, 1.6), (sg*1.75, -12.6, 4.3), (sg*3.0, -9, 5.1), (sg*4.6, -6, 3.6), (sg*4.6, -4.6, 1.4)],
                             [(sg*1.8, -13.4, 1.6), (sg*1.7, -12.6, 4.3), (-sg*1.6, -9.4, 5.2), (-sg*4.4, -6, 3.7), (-sg*4.5, -4.6, 1.4)])):
        curve(f'Strap {nm} {i+1}', [w(p) for p in pts], .5, strap)
for o in s.collection.objects:
    if o.type == 'CURVE' and o.name.startswith('Spectacles'): o.data.resolution_u = 8
# light and cameras
area('Key light', (-1.9, -2.6, 3.1), (0, 0, 1.2), 1.3, 135, (1, .95, .87)); area('Fill light', (2.6, -2.0, 1.5), (0, 0, 1.0), 2.2, 34, (.82, .90, 1))
area('Rim light', (1.3, 2.4, 2.6), (0, 0, 1.2), 1.0, 95, (1, .93, .82))
cams = dict(full=camera('Camera full', (-1.4, -4.9, 1.3), (0, 0, .77), lens=88), front=camera('Camera front', (0, -5.1, 1.1), (0, 0, .77), lens=88),
    back=camera('Camera back', (2.2, 4.6, 1.45), (0, 0, .77), lens=88), side=camera('Camera side', (-5.1, -.4, 1.1), (0, 0, .77), lens=88),
    portrait=camera('Camera portrait', (-.95, -2.6, 1.56), (-.005, -.03, 1.40), ortho=.60), face=camera('Camera face', (-.35, -1.6, 1.52), (0, -.06, 1.455), ortho=.36))
which = [a for a in args[1:] if a in cams] or list(cams)
s.camera = cams['full']
if not draft:
    import finish; finish.save(out)
if draft:
    for n in which: shot(cams[n], f'{out}/{n}.png', 460, 460 if n in ('portrait', 'face') else 690)
