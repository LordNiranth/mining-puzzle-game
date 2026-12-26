#!/bin/bash
# Builds android/build/mining-puzzle.apk.
# Needs (Ubuntu): apt-get install default-jdk-headless aapt apksigner zipalign dalvik-exchange
# ANDROID_JAR: an android.jar of Android 14 (or later, if your aapt2 can read it).
# KEYSTORE, KEYSTORE_PASS: the signing key. It is not in this repository, and updates
# only install over the old app when they are signed with the same key.
set -euo pipefail
cd "$(dirname "$0")"
: "${ANDROID_JAR:?}" "${KEYSTORE:?}" "${KEYSTORE_PASS:?}"
export KEYSTORE_PASS
rm -rf build && mkdir -p build/classes build/assets
cp -r assets/. ../game build/assets/
javac -nowarn -Xlint:-options -source 8 -target 8 -classpath "$ANDROID_JAR" -d build/classes $(find src -name '*.java')
dalvik-exchange --dex --min-sdk-version=24 --output=build/classes.dex build/classes
aapt2 compile --dir res -o build/res.zip
aapt2 link --manifest AndroidManifest.xml -A build/assets -I "$ANDROID_JAR" -o build/raw.apk build/res.zip
(cd build && aapt add raw.apk classes.dex >/dev/null)
zipalign -f 4 build/raw.apk build/mining-puzzle.apk
apksigner sign --ks "$KEYSTORE" --ks-pass env:KEYSTORE_PASS build/mining-puzzle.apk
apksigner verify --min-sdk-version 24 build/mining-puzzle.apk
ls -l build/mining-puzzle.apk
