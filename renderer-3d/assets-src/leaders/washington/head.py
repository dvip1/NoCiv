"""Washington's head, after Houdon's life cast and bust of 1785.
In its own frame: centimetres, face towards -Y, eyes at height 0."""
from sculpt import *

EYE = (3.35, -7.0, 0.0); ER = 1.34

def mouth_z(ax): return -7.55 - .035*ax*ax          # a straight mouth, corners a little down
def mouth_y(ax): return -10.35 + .16*ax*ax          # front of the lips

def ear(P, s):
    x, y, z = P
    x, y, z = q = rot((x*s, y, z), (7.05, 1.3, -1.9), rx=-12, rz=15)   # x outwards, y backwards
    w = 1.75 + .13*np.clip(z, -4, 3)
    r = np.sqrt(((y - .5)/w)**2 + (z/3.25)**2)
    out = (r - 1)*2.0
    disc = smax(out, np.abs(x - .5*r*r - .1) - .3, .35)
    d = smin(disc, smax(np.sqrt((out + .2)**2 + (x - .72)**2) - .36, -(y + 1.3 + .25*z), .5), .35)
    d = smin(d, ell(q, (.15, -.1, -2.5), (.55, 1.0, .9)), .7)          # lobe
    d = smin(d, ell(q, (-.6, -.3, -1.2), (.9, 1.2, 1.8)), .8)          # grown to the head
    d = cut(d, ell(q, (1.05, .1, -.4), (.9, .8, 1.15)), .4)
    return smin(d, ell(q, (.4, -1.05, -.6), (.45, .5, .7)), .4)

def skull(P):
    x, y, z = P; ax = np.abs(x); S = (ax, y, z)
    d = ell(rot(P, (0, .8, 3.4), rx=-10), (0, 0, 0), (7.4, 9.3, 8.2))       # leaning back
    d = smin(d, ell(P, (0, -3.6, 3.6), (6.4, 5.9, 5.4)), 2.5)               # forehead
    d = smin(d, ell(P, (0, -2.4, -3.6), (6.5, 6.6, 7.0)), 2.5)              # broad face
    d = smin(d, cap(S, (5.0, -.6, -7.0), (2.1, -7.4, -10.4), 1.5, 1.65), 2.4)   # heavy jaw
    d = smin(d, ell(P, (0, -8.35, -10.55), (2.5, 1.85, 1.65)), 1.5)           # square chin
    d = smin(d, ell(S, (4.5, -5.5, -2.3), (1.95, 2.15, 1.8)), 2.6)             # cheekbone
    d = smin(d, ell(S, (3.4, -6.4, -5.4), (2.3, 2.2, 3.2)), 3.0)             # full cheek
    d = smin(d, ell(S, (4.0, -4.2, -7.7), (1.8, 2.8, 2.4)), 2.8)             # jowl
    d = smin(d, cap(S, (.6, -9.15, 1.75), (3.0, -9.3, 2.05), 1.05, .95), 1.3)  # brow ridge
    d = smin(d, cap(S, (3.0, -9.3, 2.05), (5.6, -6.9, 1.6), .95, .8), .9)
    d = cut(d, ell(S, (7.8, -4.4, 2.8), (1.2, 2.8, 2.8)), 2.0)               # temple
    d = cut(d, ell(S, (6.9, -6.5, -6.0), (1.1, 1.9, 2.0)), 3.0)               # lean cheek
    d = cut(d, ell(S, (3.3, -9.55, -.1), (2.15, 1.9, 1.4)), 1.2)             # eye socket
    return d

def opening(S, grow=0.):
    """Between the lids: heavy upper lid, rather narrow."""
    x, y, z = S; dx = x - F(EYE[0])
    up = z - (.27 + grow - .12*dx*dx - .03*dx)
    lo = -(z + .47 + grow - .115*dx*dx + .03*dx)
    return smax(smax(up, lo, .1), np.abs(dx) - 1.62, .1)

