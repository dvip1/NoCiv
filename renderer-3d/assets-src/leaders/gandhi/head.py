"""The head, in its own frame: centimetres, face towards -Y, eyes at height 0."""
from sculpt import *
EYE = (3.15, -6.75, 0.0); ER = 1.32

def ear(P, s):
    x, y, z = P
    q = rot((x*s, y, z), (7.1, .3, -1.3), rx=-10, rz=28)   # local: x outwards, y backwards, z up
    x, y, z = q
    # outline: wide at the top, narrow at the lobe
    w = 1.95 + .13*np.clip(z, -4, 3)
    r = np.sqrt(((y-.9)/w)**2 + (z/3.3)**2)
    out = (r - 1)*2.0
    disc = smax(out, np.abs(x - .55*r*r - .35) - .28, .35)
    rim = np.sqrt((out+.18)**2 + (x-1.0)**2) - .36
    rim = smax(rim, -(y + 1.5 + .25*z), .5)
    d = smin(disc, rim, .35)
    anti = np.sqrt(((r-.62)*2.1)**2 + (x-.72)**2) - .26
    d = smin(d, smax(anti, -(y-.6), .4), .3)
    d = smin(d, ell(q, (.25, -.1, -2.5), (.6, 1.05, 1.0)), .7)     # lobe
    d = smin(d, ell(q, (-.7, -.4, -1.9), (.9, 1.0, 1.3)), .8)        # grown to the cheek
    d = smin(d, ell(q, (-.35, .4, -.6), (.75, 1.5, 2.2)), .5)         # back of the bowl
    d = cut(d, ell(q, (1.25, .15, -.5), (.95, .8, 1.2)), .4)          # concha
    d = smin(d, ell(q, (.55, -1.05, -.7), (.5, .5, .75)), .4)         # tragus
    return d

def skull(P):
    x, y, z = P; ax = np.abs(x); S = (ax, y, z)
    d = ell(P, (0, .9, 3.3), (7.15, 9.1, 8.2))
    d = smin(d, ell(P, (0, -3.0, 4.6), (6.0, 5.9, 5.6)), 3)           # high forehead
    d = smin(d, ell(P, (0, -2.0, -3.4), (5.7, 6.0, 7.4)), 2.5)
    d = smin(d, cap(S, (4.5, -.2, -5.9), (1.1, -6.5, -9.8), 1.2, 1.45), 2.4)   # jaw
    d = smin(d, ell(P, (0, -7.0, -10.0), (1.9, 1.7, 1.5)), 1.5)       # chin
    d = smin(d, ell(S, (4.45, -5.5, -2.3), (1.9, 1.9, 1.5)), 2.2)      # cheekbone
    d = smin(d, ell(S, (3.4, -6.75, -3.2), (1.7, 1.45, 1.6)), 2.4)     # cheek, lifted by the smile
    d = smin(d, cap(S, (1.0, -8.1, 1.55), (5.0, -6.2, 1.75), .95, .8), 1.3)   # brow
    d = cut(d, ell(S, (5.9, -5.6, -6.3), (1.4, 2.2, 2.3)), 2.8)       # hollow cheek
    d = cut(d, ell(S, (7.4, -4.3, 2.6), (1.2, 2.8, 2.6)), 2.0)        # temple
    d = cut(d, ell(S, (3.1, -9.2, -.1), (2.0, 1.75, 1.35)), 1.3)      # eye socket
    return d

def lids(S):
    x, y, z = S
    ball = sph(S, EYE, ER + .2)
    dx = (x - EYE[0])
    up = z - (.47 - .15*dx*dx - .07*dx)          # upper lid line, slightly heavy
    lo = -(z + .42 - .10*dx*dx + .02*dx)
    opening = smax(smax(up, lo, .1), np.abs(dx) - 1.6, .1)
    return smax(ball, -smax(opening, y - EYE[1] - .2, .1), .13)

def smile(ax): return -7.45 + .12*ax*ax             # height of the mouth line

