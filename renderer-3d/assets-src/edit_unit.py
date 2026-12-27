"""Changes a unit by hand in Blender, see docs/3D_MODELS.md.

blender --python edit_unit.py -- swordsman                         opens units/swordsman.blend, or makes it from the generated unit
blender --background --python edit_unit.py -- --export swordsman   writes resources/models3d/units/swordsman.glb

The game prefers that file to the generated unit. Parts that move are vertex groups, the colors of the nation are materials.
"""
import os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from make_units import *

BLENDS = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'units')
ATLAS = os.path.join(OUT, '../textures3d/props.png')
GROUPS = {LEFT_LEG: 'Left leg', RIGHT_LEG: 'Right leg', FRONT_LEG: 'Diagonal legs 1', BACK_LEG: 'Diagonal legs 2', ARM: 'Arm', ARMS: 'Both arms',
          BARREL: 'Barrel', THROWER: 'Thrower', FLAG: 'Flag', ROTOR: 'Rotor'}
# Shapes added in Blender come with a UV map of another name, which has nothing to do with our texture
UV_MAP, COLORS = 'Texture', 'Color'
PLAIN, NATION, NATION_2 = 'Own colors', 'Nation', 'Nation 2'
MAKERS = {name: make for make, names in MODELS for name in names.split()}
# There are up to 6 of a soldier on a tile, and hundreds of units on a map
TRIANGLES = {soldier: 1000, unique_soldier: 1000, rider: 1500, unique_rider: 1500}
MOST_TRIANGLES = 2500

def meters(name): return SCALE * SIZES[MAKERS[name]]
def split(alpha): return divmod(round(alpha * 255 / 2), 4)      # the opposite of code(): limb, team

# ---------------------------------------------------------------- to Blender

def material(name, tint):
    """Shows about what the game will: texture * vertex color * color of the nation"""
    m = bpy.data.materials.new(name)
    m.use_fake_user = True
    m.use_backface_culling = True
    if not m.node_tree: m.use_nodes = True
    nodes, links = m.node_tree.nodes, m.node_tree.links
    shader = next(n for n in nodes if n.type == 'BSDF_PRINCIPLED')
    shader.inputs['Roughness'].default_value = .9
    texture = nodes.new('ShaderNodeTexImage'); texture.image = bpy.data.images.load(ATLAS, check_existing=True); texture.location = (-700, 300)
    color = nodes.new('ShaderNodeVertexColor'); color.layer_name = COLORS; color.location = (-700, 0)
    result = texture.outputs['Color']
    for i, other in enumerate((color.outputs['Color'], tint)):
        mix = nodes.new('ShaderNodeMix'); mix.data_type = 'RGBA'; mix.blend_type = 'MULTIPLY'; mix.location = (-450 + i * 200, 200)
        mix.inputs['Factor'].default_value = 1
        a, b = [s for s in mix.inputs if s.type == 'RGBA']
        links.new(result, a)
        if isinstance(other, tuple): b.default_value = (*(2.2 * c for c in other), 1) # as in prop.frag
        else:
            links.new(other, b)
            links.new(color.outputs['Alpha'], mix.inputs['Factor']) # Nothing where it was not painted
        result = next(s for s in mix.outputs if s.type == 'RGBA')
    links.new(result, shader.inputs['Base Color'])
    return m

