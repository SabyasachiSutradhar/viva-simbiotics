"""Render the bacillus colony in Blender: rods as capsules on an agar slab.

Runs INSIDE Blender (it needs bpy), headless:

    /Applications/Blender.app/Contents/MacOS/Blender -b -P render_blender.py -- \
        --data data/colony.npz --out renders/still.png
    /Applications/Blender.app/Contents/MacOS/Blender -b -P render_blender.py -- \
        --data data/frames.npz --out renders/frames/

INPUT
-----
    data/colony.npz   one state (final colony) - written by both simulation
                      scripts; renders a single PNG
    data/frames.npz   the whole history - written by
                      biofilm_bacillus_3DNutrient_blender.py; renders one PNG
                      per frame into a directory (stitch with ffmpeg)

WHAT IS DRAWN
-------------
Each rod is an exact capsule of radius r_rod between its two end-cap centres,
coloured by the height of its centre above the agar (reversed magma: the
basal layer bright, the top dark). The agar is a slab whose top face is coloured by the
nutrient left in it, S(x, z) (YlGn, 0 to N0, as in figure_depletion).

Coordinates: the simulation has y up and the colony in the x-z plane. Blender
has z up, so (x, y, z)_sim -> (x, z, y - y_floor). That keeps the picture the
same way round as the matplotlib top view (x right, z up the page).
"""

import argparse
import math
import pathlib
import sys

import bpy
import numpy as np

N_SIDE = 12      # vertices around a rod
N_CAP = 4        # rings per hemispherical cap
AGAR_DEPTH = 8.0  # um, thickness of the slab drawn under the colony


# matplotlib colour maps as ramp stops (sRGB hex; converted to linear below)
YLGN = [(0.00, "ffffe5"), (0.25, "d9f0a3"), (0.50, "78c679"),
        (0.75, "238443"), (1.00, "004529")]
MAGMA = [(0.00, "000004"), (0.25, "51127c"), (0.50, "b73779"),
         (0.75, "fc8961"), (1.00, "fcfdbf")]


def parse_args():
    argv = sys.argv[sys.argv.index("--") + 1:] if "--" in sys.argv else []
    ap = argparse.ArgumentParser()
    ap.add_argument("--data", required=True)
    ap.add_argument("--out", required=True)
    ap.add_argument("--frames", default=None,
                    help="frame range for frames.npz, e.g. 0:10 (default all)")
    ap.add_argument("--samples", type=int, default=128)
    ap.add_argument("--res", default="1920x1080")
    ap.add_argument("--elev", type=float, default=30.0,
                    help="camera elevation above the agar, degrees")
    ap.add_argument("--azim", type=float, default=35.0,
                    help="camera azimuth from the -y side, degrees")
    ap.add_argument("--hmax", type=float, default=None,
                    help="height (um) at the top of the colour map; default "
                         "the tallest rod in the data")
    ap.add_argument("--zoom", type=float, default=1.3,
                    help="> 1 moves the camera in; the box may be clipped")
    ap.add_argument("--alpha", type=float, default=0.2,
                    help="rod opacity, 0 (invisible) to 1 (solid)")
    ap.add_argument("--cmin", type=float, default=0.15,
                    help="darkest point of the magma map, used for the tallest rods; "
                         "above 0 so they are dark purple, not black")
    return ap.parse_args(argv)


def load(path):
    """Return (list of (t, p0, p1)), nutrient frames, metadata."""
    d = np.load(path)
    if "offsets" in d.files:                      # frames.npz
        off = d["offsets"]
        frames = [(float(d["t"][i]), d["p0"][off[i]:off[i + 1]],
                   d["p1"][off[i]:off[i + 1]]) for i in range(len(off) - 1)]
        nut = list(d["surface_nutrient"])
        meta = dict(y_floor=float(d["y_floor"]), r_rod=float(d["r_rod"]),
                    n0=float(d["n0"]), box=float(d["box_xz"]),
                    box_y=float(d["box_y"]) if "box_y" in d.files else 50.0)
    else:                                         # colony.npz: one state
        frames = [(float(d["t"]), d["p0"], d["p1"])]
        nut = [d["surface_nutrient"]]
        # colony.npz predates these fields; values from the simulation config
        meta = dict(y_floor=-25.0, r_rod=0.4, n0=1.0, box=float(d["box_xz"]),
                    box_y=50.0)
    return frames, nut, meta


