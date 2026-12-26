#!/usr/bin/env bash
# Builds ONLY a separate instrumentation APK for a test phone/emulator. Does not connect to a device.
set -euo pipefail
dir=$(cd -- "$(dirname -- "$0")" && pwd)
sdk=${ANDROID_HOME:?Set ANDROID_HOME}; key=${STILLWAVE_DEBUG_KEYSTORE:?Use the same debug keystore as the app}
target=${1:-io.domc.stillwave.beta}; out=${2:?Supply the absolute output test APK path}
probe=${3:-UiProbe}
[[ "$probe" = UiProbe || "$probe" = TimerUiProbe || "$probe" = AlarmUiProbe || "$probe" = CollectionUiProbe || "$probe" = SettingsUiProbe ]] || exit 2
[[ $target =~ ^[a-zA-Z][a-zA-Z0-9_]*(\.[a-zA-Z][a-zA-Z0-9_]*)+$ ]] || exit 2
bt="$sdk/build-tools/35.0.0"; platform="$sdk/platforms/android-35/android.jar"
w=$(mktemp -d); trap 'rm -rf -- "$w"' EXIT
cat > "$w/AndroidManifest.xml" <<XML
<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="io.domc.stillwave.uicheck">
  <application android:label="Stillwave UI checks" android:debuggable="true"/>
  <instrumentation android:name="io.domc.stillwave.test.$probe" android:targetPackage="$target"/>
</manifest>
XML
mkdir -p "$w/classes" "$w/dex"
"$bt/aapt2" link -I "$platform" --manifest "$w/AndroidManifest.xml" --min-sdk-version 26 --target-sdk-version 35 -o "$w/probe.apk"
java -m jdk.compiler/com.sun.tools.javac.Main -source 8 -target 8 -encoding UTF-8 -Xlint:-options -bootclasspath "$bt/core-lambda-stubs.jar:$platform" -d "$w/classes" "$dir/$probe.java"
java -m jdk.jartool/sun.tools.jar.Main --create --no-manifest --file "$w/classes.jar" -C "$w/classes" .
"$bt/d8" --min-api 26 --lib "$platform" --output "$w/dex" "$w/classes.jar"
(cd "$w/dex" && zip -q -0 "$w/probe.apk" classes.dex)
"$bt/zipalign" -f 4 "$w/probe.apk" "$w/aligned.apk"
"$bt/apksigner" sign --ks "$key" --ks-key-alias androiddebugkey --ks-pass pass:android --key-pass pass:android --v4-signing-enabled false --out "$out" "$w/aligned.apk"
"$bt/apksigner" verify "$out"
