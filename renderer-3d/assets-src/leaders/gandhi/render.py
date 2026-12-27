"""blender -b gandhi.blend --python render.py -- <outdir> view...    Pictures; portrait-game has no background."""
import bpy, sys
a = sys.argv[sys.argv.index('--')+1:]; s = bpy.context.scene
s.cycles.samples = 40
for v in a[1:]:
    game = v == 'portrait-game'; n = 'portrait' if game else v; sq = n in ('portrait', 'face')
    s.camera = bpy.data.objects['Camera ' + n]; s.render.film_transparent = game
    s.render.resolution_x, s.render.resolution_y = (1024, 1024) if sq else (900, 1350)
    s.render.image_settings.color_mode = 'RGBA' if game else 'RGB'
    s.render.filepath = f'{a[0]}/{v}.png'; bpy.ops.render.render(write_still=True)
