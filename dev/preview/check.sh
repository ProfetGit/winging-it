#!/bin/bash
# check.sh <film.h264> ...   the mod's own film reader against ffmpeg: every picture must be the same, bit by bit
set -e
D="$(cd "$(dirname "$0")" && pwd)"; J=/usr/lib/jvm/java-25-openjdk/bin; T="$(mktemp -d)"; trap 'rm -rf "$T"' EXIT
"$J/javac" -d "$T" "$D/../../src/main/java/io/github/profetgit/wingingit/client/settings/H264.java" "$D/Check.java"
for f in "$@"; do
  "$J/java" -cp "$T" io.github.profetgit.wingingit.client.settings.Check "$f" "$T/mine.yuv" 2
  ffmpeg -v error -y -i "$f" -f rawvideo -pix_fmt yuvj420p "$T/theirs.yuv"
  if cmp "$T/mine.yuv" "$T/theirs.yuv"; then echo "same: $(basename "$f")"; else echo "DIFFERENT: $f"; exit 1; fi
done