def to_blender(p, y_floor):
    return np.c_[p[:, 0], p[:, 2], p[:, 1] - y_floor]


def srgb_to_linear(h):
    c = np.array([int(h[i:i + 2], 16) / 255.0 for i in (0, 2, 4)])
    return tuple(np.where(c <= 0.04045, c / 12.92,
                          ((c + 0.055) / 1.055) ** 2.4)) + (1.0,)


def set_ramp(ramp, stops):
    els = ramp.color_ramp.elements
    while len(els) > 1:
        els.remove(els[-1])
    els[0].position, els[0].color = stops[0][0], srgb_to_linear(stops[0][1])
    for pos, h in stops[1:]:
        e = els.new(pos)
        e.color = srgb_to_linear(h)


# --------------------------------------------------------------------------
# geometry
# --------------------------------------------------------------------------

def capsule_mesh(a, b, r, height01, name="rods"):
    """One mesh holding a capsule per rod, built with numpy.

    Building it directly (rather than instancing a template) keeps the caps
    exactly hemispherical whatever the rod length; scaling one template along
    its axis would squash the caps of short rods and stretch those of long
    ones."""
    n = len(a)
    d = b - a
    L = np.linalg.norm(d, axis=1)
    u = d / np.maximum(L, 1e-9)[:, None]
    # any vector not parallel to u, then two perpendiculars
    helper = np.where(np.abs(u[:, 2:3]) < 0.9, [[0, 0, 1.0]], [[1.0, 0, 0]])
    v = np.cross(u, helper)
    v /= np.linalg.norm(v, axis=1)[:, None]
    w = np.cross(u, v)

    # rings: (fixed axial offset, does the offset include L, ring radius)
    rings = []
    for j in range(1, N_CAP + 1):                 # cap at a, pole excluded
        phi = -math.pi / 2 + j * (math.pi / 2) / N_CAP
        rings.append((r * math.sin(phi), 0.0, r * math.cos(phi)))
    for j in range(N_CAP):                        # cap at b, pole excluded
        phi = j * (math.pi / 2) / N_CAP
        rings.append((r * math.sin(phi), 1.0, r * math.cos(phi)))
    nr = len(rings)
    th = np.linspace(0, 2 * math.pi, N_SIDE, endpoint=False)
    cos_t, sin_t = np.cos(th), np.sin(th)

    per = nr * N_SIDE + 2
    verts = np.empty((n, per, 3), dtype=np.float32)
    for k, (off, use_L, rad) in enumerate(rings):
        axial = off + use_L * L                   # (n,)
        centre = a + axial[:, None] * u           # (n, 3)
        ring = (cos_t[None, :, None] * v[:, None, :]
                + sin_t[None, :, None] * w[:, None, :]) * rad
        verts[:, k * N_SIDE:(k + 1) * N_SIDE] = centre[:, None, :] + ring
    verts[:, -2] = a - r * u                      # pole at a
    verts[:, -1] = b + r * u                      # pole at b

    # faces, as offsets into one rod's vertex block
    quads = []
    for k in range(nr - 1):
        for s in range(N_SIDE):
            s1 = (s + 1) % N_SIDE
            quads.append((k * N_SIDE + s, (k + 1) * N_SIDE + s,
                          (k + 1) * N_SIDE + s1, k * N_SIDE + s1))
    tris = []
    pa, pb, last = per - 2, per - 1, (nr - 1) * N_SIDE
    for s in range(N_SIDE):
        s1 = (s + 1) % N_SIDE
        tris.append((pa, s1, s))
        tris.append((pb, last + s, last + s1))
    quads, tris = np.array(quads), np.array(tris)
    base = (np.arange(n) * per)[:, None, None]
    q_idx = (quads[None] + base).reshape(-1)
    t_idx = (tris[None] + base).reshape(-1)
    nq, nt = n * len(quads), n * len(tris)

    me = bpy.data.meshes.new(name)
    me.vertices.add(n * per)
    me.vertices.foreach_set("co", verts.reshape(-1))
    me.loops.add(len(q_idx) + len(t_idx))
    me.loops.foreach_set("vertex_index",
                         np.r_[q_idx, t_idx].astype(np.int32))
    me.polygons.add(nq + nt)
    me.polygons.foreach_set("loop_start", np.r_[np.arange(nq) * 4,
                                                nq * 4 + np.arange(nt) * 3]
                            .astype(np.int32))
    me.polygons.foreach_set("loop_total", np.r_[np.full(nq, 4),
                                                np.full(nt, 3)]
                            .astype(np.int32))
    me.update(calc_edges=True)
    me.validate()
    me.polygons.foreach_set("use_smooth", np.ones(nq + nt, dtype=bool))

    attr = me.attributes.new("height", "FLOAT", "POINT")
    attr.data.foreach_set("value", np.repeat(height01, per).astype(np.float32))
    return me


