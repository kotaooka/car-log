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


def jug(color, tone, top_color):
    body, cap, label = mat("jug", color, 0.34, 0.0, 0.25), mat("cap", top_color, 0.35), mat("label", (0.82, 0.84, 0.86), 0.42)
    gold = mat("gold", tone, 0.4)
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


def oil():
    return jug((0.055, 0.06, 0.068), (0.80, 0.33, 0.02), (0.80, 0.33, 0.02))


def coolant():
    return jug((0.03, 0.33, 0.22), (0.02, 0.30, 0.19), (0.70, 0.72, 0.74))


def washer():
    return jug((0.05, 0.25, 0.62), (0.03, 0.20, 0.60), (0.70, 0.72, 0.74))


def dial(at, size, turn):
    rim, face, ink, red = mat("rim", (0.03, 0.03, 0.035), 0.35), mat("face", (0.85, 0.86, 0.87), 0.5), mat("ink", (0.02, 0.02, 0.025), 0.5), mat("needle", (0.65, 0.03, 0.02), 0.4)
    out = [lathe("rim", [(0.0, -0.16), (0.40, -0.16), (0.46, -0.10), (0.46, 0.08), (0.44, 0.11), (0.40, 0.11), (0.385, 0.05), (0.0, 0.05)], rim), lathe("face", [(0.0, 0.056), (0.385, 0.056)], face)]
    for i in range(11):
        a = math.radians(225 - 27 * i)
        t = box("tick", (0.075 if i % 5 == 0 else 0.045, 0.014, 0.006), (0.325 * math.cos(a), 0.325 * math.sin(a), 0.06), ink, 0)
        t.rotation_euler = (0, 0, a)
        out.append(t)
    a = math.radians(62)
    n = box("needle", (0.34, 0.026, 0.012), (0.11 * math.cos(a), 0.11 * math.sin(a), 0.075), red, 0.004)
    n.rotation_euler = (0, 0, a)
    out += [n, lathe("pin", [(0.0, 0.095), (0.04, 0.09), (0.045, 0.06)], ink, 48)]
    out.append(box("stem", (0.15, 0.13, 0.16), (0, -0.52, -0.02), mat("brass", (0.72, 0.60, 0.38), 0.3, 1.0), 0.02))
    e = join(out, "dial")
    e.scale = (size,) * 3
    e.location = at
    e.rotation_euler = (pi / 2, 0, turn)
    return e


def pressure():
    tire()
    dial((0.50, -0.95, 0.58), 0.80, math.radians(6))
    return 0.98, 2.6


def brakefluid():
    white, amber, black = mat("tank", (0.72, 0.73, 0.72), 0.35, 0.0, 0.3), mat("amber", (0.72, 0.42, 0.07), 0.3, 0.0, 0.4), mat("cap", (0.025, 0.025, 0.03), 0.4)
    yellow = mat("yellow", (0.85, 0.52, 0.02), 0.4)
    out = [prism("tank", rounded([(-0.8, 0.0), (0.8, 0.0), (0.8, 0.82), (0.42, 1.06), (-0.42, 1.06), (-0.8, 0.82)], 0.16), -0.45, 0.45, white, 0.07),
           prism("fluid", rounded([(-0.806, -0.004), (0.806, -0.004), (0.806, 0.56), (-0.806, 0.56)], 0.10), -0.456, 0.456, amber, 0.07)]
    for z in (0.24, 0.70):
        out.append(box("mark", (0.42, 0.012, 0.03), (-0.46, -0.46, z), black, 0.003))
    out.append(lathe("neck", [(0.37, 1.0), (0.37, 1.12)], white, 100))
    out.append(lathe("cap", [(0.42, 1.10), (0.44, 1.12), (0.44, 1.34), (0.42, 1.37), (0.0, 1.38)], black, 240, lambda a, z: 1 + 0.014 * math.cos(40 * a)))
    out.append(lathe("ring", [(0.30, 1.382), (0.30, 1.392), (0.25, 1.392), (0.25, 1.382)], yellow, 100))
    out.append(box("bang", (0.045, 0.16, 0.012), (0, 0.035, 1.387), yellow, 0.004))
    out.append(box("dot", (0.045, 0.045, 0.012), (0, -0.09, 1.387), yellow, 0.004))
    e = join(out, "fluid")
    e.rotation_euler = (0, 0, math.radians(-28))
    return 0.68, 2.25