def head(P, detail=True):
    x, y, z = P; ax = np.abs(x); S = (ax, y, z)
    d = skull(P)
    d = smin(d, ell(P, (0, -6.9, -6.6), (3.0, 2.2, 2.5)), 1.6)        # around the mouth
    n = chain(P, [(0, -7.9, 1.3, .8), (0, -9.7, -1.0, .86), (0, -11.0, -3.2, 1.05), (0, -11.15, -4.15, 1.12)], .8)
    n = smin(n, ell(S, (1.3, -9.7, -4.1), (.88, 1.25, .92)), .55)      # nostril wings
    n = smin(n, cap(P, (0, -10.4, -4.8), (0, -8.8, -5.2), .45), .5)
    n = cut(n, ell(S, (.72, -10.2, -5.15), (.42, .75, .5)), .25)
    d = smin(d, n, .95)
    # pouches and lids
    l = lids(S)
    d = smin(cut(d, sph(S, EYE, ER + .05), .1), l, .55)
    d = cut(d, sph(S, EYE, ER - .03), .05)
    # lids overlap with the opening, which must stay open
    dx = ax - EYE[0]
    op = smax(smax(z - (.47 - .15*dx*dx - .07*dx), -(z + .42 - .10*dx*dx + .02*dx), .1), np.abs(dx) - 1.6, .1)
    op = smax(op, y - EYE[1] + .1, .1)
    d = cut(d, op, .14)
    d = smin(d, chain(S, [(2.0, -8.0, -1.1, .15), (3.2, -7.9, -1.4, .2), (4.4, -7.2, -1.1, .15)], .4), 1.1)
    # lips
    m = smile(ax)
    lipy = -8.95 + .13*ax*ax
    low = np.sqrt(((y - lipy - .1)/.62)**2 + ((z - m + .52)/.56)**2)
    d = smin(d, smax((low - 1)*.5, ax - 2.7, .9), .35)
    upl = np.sqrt(((y - lipy)/.6)**2 + ((z - m - .42)/.45)**2)
    d = smin(d, smax((upl - 1)*.45, ax - 2.5, .8), .35)
    ml = smax(np.sqrt(((y - lipy + .55)/2.2)**2 + (z - m)**2) - .12, ax - 3.4, .3)
    d = cut(d, ml, .22)
    d = cut(d, sph(S, (3.5, -7.6, -6.1), .32), .8)                  # corners of the mouth
    d = cut(d, ell(P, (0, -9.2, -8.55), (1.5, .6, .35)), .7)
    # lines of age and laughter
    def crease(pts, r, k):
        return cut(d, chain(S, [(*p, r) for p in pts], .2), k)
    d = crease([(1.9, -9.75, -3.7), (2.9, -9.1, -5.1), (3.65, -8.2, -6.5), (3.75, -7.45, -7.9)], .13, .85)
    d = crease([(4.75, -6.95, .0), (5.75, -5.8, .45)], .06, .3)
    d = crease([(4.75, -6.9, -.35), (5.8, -5.75, -.45)], .06, .3)
    d = crease([(4.6, -7.0, -.7), (5.6, -5.95, -1.2)], .06, .3)
    # ears
    for s in (1, -1): d = smin(d, ear(P, s), .5)
    if detail:
        w = np.exp(-(x/4.6)**2)*np.clip((-y-3)/3, 0, 1)
        for h_, a in ((3.55, .10), (4.6, .12), (5.7, .10), (6.75, .06)):
            zz = z - h_ - .25*np.cos(x*.75 + h_) + .02*x*x
            d = d + F(a)*w*np.exp(-(zz/.17)**2) - F(a*.5)*w*np.exp(-(zz/.55)**2)
    # neck
    nk = cap(P, (0, 2.6, -6), (0, 4.4, -19), 4.2, 4.7)
    nk = smin(nk, cap(S, (4.6, 2.4, -5.5), (1.5, -.3, -19.3), .8, .7), 1.4)
    nk = smin(nk, ell(P, (0, -.45, -13.4), (.6, .6, 1.0)), 1.3)
    return smin(d, nk, 1.6)

def moustache(P):
    x, y, z = P; ax = np.abs(x); S = (ax, y, z)
    d = chain(S, [(.1, -9.6, -5.6, .45), (1.4, -9.45, -5.75, .62), (2.5, -8.9, -6.0, .48), (3.2, -8.35, -6.35, .16)], .5)
    return d
