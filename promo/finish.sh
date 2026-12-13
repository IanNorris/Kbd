#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
work=build/promo
mkdir -p dist/promo
python3 promo/mix.py "$1"
ffmpeg -loglevel error -y -f concat -safe 0 -i "$work/cuts/cuts.txt" -i "$work/master.wav" \
    -map 0:v -map 1:a -c:v copy -c:a aac -b:a 256k -movflags +faststart \
    -metadata title="Kbd — Off script, or OnScript?" -metadata comment="Music: Open Source Input" \
    dist/promo/Kbd.mp4
cp promo/SCRIPT.md dist/promo/SCRIPT.md