def panel(frame, media, edge, pitch, depth):
    w, h = 0.98, 0.74
    out = [box("frame", (2 * w, edge, depth), (0, s * (h - edge / 2), 0), frame, 0.02) for s in (-1, 1)]
    out += [box("frame", (edge, 2 * h, depth), (s * (w - edge / 2), 0, 0), frame, 0.02) for s in (-1, 1)]
    n = round((2 * w - 2 * edge) / pitch)
    line = []
    for i in range(2 * n + 1):
        line.append((-w + edge + (2 * w - 2 * edge) * i / (2 * n), depth * 0.36 * (1 if i % 2 else -1)))
    back = [(x, z - 0.02) for x, z in reversed(line)]
    p = prism("pleats", line + back, -h + edge * 0.8, h - edge * 0.8, media, 0)
    return out + [p]


def cabinfilter():
    out = panel(mat("frame", (0.70, 0.72, 0.74), 0.55), mat("media", (0.50, 0.55, 0.58), 0.85), 0.05, 0.095, 0.24)
    arrow = mat("arrow", (0.04, 0.17, 0.50), 0.4)
    a = prism("arrow", [(-0.17, -0.028), (0.03, -0.028), (0.03, -0.07), (0.17, 0.0), (0.03, 0.07), (0.03, 0.028), (-0.17, 0.028)], -0.742, -0.738, arrow, 0)
    e = join(out + [a], "cabin")
    e.rotation_euler = (math.radians(62), 0, math.radians(-30))
    e.location = (0, 0, 0.76)
    return 0.72, 2.45


def airfilter():
    out = panel(mat("rubber", (0.60, 0.17, 0.02), 0.5), mat("media", (0.78, 0.70, 0.52), 0.85), 0.12, 0.11, 0.26)
    lip = mat("lip", (0.60, 0.17, 0.02), 0.5)
    out += [box("lip", (2.12, 0.10, 0.06), (0, s * 0.75, 0.11), lip, 0.025) for s in (-1, 1)] + [box("lip", (0.10, 1.60, 0.06), (s * 1.01, 0, 0.11), lip, 0.025) for s in (-1, 1)]
    e = join(out, "air")
    e.rotation_euler = (math.radians(28), 0, math.radians(-32))
    e.location = (0, 0, 0.55)
    return 0.55, 2.5


def wiper():
    black, rubber, grey = mat("beam", (0.06, 0.062, 0.068), 0.35, 0.0, 0.3), mat("rubber", (0.012, 0.012, 0.014), 0.6), mat("clip", (0.13, 0.135, 0.145), 0.4)
    def sweep(name, section, x0, x1, material, n=60):
        v, f, m = [], [], len(section)
        for i in range(n + 1):
            x = x0 + (x1 - x0) * i / n
            for y, z in section:
                v.append((x, y, z - 0.045 * x * x))
        for i in range(n):
            for k in range(m):
                f.append((i * m + k, i * m + (k + 1) % m, (i + 1) * m + (k + 1) % m, (i + 1) * m + k))
        f += [tuple(range(m)), tuple(range(n * m + m - 1, n * m - 1, -1))]
        return mesh(name, v, f, material)
    beam = [(-0.11, 0.0), (0.11, 0.0), (0.10, 0.045), (0.03, 0.075), (-0.02, 0.17), (-0.05, 0.17), (-0.09, 0.05)]
    out = [sweep("beam", beam, -1.5, -0.2, black), sweep("beam", beam, 0.2, 1.5, black), sweep("rail", [(-0.07, -0.02), (0.07, -0.02), (0.07, 0.03), (-0.07, 0.03)], -1.52, 1.52, grey),
           sweep("blade", [(-0.022, -0.17), (0.0, -0.185), (0.022, -0.17), (0.03, -0.10), (0.06, -0.07), (0.06, -0.015), (-0.06, -0.015), (-0.06, -0.07), (-0.03, -0.10)], -1.5, 1.5, rubber)]
    out += [box("clip", (0.44, 0.26, 0.17), (0, 0, 0.075), grey, 0.045), box("lock", (0.22, 0.17, 0.08), (0.02, 0, 0.185), black, 0.03)]
    for s in (-1, 1):
        o = box("end", (0.09, 0.24, 0.14), (s * 1.52, 0, 0.04 - 0.045 * 1.52 ** 2), grey, 0.035)
        o.rotation_euler = (0, s * 0.137, 0)
        out.append(o)
    e = join(out, "wiper")
    e.rotation_euler = (math.radians(24), math.radians(-24), math.radians(26))
    e.scale = (0.86, 1.25, 1.25)
    e.location = (0, 0, 0.92)
    return 0.92, 2.6


