"""The stand-in glider: media/Glider/glider_a.bbmodel (November 2026) with its coplanar faces pulled apart by tiny
inflates, saved as dev/art/glider.bbmodel, and exported as a list of quads for the game (client/GliderMesh reads it).
Origin = grip bar, nose = -z, 16 units per block. Run: python3 dev/art/glider.py, then zfight.py on glider.bbmodel."""
import json, math, shutil
from itertools import combinations
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SRC = ROOT.parents[1] / "media/Glider"
RES = ROOT / "src/main/resources/assets/wingingit"


def matmul(a, b):
    return [[sum(a[i][k] * b[k][j] for k in range(4)) for j in range(4)] for i in range(4)]


def about(origin, rot):
    x, y, z = (math.radians(v) for v in rot)
    cx, sx, cy, sy, cz, sz = math.cos(x), math.sin(x), math.cos(y), math.sin(y), math.cos(z), math.sin(z)
    rx = [[1, 0, 0, 0], [0, cx, -sx, 0], [0, sx, cx, 0], [0, 0, 0, 1]]
    ry = [[cy, 0, sy, 0], [0, 1, 0, 0], [-sy, 0, cy, 0], [0, 0, 0, 1]]
    rz = [[cz, -sz, 0, 0], [sz, cz, 0, 0], [0, 0, 1, 0], [0, 0, 0, 1]]
    t = lambda o, s: [[1, 0, 0, s * o[0]], [0, 1, 0, s * o[1]], [0, 0, 1, s * o[2]], [0, 0, 0, 1]]
    return matmul(matmul(t(origin, 1), matmul(rz, matmul(ry, rx))), t(origin, -1))


def apply(m, p):
    return [sum(m[i][k] * (list(p) + [1])[k] for k in range(4)) for i in range(3)]


def corners(f, t):
    (x0, y0, z0), (x1, y1, z1) = f, t
    return {"north": [(x1, y1, z0), (x0, y1, z0), (x0, y0, z0), (x1, y0, z0)],
            "south": [(x0, y1, z1), (x1, y1, z1), (x1, y0, z1), (x0, y0, z1)],
            "east": [(x1, y1, z1), (x1, y1, z0), (x1, y0, z0), (x1, y0, z1)],
            "west": [(x0, y1, z0), (x0, y1, z1), (x0, y0, z1), (x0, y0, z0)],
            "up": [(x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1)],
            "down": [(x0, y0, z1), (x1, y0, z1), (x1, y0, z0), (x0, y0, z0)]}


def main():
    d = json.loads((SRC / "glider_a.bbmodel").read_text())
    groups = {g["uuid"]: g for g in d.get("groups", [])}
    elements = {e["uuid"]: e for e in d["elements"]}
    placed = []

    def walk(nodes, m, path):
        for n in nodes:
            if isinstance(n, dict):
                g = groups.get(n["uuid"], n)
                walk(n["children"], matmul(m, about(g.get("origin", [0, 0, 0]), g.get("rotation") or [0, 0, 0])), path + [g["name"]])
            else:
                e = elements[n]
                placed.append((e, matmul(m, about(e.get("origin", [0, 0, 0]), e.get("rotation") or [0, 0, 0])), path))

    one = [[float(i == j) for j in range(4)] for i in range(4)]
    walk(d["outliner"], one, [])

    # neighbours (boxes that touch) get different inflates, so no two of their faces share a plane
    def box(e, m):
        pts = [apply(m, p) for p in sum(corners(e["from"], e["to"]).values(), [])]
        return [min(p[i] for p in pts) for i in range(3)], [max(p[i] for p in pts) for i in range(3)]
    boxes = [box(e, m) for e, m, _ in placed]
    near = {i: set() for i in range(len(placed))}
    for i, j in combinations(range(len(placed)), 2):
        (a0, a1), (b0, b1) = boxes[i], boxes[j]
        if all(a0[k] <= b1[k] + 0.2 and b0[k] <= a1[k] + 0.2 for k in range(3)):
            near[i].add(j)
            near[j].add(i)
    level = {}
    for i in sorted(near, key=lambda i: -len(near[i])):
        level[i] = next(k for k in range(99) if all(level.get(j) != k for j in near[i]))
        placed[i][0]["inflate"] = round(level[i] * 0.012, 3)

    quads = []
    w, h = d["resolution"]["width"], d["resolution"]["height"]
    for e, m, path in placed:
        g = e["inflate"]
        f, t = [v - g for v in e["from"]], [v + g for v in e["to"]]
        side = -1 if any(p.startswith("wing_l") for p in path) else 1 if any(p.startswith("wing_r") for p in path) else 0
        for name, pts in corners(f, t).items():
            face = e["faces"].get(name)
            if not face or face.get("texture") is None:
                continue
            u0, v0, u1, v1 = face["uv"]
            uv = [(u0, v0), (u1, v0), (u1, v1), (u0, v1)]
            turn = (face.get("rotation") or 0) // 90
            q = [side]
            for i, p in enumerate(pts):
                x, y, z = apply(m, p)
                u, v = uv[(i - turn) % 4]
                q += [round(x / 16, 5), round(y / 16, 5), round(z / 16, 5), round(u / w, 6), round(v / h, 6)]
            quads.append(q)
    (ROOT / "dev/art/glider.bbmodel").write_text(json.dumps(d))
    (RES / "meshes").mkdir(parents=True, exist_ok=True)
    (RES / "meshes/glider.json").write_text("[" + ",\n".join(json.dumps(q, separators=(",", ":")) for q in quads) + "]\n")
    (RES / "textures/entity").mkdir(parents=True, exist_ok=True)
    shutil.copy2(SRC / "dev/tex/glider_a.png", RES / "textures/entity/glider.png")
    print(len(placed), "boxes,", len(quads), "quads, inflate levels", max(level.values()) + 1)


main()
