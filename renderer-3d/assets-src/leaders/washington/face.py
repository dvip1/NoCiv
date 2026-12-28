"""Expressions. A few muscles move points of the face; an emotion is a mix of them.
They work on any mesh, so the light copy gets the same morph targets as the full one."""
import numpy as np
import head as H
from sculpt import step, SCALE

def g(v, c, r): return np.exp(-((v - c)/r)**2)

def move(co, m):
    """co: points in the frame of the head (cm). m: muscle -> strength. Returns the new points."""
    x, y, z = co.T; ax = np.abs(x); s = np.sign(x)
    d = np.zeros_like(co)
    a = lambda k: m.get(k, 0.)
    front = step(-3.5, -7.0, y)
    out = np.where(y < -6, 1., 0.)

    # --- brows and forehead
    band = g(z, 2.3, 1.35)*front*step(7.0, 5.0, ax)          # the brow and the skin around it
    above = step(.9, 1.9, z)                                 # nothing of the eyelids
    inner, outer, whole = g(ax, 1.3, 1.5), g(ax, 4.2, 1.6), step(6.2, 4.0, ax)
    both = band*(.35 + .65*above)
    # frown: inner ends down and together
    d[:, 2] -= a('frown')*.75*inner*both
    d[:, 0] -= a('frown')*.34*s*g(ax, 1.8, 1.4)*both
    d[:, 1] -= a('frown')*.28*g(ax, 1.6, 1.3)*g(z, 2.2, .9)*front
    furrow = g(ax, .66, .17)*g(z, 2.6, 1.15)*front
    d[:, 1] += a('frown')*.26*furrow
    d[:, 1] -= a('frown')*.10*g(ax, 1.15, .25)*g(z, 2.7, 1.2)*front
    # inner brows up: worry, sorrow
    d[:, 2] += a('worry')*.80*inner*g(z, 2.6, 1.6)*front*above
    d[:, 2] -= a('worry')*.22*outer*g(z, 2.2, 1.1)*front*above
    d[:, 0] -= a('worry')*.20*s*g(ax, 1.8, 1.2)*both
    # all of the brow up: surprise; one side only: doubt
    lift = a('raise')*.80 + a('raise_left')*.85*(x > 0)*step(.3, 1.8, ax)
    d[:, 2] += lift*whole*g(z, 2.9, 1.9)*front*above
    fore = np.clip(a('raise') + .6*a('worry') + a('raise_left')*(x > 0), 0, 1)*step(6.0, 3.5, ax)*front*step(3.0, 3.8, z)*step(7.8, 6.8, z)
    d[:, 1] += fore*.13*(np.maximum(np.sin((z - .2*np.cos(x*.8))*4.6), 0)**2)
    # the other brow goes down with doubt
    d[:, 2] -= a('raise_left')*.30*(x < 0)*band*above

    # --- lids: turned about the middle of the eye, so that they stay on the ball
    dx = ax - H.EYE[0]
    near = g(dx, 0, 1.7)**2*step(H.EYE[1] + .15, H.EYE[1] - .5, y)*step(12, 10, -y)
    upper_line, lower_line = .40 - .135*dx*dx, -.47 + .115*dx*dx
    mid = (upper_line + lower_line)/2
    wu = step(mid - .12, mid + .12, z)*np.exp(-(np.maximum(z - upper_line - .1, 0)/.75)**2)*near
    wl = step(mid + .12, mid - .12, z)*np.exp(-(np.maximum(lower_line - .1 - z, 0)/.7)**2)*near
    ang = (a('lids_wide')*14. - a('lids_down')*13.)*wu + (a('squint')*15. - a('lids_wide')*6.)*wl
    ang = np.radians(ang)
    ry, rz = y - H.EYE[1], z - H.EYE[2]
    d[:, 1] += ry*np.cos(ang) - rz*np.sin(-ang) - ry
    d[:, 2] += ry*np.sin(-ang) + rz*np.cos(ang) - rz

    # --- cheeks and nose
    cheek = g(ax, 3.9, 1.8)*g(z, -3.1, 1.7)*front
    d[:, 2] += (a('cheek')*.38 + a('smile')*.20)*cheek
    d[:, 1] -= a('cheek')*.22*cheek
    flare = g(ax, 1.6, .7)*g(z, -4.5, .9)*step(-8, -9.5, y)
    d[:, 0] += a('flare')*.30*s*flare
    d[:, 2] += a('flare')*.12*flare

    # --- mouth
    mz = H.mouth_z(np.minimum(ax, 3.2))
    soft = .1 + 2.2*step(2.3, 3.9, ax)                        # no tear beyond the corners
    low = step(mz + soft, mz - soft, z)                       # 1 below the mouth line
    face = step(-2.0, -6.0, y)
    lips = g(z, mz, 1.05)*face*step(4.4, 2.6, ax)
    corner = g(ax, 2.75, 1.1)*g(z, mz, 1.35)*face
    d[:, 2] += (a('smile')*.50 - a('corners_down')*.65)*corner
    d[:, 0] += s*(a('smile')*.28 + a('press')*.12 - a('round')*.55)*corner
    d[:, 1] += a('smile')*.20*corner
    # pressed lips: thinner, drawn in, chin pushing up
    thin = g(z, mz, .65)*face*step(3.4, 2.2, ax)
    d[:, 2] += (mz - z)*thin*a('press')*.35
    d[:, 1] += a('press')*.20*thin
    chin = g(ax, 0, 2.4)*g(z, -10.4, 1.3)*step(-6, -9, y)
    d[:, 2] += (a('press')*.25 + a('chin_up')*.6)*chin
    d[:, 2] += a('chin_up')*.22*g(z, mz - .8, .8)*face*step(3.0, 1.5, ax)
    # baring: the upper lip lifts, more on one side
    side = np.where(x > 0, 1., .45)
    d[:, 2] += a('snarl')*.55*side*g(ax, 1.6, 1.1)*g(z, mz + .75, 1.0)*face*(1 - low)
    d[:, 2] -= a('snarl')*.20*g(ax, 1.4, 1.3)*g(z, mz - .6, .8)*face*low
    # jaw: all below the mouth line turns down, the neck stays
    span = np.clip(1 - (ax/3.0)**2, 0, 1)
    jaw = low*step(.5, -5.0, y)*step(-15.5, -12.0, z)*step(6.5, 3.0, ax)
    near_lip = g(z, mz, 2.0)
    d[:, 2] -= a('open')*1.15*jaw*(1 - near_lip*(1 - span))
    d[:, 1] += a('open')*.30*jaw
    d[:, 2] += a('open')*.20*(1 - low)*span*g(z, mz + .3, .5)*face
    # at rest the lips meet; the gap between them is there so that the mouth can open
    meet = step(2.9, 2.2, ax)*face*(1 - min(1., 4*a('open') + 1.5*a('snarl')))
    d[:, 2] += (mz - z)*.62*g(z, mz, .34)*meet
    return co + d