def plug():
    steel, white, nickel = mat("steel", (0.60, 0.61, 0.63), 0.25, 1.0), mat("ceramic", (0.80, 0.81, 0.82), 0.18, 0.0, 0.8), mat("nickel", (0.40, 0.39, 0.37), 0.35, 1.0)
    rib = []
    for i in range(5):
        z = 1.34 + 0.11 * i
        rib += [(0.158, z), (0.172, z + 0.02), (0.172, z + 0.06), (0.158, z + 0.08), (0.150, z + 0.095)]
    out = [lathe("ceramic", [(0.205, 1.02), (0.205, 1.12), (0.18, 1.28)] + rib + [(0.145, 1.92), (0.12, 1.96), (0.0, 1.96)], white),
           lathe("post", [(0.055, 1.94), (0.055, 2.02), (0.085, 2.05), (0.085, 2.17), (0.065, 2.20), (0.0, 2.20)], steel, 80),
           lathe("hex", [(0.0, 0.80), (0.27, 0.80), (0.30, 0.825), (0.30, 1.0), (0.27, 1.025), (0.0, 1.03)], steel, 6), lathe("shell", [(0.235, 1.0), (0.235, 1.08), (0.20, 1.10)], steel),
           lathe("seat", [(0.0, 0.72), (0.245, 0.72), (0.255, 0.74), (0.255, 0.80)], steel), lathe("washer", [(0.19, 0.66), (0.262, 0.665), (0.27, 0.69), (0.262, 0.715), (0.19, 0.72)], nickel)]
    v, f, turns, m = [], [], 13, 60
    prof = [(0.168, 0.0), (0.198, 0.25), (0.198, 0.4), (0.168, 0.75)]
    p = 0.036
    rings = turns * m
    for i in range(rings + 1):
        a = 2 * pi * i / m
        for q, t in prof:
            v.append((q * math.cos(a), q * math.sin(a), 0.17 + p * (i / m + t)))
    for i in range(rings):
        for k in range(3):
            f.append((4 * i + k, 4 * i + 4 + k, 4 * i + 5 + k, 4 * i + 1 + k))
        if i + m <= rings:
            f.append((4 * i + 3, 4 * i + 7, 4 * (i + m) + 4 if i + m < rings else 4 * (i + m), 4 * (i + m)))
    out += [mesh("thread", v, f, steel), lathe("core", [(0.0, 0.16), (0.172, 0.16), (0.172, 0.68)], steel), lathe("nose", [(0.0, 0.075), (0.05, 0.08), (0.085, 0.165)], white), lathe("tip", [(0.0, 0.035), (0.032, 0.035), (0.032, 0.09)], nickel, 48)]
    out += [box("ground", (0.045, 0.075, 0.18), (0.13, 0, 0.085), nickel, 0.01), box("ground", (0.17, 0.075, 0.04), (0.065, 0, 0.0), nickel, 0.012)]
    e = join(out, "plug")
    e.rotation_euler = (0, math.radians(38), math.radians(-18))
    e.location = (-0.62, 0.2, 0.18)
    return 1.0, 2.25


def belt():
    rubber = mat("belt", (0.028, 0.029, 0.032), 0.55)
    path = []
    n = 120
    for i in range(n):
        a = pi / 2 + pi * i / n
        path.append((-0.52 + 0.50 * math.cos(a), 0.50 * math.sin(a), math.cos(a), math.sin(a)))
    for i in range(n):
        a = -pi / 2 + pi * i / n
        path.append((0.62 + 0.40 * math.cos(a), 0.40 * math.sin(a), math.cos(a), math.sin(a)))
    ribs, w = 6, 0.42
    section = [(0.0, -w / 2), (0.0, w / 2)]
    for i in range(ribs):
        y = w / 2 - w * i / ribs
        s = w / ribs
        section += [(-0.05, y), (-0.095, y - s * 0.32), (-0.095, y - s * 0.68), (-0.05, y - s)]
    m, k = len(section), len(path)
    v = [(x + d * nx, y, z + d * nz) for x, z, nx, nz in path for d, y in section]
    f = [(i * m + j, i * m + (j + 1) % m, ((i + 1) % k) * m + (j + 1) % m, ((i + 1) % k) * m + j) for i in range(k) for j in range(m)]
    e = join([mesh("belt", v, f, rubber)], "belt")
    e.rotation_euler = (math.radians(-6), math.radians(-12), math.radians(-32))
    e.location = (0, 0, 0.66)
    return 0.62, 2.3