def brows(P):
    x, y, z = P; S = (np.abs(x), y, z)
    d = chain(S, [(1.3, -8.85, 2.35, .24), (2.7, -8.5, 2.6, .34), (4.1, -7.65, 2.3, .3), (4.9, -6.95, 1.8, .2)], .4)
    return d

def V3(*a): return np.array(a)
SKIN, SKIN_D, SKIN_R = V3(.295, .156, .096), V3(.085, .034, .021), V3(.33, .118, .075)
GREY = V3(.50, .47, .43)
def flesh(co, c1, c2):
    n = noise(*co.T.astype(F), 3.2)*.5 + noise(*(co.T.astype(F)+9), 1.1)*.3
    c = np.tile(SKIN, (len(co), 1))*(1 + .10*n)[:, None]
    c = mix(c, SKIN_D, step(-.05, -.55, c1)*.75)
    c = mix(c, SKIN_D, step(-.3, -2.2, c2)*.35)
    return mix(c, V3(.47, .27, .165), step(.12, .5, c1)*.30)

def hair_mask(co):
    x, y, z = co.T; ax = np.abs(x); M = noise(*co.T.astype(F), 2.)
    side = step(4.3, 6.2, np.where(y > 4, 9., ax) + .5*M)
    top = step(7.4, 4.6, z - .10*np.clip(y, 0, 9) + .8*M)
    front = step(-4.4, -2.6, y + .35*(z-2) + .5*M)
    low = step(-3.4, -1.0, z + .4*M)
    nape = np.where(y > 2.5, step(-7.6, -5.0, z + .5*M), low)
    ear_ = step(7.3, 7.6, ax)*step(-3, -1.5, y)*step(4.5, 3, z)*step(6, 4.5, y)
    return side*top*front*nape*(1 - ear_)

def paint_head(co, c1, c2):
    x, y, z = co.T; ax = np.abs(x); c = flesh(co, c1, c2)
    def spot(p, r, col, a):
        nonlocal c
        c = mix(c, col, a*np.exp(-((ax-p[0])/r[0])**2 - ((y-p[1])/r[1])**2 - ((z-p[2])/r[2])**2))
    spot((0, -11.5, -3.8), (1.7, 2, 1.5), SKIN_R, .7)
    spot((4.6, -7, -3.2), (2, 2.5, 1.6), SKIN_R, .55)
    spot((8.3, 1, -1.5), (1.6, 3, 4.2), SKIN_R, .35)
    spot((3.2, -8, -.9), (2.1, 2, 1.0), V3(.20, .09, .06), .35)
    spot((3.2, -8, .8), (2.1, 2, .7), V3(.20, .09, .06), .35)
    m = smile(ax); lip = np.exp(-((z-m+.35)/.62)**2)*step(2.7, 2.0, ax)*step(-8, -8.8, y)
    c = mix(c, V3(.33, .115, .085), lip*.75)
    # short grey hair at the sides and back, and stubble
    N = noise(*co.T.astype(F), .5)
    c = mix(c, GREY*(.50 + .1*N)[:, None], hair_mask(co)*.62)
    beard = step(-5.6, -8.4, z + .4*ax*0)*step(1, -2.5, y)*step(-13, -11, z)
    c = mix(c, GREY*.8, np.clip(beard*(.16 + .10*N), 0, 1))
    return c
def paint_hair(co, c1, c2):
    n = noise(*co.T.astype(F), .5)
    c = np.tile(V3(.58, .55, .50), (len(co), 1))*(1 + .16*n)[:, None]
    return mix(c, V3(.12, .10, .085), step(.05, -.35, c1)*.8)

