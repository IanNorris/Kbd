#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
source scripts/env.sh
work=$(mktemp -d "$PWD/build/tmp/test.XXXXXX")
trap 'rm -rf "$work"' EXIT
find engine app/test -name '*.java' > "$work/sources"
echo "app/src/kbd/app/ValidationSummary.java" >> "$work/sources"
echo "app/src/kbd/app/DiagnosticRecording.java" >> "$work/sources"
echo "app/src/kbd/app/ReplayShareStore.java" >> "$work/sources"
echo "app/src/kbd/ime/BottomClearance.java" >> "$work/sources"
for file in KeyPress KeyboardLayout KeyboardPicker ShiftChord; do
  echo "app/src/kbd/keys/$file.java" >> "$work/sources"
done
javac --release 8 -encoding UTF-8 -d "$work" @"$work/sources"
while read -r file; do
  name="${file#*/test/}"
  name="${name%.java}"
  echo "Testing ${name//\//.}"
  java -ea -cp "$work" "${name//\//.}"
done < <(find engine/test app/test -name '*Test.java' | sort)
