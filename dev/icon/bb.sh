#!/bin/sh
# usage: dev/icon/bb.sh "<js>"   runs in the Winging It icon tab (uuid in .tab)
cd "$(dirname "$0")/../../../.." && exec python3 tools/Assets/bb.py eval "$1" --owner wingingit-art --tab "$(cat mods/WingingIt/dev/icon/.tab)" --hold 600
