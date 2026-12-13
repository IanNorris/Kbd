#!/usr/bin/env bash
# The caller supplies its own temporary directory to keep parallel CLI jobs independent.
set -euo pipefail
work=${1:?Expected a scratch directory}
find engine/src engine/cli -name '*.java' | sort > "$work/sources"
javac --release 8 -encoding UTF-8 -d "$work/classes" @"$work/sources"
