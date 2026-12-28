"""Arms, hands, breeches, boots, what he carries and the ground he stands on.
Standing as Houdon modelled him: the right hand on a cane, one leg forward. His right is -X.
Centimetres, eyes at height 0, so the ground is at GROUND."""
import math, bpy
from sculpt import *
from scene import material, curve

GROUND = -176.
# shoulder, elbow, wrist
R_ARM = ((-18.0, 3.0, -27.0), (-26.0, 4.5, -54.0), (-31.0, -8.0, -76.0))
L_ARM = ((18.0, 3.0, -27.0), (25.5, 6.0, -55.0), (25.0, -5.0, -79.0))
CANE_TOP, CANE_END = (-32.6, -13.2, -79.0), (-36.0, -22.0, GROUND)
# hip, knee, ankle, how far the foot is turned out (degrees)
R_LEG = ((-8.2, 2.5, -82.0), (-9.6, 2.0, -124.0), (-11.0, 4.0, -167.0), -16)
L_LEG = ((8.2, 2.5, -82.0), (10.2, -5.0, -123.0), (11.6, -7.0, -167.0), 20)

def unit(v):
    v = np.array(v, float); return v/np.linalg.norm(v)

def sleeve(P, arm):
    sh, el, wr = arm
    cuff = [a*.12 + b*.88 for a, b in zip(el, wr)]
    d = chain(P, [(*sh, 5.6), (*el, 4.6)], 1)
    d = smin(d, chain(P, [(*el, 4.6), (*cuff, 3.3)], 1), 2.0)
    n = noise(*P, 3.)
    r = np.sqrt((P[0] - F(el[0]))**2 + (P[1] - F(el[1]))**2 + (P[2] - F(el[2]))**2)
    return d - F(.35)*np.exp(-(r/6.5)**2)*np.sin((P[2] - .4*P[0])*1.5 + 2*n) - F(.08)*n

def along(P, arm):
    """0 at the elbow, 1 at the wrist, and the distance from the forearm."""
    _, el, wr = arm; a, b = np.array(el, F), np.array(wr, F); d = b - a
    x, y, z = (P[i] - a[i] for i in range(3))
    t = (x*d[0] + y*d[1] + z*d[2])/float(d@d)
    return t, np.sqrt((x - t*d[0])**2 + (y - t*d[1])**2 + (z - t*d[2])**2)

def cuff(P, arm):
    """The broad buff cuff turned back over the wrist."""
    t, r = along(P, arm); L = float(np.linalg.norm(np.subtract(arm[2], arm[1])))
    d = r - (F(5.0) - F(1.1)*np.clip(t, .5, 1))
    return smax(d, np.abs(t - .77)*F(L) - F(3.9), .4)

def wrist_frill(P, arm):
    t, r = along(P, arm); L = float(np.linalg.norm(np.subtract(arm[2], arm[1])))
    n = noise(*P, .8)
    d = r - (F(2.9) + F(.5)*np.sin((P[0] + P[1])*3.2 + 2*n))
    return smax(d, np.abs(t - .97)*F(L) - F(1.3), .3)

def grip(P, wrist, centre, axis, hold):
    """A hand closed round something which is `hold` thick, running along `axis`."""
    c, u = np.array(centre, float), unit(axis)
    out = np.array(wrist, float) - c; out = unit(out - u*(out@u))       # from the thing to the wrist
    v = np.cross(u, out)
    if v[1] > 0: v = -v                                                 # the fingers go round the front
    def at(angle, height, radius, r):
        a = math.radians(angle)
        return (*(c + u*height + (out*math.cos(a) + v*math.sin(a))*radius), r)
    R = hold + 1.0
    d = chain(P, [(*wrist, 2.3), at(10, .2, R + 1.3, 1.9)], 1)
    d = smin(d, chain(P, [at(0, -2.6, R + .6, 1.3), at(5, 2.4, R + .6, 1.4)], .5), 1.2)
    for i in range(4):
        h = 2.9 - i*1.85
        pts = [at(10, h*.8, R + .7, 1.05), at(60, h, R + .35, 1.02), at(120, h, R, .94), at(180, h - .1, R - .1, .88), at(230, h - .2, R - .15, .78)]
        d = smin(d, chain(P, pts, .2), .3)
    thumb = [at(0, 2.6, R + .9, 1.3), at(-55, 3.8, R + .5, 1.15), at(-115, 3.9, R + .2, .95), at(-160, 3.6, R, .85)]
    return smin(d, chain(P, thumb, .4), .7)

def cane_dir(): return unit(np.subtract(CANE_END, CANE_TOP))
def right_hand(P): return grip(P, R_ARM[2], np.add(CANE_TOP, cane_dir()*3.0), cane_dir(), .95)
HAT_GRIP = (24.0, -9.0, -87.0)
def left_hand(P): return grip(P, L_ARM[2], HAT_GRIP, (.25, 1, .06), .7)

