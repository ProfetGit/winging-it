"""The glider and the user's character in the air, for Blender. The numbers are the game's own: GliderMesh (how the cloth
folds, bows and flutters), GliderLayer (how the body hangs), GlidePose (the springs). Rig space: faces -Y, his right -X, Z up."""
import json
import math
from pathlib import Path

import bpy
import numpy as np
from mathutils import Matrix, Quaternion, Vector
from PIL import Image

import rig
import stage as S

MOD = Path(__file__).resolve().parents[2]
RES = MOD / "src/main/resources/assets/wingingit"
PX = rig.PX
SIZE = .9375
CREAM = (0xF2, 0xE2, 0xC0)
AXIS = Matrix(((-1, 0, 0), (0, 0, 1), (0, 1, 0)))                 # the game's wing (nose -z, right +x, up +y) -> rig space
RIGHT, BACK = Vector((-1, 0, 0)), Vector((0, 1, 0))               # the game's +x and +z there
BAR, HANDS = 1.86 * 16, 31.5                                      # px over the feet: where the body swings from, where the bar is
ROLL, START, TUCK = (-52, -128, -132), (0, .2, .42), (62, 45, 50)
TAU = 2 * math.pi


def rot(deg, axis):
    return Matrix.Rotation(math.radians(deg), 4, axis)


def cream():
    f = MOD / "src/main/java/io/github/profetgit/wingingit/item/GliderItem.java"
    import re
    m = re.search(r"CREAM = (0x[0-9A-Fa-f]+)", f.read_text())
    v = int(m.group(1), 16) & 0xFFFFFF
    return v >> 16, v >> 8 & 255, v & 255


def cloth_material(name, img, tint, through=.42):
    m, n = S.new_mat(name)
    t = n("ShaderNodeTexImage", image=img, interpolation="Closest")
    c = n("ShaderNodeMix", {0: 1.0, 6: t.outputs[0], 7: tint}, data_type="RGBA", blend_type="MULTIPLY").outputs[2]
    d = n("ShaderNodeBsdfDiffuse", {"Color": c})
    warm = n("ShaderNodeMix", {0: 1.0, 6: c, 7: (1.5, 1.32, 1.05, 1)}, data_type="RGBA", blend_type="MULTIPLY").outputs[2]
    tr = n("ShaderNodeBsdfTranslucent", {"Color": warm})
    s = n("ShaderNodeMixShader", {0: through, 1: d.outputs[0], 2: tr.outputs[0]})
    return S.finish(m, n, s.outputs[0], t.outputs[1])


def tex(path, name):
    return rig.np_image(np.array(Image.open(path).convert("RGBA")), name)


class Wing:
    """meshes/glider.json with its joints"""

    def __init__(self, tint=None, torn=False):
        d = json.loads((RES / "meshes/glider.json").read_text())
        tint = S.lin("#%02x%02x%02x" % (tint or cream()))
        cloth = cloth_material("wing_cloth", tex(RES / f"textures/entity/glider_cloth{'_torn' if torn else ''}.png", "wing_cloth"), tint)
        frame = rig.shade("wing_frame", tex(RES / "textures/entity/glider_frame.png", "wing_frame"), rough=.6)
        self.root = bpy.data.objects.new("wing_root", None)
        bpy.context.scene.collection.objects.link(self.root)
        self.root.rotation_mode = "QUATERNION"
        self.parts, self.last = {}, None
        for p in d["parts"]:
            piv = AXIS @ Vector(p["pivot"])
            V, U, K = [], [], []
            for q in p["quads"]:
                a = np.array(q["v"], float).reshape(4, 5)[::-1]        # the file goes clockwise
                V.append([tuple(AXIS @ Vector(v[:3]) - piv) for v in a])
                U.append([(v[3], 1 - v[4]) for v in a])
                K.append(1 if q["t"] == "frame" else 0)
            o = S.quads("wing_" + p["name"], np.array(V), np.array(U), np.ones((len(V), 3)), [cloth, frame], np.array(K))
            par = p["parent"]
            o.parent = self.parts[par][0] if par else self.root
            o.location = piv - (AXIS @ Vector(next(x["pivot"] for x in d["parts"] if x["name"] == par)) if par else Vector())
            hem = p["name"].endswith("_flap")
            bone = p["name"][:-5] if hem else p["name"]
            side = -1 if bone.startswith("left") else 1 if bone.startswith("right") else 0
            self.parts[p["name"]] = (o, side, int(bone[-1]) if side else 0, hem)

    def objects(self):
        return [q[0] for q in self.parts.values()]

    def key(self, f, m, s):
        """m: where the bar is; s: what GlidePose.Shown holds, plus wave(speed, shift) -> -1..1"""
        cloth = min(1, max(0, (s["open"] - .36) / .64))
        up = cloth * cloth * (3 - 2 * cloth)
        size = .55 + .45 * up
        m = m @ Matrix.Translation((0, 0, -.10 * (1 - up) * SIZE)) @ Matrix.Scale(size * SIZE, 4)
        l, q, k = m.decompose()
        if self.last and self.last.dot(q) < 0:
            q = -q
        self.last = q
        r = self.root
        r.location, r.rotation_quaternion, r.scale = l, q, k
        for c in ("location", "rotation_quaternion", "scale"):
            r.keyframe_insert(c, frame=f)
        w = s["wave"]
        for o, side, step, hem in self.parts.values():
            if hem:
                ph = step * .9 + side * 1.7
                calm = w(1.35, -ph) * (3 + 4 * s["fast"] + 18 * s["ripple"])
                quick = w(3.1, -ph * 1.6) * (1.2 + 4 * s["fast"])
                hang = 9 - 9 * s["fast"] - 5 * (s["fill"] - .75) + 8 * s["ripple"] - 20 * s["snap"]
                o.rotation_euler = rot((hang + calm + quick) * cloth, RIGHT).to_euler()
            elif side:
                i = step - 1
                t = min(1, max(0, (cloth - START[i]) / (1 - START[2])))
                t = 1 - (1 - t) ** 2
                far = step / 3
                a = (s["fill"] - .75) * (4 + 7 * far) - s["fast"] * 3 * far + s["snap"] * (5 + 11 * far)
                a += w(1, -i * 1.15 + side * .5) * (.7 + 8.5 * s["ripple"]) * far
                a += s["bank"] * -side * .07 * far
                o.rotation_euler = rot((ROLL[i] * (1 - t) + a * t) * side, BACK).to_euler()
            else:
                continue
            o.keyframe_insert("rotation_euler", frame=f)
        self.show(f, cloth > 0)

    def show(self, f, on):
        if getattr(self, "on", None) == on:
            return
        self.on = on
        for o in self.objects():
            o.hide_render = not on
            o.keyframe_insert("hide_render", frame=f)


