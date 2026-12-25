#!/bin/sh
set -eu
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
base=app/src/main/java/io/domc/stillwave
java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -d "$out" "$base/ImmersionArt.java" "$base/MixProfile.java" tests/ui/ImmersionArtTest.java tests/ui/ImmersionPreview.java tests/ui/ReactiveArtTest.java tests/ui/ImmersionStylesTest.java
java -Djava.awt.headless=true -ea -cp "$out" io.domc.stillwave.ImmersionArtTest
java -Xmx96m -Djava.awt.headless=true -ea -cp "$out" io.domc.stillwave.ReactiveArtTest
java -Xmx96m -Djava.awt.headless=true -ea -cp "$out" io.domc.stillwave.ImmersionStylesTest
# Optional: sh tools/test-immersion.sh build/immersion-preview [--video] (ffmpeg for MP4 only).
if [ "$#" -gt 0 ]; then
    mkdir -p "$out/cache"
    XDG_CACHE_HOME="$out/cache" java -Xmx160m -Djava.awt.headless=true -cp "$out" io.domc.stillwave.ImmersionPreview "$1"
    if [ "${2:-}" = "--video" ]; then sh tools/render-immersion-edition.sh "$1"; fi
fi