def skin_field(P): return np.minimum(right_hand(P), left_hand(P))
def paint_skin(co, c1, c2):
    import head as H
    n = noise(*co.T.astype(F), 2.)*.6 + noise(*co.T.astype(F), .7)*.4
    c = np.tile(H.SKIN, (len(co), 1))*(1 + .09*n)[:, None]
    c = mix(c, H.SKIN_D, step(-.05, -.5, c1)*.7)
    return mix(c, H.SKIN_R, step(.1, .5, c1)*.3)

# ---- legs
def breeches(P):
    x, y, z = P
    d = ell(P, (0, 2.6, -79), (14.4, 9.4, 12))
    for hip, knee, _, _ in (R_LEG, L_LEG):
        m = [a*.5 + b*.5 for a, b in zip(hip, knee)]
        l = chain(P, [(*hip, 8.2), (m[0], m[1] - .5, m[2], 6.8), (*knee, 4.9)], 2)
        d = smin(d, l, 2.5)
    s = np.sign(x)
    n = noise(x, y, z, 3.)
    d = d - F(.10)*np.exp(-((z + 96)/10)**2)*np.sin((z + .9*np.abs(x))*1.1 + 2*n)        # pull at the fork
    d = cut(d, smax(np.abs(x) - F(.1) - .14*np.clip(-96 - z, 0, 20), z + F(95), 1), 2.0)  # two legs
    return smax(d, F(-128) - z, .4)

def legbone(P, leg):
    hip, knee, ankle, _ = leg
    calf = [a*.7 + b*.3 for a, b in zip(knee, ankle)]
    d = chain(P, [(*knee, 4.9), (calf[0], calf[1] + 1.2, calf[2], 5.4), (ankle[0], ankle[1], ankle[2], 3.7)], 2)
    return d

def foot(P, leg, grow=0.):
    _, _, an, yaw = leg
    p = rot(P, (an[0], an[1], 0), rz=yaw); g = GROUND
    d = ell(p, (0, .5, g + 7), (4.6, 5.0, 6.0))
    d = smin(d, chain(p, [(0, -1, g + 5.6, 4.0), (0, -9, g + 3.6, 3.7), (0, -13.5, g + 3.0, 2.9)], 1.5), 2)
    d = smin(d, chain(p, [(0, 0, g + 12, 3.9), (0, .2, g + 8, 4.1)], 1), 2)
    return d - F(grow)

def boots(P):
    x, y, z = P; d = None
    for leg in (R_LEG, L_LEG):
        knee = leg[1]
        l = legbone(P, leg) - F(.55)
        l = smin(l, foot(P, leg), 2.0)
        wr = np.exp(-((z - (GROUND + 17))/5)**2)
        l = l - F(.3)*wr*np.sin(z*2.2 + noise(x, y, z, 2.)*2)
        l = smax(l, z - F(knee[2] - 1), .4)
        d = l if d is None else np.minimum(d, l)
    return smax(d, F(GROUND + 1.3) - z, .3)

def boot_tops(P):
    """The brown leather turned down below the knees."""
    x, y, z = P; d = None
    for leg in (R_LEG, L_LEG):
        knee = leg[1]
        l = legbone(P, leg) - F(1.2)
        l = smax(l, np.abs(z - F(knee[2] - 5.0)) - F(4.2), .4)
        d = l if d is None else np.minimum(d, l)
    return d

def soles(P):
    x, y, z = P; d = None
    for leg in (R_LEG, L_LEG):
        _, _, an, yaw = leg
        p = rot(P, (an[0], an[1], 0), rz=yaw)
        ball = ell((p[0], p[1], p[2]*0), (0, -9.5, 0), (4.3, 6.8, 9))
        heel = ell((p[0], p[1], p[2]*0), (0, 1.0, 0), (4.2, 4.8, 9))
        s = smax(smin(ball, heel, 3), np.abs(z - F(GROUND + 1.0)) - F(1.0), .25)
        d = s if d is None else np.minimum(d, s)
    return d

def paint_flat(rgb, grain=.1, size=.8, light=1.6):
    def paint(co, c1, c2):
        n = noise(*co.T.astype(F), size)
        c = np.tile(np.array(rgb), (len(co), 1))*(1 + grain*n)[:, None]
        c = mix(c, c*.45, step(-.05, -.5, c1)*.6)
        return mix(c, np.minimum(c*light + .01, 1), step(.08, .45, c1)*.5)
    return paint

