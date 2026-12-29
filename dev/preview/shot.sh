#!/bin/bash
# shot.sh <shot> <out dir> [still|draft|clip] [key=value ...]   renders dev/preview/shots/<shot>.py
D="$(cd "$(dirname "$0")" && pwd)"
[ "$3" = clip ] && rm -rf "$2"                                       # finished pictures would be kept, old camera and all
export PYTHONPATH="$D:$D/../.work/kit/tools/film3d"
exec blender -b --python-use-system-env --python-exit-code 1 --python "$D/shots/$1.py" -- "${@:2}" 2>&1 | grep --line-buffered -i "error\|Traceback\|^  File\|SHOT\|out of mem" | grep -v "HIPEW\|Shadow buffer"
