#!/usr/bin/env bash
set -euo pipefail
[[ $# -eq 1 ]] || { echo "Usage: $0 FILE.kbd" >&2; exit 2; }
input=$(realpath "$1")
cd "$(dirname "$0")"
source scripts/env.sh
work=$(mktemp -d "$PWD/build/tmp/replay.XXXXXX")
trap 'rm -rf "$work"' EXIT
bash scripts/compile-engine.sh "$work"
java -cp "$work/classes" kbd.cli.Replay "$input"