# ---- ground
def ground(P):
    x, y, z = P; r = np.sqrt(x*x + y*y)
    n = noise(x, y, 0*z, 11.) + .5*noise(x, y, 0*z, 4.)
    feet = step(9, 17, np.minimum(np.hypot(x + 11.5, y + 1), np.hypot(x - 13, y + 11)))
    top = z - F(GROUND) - (.5*n + .5)*feet
    d = smax(smax(r - 47, top, 1.0), F(GROUND - 4.2) - z, .3)
    for i, (a, rr, s) in enumerate(((20, 36, 3.4), (33, 40, 2.0), (205, 38, 2.8), (150, 34, 1.9), (300, 39, 2.3), (262, 36, 1.2), (95, 37, 2.6), (325, 31, 1.2))):
        t = np.radians(a); d = smin(d, ell(P, (rr*np.cos(t), rr*np.sin(t), GROUND), (s*1.3, s, s*.75)) + .3*noise(x, y, z, 1.8), .4)
    return d
def paint_ground(co, c1, c2):
    x, y, z = co.T; n = noise(*co.T.astype(F), 8.); m = noise(*co.T.astype(F), 1.3)
    c = np.tile(np.array((.23, .165, .085)), (len(co), 1))*(1 + .22*n + .16*m)[:, None]
    grass = step(.05, .45, noise(*co.T.astype(F), 13.) + .4*m)
    c = mix(c, np.array((.11, .14, .045))[None]*(1 + .25*m)[:, None], grass*.85)
    return mix(c, np.array((.28, .26, .23)), step(1.1, 1.8, z - GROUND))

def plinth(P):
    x, y, z = P; r = np.sqrt(x*x + y*y); h = z - F(GROUND - 7.5)
    d = r - 49.5 - .9*np.exp(-((h + 2.4)/1.0)**2) + .9*np.exp(-((h - .4)/.8)**2)
    return smax(d, np.abs(h) - 4.2, .7)
def paint_wood(co, c1, c2):
    x, y, z = co.T; g = noise(np.arctan2(y, x).astype(F)*2, (z*.6).astype(F), (0*x).astype(F), .5)
    return np.tile(np.array((.075, .042, .025)), (len(co), 1))*(1 + .28*g)[:, None]

# ---- the tricorn, held by the brim at his left side
HAT_CENTRE = (31.0, -5.0, -90.0)
def hat_frame(P):
    return rot(P, HAT_CENTRE, rx=8, ry=-68, rz=-12)

def hat(P):
    x, y, z = hat_frame(P)
    crown = smax(ell((x, y, z), (0, 0, 0), (8.6, 8.6, 7.0)), -z, .6)
    r = np.sqrt(x*x + y*y); a = np.arctan2(y, x)
    corner = np.cos(3*(a - math.pi))                                  # three corners, one of them down and forward
    up = F(6.6)*np.clip((r - 8)/5.5, 0, 1)**F(1.4)*np.clip(.55 - .75*corner, 0, 1)
    brim = smax(np.abs(z - up) - F(.45), r - (F(12.6) + F(2.6)*corner), .3)
    return smin(crown, brim*F(.7), .7)

def cockade(mat_black, mat_white):
    obs = []
    from mathutils import Euler, Vector
    R = Euler((math.radians(8), math.radians(-68), math.radians(-12)), 'XYZ').to_matrix()
    def w(x, y, z):
        """From the hat's frame to the figure: the inverse of rot()."""
        cz, sz = math.cos(math.radians(-12)), math.sin(math.radians(-12))
        cy, sy = math.cos(math.radians(-68)), math.sin(math.radians(-68))
        cx, sx = math.cos(math.radians(8)), math.sin(math.radians(8))
        y, z = cx*y - sx*z, sx*y + cx*z
        z, x = cy*z - sy*x, sy*z + cy*x
        x, y = cz*x - sz*y, sz*x + cz*y
        return (x + HAT_CENTRE[0], y + HAT_CENTRE[1], z + HAT_CENTRE[2])
    ring = lambda rad, h: [w(8.7*math.cos(t), 8.7*math.sin(t), h) for t in np.linspace(0, 2*math.pi, 40, endpoint=False)]
    obs.append(curve('Hat band', ring(8.7, 1.1), .35, mat_black, cyclic=True))
    edge = []
    for t in np.linspace(0, 2*math.pi, 90, endpoint=False):
        c = math.cos(3*(t - math.pi)); r = 12.6 + 2.6*c - .25
        up = 6.6*min(max((r - 8)/5.5, 0), 1)**1.4*min(max(.55 - .75*c, 0), 1)
        edge.append(w(r*math.cos(t), r*math.sin(t), up + .25))
    obs.append(curve('Hat lace', edge, .32, mat_black, cyclic=True))
    return obs