def to_blender(name):
    b = MAKERS[name](name)
    bpy.ops.wm.read_factory_settings(use_empty=True)
    # Faces of the generator share no vertices. Joined where they belong to the same part, so it can be edited.
    verts, faces, limbs, index = [], [], [], {}
    corner = 0
    kept = []                                                   # which corners of the generated unit are left
    for face in b.faces:
        joined = []
        for i, v in enumerate(face):
            limb = split(b.colors[corner + i][3])[0]
            key = (*(round(c, 5) for c in b.verts[v]), limb)
            if key not in index:
                index[key] = len(verts); verts.append(b.verts[v]); limbs.append(limb)
            if index[key] not in [k for k, _ in joined]: joined.append((index[key], corner + i))
        corner += len(face)
        if len(joined) < 3: continue
        faces.append([k for k, _ in joined]); kept.append([c for _, c in joined])
    corners = [c for face in kept for c in face]
    mesh = bpy.data.meshes.new(name)
    mesh.from_pydata(verts, [], faces)
    for m in (material(PLAIN, (1, 1, 1)), material(NATION, (.13, .02, .40)), material(NATION_2, (.90, .55, .02))): mesh.materials.append(m)
    mesh.polygons.foreach_set('material_index', [split(b.colors[face[0]][3])[1] for face in kept])
    layer = mesh.uv_layers.new(name=UV_MAP)
    color = mesh.color_attributes.new(COLORS, 'FLOAT_COLOR', 'CORNER')
    for i, c in enumerate(corners):
        layer.data[i].uv = b.uvs[c]
        color.data[i].color = (*b.colors[c][:3], 1)
    mesh.normals_split_custom_set([tuple(b.normals[c]) for c in corners])
    unit = bpy.data.objects.new(name, mesh)
    bpy.context.collection.objects.link(unit)
    for limb, group in GROUPS.items():
        members = [i for i, l in enumerate(limbs) if l == limb]
        if members: unit.vertex_groups.new(name=group).add(members, 1, 'REPLACE')
    bpy.context.view_layer.objects.active = unit
    for screen in bpy.data.screens:
        for area in screen.areas:
            if area.type == 'VIEW_3D': area.spaces[0].shading.type = 'MATERIAL'
    os.makedirs(BLENDS, exist_ok=True)
    for image in bpy.data.images: image.filepath = bpy.path.relpath(ATLAS, start=BLENDS)
    bpy.ops.wm.save_as_mainfile(filepath=f'{BLENDS}/{name}.blend')

# ---------------------------------------------------------------- to the game

