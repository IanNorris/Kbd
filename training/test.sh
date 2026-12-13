#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
source scripts/env.sh
work=$(mktemp -d "$TMPDIR/extraction.XXXXXX")
trap 'rm -rf "$work"' EXIT
python3 -B -m unittest discover -s training
${CXX:-c++} -std=c++17 -O2 training/html_prose_test.cpp -o "$work/html-test" $(pkg-config --cflags --libs libxml-2.0)
"$work/html-test"
${CXX:-c++} -std=c++17 -O2 training/zim_prose.cpp -o "$work/zim-prose" $(pkg-config --cflags --libs libzim libxml-2.0)
if "$work/zim-prose" "$work/missing.zim" 1 >"$work/out" 2>"$work/err"; then
    echo "Missing archive was accepted" >&2
    exit 1
fi
test ! -s "$work/out"
test -s "$work/err"
