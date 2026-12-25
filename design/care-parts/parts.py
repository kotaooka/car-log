import bpy, math, sys
from mathutils import Vector
OUT = sys.argv[sys.argv.index("--") + 1]
ONLY = sys.argv[sys.argv.index("--") + 2:]
pi = math.pi


def mat(name, color, rough=0.5, metal=0.0, coat=0.0):
    m = bpy.data.materials.new(name)
    m.use_nodes = True
    b = m.node_tree.nodes["Principled BSDF"]
    b.inputs["Base Color"].default_value = (*color, 1)
    b.inputs["Roughness"].default_value = rough
    b.inputs["Metallic"].default_value = metal
    b.inputs["Coat Weight"].default_value = coat
    return m


def mesh(name, verts, faces, material, smooth=True, bevel=0.0):
    me = bpy.data.meshes.new(name)
    me.from_pydata(verts, [], faces)
    me.validate()
    o = bpy.data.objects.new(name, me)
    bpy.context.collection.objects.link(o)
    me.materials.append(material)
    bpy.context.view_layer.objects.active = o
    o.select_set(True)
    bpy.ops.object.mode_set(mode="EDIT")
    bpy.ops.mesh.select_all(action="SELECT")
    bpy.ops.mesh.normals_make_consistent(inside=False)
    bpy.ops.object.mode_set(mode="OBJECT")
    if bevel:
        soft(o, bevel)
    if smooth:
        bpy.ops.object.shade_smooth_by_angle(angle=math.radians(35))
    o.select_set(False)
    return o


def soft(o, width, segments=4):
    b = o.modifiers.new("b", "BEVEL")
    b.width = width
    b.segments = segments
    b.limit_method = "ANGLE"
    b.harden_normals = False


def lathe(name, profile, material, steps=160, wave=None):
    verts, faces = [], []
    n = len(profile)
    for i in range(steps):
        a = 2 * pi * i / steps
        for r, z in profile:
            q = r * (wave(a, z) if wave else 1)
            verts.append((q * math.cos(a), q * math.sin(a), z))
    for i in range(steps):
        j = (i + 1) % steps
        for k in range(n - 1):
            faces.append((i * n + k, j * n + k, j * n + k + 1, i * n + k + 1))
    return mesh(name, verts, faces, material)


def box(name, size, at, material, bevel=0.03):
    x, y, z = (s / 2 for s in size)
    v = [(sx * x, sy * y, sz * z) for sx in (-1, 1) for sy in (-1, 1) for sz in (-1, 1)]
    o = mesh(name, v, [(0, 1, 3, 2), (4, 6, 7, 5), (0, 4, 5, 1), (2, 3, 7, 6), (0, 2, 6, 4), (1, 5, 7, 3)], material, True, bevel)
    o.location = at
    return o


def prism(name, outline, y0, y1, material, bevel=0.03):
    n = len(outline)
    v = [(x, y0, z) for x, z in outline] + [(x, y1, z) for x, z in outline]
    f = [tuple(range(n)), tuple(range(2 * n - 1, n - 1, -1))] + [(i, (i + 1) % n, n + (i + 1) % n, n + i) for i in range(n)]
    return mesh(name, v, f, material, True, bevel)


def rounded(points, radius, steps=8):
    out, n = [], len(points)
    for i in range(n):
        p, a, b = Vector(points[i]), Vector(points[i - 1]), Vector(points[(i + 1) % n])
        r = min(radius, (a - p).length * 0.45, (b - p).length * 0.45)
        s, e = p + (a - p).normalized() * r, p + (b - p).normalized() * r
        for k in range(steps + 1):
            t = k / steps
            q = s * (1 - t) ** 2 + p * 2 * t * (1 - t) + e * t * t
            out.append((q.x, q.y))
    return out


def join(objs, name):
    e = bpy.data.objects.new(name, None)
    bpy.context.collection.objects.link(e)
    for o in objs:
        o.parent = e
    return e