def nose(P):
    x, y, z = P; S = (np.abs(x), y, z)
    n = chain(P, [(0, -9.9, 1.2, .9), (0, -10.85, -.6, .85), (0, -11.45, -2.1, .9), (0, -11.8, -3.4, 1.0)], 1.2)
    n = smin(n, ell(P, (0, -11.65, -4.05), (1.1, 1.15, 1.06)), .9)             # round tip
    n = smin(n, cap(S, (.45, -9.3, .4), (1.35, -9.3, -3.0), .75, 1.0), 1.0)  # broad root and flanks
    n = smin(n, ell(S, (1.38, -10.3, -4.45), (.95, 1.2, .88)), .5)           # wings
    n = smin(n, cap(P, (0, -11.5, -4.8), (0, -9.9, -5.35), .42), .4)
    n = cut(n, ell(S, (.74, -10.8, -5.55), (.36, .7, .34)), .22)
    return n

def head(P, detail=True):
    x, y, z = P; ax = np.abs(x); S = (ax, y, z)
    d = skull(P)
    d = smin(d, ell(P, (0, -7.4, -7.0), (3.5, 2.5, 2.8)), 1.5)               # around the mouth
    d = smin(d, nose(P), .9)
    lid = sph(S, EYE, ER + .22)
    op = opening(S)
    lid = smax(lid, -smax(op, y - F(EYE[1]) - .2, .1), .12)
    d = smin(cut(d, sph(S, EYE, ER + .05), .1), lid, .5)
    d = cut(d, sph(S, EYE, ER - .03), .05)
    d = cut(d, smax(op, y - F(EYE[1]) + .1, .1), .12)
    # the fold above the upper lid, and a soft pouch below
    d = smin(d, chain(S, [(1.7, -8.4, .72, .14), (3.0, -8.85, 1.02, .24), (4.4, -8.25, .8, .26), (5.0, -7.5, .3, .14)], .4), .9)
    d = smin(d, chain(S, [(2.1, -8.2, -1.35, .18), (3.4, -8.2, -1.6, .24), (4.6, -7.5, -1.2, .15)], .4), 1.0)
    # lips: long upper lip, thin and pressed
    m = mouth_z(ax); ly = mouth_y(ax)
    up = np.sqrt(((y - ly - .62)/.7)**2 + ((z - m - .36)/.44)**2)
    d = smin(d, smax((up - 1)*.42, ax - 2.5, .8), .5)
    low = np.sqrt(((y - ly - .78)/.72)**2 + ((z - m + .56)/.52)**2)
    d = smin(d, smax((low - 1)*.5, ax - 2.35, .9), .5)
    slot = smax(smax(np.abs(z - m) - F(.095), y - ly - F(1.5), .1), ax - F(2.6), .35)   # deep, so that it can open
    d = cut(d, slot, .14)
    d = cut(d, ell(P, (0, -10.6, -9.35), (1.7, .7, .36)), .8)                # under the lip
    d = cut(d, cap(P, (0, -11.55, -5.7), (0, -11.25, -6.85), .08, .16), .5)  # philtrum
    def crease(pts, r, k):
        return cut(d, chain(S, [(*p, r) for p in pts], .2), k)
    d = crease([(2.55, -9.9, -4.5), (3.25, -9.65, -5.6), (3.75, -9.2, -7.0), (3.85, -9.0, -7.8)], .06, 1.5)
    d = crease([(5.0, -7.2, -.1), (6.0, -6.0, .3)], .05, .3)
    d = crease([(4.95, -7.2, -.6), (5.9, -6.1, -1.0)], .05, .3)
    d = smin(d, ell(S, (5.0, -6.7, .9), (1.3, 1.3, 1.5)), 1.4)                # outer end of the brow
    for s in (1, -1): d = smin(d, ear(P, s), .5)
    if detail:
        w = np.exp(-(ax/4.8)**2)*np.clip((-y - 4)/3, 0, 1)
        for h, a in ((3.9, .06), (5.1, .07), (6.3, .05)):
            zz = z - h - .2*np.cos(x*.8 + h) + .015*x*x
            d = d + F(a)*w*np.exp(-(zz/.16)**2) - F(a*.5)*w*np.exp(-(zz/.5)**2)
        for s in (-.62, .68):                                                # the two lines between the brows
            d = d + F(.07)*np.exp(-((x - s)/.14)**2 - ((z - 2.4)/1.0)**2)*np.clip((-y - 7)/2, 0, 1)
    # thick neck, soft under the chin
    nk = cap(P, (0, 1.6, -6), (0, 3.0, -21), 5.2, 5.6)
    nk = smin(nk, ell(P, (0, -4.4, -11.2), (3.4, 3.9, 2.5)), 2.2)
    nk = smin(nk, cap(S, (5.0, 2.0, -6), (1.6, -1.6, -20), .9, .8), 1.4)
    return smin(d, nk, 1.4)

