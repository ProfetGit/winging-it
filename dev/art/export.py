"""Turns the Blockbench glider into what the game reads (client/GliderMesh): meshes/glider.json, the two textures.
Run: python3 -I dev/art/export.py [model.bbmodel], after zfight.py says clean on the model.
Origin = grip bar, nose = -z, 16 units per block. Groups hinge at their pivots: bar, keel, left1>left2>left3,
right1>right2>right3 and the loose hems <panel>_flap. The texture named cloth* takes the dye, frame* keeps its colours."""
import base64, json, math, sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
RES = ROOT / "src/main/resources/assets/wingingit"
# the cloth's tops and undersides reach this far over the boxes beside them (pixels), and a side hidden behind the next
# box is marked "seam" so the game gives it the cloth's own light: else both show as dark dotted lines
LAP = 0.04
SIDES = {"west": (0, 0), "east": (0, 1), "north": (2, 0), "south": (2, 1)}
PANEL = {"bar", "keel"} | {f"{s}{i}" for s in ("left", "right") for i in (1, 2, 3)}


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
    src = Path(sys.argv[1]) if len(sys.argv) > 1 else ROOT / "dev/art/glider.bbmodel"
    d = json.loads(src.read_text())
    groups = {g["uuid"]: g for g in d.get("groups", [])}
    elements = {e["uuid"]: e for e in d["elements"]}
    size = {i: (t.get("uv_width") or d["resolution"]["width"], t.get("uv_height") or d["resolution"]["height"]) for i, t in enumerate(d["textures"])}
    parts = {}

    def part(name, parent, pivot):
        return parts.setdefault(name, {"name": name, "parent": parent, "pivot": [round(v / 16, 5) for v in pivot], "quads": []})

    cloths = [(e, [v - (e.get("inflate") or 0) for v in e["from"]], [v + (e.get("inflate") or 0) for v in e["to"]]) for e in elements.values()
              if any(f.get("texture") is not None and d["textures"][f["texture"]]["name"].startswith("cloth") for f in e["faces"].values())]

    def beside(e, lo, hi, name):
        """The share of this side that another cloth box of the same height stands against."""
        axis, end = SIDES[name]
        other, at, n = 2 - axis, (lo, hi)[end][axis], 0
        for i in range(12):
            v = lo[other] + (hi[other] - lo[other]) * (i + 0.5) / 12
            n += any(o is not e and abs((h if end == 0 else l)[axis] - at) < 0.35 and l[other] < v < h[other] and abs(l[1] - lo[1]) < 0.4 and abs(h[1] - hi[1]) < 0.4
                     for o, l, h in cloths)
        return n / 12

    def add(e, m, into):
        g = e.get("inflate", 0) or 0
        m = matmul(m, about(e.get("origin", [0, 0, 0]), e.get("rotation") or [0, 0, 0]))
        lo, hi = [v - g for v in e["from"]], [v + g for v in e["to"]]
        near = {name: beside(e, lo, hi, name) for name in SIDES}
        lap = {name: LAP if near[name] > 0.45 else 0 for name in SIDES}
        flat = corners([lo[0] - lap["west"], lo[1], lo[2] - lap["north"]], [hi[0] + lap["east"], hi[1], hi[2] + lap["south"]])
        plain = corners(lo, hi)
        for name in plain:
            face = e["faces"].get(name)
            if not face or face.get("texture") is None:
                continue
            cloth = d["textures"][face["texture"]]["name"].startswith("cloth")
            pts = (flat if cloth and name in ("up", "down") else plain)[name]
            seam = cloth and near.get(name, 0) > 0.95
            u0, v0, u1, v1 = face["uv"]
            if u0 == u1 or v0 == v1:
                continue
            uv = [(u0, v0), (u1, v0), (u1, v1), (u0, v1)]
            turn = (face.get("rotation") or 0) // 90
            w, h = size[face["texture"]]
            at = [apply(m, p) for p in pts]
            # a flat box has faces without any area
            if math.dist(at[0], at[1]) < 1e-4 or math.dist(at[1], at[2]) < 1e-4:
                continue
            q = []
            for i, (x, y, z) in enumerate(at):
                u, v = uv[(i - turn) % 4]
                q += [round(x / 16, 5), round(y / 16, 5), round(z / 16, 5), round(u / w, 6), round(v / h, 6)]
            into["quads"].append({"t": "seam" if seam else "cloth" if cloth else "frame", "v": q})

    def walk(nodes, m, owner):
        for n in nodes:
            if isinstance(n, str):
                if elements[n].get("export", True):
                    add(elements[n], m, owner)
                continue
            g = {**n, **groups.get(n["uuid"], {})}
            name, mine = g["name"], matmul(m, about(g.get("origin", [0, 0, 0]), g.get("rotation") or [0, 0, 0]))
            real = name in PANEL or (name.endswith("_flap") and name[:-5] in PANEL)
            to = part(name, owner["name"] if owner and owner["name"] != "bar" else None, apply(m, g.get("origin", [0, 0, 0]))) if real else owner
            walk(n["children"], mine, to if to else part("bar", None, [0, 0, 0]))

    one = [[float(i == j) for j in range(4)] for i in range(4)]
    walk(d["outliner"], one, None)
    missing = PANEL - parts.keys()
    if missing:
        sys.exit(f"groups missing: {sorted(missing)}")
    order = sorted(parts.values(), key=lambda p: depth(p, parts))
    lines = []
    for p in order:
        head = json.dumps({k: p[k] for k in ("name", "parent", "pivot")}, separators=(",", ":"))[:-1]
        lines.append(head + ',"quads":[\n' + ",\n".join(json.dumps(q, separators=(",", ":")) for q in p["quads"]) + "]}")
    (RES / "meshes").mkdir(parents=True, exist_ok=True)
    (RES / "meshes/glider.json").write_text('{"parts":[\n' + ",\n".join(lines) + "\n]}\n")
    out = RES / "textures/entity"
    out.mkdir(parents=True, exist_ok=True)
    for t in d["textures"]:
        kind = "cloth" if t["name"].startswith("cloth") else "frame"
        (out / f"glider_{kind}.png").write_bytes(base64.b64decode(t["source"].split(",", 1)[1]))
    xs = [v for p in order for q in p["quads"] for v in q["v"][0::5]]
    print(src.name, len(elements), "boxes", sum(len(p["quads"]) for p in order), "quads, span", round((max(xs) - min(xs)) * 16, 1), "px,", " ".join(p["name"] for p in order))


def depth(p, parts):
    n = 0
    while p["parent"]:
        p, n = parts[p["parent"]], n + 1
    return n


main()
