set -eu
cd "$(dirname "$0")"
export PATH="$ANDROID_HOME/build-tools/35.0.0:$PATH"
mkdir -p app/libs app/src/main/assets
if [ ! -f app/libs/apksig.jar ]; then
  curl --retry 3 -fsSL https://dl.google.com/dl/android/maven2/com/android/tools/build/apksig/4.2.2/apksig-4.2.2.jar -o app/libs/apksig.jar
fi
echo '632690bf641b429dcb31650e6b2f6a2e87c4ac8afd45a6ba3cbc99fb1612178f  app/libs/apksig.jar' | sha256sum -c -
platform="$ANDROID_HOME/platforms/android-35/android.jar"
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
mkdir "$tmp/gen" "$tmp/classes"
cp -R template/res "$tmp/res"
mkdir -p "$tmp/res/raw"
echo dummy > "$tmp/res/raw/clip.m4a"
echo iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII= | base64 -d > "$tmp/res/drawable/photo.png"
aapt2 compile --dir "$tmp/res" -o "$tmp/res.zip"
aapt2 link --custom-package app.jini.sound -I "$platform" -o "$tmp/base.apk" --min-sdk-version 29 --target-sdk-version 35 -0 m4a --version-code 1 --version-name 1.0 --manifest template/AndroidManifest.xml --java "$tmp/gen" "$tmp/res.zip"
javac -encoding UTF-8 --release 8 -classpath "$platform" -d "$tmp/classes" $(find template/java "$tmp/gen" -name '*.java')
jar cf "$tmp/code.jar" -C "$tmp/classes" .
d8 --min-api 29 --lib "$platform" --output "$tmp" "$tmp/code.jar"
(cd "$tmp" && zip -q base.apk classes.dex)
cp "$tmp/base.apk" app/src/main/assets/player.bin