EMOTIONS = {
    'Stern':      dict(frown=.8, press=.85, squint=.5, lids_down=.2, flare=.35, corners_down=.25),
    'Angry':      dict(frown=1.3, squint=.6, lids_wide=.3, flare=1.1, snarl=.85, corners_down=.65, open=.2),
    'Pleased':    dict(smile=.95, cheek=1., squint=.65, raise_=.35),
    'Concerned':  dict(worry=1.15, corners_down=.6, chin_up=.4, lids_down=.12),
    'Sad':        dict(worry=1.3, corners_down=1.15, chin_up=.7, lids_down=.8),
    'Surprised':  dict(raise_=1.3, lids_wide=1.15, open=.85, round=.3),
    'Doubtful':   dict(raise_left=1.45, squint=.55, press=.6, corners_down=.5, chin_up=.5),
    'Disdainful': dict(lids_down=1.1, snarl=.6, chin_up=.55, corners_down=.6, raise_=.45, flare=.35),
}
for e in EMOTIONS.values():
    if 'raise_' in e: e['raise'] = e.pop('raise_')

def move_teeth(co, m, upper):
    """Rows of teeth leave their hiding place in the lips when the mouth opens or the lip lifts."""
    bare = min(1., m.get('open', 0.) + .55*m.get('snarl', 0.))
    d = np.zeros_like(co)
    if upper: d[:, 2] = -.36*bare
    else: d[:, 2] = -1.15*m.get('open', 0.) + .30*bare
    return co + d

def add(obs, names=None):
    """Shape keys on every object given; all are in the frame of the head."""
    for o in obs:
        me = o.data
        n = len(me.vertices); co = np.empty(n*3, np.float32); me.vertices.foreach_get('co', co)
        co = co.reshape(-1, 3).astype(np.float64)/SCALE
        rest = o.shape_key_add(name='Basis', from_mix=False)
        fn = (lambda c, mm, u=o.name.endswith('upper'): move_teeth(c, mm, u)) if o.name.startswith('Teeth') else move
        neutral = (fn(co, {})*SCALE).astype(np.float32).ravel()
        rest.data.foreach_set('co', neutral); me.vertices.foreach_set('co', neutral)
        for name, muscles in EMOTIONS.items():
            k = o.shape_key_add(name=name, from_mix=False)
            k.data.foreach_set('co', (fn(co, muscles)*SCALE).astype(np.float32).ravel())
            k.value = 0.
        me.update()
