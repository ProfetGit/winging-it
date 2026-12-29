"""How far each limb turns from picture to picture, in the body's own space: a twitch is a spike.
blender -b --python dev/preview/probe.py -- <shot>"""
import math, runpy, sys
from pathlib import Path
D = Path(__file__).resolve().parent
shot = sys.argv[sys.argv.index("--") + 1]
sys.argv = sys.argv[:sys.argv.index("--") + 1] + ["/tmp/probe", "still"]
sys.path[:0] = [str(D), str(D / "../.work/kit/tools/film3d")]
import film as F, rig
rows = {}
key = rig.Hero.key
def spy(self, f, p, root, *a, **k):
    m = self.fk(p, root)
    rows[f] = {n: (root.inverted() @ m[n]).to_quaternion() for n in ("arm_r", "arm_l", "leg_r", "leg_l", "head") if n in m}
    return key(self, f, p, root, *a, **k)
rig.Hero.key = spy
F.render = lambda *a, **k: None
runpy.run_path(str(D / f"shots/{shot}.py"))
fs = sorted(rows)
def turn(a, b):
    d = math.degrees(a.rotation_difference(b).angle)
    return min(d, 360 - d)
print("PROBE frame", *rows[fs[0]])
last = None
for a, b in zip(fs, fs[1:] + fs[:1]):
    v = [turn(rows[a][n], rows[b][n]) for n in rows[a]]
    odd = last and any(abs(x - y) > 2.5 for x, y in zip(v, last))
    print("PROBE", b, *(f"{x:5.1f}" for x in v), "<<" if odd else "")
    last = v