# --------------------------------------------------------------------------
# scene
# --------------------------------------------------------------------------

def rod_material(cmin, alpha):
    m = bpy.data.materials.new("rod")
    m.use_nodes = True
    nt = m.node_tree
    bsdf = nt.nodes["Principled BSDF"]
    att = nt.nodes.new("ShaderNodeAttribute")
    att.attribute_name = "height"
    # height [0, 1] -> magma [1, cmin], reversed: the basal layer on the agar
    # is bright and the top of the film dark
    mr = nt.nodes.new("ShaderNodeMapRange")
    mr.inputs["To Min"].default_value = 1.0
    mr.inputs["To Max"].default_value = cmin
    ramp = nt.nodes.new("ShaderNodeValToRGB")
    set_ramp(ramp, MAGMA)
    nt.links.new(att.outputs["Fac"], mr.inputs["Value"])
    nt.links.new(mr.outputs["Result"], ramp.inputs["Fac"])
    nt.links.new(ramp.outputs["Color"], bsdf.inputs["Base Color"])
    bsdf.inputs["Roughness"].default_value = 0.35
    # a little subsurface and a clear coat: cells are wet and translucent
    bsdf.inputs["Subsurface Weight"].default_value = 0.15
    bsdf.inputs["Subsurface Radius"].default_value = (0.3, 0.3, 0.3)
    bsdf.inputs["Coat Weight"].default_value = 0.3
    # partly see-through, so the agar - and the nutrient field in it - shows
    # under the colony instead of being hidden by it
    bsdf.inputs["Alpha"].default_value = alpha
    return m


def box_material():
    m = bpy.data.materials.new("box")
    m.use_nodes = True
    bsdf = m.node_tree.nodes["Principled BSDF"]
    bsdf.inputs["Base Color"].default_value = (0.8, 0.82, 0.85, 1)
    bsdf.inputs["Emission Color"].default_value = (0.8, 0.82, 0.85, 1)
    bsdf.inputs["Emission Strength"].default_value = 0.6
    bsdf.inputs["Roughness"].default_value = 0.5
    return m


def agar_material(img, half, n0):
    m = bpy.data.materials.new("agar")
    m.use_nodes = True
    nt = m.node_tree
    bsdf = nt.nodes["Principled BSDF"]
    tc = nt.nodes.new("ShaderNodeTexCoord")
    mp = nt.nodes.new("ShaderNodeMapping")
    # object coordinates in um -> image uv over the reservoir box
    mp.inputs["Scale"].default_value = (1 / (2 * half), 1 / (2 * half), 1)
    mp.inputs["Location"].default_value = (0.5, 0.5, 0)
    tex = nt.nodes.new("ShaderNodeTexImage")
    tex.image = img
    tex.interpolation = "Cubic"
    tex.extension = "EXTEND"       # outside the box the agar is untouched (S=N0)
    tex.image.colorspace_settings.name = "Non-Color"
    div = nt.nodes.new("ShaderNodeMath")
    div.operation = "DIVIDE"
    div.inputs[1].default_value = n0
    ramp = nt.nodes.new("ShaderNodeValToRGB")
    set_ramp(ramp, YLGN)
    nt.links.new(tc.outputs["Object"], mp.inputs["Vector"])
    nt.links.new(mp.outputs["Vector"], tex.inputs["Vector"])
    nt.links.new(tex.outputs["Color"], div.inputs[0])
    nt.links.new(div.outputs["Value"], ramp.inputs["Fac"])
    nt.links.new(ramp.outputs["Color"], bsdf.inputs["Base Color"])
    bsdf.inputs["Roughness"].default_value = 0.45   # moist gel surface
    bsdf.inputs["Specular IOR Level"].default_value = 0.25
    return m


