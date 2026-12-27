"""Everything below the chin, in world centimetres: ground at 0, he faces -Y, his right is -X."""
from sculpt import *
import head as H
HC, HS, PITCH, YAW = (0, -5.6, 147.2), 1.14, 5, -7      # where the head sits, its size and nod

def to_head(P):
    x, y, z = rot(P, HC, rx=PITCH, rz=YAW); k = F(1/HS)
    return x*k, y*k, z*k

def from_head(P):
    """The way back, from the frame of the head to the world."""
    x, y, z = (p*F(HS) for p in P); c, s = (F(f(np.radians(PITCH))) for f in (np.cos, np.sin))
    y, z = c*y - s*z, s*y + c*z; c, s = (F(f(np.radians(YAW))) for f in (np.cos, np.sin))
    return c*x - s*y + F(HC[0]), s*x + c*y + F(HC[1]), z + F(HC[2])
def head_on_shoulders(P): return smin(H.head(P), torso(from_head(P))/F(HS), 2.2/HS)

STAFF = ((-27.0, -27.0), 1.15)
R_SH, R_EL, R_WR = (-17.2, .8, 126), (-26.5, 1.5, 102), (-29.0, -19.5, 109)
L_SH, L_EL, L_WR = (17.2, .8, 126), (25, 2.5, 101.5), (14.5, -17.5, 103)
L_HIP, L_KN, L_AN = (7.2, 0, 80), (8.2, -9.5, 45), (8.6, -8.5, 9)
R_HIP, R_KN, R_AN = (-7.2, 0, 80), (-8.2, -.5, 45), (-9.2, 9.5, 9)

def arm(P, sh, el, wr):
    d = chain(P, [(*sh, 4.4), (*el, 3.0)], 1)
    m = [(a*.6 + b*.4) for a, b in zip(sh, el)]
    d = smin(d, ell(P, (m[0], m[1]-.9, m[2]), (3.2, 3.4, 6.5)), 2)
    f = [(a*.72 + b*.28) for a, b in zip(el, wr)]
    d = smin(d, chain(P, [(*el, 2.7), (*f, 3.05), (*wr, 1.85)], 1.5), 1.6)
    return smin(d, sph(P, (el[0], el[1]+1.6, el[2]-.8), 1.7), 1.6)

def fist(P):
    """Right hand closed round the staff."""
    (sx, sy), sr = STAFF; wx, wy, wz = R_WR
    d = chain(P, [(wx, wy, wz, 1.85), (wx-.4, wy-3.0, wz+.8, 2.0)], .8)
    d = smin(d, ell(P, (sx-2.7, sy+2.9, wz+1.5), (1.45, 3.0, 4.0)), 1.6)
    for i in range(4):
        z = wz + 4.6 - i*1.95; R = sr + .95; pts = []
        for a, extra, r in ((168, .75, 1.0), (208, .75, 1.08), (262, .15, .98), (318, 0, .95), (372, 0, .86), (400, .05, .78)):
            t = np.radians(a - i*3); pts.append((sx + (R+extra)*np.cos(t), sy + (R+extra)*np.sin(t), z - .006*(a-180), r))
        d = smin(d, chain(P, pts, .25), .28 if i else .5)
    th = []
    for a, z, ex, r in ((140, 2.6, 1.5, 1.25), (95, 4.4, .9, 1.12), (45, 5.9, .35, 1.0), (5, 6.5, .2, .85)):
        t = np.radians(a); th.append((sx + (sr+.9+ex)*np.cos(t), sy + (sr+.9+ex)*np.sin(t), wz + z, r))
    return smin(d, chain(P, th, .4), .6)

def open_hand(P):
    """Left hand, relaxed, palm turned in."""
    w = np.array(L_WR); f = np.array([-.42, -.86, -.28]); f /= np.linalg.norm(f)
    side = np.array([-.52, .02, .85]); side -= f*(side@f); side /= np.linalg.norm(side)   # towards the thumb
    n = np.cross(side, f)                                                                    # back of the hand
    if n[0] < 0: n = -n
    def p(a, b, c, r): return (*(w + f*a + side*b + n*c), r)
    d = chain(P, [p(0, 0, 0, 1.85), p(2.4, 0, .1, 1.7)], .8)
    for b in (-2.1, -.7, .7, 2.0): d = smin(d, chain(P, [p(1.8, b*.55, .1, 1.25), p(7.2, b, .45, 1.12)], .5), .9)
    for i, (b, L) in enumerate(((-2.35, .80), (-.8, .95), (.8, 1.0), (2.3, .92))):
        c = 1.25 - .12*i
        d = smin(d, chain(P, [p(7.0, b, .4, 1.05), p(7.2+3.6*L, b*1.04, -.35*c, .92), p(7.2+5.7*L, b*1.02, -1.7*c, .84), p(7.2+6.9*L, b, -3.2*c, .7)], .25), .3)
    return smin(d, chain(P, [p(1.4, 1.5, -.5, 1.3), p(4.0, 3.5, -1.3, 1.2), p(6.6, 4.4, -1.9, .98), p(8.6, 4.5, -2.5, .78)], .4), .9)

