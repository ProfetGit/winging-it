#!/bin/bash
# look.sh <shot> <frames> [key=value ...]   chosen frames of a shot on the box's dark, as one sheet: dev/.work/preview/look_<shot>.png
D="$(cd "$(dirname "$0")" && pwd)"; W="$D/../.work/preview"
rm -rf "$W/look_$1"
"$D/shot.sh" "$1" "$W/look_$1" still "frames=$2" spp=24 "${@:3}" | grep -v "far trees\|grass \|dressed\|hills"
python3 "$D/pack.py" sheet "$W/look_$1" "$W/look_$1.png"
