"""The bust below the chin, in the frame of the head (centimetres, eyes at height 0):
white stock and ruffles, buff waistcoat, the blue coat with buff facings, epaulettes."""
import math, bpy
from sculpt import *
from scene import material, curve

BOTTOM = -37.

def body(P):
    """Shoulders and chest, the shape everything else is tailored to."""
    x, y, z = P; ax = np.abs(x); S = (ax, y, z)
    d = ell(P, (0, 2.6, -31), (13.5, 9.2, 13))
    d = smin(d, chain(S, [(3.0, 3.0, -17.2, 4.6), (10.5, 3.2, -20.6, 4.3), (16.5, 2.8, -24.0, 3.7)], 3), 4)   # sloping shoulders
    d = smin(d, ell(S, (16.0, 2.6, -30), (5.4, 6.0, 9)), 4)
    d = smin(d, ell(S, (6.5, -2.6, -27), (7.2, 4.4, 7)), 4)                  # chest
    d = smin(d, cap(P, (0, 2.6, -10), (0, 2.6, -22), 5.6, 6.6), 2.5)
    return d

def chest_y(x, z, off=0.):
    """Where the front of the body, grown by off, is."""
    x = np.atleast_1d(np.asarray(x, F)); z = np.broadcast_to(np.asarray(z, F), x.shape)
    lo, hi = np.full(x.shape, -16, F), np.full(x.shape, 2.6, F)
    for _ in range(22):
        m = (lo + hi)*F(.5)
        inside = body((x, m, z)) - F(off) < 0
        hi = np.where(inside, m, hi); lo = np.where(inside, lo, m)
    return lo

def vee(x, z): return np.abs(x) - (1.7 + .30*np.clip(z + 34, 0, 20))       # the open front of the coat
def lapel(x, z): return smax(-vee(x, z), vee(x, z) - F(3.3), .3)

def coat(P):
    x, y, z = P; ax = np.abs(x)
    n = noise(x, y, z, 4.)
    d = body(P) - F(.95) - F(.10)*n
    d = d - F(.22)*np.exp(-((ax - 11.5 - .25*(z + 25))/1.0)**2)*np.clip((-z - 24)/6, 0, 1)   # fold at the armpit
    d = d + F(.32)*np.exp(-((ax - 14.0 + .12*(z + 25))/.22)**2)*(z < -21)                      # sleeve seam
    front = np.clip(-(y + 1)/2, 0, 1)
    face = smax(lapel(x, z), y + F(0), .2)
    d = smin(d, smax(body(P) - F(1.55), face, .25), .15)                                       # the lapels lie on top
    hole = smax(smax(vee(x, z), y - F(0), .3), F(-40) - z, .2)
    d = cut(d, hole, .25)
    d = cut(d, cap(P, (0, 2.4, -8), (0, 2.0, -20.5), 6.5, 6.2), 1.0)
    return smax(d, F(BOTTOM) + F(.011)*x*x - z, .8)

BLUE, BUFF = np.array((.016, .034, .095)), np.array((.52, .37, .15))
def paint_coat(co, c1, c2):
    x, y, z = (co[:, i].astype(F) for i in range(3))
    n = noise(x, y, z, .5); m = noise(x, y, z, 5.)
    buff = step(-.12, .12, -lapel(x, z))*step(0, -1.5, y)
    c = mix(np.tile(BLUE, (len(co), 1)), np.tile(BUFF, (len(co), 1)), buff)
    c = c*(1 + .10*n + .07*m)[:, None]
    c = mix(c, c*.45, step(-.05, -.5, c1)*.6)
    return mix(c, np.minimum(c*1.5, 1), step(.08, .45, c1)*.5)

def waistcoat(P):
    x, y, z = P
    d = body(P) - F(.35)
    d = d + F(.3)*np.exp(-(x/.14)**2)*(y < 0)*(z < -28)
    d = cut(d, smax(np.abs(x) - (.3 + .33*np.clip(z + 31, 0, 20)), y, .2), .3)     # opens for the ruffles
    d = cut(d, cap(P, (0, 2.4, -8), (0, 2.0, -20.5), 6.4, 6.1), .8)
    return smax(d, F(BOTTOM + .1) - z, .3)
