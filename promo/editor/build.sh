#!/usr/bin/env bash
set -eu
source scripts/env.sh
src=promo/editor
work=build/promo/field
mkdir -p "$work/classes" "$work/dex"
"$tools/aapt2" link -o "$work/app.apk" -I "$platform" --manifest "$src/AndroidManifest.xml"
javac --release 8 -cp "$platform" -d "$work/classes" "$src/Editor.java"
java -cp "$tools/lib/d8.jar" com.android.tools.r8.D8 --min-api 30 --lib "$platform" --output "$work/dex" "$work/classes/demo/kbd/editor/Editor.class"
(cd "$work/dex" && zip -q "$OLDPWD/$work/app.apk" classes.dex)
"$tools/zipalign" -f 4 "$work/app.apk" "$work/aligned.apk"
if [[ ! -e "$work/demo.p12" ]]; then
    keytool -genkeypair -keystore "$work/demo.p12" -alias demo -keyalg RSA -validity 30 -dname "CN=Temporary Demo" -storepass android
fi
java -jar "$tools/lib/apksigner.jar" sign --ks "$work/demo.p12" --ks-pass pass:android --out "$work/editor.apk" "$work/aligned.apk"
