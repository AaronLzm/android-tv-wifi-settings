#!/usr/bin/env bash
# Build com.aaron.gwset APK without Gradle.
#
# Requirements:
#   - JDK 17+ (javac, keytool)
#   - Android SDK build-tools 28.0.3 (aapt2, d8, zipalign, apksigner)
#   - android-28 android.jar (platform-28)
#
# Usage:
#   ANDROID_JAR=/path/to/android-28/android.jar \
#   BUILD_TOOLS=/path/to/build-tools/28.0.3 \
#   ./build.sh
set -euo pipefail
cd "$(dirname "$0")"

ANDROID_JAR="${ANDROID_JAR:?set ANDROID_JAR to the android-28 android.jar}"
BUILD_TOOLS="${BUILD_TOOLS:?set BUILD_TOOLS to a build-tools dir (aapt2/d8/zipalign/apksigner)}"

rm -rf build
mkdir -p build/classes build/dex

"$BUILD_TOOLS/aapt2" link -o build/base.apk -I "$ANDROID_JAR" --manifest AndroidManifest.xml

javac --release 8 -cp "$ANDROID_JAR" -d build/classes $(find src -name '*.java')

"$BUILD_TOOLS/d8" --lib "$ANDROID_JAR" --min-api 21 --output build/dex \
  $(find build/classes -name '*.class')

python3 - <<'EOF'
import zipfile
with zipfile.ZipFile('build/base.apk', 'a', zipfile.ZIP_DEFLATED) as z:
    z.write('build/dex/classes.dex', 'classes.dex')
EOF

"$BUILD_TOOLS/zipalign" -f 4 build/base.apk build/aligned.apk

if [ ! -f build/debug.keystore ]; then
  keytool -genkeypair -keystore build/debug.keystore -alias debug \
    -keyalg RSA -keysize 2048 -validity 10000 \
    -storepass android -keypass android -dname "CN=debug" >/dev/null 2>&1
fi

"$BUILD_TOOLS/apksigner" sign --ks build/debug.keystore \
  --ks-pass pass:android --key-pass pass:android \
  --out build/gwset.apk build/aligned.apk

echo "Built: build/gwset.apk"