def paint_buff(co, c1, c2):
    n = noise(*co.T.astype(F), .5)
    c = np.tile(BUFF*.95, (len(co), 1))*(1 + .09*n)[:, None]
    return mix(c, BUFF*.35, step(-.05, -.5, c1)*.6)

def shirt(P):
    d = body(P) - F(.05)
    d = cut(d, cap(P, (0, 2.4, -8), (0, 2.0, -20), 6.2, 5.9), .6)
    return smax(d, F(-33) - P[2], .3)

def stock(P):
    """A high linen band round the neck, under the chin."""
    x, y, z = P
    cy = 1.5 + .0*z
    yy = y - cy - F(.05)*(z + 15)
    r = np.sqrt((x/1.04)**2 + (yy/1.0)**2)
    n = noise(x, y, z*3, 2.5)
    top = -13.2 + .17*np.clip(y + 4, 0, 12)
    wr = .16*np.sin(z*3.6 + 1.2*n + .25*x)
    d = r - F(5.85) - wr - F(.12)*n
    d = smax(d, z - top, .5); d = smax(d, F(-21) - z, .5)
    return smax(d, F(4.9) - r, .3)

def collar(P):
    """The coat's standing, turned-down collar."""
    x, y, z = P; ax = np.abs(x)
    yy = y - 2.2
    r = np.sqrt((x/1.08)**2 + yy**2)
    top = -15.3 + .18*np.clip(yy + 2, -6, 9)
    bot = top - 4.2
    flare = 6.4 + .2*(top - z)
    d = np.abs(r - flare) - F(.34)
    d = smax(smax(d, z - top, .25), bot - z, .25)
    return smax(d, -smax(ax - F(2.9) - .3*(top - z), yy + 2.5, .3), .25)           # open in front
def paint_collar(co, c1, c2):
    c = np.tile(BUFF, (len(co), 1))*(1 + .09*noise(*co.T.astype(F), .5))[:, None]
    return mix(c, c*.45, step(-.05, -.5, c1)*.6)

def paint_linen(co, c1, c2):
    n = noise(*co.T.astype(F), .7)
    c = np.tile(np.array((.74, .71, .64)), (len(co), 1))*(1 + .05*n)[:, None]
    return mix(c, np.array((.32, .28, .23)), np.clip(step(-.03, -.45, c1)*.6 + step(-.4, -2.0, c2)*.35, 0, 1))

def jabot(P):
    """Ruffles falling from the neck."""
    x, y, z = P; ax = np.abs(x)
    t = np.clip((-18.6 - z)/11, 0, 1)                                  # 0 at the throat
    half = .9 + 2.3*np.sin(np.minimum(t*1.5, 1)*math.pi*.5)*(1 - .75*np.clip((t - .55)/.45, 0, 1))
    n = noise(x, y, z, 1.3)
    tiers = z*2.6 - ax*1.15 + 1.4*n
    pleat = fold_(x*3.4 + .6*np.sin(tiers) + .5*n)
    front = y + F(0)
    x1 = np.asarray(x).ravel(); xs, zs = np.broadcast_arrays(x, z)
    ys = chest_y(np.clip(xs[:, 0, :], -4, 4), zs[:, 0, :], .95)[:, None, :]
    lift = .38*pleat*np.clip(ax/1.2 + .35, 0, 1) + .25*fold_(tiers)*np.clip(ax/half, 0, 1)
    d = np.abs(y - (ys - .35 - .7*np.sin(t*math.pi) - lift)) - F(.42)
    edge = half + .22*np.sin(tiers*2.1) - ax
    d = smax(d, -edge, .35)
    d = smax(d, z + 18.0, .4); d = smax(d, -30.2 - z, .4)
    return d
def fold_(t):
    s = np.sin(t); return np.sign(s)*np.abs(s)**F(.7)

def star(name, at, up, size, mat):
    from mathutils import Vector
    u = Vector(up).normalized(); a = u.orthogonal().normalized(); b = u.cross(a)
    pts = [Vector(at) + (a*math.cos(i*math.pi/5) + b*math.sin(i*math.pi/5))*(size if i % 2 == 0 else size*.42) for i in range(10)]
    v = [p*.01 for p in pts] + [(p + u*.18)*.01 for p in pts]
    f = [list(range(9, -1, -1)), list(range(10, 20))] + [[i, (i+1) % 10, (i+1) % 10 + 10, i + 10] for i in range(10)]
    me = bpy.data.meshes.new(name); me.from_pydata(v, [], f); me.materials.append(mat)
    o = bpy.data.objects.new(name, me); bpy.context.scene.collection.objects.link(o); return o

