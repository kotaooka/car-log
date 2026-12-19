import bpy
import json
import math
import os
import sys

import numpy as np
from mathutils import Matrix, Vector

args = json.loads(sys.argv[sys.argv.index("--") + 1])
bpy.ops.wm.read_factory_settings(use_empty=True)
bpy.ops.import_scene.gltf(filepath=args["model"])
scene = bpy.context.scene
for name in ("Icosphere",):
    if name in bpy.data.objects:
        bpy.data.objects.remove(bpy.data.objects[name])

meshes = [o for o in bpy.data.objects if o.type == "MESH"]
for o in meshes:
    world = o.matrix_world.copy()
    o.parent = None
    o.modifiers.clear()
    o.matrix_world = world
bpy.context.view_layer.update()
floor = min((o.matrix_world @ Vector(c)).z for o in meshes if o.name.startswith("tire") for c in o.bound_box)
flip = Matrix.Translation((0, -0.27, -floor)) @ Matrix.Diagonal((-1, 1, 1, 1))
shift = Matrix.Translation((0, -0.27, -floor))
for o in meshes:
    o.matrix_world = (shift if o.name.startswith("engine_") else flip) @ o.matrix_world
bpy.context.view_layer.update()


def material(name, **values):
    m = bpy.data.materials.new(name)
    b = m.node_tree.nodes["Principled BSDF"] if m.node_tree else None
    if b is None:
        m.use_nodes = True
        b = m.node_tree.nodes["Principled BSDF"]
    for key, value in values.items():
        b.inputs[key.replace("_", " ")].default_value = value
    return m


def swap(old, new):
    for o in meshes:
        for slot in o.material_slots:
            if slot.material and slot.material.name == old:
                slot.material = new


black = (0.004, 0.005, 0.006, 1)
window = material("window", Base_Color=black, Roughness=0.03, Alpha=0.72, Coat_Weight=1.0, Coat_Roughness=0.02)
tint = material("tint", Base_Color=black, Roughness=0.03, Alpha=0.93, Coat_Weight=1.0, Coat_Roughness=0.02)
lens = material("lens", Base_Color=(1, 1, 1, 1), Roughness=0.02, Alpha=0.12, Coat_Weight=1.0, Coat_Roughness=0.01)
red = material("red", Base_Color=(0.28, 0.004, 0.006, 1), Roughness=0.12, Coat_Weight=1.0)
led = material("led", Base_Color=(0.4, 0.0, 0.0, 1), Emission_Color=(1, 0.02, 0.02, 1))
drl = material("drl", Base_Color=(0.9, 0.95, 1, 1), Emission_Color=(0.86, 0.94, 1, 1))
trim = material("trim", Base_Color=(0.008, 0.009, 0.01, 1), Roughness=0.5)
swap("Glass_ext", window)
swap("Glass_ext-tinted", tint)
swap("Glass_-_Clear", lens)
swap("Glass_-_Clear_-_Ridged_-_UV", lens)
swap("Glass_-_Red", red)
swap("Glass_-_Red_-_Rough", led)
swap("black-metal", trim)
swap("Rubber_-_Black", trim)
swap("wipers", trim)
for o in meshes:
    if o.name.startswith("headlight-drl"):
        o.data.materials.clear()
        o.data.materials.append(drl)

screen = material("screen", Base_Color=(0.006, 0.009, 0.011, 1), Roughness=0.12, Coat_Weight=1.0)
media = bpy.data.objects["dashboard-base_media_0"]
media.data.materials.append(screen)
for polygon in media.data.polygons:
    if abs((media.matrix_world @ polygon.center).x) < 0.24:
        polygon.material_index = len(media.data.materials) - 1

body = bpy.data.materials["car-body"]
tree = body.node_tree
bsdf = next(n for n in tree.nodes if n.type == "BSDF_PRINCIPLED")


def masked(socket, paint):
    link = socket.links[0] if socket.is_linked else None
    mix = tree.nodes.new("ShaderNodeMix")
    color = socket.type == "RGBA"
    mix.data_type = "RGBA" if color else "FLOAT"
    a, b, out = (mix.inputs[6], mix.inputs[7], mix.outputs[2]) if color else (mix.inputs[2], mix.inputs[3], mix.outputs[0])
    if link:
        tree.links.new(link.from_socket, a)
    else:
        a.default_value = socket.default_value
    b.default_value = paint
    tree.links.new(mask.outputs[0], mix.inputs[0])
    tree.links.new(out, socket)
    return b


