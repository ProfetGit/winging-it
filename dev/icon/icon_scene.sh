#!/bin/zsh
# Rebuild the icon scene from the approved glider in a fresh Blockbench tab and save it as dev/icon/wingingit_icon.bbmodel.
set -e
D=${0:a:h}; W=$D:h:h:h:h; BB=(python3 "$W/tools/Assets/bb.py")
if [[ -f $D/.tab ]]; then $BB close --tab $(<$D/.tab) --owner wingingit-art >/dev/null 2>&1 || true; fi
$BB open "$D:h:h/dev/art/glider.bbmodel" --owner wingingit-art | python3 -c 'import json,sys; v=json.load(sys.stdin); v=json.loads(v) if isinstance(v,str) else v; print(v["uuid"])' > $D/.tab
$D/bb.sh "eval(require('fs').readFileSync('$D/icon_scene.js','utf8')); WIICON.load()"
sleep 1
$D/bb.sh "WIICON.build()"
$D/bb.sh "WIICON.animate()"
$D/bb.sh "Project.name='wingingit_icon'; require('fs').writeFileSync('$D/wingingit_icon.bbmodel', Codecs.project.compile()); 'saved'"
