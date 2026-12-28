"""His own hair, powdered: swept back from a high forehead, loose over the ears,
tied at the nape with a black ribbon."""
from sculpt import *
import head as H

TIE = (0, 9.0, -8.6)

def scalp_line(x, y, z):
    """Positive where hair grows. High forehead, receding at the temples, down to the nape."""
    ax = np.abs(x)
    front = z - (7.3 + .35*np.clip(ax - 1, 0, 3) - 1.6*np.clip(ax - 4.6, 0, 3))   # forehead
    front = np.maximum(front, y + 1.6 + .5*np.clip(z - 1, -9, 4))                   # or behind the temple
    low = z - (-9.0 + .5*np.clip(ax - 4, 0, 4)*(y < 4))
    return np.minimum(front, low)

def mass(P):
    """The body of the hair, under the single locks."""
    x, y, z = P; ax = np.abs(x); S = (ax, y, z)
    grown = np.clip(scalp_line(x, y, z)/2.2, 0, 1).astype(F)                          # thin at the hairline
    shell = H.skull(P) - F(.08) - F(.55)*grown
    shell = smin(shell, ell(P, (0, 4.6, 1.0), (7.6, 6.4, 8.0)), 2.5)
    d = smax(shell, F(-1)*scalp_line(x, y, z).astype(F), .9)
    # the loose sides, which cover the top of the ears
    side = ell(rot(S, (7.5, 2.8, -2.0), rx=22), (0, 0, 0), (2.35, 3.8, 4.6))
    side = smin(side, ell(S, (6.5, 4.6, -4.4), (2.0, 2.9, 2.8)), 1.5)
    side = cut(side, ell(S, (8.9, -.2, -5.5), (2.2, 1.9, 1.5)), .8)                   # the lobe shows
    d = smin(d, side, 1.2)
    # the tail: gathered, tied, falling down the back
    d = smin(d, chain(P, [(0, 7.6, -5.4, 2.7), (*TIE, 1.45)], .8), 1.6)
    d = smin(d, chain(P, [(*TIE, 1.35), (0, 10.0, -11.5, 2.1), (0, 9.8, -15.5, 1.5), (0, 9.2, -18.5, .45)], 1), .5)
    flow = np.arctan2(z + 9, y + 4)                                                   # grooves along the combing
    g = np.sin(flow*34 + 3*noise(x, y, z, 3.) + ax*1.6)
    d = d - F(.13)*g*np.clip((y + 9)/6, 0, 1)
    return d

def paint(co, c1, c2):
    x, y, z = co.T
    grown = np.clip(scalp_line(x, y, z)/1.3 + .15*noise(*co.T.astype(F), .3), 0, 1)
    n = noise(*co.T.astype(F), .6); m = noise(*co.T.astype(F), 3.)
    c = np.tile(np.array((.34, .31, .27)), (len(co), 1))*(1 + .12*n + .1*m)[:, None]
    c = mix(c, np.array((.20, .165, .13)), step(.05, -.5, c1)*.7)
    edge = (1 - grown)*(np.abs(x) < 7)*(z > 0)
    return mix(c, np.array((.40, .25, .18)), edge)

def field_at(p):
    return mass((p[:, 0].astype(F), p[:, 1].astype(F), p[:, 2].astype(F))).astype(np.float64)
def normals(p, e=.08):
    g = np.stack([field_at(p + d) - field_at(p - d) for d in np.eye(3)*e], 1)
    return g/(np.linalg.norm(g, axis=1)[:, None] + 1e-9)

def flow(p):
    """Back and down towards the ribbon; below it, straight down."""
    d = np.array(TIE) - p
    top = np.clip((p[:, 2] - 1)/6, 0, 1)[:, None]*np.clip((5 - p[:, 1])/8, 0, 1)[:, None]
    d = d/(np.linalg.norm(d, axis=1)[:, None] + 1e-9)*(1 - top) + np.array((0, .9, .12))*top
    sides = (np.abs(p[:, 0]) > 6) & (p[:, 2] < 2.5)
    d[sides] = (0, .55, -.75)
    d[(p[:, 1] > 6.8) & (p[:, 2] < TIE[2])] = (0, .1, -1)
    return d