def strands(name, src, count, flow, length, radius, mat, mask=None, lift=.25, seed=1, tone=(.56, .53, .49)):
    """Short tapered hairs, combed over a painted surface. flow(co) -> direction."""
    rng = np.random.default_rng(seed); me = src.data
    n = len(me.vertices); co = np.empty(n*3, F); me.vertices.foreach_get("co", co); co = co.reshape(-1, 3)/SCALE
    no = np.empty(n*3, F); me.vertices.foreach_get("normal", no); no = no.reshape(-1, 3)
    w = np.ones(n) if mask is None else mask(co, no).astype(float)
    w[w < .12] = 0
    pick = rng.choice(n, min(count, int((w > .02).sum())), replace=False, p=w/w.sum()); p, N = co[pick], no[pick]
    p = p + rng.normal(0, .05, p.shape)
    d = flow(p) + rng.normal(0, .16, p.shape); d -= (d*N).sum(1)[:, None]*N
    d /= np.linalg.norm(d, axis=1)[:, None] + 1e-6; side = np.cross(d, N)
    L = length*rng.uniform(.65, 1.25, len(p))[:, None]; m = len(p)
    rings = []
    for t, r in ((0, .9), (.4, 1.), (.75, .7)):
        c = p + d*L*t + N*(L*lift*(t - .75*t*t) + radius*.3)
        rings += [c + side*radius*r, c + N*radius*r*.9, c - side*radius*r]
    tip = p + d*L + N*L*lift*.2
    v = np.stack(rings + [tip], 1).reshape(-1, 3); b = np.arange(m)[:, None]*10
    fs = []
    for k in (0, 3):
        for i, j in ((0, 1), (1, 2), (2, 0)): fs.append(b + np.array([[k+i, k+j, k+3+j, k+3+i]]))
    quads = np.concatenate(fs); tris = np.concatenate([b + np.array([[6+i, 6+j, 9]]) for i, j in ((0, 1), (1, 2), (2, 0))])
    out = bpy.data.meshes.new(name); out.from_pydata((v*SCALE).tolist(), [], quads.tolist() + tris.tolist())
    c = np.array(tone)[None]*rng.uniform(.62, 1.22, (m, 1)); shade = np.array([.55]*3 + [.95]*3 + [1.05]*3 + [1.1])
    c = (c[:, None, :]*shade[None, :, None]).reshape(-1, 3)
    a = out.color_attributes.new("Paint", 'FLOAT_COLOR', 'POINT')
    a.data.foreach_set("color", np.concatenate([c, np.ones((len(c), 1))], 1).astype(F).ravel())
    out.materials.append(mat); out.shade_smooth()
    o = bpy.data.objects.new(name, out); bpy.context.scene.collection.objects.link(o); return o

def sgn(p): return np.sign(p[:, :1])
def make(skin, hair, h=.13, field=None):
    """All of the head above the neck cut, in its own frame."""
    import eyes
    hd = build('Head', field or head, (-10.5, -14, -16), (10.5, 12.5, 13), h, paint_head, skin, clip=lambda c: (c[:, 2] > -13.1) & ((np.hypot(c[:, 0], c[:, 1] - 3.7) < 7.7) | (c[:, 2] > -9) | (c[:, 1] < -3)))
    mo = build('Moustache', moustache, (-5, -12, -9), (5, -6, -4), .1, paint_hair, hair, cav=3)
    br = build('Eyebrows', brows, (-6.5, -10.5, 0), (6.5, -5, 4), .1, paint_hair, hair, cav=3)
    obs = [hd, mo, br]
    obs.append(strands('Moustache hair', mo, 1500, lambda p: np.concatenate([sgn(p)*(.35 + .28*np.abs(p[:, :1])), 0*p[:, :1], -.8 + .1*np.abs(p[:, :1])], 1), .85, .045, hair, lambda c, n: (n[:, 1] < .3)))
    obs.append(strands('Eyebrow hair', br, 420, lambda p: np.concatenate([sgn(p), .45*np.abs(p[:, :1])*.4, .55 - .28*np.abs(p[:, :1])], 1), .8, .04, hair, lambda c, n: (n[:, 1] < .3), lift=.4))
    obs.append(strands('Side hair', hd, 6500, lambda p: np.concatenate([0*p[:, :1], 0*p[:, :1] + .75, 0*p[:, :1] - .8], 1), .62, .035, hair, lambda c, n: hair_mask(c)**1.5, lift=.45, tone=(.47, .44, .41)))
    return obs + eyes.make()
