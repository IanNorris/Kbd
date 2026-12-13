#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
source scripts/env.sh
bash scripts/dependencies.sh
work=$(mktemp -d "$PWD/build/tmp/apk.XXXXXX")
trap 'rm -rf "$work"' EXIT
mkdir -p "$work/classes" "$work/dex" dist
"$tools/aapt2" compile --dir app/res -o "$work/res.zip"
language_dir=${KBD_LANGUAGE_DIR:-private/characters}
mkdir "$work/assets"
cp app/assets/emoji.tsv "$work/assets/"
python3 scripts/key-sounds.py "$work/assets/key-sounds"
javac --release 8 -d "$work/score" app/src/kbd/keys/{ClassicMelodies,MelodyNotes,Toccata,TrailerMelody}.java scripts/PrintMelody.java
java -cp "$work/score" kbd.keys.PrintMelody > "$work/trailer.txt"
java -cp "$work/score" kbd.keys.PrintMelody --classics > "$work/classics.txt"
java -cp "$work/score" kbd.keys.PrintMelody --toccata > "$work/toccata.txt"
python3 scripts/key-sounds.py "$work/assets/trailer" --score "$work/trailer.txt" --preview "$work/trailer.wav"
python3 scripts/key-sounds.py "$work/assets/classics" --score "$work/classics.txt" --preview "$work/classics.wav" --preview-loops 1
python3 scripts/key-sounds.py "$work/assets/piano" --piano --score "$work/toccata.txt" --preview "$work/piano.wav" --preview-loops 1
python3 scripts/key-sounds.py "$work/preview-notes" --score "$work/toccata.txt" --preview "$work/toccata.wav" --preview-loops 1
assets=(-A "$work/assets")
if [[ -f "$language_dir/mixed.kch" && -f "$language_dir/mixed.kwd" ]]; then
    # The training directory can also contain private diagnostics. Copy only the stock assets.
    cp "$language_dir/mixed.kch" "$language_dir/mixed.kwd" "$work/assets/"
    if [[ -f "$language_dir/mixed.kwm" ]]; then
        cp "$language_dir/mixed.kwm" "$work/assets/"
        echo "Including mixed word sequences"
    fi
    echo "Including mixed character model and word frequencies"
elif [[ -n "${KBD_LANGUAGE_DIR:-}" ]]; then
    echo "Expected mixed.kch and mixed.kwd in $language_dir" >&2
    exit 1
else
    echo "No complete language pack. Using built-in words only." >&2
fi
"$tools/aapt2" link "${assets[@]}" -0 wav -o "$work/app.apk" -I "$platform" --manifest app/AndroidManifest.xml "$work/res.zip"
deps=build/deps
libs="$deps/autofill.jar:$deps/preconditions.jar:$deps/annotation-1.2.0.jar"
find app/src engine/src -name '*.java' | sort > "$work/sources"
javac -encoding UTF-8 --release 8 -cp "$platform:$libs" -d "$work/classes" @"$work/sources"
jar cf "$work/app.jar" -C "$work/classes" .
java -cp "$tools/lib/d8.jar" com.android.tools.r8.D8 --min-api 30 --lib "$platform" --output "$work/dex" "$work/app.jar" "$deps/autofill.jar" "$deps/preconditions.jar"
(cd "$work/dex" && zip -q "$work/app.apk" classes*.dex)
zip -q -j "$work/app.apk" THIRD_PARTY_NOTICES.txt
"$tools/zipalign" -f 4 "$work/app.apk" "$work/aligned.apk"
key=${KBD_SIGNING_KEYSTORE:-}
password_file=${KBD_SIGNING_PASSWORD_FILE:-}
if [[ -z "$key" && -z "$password_file" ]]; then
    # Keep the same private identity between local builds so updating preserves calibration.
    mkdir -p -m 700 .local
    key=.local/kbd.p12
    password_file=.local/keypass
    if [[ ! -f "$key" ]]; then
        (umask 077
         head -c 32 /dev/urandom | base64 > "$password_file"
         keytool -genkeypair -storetype PKCS12 -keystore "$key" -alias kbd -keyalg RSA -keysize 3072 -validity 10000 -dname "CN=Kbd Local" -storepass:file "$password_file")
    fi
elif [[ ! -r "$key" || ! -r "$password_file" ]]; then
    echo "Set both KBD_SIGNING_KEYSTORE and KBD_SIGNING_PASSWORD_FILE to readable files." >&2
    exit 1
fi
signer="$tools/lib/apksigner.jar"
java -jar "$signer" sign --ks "$key" --ks-key-alias kbd --ks-pass "file:$password_file" --v4-signing-enabled false --out "$work/Kbd.apk" "$work/aligned.apk"
java -jar "$signer" verify --verbose "$work/Kbd.apk"
"$tools/zipalign" -c 4 "$work/Kbd.apk"
"$tools/aapt" dump badging "$work/Kbd.apk" | grep -E '^(package|sdkVersion|targetSdkVersion|launchable-activity|uses-permission)'
mv "$work/Kbd.apk" dist/Kbd.apk
mv "$work/trailer.wav" dist/Kbd-melody.wav
mv "$work/classics.wav" dist/Kbd-classics.wav
mv "$work/piano.wav" dist/Kbd-piano.wav
mv "$work/toccata.wav" dist/Kbd-Toccata.wav
sha256sum "$PWD/dist/Kbd.apk"
