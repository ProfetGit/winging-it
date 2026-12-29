"""What every preview film starts with: the dark stage, a few real blocks, lamps, loops that close, rendering.
Run a shot: dev/preview/shot.sh <name> <out dir> [still|clip] [w= spp= frames=1,60 step=]"""
import json
import math
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
WORK = HERE.parent / ".work"
KIT = WORK / "kit/tools/film3d"
sys.path[:0] = [str(KIT), str(HERE)]
import bpy  # noqa: E402
import numpy as np  # noqa: E402
from mathutils import Matrix, Quaternion, Vector  # noqa: E402

import film as F  # noqa: E402
import stage as S  # noqa: E402

FPS = 60
A = F.shot_args()
W, H = 592, 448                                                    # the box at three times its size, in whole 16 px squares


def begin(w=W, h=H):
    s = S.reset()
    k = float(A.get("k", 1))
    S.quality(s, round(w * k), round(h * k), int(A.get("spp", 48)), blur=float(A.get("blur", .5)))
    return s


def dark(fill=.34, tint="#b9b4d8"):
    """nothing round the actors: the film is see-through there and pack.py lays the settings box's own dark behind it.
    fill: soft lilac light from everywhere, so no side goes black"""
    s = bpy.context.scene
    s.render.film_transparent = True
    s.render.image_settings.color_mode = "RGBA"
    S.sky(top=tint, horizon=tint, haze="#18191b", density=0, start=999, light=1.0)
    t = s.world.node_tree
    for k in t.nodes:
        if k.type == "BACKGROUND":
            for i in ("Color", "Strength"):
                for l in list(k.inputs[i].links):
                    t.links.remove(l)
            k.inputs["Color"].default_value = S.lin(tint)
            k.inputs["Strength"].default_value = fill


def piece(blocks, eyes, name="piece", at=((0, 0, 0),)):
    """a few real blocks, dressed like the film's land: {(x, y, z): "grass_block[snowy=false]"}, game axes (y up, z towards
    the south). at: where it stands, once or many times"""
    import world as W
    xs, ys, zs = zip(*blocks)
    lo, hi = (min(xs) - 2, min(ys) - 1, min(zs) - 2), (max(xs) + 2, max(ys) + 2, max(zs) + 2)
    grid = np.zeros([b - a + 1 for a, b in zip(lo, hi)], np.int32)
    states = ["air"]
    for (x, y, z), st in blocks.items():
        if st not in states:
            states.append(st)
        grid[x - lo[0], y - lo[1], z - lo[2]] = states.index(st)
    keep, W.load = W.load, lambda *_: (grid, states, np.zeros((grid.shape[0], grid.shape[2]), np.int32), ["cherry_grove"])
    f = WORK / f"preview/{name}.npz"
    f.parent.mkdir(parents=True, exist_ok=True)
    W.build("", (*lo, *hi), f)
    W.load = keep
    have = set(bpy.data.objects)
    S.load_arrays(dict(np.load(f)), eyes=eyes, lamps=False)
    c = bpy.data.collections.new(name)
    for o in set(bpy.data.objects) - have:
        for u in o.users_collection:
            u.objects.unlink(o)
        c.objects.link(o)
    for i, q in enumerate(at):
        e = bpy.data.objects.new(f"world_{name}_{i}", None)
        e.instance_type, e.instance_collection, e.location = "COLLECTION", c, q
        bpy.context.scene.collection.objects.link(e)


def lens(fov, w=W, h=H):
    """sensor-width lens for a vertical field of view"""
    return 36 / 2 / (math.tan(math.radians(fov) / 2) * w / h)


def lamps(n, key=1.1, rim=2.0, side=None, at=.5, low=6):
    """a soft key and a gold edge that only the actors see; the key comes from low down, under the wing"""
    sc = bpy.context.scene
    sc.frame_set(max(1, round(n * at)))
    v = sc.camera.matrix_world.to_quaternion() @ Vector((0, 0, 1))
    cam = math.degrees(math.atan2(v.x, v.y))
    if side is None:
        d, right = Vector(S.SUN["dir"]), Vector((-v.y, v.x, 0))
        side = 1 if d.dot(right) > 0 else -1
    if key:
        S.hero_light(cam - 30 * side, low, key, (1, .87, .70), "key")
    if rim:
        S.hero_light(cam + 145 * side, 34, rim, (1, .78, .52), "rim", 3)


def loop(keys, n):
    """a value over one round, t 0..1, smooth through its keys and over the seam"""
    k = sorted(keys)
    k = [(t - 1, v) for t, v in k] + k + [(t + 1, v) for t, v in k]
    return np.array([F.pchip(k, i / n) for i in range(n)])


def calm(a, sec):
    """soft average over a round"""
    a = np.asarray(a, float)
    n, s = len(a), sec * FPS
    w = np.exp(-.5 * (np.minimum(np.arange(n), n - np.arange(n)) / s) ** 2)
    f = np.fft.fft(w / w.sum())
    return np.real(np.fft.ifft(np.fft.fft(a, axis=0) * (f if a.ndim == 1 else f[:, None]), axis=0))


def ways(P, step):
    """velocity per frame over the seam, blocks a second"""
    return np.diff(np.vstack([P, P[0] + step]), axis=0) * FPS


def track(name, **arrays):
    """numbers the game needs beside the film"""
    f = Path(A["out"]).parent / f"{name}.track.json"
    f.parent.mkdir(parents=True, exist_ok=True)
    f.write_text(json.dumps({k: [round(float(x), 4) for x in v] for k, v in arrays.items()}))


def cyclic(tr, n, T):
    """a sum of waves that fits the loop: tr = [(times per loop, size, shift)]"""
    t = np.arange(n) / n
    return sum(a * np.sin(2 * np.pi * (k * t + s)) for k, a, s in tr)


def render(n):
    F.render(n, A["out"], A["mode"], step=int(A.get("step", 1)), frames=A.get("frames"))
