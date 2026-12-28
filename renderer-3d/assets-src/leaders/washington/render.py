"""blender -b washington.blend --python render.py -- <outdir> [size=N] [samples=N] view[:emotion]...
Views: portrait face bust (square), full front side three-quarter back (upright). 'game' after the view: no background."""
import bpy, sys

a = sys.argv[sys.argv.index('--')+1:]; s = bpy.context.scene
opt = dict(x.split('=') for x in a[1:] if '=' in x)
size = int(opt.get('size', 1024)); s.cycles.samples = int(opt.get('samples', 48))
root = bpy.data.objects['Washington']
emotions = [k for k in root.keys()]
for spec in a[1:]:
    if '=' in spec: continue
    view, *rest = spec.split(':')
    game = 'game' in rest; emotion = next((r for r in rest if r != 'game'), None)
    if emotion and emotion not in emotions: sys.exit(f'no emotion {emotion}; there are {emotions}')
    for e in emotions: root[e] = 1.0 if e == emotion else 0.0
    root.update_tag(); s.frame_set(s.frame_current)
    s.camera = bpy.data.objects['Camera ' + view]; s.render.film_transparent = game
    tall = view not in ('portrait', 'face', 'bust')
    s.render.resolution_x, s.render.resolution_y = (size*2//3, size) if tall else (size, size)
    s.render.image_settings.color_mode = 'RGBA' if game else 'RGB'
    s.render.filepath = f"{a[0]}/{'-'.join([view] + rest)}.png"; bpy.ops.render.render(write_still=True)
