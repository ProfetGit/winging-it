#!/bin/zsh
# Paint, build and export the glider and its item: dev/art/src/run.sh (Blockbench up: tools/Assets/bb.py start)
W="/home/emppu/Projects/Minecraft Datapacks"; M="$W/mods/WingingIt"; D="$M/dev/art"; BB="$W/tools/Assets/bb.py"
A=/home/emppu/.local/share/Steam/steamapps/common/Aseprite/aseprite
$A -b --script-param art="$D" --script-param res="$M/src/main/resources/assets/wingingit" --script "$D/src/paint.lua" || exit 1
run() { python3 "$BB" "$@" --owner wingingit || exit 1 }
run run "$D/src/build.js" >/dev/null
run eval "(function(){var G=window.WINGFINAL;var p=ModelProject.all.find(x=>x.uuid===G.uuid);if(p){p.select();p.saved=true;p.close(true);}return 'ok'})()" >/dev/null
run eval "window.WINGFINAL.open()" >/dev/null
sleep 1
run eval "window.WINGFINAL.build()"
sleep 1
run eval "window.WINGFINAL.bundle()"
python3 -I ~/Tools/zfight/zfight.py "$D/glider.bbmodel"
python3 -I "$D/src/bent.py"
python3 -I ~/Tools/zfight/zfight.py "$D/glider_bundle.bbmodel"
python3 "$W/tools/Assets/texel.py" "$D/glider.bbmodel" | tail -3
python3 "$W/tools/Assets/texel.py" "$D/glider_bundle.bbmodel" | tail -3
python3 -I "$D/export.py"
R="$D/looks/renders"; mkdir -p "$R"
run run "$D/src/render.js" >/dev/null
run eval "window.WINGSHEET()"
S=("$R"/f_{cream,red,black}_{4,10,30}.png "$R"/f_{behind,front,top,above,above_black,torn,torn_red}.png "$R"/b_{whole,torn}.png "$R"/h_{third,third_back,third_torn,first}.png)
wb img sheet $S --cols 4 --width 2560 --out "$D/looks/sheet2.png"
wb img sheet "$R"/icon_*.png --cols 4 --width 2016 --out "$D/looks/sheet2_icons.png"
