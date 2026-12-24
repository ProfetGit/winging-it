#!/bin/zsh
# Rebuild the scene from the approved glider in a fresh Blockbench tab and save it as dev/icon/banner_scene.bbmodel.
set -e
D=${0:a:h}; W=$D:h:h:h:h; BB=(python3 "$W/tools/Assets/bb.py")
if [[ -f $D/.tab ]]; then $BB close --tab $(<$D/.tab) --owner wingingit-art >/dev/null 2>&1 || true; fi
$BB open "$D:h:h/dev/art/glider.bbmodel" --owner wingingit-art | python3 -c 'import json,sys; v=json.load(sys.stdin); v=json.loads(v) if isinstance(v,str) else v; print(v["uuid"])' > $D/.tab
$D/bb.sh "eval(require('fs').readFileSync('$D/banner_scene.js','utf8')); WINGICON.load()"
sleep 1
$D/bb.sh "WINGICON.build()"
$D/bb.sh "WINGICON.animate()"
$D/bb.sh "Project.name='banner_scene'; require('fs').writeFileSync('$D/banner_scene.bbmodel', Codecs.project.compile()); 'saved'"
