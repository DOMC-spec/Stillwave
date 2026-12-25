#!/bin/sh
set -eu
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
base="app/src/main/java/io/domc/stillwave"
set -- "$base/GainRamp.java"
for name in SessionTimer MixProfile PlayGate; do
    if [ -f "$base/$name.java" ]; then set -- "$@" "$base/$name.java"; fi
done
if command -v javac >/dev/null; then javac -encoding UTF-8 -d "$out" "$@" tests/io/domc/stillwave/PlaybackCoreTest.java
else java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -d "$out" "$@" tests/io/domc/stillwave/PlaybackCoreTest.java; fi
java -ea -cp "$out" io.domc.stillwave.PlaybackCoreTest
