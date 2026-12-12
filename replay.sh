#!/usr/bin/env bash
set -euo pipefail
[[ $# -eq 1 ]] || { echo "Usage: $0 FILE.kbd" >&2; exit 2; }
input=$(realpath "$1")
cd "$(dirname "$0")"
source scripts/env.sh
work=$(mktemp -d "$PWD/build/tmp/replay.XXXXXX")
trap 'rm -rf "$work"' EXIT
find engine/src engine/cli -name '*.java' > "$work/sources"
javac --release 8 -encoding UTF-8 -d "$work" @"$work/sources"
java -cp "$work" kbd.cli.Replay "$input"
