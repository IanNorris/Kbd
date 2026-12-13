#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
source scripts/env.sh
work=$(mktemp -d "$PWD/build/tmp/test.XXXXXX")
trap 'rm -rf "$work"' EXIT
find engine app/test -name '*.java' > "$work/sources"
echo "app/src/kbd/app/ValidationSummary.java" >> "$work/sources"
echo "app/src/kbd/app/BackupData.java" >> "$work/sources"
echo "app/src/kbd/app/DiagnosticRecording.java" >> "$work/sources"
echo "app/src/kbd/app/ReplayShareStore.java" >> "$work/sources"
echo "app/src/kbd/ime/BottomClearance.java" >> "$work/sources"
for file in HoldDelay KeyPress KeyboardLayout KeyNotes SoundSettings ToneVolume MelodyNotes Toccata MelodySession MelodySequence TrailerMelody ClassicMelodies MelodyTiming KeyboardPicker ShiftChord EmojiCatalogue EmojiUsage EmojiSession; do
  echo "app/src/kbd/keys/$file.java" >> "$work/sources"
done
javac --release 8 -encoding UTF-8 -d "$work" @"$work/sources"
while read -r file; do
  name="${file#*/test/}"
  name="${name%.java}"
  echo "Testing ${name//\//.}"
  java -ea -cp "$work" "${name//\//.}"
done < <(find engine/test app/test -name '*Test.java' | sort)

# Deterministic touch timestamps allow one-millisecond boundary checks without a sleeping emulator.
find app/touch-test -name '*.java' > "$work/touch-sources"
printf '%s\n' app/src/kbd/keys/{KeyboardTouches,TouchHold}.java >> "$work/touch-sources"
javac --release 8 -encoding UTF-8 -cp "$work" -d "$work/touch" @"$work/touch-sources"
echo "Testing kbd.keys.KeyboardTouchesTest"
java -ea -cp "$work/touch:$work" kbd.keys.KeyboardTouchesTest

# Isolate the speech service doubles from the engine tests and Android SDK.
find app/voice-test -name '*.java' > "$work/voice-sources"
printf '%s\n' app/src/kbd/ime/VoiceInput.java app/src/kbd/app/MicrophonePermission.java >> "$work/voice-sources"
javac --release 8 -encoding UTF-8 -d "$work/voice" @"$work/voice-sources"
echo "Testing kbd.ime.VoiceInputTest"
java -ea -cp "$work/voice" kbd.ime.VoiceInputTest

# Android flag values are inlined by javac. No framework runtime or emulator is needed.
if [[ -f "$platform" ]]; then
  javac --release 8 -cp "$platform" -d "$work" app/src/kbd/ime/KeepNotes.java app/android-test/kbd/ime/KeepNotesTest.java
  echo "Testing kbd.ime.KeepNotesTest"
  java -ea -cp "$work" kbd.ime.KeepNotesTest
fi

python3 scripts/test-key-sounds.py
