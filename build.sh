#!/bin/sh
# Builds the release APK without Gradle.
# usage: ./build.sh <build-tools-dir> <android.jar> <jdk-home> <keystore> <alias>
set -e
BT="${1:?build-tools dir}"
AJ="${2:?android.jar}"
JDK="${3:?jdk home}"
KS="${4:-}"
ALIAS="${5:-review}"
export JAVA_HOME="$JDK"
PATH="$JDK/bin:$PATH"
export PATH

OUT=build
rm -rf "$OUT"
mkdir -p "$OUT/gen" "$OUT/classes" "$OUT/dex"

"$BT/aapt2" compile --dir app/src/main/res -o "$OUT/res.zip"
"$BT/aapt2" link -I "$AJ" --manifest app/src/main/AndroidManifest.xml \
    -o "$OUT/base.apk" --java "$OUT/gen" "$OUT/res.zip" \
    -A app/src/main/assets \
    --min-sdk-version 26 --target-sdk-version 34 \
    --version-code 1 --version-name 2.0 \
    --rename-manifest-package app.mounir.mawaqit2

javac -encoding UTF-8 -source 11 -target 11 -classpath "$AJ" -d "$OUT/classes" \
    $(find app/src/main/java "$OUT/gen" -name '*.java')

"$BT/d8" --lib "$AJ" --min-api 26 --output "$OUT/dex" $(find "$OUT/classes" -name '*.class')

cp "$OUT/base.apk" "$OUT/app.apk"
(cd "$OUT/dex" && zip -q ../app.apk classes.dex)
"$BT/zipalign" -p -f 4 "$OUT/app.apk" "$OUT/aligned.apk"

mkdir -p dist
if [ -n "$KS" ]; then
    "$BT/apksigner" sign --ks "$KS" --ks-key-alias "$ALIAS" \
        --ks-pass env:KS_PASS --key-pass env:KS_PASS \
        --out dist/mawaqit-salah-2.0.apk "$OUT/aligned.apk"
    "$BT/apksigner" verify --print-certs -v dist/mawaqit-salah-2.0.apk
else
    cp "$OUT/aligned.apk" dist/mawaqit-salah-2.0-unsigned.apk
fi
