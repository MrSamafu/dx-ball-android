#!/bin/bash
# Builds the APK without Android Studio.
# Needs a JDK and the Ubuntu packages aapt, android-framework-res, dalvik-exchange, zipalign, apksigner and zip.
# Usage: ANDROID_JAR=... KEYSTORE=... KS_PASS=... ./build-apk.sh output.apk
#   ANDROID_JAR  android.jar of an SDK, or org.robolectric:android-all from Maven Central
#   ANDROID_RES  framework resources, when ANDROID_JAR does not hold them for aapt
set -euo pipefail
out=$(realpath -m "$1")
cd "$(dirname "$0")"
S=app/src/main
B=$(mktemp -d)
trap 'rm -rf "$B"' EXIT
mkdir "$B/cls" "$B/gen"
VERSION_CODE=$(sed -n 's/^ *versionCode *//p' app/build.gradle)
VERSION_NAME=$(sed -n "s/^ *versionName *'\(.*\)'/\1/p" app/build.gradle)
sed 's/<manifest /<manifest package="io.github.mrsamafu.dxball" /' $S/AndroidManifest.xml > "$B/AndroidManifest.xml"
aapt package -f -m -J "$B/gen" -M "$B/AndroidManifest.xml" -S $S/res -I "${ANDROID_RES:-$ANDROID_JAR}" -0 arsc \
  --min-sdk-version 24 --target-sdk-version 35 \
  --version-code "$VERSION_CODE" --version-name "$VERSION_NAME" -F "$B/u.apk"
javac -nowarn -Xlint:-options -encoding UTF-8 --release 8 -classpath "$ANDROID_JAR" -d "$B/cls" \
  $(find $S/java "$B/gen" -name '*.java')
dalvik-exchange --dex --min-sdk-version=24 --output="$B/classes.dex" "$B/cls"
(cd "$B" && zip -q u.apk classes.dex)
zipalign -f -p 4 "$B/u.apk" "$B/a.apk"
apksigner sign --ks "$KEYSTORE" --ks-pass env:KS_PASS --out "$out" "$B/a.apk"
