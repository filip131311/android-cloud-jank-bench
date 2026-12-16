#!/bin/bash
# Builds out/jankbench.apk with the SDK tools only (no Gradle).
set -euo pipefail
SDK=${ANDROID_HOME:-$HOME/Library/Android/sdk}; BT=$SDK/build-tools/35.0.0; JAR=$SDK/platforms/android-35/android.jar
rm -rf out && mkdir -p out/classes out/dex
javac -source 11 -target 11 -Xlint:-options -cp "$JAR" -d out/classes src/com/argent/jankbench/*.java
"$BT/d8" --lib "$JAR" --min-api 26 --output out/dex $(find out/classes -name '*.class')
"$BT/aapt2" link -o out/unsigned.apk --manifest AndroidManifest.xml -I "$JAR"
(cd out/dex && zip -q ../unsigned.apk classes.dex)
"$BT/zipalign" -f 4 out/unsigned.apk out/aligned.apk
"$BT/apksigner" sign --ks "$HOME/.android/debug.keystore" --ks-pass pass:android --out out/jankbench.apk out/aligned.apk
ls -la out/jankbench.apk