class Bundle:
    """the rolled glider, the item model; its own middle at the origin, long side along x, the bar on top"""

    def __init__(self, tint=None):
        d = json.loads((RES / "models/item/glider_bundle.json").read_text())
        tint = S.lin("#%02x%02x%02x" % (tint or cream()))
        mats = [cloth_material("bundle_cloth", tex(RES / "textures/item/glider_bundle_cloth.png", "bundle_cloth"), tint, .1),
                rig.shade("bundle_frame", tex(RES / "textures/item/glider_bundle_frame.png", "bundle_frame"), rough=.6)]
        V, U, K = [], [], []
        for e in d["elements"]:
            (x0, y0, z0), (x1, y1, z1) = e["from"], e["to"]
            C = {"north": ((x1, y1, z0), (x1, y0, z0), (x0, y0, z0), (x0, y1, z0)), "south": ((x0, y1, z1), (x0, y0, z1), (x1, y0, z1), (x1, y1, z1)),
                 "west": ((x0, y1, z0), (x0, y0, z0), (x0, y0, z1), (x0, y1, z1)), "east": ((x1, y1, z1), (x1, y0, z1), (x1, y0, z0), (x1, y1, z0)),
                 "up": ((x0, y1, z0), (x0, y1, z1), (x1, y1, z1), (x1, y1, z0)), "down": ((x0, y0, z1), (x0, y0, z0), (x1, y0, z0), (x1, y0, z1))}
            for n, q in e["faces"].items():
                u0, v0, u1, v1 = q["uv"]
                uv = [(u0, v0), (u0, v1), (u1, v1), (u1, v0)]
                t = q.get("rotation", 0) // 90
                uv = uv[t:] + uv[:t]
                V.append([((z - 8) / 16, (x - 8) / 16, (y - 12) / 16) for x, y, z in C[n]])
                U.append([(u / 16, 1 - v / 16) for u, v in uv])
                K.append(0 if q["texture"] == "#cloth" else 1)
        self.o = S.quads("bundle", np.array(V, float), np.array(U, float), np.ones((len(V), 3)), mats, np.array(K))
        self.o.rotation_mode = "QUATERNION"
        self.last = None

    def key(self, f, m, on=True):
        l, q, k = m.decompose()
        if self.last and self.last.dot(q) < 0:
            q = -q
        self.last = q
        self.o.location, self.o.rotation_quaternion, self.o.scale = l, q, k
        self.o.hide_render = not on
        for c in ("location", "rotation_quaternion", "scale", "hide_render"):
            self.o.keyframe_insert(c, frame=f)