def tire():
    rubber, metal, dark = mat("rubber", (0.022, 0.023, 0.026), 0.62), mat("alloy", (0.62, 0.64, 0.67), 0.24, 1.0), mat("hub", (0.05, 0.05, 0.055), 0.4, 0.6)
    side = [(0.70, -0.27), (0.74, -0.30), (0.80, -0.315), (0.86, -0.318), (0.865, -0.324), (0.885, -0.324), (0.89, -0.316), (0.95, -0.30), (0.985, -0.275), (1.0, -0.245)]
    tread = []
    for z in (-0.15, 0.0, 0.15):
        tread += [(1.008, z - 0.024), (0.965, z - 0.02), (0.965, z + 0.02), (1.008, z + 0.024)]
    profile = side + tread + [(r, -z) for r, z in reversed(side)]
    out = [lathe("tire", profile, rubber, 220)]
    for i in range(72):
        for s in (-1, 1):
            g = box("sipe", (0.05, 0.011, 0.088), (0, 0, 0), dark, 0)
            a = 2 * pi * (i + (0.5 if s > 0 else 0)) / 72
            g.location = (0.9845 * math.cos(a), 0.9845 * math.sin(a), s * 0.205)
            g.rotation_euler = (s * 0.35, 0, a)
            out.append(g)
    rim = [(0.70, 0.285), (0.725, 0.292), (0.715, 0.262), (0.675, 0.225), (0.655, 0.10), (0.63, -0.10), (0.69, -0.27)]
    out.append(lathe("rim", rim, metal))
    out.append(lathe("disc", [(0.0, -0.02), (0.50, -0.02), (0.50, -0.06), (0.0, -0.06)], mat("disc", (0.33, 0.34, 0.36), 0.32, 1.0)))
    out.append(lathe("back", [(0.0, -0.12), (0.66, -0.12)], dark))
    for i in range(5):
        for s in (-1, 1):
            w0, w1, t = 0.052, 0.040, 0.05
            r0, r1, z0, z1 = 0.10, 0.69, 0.165, 0.235
            v = []
            for r, w, z in ((r0, w0, z0), (0.42, 0.040, 0.20), (r1, w1, z1)):
                off = s * (0.035 + 0.13 * (r - r0) / (r1 - r0))
                v += [(r, off - w, z - t), (r, off + w, z - t), (r, off + w * 0.7, z + t * 0.6), (r, off - w * 0.7, z + t * 0.6)]
            f = [(0, 1, 2, 3), (8, 11, 10, 9)] + [(4 * k + j, 4 * k + 4 + j, 4 * k + 4 + (j + 1) % 4, 4 * k + (j + 1) % 4) for k in range(2) for j in range(4)]
            o = mesh("spoke", v, f, metal, True, 0.012)
            o.rotation_euler = (0, 0, 2 * pi * i / 5 + pi / 2)
            out.append(o)
    out.append(lathe("hub", [(0.0, 0.185), (0.075, 0.185), (0.085, 0.175), (0.09, 0.19), (0.165, 0.185), (0.19, 0.16), (0.19, 0.05)], metal))
    out.append(lathe("cap", [(0.0, 0.20), (0.062, 0.196), (0.072, 0.18)], dark))
    for i in range(5):
        a = 2 * pi * i / 5 + pi / 2 + pi / 5
        o = lathe("nut", [(0.0, 0.20), (0.016, 0.20), (0.021, 0.193), (0.021, 0.15)], dark, 6)
        o.location = (0.128 * math.cos(a), 0.128 * math.sin(a), 0)
        out.append(o)
    e = join(out, "tire")
    e.rotation_euler = (pi / 2, 0, math.radians(-32))
    e.location = (0, 0, 1.0)
    return 1.0, 2.35


