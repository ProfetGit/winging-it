#!/bin/bash
# clip.sh <run dir> <capture> <pictures> <out.mp4>: what the game drew in the preview box, two rounds at true speed; and a sheet
F="$1/out/frames/ui-live-$2"
ffmpeg -v error -y -framerate 60 -i "$F/f%03d.png" -frames:v "$3" -vf "crop=398:300:1419:140,scale=796:600:flags=neighbor,format=yuv420p" -c:v libx264 -crf 14 -movflags +faststart "$4.one.mp4"
ffmpeg -v error -y -stream_loop 1 -i "$4.one.mp4" -c copy -movflags +faststart "$4" && rm "$4.one.mp4"
wb img flicker "$F" --crop 1419,140,1817,440 2>&1 | tail -3
wb img sheet "$F" --pick 0:$(($3 - 1)):$(($3 / 15)) --cols 5 --width 398 --crop 1419,140,1817,440 --out "${4%.mp4}.png" | tail -1
