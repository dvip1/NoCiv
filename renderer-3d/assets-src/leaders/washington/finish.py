"""One slider per emotion, a tidy scene, washington.blend and a light copy with morph targets."""
import bpy, numpy as np
import face

GROUPS = {'Head': ('Head', 'Eyebrow', 'Teeth', 'Eye ', 'Hair', 'Ribbon'), 'Uniform': ('Coat', 'Waistcoat', 'Shirt', 'Stock', 'Collar', 'Jabot', 'Epaulette', 'Button',
                      'Sleeve', 'Cuff', 'Frill', 'Breeches', 'Boot', 'Soles'),
          'Body': ('Hands',), 'Carried': ('Cane', 'Sword', 'Hat'), 'Base': ('Ground', 'Plinth')}

def sliders():
    """Properties on the 'Washington' object drive the shape keys of the same name."""
    root = bpy.data.objects['Washington']
    for name in face.EMOTIONS:
        root[name] = 0.0
        root.id_properties_ui(name).update(min=0.0, max=1.0, soft_min=0.0, soft_max=1.0)
    for o in bpy.data.objects:
        keys = o.type == 'MESH' and o.data.shape_keys
        if not keys: continue
        for name in face.EMOTIONS:
            d = keys.key_blocks[name].driver_add('value').driver
            d.type = 'AVERAGE'
            v = d.variables.new(); v.targets[0].id = root; v.targets[0].data_path = f'["{name}"]'

def light_copy(out):
    """No single hairs, far fewer triangles; morph targets are made anew on the thinned meshes."""
    keep = {'Head': 14000, 'Hair': 5000, 'Coat': 7000, 'Waistcoat': 800, 'Shirt': 500, 'Stock': 900, 'Collar': 900, 'Jabot': 1500,
            'Hands': 3000, 'Sleeve right': 1200, 'Sleeve left': 1200, 'Cuff right': 300, 'Cuff left': 300, 'Frill right': 200, 'Frill left': 200,
            'Breeches': 1800, 'Boots': 1800, 'Boot tops': 400, 'Soles': 300, 'Hat': 900, 'Ground': 900, 'Plinth': 700, 'Eyebrows': 500, 'Teeth upper': 250, 'Teeth lower': 250, 'Eye right': 400, 'Eye left': 400}
    dg = bpy.context.evaluated_depsgraph_get()
    bpy.ops.object.select_all(action='DESELECT')
    for o in list(bpy.data.objects):
        if o.type == 'EMPTY': o.select_set(True); continue
        if o.type not in ('MESH', 'CURVE') or o.name in ('Eyebrow hair', 'Hair locks') or o.name.startswith('Epaulette fringe'): continue
        if o.type == 'CURVE': o.data.bevel_resolution = 1; o.data.resolution_u = 2
        if o.type == 'MESH' and o.name in keep:
            if o.data.shape_keys: o.animation_data_clear(); o.shape_key_clear()
            n = sum(len(p.vertices) - 2 for p in o.data.polygons)
            m = o.modifiers.new('Light', 'DECIMATE'); m.ratio = min(1, keep[o.name]/n)
            bpy.context.view_layer.objects.active = o; bpy.ops.object.modifier_apply(modifier=m.name)
            if o.name in ('Head', 'Eyebrows') or o.name.startswith('Teeth'): face.add([o])
        o.select_set(True)
    bpy.context.view_layer.update()
    dg = bpy.context.evaluated_depsgraph_get(); total = 0
    for o in bpy.context.selected_objects:
        if o.type != 'EMPTY':
            me = o.evaluated_get(dg).to_mesh(); total += sum(len(p.vertices) - 2 for p in me.polygons)
    bpy.ops.export_scene.gltf(filepath=out + '/washington-light.glb', use_selection=True, export_apply=False,
                              export_morph=True, export_animations=False)
    print('light copy:', total, 'triangles', flush=True)

def save(out, draft):
    s = bpy.context.scene; s.name = 'George Washington'
    cols = {}
    for g in list(GROUPS) + ['Lights and cameras']:
        cols[g] = bpy.data.collections.new(g); s.collection.children.link(cols[g])
    for o in list(s.collection.objects):
        g = next((g for g, names in GROUPS.items() if o.name.startswith(names)), 'Lights and cameras')
        if o.type == 'EMPTY': g = 'Head'
        s.collection.objects.unlink(o); cols[g].objects.link(o)
    sliders()
    s.render.resolution_x = s.render.resolution_y = 1024; s.render.filepath = '//washington.png'
    for o in bpy.data.objects: o.select_set(False)
    root = bpy.data.objects['Washington']; root.select_set(True); bpy.context.view_layer.objects.active = root
    for scr in bpy.data.screens:
        for a in scr.areas:
            if a.type == 'VIEW_3D':
                sp = a.spaces.active; sp.shading.type = 'MATERIAL'; sp.shading.use_scene_lights = True; sp.shading.use_scene_world = True
                sp.region_3d.view_perspective = 'CAMERA'; sp.clip_start = .005; sp.overlay.show_extras = False
    bpy.ops.wm.save_as_mainfile(filepath=out + '/washington.blend', compress=True)
    if not draft:
        light_copy(out)