source = bsdf.inputs["Base Color"].links[0].from_socket
hsv = tree.nodes.new("ShaderNodeSeparateColor")
hsv.mode = "HSV"
tree.links.new(source, hsv.inputs[0])
mask = tree.nodes.new("ShaderNodeMath")
mask.operation = "GREATER_THAN"
mask.inputs[1].default_value = 0.6
tree.links.new(hsv.outputs[1], mask.inputs[0])
value = tree.nodes.new("ShaderNodeMapRange")
value.inputs["From Min"].default_value, value.inputs["From Max"].default_value = 0.04, 0.3
value.inputs["To Min"].default_value, value.inputs["To Max"].default_value = 0.12, 1.0
tree.links.new(hsv.outputs[2], value.inputs["Value"])
shade = tree.nodes.new("ShaderNodeVectorMath")
shade.operation = "SCALE"
tree.links.new(source, shade.inputs[0])
tree.links.new(value.outputs[0], shade.inputs["Scale"])
tree.links.new(shade.outputs[0], bsdf.inputs["Base Color"])
paint = masked(bsdf.inputs["Base Color"], (*args["paint"], 1))
masked(bsdf.inputs["Metallic"], 0.75)
masked(bsdf.inputs["Roughness"], args.get("rough", 0.36))
masked(bsdf.inputs["Coat Weight"], args.get("coat", 0.7))
bsdf.inputs["Coat Roughness"].default_value = args.get("coat_rough", 0.08)

hinge = Vector((0, -0.34 - 0.27, 0.96 - floor))
hood = [o for o in meshes if o.name.startswith("hood_")]
closed = {o: o.matrix_world.copy() for o in hood}

world = bpy.data.worlds.new("w")
scene.world = world
world.use_nodes = True
sky = world.node_tree.nodes["Background"]
lights = []


def area(location, size, power, target=(0, 0, 0.6), color=(1, 1, 1)):
    data = bpy.data.lights.new("a", "AREA")
    data.shape = "RECTANGLE"
    data.size, data.size_y = size
    data.energy = power
    data.color = color
    o = bpy.data.objects.new("a", data)
    o.location = location
    o.rotation_euler = (Vector(target) - Vector(location)).to_track_quat("-Z", "Y").to_euler()
    o.visible_camera = False
    data.use_nodes = True
    nodes, links = data.node_tree.nodes, data.node_tree.links
    emission = next(n for n in nodes if n.type == "EMISSION")
    split = nodes.new("ShaderNodeSeparateXYZ")
    links.new(nodes.new("ShaderNodeNewGeometry").outputs["Parametric"], split.inputs[0])
    last = None
    for axis in (0, 1):
        edge = nodes.new("ShaderNodeMath")
        edge.operation = "PINGPONG"
        edge.inputs[1].default_value = 0.5
        links.new(split.outputs[axis], edge.inputs[0])
        soft = nodes.new("ShaderNodeMapRange")
        soft.interpolation_type = "SMOOTHERSTEP"
        soft.inputs["From Max"].default_value = 0.5
        soft.inputs["To Max"].default_value = 1.9
        links.new(edge.outputs[0], soft.inputs["Value"])
        if last:
            both = nodes.new("ShaderNodeMath")
            both.operation = "MULTIPLY"
            links.new(last, both.inputs[0])
            links.new(soft.outputs[0], both.inputs[1])
            last = both.outputs[0]
        else:
            last = soft.outputs[0]
    links.new(last, emission.inputs["Strength"])
    scene.collection.objects.link(o)
    lights.append(o)


