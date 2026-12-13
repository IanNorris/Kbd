#!/usr/bin/env bash
set -euo pipefail
if [[ $# -ne 1 && ( $# -ne 2 || $1 != --timed ) ]]; then
    echo "Usage: $0 [--timed] FILE.kbd" >&2
    exit 2
fi
repo=$(cd "$(dirname "$0")" && pwd)
invocation_dir=$PWD
cd "$repo"
source scripts/env.sh
cd "$invocation_dir"
work=$(mktemp -d "$TMPDIR/diagnostic.XXXXXX")
trap 'rm -rf "$work"' EXIT
javac --release 8 -encoding UTF-8 -d "$work" \
    "$repo/engine/src/kbd/diagnostics/DiagnosticTrace.java" \
    "$repo/engine/cli/kbd/cli/DiagnosticReplay.java"
java -cp "$work" kbd.cli.DiagnosticReplay "$@"
