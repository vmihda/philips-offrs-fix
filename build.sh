#!/bin/bash
# Builds build/offrs-fix.apk with the Android SDK command line tools.
set -e
cd "$(dirname "$0")"
SDK=${ANDROID_HOME:-$HOME/Library/Android/sdk}
BT=$(ls -d $SDK/build-tools/* | sort -V | tail -1)
JAR=$(ls $SDK/platforms/*/android.jar | sort -V | tail -1)
rm -rf build; mkdir -p build/classes
$BT/aapt2 link -o build/base.apk --manifest AndroidManifest.xml -I $JAR --min-sdk-version 30 --target-sdk-version 30 --version-code 1 --version-name 1.0
javac --release 11 -Xlint:-options -cp $JAR -d build/classes src/local/offrsfix/*.java
$BT/d8 --min-api 30 --lib $JAR --output build build/classes/local/offrsfix/*.class
(cd build && zip -q base.apk classes.dex)
$BT/zipalign -f 4 build/base.apk build/aligned.apk
[ -f debug.keystore ] || keytool -genkeypair -keystore debug.keystore -storepass android -keypass android -alias fix -keyalg RSA -validity 10000 -dname "CN=OffRS Fix" 2>/dev/null
$BT/apksigner sign --ks debug.keystore --ks-pass pass:android --out build/offrs-fix.apk build/aligned.apk
ls -la build/offrs-fix.apk
