#!/bin/bash
# Builds Tempo.apk without Gradle: aapt2 -> javac -> dx -> zipalign -> apksigner
set -e
cd "$(dirname "$0")"
SDK_JAR=${SDK_JAR:?Set SDK_JAR to the path of an API 34 android.jar}
BT=/usr/lib/android-sdk/build-tools/debian
rm -rf build && mkdir -p build/gen build/classes
aapt2 compile --dir res -o build/res.zip
aapt2 link -I "$SDK_JAR" --manifest AndroidManifest.xml -o build/base.apk build/res.zip -A assets \
  --java build/gen --min-sdk-version 26 --target-sdk-version 34 --version-code 8 --version-name 3.3
javac -nowarn -Xlint:-options -source 8 -target 8 -encoding UTF-8 -bootclasspath "$SDK_JAR" -d build/classes \
  $(find src build/gen -name '*.java')
dalvik-exchange --dex --min-sdk-version=26 --output=build/classes.dex build/classes
cp build/base.apk build/unsigned.apk
(cd build && zip -q unsigned.apk classes.dex)
zipalign -f -p 4 build/unsigned.apk build/aligned.apk
# The signing key is not in this repo. Point KEYSTORE at your copy and set KEY_PASS.
KEYSTORE=${KEYSTORE:-tempo.jks}
: "${KEY_PASS:?Set KEY_PASS to the keystore password}"
apksigner sign --ks "$KEYSTORE" --ks-pass env:KEY_PASS --ks-key-alias tempo --out Tempo.apk build/aligned.apk
apksigner verify Tempo.apk && echo "BUILD OK: $(du -h Tempo.apk | cut -f1)"
