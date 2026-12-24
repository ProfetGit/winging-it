#!/bin/sh
# render the banner's loop (after banner_scene.sh), then: python3 -I banner.py --webp
set -e
cd "$(dirname "$0")"
rm -rf frames/banner
for a in "0,59" "60,119" "120,179"; do ./bb.sh "WINGICON.render({res:512,view:64,elev:10,cy:-4.5,dir:'frames/banner/',from:${a%,*},to:${a#*,}})"; done