def light(theme, top):
    for o in lights:
        bpy.data.objects.remove(o)
    lights.clear()
    dark = theme == "dark"
    sky.inputs[0].default_value = (0.45, 0.6, 0.7, 1) if dark else (0.93, 0.97, 1, 1)
    sky.inputs[1].default_value = 0.22 if dark else args.get("sky", 0.75)
    k = 0.6 if dark else args.get("key", 1.0)
    rim = 1.9 if dark else 1.0
    if top:
        area((-4.4, -0.2, 4.2), (6.5, 2.2), 620 * k, (0, 0, 0.5))
        area((4.4, 0.2, 4.2), (6.5, 2.2), 380 * k, (0, 0, 0.5))
        area((0, -5.5, 3.6), (4.0, 1.6), 300 * k, (0, -1.5, 0.5))
        area((0, 5.5, 3.6), (4.0, 1.6), 200 * k, (0, 1.5, 0.5))
    area((0, 0.2, 5.4), (2.6, 7.0), (60 if top else 420) * k)
    area((-5.5, -1.5, 2.6), (6.5, 0.9), 520 * k * rim, (0, -0.3, 0.6))
    area((5.5, 0.5, 2.4), (7.0, 0.7), 420 * k * rim, (0, 0.2, 0.6))
    area((0.5, -6.5, 2.2), (4.5, 0.6), 260 * k * rim, (0, -1.5, 0.5))
    area((0, 6.5, 2.6), (4.0, 0.8), 300 * k * rim, (0, 1.5, 0.7))
    drl.node_tree.nodes["Principled BSDF"].inputs["Emission Strength"].default_value = 9 if dark else 3.5
    led.node_tree.nodes["Principled BSDF"].inputs["Emission Strength"].default_value = 4 if dark else 0.8


bpy.ops.mesh.primitive_plane_add(size=60)
ground = bpy.context.object
ground.is_shadow_catcher = True
ground.visible_glossy = False

camera = bpy.data.objects.new("c", bpy.data.cameras.new("c"))
scene.collection.objects.link(camera)
scene.camera = camera


def look(shot):
    target = Vector(shot.get("target", (0, 0, 0.55)))
    az, el, dist = math.radians(shot["az"]), math.radians(shot["el"]), shot.get("dist", 11)
    direction = Vector((math.sin(az) * math.cos(el), -math.cos(az) * math.cos(el), math.sin(el)))
    camera.location = target + direction * dist
    over = Vector((-math.sin(az), math.cos(az), 0)) if shot.get("nose") == "down" else Vector((0, -1, 0))
    up = Vector((0, 0, 1)) if shot["el"] < 89 else over
    z = direction.normalized()
    x = up.cross(z).normalized()
    y = z.cross(x)
    camera.matrix_world = Matrix.Translation(camera.location) @ Matrix((x, y, z)).transposed().to_4x4()
    camera.data.sensor_width = 36
    camera.data.sensor_fit = "HORIZONTAL"
    camera.data.lens = 18 * dist / (shot["width"] / 2)


def soften(path, edge):
    image = bpy.data.images.load(path, check_existing=False)
    w, h = image.size
    pixels = np.empty(w * h * 4, dtype=np.float32)
    image.pixels.foreach_get(pixels)
    pixels = pixels.reshape(h, w, 4)
    x = np.abs(np.linspace(-1, 1, w))[None, :]
    y = np.abs(np.linspace(-1, 1, h))[:, None]
    fade = np.clip((1 - x) / 0.22, 0, 1) * np.clip((1 - y) / 0.22, 0, 1)
    if not edge:
        fade = np.ones_like(fade)
    alpha = np.clip((pixels[..., 3] - 0.06) / 0.94, 0, 1) * fade * fade * (3 - 2 * fade)
    pixels[..., :3] = (0.03, 0.045, 0.05)
    pixels[..., 3] = alpha
    image.pixels.foreach_set(pixels.ravel())
    image.filepath_raw = path
    image.file_format = "PNG"
    image.save()
    bpy.data.images.remove(image)


def read(path, keep=False):
    image = bpy.data.images.load(path, check_existing=False)
    w, h = image.size
    pixels = np.empty(w * h * 4, dtype=np.float32)
    image.pixels.foreach_get(pixels)
    bpy.data.images.remove(image)
    if not keep:
        os.remove(path)
    return pixels.reshape(h, w, 4)


