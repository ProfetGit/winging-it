#!/usr/bin/env python3
"""The mountain the user flies from: scene `mountain` makes the world, this keeps its save for the play client.

    python3 dev/testworld/build.py            run the scene, then keep the save
    python3 dev/testworld/build.py --keep     keep the save of the last run
    python3 dev/testworld/build.py --skip N   another seed (the Nth windy one)
"""
import hashlib, json, shutil, subprocess, sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
TOOLS = ROOT.parents[1] / "tools/ModTest"
RUN = TOOLS / ".work/WingingIt/26.3-fabric-mountain"
WORLD = ROOT / "dev/testworld/.work/world"

if "--keep" not in sys.argv:
    skip = sys.argv[sys.argv.index("--skip") + 1] if "--skip" in sys.argv else "0"
    subprocess.run([sys.executable, str(TOOLS / "mt.py"), "WingingIt", "run", "26.3", "fabric", "--var", "scene=mountain",
                    "--var", f"skip={skip}", "--no-retry"], check=True)
results = json.loads((RUN / "out/results.json").read_text())["results"]
bad = [r["name"] for r in results if not r["pass"]]
if bad:
    sys.exit(f"the scene failed: {bad}")
save = RUN / "game/saves/mountain"
shutil.rmtree(WORLD, ignore_errors=True)
shutil.copytree(save, WORLD, ignore=shutil.ignore_patterns("session.lock", "players"))
build = hashlib.sha1((WORLD / "level.dat").read_bytes()).hexdigest()[:10]
(WORLD / "play_build").write_text(build)
print(f"world {build}: {WORLD}")