def oilfilter():
    paint, steel, seal = mat("paint", (0.62, 0.64, 0.67), 0.3, 0.0, 0.5), mat("steel", (0.6, 0.61, 0.63), 0.28, 1.0), mat("seal", (0.018, 0.018, 0.02), 0.5)
    k = lambda a, z: 1 - (0.05 * max(0, min(1, (z - 1.25) / 0.12)) * (0.5 + 0.5 * math.cos(15 * a)) ** 2)
    body = [(0.60, 0.13), (0.645, 0.16), (0.65, 0.20), (0.62, 0.235), (0.61, 0.27)] + [(0.61, 0.27 + 0.98 * i / 10) for i in range(1, 11)] + [(0.61, 1.27), (0.609, 1.31), (0.607, 1.36), (0.60, 1.44), (0.585, 1.50), (0.555, 1.545), (0.50, 1.575), (0.40, 1.59), (0.33, 1.585), (0.30, 1.565), (0.0, 1.56)]
    out = [lathe("body", body, paint, 240, k)]
    band = mat("band", (0.05, 0.13, 0.33), 0.35, 0.0, 0.5)
    out.append(lathe("band", [(0.6105, 0.52), (0.6135, 0.525), (0.6135, 1.0), (0.6105, 1.005)], band))
    out.append(lathe("line", [(0.6105, 1.035), (0.6135, 1.04), (0.6135, 1.065), (0.6105, 1.07)], band))
    out.append(lathe("base", [(0.17, 0.06), (0.19, 0.10), (0.58, 0.12), (0.61, 0.15)], steel))
    out.append(lathe("seal", [(0.43, 0.11), (0.43, 0.05), (0.45, 0.03), (0.51, 0.03), (0.53, 0.05), (0.53, 0.115)], seal))
    out.append(lathe("bore", [(0.17, 0.06), (0.16, 0.45)], mat("bore", (0.1, 0.1, 0.11), 0.4, 0.9)))
    for i in range(8):
        o = lathe("hole", [(0.0, 0.098), (0.045, 0.098)], seal, 40)
        a = 2 * pi * i / 8
        o.location = (0.31 * math.cos(a), 0.31 * math.sin(a), 0.004)
        out.append(o)
    e = join(out, "filter")
    e.rotation_euler = (-pi / 2, 0, math.radians(38))
    e.location = (0.5, -0.62, 0.655)
    return 0.66, 2.2


def battery():
    case, lid, lead = mat("case", (0.035, 0.037, 0.042), 0.42), mat("lid", (0.06, 0.063, 0.07), 0.38), mat("lead", (0.50, 0.51, 0.53), 0.36, 1.0)
    red, blue, label = mat("red", (0.60, 0.03, 0.025), 0.35), mat("blue", (0.03, 0.16, 0.50), 0.35), mat("label", (0.80, 0.82, 0.84), 0.4)
    out = [box("case", (1.9, 1.12, 1.12), (0, 0, 0.58), case, 0.05), box("foot", (1.98, 1.2, 0.09), (0, 0, 0.05), case, 0.02),
           box("lid", (1.97, 1.18, 0.24), (0, 0, 1.24), lid, 0.05), box("rise", (1.80, 0.56, 0.10), (0, 0.24, 1.39), lid, 0.035)]
    for i in range(6):
        o = lathe("plug", [(0.0, 0.02), (0.075, 0.02), (0.085, 0.01), (0.085, -0.02)], case, 48)
        o.location = (-0.72 + 0.288 * i, 0.27, 1.45)
        slot = box("slot", (0.10, 0.02, 0.012), (-0.72 + 0.288 * i, 0.27, 1.472), lid, 0.003)
        out += [o, slot]
    for x, ring in ((-0.74, blue), (0.74, red)):
        o = lathe("post", [(0.0, 0.25), (0.082, 0.25), (0.092, 0.238), (0.102, 0.0)], lead, 80)
        r = lathe("ring", [(0.10, 0.045), (0.165, 0.045), (0.178, 0.03), (0.18, 0.0)], ring, 80)
        o.location = r.location = (x, -0.32, 1.355)
        out += [o, r]
    out.append(box("label", (1.30, 0.012, 0.56), (0, -0.563, 0.64), label, 0.005))
    out.append(box("stripe", (1.30, 0.014, 0.12), (0, -0.564, 0.42), blue, 0.004))
    for i in range(3):
        out.append(box("rib", (0.02, 0.02, 0.8), (0.955, -0.3 + 0.3 * i, 0.6), case, 0.006))
    for x, s in ((-0.45, 1), (0.45, 2)):
        out.append(box("sign", (0.17, 0.016, 0.035), (x, -0.566, 0.74), case, 0.003))
        if s == 2:
            out.append(box("sign", (0.035, 0.016, 0.17), (x, -0.566, 0.74), case, 0.003))
    e = join(out, "battery")
    e.rotation_euler = (0, 0, math.radians(-30))
    return 0.78, 2.75