def front_y(x, z):
    """Where the face begins, seen from the front."""
    ys = np.linspace(-13.5, -4, 381, dtype=F)
    d = head((F(x), ys, F(z)))
    return float(ys[np.argmax(d < 0)])

BROW = [(1.05, 1.95, .17), (1.9, 2.23, .28), (3.0, 2.5, .3), (4.1, 2.45, .23), (5.1, 1.85, .11)]   # x, z, radius
def brows(P):
    x, y, z = P; S = (np.abs(x), y, z)
    return chain(S, [(bx, front_y(bx, bz) + r*.45, bz, r) for bx, bz, r in BROW], .3)

def V3(*a): return np.array(a)
SKIN, SKIN_D, SKIN_R = V3(.50, .275, .185), V3(.20, .082, .052), V3(.47, .135, .095)
def paint_head(co, c1, c2):
    x, y, z = co.T; ax = np.abs(x)
    n = noise(*co.T.astype(F), 3.0)*.5 + noise(*(co.T.astype(F) + 9), 1.0)*.3
    c = np.tile(SKIN, (len(co), 1))*(1 + .09*n)[:, None]
    c = mix(c, SKIN_D, step(-.05, -.6, c1)*.6)
    c = mix(c, SKIN_D, step(-.35, -2.4, c2)*.3)
    c = mix(c, V3(.62, .40, .29), step(.12, .5, c1)*.25)
    def spot(p, r, col, a):
        nonlocal c
        c = mix(c, col, a*np.exp(-((ax - p[0])/r[0])**2 - ((y - p[1])/r[1])**2 - ((z - p[2])/r[2])**2))
    spot((0, -12.2, -3.8), (1.8, 2.2, 1.7), SKIN_R, .55)          # ruddy nose and cheeks
    spot((4.6, -7.6, -3.4), (2.0, 2.6, 1.9), SKIN_R, .6)
    spot((8.4, 1.6, -2.0), (1.6, 3, 4.0), SKIN_R, .3)
    spot((3.35, -8.4, -.9), (2.2, 2, 1.0), V3(.30, .14, .11), .3)
    spot((3.35, -8.4, .8), (2.2, 2, .6), V3(.32, .15, .10), .3)
    spot((0, -11, 6.5), (6, 5, 4), V3(.60, .38, .27), .35)        # pale forehead
    m = mouth_z(ax)
    lip = np.exp(-((z - m + .08)/.56)**2)*step(2.8, 2.0, ax)*step(-8.4, -9.4, y)
    c = mix(c, V3(.40, .13, .11), lip*.75)
    # inside of the mouth, seen only when it opens
    inside = step(.24, .09, np.abs(z - m))*step(.12, .45, y - mouth_y(ax))*step(2.9, 2.5, ax)*step(-7, -8, y)
    c = mix(c, V3(.085, .026, .022), inside)
    # smallpox scars and the shadow of a shaved beard
    pock = step(.45, .75, noise(*co.T.astype(F), .28))*np.exp(-(x/3.5)**2 - ((z + 3.8)/2.6)**2)*step(-7, -9, y)
    c = mix(c, SKIN_D, pock*.3)
    beard = step(-5.2, -7.8, z)*step(.5, -3, y)*step(-15, -13, z)*(1 - lip)*(1 - inside)
    return mix(c, V3(.22, .17, .16), beard*(.13 + .06*noise(*co.T.astype(F), .25)))

