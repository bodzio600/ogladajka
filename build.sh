#!/bin/bash
# Builds Ogladajka.apk in this folder without Gradle.
set -euo pipefail
cd "$(dirname "$0")"
export JAVA_HOME=/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home
PATH="$JAVA_HOME/bin:$PATH"
SDK=/opt/homebrew/share/android-commandlinetools
BT=$SDK/build-tools/34.0.0
JAR=$SDK/platforms/android-34/android.jar
rm -rf build/classes build/gen
mkdir -p build/classes


"$BT/aapt2" compile --dir res -o build/res.zip
"$BT/aapt2" link -I "$JAR" --manifest AndroidManifest.xml -A assets --java build/gen build/res.zip -o build/raw.apk
javac -Xlint:-options -source 11 -target 11 -classpath "$JAR" -d build/classes Main.java Trailer.java Version.java build/gen/pl/ogladajka/R.java
"$BT/d8" --release --min-api 26 --lib "$JAR" --output build $(find build/classes -name '*.class')
(cd build && zip -q raw.apk classes.dex)
"$BT/zipalign" -f 4 build/raw.apk build/aligned.apk
# Keep klucz.jks: Android accepts updates only when signed with the same key.
[ -f klucz.jks ] || keytool -genkeypair -keystore klucz.jks -storepass ogladajka -alias ogladajka \
  -keyalg RSA -keysize 2048 -validity 10000 -dname CN=Ogladajka
"$BT/apksigner" sign --ks klucz.jks --ks-pass pass:ogladajka --out build/ogladajka.apk build/aligned.apk
"$BT/apksigner" verify build/ogladajka.apk
cp build/ogladajka.apk Ogladajka.apk
ls -l Ogladajka.apk