SOLE = 1.9
def foot(P, an, yaw):
    p = rot(P, (an[0], an[1], 0), rz=yaw); z0 = SOLE
    d = chain(p, [(0, 0, 11, 2.7), (0, .6, z0+4.2, 2.7)], 1)
    d = smin(d, ell(p, (0, 2.4, z0+2.2), (2.6, 3.2, 2.5)), 1.5)
    d = smin(d, chain(p, [(0, -1, z0+4.6, 2.6), (.2, -7, z0+2.3, 2.3)], 1), 2)
    s = 1 if an[0] < 0 else -1                                      # big toe is on the inside
    d = smin(d, ell(p, (0, -9.0, z0+1.35), (4.2, 4.5, 1.6)), 1.8)
    for b, y, r in ((2.65, -14.6, 1.12), (.95, -14.7, .84), (-.55, -14.1, .78), (-1.95, -13.2, .74), (-3.2, -12.0, .7)):
        d = smin(d, chain(p, [(s*b*.92, -10.5, z0+1.35, r), (s*b, y, z0+r*.88, r)], .3), .35)
    for sg in (1, -1): d = smin(d, sph(p, (sg*2.4, .3, z0+5.6), 1.05), .9)
    return cut(d, p[2] - F(z0), .1) if False else smax(d, F(z0) - .05 - p[2], .15)

def torso(P):
    x, y, z = P; ax = np.abs(x); S = (ax, y, z)
    d = ell(P, (0, 1.5, 114), (13.5, 9.2, 17))
    d = smin(d, chain(S, [(3, 1.8, 131, 4.0), (15.5, 1.0, 127.5, 4.2)], 1), 4)              # shoulders
    d = smin(d, ell(S, (6.6, -4.0, 117), (6.2, 4.0, 5.5)), 3)                                # chest
    d = smin(d, ell(P, (0, .5, 92), (11.5, 8.6, 14)), 6)
    d = smin(d, chain(S, [(1.4, -5.0, 128.2, 1.0), (8, -4.4, 129.8, .95), (15, -1.0, 130.4, 1.0)], .8), 1.5)   # collarbones
    rib = np.exp(-((ax-9)/4.5)**2)*np.exp(-((z-109)/9)**2)*(y < 2)
    d = d - F(.20)*rib*np.sin((z + .45*ax)*1.75)
    d = cut(d, ell(P, (9, -12, 116), (11, 5.5, 18)), 3)                                      # room for the shawl
    d = cut(d, cap(P, (0, -8.4, 124), (0, -8.8, 108), .5), 2.2)
    return d

def skin(P):
    d = smin(torso(P), H.head(to_head(P), detail=False)*F(HS), 2.2)
    d = smin(d, arm(P, R_SH, R_EL, R_WR), 1.8); d = smin(d, arm(P, L_SH, L_EL, L_WR), 1.8)
    d = smin(d, fist(P), 1.0); d = smin(d, open_hand(P), .8)
    for h, k, a, yaw in ((L_HIP, L_KN, L_AN, 8), (R_HIP, R_KN, R_AN, -12)):
        l = chain(P, [(*h, 7.0), (*k, 4.1)], 2)
        c = [(p*.7 + q*.3) for p, q in zip(k, a)]
        l = smin(l, chain(P, [(*k, 3.8), (c[0], c[1]+1.2, c[2], 4.3), (*a, 2.5)], 2), 2)
        l = smin(l, ell(P, (k[0], k[1]-2.4, k[2]+.6), (2.6, 2.2, 3.0)), 1.6)
        d = smin(d, smin(l, foot(P, a, yaw), 1.5), 2)
    return d

def bare(co):
    """Skin which the shawl hides is left out, so that it can't poke through."""
    P = tuple(co[:, i].astype(F) for i in range(3)); d, edge = shawl(P, True)
    a, b = np.array(L_EL), np.array(L_WR); t = ((co-a)@(b-a))/((b-a)@(b-a))
    fore = (t > .42) & (np.linalg.norm(co - a - t[:, None]*(b-a), axis=1) < 9)
    return ~((d < 2) & (edge < -1.8) & (co[:, 2] > 77) & ~fore)

