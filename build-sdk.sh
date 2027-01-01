#!/usr/bin/env bash
# Build the public variant on Linux using only JDK 17 and the Android SDK.
set -euo pipefail
cd "$(dirname "$0")"
sdk="${ANDROID_HOME:?Set ANDROID_HOME to your Android SDK directory}"
export PATH="$sdk/build-tools/35.0.0:$PATH"
platform="$sdk/platforms/android-35/android.jar"
bash template.sh
src=app/src/main
mkdir -p out
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
mkdir "$tmp/gen" "$tmp/classes"
sed 's/<manifest /<manifest package="app.jini.sound" /;s/${launcherIcon}/@drawable\/portrait/g' \
  "$src/AndroidManifest.xml" > "$tmp/AndroidManifest.xml"
aapt2 compile --dir "$src/res" -o "$tmp/res.zip"
aapt2 link -I "$platform" -o "$tmp/base.apk" --min-sdk-version 29 --target-sdk-version 35 \
  -0 m4a --version-code 7 --version-name 1.5.0-beta1  -A "$src/assets" --manifest "$tmp/AndroidManifest.xml" --java "$tmp/gen" "$tmp/res.zip"
find "$src/java" "$tmp/gen" -name '*.java' -print0 | xargs -0 javac -encoding UTF-8 --release 8 \
  -classpath "$platform:app/libs/apksig.jar" -d "$tmp/classes"
jar cf "$tmp/code.jar" -C "$tmp/classes" .
d8 --min-api 29 --lib "$platform" --output "$tmp" "$tmp/code.jar" app/libs/apksig.jar
(cd "$tmp" && zip -q base.apk classes.dex)
zipalign -f 4 "$tmp/base.apk" "$tmp/aligned.apk"
if [[ "${1:-}" == "--release" ]]; then
  bash signing.sh "$tmp/aligned.apk" out/JiNiTaiMei.apk
  exit 0
fi
# Only for local debugging. Never use this key for distribution.
if [[ ! -f out/debug.jks ]]; then
  keytool -genkeypair -keyalg RSA -keystore out/debug.jks -storepass android \
    -alias androiddebugkey -dname CN=AndroidDebug -validity 3650
fi
apksigner sign --ks out/debug.jks --ks-pass pass:android --out out/JiNiTaiMei-debug.apk "$tmp/aligned.apk"
apksigner verify --verbose out/JiNiTaiMei-debug.apk

