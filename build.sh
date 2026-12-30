#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
export JAVA_HOME=/opt/homebrew/opt/openjdk@22/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"
BT="$PWD/../fire-tools/sdk/android-14"
PL="$PWD/../fire-tools/sdk/android-34-ext12/android.jar"
mkdir -p build/classes build/dex
python3 generate.py
node --check build/ui.js
"$BT/aapt2" compile --dir res -o build/res.zip
"$BT/aapt2" link -I "$PL" --manifest AndroidManifest.xml -A assets -o build/base.apk build/res.zip
"/Library/Java/JavaVirtualMachines/jdk-11.0.13.jdk/Contents/Home/bin/javac" -encoding UTF-8 --release 8 -classpath "$PL" -d build/classes src/tv/adom/home/*.java
"$BT/d8" --min-api 25 --lib "$PL" --output build/dex build/classes/tv/adom/home/*.class
(cd build/dex && zip -q -j ../base.apk classes.dex)
"$BT/zipalign" -f 4 build/base.apk build/align.apk
umask 077
test -f ../adom/keys/adom.p12
"$BT/apksigner" sign --ks ../adom/keys/adom.p12 --ks-pass file:../adom/keys/store --ks-key-alias adom --out build/adom.apk build/align.apk
"$BT/apksigner" verify --verbose build/adom.apk | sed -n "1,6p"
"$BT/aapt2" dump badging build/adom.apk | sed -n "1,12p"