class Spring:
    """client/Spring: speed (radians a second), damping; the same steps as the game, a third of a tick"""

    def __init__(self, w, z, x=0.0):
        self.w, self.z, self.x, self.v = w, z, x, 0.0

    def tick(self, to, dt=1 / 60):
        for _ in range(2):
            h = dt / 2
            self.v += (self.w * self.w * (to - self.x) - 2 * self.z * self.w * self.v) * h
            self.x += self.v * h
        return self.x


def glide(P, open_, fps=60, loop=False, bank=None, heading=None, flare=None, rate=1.0, snap_at=None):
    """what the game would make of this flight. P (n, 3): the bar's way, metres; open_ (n): how far open.
    -> a list of Shown dicts with heading (radians, rig yaw). loop: how far on the next round starts, for one that runs into itself"""
    P = np.asarray(P, float)
    n = len(P)
    loop = None if loop is False or loop is None else np.asarray(loop, float)
    d = np.diff(np.vstack([P, 2 * P[-1] - P[-2] if loop is None else P[0] + loop]), axis=0)
    loop = loop is not None
    v = d * fps
    flat = np.hypot(v[:, 0], v[:, 1])
    speed = np.linalg.norm(v, axis=1)
    head = np.unwrap(np.arctan2(v[:, 0], -v[:, 1])) if heading is None else np.asarray(heading, float)
    nose = np.degrees(np.arctan2(v[:, 2], np.maximum(flat, 3)))
    turn = np.degrees(np.gradient(head)) * fps                                # degrees a second, + to his left
    if bank is None:
        bank = np.clip(-turn / 75 * 34, -42, 42)
    sp = dict(bank=Spring(8, .75), nose=Spring(7, .8), trail=Spring(6.2, .34, 12), lean=Spring(7, .42), fill=Spring(10, .55, .75), snap=Spring(17, .22),
              ripple=Spring(8, 1), flare=Spring(8, .7), fast=Spring(6, 1), legs=Spring(5.2, .3, 12), tilt=Spring(8, .9), rise=Spring(2.5, 1))
    out = []
    warm = 3 if loop else 1
    phase = 0.0
    T = n / fps
    for lap in range(warm):
        for i in range(n):
            j = i - 1
            if not loop and i == 0:
                j = 0
            gain = np.clip((speed[i] - speed[j]) * fps, -40, 40)
            bent = math.radians(math.hypot(nose[i] - nose[j], math.degrees(head[i] - head[j]) if abs(head[i] - head[j]) < 3 else 0)) * fps
            quick, slow = np.clip((speed[i] - 9) / 19, 0, 1), np.clip((7.5 - speed[i]) / 3, 0, 1)
            o, o0 = open_[i], open_[j]
            if o <= 0:
                for k, q in sp.items():
                    q.x, q.v = {"trail": 4, "legs": 4, "fill": .2}.get(k, 0), 0
            if o >= 1 > o0:
                sp["snap"].v += 17
                sp["trail"].v -= 175 + 6 * min(12, flat[i])
            load = np.clip(speed[i] * bent / 20, 0, 3)
            fl = flare[i] if flare is not None else 0
            sp["fast"].tick(quick)
            sp["flare"].tick(fl)
            sp["trail"].tick(12 + 30 * quick - 5 * slow + gain * 1.1 - 34 * sp["flare"].x)
            sp["legs"].tick(sp["trail"].x)
            sp["bank"].tick(bank[i])
            sp["nose"].tick(np.clip(nose[i], -60, 35))
            sp["lean"].tick((bank[i] - sp["bank"].x) * .55)
            sp["tilt"].tick(bank[i] * .24)
            sp["rise"].tick(.004 * abs(bank[i]))
            sp["fill"].tick(np.clip(.75 + .35 * quick - .5 * slow + load * .4, .1, 2.1))
            sp["snap"].tick(0)
            sp["ripple"].tick(np.clip(.08 + slow * .8 - quick * .06, 0, 1))
            w = (5 + speed[i] * .42 + 5 * sp["ripple"].x) * rate
            phase += w / fps
            if lap < warm - 1:
                continue
            s = {k: float(q.x) for k, q in sp.items()}
            s["legs"] = s["legs"] - s["trail"]
            s.update(open=float(o), heading=float(head[i]), speed=float(speed[i]), spin=0.0)
            if loop:                                                          # every flutter fits the loop a whole number of times
                mean = (5 + float(speed.mean()) * .42 + .4) * rate
                s["wave"] = lambda m, sh, t=i / fps: math.sin(TAU * max(1, round(m * mean * T / TAU)) * t / T + sh)
            else:
                s["wave"] = lambda m, sh, p=phase: math.sin(m * p + sh)
            out.append(s)
    return out


def smooth(t):
    t = min(1, max(0, t))
    return t * t * (3 - 2 * t)


def arms(open_):
    return smooth(open_ / .42)


