"""zfight on the wing with its outer panels bent at the hinges. Run: python3 -I bent.py"""
import json, subprocess, tempfile
from pathlib import Path

model = json.loads((Path(__file__).resolve().parents[1] / "glider.bbmodel").read_text())
for steps in ((3,), (2, 3), (1, 2, 3)):
    for deg in (10, 15, -10, -15):
        d = json.loads(json.dumps(model))
        nodes = list(d.get("groups", []))
        def walk(n):
            for c in n:
                if isinstance(c, dict):
                    nodes.append(c)
                    walk(c.get("children", []))
        walk(d["outliner"])
        for g in nodes:
            for side, s in (("left", -1), ("right", 1)):
                if g.get("name") in [f"{side}{i}" for i in steps]:
                    r = list(g.get("rotation") or [0, 0, 0])
                    r[2] += s * deg
                    g["rotation"] = r
        with tempfile.TemporaryDirectory() as t:
            f = Path(t) / "bent.bbmodel"
            f.write_text(json.dumps(d))
            out = subprocess.run(["python3", "-I", str(Path.home() / "Tools/zfight/zfight.py"), str(f)], capture_output=True, text=True).stdout
            print("panels", steps, "bent", deg, "->", out.splitlines()[0].split(": ", 1)[1] if out else "not checked")