def locks(name, src, count, mat, seed=3, steps=7, step_len=.55, radius=.055):
    """Long thin locks which follow the mass of the hair, one ring of three corners per step."""
    rng = np.random.default_rng(seed); me = src.data
    n = len(me.vertices); co = np.empty(n*3, F); me.vertices.foreach_get('co', co); co = co.reshape(-1, 3)/SCALE
    x, y, z = co.T; w = np.clip(scalp_line(x, y, z) + .2, 0, 1) + (np.abs(x) > 6.0)*(z < 4)*(y > -2.2) + (y > 6)*(z < -7)
    w = np.clip(w, 0, 1)
    # not on the inside, against the skin
    w = w*(H.skull((x.astype(F), y.astype(F), z.astype(F))) > .15)
    w = w*(1 + 5*(y < 1)*np.clip(1 - np.abs(scalp_line(x, y, z) - .5)/1.5 + (np.abs(x) > 6.2)*(y < .5)*(z < 5), 0, 1))   # more along the front
    pick = rng.choice(n, min(count, int((w > .1).sum())), replace=False, p=w/w.sum())
    p = co[pick].astype(np.float64); m = len(p)
    lift = rng.uniform(.0, .22, m)[:, None]; wave = rng.uniform(0, 6.3, m)
    pts, ns = [], []
    for i in range(steps + 1):
        N = normals(p); p = p - N*(field_at(p)[:, None] - lift)
        N = normals(p); pts.append(p.copy()); ns.append(N)
        d = flow(p); d = d - (d*N).sum(1)[:, None]*N; d /= np.linalg.norm(d, axis=1)[:, None] + 1e-9
        side = np.cross(d, N)
        p = p + d*step_len + side*(.11*np.sin(wave + i*1.25))[:, None] + rng.normal(0, .05, p.shape)
    rings = []
    for i, (q, N) in enumerate(zip(pts, ns)):
        t = i/steps; r = radius*(.35 + 2.6*t*(1 - t))
        d = (pts[min(i + 1, steps)] - pts[max(i - 1, 0)]); d /= np.linalg.norm(d, axis=1)[:, None] + 1e-9
        s = np.cross(d, N); s /= np.linalg.norm(s, axis=1)[:, None] + 1e-9
        rings += [q + s*r*1.7, q + N*r, q - s*r*1.7]
    k = steps + 1
    v = np.stack(rings, 1).reshape(-1, 3); base = np.arange(m)[:, None]*k*3
    faces = [base + np.array([[i*3 + a, i*3 + b, i*3 + 3 + b, i*3 + 3 + a]]) for i in range(steps) for a, b in ((0, 1), (1, 2), (2, 0))]
    out = bpy.data.meshes.new(name); out.from_pydata((v*SCALE).tolist(), [], np.concatenate(faces).tolist())
    c = np.array((.55, .51, .455))[None]*rng.uniform(.7, 1.25, (m, 1))
    shade = np.repeat(np.linspace(.85, 1.08, k), 3)
    c = (c[:, None, :]*shade[None, :, None]).reshape(-1, 3)
    a = out.color_attributes.new('Paint', 'FLOAT_COLOR', 'POINT')
    a.data.foreach_set('color', np.concatenate([c, np.ones((len(c), 1))], 1).astype(F).ravel())
    out.materials.append(mat); out.shade_smooth()
    o = bpy.data.objects.new(name, out); bpy.context.scene.collection.objects.link(o); return o

def make(mat, h, count):
    m = build('Hair', mass, (-10.5, -11, -20), (10.5, 13, 13.5), h, paint, mat, cav=3)
    return [m, locks('Hair locks', m, count, mat)]