def jobs(mats, k):
    wool, linen, wood, leather = mats['wool'], mats['linen'], mats['wood'], mats['leather']
    from uniform import paint_coat_cloth, paint_buff, paint_linen, paint_collar, BLUE
    later('Hands', skin_field, (-40, -20, -92), (32, 5, -70), .2*k, paint_skin, mats['skin'])
    for side, arm in (('right', R_ARM), ('left', L_ARM)):
        sh, el, wr = arm
        lo = [min(a) - 8 for a in zip(*arm)]; hi = [max(a) + 8 for a in zip(*arm)]
        later(f'Sleeve {side}', lambda P, arm=arm: smax(sleeve(P, arm), along(P, arm)[0] - F(.9), .3), tuple(lo), tuple(hi), .3*k, paint_coat_cloth, wool)
        later(f'Cuff {side}', lambda P, arm=arm: cuff(P, arm), tuple(lo), tuple(hi), .25*k, paint_collar, wool)
        later(f'Frill {side}', lambda P, arm=arm: wrist_frill(P, arm), tuple(np.subtract(wr, 8)), tuple(np.add(wr, 8)), .2*k, paint_linen, linen, cav=3)
    later('Breeches', breeches, (-19, -14, -130), (19, 15, -66), .3*k, paint_flat((.47, .34, .16), .08), wool)
    later('Boots', boots, (-19, -24, GROUND), (21, 13, -120), .25*k, paint_flat((.012, .010, .009), .15, light=3.5), leather)
    later('Boot tops', boot_tops, (-19, -14, -137), (19, 12, -120), .22*k, paint_flat((.13, .060, .025), .15), leather)
    later('Soles', soles, (-19, -24, GROUND - .5), (21, 12, GROUND + 3), .25*k, paint_flat((.05, .028, .015), .1), leather)
    later('Hat', hat, (15, -23, -109), (47, 14, -71), .28*k, paint_flat((.010, .009, .010), .2, .5, 2.5), wool)
    later('Ground', ground, (-49, -49, GROUND - 5), (49, 49, GROUND + 4), .6*k, paint_ground, mats['earth'])
    later('Plinth', plinth, (-52, -52, GROUND - 12.5), (52, 52, GROUND - 2.5), .7*k, paint_wood, wood)

def details():
    black = material('Hat lace', .7, attr=False, rgb=(.006, .005, .005))
    gold = bpy.data.materials['Gold']
    cane = material('Cane', .5, attr=False, rgb=(.16, .075, .030))
    steel = material('Scabbard', .45, attr=False, rgb=(.010, .008, .007), spec=.5)
    obs = []
    u = cane_dir(); top = np.array(CANE_TOP) - u*2.0
    obs.append(curve('Cane', [tuple(top), tuple(np.array(CANE_END) + u*.5)], .95, cane, radii=(1.0, .7)))
    obs.append(curve('Cane knob', [tuple(top - u*1.8), tuple(top - u*.4), tuple(top + u*.8)], 1.6, gold, radii=(.7, 1.0, .6)))
    obs.append(curve('Cane tip', [tuple(np.array(CANE_END) - u*.3), tuple(np.array(CANE_END) - u*4.5)], .8, gold))
    # the sword, hanging at the left hip, behind the arm
    mouth, tip = np.array((17.5, 7.0, -82.0)), np.array((34.0, 33.0, -148.0))
    d = unit(tip - mouth)
    obs.append(curve('Sword scabbard', [tuple(mouth), tuple(mouth + (tip - mouth)*.5 + (0, 0, -1.5)), tuple(tip)], 1.15, steel, radii=(1.1, .9, .5)))
    obs.append(curve('Sword locket', [tuple(mouth), tuple(mouth + d*4)], 1.4, gold))
    obs.append(curve('Sword chape', [tuple(tip - d*5), tuple(tip + d*.5)], .75, gold, radii=(1, .5)))
    hilt = mouth - d*9
    obs.append(curve('Sword grip', [tuple(mouth - d*.5), tuple(hilt)], 1.05, material('Grip', .5, attr=False, rgb=(.55, .50, .40))))
    obs.append(curve('Sword pommel', [tuple(hilt), tuple(hilt - d*1.8)], 1.6, gold, radii=(1, .6)))
    side = unit(np.cross(d, (0, 0, 1)))
    obs.append(curve('Sword guard', [tuple(mouth + side*4), tuple(mouth - d*.5), tuple(mouth - side*4)], .55, gold))
    obs.append(curve('Sword bow', [tuple(mouth - side*3.6), tuple(mouth - side*4.2 - d*5), tuple(hilt - d*.5)], .4, gold))
    obs.append(curve('Sword strap', [(13.0, 7.5, -69.0), tuple(mouth + d*2.5 + (0, -.6, 0))], .6, bpy.data.materials['Ribbon']))
    return obs + cockade(black, black)