def teeth(P, upper):
    """A row of small teeth inside the mouth. At rest they are hidden in the lips."""
    x, y, z = P; ax = np.abs(x)
    m = mouth_z(np.minimum(ax, 2.4)); c = m + (.34 if upper else -.34)
    d = np.abs(y - (mouth_y(ax) + 1.05 + .03*ax*ax)) - F(.16)
    d = smax(d, np.abs(z - c) - F(.26), .08)
    d = smax(d, ax - F(1.75 if upper else 1.6), .15)
    gap = np.abs((ax/.55) % 1 - .5) - .46                              # thin lines between them
    return smax(d, -np.maximum(gap, -(d + F(.1))), .03)
def paint_teeth(co, c1, c2):
    x = np.abs(co[:, 0])
    c = np.tile(np.array((.42, .35, .22)), (len(co), 1))*(1 + .15*noise(*co.T.astype(F), .6))[:, None]
    return mix(c, np.array((.12, .07, .04)), step(.40, .50, np.abs((x/.55) % 1 - .5)))

def paint_brow(co, c1, c2):
    n = noise(*co.T.astype(F), .4)
    c = np.tile(V3(.26, .18, .125), (len(co), 1))*(1 + .2*n)[:, None]
    return mix(c, V3(.09, .05, .03), step(.05, -.35, c1)*.7)

def sgn(p): return np.sign(p[:, :1])

def make_eyes():
    import bpy, math
    from scene import material
    obs = []
    w = material('Eye', .22, spec=.5)
    for s, nm in ((-1, 'right'), (1, 'left')):
        bpy.ops.mesh.primitive_uv_sphere_add(segments=64, ring_count=48, radius=ER*.01)
        o = bpy.context.object; o.name = f'Eye {nm}'
        o.rotation_euler = (math.radians(90), 0, 0); bpy.ops.object.transform_apply()
        o.location = (s*EYE[0]*.01, EYE[1]*.01, EYE[2]*.01)
        a = o.data.color_attributes.new('Paint', 'FLOAT_COLOR', 'POINT')
        for v, d in zip(o.data.vertices, a.data):
            r = math.hypot(v.co.x + s*.0003, v.co.z)*100 if v.co.y < 0 else 9
            c = (.008, .008, .01) if r < .2 else (.15, .23, .30) if r < .52 else (.045, .07, .10) if r < .6 else (.55, .50, .46)
            if v.co.y < 0 and math.hypot(v.co.x*100 + .2, v.co.z*100 - .2) < .09: c = (1, 1, 1)
            d.color = (*c, 1)
        o.data.shade_smooth(); o.data.materials.append(w); obs.append(o)
    return obs

def make(skin, hairm, teethm, h):
    hd = build('Head', head, (-10.5, -15, -19), (10.5, 12.5, 13.5), h, paint_head, skin,
               clip=lambda c: (c[:, 2] > -17.5))
    br = build('Eyebrows', brows, (-6.5, -12, .5), (6.5, -5, 4), min(h, .1), paint_brow, hairm, cav=3)
    obs = [hd, br]
    for name, upper in (('Teeth upper', True), ('Teeth lower', False)):
        obs.append(build(name, lambda P, u=upper: teeth(P, u), (-2.3, -11, -9.2), (2.3, -8, -6), .07, paint_teeth, teethm, cav=2))
    obs.append(strands('Eyebrow hair', br, 900, lambda p: np.concatenate([sgn(p), .2*np.abs(p[:, :1]), .45 - .24*np.abs(p[:, :1])], 1),
                       .7, .032, hairm, lambda c, n: (n[:, 1] < .3), lift=.3, tone=(.23, .16, .11)))
    return obs + make_eyes()
