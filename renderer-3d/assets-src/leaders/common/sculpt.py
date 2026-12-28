"""Small clay-sculpting toolkit: distance fields in numpy, meshed with surface nets."""
import numpy as np, bpy
F = np.float32

def V(*a): return np.array(a, dtype=F)
def grid(lo, hi, h):
    ax = [np.arange(lo[i], hi[i] + h, h, dtype=F) for i in range(3)]
    return ax[0][:, None, None], ax[1][None, :, None], ax[2][None, None, :]

def ell(P, c, r):
    x, y, z = (P[i] - F(c[i]) for i in range(3))
    k0 = np.sqrt((x/r[0])**2 + (y/r[1])**2 + (z/r[2])**2)
    k1 = np.sqrt((x/r[0]**2)**2 + (y/r[1]**2)**2 + (z/r[2]**2)**2) + F(1e-6)
    return (k0*(k0 - 1)/k1).astype(F)
def sph(P, c, r): return ell(P, c, (r, r, r))
def cap(P, a, b, ra, rb=None):
    rb = ra if rb is None else rb
    a, b = V(*a), V(*b); d = b - a
    x, y, z = (P[i] - a[i] for i in range(3))
    t = np.clip((x*d[0] + y*d[1] + z*d[2])/max(float(d@d), 1e-9), 0, 1).astype(F)
    return np.sqrt((x-t*d[0])**2 + (y-t*d[1])**2 + (z-t*d[2])**2) - (F(ra) + t*F(rb-ra))
def chain(P, pts, k=.3):
    """pts: (x,y,z,r) ..."""
    d = None
    for a, b in zip(pts, pts[1:]):
        c = cap(P, a[:3], b[:3], a[3], b[3]); d = c if d is None else smin(d, c, k)
    return d
def smin(a, b, k):
    h = np.maximum(F(k) - np.abs(a - b), 0)/F(k)
    return np.minimum(a, b) - h*h*F(k*.25)
def smax(a, b, k): return -smin(-a, -b, k)
def cut(a, b, k): return smax(a, -b, k)
def rot(P, c, rx=0, ry=0, rz=0):
    """Coordinates in a frame at c, turned by Euler angles (degrees)."""
    x, y, z = (P[i] - F(c[i]) for i in range(3))
    for ang, ax in ((rz, 2), (ry, 1), (rx, 0)):
        if ang:
            c_, s_ = F(np.cos(np.radians(ang))), F(np.sin(np.radians(ang)))
            if ax == 2: x, y = c_*x + s_*y, -s_*x + c_*y
            if ax == 1: z, x = c_*z + s_*x, -s_*z + c_*x
            if ax == 0: y, z = c_*y + s_*z, -s_*y + c_*z
    return x, y, z
def gauss(P, c, r):
    return np.exp(-sum(((P[i] - F(c[i]))/F(r[i]))**2 for i in range(3))).astype(F)

_lat = np.random.default_rng(7).random((32, 32, 32)).astype(F)*2 - 1
def noise(x, y, z, s=1.):
    x, y, z = np.broadcast_arrays(x*F(1/s), y*F(1/s), z*F(1/s))
    i, j, k = (np.floor(v).astype(np.int32) for v in (x, y, z))
    f = [v - w for v, w in zip((x, y, z), (i, j, k))]
    f = [(t*t*(3 - 2*t)).astype(F) for t in f]
    out = 0
    for a in (0, 1):
        for b in (0, 1):
            for c in (0, 1):
                w = (f[0] if a else 1-f[0])*(f[1] if b else 1-f[1])*(f[2] if c else 1-f[2])
                out = out + w*_lat[(i+a) & 31, (j+b) & 31, (k+c) & 31]
    return out

def nets(f, lo, h):
    s = f < 0
    n = np.array(f.shape)
    cnt = np.zeros(n-1, np.uint8)
    for a in (0, 1):
        for b in (0, 1):
            for c in (0, 1):
                cnt += s[a:n[0]-1+a, b:n[1]-1+b, c:n[2]-1+c]
    act = np.argwhere((cnt > 0) & (cnt < 8))
    idx = np.full(n-1, -1, np.int32); idx[tuple(act.T)] = np.arange(len(act))
    acc = np.zeros((len(act), 3)); num = np.zeros(len(act))
    cor = [(a, b, c) for a in (0, 1) for b in (0, 1) for c in (0, 1)]
    val = {c: f[tuple((act + c).T)].astype(np.float64) for c in cor}
    for c in cor:
        for ax in range(3):
            if c[ax]: continue
            e = list(c); e[ax] = 1; e = tuple(e)
            u, v = val[c], val[e]; m = (u < 0) != (v < 0)
            t = np.where(m, u/np.where(m, u - v, 1), 0)
            p = np.tile(np.array(c, float), (len(act), 1)); p[:, ax] = t
            acc[m] += p[m]; num += m
    co = (act + acc/num[:, None])*h + np.array(lo)
    quads = []
    for ax in range(3):
        u, v = (ax+1) % 3, (ax+2) % 3
        sl0 = [slice(None)]*3; sl1 = [slice(None)]*3
        sl0[ax] = slice(0, -1); sl1[ax] = slice(1, None)
        A, B = s[tuple(sl0)], s[tuple(sl1)]
        e = np.argwhere(A != B)
        e = e[(e[:, u] > 0) & (e[:, v] > 0) & (e[:, u] < n[u]-1) & (e[:, v] < n[v]-1)]
        flip = A[tuple(e.T)]
        def at(du, dv):
            q = e.copy(); q[:, u] -= du; q[:, v] -= dv; return idx[tuple(q.T)]
        q = np.stack([at(1, 1), at(0, 1), at(0, 0), at(1, 0)], 1)
        q[~flip] = q[~flip][:, ::-1]
        quads.append(q)
    return co, np.concatenate(quads)

