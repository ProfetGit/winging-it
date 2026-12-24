#!/bin/zsh
# Build and render looks: src/run.sh a b c (Blockbench must be up: tools/Assets/bb.py start)
W="/home/emppu/Projects/Minecraft Datapacks"; D="$W/mods/WingingIt/dev/art/looks"; BB="$W/tools/Assets/bb.py"
A=/home/emppu/.local/share/Steam/steamapps/common/Aseprite/aseprite
mkdir -p "$D/renders"
python3 "$BB" run "$D/src/build.js" --owner wingingit >/dev/null || exit 1
python3 "$BB" run "$D/src/render.js" --owner wingingit >/dev/null || exit 1
for l in "$@"; do
  $A -b --script-param look=$l --script-param out="$D" --script "$D/src/paint.lua"
  python3 "$BB" eval "(function(){var G=window.WINGLOOKS;var t=G.tabs['$l'];if(t){var p=ModelProject.all.find(x=>x.uuid===t.uuid);if(p){p.select();p.saved=true;p.close(true);}delete G.tabs['$l'];}return 'closed'})()" --owner wingingit >/dev/null
  python3 "$BB" eval "window.WINGLOOKS.open('$l')" --owner wingingit >/dev/null || exit 1
  sleep 1
  python3 "$BB" eval "window.WINGLOOKS.build('$l')" --owner wingingit || exit 1
  python3 "$BB" eval "window.WINGLOOKS.render('$l', window.WINGLOOKS.DIR+'renders/', window.WINGLOOKS.views())" --owner wingingit || exit 1
done
python3 -I "$D/src/sheet.py"
