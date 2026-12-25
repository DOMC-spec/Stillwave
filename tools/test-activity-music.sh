#!/bin/sh
set -eu
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
base=app/src/main/java/io/domc/stillwave
set -- -encoding UTF-8 -sourcepath "$base:app/src/main/java" -d "$out" tests/io/domc/stillwave/ActivityMusicTest.java
if command -v javac >/dev/null; then javac "$@"
else java -m jdk.compiler/com.sun.tools.javac.Main "$@"; fi
java -Xmx40m -ea -cp "$out" io.domc.stillwave.ActivityMusicTest "$out"