def sole(P):
    d = None
    for an, yaw in ((L_AN, 8), (R_AN, -12)):
        p = rot(P, (an[0], an[1], 0), rz=yaw); x, y, z = p; s = 1 if an[0] < 0 else -1
        a = np.sqrt((x/4.0)**2 + ((y-1.4)/5.0)**2) - 1; b = np.sqrt(((x - s*.2)/5.2)**2 + ((y+9.6)/7.0)**2) - 1
        o = smin(a*3.8, b*5, 3.5); e = smax(o, np.abs(z - SOLE*.5) - SOLE*.5 + .12, .3)
        d = e if d is None else np.minimum(d, e)
    return d

# ---- cloth
def fold(t, sharp=.62):
    s = np.sin(t); return np.sign(s)*np.abs(s)**F(sharp)

def dhoti(P):
    x, y, z = P; ax = np.abs(x)
    d = ell(P, (0, .6, 84), (14.2, 11.2, 13))
    legs = None
    for h, k in ((L_HIP, L_KN), (R_HIP, R_KN)):
        e = [h[i] + (k[i]-h[i])*1.12 for i in range(3)]
        l = cap(P, (h[0], h[1], h[2]), e, 9.6, 9.8)
        legs = l if legs is None else smin(legs, l, 5.5)
    d = smin(d, legs, 5) + F(2.2)*step(72, 84, z)
    base = d
    n = noise(x, y, z*.35, 6.)
    grow = np.clip((93 - z)/30, 0, 1)
    cy = -10.5*np.clip((82-z)/37, 0, 1)*step(-7, 7, x)             # follows the leg which is in front
    ang = np.arctan2(y - 1 - cy, x*.8); grow = grow*np.clip((np.hypot(y - 1 - cy, x) - 6)/5, 0, 1)
    d = d - F(.85)*grow*fold(ang*13 + 2.2*n + .05*z)*np.clip((ax-1.5)/4+.35, 0, 1)
    d = d - F(.35)*grow*fold(ang*29 + 3*n)
    # hanging cloth sags in arcs over the thighs
    arc = np.exp(-((z-74)/13)**2)*(y < 0)
    d = d - F(.22)*arc*np.sin((z + .05*(ax-7)**2)*.7 + 2*n)
    # the pleats tucked in at the front
    xx = x + .5 + .02*(z-85); w = 3.0 + .11*(88 - z)
    pl = smax(np.abs(xx) - w, np.abs(y + 11.6 - 2.2*step(72, 84, z) + .035*(88-z) - .75*fold(xx*(9.5/w)*1.15 + .4*n, .8)) - .75, .6)
    pl = smax(pl, z - 90, .6)
    d = smin(d, pl, 1.1)
    hem = 41.5 + 1.0*np.sin(ang*3+1) + .9*n - 2.0*np.exp(-(xx/7)**2)*(y < 0)
    body = smax(d, hem - z, .5)
    inner = smax(base + 2.3, z - 74, 3)
    d = smax(body, -inner, .35)
    d = smax(d, z - 95, .8)
    return d

def shawl(P, base_only=False):
    x, y, z = P
    q = ell(P, (0, 1.3, 114), (15.0, 11.6, 18.5))
    q = smin(q, chain(P, [(5, 1.8, 131, 6.3), (16.4, 1.2, 125.6, 5.3)], 2), 5)
    q = smin(q, cap((x, (y-.6)*F(1.2), z), (0, 0, 104), (0, 0, 58), 14.0, 19.5), 6)
    q = smin(q, chain(P, [(*L_SH, 5.4), (L_EL[0], L_EL[1], L_EL[2], 5.4)], 2), 4)
    e = [a*.36 + b*.64 for a, b in zip(L_EL, L_WR)]
    fore = chain(P, [(*L_EL, 5.7), (*e, 4.5)], 1.5)
    # cloth hanging from the forearm
    ex, ey = L_EL[0], L_EL[1]; dx, dy = e[0]-ex, e[1]-ey; L2 = dx*dx + dy*dy
    t = np.clip(((x-ex)*dx + (y-ey)*dy)/L2, 0, 1)
    side = ((x-ex)*dy - (y-ey)*dx)/np.sqrt(L2)
    along = np.sqrt((x-ex-t*dx)**2 + (y-ey-t*dy)**2)
    n = noise(x, y, z*.4, 7.)
    # folds fan out from the left shoulder, where the shawl is gathered
    cx, cz = 13.5, 134.
    r = np.sqrt((x-cx)**2 + (z-cz)**2 + 1)
    phi = np.arctan2(x-cx, cz-z)
    amp = np.clip((r-5)/22, 0, 1)
    f1 = fold(phi*17 + .10*y*np.sign(-y+.001)*.4 + 1.7*n + (y > 1.5)*1.3, .7)
    f2 = np.sin(phi*39 + 2.6*n + .1*y)
    base = q
    q = q - (F(.95)*amp*f1 + F(.32)*amp*f2)
    hang = smax(along - 2.9 - 1.05*fold(t*15 + 1.2*n + .02*z, .8)*np.clip((103-z)/14, 0, 1), z - 103, 2)
    q = smin(q, smin(fore, hang, 3) - F(.3)*np.sin((x*.7 - y*.7 + z*.55)*1.0 + 2*n), 3)
    # the edge across the chest, from the left of the neck to under the right arm
    line = 133.5 + 1.42*(x - 5.5) + .012*(x-5.5)**2*(x < 5.5)*-1
    edge = (z - line)/1.74                                        # above the edge is bare
    edge = np.maximum(edge, -(x + 17.0 - .15*np.clip(z-100, -30, 20)) )
    roll = np.exp(-((edge + 1.6)/1.5)**2) + .55*np.exp(-((edge + 5.0)/1.1)**2) + .35*np.exp(-((edge+8.2)/1.0)**2)
    q = q - F(.85)*roll
    if base_only: return smin(base, fore, 3), edge
    neck = cap(P, (0, 1.0, 126), (0, -2, 146), 6.6, 6.2)          # stays clear of the neck
    hem = 71 - .22*x + 1.3*np.sin(x*.33) + 1.3*n + 3.5*(y > 2)
    hem = np.where(t*0 + (x > 13), hem - 1.0, hem)
    outer = smax(smax(q, edge, .9), hem - z, .7)
    outer = cut(outer, neck, 1.2)
    inner = smax(smin(base, smin(fore, along - 2.6, 3), 3) + 2.4, z - 92, 5)
    return smax(outer, -inner, .5)