def blur(f, n):
    for _ in range(n):
        for ax in range(3):
            g = np.moveaxis(f, ax, 0); o = g.copy()
            o[1:-1] = (g[:-2] + 2*g[1:-1] + g[2:])*F(.25)
            f = np.moveaxis(o, 0, ax)
    return f
def sample(f, lo, h, co):
    p = (co - np.array(lo))/h; i = np.clip(np.floor(p).astype(int), 0, np.array(f.shape)-2); t = p - i
    out = 0
    for a in (0, 1):
        for b in (0, 1):
            for c in (0, 1):
                w = (t[:, 0] if a else 1-t[:, 0])*(t[:, 1] if b else 1-t[:, 1])*(t[:, 2] if c else 1-t[:, 2])
                out = out + w*f[i[:, 0]+a, i[:, 1]+b, i[:, 2]+c]
    return out

SCALE = .01   # the sculpture is in centimetres, the scene in metres

JOBS = []; CACHE = None; REDO = ()
def later(*a, **k): JOBS.append((a, k))
def build_all():
    """Sculpt side by side (numpy lets go of the GIL), then make the objects."""
    from concurrent.futures import ThreadPoolExecutor
    with ThreadPoolExecutor(4) as ex:
        futures = [ex.submit(cached, a[0], a[4], *a[1:6], **k) for a, k in JOBS]
        return [create(a[0], a[6], f.result()) for (a, _), f in zip(JOBS, futures)]
def cached(name, h, *a, **k):
    import os
    p = CACHE and f"{CACHE}/{name}-{h:.3f}.npz"
    if p and os.path.exists(p) and name not in REDO:
        z = np.load(p); return z['co'], z['q'], z['c']
    r = compute(*a, **k)
    if p: np.savez(p, co=r[0], q=r[1], c=r[2])
    return r
def build(name, field, lo, hi, h, color, mat, **k): return create(name, mat, cached(name, h, field, lo, hi, h, color, **k))

def compute(field, lo, hi, h, color, clip=None, cav=4):
    """Mesh a field and paint it. color(co, cavity, coarse cavity) -> rgb (linear)."""
    P = grid(lo, hi, h)
    f = np.ascontiguousarray(np.broadcast_to(field(P), tuple(P[i].shape[i] for i in range(3)))).astype(F)
    co, q = nets(f, lo, h)
    g = blur(f, cav); c1 = sample(g, lo, h, co)/h; c2 = sample(blur(g, cav*4), lo, h, co)/h
    if clip is not None:
        keep = clip(co); q = q[keep[q].all(1)]
    # keep only connected, used vertices
    used = np.zeros(len(co), bool); used[q] = True
    remap = np.cumsum(used) - 1; q = remap[q]; co, c1, c2 = co[used], c1[used], c2[used]
    return co, q, np.clip(color(co, c1, c2), 0, 1)

def create(name, mat, data):
    co, q, rgb = data
    me = bpy.data.meshes.new(name)
    me.vertices.add(len(co)); me.vertices.foreach_set("co", (co*SCALE).astype(F).ravel())
    me.loops.add(q.size); me.loops.foreach_set("vertex_index", q.ravel().astype(np.int32))
    me.polygons.add(len(q)); me.polygons.foreach_set("loop_start", np.arange(0, q.size, 4, dtype=np.int32))
    me.update(calc_edges=True); me.validate()
    me.shade_smooth()
    a = me.color_attributes.new("Paint", 'FLOAT_COLOR', 'POINT')
    a.data.foreach_set("color", np.concatenate([rgb, np.ones((len(co), 1))], 1).astype(F).ravel())
    me.materials.append(mat)
    ob = bpy.data.objects.new(name, me); bpy.context.scene.collection.objects.link(ob)
    print(f"{name}: {len(co)} vertices", flush=True)
    return ob

def mix(a, b, t):
    t = np.clip(t, 0, 1)[:, None] if np.ndim(t) else t
    return a*(1-t) + b*t
def step(lo, hi, x):
    t = np.clip((x-lo)/(hi-lo), 0, 1); return t*t*(3-2*t)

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