def nutrient_image(S, name="nutrient"):
    ny, nx = S.shape
    img = bpy.data.images.get(name) or bpy.data.images.new(
        name, nx, ny, alpha=False, float_buffer=True)
    if tuple(img.size) != (nx, ny):
        img.scale(nx, ny)
    px = np.ones((ny, nx, 4), dtype=np.float32)
    # rows of S are z (origin lower); Blender images also start at the bottom
    px[..., 0] = px[..., 1] = px[..., 2] = S
    img.pixels.foreach_set(px.reshape(-1))
    img.update()
    return img


def build_scene(args, meta, extent):
    bpy.ops.wm.read_factory_settings(use_empty=True)
    sc = bpy.context.scene
    sc.unit_settings.system = "NONE"

    # render settings: Cycles on the Apple GPU, denoised
    sc.render.engine = "CYCLES"
    prefs = bpy.context.preferences.addons["cycles"].preferences
    try:
        prefs.compute_device_type = "METAL"
        prefs.get_devices()
        for dev in prefs.devices:
            dev.use = True
        sc.cycles.device = "GPU"
    except Exception:
        sc.cycles.device = "CPU"
    sc.cycles.samples = args.samples
    sc.cycles.use_denoising = True
    # light passes through many stacked translucent rods; the default of 8
    # transparent bounces would turn the lower layers black
    sc.cycles.transparent_max_bounces = 64
    w, h = (int(x) for x in args.res.split("x"))
    sc.render.resolution_x, sc.render.resolution_y = w, h
    sc.render.resolution_percentage = 100
    sc.render.image_settings.file_format = "PNG"
    sc.view_settings.view_transform = "AgX"
    sc.view_settings.look = "AgX - Medium High Contrast"

    # world: dim, slightly cool
    world = bpy.data.worlds.new("world")
    sc.world = world
    world.use_nodes = True
    bg = world.node_tree.nodes["Background"]
    bg.inputs["Color"].default_value = (0.02, 0.022, 0.028, 1)
    bg.inputs["Strength"].default_value = 1.0

    # agar slab under exactly the simulation box
    bpy.ops.mesh.primitive_cube_add(size=1)
    agar = bpy.context.object
    agar.name = "agar"
    span = meta["box"]
    agar.scale = (span, span, AGAR_DEPTH)
    agar.location = (0, 0, -AGAR_DEPTH / 2)
    bpy.ops.object.transform_apply(scale=True, location=False)
    # Object texture coordinates are in the object's own frame; with the
    # scale applied they are in um, offset by the slab's location in z only
    img = nutrient_image(np.full((2, 2), meta["n0"], dtype=np.float32))
    agar.data.materials.append(agar_material(img, meta["box"] / 2,
                                             meta["n0"]))

    # the simulation box as a wireframe standing on the agar
    bpy.ops.mesh.primitive_cube_add(size=1)
    box = bpy.context.object
    box.name = "box"
    box.scale = (span, span, meta["box_y"])
    box.location = (0, 0, meta["box_y"] / 2)
    bpy.ops.object.transform_apply(scale=True, location=False)
    wf = box.modifiers.new("wire", "WIREFRAME")
    wf.thickness = 0.6
    wf.use_replace = True
    box.data.materials.append(box_material())

    # lights: a large soft key from one side, a cooler fill, a rim
    def area(name, loc, energy, size, color):
        bpy.ops.object.light_add(type="AREA", location=loc)
        L = bpy.context.object
        L.name = name
        L.data.energy = energy
        L.data.size = size
        L.data.color = color
        c = L.constraints.new("TRACK_TO")
        c.target = target
        return L

    bpy.ops.object.empty_add(location=(0, 0, 0))
    target = bpy.context.object
    target.name = "target"
    s = span / 2
    area("key", (-2.2 * s, -1.6 * s, 2.6 * s), 6.0e5 * (s / 90) ** 2, 1.5 * s,
         (1.0, 0.96, 0.9))
    area("fill", (2.4 * s, -1.0 * s, 1.4 * s), 2.0e5 * (s / 90) ** 2, 2.0 * s,
         (0.85, 0.9, 1.0))
    # rim set high so its reflection in the agar falls above the frame
    area("rim", (0.5 * s, 2.0 * s, 3.0 * s), 2.5e5 * (s / 90) ** 2, 1.0 * s,
         (1.0, 1.0, 1.0))

    # camera: inclined, looking at the box from a corner
    cam_data = bpy.data.cameras.new("cam")
    cam_data.lens = 50
    cam_data.clip_start, cam_data.clip_end = 0.1, 50 * span
    cam = bpy.data.objects.new("cam", cam_data)
    sc.collection.objects.link(cam)
    sc.camera = cam
    elev = math.radians(args.elev)
    azim = math.radians(args.azim)
    # aim at the box centre; back off until the box's bounding sphere fits
    # the (narrower) vertical field of view
    target.location = (0, 0, meta["box_y"] / 2 - AGAR_DEPTH / 2)
    tan_h = cam_data.sensor_width / (2 * cam_data.lens)
    tan_v = tan_h * h / w
    radius = math.sqrt(2 * (span / 2) ** 2
                       + ((meta["box_y"] + AGAR_DEPTH) / 2) ** 2)
    # the sphere is loose for a flat box seen at an angle, so come in closer
    dist = 0.78 * radius / math.sin(math.atan(tan_v)) / args.zoom
    horiz = dist * math.cos(elev)
    cam.location = (horiz * math.sin(azim) * -1 + target.location[0],
                    -horiz * math.cos(azim) + target.location[1],
                    dist * math.sin(elev) + target.location[2])
    c = cam.constraints.new("TRACK_TO")
    c.target = target

    # time stamp: a text object fixed to the camera, top-left of the frame.
    # Emissive and casting no shadow, so the scene lighting does not touch it.
    bpy.ops.object.text_add()
    stamp = bpy.context.object
    stamp.name = "stamp"
    stamp.parent = cam
    D = 10.0                                  # distance in front of the lens
    stamp.location = (-0.93 * D * tan_h, 0.80 * D * tan_v, -D)
    stamp.data.size = 0.085 * D * tan_v
    stamp.data.body = ""
    stamp.visible_shadow = False
    tm = bpy.data.materials.new("stamp")
    tm.use_nodes = True
    tb = tm.node_tree.nodes["Principled BSDF"]
    tb.inputs["Base Color"].default_value = (0, 0, 0, 1)
    tb.inputs["Emission Color"].default_value = (1, 1, 1, 1)
    tb.inputs["Emission Strength"].default_value = 1.0
    stamp.data.materials.append(tm)
    return sc, agar, img, stamp