def join(path, shadow):
    top = read(path + ".png")
    if shadow:
        low = read(path + "-shadow.png")
        a, b = top[..., 3:], low[..., 3:]
        alpha = a + b * (1 - a)
        color = (top[..., :3] * a + low[..., :3] * b * (1 - a)) / np.maximum(alpha, 1e-5)
        top = np.concatenate([color, alpha], axis=2).astype(np.float32)
    h, w = top.shape[:2]
    image = bpy.data.images.new("out", w, h, alpha=True)
    image.pixels.foreach_set(top.ravel())
    image.filepath_raw = path + ".webp"
    image.file_format = "WEBP"
    image.save(quality=args["webp"])
    bpy.data.images.remove(image)


def glow(path, gamma=1.2, top=0.72):
    white, black = read(path + "-white.png"), read(path + ".png", keep=True)
    light = np.clip(white[..., :3] * white[..., 3:] - black[..., :3] * black[..., 3:], 0, 1).mean(axis=2)
    light = np.where(light < 0.012, 0, (light / top) ** gamma * top)
    h, w = light.shape
    pixels = np.ones((h, w, 4), dtype=np.float32)
    pixels[..., :3] = np.clip(light, 0, 1)[..., None]
    image = bpy.data.images.new("glow", w, h, alpha=False)
    image.pixels.foreach_set(pixels.ravel())
    image.filepath_raw = path.replace("car_", "glow_car_").replace("part_", "glow_part_") + ".webp"
    image.file_format = "WEBP"
    image.save(quality=args["webp"])
    bpy.data.images.remove(image)


prefs = bpy.context.preferences.addons["cycles"].preferences
prefs.compute_device_type = "OPTIX"
prefs.get_devices()
for d in prefs.devices:
    d.use = d.type == "OPTIX"
scene.render.engine = "CYCLES"
scene.cycles.device = "GPU"
scene.cycles.samples = args.get("samples", 128)
scene.cycles.use_denoising = True
scene.cycles.denoiser = "OPENIMAGEDENOISE"
scene.cycles.denoising_use_gpu = True
scene.render.film_transparent = True
scene.render.use_persistent_data = True
scene.view_settings.view_transform = "AgX"
scene.view_settings.look = "AgX - Medium High Contrast"
scene.render.image_settings.file_format = "PNG"
scene.render.image_settings.color_mode = "RGBA"

for shot in args["shots"]:
    light(shot["theme"], shot["el"] > 60)
    scene.view_settings.exposure = shot.get("exposure", 0.0)
    turn = Matrix.Translation(hinge) @ Matrix.Rotation(-math.radians(shot.get("hood", 0)), 4, "X") @ Matrix.Translation(-hinge)
    for o in hood:
        o.matrix_world = turn @ closed[o]
    look(shot)
    for m, full in ((window, 0.72), (tint, 0.93)):
        m.node_tree.nodes["Principled BSDF"].inputs["Alpha"].default_value = shot.get("glass", full)
    camera.data.clip_start = 0.02
    if "fill" in shot:
        area((-0.6, -2.6, 2.3), (1.2, 0.8), shot["fill"], (0, -1.2, 0.6))
    camera.data.dof.use_dof = "fstop" in shot
    camera.data.dof.focus_distance = shot.get("dist", 11)
    camera.data.dof.aperture_fstop = shot.get("fstop", 2.8)
    scene.render.resolution_x, scene.render.resolution_y = shot["size"]
    path = f"{args['out']}/{shot['name']}"
    ground.hide_render = True
    for o in meshes:
        o.is_holdout = False
    scene.render.filepath = path + ".png"
    bpy.ops.render.render(write_still=True)
    if args.get("glow"):
        paint.default_value = (0.72, 0.74, 0.76, 1)
        scene.render.filepath = path + "-white.png"
        bpy.ops.render.render(write_still=True)
        paint.default_value = (*args["paint"], 1)
        glow(path)
    if shot.get("shadow", True):
        ground.hide_render = False
        for o in meshes:
            o.is_holdout = True
        scene.render.filepath = path + "-shadow.png"
        bpy.ops.render.render(write_still=True)
        soften(path + "-shadow.png", shot.get("fade", True))
    if args.get("webp"):
        join(path, shot.get("shadow", True))
    print("DONE", shot["name"], flush=True)
