"""Puts the scene in order, saves gandhi.blend and exports a light copy for a game."""
import bpy
GROUPS = {'Head': ('Head', 'Moustache', 'Eyebrow', 'Side hair', 'Eye ', 'Lens', 'Spectacles'), 'Body': ('Body', 'Legs'),
          'Clothes': ('Shawl', 'Dhoti', 'Sandals', 'Strap'), 'Staff and base': ('Staff', 'Ground', 'Plinth'), 'Lights and cameras': ()}
def save(out):
    s = bpy.context.scene; s.name = 'Gandhi'
    cols = {}
    for g in GROUPS:
        cols[g] = bpy.data.collections.new(g); s.collection.children.link(cols[g])
    for o in list(s.collection.objects):
        g = next((g for g, names in GROUPS.items() if o.name.startswith(names) and names), 'Lights and cameras')
        s.collection.objects.unlink(o); cols[g].objects.link(o)
    s.render.resolution_x, s.render.resolution_y = 1000, 1500; s.render.filepath = '//gandhi.png'
    for scr in bpy.data.screens:
        for a in scr.areas:
            if a.type == 'VIEW_3D':
                sp = a.spaces.active; sp.shading.type = 'MATERIAL'; sp.shading.use_scene_lights = True; sp.shading.use_scene_world = True
                sp.region_3d.view_perspective = 'CAMERA'; sp.clip_start = .005; sp.overlay.show_extras = False
    for o in bpy.data.objects: o.select_set(False)
    bpy.ops.wm.save_as_mainfile(filepath=out + '/gandhi.blend', compress=True)
    # the light copy: no single hairs, far fewer triangles
    keep = {'Head': 9000, 'Body': 2500, 'Legs': 3000, 'Shawl': 4500, 'Dhoti': 4500, 'Moustache': 500, 'Eyebrows': 300, 'Sandals': 700, 'Ground': 900, 'Plinth': 700}
    dg = bpy.context.evaluated_depsgraph_get(); total = 0
    for o in list(bpy.data.objects):
        if o.type not in ('MESH', 'CURVE', 'EMPTY') or o.name.endswith(' hair'): continue
        if o.type == 'CURVE': o.data.bevel_resolution = 1; o.data.resolution_u = 2
        if o.name in keep:
            n = sum(len(p.vertices) - 2 for p in o.data.polygons)
            m = o.modifiers.new('Light', 'DECIMATE'); m.ratio = keep[o.name]/n
        elif o.name.startswith('Eye '):
            m = o.modifiers.new('Light', 'DECIMATE'); m.ratio = .15
        o.select_set(True)
    dg.update()
    for o in bpy.context.selected_objects:
        if o.type != 'EMPTY':
            me = o.evaluated_get(dg).to_mesh(); total += sum(len(p.vertices) - 2 for p in me.polygons)
    bpy.ops.export_scene.gltf(filepath=out + '/gandhi-light.glb', use_selection=True, export_apply=True)
    print('light copy:', total, 'triangles', flush=True)