def place_rods(frame, meta, hmax, cmin, alpha, old=None):
    t, p0, p1 = frame
    a = to_blender(p0, meta["y_floor"])
    b = to_blender(p1, meta["y_floor"])
    height = 0.5 * (a[:, 2] + b[:, 2])
    me = capsule_mesh(a, b, meta["r_rod"], np.clip(height / hmax, 0, 1))
    if old is None:
        obj = bpy.data.objects.new("rods", me)
        bpy.context.scene.collection.objects.link(obj)
        obj.data.materials.append(rod_material(cmin, alpha))
        return obj
    mat = old.data.materials[0]
    prev = old.data
    old.data = me
    me.materials.append(mat)
    bpy.data.meshes.remove(prev)
    return old


def main():
    args = parse_args()
    frames, nut, meta = load(args.data)
    if args.frames:
        lo, hi = (int(x) if x else None for x in args.frames.split(":"))
        idx = list(range(len(frames)))[lo:hi]
    else:
        idx = list(range(len(frames)))

    # fixed over the whole movie: framing on the final colony, colour scale on
    # the tallest rod ever, so neither jumps from frame to frame
    last = frames[-1]
    ends = np.r_[last[1], last[2]]
    extent = max(float(np.abs(ends[:, [0, 2]]).max()), 10.0)
    hmax = args.hmax or max(max(float((0.5 * (p0[:, 1] + p1[:, 1])).max())
                                for _, p0, p1 in frames) - meta["y_floor"],
                            1e-6)

    sc, agar, img, stamp = build_scene(args, meta, extent)
    out = pathlib.Path(args.out)
    single = len(frames) == 1
    if not single:
        out.mkdir(parents=True, exist_ok=True)

    rods = None
    for k, i in enumerate(idx):
        rods = place_rods(frames[i], meta, hmax, args.cmin, args.alpha,
                          rods)
        nutrient_image(np.asarray(nut[i], dtype=np.float32))
        stamp.data.body = f"t = {frames[i][0] / 3600:5.2f} h"
        path = out if single else out / f"frame_{i:04d}.png"
        sc.render.filepath = str(path)
        bpy.ops.render.render(write_still=True)
        print(f"  [{k + 1}/{len(idx)}] t = {frames[i][0] / 3600:5.2f} h, "
              f"{len(frames[i][1])} rods -> {path}", flush=True)


if __name__ == "__main__":
    main()
