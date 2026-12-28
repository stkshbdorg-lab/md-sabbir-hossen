#!/bin/bash
# Manual Android build: kotlinc + aapt2 + d8 (no Gradle, no network).
set -e
cd "$(dirname "$0")"
if [ ! -r debug.keystore ]; then
  echo "Existing signing keystore is unavailable." >&2
  exit 1
fi
export JAVA_HOME="$HOME/workspace/jdk/jdk-17.0.21.1+2"
export ANDROID_HOME="$HOME/workspace/android-sdk"
export PATH="$JAVA_HOME/bin:$PATH"
# কোড বড় হয়েছে: kotlinc-এর heap বাড়ানো (নইলে OutOfMemory)
export JAVA_OPTS="${JAVA_OPTS:--Xmx3072m}"
BT="$ANDROID_HOME/build-tools/34.0.0"
AJAR="$ANDROID_HOME/platforms/android-34/android.jar"
KOTLINC="$PWD/tools/k19/kotlinc/bin/kotlinc"
STDLIB="$PWD/tools/k19/kotlinc/lib/kotlin-stdlib.jar"
if [ ! -x "$KOTLINC" ]; then
  KOTLINC="$(command -v kotlinc)"
  STDLIB="$(dirname "$(dirname "$(readlink -f "$KOTLINC")")")/lib/kotlin-stdlib.jar"
fi
OUT="$PWD/build/manual"; GEN="$OUT/gen"; CLASSES="$OUT/classes"; DEX="$OUT/dex"
VERSION_NAME="${1:-1.2.8}"; VERSION_CODE="${2:-24}"
rm -rf "$OUT"; mkdir -p "$GEN" "$CLASSES" "$DEX"
echo "== aapt2 =="
# Standalone aapt2 needs the package supplied by the Gradle namespace in release builds.
sed 's/<manifest /<manifest package="com.sabbir.sonargram" /' app/src/main/AndroidManifest.xml > "$OUT/AndroidManifest.xml"
"$BT/aapt2" compile --dir app/src/main/res -o "$OUT/compiled.zip"
"$BT/aapt2" link -o "$OUT/app-unsigned.apk" -I "$AJAR" \
  --manifest "$OUT/AndroidManifest.xml" -A app/src/main/assets \
  --version-code "$VERSION_CODE" --version-name "$VERSION_NAME" \
  --java "$GEN" --auto-add-overlay "$OUT/compiled.zip"
echo "== kotlinc =="
"$KOTLINC" -classpath "$AJAR" -jvm-target 17 -d "$CLASSES" \
  $(find app/src/main/java -name '*.kt')
echo "== d8 =="
"$BT/d8" --output "$DEX" --lib "$AJAR" --min-api 24 \
  $(find "$CLASSES" -name '*.class') "$STDLIB"
cp "$OUT/app-unsigned.apk" "$OUT/app-unaligned.apk"
cd "$DEX" && "$JAVA_HOME/bin/jar" uf "$OUT/app-unaligned.apk" classes.dex && cd "$OLDPWD"
"$BT/zipalign" -f 4 "$OUT/app-unaligned.apk" "$OUT/app-aligned.apk"

mkdir -p "$HOME/workspace/your_files/sonar-gram-game"
APK="$HOME/workspace/your_files/sonar-gram-game/sonar-gram-v$VERSION_NAME.apk"
"$BT/apksigner" sign --ks debug.keystore \
  --out "$APK" "$OUT/app-aligned.apk"
"$BT/apksigner" verify "$APK"
ls -lh "$APK"
echo "DONE: $APK"