LINEN, LINEN_D = np.array((.70, .655, .565)), np.array((.29, .235, .185))
def paint_cloth(co, c1, c2, tint=1., border=None):
    n = noise(*co.T.astype(F), 9.); m = noise(*co.T.astype(F), 2.)
    c = np.tile(LINEN*tint, (len(co), 1))*(1 + .05*n + .03*m)[:, None]
    c = mix(c, LINEN_D*tint, step(.0, -.55, c1)*.55); c = mix(c, LINEN_D*tint, step(-.1, -2.2, c2)*.6)
    return mix(c, np.array((.83, .79, .70)), step(.10, .55, c1)*.5)

def paint_skin(co, c1, c2):
    x, y, z = co.T; c = H.flesh(co, c1*1.0, c2)
    # at the neck, use the very same paint as the head
    c = mix(c, H.SKIN_R, .25*np.exp(-((z-46)/5)**2)*(y < -1))
    return mix(c, H.SKIN_D, .25*step(9, 2, z))
def paint_leather(co, c1, c2):
    n = noise(*co.T.astype(F), 2.); c = np.tile(np.array((.17, .085, .045)), (len(co), 1))*(1+.2*n)[:, None]
    return mix(c, np.array((.33, .19, .11)), step(.1, .5, c1)*.6)

def ground(P):
    x, y, z = P; r = np.sqrt(x*x + y*y)
    n = noise(x, y, 0*z, 9.) + .5*noise(x, y, 0*z, 3.5)
    top = z + .15 + (.32*n + .45)*step(9, 16, np.minimum(np.hypot(x-9, (y+14)*.75), np.hypot(x+9, (y-4)*.75)))
    d = smax(smax(r - 41, top, 1.0), -4.2 - z, .3)
    for i, (a, rr, s) in enumerate(((25, 31, 3.2), (38, 34, 1.9), (205, 33, 2.6), (150, 30, 1.8), (300, 34, 2.2), (262, 30, 1.2), (95, 32, 2.4), (330, 27, 1.1))):
        t = np.radians(a); d = smin(d, ell(P, (rr*np.cos(t), rr*np.sin(t), -.2), (s*1.3, s, s*.75)) + .3*noise(x, y, z, 1.8), .4)
    return d
def paint_ground(co, c1, c2):
    x, y, z = co.T; n = noise(*co.T.astype(F), 7.); m = noise(*co.T.astype(F), 1.2)
    c = np.tile(np.array((.27, .165, .095)), (len(co), 1))*(1+.22*n+.16*m)[:, None]
    c = mix(c, np.array((.26, .24, .21)), step(.35, .9, z)); return mix(c, np.array((.10, .06, .04)), step(0, -.8, c2)*.5)
def plinth(P):
    x, y, z = P; r = np.sqrt(x*x + y*y)
    d = smax(r - 43.5 - .8*np.exp(-((z+9.6)/1.0)**2) + .8*np.exp(-((z+6.8)/.8)**2), np.abs(z + 7.2) - 4, .7)
    return d
def paint_wood(co, c1, c2):
    x, y, z = co.T; g = noise(np.arctan2(y, x).astype(F)*2, (z*2).astype(F), (0*x).astype(F), .5)
    return np.tile(np.array((.075, .042, .027)), (len(co), 1))*(1 + .25*g)[:, None]