def button(name, at, out, r, mat):
    from mathutils import Vector
    bpy.ops.mesh.primitive_uv_sphere_add(segments=20, ring_count=10, radius=r*.01)
    o = bpy.context.object; o.name = name; o.scale = (1, 1, .45)
    o.rotation_euler = Vector(out).to_track_quat('Z', 'Y').to_euler(); o.location = Vector(at)*.01
    o.data.shade_smooth(); o.data.materials.append(mat); return o

def surface_z(x, y, off):
    """Top of the shoulder."""
    lo, hi = -40., -10.
    for _ in range(22):
        m = (lo + hi)/2
        if float(body((np.array([x], F), np.array([y], F), np.array([m], F)))[0]) - off < 0: lo = m
        else: hi = m
    return lo

def epaulettes(gold, pad):
    obs = []
    for s, nm in ((-1, 'right'), (1, 'left')):
        def p(x, y, off=1.25): return (s*x, y, surface_z(x, y, off))
        xs = np.linspace(8.6, 15.8, 14)
        v, f = [], []
        for x in xs:                                              # the strap, lying on the shoulder
            wide = 1.35 if x < 13 else 1.35 + 1.35*math.sin(min((x - 13)/2.8, 1)*math.pi*.62)
            for j in range(7):
                yy = 2.8 + (j/3 - 1)*wide
                v.append(tuple(c*.01 for c in p(x, yy, 1.3)))
        for i in range(len(xs) - 1):
            for j in range(6):
                a = i*7 + j; q = [a, a + 7, a + 8, a + 1]; f.append(q if s > 0 else q[::-1])
        me = bpy.data.meshes.new(f'Epaulette {nm}'); me.from_pydata(v, [], f); me.materials.append(pad); me.shade_smooth()
        o = bpy.data.objects.new(f'Epaulette {nm}', me); bpy.context.scene.collection.objects.link(o)
        m = o.modifiers.new('Thick', 'SOLIDIFY'); m.thickness = .0045; m.offset = 0
        obs.append(o)
        edge = []
        for i, x in enumerate(xs): edge.append(tuple(c*100 for c in v[i*7]))
        edge += [tuple(c*100 for c in v[(len(xs)-1)*7 + j]) for j in range(1, 7)]
        edge += [tuple(c*100 for c in v[i*7 + 6]) for i in range(len(xs)-2, -1, -1)]
        obs.append(curve(f'Epaulette cord {nm}', edge, .26, gold, cyclic=True))
        rng = np.random.default_rng(5 + s)
        rim = edge[9:len(edge) - 9]
        for i in range(34):                                       # fringe hanging off the end
            t = i/33*(len(rim) - 1); k = int(t); k1 = min(k + 1, len(rim) - 1); t -= k
            a = [rim[k][n]*(1 - t) + rim[k1][n]*t for n in range(3)]
            drop = 3.3 + rng.uniform(-.25, .25)
            mid = (a[0] + s*.75, a[1], a[2] - .5); end = (a[0] + s*1.25 + rng.uniform(-.1, .1), a[1] + rng.uniform(-.1, .1), a[2] - drop)
            obs.append(curve(f'Epaulette fringe {nm}', [a, mid, ((mid[0]+end[0])/2 + s*.15, end[1], (mid[2]+end[2])/2), end], .15, gold))
        for i, x in enumerate((9.9, 11.8, 13.9)):
            c = p(x, 2.8, 1.62)
            obs.append(star(f'Epaulette star {nm}', c, (s*.32, -.1, .94), .82, pad.copy() if False else gold_bright()))
    return obs
_bright = []
def gold_bright():
    if not _bright:
        m = material('Silver star', .35, attr=False, rgb=(.80, .80, .78), spec=.5)
        next(n for n in m.node_tree.nodes if n.type == 'BSDF_PRINCIPLED').inputs['Metallic'].default_value = .85
        _bright.append(m)
    return _bright[0]

