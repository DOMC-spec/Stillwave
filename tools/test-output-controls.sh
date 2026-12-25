#!/bin/sh
set -eu
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
base="app/src/main/java/io/domc/stillwave"
set -- "$base/GainRamp.java" "$base/PlaybackOutput.java" tests/io/domc/stillwave/PlaybackOutputTest.java
if command -v javac >/dev/null; then javac -encoding UTF-8 -d "$out" "$@"
else java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -d "$out" "$@"; fi
java -ea -cp "$out" io.domc.stillwave.PlaybackOutputTest
