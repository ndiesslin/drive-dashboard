#!/bin/bash
set -eu
cd "$(dirname "$0")"
export PATH="$JAVA_HOME/bin:$PATH"
T="$ANDROID_HOME/build-tools/35.0.1"
J="$ANDROID_HOME/platforms/android-28/android.jar"
bash test.sh
D=$(mktemp -d)
trap 'rm -rf -- "$D"' EXIT
mkdir "$D/classes"
"$T/aapt2" compile --dir res -o "$D/res.zip"
"$T/aapt2" link "$D/res.zip" -I "$J" --manifest AndroidManifest.xml -o "$D/base.apk"
javac -encoding UTF-8 --release 8 -classpath "$J" -d "$D/classes" src/*.java
jar cf "$D/code.jar" -C "$D/classes" .
"$T/d8" --min-api 28 --lib "$J" --output "$D" "$D/code.jar"
(cd "$D"; zip -q base.apk classes.dex)
"$T/zipalign" -f 4 "$D/base.apk" "$D/aligned.apk"
"$T/apksigner" sign --ks "$KEYSTORE" --ks-pass env:STOREPASS --out Dashboard.apk "$D/aligned.apk"
"$T/apksigner" verify --min-sdk-version 28 --max-sdk-version 28 --verbose Dashboard.apk