def brake():
    iron, dark, hat, red = mat("iron", (0.50, 0.51, 0.53), 0.26, 1.0), mat("dark", (0.02, 0.02, 0.022), 0.6), mat("hat", (0.16, 0.165, 0.175), 0.45, 0.8), mat("caliper", (0.55, 0.03, 0.02), 0.35, 0.0, 0.5)
    out = [lathe("front", [(0.50, 0.05), (0.50, 0.085), (0.99, 0.085), (1.0, 0.075), (1.0, 0.035), (0.99, 0.03), (0.5, 0.03)], iron, 220), lathe("rear", [(0.5, -0.03), (0.99, -0.03), (1.0, -0.035), (1.0, -0.075), (0.99, -0.085), (0.5, -0.085)], iron, 220), lathe("vent", [(0.93, -0.04), (0.93, 0.04)], dark)]
    for i in range(48):
        a = 2 * pi * i / 48
        g = box("vane", (0.08, 0.02, 0.066), (0.95 * math.cos(a), 0.95 * math.sin(a), 0), iron, 0)
        g.rotation_euler = (0, 0, a)
        out.append(g)
    for i in range(36):
        a = 2 * pi * i / 36
        q = (0.62, 0.75, 0.88)[i % 3]
        o = lathe("hole", [(0.0, 0.0862), (0.022, 0.0862)], dark, 28)
        o.location = (q * math.cos(a), q * math.sin(a), 0)
        out.append(o)
    out.append(lathe("hat", [(0.0, 0.24), (0.17, 0.24), (0.17, 0.27), (0.40, 0.27), (0.44, 0.24), (0.455, 0.09), (0.51, 0.088)], hat))
    out.append(lathe("bore", [(0.0, 0.242), (0.165, 0.242)], dark))
    for i in range(5):
        a = 2 * pi * i / 5 + 0.3
        o = lathe("bolt", [(0.0, 0.273), (0.036, 0.273)], dark, 40)
        o.location = (0.285 * math.cos(a), 0.285 * math.sin(a), 0)
        out.append(o)
    arc = [(1.12 * math.cos(t), 1.12 * math.sin(t)) for t in [math.radians(118 + 62 * i / 24) for i in range(25)]] + [(0.60 * math.cos(t), 0.60 * math.sin(t)) for t in [math.radians(178 - 58 * i / 24) for i in range(25)]]
    c = prism("caliper", arc, -0.27, 0.20, red, 0.05)
    c.rotation_euler = (-pi / 2, 0, 0)
    c.scale = (1, 1, -1)
    out.append(c)
    e = join(out, "brake")
    e.rotation_euler = (pi / 2, 0, math.radians(-32))
    e.location = (0, 0, 1.0)
    return 1.02, 2.35


def tool():
    steel = mat("steel", (0.56, 0.57, 0.60), 0.24, 1.0)
    head = [(0.36 * math.cos(t), 1.05 + 0.33 * math.sin(t)) for t in [math.radians(48 + (360 - 96) * i / 40 + 48) for i in range(41)]]
    head += [(0.155, 1.05 + 0.33 * 0.84), (0.155, 1.02), (0.08, 0.93), (-0.08, 0.93), (-0.155, 1.02), (-0.155, 1.05 + 0.33 * 0.84)]
    grip = rounded([(-0.13, -0.95), (0.13, -0.95), (0.105, 0.85), (-0.105, 0.85)], 0.03)
    out = [prism("head", [(x, z) for x, z in head if True], -0.085, 0.085, steel, 0.02), prism("grip", grip, -0.055, 0.055, steel, 0.03)]
    ring = lathe("ring", [(0.17, -0.10), (0.27, -0.10), (0.30, -0.07), (0.30, 0.07), (0.27, 0.10), (0.17, 0.10), (0.17, -0.10)], steel, 144, lambda a, z: 1)
    ring.rotation_euler = (pi / 2, 0, 0)
    ring.location = (0, 0, -1.12)
    e = join(out + [ring], "tool")
    e.rotation_euler = (math.radians(-18), math.radians(40), math.radians(-14))
    e.location = (0, 0, 1.28)
    return 1.24, 2.75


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


for name, build in {f.__name__: f for f in (tire, pressure, oilfilter, battery, oil, coolant, washer, brakefluid, cabinfilter, airfilter, wiper, plug, belt, brake, tool)}.items():
    if not ONLY or name in ONLY:
        render(name, build)