def oil():
    body, cap, label = mat("jug", (0.055, 0.06, 0.068), 0.34, 0.0, 0.25), mat("cap", (0.80, 0.33, 0.02), 0.35), mat("label", (0.82, 0.84, 0.86), 0.42)
    gold = mat("gold", (0.80, 0.33, 0.02), 0.4)
    o = prism("jug", rounded([(-0.62, 0.0), (0.62, 0.0), (0.62, 1.46), (0.36, 1.80), (-0.30, 1.80), (-0.62, 1.40)], 0.3), -0.30, 0.30, body, 0.07)
    hole = prism("hole", rounded([(0.20, 1.06), (0.45, 1.06), (0.45, 1.40), (0.30, 1.62), (0.14, 1.62)], 0.12), -1, 1, body, 0.0)
    hole.hide_render = True
    c = o.modifiers.new("c", "BOOLEAN")
    c.object = hole
    c.operation = "DIFFERENCE"
    o.modifiers.move(1, 0)
    neck = lathe("neck", [(0.17, 1.76), (0.17, 1.86), (0.20, 1.86), (0.20, 1.89)], body, 80)
    top = lathe("cap", [(0.205, 1.89), (0.21, 1.90), (0.21, 2.08), (0.195, 2.10), (0.0, 2.10)], cap, 180, lambda a, z: 1 + 0.018 * math.cos(36 * a))
    neck.location.x = top.location.x = -0.12
    parts = [o, hole, neck, top, box("label", (0.90, 0.012, 0.78), (0, -0.302, 0.54), label, 0.004), box("band", (0.90, 0.014, 0.16), (0, -0.303, 0.27), gold, 0.004)]
    drop = []
    for i in range(48):
        t = 2 * pi * i / 48
        drop.append((0.135 * math.sin(t) * math.sin(t / 2) ** 1.4, 0.65 + 0.19 * math.cos(t)))
    parts.append(prism("drop", drop, -0.314, -0.302, gold, 0.0))
    e = join(parts, "oil")
    e.rotation_euler = (0, 0, math.radians(-26))
    return 1.05, 2.45


def light(at, size, power, target):
    d = bpy.data.lights.new("l", "AREA")
    d.shape = "RECTANGLE"
    d.size, d.size_y = size
    d.energy = power
    o = bpy.data.objects.new("l", d)
    bpy.context.collection.objects.link(o)
    o.location = at
    o.rotation_euler = (Vector(target) - Vector(at)).to_track_quat("-Z", "Y").to_euler()


def render(name, build):
    bpy.ops.wm.read_factory_settings(use_empty=True)
    s = bpy.context.scene
    s.render.engine = "CYCLES"
    p = bpy.context.preferences.addons["cycles"].preferences
    p.compute_device_type = "OPTIX"
    p.get_devices()
    for d in p.devices:
        d.use = d.type == "OPTIX"
    s.cycles.device = "GPU"
    s.cycles.samples = 160
    s.cycles.use_denoising = True
    s.render.film_transparent = True
    s.render.resolution_x = s.render.resolution_y = 900
    s.view_settings.view_transform = "AgX"
    s.view_settings.look = "AgX - Medium High Contrast"
    mid, width = build()
    w = bpy.data.worlds.new("w")
    w.use_nodes = True
    w.node_tree.nodes["Background"].inputs[0].default_value = (0.75, 0.82, 0.9, 1)
    w.node_tree.nodes["Background"].inputs[1].default_value = 0.22
    s.world = w
    t = (0, 0, mid)
    light((-3.2, -2.6, 4.2), (2.6, 2.6), 150, t)
    light((3.8, -1.2, 2.2), (0.9, 3.4), 95, t)
    light((0.5, 3.6, 3.4), (3.4, 1.0), 170, t)
    light((-0.6, -5.0, 1.0), (3.0, 0.7), 20, t)
    me = bpy.data.meshes.new("floor")
    me.from_pydata([(-9, -9, 0), (9, -9, 0), (9, 9, 0), (-9, 9, 0)], [], [(0, 1, 2, 3)])
    f = bpy.data.objects.new("floor", me)
    f.is_shadow_catcher = True
    bpy.context.collection.objects.link(f)
    cam = bpy.data.cameras.new("c")
    cam.lens = 90
    c = bpy.data.objects.new("c", cam)
    bpy.context.collection.objects.link(c)
    far = width * 90 / 36 * 1.12
    c.location = Vector(t) + Vector((0, -math.cos(math.radians(20)), math.sin(math.radians(20)))) * far
    c.rotation_euler = (Vector(t) - c.location).to_track_quat("-Z", "Y").to_euler()
    s.camera = c
    s.render.filepath = f"{OUT}/{name}.png"
    bpy.ops.render.render(write_still=True)


for name, build in {"tire": tire, "oilfilter": oilfilter, "battery": battery, "oil": oil}.items():
    if not ONLY or name in ONLY:
        render(name, build)
