#!/bin/sh
# Headless runtime check: runs the real activities and the notification service on
# the Android framework (Robolectric) on the JVM. No device, no emulator.
#
#   tools/rtcheck/run.sh <jdk17-home> <maven-home> <build-tools-dir> <android.jar>
#
# It needs the aapt2 output from ./build.sh (build/base.apk and build/classes).
set -e
JDK="${1:?jdk home}"
MVN="${2:?maven home}"
AJ="${4:?android.jar}"
HERE=$(cd "$(dirname "$0")" && pwd)
ROOT=$(cd "$HERE/../.." && pwd)
WORK="$HERE/work"
rm -rf "$WORK"
mkdir -p "$WORK/libs" "$WORK/out" "$WORK/res/com/android/tools"

"$MVN/bin/mvn" -q -B -f "$HERE/pom.xml" dependency:copy-dependencies \
  -DoutputDirectory="$WORK/libs"
for aar in "$WORK"/libs/*.aar; do
  [ -f "$aar" ] || continue
  name=$(basename "$aar" .aar)
  mkdir -p "$WORK/aar/$name"
  (cd "$WORK/aar/$name" && unzip -o -q "$aar" classes.jar && cp classes.jar "$WORK/libs/$name-classes.jar")
done

# Robolectric finds the app's compiled resources through this file.
cat > "$WORK/res/com/android/tools/test_config.properties" <<EOF
android_custom_package=app.mounir.prayer
android_merged_manifest=$ROOT/app/src/main/AndroidManifest.xml
android_merged_resources=$ROOT/app/src/main/res
android_merged_assets=$ROOT/app/src/main/assets
android_resource_apk=$ROOT/build/base.apk
EOF

CP=$(ls "$WORK"/libs/*.jar | tr '\n' ':')
"$JDK/bin/javac" -nowarn -cp "$CP$ROOT/build/classes:$AJ" -d "$WORK/out" \
  "$HERE/src/app/mounir/prayer/RuntimeCheck.java"
"$JDK/bin/java" -Xmx700m -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 \
  -cp "$WORK/out:$WORK/res:$CP$ROOT/build/classes" \
  org.junit.runner.JUnitCore app.mounir.prayer.RuntimeCheck