def buttons(gold):
    obs = []
    for s in (-1, 1):
        for z in (-21.6, -25.0, -28.4, -31.8):
            x = s*(1.7 + .30*(z + 34) + 2.45)
            y = float(chest_y(x, z, 1.55)[0])
            obs.append(button('Button coat', (x, y - .05, z), (x*.05, -1, .15), .8, gold))
    for z in (-31.6, -34.4):
        obs.append(button('Button waistcoat', (.75, float(chest_y(.75, z, .38)[0]), z), (0, -1, .1), .5, gold))
    return obs

def ribbon(mat):
    """The black bow on the tail of his hair."""
    from hair import TIE
    x, y, z = TIE
    obs = [curve('Ribbon knot', [(1.7*math.cos(t), y + 1.55*math.sin(t), z + .2*math.sin(t)) for t in np.linspace(0, 2*math.pi, 24, endpoint=False)], .55, mat, cyclic=True)]
    for s in (-1, 1):
        obs.append(curve('Ribbon loop', [(s*.6, y + 1.4, z), (s*3.2, y + 2.2, z + 1.2), (s*4.0, y + 2.0, z - .4), (s*.8, y + 1.6, z - .5)], .4, mat))
        obs.append(curve('Ribbon end', [(s*.5, y + 1.5, z - .3), (s*1.6, y + 2.5, z - 2.6), (s*2.2, y + 2.4, z - 5.4)], .38, mat, radii=(1, 1, .7)))
    return obs

def socle(P):
    """A turned wooden foot, as under a bust on a shelf."""
    x, y, z = P; r = np.sqrt(x*x + (y - 2.4)**2)
    h = z - F(BOTTOM)
    prof = np.interp(np.clip(h, -12, 0), [-12, -10.2, -9.4, -7.5, -5, -2.4, -1.2, 0], [9.6, 9.4, 7.6, 5.0, 4.4, 6.2, 8.6, 8.8])
    d = smax(r - prof.astype(F), h, .4)
    return smax(d, F(-12) - h, .4)
def paint_wood(co, c1, c2):
    x, y, z = co.T; g = noise(np.arctan2(y, x).astype(F)*2, (z*.6).astype(F), (0*x).astype(F), .5)
    c = np.tile(np.array((.085, .044, .025)), (len(co), 1))*(1 + .28*g)[:, None]
    return mix(c, c*2.0, step(.08, .4, c1)*.5)

def jobs(mats, k):
    wool, linen, wood = mats['wool'], mats['linen'], mats['wood']
    later('Coat', coat, (-23, -13, BOTTOM - .5), (23, 15, -13), .22*k, paint_coat, wool)
    later('Waistcoat', waistcoat, (-10, -12, BOTTOM - .3), (10, 2, -14), .22*k, paint_buff, wool,
          clip=lambda c: (c[:, 1] < -1) & (np.abs(c[:, 0]) < 8))
    later('Shirt', shirt, (-9, -12, -33.5), (9, 6, -12), .25*k, paint_linen, linen, clip=lambda c: (np.abs(c[:, 0]) < 8))
    later('Stock', stock, (-7.5, -6, -21.5), (7.5, 9.5, -9), .12*k, paint_linen, linen)
    later('Collar', collar, (-11, -8, -26), (11, 13, -11), .14*k, paint_collar, wool)
    later('Jabot', jabot, (-5, -15, -30.5), (5, -3, -17.5), .11*k, paint_linen, linen, cav=3)
    later('Socle', socle, (-11, -9, BOTTOM - 12.5), (11, 14, BOTTOM + .5), .2*k, paint_wood, wood)

def details():
    gold = material('Gold', .42, attr=False, rgb=(.62, .42, .12), spec=.5)
    next(n for n in gold.node_tree.nodes if n.type == 'BSDF_PRINCIPLED').inputs['Metallic'].default_value = .8
    pad = material('Gold cloth', .6, attr=False, rgb=(.42, .28, .07), bump=.6, scale=900)
    black = material('Ribbon', .55, attr=False, rgb=(.008, .007, .007))
    return epaulettes(gold, pad) + buttons(gold) + ribbon(black)
