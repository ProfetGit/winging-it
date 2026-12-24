#!/bin/sh
# render the icon's variants (after icon_scene.sh). ./icon_render.sh <variant> [step]
# a = from below, b = level with a shallow arc, c = three-quarter bank. frames/var_<v>/<size>/
set -e
cd "$(dirname "$0")"
case "$1" in
  a) R="view:76,elev:-15,az:0,roll:0,cy:-12.6" ;;
  b) R="view:76,elev:-6,az:0,roll:0,cy:-12.6" ;;
  c) R="view:76,elev:-14,az:24,roll:-10,cy:-12.6" ;;
esac
rm -rf "frames/var_$1"
for r in 128 256 512; do
  for a in "0,59" "60,119" "120,179"; do ./bb.sh "WIICON.render({res:$r,$R,dir:'frames/var_$1/$r/',from:${a%,*},to:${a#*,},step:${2:-1}})"; done
done
