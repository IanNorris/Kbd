#!/usr/bin/env bash
set -euo pipefail
[[ $# -ge 2 ]] || { echo "Usage: $0 MODEL.kch FILE.kbd [FILE.kbd ...]" >&2; exit 2; }
inputs=()
for input in "$@"; do inputs+=("$(realpath "$input")"); done
cd "$(dirname "$0")"
source scripts/env.sh
work=$(mktemp -d "$TMPDIR/chars.XXXXXX")
trap 'rm -rf "$work"' EXIT
bash scripts/compile-engine.sh "$work"
java -cp "$work/classes" kbd.spatial.CharacterReplay "${inputs[@]}"
