#!/bin/bash
set -eu
cd "$(dirname "$0")"
export PATH="$JAVA_HOME/bin:$PATH"
T="$ANDROID_HOME/build-tools/35.0.1"
J="$ANDROID_HOME/platforms/android-28/android.jar"
bash test.sh
D=$(mktemp -d)
trap 'rm -rf -- "$D"' EXIT
mkdir "$D/classes" "$D/gen"
"$T/aapt2" compile --dir res -o "$D/res.zip"
"$T/aapt2" link "$D/res.zip" -I "$J" --java "$D/gen" --manifest AndroidManifest.xml -o "$D/base.apk"
javac -encoding UTF-8 --release 8 -classpath "$J" -d "$D/classes" src/*.java "$D"/gen/local/*/*/R.java
jar cf "$D/code.jar" -C "$D/classes" .
if [ -f keep.pro ] && [ "${SHRINK:-1}" = 1 ]; then
  mkdir -p build
  java -cp "$T/lib/d8.jar" com.android.tools.r8.R8 --release --min-api 28 --lib "$J" \
    --pg-conf keep.pro --pg-map-output build/mapping.txt --output "$D" "$D/code.jar"
else
  "$T/d8" --release --min-api 28 --lib "$J" --output "$D" "$D/code.jar"
fi
(cd "$D"; zip -q -9 base.apk classes.dex)
"$T/zipalign" -f 4 "$D/base.apk" "$D/aligned.apk"
"$T/apksigner" sign --v1-signing-enabled false --ks "$KEYSTORE" --ks-pass env:STOREPASS --out Dashboard.apk "$D/aligned.apk"
"$T/apksigner" verify --min-sdk-version 28 --max-sdk-version 28 --verbose Dashboard.apk