def hang(s):
    """the body's root, relative to the point the bar is at when he hangs straight: GliderLayer.tilt"""
    cloth = smooth((s["open"] - .36) / .64)
    pitch = s["nose"] * .8 - s["trail"]
    m = Matrix.Rotation(s["heading"], 4, "Z") @ rot((s["lean"] - s["bank"] - s["spin"]) * cloth, BACK) @ rot(pitch * cloth, RIGHT)
    return m, pitch * cloth, cloth


def wing_matrix(at, s):
    return Matrix.Translation(at) @ Matrix.Rotation(s["heading"], 4, "Z") @ rot(-s["bank"] - s["spin"], BACK) @ rot(s["nose"] * .8, RIGHT)


def pose(s, look=(0, 0), face=None):
    """GliderLayer.pose for the stiff puppet. look: down, to his left, degrees, against the way ahead"""
    _, pitch, a = hang(s)
    slow = 1 - s["fast"]
    one, two = s["wave"](.37, 0), s["wave"](.29, 1.3)
    k = 180 / math.pi
    lag, reach = max(-40, min(40, s["legs"])) * .8, s["flare"]
    body = s["lean"] * .012 * k
    p = dict(arm_r=177.6, arm_l=177.6, armroll_r=-3.4, armroll_l=3.4,
             thigh_r=-(.10 * k + lag + .10 * k * one * slow - .95 * k * reach), thigh_l=-(.17 * k + lag + .10 * k * two * slow - .62 * k * reach),
             thighroll_r=.05 * k + .03 * k * two * slow, thighroll_l=-.05 * k + .03 * k * one * slow,
             head=max(-80, min(66, look[0] + pitch * .9)), headyaw=look[1], headroll=(s["bank"] - s["lean"]) * .45 * a)
    p.update(face or {})
    return p


def mix(hero, a, b, w):
    """a pose between two, planted feet and reaching hands included"""
    if w <= 0 or w >= 1:
        return dict(b if w >= 1 else a)
    out = {k: a.get(k, 0) * (1 - w) + b.get(k, 0) * w for k in set(a) | set(b) if k[0] != "Q"}
    la, lb = hero.local(a), hero.local(b)
    for k in ("leg_r", "leg_l", "arm_r", "arm_l"):
        if "Q" + k in a or "Q" + k in b:
            out["Q" + k] = la[k].to_quaternion().slerp(lb[k].to_quaternion(), w).to_matrix().to_4x4()
    return out


class Flyer:
    def __init__(self, tint=None, torn=False):
        self.hero, self.wing, self.bundle = rig.Hero(), Wing(tint, torn), Bundle(tint)

    def fly(self, f, at, s, look=(0, 0), face=None, start=None, upright=0.0):
        """hangs under the wing; at: the point he swings from (the bar). start: the pose he had before the arms went up,
        or has once they are down. upright: 1 = his feet carry him"""
        m, _, _ = hang(s)
        root = Matrix.Translation(at) @ m @ Matrix.Translation((0, 0, -BAR * PX))
        a, free = arms(s["open"]), pose(s, look, face)
        if start is None:
            p = free
        else:
            if upright:
                root = _between(root, Matrix.Translation(Vector(at) - Vector((0, 0, BAR * PX))) @ Matrix.Rotation(s["heading"], 4, "Z"), upright)
            p = mix(self.hero, start, free, a * (1 - upright))
            up = mix(self.hero, start, free, a)
            p = {k: v for k, v in p.items() if "arm" not in k} | {k: v for k, v in up.items() if "arm" in k}
        p.update(face or {})
        self.hero.key(f, p, root)
        bar = root @ Vector((0, 0, HANDS * PX))
        self.wing.key(f, wing_matrix(bar, s), s)
        top = wing_matrix(bar, s) @ Matrix.Scale(.85, 4)                    # the arms carry the bundle up, there it unrolls
        self.bundle.key(f, _between(self.held(p, root), top, a), smooth((s["open"] - .36) / .64) < .1)
        return root, bar

    def walk(self, f, p, root):
        """on his feet, the rolled glider in his right hand"""
        self.hero.key(f, p, root)
        self.wing.show(f, False)
        self.bundle.key(f, self.held(p, root))

    def held(self, p, root):
        return self.hero.fk(p, root)["arm_r"] @ Matrix.Translation(Vector((-2, -3, -10.5)) * PX) @ rot(-68, RIGHT) @ Matrix.Rotation(math.radians(90), 4, "Z") @ Matrix.Scale(.62, 4)


def _between(a, b, w):
    (la, ra, sa), (lb, rb, sb) = a.decompose(), b.decompose()
    return Matrix.LocRotScale(la.lerp(lb, w), ra.slerp(rb if ra.dot(rb) >= 0 else -rb, w), sa.lerp(sb, w))