def from_blender(name):
    """Every visible mesh, with modifiers"""
    b = Unit()
    problems = set()
    view = bpy.context.evaluated_depsgraph_get()
    for thing in bpy.context.visible_objects:
        if thing.type != 'MESH': continue
        evaluated = thing.evaluated_get(view)
        mesh = evaluated.to_mesh()
        m = thing.matrix_world
        turned, mirrored = m.to_3x3().inverted_safe().transposed(), m.determinant() < 0
        limb_of = {g.index: next((l for l, n in GROUPS.items() if n == g.name), None) for g in thing.vertex_groups}
        problems |= {f'Vertex group "{g.name}" of "{thing.name}" is none of: {", ".join(GROUPS.values())}' for g in thing.vertex_groups if limb_of[g.index] is None}
        groups = [max(((g.weight, limb_of.get(g.group) or 0) for g in v.groups if g.weight >= .5), default=(0, 0))[1] for v in mesh.vertices]
        uvs, color = mesh.uv_layers.get(UV_MAP), mesh.color_attributes.get(COLORS)
        for face in mesh.polygons:
            paint = evaluated.material_slots[face.material_index].material if evaluated.material_slots else None
            team = {NATION: 1, NATION_2: 2}.get(paint.name if paint else '', 0)
            tint = base_color(paint)
            corners = list(face.loop_indices)
            if mirrored: corners.reverse()
            # What was joined with the unit has neither, but gets zeros
            has_place = uvs and any(uvs.data[c].uv.length > 0 for c in corners)
            first = len(b.verts)
            b.faces.append(list(range(first, first + len(corners))))
            for c in corners:
                v = mesh.loops[c].vertex_index
                b.verts.append(m @ mesh.vertices[v].co)
                b.normals.append((turned @ mesh.corner_normals[c].vector).normalized())
                b.uvs.append(tuple(uvs.data[c].uv) if has_place else ((WHITE % 4 + .5) / 4, 1 - (WHITE // 4 + .5) / ROWS))
                painted = color.data[c if color.domain == 'CORNER' else v].color if color else (1, 1, 1, 1)
                if painted[3] == 0: painted = (1, 1, 1, 1)
                b.colors.append((*(painted[i] * tint[i] for i in range(3)), code(groups[v], team)))
        evaluated.to_mesh_clear()
    return b, problems

def base_color(paint):
    if not paint or paint.name in (PLAIN, NATION, NATION_2): return 1, 1, 1
    shader = next((n for n in paint.node_tree.nodes if n.type == 'BSDF_PRINCIPLED'), None) if paint.node_tree else None
    if not shader: return paint.diffuse_color[:3]
    return (1, 1, 1) if shader.inputs['Base Color'].is_linked else shader.inputs['Base Color'].default_value[:3]

def check(name, b):
    """What would look wrong in the game"""
    if not b.faces: return ['There is no visible mesh'], []
    make = MAKERS[name]
    problems, notes = [], []
    triangles = sum(len(f) - 2 for f in b.faces)
    original = make(name)
    most = max(TRIANGLES.get(make, MOST_TRIANGLES), sum(len(f) - 2 for f in original.faces))
    if triangles > most: problems.append(f'{triangles} triangles, at most {most} are possible')
    size = [max(v[i] for v in b.verts) - min(v[i] for v in b.verts) for i in range(3)]
    low, usual_low = min(v.z for v in b.verts), min(v.z for v in original.verts)
    if abs(low - usual_low) > .1: problems.append(f'The lowest point is at {low:.2f} m, it should be at {usual_low:.2f} m')
    usual = [max(v[i] for v in original.verts) - min(v[i] for v in original.verts) for i in range(3)]
    if not .6 < size[2] / usual[2] < 1.6: problems.append(f'{size[2]:.2f} m high, the generated one is {usual[2]:.2f} m')
    before, now = {split(c[3]) for c in original.colors}, {split(c[3]) for c in b.colors}
    for limb in sorted({l for l, _ in before} - {l for l, _ in now}): notes.append(f'Nothing is in the vertex group "{GROUPS[limb]}", so that will not move')
    if 1 not in {t for _, t in now}: problems.append(f'Nothing has the material "{NATION}", so nobody could tell whose unit it is')
    print(f'{name}: {triangles} of at most {most} triangles, {size[0]:.2f} x {size[1]:.2f} x {size[2]:.2f} m')
    return problems, notes

def to_game(name):
    path = f'{BLENDS}/{name}.blend'
    if not os.path.exists(path): return [f'{path} does not exist. Leave out --export to make it.']
    bpy.ops.wm.open_mainfile(filepath=path)
    b, unknown = from_blender(name)
    problems, notes = check(name, b)
    for note in notes: print('NOTE:', note)
    problems += sorted(unknown)
    if problems: return problems
    s = meters(name)
    b.verts = [v * s for v in b.verts]
    b.occlude(.80, .07, 24)
    os.makedirs(f'{OUT}/units', exist_ok=True)
    export(f'units/{name}', [(name + '_lod0', b)])
    return []

if __name__ == '__main__':
    arguments = sys.argv[sys.argv.index('--') + 1:] if '--' in sys.argv else []
    names = [a for a in arguments if a != '--export']
    if len(names) != 1 or names[0] not in MAKERS: sys.exit(f'Which unit? One of: {", ".join(sorted(MAKERS))}')
    if '--export' in arguments:
        found = to_game(names[0])
        for problem in found: print('PROBLEM:', problem)
        print('Nothing was written.' if found else f'Written. Look at it: ./gradlew :renderer-3d:sandbox -Psandbox.args="--unit={names[0]}"')
        if found: sys.exit(1)
    elif os.path.exists(f'{BLENDS}/{names[0]}.blend'): bpy.ops.wm.open_mainfile(filepath=f'{BLENDS}/{names[0]}.blend')
    else: to_blender(names[0])
