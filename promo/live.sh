#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
track=${1:?Pass the MP3 path}
work=build/promo
export KBD_LIVE=1
mkdir -p dist/promo
shift
if (( $# == 0 )); then set -- all; fi
python3 promo/render.py "$@"
PYTHONPATH=promo python3 -m live.sound "$track"
ffmpeg -v error -y -f concat -safe 0 -i "$work/live-cuts/cuts.txt" -i "$work/live.wav" \
    -map 0:v -map 1:a -c:v copy -c:a aac -b:a 256k -movflags +faststart \
    -metadata title="Kbd — Off script, or OnScript?" -metadata comment="Music: Open Source Input" \
    "$work/Kbd-live.mp4"
ffmpeg -v error -xerror -i "$work/Kbd-live.mp4" -f null -
mv "$work/Kbd-live.mp4" dist/promo/
python3 promo/proof.py
cp promo/live/SCRIPT.md dist/promo/Kbd-live-script.md
