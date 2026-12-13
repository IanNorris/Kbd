#!/usr/bin/env bash
set -euo pipefail
if [[ $# != 2 ]]; then echo "Usage: $0 ZIM_DIRECTORY NEW_OUTPUT_DIRECTORY" >&2; exit 2; fi
archives=$(realpath "$1")
output=$(realpath -m "$2")
cd "$(dirname "$0")"
source scripts/env.sh
umask 077
mkdir -p "$(dirname "$output")"
if [[ -e "$output" ]]; then echo "Choose a new output directory" >&2; exit 1; fi
work=$(mktemp -d "$TMPDIR/train.XXXXXX")
trap 'rm -rf "$work"' EXIT
pkg-config --exists libzim libxml-2.0 || { echo "Enter nix-shell training/shell.nix first." >&2; exit 1; }
${CXX:-c++} -std=c++17 -O2 training/zim_prose.cpp -o "$work/zim-prose" $(pkg-config --cflags --libs libzim libxml-2.0)
bash scripts/compile-engine.sh "$work"
mkdir "$output"
python3 -B training/sample.py "$work/zim-prose" "$archives" "$work"
train_model() {
    local name=$1
    shift
    java -cp "$work/classes" kbd.cli.TrainCharacters "$output/$name.kch" "$@"
    java -cp "$work/classes" kbd.cli.CharacterBenchmark "$output/$name.kch" "$work/english.test" "$work/technical.test"
}
cp "$work/sources.tsv" "$output/"
{
    train_model english "$work/english.train"
    train_model technical "$work/technical.train"
    train_model mixed "$work/english.train" "$work/technical.train"
    java -cp "$work/classes" kbd.cli.TrainLexicon "$output/mixed.kwd" "$work/english.train" "$work/technical.train"
    java -cp "$work/classes" kbd.cli.TrainWordMarkov "$output/mixed.kwm" "$work/english.train" "$work/technical.train"
    java -cp "$work/classes" kbd.cli.WordPredictionBenchmark "$output/mixed.kwd" "$output/mixed.kwm" "$work/english.test" "$work/technical.test"
    java -cp "$work/classes" kbd.cli.RescueBenchmark "$output/mixed.kwd"
    java -cp "$work/classes" kbd.cli.LetterEditBenchmark "$output/mixed.kwd" "$work/english.test" "$work/technical.test"
} | tee "$output/benchmarks.txt"
