#!/usr/bin/env bash
# Build offline using only Google's installed Android SDK and a JDK (no Gradle).
set -euo pipefail
ROOT=$(cd -- "$(dirname -- "$0")/.." && pwd)
SDK=${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}
: "${SDK:?Set ANDROID_HOME to your Android SDK root}"
BT="$SDK/build-tools/35.0.0"
PLAT="$SDK/platforms/android-35/android.jar"
for f in "$BT/aapt2" "$BT/d8" "$BT/apksigner" "$BT/zipalign" "$PLAT"; do
  [[ -f $f ]] || { printf 'Missing required SDK file: %s\n' "$f" >&2; exit 1; }
done
OUT="$ROOT/app/build/outputs/apk/debug"; mkdir -p "$OUT"
W=$(mktemp -d "${TMPDIR:-/tmp}/stillwave-build.XXXXXXXX")
trap 'rm -rf -- "$W"' EXIT
mkdir -p "$W/gen" "$W/classes" "$W/dex"
SRC="$ROOT/app/src/main"
python3 - "$SRC/AndroidManifest.xml" "$W/AndroidManifest.xml" <<'PY'
import sys, xml.etree.ElementTree as ET
ET.register_namespace('android','http://schemas.android.com/apk/res/android')
manifest = ET.parse(sys.argv[1]); manifest.getroot().set('package', 'io.domc.stillwave.beta')
manifest.write(sys.argv[2], encoding='utf-8', xml_declaration=True)
PY
"$BT/aapt2" compile --dir "$SRC/res" -o "$W/resources.zip"
assets=(); [[ ! -d "$SRC/assets" ]] || assets=(-A "$SRC/assets")
"$BT/aapt2" link -I "$PLAT" --manifest "$W/AndroidManifest.xml" --java "$W/gen" \
  --custom-package io.domc.stillwave --min-sdk-version 26 --target-sdk-version 35 --version-code 10 --version-name '1.7.0' \
  --debug-mode -0 ogg -0 wav -0 mp3 -0 m4a -0 flac "${assets[@]}" -o "$W/resources.apk" "$W/resources.zip"
# Preserve paths containing spaces; use class files via a jar to keep d8 arguments short.
mapfile -d '' -t javafiles < <(find "$SRC/java" "$W/gen" -type f -name '*.java' -print0)
java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -source 8 -target 8 -Xlint:-options \
  -bootclasspath "$BT/core-lambda-stubs.jar:$PLAT" -g -d "$W/classes" "${javafiles[@]}"
java -m jdk.jartool/sun.tools.jar.Main --create --no-manifest --file "$W/app.jar" -C "$W/classes" .
"$BT/d8" --debug --min-api 26 --lib "$PLAT" --output "$W/dex" "$W/app.jar"
# Compact only DEX ZIP storage; raw audio resources remain stored and byte-identical.
(cd "$W/dex" && zip -q -9 "$W/resources.apk" classes*.dex)
"$BT/zipalign" -P 16 -f 4 "$W/resources.apk" "$W/aligned.apk"
KS=${STILLWAVE_DEBUG_KEYSTORE:-$HOME/.local/share/stillwave/beta-test.keystore}
if [[ ! -f $KS && -n ${STILLWAVE_DEBUG_KEYSTORE:-} ]]; then
  printf "Configured beta signing key not found; refusing to generate replacement.\n" >&2
  exit 1
fi
if [[ ! -f $KS ]]; then
  mkdir -p "$(dirname -- "$KS")"
  (umask 077; keytool -genkeypair -keystore "$KS" -storepass android -keypass android \
    -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 \
    -dname 'CN=Android Debug,O=Android,C=US' >/dev/null)
fi
"$BT/apksigner" sign --ks "$KS" --ks-key-alias androiddebugkey --ks-pass pass:android --key-pass pass:android \
  --v4-signing-enabled false --out "$W/Stillwave-debug.apk" "$W/aligned.apk"
"$BT/apksigner" verify --verbose "$W/Stillwave-debug.apk"
"$BT/zipalign" -c -P 16 4 "$W/Stillwave-debug.apk"
cp -- "$W/Stillwave-debug.apk" "$OUT/Stillwave-debug.apk"
printf 'APK: %s\n' "$OUT/Stillwave-debug.apk"
